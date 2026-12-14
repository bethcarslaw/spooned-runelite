/*
 * Copyright (c) 2026, the Spooned authors
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package rs.spooned;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * The plugin's HTTP API on spooned.rs: pairing, the session, events, news and
 * boards. Requests are enqueued on RuneLite's OkHttpClient, so none runs on
 * the client thread, and every listener is called back on the client thread.
 */
@Slf4j
@Singleton
class SpoonedApi
{
	/** Everything the plugin sends goes here, and nowhere else. */
	private static final HttpUrl WEBSITE = HttpUrl.get("https://spooned.rs");

	private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
	private static final MediaType PNG = MediaType.parse("image/png");

	/** RuneLite's interceptor puts its own name and version in front of this. */
	private static final String USER_AGENT = "Spooned-RuneLite-Plugin (+https://github.com/bethcarslaw/spooned-runelite)";

	private static final String APPROVAL_PAGE = "pair";
	private static final String CLAIMS_PAGE = "submissions";

	/**
	 * The most the website takes of a claim's screenshots together: 24 MB for
	 * everything, less room for the message.
	 */
	static final int MAX_SCREENSHOTS_BYTES = 24 * 1024 * 1024 - 64 * 1024;

	/** The most of an answer that is read. The boards of several events are well under it. */
	private static final long MAX_ANSWER_BYTES = 4 * 1024 * 1024;

	/** The longest the server holds a long-poll open before responding with nothing. */
	static final int NEWS_WAIT_SECONDS = 25;
	/** Read timeout for long-polls: the hold time plus a margin. */
	private static final int LONG_POLL_TIMEOUT_SECONDS = NEWS_WAIT_SECONDS + 15;

	/** A long-poll that returns sooner than this was not held open by the server. */
	static final long QUICK_RESPONSE_MS = 1_000;

	enum Failure
	{
		/** 401: the token is no longer valid. The player has to pair again. */
		NOT_PAIRED,
		/** Another 4xx: the request was rejected and a retry would be too. */
		REFUSED,
		/** No response, a 429 or a 5xx: worth retrying later. */
		UNREACHABLE,
	}

	interface Listener<T>
	{
		void succeeded(T answer);

		/** {@code message} is the {@code detail} of the server's problem response, or null. */
		void failed(Failure failure, String message);
	}

	/** Response of {@code POST pairing/wait}. */
	static final class PairingAnswer
	{
		/** {@code waiting}, {@code paired}, {@code declined} or {@code expired}. */
		String status;
		/** Set once paired. */
		String token;
		/** Set once paired: the name of the Spooned account. */
		String displayName;

		boolean is(String wanted)
		{
			return wanted.equals(status);
		}
	}

	/** The website's answer to a starting screenshot it kept: the tile's name. */
	static final class StartingAnswer
	{
		String tile;
	}

	/** Response of {@code POST events}. */
	static final class Receipt
	{
		/** Bingos that queued a stats refresh. */
		int pinged;
		/** Claims created for a mod to review. */
		int claimed;
		/** Why a claim a tile would have taken was not created, worded for the player. Null if none was refused. */
		String refused;
		/** The claims created. May be null. */
		List<SentClaim> sent;
		/** The names of the events a big drop was shared in. May be null. */
		List<String> shared;

		List<String> shared()
		{
			return shared == null ? Collections.emptyList() : shared;
		}
	}

	static final class SentClaim
	{
		String bingo;
		String tile;
		/** The claim as the server words it: {@code 120 x Zulrah's scales}. */
		String claim;
		/** The tile's progress once this claim and the waiting ones are approved, such as {@code 3/5}. Null if unknown. */
		String after;
		/** How many earlier claims of the team's on the tile still wait for a mod. */
		int waiting;
		/** Approving the claim completes the tile. */
		boolean completes;
	}

	private final OkHttpClient http;
	/** The same client with a read timeout long enough for a long-poll. */
	private final OkHttpClient longPollHttp;
	private final Gson gson;
	/** Writes null fields as JSON null: the website's schema for play the plugin saw wants them there, not left out. */
	private final Gson eventGson;
	private final ClientThread clientThread;
	private final SpoonedConfig config;
	private final ConfigManager configManager;
	private final boolean developerMode;

	/** Calls whose answer has not been handed over yet, so that they can be cancelled. */
	private final Set<Call> inFlight = ConcurrentHashMap.newKeySet();
	private Call newsCall;
	private Call boardsCall;
	private Call pairingCall;

	@Inject
	SpoonedApi(
		OkHttpClient http,
		Gson gson,
		ClientThread clientThread,
		SpoonedConfig config,
		ConfigManager configManager,
		@Named("developerMode") boolean developerMode)
	{
		this.http = http;
		// newBuilder() shares the connection pool and dispatcher.
		this.longPollHttp = http.newBuilder()
			.readTimeout(LONG_POLL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
			.build();
		this.gson = gson;
		this.eventGson = gson.newBuilder().serializeNulls().create();
		this.clientThread = clientThread;
		this.config = config;
		this.configManager = configManager;
		this.developerMode = developerMode;
	}

	boolean isPaired()
	{
		return !config.token().isEmpty();
	}

	/** {@code /pair?request=<id>}, where the player approves a pairing request. */
	String approvalPage(Pairing pairing)
	{
		HttpUrl.Builder page = pageOf(APPROVAL_PAGE);
		return page == null ? null : page.addQueryParameter("request", pairing.request).build().toString();
	}

	/** The approval page as a player would type it on another device: {@code spooned.rs/pair}. */
	String approvalAddress()
	{
		HttpUrl website = website();

		if (website == null)
		{
			return null;
		}

		boolean usualPort = website.port() == HttpUrl.defaultPort(website.scheme());
		return website.host() + (usualPort ? "" : ":" + website.port()) + "/" + APPROVAL_PAGE;
	}

	/**
	 * A bingo's page, such as {@code /demo/winter-bingo}, or null if a slug is
	 * missing. The slugs come from the server, and are added as single path
	 * segments so they cannot change the host.
	 */
	String bingoPage(Session.Bingo bingo)
	{
		return bingo.hostSlug == null || bingo.slug == null ? null : page(bingo.hostSlug, bingo.slug);
	}

	/** {@code /demo/winter-bingo}, for a board */
	String boardPage(Boards.Board board)
	{
		HttpUrl.Builder page = bingoPageOf(board);
		return page == null ? null : page.build().toString();
	}

	/** {@code /demo/winter-bingo?tile=zulrah} */
	String tilePage(Boards.Board board, Boards.Tile tile)
	{
		HttpUrl.Builder page = bingoPageOf(board);
		return page == null || tile.id == null ? null : page.addQueryParameter("tile", tile.id).build().toString();
	}

	/** {@code /demo/winter-bingo/submissions} */
	String claimsPage(Boards.Board board)
	{
		HttpUrl.Builder page = bingoPageOf(board);
		return page == null ? null : page.addPathSegment(CLAIMS_PAGE).build().toString();
	}

	private HttpUrl.Builder bingoPageOf(Boards.Board board)
	{
		Boards.Bingo bingo = board.bingo;
		return bingo == null || bingo.hostSlug == null || bingo.slug == null ? null : pageOf(bingo.hostSlug, bingo.slug);
	}

	private String page(String... segments)
	{
		HttpUrl.Builder page = pageOf(segments);
		return page == null ? null : page.build().toString();
	}

	private HttpUrl.Builder pageOf(String... segments)
	{
		HttpUrl website = website();

		if (website == null)
		{
			return null;
		}

		HttpUrl.Builder page = website.newBuilder();

		for (String segment : segments)
		{
			page.addPathSegment(segment);
		}

		return page;
	}

	/** Registers a pairing request the plugin made, for the player to approve in the browser. */
	void startPairing(Pairing pairing, Listener<Object> listener)
	{
		Request request = post("pairing/start", json(new Messages.PairingStart(pairing)), false);

		if (request == null)
		{
			listener.failed(Failure.REFUSED, "The developer website URL is not valid.");
			return;
		}

		call(request, Object.class, listener);
	}

	/** Long-polls for the player's approval of a pairing request. */
	void waitForPairing(Pairing pairing, Listener<PairingAnswer> listener)
	{
		Request request = post("pairing/wait", json(new Messages.PairingWait(pairing)), false);

		if (request == null)
		{
			listener.failed(Failure.REFUSED, "The developer website URL is not valid.");
			return;
		}

		pairingCall = call(longPollHttp, request, PairingAnswer.class, listener);
	}

	/** Stores the token from a pairing. It authorises every later request. */
	void rememberToken(String token)
	{
		configManager.setConfiguration(SpoonedConfig.GROUP, SpoonedConfig.TOKEN_KEY, token);
	}

	/** Stops waiting for a pairing request to be approved. */
	void cancelPairingWait()
	{
		cancel(pairingCall);
		pairingCall = null;
	}

	/** Cancels the open news poll and the request for the boards. */
	void cancelFeed()
	{
		cancel(newsCall);
		cancel(boardsCall);
		newsCall = null;
		boardsCall = null;
	}

	/** Cancels every call whose answer has not been handed over yet. Their listeners are not called. */
	void cancelAll()
	{
		for (Call call : inFlight)
		{
			call.cancel();
		}

		newsCall = null;
		boardsCall = null;
		pairingCall = null;
	}

	private static void cancel(Call call)
	{
		if (call != null)
		{
			call.cancel();
		}
	}

	/** Removes the token locally at once, and asks the server to revoke it. */
	void unpair()
	{
		Request request = post("unpair", json(new Object()), true);

		configManager.unsetConfiguration(SpoonedConfig.GROUP, SpoonedConfig.TOKEN_KEY);

		if (request != null)
		{
			call(request, Object.class, null);
		}
	}

	/** Removes the token locally only, for when the server has already rejected it. */
	void forgetToken()
	{
		configManager.unsetConfiguration(SpoonedConfig.GROUP, SpoonedConfig.TOKEN_KEY);
	}

	/** The bingos the account is in, and what each wants sent. */
	void session(Account account, Listener<Session> listener)
	{
		Request request = post("session", json(sessionRequest(account)), true);

		if (request == null)
		{
			listener.failed(Failure.NOT_PAIRED, null);
			return;
		}

		call(request, Session.class, listener);
	}

	/** Long-polls for news after the cursor {@code since}. The server holds it for up to {@link #NEWS_WAIT_SECONDS}. */
	void news(Account account, String since, Listener<News> listener)
	{
		Request request = post("news", json(new Messages.NewsRequest(account, since)), true);

		if (request == null)
		{
			listener.failed(Failure.NOT_PAIRED, null);
			return;
		}

		newsCall = call(longPollHttp, request, News.class, listener);
	}

	/** The board, standings and claims of each bingo the account is playing in. */
	void boards(Account account, Listener<Boards> listener)
	{
		Request request = post("board", json(sessionRequest(account)), true);

		if (request == null)
		{
			listener.failed(Failure.NOT_PAIRED, null);
			return;
		}

		boardsCall = call(http, request, Boards.class, listener);
	}

	/** The setting is read for each request, so the website hears of a change at the next one. */
	private Messages.SessionRequest sessionRequest(Account account)
	{
		return new Messages.SessionRequest(account, config.shareBigDrops());
	}

	/** Tells the player's team that they are hunting a tile, or that they have stopped. */
	void hunt(Messages.HuntRequest message, Listener<Void> listener)
	{
		Request request = post("hunts", json(message), true);

		if (request == null)
		{
			listener.failed(Failure.NOT_PAIRED, null);
			return;
		}

		call(request, Void.class, listener);
	}

	/**
	 * Sends an event as JSON, or as multipart with its screenshot PNGs when
	 * there are any: {@code file}, then {@code file1}, {@code file2} and so on,
	 * in order.
	 */
	void send(Messages.Event event, List<byte[]> screenshots, Listener<Receipt> listener)
	{
		String message = eventGson.toJson(event);
		RequestBody body;

		if (screenshots.isEmpty())
		{
			body = RequestBody.create(JSON, message);
		}
		else
		{
			MultipartBody.Builder form = new MultipartBody.Builder()
				.setType(MultipartBody.FORM)
				.addFormDataPart("payload_json", message);

			for (int index = 0; index < screenshots.size() && index < Shots.MAX; index++)
			{
				form.addFormDataPart(index == 0 ? "file" : "file" + index, "screenshot-" + (index + 1) + ".png",
					RequestBody.create(PNG, screenshots.get(index)));
			}

			body = form.build();
		}

		Request request = post("events", body, true);

		if (request == null)
		{
			listener.failed(Failure.NOT_PAIRED, null);
			return;
		}

		call(request, Receipt.class, listener);
	}

	/**
	 * Sends a starting screenshot the player took for a tile, as multipart
	 * with the PNG. The website keeps it as it keeps one added there.
	 */
	void startingScreenshot(Messages.StartingScreenshotRequest message, byte[] screenshot,
		Listener<StartingAnswer> listener)
	{
		RequestBody body = new MultipartBody.Builder()
			.setType(MultipartBody.FORM)
			.addFormDataPart("payload_json", gson.toJson(message))
			.addFormDataPart("file", "starting-screenshot.png", RequestBody.create(PNG, screenshot))
			.build();
		Request request = post("starting-screenshots", body, true);

		if (request == null)
		{
			listener.failed(Failure.NOT_PAIRED, null);
			return;
		}

		call(request, StartingAnswer.class, listener);
	}

	private HttpUrl website()
	{
		// Developer mode needs the client run from source, where a local copy of the website can be used.
		return developerMode ? HttpUrl.parse(config.website().trim()) : WEBSITE;
	}

	private RequestBody json(Object message)
	{
		return RequestBody.create(JSON, gson.toJson(message));
	}

	/** Null if the endpoint needs a token and there is none, or a developer's website URL does not parse. */
	private Request post(String endpoint, RequestBody body, boolean withToken)
	{
		HttpUrl website = website();

		if (website == null || (withToken && !isPaired()))
		{
			return null;
		}

		Request.Builder request = new Request.Builder()
			.url(website.newBuilder().addPathSegments("api/v1/plugin").addPathSegments(endpoint).build())
			.header("User-Agent", USER_AGENT)
			.post(body);

		if (withToken)
		{
			request.header("Authorization", "Bearer " + config.token());
		}

		return request.build();
	}

	/**
	 * Enqueues the request and calls the listener, if any, on the client
	 * thread, unless the call was cancelled by then.
	 */
	private <T> void call(Request request, Class<T> answerType, Listener<T> listener)
	{
		call(http, request, answerType, listener);
	}

	private <T> Call call(OkHttpClient client, Request request, Class<T> answerType, Listener<T> listener)
	{
		Call made = client.newCall(request);
		inFlight.add(made);
		made.enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				log.debug("Request to {} failed", request.url(), e);
				fail(Failure.UNREACHABLE, null);
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				try (response)
				{
					String text = response.peekBody(MAX_ANSWER_BYTES).string();

					// 204: done, with no body to read. The website answers so only where the plugin expects nothing back.
					if (response.code() == 204)
					{
						succeed(null);
					}
					else if (response.isSuccessful())
					{
						T answer = gson.fromJson(text, answerType);

						// Gson returns null for an empty body, which the server never sends.
						if (answer == null)
						{
							fail(Failure.UNREACHABLE, null);
						}
						else
						{
							succeed(answer);
						}
					}
					else if (response.code() == 401)
					{
						fail(Failure.NOT_PAIRED, explanation(text));
					}
					else if (response.code() == 429 || response.code() >= 500)
					{
						fail(Failure.UNREACHABLE, null);
					}
					else
					{
						fail(Failure.REFUSED, explanation(text));
					}
				}
				catch (IOException | JsonParseException e)
				{
					log.debug("Unreadable response from {}", request.url(), e);
					fail(Failure.UNREACHABLE, null);
				}
			}

			private void succeed(T answer)
			{
				handOver(() -> listener.succeeded(answer));
			}

			private void fail(Failure failure, String message)
			{
				handOver(() -> listener.failed(failure, message));
			}

			private void handOver(Runnable answer)
			{
				clientThread.invokeLater(() ->
				{
					inFlight.remove(made);

					if (listener != null && !made.isCanceled())
					{
						answer.run();
					}
				});
			}
		});

		return made;
	}

	/** The {@code detail} of an RFC 7807 problem response, which the server words for the player. */
	private String explanation(String text)
	{
		try
		{
			JsonObject problem = gson.fromJson(text, JsonObject.class);
			return problem != null && problem.has("detail") ? problem.get("detail").getAsString() : null;
		}
		catch (JsonParseException | IllegalStateException | UnsupportedOperationException e)
		{
			return null;
		}
	}
}

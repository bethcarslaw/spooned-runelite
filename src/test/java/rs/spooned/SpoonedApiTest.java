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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.common.util.concurrent.MoreExecutors;
import com.google.gson.Gson;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import okhttp3.Dispatcher;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.junit.Test;

/** Where the plugin sends the browser, which is only ever a page of the website, and what becomes of an answer. */
public class SpoonedApiTest
{
	/** Names that would lead somewhere else, were they read as part of an address and not as one name in it. */
	private static final String[] HOSTILE = {
		"//evil.example", "https://evil.example", "@evil.example", "..", "a/b", "a?b=c", "a#b",
	};

	private final QueuedClientThread clientThread = new QueuedClientThread();
	/** What a listener from {@link #answers} was told. */
	private final List<String> told = new ArrayList<>();

	@Test
	public void opensTheApprovalPageWithTheRequestThePluginMade()
	{
		Pairing pairing = Pairing.start(new SecureRandom(), Instant.now());

		assertEquals("https://spooned.rs/pair?request=" + pairing.request, api().approvalPage(pairing));
		assertEquals("http://localhost:5173/pair?request=" + pairing.request,
			developerApi(" http://localhost:5173/ ").approvalPage(pairing));
	}

	@Test
	public void ignoresTheWebsiteSettingOutsideDeveloperMode()
	{
		// The setting is hidden, but a config file can still hold a value for it.
		SpoonedApi api = new SpoonedApi(new OkHttpClient(), new Gson(), null, config("https://evil.example"), null, false);

		assertEquals("spooned.rs/pair", api.approvalAddress());
		assertEquals("https://spooned.rs/demo/winter-bingo", api.bingoPage(bingo("demo", "winter-bingo")));
	}

	@Test
	public void namesTheApprovalPageAsAPlayerWouldTypeIt()
	{
		assertEquals("spooned.rs/pair", api().approvalAddress());
		assertEquals("localhost:5173/pair", developerApi("http://localhost:5173").approvalAddress());
		assertNull(developerApi("").approvalAddress());
	}

	@Test
	public void buildsABingosAddressFromItsTwoNames()
	{
		assertEquals("https://spooned.rs/demo/winter-bingo",
			api().bingoPage(bingo("demo", "winter-bingo")));
		assertEquals("http://localhost:5173/demo/winter-bingo",
			developerApi("http://localhost:5173").bingoPage(bingo("demo", "winter-bingo")));
	}

	@Test
	public void neverLeavesTheWebsiteWhateverItAnswers()
	{
		SpoonedApi api = api();

		for (String name : HOSTILE)
		{
			assertTrue(api.bingoPage(bingo(name, "winter-bingo")).startsWith("https://spooned.rs/"));
			assertTrue(api.bingoPage(bingo("demo", name)).startsWith("https://spooned.rs/"));
			assertTrue(api.tilePage(board("demo", "winter-bingo"), tile(name)).startsWith("https://spooned.rs/demo/winter-bingo?tile="));
			assertTrue(api.claimsPage(board(name, "winter-bingo")).startsWith("https://spooned.rs/"));
		}
	}

	@Test
	public void opensATileOnTheBoardAndThePlayersClaims()
	{
		SpoonedApi api = api();

		assertEquals("https://spooned.rs/demo/winter-bingo?tile=zulrah",
			api.tilePage(board("demo", "winter-bingo"), tile("zulrah")));
		assertEquals("https://spooned.rs/demo/winter-bingo/submissions", api.claimsPage(board("demo", "winter-bingo")));
		assertNull(api.claimsPage(board(null, "winter-bingo")));
		assertNull(api.tilePage(board("demo", "winter-bingo"), tile(null)));
	}

	@Test
	public void opensNothingWithoutBothNamesOrAnAddress()
	{
		assertNull(api().bingoPage(bingo(null, "winter-bingo")));
		assertNull(api().bingoPage(bingo("demo", null)));
		assertNull(developerApi("not an address").bingoPage(bingo("demo", "winter-bingo")));
		assertNull(developerApi("").approvalPage(Pairing.start(new SecureRandom(), Instant.now())));
	}

	@Test
	public void sendsNoHuntUntilPaired()
	{
		SpoonedApi api = new SpoonedApi(new OkHttpClient(), new Gson(), null, config("https://spooned.rs"), null, false);
		List<SpoonedApi.Failure> failures = new ArrayList<>();

		api.hunt(new Messages.HuntRequest(Account.of("Milo", 1L), "b1", "zulrah", true), new SpoonedApi.Listener<Void>()
		{
			@Override
			public void succeeded(Void answer)
			{
				failures.add(null);
			}

			@Override
			public void failed(SpoonedApi.Failure failure, String message)
			{
				failures.add(failure);
			}
		});

		assertEquals(Collections.singletonList(SpoonedApi.Failure.NOT_PAIRED), failures);
	}

	@Test
	public void handsAnAnswerOverOnTheClientThread()
	{
		answeringApi(201, "{}").startPairing(Pairing.start(new SecureRandom(), Instant.now()), answers());
		assertEquals(Collections.emptyList(), told);

		clientThread.run();
		assertEquals(Collections.singletonList("succeeded"), told);
	}

	@Test
	public void handsNothingOverOnceCancelled()
	{
		SpoonedApi api = answeringApi(201, "{}");
		api.startPairing(Pairing.start(new SecureRandom(), Instant.now()), answers());
		// The answer has come, and waits for the client thread
		api.cancelAll();
		clientThread.run();

		assertEquals(Collections.emptyList(), told);
	}

	@Test
	public void saysWhyTheWebsiteRefused()
	{
		answeringApi(409, "{\"detail\":\"Try again in a minute.\"}")
			.startPairing(Pairing.start(new SecureRandom(), Instant.now()), answers());
		clientThread.run();

		assertEquals(Collections.singletonList("REFUSED Try again in a minute."), told);
	}

	@Test
	public void readsNoMoreOfAnAnswerThanABoardCouldBe()
	{
		String endless = "{\"detail\":\"" + String.join("", Collections.nCopies(5 * 1024 * 1024, "a")) + "\"}";
		answeringApi(200, endless).startPairing(Pairing.start(new SecureRandom(), Instant.now()), answers());
		clientThread.run();

		assertEquals(Collections.singletonList("UNREACHABLE null"), told);
	}

	private SpoonedApi.Listener<Object> answers()
	{
		return new SpoonedApi.Listener<Object>()
		{
			@Override
			public void succeeded(Object answer)
			{
				told.add("succeeded");
			}

			@Override
			public void failed(SpoonedApi.Failure failure, String message)
			{
				told.add(failure + " " + message);
			}
		};
	}

	/** An API whose every request is answered with this, on the calling thread and without a network. */
	private SpoonedApi answeringApi(int status, String body)
	{
		OkHttpClient http = new OkHttpClient.Builder()
			.dispatcher(new Dispatcher(MoreExecutors.newDirectExecutorService()))
			.addInterceptor(chain -> new Response.Builder()
				.request(chain.request())
				.protocol(Protocol.HTTP_1_1)
				.code(status)
				.message("")
				.body(ResponseBody.create(MediaType.parse("application/json"), body))
				.build())
			.build();

		return new SpoonedApi(http, new Gson(), clientThread, config("https://spooned.rs"), null, false);
	}

	/** The plugin as players run it. Building a page's address needs none of the other collaborators. */
	private static SpoonedApi api()
	{
		return new SpoonedApi(new OkHttpClient(), new Gson(), null, config("https://spooned.rs"), null, false);
	}

	/** The plugin as a developer runs it from source, pointed at a copy of the website. */
	private static SpoonedApi developerApi(String website)
	{
		return new SpoonedApi(new OkHttpClient(), new Gson(), null, config(website), null, true);
	}

	private static SpoonedConfig config(String website)
	{
		return new SpoonedConfig()
		{
			@Override
			public String website()
			{
				return website;
			}
		};
	}

	private static Boards.Board board(String hostSlug, String slug)
	{
		Boards.Board board = new Boards.Board();
		board.bingo = new Boards.Bingo();
		board.bingo.hostSlug = hostSlug;
		board.bingo.slug = slug;
		return board;
	}

	private static Boards.Tile tile(String id)
	{
		Boards.Tile tile = new Boards.Tile();
		tile.id = id;
		return tile;
	}

	private static Session.Bingo bingo(String hostSlug, String slug)
	{
		Session.Bingo bingo = new Session.Bingo();
		bingo.hostSlug = hostSlug;
		bingo.slug = slug;
		return bingo;
	}
}

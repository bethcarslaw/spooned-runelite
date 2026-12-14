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
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * The website's development routes for the test panel: the running events and
 * the players on their teams, and a token, a character and the event's tiles
 * to play as one of them. Only a developer's copy of the website, with its
 * development sign-in on, answers them; any other says 404, as for a route it
 * does not have.
 */
final class StandIns
{
	private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

	/** A player on a team. Not final: the panel's "Myself" is one with its own name. */
	static class Player
	{
		String signupId;
		String displayName;
		String rsn;
		String team;

		/** As the panel's list shows it: "Iron Kestrel (Iron Wolves)". */
		@Override
		public String toString()
		{
			return rsn + " (" + team + ")";
		}
	}

	/** A running event, with everyone the panel can play as in it. */
	static final class Event
	{
		String id;
		String name;
		String host;
		List<Player> players;

		List<Player> players()
		{
			return players == null ? Collections.emptyList() : players;
		}

		@Override
		public String toString()
		{
			return name;
		}
	}

	/** An item a tile takes, and where it must come from, or null for anywhere. */
	static final class Item
	{
		String item;
		String source;
	}

	/** What the game would do to count toward a tile. The fields its type uses are set. */
	static final class Fake
	{
		/**
		 * {@code drop}, {@code kill_count}, {@code kill_time}, {@code lap}, {@code raid},
		 * {@code combat_task}, {@code diary}, {@code valuable_drop} or {@code player_kill}.
		 */
		String type;
		List<Item> items;
		String boss;
		String course;
		String raid;
		/** Raids: the time to beat, in hundredths of a second, or null. */
		Integer under;
		String tier;
		String area;
		/** Valuable drops: what one must be worth, in gp. */
		long each;
		String source;

		List<Item> items()
		{
			return items == null ? Collections.emptyList() : items;
		}
	}

	/** One of the event's tiles, and how to fake play toward it. */
	static final class Tile
	{
		String name;
		Fake fake;

		@Override
		public String toString()
		{
			return name;
		}
	}

	/** What the plugin needs to be a player, and the tiles of their event it can fake play toward. */
	static final class StandIn
	{
		String token;
		String displayName;
		String rsn;
		String accountKey;
		String event;
		String team;
		List<Tile> tiles;
		/** The event's tiles that take nothing the panel can fake. */
		int notFromTheGame;

		List<Tile> tiles()
		{
			return tiles == null ? Collections.emptyList() : tiles;
		}
	}

	private static final class Events
	{
		List<Event> events;
	}

	/** Called on OkHttp's thread. */
	interface Answer<T>
	{
		void got(T answer);

		void failed(String why);
	}

	private final OkHttpClient http;
	private final Gson gson;

	StandIns(OkHttpClient http, Gson gson)
	{
		this.http = http;
		this.gson = gson;
	}

	void events(String website, Answer<List<Event>> answer)
	{
		HttpUrl url = route(website, "players");

		if (url == null)
		{
			answer.failed(notAnAddress(website));
			return;
		}

		send(new Request.Builder().url(url).get().build(), answer, text -> events(gson, text));
	}

	void playAs(String website, String signupId, Answer<StandIn> answer)
	{
		HttpUrl url = route(website, "play-as");

		if (url == null)
		{
			answer.failed(notAnAddress(website));
			return;
		}

		JsonObject body = new JsonObject();
		body.addProperty("signupId", signupId);
		Request request = new Request.Builder().url(url).post(RequestBody.create(JSON, body.toString())).build();
		send(request, answer, text -> gson.fromJson(text, StandIn.class));
	}

	/** The list in the website's answer, never null. */
	static List<Event> events(Gson gson, String text)
	{
		Events events = gson.fromJson(text, Events.class);
		return events == null || events.events == null ? Collections.emptyList() : events.events;
	}

	private interface Reader<T>
	{
		T read(String text);
	}

	private <T> void send(Request request, Answer<T> answer, Reader<T> reader)
	{
		http.newCall(request).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				answer.failed("Could not reach " + request.url().host() + ":" + request.url().port()
					+ ". Start the website with pnpm dev.");
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				try (ResponseBody body = response.body())
				{
					if (response.code() == 404 && request.url().encodedPath().endsWith("/players"))
					{
						answer.failed(request.url().host() + " has no players to play as. Only your own copy of the"
							+ " website, run with pnpm dev, has them.");
						return;
					}

					if (response.code() == 404)
					{
						answer.failed("That player is no longer on a team in the event.");
						return;
					}

					if (!response.isSuccessful() || body == null)
					{
						answer.failed("The website answered " + response.code() + ".");
						return;
					}

					answer.got(reader.read(body.string()));
				}
				catch (IOException | JsonParseException e)
				{
					answer.failed("The website's answer could not be read.");
				}
			}
		});
	}

	private static HttpUrl route(String website, String route)
	{
		HttpUrl base = HttpUrl.parse(website.trim());
		return base == null ? null : base.newBuilder().addPathSegments("api/v1/plugin/dev").addPathSegment(route).build();
	}

	private static String notAnAddress(String website)
	{
		return "\"" + website + "\" is not a web address. Set one with ::spoon website http://localhost:5173.";
	}
}

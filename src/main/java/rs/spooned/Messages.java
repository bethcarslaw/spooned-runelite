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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;
import net.runelite.api.Skill;

/**
 * Request bodies, serialized by Gson. Field names are the wire format; the
 * server validates events against its {@code pluginEventSchema}. Events are
 * written with their null fields as JSON null ({@link SpoonedApi#send}).
 */
final class Messages
{
	/** The server rejects loot with more items than this. */
	static final int MAX_ITEMS = 100;

	private Messages()
	{
	}

	/** Body of {@code POST /plugin/pairing/start}. */
	static final class PairingStart
	{
		final String request;
		final String secret;
		final String code;

		PairingStart(Pairing pairing)
		{
			this.request = pairing.request;
			this.secret = pairing.secret;
			this.code = pairing.code;
		}
	}

	/** Body of {@code POST /plugin/pairing/wait}. */
	static final class PairingWait
	{
		final String request;
		final String secret;

		PairingWait(Pairing pairing)
		{
			this.request = pairing.request;
			this.secret = pairing.secret;
		}
	}

	/** Body of {@code POST /plugin/session} and {@code POST /plugin/board}. */
	static final class SessionRequest
	{
		final String accountKey;
		final String rsn;

		SessionRequest(Account account)
		{
			this.accountKey = account.accountKey;
			this.rsn = account.name;
		}
	}

	/** Body of {@code POST /plugin/hunts}: "I'm hunting this tile", or "Stop hunting". */
	static final class HuntRequest
	{
		final String accountKey;
		final String rsn;
		final String bingoId;
		final String tileId;
		final boolean hunting;

		HuntRequest(Account account, String bingoId, String tileId, boolean hunting)
		{
			this.accountKey = account.accountKey;
			this.rsn = account.name;
			this.bingoId = bingoId;
			this.tileId = tileId;
			this.hunting = hunting;
		}
	}

	/** What goes beside the picture in {@code POST /plugin/starting-screenshots}. */
	static final class StartingScreenshotRequest
	{
		final String accountKey;
		final String rsn;
		final String bingoId;
		final String tileId;

		StartingScreenshotRequest(Account account, String bingoId, String tileId)
		{
			this.accountKey = account.accountKey;
			this.rsn = account.name;
			this.bingoId = bingoId;
			this.tileId = tileId;
		}
	}

	/** Body of {@code POST /plugin/news}. */
	static final class NewsRequest
	{
		final String accountKey;
		final String rsn;
		/** The cursor of the previous response. Null, and so omitted, on the first request. */
		final String since;

		NewsRequest(Account account, String since)
		{
			this.accountKey = account.accountKey;
			this.rsn = account.name;
			this.since = since;
		}
	}

	/** Body of {@code POST /plugin/events}. */
	abstract static class Event
	{
		final String type;
		final String accountKey;
		final String rsn;

		Event(String type, Account account)
		{
			this.type = type;
			this.accountKey = account.accountKey;
			this.rsn = account.name;
		}

		/** A short label for the event, shown in the panel and in chat. */
		abstract String label();
	}

	/**
	 * A login, a logout, or being found in game: when an event that counts
	 * stats can know what the player's are. Never a claim.
	 */
	abstract static class Stats extends Event
	{
		/**
		 * Experience in each skill at this moment, by the skill's name. The
		 * official hiscores only show it after a logout, so an event cannot
		 * tell from them what a player logged in at its start had gained
		 * before it. Null if the game has not said yet.
		 */
		final Map<String, Integer> xp;

		Stats(String type, Account account, Map<String, Integer> xp)
		{
			super(type, account);
			this.xp = xp;
		}
	}

	/** Logged out or hopped worlds: the hiscores update then, and can be read again. */
	static final class Logout extends Stats
	{
		Logout(Account account, Map<String, Integer> xp)
		{
			super("logout", account, xp);
		}

		@Override
		String label()
		{
			return "Logged out";
		}
	}

	/**
	 * Logged in from the login screen. The hiscores still show the last
	 * logout then, so a read now says where this session starts.
	 */
	static final class Login extends Stats
	{
		Login(Account account, Map<String, Integer> xp)
		{
			super("login", account, xp);
		}

		@Override
		String label()
		{
			return "Logged in";
		}
	}

	/**
	 * In game when an event began to count the player's stats (it started, or
	 * the player joined it or paired, while they were logged in), or when
	 * something in one opened that counts experience from then on, such as a
	 * shooting star landing. There is no login to report then, and no hiscores
	 * read would show what they have gained since they logged in.
	 */
	static final class Playing extends Stats
	{
		Playing(Account account, Map<String, Integer> xp)
		{
			super("playing", account, xp);
		}

		@Override
		String label()
		{
			return "In game";
		}
	}

	/**
	 * Experience in each skill by the skill's name, from what the game holds
	 * ({@code Client::getSkillExperience}). Null while it holds none: every
	 * account starts with some in Hitpoints, so all at zero means not loaded.
	 */
	static Map<String, Integer> experience(ToIntFunction<Skill> held)
	{
		Map<String, Integer> xp = new LinkedHashMap<>();
		boolean any = false;

		for (Skill skill : Skill.values())
		{
			int experience = held.applyAsInt(skill);
			any |= experience > 0;
			xp.put(skill.getName(), experience);
		}

		return any ? xp : null;
	}

	static final class Item
	{
		final int id;
		final String name;
		final int quantity;
		/** What one is worth by RuneLite's own price, while a random event goes by that. Null otherwise. */
		final Long gp;

		Item(int id, String name, int quantity, Long gp)
		{
			this.id = id;
			this.name = name;
			this.quantity = quantity;
			this.gp = gp;
		}
	}

	static final class Loot extends Event
	{
		final String source;
		final List<Item> items;
		/** The kill count the game gave with it, beside an item that was priced. Null otherwise. */
		final Integer killCount;

		Loot(Account account, String source, List<Item> items, Integer killCount)
		{
			super("loot", account);
			this.source = source;
			this.killCount = killCount;
			this.items = items.size() > MAX_ITEMS ? new ArrayList<>(items.subList(0, MAX_ITEMS)) : items;
		}

		@Override
		String label()
		{
			String first = items.isEmpty() ? "Loot" : items.get(0).name;
			String more = items.size() > 1 ? " and " + (items.size() - 1) + " more" : "";
			return first + more;
		}
	}

	static final class CollectionLog extends Event
	{
		final String item;

		CollectionLog(Account account, String item)
		{
			super("collection_log", account);
			this.item = item;
		}

		@Override
		String label()
		{
			return item;
		}
	}

	static final class KillTime extends Event
	{
		final String boss;
		/** In hundredths of a second. */
		final int time;
		final boolean personalBest;

		KillTime(Account account, String boss, int time, boolean personalBest)
		{
			super("kill_time", account);
			this.boss = boss;
			this.time = time;
			this.personalBest = personalBest;
		}

		@Override
		String label()
		{
			return boss + (personalBest ? " personal best" : " kill time");
		}
	}

	/**
	 * The game's kill count line, the moment it appeared. It is not a claim:
	 * the website counts it provisionally until the hiscores confirm it, and
	 * times it by when the website received it, never by this computer's clock.
	 */
	static final class KillCount extends Event
	{
		/** As the game names the boss: the website matches it to the hiscores' name. */
		final String boss;
		final int count;

		KillCount(Account account, String boss, int count)
		{
			super("kill_count", account);
			this.boss = boss;
			this.count = count;
		}

		@Override
		String label()
		{
			return boss + " kill count " + count;
		}
	}

	/**
	 * Play beyond a drop that a tile counts: a session of laps, tasks, loot or
	 * kills, a raid clear or a diary. Its screenshots go with it in the order
	 * of {@code record.shots}.
	 */
	static final class Seen extends Event
	{
		final SeenRecords.Record record;
		/**
		 * Lines the plugin already said in chat about it, such as a death that
		 * stops a raid counting, so the website's word for the same thing is not
		 * said twice. Kept on this computer: Gson leaves transient fields out.
		 */
		final transient Set<String> said;

		Seen(Account account, SeenRecords.Record record, Set<String> said)
		{
			super("seen", account);
			this.record = record;
			this.said = said;
		}

		@Override
		String label()
		{
			return SeenLines.label(record);
		}
	}
}

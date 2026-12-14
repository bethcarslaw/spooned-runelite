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
import java.util.List;
import java.util.Set;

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
		/** Whether "Share my big drops" is on, so the event's organizers can see how many players share. */
		final boolean shareBigDrops;

		SessionRequest(Account account, boolean shareBigDrops)
		{
			this.accountKey = account.accountKey;
			this.rsn = account.name;
			this.shareBigDrops = shareBigDrops;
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

	static final class Logout extends Event
	{
		Logout(Account account)
		{
			super("logout", account);
		}

		@Override
		String label()
		{
			return "Logged out";
		}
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

	/**
	 * A drop the player shares in the Discord server of each event that posts
	 * big drops. Never a claim: it scores nothing, and a drop a tile counts is
	 * sent as {@link Loot} instead. No screenshot goes with it.
	 */
	static final class BigDrop extends Event
	{
		final String item;
		final int quantity;
		/** The whole stack's value in coins, by RuneLite's price. 0 for a pet, which has none. */
		final long gp;
		/** What dropped it, such as {@code Abyssal demon}. Null, and so left out, when not known. */
		final String source;
		final boolean pet;

		BigDrop(Account account, String item, int quantity, long gp, String source, boolean pet)
		{
			super("big_drop", account);
			this.item = item;
			this.quantity = quantity;
			this.gp = gp;
			this.source = source;
			this.pet = pet;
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

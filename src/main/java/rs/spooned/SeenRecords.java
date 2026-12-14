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

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;

/**
 * What the plugin recorded of one claim's worth of play beyond drops, field
 * for field as the website reads it ({@code seenRecordSchema} in its shared
 * package). Fields the website marks as nullable are null here, and are
 * written as JSON null, never left out.
 */
final class SeenRecords
{
	/** The longest name the website takes for a course, raid, task, area, source or item. */
	static final int MAX_LABEL = 80;

	/** The most items one drop may carry. */
	static final int MAX_ITEMS = 100;

	// Like JavaScript's toISOString, which the website reads: UTC, to the millisecond.
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
		.withZone(ZoneOffset.UTC);

	private SeenRecords()
	{
	}

	static String time(Instant instant)
	{
		return instant == null ? null : TIME.format(instant);
	}

	/** A name cut to what the website takes, so one long name never loses a whole claim. */
	static String label(String name)
	{
		return name.length() > MAX_LABEL ? name.substring(0, MAX_LABEL) : name;
	}

	/** One of the screenshots sent with a record: {@code first}, {@code last}, {@code completion}, {@code drop} or {@code double}. */
	static final class Shot
	{
		final String kind;
		final String at;

		Shot(String kind, Instant at)
		{
			this.kind = kind;
			this.at = time(at);
		}
	}

	/**
	 * From the first lap, task, drop or kill to the last, and how the session
	 * ended: {@code logout}, {@code hop}, {@code idle} or {@code now}.
	 */
	static final class SessionTimes
	{
		final String startedAt;
		final String lastAt;
		final String endedAt;
		final String ended;
		/** The most seconds between two of its laps, tasks, drops or kills. */
		final long longestGap;

		SessionTimes(Instant startedAt, Instant lastAt, Instant endedAt, String ended, long longestGap)
		{
			this.startedAt = time(startedAt);
			this.lastAt = time(lastAt);
			this.endedAt = time(endedAt);
			this.ended = ended;
			this.longestGap = longestGap;
		}
	}

	abstract static class Record
	{
		final String kind;
		/** The screenshots sent with it, in the order of the request's pictures. */
		List<Shot> shots;

		Record(SeenKind kind, List<Shot> shots)
		{
			this.kind = kind.wire;
			this.shots = shots;
		}

		/** For a retry whose screenshots could not be kept: the record no longer claims any. */
		void forgetShots()
		{
			shots = Collections.emptyList();
		}
	}

	static final class Laps extends Record
	{
		final String course;
		/** The game's lap count after the session's first lap, and after its last. */
		final int from;
		final int to;
		final int laps;
		final SessionTimes session;

		Laps(String course, int from, int to, SessionTimes session, List<Shot> shots)
		{
			super(SeenKind.LAPS, shots);
			this.course = label(course);
			this.from = from;
			this.to = to;
			this.laps = to - from + 1;
			this.session = session;
		}
	}

	static final class Raid extends Record
	{
		final String raid;
		/** The game's completion time, in hundredths of a second. Null when its line gave none. */
		final Integer time;
		/** When the player went in, where the plugin saw it. Null otherwise. */
		final String enteredAt;
		final String endedAt;
		/** The player's own deaths since going in. The rest of the party is not seen. */
		final int deaths;

		Raid(String raid, Integer time, Instant enteredAt, Instant endedAt, int deaths, List<Shot> shots)
		{
			super(SeenKind.RAID, shots);
			this.raid = raid;
			this.time = time;
			this.enteredAt = time(enteredAt);
			this.endedAt = time(endedAt);
			this.deaths = deaths;
		}
	}

	static final class Task
	{
		final String name;
		final String tier;
		final int points;

		Task(String name, String tier, int points)
		{
			this.name = label(name);
			this.tier = tier;
			this.points = points;
		}
	}

	static final class CombatTasks extends Record
	{
		final List<Task> tasks;
		final SessionTimes session;

		CombatTasks(List<Task> tasks, SessionTimes session, List<Shot> shots)
		{
			super(SeenKind.COMBAT_TASKS, shots);
			this.tasks = tasks;
			this.session = session;
		}
	}

	static final class Diary extends Record
	{
		final String area;
		final String tier;

		Diary(String area, String tier, List<Shot> shots)
		{
			super(SeenKind.DIARY, shots);
			this.area = label(area);
			this.tier = tier;
		}
	}

	/** One item of a drop, priced each at RuneLite's Grand Exchange price and at high alchemy. */
	static final class PricedItem
	{
		final int id;
		final String name;
		final int quantity;
		final long ge;
		final long alch;

		PricedItem(int id, String name, int quantity, long ge, long alch)
		{
			this.id = id;
			this.name = label(name);
			this.quantity = quantity;
			this.ge = ge;
			this.alch = alch;
		}
	}

	static final class Drop
	{
		/** Where it came from, as RuneLite's Loot Tracker names it. Null where it has no name. */
		final String source;
		final String at;
		final List<PricedItem> items;
		/** A screenshot of it was sent. */
		final boolean shot;

		Drop(String source, Instant at, List<PricedItem> items, boolean shot)
		{
			this.source = source == null ? null : label(source);
			this.at = time(at);
			this.items = items;
			this.shot = shot;
		}
	}

	static final class Loot extends Record
	{
		final List<Drop> drops;
		final SessionTimes session;

		Loot(List<Drop> drops, SessionTimes session, List<Shot> shots)
		{
			super(SeenKind.LOOT, shots);
			this.drops = drops;
			this.session = session;
		}
	}

	/** A player killed: when, and whether in the Wilderness. Never who. */
	static final class Kill
	{
		final String at;
		final boolean wilderness;

		Kill(Instant at, boolean wilderness)
		{
			this.at = time(at);
			this.wilderness = wilderness;
		}
	}

	/** Player kills, or kills in Last Man Standing: the same record with its own kind. */
	static final class Kills extends Record
	{
		final List<Kill> kills;
		final SessionTimes session;

		Kills(SeenKind kind, List<Kill> kills, SessionTimes session, List<Shot> shots)
		{
			super(kind, shots);
			this.kills = kills;
			this.session = session;
		}
	}
}

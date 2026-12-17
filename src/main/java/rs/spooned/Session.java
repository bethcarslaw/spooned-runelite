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
import java.util.Collections;
import java.util.List;

/**
 * Response of {@code POST /plugin/session}: the bingos the logged-in
 * character is signed up to, and what each of them accepts from it.
 * Deserialized by Gson, so field names are the wire format.
 */
final class Session
{
	/** The name of the paired Spooned account. */
	String displayName;

	/** Upcoming and live only. */
	List<Bingo> bingos = Collections.emptyList();

	/** Bingos the player signed up to with another character. */
	List<OtherSignup> otherSignups = Collections.emptyList();

	/** What the website's staff are telling everyone right now. Null when they are not. */
	Notice notice;

	List<Bingo> bingos()
	{
		return bingos == null ? Collections.emptyList() : bingos;
	}

	List<OtherSignup> otherSignups()
	{
		return otherSignups == null ? Collections.emptyList() : otherSignups;
	}

	/**
	 * Names a bingo this answer calls upcoming although its start has come,
	 * or one with a shooting star it says is still to land although it has,
	 * with that time. Null if there is none. The answer is then out of date:
	 * what the bingo wants sent is only in the next one.
	 */
	String startedSince(Instant now)
	{
		for (Bingo bingo : bingos())
		{
			if (bingo.hasStartedSince(now))
			{
				return bingo.id + " " + bingo.startsAt;
			}

			if (bingo.hasOpenedSince(now))
			{
				return bingo.id + " " + bingo.xpOpensAt;
			}
		}

		return null;
	}

	static final class Bingo
	{
		String id;
		String name;
		String host;
		/** The bingo's page on the website is {@code /hostSlug/slug}. */
		String hostSlug;
		String slug;
		/** ISO-8601, as is {@code endsAt}: {@code 2026-11-30T20:00:00.000Z}. */
		String startsAt;
		String endsAt;
		/** {@code upcoming} or {@code live}. */
		String phase;
		/** Null until the character is placed on a team. */
		Team team;
		/** Every player is a team of one. */
		boolean solo;
		/** Null before the bingo starts, or if it has none. */
		String eventCode;
		/**
		 * The character is an alt of the one that signed up. What the bingo
		 * allows an alt is already applied to {@code claims} and {@code stats}.
		 */
		boolean alt;
		/** Whether this character's drops are submitted as claims. */
		boolean claims;
		/** Whether this character's stats count, in which case its logins and logouts are sent. */
		boolean stats;
		/** Whether a screenshot is sent with each claim. */
		boolean screenshots;
		/** The names of the items its tiles accept, in lower case. */
		List<String> items = Collections.emptyList();
		/** The names of the bosses its tiles track personal bests for, in lower case. */
		List<String> records = Collections.emptyList();
		/**
		 * The names a kill count line may give the bosses its tiles count from the
		 * hiscores, in lower case. Empty where this character's stats do not count.
		 */
		List<String> kills = Collections.emptyList();
		/**
		 * The tile parts that count play beyond drops (laps, raid clears, combat
		 * tasks, diaries, loot value, player kills, Last Man Standing kills).
		 * The plugin watches for a kind only while one of these asks for it.
		 */
		List<SeenTile> seen = Collections.emptyList();
		/** After how many minutes with nothing new a session of laps, tasks, loot or kills ends. */
		int sessionMinutes;
		/** Seconds between a claim's screenshot and its double take. Null when the event takes none. */
		Integer doubleTake;
		/** The UTC day {@code eventCode} is for, as {@code 2026-12-01}, where the code changes daily. Null otherwise. */
		String eventCodeDay;
		/**
		 * While a random event takes any single item worth enough, the least it
		 * must be worth in coins, by RuneLite's own price. Null otherwise.
		 */
		Long worth;
		/**
		 * What counts this character's experience right now, each by a name of
		 * its own: a tile that is out for its team, a random event that runs.
		 * When one more is listed, something has opened, and the character's
		 * experience is said again: only what it gains from then on counts
		 * toward what opened. Empty while nothing counts it.
		 */
		List<String> xpOpen = Collections.emptyList();
		/** When a shooting star that counts experience next lands, as ISO-8601. Null with none to come. */
		String xpOpensAt;

		List<String> items()
		{
			return items == null ? Collections.emptyList() : items;
		}

		List<String> records()
		{
			return records == null ? Collections.emptyList() : records;
		}

		List<String> kills()
		{
			return kills == null ? Collections.emptyList() : kills;
		}

		List<SeenTile> seen()
		{
			return seen == null ? Collections.emptyList() : seen;
		}

		List<String> xpOpen()
		{
			return xpOpen == null ? Collections.emptyList() : xpOpen;
		}

		boolean isLive()
		{
			return "live".equals(phase);
		}

		/** Whether this answer calls the bingo upcoming although its start has come. */
		boolean hasStartedSince(Instant now)
		{
			return "upcoming".equals(phase) && startsAt != null && !Countdown.parse(startsAt).isAfter(now);
		}

		/** Whether this answer says a shooting star is still to land although its time has come. */
		boolean hasOpenedSince(Instant now)
		{
			return xpOpensAt != null && !Countdown.parse(xpOpensAt).isAfter(now);
		}

		boolean isPlaying()
		{
			return isLive() && team != null;
		}
	}

	static final class Team
	{
		String name;
	}

	/** One tile part the plugin watches play for, and the tile it names in chat and in the panel. */
	static final class SeenTile
	{
		String tileId;
		/** The tile's name. */
		String tile;
		Measure measure;
	}

	/**
	 * What a tile part counts, as the board editor set it ({@code SeenMeasure}
	 * in the website's rules). Only the fields of its kind are set. Names are
	 * the game's own, as its chat writes them.
	 */
	static final class Measure
	{
		/** {@code laps}, {@code raid}, {@code combat_tasks}, {@code diary}, {@code loot}, {@code kills} or {@code lms}. */
		String kind;
		/** Laps: the course, or null for any course. */
		String course;
		/** Raid clears: the raid. */
		String raid;
		/** Raid clears: {@code player} or {@code party} when deaths stop a clear counting, otherwise null. */
		String deathless;
		/** Combat tasks: {@code tasks} or {@code points}. Loot: {@code total} or {@code single}. */
		String by;
		/** Combat tasks and diaries: the tier, as {@code Elite}. */
		String tier;
		/** Diaries: the area, or null for any area. */
		String area;
		/** Loot: what a drop must be worth, in gp, when {@code by} is {@code single}. */
		long each;
		/** Loot: where drops must come from, or null for anywhere. */
		String source;
		/** Loot: {@code ge} or {@code alch}. */
		String price;
		/** Loot: a drop worth this much or more gets a screenshot. */
		long shotsFrom;
		/** Player kills: {@code wilderness} or {@code anywhere}. */
		String where;
	}

	static final class OtherSignup
	{
		String bingo;
		String rsn;
	}

	static final class Notice
	{
		String message;
	}
}

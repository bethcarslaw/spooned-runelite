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

import java.util.Collections;
import java.util.List;

/**
 * Response of {@code POST /plugin/news}: notices for the paired account, such
 * as a mod's decision on a claim or a teammate completing a tile.
 * Deserialized by Gson, so field names are the wire format and absent fields
 * are null.
 */
final class News
{
	/** Sent back as {@code since} in the next request. */
	String cursor;
	List<Notice> notices;

	List<Notice> list()
	{
		return notices == null ? Collections.emptyList() : notices;
	}

	/** Which fields are set depends on {@code kind}. */
	static final class Notice
	{
		/**
		 * {@code claim_decided}, {@code team_tile}, {@code placed}, {@code signup_decided}, {@code your_pick},
		 * {@code tile_opened}, and for the spotlight: {@code team_line}, {@code team_board}, {@code lead},
		 * {@code last_hour}, {@code ended}, {@code gz} and {@code random_fired}.
		 */
		String kind;
		Named bingo;
		/** For {@code claim_decided}: {@code approved}, {@code rejected}, {@code needs_more} or {@code reversed}. */
		String verdict;
		/** For a {@code reversed} verdict: the verdict that was reversed. */
		String was;
		String claim;
		Named tile;
		Named team;
		/** The mod's message. */
		String reason;
		boolean completes;
		int points;
		/** For {@code team_tile}: the teammate who completed the tile. */
		String player;
		/** For {@code signup_decided}. */
		boolean accepted;
		/** For {@code team_line}: {@code row 1}, {@code column 3} or {@code a diagonal}. */
		String line;
		/** For {@code lead}: the team that had 1st place, and the team now 2nd. */
		Named from;
		Named second;
		/** For {@code lead}: how far ahead of 2nd the leader is. */
		int ahead;
		/** For {@code last_hour}: who leads and by how much, when the event shows it. */
		Leader leader;
		/** For {@code ended}: who finished first, when the event shows it. */
		Named first;
		/** For {@code ended}: hours after the end that claims are still taken. */
		int reviewHours;
		/** For {@code gz}: how many players said GZ. */
		int count;
		/** For {@code tile_opened}: the locked tiles an approval opened for the team. */
		List<Named> tiles;
		/** For {@code random_fired}: the random event that now runs. */
		RandomEvent random;
		/** For {@code random_fired}: {@code First three teams score +5, +3 and +1. 1 hour.} */
		String pays;
	}

	static final class RandomEvent
	{
		/** {@code Drill Demon}. */
		String name;
		/** {@code 25 Zulrah kills}. */
		String task;
		Plays.Picture picture;

		/** {@code Drill Demon: 25 Zulrah kills}. */
		String title()
		{
			return name + ": " + task;
		}
	}

	static final class Leader
	{
		Named team;
		int by;
	}

	/** The server sends more than these; nothing else is used. */
	static final class Named
	{
		String name;
		/** A team's number, which its colour goes by. Absent for anything else. */
		Integer number;
	}
}

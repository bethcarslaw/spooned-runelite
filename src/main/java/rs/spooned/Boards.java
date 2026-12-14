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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Response of {@code POST /plugin/board}: each bingo the character is on a
 * team in, with the team's board, the standings and the player's claims.
 * Deserialized by Gson, so field names are the wire format and absent fields
 * are null.
 */
final class Boards
{
	List<Board> boards;

	List<Board> list()
	{
		return boards == null ? Collections.emptyList() : boards;
	}

	/** Whether what the session says about a bingo has changed since {@code earlier}. */
	boolean settingsChangedSince(Boards earlier)
	{
		return !settings().equals(earlier.settings());
	}

	private Map<String, String> settings()
	{
		Map<String, String> settings = new HashMap<>();

		for (Board board : list())
		{
			settings.put(board.bingo.id, board.settings);
		}

		return settings;
	}

	static final class Board
	{
		Bingo bingo;
		Team team;
		TeamStanding standing;
		int columns;
		/** In board order. */
		List<Tile> tiles;
		/** Positions of the incomplete tiles, nearest to complete first. */
		List<Integer> todo;
		List<Standing> standings;
		List<String> records;
		List<RecordTarget> recordTargets;
		List<Claim> claims;
		/** The bingo hides other teams' boards, so only their scores are shown. */
		boolean othersHidden;
		/** Every player is a team of one. */
		boolean solo;
		/*
		 * What the event type's own first tab shows. At most one is set. All are
		 * null on a standard bingo, whose first tab is its board.
		 */
		Plays.Bounties bounties;
		Plays.Week week;
		Plays.Contracts contracts;
		Plays.Trail trail;
		Plays.Broadside broadside;
		/** What one pin can follow, in an event with one thing to follow. Null otherwise. */
		Plays.Followed followed;
		/** The random event running now. Null while none runs. */
		RandomEvent random;
		/** Changes whenever what the session says about this bingo does. */
		String settings;

		List<Tile> tiles()
		{
			return tiles == null ? Collections.emptyList() : tiles;
		}

		List<RecordTarget> recordTargets()
		{
			return recordTargets == null ? Collections.emptyList() : recordTargets;
		}

		/** Positions are 1-based. Returns null if out of range. */
		Tile tileAt(int position)
		{
			List<Tile> all = tiles();
			return position >= 1 && position <= all.size() ? all.get(position - 1) : null;
		}

		List<Integer> todo()
		{
			return todo == null ? Collections.emptyList() : todo;
		}

		List<Standing> standings()
		{
			return standings == null ? Collections.emptyList() : standings;
		}

		List<String> records()
		{
			return records == null ? Collections.emptyList() : records;
		}

		List<Claim> claims()
		{
			return claims == null ? Collections.emptyList() : claims;
		}
	}

	static final class Bingo
	{
		String id;
		String name;
		String hostSlug;
		String slug;
	}

	static final class Team
	{
		String name;
		int number;
		/** As {@code #4898ee}. */
		String color;
	}

	/** The player's team's standing, as text ready to display. */
	static final class TeamStanding
	{
		/** {@code 1st · 90}, or {@code 2nd} where {@code line} says how far along it is. Null with nothing to tell. */
		String rank;
		/** {@code 3 ahead of Sapphire Sharks · 15 of 25 tiles complete}. */
		String line;
		/** {@code 1st}, {@code joint 2nd}. Null when other teams' scores are hidden. */
		String place;
		Integer points;
		/** {@code 3 ahead of Sapphire Sharks}. Null when {@code place} is. */
		String gap;
	}

	static final class Tile
	{
		String id;
		int position;
		String name;
		/** One-line summary of the tile's requirements. */
		String rule;
		/** Display text: {@code 3 pts}, {@code 1 each}, {@code up to 6 pts}. */
		String points;
		/** {@code not_started}, {@code in_progress} or {@code complete}. */
		String state;
		double fraction;
		/** Display text such as {@code 2/5}. */
		String progress;
		/** The number of the team's claims on this tile that are pending review. */
		int waiting;
		/** The website names of the teammates hunting it, the player among them when {@code youHunt}. */
		List<String> hunters;
		/** The player has said they are hunting it. */
		boolean youHunt;
		/** The starting screenshot the tile asks this player for, or null where it asks for none. */
		Start start;
		/** The line from how the tile is contested or timed, or null for none. */
		Mark mark;
		/** Null for a tile the player cannot see yet. */
		Plays.Picture picture;
		/** What opens the tile, or null where it is open. */
		Plays.Lock lock;
		/** On a Broadside, where the tile is, such as {@code D3}. Null otherwise. */
		String square;
		/** On a Broadside, where the shot it fired landed. Null until it is complete. */
		Plays.Shot shot;

		boolean isComplete()
		{
			return "complete".equals(state);
		}
	}

	/**
	 * What the bingo's rules say about a tile for this team, written by the
	 * website: {@code Sapphire took it}, {@code Took it first +3},
	 * {@code 3 pts in 2h 14m}, {@code Gone in 1h}. The panel only shows it.
	 */
	static final class Mark
	{
		/** {@code taken}, {@code placed}, {@code open}, {@code degrading}, {@code star}, {@code landing} or {@code gone}. */
		String kind;
		String text;
		/** The colour of the team that took it, as {@code #4898ee}; null otherwise. */
		String color;

		boolean isTaken()
		{
			return "taken".equals(kind);
		}

		boolean isStarOut()
		{
			return "star".equals(kind);
		}
	}

	/**
	 * A screenshot from before the tile is started, such as a bank with
	 * nothing stockpiled, which the tile asks for so a mod can compare it
	 * with the claims.
	 */
	static final class Start
	{
		/** What it should show, in the organizer's words. Empty where they wrote nothing. */
		String shows;
		/** One from anyone on the team counts for everyone. */
		boolean forTeam;
		/** The tile takes no claim from this player until there is one. */
		boolean refuse;
		/** When the one that counts was added, or null while there is none. */
		String added;

		boolean isAdded()
		{
			return added != null;
		}
	}

	static final class Standing
	{
		Team team;
		/** Null when the bingo hides this team's score. */
		Integer points;
		/** The score in the event's own terms: {@code 42}, {@code 12/17}, {@code +97}. Null when {@code points} is. */
		String score;
		/** What the team is on or has done: {@code Clue 12 · Oathplate}. Null for nothing to add. */
		String line;
		/** It has won, or finished the trail. */
		boolean winner;
		/** 1-based. Teams level on points share a place. Null when the score is hidden. */
		Integer place;
		/**
		 * Places moved since a day ago, up positive, as the site counts them. Null
		 * within a day of the start, or when places are not told.
		 */
		Integer moved;
		boolean yours;
	}

	/**
	 * One of the player's claims, or a big drop they shared, which is listed
	 * with the claims but is not one: it has no tile, only a note.
	 */
	static final class Claim
	{
		String claim;
		/** Empty for a shared big drop. */
		String tileId;
		/** The tile's name. Empty for a shared big drop. */
		String tile;
		/**
		 * {@code pending}, {@code needs_info}, {@code approved}, {@code rejected},
		 * {@code appealed} (rejected, then appealed, and waiting for a different
		 * mod) or {@code shared} (a big drop).
		 */
		String status;
		/** The mod's message, on a rejection, an appealed rejection or a request for more information. */
		String reason;
		/** Until when a rejected claim can be appealed on the website, as ISO-8601. Null when it cannot. */
		String appealUntil;
		/** For a shared big drop, in place of a tile: {@code Big drop · 1.6M · not a claim}. Null for a claim. */
		String note;
		String at;
	}

	/**
	 * A random event: a short task that any bingo, trail or Broadside can have
	 * run beside its tiles for a bonus. The words are the website's.
	 */
	static final class RandomEvent
	{
		String id;
		Plays.Picture picture;
		/** {@code Drill Demon}. */
		String name;
		/** {@code 25 Zulrah kills}. */
		String task;
		/** When its time is up, as ISO-8601. */
		String endsAt;
		/** How far the player's team is, from 0 to 1. */
		double share;
		/** {@code 17/25}. Empty for a task that a mod judges. */
		String progress;
		/** {@code 2nd place pays +3}, or {@code Finished 1st +5}. */
		String pays;
		/** What finishing now would pay: {@code +3}. Empty once the team has finished. */
		String worth;
		/** The task in fewer words, for the pinned box: {@code Zulrah kills}. */
		String pin;
		/** The last other team to finish. Null while none has. */
		Finish last;
		/** The player's team has finished it. */
		boolean finished;
		/** A claim that would finish it waits for a mod. */
		boolean waiting;
		/** The id of the tile it asks for, or of its own task, which players can say they are hunting. */
		String tile;
		/** The player has said they are hunting it. */
		boolean hunting;

		boolean hasProgress()
		{
			return progress != null && !progress.isEmpty();
		}

		/** As the tile that the website's "I'm hunting this" is said of. */
		Tile asTile()
		{
			Tile hunted = new Tile();
			hunted.id = tile;
			hunted.name = name;
			return hunted;
		}
	}

	/** A team finishing a random event. */
	static final class Finish
	{
		/** {@code Sapphire finished 1st}. */
		String text;
		/** The team's colour, as {@code #4898ee}. Null where the team is not told. */
		String color;
		/** As ISO-8601. */
		String at;
	}

	/**
	 * The slowest kill time at a boss that still counts for the team. A boss a
	 * record tile names but that is not listed has nothing left to win.
	 */
	static final class RecordTarget
	{
		/** In lower case. */
		String boss;
		/** In hundredths of a second. Null when any time counts. */
		Integer maxTime;
	}
}

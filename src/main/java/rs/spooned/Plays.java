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
 * What each event type's own tab shows, as parts of a {@link Boards.Board}.
 * The website works all of it out and writes the words, and the panel only
 * draws them. Deserialized by Gson, so field names are the wire format.
 */
final class Plays
{
	private Plays()
	{
	}

	private static <T> List<T> orEmpty(List<T> list)
	{
		return list == null ? Collections.emptyList() : list;
	}

	/** One of the game's own pictures: an item, or a skill's icon. */
	static final class Picture
	{
		/** The item's id in the game. Null for a skill. */
		Integer item;
		/** How many of the item: the game draws a larger heap for more coins. */
		int quantity;
		/** The skill's name in lower case. Null for an item. */
		String skill;

		static Picture ofItem(int item)
		{
			Picture picture = new Picture();
			picture.item = item;
			picture.quantity = 1;
			return picture;
		}
	}

	/** What opens a tile that is still locked for the team. */
	static final class Lock
	{
		/** The positions of the tiles that open it. */
		List<Integer> keys;
		/** {@code Opens once Dagannoth rings and Zulrah are complete.} */
		String text;
		/** {@code 1 of 2 complete. Zulrah has a claim waiting for a mod.} */
		String note;

		List<Integer> keys()
		{
			return orEmpty(keys);
		}
	}

	/** On a Broadside, where the shot that a complete tile fired landed. */
	static final class Shot
	{
		/** The colour of each team it hit. Empty for a splash. */
		List<String> hit;
		/** {@code Hit Sapphire. Splash in Emerald's waters.} */
		String text;

		List<String> hit()
		{
			return orEmpty(hit);
		}
	}

	/** A Bounty Hunter: the wanted list as the team stands on it. */
	static final class Bounties
	{
		/** The position of the bounty shown until the player opens another. Null once the team is past them all. */
		Integer current;
		/** {@code 1 skip left}. Null in an event with no skips. */
		String skips;
		/** How a race is won. Null where points decide. */
		String note;
		/** {@code Ruby finished the list 3h ago.} Null until the team has. */
		String finished;
		/** In list order, as the board's tiles are. */
		List<Bounty> list;

		List<Bounty> list()
		{
			return orEmpty(list);
		}
	}

	static final class Bounty
	{
		/** {@code collected}, {@code skipped}, {@code current}, {@code open} or {@code ahead}. */
		String status;
		boolean mostWanted;
		/** {@code Your bounty · 3 of 8}. */
		String eyebrow;
		/** {@code 8/20 kills}. Empty for one the player cannot see yet. */
		String progress;
		/** {@code Pays you 10 pts}. Null in a race, which has no points. */
		String pays;
		/** What is under the picture on its poster: {@code 8/20}, {@code 6th +10}, {@code 50 pts}. */
		String foot;
		/** What each place is paid, at most three of them. */
		List<PayStep> ladder;
		/** Null for a bounty with none. */
		Trophy trophy;

		List<PayStep> ladder()
		{
			return orEmpty(ladder);
		}

		boolean isCollected()
		{
			return "collected".equals(status);
		}

		boolean isSkipped()
		{
			return "skipped".equals(status);
		}

		/** The one the team is on, where bounties are collected in order. */
		boolean isCurrent()
		{
			return "current".equals(status);
		}

		/** One of several the team can collect now, where bounties are collected in any order. */
		boolean isOpen()
		{
			return "open".equals(status);
		}
	}

	static final class PayStep
	{
		/** {@code 1st Olive}, {@code You: 6th}, {@code 3rd on}. */
		String who;
		String pays;
		/** Another team has this place already. */
		boolean taken;
		/** The place the team would get now. */
		boolean yours;
	}

	static final class Trophy
	{
		/** {@code Trophy: Kq head}. */
		String name;
		/** {@code +50 pts}. */
		String pays;
		/** {@code Open until the event ends}. */
		String note;
		Picture picture;
	}

	/** A Skill or Boss of the Week, for one player. */
	static final class Week
	{
		Picture picture;
		/** {@code Boss of the Week}. */
		String eyebrow;
		String name;
		/** {@code +97}. Null for a player not in the standings. */
		String gain;
		/** {@code kills gained}. */
		String unit;
		/** {@code 3rd}. Null where other players' gains are hidden. */
		String place;
		/** {@code of 12 players}. Null when {@code place} is. */
		String of;
		/** {@code 22 more kills to pass Wren}. Null when {@code place} is. */
		String chase;
		/** From 0 to 1, how close the player is to the one they are chasing. */
		double chaseShare;
		/** {@code Counted at your next logout. Last read 3h ago.} */
		String read;
		/** Best first. Null for an event without teams, and where the other teams are hidden. */
		List<RaceRow> teams;
		/** {@code Average per team}. Null when {@code teams} is. */
		String decider;
		/** The heading over {@code players}: {@code The race}, {@code Players}, {@code Your team}. */
		String race;
		/** {@code Bars against 1st}. Null where the player in 1st is hidden. */
		String scale;
		/** The leader and the players around this one. */
		List<RaceRow> players;

		List<RaceRow> players()
		{
			return orEmpty(players);
		}
	}

	static final class RaceRow
	{
		/** {@code 3}. Empty where places are hidden. */
		String place;
		String name;
		/** As {@code #4898ee}. */
		String color;
		/** {@code 476k}. */
		String amount;
		/** From 0 to 1, against the leader. */
		double share;
		boolean yours;
	}

	/** A Contracts event: what is open, what comes next, and a mark for every contract. */
	static final class Contracts
	{
		/** The one that closes first is first. */
		List<Contract> open;
		/** Null when no more are to come. */
		Next next;
		/** {@code 7 closed · 15 to come}. */
		String counts;
		/** {@code missed}, {@code finished}, {@code open}, {@code open_finished} or {@code to_come}, for each in turn. */
		List<String> all;

		List<Contract> open()
		{
			return orEmpty(open);
		}

		List<String> all()
		{
			return orEmpty(all);
		}
	}

	static final class Contract
	{
		/** The position of its tile. */
		int tile;
		/** {@code 9h 58m}. */
		String left;
		/** From 0 to 1, how much of its time is left. */
		double share;
		/** {@code 2 pts}: what finishing it now would score, or what it scored. */
		String worth;
		boolean finished;
		/** The places that pay a bonus. */
		List<ContractPlace> places;
		/** {@code 2 finished so far}, where no place pays a bonus. Null otherwise. */
		String note;

		List<ContractPlace> places()
		{
			return orEmpty(places);
		}
	}

	static final class ContractPlace
	{
		/** {@code 1st Kestrel}, {@code 2nd +1}. */
		String text;
		/** The colour of the team that has it, as {@code #4898ee}. Null while nobody does. */
		String color;
		/** The place the team would get now. */
		boolean next;
	}

	static final class Next
	{
		/** {@code Next contract in 9h 58m}. */
		String title;
		/** {@code When KQ D Chain closes}. Null when there is nothing to add. */
		String text;
	}

	/** A Treasure Trail, with or without dice: the path along the team's own route. */
	static final class Trail
	{
		/** {@code Clue 9 of 17}. */
		String eyebrow;
		/** The square the team is on, counted from 1. One past the last at the casket. */
		int number;
		/** The position of that square's tile. Null at a fork and at the casket. */
		Integer tile;
		/** {@code Next: Dust / Kit}. Null on a trail with dice. */
		String next;
		/** The routes to pick from while the team waits at a fork. Null otherwise. */
		List<Route> fork;
		/** {@code Ruby finished 2nd, 3h ago.} Null until the team has. */
		String finished;
		/** {@code Wilderness route}. Null on a trail that has not forked. */
		String route;
		List<Square> squares;
		/** The number of the first square after each fork. */
		List<Integer> forks;
		/** Where each team stands, the player's own last. */
		List<Marker> markers;
		/** The team's next roll. Null on a trail without dice, and at the casket. */
		Roll roll;
		/**
		 * On a trail whose clues are in groups, every group from the last to the
		 * first, in place of the squares, forks and markers. Empty on any other.
		 */
		List<Group> groups;

		List<Group> groups()
		{
			return orEmpty(groups);
		}

		List<Square> squares()
		{
			return orEmpty(squares);
		}

		List<Integer> forks()
		{
			return orEmpty(forks);
		}

		List<Marker> markers()
		{
			return orEmpty(markers);
		}
	}

	/** Clues that a team completes in any order. */
	static final class Group
	{
		/** {@code Group 3 of 4}. */
		String eyebrow;
		String name;
		/** {@code Complete any clue, then roll. 6 squares to Elite.} */
		String text;
		/** What the organizer had its ground look like, such as {@code desert}. Null for plain. */
		String look;
		/** The player's team is in it. */
		boolean here;
		/** The teams in it, the player's own last. */
		List<GroupTeam> teams;
		List<GroupClue> clues;

		List<GroupTeam> teams()
		{
			return orEmpty(teams);
		}

		List<GroupClue> clues()
		{
			return orEmpty(clues);
		}
	}

	static final class GroupTeam
	{
		String name;
		/** As {@code #4898ee}. */
		String color;
	}

	static final class GroupClue
	{
		/** The number of its square. Null on a trail without dice, which has none. */
		Integer number;
		/** The position of its tile. */
		int tile;
		/** {@code done}, {@code open}, {@code closed} or {@code ahead}. */
		String state;
		/** How many dice the team rolls for completing it. 0 on a trail without dice. */
		int dice;
		/** The teams standing on its square, the player's own last. */
		List<GroupTeam> teams;

		List<GroupTeam> teams()
		{
			return orEmpty(teams);
		}

		boolean isDone()
		{
			return "done".equals(state);
		}

		boolean isOpen()
		{
			return "open".equals(state);
		}

		/** The team has left its group. */
		boolean isClosed()
		{
			return "closed".equals(state);
		}
	}

	static final class Route
	{
		String name;
		/** {@code 4 clues, first Hill Giant Club}. */
		String text;
	}

	static final class Square
	{
		int number;
		/** {@code Clue 12 of 17}. */
		String eyebrow;
		/** The position of its tile. Null past a fork where no route is picked. */
		Integer tile;
		/** {@code done}, {@code current}, {@code passed} or {@code ahead}. */
		String state;
		/** The square that a ladder or a trapdoor on it leads to. Null for neither. */
		Integer jump;

		boolean isDone()
		{
			return "done".equals(state);
		}

		boolean isCurrent()
		{
			return "current".equals(state);
		}

		/** The team went past it without doing it. */
		boolean isPassed()
		{
			return "passed".equals(state);
		}
	}

	static final class Marker
	{
		String name;
		/** As {@code #4898ee}. */
		String color;
		/** As {@link Trail#number}. */
		int number;
		/** Waiting at the fork before that square. */
		boolean atFork;
	}

	static final class Roll
	{
		/** {@code Last roll: 4}. Null before the first. */
		String last;
		List<Face> faces;
		/** {@code Roll a 4 to finish.} Null while no roll can. */
		String note;

		List<Face> faces()
		{
			return orEmpty(faces);
		}
	}

	static final class Face
	{
		int roll;
		/** The square it lands on. Null for the casket. */
		Integer to;
		/** {@code step}, {@code up}, {@code down}, {@code bounce}, {@code group} (the next group) or {@code finish}. */
		String kind;
	}

	/** A Broadside's waters. */
	static final class Broadside
	{
		/** What completing a tile does, for the card of one not complete yet. */
		String fires;
		/** The team's own waters first. */
		List<Waters> waters;

		List<Waters> waters()
		{
			return orEmpty(waters);
		}
	}

	static final class Waters
	{
		String name;
		/** As {@code #4898ee}. */
		String color;
		boolean yours;
		/** Where shots landed. */
		List<WaterMark> marks;
		/** Every ship of the team's own, and the sunk ones of a rival. */
		List<Ship> ships;
		/** {@code 2 of 3 ships afloat}. */
		String text;

		List<WaterMark> marks()
		{
			return orEmpty(marks);
		}

		List<Ship> ships()
		{
			return orEmpty(ships);
		}
	}

	static final class WaterMark
	{
		/** Counted from 0, row by row. */
		int square;
		/** False for a splash. */
		boolean hit;
	}

	static final class Ship
	{
		/** In a line, counted as {@link WaterMark#square} is. */
		List<Integer> squares;
		boolean sunk;
	}

	/**
	 * What one pin keeps on the game screen as the team moves on: the bounty
	 * or the clue it is on, or the player's week.
	 */
	static final class Followed
	{
		/** The link that pins it: {@code Pin my clue}. */
		String pin;
		/** Shown in place of the team's name. Null to show the team. */
		String title;
		/** {@code 2nd · 9/17}. Null with no place to tell. */
		String rank;
		/** {@code 9. CA Points}, {@code 22 more kills to pass Wren}. */
		String text;
		/** Null for none. */
		String points;
		/** {@code 40/69}. Null for none. */
		String progress;
		double fraction;
		/** How many of the team's claims on it are waiting for a mod. */
		int waiting;
	}
}

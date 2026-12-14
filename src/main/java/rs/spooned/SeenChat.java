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

import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses the game's lines about laps, raid clears, combat tasks and diaries.
 * Lines are passed in with their tags removed, and a parser returns null for
 * a line it does not match.
 *
 * The wording is as RuneLite's own plugins read it, or the Dink plugin where
 * RuneLite's read none of it, and every pattern says which. They are all kept
 * here, so a line the game words differently is fixed in one place.
 */
final class SeenChat
{
	static final String CHAMBERS = "Chambers of Xeric";
	static final String THEATRE = "Theatre of Blood";
	static final String TOMBS = "Tombs of Amascut";

	/** The combat achievement tiers, easiest first. A task's points are its tier's place in this list, plus one. */
	static final List<String> COMBAT_TIERS = Arrays.asList("Easy", "Medium", "Hard", "Elite", "Master", "Grandmaster");

	static final List<String> DIARY_TIERS = Arrays.asList("Easy", "Medium", "Hard", "Elite");

	/** The diary areas as the website names them, so a line's area can be written the same way. */
	static final List<String> DIARY_AREAS = Arrays.asList("Ardougne", "Desert", "Falador", "Fremennik", "Kandarin",
		"Karamja", "Kourend & Kebos", "Lumbridge & Draynor", "Morytania", "Varrock", "Western Provinces", "Wilderness");

	private static final String TIME = "(?<time>[0-9]+(?::[0-9]+)*(?:\\.[0-9]+)?)";

	// "Your Ardougne Rooftop lap count is: 1,216." The count is highlighted in the game. The lap
	// part of ChatCommandsPlugin's kill count pattern.
	private static final Pattern LAP = Pattern.compile("^Your (?<course>.+?) lap count is: ?(?<count>[0-9,]+)");

	// Chambers of Xeric says this in the friends chat, with the team size and duration after a
	// line break: "...complete! Team size: 3 players Duration: 25:30.60 Personal best: 24:10.20".
	// From ChatCommandsPlugin's RAIDS_DURATION_PATTERN.
	private static final String COX_COMPLETE = "Congratulations - your raid is complete!";
	private static final Pattern COX_DURATION = Pattern.compile("Duration: " + TIME);

	// The Theatre's final wave line ends with its challenge time ("Theatre of Blood completion
	// time: 21:33.60"), the time players compare. Its total time, with the time between rooms,
	// comes in a line of its own. From ChatCommandsPlugin and Dink's tests. Either may name the
	// raid with its mode (": Hard Mode").
	private static final Pattern TOB_CHALLENGE = Pattern.compile(
		"Theatre of Blood(?:: [A-Za-z]+ Mode)? completion time: " + TIME);
	private static final Pattern TOB_TOTAL = Pattern.compile(
		"Theatre of Blood(?:: [A-Za-z]+ Mode)? total completion time: " + TIME);

	// The Tombs' whole raid, as Dink's tests write it ("Tombs of Amascut: Expert Mode total
	// completion time: 27:30 (new personal best)").
	private static final Pattern TOA_TOTAL = Pattern.compile(
		"Tombs of Amascut(?:: [A-Za-z]+ Mode)? total completion time: " + TIME);

	// "CA_ID:398|Congratulations, you've completed an easy combat task: Into the Den of Giants (1
	// point)." From Dink's combat task notifier, which also takes the points off the end; a line
	// without them, or without the task's id, is read too. The popup says the same and is not read.
	private static final Pattern COMBAT_TASK = Pattern.compile(
		"(?:CA_ID:(?<id>[0-9]{1,9})\\|)?Congratulations, you've completed an? (?<tier>[A-Za-z]+) combat task: (?<task>.+?)"
			+ "(?: \\((?<points>[0-9]+) points?\\))?\\.?$");

	// "Congratulations! You have completed all of the hard tasks in the Varrock area. Speak to Toby
	// to claim your reward." From Dink's diary notifier. It comes in a message box, not the chat.
	private static final Pattern DIARY = Pattern.compile(
		"Congratulations! You have completed all of the (?<tier>[A-Za-z]+) tasks in the (?<area>.+?) area");

	private SeenChat()
	{
	}

	/** A lap, and the game's lap count for the course after it. */
	static final class Lap
	{
		final String course;
		final int count;

		Lap(String course, int count)
		{
			this.course = course;
			this.count = count;
		}
	}

	/** A line that ends a raid, or that holds the Theatre's challenge time. */
	static final class RaidLine
	{
		final String raid;
		/** In hundredths of a second. Null when the line has no time. */
		final Integer time;
		/** The Theatre's challenge time, which its total time follows in another line. */
		final boolean challenge;

		RaidLine(String raid, Integer time, boolean challenge)
		{
			this.raid = raid;
			this.time = time;
			this.challenge = challenge;
		}
	}

	static final class CombatTask
	{
		/** The game's number for the task, or null when the line did not say. */
		final Integer id;
		final String name;
		/** As the website writes it: {@code Elite}. */
		final String tier;
		final int points;

		CombatTask(Integer id, String name, String tier, int points)
		{
			this.id = id;
			this.name = name;
			this.tier = tier;
			this.points = points;
		}
	}

	static final class Diary
	{
		/** As the website writes it: {@code Lumbridge & Draynor}. */
		final String area;
		/** As the website writes it: {@code Hard}. */
		final String tier;

		Diary(String area, String tier)
		{
			this.area = area;
			this.tier = tier;
		}
	}

	static Lap lap(String message)
	{
		Matcher matcher = LAP.matcher(message);

		if (!matcher.find())
		{
			return null;
		}

		try
		{
			return new Lap(matcher.group("course").trim(), Integer.parseInt(matcher.group("count").replace(",", "")));
		}
		catch (NumberFormatException e)
		{
			// A count too long for an int is not one the game wrote
			return null;
		}
	}

	static RaidLine raid(String message)
	{
		if (message.contains(COX_COMPLETE))
		{
			Matcher duration = COX_DURATION.matcher(message);
			return new RaidLine(CHAMBERS, duration.find() ? GameChat.hundredths(duration.group("time")) : null, false);
		}

		// The total first: its line also has "completion time:" in it.
		Matcher total = TOB_TOTAL.matcher(message);

		if (total.find())
		{
			return new RaidLine(THEATRE, GameChat.hundredths(total.group("time")), false);
		}

		Matcher challenge = TOB_CHALLENGE.matcher(message);

		if (challenge.find())
		{
			return new RaidLine(THEATRE, GameChat.hundredths(challenge.group("time")), true);
		}

		Matcher tombs = TOA_TOTAL.matcher(message);

		if (tombs.find())
		{
			return new RaidLine(TOMBS, GameChat.hundredths(tombs.group("time")), false);
		}

		return null;
	}

	static CombatTask combatTask(String message)
	{
		Matcher matcher = COMBAT_TASK.matcher(message);

		if (!matcher.find())
		{
			return null;
		}

		String tier = tierOf(matcher.group("tier"), COMBAT_TIERS);

		if (tier == null)
		{
			return null;
		}

		String id = matcher.group("id");
		String points = matcher.group("points");
		return new CombatTask(id == null ? null : Integer.valueOf(id), matcher.group("task").trim(), tier,
			points == null ? COMBAT_TIERS.indexOf(tier) + 1 : Integer.parseInt(points));
	}

	static Diary diary(String message)
	{
		Matcher matcher = DIARY.matcher(message);

		if (!matcher.find())
		{
			return null;
		}

		String tier = tierOf(matcher.group("tier"), DIARY_TIERS);
		return tier == null ? null : new Diary(diaryArea(matcher.group("area").trim()), tier);
	}

	/**
	 * The website's name for an area the game names, which can be shorter or
	 * longer: the game writes "Western Province". The game's own words where
	 * no area is like it.
	 */
	static String diaryArea(String area)
	{
		String key = areaKey(area);

		for (String known : DIARY_AREAS)
		{
			if (areaKey(known).contains(key) || key.contains(areaKey(known)))
			{
				return known;
			}
		}

		return area;
	}

	// "Kourend and Kebos" and "Kourend & Kebos" are the same area.
	private static String areaKey(String area)
	{
		return SeenWatch.nameKey(area.replace(" and ", " & "));
	}

	private static String tierOf(String word, List<String> tiers)
	{
		for (String tier : tiers)
		{
			if (tier.equalsIgnoreCase(word))
			{
				return tier;
			}
		}

		return null;
	}
}

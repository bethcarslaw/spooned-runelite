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

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/**
 * The words for play beyond drops: the chat lines the plugin says about it,
 * and the panel's box for a session in progress.
 */
final class SeenLines
{
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

	private SeenLines()
	{
	}

	/** "Counting Ardougne Rooftop laps for Rooftop Run. One claim is submitted when you stop." */
	static String started(SeenKind kind, String course, List<String> tiles)
	{
		return "Counting " + counted(kind, course) + " for " + names(tiles) + ". One claim is submitted when you stop.";
	}

	private static String counted(SeenKind kind, String course)
	{
		switch (kind)
		{
			case LAPS:
				return course == null ? "laps" : course + " laps";
			case COMBAT_TASKS:
				return "combat tasks";
			case LOOT:
				return "loot";
			case KILLS:
				return "player kills";
			default:
				return "Last Man Standing kills";
		}
	}

	/** "You died, so this Theatre of Blood clear does not count for Clean Raid." The website says the same. */
	static String died(String raid, String tile)
	{
		return "You died, so this " + raid + " clear does not count for " + tile + ".";
	}

	/** "Winter Bingo's event code is now QJ4-7HT, for 1 Dec." */
	static String codeChanged(String event, String code, String day)
	{
		return event + "'s event code is now " + code + ", for " + dayWords(day) + ".";
	}

	/** {@code 2026-12-01} as "1 Dec", or as it came if it is not a day. */
	static String dayWords(String day)
	{
		try
		{
			return DAY.format(LocalDate.parse(day));
		}
		catch (DateTimeParseException e)
		{
			return day;
		}
	}

	/**
	 * A record in a few words, for the panel's list and a line about a claim
	 * that was not submitted: "12 Ardougne Rooftop laps", "Theatre of Blood
	 * clear", "Varrock Hard diary".
	 */
	static String label(SeenRecords.Record record)
	{
		if (record instanceof SeenRecords.Laps)
		{
			SeenRecords.Laps laps = (SeenRecords.Laps) record;
			return many(laps.laps, laps.course + " lap");
		}

		if (record instanceof SeenRecords.Raid)
		{
			return ((SeenRecords.Raid) record).raid + " clear";
		}

		if (record instanceof SeenRecords.CombatTasks)
		{
			return many(((SeenRecords.CombatTasks) record).tasks.size(), "combat task");
		}

		if (record instanceof SeenRecords.Diary)
		{
			SeenRecords.Diary diary = (SeenRecords.Diary) record;
			return diary.area + " " + diary.tier + " diary";
		}

		if (record instanceof SeenRecords.Loot)
		{
			return "Loot from " + many(((SeenRecords.Loot) record).drops.size(), "drop");
		}

		SeenRecords.Kills kills = (SeenRecords.Kills) record;
		return many(kills.kills.size(), SeenKind.LMS.wire.equals(kills.kind) ? "Last Man Standing kill" : "player kill");
	}

	/** The orange title of a session's box under a tile: "This session: 7 laps". */
	static String sessionTitle(String counted)
	{
		return "This session: " + counted;
	}

	/**
	 * What a session has done so far for one tile, as the tile counts it: "7
	 * laps", "2 combat tasks", "9 points", "4.2m of loot", "2 drops over 1m",
	 * "3 player kills". Only the plugin's count: the website decides.
	 */
	static String counted(PlaySession session, SeenWatch.Tile tile)
	{
		Session.Measure measure = tile.measure;

		switch (session.kind)
		{
			case LAPS:
				return many(session.count(), "lap");
			case COMBAT_TASKS:
				int points = 0;
				int tasks = 0;

				for (SeenRecords.Task task : session.tasks())
				{
					points += task.points;
					tasks += SeenChat.COMBAT_TIERS.indexOf(task.tier) >= SeenChat.COMBAT_TIERS.indexOf(measure.tier) ? 1 : 0;
				}

				return "points".equals(measure.by) ? many(points, "point") : many(tasks, "combat task");
			case LOOT:
				List<List<SeenRecords.PricedItem>> drops = session.dropItems();
				List<String> sources = session.dropSources();
				long total = 0;
				int big = 0;

				for (int index = 0; index < drops.size(); index++)
				{
					if (measure.source == null || SeenWatch.sameName(measure.source, sources.get(index)))
					{
						long value = SeenWatch.value(drops.get(index), measure.price);
						total += value;
						big += value >= measure.each ? 1 : 0;
					}
				}

				return "single".equals(measure.by)
					? many(big, "drop") + " over " + shortGp(measure.each)
					: shortGp(total) + " of loot";
			case KILLS:
				int kills = 0;

				for (SeenRecords.Kill kill : session.kills())
				{
					kills += kill.wilderness || !"wilderness".equals(measure.where) ? 1 : 0;
				}

				return many(kills, "player kill");
			default:
				return many(session.count(), "Last Man Standing kill");
		}
	}

	/**
	 * The line under it: "Since 19:58. Submitted as one claim when you log
	 * out, hop worlds or run no lap for 10 minutes."
	 */
	static String sessionNote(String since, SeenKind kind, int minutes)
	{
		return "Since " + since + ". Submitted as one claim when you log out, hop worlds or " + stop(kind)
			+ " for " + many(minutes, "minute") + ".";
	}

	private static String stop(SeenKind kind)
	{
		switch (kind)
		{
			case LAPS:
				return "run no lap";
			case COMBAT_TASKS:
				return "complete no combat task";
			case LOOT:
				return "get no loot";
			case KILLS:
				return "kill no player";
			default:
				return "get no Last Man Standing kill";
		}
	}

	/** "Rooftop Run", "Rooftop Run and Laps", "Rooftop Run, Laps and Agility". */
	static String names(List<String> names)
	{
		if (names.size() <= 1)
		{
			return names.isEmpty() ? "" : names.get(0);
		}

		return String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
	}

	/** "1 lap", "1,216 laps". */
	static String many(long amount, String one)
	{
		return NumberFormat.getIntegerInstance(Locale.UK).format(amount) + " " + (amount == 1 ? one : one + "s");
	}

	/** An amount of gp as the website shortens it: "50m", "31.4m", "250k", "900". */
	static String shortGp(long amount)
	{
		if (amount >= 1_000_000_000)
		{
			long hundredths = amount / 10_000_000;
			String fraction = String.format(Locale.ROOT, "%02d", hundredths % 100).replaceAll("0+$", "");
			return hundredths / 100 + (fraction.isEmpty() ? "" : "." + fraction) + "b";
		}

		if (amount >= 1_000_000)
		{
			long tenths = amount / 100_000;
			return tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + "m";
		}

		return amount >= 1000 ? amount / 1000 + "k" : String.valueOf(amount);
	}
}

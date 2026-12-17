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
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Decides which events are sent, from the last {@link Session}. An item,
 * boss, kill count or logout is only sent if a running bingo the character
 * plays in uses it.
 */
final class Watch
{
	/** Not paired, not logged in, or not playing in a running bingo. */
	static final Watch NONE = new Watch(Collections.emptyList());

	private final List<Session.Bingo> playing;

	private final Set<String> items = new HashSet<>();
	private final Set<String> bosses = new HashSet<>();
	// Bosses whose kill count lines are sent, for the bingos where the character's stats count
	private final Set<String> killCounts = new HashSet<>();
	// The least an item is worth to count for a random event that takes any such drop, or null with none running
	private Long worth;
	private boolean proofWorth;
	// For the bingos that want a screenshot with each claim
	private final Set<String> proofItems = new HashSet<>();
	private final Set<String> proofBosses = new HashSet<>();
	private final SeenWatch seen;

	private Watch(List<Session.Bingo> playing)
	{
		this.playing = playing;
		this.seen = SeenWatch.of(playing);

		for (Session.Bingo bingo : playing)
		{
			if (bingo.stats)
			{
				bingo.kills().forEach(boss -> killCounts.add(Names.boss(boss)));
			}

			if (bingo.claims)
			{
				bingo.items().forEach(item -> items.add(Names.plain(item)));
				bingo.records().forEach(boss -> bosses.add(Names.boss(boss)));

				if (bingo.worth != null)
				{
					worth = worth == null ? bingo.worth : Math.min(worth, bingo.worth);
					proofWorth |= bingo.screenshots;
				}

				if (bingo.screenshots)
				{
					bingo.items().forEach(item -> proofItems.add(Names.plain(item)));
					bingo.records().forEach(boss -> proofBosses.add(Names.boss(boss)));
				}
			}
		}
	}

	static Watch of(Session session)
	{
		List<Session.Bingo> playing = new ArrayList<>();

		for (Session.Bingo bingo : session.bingos())
		{
			if (bingo.isPlaying())
			{
				playing.add(bingo);
			}
		}

		return playing.isEmpty() ? NONE : new Watch(playing);
	}

	/** Whether a bingo counts stats from the hiscores: then logins and logouts ask for reads. */
	boolean readsStats()
	{
		return !countingStats().isEmpty();
	}

	/**
	 * The bingos that count this character's stats from the hiscores, by id,
	 * and with each what in it counts experience right now. Whatever was not
	 * in the set before is told the character's experience: a bingo that has
	 * begun to count its stats, or something in one that has opened.
	 */
	Set<String> countingStats()
	{
		Set<String> counting = new HashSet<>();

		for (Session.Bingo bingo : playing)
		{
			if (bingo.stats)
			{
				counting.add(bingo.id);
				bingo.xpOpen().forEach(open -> counting.add(bingo.id + " " + open));
			}
		}

		return counting;
	}

	boolean wantsItem(String itemName)
	{
		return items.contains(Names.plain(itemName));
	}

	/** Whether items are priced at all: only while a random event takes any drop worth enough. */
	boolean pricesDrops()
	{
		return worth != null;
	}

	/** Whether one item of this price counts for such a random event. */
	boolean isWorthClaiming(long price)
	{
		return worth != null && price >= worth;
	}

	boolean wantsScreenshotOfWorth()
	{
		return proofWorth;
	}

	boolean wantsBoss(String boss)
	{
		return bosses.contains(Names.boss(boss));
	}

	/**
	 * Whether a kill count line for this boss is sent: a running bingo counts
	 * the boss from the hiscores, and this character's stats count there.
	 */
	boolean wantsKillCount(String boss)
	{
		return killCounts.contains(Names.boss(boss));
	}

	boolean wantsScreenshotOfItem(String itemName)
	{
		return proofItems.contains(Names.plain(itemName));
	}

	boolean wantsScreenshotOfBoss(String boss)
	{
		return proofBosses.contains(Names.boss(boss));
	}

	/** The play beyond drops worth watching for: laps, raid clears, tasks, diaries, loot value and kills. */
	SeenWatch seen()
	{
		return seen;
	}

	/**
	 * Whether the event code shows seconds: while an event with a code takes a
	 * double take, so a claim's two screenshots show different times.
	 */
	boolean showsSeconds()
	{
		for (Session.Bingo bingo : bingosWithEventCode())
		{
			if (bingo.doubleTake != null && bingo.doubleTake > 0)
			{
				return true;
			}
		}

		return false;
	}

	/** The running bingos that have an event code. */
	List<Session.Bingo> bingosWithEventCode()
	{
		List<Session.Bingo> withCodes = new ArrayList<>();

		for (Session.Bingo bingo : playing)
		{
			if (bingo.eventCode != null)
			{
				withCodes.add(bingo);
			}
		}

		return withCodes;
	}
}

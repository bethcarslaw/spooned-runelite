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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import org.junit.Test;

public class WatchTest
{
	@Test
	public void wantsNothingWithoutARunningBingoOnATeam()
	{
		Session.Bingo upcoming = bingo("upcoming", true);
		Session.Bingo benched = bingo("live", false);

		assertSame(Watch.NONE, Watch.of(session(upcoming, benched)));
		assertFalse(Watch.NONE.readsStats());
		assertFalse(Watch.NONE.wantsItem("Tanzanite fang"));
	}

	@Test
	public void wantsWhatARunningBingosTilesTake()
	{
		Watch watch = Watch.of(session(bingo("live", true)));

		assertTrue(watch.readsStats());
		assertTrue(watch.wantsItem("Tanzanite fang"));
		assertTrue(watch.wantsItem("TANZANITE FANG"));
		// Compared as the website compares names, whatever a tile's punctuation.
		assertTrue(watch.wantsItem("Tanzanite-fang"));
		assertFalse(watch.wantsItem("Zulrah's scales"));
		assertTrue(watch.wantsBoss("Vorkath"));
		assertFalse(watch.wantsBoss("Zulrah"));
		assertTrue(watch.wantsScreenshotOfItem("Tanzanite fang"));
		assertTrue(watch.wantsScreenshotOfBoss("Vorkath"));
		// Nothing takes it, so there is nothing to take a screenshot for.
		assertFalse(watch.wantsScreenshotOfItem("Zulrah's scales"));
	}

	@Test
	public void wantsABossTheWebsiteNamesWithTheAndTheGameWithout()
	{
		Session.Bingo bingo = bingo("live", true);
		// As the website sends them: the hiscores' names, in lower case.
		bingo.records = Arrays.asList("the corrupted gauntlet", "the leviathan", "theatre of blood");
		Watch watch = Watch.of(session(bingo));

		// "Your Corrupted Gauntlet completion count is: 12." names it without "The".
		assertTrue(watch.wantsBoss("Corrupted Gauntlet"));
		assertTrue(watch.wantsBoss("Leviathan"));
		assertTrue(watch.wantsBoss("The Leviathan"));
		// "The" is dropped only as a word of its own, on the website and here.
		assertTrue(watch.wantsBoss("Theatre of Blood"));
		assertFalse(watch.wantsBoss("atre of Blood"));
		assertFalse(watch.wantsBoss("The Gauntlet"));
	}

	@Test
	public void wantsNoClaimsFromABingoThatTurnedThemOff()
	{
		Session.Bingo bingo = bingo("live", true);
		bingo.claims = false;
		Watch watch = Watch.of(session(bingo));

		assertTrue(watch.readsStats());
		assertFalse(watch.wantsItem("Tanzanite fang"));
		assertFalse(watch.wantsBoss("Vorkath"));
		assertFalse(watch.wantsScreenshotOfItem("Tanzanite fang"));
	}

	@Test
	public void sendsKillCountsForTheBossesABingoCountsFromTheHiscores()
	{
		Session.Bingo bingo = bingo("live", true);
		// As the website sends them: every name a kill count line may give the boss, in lower case.
		bingo.kills = Arrays.asList("vorkath", "the corrupted gauntlet");
		Watch watch = Watch.of(session(bingo));

		assertTrue(watch.wantsKillCount("Vorkath"));
		assertTrue(watch.wantsKillCount("Corrupted Gauntlet"));
		assertFalse(watch.wantsKillCount("Zulrah"));

		// Sent whether or not the bingo takes claims from the plugin: a kill count is not a claim.
		bingo.claims = false;
		assertTrue(Watch.of(session(bingo)).wantsKillCount("Vorkath"));

		// Not from a character whose stats do not count, nor without a running bingo.
		bingo.stats = false;
		assertFalse(Watch.of(session(bingo)).wantsKillCount("Vorkath"));
		assertFalse(Watch.NONE.wantsKillCount("Vorkath"));
	}

	@Test
	public void tellsNoLogoutFromAnAltWhoseStatsDoNotCount()
	{
		Session.Bingo bingo = bingo("live", true);
		bingo.alt = true;
		bingo.stats = false;
		Watch watch = Watch.of(session(bingo));

		assertFalse(watch.readsStats());
		assertTrue(watch.wantsItem("Tanzanite fang"));
	}

	@Test
	public void namesEachBingoThatCountsStatsSoEachIsToldTheExperienceOnce()
	{
		Session.Bingo week = bingo("live", true);
		week.id = "week";
		Session.Bingo board = bingo("live", true);
		board.id = "board";
		board.stats = false;
		Session.Bingo later = bingo("live", true);
		later.id = "later";

		assertEquals(Collections.singleton("week"), Watch.of(session(week, board)).countingStats());
		// A second one starting while the player is in game is one the first set does not hold.
		assertFalse(Watch.of(session(week, board)).countingStats()
			.containsAll(Watch.of(session(week, board, later)).countingStats()));
		assertTrue(Watch.NONE.countingStats().isEmpty());
	}

	@Test
	public void knowsWhenAnUpcomingBingosStartHasCome()
	{
		Session.Bingo upcoming = bingo("upcoming", true);
		upcoming.id = "week";
		upcoming.startsAt = "2026-12-21T00:00:00.000Z";
		Session session = session(bingo("live", true), upcoming);

		assertNull(session.startedSince(Instant.parse("2026-12-20T23:59:59Z")));
		assertEquals("week 2026-12-21T00:00:00.000Z", session.startedSince(Instant.parse("2026-12-21T00:00:00Z")));

		// The next answer calls it live, and there is nothing more to ask.
		upcoming.phase = "live";
		assertNull(session.startedSince(Instant.parse("2026-12-21T00:00:01Z")));
	}

	@Test
	public void namesWhatCountsExperienceSoItIsSaidAgainWhenSomethingOpens()
	{
		Session.Bingo board = bingo("live", true);
		board.id = "board";
		Set<String> before = Watch.of(session(board)).countingStats();

		// A shooting star lands on a tile that counts experience: the set before does not hold it.
		board.xpOpen = Collections.singletonList("star");
		Set<String> landed = Watch.of(session(board)).countingStats();
		assertFalse(before.containsAll(landed));

		// A locked tile opens beside it: one more to say the experience for.
		board.xpOpen = Arrays.asList("star", "locked tile");
		assertFalse(landed.containsAll(Watch.of(session(board)).countingStats()));

		// The star goes again: nothing new counts, so there is nothing to say.
		board.xpOpen = Collections.emptyList();
		assertTrue(landed.containsAll(Watch.of(session(board)).countingStats()));

		// Where the website does not send the list, Gson leaves it null.
		board.xpOpen = null;
		assertEquals(Collections.singleton("board"), Watch.of(session(board)).countingStats());

		// What a bingo that does not count this character's stats lists is not said for.
		board.stats = false;
		board.xpOpen = Collections.singletonList("star");
		assertTrue(Watch.of(session(board)).countingStats().isEmpty());
	}

	@Test
	public void knowsWhenAShootingStarHasLanded()
	{
		Session.Bingo board = bingo("live", true);
		board.id = "board";
		board.xpOpensAt = "2026-12-21T18:00:00.000Z";
		Session session = session(board);

		assertNull(session.startedSince(Instant.parse("2026-12-21T17:59:59Z")));
		assertEquals("board 2026-12-21T18:00:00.000Z", session.startedSince(Instant.parse("2026-12-21T18:00:00Z")));

		// The next answer has no star to come, and there is nothing more to ask.
		board.xpOpensAt = null;
		assertNull(session.startedSince(Instant.parse("2026-12-21T18:00:01Z")));
	}

	@Test
	public void listsTheEventCodesToShow()
	{
		Session.Bingo withCode = bingo("live", true);
		Session.Bingo withoutCode = bingo("live", true);
		withoutCode.eventCode = null;

		assertEquals(Collections.singletonList(withCode), Watch.of(session(withCode, withoutCode)).bingosWithEventCode());
	}

	@Test
	public void pricesDropsOnlyWhileARandomEventTakesAnyWorthEnough()
	{
		Session.Bingo genie = bingo("live", true);
		genie.worth = 5_000_000L;
		Session.Bingo cheaper = bingo("live", true);
		cheaper.worth = 1_000_000L;
		cheaper.screenshots = false;

		assertFalse(Watch.of(session(bingo("live", true))).pricesDrops());
		assertFalse(Watch.of(session(bingo("live", true))).isWorthClaiming(2_000_000_000));

		Watch watch = Watch.of(session(genie));
		assertTrue(watch.pricesDrops());
		assertTrue(watch.isWorthClaiming(5_000_000));
		assertFalse(watch.isWorthClaiming(4_999_999));
		assertTrue(watch.wantsScreenshotOfWorth());

		// The least that any of them takes: the website decides again for each
		assertTrue(Watch.of(session(genie, cheaper)).isWorthClaiming(1_000_000));
		assertFalse(Watch.of(session(cheaper)).wantsScreenshotOfWorth());
	}

	@Test
	public void pricesNothingForAnEventThatTurnedClaimsOff()
	{
		Session.Bingo genie = bingo("live", true);
		genie.worth = 5_000_000L;
		genie.claims = false;

		assertFalse(Watch.of(session(genie)).pricesDrops());
	}

	private static Session session(Session.Bingo... bingos)
	{
		Session session = new Session();
		session.bingos = Arrays.asList(bingos);
		return session;
	}

	private static Session.Bingo bingo(String phase, boolean onATeam)
	{
		Session.Bingo bingo = new Session.Bingo();
		bingo.name = "Winter Bingo";
		bingo.phase = phase;
		bingo.eventCode = "FROST";
		bingo.claims = true;
		bingo.stats = true;
		bingo.screenshots = true;
		bingo.items = Collections.singletonList("tanzanite fang");
		bingo.records = Collections.singletonList("vorkath");

		if (onATeam)
		{
			bingo.team = new Session.Team();
			bingo.team.name = "The Frosties";
		}

		return bingo;
	}
}

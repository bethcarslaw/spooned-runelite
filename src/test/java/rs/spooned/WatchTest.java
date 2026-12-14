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
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class WatchTest
{
	@Test
	public void wantsNothingWithoutARunningBingoOnATeam()
	{
		Session.Bingo upcoming = bingo("upcoming", true);
		Session.Bingo benched = bingo("live", false);

		assertSame(Watch.NONE, Watch.of(session(upcoming, benched)));
		assertFalse(Watch.NONE.wantsLogout());
		assertFalse(Watch.NONE.wantsItem("Tanzanite fang"));
	}

	@Test
	public void wantsWhatARunningBingosTilesTake()
	{
		Watch watch = Watch.of(session(bingo("live", true)));

		assertTrue(watch.wantsLogout());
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

		assertTrue(watch.wantsLogout());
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

		assertFalse(watch.wantsLogout());
		assertTrue(watch.wantsItem("Tanzanite fang"));
	}

	@Test
	public void knowsABigDropByItsValueOrAsAPet()
	{
		Session.Bingo bingo = bingo("live", true);
		bingo.bigDrops = bigDrops(1_000_000, true);
		Watch watch = Watch.of(session(bingo));

		assertTrue(watch.isBigDrop("Abyssal whip", 1_617_204, false));
		assertTrue("worth exactly the smallest big drop", watch.isBigDrop("Abyssal whip", 1_000_000, false));
		assertFalse(watch.isBigDrop("Rune platebody", 999_999, false));
		assertTrue("a pet whatever its value", watch.isBigDrop("Baby mole", 0, true));

		bingo.bigDrops.pets = false;
		assertFalse(Watch.of(session(bingo)).isBigDrop("Baby mole", 0, true));
	}

	@Test
	public void neverTakesADropATileCountsForABigDrop()
	{
		// The bingo's tiles take the fang, so it is a claim there, whatever it is worth
		Session.Bingo bingo = bingo("live", true);
		bingo.bigDrops = bigDrops(1_000_000, true);

		assertFalse(Watch.of(session(bingo)).isBigDrop("Tanzanite fang", 4_000_000, false));
		assertFalse(Watch.of(session(bingo)).isBigDrop("tanzanite-fang", 4_000_000, false));

		// Even where the plugin submits no claims for the bingo
		bingo.claims = false;
		assertFalse(Watch.of(session(bingo)).isBigDrop("Tanzanite fang", 4_000_000, false));
	}

	@Test
	public void takesABigDropOnlyForABingoThatPostsThem()
	{
		Session.Bingo quiet = bingo("live", true);
		Session.Bingo posting = bingo("live", true);
		posting.bigDrops = bigDrops(5_000_000, false);

		assertFalse(Watch.of(session(quiet)).isBigDrop("Abyssal whip", 1_617_204, false));
		assertFalse(Watch.of(session(quiet, posting)).isBigDrop("Abyssal whip", 1_617_204, false));
		assertTrue(Watch.of(session(quiet, posting)).isBigDrop("Dragon pickaxe", 5_100_000, false));
		assertFalse(Watch.NONE.isBigDrop("Dragon pickaxe", 5_100_000, false));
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

	private static Session.BigDrops bigDrops(long minGp, boolean pets)
	{
		Session.BigDrops bigDrops = new Session.BigDrops();
		bigDrops.minGp = minGp;
		bigDrops.pets = pets;
		return bigDrops;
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

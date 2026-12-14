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
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

/** One session of play, from its first lap, task, drop or kill to its end, as one claim. */
public class PlaySessionTest
{
	private static final Instant START = Instant.parse("2026-12-01T19:58:00Z");

	@Test
	public void countsLapsFromTheGamesOwnCount()
	{
		PlaySession session = new PlaySession(1, SeenKind.LAPS, "Ardougne Rooftop", false);

		assertTrue(session.lap(1205, START));
		assertTrue(session.lap(1206, START.plusSeconds(55)));
		// The same count told again is the same lap.
		assertFalse(session.lap(1206, START.plusSeconds(56)));
		assertTrue(session.lap(1216, START.plusSeconds(700)));
		assertEquals(12, session.count());

		session.end(START.plusSeconds(1300), PlaySession.IDLE);
		SeenRecords.Laps laps = (SeenRecords.Laps) session.record(Collections.emptyList());

		assertEquals("laps", laps.kind);
		assertEquals("Ardougne Rooftop", laps.course);
		assertEquals(1205, laps.from);
		assertEquals(1216, laps.to);
		assertEquals(12, laps.laps);
		assertEquals("2026-12-01T19:58:00.000Z", laps.session.startedAt);
		assertEquals("2026-12-01T20:09:40.000Z", laps.session.lastAt);
		assertEquals("2026-12-01T20:19:40.000Z", laps.session.endedAt);
		assertEquals("idle", laps.session.ended);
		assertEquals("the most seconds between two laps", 645, laps.session.longestGap);
	}

	@Test
	public void endsAfterTheEventsMinutesWithNothingNew()
	{
		PlaySession session = new PlaySession(1, SeenKind.COMBAT_TASKS, null, false);
		session.task(new SeenChat.CombatTask(null, "Perfect Zulrah", "Elite", 4), START);

		assertFalse(session.isIdle(START.plusSeconds(599), 10));
		assertTrue(session.isIdle(START.plusSeconds(600), 10));
		assertFalse("a session with nothing in it has nothing to end", new PlaySession(2, SeenKind.LOOT, null, false)
			.isIdle(START.plusSeconds(6000), 10));
	}

	@Test
	public void endsOnceAndRemembersHow()
	{
		PlaySession session = new PlaySession(1, SeenKind.KILLS, null, false);
		session.kill(true, START);
		session.end(START.plusSeconds(10), PlaySession.HOP);
		session.end(START.plusSeconds(20), PlaySession.LOGOUT);

		SeenRecords.Kills kills = (SeenRecords.Kills) session.record(Collections.emptyList());
		assertEquals("kills", kills.kind);
		assertEquals("hop", kills.session.ended);
		assertTrue(kills.kills.get(0).wilderness);
	}

	@Test
	public void marksTheDropsWhosePicturesAreSent()
	{
		PlaySession session = new PlaySession(1, SeenKind.LOOT, null, false);
		Shots.Shot visageShot = session.shots.drop(START, 2_500_000);
		session.shots.taken(visageShot, new byte[]{1});
		session.drop("Vorkath", items("Skeletal visage", 2_500_000), START, visageShot);
		session.drop("Vorkath", items("Dragon bones", 2_400), START.plusSeconds(90), null);
		session.end(START.plusSeconds(700), PlaySession.NOW);

		List<Shots.Shot> pictures = session.shots.taken();
		SeenRecords.Loot loot = (SeenRecords.Loot) session.record(pictures);

		assertEquals(2, loot.drops.size());
		assertTrue(loot.drops.get(0).shot);
		assertFalse(loot.drops.get(1).shot);
		assertEquals("drop", loot.shots.get(0).kind);
		// A picture that did not fit in the claim is not claimed for its drop.
		assertFalse(((SeenRecords.Loot) session.record(Collections.emptyList())).drops.get(0).shot);
	}

	@Test
	public void isFullAtWhatOneClaimCarries()
	{
		PlaySession kills = new PlaySession(1, SeenKind.LMS, null, false);

		for (int kill = 0; kill < PlaySession.MAX_EVENTS; kill++)
		{
			assertFalse(kills.isFull());
			kills.kill(false, START.plusSeconds(kill));
		}

		assertTrue(kills.isFull());

		// Loot fills by size, as the website reads at most 192 KB of a claim, or by its count of drops.
		PlaySession loot = new PlaySession(2, SeenKind.LOOT, null, false);
		int drops = 0;

		while (!loot.isFull())
		{
			loot.drop("Nechryael", Collections.nCopies(5, items("Rune 2h sword", 37_000).get(0)),
				START.plusSeconds(drops), null);
			drops++;
		}

		assertTrue(drops > 100 && drops < PlaySession.MAX_DROPS);

		PlaySession small = new PlaySession(3, SeenKind.LOOT, null, false);

		for (int drop = 0; drop < PlaySession.MAX_DROPS; drop++)
		{
			assertFalse(small.isFull());
			small.drop("Goblin", items("Bones", 100), START.plusSeconds(drop), null);
		}

		assertTrue(small.isFull());
		assertEquals("as the website writes it", "full", PlaySession.FULL);
	}

	@Test
	public void endsWithTheSoonestEventItCountsFor()
	{
		PlaySession session = new PlaySession(1, SeenKind.LAPS, "Ardougne Rooftop", false);
		session.lap(1205, START);

		assertFalse("no end known", session.hasOutlivedEvent(START.plusSeconds(86_400)));

		session.countsUntil(START.plusSeconds(3600));
		session.countsUntil(START.plusSeconds(7200));
		session.countsUntil(null);

		assertFalse(session.hasOutlivedEvent(START.plusSeconds(3599)));
		assertTrue(session.hasOutlivedEvent(START.plusSeconds(3600)));
	}

	@Test
	public void measuresTextAsGsonWritesIt()
	{
		// With its quotes
		assertEquals(9, PlaySession.jsonLength("Vorkath"));
		// Gson writes an apostrophe as '
		assertEquals(2 + 3 + 6, PlaySession.jsonLength("It's"));
		assertEquals("null", 4, PlaySession.jsonLength(null));
	}

	private static List<SeenRecords.PricedItem> items(String name, long ge)
	{
		return Collections.singletonList(new SeenRecords.PricedItem(1, name, 1, ge, ge / 2));
	}
}

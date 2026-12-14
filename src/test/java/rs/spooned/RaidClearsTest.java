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
import static org.junit.Assert.assertNull;

import java.time.Instant;
import org.junit.Test;

/** Raid clears from the game's lines, with the player's own deaths since going in. */
public class RaidClearsTest
{
	private static final Instant IN = Instant.parse("2026-12-01T20:00:00Z");

	private final RaidClears raids = new RaidClears();

	@Test
	public void countsTheDeathsSinceGoingIn()
	{
		raids.tick(false, 1, IN.minusSeconds(60));
		// Died outside: that is not the raid's.
		raids.died();
		raids.tick(true, 2, IN);
		raids.died();
		raids.died();

		RaidClears.Clear clear = raids.line(SeenChat.raid(
			"Congratulations - your raid is complete!Team size: 3 players Duration: 25:30.60 (new personal best)"), 3000);

		assertEquals(SeenChat.CHAMBERS, clear.raid);
		assertEquals(Integer.valueOf(153060), clear.time);
		assertEquals(IN, clear.enteredAt);
		assertEquals(2, clear.deaths);
	}

	@Test
	public void startsAgainForTheNextClear()
	{
		raids.tick(true, 1, IN);
		raids.died();
		raids.line(new SeenChat.RaidLine(SeenChat.TOMBS, 165000, false), 10);

		RaidClears.Clear next = raids.line(new SeenChat.RaidLine(SeenChat.TOMBS, 160000, false), 3000);
		assertEquals(0, next.deaths);
		assertNull("going in again was not seen", next.enteredAt);

		raids.tick(false, 3001, IN.plusSeconds(4000));
		raids.tick(true, 3002, IN.plusSeconds(4100));
		assertEquals(IN.plusSeconds(4100), raids.line(new SeenChat.RaidLine(SeenChat.TOMBS, 1, false), 6000).enteredAt);
	}

	@Test
	public void takesTheTheatresChallengeTimeOverItsTotal()
	{
		raids.tick(true, 1, IN);
		assertNull(raids.line(new SeenChat.RaidLine(SeenChat.THEATRE, 129360, true), 100));

		RaidClears.Clear clear = raids.line(new SeenChat.RaidLine(SeenChat.THEATRE, 144120, false), 101);
		assertEquals(Integer.valueOf(129360), clear.time);
	}

	@Test
	public void countsTheTheatresChallengeLineAloneWhenNoTotalFollows()
	{
		raids.line(new SeenChat.RaidLine(SeenChat.THEATRE, 129360, true), 100);

		assertNull(raids.tick(true, 100 + RaidClears.TOB_WAIT_TICKS, IN));
		RaidClears.Clear clear = raids.tick(true, 101 + RaidClears.TOB_WAIT_TICKS, IN);
		assertEquals(Integer.valueOf(129360), clear.time);

		// A total line that comes late is the same clear.
		assertNull(raids.line(new SeenChat.RaidLine(SeenChat.THEATRE, 144120, false), 106));
	}
}

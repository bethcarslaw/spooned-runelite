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

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import org.junit.Test;

public class CountdownTest
{
	private static final Instant NOW = Instant.parse("2026-11-24T21:00:00Z");

	@Test
	public void saysHowLongIsLeftInTheFewestWords()
	{
		assertEquals("in a moment", until(Duration.ofSeconds(30)));
		assertEquals("in 40 min", until(Duration.ofMinutes(40)));
		assertEquals("in 1 hour", until(Duration.ofMinutes(90)));
		assertEquals("in 30 hours", until(Duration.ofHours(30)));
		assertEquals("in 3 days", until(Duration.ofHours(80)));
		assertEquals("now", until(Duration.ofMinutes(-5)));
	}

	@Test
	public void saysHowLongAgoInAFewLetters()
	{
		assertEquals("now", ago(Duration.ofSeconds(4)));
		assertEquals("40s", ago(Duration.ofSeconds(40)));
		assertEquals("12m", ago(Duration.ofMinutes(12)));
		assertEquals("3h", ago(Duration.ofMinutes(200)));
		assertEquals("2d", ago(Duration.ofHours(50)));
	}

	@Test
	public void readsTimesAsTheWebsiteWritesThem()
	{
		assertEquals(Instant.parse("2026-11-30T20:00:00Z"), Countdown.parse("2026-11-30T20:00:00.000Z"));
		assertNull(Countdown.parse("next Tuesday"));
		assertNull(Countdown.parse(null));
	}

	@Test
	public void writesTheOverlaysDateAndTimeInUtc()
	{
		assertEquals("24 Nov 2026 21:00 UTC", EventCodeOverlay.dateTime(NOW, false));
		// With seconds while an event takes a double take, so its two screenshots show different times.
		assertEquals("24 Nov 2026 21:00:00 UTC", EventCodeOverlay.dateTime(NOW.plusSeconds(0), true));
		assertEquals("24 Nov 2026 21:00:07 UTC", EventCodeOverlay.dateTime(NOW.plusSeconds(7), true));
	}

	@Test
	public void putsEveryRunningBingosCodeOnTheOverlay()
	{
		Session.Bingo winter = new Session.Bingo();
		winter.eventCode = "FROST";
		Session.Bingo spring = new Session.Bingo();
		spring.eventCode = "HARE";

		assertEquals("FROST  HARE", EventCodeOverlay.codes(Arrays.asList(winter, spring), "2026-11-24"));
	}

	@Test
	public void countsARandomEventDownToTheSecond()
	{
		assertEquals("41:07", Countdown.clock(NOW, NOW.plusSeconds(41 * 60 + 7)));
		assertEquals("0:09", Countdown.clock(NOW, NOW.plusSeconds(9)));
		assertEquals("2:05:00", Countdown.clock(NOW, NOW.plusSeconds(125 * 60)));
		assertEquals("0:00", Countdown.clock(NOW, NOW.minusSeconds(30)));
		assertEquals("0:00", Countdown.clock(NOW, null));
	}

	@Test
	public void leavesOutYesterdaysCodeUntilTodaysArrives()
	{
		Session.Bingo daily = new Session.Bingo();
		daily.eventCode = "QJ4-7HT";
		daily.eventCodeDay = "2026-11-30";
		Session.Bingo winter = new Session.Bingo();
		winter.eventCode = "FROST";

		assertEquals("QJ4-7HT  FROST", EventCodeOverlay.codes(Arrays.asList(daily, winter), "2026-11-30"));
		assertEquals("FROST", EventCodeOverlay.codes(Arrays.asList(daily, winter), "2026-12-01"));
	}

	private static String ago(Duration since)
	{
		return Countdown.ago(NOW, NOW.minus(since));
	}

	private static String until(Duration left)
	{
		return Countdown.until(NOW, NOW.plus(left));
	}
}

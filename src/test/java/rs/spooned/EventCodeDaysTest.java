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

import com.google.gson.Gson;
import java.time.Instant;
import java.util.Collections;
import org.junit.Test;

/** An event code that changes at 00:00 UTC: asked for again, and said in chat. */
public class EventCodeDaysTest
{
	private final Gson gson = new Gson();

	@Test
	public void turnsTheDayAtMidnightUtc()
	{
		assertEquals("2026-11-30", EventCodeDays.today(Instant.parse("2026-11-30T23:59:59Z")));
		assertEquals("2026-12-01", EventCodeDays.today(Instant.parse("2026-12-01T00:00:00Z")));
	}

	@Test
	public void knowsWhenACodeIsForADayThatHasPassed()
	{
		Session session = session("ZK8-2MW", "2026-11-30");

		assertFalse(EventCodeDays.anyStale(session, "2026-11-30"));
		assertTrue(EventCodeDays.anyStale(session, "2026-12-01"));
		assertFalse("one code for the whole event never goes stale", EventCodeDays.anyStale(session("FROST", null), "2026-12-01"));
	}

	@Test
	public void saysTheNewCodeOnceItArrives()
	{
		assertEquals(Collections.singletonList("Winter Bingo's event code is now QJ4-7HT, for 1 Dec."),
			EventCodeDays.changes(session("ZK8-2MW", "2026-11-30"), session("QJ4-7HT", "2026-12-01")));
		// Not for the first answer, nor for the same day asked again
		assertEquals(Collections.emptyList(), EventCodeDays.changes(null, session("QJ4-7HT", "2026-12-01")));
		assertEquals(Collections.emptyList(),
			EventCodeDays.changes(session("QJ4-7HT", "2026-12-01"), session("QJ4-7HT", "2026-12-01")));
	}

	private Session session(String code, String day)
	{
		return gson.fromJson("{\"bingos\":[{\"id\":\"b1\",\"name\":\"Winter Bingo\",\"phase\":\"live\",\"eventCode\":\""
			+ code + "\",\"eventCodeDay\":" + (day == null ? "null" : "\"" + day + "\"") + "}]}", Session.class);
	}
}

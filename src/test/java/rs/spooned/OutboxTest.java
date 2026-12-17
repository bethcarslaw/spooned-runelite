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
import java.util.List;
import org.junit.Test;

public class OutboxTest
{
	private static final List<byte[]> NONE = Collections.emptyList();

	private final Outbox outbox = new Outbox();
	private final Account account = Account.of("Zezima", 12345L);

	@Test
	public void waitsLongerAfterEachFailure()
	{
		Messages.Event event = new Messages.Logout(account, null);

		outbox.retryLater(event, NONE, 1, 0);
		assertTrue(outbox.takeDue(Outbox.FIRST_WAIT_MILLIS - 1).isEmpty());
		assertSame(event, outbox.takeDue(Outbox.FIRST_WAIT_MILLIS).get(0).event);

		outbox.retryLater(event, NONE, 2, 0);
		assertTrue(outbox.takeDue(Outbox.FIRST_WAIT_MILLIS).isEmpty());
		assertEquals(1, outbox.takeDue(2 * Outbox.FIRST_WAIT_MILLIS).size());
	}

	@Test
	public void givesUpAfterTheLastAttempt()
	{
		assertFalse(outbox.retryLater(new Messages.Logout(account, null), NONE, Outbox.MAX_ATTEMPTS, 0));
		assertEquals(0, outbox.size());
	}

	@Test
	public void dropsTheOldestWhenFull()
	{
		Messages.Event oldest = new Messages.Logout(account, null);
		outbox.retryLater(oldest, NONE, 1, 0);

		for (int i = 0; i < Outbox.CAPACITY; i++)
		{
			outbox.retryLater(new Messages.Logout(account, null), NONE, 1, 0);
		}

		List<Outbox.Pending> due = outbox.takeDue(Long.MAX_VALUE);

		assertEquals(Outbox.CAPACITY, due.size());
		assertFalse(due.stream().anyMatch(pending -> pending.event == oldest));
	}

	@Test
	public void keepsOnlyTheLatestKillCountOfABoss()
	{
		Messages.Event claim = new Messages.Logout(account, null);
		outbox.retryLater(claim, NONE, 1, 0);

		// One line comes with every kill: a queue of them must not push anything else out.
		for (int count = 1; count <= Outbox.CAPACITY * 2; count++)
		{
			outbox.retryLater(new Messages.KillCount(account, "Vorkath", count), NONE, 1, 0);
		}
		Messages.KillCount zulrah = new Messages.KillCount(account, "Zulrah", 5);
		outbox.retryLater(zulrah, NONE, 1, 0);

		List<Outbox.Pending> due = outbox.takeDue(Long.MAX_VALUE);

		assertEquals(3, due.size());
		assertSame(claim, due.get(0).event);
		assertEquals(Outbox.CAPACITY * 2, ((Messages.KillCount) due.get(1).event).count);
		assertSame(zulrah, due.get(2).event);
	}

	@Test
	public void keepsTheEventButNotTheScreenshotOverTheBudget()
	{
		List<byte[]> big = Collections.singletonList(new byte[Outbox.MAX_SCREENSHOT_BYTES / 2 + 1]);

		outbox.retryLater(new Messages.Logout(account, null), big, 1, 0);
		outbox.retryLater(new Messages.Logout(account, null), big, 1, 0);

		List<Outbox.Pending> due = outbox.takeDue(Long.MAX_VALUE);

		assertSame(big, due.get(0).screenshots);
		assertTrue(due.get(1).screenshots.isEmpty());

		// Sent on, the screenshot no longer counts against the budget.
		outbox.retryLater(new Messages.Logout(account, null), big, 1, 0);
		assertSame(big, outbox.takeDue(Long.MAX_VALUE).get(0).screenshots);
	}

	@Test
	public void keepsAllOfAClaimsScreenshotsOrNone()
	{
		// A record names each picture it carries, so a retry never carries some of them.
		byte[] quarter = new byte[Outbox.MAX_SCREENSHOT_BYTES / 4];
		List<byte[]> first = Arrays.asList(quarter, quarter, quarter);
		List<byte[]> second = Arrays.asList(quarter, quarter);

		outbox.retryLater(new Messages.Logout(account, null), first, 1, 0);
		outbox.retryLater(new Messages.Logout(account, null), second, 1, 0);

		List<Outbox.Pending> due = outbox.takeDue(Long.MAX_VALUE);

		assertEquals(3, due.get(0).screenshots.size());
		assertEquals(0, due.get(1).screenshots.size());
	}
}

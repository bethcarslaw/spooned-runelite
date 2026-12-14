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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/**
 * A retry queue for events that failed to send because the server was
 * unreachable. Held in memory only, with exponential backoff. Not
 * thread-safe: used on the client thread.
 */
final class Outbox
{
	/** When the queue is full, the oldest event is dropped. */
	static final int CAPACITY = 10;

	/** Across the whole queue. An event that would exceed it is queued without its screenshots. */
	static final int MAX_SCREENSHOT_BYTES = 32 * 1024 * 1024;

	/** Includes the first send. */
	static final int MAX_ATTEMPTS = 6;

	/** The delay before the first retry. Doubles after each further failure. */
	static final long FIRST_WAIT_MILLIS = 30_000;

	static final class Pending
	{
		final Messages.Event event;
		/** All of the event's screenshots, or none. */
		final List<byte[]> screenshots;
		final int attempts;
		final long dueAt;

		Pending(Messages.Event event, List<byte[]> screenshots, int attempts, long dueAt)
		{
			this.event = event;
			this.screenshots = screenshots;
			this.attempts = attempts;
			this.dueAt = dueAt;
		}
	}

	private final Deque<Pending> waiting = new ArrayDeque<>();
	private int screenshotBytes;

	/** Returns false, without queueing the event, once it has used all its attempts. */
	boolean retryLater(Messages.Event event, List<byte[]> screenshots, int attemptsSoFar, long now)
	{
		if (attemptsSoFar >= MAX_ATTEMPTS)
		{
			return false;
		}

		// A kill count line says all an earlier one for the same boss did, so the queue keeps the
		// latest alone: one comes with every kill, and they must not push claims out of the queue.
		if (event instanceof Messages.KillCount)
		{
			waiting.removeIf(pending -> sameKillCount(pending.event, (Messages.KillCount) event));
		}

		if (waiting.size() >= CAPACITY)
		{
			release(waiting.removeFirst());
		}

		// All of an event's screenshots or none, so a retry never names a picture it does not carry.
		List<byte[]> kept = screenshotBytes + bytes(screenshots) <= MAX_SCREENSHOT_BYTES
			? screenshots
			: Collections.emptyList();
		long wait = FIRST_WAIT_MILLIS << (attemptsSoFar - 1);

		waiting.addLast(new Pending(event, kept, attemptsSoFar, now + wait));
		screenshotBytes += bytes(kept);
		return true;
	}

	List<Pending> takeDue(long now)
	{
		List<Pending> due = new ArrayList<>();

		for (Iterator<Pending> it = waiting.iterator(); it.hasNext(); )
		{
			Pending pending = it.next();

			if (pending.dueAt <= now)
			{
				due.add(pending);
				release(pending);
				it.remove();
			}
		}

		return due;
	}

	int size()
	{
		return waiting.size();
	}

	void clear()
	{
		waiting.clear();
		screenshotBytes = 0;
	}

	private static boolean sameKillCount(Messages.Event queued, Messages.KillCount latest)
	{
		return queued instanceof Messages.KillCount
			&& queued.accountKey.equals(latest.accountKey)
			&& ((Messages.KillCount) queued).boss.equals(latest.boss);
	}

	private void release(Pending pending)
	{
		screenshotBytes -= bytes(pending.screenshots);
	}

	private static int bytes(List<byte[]> screenshots)
	{
		int bytes = 0;

		for (byte[] screenshot : screenshots)
		{
			bytes += screenshot.length;
		}

		return bytes;
	}
}

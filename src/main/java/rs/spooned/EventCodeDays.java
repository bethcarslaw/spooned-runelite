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

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Event codes that change every day, at 00:00 UTC like the game's own clock.
 * When the day turns, the plugin asks the website for the new code and says
 * it in chat. Until the new code arrives, yesterday's is not shown beside
 * today's date.
 */
final class EventCodeDays
{
	private EventCodeDays()
	{
	}

	/** Today in UTC, as the website writes a day: {@code 2026-12-01}. */
	static String today(Instant now)
	{
		return LocalDate.ofInstant(now, ZoneOffset.UTC).toString();
	}

	/** The event's code is for a day that has passed. */
	static boolean isStale(Session.Bingo bingo, String today)
	{
		return bingo.eventCodeDay != null && !bingo.eventCodeDay.equals(today);
	}

	static boolean anyStale(Session session, String today)
	{
		for (Session.Bingo bingo : session.bingos())
		{
			if (isStale(bingo, today))
			{
				return true;
			}
		}

		return false;
	}

	/**
	 * A chat line for each event whose code changed to a new day's between two
	 * answers about the same character. Nothing for an event seen for the
	 * first time, whose code the panel already shows.
	 */
	static List<String> changes(Session before, Session after)
	{
		List<String> lines = new ArrayList<>();

		if (before == null)
		{
			return lines;
		}

		for (Session.Bingo now : after.bingos())
		{
			for (Session.Bingo then : before.bingos())
			{
				if (now.id != null && now.id.equals(then.id) && now.eventCode != null && now.eventCodeDay != null
					&& then.eventCodeDay != null && !now.eventCodeDay.equals(then.eventCodeDay)
					&& !Objects.equals(now.eventCode, then.eventCode))
				{
					lines.add(SeenLines.codeChanged(now.name, now.eventCode, now.eventCodeDay));
				}
			}
		}

		return lines;
	}
}

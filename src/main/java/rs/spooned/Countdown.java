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

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;

/** Formats relative times for the side panel. */
final class Countdown
{
	private Countdown()
	{
	}

	/** "in 40 min", "in 5 hours", "in 3 days"; "now" once the time has passed. */
	static String until(Instant now, Instant then)
	{
		Duration left = Duration.between(now, then);
		long minutes = left.toMinutes();

		if (left.isNegative() || left.isZero())
		{
			return "now";
		}

		if (minutes < 1)
		{
			return "in a moment";
		}

		if (minutes < 60)
		{
			return "in " + minutes + " min";
		}

		// Hours up to two days: "in 30 hours" is more precise than "in 1 day"
		long hours = left.toHours();

		if (hours < 48)
		{
			return hours == 1 ? "in 1 hour" : "in " + hours + " hours";
		}

		return "in " + left.toDays() + " days";
	}

	/** "now", "40s", "12m", "3h", "2d". */
	static String ago(Instant now, Instant then)
	{
		long seconds = Duration.between(then, now).getSeconds();

		if (seconds < 10)
		{
			return "now";
		}

		if (seconds < 60)
		{
			return seconds + "s";
		}

		if (seconds < 60 * 60)
		{
			return seconds / 60 + "m";
		}

		if (seconds < 48 * 60 * 60)
		{
			return seconds / (60 * 60) + "h";
		}

		return seconds / (24 * 60 * 60) + "d";
	}

	/** The time left to the second, as a clock: {@code 41:07}, {@code 1:30:00}. {@code 0:00} once it is up. */
	static String clock(Instant now, Instant then)
	{
		long seconds = then == null ? 0 : Math.max(0, Duration.between(now, then).getSeconds());
		long hours = seconds / 3600;
		String minutesAndSeconds = String.format(hours > 0 ? "%02d:%02d" : "%d:%02d", seconds / 60 % 60, seconds % 60);
		return hours > 0 ? hours + ":" + minutesAndSeconds : minutesAndSeconds;
	}

	/** Parses an ISO-8601 instant. Returns null if the input is null or malformed. */
	static Instant parse(String time)
	{
		try
		{
			return time == null ? null : Instant.parse(time);
		}
		catch (DateTimeParseException e)
		{
			return null;
		}
	}
}

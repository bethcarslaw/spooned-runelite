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

/**
 * Raid clears, from the game's completion lines, with when the player went in
 * and how often they died since.
 *
 * Every raid is an instance, entered from a lobby that is not one, so going
 * into an instance is taken as going into the raid, and the deaths counted are
 * the player's own deaths since then. The rest of the party is not seen. Used
 * on the client thread only.
 */
final class RaidClears
{
	/** How long the Theatre's challenge time waits for its total time before it is the clear on its own. */
	static final int TOB_WAIT_TICKS = 3;

	/** A second line about a clear already counted, as the Theatre sends, is not another clear. */
	static final int REPEAT_TICKS = 10;

	static final class Clear
	{
		final String raid;
		/** In hundredths of a second, or null. */
		final Integer time;
		/** When the player went into the instance, or null where that was not seen. */
		final Instant enteredAt;
		final int deaths;

		Clear(String raid, Integer time, Instant enteredAt, int deaths)
		{
			this.raid = raid;
			this.time = time;
			this.enteredAt = enteredAt;
			this.deaths = deaths;
		}
	}

	private boolean inside;
	private Instant enteredAt;
	private int deaths;

	private SeenChat.RaidLine challenge;
	private int challengeTick;

	private String lastRaid;
	private int lastClearTick;

	/**
	 * Called every tick. Returns the Theatre's clear when its challenge time
	 * came and no total time followed it.
	 */
	Clear tick(boolean instanced, int tick, Instant now)
	{
		if (instanced && !inside)
		{
			inside = true;
			enteredAt = now;
			deaths = 0;
		}
		else if (!instanced && inside)
		{
			inside = false;
			enteredAt = null;
			deaths = 0;
		}

		if (challenge != null && tick - challengeTick > TOB_WAIT_TICKS)
		{
			SeenChat.RaidLine line = challenge;
			challenge = null;
			return clear(line.raid, line.time, tick);
		}

		return null;
	}

	/** The player died. Counted only inside an instance. */
	void died()
	{
		if (inside)
		{
			deaths++;
		}
	}

	/** A raid's line. Returns the clear it ends, or null while it waits for another line or repeats one. */
	Clear line(SeenChat.RaidLine line, int tick)
	{
		if (line.challenge)
		{
			challenge = line;
			challengeTick = tick;
			return null;
		}

		Integer time = line.time;

		// The Theatre's challenge time is the time players compare, so it is the clear's time.
		if (challenge != null && challenge.raid.equals(line.raid))
		{
			time = challenge.time != null ? challenge.time : time;
			challenge = null;
		}

		return clear(line.raid, time, tick);
	}

	private Clear clear(String raid, Integer time, int tick)
	{
		if (raid.equals(lastRaid) && tick - lastClearTick <= REPEAT_TICKS)
		{
			return null;
		}

		lastRaid = raid;
		lastClearTick = tick;
		Clear clear = new Clear(raid, time, enteredAt, deaths);

		// Deaths after this belong to the next clear, which starts at a time not seen.
		deaths = 0;
		enteredAt = null;
		return clear;
	}

	void reset()
	{
		inside = false;
		enteredAt = null;
		deaths = 0;
		challenge = null;
		lastRaid = null;
	}
}

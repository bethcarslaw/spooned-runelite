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

/**
 * Tells each player kill once, from the signs the game gives of it. Loot on
 * the ground is one, but a Wilderness kill can put a loot key in the
 * inventory instead, or as well. Last Man Standing keeps a count of its own.
 */
final class PlayerKills
{
	/** Two signs this close together are of one kill. The loot falls a few ticks after the other signs. */
	static final int SAME_KILL_TICKS = 10;

	/** How long after a loot key fell to the ground a new one in the inventory is taken to be that one. */
	static final int PICK_UP_TICKS = 100;

	private enum Sign
	{
		LOOT,
		LOOT_KEY,
		LMS_COUNT
	}

	private int keysHeld;
	private int lmsCount;
	/** Loot keys that fell to the ground, and when. A full inventory has no room for one. Taking them is not a kill. */
	private int keysFallen;
	private int keysFellTick;
	private Sign lastSign;
	private int lastTick;

	/** Notes what the character has at login, before anything is counted. */
	void start(int keysHeld, int lmsCount)
	{
		this.keysHeld = keysHeld;
		this.lmsCount = lmsCount;
		keysFallen = 0;
		lastSign = null;
	}

	/**
	 * Loot fell where a player died. Returns whether that is a kill not
	 * counted yet, as each of these does.
	 *
	 * @param keys how many loot keys fell with it
	 */
	boolean loot(int keys, int tick)
	{
		if (keys > 0)
		{
			keysFallen = keys;
			keysFellTick = tick;
		}

		return isNew(Sign.LOOT, tick);
	}

	/** The inventory changed, and holds this many loot keys. However many more that is, it is one kill. */
	boolean lootKeys(int held, int tick)
	{
		int more = held - keysHeld;
		keysHeld = held;

		if (more > 0 && keysFallen > 0 && tick - keysFellTick <= PICK_UP_TICKS)
		{
			keysFallen -= more;
			return false;
		}

		return more > 0 && isNew(Sign.LOOT_KEY, tick);
	}

	/** The game's count of kills in this Last Man Standing game changed. It goes back to 0 for the next game. */
	boolean lmsCount(int count, int tick)
	{
		boolean more = count > lmsCount;
		lmsCount = count;
		return more && isNew(Sign.LMS_COUNT, tick);
	}

	private boolean isNew(Sign sign, int tick)
	{
		// The same sign twice is two kills, however close
		if (lastSign != null && sign != lastSign && tick - lastTick <= SAME_KILL_TICKS)
		{
			return false;
		}

		lastSign = sign;
		lastTick = tick;
		return true;
	}
}

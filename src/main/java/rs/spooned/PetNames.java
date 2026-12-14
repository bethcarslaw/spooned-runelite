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
 * Whether the game has named the pet that its pet message announced. The
 * message does not name the pet; the collection log does, a tick or two
 * later, when the pet is new to it, and the untradeable drop line can when
 * the pet is not. A pet that is never named cannot be claimed.
 *
 * A kill that brings a pet can also bring a new unique, which the collection
 * log names too. A pet never drops with a kill's loot, so an item that came
 * as loot is not taken for the pet while something else may still be named.
 * A pet that goes into the backpack can be counted in a chest's or an
 * activity's loot, though, so if nothing else is named that item is the pet.
 */
final class PetNames
{
	/** Ticks to wait for the game to name the pet. */
	static final int WINDOW_TICKS = 5;

	/** Tick of the pet message, or -1 when no pet is waiting for its name. */
	private int messageTick = -1;
	/** An item that also came as loot has been named since the message. */
	private boolean looted;

	/** The game's message for a pet the player received. */
	void petMessage(int tick)
	{
		messageTick = tick;
		looted = false;
	}

	/**
	 * The game named an item, which is the pet if one is waiting for its name.
	 *
	 * @param wasLooted the item also came as loot in the last few ticks
	 */
	void named(boolean wasLooted)
	{
		if (wasLooted)
		{
			looted = true;
		}
		else
		{
			clear();
		}
	}

	/** Whether a pet has come and is not named yet. */
	boolean isWaiting()
	{
		return messageTick >= 0;
	}

	/** Whether a pet has waited longer than the game takes to name it, with nothing named. Says so once. */
	boolean isUnnamed(int tick)
	{
		if (messageTick < 0 || tick - messageTick <= WINDOW_TICKS)
		{
			return false;
		}

		boolean unnamed = !looted;
		clear();
		return unnamed;
	}

	void clear()
	{
		messageTick = -1;
		looted = false;
	}
}

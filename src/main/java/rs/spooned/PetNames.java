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
 * Names the pet that the game's pet message announces. The message does not
 * name the pet; the collection log does, a tick or two later, when the pet
 * is new to it, and the untradeable drop line can when the pet is not.
 *
 * A kill that brings a pet can also bring a new unique, which the collection
 * log names too. A pet never drops with a kill's loot, so an item that came
 * as loot is not taken for the pet while something else may still be named.
 * A pet that goes into the backpack can be counted in a chest's or an
 * activity's loot, though, so if nothing else is named that item is the pet.
 */
final class PetNames
{
	/** Ticks to wait for the collection log to name the pet. */
	static final int WINDOW_TICKS = 5;

	/** Tick of the pet message, or -1 when no pet is waiting for its name. */
	private int messageTick = -1;
	/** The first item named since the message that also came as loot. */
	private String looted;

	/** The game's message for a pet the player received. */
	void petMessage(int tick)
	{
		messageTick = tick;
		looted = null;
	}

	/**
	 * A new collection log item. Returns its name if it is the pet, or null.
	 *
	 * @param wasLooted the item also came as loot in the last few ticks
	 */
	String collectionLog(String item, boolean wasLooted)
	{
		if (messageTick < 0)
		{
			return null;
		}

		if (wasLooted)
		{
			if (looted == null)
			{
				looted = item;
			}

			return null;
		}

		clear();
		return item;
	}

	/** Whether a pet has come and is not named yet. */
	boolean isWaiting()
	{
		return messageTick >= 0;
	}

	/** Whether the pet has waited for its name longer than the collection log takes. */
	boolean hasExpired(int tick)
	{
		return messageTick >= 0 && tick - messageTick > WINDOW_TICKS;
	}

	/**
	 * Stops waiting. Returns the pet's name when the only item named came as
	 * loot, or null when the collection log named nothing, as it does not for
	 * a pet the player has had before.
	 */
	String expire()
	{
		String pet = looted;
		clear();
		return pet;
	}

	void clear()
	{
		messageTick = -1;
		looted = null;
	}
}

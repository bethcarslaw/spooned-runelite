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

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Deduplicates a drop that arrives both as loot and as a new collection log
 * item (a chat message, a popup or both), in either order. Loot is only
 * compared with the collection log: the same item looted twice is two drops.
 */
final class RecentDrops
{
	/** The most game ticks between the loot and the collection log notification of one drop. */
	static final int WINDOW_TICKS = 10;

	private final Map<String, Integer> looted = new HashMap<>();
	// Items sent from the collection log whose loot has not arrived yet
	private final Map<String, Integer> claimedByLog = new HashMap<>();
	// Never expires: an item is new to the collection log only once
	private final Set<String> logged = new HashSet<>();

	/** Returns false if this drop was already sent from the collection log. */
	boolean shouldSendLoot(String item, int tick)
	{
		expire(tick);
		String key = key(item);
		looted.put(key, tick);
		return claimedByLog.remove(key) == null;
	}

	/** Returns false if the item is not new to the collection log, or this drop was already sent as loot. */
	boolean shouldSendCollectionLog(String item, int tick)
	{
		expire(tick);
		String key = key(item);

		if (!logged.add(key) || looted.containsKey(key))
		{
			return false;
		}

		claimedByLog.put(key, tick);
		return true;
	}

	/** Notes loot that is not sent as a claim, so that {@link #wasLooted} knows of it too. */
	void noteLoot(String item, int tick)
	{
		expire(tick);
		looted.put(key(item), tick);
	}

	/** Whether the item came as loot within the window, claimed or not. */
	boolean wasLooted(String item, int tick)
	{
		expire(tick);
		return looted.containsKey(key(item));
	}

	void clear()
	{
		looted.clear();
		claimedByLog.clear();
		logged.clear();
	}

	private void expire(int tick)
	{
		looted.values().removeIf(seen -> tick - seen > WINDOW_TICKS);
		claimedByLog.values().removeIf(seen -> tick - seen > WINDOW_TICKS);
	}

	private static String key(String item)
	{
		return Names.plain(item);
	}
}

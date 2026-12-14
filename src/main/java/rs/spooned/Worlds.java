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

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import net.runelite.api.WorldType;

/** Which worlds' play the official hiscores count. */
final class Worlds
{
	/**
	 * Worlds whose play is not on the main hiscores, or is not kept at all:
	 * Leagues and other seasonal worlds, Deadman, Hardcore Worlds, beta and
	 * tournament worlds, fresh start worlds, and the minigame worlds where
	 * nothing is saved. A kill count line from one says nothing the hiscores
	 * will confirm.
	 */
	private static final Set<WorldType> NOT_COUNTED = Collections.unmodifiableSet(EnumSet.of(
		WorldType.SEASONAL,
		WorldType.DEADMAN,
		WorldType.HARDCORE_MAIN,
		WorldType.BETA_WORLD,
		WorldType.TOURNAMENT_WORLD,
		WorldType.FRESH_START_WORLD,
		WorldType.NOSAVE_MODE,
		WorldType.QUEST_SPEEDRUNNING,
		WorldType.PVP_ARENA,
		WorldType.LAST_MAN_STANDING));

	private Worlds()
	{
	}

	/** Whether the hiscores count play on a world of these types. */
	static boolean countsOnHiscores(Set<WorldType> types)
	{
		return Collections.disjoint(types, NOT_COUNTED);
	}
}

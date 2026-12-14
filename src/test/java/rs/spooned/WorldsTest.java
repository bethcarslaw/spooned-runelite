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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;
import net.runelite.api.WorldType;
import org.junit.Test;

public class WorldsTest
{
	@Test
	public void countsPlayOnTheMainGamesWorlds()
	{
		assertTrue(Worlds.countsOnHiscores(EnumSet.noneOf(WorldType.class)));
		assertTrue(Worlds.countsOnHiscores(EnumSet.of(WorldType.MEMBERS)));
		assertTrue(Worlds.countsOnHiscores(EnumSet.of(WorldType.MEMBERS, WorldType.PVP)));
		assertTrue(Worlds.countsOnHiscores(EnumSet.of(WorldType.MEMBERS, WorldType.SKILL_TOTAL)));
	}

	@Test
	public void countsNothingFromWorldsWithHiscoresOfTheirOwnOrNone()
	{
		assertFalse(Worlds.countsOnHiscores(EnumSet.of(WorldType.MEMBERS, WorldType.SEASONAL)));
		assertFalse(Worlds.countsOnHiscores(EnumSet.of(WorldType.DEADMAN)));
		assertFalse(Worlds.countsOnHiscores(EnumSet.of(WorldType.MEMBERS, WorldType.HARDCORE_MAIN)));
		assertFalse(Worlds.countsOnHiscores(EnumSet.of(WorldType.BETA_WORLD)));
		assertFalse(Worlds.countsOnHiscores(EnumSet.of(WorldType.MEMBERS, WorldType.TOURNAMENT_WORLD)));
		assertFalse(Worlds.countsOnHiscores(EnumSet.of(WorldType.FRESH_START_WORLD)));
		assertFalse(Worlds.countsOnHiscores(EnumSet.of(WorldType.MEMBERS, WorldType.NOSAVE_MODE)));
	}
}

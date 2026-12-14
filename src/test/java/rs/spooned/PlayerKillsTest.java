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

import org.junit.Before;
import org.junit.Test;

/** One kill is counted once, whichever signs of it the game gives. */
public class PlayerKillsTest
{
	private final PlayerKills kills = new PlayerKills();

	@Before
	public void logIn()
	{
		// With a loot key from before, and the count of an earlier Last Man Standing game
		kills.start(1, 4);
	}

	@Test
	public void countsEachKillThatDropsItsLoot()
	{
		assertTrue(kills.loot(0, 100));
		assertTrue("two kills at once", kills.loot(0, 100));
	}

	@Test
	public void countsAKillThatGivesALootKey()
	{
		assertFalse("the key from before the login", kills.lootKeys(1, 100));
		assertTrue(kills.lootKeys(2, 200));
		assertFalse("the inventory changed again", kills.lootKeys(2, 201));
		assertTrue("several at once are one kill", kills.lootKeys(5, 300));
		assertFalse("the keys were used", kills.lootKeys(0, 400));
		assertTrue(kills.lootKeys(1, 500));
	}

	@Test
	public void countsAKeyAndTheLootThatFellWithItOnce()
	{
		assertTrue(kills.lootKeys(2, 100));
		assertFalse(kills.loot(0, 104));
		assertTrue("another kill", kills.loot(0, 105 + PlayerKills.SAME_KILL_TICKS));
	}

	@Test
	public void doesNotCountPickingUpAKeyThatFell()
	{
		// A full inventory: the key falls with the rest, and is taken once there is room
		assertTrue(kills.loot(1, 100));
		assertFalse(kills.lootKeys(2, 140));
		assertTrue(kills.lootKeys(3, 150));

		// The victim's own keys can fall too, and are picked up one by one
		assertTrue(kills.loot(2, 300));
		assertFalse(kills.lootKeys(4, 310));
		assertFalse(kills.lootKeys(5, 312));
	}

	@Test
	public void countsTheKillsOfEachLastManStandingGame()
	{
		assertFalse("a new game", kills.lmsCount(0, 90));
		assertTrue(kills.lmsCount(1, 100));
		assertFalse("its loot", kills.loot(0, 103));
		assertTrue(kills.lmsCount(2, 106));
		assertFalse("the next game", kills.lmsCount(0, 900));
		assertTrue(kills.lmsCount(1, 1000));
	}
}

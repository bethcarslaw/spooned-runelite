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

import org.junit.Test;

public class RecentDropsTest
{
	private final RecentDrops recentDrops = new RecentDrops();

	@Test
	public void sendsTheLootAndNotTheCollectionLogMessageAfterIt()
	{
		assertTrue(recentDrops.shouldSendLoot("Tanzanite fang", 100));
		assertFalse(recentDrops.shouldSendCollectionLog("Tanzanite fang", 101));
	}

	@Test
	public void sendsTheCollectionLogMessageAndNotTheLootAfterIt()
	{
		assertTrue(recentDrops.shouldSendCollectionLog("Tanzanite fang", 100));
		assertFalse(recentDrops.shouldSendLoot("tanzanite fang", 100));
	}

	@Test
	public void sendsBothWhenFarApart()
	{
		assertTrue(recentDrops.shouldSendLoot("Tanzanite fang", 100));
		assertTrue(recentDrops.shouldSendCollectionLog("Tanzanite fang", 100 + RecentDrops.WINDOW_TICKS + 1));
	}

	@Test
	public void sendsTheCollectionLogOnceWhenItsMessageAndPopupBothNameIt()
	{
		assertTrue(recentDrops.shouldSendCollectionLog("Pet snakeling", 100));
		assertFalse(recentDrops.shouldSendCollectionLog("Pet snakeling", 100));
	}

	@Test
	public void comparesNamesAsTheWebsiteDoes()
	{
		assertTrue(recentDrops.shouldSendLoot("Kril's godsword", 100));
		assertFalse(recentDrops.shouldSendCollectionLog("K'ril's godsword", 100));
	}

	@Test
	public void sendsASecondDropOfAnItemTheCollectionLogJustClaimed()
	{
		assertTrue(recentDrops.shouldSendCollectionLog("Ancient shard", 100));
		// The loot that is the same drop, then another of it straight after.
		assertFalse(recentDrops.shouldSendLoot("Ancient shard", 100));
		assertTrue(recentDrops.shouldSendLoot("Ancient shard", 102));
	}

	@Test
	public void sendsASecondDropOfAnItemWhoseLootWasClaimedFirst()
	{
		assertTrue(recentDrops.shouldSendLoot("Ancient shard", 100));
		assertFalse(recentDrops.shouldSendCollectionLog("Ancient shard", 100));
		assertTrue(recentDrops.shouldSendLoot("Ancient shard", 102));
	}

	@Test
	public void neverSendsTheCollectionLogTwiceHoweverLateItsPopupComes()
	{
		assertTrue(recentDrops.shouldSendCollectionLog("Pet snakeling", 100));
		// Popups queue behind one another, so this one can be a long way behind its chat line.
		assertFalse(recentDrops.shouldSendCollectionLog("Pet snakeling", 100 + RecentDrops.WINDOW_TICKS * 20));
	}

	@Test
	public void sendsTheSameItemTwiceAsLoot()
	{
		assertTrue(recentDrops.shouldSendLoot("Ancient shard", 100));
		assertTrue(recentDrops.shouldSendLoot("Ancient shard", 101));
	}

	@Test
	public void knowsLootThatWasNotClaimed()
	{
		recentDrops.noteLoot("Draconic visage", 100);

		assertTrue(recentDrops.wasLooted("Draconic visage", 101));
		assertTrue(recentDrops.wasLooted("draconic visage", 100 + RecentDrops.WINDOW_TICKS));
		assertFalse(recentDrops.wasLooted("Draconic visage", 101 + RecentDrops.WINDOW_TICKS));
		assertFalse(recentDrops.wasLooted("Vorki", 101));
	}

	@Test
	public void knowsLootThatWasClaimed()
	{
		recentDrops.shouldSendLoot("Tanzanite fang", 100);

		assertTrue(recentDrops.wasLooted("Tanzanite fang", 100));
	}

	@Test
	public void forgetsEverythingOnClear()
	{
		recentDrops.shouldSendLoot("Tanzanite fang", 100);
		recentDrops.clear();

		assertTrue(recentDrops.shouldSendCollectionLog("Tanzanite fang", 100));
	}
}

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

/** Whether the game named the pet its message announced. */
public class PetNamesTest
{
	private final PetNames pets = new PetNames();

	@Test
	public void takesTheNextNewItemForThePet()
	{
		pets.petMessage(100);
		assertTrue(pets.isWaiting());

		pets.named(false);
		assertFalse(pets.isWaiting());
		assertFalse(pets.isUnnamed(200));
	}

	@Test
	public void waitsForNoPetWithoutTheGamesMessage()
	{
		pets.named(true);

		assertFalse(pets.isWaiting());
		assertFalse(pets.isUnnamed(200));
	}

	@Test
	public void doesNotTakeTheKillsNewUniqueForThePet()
	{
		// A first visage and Vorki from one kill: the visage came with the loot, the pet did not
		pets.petMessage(100);

		pets.named(true);
		assertTrue(pets.isWaiting());

		pets.named(false);
		assertFalse(pets.isWaiting());
	}

	@Test
	public void takesAnItemThatCameAsLootWhenNothingElseIsNamed()
	{
		// A pet put in the backpack is counted in an activity's loot, which reads the inventory
		pets.petMessage(100);
		pets.named(true);

		assertFalse(pets.isUnnamed(101 + PetNames.WINDOW_TICKS));
		assertFalse(pets.isWaiting());
	}

	@Test
	public void saysOnceThatAPetWasNeverNamed()
	{
		// A pet the player has had before is not new to the collection log
		pets.petMessage(100);

		assertFalse(pets.isUnnamed(100 + PetNames.WINDOW_TICKS));
		assertTrue(pets.isUnnamed(101 + PetNames.WINDOW_TICKS));
		assertFalse(pets.isUnnamed(102 + PetNames.WINDOW_TICKS));
	}

	@Test
	public void startsAgainForASecondPet()
	{
		pets.petMessage(100);
		pets.named(true);
		pets.petMessage(300);

		assertTrue("the item named for the first pet is forgotten", pets.isUnnamed(400));
	}
}

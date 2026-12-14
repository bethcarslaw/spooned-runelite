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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Which collection log item is the pet the game's message announced. */
public class PetNamesTest
{
	private final PetNames pets = new PetNames();

	@Test
	public void takesTheNextNewItemForThePet()
	{
		pets.petMessage(100);

		assertEquals("Baby mole", pets.collectionLog("Baby mole", false));
		assertNull("only the one item is the pet", pets.collectionLog("Mole claw", false));
	}

	@Test
	public void namesNoPetWithoutTheGamesMessage()
	{
		assertNull(pets.collectionLog("Draconic visage", false));
	}

	@Test
	public void doesNotTakeTheKillsNewUniqueForThePet()
	{
		// A first visage and Vorki from one kill: the visage came with the loot, the pet did not
		pets.petMessage(100);

		assertNull(pets.collectionLog("Draconic visage", true));
		assertEquals("Vorki", pets.collectionLog("Vorki", false));
	}

	@Test
	public void takesAnItemThatCameAsLootWhenNothingElseIsNamed()
	{
		// A pet put in the backpack is counted in an activity's loot, which reads the inventory
		pets.petMessage(100);
		assertNull(pets.collectionLog("Tiny tempor", true));
		// And the popup names it again
		assertNull(pets.collectionLog("Tiny tempor", true));

		assertFalse(pets.hasExpired(100 + PetNames.WINDOW_TICKS));
		assertTrue(pets.hasExpired(101 + PetNames.WINDOW_TICKS));
		assertEquals("Tiny tempor", pets.expire());
		assertFalse(pets.hasExpired(101 + PetNames.WINDOW_TICKS));
	}

	@Test
	public void givesUpOnAPetTheCollectionLogNeverNames()
	{
		// A pet the player has had before is not new to the collection log
		pets.petMessage(100);

		assertTrue(pets.hasExpired(200));
		assertNull(pets.expire());
		assertFalse(pets.hasExpired(200));
	}

	@Test
	public void namesThePetOnceWhenItsChatLineAndPopupBothNameIt()
	{
		pets.petMessage(100);

		assertEquals("Pet snakeling", pets.collectionLog("Pet snakeling", false));
		assertNull(pets.collectionLog("Pet snakeling", false));
	}

	@Test
	public void startsAgainForASecondPet()
	{
		pets.petMessage(100);
		pets.collectionLog("Draconic visage", true);
		pets.petMessage(300);

		assertTrue(pets.hasExpired(400));
		assertNull("the first pet's candidate is forgotten", pets.expire());
	}
}

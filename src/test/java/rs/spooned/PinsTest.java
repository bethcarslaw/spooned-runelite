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
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class PinsTest
{
	@Test
	public void pinsAndUnpinsATile()
	{
		Pins pins = Pins.NONE.toggle("b1", "zulrah");
		assertTrue(pins.has("b1", "zulrah"));
		assertFalse(pins.has("b2", "zulrah"));

		assertFalse(pins.toggle("b1", "zulrah").has("b1", "zulrah"));
	}

	@Test
	public void pinsNoMoreThanThreeOnOneBoard()
	{
		Pins pins = Pins.NONE.toggle("b1", "a").toggle("b1", "b").toggle("b1", "c");
		assertTrue(pins.isFull("b1"));

		Pins same = pins.toggle("b1", "d");
		assertFalse(same.has("b1", "d"));
		assertEquals(pins.serialize(), same.serialize());
	}

	@Test
	public void aFullBoardLeavesRoomOnAnother()
	{
		// Pins from a bingo that has ended must not stop the next bingo's tiles being pinned.
		Pins pins = Pins.NONE.toggle("old", "a").toggle("old", "b").toggle("old", "c");
		assertFalse(pins.isFull("new"));
		assertTrue(pins.toggle("new", "a").has("new", "a"));
	}

	@Test
	public void dropsTheOldestPastWhatIsKept()
	{
		Pins pins = Pins.NONE;

		for (int bingo = 0; bingo <= Pins.MAX_KEPT; bingo++)
		{
			pins = pins.toggle("b" + bingo, "tile");
		}

		assertFalse(pins.has("b0", "tile"));
		assertTrue(pins.has("b" + Pins.MAX_KEPT, "tile"));
	}

	@Test
	public void keepsThemAsSavedInTheOrderPinned()
	{
		Pins pins = Pins.parse(Pins.NONE.toggle("b1", "scaly").toggle("b2", "hilt").toggle("b1", "barrows").serialize());

		assertEquals(Arrays.asList("scaly", "barrows"), pins.tilesOf("b1"));
		assertEquals(Collections.singletonList("hilt"), pins.tilesOf("b2"));
	}

	@Test
	public void setsWhatIsPinnedOnOneBoardOnly()
	{
		Pins pins = Pins.NONE.toggle("b1", "a").toggle("b2", "x").set("b1", Arrays.asList("b", "c"));

		assertEquals(Arrays.asList("b", "c"), pins.tilesOf("b1"));
		assertEquals(Collections.singletonList("x"), pins.tilesOf("b2"));
		assertEquals(Collections.emptyList(), pins.set("b1", Collections.emptyList()).tilesOf("b1"));
	}

	@Test
	public void keepsTheRandomEventPinnedBesideTheTiles()
	{
		Pins full = Pins.NONE.toggle("b1", "a").toggle("b1", "b").toggle("b1", "c");
		Pins pins = full.toggle("b1", Pins.RANDOM);

		assertTrue("takes no tile's place", pins.has("b1", Pins.RANDOM));
		assertEquals(Arrays.asList("a", "b", "c"), pins.tilesOf("b1"));
		assertTrue("stays as the tiles change", pins.set("b1", Collections.singletonList("d")).has("b1", Pins.RANDOM));
		assertFalse(pins.toggle("b1", Pins.RANDOM).has("b1", Pins.RANDOM));
		assertTrue("and is saved", Pins.parse(pins.serialize()).has("b1", Pins.RANDOM));
	}

	@Test
	public void dropsTheContractsThatHaveClosed()
	{
		String tiles = "\"tiles\":[{\"id\":\"quartz\",\"position\":1},{\"id\":\"zalcano\",\"position\":2}]";
		Boards.Board contracts = new Gson().fromJson("{\"bingo\":{\"id\":\"b1\"}," + tiles
			+ ",\"contracts\":{\"open\":[{\"tile\":2}]}}", Boards.Board.class);
		Boards.Board bingo = new Gson().fromJson("{\"bingo\":{\"id\":\"b2\"}," + tiles + "}", Boards.Board.class);
		Pins pins = Pins.NONE.toggle("b1", "quartz").toggle("b1", "zalcano").toggle("b2", "quartz")
			.withoutClosedContracts(Arrays.asList(contracts, bingo));

		assertEquals(Collections.singletonList("zalcano"), pins.tilesOf("b1"));
		assertEquals(Collections.singletonList("quartz"), pins.tilesOf("b2"));
	}

	@Test
	public void skipsWhatIsNotAPinWhenRead()
	{
		Pins pins = Pins.parse(" b1/a ,, nonsense, b1/a, b1/b, b1/c, b1/d");

		assertEquals("b1/a,b1/b,b1/c,b1/d", pins.serialize());
		assertEquals(Collections.emptyList(), Pins.parse(null).tilesOf("b1"));
	}
}

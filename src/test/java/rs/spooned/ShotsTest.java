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
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

/** Which of a claim's screenshots are kept, and in what order they are sent. */
public class ShotsTest
{
	private static final Instant AT = Instant.parse("2026-12-01T19:58:00Z");
	private static final byte[] PNG = {1, 2, 3};

	@Test
	public void keepsTheFirstLapTheLastAndTheLastOnesDoubleTake()
	{
		Shots shots = new Shots(true);

		Shots.Shot first = taken(shots, shots.next(AT));
		Shots.Shot firstAgain = taken(shots, shots.doubleTake(first, AT.plusSeconds(5)));
		assertEquals(Arrays.asList("first", "double"), kinds(shots));

		// The second lap replaces the first's double take: only the latest lap keeps one.
		Shots.Shot second = taken(shots, shots.next(AT.plusSeconds(60)));
		assertFalse(shots.has(firstAgain));
		taken(shots, shots.doubleTake(second, AT.plusSeconds(65)));

		Shots.Shot third = taken(shots, shots.next(AT.plusSeconds(120)));
		assertFalse(shots.has(second));
		taken(shots, shots.doubleTake(third, AT.plusSeconds(125)));

		assertEquals(Arrays.asList("first", "last", "double"), kinds(shots));
		assertSame(first, shots.taken().get(0));
		assertSame(third, shots.taken().get(1));
		// A first that a last has replaced as the latest takes no double take of its own.
		assertNull(shots.doubleTake(first, AT));
	}

	@Test
	public void neverPutsALaterLapFirst()
	{
		Shots shots = new Shots(false);
		Shots.Shot first = shots.next(AT);
		taken(shots, shots.next(AT.plusSeconds(60)));

		// The first lap's picture never came: the next lap is the last, not a new first.
		shots.failed(first);
		Shots.Shot third = taken(shots, shots.next(AT.plusSeconds(120)));

		assertEquals(Arrays.asList("last"), kinds(shots));
		assertSame(third, shots.taken().get(0));
	}

	@Test
	public void takesNoDoubleTakeWhereTheEventAsksForNone()
	{
		Shots shots = new Shots(false);
		Shots.Shot first = taken(shots, shots.next(AT));

		assertNull(shots.doubleTake(first, AT));
		assertEquals(1, shots.taken().size());
	}

	@Test
	public void waitsForEveryPictureStillToCome()
	{
		Shots shots = new Shots(true);
		Shots.Shot completion = shots.completion(AT);

		assertTrue(shots.isWaiting());
		taken(shots, completion);
		Shots.Shot again = shots.doubleTake(completion, AT.plusSeconds(5));
		assertTrue("the double take is waited for too", shots.isWaiting());

		shots.taken(again, PNG);
		assertFalse(shots.isWaiting());
		assertEquals(Arrays.asList("completion", "double"), kinds(shots));
		assertNull("one completion", shots.completion(AT));
	}

	@Test
	public void dropsAPictureThatNeverCame()
	{
		Shots shots = new Shots(true);
		Shots.Shot completion = taken(shots, shots.completion(AT));
		Shots.Shot again = shots.doubleTake(completion, AT.plusSeconds(5));

		shots.failed(again);
		assertFalse(shots.isWaiting());
		assertEquals(1, shots.taken().size());

		// After a logout, nothing still to come is waited for.
		Shots session = new Shots(false);
		session.next(AT);
		session.dropWaiting();
		assertFalse(session.isWaiting());
		assertTrue(session.taken().isEmpty());
	}

	@Test
	public void keepsTheBiggestDropsWithTheirDoubleTakes()
	{
		Shots shots = new Shots(true);
		Shots.Shot small = taken(shots, shots.drop(AT, 1_000_000));
		taken(shots, shots.doubleTake(small, AT.plusSeconds(5)));
		Shots.Shot big = taken(shots, shots.drop(AT.plusSeconds(60), 5_000_000));
		taken(shots, shots.doubleTake(big, AT.plusSeconds(65)));

		// Full: four pictures. A smaller drop gets none.
		assertNull(shots.drop(AT.plusSeconds(120), 900_000));

		// A bigger one takes the place of the smallest, with its double take.
		Shots.Shot bigger = taken(shots, shots.drop(AT.plusSeconds(180), 40_000_000));
		assertFalse(shots.has(small));
		taken(shots, shots.doubleTake(bigger, AT.plusSeconds(185)));

		assertEquals(Arrays.asList("drop", "double", "drop", "double"), kinds(shots));
		assertSame(big, shots.taken().get(0));
		assertSame(bigger, shots.taken().get(2));
	}

	@Test
	public void picturesADropOnlyWhereItsDoubleTakeHasRoomToo()
	{
		Shots shots = new Shots(true);

		// Asked for together, before any picture comes: each holds a place for its double take.
		assertTrue(shots.drop(AT, 3) != null);
		assertTrue(shots.drop(AT, 2) != null);
		assertNull(shots.drop(AT, 1));

		Shots alone = new Shots(false);

		for (int drop = 1; drop <= Shots.MAX; drop++)
		{
			assertTrue(alone.drop(AT, drop) != null);
		}

		assertNull(alone.drop(AT, 0));
	}

	@Test
	public void sendsAsManyPicturesAsFitInOneClaim()
	{
		Shots shots = new Shots(false);
		List<Shots.Shot> pictures = new ArrayList<>();

		for (int drop = 0; drop < Shots.MAX; drop++)
		{
			Shots.Shot shot = shots.drop(AT, drop + 1);
			shots.taken(shot, new byte[10]);
			pictures.add(shot);
		}

		assertEquals(4, Shots.fit(pictures, 1000).size());
		assertEquals("in order, while they fit", 2, Shots.fit(pictures, 25).size());
		assertEquals("drop", Shots.describe(pictures).get(0).kind);
		assertEquals("2026-12-01T19:58:00.000Z", Shots.describe(pictures).get(0).at);
	}

	private static Shots.Shot taken(Shots shots, Shots.Shot shot)
	{
		shots.taken(shot, PNG);
		return shot;
	}

	private static List<String> kinds(Shots shots)
	{
		List<String> kinds = new ArrayList<>();

		for (Shots.Shot shot : shots.taken())
		{
			kinds.add(shot.kind.wire);
		}

		return kinds;
	}
}

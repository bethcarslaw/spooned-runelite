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

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;

/** The diaries a character had already completed at login, from the game's varbits. */
public class DiariesTest
{
	@Test
	public void readsEachAreaAndTierFromItsVarbit()
	{
		Map<Integer, Integer> varbits = new HashMap<>();
		varbits.put(VarbitID.VARROCK_DIARY_HARD_COMPLETE, 1);
		varbits.put(VarbitID.KOUREND_DIARY_EASY_COMPLETE, 1);

		Set<String> done = Diaries.completed(id -> varbits.getOrDefault(id, 0));

		assertEquals(2, done.size());
		assertTrue(done.contains(Diaries.key("Varrock", "Hard")));
		assertTrue(done.contains(Diaries.key("Kourend and Kebos", "Easy")));
		assertFalse(done.contains(Diaries.key("Varrock", "Elite")));
	}

	@Test
	public void readsKaramjasFirstThreeAsCompleteAtTwo()
	{
		Map<Integer, Integer> varbits = new HashMap<>();
		varbits.put(VarbitID.ATJUN_EASY_DONE, 2);
		varbits.put(VarbitID.ATJUN_MED_DONE, 1);
		varbits.put(VarbitID.KARAMJA_DIARY_ELITE_COMPLETE, 1);

		Set<String> done = Diaries.completed(id -> varbits.getOrDefault(id, 0));

		assertTrue(done.contains(Diaries.key("Karamja", "Easy")));
		assertFalse(done.contains(Diaries.key("Karamja", "Medium")));
		assertTrue(done.contains(Diaries.key("Karamja", "Elite")));
	}

	@Test
	public void namesADiaryTheSameWayWhateverTheWording()
	{
		assertEquals("lumbridge & draynor/hard", Diaries.key("Lumbridge and Draynor", "Hard"));
		assertEquals(Diaries.key("Lumbridge & Draynor", "hard"), Diaries.key("Lumbridge and Draynor", "Hard"));
	}
}

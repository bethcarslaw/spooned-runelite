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

/** The game's lines about laps, raids, combat tasks and diaries, tags already removed. */
public class SeenChatTest
{
	@Test
	public void readsALapAndTheGamesCount()
	{
		SeenChat.Lap lap = SeenChat.lap("Your Ardougne Rooftop lap count is: 1,216.");

		assertEquals("Ardougne Rooftop", lap.course);
		assertEquals(1216, lap.count);
		assertEquals("Seers' Village Rooftop", SeenChat.lap("Your Seers' Village Rooftop lap count is: 3.").course);
		assertEquals(7, SeenChat.lap("Your Prifddinas Agility Course lap count is: 7").count);
	}

	@Test
	public void readsNoLapFromOtherCounts()
	{
		assertNull(SeenChat.lap("Your Vorkath kill count is: 312."));
		assertNull(SeenChat.lap("Your completed Chambers of Xeric count is: 51."));
		// Only the game's own wording, from the start of the line.
		assertNull(SeenChat.lap("Kestrel: Your Ardougne Rooftop lap count is: 1,216."));
		assertNull(SeenChat.lap("Your Ardougne Rooftop lap count is: 99,999,999,999."));
	}

	@Test
	public void readsAChambersClearWithItsDuration()
	{
		SeenChat.RaidLine line = SeenChat.raid(
			"Congratulations - your raid is complete!Team size: 3 players Duration: 25:30.60 Personal best: 24:10.20");

		assertEquals(SeenChat.CHAMBERS, line.raid);
		assertEquals(Integer.valueOf(153060), line.time);
		assertFalse(line.challenge);
		assertEquals(Integer.valueOf(216460), SeenChat.raid(
			"Congratulations - your raid is complete!Team size: Solo Duration: 36:04.60 (new personal best)").time);
		assertNull(SeenChat.raid("Congratulations - your raid is complete!").time);
	}

	@Test
	public void readsTheTheatresChallengeAndTotalTimes()
	{
		SeenChat.RaidLine challenge = SeenChat.raid("Wave 'The Final Challenge' (Normal Mode) complete!"
			+ "Duration: 7:42.60 (new personal best)Theatre of Blood completion time: 21:33.60 (new personal best)");
		SeenChat.RaidLine total = SeenChat.raid("Theatre of Blood total completion time: 24:01.20. Personal best: 23:00.00");

		assertEquals(SeenChat.THEATRE, challenge.raid);
		assertEquals(Integer.valueOf(129360), challenge.time);
		assertTrue(challenge.challenge);
		assertEquals(SeenChat.THEATRE, total.raid);
		assertEquals(Integer.valueOf(144120), total.time);
		assertFalse(total.challenge);
		assertEquals(SeenChat.THEATRE,
			SeenChat.raid("Theatre of Blood: Hard Mode total completion time: 30:00 (new personal best)").raid);
	}

	@Test
	public void readsTheTombsWholeRaidButNeverARoom()
	{
		SeenChat.RaidLine line = SeenChat.raid("Tombs of Amascut: Expert Mode total completion time: 27:30 (new personal best)");

		assertEquals(SeenChat.TOMBS, line.raid);
		assertEquals(Integer.valueOf(165000), line.time);
		assertEquals(SeenChat.TOMBS, SeenChat.raid("Tombs of Amascut total completion time: 29:45.60. Personal best: 25:08.40").raid);
		assertNull(SeenChat.raid("Challenge complete: The Wardens. Duration: 4:12. Personal best: 3:40"));
		assertNull(SeenChat.raid("Your completed Tombs of Amascut count is: 12."));
	}

	@Test
	public void readsACombatTaskWithItsTierAndPoints()
	{
		SeenChat.CombatTask task = SeenChat.combatTask(
			"Congratulations, you've completed an elite combat task: Perfect Zulrah (4 points).");

		assertEquals("Perfect Zulrah", task.name);
		assertEquals("Elite", task.tier);
		assertEquals(4, task.points);

		SeenChat.CombatTask easy = SeenChat.combatTask("Congratulations, you've completed an easy combat task: Noxious Foe (1 point).");
		assertEquals("Easy", easy.tier);
		assertEquals(1, easy.points);
	}

	@Test
	public void readsTheGamesNumberForATask()
	{
		SeenChat.CombatTask line = SeenChat.combatTask(GameChat.plain("CA_ID:398|Congratulations, you've completed"
			+ " an easy combat task: @ach_comp@Into the Den of Giants</col> (1 point)."));

		assertEquals(Integer.valueOf(398), line.id);
		assertEquals("Into the Den of Giants", line.name);
		assertEquals("Easy", line.tier);
		assertNull(SeenChat.combatTask("Congratulations, you've completed a hard combat task: Whack-a-Mole.").id);
	}

	@Test
	public void givesATaskWithoutPointsItsTiersPoints()
	{
		SeenChat.CombatTask task = SeenChat.combatTask("Congratulations, you've completed a master combat task: Wardens Expert.");

		assertEquals("Wardens Expert", task.name);
		assertEquals("Master", task.tier);
		assertEquals(5, task.points);
		assertNull(SeenChat.combatTask("Congratulations, you've completed a legendary combat task: Nothing."));
	}

	@Test
	public void readsADiaryInTheWebsitesWords()
	{
		SeenChat.Diary diary = SeenChat.diary("Congratulations! You have completed all of the hard tasks in the Varrock"
			+ " area. Speak to Toby to claim your reward.");

		assertEquals("Varrock", diary.area);
		assertEquals("Hard", diary.tier);
		assertEquals("Kourend & Kebos", SeenChat.diary(
			"Congratulations! You have completed all of the elite tasks in the Kourend and Kebos area.").area);
		assertEquals("Lumbridge & Draynor", SeenChat.diary(
			"Congratulations! You have completed all of the easy tasks in the Lumbridge & Draynor area.").area);
		assertNull(SeenChat.diary("Congratulations! You have completed all of the starter tasks in the Varrock area."));
	}

	@Test
	public void namesADiarysAreaWhenTheGameNamesItDifferently()
	{
		// The game's own wording, from Dink's tests
		assertEquals("Western Provinces", SeenChat.diary("Congratulations! You have completed all of the hard tasks in the"
			+ " Western Province area. Speak to the Elder Gnome child at the Gnome Stronghold to claim your reward.").area);
		assertEquals("Fremennik", SeenChat.diaryArea("Fremennik Province"));
		assertEquals("Kourend & Kebos", SeenChat.diaryArea("Kourend"));

		for (String area : SeenChat.DIARY_AREAS)
		{
			assertEquals(area, SeenChat.diaryArea(area));
		}

		assertEquals("Varlamore", SeenChat.diaryArea("Varlamore"));
	}
}

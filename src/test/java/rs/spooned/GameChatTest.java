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

import net.runelite.api.ChatMessageType;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.gameval.ItemID;

import org.junit.Test;

public class GameChatTest
{
	@Test
	public void readsTheBossOfAKillCount()
	{
		assertEquals("Vorkath", GameChat.killCount("Your Vorkath kill count is: 312.").boss);
		assertEquals("Chambers of Xeric", GameChat.killCount("Your completed Chambers of Xeric count is: 51.").boss);
		assertEquals("Gauntlet", GameChat.killCount("Your Gauntlet completion count is: 10.").boss);
		assertEquals("Wintertodt", GameChat.killCount("Your subdued Wintertodt count is: 1,204.").boss);
		assertEquals("Tombs of Amascut: Expert Mode",
			GameChat.killCount("Your completion count for Tombs of Amascut: Expert Mode is: 7.").boss);
	}

	@Test
	public void readsTheCountOfAKillCount()
	{
		assertKillCount("Vorkath", 312, "Your Vorkath kill count is: 312.");
		// A raid's completion count is its kill count, as the hiscores count raids.
		assertKillCount("Chambers of Xeric", 51, "Your completed Chambers of Xeric count is: 51.");
		assertKillCount("Theatre of Blood: Hard Mode", 4, "Your completed Theatre of Blood: Hard Mode count is: 4.");
		assertKillCount("Tombs of Amascut: Expert Mode", 7,
			"Your completion count for Tombs of Amascut: Expert Mode is: 7.");
		assertKillCount("Wintertodt", 1204, "Your subdued Wintertodt count is: 1,204.");
		assertKillCount("Barrows chest", 77, "Your Barrows chest count is: 77.");
		// No count the game gives is that long.
		assertNull(GameChat.killCount("Your Vorkath kill count is: 12345678901."));
		assertNull(GameChat.killCount("Fight duration: 1:42.60 (new personal best)"));
	}

	/** The game has changed how it marks up its lines before, and each way has to read the same. */
	@Test
	public void readsALineHoweverTheGameMarksItUp()
	{
		for (String message : new String[]{
			"Your Zulrah kill count is: <col=ff0000>1,204</col>.",
			"Your Zulrah kill count is:<col=ff0000>1,204</col>.",
			"Your Zulrah kill count is: @mes_hl_red@1,204</col>.",
			"Your Zulrah kill count is: @or1@1,204</col>.",
			"<int_0=1204>Your Zulrah kill count is: <col=ff0000><int_0:spacer></col>.",
			"<str_boss_0=Zulrah><int_0=1204>Your <str_boss_0> kill count is: <int_0>."})
		{
			assertKillCount("Zulrah", 1204, GameChat.plain(message));
		}
	}

	@Test
	public void fillsInTheValuesALineCarriesInItsTags()
	{
		// One of the game's own, where a later value replaces an earlier one of the same name
		assertEquals("Zezima received a drop: 6 x Dragon platelegs (965346 coins).", GameChat.plain("<img=10>Zezima received"
			+ " a drop: <int_0=6><int_0:spacer> x Dragon platelegs<int_0=965346> (<int_0:spacer> coins)."));
		assertEquals("A value never set: .", GameChat.plain("A value never set: <int_0>."));
		assertEquals("It costs $5", GameChat.plain("<str_price=$5>It costs <str_price>"));
	}

	@Test
	public void takesOnlyTheGamesOwnLines()
	{
		String pet = "You have a funny feeling like you're being followed.";

		assertTrue(GameChat.isFromGame(line(ChatMessageType.GAMEMESSAGE, null, pet)));
		assertTrue(GameChat.isFromGame(line(ChatMessageType.SPAM, "", pet)));
		assertTrue(GameChat.isFromGame(line(ChatMessageType.FRIENDSCHATNOTIFICATION, null, pet)));
		assertFalse("another player's words", GameChat.isFromGame(line(ChatMessageType.PUBLICCHAT, null, pet)));
		assertFalse("another plugin's line", GameChat.isFromGame(line(ChatMessageType.GAMEMESSAGE, "runelite", pet)));
	}

	private static ChatMessage line(ChatMessageType type, String sender, String message)
	{
		return new ChatMessage(null, type, "", message, sender, 0);
	}

	@Test
	public void readsTheItemOfAnUntradeableDrop()
	{
		assertEquals("Pet snakeling", GameChat.untradeableDrop("Untradeable drop: Pet snakeling"));
		assertNull(GameChat.untradeableDrop("Valuable drop: Tanzanite fang (2,500,000 coins)"));
	}

	@Test
	public void leavesOtherMessagesAlone()
	{
		assertNull(GameChat.killCount("You have a funny feeling like you are being followed."));
		assertNull(GameChat.collectionLogItem("Valuable drop: Tanzanite fang (2,500,000 coins)"));
	}

	private static void assertKillCount(String boss, int count, String message)
	{
		GameChat.KillCount killCount = GameChat.killCount(message);

		assertEquals(boss, killCount.boss);
		assertEquals(count, killCount.count);
	}

	@Test
	public void readsTheTimeOfANewPersonalBest()
	{
		assertKillTime(10260, true, "Fight duration: 1:42.60 (new personal best)");
		assertKillTime(153000, true, "Team size: Solo Duration: 25:30 (new personal best)");
		assertKillTime(37200, true, "Corrupted challenge duration: 6:12 (new personal best)");
		assertKillTime(153050, true, "The Fractured Archive: Total completion time: 25:30.50 (new personal best)");
	}

	@Test
	public void readsTheTimeOfAKillThatIsNotAPersonalBest()
	{
		// The kill's own time, not the personal best that follows it.
		assertKillTime(9520, false, "Fight duration: 1:35.20. Personal best: 1:30.00");
		assertKillTime(9500, false, "Fight duration: 1:35. Personal best: 1:30");
		assertKillTime(153000, false, "Team size: Solo Duration: 25:30.00 Personal best: 24:00.00");
		assertKillTime(37200, false, "Corrupted challenge duration: 6:12. Personal best: 5:58");
	}

	@Test
	public void skipsATotalTimeThatIsNotTheRaidsOwn()
	{
		assertNull(GameChat.killTime("Theatre of Blood total completion time: 20:00.00 (new personal best)"));
		assertNull(GameChat.killTime("Theatre of Blood total completion time: 20:00.00. Personal best: 19:00.00"));
		// Never a time the game could not have written, however much it looks like one.
		assertNull(GameChat.killTime("Fight duration: 1::42 (new personal best)"));
		assertNull(GameChat.killTime("Fight duration: 1:42.60"));
	}

	/** Both lines of one real clear, as the game sent them. */
	@Test
	public void timesATombsClearByItsTotal()
	{
		assertNull(GameChat.killTime(GameChat.plain("Challenge complete: The Wardens. Duration: <col=ff0000>4:04.20</col>"
			+ "<br>Tombs of Amascut: Entry Mode challenge completion time: <col=ff0000>14:45.00</col> (new personal best)")));
		assertEquals(110580, GameChat.killTime(GameChat.plain(
			"Tombs of Amascut: Entry Mode total completion time: <col=ff0000>18:25.80</col> (new personal best)")).time);
	}

	@Test
	public void readsTheTimeOfAWholeRaid()
	{
		// Formats from Dink's KillCountNotifierTest. Tags removed, so lines run together.
		assertKillTime(165000, true, "Tombs of Amascut: Expert Mode total completion time: 27:30 (new personal best)");
		assertKillTime(178560, false, "Tombs of Amascut total completion time: 29:45.60. Personal best: 25:08.40");
		assertKillTime(216460, false,
			"Congratulations - your raid is complete!Team size: Solo Duration: 36:04.60 Personal best: 30:00.00");
		// ToB: the raid's challenge time, not the final wave's duration before it.
		assertKillTime(129360, true,
			"Wave 'The Final Challenge' (Normal Mode) complete!Duration: 7:42.60 (new personal best)"
				+ "Theatre of Blood completion time: 21:33.60 (new personal best)");
		assertKillTime(116640, false,
			"Wave 'The Final Challenge' (Normal Mode) complete!Duration: 6:37.80Theatre of Blood completion time: 19:26.40."
				+ " Personal best: 19:24.00");
	}

	@Test
	public void neverReadsARoomTimeAsTheRaids()
	{
		assertNull(GameChat.killTime("Challenge complete: The Wardens. Duration: 4:12. Personal best: 3:40"));
		assertNull(GameChat.killTime("Challenge complete: Path of Het. Duration: 2:01 (new personal best)"));
	}

	@Test
	public void knowsTheRewardsHandedOverAfterAFight()
	{
		assertEquals(ItemID.TZHAAR_CAPE_FIRE, GameChat.awardFor("TzTok-Jad").itemId);
		assertEquals(ItemID.INFERNAL_CAPE, GameChat.awardFor("TzKal-Zuk").itemId);
		assertNull(GameChat.awardFor("Vorkath"));
	}

	private static void assertKillTime(int time, boolean personalBest, String message)
	{
		GameChat.KillTime killTime = GameChat.killTime(message);
		assertEquals(message, time, killTime.time);
		assertEquals(message, personalBest, killTime.personalBest);
	}

	@Test
	public void readsTheItemNewToTheCollectionLog()
	{
		assertEquals("Pet snakeling",
			GameChat.collectionLogItem("New item added to your collection log: Pet snakeling"));
	}

	@Test
	public void knowsANewPetFromTheGamesOwnWords()
	{
		assertTrue(GameChat.isNewPet("You have a funny feeling like you're being followed."));
		assertTrue(GameChat.isNewPet("You feel something weird sneaking into your backpack."));
		// A duplicate: the player already has it, and gets nothing.
		assertFalse(GameChat.isNewPet("You have a funny feeling like you would have been followed..."));
		assertFalse(GameChat.isNewPet("You have a sudden urge to dance."));
	}

	@Test
	public void knowsAPocketPicked()
	{
		assertTrue(GameChat.isPickpocket("You pick the Master Farmer's pocket."));
		assertTrue(GameChat.isPickpocket("You pick the man's pocket."));
		assertFalse(GameChat.isPickpocket("You fail to pick the man's pocket."));
	}

	@Test
	public void readsTheItemFromTheCollectionLogsPopup()
	{
		assertEquals("Pet snakeling", GameChat.collectionLogPopupItem(GameChat.plain("New item:<br>Pet snakeling")));
		assertEquals("Tanzanite fang", GameChat.collectionLogPopupItem("New item: Tanzanite fang"));
		assertNull(GameChat.collectionLogPopupItem("Combat task completed: Noxious Foe"));
	}

	@Test
	public void readsTheDropsTheGameOnlyAnnouncesInChat()
	{
		GameChat.Drop sceptre = GameChat.dropOf("You have found a Pharaoh's sceptre! It fell on the floor.");

		assertEquals(ItemID.PHARAOHS_SCEPTRE, sceptre.itemId);
		assertEquals("Pyramid Plunder", sceptre.source);
		assertEquals("Deep sea trawling", GameChat.dropOf("You catch a swift marlin!").source);
		assertNull(GameChat.dropOf("You catch a shark."));
	}

	@Test
	public void turnsKillTimesIntoHundredths()
	{
		assertEquals(10260, GameChat.hundredths("1:42.60"));
		assertEquals(10260, GameChat.hundredths("1:42.6"));
		assertEquals(372300, GameChat.hundredths("1:02:03"));
		assertEquals(5220, GameChat.hundredths("0:52.20"));
		assertEquals(4200, GameChat.hundredths("42"));
	}
}

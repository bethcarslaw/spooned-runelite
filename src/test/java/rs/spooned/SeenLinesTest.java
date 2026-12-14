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

import com.google.gson.Gson;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

/** What the plugin says about play beyond drops, in chat and in the panel. */
public class SeenLinesTest
{
	private static final Instant AT = Instant.parse("2026-12-01T19:58:00Z");

	private final Gson gson = new Gson();

	@Test
	public void saysWhatASessionCountsWhenItStarts()
	{
		assertEquals("Counting Ardougne Rooftop laps for Rooftop Run. One claim is submitted when you stop.",
			SeenLines.started(SeenKind.LAPS, "Ardougne Rooftop", Collections.singletonList("Rooftop Run")));
		assertEquals("Counting combat tasks for Elite Tasks and CA Points. One claim is submitted when you stop.",
			SeenLines.started(SeenKind.COMBAT_TASKS, null, Arrays.asList("Elite Tasks", "CA Points")));
		assertEquals("Counting loot for Vorkath Loot. One claim is submitted when you stop.",
			SeenLines.started(SeenKind.LOOT, null, Collections.singletonList("Vorkath Loot")));
		assertEquals("Counting player kills for Wildy Kills. One claim is submitted when you stop.",
			SeenLines.started(SeenKind.KILLS, null, Collections.singletonList("Wildy Kills")));
		assertEquals("Counting Last Man Standing kills for Royale, Lms and Kills. One claim is submitted when you stop.",
			SeenLines.started(SeenKind.LMS, null, Arrays.asList("Royale", "Lms", "Kills")));
	}

	@Test
	public void saysTheDeathAndTheNewCode()
	{
		assertEquals("You died, so this Theatre of Blood clear does not count for Clean Raid.",
			SeenLines.died("Theatre of Blood", "Clean Raid"));
		assertEquals("Winter Bingo's event code is now QJ4-7HT, for 1 Dec.",
			SeenLines.codeChanged("Winter Bingo", "QJ4-7HT", "2026-12-01"));
	}

	@Test
	public void namesARecordInAFewWords()
	{
		assertEquals("12 Ardougne Rooftop laps", SeenLines.label(new SeenRecords.Laps("Ardougne Rooftop", 1205, 1216,
			null, Collections.emptyList())));
		assertEquals("1 Canifis Rooftop lap", SeenLines.label(new SeenRecords.Laps("Canifis Rooftop", 9, 9,
			null, Collections.emptyList())));
		assertEquals("Theatre of Blood clear", SeenLines.label(new SeenRecords.Raid("Theatre of Blood", null, null, AT, 0,
			Collections.emptyList())));
		assertEquals("Varrock Hard diary", SeenLines.label(new SeenRecords.Diary("Varrock", "Hard",
			Collections.emptyList())));
		assertEquals("6 Last Man Standing kills", SeenLines.label(new SeenRecords.Kills(SeenKind.LMS,
			Collections.nCopies(6, new SeenRecords.Kill(AT, false)), null, Collections.emptyList())));
	}

	@Test
	public void writesTheSessionBox()
	{
		assertEquals("This session: 7 laps", SeenLines.sessionTitle("7 laps"));
		assertEquals("Since 19:58. Submitted as one claim when you log out, hop worlds or run no lap for 10 minutes.",
			SeenLines.sessionNote("19:58", SeenKind.LAPS, 10));
		assertEquals("Since 19:58. Submitted as one claim when you log out, hop worlds or get no loot for 1 minute.",
			SeenLines.sessionNote("19:58", SeenKind.LOOT, 1));
	}

	@Test
	public void countsASessionAsEachTileCountsIt()
	{
		PlaySession tasks = new PlaySession(1, SeenKind.COMBAT_TASKS, null, false);
		tasks.task(new SeenChat.CombatTask(null, "Perfect Zulrah", "Elite", 4), AT);
		tasks.task(new SeenChat.CombatTask(null, "Noxious Foe", "Easy", 1), AT);

		assertEquals("1 combat task", SeenLines.counted(tasks, tile("{\"kind\":\"combat_tasks\",\"by\":\"tasks\",\"tier\":\"Hard\"}")));
		assertEquals("5 points", SeenLines.counted(tasks, tile("{\"kind\":\"combat_tasks\",\"by\":\"points\",\"tier\":\"Easy\"}")));

		PlaySession loot = new PlaySession(2, SeenKind.LOOT, null, false);
		loot.drop("Vorkath", Collections.singletonList(new SeenRecords.PricedItem(1, "Skeletal visage", 1, 2_500_000, 60_000)),
			AT, null);
		loot.drop("Zulrah", Collections.singletonList(new SeenRecords.PricedItem(2, "Tanzanite fang", 1, 1_700_000, 90_000)),
			AT, null);

		assertEquals("4.2m of loot", SeenLines.counted(loot, tile("{\"kind\":\"loot\",\"by\":\"total\",\"price\":\"ge\"}")));
		assertEquals("60k of loot", SeenLines.counted(loot,
			tile("{\"kind\":\"loot\",\"by\":\"total\",\"price\":\"alch\",\"source\":\"Vorkath\"}")));
		assertEquals("1 drop over 2m", SeenLines.counted(loot,
			tile("{\"kind\":\"loot\",\"by\":\"single\",\"price\":\"ge\",\"each\":2000000}")));

		PlaySession kills = new PlaySession(3, SeenKind.KILLS, null, false);
		kills.kill(true, AT);
		kills.kill(false, AT);

		assertEquals("1 player kill", SeenLines.counted(kills, tile("{\"kind\":\"kills\",\"where\":\"wilderness\"}")));
		assertEquals("2 player kills", SeenLines.counted(kills, tile("{\"kind\":\"kills\",\"where\":\"anywhere\"}")));
	}

	@Test
	public void shortensGpAsTheWebsiteDoes()
	{
		assertEquals("900", SeenLines.shortGp(900));
		assertEquals("1k", SeenLines.shortGp(1_999));
		assertEquals("250k", SeenLines.shortGp(250_400));
		assertEquals("50m", SeenLines.shortGp(50_000_000));
		assertEquals("31.4m", SeenLines.shortGp(31_480_000));
		assertEquals("1.05b", SeenLines.shortGp(1_050_000_000));
		assertEquals("1.5b", SeenLines.shortGp(1_500_000_000));
		assertEquals("2b", SeenLines.shortGp(2_000_000_000));
		assertEquals("2.14b", SeenLines.shortGp(2_147_483_647L));
	}

	@Test
	public void writesNumbersWithCommas()
	{
		assertEquals("1,216 laps", SeenLines.many(1216, "lap"));
		assertEquals("1 lap", SeenLines.many(1, "lap"));
		assertEquals("1 Dec", SeenLines.dayWords("2026-12-01"));
		assertEquals("not a day", SeenLines.dayWords("not a day"));
	}

	private SeenWatch.Tile tile(String measure)
	{
		Session.Bingo bingo = new Session.Bingo();
		bingo.id = "b1";
		Session.SeenTile seen = gson.fromJson("{\"tileId\":\"t1\",\"tile\":\"A tile\",\"measure\":" + measure + "}",
			Session.SeenTile.class);
		return new SeenWatch.Tile(bingo, seen, SeenKind.of(seen.measure.kind));
	}
}

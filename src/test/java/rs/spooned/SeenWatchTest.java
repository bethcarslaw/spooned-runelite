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

import com.google.gson.Gson;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

/** What the plugin watches for, from the tiles the website names in {@code PluginBingo.seen}. */
public class SeenWatchTest
{
	private final Gson gson = new Gson();

	// Two live events: one with every kind of tile, one with a single laps tile and other settings
	private Session session()
	{
		return gson.fromJson("{\"bingos\":["
			+ "{\"id\":\"b1\",\"name\":\"Winter Bingo\",\"phase\":\"live\",\"team\":{\"name\":\"Wolves\"},"
			+ "\"claims\":true,\"screenshots\":true,\"sessionMinutes\":10,\"doubleTake\":5,\"seen\":["
			+ "{\"tileId\":\"roof\",\"tile\":\"Rooftop Run\",\"measure\":{\"kind\":\"laps\",\"whose\":\"team\",\"course\":\"Ardougne Rooftop\"}},"
			+ "{\"tileId\":\"tob\",\"tile\":\"Clean Raid\",\"measure\":{\"kind\":\"raid\",\"whose\":\"team\",\"raid\":\"Theatre of Blood\","
			+ "\"deathless\":\"player\",\"under\":null}},"
			+ "{\"tileId\":\"ca\",\"tile\":\"Elite Tasks\",\"measure\":{\"kind\":\"combat_tasks\",\"whose\":\"team\",\"by\":\"tasks\",\"tier\":\"Elite\"}},"
			+ "{\"tileId\":\"diary\",\"tile\":\"Hard Diary\",\"measure\":{\"kind\":\"diary\",\"whose\":\"team\",\"tier\":\"Hard\",\"area\":null}},"
			+ "{\"tileId\":\"vork\",\"tile\":\"Vorkath Loot\",\"measure\":{\"kind\":\"loot\",\"whose\":\"team\",\"by\":\"total\",\"each\":0,"
			+ "\"source\":\"Vorkath\",\"price\":\"ge\",\"shotsFrom\":1000000}},"
			+ "{\"tileId\":\"pk\",\"tile\":\"Wildy Kills\",\"measure\":{\"kind\":\"kills\",\"whose\":\"team\",\"who\":\"anyone\",\"where\":\"wilderness\"}},"
			+ "{\"tileId\":\"lms\",\"tile\":\"LMS\",\"measure\":{\"kind\":\"lms\",\"whose\":\"team\"}},"
			+ "{\"tileId\":\"new\",\"tile\":\"Something new\",\"measure\":{\"kind\":\"sailing\",\"whose\":\"team\"}}]},"
			+ "{\"id\":\"b2\",\"name\":\"Mini\",\"phase\":\"live\",\"team\":{\"name\":\"Pals\"},"
			+ "\"claims\":true,\"screenshots\":false,\"sessionMinutes\":5,\"doubleTake\":null,\"seen\":["
			+ "{\"tileId\":\"laps\",\"tile\":\"Any Laps\",\"measure\":{\"kind\":\"laps\",\"whose\":\"team\",\"course\":null}}]}"
			+ "]}", Session.class);
	}

	private SeenWatch watch()
	{
		return Watch.of(session()).seen();
	}

	@Test
	public void watchesNothingWithoutATileThatAsks()
	{
		Session.Bingo off = session().bingos.get(0);
		off.claims = false;

		assertSame(SeenWatch.NONE, SeenWatch.of(Collections.singletonList(off)));
		assertSame(SeenWatch.NONE, Watch.NONE.seen());
		assertTrue(SeenWatch.NONE.tiles(SeenKind.LAPS).isEmpty());
	}

	@Test
	public void watchesLapsOfTheNamedCourseOrOfAny()
	{
		SeenWatch watch = watch();

		assertEquals(Arrays.asList("Rooftop Run", "Any Laps"), SeenWatch.names(watch.lapTiles("Ardougne Rooftop")));
		assertEquals(Arrays.asList("Rooftop Run", "Any Laps"), SeenWatch.names(watch.lapTiles("ARDOUGNE rooftop")));
		assertEquals(Collections.singletonList("Any Laps"), SeenWatch.names(watch.lapTiles("Canifis Rooftop")));
	}

	@Test
	public void watchesOnlyTheRaidATileNames()
	{
		assertEquals(1, watch().raidTiles("Theatre of Blood").size());
		assertTrue(watch().raidTiles("Chambers of Xeric").isEmpty());
	}

	@Test
	public void watchesCombatTasksOfTheTierOrHarder()
	{
		assertTrue(watch().combatTiles("Hard").isEmpty());
		assertEquals(1, watch().combatTiles("Elite").size());
		assertEquals(1, watch().combatTiles("Grandmaster").size());
	}

	@Test
	public void watchesDiariesOfTheTierInAnyArea()
	{
		assertEquals(1, watch().diaryTiles("Varrock", "Hard").size());
		assertTrue(watch().diaryTiles("Varrock", "Elite").isEmpty());
	}

	@Test
	public void watchesLootFromTheSourceATileNames()
	{
		assertEquals(1, watch().lootTiles("Vorkath").size());
		assertTrue(watch().lootTiles("Zulrah").isEmpty());
		assertTrue(watch().lootTiles(null).isEmpty());
	}

	@Test
	public void watchesKillsOnlyWhereATileCountsThem()
	{
		assertEquals(1, watch().killTiles(true).size());
		assertTrue("a Wilderness tile takes no kill elsewhere", watch().killTiles(false).isEmpty());
		assertEquals(1, watch().tiles(SeenKind.LMS).size());
	}

	@Test
	public void leavesOutAKindThisVersionDoesNotKnow()
	{
		int known = 0;

		for (SeenKind kind : SeenKind.values())
		{
			known += watch().tiles(kind).size();
		}

		assertEquals(8, known);
	}

	@Test
	public void takesTheEventsSettingsForTheTilesInPlay()
	{
		List<SeenWatch.Tile> ardougne = watch().lapTiles("Ardougne Rooftop");
		List<SeenWatch.Tile> canifis = watch().lapTiles("Canifis Rooftop");

		// The shortest session and double take of the events whose tiles count it
		assertEquals(5, SeenWatch.sessionMinutes(ardougne));
		assertEquals(Integer.valueOf(5), SeenWatch.doubleTake(ardougne));
		assertTrue(SeenWatch.screenshots(ardougne));
		// Only Mini counts Canifis laps: no screenshots and no double take
		assertNull(SeenWatch.doubleTake(canifis));
		assertFalse(SeenWatch.screenshots(canifis));
		assertEquals(SeenWatch.DEFAULT_SESSION_MINUTES, SeenWatch.sessionMinutes(Collections.emptyList()));
	}

	@Test
	public void knowsTheSoonestEndOfTheTilesEvents()
	{
		Session session = session();
		session.bingos.get(0).endsAt = "2026-12-04T18:00:00.000Z";
		session.bingos.get(1).endsAt = "2026-12-02T20:00:00.000Z";
		SeenWatch watch = Watch.of(session).seen();

		assertEquals(Instant.parse("2026-12-02T20:00:00Z"), SeenWatch.endsAt(watch.lapTiles("Ardougne Rooftop")));
		assertEquals(Instant.parse("2026-12-04T18:00:00Z"), SeenWatch.endsAt(watch.raidTiles("Theatre of Blood")));
		assertNull(SeenWatch.endsAt(watch().lapTiles("Canifis Rooftop")));
	}

	@Test
	public void picturesADropWorthTheTilesAmountAtItsPrice()
	{
		List<SeenWatch.Tile> vorkath = watch().lootTiles("Vorkath");
		List<SeenRecords.PricedItem> visage = Collections.singletonList(
			new SeenRecords.PricedItem(22006, "Skeletal visage", 1, 2_500_000, 60_000));
		List<SeenRecords.PricedItem> bones = Collections.singletonList(
			new SeenRecords.PricedItem(536, "Dragon bones", 2, 2_400, 0));

		assertTrue(SeenWatch.isWorthAShot(vorkath, visage));
		assertFalse(SeenWatch.isWorthAShot(vorkath, bones));
		assertEquals(4_800, SeenWatch.value(bones, "ge"));
		assertEquals(0, SeenWatch.value(bones, "alch"));
	}

	@Test
	public void comparesNamesAsTheWebsiteDoes()
	{
		assertEquals("seers village rooftop", SeenWatch.nameKey("Seers' Village Rooftop"));
		assertEquals("kourend & kebos", SeenWatch.nameKey("Kourend & Kebos"));
		assertTrue(SeenWatch.sameName("Seers’ Village Rooftop", "seers village rooftop"));
		assertFalse(SeenWatch.sameName(null, "Vorkath"));
	}
}

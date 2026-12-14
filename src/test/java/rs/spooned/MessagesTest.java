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

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

/** The website reads exactly these shapes: {@code pluginEventSchema} in its shared package. */
public class MessagesTest
{
	private final Gson gson = new Gson();
	private final Account account = Account.of("Zezima", 12345L);

	@Test
	public void scramblesTheAccountId()
	{
		// SHA-256 of "12345".
		assertEquals("5994471abb01112afcc18159f6cc74b4f511b99806da59b3caf5a9c173cacfc5", account.accountKey);
	}

	@Test
	public void writesALogout()
	{
		JsonObject json = gson.toJsonTree(new Messages.Logout(account)).getAsJsonObject();

		assertEquals("logout", json.get("type").getAsString());
		assertEquals(account.accountKey, json.get("accountKey").getAsString());
		assertEquals("Zezima", json.get("rsn").getAsString());
		assertEquals(3, json.size());
	}

	@Test
	public void writesLoot()
	{
		Messages.Loot loot = new Messages.Loot(account, "Zulrah",
			Collections.singletonList(new Messages.Item(12922, "Tanzanite fang", 1, null)), null);
		JsonObject json = gson.toJsonTree(loot).getAsJsonObject();

		assertEquals("loot", json.get("type").getAsString());
		assertEquals("Zulrah", json.get("source").getAsString());

		JsonObject item = json.getAsJsonArray("items").get(0).getAsJsonObject();

		assertEquals(12922, item.get("id").getAsInt());
		assertEquals("Tanzanite fang", item.get("name").getAsString());
		assertEquals(1, item.get("quantity").getAsInt());
		assertEquals("Tanzanite fang", loot.label());
	}

	@Test
	public void writesWhatADropIsWorthAndItsKillCount()
	{
		Messages.Loot loot = new Messages.Loot(account, "Zulrah",
			Collections.singletonList(new Messages.Item(12922, "Tanzanite fang", 1, 4_100_000L)), 1204);
		JsonObject json = gson.toJsonTree(loot).getAsJsonObject();

		assertEquals(4_100_000, json.getAsJsonArray("items").get(0).getAsJsonObject().get("gp").getAsInt());
		assertEquals(1204, json.get("killCount").getAsInt());
	}

	@Test
	public void keepsLootToTheMostItemsAMessageCarries()
	{
		List<Messages.Item> items = new ArrayList<>();

		for (int i = 0; i < Messages.MAX_ITEMS + 5; i++)
		{
			items.add(new Messages.Item(i, "Item " + i, 1, null));
		}

		assertEquals(Messages.MAX_ITEMS, new Messages.Loot(account, null, items, null).items.size());
	}

	@Test
	public void writesAKillTime()
	{
		JsonObject json = gson.toJsonTree(new Messages.KillTime(account, "Vorkath", 10260, false)).getAsJsonObject();

		assertEquals("kill_time", json.get("type").getAsString());
		assertEquals("Vorkath", json.get("boss").getAsString());
		assertEquals(10260, json.get("time").getAsInt());
		assertFalse(json.get("personalBest").getAsBoolean());
	}

	@Test
	public void writesAKillCount()
	{
		JsonObject json = gson.toJsonTree(new Messages.KillCount(account, "Vorkath", 312)).getAsJsonObject();

		assertEquals("kill_count", json.get("type").getAsString());
		assertEquals(account.accountKey, json.get("accountKey").getAsString());
		assertEquals("Zezima", json.get("rsn").getAsString());
		assertEquals("Vorkath", json.get("boss").getAsString());
		assertEquals(312, json.get("count").getAsInt());
	}

	@Test
	public void writesABigDrop()
	{
		JsonObject json = gson.toJsonTree(new Messages.BigDrop(account, "Abyssal whip", 1, 1_617_204L, "Abyssal demon", false))
			.getAsJsonObject();

		assertEquals("big_drop", json.get("type").getAsString());
		assertEquals(account.accountKey, json.get("accountKey").getAsString());
		assertEquals("Zezima", json.get("rsn").getAsString());
		assertEquals("Abyssal whip", json.get("item").getAsString());
		assertEquals(1, json.get("quantity").getAsInt());
		assertEquals(1_617_204L, json.get("gp").getAsLong());
		assertEquals("Abyssal demon", json.get("source").getAsString());
		assertFalse(json.get("pet").getAsBoolean());
		assertEquals(8, json.size());
	}

	@Test
	public void leavesOutTheSourceOfAPetWhenItIsNotKnown()
	{
		JsonObject json = gson.toJsonTree(new Messages.BigDrop(account, "Heron", 1, 0, null, true)).getAsJsonObject();

		assertFalse(json.has("source"));
		assertTrue(json.get("pet").getAsBoolean());
		assertEquals(0, json.get("gp").getAsLong());
	}

	@Test
	public void saysWhetherThePlayerSharesBigDropsWithEverySessionRequest()
	{
		JsonObject json = gson.toJsonTree(new Messages.SessionRequest(account, true)).getAsJsonObject();

		assertEquals(account.accountKey, json.get("accountKey").getAsString());
		assertEquals("Zezima", json.get("rsn").getAsString());
		assertTrue(json.get("shareBigDrops").getAsBoolean());
		assertFalse(gson.toJsonTree(new Messages.SessionRequest(account, false)).getAsJsonObject()
			.get("shareBigDrops").getAsBoolean());
	}

	@Test
	public void writesAHunt()
	{
		JsonObject json = gson.toJsonTree(new Messages.HuntRequest(account,
			"6f1c2a3e-1b2c-4d5e-8f90-123456789abc", "zulrah-uniques", true)).getAsJsonObject();

		assertEquals(account.accountKey, json.get("accountKey").getAsString());
		assertEquals("Zezima", json.get("rsn").getAsString());
		assertEquals("6f1c2a3e-1b2c-4d5e-8f90-123456789abc", json.get("bingoId").getAsString());
		assertEquals("zulrah-uniques", json.get("tileId").getAsString());
		assertTrue(json.get("hunting").getAsBoolean());
		assertEquals(5, json.size());
	}

	@Test
	public void readsWhatABingoPostsAsABigDrop()
	{
		Session session = gson.fromJson("{\"bingos\":[{\"name\":\"Winter Bingo\",\"phase\":\"live\","
			+ "\"bigDrops\":{\"minGp\":1000000,\"pets\":true}},{\"name\":\"Mini Bingo\",\"bigDrops\":null}]}",
			Session.class);

		assertEquals(1_000_000L, session.bingos.get(0).bigDrops.minGp);
		assertTrue(session.bingos.get(0).bigDrops.pets);
		assertNull(session.bingos.get(1).bigDrops);
	}

	@Test
	public void readsTheHuntsAppealsAndSharedDropsOnABoard()
	{
		Boards.Board board = gson.fromJson("{\"tiles\":[{\"id\":\"zulrah\",\"hunters\":[\"Rae\",\"Milo\"],"
			+ "\"youHunt\":true}],\"claims\":["
			+ "{\"claim\":\"Abyssal whip\",\"tileId\":\"\",\"tile\":\"\",\"status\":\"shared\",\"reason\":null,"
			+ "\"appealUntil\":null,\"note\":\"Big drop · 1.6M · not a claim\",\"at\":\"2026-12-01T20:21:00.000Z\"},"
			+ "{\"claim\":\"Tanzanite fang\",\"tileId\":\"zulrah\",\"tile\":\"Zulrah uniques\",\"status\":\"rejected\","
			+ "\"reason\":\"No code in the screenshot\",\"appealUntil\":\"2026-12-02T20:18:00.000Z\",\"note\":null,"
			+ "\"at\":\"2026-12-01T20:18:00.000Z\"}]}", Boards.Board.class);

		assertTrue(board.tiles().get(0).youHunt);
		assertEquals("Big drop · 1.6M · not a claim", board.claims().get(0).note);
		assertEquals(ClaimStatus.SHARED, ClaimStatus.of(board.claims().get(0).status));
		assertEquals("2026-12-02T20:18:00.000Z", board.claims().get(1).appealUntil);
		assertFalse(gson.fromJson("{\"id\":\"zulrah\"}", Boards.Tile.class).youHunt);
	}

	@Test
	public void readsTheWebsitesAnswerAboutACharacter()
	{
		// With what the website sends that the plugin has no use for, which Gson leaves alone.
		Session session = gson.fromJson("{\"displayName\":\"Olive\",\"bingos\":[{\"id\":\"b1\","
			+ "\"name\":\"Winter Bingo\",\"host\":\"Demo\",\"hostSlug\":\"demo\",\"slug\":\"winter-bingo\","
			+ "\"phase\":\"live\",\"team\":{\"name\":\"The Frosties\",\"number\":2},\"eventCode\":\"FROST\","
			+ "\"claims\":true,\"screenshots\":true,\"items\":[\"tanzanite fang\"],\"records\":[]}],"
			+ "\"otherSignups\":[{\"bingo\":\"Summer Bingo\",\"rsn\":\"Zezima Alt\"}],"
			+ "\"notice\":{\"id\":\"n1\",\"message\":\"Spooned will be down at 06:00.\"}}", Session.class);

		assertEquals("Olive", session.displayName);
		assertTrue(session.bingos.get(0).isPlaying());
		assertEquals("demo", session.bingos.get(0).hostSlug);
		assertEquals("winter-bingo", session.bingos.get(0).slug);
		assertEquals("FROST", session.bingos.get(0).eventCode);
		assertEquals("Zezima Alt", session.otherSignups.get(0).rsn);
		assertEquals("Spooned will be down at 06:00.", session.notice.message);
		// An older website sends none.
		assertNull(gson.fromJson("{\"displayName\":\"Olive\"}", Session.class).notice);
	}

	@Test
	public void readsTheBossesWhoseKillCountsABingoCounts()
	{
		Session session = gson.fromJson("{\"bingos\":[{\"name\":\"Winter Bingo\",\"phase\":\"live\","
			+ "\"stats\":true,\"kills\":[\"barrows chest\",\"barrows chests\"]},{\"name\":\"Mini Bingo\"}]}",
			Session.class);

		assertEquals(Arrays.asList("barrows chest", "barrows chests"), session.bingos.get(0).kills());
		// An older website sends none: nothing is sent.
		assertTrue(session.bingos.get(1).kills().isEmpty());
	}

	@Test
	public void readsABingoNotYetPlaced()
	{
		Session session = gson.fromJson("{\"displayName\":\"Olive\",\"bingos\":[{\"name\":\"Winter Bingo\","
			+ "\"phase\":\"live\",\"team\":null,\"eventCode\":null,\"items\":[],\"records\":[]}],\"otherSignups\":[]}",
			Session.class);

		assertNull(session.bingos.get(0).team);
		assertFalse(session.bingos.get(0).isPlaying());
	}

	/*
	 * Play beyond drops, as the website's seenRecordSchema reads it. Written
	 * as SpoonedApi writes an event: nulls as JSON null, never left out.
	 */

	private static final Instant AT = Instant.parse("2026-12-01T19:58:00Z");
	private final Gson events = new GsonBuilder().serializeNulls().create();

	@Test
	public void writesASessionOfLaps()
	{
		PlaySession session = new PlaySession(1, SeenKind.LAPS, "Ardougne Rooftop", true);
		session.lap(1205, AT);
		Shots.Shot first = session.shots.next(AT);
		session.shots.taken(first, PNG);
		session.lap(1216, AT.plusSeconds(700));
		Shots.Shot last = session.shots.next(AT.plusSeconds(700));
		session.shots.taken(last, PNG);
		session.shots.taken(session.shots.doubleTake(last, AT.plusSeconds(705)), PNG);
		session.end(AT.plusSeconds(1300), PlaySession.IDLE);

		assertSeen("{\"kind\":\"laps\",\"course\":\"Ardougne Rooftop\",\"from\":1205,\"to\":1216,\"laps\":12,"
			+ "\"session\":{\"startedAt\":\"2026-12-01T19:58:00.000Z\",\"lastAt\":\"2026-12-01T20:09:40.000Z\","
			+ "\"endedAt\":\"2026-12-01T20:19:40.000Z\",\"ended\":\"idle\",\"longestGap\":700},"
			+ "\"shots\":[{\"kind\":\"first\",\"at\":\"2026-12-01T19:58:00.000Z\"},"
			+ "{\"kind\":\"last\",\"at\":\"2026-12-01T20:09:40.000Z\"},"
			+ "{\"kind\":\"double\",\"at\":\"2026-12-01T20:09:45.000Z\"}]}",
			session.record(session.shots.taken()));
	}

	@Test
	public void writesARaidClearWithItsNullsSpelledOut()
	{
		assertSeen("{\"kind\":\"raid\",\"raid\":\"Theatre of Blood\",\"time\":129360,"
			+ "\"enteredAt\":\"2026-12-01T19:58:00.000Z\",\"endedAt\":\"2026-12-01T20:21:40.000Z\",\"deaths\":1,"
			+ "\"shots\":[{\"kind\":\"completion\",\"at\":\"2026-12-01T20:21:40.000Z\"}]}",
			new SeenRecords.Raid("Theatre of Blood", 129360, AT, AT.plusSeconds(1420), 1,
				Collections.singletonList(new SeenRecords.Shot("completion", AT.plusSeconds(1420)))));

		// A time and an entry the plugin did not see are null, written out.
		assertSeen("{\"kind\":\"raid\",\"raid\":\"Tombs of Amascut\",\"time\":null,\"enteredAt\":null,"
			+ "\"endedAt\":\"2026-12-01T19:58:00.000Z\",\"deaths\":0,\"shots\":[]}",
			new SeenRecords.Raid("Tombs of Amascut", null, null, AT, 0, Collections.emptyList()));
	}

	@Test
	public void writesASessionOfCombatTasks()
	{
		PlaySession session = new PlaySession(1, SeenKind.COMBAT_TASKS, null, false);
		session.task(new SeenChat.CombatTask(null, "Perfect Zulrah", "Elite", 4), AT);
		session.task(new SeenChat.CombatTask(null, "Zulrah Speed-Trialist", "Elite", 4), AT.plusSeconds(90));
		session.end(AT.plusSeconds(200), PlaySession.LOGOUT);

		assertSeen("{\"kind\":\"combat_tasks\",\"tasks\":[{\"name\":\"Perfect Zulrah\",\"tier\":\"Elite\",\"points\":4},"
			+ "{\"name\":\"Zulrah Speed-Trialist\",\"tier\":\"Elite\",\"points\":4}],"
			+ "\"session\":{\"startedAt\":\"2026-12-01T19:58:00.000Z\",\"lastAt\":\"2026-12-01T19:59:30.000Z\","
			+ "\"endedAt\":\"2026-12-01T20:01:20.000Z\",\"ended\":\"logout\",\"longestGap\":90},\"shots\":[]}",
			session.record(Collections.emptyList()));
	}

	@Test
	public void writesADiary()
	{
		assertSeen("{\"kind\":\"diary\",\"area\":\"Varrock\",\"tier\":\"Hard\","
			+ "\"shots\":[{\"kind\":\"completion\",\"at\":\"2026-12-01T19:58:00.000Z\"},"
			+ "{\"kind\":\"double\",\"at\":\"2026-12-01T19:58:05.000Z\"}]}",
			new SeenRecords.Diary("Varrock", "Hard", Arrays.asList(new SeenRecords.Shot("completion", AT),
				new SeenRecords.Shot("double", AT.plusSeconds(5)))));
	}

	@Test
	public void writesASessionOfLootPricedBothWays()
	{
		PlaySession session = new PlaySession(1, SeenKind.LOOT, null, false);
		Shots.Shot shot = session.shots.drop(AT, 2_500_000);
		session.shots.taken(shot, PNG);
		session.drop("Vorkath", Collections.singletonList(
			new SeenRecords.PricedItem(22006, "Skeletal visage", 1, 2_500_000, 60_000)), AT, shot);
		session.drop(null, Collections.singletonList(
			new SeenRecords.PricedItem(995, "Coins", 5000, 1, 1)), AT.plusSeconds(30), null);
		session.end(AT.plusSeconds(60), PlaySession.NOW);

		assertSeen("{\"kind\":\"loot\",\"drops\":["
			+ "{\"source\":\"Vorkath\",\"at\":\"2026-12-01T19:58:00.000Z\",\"items\":[{\"id\":22006,"
			+ "\"name\":\"Skeletal visage\",\"quantity\":1,\"ge\":2500000,\"alch\":60000}],\"shot\":true},"
			+ "{\"source\":null,\"at\":\"2026-12-01T19:58:30.000Z\",\"items\":[{\"id\":995,\"name\":\"Coins\","
			+ "\"quantity\":5000,\"ge\":1,\"alch\":1}],\"shot\":false}],"
			+ "\"session\":{\"startedAt\":\"2026-12-01T19:58:00.000Z\",\"lastAt\":\"2026-12-01T19:58:30.000Z\","
			+ "\"endedAt\":\"2026-12-01T19:59:00.000Z\",\"ended\":\"now\",\"longestGap\":30},"
			+ "\"shots\":[{\"kind\":\"drop\",\"at\":\"2026-12-01T19:58:00.000Z\"}]}",
			session.record(session.shots.taken()));
	}

	@Test
	public void writesSessionsOfKillsAndLastManStandingKills()
	{
		PlaySession kills = new PlaySession(1, SeenKind.KILLS, null, false);
		kills.kill(true, AT);
		kills.end(AT.plusSeconds(600), PlaySession.HOP);
		PlaySession lms = new PlaySession(2, SeenKind.LMS, null, false);
		lms.kill(false, AT);
		lms.end(AT.plusSeconds(600), PlaySession.IDLE);

		assertSeen("{\"kind\":\"kills\",\"kills\":[{\"at\":\"2026-12-01T19:58:00.000Z\","
			+ "\"wilderness\":true}],\"session\":{\"startedAt\":\"2026-12-01T19:58:00.000Z\","
			+ "\"lastAt\":\"2026-12-01T19:58:00.000Z\",\"endedAt\":\"2026-12-01T20:08:00.000Z\",\"ended\":\"hop\","
			+ "\"longestGap\":0},\"shots\":[]}", kills.record(Collections.emptyList()));
		assertEquals("lms", gson.toJsonTree(lms.record(Collections.emptyList())).getAsJsonObject().get("kind").getAsString());
	}

	@Test
	public void writesTheSeenEventAroundItsRecordAndNothingElse()
	{
		Messages.Seen seen = new Messages.Seen(account, new SeenRecords.Diary("Varrock", "Hard", Collections.emptyList()),
			Collections.singleton("A line already said"));
		JsonObject json = events.toJsonTree(seen).getAsJsonObject();

		assertEquals("seen", json.get("type").getAsString());
		assertEquals(account.accountKey, json.get("accountKey").getAsString());
		assertEquals("Zezima", json.get("rsn").getAsString());
		assertEquals("diary", json.getAsJsonObject("record").get("kind").getAsString());
		// What the plugin already said in chat stays on this computer.
		assertEquals(4, json.size());
		assertEquals("Varrock Hard diary", seen.label());

		// A retry whose pictures could not be kept names none.
		SeenRecords.Raid raid = new SeenRecords.Raid("Theatre of Blood", null, null, AT, 0,
			Collections.singletonList(new SeenRecords.Shot("completion", AT)));
		raid.forgetShots();
		assertEquals(0, raid.shots.size());
	}

	private static final byte[] PNG = {1};

	private void assertSeen(String expected, SeenRecords.Record record)
	{
		JsonElement written = events.toJsonTree(new Messages.Seen(account, record, Collections.emptySet()))
			.getAsJsonObject().get("record");
		assertEquals(gson.fromJson(expected, JsonElement.class), written);
	}
}

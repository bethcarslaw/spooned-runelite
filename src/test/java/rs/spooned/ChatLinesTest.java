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

/** What the plugin says in chat about a send, from the website's answer. */
public class ChatLinesTest
{
	private final Gson gson = new Gson();
	private final Account account = Account.of("Zezima", 12345L);
	private final Messages.Event drop = new Messages.Loot(account, "Lizardman shaman",
		Collections.singletonList(new Messages.Item(13576, "Dragon warhammer", 1, null)), null);

	private SpoonedApi.Receipt receipt(String json)
	{
		return gson.fromJson(json, SpoonedApi.Receipt.class);
	}

	@Test
	public void saysWhichTileTookADropAndWhereItLeavesAFinishedTile()
	{
		SpoonedApi.Receipt receipt = receipt("{\"pinged\":0,\"claimed\":1,\"refused\":null,\"sent\":["
			+ "{\"bingo\":\"Winter Bingo\",\"tile\":\"Shaman's hammer\",\"claim\":\"Dragon warhammer\","
			+ "\"after\":\"1/1\",\"completes\":true}]}");

		// The progress says the most, even where the claim finishes the tile.
		assertEquals(
			Collections.singletonList("Dragon warhammer submitted for Shaman's hammer: 1/1 once approved."),
			ChatLines.forReceipt(drop, receipt));
	}

	@Test
	public void saysATileIsCompleteOnlyWhereItsProgressIsNotKnown()
	{
		SpoonedApi.Receipt receipt = receipt("{\"claimed\":1,\"sent\":["
			+ "{\"bingo\":\"Winter Bingo\",\"tile\":\"Shaman's hammer\",\"claim\":\"Dragon warhammer\","
			+ "\"after\":null,\"completes\":true}]}");

		assertEquals(
			Collections.singletonList(
				"Dragon warhammer submitted for Shaman's hammer. The tile is complete once a mod approves the claim."),
			ChatLines.forReceipt(drop, receipt));
	}

	@Test
	public void saysWhereAClaimLeavesTheTileOnceApproved()
	{
		SpoonedApi.Receipt receipt = receipt("{\"claimed\":1,\"sent\":["
			+ "{\"bingo\":\"Winter Bingo\",\"tile\":\"Scaly\",\"claim\":\"120 x Zulrah's scales\","
			+ "\"after\":\"420/500\",\"completes\":false}]}");

		assertEquals(
			Collections.singletonList("120 x Zulrah's scales submitted for Scaly: 420/500 once approved."),
			ChatLines.forReceipt(drop, receipt));
	}

	@Test
	public void saysWhenTheProgressCountsClaimsStillWaiting()
	{
		SpoonedApi.Receipt receipt = receipt("{\"claimed\":1,\"sent\":["
			+ "{\"bingo\":\"Winter Bingo\",\"tile\":\"Scaly\",\"claim\":\"229 x Zulrah's scales\","
			+ "\"after\":\"475/500\",\"completes\":false,\"waiting\":1}]}");

		assertEquals(
			Collections.singletonList(
				"229 x Zulrah's scales submitted for Scaly: 475/500 once all waiting claims are approved."),
			ChatLines.forReceipt(drop, receipt));
	}

	@Test
	public void namesTheBingoWhenOneDropWentToTwo()
	{
		SpoonedApi.Receipt receipt = receipt("{\"claimed\":2,\"sent\":["
			+ "{\"bingo\":\"Winter Bingo\",\"tile\":\"Shaman's hammer\",\"claim\":\"Dragon warhammer\",\"completes\":true},"
			+ "{\"bingo\":\"Mini Bingo\",\"tile\":\"Any weapon\",\"claim\":\"Dragon warhammer\",\"after\":\"1/3\"}]}");

		assertEquals(
			Arrays.asList(
				"Dragon warhammer submitted for Shaman's hammer in Winter Bingo. The tile is complete once a mod approves the claim.",
				"Dragon warhammer submitted for Any weapon in Mini Bingo: 1/3 once approved."),
			ChatLines.forReceipt(drop, receipt));
	}

	@Test
	public void saysTheWebsitesReasonWhenNothingWasClaimed()
	{
		SpoonedApi.Receipt receipt = receipt("{\"claimed\":0,\"refused\":"
			+ "\"This event requires a screenshot with every claim, and this claim had no screenshot.\"}");

		assertEquals(
			Collections.singletonList("Dragon warhammer was not submitted. "
				+ "This event requires a screenshot with every claim, and this claim had no screenshot."),
			ChatLines.forReceipt(drop, receipt));
	}

	@Test
	public void saysWhatASessionOfLapsDidForTheTile()
	{
		Messages.Event laps = new Messages.Seen(account, new SeenRecords.Laps("Ardougne Rooftop", 1205, 1216,
			null, Collections.emptyList()), Collections.emptySet());
		SpoonedApi.Receipt receipt = receipt("{\"claimed\":1,\"sent\":["
			+ "{\"bingo\":\"Winter Bingo\",\"tile\":\"Rooftop Run\",\"claim\":\"12 Ardougne Rooftop laps\","
			+ "\"after\":\"50/50\",\"completes\":true}]}");

		assertEquals(
			Collections.singletonList("12 Ardougne Rooftop laps submitted for Rooftop Run: 50/50 once approved."),
			ChatLines.forReceipt(laps, receipt));
	}

	@Test
	public void doesNotRepeatADeathThePluginAlreadySaid()
	{
		String died = SeenLines.died("Theatre of Blood", "Clean Raid");
		SeenRecords.Raid clear = new SeenRecords.Raid("Theatre of Blood", 129360, null, Instant.now(), 1,
			Collections.emptyList());
		Messages.Event raid = new Messages.Seen(account, clear, Collections.singleton(died));

		assertEquals("You died, so this Theatre of Blood clear does not count for Clean Raid.", died);
		assertEquals(Collections.emptyList(),
			ChatLines.forReceipt(raid, receipt("{\"claimed\":0,\"refused\":\"" + died + "\"}")));
		assertEquals(Collections.singletonList("Theatre of Blood clear was not submitted. Winter Bingo does not count"
				+ " play on alts."),
			ChatLines.forReceipt(raid, receipt("{\"claimed\":0,\"refused\":\"Winter Bingo does not count play on alts.\"}")));
	}

	@Test
	public void saysWhereABigDropWasShared()
	{
		Messages.Event whip = new Messages.BigDrop(account, "Abyssal whip", 1, 1_617_204, "Abyssal demon", false);

		assertEquals(
			Collections.singletonList("Your Abyssal whip (1.6M) was shared in Winter Bingo's big drops channel."),
			ChatLines.forReceipt(whip, receipt("{\"claimed\":0,\"shared\":[\"Winter Bingo\"]}")));
		assertEquals(
			Arrays.asList("Your Abyssal whip (1.6M) was shared in Winter Bingo's big drops channel.",
				"Your Abyssal whip (1.6M) was shared in Mini Bingo's big drops channel."),
			ChatLines.forReceipt(whip, receipt("{\"shared\":[\"Winter Bingo\",\"Mini Bingo\"]}")));
	}

	@Test
	public void givesAStacksQuantityAndAPetNoValue()
	{
		Messages.Event scales = new Messages.BigDrop(account, "Zulrah's scales", 5000, 850_000, "Zulrah", false);
		Messages.Event mole = new Messages.BigDrop(account, "Baby mole", 1, 0, "Giant Mole", true);
		SpoonedApi.Receipt receipt = receipt("{\"shared\":[\"Winter Bingo\"]}");

		assertEquals(Collections.singletonList("Your 5,000 × Zulrah's scales (850K) was shared in Winter Bingo's big drops channel."),
			ChatLines.forReceipt(scales, receipt));
		assertEquals(Collections.singletonList("Your Baby mole was shared in Winter Bingo's big drops channel."),
			ChatLines.forReceipt(mole, receipt));
	}

	@Test
	public void saysNothingForABigDropNoEventShared()
	{
		Messages.Event whip = new Messages.BigDrop(account, "Abyssal whip", 1, 1_617_204, null, false);

		assertEquals(Collections.emptyList(), ChatLines.forReceipt(whip, receipt("{\"shared\":[]}")));
		assertEquals(Collections.emptyList(), ChatLines.forReceipt(whip, receipt("{\"claimed\":0}")));
	}

	@Test
	public void saysNothingForALogoutOrADropNoTileWanted()
	{
		assertEquals(Collections.emptyList(),
			ChatLines.forReceipt(new Messages.Logout(account), receipt("{\"pinged\":1}")));
		assertEquals(Collections.emptyList(), ChatLines.forReceipt(drop, receipt("{\"claimed\":0}")));
	}
}

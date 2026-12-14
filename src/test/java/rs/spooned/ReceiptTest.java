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
import static org.junit.Assert.assertNull;

import com.google.gson.Gson;
import java.util.Collections;
import org.junit.Test;

/** What the panel says came of a send, from the website's answer: {@code PluginReceipt} in its shared package. */
public class ReceiptTest
{
	private static final String NEEDS_A_SCREENSHOT =
		"This event requires a screenshot with every claim, and this claim had no screenshot.";

	private final Gson gson = new Gson();
	private final Account account = Account.of("Zezima", 12345L);
	private final Messages.Event drop = new Messages.Loot(account, "Vorkath",
		Collections.singletonList(new Messages.Item(22006, "Skeletal visage", 1, null)), null);

	@Test
	public void saysWhyTheWebsiteTurnedAClaimAway()
	{
		SpoonedApi.Receipt receipt = gson.fromJson(
			"{\"pinged\":0,\"claimed\":0,\"refused\":\"" + NEEDS_A_SCREENSHOT + "\"}", SpoonedApi.Receipt.class);

		// Not "No matching tile on the board": a tile would have taken it, and the player can do something about it.
		assertEquals(NEEDS_A_SCREENSHOT, EventSender.outcome(drop, receipt));
		assertEquals(SendResult.FAILED, EventSender.resultOf(receipt));
	}

	@Test
	public void saysNoTileTookADropNothingWanted()
	{
		SpoonedApi.Receipt receipt = gson.fromJson(
			"{\"pinged\":0,\"claimed\":0,\"refused\":null}", SpoonedApi.Receipt.class);

		assertEquals("No matching tile on the board", EventSender.outcome(drop, receipt));
		assertEquals(SendResult.IGNORED, EventSender.resultOf(receipt));
	}

	@Test
	public void readsAnAnswerThatLeavesTheReasonOut()
	{
		SpoonedApi.Receipt receipt = gson.fromJson("{\"pinged\":0,\"claimed\":0}", SpoonedApi.Receipt.class);

		assertNull(receipt.refused);
		assertEquals("No matching tile on the board", EventSender.outcome(drop, receipt));
	}

	@Test
	public void saysAClaimWasSentWhenAnyTileTookIt()
	{
		// Two tiles wanted it, and one bingo turned its claim away: the claim that was made is the news.
		SpoonedApi.Receipt receipt = gson.fromJson(
			"{\"pinged\":0,\"claimed\":1,\"refused\":\"" + NEEDS_A_SCREENSHOT + "\"}", SpoonedApi.Receipt.class);

		assertEquals("Claim submitted", EventSender.outcome(drop, receipt));
		assertEquals(SendResult.DONE, EventSender.resultOf(receipt));

		receipt.claimed = 2;
		assertEquals("2 claims submitted", EventSender.outcome(drop, receipt));
	}

	@Test
	public void saysWhereABigDropWasShared()
	{
		Messages.Event whip = new Messages.BigDrop(account, "Abyssal whip", 1, 1_617_204, "Abyssal demon", false);
		SpoonedApi.Receipt receipt = gson.fromJson(
			"{\"pinged\":0,\"claimed\":0,\"refused\":null,\"sent\":[],\"shared\":[\"Winter Bingo\"]}", SpoonedApi.Receipt.class);

		assertEquals("Shared in the big drops channel of Winter Bingo", EventSender.outcome(whip, receipt));
		assertEquals(SendResult.DONE, EventSender.resultOf(receipt));
	}

	@Test
	public void saysABigDropNoEventPostsWasNotShared()
	{
		Messages.Event whip = new Messages.BigDrop(account, "Abyssal whip", 1, 1_617_204, "Abyssal demon", false);
		SpoonedApi.Receipt receipt = gson.fromJson("{\"pinged\":0,\"claimed\":0,\"shared\":[]}", SpoonedApi.Receipt.class);

		// Not "No matching tile on the board": a big drop is never for a tile
		assertEquals("Not shared: no event posts this drop as a big drop", EventSender.outcome(whip, receipt));
		assertEquals(SendResult.IGNORED, EventSender.resultOf(receipt));
	}

	@Test
	public void saysWhatALogoutDidForTheStats()
	{
		Messages.Event logout = new Messages.Logout(account);
		SpoonedApi.Receipt receipt = gson.fromJson("{\"pinged\":1,\"claimed\":0}", SpoonedApi.Receipt.class);

		assertEquals("Your stats will be refreshed", EventSender.outcome(logout, receipt));
		assertEquals(SendResult.DONE, EventSender.resultOf(receipt));

		receipt.pinged = 0;
		assertEquals("Your stats were refreshed recently", EventSender.outcome(logout, receipt));
		assertEquals(SendResult.IGNORED, EventSender.resultOf(receipt));
	}
}

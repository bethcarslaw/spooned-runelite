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
import org.junit.Test;

/** What the plugin says in chat about news from the website, read as the website sends it. */
public class NewsLinesTest
{
	private final Gson gson = new Gson();

	private News.Notice notice(String json)
	{
		return gson.fromJson(json, News.Notice.class);
	}

	private Boards.Board board(String json)
	{
		return gson.fromJson(json, Boards.Board.class);
	}

	@Test
	public void saysAnApprovalThatFinishesATileWithThePointsWon()
	{
		News.Notice approved = notice("{\"kind\":\"claim_decided\",\"verdict\":\"approved\","
			+ "\"claim\":\"Dragon warhammer\",\"tile\":{\"id\":\"t1\",\"name\":\"Shaman's hammer\"},"
			+ "\"completes\":true,\"points\":3}");

		assertEquals("Approved: your Dragon warhammer. Shaman's hammer is complete, +3.", NewsLines.line(approved));
		assertTrue(NewsLines.isDecision(approved));
		assertEquals(NewsLines.Audience.PLAYER, NewsLines.about(approved));
	}

	@Test
	public void saysAnApprovalThatOnlyMovesATileOn()
	{
		assertEquals("Approved: your 120 x Zulrah's scales. Your claim counts toward Scaly.",
			NewsLines.line(notice("{\"kind\":\"claim_decided\",\"verdict\":\"approved\","
				+ "\"claim\":\"120 x Zulrah's scales\",\"tile\":{\"name\":\"Scaly\"},\"points\":0}")));
	}

	@Test
	public void quotesTheModOnARejectionAndSaysWhereToSendItAgain()
	{
		assertEquals("Rejected: your Abyssal whip for Whip it good. \"That's a dragon med helm.\""
				+ " Resubmit the claim on the website.",
			NewsLines.line(notice("{\"kind\":\"claim_decided\",\"verdict\":\"rejected\","
				+ "\"claim\":\"Abyssal whip\",\"tile\":{\"name\":\"Whip it good\"},"
				+ "\"reason\":\"That's a dragon med helm.\"}")));
	}

	@Test
	public void passesOnAModsQuestion()
	{
		assertEquals("A mod has a question about your Zulrah's scales. \"Show your kill count.\" Reply on the website.",
			NewsLines.line(notice("{\"kind\":\"claim_decided\",\"verdict\":\"needs_more\","
				+ "\"claim\":\"Zulrah's scales\",\"tile\":{\"name\":\"Scaly\"},\"reason\":\"Show your kill count.\"}")));
	}

	@Test
	public void saysWhichDecisionWasTakenBack()
	{
		assertEquals("Reversed: the approval of your Claw. Your claim is waiting for a mod again.",
			NewsLines.line(notice("{\"kind\":\"claim_decided\",\"verdict\":\"reversed\",\"was\":\"approved\","
				+ "\"claim\":\"Claw\",\"tile\":{\"name\":\"Drops\"}}")));
	}

	@Test
	public void saysATeammatesTileAsTeamNews()
	{
		News.Notice tile = notice("{\"kind\":\"team_tile\",\"player\":\"Moss\","
			+ "\"tile\":{\"name\":\"Any hilt\"},\"team\":{\"name\":\"Iron Wolves\"},\"points\":4}");

		assertEquals("Moss completed Any hilt, +4.", NewsLines.line(tile));
		assertEquals(NewsLines.Audience.TEAM, NewsLines.about(tile));
		assertFalse(NewsLines.isDecision(tile));
	}

	@Test
	public void saysWhereThePlayerWasPlacedAndWhenItIsTheirPick()
	{
		assertEquals("You're on Iron Wolves in Winter Bingo.",
			NewsLines.line(notice("{\"kind\":\"placed\",\"team\":{\"name\":\"Iron Wolves\"},"
				+ "\"bingo\":{\"name\":\"Winter Bingo\"}}")));
		assertEquals("It's your pick for Iron Wolves in Winter Bingo.",
			NewsLines.line(notice("{\"kind\":\"your_pick\",\"team\":{\"name\":\"Iron Wolves\"},"
				+ "\"bingo\":{\"name\":\"Winter Bingo\"}}")));
	}

	@Test
	public void saysNothingOfNewsItDoesNotKnow()
	{
		assertNull(NewsLines.line(notice("{\"kind\":\"something_new\"}")));
	}

	@Test
	public void saysWhichLockedTilesOpened()
	{
		assertEquals("Vorkath's head is open for Ruby.",
			NewsLines.line(notice("{\"kind\":\"tile_opened\",\"team\":{\"name\":\"Ruby\"},"
				+ "\"tiles\":[{\"name\":\"Vorkath's head\"}]}")));
		assertEquals("Dagannoth rings, Kraken and Zulrah are open for Ruby.",
			NewsLines.line(notice("{\"kind\":\"tile_opened\",\"team\":{\"name\":\"Ruby\"},"
				+ "\"tiles\":[{\"name\":\"Dagannoth rings\"},{\"name\":\"Kraken\"},{\"name\":\"Zulrah\"}]}")));
		assertNull(NewsLines.line(notice("{\"kind\":\"claim_decided\",\"verdict\":\"something_new\"}")));
		assertNull(NewsLines.line(notice("{}")));
	}

	@Test
	public void saysWhereTheTeamStandsOnLoggingIn()
	{
		assertEquals("Winter Bingo is live. Iron Wolves are 2nd with 87 points, 3 behind Sapphire Sharks.",
			NewsLines.standing(board("{\"bingo\":{\"name\":\"Winter Bingo\"},\"team\":{\"name\":\"Iron Wolves\"},"
				+ "\"standing\":{\"place\":\"2nd\",\"points\":87,\"gap\":\"3 behind Sapphire Sharks\"}}")));
	}

	@Test
	public void givesNoPlaceWhereOtherTeamsScoresAreHidden()
	{
		assertEquals("Winter Bingo is live. Iron Wolves have 87 points.",
			NewsLines.standing(board("{\"bingo\":{\"name\":\"Winter Bingo\"},\"team\":{\"name\":\"Iron Wolves\"},"
				+ "\"standing\":{\"place\":null,\"points\":87,\"gap\":null}}")));
	}

	@Test
	public void saysHowFarAlongATrailTheTeamIs()
	{
		String trail = "{\"bingo\":{\"name\":\"Spring Trail\"},\"team\":{\"name\":\"Iron Wolves\"},\"trail\":{},"
			+ "\"standing\":{\"points\":8,\"line\":\"Clue 9 of 17\"";

		assertEquals("Spring Trail is live. Iron Wolves are 2nd. Clue 9 of 17.",
			NewsLines.standing(board(trail + ",\"rank\":\"2nd\"}}")));
		assertEquals("Spring Trail is live. Clue 9 of 17.", NewsLines.standing(board(trail + "}}")));
	}

	@Test
	public void saysThePlayersOwnPlaceInAWeek()
	{
		String week = "{\"bingo\":{\"name\":\"Boss of the Week\"},\"team\":{\"name\":\"Rae\"},\"standing\":{\"points\":97},"
			+ "\"week\":{\"unit\":\"kills gained\"";

		assertEquals("Boss of the Week is live. You are 3rd of 12 players with +97 kills gained.",
			NewsLines.standing(board(week + ",\"gain\":\"+97\",\"place\":\"3rd\",\"of\":\"of 12 players\"}}")));
		assertEquals("Boss of the Week is live. You have +97 kills gained.",
			NewsLines.standing(board(week + ",\"gain\":\"+97\"}}")));
		assertEquals("Boss of the Week is live. You are playing.", NewsLines.standing(board(week + "}}")));
	}

	@Test
	public void saysHowManySaidGzOnADrop()
	{
		News.Notice gz = notice("{\"kind\":\"gz\",\"count\":4,\"claim\":\"Abyssal whip\"}");

		assertEquals("4 people said GZ on your Abyssal whip.", NewsLines.line(gz));
		assertEquals(NewsLines.Audience.PLAYER, NewsLines.about(gz));
		assertEquals("1 person said GZ on your Abyssal whip.",
			NewsLines.line(notice("{\"kind\":\"gz\",\"count\":1,\"claim\":\"Abyssal whip\"}")));
	}

	@Test
	public void saysWhatARandomEventAsksForAndPays()
	{
		News.Notice fired = notice("{\"kind\":\"random_fired\",\"bingo\":{\"name\":\"Winter Bingo\"},"
			+ "\"random\":{\"name\":\"Drill Demon\",\"task\":\"25 Zulrah kills\"},"
			+ "\"pays\":\"First three teams score +5, +3 and +1. 1 hour.\"}");

		assertEquals("A random event has started. Drill Demon: 25 Zulrah kills. First three teams score +5, +3 and +1. 1 hour.",
			NewsLines.line(fired));
		assertEquals(NewsLines.Audience.TEAM, NewsLines.about(fired));
	}

	@Test
	public void saysTheTeamsBigMomentsUnderTheTeamsChat()
	{
		News.Notice lead = notice("{\"kind\":\"lead\",\"bingo\":{\"name\":\"Winter Bingo\"},\"team\":{\"name\":\"Ruby\"}}");
		News.Notice line = notice("{\"kind\":\"team_line\",\"team\":{\"name\":\"Ruby\"},\"line\":\"row 1\",\"points\":2}");

		assertEquals("Ruby took 1st place in Winter Bingo.", NewsLines.line(lead));
		assertEquals(NewsLines.Audience.TEAM, NewsLines.about(lead));
		assertEquals("Ruby completed a line: row 1, +2.", NewsLines.line(line));
	}
}

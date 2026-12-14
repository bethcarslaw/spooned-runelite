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
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.junit.Test;

/**
 * Tests the text the panel builds and renders the panel off-screen in each of
 * its states. Set the SPOONED_PANEL_SHOTS environment variable to a directory
 * to save each render there as a PNG.
 */
public class SpoonedPanelTest
{
	private static final Instant NOW = Instant.parse("2026-11-27T14:02:00Z");

	private static final SpoonedPanel.Actions NO_ACTIONS = new QuietActions();

	/** Does nothing for any press, unless a test says otherwise for one. */
	static class QuietActions implements SpoonedPanel.Actions
	{
		@Override
		public void pair()
		{
		}

		@Override
		public void cancelPairing()
		{
		}

		@Override
		public void openApprovalPage()
		{
		}

		@Override
		public void unpair()
		{
		}

		@Override
		public void openBingo(Session.Bingo bingo)
		{
		}

		@Override
		public void openTile(Boards.Board board, Boards.Tile tile)
		{
		}

		@Override
		public void openBoard(Boards.Board board)
		{
		}

		@Override
		public void openClaims(Boards.Board board)
		{
		}

		@Override
		public void togglePin(Boards.Board board, Boards.Tile tile)
		{
		}

		@Override
		public void toggleFollowed(Boards.Board board)
		{
		}

		@Override
		public void toggleRandomPin(Boards.Board board)
		{
		}

		@Override
		public void setPins(Boards.Board board, List<Boards.Tile> tiles)
		{
		}

		@Override
		public void setHunting(Boards.Board board, Boards.Tile tile, boolean hunting)
		{
		}

		@Override
		public void takeStartingScreenshot(Boards.Board board, Boards.Tile tile)
		{
		}

		@Override
		public void submitSession(int sessionId)
		{
		}

		@Override
		public void retry()
		{
		}

		@Override
		public void opened()
		{
		}
	};

	private final Gson gson = new Gson();

	// A 7x7 board with four claims; the player's team is first of three
	private Boards.Board board()
	{
		StringBuilder tiles = new StringBuilder();

		for (int position = 1; position <= 49; position++)
		{
			boolean done = position % 5 == 1;
			double fraction = done ? 1 : position % 3 == 0 ? 0.4 : 0;
			tiles.append(position == 1 ? "" : ",")
				.append("{\"id\":\"t").append(position).append("\",\"position\":").append(position)
				.append(",\"name\":\"Tile ").append(position).append("\",\"rule\":\"Any one: a drop\",")
				.append("\"points\":\"2 pts\",\"state\":\"").append(done ? "complete" : fraction > 0 ? "in_progress" : "not_started")
				.append("\",\"fraction\":").append(fraction).append(",\"progress\":\"").append(done ? "1/1" : "0/1")
				.append("\",\"waiting\":").append(position == 17 ? 1 : 0)
				.append(",\"hunters\":").append(position == 3 ? "[\"Moss\"]" : "[]")
				.append(",\"mark\":").append(markAt(position)).append("}");
		}

		return gson.fromJson("{\"bingo\":{\"id\":\"b1\",\"name\":\"Winter Bingo\",\"hostSlug\":\"demo\",\"slug\":\"winter\"},"
			+ "\"team\":{\"name\":\"Iron Wolves\",\"number\":1,\"color\":\"#4898ee\"},"
			+ "\"standing\":{\"rank\":\"1st · 90\",\"line\":\"3 ahead of Sapphire Sharks · 10 of 49 tiles complete\"},"
			+ "\"columns\":7,\"tiles\":[" + tiles + "],\"todo\":[17,3,6,2],"
			+ "\"standings\":["
			+ "{\"team\":{\"name\":\"Iron Wolves\",\"number\":1,\"color\":\"#4898ee\"},\"points\":90,\"score\":\"90\",\"place\":1,\"yours\":true},"
			+ "{\"team\":{\"name\":\"Sapphire Sharks\",\"number\":2,\"color\":\"#b84f88\"},\"points\":87,\"score\":\"87\",\"place\":2,\"yours\":false},"
			+ "{\"team\":{\"name\":\"Bronze Boys\",\"number\":3,\"color\":\"#06ac9d\"},\"points\":61,\"score\":\"61\",\"place\":3,\"yours\":false}],"
			+ "\"records\":[\"Fastest Vorkath: Sapphire Sharks, 1:12.60\"],"
			+ "\"claims\":["
			+ "{\"claim\":\"Dragon warhammer\",\"tileId\":\"t17\",\"tile\":\"Tile 17\",\"status\":\"approved\",\"reason\":null,\"at\":\"2026-11-27T14:01:58Z\"},"
			+ "{\"claim\":\"Abyssal whip\",\"tileId\":\"t8\",\"tile\":\"Tile 8\",\"status\":\"rejected\","
			+ "\"reason\":\"That's a dragon med helm in the screenshot.\",\"at\":\"2026-11-27T13:50:00Z\"},"
			+ "{\"claim\":\"120 x Zulrah's scales\",\"tileId\":\"t9\",\"tile\":\"Tile 9\",\"status\":\"needs_info\","
			+ "\"reason\":\"Send the one with your kill count showing.\",\"at\":\"2026-11-27T13:42:00Z\"},"
			+ "{\"claim\":\"Vorkath's head\",\"tileId\":\"t12\",\"tile\":\"Tile 12\",\"status\":\"pending\",\"reason\":null,\"at\":\"2026-11-27T14:01:20Z\"}],"
			+ "\"othersHidden\":true}", Boards.Board.class);
	}

	// What the bingo's rules say about a few tiles: taken by another team, a
	// tile that degrades, and a shooting star that is out
	private static String markAt(int position)
	{
		switch (position)
		{
			case 2:
				return "{\"kind\":\"taken\",\"text\":\"Sapphire Sharks took it\",\"color\":\"#b84f88\"}";
			case 6:
				return "{\"kind\":\"star\",\"text\":\"Gone in 2h 14m\",\"color\":null}";
			case 17:
				return "{\"kind\":\"degrading\",\"text\":\"1 pt in 3h\",\"color\":null}";
			default:
				return "null";
		}
	}

	/**
	 * The board the drawings of hunting, big drops and appeals show: Ruby,
	 * second, 11 of 25 tiles complete, with Rae hunting tile 14, Zulrah
	 * uniques, and Milo's claims and a big drop he shared.
	 */
	private Boards.Board drawnBoard(boolean youHunt)
	{
		StringBuilder tiles = new StringBuilder();
		List<Integer> complete = Arrays.asList(1, 3, 5, 7, 9, 11, 15, 17, 19, 21, 23);
		StringBuilder todo = new StringBuilder();

		for (int position = 1; position <= 25; position++)
		{
			boolean done = complete.contains(position);
			double fraction = done ? 1 : drawnFraction(position);
			boolean zulrah = position == 14;
			String hunters = !zulrah ? "[]" : youHunt ? "[\"Rae\",\"Milo\"]" : "[\"Rae\"]";
			tiles.append(position == 1 ? "" : ",")
				.append("{\"id\":\"").append(zulrah ? "zulrah-uniques" : "t" + position).append("\",\"position\":").append(position)
				.append(",\"name\":\"").append(zulrah ? "Zulrah uniques" : "Tile " + position).append("\",")
				.append("\"rule\":\"").append(zulrah ? "Any 3 Zulrah uniques" : "Any one: a drop").append("\",")
				.append("\"points\":\"").append(zulrah ? "3 pts" : "2 pts").append("\",\"state\":\"")
				.append(done ? "complete" : fraction > 0 ? "in_progress" : "not_started")
				.append("\",\"fraction\":").append(fraction)
				.append(",\"progress\":\"").append(done ? "1/1" : zulrah ? "2/3" : "0/1")
				.append("\",\"waiting\":").append(position == 8 ? 1 : 0)
				.append(",\"hunters\":").append(hunters)
				.append(",\"youHunt\":").append(zulrah && youHunt).append(",\"mark\":null}");

			if (!done)
			{
				todo.append(todo.length() == 0 ? "" : ",").append(position);
			}
		}

		return gson.fromJson("{\"bingo\":{\"id\":\"b1\",\"name\":\"Winter Bingo\",\"hostSlug\":\"demo\",\"slug\":\"winter\"},"
			+ "\"team\":{\"name\":\"Ruby\",\"number\":1,\"color\":\"#4898ee\"},"
			+ "\"standing\":{\"rank\":\"2nd · 76\",\"line\":\"4 behind Sapphire · 11 of 25 tiles complete\"},"
			+ "\"columns\":5,\"tiles\":[" + tiles + "],\"todo\":[" + todo + "],"
			+ "\"standings\":[],\"records\":[],"
			+ "\"claims\":["
			+ "{\"claim\":\"Abyssal whip\",\"tileId\":\"\",\"tile\":\"\",\"status\":\"shared\",\"reason\":null,"
			+ "\"appealUntil\":null,\"note\":\"Big drop · 1.6M · not a claim\",\"at\":\"2026-11-27T14:00:00Z\"},"
			+ "{\"claim\":\"Tanzanite fang\",\"tileId\":\"zulrah-uniques\",\"tile\":\"Zulrah uniques\",\"status\":\"rejected\","
			+ "\"reason\":\"No code in the screenshot\",\"appealUntil\":\"2026-11-28T13:57:00Z\",\"note\":null,"
			+ "\"at\":\"2026-11-27T13:57:00Z\"},"
			+ "{\"claim\":\"Kraken tentacle\",\"tileId\":\"t10\",\"tile\":\"Slayer uniques\",\"status\":\"needs_info\","
			+ "\"reason\":\"Can you submit a screenshot with the kill count showing?\",\"appealUntil\":null,\"note\":null,"
			+ "\"at\":\"2026-11-27T13:02:00Z\"},"
			+ "{\"claim\":\"Dragon warhammer\",\"tileId\":\"t11\",\"tile\":\"Lizardman shamans\",\"status\":\"approved\","
			+ "\"reason\":null,\"appealUntil\":null,\"note\":null,\"at\":\"2026-11-27T12:02:00Z\"}],"
			+ "\"othersHidden\":false}", Boards.Board.class);
	}

	// The progress bars the drawing gives the tiles not yet complete
	private static double drawnFraction(int position)
	{
		switch (position)
		{
			case 2:
				return 0.5;
			case 10:
				return 0.3;
			case 13:
				return 0.75;
			case 14:
				return 0.67;
			case 20:
				return 0.82;
			case 24:
				return 0.2;
			default:
				return 0;
		}
	}

	private SpoonedPanel.View drawnView(Boards.Board board)
	{
		Session session = gson.fromJson("{\"displayName\":\"Milo\",\"bingos\":[{\"name\":\"Winter Bingo\","
			+ "\"host\":\"Demo Host\",\"hostSlug\":\"demo\",\"slug\":\"winter\",\"phase\":\"live\","
			+ "\"startsAt\":\"2026-11-20T20:00:00.000Z\",\"endsAt\":\"2026-12-04T18:00:00.000Z\","
			+ "\"team\":{\"name\":\"Ruby\"},\"eventCode\":\"OTTER-12\",\"claims\":true,\"stats\":true,"
			+ "\"bigDrops\":{\"minGp\":1000000,\"pets\":true}}]}", Session.class);

		return SpoonedPanel.View.builder()
			.paired(true)
			.pairedTo("Milo")
			.rsn("Milo")
			.session(session)
			.codeColor(Brand.GOLD)
			.now(NOW)
			.warnings(Collections.emptyList())
			.sent(Collections.emptyList())
			.boards(Collections.singletonList(board))
			.pins(Pins.NONE.toggle("b1", "t13"))
			.build();
	}

	/** Records the hunting links pressed, as the plugin would send them. */
	private static class HuntingActions extends QuietActions
	{
		final List<String> pressed = new ArrayList<>();

		@Override
		public void setHunting(Boards.Board board, Boards.Tile tile, boolean hunting)
		{
			pressed.add((hunting ? "hunt " : "stop ") + tile.id);
		}

		@Override
		public void togglePin(Boards.Board board, Boards.Tile tile)
		{
			pressed.add("pin " + tile.id);
		}
	}

	@Test
	public void saysImHuntingThisTileApartFromPinningIt() throws Exception
	{
		HuntingActions actions = new HuntingActions();
		SpoonedPanel panel = new SpoonedPanel(actions, new TestPictures());
		panel.refresh(drawnView(drawnBoard(false)));
		SwingUtilities.invokeAndWait(() -> { });
		render(panel, "hunting-empty");
		clickTile(panel, 5, 14);
		render(panel, "hunting");

		assertTrue(showsText(panel, "Rae is hunting this tile"));
		assertTrue(showsText(panel, "Your Tanzanite fang · rejected 5m ago"));
		assertTrue("the links row as before", findLabel(panel, "Open on the website") != null
			&& findLabel(panel, "Pin on screen") != null);
		assertTrue("the hunting link on a row of its own",
			yOf(panel, findLabel(panel, "I'm hunting this tile")) > yOf(panel, findLabel(panel, "Pin on screen")));

		click(panel, "I'm hunting this tile");
		assertEquals("hunting is not pinning", Collections.singletonList("hunt zulrah-uniques"), actions.pressed);
	}

	@Test
	public void saysYouAreHuntingThisTileAndOffersToStop() throws Exception
	{
		HuntingActions actions = new HuntingActions();
		SpoonedPanel panel = new SpoonedPanel(actions, new TestPictures());
		panel.refresh(drawnView(drawnBoard(true)));
		SwingUtilities.invokeAndWait(() -> { });
		render(panel, "hunting-you-empty");
		clickTile(panel, 5, 14);
		render(panel, "hunting-you");

		assertTrue(showsText(panel, "You and Rae are hunting this tile"));
		assertNull(findLabel(panel, "I'm hunting this tile"));

		click(panel, "Stop hunting");
		assertEquals(Collections.singletonList("stop zulrah-uniques"), actions.pressed);
	}

	@Test
	public void offersNoHuntOnACompleteTile() throws Exception
	{
		SpoonedPanel panel = new SpoonedPanel(NO_ACTIONS, new TestPictures());
		panel.refresh(drawnView(drawnBoard(false)));
		SwingUtilities.invokeAndWait(() -> { });
		render(panel, "hunting-complete-empty");
		clickTile(panel, 5, 15);

		assertTrue(findLabel(panel, "Open on the website") != null);
		assertNull(findLabel(panel, "I'm hunting this tile"));
		assertNull(findLabel(panel, "Stop hunting"));
	}

	@Test
	public void showsASharedBigDropAndWhereARejectionCanBeAppealed() throws Exception
	{
		SpoonedPanel panel = new SpoonedPanel(NO_ACTIONS, new TestPictures());
		panel.refresh(drawnView(drawnBoard(false)));
		SwingUtilities.invokeAndWait(() -> { });
		click(panel, "Claims");
		render(panel, "claims-shared-appeal");

		JLabel shared = findLabel(panel, "Shared in Discord");
		assertTrue("the speech bubble beside it", shared != null && shared.getIcon() != null);
		assertEquals(ClaimStatus.SHARED.getColor(), shared.getForeground());
		assertTrue(showsText(panel, "Big drop · 1.6M · not a claim"));

		JLabel appeal = findLabel(panel, "Appeal on the website");
		JLabel resubmit = findLabel(panel, "Resubmit on the website");
		assertTrue(appeal != null && resubmit != null);
		assertTrue("above Resubmit on the website", yOf(panel, appeal) < yOf(panel, resubmit));
	}

	@Test
	public void listsTheSharedDropFirstAsTheNewest()
	{
		Messages.Event unshared = new Messages.BigDrop(Account.of("Milo", 1L), "Rune platebody", 1, 38_000, null, false);
		List<ClaimsTab.ClaimRow> rows = ClaimsTab.collectRows(drawnBoard(false),
			Collections.singletonList(new SentEvent(unshared, NOW, "Not shared: no event posts this drop as a big drop",
				SendResult.IGNORED)));

		// A big drop that was not shared is not a claim, so it is not listed with them
		assertEquals(Arrays.asList("Abyssal whip", "Tanzanite fang", "Kraken tentacle", "Dragon warhammer"), names(rows));
		assertEquals(ClaimStatus.SHARED, rows.get(0).getStatus());
		assertEquals("Big drop · 1.6M · not a claim", rows.get(0).getDetail());
		assertTrue(rows.get(1).canAppeal(NOW));
		assertFalse("not after its time is up", rows.get(1).canAppeal(Instant.parse("2026-11-28T13:58:00Z")));
		assertFalse("only a rejection is appealed", rows.get(2).canAppeal(NOW));
	}

	@Test
	public void showsAnAppealedClaimWaitingForADifferentMod() throws Exception
	{
		Boards.Board board = drawnBoard(false);
		Boards.Claim fang = board.claims().get(1);
		fang.status = "appealed";
		fang.appealUntil = null;
		SpoonedPanel panel = new SpoonedPanel(NO_ACTIONS, new TestPictures());
		panel.refresh(drawnView(board));
		SwingUtilities.invokeAndWait(() -> { });
		click(panel, "Claims");
		render(panel, "claims-appealed");

		assertTrue(findLabel(panel, "Appealed") != null);
		assertTrue("the rejection's reason", showsText(panel, "Zulrah uniques · \"No code in the screenshot\""));
		assertTrue(showsText(panel, "Waiting for a different mod"));
		assertNull(findLabel(panel, "Appeal on the website"));
		assertNull(findLabel(panel, "Resubmit on the website"));
	}

	@Test
	public void countsNoAppealOrSharedDropAsADecision()
	{
		List<Boards.Claim> claims = drawnBoard(false).claims();
		Instant before = Instant.parse("2026-11-27T11:00:00Z");

		// The rejection, the question and the approval; not the shared drop
		assertEquals(3, ClaimsTab.countUnseenDecisions(claims, before));

		claims.get(1).status = "appealed";
		assertEquals(2, ClaimsTab.countUnseenDecisions(claims, before));
	}

	private SentEvent notSubmitted()
	{
		Messages.Event tassets = new Messages.Loot(Account.of("Kestrel", 1L), "General Graardor",
			Collections.singletonList(new Messages.Item(11834, "Bandos tassets", 1, null)), null);
		return new SentEvent(tassets, NOW.minusSeconds(3600),
			"This event requires a screenshot with every claim, and the plugin could not take one."
				+ " Submit this claim on the website.", SendResult.FAILED);
	}

	@Test
	public void listsClaimsNewestFirstWithTheDropsThatWereNotSubmitted()
	{
		List<ClaimsTab.ClaimRow> rows = ClaimsTab.collectRows(board(), Collections.singletonList(notSubmitted()));

		assertEquals(Arrays.asList("Dragon warhammer", "Vorkath's head", "Abyssal whip", "120 x Zulrah's scales",
			"Bandos tassets"), names(rows));
		assertEquals(ClaimStatus.NOT_SUBMITTED, rows.get(4).getStatus());
		assertEquals(ClaimStatus.NEEDS_INFO, rows.get(3).getStatus());
	}

	@Test
	public void countsTheDecisionsMadeSinceTheClaimsWereLastSeen()
	{
		List<Boards.Claim> claims = board().claims();

		// Approved at 14:01:58. The claim from 14:01:20 is still pending, so it is not counted.
		assertEquals(1, ClaimsTab.countUnseenDecisions(claims, Instant.parse("2026-11-27T14:00:00Z")));
		assertEquals(3, ClaimsTab.countUnseenDecisions(claims, Instant.parse("2026-11-27T13:00:00Z")));
		assertEquals(0, ClaimsTab.countUnseenDecisions(claims, NOW));
	}

	@Test
	public void formatsTheHuntersOfATile()
	{
		Boards.Tile tile = new Boards.Tile();
		assertNull(TileCards.formatHunters(tile, "Kestrel", "this tile"));

		tile.hunters = Collections.singletonList("Moss");
		assertEquals("Moss is hunting this tile", TileCards.formatHunters(tile, "Kestrel", "this tile"));

		tile.hunters = Arrays.asList("Moss", "Kai", "Rae");
		assertEquals("Moss, Kai and Rae are hunting this tile", TileCards.formatHunters(tile, "Kestrel", "this tile"));
	}

	@Test
	public void namesThePlayerFirstAsYouWhenTheyHuntATile()
	{
		// The website lists the player by name, in the order hunters said so
		Boards.Tile tile = new Boards.Tile();
		tile.youHunt = true;
		tile.hunters = Arrays.asList("Rae", "Kestrel");
		assertEquals("You and Rae are hunting this tile", TileCards.formatHunters(tile, "Kestrel", "this tile"));

		tile.hunters = Collections.singletonList("Kestrel");
		assertEquals("You are hunting this tile", TileCards.formatHunters(tile, "Kestrel", "this tile"));

		tile.hunters = Arrays.asList("Kestrel", "Moss", "Rae");
		assertEquals("You, Moss and Rae are hunting this tile", TileCards.formatHunters(tile, "Kestrel", "this tile"));

		// A teammate with the player's name is still listed: only the player is left out
		tile.hunters = Arrays.asList("Kestrel", "Kestrel");
		assertEquals("You and Kestrel are hunting this tile", TileCards.formatHunters(tile, "Kestrel", "this tile"));
	}

	@Test
	public void formatsThePlayersOwnClaimOnATile()
	{
		Boards.Claim claim = board().claims().get(3);

		assertEquals("Your Vorkath's head · submitted 40s ago", TileCards.formatClaim(claim, NOW));
		assertEquals("Your Vorkath's head · submitted just now", TileCards.formatClaim(claim, Instant.parse("2026-11-27T14:01:22Z")));
	}

	@Test
	public void asksForATilesStartingScreenshotAndTakesIt() throws Exception
	{
		List<String> taken = new ArrayList<>();
		SpoonedPanel panel = new SpoonedPanel(new QuietActions()
		{
			@Override
			public void takeStartingScreenshot(Boards.Board board, Boards.Tile tile)
			{
				taken.add(tile.id);
			}
		}, new TestPictures());
		Boards.Board board = board();
		board.tiles().get(16).start = gson.fromJson(
			"{\"shows\":\"Your bank, searched for scales\",\"forTeam\":false,\"refuse\":true,\"added\":null}",
			Boards.Start.class);
		Session session = gson.fromJson("{\"displayName\":\"Kestrel\",\"bingos\":[{\"name\":\"Winter Bingo\","
			+ "\"host\":\"Wolfpack\",\"hostSlug\":\"demo\",\"slug\":\"winter\",\"phase\":\"live\","
			+ "\"startsAt\":\"2026-11-20T20:00:00.000Z\",\"endsAt\":\"2026-12-04T18:00:00.000Z\","
			+ "\"team\":{\"name\":\"Iron Wolves\"},\"eventCode\":\"WOLFPACK\",\"claims\":true,\"stats\":true}]}",
			Session.class);

		panel.refresh(SpoonedPanel.View.builder()
			.paired(true)
			.pairedTo("Kestrel")
			.rsn("Kestrel")
			.session(session)
			.codeColor(Brand.GOLD)
			.now(NOW)
			.warnings(Collections.emptyList())
			.sent(Collections.emptyList())
			.boards(Collections.singletonList(board))
			.pins(Pins.NONE)
			.build());
		SwingUtilities.invokeAndWait(() -> { });
		// Laid out first, so the click lands on tile 17 of the grid.
		render(panel, "board-start-empty");
		click(panel, "Tile 17");
		render(panel, "board-start");

		assertTrue(findLabel(panel, "Starting screenshot needed") != null);
		assertTrue(showsText(panel, "It should show: Your bank, searched for scales"));

		click(panel, "Take the starting screenshot");
		assertEquals(Collections.singletonList("t17"), taken);
	}

	@Test
	public void showsASessionUnderItsTileAndSubmitsItNow() throws Exception
	{
		List<Integer> submitted = new ArrayList<>();
		SpoonedPanel panel = new SpoonedPanel(new QuietActions()
		{
			@Override
			public void submitSession(int sessionId)
			{
				submitted.add(sessionId);
			}
		}, new TestPictures());
		Session session = gson.fromJson("{\"displayName\":\"Kestrel\",\"bingos\":[]}", Session.class);
		// 19:58 on the player's own clock, as the panel shows it
		Instant since = java.time.LocalDate.of(2026, 12, 1).atTime(19, 58)
			.atZone(java.time.ZoneId.systemDefault()).toInstant();
		SpoonedPanel.SessionCard card = new SpoonedPanel.SessionCard(4, SeenKind.LAPS, since,
			"This session: 7 laps", 10);

		panel.refresh(SpoonedPanel.View.builder()
			.paired(true)
			.rsn("Kestrel")
			.session(session)
			.now(NOW)
			.warnings(Collections.emptyList())
			.sent(Collections.emptyList())
			.boards(Collections.singletonList(board()))
			.pins(Pins.NONE)
			.sessions(Collections.singletonMap(SeenWatch.key("b1", "t17"), Collections.singletonList(card)))
			.build());
		SwingUtilities.invokeAndWait(() -> { });
		render(panel, "session-empty");
		assertNull("only under its own tile", findLabel(panel, "This session: 7 laps"));

		click(panel, "Tile 17");
		render(panel, "session");

		assertTrue(findLabel(panel, "This session: 7 laps") != null);
		assertTrue(showsText(panel, "Since 19:58. Submitted as one claim when you log out, hop worlds or run no lap"
			+ " for 10 minutes."));

		click(panel, "Submit now");
		assertEquals(Collections.singletonList(4), submitted);
	}

	@Test
	public void drawsEveryTab() throws Exception
	{
		SpoonedPanel panel = new SpoonedPanel(NO_ACTIONS, new TestPictures());
		Session session = gson.fromJson("{\"displayName\":\"Kestrel\",\"bingos\":[{\"name\":\"Winter Bingo\","
			+ "\"host\":\"Wolfpack\",\"hostSlug\":\"demo\",\"slug\":\"winter\",\"phase\":\"live\","
			+ "\"startsAt\":\"2026-11-20T20:00:00.000Z\",\"endsAt\":\"2026-12-04T18:00:00.000Z\","
			+ "\"team\":{\"name\":\"Iron Wolves\"},\"eventCode\":\"WOLFPACK\",\"claims\":true,\"stats\":true}]}",
			Session.class);
		SpoonedPanel.View view = SpoonedPanel.View.builder()
			.paired(true)
			.pairedTo("Kestrel")
			.rsn("Kestrel")
			.session(session)
			.codeColor(Brand.GOLD)
			.now(NOW)
			.warnings(Collections.emptyList())
			.sent(Collections.singletonList(notSubmitted()))
			.boards(Collections.singletonList(board()))
			.pins(Pins.NONE.toggle("b1", "t17").toggle("b1", "t3"))
			.build();

		panel.refresh(view);
		SwingUtilities.invokeAndWait(() -> { });
		render(panel, "board-empty");

		click(panel, "Tile 17");
		render(panel, "board-tile");

		click(panel, "Still to do · 4");
		render(panel, "board-todo");

		click(panel, "Standings");
		render(panel, "standings");

		click(panel, "Claims");
		render(panel, "claims");
	}

	@Test
	public void pairsWithOneButtonThenShowsTheCodeToCheckInTheBrowser() throws Exception
	{
		SpoonedPanel panel = new SpoonedPanel(NO_ACTIONS, new TestPictures());
		SpoonedPanel.View.ViewBuilder unpaired = SpoonedPanel.View.builder()
			.paired(false)
			.approvalAddress("spooned.rs/pair")
			.now(NOW)
			.warnings(Collections.emptyList())
			.sent(Collections.emptyList())
			.boards(Collections.emptyList())
			.pins(Pins.NONE);

		panel.refresh(unpaired.build());
		SwingUtilities.invokeAndWait(() -> { });
		render(panel, "pair");
		assertTrue("one button to pair", findButton(panel, "Pair") != null);

		panel.refresh(unpaired.pairingCode("K7Q-M4T").build());
		SwingUtilities.invokeAndWait(() -> { });
		render(panel, "pair-waiting");
		assertTrue("the code to check", findLabel(panel, "K7Q-M4T") != null);
		assertTrue("the way back to the page", findLabel(panel, "Open the page again") != null);

		panel.refresh(unpaired.paired(true).pairingCode(null).pairedTo("Olive").build());
		SwingUtilities.invokeAndWait(() -> { });
		render(panel, "paired");
		assertTrue("the paired account's name", findLabel(panel, "Paired to Olive") != null);
	}

	@Test
	public void countsADecisionOnTheClaimsTabUntilItIsViewed() throws Exception
	{
		SpoonedPanel panel = new SpoonedPanel(NO_ACTIONS, new TestPictures());
		Boards.Board board = board();
		// Decided after the panel was created, so the player has not seen it
		board.claims().get(1).at = Instant.now().plusSeconds(5).toString();
		Session session = gson.fromJson("{\"bingos\":[]}", Session.class);

		panel.refresh(SpoonedPanel.View.builder()
			.paired(true)
			.rsn("Kestrel")
			.session(session)
			.now(NOW)
			.warnings(Collections.emptyList())
			.sent(Collections.emptyList())
			.boards(Collections.singletonList(board))
			.pins(Pins.NONE)
			.build());
		SwingUtilities.invokeAndWait(() -> { });
		render(panel, "badge");

		JLabel claims = findLabel(panel, "Claims");
		assertTrue("the Claims tab counts the decision", claims != null && claims.getIcon() != null);
		assertEquals("1 new decision on your claims", claims.getToolTipText());
	}

	@Test
	public void showsTheSessionProblemInsteadOfChecking() throws Exception
	{
		String problem = SpoonedPlugin.sessionProblem(SpoonedApi.Failure.UNREACHABLE, null);
		assertEquals("Could not reach the website. The plugin tries again every minute.", problem);
		assertEquals("Too many requests. The plugin tries again every minute.",
			SpoonedPlugin.sessionProblem(SpoonedApi.Failure.REFUSED, "Too many requests."));

		SpoonedPanel panel = new SpoonedPanel(NO_ACTIONS, new TestPictures());
		panel.refresh(SpoonedPanel.View.builder()
			.paired(true)
			.rsn("Iris")
			.sessionProblem(problem)
			.now(NOW)
			.warnings(Collections.emptyList())
			.sent(Collections.emptyList())
			.boards(Collections.emptyList())
			.pins(Pins.NONE)
			.build());
		SwingUtilities.invokeAndWait(() -> { });
		render(panel, "unreachable");

		assertTrue("the panel offers to try again", findLabel(panel, "Try again") != null);
		assertNull("the checking note is gone", findLabel(panel, "Checking your events..."));
	}

	private static List<String> names(List<ClaimsTab.ClaimRow> rows)
	{
		String[] names = new String[rows.size()];

		for (int index = 0; index < rows.size(); index++)
		{
			names[index] = rows.get(index).getName();
		}

		return Arrays.asList(names);
	}

	/**
	 * Clicks the label with this text. Text starting with "Tile " clicks tile
	 * 17 on the grid instead.
	 */
	private static void click(SpoonedPanel panel, String text) throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			JComponent target = text.startsWith("Tile ") ? find(panel, BoardGrid.class) : findLabel(panel, text);
			assertTrue("nothing to click for " + text, target != null);
			int x = 1;
			int y = 1;

			if (target instanceof BoardGrid)
			{
				// Tile 17 is in the third row and third column of the 7-column grid, which has 3px gaps
				int cell = (target.getWidth() - 6 * 3) / 7;
				x = 2 * (cell + 3) + cell / 2;
				y = 2 * (cell + 3) + cell / 2;
			}

			MouseEvent click = new MouseEvent(target, MouseEvent.MOUSE_CLICKED, 0, 0, x, y, 1, false);

			for (MouseListener listener : target.getMouseListeners())
			{
				listener.mouseClicked(click);
			}
		});
		SwingUtilities.invokeAndWait(() -> { });
	}

	/** Clicks a tile on a grid of this many columns, as the player would. */
	private static void clickTile(SpoonedPanel panel, int columns, int position) throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			BoardGrid grid = find(panel, BoardGrid.class);
			assertTrue("no grid to click", grid != null);
			// The grid has 3px gaps between its cells
			int cell = (grid.getWidth() - (columns - 1) * 3) / columns;
			int x = ((position - 1) % columns) * (cell + 3) + cell / 2;
			int y = ((position - 1) / columns) * (cell + 3) + cell / 2;
			MouseEvent click = new MouseEvent(grid, MouseEvent.MOUSE_CLICKED, 0, 0, x, y, 1, false);

			for (MouseListener listener : grid.getMouseListeners())
			{
				listener.mouseClicked(click);
			}
		});
		SwingUtilities.invokeAndWait(() -> { });
	}

	/** Where a component is from the top of the panel, once laid out by {@link #render}. */
	private static int yOf(SpoonedPanel panel, Component component)
	{
		assertTrue("nothing there", component != null);
		return SwingUtilities.convertPoint(component.getParent(), component.getLocation(), panel).y;
	}

	private static JButton findButton(Container container, String text)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof JButton && text.equals(((JButton) child).getText()))
			{
				return (JButton) child;
			}

			if (child instanceof Container)
			{
				JButton found = findButton((Container) child, text);

				if (found != null)
				{
					return found;
				}
			}
		}

		return null;
	}

	/** Whether any label says these words, wrapped or not. */
	static boolean showsText(Container container, String words)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel && ((JLabel) child).getText() != null && ((JLabel) child).getText().contains(words))
			{
				return true;
			}

			if (child instanceof Container && showsText((Container) child, words))
			{
				return true;
			}
		}

		return false;
	}

	static JLabel findLabel(Container container, String text)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel && text.equals(((JLabel) child).getText()))
			{
				return (JLabel) child;
			}

			if (child instanceof Container)
			{
				JLabel found = findLabel((Container) child, text);

				if (found != null)
				{
					return found;
				}
			}
		}

		return null;
	}

	static <T extends JComponent> T find(Container container, Class<T> type)
	{
		for (Component child : container.getComponents())
		{
			if (type.isInstance(child))
			{
				return type.cast(child);
			}

			if (child instanceof Container)
			{
				T found = find((Container) child, type);

				if (found != null)
				{
					return found;
				}
			}
		}

		return null;
	}

	/**
	 * Lays the panel out at the sidebar's width and paints it to an image,
	 * which is saved when SPOONED_PANEL_SHOTS is set.
	 */
	private static void render(SpoonedPanel panel, String name) throws Exception
	{
		BufferedImage[] image = new BufferedImage[1];

		SwingUtilities.invokeAndWait(() ->
		{
			int width = SpoonedPanel.PANEL_WIDTH;
			panel.setSize(width, 2000);
			layOut(panel);
			int height = panel.getPreferredSize().height;
			panel.setSize(width, height);
			layOut(panel);

			image[0] = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
			Graphics2D graphics = image[0].createGraphics();
			panel.printAll(graphics);
			graphics.dispose();
		});

		String directory = System.getenv("SPOONED_PANEL_SHOTS");

		if (directory != null && !directory.isEmpty())
		{
			ImageIO.write(image[0], "png", new File(directory, "panel-" + name + ".png"));
		}
	}

	static void layOut(Container container)
	{
		container.doLayout();

		for (Component child : container.getComponents())
		{
			if (child instanceof Container)
			{
				layOut((Container) child);
			}
		}
	}
}

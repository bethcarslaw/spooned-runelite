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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.junit.Test;

/**
 * The first tab of each event type that has one of its own. Each test builds
 * the panel from what the website would send, clicks it as a player would,
 * and paints it, so that a tab that cannot be drawn fails here.
 */
public class EventTabsTest
{
	private static final Instant NOW = Instant.parse("2026-11-27T14:02:00Z");

	private final Gson gson = new Gson();

	/** Records what the panel asks the plugin to do. */
	private final List<String> asked = new ArrayList<>();

	private final SpoonedPanel panel = new SpoonedPanel(new SpoonedPanelTest.QuietActions()
	{
		@Override
		public void openTile(Boards.Board board, Boards.Tile tile)
		{
			asked.add("open " + tile.id);
		}

		@Override
		public void openBoard(Boards.Board board)
		{
			asked.add("open the event");
		}

		@Override
		public void togglePin(Boards.Board board, Boards.Tile tile)
		{
			asked.add("pin " + tile.id);
		}

		@Override
		public void toggleFollowed(Boards.Board board)
		{
			asked.add("pin what the team is on");
		}

		@Override
		public void toggleRandomPin(Boards.Board board)
		{
			asked.add("pin the random event");
		}

		@Override
		public void setHunting(Boards.Board board, Boards.Tile tile, boolean hunting)
		{
			asked.add((hunting ? "hunt " : "stop hunting ") + tile.id);
		}

		@Override
		public void setPins(Boards.Board board, List<Boards.Tile> tiles)
		{
			asked.add("pin only " + tiles.stream().map(tile -> tile.id).collect(Collectors.toList()));
		}
	}, new TestPictures());

	@Test
	public void showsTheTeamsBountyUntilAnotherIsOpened() throws Exception
	{
		show(bounties("\"current\":2,\"skips\":\"1 skip left\""), Pins.NONE);

		assertShows("Bounties", "Your bounty · 2 of 3", "Sarachnis", "Pays up to 20 pts", "1 skip left");

		click("Pin my bounty");
		clickSquare(3, 1);
		assertShows("Most Wanted · 3 of 3", "Corporeal Beast");
		assertNull("only the team's own bounty can be pinned", label("Pin my bounty"));

		clickSquare(3, 2);
		assertEquals(Arrays.asList("pin what the team is on", "open t3"), asked);

		// The same one again goes back to the team's own
		clickSquare(3, 1);
		assertShows("Your bounty · 2 of 3");
	}

	@Test
	public void saysWhenTheWantedListIsFinished() throws Exception
	{
		show(bounties("\"current\":null,\"finished\":\"Ruby finished the list 3h ago.\""), Pins.NONE);

		assertShows("List finished", "1 of 3 collected", "Ruby finished the list 3h ago.");
	}

	@Test
	public void showsThePlayersWeekAndTheRace() throws Exception
	{
		String race = "\"gain\":\"+97\",\"unit\":\"kills gained\",\"place\":\"3rd\",\"of\":\"of 12 players\","
			+ "\"chase\":\"22 more kills to pass Wren\",\"chaseShare\":0.8,\"race\":\"The race\",\"scale\":\"Bars against 1st\","
			+ "\"players\":[{\"place\":\"1\",\"name\":\"Wren\",\"color\":\"#b84f88\",\"amount\":\"+118\",\"share\":1},"
			+ "{\"place\":\"2\",\"name\":\"Rae\",\"color\":\"#4898ee\",\"amount\":\"+97\",\"share\":0.8,\"yours\":true}]";
		show(week(race), Pins.NONE);

		assertShows("Week", "Boss of the Week", "Vorkath", "22 more kills to pass Wren", "The race", "Bars against 1st");

		click("Pin my week");
		click("Open on the website");
		assertEquals(Arrays.asList("pin what the team is on", "open the event"), asked);

		show(week(race), Pins.NONE.toggle("b1", Pins.FOLLOWED));
		assertShows("Unpin");
	}

	@Test
	public void leavesTheRaceOutWhereOtherPlayersAreHidden() throws Exception
	{
		show(week("\"gain\":\"+97\",\"unit\":\"kills gained\",\"race\":\"The race\",\"players\":[]"), Pins.NONE);

		assertShows("Vorkath", "Counted at your next logout.");
		assertNull(label("The race"));
	}

	@Test
	public void opensAContractsCardAndPinsThemTogether() throws Exception
	{
		show(contracts(), Pins.NONE);
		assertShows("Contracts", "Open now", "DT2 Quartz", "Closes in 9h 28m", "Beef Pet", "7 closed · 15 to come");
		assertNull("closed until it is clicked", label("I'm hunting this contract"));

		click("DT2 Quartz");
		assertShows("I'm hunting this contract");
		click("Pin on screen");
		click("Pin all 2");
		assertEquals(Arrays.asList("pin t1", "pin only [t1, t2]"), asked);

		click("DT2 Quartz");
		assertNull(label("I'm hunting this contract"));

		show(contracts(), Pins.NONE.toggle("b1", "t1").toggle("b1", "t2"));
		click("Unpin all");
		assertEquals("pin only []", asked.get(2));
	}

	@Test
	public void showsTheClueTheTeamIsOnAndWhereARollLands() throws Exception
	{
		show(trail("\"eyebrow\":\"Square 2 of 3\",\"number\":2,\"tile\":2,\"roll\":{\"last\":\"Last roll: 1\","
			+ "\"faces\":[{\"roll\":1,\"to\":3,\"kind\":\"step\"},{\"roll\":2,\"to\":null,\"kind\":\"finish\"}],"
			+ "\"note\":\"Roll a 2 to finish.\"}"), Pins.NONE);

		assertShows("Trail", "Square 2 of 3", "Sarachnis", "Last roll: 1", "Roll a 2 to finish.");

		clickSquare(1, 1);
		assertShows("Clue 1 of 3", "Scurrius");
		assertNull("only the team's own clue can be pinned", label("Pin my clue"));
	}

	@Test
	public void showsTheRoutesAtAFork() throws Exception
	{
		show(trail("\"eyebrow\":\"Clue 2 of 3\",\"number\":2,\"tile\":null,\"forks\":[2],"
			+ "\"fork\":[{\"name\":\"Wilderness route\",\"text\":\"2 clues, first Sarachnis\"},"
			+ "{\"name\":\"Slayer route\",\"text\":\"2 clues, first Kraken\"}]"), Pins.NONE);

		assertShows("The trail forks here");
		click("Pick a route on the website");
		assertEquals(Collections.singletonList("open the event"), asked);
	}

	@Test
	public void showsTheCasketOnceTheTrailIsFinished() throws Exception
	{
		show(trail("\"eyebrow\":\"Trail finished\",\"number\":4,\"tile\":null,"
			+ "\"finished\":\"Ruby reached the casket 1st.\""), Pins.NONE);

		assertShows("Trail finished", "The casket");
		clickSquare(3, 1);
		assertShows("Corporeal Beast");
	}

	@Test
	public void showsTheGroupTheTeamIsInAndOneOfItsClues() throws Exception
	{
		show(groups("\"eyebrow\":\"Square 2 of 3\",\"number\":2,\"roll\":{\"last\":\"Last roll: 1\","
			+ "\"faces\":[{\"roll\":1,\"to\":3,\"kind\":\"group\"},{\"roll\":2,\"to\":null,\"kind\":\"finish\"}],"
			+ "\"note\":\"Any roll reaches Elite.\"}", true), Pins.NONE);

		assertShows("Trail", "Group 1 of 2", "Hard", "Complete any clue, then roll. 1 square to Elite.");
		// The first clue is complete, so the card starts on the next
		assertShows("Rolls", "Sarachnis", "Any roll reaches Elite.");
		assertNull("a team has no one clue to follow", label("Pin my clue"));

		click("Pin on screen");
		click("I'm hunting this clue");
		assertEquals(Arrays.asList("pin t2", "hunt t2"), asked);

		clickSquare(GroupClues.class, 1, 1);
		assertShows("Scurrius");
		assertNull("a complete clue is not pinned", label("Pin on screen"));
	}

	@Test
	public void opensAnotherGroupAndGoesBack() throws Exception
	{
		show(groups("\"eyebrow\":\"Square 2 of 3\",\"number\":2", true), Pins.NONE);

		clickSquare(GroupList.class, 1, 1);
		assertShows("Group 2 of 2", "Corporeal Beast");
		assertNull("a clue ahead is not hunted", label("I'm hunting this clue"));

		clickSquare(GroupList.class, 1, 1);
		assertShows("Group 1 of 2", "Sarachnis");
	}

	@Test
	public void showsTheCasketAndTheGroupsOnceATrailWithGroupsIsFinished() throws Exception
	{
		show(groups("\"eyebrow\":\"Trail finished\",\"number\":4,\"finished\":\"Ruby reached the casket 1st.\"", false), Pins.NONE);

		assertShows("Trail finished", "The casket");
		clickSquare(GroupList.class, 2, 1);
		assertShows("Hard", "Sarachnis");
	}

	@Test
	public void showsTheWatersOfABroadside() throws Exception
	{
		show(board("\"columns\":3,\"todo\":[2,3],\"broadside\":{\"fires\":\"Completing it fires at this square.\",\"waters\":["
			+ "{\"name\":\"Ruby\",\"color\":\"#4898ee\",\"yours\":true,\"marks\":[{\"square\":0,\"hit\":true},{\"square\":2,\"hit\":false}],"
			+ "\"ships\":[{\"squares\":[0,1],\"sunk\":false}],\"text\":\"1 of 1 ship afloat\"},"
			+ "{\"name\":\"Sapphire\",\"color\":\"#b84f88\",\"marks\":[],\"ships\":[],\"text\":\"0 hits · none sunk\"}]}"), Pins.NONE);

		assertShows("Board", "To do · 2");
		clickSquare(2, 1);
		assertShows("Completing it fires at this square.");

		click("Waters");
		assertNotNull(SpoonedPanelTest.find(panel, WatersMap.class));
	}

	@Test
	public void showsTheRandomEventOverTheTabs() throws Exception
	{
		Boards.Board board = board("\"columns\":3");
		board.random = randomEvent("");
		show(board, Pins.NONE);

		assertShows("Random event", "41:07", "Drill Demon", "25 Zulrah kills", "17/25", "2nd place pays +3",
			"Sapphire finished 1st at " + DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
				.format(Instant.parse("2026-11-27T13:57:00Z")));
		click("Pin on screen");
		click("I'm hunting this");
		assertEquals(Arrays.asList("pin the random event", "hunt own"), asked);

		board.random = randomEvent("\"hunting\":true");
		show(board, Pins.NONE.toggle("b1", Pins.RANDOM));
		assertShows("Unpin", "Stop hunting");
	}

	@Test
	public void asksNothingMoreOfATeamThatHasFinishedTheRandomEvent() throws Exception
	{
		Boards.Board board = board("\"columns\":3");
		board.random = randomEvent("\"finished\":true,\"share\":1,\"progress\":\"25/25\",\"pays\":\"Finished 2nd +3\",\"worth\":\"\"");
		show(board, Pins.NONE);

		assertShows("Finished 2nd +3");
		assertNull(label("Pin on screen"));
		assertNull(label("I'm hunting this"));
	}

	/** As the website sends one: {@code parts} replaces any of it. */
	static Boards.RandomEvent randomEvent(String parts)
	{
		return new Gson().fromJson("{\"id\":\"r1\",\"picture\":{\"item\":20026,\"quantity\":1},\"name\":\"Drill Demon\","
			+ "\"task\":\"25 Zulrah kills\",\"endsAt\":\"2026-11-27T14:43:07.000Z\",\"share\":0.68,\"progress\":\"17/25\","
			+ "\"pays\":\"2nd place pays +3\",\"worth\":\"+3\",\"pin\":\"Zulrah kills\",\"last\":{\"text\":\"Sapphire finished 1st\","
			+ "\"color\":\"#d36ea8\",\"at\":\"2026-11-27T13:57:00.000Z\"},\"tile\":\"own\"" + (parts.isEmpty() ? "" : "," + parts) + "}",
			Boards.RandomEvent.class);
	}

	private Boards.Board bounties(String list)
	{
		return board("\"followed\":{\"pin\":\"Pin my bounty\",\"text\":\"Sarachnis\"},\"bounties\":{" + list + ",\"list\":["
			+ "{\"status\":\"collected\",\"eyebrow\":\"Bounty · 1 of 3\",\"progress\":\"15/15 kills\",\"pays\":\"Collected 1st, paid 20 pts.\","
			+ "\"foot\":\"1st +20\",\"ladder\":[]},"
			+ "{\"status\":\"current\",\"eyebrow\":\"Your bounty · 2 of 3\",\"progress\":\"8/35 kills\",\"pays\":\"Pays up to 20 pts\","
			+ "\"foot\":\"8/35\",\"ladder\":[{\"who\":\"1st Olive\",\"pays\":\"20 pts\",\"taken\":true},"
			+ "{\"who\":\"You: 2nd\",\"pays\":\"15 pts\",\"yours\":true}],"
			+ "\"trophy\":{\"name\":\"Trophy: Giant egg sac\",\"pays\":\"+20 pts\",\"note\":\"Open until the event ends\",\"picture\":{\"item\":23517}}},"
			+ "{\"status\":\"ahead\",\"mostWanted\":true,\"eyebrow\":\"Most Wanted · 3 of 3\",\"progress\":\"0/5 kills\",\"pays\":\"Pays up to 40 pts\","
			+ "\"foot\":\"40 pts\",\"ladder\":[]}]}");
	}

	private Boards.Board week(String week)
	{
		return board("\"followed\":{\"pin\":\"Pin my week\",\"text\":\"97 kills gained\"},"
			+ "\"week\":{\"picture\":{\"item\":22106},\"eyebrow\":\"Boss of the Week\",\"name\":\"Vorkath\","
			+ "\"read\":\"Counted at your next logout.\"," + week + "}");
	}

	private Boards.Board contracts()
	{
		return board("\"contracts\":{\"open\":["
			+ "{\"tile\":1,\"left\":\"9h 28m\",\"share\":0.3,\"worth\":\"2 pts\",\"places\":["
			+ "{\"text\":\"1st Kestrel\",\"color\":\"#06ac9d\"},{\"text\":\"2nd +1\",\"next\":true}]},"
			+ "{\"tile\":2,\"left\":\"21h 28m\",\"share\":0.6,\"worth\":\"3 pts\",\"places\":[],\"note\":\"2 finished so far\"}],"
			+ "\"next\":{\"title\":\"Next contract in 9h 28m\",\"text\":\"When DT2 Quartz closes\"},"
			+ "\"counts\":\"7 closed · 15 to come\","
			+ "\"all\":[\"missed\",\"finished\",\"open\",\"open_finished\",\"to_come\"]}", "DT2 Quartz", "Beef Pet", "Zalcano");
	}

	private Boards.Board trail(String trail)
	{
		return board("\"followed\":{\"pin\":\"Pin my clue\",\"text\":\"2. Sarachnis\"},\"trail\":{" + trail + ",\"squares\":["
			+ "{\"number\":1,\"eyebrow\":\"Clue 1 of 3\",\"tile\":1,\"state\":\"done\"},"
			+ "{\"number\":2,\"eyebrow\":\"Clue 2 of 3\",\"tile\":2,\"state\":\"current\",\"jump\":3},"
			+ "{\"number\":3,\"eyebrow\":\"Clue 3 of 3\",\"tile\":3,\"state\":\"ahead\"}],"
			+ "\"markers\":[{\"name\":\"Sapphire\",\"color\":\"#b84f88\",\"number\":2,\"atFork\":true},"
			+ "{\"name\":\"Ruby\",\"color\":\"#4898ee\",\"number\":2}]}");
	}

	// Elite at the top with one clue, and Hard under it with two. The teams in Hard are Sapphire and Ruby.
	private Boards.Board groups(String trail, boolean here)
	{
		String teams = "[{\"name\":\"Sapphire\",\"color\":\"#b84f88\"},{\"name\":\"Ruby\",\"color\":\"#4898ee\"}]";
		return board("\"trail\":{" + trail + ",\"squares\":[],\"markers\":[],\"groups\":["
			+ "{\"eyebrow\":\"Group 2 of 2\",\"name\":\"Elite\",\"text\":\"1 clue. Your team isn't here yet.\",\"look\":\"desert\","
			+ "\"here\":false,\"teams\":[],\"clues\":[{\"number\":3,\"tile\":3,\"state\":\"ahead\",\"dice\":1,\"teams\":[]}]},"
			+ "{\"eyebrow\":\"Group 1 of 2\",\"name\":\"Hard\",\"text\":\"Complete any clue, then roll. 1 square to Elite.\","
			+ "\"here\":" + here + ",\"teams\":" + teams + ",\"clues\":["
			+ "{\"number\":1,\"tile\":1,\"state\":\"done\",\"dice\":1,\"teams\":[]},"
			+ "{\"number\":2,\"tile\":2,\"state\":\"open\",\"dice\":2,\"teams\":" + teams + "}]}]}");
	}

	/** A board of three tiles, t1 to t3, with the parts an event type adds. */
	private Boards.Board board(String parts, String... names)
	{
		String[] tiles = names.length > 0 ? names : new String[]{"Scurrius", "Sarachnis", "Corporeal Beast"};
		StringBuilder json = new StringBuilder();

		for (int i = 0; i < tiles.length; i++)
		{
			json.append(i == 0 ? "" : ",").append("{\"id\":\"t").append(i + 1).append("\",\"position\":").append(i + 1)
				.append(",\"name\":\"").append(tiles[i]).append("\",\"points\":\"2 pts\",\"state\":\"")
				.append(i == 0 && names.length == 0 ? "complete" : "in_progress")
				.append("\",\"fraction\":0.5,\"progress\":\"1/2\",\"picture\":{\"item\":4151,\"quantity\":1}}");
		}

		return gson.fromJson("{\"bingo\":{\"id\":\"b1\",\"name\":\"Winter Event\",\"hostSlug\":\"demo\",\"slug\":\"winter\"},"
			+ "\"team\":{\"name\":\"Ruby\",\"number\":1,\"color\":\"#4898ee\"},"
			+ "\"standing\":{\"rank\":\"2nd\",\"line\":\"3 behind Sapphire\"},\"standings\":[],\"claims\":[],\"records\":[],"
			+ "\"tiles\":[" + json + "]," + parts + "}", Boards.Board.class);
	}

	private void show(Boards.Board board, Pins pins) throws Exception
	{
		Session session = gson.fromJson("{\"displayName\":\"Rae\",\"bingos\":[{\"name\":\"Winter Event\","
			+ "\"host\":\"Demo Host\",\"hostSlug\":\"demo\",\"slug\":\"winter\",\"phase\":\"live\","
			+ "\"startsAt\":\"2026-11-20T20:00:00.000Z\",\"endsAt\":\"2026-12-04T18:00:00.000Z\","
			+ "\"team\":{\"name\":\"Ruby\"},\"eventCode\":\"OTTER-12\",\"claims\":true,\"stats\":true}]}", Session.class);
		panel.refresh(SpoonedPanel.View.builder()
			.paired(true)
			.pairedTo("Rae")
			.rsn("Rae")
			.session(session)
			.codeColor(Brand.GOLD)
			.now(NOW)
			.warnings(Collections.emptyList())
			.sent(Collections.emptyList())
			.boards(Collections.singletonList(board))
			.pins(pins)
			.build());
		paint();
	}

	private void assertShows(String... texts)
	{
		for (String text : texts)
		{
			assertTrue("not shown: " + text, SpoonedPanelTest.showsText(panel, text));
		}
	}

	private JComponent label(String text)
	{
		return SpoonedPanelTest.findLabel(panel, text);
	}

	// A label takes the click itself, or the card that it is on does
	private void click(String text) throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			JComponent target = label(text);
			assertNotNull("nothing to click for " + text, target);

			while (target.getMouseListeners().length == 0)
			{
				target = (JComponent) target.getParent();
			}

			click(target, 1, 1, 1);
		});
		paint();
	}

	private void clickSquare(int number, int times) throws Exception
	{
		clickSquare(Squares.class, number, times);
	}

	private void clickSquare(Class<? extends Squares> kind, int number, int times) throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			Squares squares = SpoonedPanelTest.find(panel, kind);
			Rectangle bounds = squares.boundsOf(number);
			click(squares, (int) bounds.getCenterX(), (int) bounds.getCenterY(), times);
		});
		paint();
	}

	private static void click(JComponent target, int x, int y, int times)
	{
		MouseEvent click = new MouseEvent(target, MouseEvent.MOUSE_CLICKED, 0, 0, x, y, times, false);

		for (MouseListener listener : target.getMouseListeners())
		{
			listener.mouseClicked(click);
		}
	}

	private void paint() throws Exception
	{
		// The panel rebuilds itself on the EDT, after what is waiting there
		SwingUtilities.invokeAndWait(() -> { });
		SwingUtilities.invokeAndWait(() ->
		{
			panel.setSize(SpoonedPanel.PANEL_WIDTH, 1000);
			SpoonedPanelTest.layOut(panel);
			panel.printAll(new BufferedImage(SpoonedPanel.PANEL_WIDTH, 1000, BufferedImage.TYPE_INT_RGB).createGraphics());
		});
	}
}

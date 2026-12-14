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
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.junit.Test;

/**
 * The test client's panel of buttons and the news it makes up. The panel is
 * saved as a picture when SPOONED_PANEL_SHOTS names a folder.
 */
public class SpoonedTestPanelTest
{
	/** The website's answer to {@code GET /plugin/dev/players}, as the test panel reads it. */
	private static final String PLAYERS = "{\"events\":["
		+ "{\"id\":\"e1\",\"name\":\"Winter Bingo\",\"host\":\"Demo Host\",\"players\":["
		+ "{\"signupId\":\"s1\",\"displayName\":\"Alice\",\"rsn\":\"Iron Kestrel\",\"team\":\"Iron Wolves\"}]},"
		+ "{\"id\":\"e2\",\"name\":\"Spring Bingo\",\"host\":\"Demo Host\",\"players\":["
		+ "{\"signupId\":\"s2\",\"displayName\":\"Moss\",\"rsn\":\"Moss\",\"team\":\"Iron Wolves\"},"
		+ "{\"signupId\":\"s3\",\"displayName\":\"Rae\",\"rsn\":\"Rae\",\"team\":\"Sapphire Sharks\"}]}]}";

	/** The website's answer to {@code POST /plugin/dev/play-as}: a tile of each kind the panel fakes. */
	private static final String STAND_IN = "{\"token\":\"sp_test\",\"displayName\":\"Alice\",\"rsn\":\"Iron Kestrel\","
		+ "\"accountKey\":\"abc\",\"event\":\"Winter Bingo\",\"team\":\"Iron Wolves\",\"notFromTheGame\":2,\"tiles\":["
		+ "{\"name\":\"Zulrah uniques\",\"fake\":{\"type\":\"drop\",\"items\":[{\"item\":\"Tanzanite fang\",\"source\":null},"
		+ "{\"item\":\"Magic fang\",\"source\":null}]}},"
		+ "{\"name\":\"Visage\",\"fake\":{\"type\":\"drop\",\"items\":[{\"item\":\"Serpentine visage\",\"source\":\"Zulrah\"}]}},"
		+ "{\"name\":\"Vorkath kills\",\"fake\":{\"type\":\"kill_count\",\"boss\":\"Vorkath\"}},"
		+ "{\"name\":\"Vorkath speed\",\"fake\":{\"type\":\"kill_time\",\"boss\":\"Vorkath\"}},"
		+ "{\"name\":\"Rooftops\",\"fake\":{\"type\":\"lap\",\"course\":null}},"
		+ "{\"name\":\"Clean raid\",\"fake\":{\"type\":\"raid\",\"raid\":\"Theatre of Blood\",\"under\":150000}},"
		+ "{\"name\":\"Elite tasks\",\"fake\":{\"type\":\"combat_task\",\"tier\":\"Elite\"}},"
		+ "{\"name\":\"Varrock\",\"fake\":{\"type\":\"diary\",\"tier\":\"Hard\",\"area\":\"Varrock\"}},"
		+ "{\"name\":\"Big loot\",\"fake\":{\"type\":\"valuable_drop\",\"each\":1000000,\"source\":null}},"
		+ "{\"name\":\"Any kill\",\"fake\":{\"type\":\"player_kill\"}}]}";

	private static final Fakes.Story STORY = new Fakes.Story("Winter Bingo", Fakes.named("Iron Wolves", 2),
		Fakes.named("Sapphire Sharks", 1), "Zulrah uniques", "Tanzanite fang", "The drop is not in the screenshot.",
		"Iron Kestrel");

	@Test
	public void everyMadeUpNoticeSaysSomethingInChat()
	{
		for (News.Notice notice : everyNotice())
		{
			assertNotNull(notice.kind + " " + notice.verdict, NewsLines.line(notice));
		}
	}

	@Test
	public void spotlightsTheBigMomentsAndACompletingApproval()
	{
		List<String> spotlit = new ArrayList<>();

		for (News.Notice notice : everyNotice())
		{
			if (Spotlight.of(notice, new ArrayList<>()) != null)
			{
				spotlit.add(notice.kind + (notice.verdict == null ? "" : " " + notice.verdict));
			}
		}

		assertEquals(Arrays.asList("claim_decided approved", "team_tile", "team_line", "team_board", "lead",
			"last_hour", "ended", "random_fired"), spotlit);
	}

	@Test
	public void namesTheTilesThatOpenedAndWhyASignupWasDeclined()
	{
		assertEquals("Zulrah uniques and Barrows chest are open for Iron Wolves.",
			NewsLines.line(Fakes.tilesOpened(STORY)));
		assertEquals("Your sign-up for Winter Bingo was declined. \"The drop is not in the screenshot.\"",
			NewsLines.line(Fakes.signup(STORY, false)));
	}

	@Test
	public void hasAButtonForEveryInteraction() throws Exception
	{
		SpoonedTestPanel panel = new SpoonedTestPanel(null);
		SpoonedTestPanel.State state = new SpoonedTestPanel.State();
		state.pluginOn = true;
		state.loggedIn = true;
		SwingUtilities.invokeAndWait(() ->
		{
			panel.show(state);
			panel.showEvents(StandIns.events(new Gson(), PLAYERS));
			panel.showTiles(new Gson().fromJson(STAND_IN, StandIns.StandIn.class));
		});

		List<String> buttons = new ArrayList<>();
		collectButtons(panel, buttons);
		// The lists' arrows are buttons with no label
		buttons.removeIf(String::isEmpty);

		assertEquals(Arrays.asList("Fake it", "Approved", "Rejected", "Mod question", "Reversed", "Teammate tile",
			"Team line", "Full board", "1st place", "1 hour left", "Event ended", "GZ", "Sign-up", "Tiles opened",
			"Random event", "Event code", "Log out", "World hop", "Death", "Player kill"), buttons);
		assertTrue(hasLabel(panel, "Playing as Iron Kestrel (Iron Wolves) in Winter Bingo."));
		assertTrue(hasLabel(panel, "A drop of one of its 2 items, the next one each press."));

		render(panel);
	}

	@Test
	public void readsWhoItCanPlayAsFromTheWebsite()
	{
		List<StandIns.Event> events = StandIns.events(new Gson(), PLAYERS);

		assertEquals(2, events.size());
		assertEquals("Winter Bingo", events.get(0).toString());
		assertEquals("Iron Kestrel (Iron Wolves)", events.get(0).players().get(0).toString());
		assertEquals("Rae (Sapphire Sharks)", events.get(1).players().get(1).toString());
		assertTrue(StandIns.events(new Gson(), "{}").isEmpty());
	}

	@Test
	public void saysWhatFakeItDoesForEachTile()
	{
		List<String> said = new ArrayList<>();

		for (StandIns.Tile tile : new Gson().fromJson(STAND_IN, StandIns.StandIn.class).tiles())
		{
			said.add(SpoonedTestPanel.describe(tile.fake));
		}

		assertEquals(Arrays.asList(
			"A drop of one of its 2 items, the next one each press.",
			"A drop: Serpentine visage from Zulrah.",
			"A Vorkath kill count line, one higher each press.",
			"A Vorkath kill with a new personal best, faster each press.",
			"A lap of Ardougne Rooftop. Laps are submitted when you log out.",
			"A Theatre of Blood clear, under the tile's time.",
			"An elite combat task. Tasks are submitted when you log out.",
			"The Hard Varrock diary.",
			"A Twisted bow drop. Loot is submitted when you log out.",
			"A player kill. Kills are submitted when you log out."), said);
	}

	@Test
	public void writesTimesAsTheGameDoes()
	{
		assertEquals("2:00.00", Fakes.time(12_000));
		assertEquals("24:50.00", Fakes.time(150_000 - 1000));
		assertEquals("1:42.60", Fakes.time(10_260));
		assertEquals("Theatre of Blood", Fakes.raidOf("Theatre of Blood: Hard Mode"));
		assertEquals("Chambers of Xeric", Fakes.raidOf("Chambers of Xeric"));
	}

	@Test
	public void saysWhoThePluginPlaysAs()
	{
		SpoonedTestPanel.State state = new SpoonedTestPanel.State();
		assertEquals("The Spooned plugin is off. Turn it on in the plugin list.", SpoonedTestPanel.status(state, null));

		state.pluginOn = true;
		state.loggedIn = true;
		assertEquals("Playing as yourself, not paired. Press Pair in the Spooned panel.",
			SpoonedTestPanel.status(state, null));

		state.paired = true;
		assertEquals("Playing as yourself.", SpoonedTestPanel.status(state, null));

		state.live = true;
		assertTrue(SpoonedTestPanel.status(state, null).startsWith("Playing as yourself on the live website"));

		StandIns.StandIn standIn = new Gson().fromJson(STAND_IN, StandIns.StandIn.class);
		assertEquals("Playing as Iron Kestrel (Iron Wolves) in Winter Bingo.", SpoonedTestPanel.status(state, standIn));

		state.loggedIn = false;
		assertEquals("Playing as Iron Kestrel (Iron Wolves) in Winter Bingo. Log in to any character.",
			SpoonedTestPanel.status(state, standIn));
	}

	private static List<News.Notice> everyNotice()
	{
		return Arrays.asList(
			Fakes.decision(STORY, "approved", true),
			Fakes.decision(STORY, "approved", false),
			Fakes.decision(STORY, "rejected", false),
			Fakes.decision(STORY, "needs_more", false),
			Fakes.decision(STORY, "reversed", false),
			Fakes.teammateTile(STORY),
			Fakes.teamLine(STORY),
			Fakes.fullBoard(STORY),
			Fakes.lead(STORY),
			Fakes.lastHour(STORY),
			Fakes.ended(STORY),
			Fakes.gz(STORY),
			Fakes.signup(STORY, true),
			Fakes.signup(STORY, false),
			Fakes.placed(STORY),
			Fakes.yourPick(STORY),
			Fakes.tilesOpened(STORY),
			Fakes.randomEvent(STORY));
	}

	private static boolean hasLabel(Container container, String text)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel && child.isVisible() && ((JLabel) child).getText().contains(text))
			{
				return true;
			}

			if (child instanceof Container && hasLabel((Container) child, text))
			{
				return true;
			}
		}

		return false;
	}

	private static void collectButtons(Container container, List<String> labels)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof JButton)
			{
				labels.add(((JButton) child).getText());
			}
			else if (child instanceof Container)
			{
				collectButtons((Container) child, labels);
			}
		}
	}

	private static void render(SpoonedTestPanel panel) throws Exception
	{
		BufferedImage[] image = new BufferedImage[1];

		SwingUtilities.invokeAndWait(() ->
		{
			int width = SpoonedTestPanel.PANEL_WIDTH;
			panel.setSize(width, 6000);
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
			ImageIO.write(image[0], "png", new File(directory, "test-panel.png"));
		}
	}

	private static void layOut(Container container)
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

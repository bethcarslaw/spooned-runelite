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
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.imageio.ImageIO;
import net.runelite.client.ui.FontManager;
import org.junit.Test;

/** The box of pinned tiles on the game screen; saved as a picture when SPOONED_PANEL_SHOTS names a folder. */
public class PinnedTilesOverlayTest
{
	private static final Instant NOW = Instant.parse("2026-11-27T14:02:00Z");

	private final Gson gson = new Gson();

	private Boards.Board board()
	{
		return gson.fromJson("{\"bingo\":{\"id\":\"b1\"},\"team\":{\"name\":\"Iron Wolves\"},"
			+ "\"standing\":{\"rank\":\"1st · 90\"},\"tiles\":["
			+ "{\"id\":\"scaly\",\"name\":\"Scaly\",\"points\":\"2 pts\",\"state\":\"in_progress\",\"fraction\":0.84,"
			+ "\"progress\":\"420/500\",\"waiting\":0},"
			+ "{\"id\":\"barrows\",\"name\":\"Barrows set\",\"points\":\"3 pts\",\"state\":\"in_progress\",\"fraction\":0.75,"
			+ "\"progress\":\"3/4\",\"waiting\":0},"
			+ "{\"id\":\"head\",\"name\":\"Head hunter\",\"points\":\"2 pts\",\"state\":\"not_started\",\"fraction\":0,"
			+ "\"progress\":\"0/1\",\"waiting\":1},"
			+ "{\"id\":\"other\",\"name\":\"Not pinned\",\"points\":\"1 pt\",\"state\":\"not_started\",\"fraction\":0}]}",
			Boards.Board.class);
	}

	private static Pins pinned()
	{
		return Pins.NONE.toggle("b1", "scaly").toggle("b1", "barrows").toggle("b1", "head");
	}

	@Test
	public void showsThePinnedTilesOfEachBoardUnderItsTeam()
	{
		List<PinnedTilesOverlay.Group> groups = PinnedTilesOverlay.groupsOf(Collections.singletonList(board()), pinned());

		assertEquals(1, groups.size());
		assertEquals("Iron Wolves", groups.get(0).team);
		assertEquals("1st · 90", groups.get(0).rank);
		assertEquals(3, groups.get(0).lines.size());
		assertEquals("Head hunter", groups.get(0).lines.get(2).name);
	}

	@Test
	public void showsWhateverTheTeamIsOnForAPinThatFollowsIt()
	{
		Boards.Board trail = gson.fromJson("{\"bingo\":{\"id\":\"b1\"},\"team\":{\"name\":\"Ruby\"},\"followed\":{"
			+ "\"rank\":\"2nd · 9/17\",\"text\":\"9. CA Points\",\"progress\":\"40/69\",\"fraction\":0.58}}", Boards.Board.class);
		Boards.Board week = gson.fromJson("{\"bingo\":{\"id\":\"b2\"},\"team\":{\"name\":\"Rae\"},\"followed\":{"
			+ "\"title\":\"Vorkath\",\"rank\":\"3rd · +97\",\"text\":\"22 more kills to pass Wren\"}}", Boards.Board.class);
		List<PinnedTilesOverlay.Group> groups = PinnedTilesOverlay.groupsOf(Arrays.asList(trail, week),
			Pins.NONE.toggle("b1", Pins.FOLLOWED).toggle("b2", Pins.FOLLOWED));

		assertEquals("Ruby", groups.get(0).team);
		assertEquals("2nd · 9/17", groups.get(0).rank);
		assertEquals("9. CA Points", groups.get(0).lines.get(0).name);
		assertEquals("40/69", groups.get(0).lines.get(0).progress);
		assertEquals("Vorkath", groups.get(1).team);
	}

	@Test
	public void showsHowLongAPinnedContractHasLeft()
	{
		Boards.Board contracts = gson.fromJson("{\"bingo\":{\"id\":\"b1\"},\"team\":{\"name\":\"Nico\"},"
			+ "\"tiles\":[{\"id\":\"quartz\",\"position\":1,\"name\":\"DT2 Quartz\",\"points\":\"1 pt\",\"progress\":\"0/1\"}],"
			+ "\"contracts\":{\"open\":[{\"tile\":1,\"left\":\"9h 28m\",\"worth\":\"2 pts\"}]}}", Boards.Board.class);
		PinnedTilesOverlay.Line line = PinnedTilesOverlay.groupsOf(Collections.singletonList(contracts),
			Pins.NONE.toggle("b1", "quartz")).get(0).lines.get(0);

		assertEquals("2 pts", line.points);
		assertEquals("9h 28m left", line.progress);
	}

	@Test
	public void showsNothingWithNothingPinned()
	{
		assertTrue(PinnedTilesOverlay.groupsOf(Collections.singletonList(board()), Pins.NONE).isEmpty());
	}

	@Test
	public void drawsTheBoxOnlyWhileTheSettingIsOn() throws Exception
	{
		PinnedTilesOverlay overlay = new PinnedTilesOverlay(null, new SpoonedConfig()
		{
		});
		overlay.update(Collections.singletonList(board()), pinned());

		BufferedImage image = new BufferedImage(200, 120, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(new Color(0x26, 0x30, 0x1c));
		graphics.fillRect(0, 0, 200, 120);
		graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		// RuneLite sets the overlay font before drawing; here it is set by hand.
		graphics.setFont(FontManager.getRunescapeSmallFont());
		Dimension drawn = overlay.render(graphics);
		graphics.dispose();

		assertTrue(drawn != null && drawn.height > 0);

		String folder = System.getenv("SPOONED_PANEL_SHOTS");

		if (folder != null && !folder.isEmpty())
		{
			ImageIO.write(image, "png", new File(folder, "overlay-pinned.png"));
		}

		PinnedTilesOverlay off = new PinnedTilesOverlay(null, new SpoonedConfig()
		{
			@Override
			public boolean showPinnedTiles()
			{
				return false;
			}
		});
		off.update(Collections.singletonList(board()), pinned());
		assertNull(off.render(image.createGraphics()));
	}

	@Test
	public void drawsNoBackgroundUnlessThePlayerChoosesGlass()
	{
		List<PinnedTilesOverlay.Group> groups = PinnedTilesOverlay.groupsOf(Collections.singletonList(board()), pinned());

		assertEquals(0, cornerAlpha(groups, SpoonedConfig.Background.NONE, 100));
		assertEquals(0, cornerAlpha(groups, SpoonedConfig.Background.GLASS, 0));
		assertEquals(128, cornerAlpha(groups, SpoonedConfig.Background.GLASS, 50), 2);
		assertEquals(255, cornerAlpha(groups, SpoonedConfig.Background.GLASS, 100));
	}

	@Test
	public void drawsACompactBoxShorterThanTheStandardOne()
	{
		List<PinnedTilesOverlay.Group> groups = PinnedTilesOverlay.groupsOf(Collections.singletonList(board()), pinned());
		Graphics2D graphics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();

		Dimension standard = PinnedTilesOverlay.paint(graphics, groups, NOW, PinnedTilesOverlay.Look.DEFAULT);
		Dimension compact = PinnedTilesOverlay.paint(graphics, groups, NOW, new PinnedTilesOverlay.Look(SpoonedConfig.Style.COMPACT,
			SpoonedConfig.Background.NONE, 0, true, Brand.SUCCESS));
		graphics.dispose();

		assertTrue(compact.height < standard.height);
	}

	@Test
	public void showsTheRandomEventOverThePinnedTiles() throws Exception
	{
		Boards.Board board = board();
		board.team.name = "Ruby";
		board.team.color = "#4898ee";
		board.standing.rank = "1st · 42";
		board.random = EventTabsTest.randomEvent("");
		Pins random = Pins.NONE.toggle("b1", Pins.RANDOM);

		List<PinnedTilesOverlay.Group> alone = PinnedTilesOverlay.groupsOf(Collections.singletonList(board), random);
		List<PinnedTilesOverlay.Group> withTiles = PinnedTilesOverlay.groupsOf(Collections.singletonList(board),
			random.toggle("b1", "scaly"));
		assertEquals("Drill Demon", alone.get(0).random.name);
		assertTrue(alone.get(0).lines.isEmpty());
		assertEquals(1, withTiles.get(0).lines.size());
		assertNull("not pinned", PinnedTilesOverlay.groupsOf(Collections.singletonList(board), pinned()).get(0).random);

		save("overlay-random", alone, SpoonedConfig.Style.STANDARD);
		save("overlay-random-tiles", withTiles, SpoonedConfig.Style.STANDARD);
		save("overlay-random-compact", withTiles, SpoonedConfig.Style.COMPACT);

		// Nothing running: the pin waits for the next one
		board.random = null;
		assertTrue(PinnedTilesOverlay.groupsOf(Collections.singletonList(board), random).isEmpty());
	}

	// Drawn on black, at the size it has in the game
	private static void save(String name, List<PinnedTilesOverlay.Group> groups, SpoonedConfig.Style style) throws IOException
	{
		BufferedImage image = new BufferedImage(204, 110, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.translate(2, 2);
		Dimension size = PinnedTilesOverlay.paint(graphics, groups, NOW, new PinnedTilesOverlay.Look(style,
			SpoonedConfig.Background.NONE, 0, true, Brand.SUCCESS));
		graphics.dispose();
		assertTrue(size.height > 30);
		String folder = System.getenv("SPOONED_PANEL_SHOTS");

		if (folder != null && !folder.isEmpty())
		{
			ImageIO.write(image, "png", new File(folder, name + ".png"));
		}
	}

	// How solid the box is just inside its rounded corner, where no words or bars are drawn
	private static int cornerAlpha(List<PinnedTilesOverlay.Group> groups, SpoonedConfig.Background background, int opacity)
	{
		BufferedImage image = new BufferedImage(240, 160, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		PinnedTilesOverlay.paint(graphics, groups, NOW, new PinnedTilesOverlay.Look(SpoonedConfig.Style.STANDARD, background, opacity,
			true, Brand.SUCCESS));
		graphics.dispose();
		return image.getRGB(6, 30) >>> 24;
	}
}

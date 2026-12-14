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
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Collections;
import java.util.List;
import javax.imageio.ImageIO;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import org.junit.Test;

/** The cards the plugin shows at the top of the game screen, read as the website sends the news. */
public class SpotlightTest
{
	private final Gson gson = new Gson();

	private News.Notice notice(String json)
	{
		return gson.fromJson(json, News.Notice.class);
	}

	private List<Boards.Board> boards()
	{
		return Collections.singletonList(gson.fromJson("{\"bingo\":{\"id\":\"b1\",\"name\":\"Winter Bingo\"},"
			+ "\"team\":{\"name\":\"Ruby\",\"number\":1,\"color\":\"#4898ee\"},"
			+ "\"standings\":[{\"team\":{\"name\":\"Ruby\",\"number\":1,\"color\":\"#4898ee\"},\"points\":42,\"place\":1},"
			+ "{\"team\":{\"name\":\"Sapphire\",\"number\":2,\"color\":\"#b84f88\"},\"points\":38,\"place\":2}]}",
			Boards.Board.class));
	}

	@Test
	public void shows1stPlaceChangingHandsInTheLeadersColour()
	{
		Spotlight spotlight = Spotlight.of(notice("{\"kind\":\"lead\",\"bingo\":{\"name\":\"Winter Bingo\"},"
			+ "\"team\":{\"name\":\"Ruby\",\"number\":1},\"from\":{\"name\":\"Sapphire\",\"number\":2},"
			+ "\"second\":{\"name\":\"Sapphire\",\"number\":2},\"points\":42,\"ahead\":4}"), boards());

		assertEquals("Winter Bingo", spotlight.getEvent());
		assertEquals("Ruby took 1st place", spotlight.getTitle());
		assertEquals("42 points, 4 ahead of Sapphire", spotlight.getDetail());
		assertEquals("1st", spotlight.getCorner());
		assertEquals(Spotlight.Mark.LEAD, spotlight.getMark());
		assertEquals(new Color(0x48, 0x98, 0xee), spotlight.getEdge());
	}

	@Test
	public void showsATeammatesTileWithTheDropThatDidIt()
	{
		Spotlight spotlight = Spotlight.of(notice("{\"kind\":\"team_tile\",\"bingo\":{\"name\":\"Winter Bingo\"},"
			+ "\"player\":\"Milo\",\"claim\":\"Tanzanite fang\",\"tile\":{\"name\":\"Zulrah uniques\"},\"points\":3}"), boards());

		assertEquals("Ruby completed Zulrah uniques", spotlight.getTitle());
		assertEquals("+3 points, with Milo's Tanzanite fang", spotlight.getDetail());
		assertEquals(Spotlight.Mark.TILE, spotlight.getMark());
	}

	@Test
	public void showsALineAndTheEventsOwnMomentsInRuneLiteOrange()
	{
		Spotlight line = Spotlight.of(notice("{\"kind\":\"team_line\",\"bingo\":{\"name\":\"Winter Bingo\"},"
			+ "\"team\":{\"name\":\"Ruby\",\"number\":1},\"line\":\"row 1\",\"points\":2}"), boards());
		Spotlight hour = Spotlight.of(notice("{\"kind\":\"last_hour\",\"bingo\":{\"name\":\"Winter Bingo\"},"
			+ "\"leader\":{\"team\":{\"name\":\"Ruby\",\"number\":1},\"by\":4}}"), boards());
		Spotlight end = Spotlight.of(notice("{\"kind\":\"ended\",\"bingo\":{\"name\":\"Winter Bingo\"},"
			+ "\"first\":{\"name\":\"Ruby\",\"number\":1},\"reviewHours\":24}"), boards());

		assertEquals("Ruby completed a line", line.getTitle());
		assertEquals("Row 1: +2 points", line.getDetail());
		assertEquals("One hour left in Winter Bingo", hour.getTitle());
		assertEquals("Ruby leads by 4 points", hour.getDetail());
		assertEquals(ColorScheme.BRAND_ORANGE, hour.getEdge());
		assertEquals("Winter Bingo has ended", end.getTitle());
		assertEquals("Ruby finished first. Claims close in 24 hours.", end.getDetail());
	}

	@Test
	public void showsNothingForAnApprovalThatCompletesNothing()
	{
		assertNull(Spotlight.of(notice("{\"kind\":\"claim_decided\",\"verdict\":\"approved\",\"completes\":false}"), boards()));
		assertNull(Spotlight.of(notice("{\"kind\":\"gz\",\"count\":4,\"claim\":\"Abyssal whip\"}"), boards()));
	}

	@Test
	public void cutsALongLineShortToFitTheCard()
	{
		Graphics2D graphics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		Font font = FontManager.getRunescapeFont().deriveFont(20f);
		String text = "One hour left in The Very Long Winter Spooned Bingo of 2026";

		String fitted = PanelPaint.fit(graphics, font, text, 300);

		assertEquals("Ruby took 1st place", PanelPaint.fit(graphics, font, "Ruby took 1st place", 300));
		assertTrue(fitted.endsWith("..."));
		assertTrue(graphics.getFontMetrics(font).stringWidth(fitted) <= 300);
		graphics.dispose();
	}

	@Test
	public void showsARandomEventWithItsOwnPicture() throws Exception
	{
		Spotlight spotlight = Spotlight.of(notice("{\"kind\":\"random_fired\",\"bingo\":{\"name\":\"Winter Bingo\"},"
			+ "\"random\":{\"name\":\"Drill Demon\",\"task\":\"25 Zulrah kills\",\"picture\":{\"item\":20026,\"quantity\":1}},"
			+ "\"pays\":\"First three teams score +5, +3 and +1. 1 hour.\"}"), boards());

		assertEquals("Drill Demon: 25 Zulrah kills", spotlight.getTitle());
		assertEquals("First three teams score +5, +3 and +1. 1 hour.", spotlight.getDetail());
		assertEquals(Spotlight.Mark.PICTURE, spotlight.getMark());
		assertEquals(Integer.valueOf(20026), spotlight.getPicture().item);

		BufferedImage image = new BufferedImage((SpotlightOverlay.WIDTH + 20) * 2, (SpotlightOverlay.HEIGHT + 30) * 2,
			BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.scale(2, 2);
		graphics.translate(10, 14);
		SpotlightOverlay.paint(graphics, spotlight, new TestPictures().get(spotlight.getPicture(), Brand.GOLD), 1_500,
			SpotlightOverlay.Look.DEFAULT);
		graphics.dispose();
		String folder = System.getenv("SPOONED_PANEL_SHOTS");

		if (folder != null && !folder.isEmpty())
		{
			ImageIO.write(image, "png", new File(folder, "spotlight-random.png"));
		}
	}

	@Test
	public void showsOnlyTheMomentsThePlayerWants()
	{
		SpoonedConfig quiet = new SpoonedConfig()
		{
			@Override
			public boolean spotlightTeammates()
			{
				return false;
			}

			@Override
			public boolean spotlightReminders()
			{
				return false;
			}

			@Override
			public boolean spotlightRandomEvents()
			{
				return false;
			}
		};

		assertTrue(Spotlight.wanted("claim_decided", quiet));
		assertFalse(Spotlight.wanted("team_tile", quiet));
		assertTrue(Spotlight.wanted("team_line", quiet));
		assertTrue(Spotlight.wanted("team_board", quiet));
		assertTrue(Spotlight.wanted("lead", quiet));
		assertFalse(Spotlight.wanted("last_hour", quiet));
		assertFalse(Spotlight.wanted("ended", quiet));
		assertFalse(Spotlight.wanted("random_fired", quiet));
		assertFalse(Spotlight.wanted(null, quiet));
	}

	@Test
	public void showsNoMomentWithSpotlightsOff()
	{
		SpoonedConfig off = new SpoonedConfig()
		{
			@Override
			public boolean spotlight()
			{
				return false;
			}
		};

		assertFalse(Spotlight.wanted("claim_decided", off));
		assertFalse(Spotlight.wanted("lead", off));
	}

	@Test
	public void staysForTheChosenTimeAndSkipsTheMotionWithNoAnimation()
	{
		SpotlightOverlay.Look full = new SpotlightOverlay.Look(SpoonedConfig.Style.STANDARD, SpoonedConfig.Animation.FULL, 10_000);
		SpotlightOverlay.Look none = new SpotlightOverlay.Look(SpoonedConfig.Style.STANDARD, SpoonedConfig.Animation.NONE, 10_000);

		assertEquals(SpotlightOverlay.ENTER_MS + 10_000 + SpotlightOverlay.LEAVE_MS, full.totalMs());
		assertEquals(10_000, none.totalMs());

		// With no animation the card is whole from its first frame
		BufferedImage image = new BufferedImage(SpotlightOverlay.WIDTH, SpotlightOverlay.HEIGHT, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		SpotlightOverlay.paint(graphics, lead(), null, 0, none);
		graphics.dispose();
		// The glass is a little see-through by design, so whole means as solid as its glass, not fading in
		assertTrue((image.getRGB(SpotlightOverlay.WIDTH / 2, 8) >>> 24) >= Brand.GLASS.getAlpha());
	}

	@Test
	public void drawsACompactCardOnOneLineNoWiderThanTheStandardOne()
	{
		SpotlightOverlay.Look compact = new SpotlightOverlay.Look(SpoonedConfig.Style.COMPACT, SpoonedConfig.Animation.FULL,
			SpotlightOverlay.SHOW_MS);
		Graphics2D graphics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();

		Dimension size = SpotlightOverlay.paint(graphics, lead(), null, SpotlightOverlay.ENTER_MS, compact);
		graphics.dispose();

		assertEquals(SpotlightOverlay.COMPACT_HEIGHT, size.height);
		assertTrue(size.width <= SpotlightOverlay.WIDTH);
	}

	private Spotlight lead()
	{
		return Spotlight.of(notice("{\"kind\":\"lead\",\"bingo\":{\"name\":\"Winter Bingo\"},"
			+ "\"team\":{\"name\":\"Ruby\",\"number\":1},\"points\":42}"), boards());
	}
}

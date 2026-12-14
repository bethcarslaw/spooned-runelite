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
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import net.runelite.client.ui.ColorScheme;
import org.junit.Test;

/**
 * Draws the plugin's pieces for the site's tour page (spooned.rs/tour) with
 * the plugin's own painting code, so the page always shows the plugin as it
 * is. Set the SPOONED_TOUR_PICTURES environment variable to a directory to
 * save them there, transparent and at twice the game's size;
 * scripts/build-tour-shots.mjs does, and copies them into the site. Without
 * it the tests only check the drawings the page relies on.
 *
 * The story they tell is the tour's: Rae's Tanzanite fang completes Ruby's
 * Zulrah tile in Winter Bingo, event code FROST. The side panel's three
 * tabs are drawn too when SPOONED_TOUR_BOARD names the board the script
 * works out from that story (scripts/tour-shots/panel-board.mjs).
 *
 * The site's pairing pages show the same panel before, during and after
 * pairing, so it is drawn for them here too.
 */
public class TourPicturesTest
{
	private static final Color RUBY = new Color(0x48, 0x98, 0xee);
	private static final String CODE = "FROST";
	private static final String TIME = "28 Nov 2026 19:11 UTC";

	/** The announcer's card, with room around it for its shadow and the way it drops in. */
	private static final int CARD_LEFT = 10;
	private static final int CARD_TOP = 14;
	private static final int CARD_CANVAS_WIDTH = SpotlightOverlay.WIDTH + 20;
	private static final int CARD_CANVAS_HEIGHT = SpotlightOverlay.HEIGHT + 29;


	/**
	 * The approved card's animation is drawn 30 times a second from start to
	 * end. The bar along its foot runs down the whole time it is shown, so a
	 * slower rate makes it visibly step.
	 */
	static final long FRAME_MS = 1000 / 30;

	/** Where the card's rounded corner starts to hide the bar, in the picture's pixels. */
	private static final int BAR_CORNER = (CARD_LEFT + 20) * 2;

	static Map<String, Spotlight> spotlights()
	{
		Map<String, Spotlight> all = new LinkedHashMap<>();
		all.put("approved", new Spotlight("Winter Bingo", "Ruby completed Zulrah",
			"+3 points, with your Tanzanite fang", null, Spotlight.Mark.TILE, RUBY));
		all.put("line", new Spotlight("Winter Bingo", "Ruby completed a line",
			"Row 2: +2 points", null, Spotlight.Mark.LINE, RUBY));
		all.put("lead", new Spotlight("Winter Bingo", "Ruby took 1st place",
			"42 points, 2 ahead of Sapphire", "1st", Spotlight.Mark.LEAD, RUBY));
		all.put("hour", new Spotlight("Winter Bingo", "One hour left in Winter Bingo",
			"Ruby leads by 2 points", null, Spotlight.Mark.HOUR, ColorScheme.BRAND_ORANGE));
		all.put("ended", new Spotlight("Winter Bingo", "Winter Bingo has ended",
			"Ruby finished first. Claims close in 24 hours.", null, Spotlight.Mark.END, ColorScheme.BRAND_ORANGE));
		return all;
	}

	/** Ruby's three pinned tiles, before and after the fang is approved. */
	static Boards.Board board(boolean approved)
	{
		String zulrah = approved
			? "{\"id\":\"zulrah\",\"name\":\"Zulrah\",\"points\":\"3 pts\",\"state\":\"complete\",\"fraction\":1,\"progress\":\"2/2\",\"waiting\":0}"
			: "{\"id\":\"zulrah\",\"name\":\"Zulrah\",\"points\":\"3 pts\",\"state\":\"in_progress\",\"fraction\":0.5,\"progress\":\"1/2\",\"waiting\":1}";
		String standing = approved ? "{\"rank\":\"1st · 42\"}" : "{\"rank\":\"2nd · 39\"}";
		return new Gson().fromJson("{\"bingo\":{\"id\":\"b1\"},\"team\":{\"name\":\"Ruby\",\"color\":\"#4898ee\"},"
			+ "\"standing\":" + standing + ",\"tiles\":[" + zulrah + ","
			+ "{\"id\":\"barrows\",\"name\":\"Barrows\",\"points\":\"3 pts\",\"state\":\"in_progress\",\"fraction\":0.75,"
			+ "\"progress\":\"3/4\",\"waiting\":0},"
			+ "{\"id\":\"vorkath\",\"name\":\"Vorkath's head\",\"points\":\"4 pts\",\"state\":\"not_started\",\"fraction\":0,"
			+ "\"progress\":\"0/1\",\"waiting\":0}]}",
			Boards.Board.class);
	}

	/** One frame of the announcer's card, {@code at} milliseconds into its life. */
	static BufferedImage card(Spotlight spotlight, long at)
	{
		BufferedImage image = new BufferedImage(CARD_CANVAS_WIDTH * 2, CARD_CANVAS_HEIGHT * 2, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.scale(2, 2);
		g.translate(CARD_LEFT, CARD_TOP);
		SpotlightOverlay.paint(g, spotlight, null, at, SpotlightOverlay.Look.DEFAULT);
		g.dispose();
		return image;
	}

	/** Every frame of the approved card's life, at {@link #FRAME_MS} apart. */
	static List<BufferedImage> cardLife()
	{
		List<BufferedImage> frames = new ArrayList<>();
		Spotlight approved = spotlights().get("approved");
		for (long at = 0; at < SpotlightOverlay.Look.DEFAULT.totalMs(); at += FRAME_MS)
		{
			frames.add(card(approved, at));
		}
		return frames;
	}

	@Test
	public void theAnnouncersBarRunsDownSmoothly()
	{
		List<BufferedImage> frames = cardLife();
		// The bar is the gold along the card's foot: its right end, frame by frame while the card is shown
		int foot = (CARD_TOP + SpotlightOverlay.HEIGHT - 2) * 2;
		int first = (int) (SpotlightOverlay.ENTER_MS / FRAME_MS) + 1;
		int last = (int) ((SpotlightOverlay.ENTER_MS + SpotlightOverlay.SHOW_MS) / FRAME_MS) - 1;
		int previous = Integer.MAX_VALUE;
		for (int index = first; index <= last; index++)
		{
			int end = barEnd(frames.get(index), foot);
			if (end < BAR_CORNER)
			{
				// The card's rounded corner hides the bar's last few pixels
				break;
			}
			assertTrue("the bar never grows, frame " + index, end <= previous);
			// It moves a little in every frame, never in jumps
			assertTrue("the bar moves less than 6 pixels a frame, frame " + index, previous == Integer.MAX_VALUE || previous - end < 6);
			previous = end;
		}
		assertTrue("the bar has nearly run out by the end", previous < BAR_CORNER + 20);
	}

	@Test
	public void theCardIsGoneAtTheEndOfItsLife()
	{
		BufferedImage after = card(spotlights().get("approved"), SpotlightOverlay.Look.DEFAULT.totalMs());
		for (int y = 0; y < after.getHeight(); y++)
		{
			for (int x = 0; x < after.getWidth(); x++)
			{
				assertEquals(0, after.getRGB(x, y) >>> 24);
			}
		}
	}

	// The rightmost pixel on a row that is mostly the bar's gold
	private static int barEnd(BufferedImage image, int y)
	{
		for (int x = image.getWidth() - 1; x >= 0; x--)
		{
			int rgb = image.getRGB(x, y);
			int red = (rgb >> 16) & 0xff;
			int green = (rgb >> 8) & 0xff;
			int blue = rgb & 0xff;
			if ((rgb >>> 24) > 200 && red > 150 && green > 110 && blue < 90)
			{
				return x;
			}
		}
		return 0;
	}

	@Test
	public void savesThePictures() throws IOException
	{
		String folder = System.getenv("SPOONED_TOUR_PICTURES");
		if (folder == null || folder.isEmpty())
		{
			return;
		}
		File out = new File(folder);
		out.mkdirs();

		// Each announcement the page shows, as it looks once it has settled
		for (Map.Entry<String, Spotlight> entry : spotlights().entrySet())
		{
			ImageIO.write(card(entry.getValue(), SpotlightOverlay.ENTER_MS + 2100), "png", new File(out, "spot-" + entry.getKey() + ".png"));
		}
		// The approved card's whole life, one picture a frame; the site's script packs them into one animation
		File frames = new File(out, "announce-approved");
		frames.mkdirs();
		List<BufferedImage> life = cardLife();
		for (int index = 0; index < life.size(); index++)
		{
			ImageIO.write(life.get(index), "png", new File(frames, String.format("%04d.png", index)));
		}

		// The pinned tiles in each look, and the event code
		Pins pins = Pins.NONE.toggle("b1", "zulrah").toggle("b1", "barrows").toggle("b1", "vorkath");
		for (boolean approved : new boolean[]{false, true})
		{
			for (String look : new String[]{"standard", "compact", "glass"})
			{
				SpoonedConfig.Style style = look.equals("compact") ? SpoonedConfig.Style.COMPACT : SpoonedConfig.Style.STANDARD;
				SpoonedConfig.Background background = look.equals("glass") ? SpoonedConfig.Background.GLASS : SpoonedConfig.Background.NONE;
				BufferedImage pinned = new BufferedImage(480, 260, BufferedImage.TYPE_INT_ARGB);
				Graphics2D g = pinned.createGraphics();
				g.scale(2, 2);
				g.translate(8, 8);
				PinnedTilesOverlay.paint(g, PinnedTilesOverlay.groupsOf(Collections.singletonList(board(approved)), pins),
					Instant.now(), new PinnedTilesOverlay.Look(style, background, Brand.GLASS_OPACITY, true, Brand.SUCCESS));
				g.dispose();
				ImageIO.write(trim(pinned), "png", new File(out, "pinned-" + look + (approved ? "-after" : "-before") + ".png"));
			}
		}
		BufferedImage code = new BufferedImage(520, 70, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = code.createGraphics();
		g.scale(2, 2);
		g.translate(4, 4);
		EventCodeOverlay.paint(g, CODE, TIME, Brand.GOLD, Brand.INK, SpoonedConfig.Background.NONE, Brand.GLASS_OPACITY);
		g.dispose();
		ImageIO.write(trim(code), "png", new File(out, "code-standard.png"));

		String board = System.getenv("SPOONED_TOUR_BOARD");
		if (board != null && !board.isEmpty())
		{
			savePanel(new String(Files.readAllBytes(new File(board).toPath()), StandardCharsets.UTF_8), out);
		}
		savePairing(out);
	}

	/**
	 * The side panel as the site's pairing pages show it: not paired, waiting
	 * for the browser, and paired. The code is left blank in the second,
	 * because the page asks the player to compare the code in their own
	 * RuneLite, and nobody should be able to compare the page with itself.
	 * The third names nobody, as the page is shown to everyone.
	 */
	private static void savePairing(File out) throws IOException
	{
		Map<String, SpoonedPanel.View> views = new LinkedHashMap<>();
		views.put("off", pairing().build());
		views.put("code", pairing().pairingCode(" ").build());
		views.put("paired", pairing().paired(true).build());
		for (Map.Entry<String, SpoonedPanel.View> entry : views.entrySet())
		{
			SpoonedPanel panel = new SpoonedPanel(new SpoonedPanelTest.QuietActions(), new TestPictures());
			panel.refresh(entry.getValue());
			// A first pass lets the wrapped lines find their height, so the second has no room to spare
			paintPanel(panel, 1);
			ImageIO.write(paintPanel(panel, 1), "png", new File(out, "pair-" + entry.getKey() + ".png"));
		}
	}

	private static SpoonedPanel.View.ViewBuilder pairing()
	{
		return SpoonedPanel.View.builder()
			.codeColor(Brand.GOLD)
			.now(Instant.parse("2026-12-13T14:02:00Z"))
			.approvalAddress("spooned.rs/pair")
			.warnings(Collections.emptyList())
			.sent(Collections.emptyList())
			.sessions(Collections.emptyMap())
			.boards(Collections.emptyList())
			.pins(Pins.NONE);
	}

	/**
	 * The side panel as Rae sees it once the fang is approved: Ruby's Zulrah
	 * tile open on the Board tab, then the Standings and Claims tabs. The
	 * story comes from the script, as {@code {session, board, open, now}}.
	 */
	private static void savePanel(String story, File out) throws IOException
	{
		Gson gson = new Gson();
		JsonObject parts = gson.fromJson(story, JsonObject.class);
		Boards.Board board = gson.fromJson(parts.get("board"), Boards.Board.class);
		SpoonedPanel panel = new SpoonedPanel(new SpoonedPanelTest.QuietActions(), new TestPictures());
		panel.refresh(SpoonedPanel.View.builder()
			.paired(true)
			.pairedTo("Rae")
			.rsn("RaeOfLight")
			.session(gson.fromJson(parts.get("session"), Session.class))
			.codeColor(Brand.GOLD)
			.now(Instant.parse(parts.get("now").getAsString()))
			.warnings(Collections.emptyList())
			.sent(Collections.emptyList())
			.boards(Collections.singletonList(board))
			.pins(Pins.NONE)
			.build());

		try
		{
			SwingUtilities.invokeAndWait(() -> { });
			// Laid out first, so the press lands on the tile
			paintPanel(panel);
			int open = parts.get("open").getAsInt();
			onSwing(() -> clickTile(panel, board.columns, open));
			ImageIO.write(fromTabs(panel), "png", new File(out, "panel-board-tile.png"));
			onSwing(() -> clickLabel(panel, "Standings"));
			ImageIO.write(fromTabs(panel), "png", new File(out, "panel-standings.png"));
			onSwing(() -> clickLabel(panel, "Claims"));
			ImageIO.write(fromTabs(panel), "png", new File(out, "panel-claims.png"));
		}
		catch (Exception e)
		{
			throw new IOException("could not draw the side panel", e);
		}
	}

	/**
	 * The panel from just above its tabs down. The pairing line, the event and
	 * the team's place above them are the same on every tab, and the tour's
	 * card has room for one picture's top only, so it starts where the tabs
	 * make a difference.
	 */
	private static BufferedImage fromTabs(SpoonedPanel panel) throws Exception
	{
		BufferedImage whole = paintPanel(panel);
		int[] top = new int[1];
		SwingUtilities.invokeAndWait(() ->
		{
			JLabel tab = SpoonedPanelTest.findLabel(panel, "Standings");
			assertTrue("no tabs to start from", tab != null);
			top[0] = SwingUtilities.convertPoint(tab.getParent(), tab.getLocation(), panel).y - 8;
		});
		int from = Math.max(0, top[0] * 2);
		return whole.getSubimage(0, from, whole.getWidth(), whole.getHeight() - from);
	}

	private static void onSwing(Runnable work) throws Exception
	{
		SwingUtilities.invokeAndWait(work);
		// Whatever the press queued runs before the next picture
		SwingUtilities.invokeAndWait(() -> { });
	}

	/** Lays the panel out at the sidebar's width and paints it at twice its size, sharp on a high-density screen. */
	private static BufferedImage paintPanel(SpoonedPanel panel) throws IOException
	{
		return paintPanel(panel, 2);
	}

	private static BufferedImage paintPanel(SpoonedPanel panel, int scale) throws IOException
	{
		BufferedImage[] image = new BufferedImage[1];
		try
		{
			SwingUtilities.invokeAndWait(() ->
			{
				int width = SpoonedPanel.PANEL_WIDTH;
				panel.setSize(width, 2000);
				SpoonedPanelTest.layOut(panel);
				int height = panel.getPreferredSize().height;
				panel.setSize(width, height);
				SpoonedPanelTest.layOut(panel);
				image[0] = new BufferedImage(width * scale, height * scale, BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image[0].createGraphics();
				g.scale(scale, scale);
				panel.printAll(g);
				g.dispose();
			});
		}
		catch (Exception e)
		{
			throw new IOException("could not paint the side panel", e);
		}
		return image[0];
	}

	private static void clickLabel(SpoonedPanel panel, String text)
	{
		JLabel label = SpoonedPanelTest.findLabel(panel, text);
		assertTrue("nothing to click for " + text, label != null);
		press(label, 1, 1);
	}

	/** Presses a tile on the grid, which has 3px gaps between its cells. */
	private static void clickTile(SpoonedPanel panel, int columns, int position)
	{
		BoardGrid grid = SpoonedPanelTest.find(panel, BoardGrid.class);
		assertTrue("no grid to click", grid != null);
		int cell = (grid.getWidth() - (columns - 1) * 3) / columns;
		press(grid, ((position - 1) % columns) * (cell + 3) + cell / 2, ((position - 1) / columns) * (cell + 3) + cell / 2);
	}

	private static void press(JComponent target, int x, int y)
	{
		MouseEvent click = new MouseEvent(target, MouseEvent.MOUSE_CLICKED, 0, 0, x, y, 1, false);
		for (MouseListener listener : target.getMouseListeners())
		{
			listener.mouseClicked(click);
		}
	}

	// The picture cut to what was drawn, with two pixels around it for the text's shadow
	private static BufferedImage trim(BufferedImage image)
	{
		int left = image.getWidth();
		int top = image.getHeight();
		int right = 0;
		int bottom = 0;
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				if ((image.getRGB(x, y) >>> 24) != 0)
				{
					left = Math.min(left, x);
					top = Math.min(top, y);
					right = Math.max(right, x);
					bottom = Math.max(bottom, y);
				}
			}
		}
		int x = Math.max(0, left - 2);
		int y = Math.max(0, top - 2);
		return image.getSubimage(x, y, Math.min(image.getWidth(), right + 3) - x, Math.min(image.getHeight(), bottom + 3) - y);
	}
}

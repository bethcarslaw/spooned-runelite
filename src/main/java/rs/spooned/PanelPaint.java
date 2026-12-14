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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import javax.swing.JComponent;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import static rs.spooned.PanelComponents.MUTED;

/**
 * The colours, strokes and small drawings shared by the parts of the panel
 * that are painted rather than built from labels: boards, lists, paths, bars
 * and the boxes inside cards.
 */
final class PanelPaint
{
	/** The width inside the panel's border. */
	static final int WIDTH = PluginPanel.PANEL_WIDTH - 2 * PluginPanel.BORDER_OFFSET;
	/** The width inside a card's border. */
	static final int CARD_WIDTH = WIDTH - 16;
	/** A team's marker, with its black edge. */
	static final int MARKER_SIZE = 15;
	/** Between two squares of a board or a list. */
	static final int GAP = 3;

	static final Color CARD = ColorScheme.DARKER_GRAY_COLOR;
	static final Color TILE = new Color(0x34, 0x34, 0x34);
	static final Color TILE_DIM = new Color(0x22, 0x22, 0x22);
	/** Darker than a card, for a box set into one. */
	static final Color SUNK = new Color(0x17, 0x17, 0x17);
	static final Color EDGE = new Color(0x3f, 0x3f, 0x3f);
	/** Behind a bar. */
	static final Color TRACK = new Color(0x3c, 0x3c, 0x3c);
	static final Color GREEN = new Color(0x1d, 0x44, 0x2b);
	static final Color GREEN_EDGE = new Color(0x34, 0xa8, 0x5d);
	static final Color GREEN_DARK = new Color(0x10, 0x2c, 0x1a);
	static final Color GOLD_FILL = new Color(0x3a, 0x34, 0x1a);
	/** For what sets a team back, such as a trapdoor. */
	static final Color TAN = new Color(0xd2, 0xb0, 0x8a);

	static final Font SMALL = FontManager.getRunescapeSmallFont();
	static final Font NORMAL = FontManager.getRunescapeFont();
	static final Font BOLD = FontManager.getRunescapeBoldFont();

	static final BasicStroke THIN = new BasicStroke(1f);
	static final BasicStroke THICK = new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER);
	static final BasicStroke DASHED = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
		new float[]{3f, 2f}, 0f);

	private static final Color SPLASH = new Color(0x9a, 0xae, 0xb8);

	private PanelPaint()
	{
	}

	/** A component of a fixed size that the painter draws. */
	static JComponent canvas(int width, int height, Consumer<Graphics2D> painter)
	{
		return new JComponent()
		{
			@Override
			public Dimension getPreferredSize()
			{
				return new Dimension(width, height);
			}

			@Override
			protected void paintComponent(Graphics graphics)
			{
				Graphics2D g = crisp(graphics);
				painter.accept(g);
				g.dispose();
			}
		};
	}

	/** A copy of the graphics that draws the game's fonts without smoothing, as they are made to be drawn. */
	static Graphics2D crisp(Graphics graphics)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
		return g;
	}

	/** How far along something is, across a card. Full and green once it is complete. */
	static JComponent progressBar(double fraction, boolean complete)
	{
		return bar(CARD_WIDTH, 6, complete ? 1 : fraction, complete ? Brand.SUCCESS : Brand.GOLD);
	}

	static JComponent bar(int width, int height, double share, Color color)
	{
		return bar(width, height, share, color, TRACK);
	}

	static JComponent bar(int width, int height, double share, Color color, Color track)
	{
		return canvas(width, height, g ->
		{
			g.setColor(track);
			g.fillRect(0, 0, width, height);
			g.setColor(color);
			g.fillRect(0, 0, shareOf(width, share), height);
		});
	}

	static int shareOf(int width, double share)
	{
		return (int) Math.round(width * Math.max(0, Math.min(1, share)));
	}

	/** A thin line across a card, between two parts of it. */
	static JComponent divider()
	{
		return canvas(CARD_WIDTH, 5, g ->
		{
			g.setColor(TRACK);
			g.fillRect(0, 2, CARD_WIDTH, 1);
		});
	}

	/** A team's colour, as the server writes it: {@code #4898ee}. Grey for one that cannot be read. */
	static Color teamColor(String hex)
	{
		return teamColor(hex, ColorScheme.MEDIUM_GRAY_COLOR);
	}

	static Color teamColor(String hex, Color otherwise)
	{
		try
		{
			return hex == null ? otherwise : Color.decode(hex);
		}
		catch (NumberFormatException e)
		{
			return otherwise;
		}
	}

	static void box(Graphics2D g, int x, int y, int width, int height, Color fill, Color edge)
	{
		g.setColor(fill);
		g.fillRect(x, y, width, height);
		g.setColor(edge);
		g.drawRect(x, y, width - 1, height - 1);
	}

	/**
	 * Draws a picture in the middle of a box, at its own size or as small as
	 * the box needs. A picture that has not arrived yet, which is null, leaves
	 * the box empty.
	 */
	static void picture(Graphics2D g, BufferedImage image, int x, int y, int width, int height)
	{
		if (image == null)
		{
			return;
		}

		double scale = Math.min(1, Math.min((width - 2.0) / image.getWidth(), (height - 2.0) / image.getHeight()));
		int scaledWidth = (int) Math.round(image.getWidth() * scale);
		int scaledHeight = (int) Math.round(image.getHeight() * scale);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, scale < 1
			? RenderingHints.VALUE_INTERPOLATION_BILINEAR
			: RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
		g.drawImage(image, x + (width - scaledWidth) / 2, y + (height - scaledHeight) / 2, scaledWidth, scaledHeight, null);
	}

	/** A question mark in the middle of a box, for a tile that the player cannot see yet. */
	static void hidden(Graphics2D g, int x, int y, int width, int height)
	{
		centred(g, BOLD, MUTED, "?", x, y + height / 2 + 6, width);
	}

	static void text(Graphics2D g, Font font, Color color, String text, int x, int y)
	{
		g.setFont(font);
		g.setColor(color);
		g.drawString(text, x, y);
	}

	/** Text with the game's hard black shadow. */
	static void shadowed(Graphics2D g, Font font, Color color, String text, int x, int y)
	{
		int offset = font.getSize() > 20 ? 2 : 1;
		text(g, font, Color.BLACK, text, x + offset, y + offset);
		text(g, font, color, text, x, y);
	}

	static void centred(Graphics2D g, Font font, Color color, String text, int x, int y, int width)
	{
		text(g, font, color, text, x + (width - widthOf(g, font, text)) / 2, y);
	}

	static int widthOf(Graphics2D g, Font font, String text)
	{
		return g.getFontMetrics(font).stringWidth(text);
	}

	/** The text, cut short with dots if it is wider than the space for it. */
	static String fit(Graphics2D g, Font font, String text, int width)
	{
		FontMetrics metrics = g.getFontMetrics(font);

		if (metrics.stringWidth(text) <= width)
		{
			return text;
		}

		String cut = text;

		while (cut.length() > 1 && metrics.stringWidth(cut + "...") > width)
		{
			cut = cut.substring(0, cut.length() - 1);
		}

		return cut.trim() + "...";
	}

	/** A team as a square in its colour with its first letter, to stand on a square of a trail. */
	static void marker(Graphics2D g, String name, String color, int x, int y)
	{
		marker(g, SMALL, name, color, x, y);
	}

	/** The same with a bigger letter, for the groups of a trail. */
	static void boldMarker(Graphics2D g, String name, String color, int x, int y)
	{
		marker(g, BOLD, name, color, x, y);
	}

	private static void marker(Graphics2D g, Font font, String name, String color, int x, int y)
	{
		g.setColor(Color.BLACK);
		g.fillRect(x, y, MARKER_SIZE, MARKER_SIZE);
		g.setColor(teamColor(color));
		g.fillRect(x + 1, y + 1, MARKER_SIZE - 2, MARKER_SIZE - 2);
		String letter = name == null || name.isEmpty() ? "" : name.substring(0, 1);
		int letterX = x + 1 + (MARKER_SIZE - 1 - widthOf(g, font, letter)) / 2;

		if (font == BOLD)
		{
			shadowed(g, font, Color.WHITE, letter, letterX, y + 13);
		}
		else
		{
			text(g, font, Color.WHITE, letter, letterX, y + 13);
		}
	}

	/** An arrowhead, seven pixels wide, in the colour already set. */
	static void arrow(Graphics2D g, int x, int y, boolean up)
	{
		for (int i = 0; i < 4; i++)
		{
			g.fillRect(x + 3 - i, up ? y + i : y + 3 - i, 1 + 2 * i, 1);
		}
	}

	/** A Broadside shot that hit: a burst with its middle at x, y. */
	static void burst(Graphics2D g, int x, int y, int radius)
	{
		g.setColor(Brand.GOLD);
		g.fillRect(x - 2, y - 2, 4, 4);
		g.fillRect(x - 1, y - radius, 2, 3);
		g.fillRect(x - 1, y + radius - 3, 2, 3);
		g.fillRect(x - radius, y - 1, 3, 2);
		g.fillRect(x + radius - 3, y - 1, 3, 2);
		g.fillRect(x - 4, y - 4, 1, 1);
		g.fillRect(x + 3, y - 4, 1, 1);
		g.fillRect(x - 4, y + 3, 1, 1);
		g.fillRect(x + 3, y + 3, 1, 1);
	}

	/** A Broadside shot that missed: a ring in the water with its middle at x, y. */
	static void splash(Graphics2D g, int x, int y)
	{
		g.setColor(SPLASH);
		g.fillRect(x - 1, y - 1, 2, 2);
		g.fillRect(x - 2, y - 4, 4, 1);
		g.fillRect(x - 2, y + 3, 4, 1);
		g.fillRect(x - 4, y - 2, 1, 4);
		g.fillRect(x + 3, y - 2, 1, 4);
		g.fillRect(x - 3, y - 3, 1, 1);
		g.fillRect(x + 2, y - 3, 1, 1);
		g.fillRect(x - 3, y + 2, 1, 1);
		g.fillRect(x + 2, y + 2, 1, 1);
	}

	static void padlock(Graphics2D g, int x, int y)
	{
		g.setColor(new Color(0x14, 0x14, 0x14));
		g.fillRect(x - 2, y - 2, 13, 14);
		g.setColor(MUTED);
		g.drawRect(x + 2, y, 4, 5);
		g.fillRect(x, y + 4, 9, 6);
	}

	/** Slanted stripes in a box, for something that is not shown yet. */
	static void hatch(Graphics2D g, int x, int y, int width, int height)
	{
		Shape clip = g.getClip();
		g.setColor(SUNK);
		g.fillRect(x, y, width, height);
		g.clipRect(x, y, width, height);
		g.setColor(new Color(0x26, 0x26, 0x26));
		g.setStroke(new BasicStroke(3f));

		for (int i = -height; i < width; i += 8)
		{
			g.drawLine(x + i, y + height, x + i + height, y);
		}

		g.setStroke(THIN);
		g.setClip(clip);
	}
}

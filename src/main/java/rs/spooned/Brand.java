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

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import javax.swing.Icon;
import net.runelite.client.ui.FontManager;

/**
 * Spooned's look in the game, taken from the website: its colours, and its
 * typeface, Geist, which ships with the plugin under the SIL Open Font
 * License. The wordmark, the name in lower case with its two o's in gold, is
 * drawn from them, so a picture of it is never needed.
 */
final class Brand
{
	/** The game's yellow, as the website uses it for what matters most. */
	static final Color GOLD = new Color(0xff, 0xdf, 0x4a);
	static final Color GOLD_BRIGHT = new Color(0xff, 0xf3, 0xa6);
	static final Color GOLD_DEEP = new Color(0xc7, 0xa2, 0x0f);
	/** The dark words on a gold button. */
	static final Color ON_GOLD = new Color(0x24, 0x1a, 0x00);
	/** The text on a dark card, and the quieter text beside it. */
	static final Color INK = new Color(0xf2, 0xef, 0xe8);
	static final Color MUTED = new Color(0xa4, 0xa8, 0xa1);
	/** Complete and approved; waiting for a mod; rejected. */
	static final Color SUCCESS = new Color(0x43, 0xe0, 0x7b);
	static final Color REVIEW = new Color(0xb9, 0xa6, 0xff);
	static final Color DESTRUCTIVE = new Color(0xff, 0x8a, 0x80);
	/** The website's dark glass, a little more solid, so words read over any scene. */
	static final Color GLASS_TOP = new Color(22, 28, 25, 240);
	static final Color GLASS = new Color(11, 15, 13, 240);
	static final Color GLASS_EDGE = new Color(255, 255, 255, 30);
	static final Color GLASS_LIGHT = new Color(255, 255, 255, 20);

	/** How solid a box's glass is when the player has not chosen: close to the spotlight's own. */
	static final int GLASS_OPACITY = 95;

	private static final Font MEDIUM = load("geist-500.ttf");
	private static final Font BOLD = load("geist-700.ttf");
	private static final Font EXTRA_BOLD = load("geist-800.ttf");

	private Brand()
	{
	}

	static Font medium(float size)
	{
		return MEDIUM.deriveFont(size);
	}

	static Font bold(float size)
	{
		return BOLD.deriveFont(size);
	}

	static Font extraBold(float size)
	{
		return EXTRA_BOLD.deriveFont(size);
	}

	/**
	 * The dark glass behind a box on the game screen, as solid as the player
	 * chose, from 0 (clear) to 100 (solid). The edge fades with it, so a faint
	 * box does not keep a bright outline. The spotlight draws its own glass.
	 */
	static void glass(Graphics2D g, int width, int height, int arc, int opacity)
	{
		float share = Math.max(0, Math.min(100, opacity)) / 100f;
		if (share <= 0)
		{
			return;
		}
		g.setPaint(new GradientPaint(0, 0, withShare(GLASS_TOP, share), 0, height, withShare(GLASS, share)));
		g.fill(new RoundRectangle2D.Float(0, 0, width, height, arc, arc));
		g.setColor(new Color(255, 255, 255, Math.round(GLASS_EDGE.getAlpha() * share)));
		g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, width - 1, height - 1, arc, arc));
	}

	// The colour at a share of full strength
	private static Color withShare(Color color, float share)
	{
		return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.round(255 * share));
	}

	/** Smooth shapes and text, for drawing on the game screen. */
	static void smooth(Graphics2D graphics)
	{
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
	}

	/** Draws the wordmark with its baseline at {@code y}; returns its width. */
	static int wordmark(Graphics2D graphics, float size, Color ink, int x, int y)
	{
		Font font = wordmarkFont(size);
		FontMetrics metrics = graphics.getFontMetrics(font);
		graphics.setFont(font);
		graphics.setColor(ink);
		graphics.drawString("sp", x, y);
		int at = x + metrics.stringWidth("sp");
		graphics.setColor(GOLD);
		graphics.drawString("oo", at, y);
		at += metrics.stringWidth("oo");
		graphics.setColor(ink);
		graphics.drawString("ned", at, y);
		return at + metrics.stringWidth("ned") - x;
	}

	/** The wordmark as an icon, for the panel's header. */
	static Icon wordmarkIcon(float size)
	{
		Graphics2D probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		smooth(probe);
		FontMetrics metrics = probe.getFontMetrics(wordmarkFont(size));
		int width = metrics.stringWidth("spooned") + 1;
		int height = metrics.getAscent() + metrics.getDescent();
		int ascent = metrics.getAscent();
		probe.dispose();

		return new Icon()
		{
			@Override
			public void paintIcon(Component c, Graphics g, int x, int y)
			{
				Graphics2D graphics = (Graphics2D) g.create();
				smooth(graphics);
				wordmark(graphics, size, INK, x, y + ascent);
				graphics.dispose();
			}

			@Override
			public int getIconWidth()
			{
				return width;
			}

			@Override
			public int getIconHeight()
			{
				return height;
			}
		};
	}

	// Set tight, as the website sets it
	private static Font wordmarkFont(float size)
	{
		return EXTRA_BOLD.deriveFont(size).deriveFont(Collections.singletonMap(TextAttribute.TRACKING, -0.025f));
	}

	// Geist from the plugin's own files; the game's bold font if it cannot be read, so nothing breaks
	private static Font load(String file)
	{
		try (InputStream stream = Brand.class.getResourceAsStream(file))
		{
			if (stream != null)
			{
				return Font.createFont(Font.TRUETYPE_FONT, stream);
			}
		}
		catch (IOException | FontFormatException e)
		{
			// Falls through to the game's font
		}
		return FontManager.getRunescapeBoldFont();
	}
}

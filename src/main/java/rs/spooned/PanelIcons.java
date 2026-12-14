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
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import net.runelite.client.ui.FontManager;

/**
 * The small icons the side panel shows beside text. They are painted here
 * because RuneLite's fonts have no glyphs for them.
 */
final class PanelIcons
{
	private static final int SIZE = 10;

	// Transparent pixels left of a badge, between it and the text it follows
	static final int BADGE_PADDING = 3;

	private PanelIcons()
	{
	}

	static Icon dot(Color color)
	{
		return createIcon(color, graphics -> graphics.fillOval(2, 2, 6, 6));
	}

	static Icon square(Color color)
	{
		return createIcon(color, graphics -> graphics.fillRect(1, 1, 8, 8));
	}

	static Icon tick(Color color)
	{
		return createIcon(color, graphics ->
		{
			graphics.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			drawTick(graphics, 0, 0, SIZE);
		});
	}

	static Icon cross(Color color)
	{
		return createIcon(color, graphics ->
		{
			graphics.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			graphics.drawLine(2, 2, 8, 8);
			graphics.drawLine(8, 2, 2, 8);
		});
	}

	static Icon clock(Color color)
	{
		return createIcon(color, graphics -> drawClock(graphics, 0, 0, SIZE));
	}

	/**
	 * A round speech bubble with its tail at the bottom left, for something
	 * posted in Discord.
	 */
	static Icon speechBubble(Color color)
	{
		return createIcon(color, graphics ->
		{
			graphics.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			// The circle is open where the tail leaves it, between about 207 and 243 degrees
			Path2D bubble = new Path2D.Float();
			bubble.append(new Arc2D.Float(1.25f, 1f, 7.5f, 7.5f, 243, 324, Arc2D.OPEN), false);
			bubble.lineTo(0.8f, 9.2f);
			bubble.closePath();
			graphics.draw(bubble);
		});
	}

	static Icon upArrow(Color color)
	{
		return createIcon(color, graphics -> graphics.fill(triangle(5, 2, 9, 8, 1, 8)));
	}

	static Icon downArrow(Color color)
	{
		return createIcon(color, graphics -> graphics.fill(triangle(1, 2, 9, 2, 5, 8)));
	}

	static Icon dash(Color color)
	{
		return createIcon(color, graphics -> graphics.fillRect(2, 4, 6, 2));
	}

	/**
	 * A count in an orange circle. Counts over 99 are shown as "99+".
	 */
	static Icon badge(int count)
	{
		String text = count > 99 ? "99+" : Integer.toString(count);
		Font font = FontManager.getRunescapeSmallFont();
		BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		Graphics2D scratchGraphics = scratch.createGraphics();
		// The RuneScape fonts have empty space above their glyphs, so the text is
		// centred by its visual bounds rather than by the font's metrics
		Rectangle2D bounds = font.createGlyphVector(scratchGraphics.getFontRenderContext(), text).getVisualBounds();
		scratchGraphics.dispose();

		// The larger of the two dimensions, so the badge stays a circle for any text
		int size = Math.max(13, (int) Math.ceil(Math.max(bounds.getWidth(), bounds.getHeight())) + 6);
		BufferedImage image = new BufferedImage(size + BADGE_PADDING, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		graphics.setColor(Brand.GOLD);
		graphics.fillOval(BADGE_PADDING, 0, size, size);
		graphics.setFont(font);
		graphics.setColor(Brand.ON_GOLD);
		float x = (float) (BADGE_PADDING + (size - bounds.getWidth()) / 2 - bounds.getX());
		float y = (float) ((size - bounds.getHeight()) / 2 - bounds.getY());
		graphics.drawString(text, Math.round(x), Math.round(y));
		graphics.dispose();
		return new ImageIcon(image);
	}

	/**
	 * Draws a tick inside the square of the given size at x, y, in the
	 * graphics' current colour and stroke.
	 */
	static void drawTick(Graphics2D graphics, int x, int y, int size)
	{
		Path2D tick = new Path2D.Float();
		tick.moveTo(x + size * 0.2, y + size * 0.55);
		tick.lineTo(x + size * 0.42, y + size * 0.76);
		tick.lineTo(x + size * 0.8, y + size * 0.28);
		graphics.draw(tick);
	}

	/**
	 * Draws a clock face inside the square of the given size at x, y, in the
	 * graphics' current colour. Replaces the graphics' stroke.
	 */
	static void drawClock(Graphics2D graphics, int x, int y, int size)
	{
		int middle = size / 2;
		graphics.setStroke(new BasicStroke(Math.max(1f, size / 10f)));
		graphics.drawOval(x + 1, y + 1, size - 2, size - 2);
		graphics.drawLine(x + middle, y + middle, x + middle, y + size / 4);
		graphics.drawLine(x + middle, y + middle, x + size * 72 / 100, y + middle);
	}

	private static Path2D triangle(float x1, float y1, float x2, float y2, float x3, float y3)
	{
		Path2D triangle = new Path2D.Float();
		triangle.moveTo(x1, y1);
		triangle.lineTo(x2, y2);
		triangle.lineTo(x3, y3);
		triangle.closePath();
		return triangle;
	}

	private static Icon createIcon(Color color, Consumer<Graphics2D> painter)
	{
		BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		graphics.setColor(color);
		painter.accept(graphics);
		graphics.dispose();
		return new ImageIcon(image);
	}
}

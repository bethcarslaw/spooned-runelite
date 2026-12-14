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
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.Icon;

/**
 * Dice as the panel draws them: with spots up to six, and the number itself
 * on dice with more faces. The small ones only say how many dice a clue rolls.
 */
final class Dice
{
	static final int SIZE = 19;
	static final int SMALL_SIZE = 12;

	// Where a die's spots go, as a column and a row for each, from 0 to 2
	private static final int[][] SPOTS = {
		{1, 1},
		{0, 0, 2, 2},
		{0, 0, 1, 1, 2, 2},
		{0, 0, 2, 0, 0, 2, 2, 2},
		{0, 0, 2, 0, 0, 2, 2, 2, 1, 1},
		{0, 0, 2, 0, 0, 1, 2, 1, 0, 2, 2, 2}
	};

	// What each small die shows, so that they do not all look the same
	private static final int[] SMALL_ROLLS = {5, 3, 4};

	private Dice()
	{
	}

	static void paint(Graphics2D g, int roll, int x, int y, int size, Color color)
	{
		g.setColor(color);
		g.fillRect(x + 1, y, size - 2, size);
		g.fillRect(x, y + 1, size, size - 2);

		// A roll with no face to draw is written out
		if (roll < 1 || roll > SPOTS.length)
		{
			PanelPaint.centred(g, PanelPaint.SMALL, Color.BLACK, String.valueOf(roll), x, y + 14, size);
			return;
		}

		int[] spots = SPOTS[roll - 1];
		int spot = size / 6;
		int step = (size - 3 * spot) / 2;
		g.setColor(Color.BLACK);

		for (int i = 0; i < spots.length; i += 2)
		{
			g.fillRect(x + spot + spots[i] * step, y + spot + spots[i + 1] * step, spot, spot);
		}
	}

	static int widthOfSmall(int count)
	{
		return count * (SMALL_SIZE + 1) - 1;
	}

	static void paintSmall(Graphics2D g, int count, int x, int y)
	{
		for (int i = 0; i < count; i++)
		{
			paint(g, SMALL_ROLLS[i % SMALL_ROLLS.length], x + i * (SMALL_SIZE + 1), y, SMALL_SIZE, Brand.INK);
		}
	}

	static Icon smallIcon(int count)
	{
		return new Icon()
		{
			@Override
			public int getIconWidth()
			{
				return widthOfSmall(count);
			}

			@Override
			public int getIconHeight()
			{
				return SMALL_SIZE;
			}

			@Override
			public void paintIcon(Component component, Graphics graphics, int x, int y)
			{
				Graphics2D g = (Graphics2D) graphics.create();
				paintSmall(g, count, x, y);
				g.dispose();
			}
		};
	}
}

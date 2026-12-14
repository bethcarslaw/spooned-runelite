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

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.IntConsumer;
import javax.swing.JComponent;
import javax.swing.JToolTip;

/**
 * Numbered squares, painted as one component because there can be 49 of them:
 * a board, a wanted list or a trail. A click selects a square and a
 * double-click opens it on the website. Squares are counted from 1, as the
 * website numbers them, and 0 means no square.
 */
abstract class Squares extends JComponent
{
	private final Dimension size;
	private final List<Rectangle> squares;

	/**
	 * @param squares where each square is, in order
	 * @param onSelect called with the number of a square that is clicked
	 * @param onOpen called on a double-click, for the square its first click selected. The second click
	 *               can land on another, because selecting a square changes the height of the card above.
	 */
	Squares(Dimension size, List<Rectangle> squares, IntConsumer onSelect, Runnable onOpen)
	{
		this.size = size;
		this.squares = squares;

		// Registers the component for tooltips; the text comes from getToolTipText(MouseEvent)
		setToolTipText("");
		setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				int number = numberAt(e.getPoint());

				if (number == 0)
				{
					return;
				}

				if (e.getClickCount() == 2)
				{
					onOpen.run();
				}
				else
				{
					onSelect.accept(number);
				}
			}
		});
	}

	abstract void paintSquare(Graphics2D g, int number, Rectangle bounds);

	/** The square's tooltip. */
	abstract String nameOf(int number);

	/** Paints what goes under the squares or beside them. */
	void paintUnder(Graphics2D g)
	{
	}

	/** Paints what goes on top of the squares. */
	void paintOver(Graphics2D g)
	{
	}

	Rectangle boundsOf(int number)
	{
		return squares.get(number - 1);
	}

	int count()
	{
		return squares.size();
	}

	@Override
	public Dimension getPreferredSize()
	{
		// A copy, because DynamicGridLayout scales the one it is given
		return new Dimension(size);
	}

	@Override
	public String getToolTipText(MouseEvent e)
	{
		int number = numberAt(e.getPoint());
		return number == 0 ? null : nameOf(number);
	}

	/** Tile names come from the server, so a tooltip is never read as HTML. */
	@Override
	public JToolTip createToolTip()
	{
		JToolTip toolTip = super.createToolTip();
		toolTip.putClientProperty("html.disable", Boolean.TRUE);
		return toolTip;
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = PanelPaint.crisp(graphics);
		paintUnder(g);

		for (int number = 1; number <= count(); number++)
		{
			paintSquare(g, number, boundsOf(number));
		}

		paintOver(g);
		g.dispose();
	}

	private int numberAt(Point point)
	{
		for (int number = 1; number <= count(); number++)
		{
			if (boundsOf(number).contains(point))
			{
				return number;
			}
		}

		return 0;
	}
}

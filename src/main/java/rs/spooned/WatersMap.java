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
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;
import javax.swing.JComponent;
import static rs.spooned.PanelComponents.MUTED;

/**
 * Every team's waters on a Broadside, two across and the player's own first:
 * where each shot landed, the team's own ships, and a rival's once they are
 * sunk. The key goes beside the last waters, or in a row below if there is no
 * space beside them.
 */
class WatersMap extends JComponent
{
	private static final int WATERS_WIDTH = 104;
	private static final int ACROSS = 109;
	private static final int DOWN = 140;
	// The team's name, above its waters
	private static final int TITLE_HEIGHT = 17;
	private static final int SQUARE_GAP = 2;
	private static final int KEY_HEIGHT = 36;

	private static final Color WATER = new Color(0x1b, 0x2a, 0x33);
	private static final Color WATER_EDGE = new Color(0x2a, 0x3f, 0x4b);
	private static final Color HULL = new Color(0x8f, 0x99, 0x92);
	private static final Color WRECK = new Color(0x4a, 0x2c, 0x28);
	private static final Color HIT_BACKGROUND = new Color(0x14, 0x14, 0x14);

	private final List<Plays.Waters> waters;
	// The squares along each side, and the size of one
	private final int side;
	private final int squareSize;

	WatersMap(List<Plays.Waters> waters, int side)
	{
		this.waters = waters;
		this.side = side;
		squareSize = (WATERS_WIDTH - (side - 1) * SQUARE_GAP) / side;
	}

	@Override
	public Dimension getPreferredSize()
	{
		return new Dimension(PanelPaint.WIDTH, watersHeight() + (hasSpaceForKey() ? 0 : KEY_HEIGHT));
	}

	private int watersHeight()
	{
		return (waters.size() + 1) / 2 * DOWN - 6;
	}

	private boolean hasSpaceForKey()
	{
		return waters.size() % 2 == 1;
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = PanelPaint.crisp(graphics);

		for (int i = 0; i < waters.size(); i++)
		{
			paintWaters(g, waters.get(i), i % 2 * ACROSS, i / 2 * DOWN);
		}

		if (hasSpaceForKey())
		{
			int y = waters.size() / 2 * DOWN + TITLE_HEIGHT;
			paintKey(g, ACROSS, y, ACROSS, y + 18, ACROSS, y + 36);
			PanelPaint.text(g, PanelPaint.SMALL, MUTED, "Only your team", ACROSS, y + 72);
			PanelPaint.text(g, PanelPaint.SMALL, MUTED, "sees your ships.", ACROSS, y + 84);
		}
		else
		{
			int y = watersHeight() + 6;
			paintKey(g, 0, y, 51, y, 118, y);
			PanelPaint.text(g, PanelPaint.SMALL, MUTED, "Only your team sees your ships.", 0, y + 28);
		}

		g.dispose();
	}

	private static void paintKey(Graphics2D g, int hitX, int hitY, int splashX, int splashY, int shipX, int shipY)
	{
		PanelPaint.burst(g, hitX + 6, hitY + 7, 5);
		PanelPaint.text(g, PanelPaint.SMALL, MUTED, "Hit", hitX + 24, hitY + 12);
		PanelPaint.splash(g, splashX + 6, splashY + 7);
		PanelPaint.text(g, PanelPaint.SMALL, MUTED, "Splash", splashX + 24, splashY + 12);
		g.setColor(HULL);
		g.fillRoundRect(shipX, shipY + 2, 18, 10, 8, 8);
		PanelPaint.text(g, PanelPaint.SMALL, MUTED, "Your ship", shipX + 24, shipY + 12);
	}

	private void paintWaters(Graphics2D g, Plays.Waters team, int x, int y)
	{
		String name = team.yours ? "Your waters" : PanelPaint.fit(g, PanelPaint.SMALL, team.name, WATERS_WIDTH - 13);
		g.setColor(PanelPaint.teamColor(team.color));
		g.fillRect(x, y + 4, 8, 8);
		PanelPaint.text(g, PanelPaint.SMALL, team.yours ? Brand.GOLD : Color.WHITE, name, x + 13, y + 12);
		int top = y + TITLE_HEIGHT;

		for (int square = 0; square < side * side; square++)
		{
			Rectangle at = boundsOf(square, x, top);
			PanelPaint.box(g, at.x, at.y, at.width, at.height, WATER, WATER_EDGE);
		}

		for (Plays.Ship ship : team.ships())
		{
			paintShip(g, ship, x, top);
		}

		for (Plays.WaterMark mark : team.marks())
		{
			Rectangle at = boundsOf(mark.square, x, top);
			int middleX = at.x + at.width / 2;
			int middleY = at.y + at.height / 2;

			if (mark.hit)
			{
				g.setColor(HIT_BACKGROUND);
				g.fillOval(middleX - 7, middleY - 7, 14, 14);
				PanelPaint.burst(g, middleX, middleY, 6);
			}
			else
			{
				PanelPaint.splash(g, middleX, middleY);
			}
		}

		PanelPaint.text(g, PanelPaint.SMALL, MUTED, team.text, x, top + side * (squareSize + SQUARE_GAP) + 10);
	}

	// A hull from the ship's first square to its last. A sunk one is dark red with a broken edge.
	private void paintShip(Graphics2D g, Plays.Ship ship, int x, int top)
	{
		if (ship.squares == null || ship.squares.isEmpty())
		{
			return;
		}

		Rectangle hull = boundsOf(ship.squares.get(0), x, top)
			.union(boundsOf(ship.squares.get(ship.squares.size() - 1), x, top));
		g.setColor(ship.sunk ? WRECK : HULL);
		g.fillRoundRect(hull.x + 2, hull.y + 2, hull.width - 4, hull.height - 4, 8, 8);

		if (ship.sunk)
		{
			g.setColor(Brand.DESTRUCTIVE);
			g.setStroke(PanelPaint.DASHED);
			g.drawRoundRect(hull.x + 1, hull.y + 1, hull.width - 3, hull.height - 3, 8, 8);
			g.setStroke(PanelPaint.THIN);
		}
	}

	private Rectangle boundsOf(int square, int x, int top)
	{
		int step = squareSize + SQUARE_GAP;
		return new Rectangle(x + square % side * step, top + square / side * step, squareSize, squareSize);
	}
}

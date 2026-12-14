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
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import static rs.spooned.PanelComponents.MUTED;

/**
 * A Treasure Trail drawn as a path that winds down the panel, five squares
 * across, to the casket it ends at. Each team stands on its square, and a
 * gold diamond marks a fork. On a trail with dice, a square with a ladder or a
 * trapdoor on it says where that leads.
 */
class TrailPath extends Squares
{
	private static final int ACROSS = 5;
	private static final int SIZE = 36;
	// From one square to the next, across and down
	private static final int STEP_ACROSS = 43;
	private static final int STEP_DOWN = 44;
	// Space for the teams' markers, which stick out
	private static final int LEFT = 1;
	private static final int TOP = 6;

	private static final Color PATH_AHEAD = new Color(0x5a, 0x5a, 0x5a);
	private static final Color NUMBER_BACKGROUND = new Color(0x1c, 0x1c, 0x1c);
	private static final Color GOLD_DARK = new Color(0x24, 0x20, 0x10);
	private static final Color TAN_DARK = new Color(0x33, 0x29, 0x1c);

	private final Boards.Board board;
	private final Plays.Trail trail;
	private final int open;
	private final Pictures pictures;

	/**
	 * @param open the number of the square whose card is shown, or 0 for none
	 */
	TrailPath(Boards.Board board, int open, Pictures pictures, IntConsumer onSelect, Runnable onOpen)
	{
		super(sizeOf(board.trail), squaresOf(board.trail), onSelect, onOpen);
		this.board = board;
		this.trail = board.trail;
		this.open = open;
		this.pictures = pictures;
	}

	private static Dimension sizeOf(Plays.Trail trail)
	{
		// The casket takes a square too
		int rows = (trail.squares().size() + ACROSS) / ACROSS;
		return new Dimension(PanelPaint.WIDTH, TOP + rows * STEP_DOWN - (STEP_DOWN - SIZE) + 2);
	}

	private static List<Rectangle> squaresOf(Plays.Trail trail)
	{
		List<Rectangle> squares = new ArrayList<>();

		for (int number = 1; number <= trail.squares().size(); number++)
		{
			squares.add(placeOf(number));
		}

		return squares;
	}

	// Every other row runs from right to left
	private static Rectangle placeOf(int number)
	{
		int row = (number - 1) / ACROSS;
		int column = (number - 1) % ACROSS;
		return new Rectangle(LEFT + (row % 2 == 0 ? column : ACROSS - 1 - column) * STEP_ACROSS, TOP + row * STEP_DOWN, SIZE, SIZE);
	}

	/** The colour of a square's picture. */
	static Color tintOf(Plays.Square square)
	{
		return square.isDone() ? Brand.SUCCESS : square.isCurrent() ? Brand.GOLD : square.isPassed() ? Pictures.DIM : Pictures.SAGE;
	}

	private Boards.Tile tileOf(Plays.Square square)
	{
		return square.tile == null ? null : board.tileAt(square.tile);
	}

	@Override
	String nameOf(int number)
	{
		Boards.Tile tile = tileOf(trail.squares().get(number - 1));
		return tile == null ? "Your team has not picked a route" : number + " · " + tile.name;
	}

	@Override
	void paintUnder(Graphics2D g)
	{
		for (int number = 1; number <= count(); number++)
		{
			Rectangle from = placeOf(number);
			Rectangle to = placeOf(number + 1);
			boolean waitsHere = trail.fork != null && number + 1 == trail.number;
			g.setColor(number < trail.number && !waitsHere ? PanelPaint.GREEN_EDGE : PATH_AHEAD);
			g.fillRect(Math.min(from.x, to.x) + SIZE / 2 - 1, from.y + SIZE / 2 - 1,
				Math.abs(from.x - to.x) + 2, to.y - from.y + 2);
		}
	}

	@Override
	void paintSquare(Graphics2D g, int number, Rectangle bounds)
	{
		Plays.Square square = trail.squares().get(number - 1);
		Boards.Tile tile = tileOf(square);
		boolean done = square.isDone();
		boolean current = square.isCurrent();
		int x = bounds.x;
		int y = bounds.y;
		PanelPaint.box(g, x, y, SIZE, SIZE, done ? PanelPaint.GREEN : current ? PanelPaint.GOLD_FILL
				: square.isPassed() ? PanelPaint.TILE_DIM : PanelPaint.TILE,
			done ? PanelPaint.GREEN_EDGE : current ? Brand.GOLD : PanelPaint.EDGE);

		if (tile == null || tile.picture == null)
		{
			PanelPaint.hidden(g, x, y, SIZE, SIZE);
		}
		else
		{
			PanelPaint.picture(g, pictures.get(tile.picture, tintOf(square)), x, y, SIZE, SIZE);
		}

		if (number == open)
		{
			g.setColor(done ? Brand.SUCCESS : current ? Brand.GOLD : Color.WHITE);
			g.drawRect(x + 1, y + 1, SIZE - 3, SIZE - 3);
		}

		String text = String.valueOf(number);
		g.setColor(done ? PanelPaint.GREEN_DARK : current ? GOLD_DARK : NUMBER_BACKGROUND);
		g.fillRect(x + 1, y + 1, PanelPaint.widthOf(g, PanelPaint.SMALL, text) + 5, 13);
		PanelPaint.text(g, PanelPaint.SMALL, done ? Brand.SUCCESS : current ? Brand.GOLD : MUTED, text, x + 4, y + 12);

		if (square.jump != null)
		{
			paintJump(g, square.jump, square.jump > number, x + SIZE - 1, y + SIZE - 14);
		}
	}

	// In the bottom right corner, whose right edge is given: up for a ladder, down for a trapdoor
	private static void paintJump(Graphics2D g, int to, boolean up, int right, int y)
	{
		String text = String.valueOf(to);
		int width = PanelPaint.widthOf(g, PanelPaint.SMALL, text) + 13;
		g.setColor(up ? PanelPaint.GREEN_DARK : TAN_DARK);
		g.fillRect(right - width, y, width, 13);
		PanelPaint.text(g, PanelPaint.SMALL, up ? Brand.SUCCESS : PanelPaint.TAN, text, right - width + 11, y + 11);
		PanelPaint.arrow(g, right - width + 2, y + 5, up);
	}

	@Override
	void paintOver(Graphics2D g)
	{
		Rectangle casket = placeOf(count() + 1);
		g.setColor(trail.finished == null ? PanelPaint.TILE : PanelPaint.GOLD_FILL);
		g.fillRect(casket.x, casket.y, SIZE, SIZE);
		PanelPaint.picture(g, pictures.get(TrailTab.CASKET, Brand.GOLD), casket.x, casket.y, SIZE, SIZE);
		g.setColor(Brand.GOLD);
		// Solid once the team is there, as the square it is on is
		g.setStroke(trail.finished == null ? PanelPaint.DASHED : PanelPaint.THIN);
		g.drawRect(casket.x, casket.y, SIZE - 1, SIZE - 1);
		g.setStroke(PanelPaint.THIN);

		for (int fork : trail.forks())
		{
			if (fork > 1)
			{
				Rectangle before = placeOf(fork - 1);
				Rectangle after = placeOf(fork);
				int x = (before.x + after.x + SIZE) / 2;
				int y = (before.y + after.y + SIZE) / 2;
				g.setColor(Color.BLACK);
				paintDiamond(g, x, y, 7);
				g.setColor(Brand.GOLD);
				paintDiamond(g, x, y, 5);
			}
		}

		paintMarkers(g);
	}

	private static void paintDiamond(Graphics2D g, int x, int y, int radius)
	{
		g.fillPolygon(new int[]{x - radius, x, x + radius, x}, new int[]{y, y - radius, y, y + radius}, 4);
	}

	// Teams on the same square stand side by side
	private void paintMarkers(Graphics2D g)
	{
		int[] standing = new int[count() + 2];

		for (Plays.Marker marker : trail.markers())
		{
			int number = Math.max(1, Math.min(marker.number, count() + 1));
			Rectangle square = placeOf(number);
			int x = square.x + SIZE - 10 - standing[number] * 12;
			int y = square.y - 4;

			if (marker.atFork && number > 1)
			{
				x = (square.x + placeOf(number - 1).x + SIZE) / 2 - 6;
				y = square.y - 3;
			}
			else
			{
				standing[number]++;
			}

			PanelPaint.marker(g, marker.name, marker.color, x - 1, y - 1);
		}
	}
}

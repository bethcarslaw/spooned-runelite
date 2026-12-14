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
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import static rs.spooned.PanelComponents.MUTED;
import static rs.spooned.PanelPaint.GAP;

/**
 * The team's board as a grid of pictures, each coloured by how far along its
 * tile is. A tick, a clock or a padlock in the corner says the same thing
 * without colour. On a Broadside the corner of a complete tile says where its
 * shot landed, and the squares are lettered across and numbered down.
 */
class BoardGrid extends Squares
{
	// On a wider board the squares are too small to read, so it is shown as a list instead
	static final int MAX_COLUMNS = 7;

	// For a Broadside's letters and numbers
	private static final int LABEL_SPACE = 13;

	private static final Color SHOT_BACKGROUND = new Color(0x10, 0x16, 0x12);
	private static final Color CLOCK_BACKGROUND = new Color(0x1d, 0x1a, 0x2a);

	private static final BasicStroke KEY_STROKE = new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
		new float[]{4f, 3f}, 0f);
	private static final BasicStroke TICK_STROKE = new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

	private final Boards.Board board;
	private final int selected;
	// The tiles that open the selected one, if it is locked
	private final List<Integer> keys;
	private final Predicate<Boards.Tile> pinned;
	private final Pictures pictures;

	/**
	 * @param selected the position of the selected tile
	 * @param pinned whether a tile is pinned to the game screen
	 * @param onSelect called with the position of a tile that is clicked
	 * @param onOpen called when the selected tile is double-clicked
	 */
	BoardGrid(Boards.Board board, int selected, Predicate<Boards.Tile> pinned, Pictures pictures, IntConsumer onSelect,
		Runnable onOpen)
	{
		super(sizeOf(board), squaresOf(board), onSelect, onOpen);
		this.board = board;
		this.selected = selected;
		this.pinned = pinned;
		this.pictures = pictures;

		Boards.Tile open = board.tileAt(selected);
		keys = open == null || open.lock == null ? Collections.emptyList() : open.lock.keys();
	}

	private static int labelSpace(Boards.Board board)
	{
		return board.broadside == null ? 0 : LABEL_SPACE;
	}

	private static int tileSize(Boards.Board board)
	{
		return (PanelPaint.WIDTH - labelSpace(board) - (board.columns - 1) * GAP) / board.columns;
	}

	private static Dimension sizeOf(Boards.Board board)
	{
		int rows = (board.tiles().size() + board.columns - 1) / board.columns;
		return new Dimension(PanelPaint.WIDTH, labelSpace(board) + Math.max(0, rows * (tileSize(board) + GAP) - GAP));
	}

	private static List<Rectangle> squaresOf(Boards.Board board)
	{
		List<Rectangle> squares = new ArrayList<>();
		int start = labelSpace(board);
		int size = tileSize(board);

		for (int i = 0; i < board.tiles().size(); i++)
		{
			squares.add(new Rectangle(start + i % board.columns * (size + GAP), start + i / board.columns * (size + GAP), size, size));
		}

		return squares;
	}

	@Override
	String nameOf(int position)
	{
		Boards.Tile tile = board.tileAt(position);
		return (tile.square == null ? String.valueOf(position) : tile.square) + " · " + tile.name;
	}

	@Override
	void paintUnder(Graphics2D g)
	{
		if (board.broadside == null)
		{
			return;
		}

		for (int position = 1; position <= count(); position++)
		{
			Rectangle square = boundsOf(position);
			int column = (position - 1) % board.columns;

			if (position <= board.columns)
			{
				String letter = String.valueOf((char) ('A' + column));
				PanelPaint.centred(g, PanelPaint.SMALL, MUTED, letter, square.x, 10, square.width);
			}

			if (column == 0)
			{
				String row = String.valueOf((position - 1) / board.columns + 1);
				PanelPaint.centred(g, PanelPaint.SMALL, MUTED, row, 0, square.y + square.height / 2 + 6, 9);
			}
		}
	}

	@Override
	void paintSquare(Graphics2D g, int position, Rectangle square)
	{
		Boards.Tile tile = board.tileAt(position);
		boolean complete = tile.isComplete();
		boolean waiting = !complete && tile.waiting > 0;
		boolean locked = tile.lock != null;
		int x = square.x;
		int y = square.y;
		int size = square.width;

		g.setColor(complete ? PanelPaint.GREEN : locked ? PanelPaint.TILE_DIM : PanelPaint.TILE);
		g.fillRect(x, y, size, size);

		if (tile.picture == null)
		{
			PanelPaint.hidden(g, x, y, size, size);
		}
		else
		{
			Color tint = complete ? Brand.SUCCESS : waiting ? Brand.REVIEW : locked ? Pictures.DIM : Pictures.SAGE;
			PanelPaint.picture(g, pictures.get(tile.picture, tint), x, y, size, size);
		}

		if (!complete && tile.fraction > 0)
		{
			g.setColor(Color.BLACK);
			g.fillRect(x, y + size - 4, size, 4);
			g.setColor(Brand.GOLD);
			g.fillRect(x, y + size - 3, PanelPaint.shareOf(size, tile.fraction), 3);
		}

		g.setStroke(waiting ? PanelPaint.DASHED : PanelPaint.THIN);
		g.setColor(complete ? PanelPaint.GREEN_EDGE : waiting ? Brand.REVIEW : markEdge(tile.mark));
		g.drawRect(x, y, size - 1, size - 1);
		g.setStroke(PanelPaint.THIN);
		paintCorner(g, tile, x + size, y, size);

		if (pinned.test(tile))
		{
			PanelPaint.box(g, x + 3, y + 3, 7, 7, Brand.GOLD, Color.BLACK);
		}

		if (position == selected || keys.contains(position))
		{
			g.setColor(Brand.GOLD);
			g.setStroke(position == selected ? PanelPaint.THICK : KEY_STROKE);
			g.drawRect(x + 1, y + 1, size - 2, size - 2);
			g.setStroke(PanelPaint.THIN);
		}
	}

	// In the top right corner, whose right edge is given
	private static void paintCorner(Graphics2D g, Boards.Tile tile, int right, int y, int tileSize)
	{
		if (tile.shot != null)
		{
			paintShot(g, tile.shot, right, y);
		}
		else if (tile.isComplete())
		{
			int size = tileSize > 30 ? 12 : 10;
			g.setColor(PanelPaint.GREEN_DARK);
			g.fillRect(right - size - 1, y + 1, size, size);
			g.setColor(Brand.SUCCESS);
			g.setStroke(TICK_STROKE);
			PanelIcons.drawTick(g, right - size, y + 2, size - 2);
			g.setStroke(PanelPaint.THIN);
		}
		else if (tile.waiting > 0)
		{
			g.setColor(CLOCK_BACKGROUND);
			g.fillRect(right - 14, y + 1, 13, 13);
			g.setColor(Brand.REVIEW);
			PanelIcons.drawClock(g, right - 13, y + 2, 11);
			g.setStroke(PanelPaint.THIN);
		}
		else if (tile.lock != null)
		{
			PanelPaint.padlock(g, right - 12, y + 3);
		}
	}

	// A ring for a splash, or a burst with the colour of each team it hit
	private static void paintShot(Graphics2D g, Plays.Shot shot, int right, int y)
	{
		int width = 13 + shot.hit().size() * 7;
		g.setColor(SHOT_BACKGROUND);
		g.fillRect(right - width - 1, y + 1, width, 13);

		if (shot.hit().isEmpty())
		{
			PanelPaint.splash(g, right - 8, y + 7);
			return;
		}

		PanelPaint.burst(g, right - width + 5, y + 7, 5);

		for (int i = 0; i < shot.hit().size(); i++)
		{
			g.setColor(PanelPaint.teamColor(shot.hit().get(i)));
			g.fillRect(right - width + 12 + i * 7, y + 5, 5, 5);
		}
	}

	// A tile another team took is edged in that team's colour, as on the
	// website, and a shooting star that is out in yellow
	private static Color markEdge(Boards.Mark mark)
	{
		if (mark != null && mark.isTaken() && mark.color != null)
		{
			return PanelPaint.teamColor(mark.color);
		}

		return mark != null && mark.isStarOut() ? Brand.GOLD : PanelPaint.EDGE;
	}
}

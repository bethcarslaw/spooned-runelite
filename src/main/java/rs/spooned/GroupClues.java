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

/**
 * The clues of one group of a Treasure Trail, four across: gold for the ones
 * the team can complete now and green for the ones it has. On a trail with
 * dice each has its square's number, the teams standing on it, and how many
 * dice it rolls if that is more than one.
 */
class GroupClues extends Squares
{
	private static final int ACROSS = 4;
	private static final int SIZE = 46;
	private static final int STEP = 50;
	// Space for the outline of the open clue, and for the teams' markers, which stick out
	private static final int LEFT = 1;
	private static final int TOP = 5;
	private static final int MOST_MARKERS = 3;

	private static final Color NUMBER_BACKGROUND = new Color(0x1c, 0x1c, 0x1c);

	private final Boards.Board board;
	private final List<Plays.GroupClue> clues;
	private final Plays.GroupClue open;
	private final Pictures pictures;

	/**
	 * @param open the clue whose card is shown
	 * @param onSelect called with the place in the group of a clue that is clicked, counted from 1
	 */
	GroupClues(Boards.Board board, Plays.Group group, Plays.GroupClue open, Pictures pictures, IntConsumer onSelect,
		Runnable onOpen)
	{
		super(sizeOf(group), squaresOf(group), onSelect, onOpen);
		this.board = board;
		this.clues = group.clues();
		this.open = open;
		this.pictures = pictures;
	}

	private static Dimension sizeOf(Plays.Group group)
	{
		int rows = (group.clues().size() + ACROSS - 1) / ACROSS;
		return new Dimension(PanelPaint.CARD_WIDTH, TOP + rows * STEP - (STEP - SIZE) + 1);
	}

	private static List<Rectangle> squaresOf(Plays.Group group)
	{
		List<Rectangle> squares = new ArrayList<>();

		for (int i = 0; i < group.clues().size(); i++)
		{
			squares.add(new Rectangle(LEFT + i % ACROSS * STEP, TOP + i / ACROSS * STEP, SIZE, SIZE));
		}

		return squares;
	}

	/** The colour of a clue's picture. */
	static Color tintOf(Plays.GroupClue clue)
	{
		return clue.isDone() ? Brand.SUCCESS : clue.isOpen() ? Brand.GOLD : clue.isClosed() ? Pictures.DIM : Pictures.SAGE;
	}

	static Color edgeOf(Plays.GroupClue clue)
	{
		return clue.isDone() ? PanelPaint.GREEN_EDGE : clue.isOpen() ? Brand.GOLD : PanelPaint.EDGE;
	}

	static Color fillOf(Plays.GroupClue clue)
	{
		return clue.isDone() ? PanelPaint.GREEN : clue.isOpen() ? PanelPaint.GOLD_FILL
			: clue.isClosed() ? PanelPaint.TILE_DIM : PanelPaint.TILE;
	}

	@Override
	String nameOf(int place)
	{
		Plays.GroupClue clue = clues.get(place - 1);
		Boards.Tile tile = board.tileAt(clue.tile);
		String name = tile == null ? "" : tile.name;
		return clue.number == null ? name : clue.number + " · " + name;
	}

	@Override
	void paintSquare(Graphics2D g, int place, Rectangle square)
	{
		Plays.GroupClue clue = clues.get(place - 1);
		Boards.Tile tile = board.tileAt(clue.tile);
		int x = square.x;
		int y = square.y;
		PanelPaint.box(g, x, y, SIZE, SIZE, fillOf(clue), edgeOf(clue));

		if (tile == null || tile.picture == null)
		{
			PanelPaint.hidden(g, x, y, SIZE, SIZE);
		}
		else
		{
			PanelPaint.picture(g, pictures.get(tile.picture, tintOf(clue)), x, y, SIZE, SIZE);
		}

		if (clue == open)
		{
			g.setColor(clue.isDone() ? Brand.SUCCESS : clue.isOpen() ? Brand.GOLD : Color.WHITE);
			g.drawRect(x, y, SIZE - 1, SIZE - 1);
			g.drawRect(x - 1, y - 1, SIZE + 1, SIZE + 1);
		}

		if (clue.number != null)
		{
			String number = String.valueOf(clue.number);
			g.setColor(clue.isDone() ? PanelPaint.GREEN_DARK : NUMBER_BACKGROUND);
			g.fillRect(x + 1, y + 1, PanelPaint.widthOf(g, PanelPaint.SMALL, number) + 5, 13);
			PanelPaint.text(g, PanelPaint.SMALL,
				clue.isDone() ? Brand.SUCCESS : clue.isOpen() ? Brand.GOLD : PanelComponents.MUTED, number, x + 4, y + 12);
		}

		if (clue.dice > 1)
		{
			Dice.paintSmall(g, clue.dice, x + SIZE - 2 - Dice.widthOfSmall(clue.dice), y + SIZE - 2 - Dice.SMALL_SIZE);
		}
	}

	// On top of every square, because a marker can reach over the one above
	@Override
	void paintOver(Graphics2D g)
	{
		for (int place = 1; place <= count(); place++)
		{
			Rectangle square = boundsOf(place);
			List<Plays.GroupTeam> teams = clues.get(place - 1).teams();
			// The player's own team is the last
			int hidden = Math.max(0, teams.size() - MOST_MARKERS);
			int right = Math.min(square.x + SIZE + 3, PanelPaint.CARD_WIDTH);

			for (int i = hidden; i < teams.size(); i++)
			{
				PanelPaint.boldMarker(g, teams.get(i).name, teams.get(i).color,
					right - PanelPaint.MARKER_SIZE - (teams.size() - 1 - i) * 12, square.y - 5);
			}
		}
	}
}

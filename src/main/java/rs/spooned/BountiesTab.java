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

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import javax.swing.JComponent;
import javax.swing.JPanel;
import static rs.spooned.PanelComponents.MUTED;
import static rs.spooned.PanelComponents.createCard;
import static rs.spooned.PanelComponents.createColumn;
import static rs.spooned.PanelComponents.createHeading;
import static rs.spooned.PanelComponents.createLabel;
import static rs.spooned.PanelComponents.createLinkRow;
import static rs.spooned.PanelComponents.createSplitRow;
import static rs.spooned.PanelComponents.createWrappedLabel;
import static rs.spooned.PanelPaint.GAP;

/**
 * The first tab of a Bounty Hunter: a card for the bounty the team is on, or
 * for another that the player opens, then every bounty as a poster on the
 * wanted list.
 */
class BountiesTab
{
	private static final int ACROSS = 4;
	private static final int POSTER_WIDTH = (PanelPaint.WIDTH - (ACROSS - 1) * GAP) / ACROSS;
	private static final int POSTER_HEIGHT = 58;

	private static final int STEP_HEIGHT = 29;
	private static final int STEP_GAP = 4;
	// The ladder's width is for three steps, however many it has
	private static final int STEP_WIDTH = (PanelPaint.CARD_WIDTH - 2 * STEP_GAP) / 3;

	private static final int TROPHY_WIDTH = 34;
	private static final int TROPHY_HEIGHT = 30;

	private final SpoonedPanel.Actions actions;
	private final Pictures pictures;
	private final TileCards cards;
	private final Runnable rebuildPanel;
	private final Opened opened = new Opened();

	BountiesTab(SpoonedPanel.Actions actions, Pictures pictures, TileCards cards, Runnable rebuildPanel)
	{
		this.actions = actions;
		this.pictures = pictures;
		this.cards = cards;
		this.rebuildPanel = rebuildPanel;
	}

	void addTo(JPanel panel, Boards.Board board, SpoonedPanel.View view)
	{
		Plays.Bounties bounties = board.bounties;
		int usual = bounties.current == null ? 0 : bounties.current;
		int number = opened.get(board, usual);
		Boards.Tile tile = board.tileAt(number);

		if (tile != null && number <= bounties.list().size())
		{
			panel.add(buildCard(board, tile, bounties.list().get(number - 1), view));
			cards.addSessions(panel, board, tile, view);
		}
		else if (bounties.finished != null)
		{
			panel.add(buildFinishedCard(board));
		}

		panel.add(createHeading("The wanted list", createLabel(bounties.skips, PanelPaint.SMALL, MUTED)));
		panel.add(new WantedList(board, number,
			clicked ->
			{
				opened.toggle(board, clicked, usual);
				rebuildPanel.run();
			},
			() ->
			{
				if (tile != null)
				{
					actions.openTile(board, tile);
				}
			}));
	}

	private JComponent buildCard(Boards.Board board, Boards.Tile tile, Plays.Bounty bounty, SpoonedPanel.View view)
	{
		boolean collected = bounty.isCollected();
		boolean yours = bounty.isCurrent() || bounty.isOpen();
		JPanel card = createCard();
		card.add(cards.buildHeader(tile.picture, tintOf(bounty, yours),
			collected ? PanelPaint.GREEN_EDGE : yours ? Brand.GOLD : PanelPaint.EDGE, bounty.eyebrow, tile.name, tile.rule));
		card.add(PanelPaint.progressBar(tile.fraction, collected));
		card.add(createSplitRow(createLabel(bounty.progress, PanelPaint.SMALL, MUTED),
			createLabel(bounty.pays, PanelPaint.SMALL, collected ? Brand.SUCCESS : Brand.GOLD)));

		if (!bounty.ladder().isEmpty())
		{
			card.add(PanelPaint.canvas(PanelPaint.CARD_WIDTH, STEP_HEIGHT, g -> paintLadder(g, bounty.ladder())));
		}

		if (bounty.trophy != null)
		{
			card.add(PanelPaint.divider());
			card.add(buildTrophy(bounty.trophy));
		}

		if (board.bounties.note != null)
		{
			card.add(createWrappedLabel(board.bounties.note, MUTED));
		}

		if (tile.waiting > 0 && !collected)
		{
			card.add(TileCards.buildPendingClaims(tile.waiting));
		}

		cards.addClaim(card, board, tile, view.getNow());

		if (bounty.isCurrent())
		{
			cards.addFollowLinks(card, board, cards.buildOpenLink(board, tile), view.getPins());
		}
		else if (bounty.isOpen())
		{
			cards.addLinks(card, board, tile, view.getPins());
		}
		else
		{
			card.add(createLinkRow(cards.buildOpenLink(board, tile)));
		}

		return card;
	}

	private JComponent buildFinishedCard(Boards.Board board)
	{
		List<Plays.Bounty> list = board.bounties.list();
		long collected = list.stream().filter(Plays.Bounty::isCollected).count();
		Boards.Tile last = board.tileAt(list.size());
		JPanel card = createCard();
		card.add(cards.buildHeader(last == null ? null : last.picture, Brand.SUCCESS, PanelPaint.GREEN_EDGE, "List finished",
			collected + " of " + list.size() + " collected", null));
		card.add(createWrappedLabel(board.bounties.finished, MUTED));
		card.add(createLinkRow(cards.buildOpenLink(board)));
		return card;
	}

	private static Color tintOf(Plays.Bounty bounty, boolean yours)
	{
		if (bounty.isCollected())
		{
			return Brand.SUCCESS;
		}

		if (bounty.isSkipped())
		{
			return Pictures.DIM;
		}

		return yours || bounty.mostWanted ? Brand.GOLD : Pictures.SAGE;
	}

	// What each place is paid: the places already taken crossed out, then the one the team would get
	private static void paintLadder(Graphics2D g, List<Plays.PayStep> ladder)
	{
		for (int i = 0; i < ladder.size(); i++)
		{
			Plays.PayStep step = ladder.get(i);
			int x = i * (STEP_WIDTH + STEP_GAP);
			PanelPaint.box(g, x, 0, STEP_WIDTH, STEP_HEIGHT, step.yours ? PanelPaint.GOLD_FILL : PanelPaint.SUNK,
				step.yours ? Brand.GOLD : PanelPaint.EDGE);
			PanelPaint.text(g, PanelPaint.SMALL, step.yours ? Color.WHITE : MUTED,
				PanelPaint.fit(g, PanelPaint.SMALL, step.who, STEP_WIDTH - 8), x + 5, 13);
			PanelPaint.text(g, PanelPaint.SMALL, step.yours ? Brand.GOLD : MUTED, step.pays, x + 5, 25);

			if (step.taken)
			{
				g.setColor(MUTED);
				g.fillRect(x + 4, 20, PanelPaint.widthOf(g, PanelPaint.SMALL, step.pays) + 2, 1);
			}
		}
	}

	private JComponent buildTrophy(Plays.Trophy trophy)
	{
		JPanel words = createColumn(2);
		words.add(createSplitRow(createLabel(trophy.name, PanelPaint.SMALL, Color.WHITE),
			createLabel(trophy.pays, PanelPaint.SMALL, Brand.GOLD)));
		words.add(createLabel(trophy.note, PanelPaint.SMALL, MUTED));

		JPanel row = new JPanel(new BorderLayout(8, 0));
		row.setOpaque(false);
		row.add(PanelPaint.canvas(TROPHY_WIDTH, TROPHY_HEIGHT, g ->
			PanelPaint.picture(g, pictures.get(trophy.picture, Brand.GOLD), 0, 0, TROPHY_WIDTH, TROPHY_HEIGHT)), BorderLayout.WEST);
		row.add(words, BorderLayout.CENTER);
		return row;
	}

	/** Every bounty as a small poster: green once collected, gold for the team's own, dashed for Most Wanted. */
	private final class WantedList extends Squares
	{
		private final Boards.Board board;
		private final int open;

		WantedList(Boards.Board board, int open, IntConsumer onSelect, Runnable onOpen)
		{
			super(sizeOf(board), postersOf(board), onSelect, onOpen);
			this.board = board;
			this.open = open;
		}

		@Override
		String nameOf(int number)
		{
			return number + " · " + board.tileAt(number).name;
		}

		@Override
		void paintSquare(Graphics2D g, int number, Rectangle poster)
		{
			Boards.Tile tile = board.tileAt(number);
			Plays.Bounty bounty = board.bounties.list().get(number - 1);
			boolean collected = bounty.isCollected();
			boolean yours = bounty.isCurrent();
			boolean gold = yours || bounty.mostWanted && !bounty.isSkipped();
			Color words = collected ? Brand.SUCCESS : gold ? Brand.GOLD : MUTED;
			int x = poster.x;
			int y = poster.y;

			g.setColor(collected ? PanelPaint.GREEN : yours ? PanelPaint.GOLD_FILL
				: bounty.isSkipped() ? PanelPaint.TILE_DIM : PanelPaint.CARD);
			g.fillRect(x, y, POSTER_WIDTH, POSTER_HEIGHT);
			// In the middle where there are no words under it
			int pictureY = bounty.foot.isEmpty() ? y + 12 : y + 6;

			if (tile.picture == null)
			{
				PanelPaint.hidden(g, x, pictureY, POSTER_WIDTH, 34);
			}
			else
			{
				PanelPaint.picture(g, pictures.get(tile.picture, tintOf(bounty, yours)), x, pictureY, POSTER_WIDTH, 34);
			}

			g.setColor(collected ? PanelPaint.GREEN_EDGE : gold ? Brand.GOLD : PanelPaint.EDGE);
			g.setStroke(gold && !yours && !collected ? PanelPaint.DASHED : PanelPaint.THIN);
			g.drawRect(x, y, POSTER_WIDTH - 1, POSTER_HEIGHT - 1);
			g.setStroke(PanelPaint.THIN);

			if (number == open)
			{
				g.setColor(collected || gold ? words : Color.WHITE);
				g.drawRect(x + 1, y + 1, POSTER_WIDTH - 3, POSTER_HEIGHT - 3);
			}

			PanelPaint.shadowed(g, PanelPaint.SMALL, collected || yours ? words : MUTED, String.valueOf(number), x + 4, y + 13);
			PanelPaint.centred(g, PanelPaint.SMALL, words, bounty.foot, x, y + POSTER_HEIGHT - 5, POSTER_WIDTH);
		}
	}

	private static int countOf(Boards.Board board)
	{
		return Math.min(board.tiles().size(), board.bounties.list().size());
	}

	private static Dimension sizeOf(Boards.Board board)
	{
		int rows = (countOf(board) + ACROSS - 1) / ACROSS;
		return new Dimension(PanelPaint.WIDTH, Math.max(0, rows * (POSTER_HEIGHT + GAP) - GAP));
	}

	private static List<Rectangle> postersOf(Boards.Board board)
	{
		List<Rectangle> posters = new ArrayList<>();

		for (int i = 0; i < countOf(board); i++)
		{
			posters.add(new Rectangle(i % ACROSS * (POSTER_WIDTH + GAP), i / ACROSS * (POSTER_HEIGHT + GAP), POSTER_WIDTH, POSTER_HEIGHT));
		}

		return posters;
	}
}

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
import java.awt.Font;
import java.awt.Graphics2D;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import static rs.spooned.PanelComponents.MUTED;
import static rs.spooned.PanelComponents.createCard;
import static rs.spooned.PanelComponents.createHeading;
import static rs.spooned.PanelComponents.createLabel;
import static rs.spooned.PanelComponents.createLink;
import static rs.spooned.PanelComponents.createLinkRow;
import static rs.spooned.PanelComponents.createSplitRow;
import static rs.spooned.PanelComponents.createWrappedLabel;

/**
 * The first tab of a Treasure Trail: a card for the clue the team is on, or
 * for another that the player opens, then on a trail with dice where the next
 * roll can land, and the trail as a {@link TrailPath}. Where the clues are in
 * groups, it is the group the team is in and one of its clues, and the trail
 * is a {@link GroupList}.
 */
class TrailTab
{
	/** What every trail ends at. */
	static final Plays.Picture CASKET = Plays.Picture.ofItem(405);

	private static final int ROUTE_HEIGHT = 34;
	private static final int FACE_HEIGHT = 47;
	private static final int FACE_GAP = 3;
	private static final int FACES_ACROSS = 6;
	private static final int FACE_WIDTH = (PanelPaint.CARD_WIDTH - (FACES_ACROSS - 1) * FACE_GAP) / FACES_ACROSS;

	private final SpoonedPanel.Actions actions;
	private final Pictures pictures;
	private final TileCards cards;
	private final Runnable rebuildPanel;
	private final Opened opened = new Opened();
	private final Opened openedGroups = new Opened();

	TrailTab(SpoonedPanel.Actions actions, Pictures pictures, TileCards cards, Runnable rebuildPanel)
	{
		this.actions = actions;
		this.pictures = pictures;
		this.cards = cards;
		this.rebuildPanel = rebuildPanel;
	}

	void addTo(JPanel panel, Boards.Board board, SpoonedPanel.View view)
	{
		Plays.Trail trail = board.trail;

		if (!trail.groups().isEmpty())
		{
			addGroupsTo(panel, board, view);
			return;
		}

		int number = opened.get(board, trail.number);
		Plays.Square square = number <= trail.squares().size() ? trail.squares().get(number - 1) : null;
		Boards.Tile tile = square == null || square.tile == null ? null : board.tileAt(square.tile);
		// At a fork the team is on no clue yet
		boolean atFork = trail.fork != null && number == trail.number;

		if (trail.finished != null && number == trail.number)
		{
			panel.add(buildFinishedCard(board));
		}
		else if (atFork)
		{
			panel.add(buildForkCard(board, view));
		}
		else if (tile != null)
		{
			panel.add(buildClueCard(board, square, tile, view));
			cards.addSessions(panel, board, tile, view);
		}

		if (trail.roll != null)
		{
			panel.add(buildRollCard(trail.roll));
		}

		panel.add(createHeading("The trail", createLabel(trail.route, PanelPaint.SMALL, MUTED)));
		panel.add(new TrailPath(board, atFork ? 0 : number, pictures,
			clicked ->
			{
				opened.toggle(board, clicked, trail.number);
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

	private void addGroupsTo(JPanel panel, Boards.Board board, SpoonedPanel.View view)
	{
		Plays.Trail trail = board.trail;
		List<Plays.Group> groups = trail.groups();
		int here = 0;

		for (int place = 1; place <= groups.size(); place++)
		{
			if (groups.get(place - 1).here)
			{
				here = place;
			}
		}

		// At the casket the team is in no group
		int usual = here;
		int open = Math.min(openedGroups.get(board, usual), groups.size());

		if (open > 0)
		{
			addGroupTo(panel, board, groups.get(open - 1), view);
		}
		else if (trail.finished != null)
		{
			panel.add(buildFinishedCard(board));
		}

		if (trail.roll != null)
		{
			panel.add(buildRollCard(trail.roll));
		}

		panel.add(createHeading("The trail", createLabel(null, PanelPaint.SMALL, MUTED)));
		panel.add(new GroupList(groups, open,
			clicked ->
			{
				openedGroups.toggle(board, clicked, usual);
				rebuildPanel.run();
			},
			() -> actions.openBoard(board)));
	}

	private void addGroupTo(JPanel panel, Boards.Board board, Plays.Group group, SpoonedPanel.View view)
	{
		Plays.GroupClue clue = clueOf(group, opened.get(board, 0));
		Boards.Tile tile = clue == null ? null : board.tileAt(clue.tile);
		JPanel card = createCard();
		card.add(createLabel(group.eyebrow, PanelPaint.NORMAL, Brand.GOLD));
		card.add(createLabel(group.name, PanelPaint.BOLD, Color.WHITE));
		card.add(createWrappedLabel(group.text, MUTED));
		card.add(new GroupClues(board, group, clue, pictures,
			clicked ->
			{
				opened.toggle(board, group.clues().get(clicked - 1).tile, 0);
				rebuildPanel.run();
			},
			() ->
			{
				if (tile != null)
				{
					actions.openTile(board, tile);
				}
			}));
		panel.add(card);

		if (tile != null)
		{
			panel.add(buildGroupClueCard(board, clue, tile, view));
			cards.addSessions(panel, board, tile, view);
		}
	}

	// The clue of the tile the player opened if it is in this group, or else the first the team can complete now
	private static Plays.GroupClue clueOf(Plays.Group group, int tile)
	{
		Plays.GroupClue usual = null;

		for (Plays.GroupClue clue : group.clues())
		{
			if (clue.tile == tile)
			{
				return clue;
			}

			if (usual == null || clue.isOpen() && !usual.isOpen())
			{
				usual = clue;
			}
		}

		return usual;
	}

	private JComponent buildGroupClueCard(Boards.Board board, Plays.GroupClue clue, Boards.Tile tile, SpoonedPanel.View view)
	{
		JLabel rolls = null;

		if (clue.dice > 0)
		{
			rolls = createLabel("Rolls", PanelPaint.NORMAL, Brand.GOLD);
			rolls.setIcon(Dice.smallIcon(clue.dice));
			rolls.setHorizontalTextPosition(SwingConstants.LEFT);
		}

		JPanel card = createCard();
		card.add(TileCards.buildHeader(cards.buildPicture(tile.picture, GroupClues.tintOf(clue), GroupClues.edgeOf(clue),
			GroupClues.fillOf(clue), false), rolls, tile.name, tile.rule));
		card.add(PanelPaint.progressBar(tile.fraction, tile.isComplete()));

		String progress = TileCards.progressText(tile);
		String hunters = TileCards.formatHunters(tile, view.getPairedTo(), "this");
		card.add(createWrappedLabel(hunters == null ? progress : progress + " · " + hunters, MUTED));

		if (tile.waiting > 0 && !tile.isComplete())
		{
			card.add(TileCards.buildPendingClaims(tile.waiting));
		}

		cards.addClaim(card, board, tile, view.getNow());

		if (clue.isOpen())
		{
			cards.addLinks(card, board, tile, view.getPins());
			cards.addHunting(card, board, tile, "clue");
		}
		else
		{
			card.add(createLinkRow(cards.buildOpenLink(board, tile)));
		}

		return card;
	}

	private JComponent buildClueCard(Boards.Board board, Plays.Square square, Boards.Tile tile, SpoonedPanel.View view)
	{
		Plays.Trail trail = board.trail;
		boolean current = square.isCurrent();
		Color edge = square.isDone() ? PanelPaint.GREEN_EDGE : current ? Brand.GOLD : PanelPaint.EDGE;
		JPanel card = createCard();
		card.add(cards.buildHeader(tile.picture, TrailPath.tintOf(square), edge, current ? trail.eyebrow : square.eyebrow,
			tile.name, tile.rule));
		card.add(PanelPaint.progressBar(tile.fraction, tile.isComplete()));
		card.add(createSplitRow(createLabel(TileCards.progressText(tile), PanelPaint.SMALL, MUTED),
			createLabel(current ? trail.next : null, PanelPaint.SMALL, MUTED)));

		if (tile.waiting > 0 && !tile.isComplete())
		{
			card.add(TileCards.buildPendingClaims(tile.waiting));
		}

		cards.addClaim(card, board, tile, view.getNow());

		if (current)
		{
			cards.addFollowLinks(card, board, cards.buildOpenLink(board, tile), view.getPins());
		}
		else
		{
			card.add(createLinkRow(cards.buildOpenLink(board, tile)));
		}

		return card;
	}

	// The routes are only shown here. One is picked on the website, because the pick is final.
	private JComponent buildForkCard(Boards.Board board, SpoonedPanel.View view)
	{
		JPanel card = createCard();
		card.add(createLabel(board.trail.eyebrow, PanelPaint.SMALL, Brand.GOLD));
		card.add(createLabel("The trail forks here", PanelPaint.BOLD, Color.WHITE));
		card.add(createWrappedLabel("Your team picks one route, and the pick is final.", MUTED));

		for (Plays.Route route : board.trail.fork)
		{
			card.add(PanelPaint.canvas(PanelPaint.CARD_WIDTH, ROUTE_HEIGHT, g ->
			{
				int width = PanelPaint.CARD_WIDTH - 16;
				PanelPaint.box(g, 0, 0, PanelPaint.CARD_WIDTH, ROUTE_HEIGHT, PanelPaint.GOLD_FILL, Brand.GOLD);
				PanelPaint.text(g, PanelPaint.SMALL, Color.WHITE, PanelPaint.fit(g, PanelPaint.SMALL, route.name, width), 8, 14);
				PanelPaint.text(g, PanelPaint.SMALL, MUTED, PanelPaint.fit(g, PanelPaint.SMALL, route.text, width), 8, 28);
			}));
		}

		card.add(createLinkRow(createLink("Pick a route on the website", () -> actions.openBoard(board))));
		return card;
	}

	private JComponent buildFinishedCard(Boards.Board board)
	{
		JPanel card = createCard();
		card.add(cards.buildHeader(CASKET, Brand.GOLD, Brand.GOLD, board.trail.eyebrow, "The casket", board.trail.finished));
		card.add(createLinkRow(cards.buildOpenLink(board)));
		return card;
	}

	private JComponent buildRollCard(Plays.Roll roll)
	{
		JPanel card = createCard();
		card.add(createSplitRow(createLabel("Your next roll", PanelPaint.SMALL, Color.WHITE),
			createLabel(roll.last, PanelPaint.SMALL, MUTED)));

		if (!roll.faces().isEmpty())
		{
			int rows = (roll.faces().size() + FACES_ACROSS - 1) / FACES_ACROSS;
			card.add(PanelPaint.canvas(PanelPaint.CARD_WIDTH, rows * (FACE_HEIGHT + FACE_GAP) - FACE_GAP,
				g -> paintFaces(g, roll.faces())));
		}

		if (roll.note != null)
		{
			card.add(createWrappedLabel(roll.note, MUTED));
		}

		return card;
	}

	// Each roll as a die, and the square it lands on. An arrow says that a ladder or a trapdoor takes it there,
	// and one that reaches the next group or the casket is gold.
	private void paintFaces(Graphics2D g, List<Plays.Face> faces)
	{
		for (int i = 0; i < faces.size(); i++)
		{
			Plays.Face face = faces.get(i);
			int x = i % FACES_ACROSS * (FACE_WIDTH + FACE_GAP);
			int y = i / FACES_ACROSS * (FACE_HEIGHT + FACE_GAP);
			boolean finish = face.to == null;
			boolean gold = finish || "group".equals(face.kind);
			boolean up = "up".equals(face.kind);
			boolean down = "down".equals(face.kind);
			PanelPaint.box(g, x, y, FACE_WIDTH, FACE_HEIGHT, gold ? PanelPaint.GOLD_FILL : PanelPaint.SUNK,
				gold ? Brand.GOLD : PanelPaint.EDGE);
			Dice.paint(g, face.roll, x + (FACE_WIDTH - Dice.SIZE) / 2, y + 6, Dice.SIZE, gold ? Brand.GOLD : Brand.INK);

			if (finish)
			{
				PanelPaint.picture(g, pictures.get(CASKET, Brand.GOLD), x + 2, y + 26, FACE_WIDTH - 4, 20);
				continue;
			}

			String to = String.valueOf(face.to);
			int arrow = up || down ? 9 : 0;
			Font font = gold ? PanelPaint.NORMAL : PanelPaint.SMALL;
			int textX = x + (FACE_WIDTH - PanelPaint.widthOf(g, font, to) - arrow) / 2 + arrow;
			PanelPaint.text(g, font, gold ? Brand.GOLD : up ? Brand.SUCCESS : down ? PanelPaint.TAN : MUTED, to, textX, y + 41);

			if (up || down)
			{
				PanelPaint.arrow(g, textX - arrow, y + 35, up);
			}
		}
	}
}

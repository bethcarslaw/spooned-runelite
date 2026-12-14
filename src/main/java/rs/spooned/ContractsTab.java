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
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import static rs.spooned.PanelComponents.MUTED;
import static rs.spooned.PanelComponents.addClickListener;
import static rs.spooned.PanelComponents.createCard;
import static rs.spooned.PanelComponents.createColumn;
import static rs.spooned.PanelComponents.createHeading;
import static rs.spooned.PanelComponents.createLabel;
import static rs.spooned.PanelComponents.createLink;
import static rs.spooned.PanelComponents.createNote;
import static rs.spooned.PanelComponents.createSplitRow;
import static rs.spooned.PanelComponents.createWrappedLabel;

/**
 * The first tab of a Contracts event: a card for each open contract, the one
 * that closes first at the top, then when the next one opens, and a mark for
 * every contract in the event. Clicking a contract opens its card further.
 */
class ContractsTab
{
	private static final int PLACES_HEIGHT = 18;
	private static final int NEXT_HEIGHT = 42;
	private static final int MARKS_HEIGHT = 16;

	private static final Color MISSED = PanelPaint.TRACK.brighter();
	private static final Color TO_COME = new Color(0x55, 0x55, 0x55);

	private final SpoonedPanel.Actions actions;
	private final TileCards cards;
	private final Runnable rebuildPanel;
	private final Opened opened = new Opened();

	ContractsTab(SpoonedPanel.Actions actions, TileCards cards, Runnable rebuildPanel)
	{
		this.actions = actions;
		this.cards = cards;
		this.rebuildPanel = rebuildPanel;
	}

	void addTo(JPanel panel, Boards.Board board, SpoonedPanel.View view)
	{
		Plays.Contracts contracts = board.contracts;

		if (contracts.open().isEmpty())
		{
			panel.add(createNote("No contracts are open."));
		}
		else
		{
			panel.add(createHeading("Open now", buildPinLink(board, view.getPins())));
		}

		for (Plays.Contract contract : contracts.open())
		{
			Boards.Tile tile = board.tileAt(contract.tile);

			if (tile != null)
			{
				panel.add(buildContract(board, contract, tile, view));
				cards.addSessions(panel, board, tile, view);
			}
		}

		if (contracts.next != null)
		{
			panel.add(PanelPaint.canvas(PanelPaint.WIDTH, NEXT_HEIGHT, g -> paintNext(g, contracts.next)));
		}

		JPanel every = createCard();
		every.add(createSplitRow(createLabel("Every contract", PanelPaint.SMALL, Color.WHITE),
			createLabel(contracts.counts, PanelPaint.SMALL, MUTED)));
		every.add(PanelPaint.canvas(PanelPaint.CARD_WIDTH, MARKS_HEIGHT, g -> paintMarks(g, contracts.all())));
		panel.add(every);
	}

	// Pins every open contract, or as many as fit: the ones that close first
	private JLabel buildPinLink(Boards.Board board, Pins pins)
	{
		List<Boards.Tile> first = new ArrayList<>();

		for (Plays.Contract contract : board.contracts.open())
		{
			Boards.Tile tile = board.tileAt(contract.tile);

			if (tile != null && first.size() < Pins.MAX_PER_BINGO)
			{
				first.add(tile);
			}
		}

		if (first.stream().allMatch(tile -> pins.has(BingoTabs.bingoId(board), tile.id)))
		{
			return createLink("Unpin all", () -> actions.setPins(board, Collections.emptyList()));
		}

		int open = board.contracts.open().size();
		String link = open > first.size() ? "Pin the first " + first.size() : open == 1 ? "Pin on screen" : "Pin all " + open;
		return createLink(link, () -> actions.setPins(board, first));
	}

	private JComponent buildContract(Boards.Board board, Plays.Contract contract, Boards.Tile tile, SpoonedPanel.View view)
	{
		boolean waiting = tile.waiting > 0 && !contract.finished;
		Color color = contract.finished ? Brand.SUCCESS : waiting ? Brand.REVIEW : Brand.GOLD;

		JPanel words = createColumn(4);
		JComponent title = createSplitRow(createLabel(tile.name, PanelPaint.BOLD, Color.WHITE),
			createLabel(contract.worth, PanelPaint.SMALL, contract.finished ? Brand.SUCCESS : Brand.GOLD));
		title.setBorder(new EmptyBorder(0, 0, 1, 0));
		words.add(title);
		words.add(createLabel("Closes in " + contract.left, PanelPaint.SMALL, MUTED));
		words.add(PanelPaint.bar(TileCards.WORDS_WIDTH, 3, contract.share, MUTED));

		JPanel card = createCard();
		card.add(TileCards.buildHeader(
			cards.buildPicture(tile.picture, color, contract.finished ? PanelPaint.GREEN_EDGE : color, waiting), words));
		card.add(PanelPaint.canvas(PanelPaint.CARD_WIDTH, PLACES_HEIGHT, g -> paintPlaces(g, contract)));

		if (waiting)
		{
			card.add(TileCards.buildPendingClaims(tile.waiting));
		}

		if (opened.get(board, 0) == contract.tile)
		{
			addDetails(card, board, tile, view);
		}

		addClickListener(card, card, () ->
		{
			opened.toggle(board, contract.tile, 0);
			rebuildPanel.run();
		});
		return card;
	}

	private void addDetails(JPanel card, Boards.Board board, Boards.Tile tile, SpoonedPanel.View view)
	{
		boolean named = tile.rule == null || tile.rule.isEmpty() || tile.rule.equals(tile.name);
		String progress = TileCards.progressText(tile);
		card.add(PanelPaint.divider());
		card.add(createWrappedLabel(named ? progress : tile.rule + " · " + progress, MUTED));

		String hunters = TileCards.formatHunters(tile, view.getPairedTo(), "this contract");

		if (hunters != null)
		{
			card.add(createWrappedLabel(hunters, MUTED));
		}

		cards.addClaim(card, board, tile, view.getNow());
		cards.addLinks(card, board, tile, view.getPins());
		cards.addHunting(card, board, tile, "contract");
	}

	// The places that pay a bonus: who has each, and in gold the one the team would get now
	private static void paintPlaces(Graphics2D g, Plays.Contract contract)
	{
		if (contract.places().isEmpty())
		{
			PanelPaint.text(g, PanelPaint.SMALL, MUTED, contract.note == null ? "" : contract.note, 0, 14);
			return;
		}

		int x = 0;

		for (Plays.ContractPlace place : contract.places())
		{
			boolean taken = place.color != null;
			String text = taken ? PanelPaint.fit(g, PanelPaint.SMALL, place.text, 70) : place.text;
			int width = PanelPaint.widthOf(g, PanelPaint.SMALL, text) + (taken ? 24 : 12);
			PanelPaint.box(g, x, 0, width, PLACES_HEIGHT, place.next ? PanelPaint.GOLD_FILL : PanelPaint.SUNK,
				place.next ? Brand.GOLD : PanelPaint.EDGE);

			if (taken)
			{
				g.setColor(PanelPaint.teamColor(place.color));
				g.fillRect(x + 6, 5, 8, 8);
			}

			PanelPaint.text(g, PanelPaint.SMALL, place.next ? Brand.GOLD : MUTED, text, x + (taken ? 18 : 6), 14);
			x += width + 4;
		}
	}

	private static void paintNext(Graphics2D g, Plays.Next next)
	{
		g.setColor(PanelPaint.CARD);
		g.fillRect(0, 0, PanelPaint.WIDTH, NEXT_HEIGHT);
		PanelPaint.hatch(g, 8, 6, 44, 30);
		g.setColor(PanelPaint.EDGE);
		g.drawRect(8, 6, 43, 29);
		PanelPaint.hidden(g, 8, 6, 44, 30);

		int width = PanelPaint.WIDTH - 60 - 8;
		PanelPaint.text(g, PanelPaint.SMALL, Color.WHITE, PanelPaint.fit(g, PanelPaint.SMALL, next.title, width), 60,
			next.text == null ? 25 : 18);

		if (next.text != null)
		{
			PanelPaint.text(g, PanelPaint.SMALL, MUTED, PanelPaint.fit(g, PanelPaint.SMALL, next.text, width), 60, 32);
		}
	}

	// A box for each contract, spread over the width of the card: filled once it has opened, green if the team finished it
	private static void paintMarks(Graphics2D g, List<String> all)
	{
		for (int i = 0; i < all.size(); i++)
		{
			int x = markX(i, all.size());
			int width = markX(i + 1, all.size()) - x - 2;

			if ("to_come".equals(all.get(i)))
			{
				g.setColor(TO_COME);
				g.drawRect(x, 1, width - 1, 13);
				continue;
			}

			g.setColor(markColor(all.get(i)));
			g.fillRect(x, 1, width, 14);
		}
	}

	private static int markX(int i, int count)
	{
		return (int) Math.round(i * (PanelPaint.CARD_WIDTH + 2) / (double) count);
	}

	private static Color markColor(String contract)
	{
		switch (contract)
		{
			case "finished":
				return PanelPaint.GREEN_EDGE;
			case "open_finished":
				return Brand.SUCCESS;
			case "open":
				return Brand.GOLD;
			default:
				return MISSED;
		}
	}
}

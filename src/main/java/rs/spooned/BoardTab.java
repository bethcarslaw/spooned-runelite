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
import java.awt.GridLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import static rs.spooned.PanelComponents.MUTED;
import static rs.spooned.PanelComponents.addClickListener;
import static rs.spooned.PanelComponents.createCard;
import static rs.spooned.PanelComponents.createLabel;
import static rs.spooned.PanelComponents.createLinkRow;
import static rs.spooned.PanelComponents.createNote;
import static rs.spooned.PanelComponents.createSplitRow;
import static rs.spooned.PanelComponents.createWrappedLabel;

/**
 * The first tab of a bingo and of a Broadside: the team's board as a
 * {@link BoardGrid} with a card for the selected tile, or as a list of the
 * tiles still to do. On a Broadside, also every team's {@link WatersMap}. A
 * board with more than {@link BoardGrid#MAX_COLUMNS} columns is only shown as
 * the list.
 */
class BoardTab
{
	private enum Showing
	{
		GRID,
		WATERS,
		TODO
	}

	private final SpoonedPanel.Actions actions;
	private final Pictures pictures;
	private final TileCards cards;
	private final Runnable rebuildPanel;

	// The selected tile's position, by bingo id
	private final Map<String, Integer> selectedTiles = new HashMap<>();
	private Showing showing = Showing.GRID;

	/**
	 * @param rebuildPanel rebuilds the side panel, run when the player changes what the tab shows
	 */
	BoardTab(SpoonedPanel.Actions actions, Pictures pictures, TileCards cards, Runnable rebuildPanel)
	{
		this.actions = actions;
		this.pictures = pictures;
		this.cards = cards;
		this.rebuildPanel = rebuildPanel;
	}

	void addTo(JPanel panel, Boards.Board board, SpoonedPanel.View view)
	{
		if (board.columns <= 0 || board.columns > BoardGrid.MAX_COLUMNS)
		{
			panel.add(buildTodoList(board, view));
			return;
		}

		// The player may have left another event on its waters
		Showing shown = showing == Showing.WATERS && board.broadside == null ? Showing.GRID : showing;
		panel.add(buildToggle(board, shown));

		switch (shown)
		{
			case GRID:
				addGrid(panel, board, view);
				break;
			case WATERS:
				panel.add(new WatersMap(board.broadside.waters(), board.columns));
				break;
			case TODO:
				panel.add(buildTodoList(board, view));
				break;
		}
	}

	private JComponent buildToggle(Boards.Board board, Showing shown)
	{
		JPanel toggle = new JPanel(new GridLayout(1, 0, 2, 0));
		toggle.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		toggle.setBorder(new EmptyBorder(2, 2, 2, 2));
		int todo = board.todo().size();

		if (board.broadside == null)
		{
			toggle.add(buildToggleOption("Grid", Showing.GRID, shown));
			toggle.add(buildToggleOption("Still to do · " + todo, Showing.TODO, shown));
		}
		else
		{
			toggle.add(buildToggleOption("Board", Showing.GRID, shown));
			toggle.add(buildToggleOption("Waters", Showing.WATERS, shown));
			toggle.add(buildToggleOption("To do · " + todo, Showing.TODO, shown));
		}

		return toggle;
	}

	private JComponent buildToggleOption(String text, Showing option, Showing shown)
	{
		boolean selected = option == shown;
		JLabel label = createLabel(text, PanelPaint.SMALL, selected ? Color.WHITE : MUTED);
		label.setHorizontalAlignment(SwingConstants.CENTER);
		label.setOpaque(true);
		label.setBackground(selected ? ColorScheme.MEDIUM_GRAY_COLOR : ColorScheme.DARKER_GRAY_COLOR);
		label.setBorder(new EmptyBorder(3, 0, 3, 0));
		addClickListener(label, null, () ->
		{
			showing = option;
			rebuildPanel.run();
		});
		return label;
	}

	private void addGrid(JPanel panel, Boards.Board board, SpoonedPanel.View view)
	{
		String bingoId = BingoTabs.bingoId(board);
		int position = selectedTiles.getOrDefault(bingoId, 0);
		Boards.Tile selected = board.tileAt(position);

		panel.add(new BoardGrid(board, position, tile -> view.getPins().has(bingoId, tile.id), pictures,
			clicked ->
			{
				selectedTiles.put(bingoId, clicked);
				rebuildPanel.run();
			},
			() ->
			{
				if (selected != null)
				{
					actions.openTile(board, selected);
				}
			}));

		if (selected == null)
		{
			panel.add(createNote("Click a tile to see its requirements. Double-click a tile to open it on the website."));
			return;
		}

		panel.add(selected.lock == null ? buildTileCard(board, selected, view) : buildLockedCard(board, selected));
		cards.addSessions(panel, board, selected, view);
	}

	private JComponent buildTileCard(Boards.Board board, Boards.Tile tile, SpoonedPanel.View view)
	{
		boolean broadside = board.broadside != null;
		boolean complete = tile.isComplete();
		JPanel card = createCard();
		card.add(cards.buildHeader(tile.picture, complete ? Brand.SUCCESS : Pictures.SAGE,
			complete && broadside ? PanelPaint.GREEN_EDGE : PanelPaint.EDGE, join(tile.square, tile.points), tile.name, tile.rule));
		card.add(PanelPaint.progressBar(tile.fraction, complete));
		JLabel progress = createLabel(TileCards.progressText(tile), PanelPaint.SMALL, MUTED);
		card.add(tile.waiting > 0 && !complete
			? createSplitRow(progress, TileCards.buildPendingClaims(tile.waiting))
			: progress);

		if (tile.shot != null)
		{
			card.add(createWrappedLabel(tile.shot.text, Brand.GOLD));
		}
		else if (broadside && !complete)
		{
			card.add(createWrappedLabel(board.broadside.fires, MUTED));
		}

		if (tile.mark != null)
		{
			card.add(createWrappedLabel(tile.mark.text, markColor(tile.mark)));
		}

		String hunters = TileCards.formatHunters(tile, view.getPairedTo(), "this tile");

		if (hunters != null)
		{
			card.add(createWrappedLabel(hunters, MUTED));
		}

		cards.addClaim(card, board, tile, view.getNow());
		cards.addLinks(card, board, tile, view.getPins());
		cards.addHunting(card, board, tile, "tile");
		return card;
	}

	private JComponent buildLockedCard(Boards.Board board, Boards.Tile tile)
	{
		JPanel card = createCard();
		card.add(cards.buildHeader(tile.picture, Pictures.DIM, PanelPaint.EDGE, join("Locked", tile.points), tile.name, tile.rule));
		card.add(PanelPaint.divider());
		card.add(createWrappedLabel(tile.lock.text, Color.WHITE));
		card.add(createWrappedLabel(tile.lock.note, MUTED));
		card.add(createLinkRow(cards.buildOpenLink(board, tile)));
		return card;
	}

	private JComponent buildTodoList(Boards.Board board, SpoonedPanel.View view)
	{
		// Sorted by the server, nearest to complete first
		List<Integer> todo = board.todo();

		if (todo.isEmpty())
		{
			return createNote("Every tile is complete.");
		}

		JPanel list = new JPanel(new DynamicGridLayout(0, 1, 0, 4));
		list.setOpaque(false);

		for (int position : todo)
		{
			Boards.Tile tile = board.tileAt(position);

			if (tile != null)
			{
				list.add(buildTodoRow(board, tile, view));
			}
		}

		return list;
	}

	private JComponent buildTodoRow(Boards.Board board, Boards.Tile tile, SpoonedPanel.View view)
	{
		boolean locked = tile.lock != null;
		JPanel row = new JPanel(new DynamicGridLayout(0, 1, 0, 4));
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		row.setBorder(new EmptyBorder(6, 8, 6, 8));
		row.add(createSplitRow(createLabel(tile.name, PanelPaint.SMALL, Color.WHITE),
			createLabel(join(locked ? "Locked" : tile.progress, tile.points), PanelPaint.SMALL, MUTED)));
		row.add(PanelPaint.progressBar(tile.fraction, false));

		// A rule that only repeats the name is left out, as on the tile's card
		String rule = tile.name.equals(tile.rule) ? null : tile.rule;
		String detail = join(locked ? tile.lock.text : rule, TileCards.formatHunters(tile, view.getPairedTo(), "this tile"));

		if (!detail.isEmpty())
		{
			row.add(createWrappedLabel(detail, MUTED));
		}

		if (tile.waiting > 0)
		{
			row.add(TileCards.buildPendingClaims(tile.waiting));
		}

		if (tile.mark != null)
		{
			row.add(createWrappedLabel(tile.mark.text, markColor(tile.mark)));
		}

		if (view.getPins().has(BingoTabs.bingoId(board), tile.id))
		{
			row.add(createLabel("Pinned on screen", PanelPaint.SMALL, Brand.GOLD));
		}

		row.setToolTipText("Open " + tile.name + " on the website");
		addClickListener(row, row, () -> actions.openTile(board, tile));
		return row;
	}

	// The two with a dot between them, or the one there is
	private static String join(String first, String second)
	{
		if (first == null || first.isEmpty())
		{
			return second == null ? "" : second;
		}

		return second == null || second.isEmpty() ? first : first + " · " + second;
	}

	// The colours the website gives the same lines: green for a place that
	// paid, a tan for degrading, yellow for what is still to win or to land
	private static Color markColor(Boards.Mark mark)
	{
		switch (mark.kind)
		{
			case "placed":
				return Brand.SUCCESS;
			case "degrading":
				return PanelPaint.TAN;
			case "open":
			case "star":
			case "landing":
				return Brand.GOLD;
			default:
				return MUTED;
		}
	}
}

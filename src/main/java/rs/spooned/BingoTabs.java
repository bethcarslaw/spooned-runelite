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
import java.awt.GridLayout;
import java.time.Instant;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import lombok.RequiredArgsConstructor;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import static rs.spooned.PanelComponents.MUTED;
import static rs.spooned.PanelComponents.addClickListener;
import static rs.spooned.PanelComponents.createCard;
import static rs.spooned.PanelComponents.createLabel;
import static rs.spooned.PanelComponents.createSplitRow;
import static rs.spooned.PanelComponents.createTeamLabel;
import static rs.spooned.PanelComponents.createWrappedLabel;

/**
 * The part of the side panel for the bingo being played: the team's card,
 * the random event while one runs, then a tab for how its event type is played, and the Standings and Claims
 * tabs, with a picker above them when the character plays in several bingos at
 * once. It and its tabs add their rows straight to the side panel, so that all
 * rows share the panel's one column.
 */
class BingoTabs
{
	@RequiredArgsConstructor
	private enum Tab
	{
		// Named after the event type instead, where it is not played on a board
		PLAY("Board"),
		STANDINGS("Standings"),
		CLAIMS("Claims");

		private final String title;
	}

	private final Runnable rebuildPanel;
	private final RandomEventBox randomEventBox;
	private final BoardTab boardTab;
	private final BountiesTab bountiesTab;
	private final WeekTab weekTab;
	private final ContractsTab contractsTab;
	private final TrailTab trailTab;
	private final StandingsTab standingsTab;
	private final ClaimsTab claimsTab;

	private Tab selectedTab = Tab.PLAY;
	// Null selects the first board
	private String selectedBingoId;
	// Decisions made after this are counted on the Claims tab's badge
	private Instant claimsViewedAt = Instant.now();

	/**
	 * @param rebuildPanel rebuilds the side panel, run when the player selects a bingo, a tab or a tile
	 */
	BingoTabs(SpoonedPanel.Actions actions, Pictures pictures, Runnable rebuildPanel)
	{
		this.rebuildPanel = rebuildPanel;
		TileCards cards = new TileCards(actions, pictures);
		randomEventBox = new RandomEventBox(actions, pictures);
		boardTab = new BoardTab(actions, pictures, cards, rebuildPanel);
		bountiesTab = new BountiesTab(actions, pictures, cards, rebuildPanel);
		weekTab = new WeekTab(cards);
		contractsTab = new ContractsTab(actions, cards, rebuildPanel);
		trailTab = new TrailTab(actions, pictures, cards, rebuildPanel);
		standingsTab = new StandingsTab();
		claimsTab = new ClaimsTab(actions);
	}

	/**
	 * The id of a board's bingo, or an empty string when the server sent none,
	 * so that it can always be used as a map key.
	 */
	static String bingoId(Boards.Board board)
	{
		return board.bingo == null || board.bingo.id == null ? "" : board.bingo.id;
	}

	/**
	 * @param view a view with at least one board
	 */
	void addTo(JPanel panel, SpoonedPanel.View view)
	{
		List<Boards.Board> boards = view.getBoards();
		Boards.Board board = selectedBoard(boards);

		// The panel is also rebuilt while hidden, which must not count as having viewed the claims
		if (selectedTab == Tab.CLAIMS && panel.isShowing())
		{
			claimsViewedAt = Instant.now();
		}

		if (boards.size() > 1)
		{
			panel.add(buildBingoPicker(boards, board));
		}

		panel.add(buildTeamCard(board));
		randomEventBox.addTo(panel, board, view.getPins(), view.getNow());
		panel.add(buildTabStrip(board));

		switch (selectedTab)
		{
			case PLAY:
				addPlayTab(panel, board, view);
				break;
			case STANDINGS:
				standingsTab.addTo(panel, board);
				break;
			case CLAIMS:
				claimsTab.addTo(panel, board, view.getSent(), view.getNow());
				break;
		}
	}

	/** Moves the panel's clock on, between rebuilds. */
	void tick(Instant now)
	{
		randomEventBox.tick(now);
	}

	private void addPlayTab(JPanel panel, Boards.Board board, SpoonedPanel.View view)
	{
		if (board.bounties != null)
		{
			bountiesTab.addTo(panel, board, view);
		}
		else if (board.week != null)
		{
			weekTab.addTo(panel, board, view);
		}
		else if (board.contracts != null)
		{
			contractsTab.addTo(panel, board, view);
		}
		else if (board.trail != null)
		{
			trailTab.addTo(panel, board, view);
		}
		else
		{
			boardTab.addTo(panel, board, view);
		}
	}

	private static String titleOf(Tab tab, Boards.Board board)
	{
		if (tab != Tab.PLAY)
		{
			return tab.title;
		}

		return board.bounties != null ? "Bounties"
			: board.week != null ? "Week"
			: board.contracts != null ? "Contracts"
			: board.trail != null ? "Trail"
			: tab.title;
	}

	private Boards.Board selectedBoard(List<Boards.Board> boards)
	{
		for (Boards.Board board : boards)
		{
			if (bingoId(board).equals(selectedBingoId))
			{
				return board;
			}
		}

		return boards.get(0);
	}

	private JComponent buildBingoPicker(List<Boards.Board> boards, Boards.Board current)
	{
		JComboBox<String> picker = new JComboBox<>();

		for (Boards.Board board : boards)
		{
			picker.addItem(board.bingo == null || board.bingo.name == null ? "An event" : board.bingo.name);
		}

		// Bingo names come from the server, so the cells must not render them as HTML
		picker.setRenderer(new DefaultListCellRenderer()
		{
			@Override
			public Component getListCellRendererComponent(JList<?> list, Object value, int index,
				boolean isSelected, boolean cellHasFocus)
			{
				JLabel cell = (JLabel) super.getListCellRendererComponent(list, "", index, isSelected, cellHasFocus);
				cell.putClientProperty("html.disable", Boolean.TRUE);
				cell.setText(String.valueOf(value));
				return cell;
			}
		});
		picker.setSelectedIndex(boards.indexOf(current));
		picker.addActionListener(e ->
		{
			int index = picker.getSelectedIndex();

			if (index >= 0 && index < boards.size())
			{
				selectedBingoId = bingoId(boards.get(index));
				rebuildPanel.run();
			}
		});
		return picker;
	}

	private static JComponent buildTeamCard(Boards.Board board)
	{
		JPanel card = createCard();
		JLabel name = createTeamLabel(board.team, "Your team", FontManager.getRunescapeBoldFont());

		if (board.standing == null)
		{
			card.add(name);
			return card;
		}

		card.add(createSplitRow(name, createLabel(board.standing.rank, FontManager.getRunescapeBoldFont(), Brand.GOLD)));
		card.add(createWrappedLabel(board.standing.line, MUTED));
		return card;
	}

	private JComponent buildTabStrip(Boards.Board board)
	{
		JPanel strip = new JPanel(new GridLayout(1, Tab.values().length));
		strip.setOpaque(false);
		strip.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, ColorScheme.MEDIUM_GRAY_COLOR));
		int unseen = ClaimsTab.countUnseenDecisions(board.claims(), claimsViewedAt);

		for (Tab tab : Tab.values())
		{
			boolean selected = tab == selectedTab;
			JLabel label = createLabel(titleOf(tab, board), FontManager.getRunescapeFont(), selected ? Color.WHITE : MUTED);
			label.setHorizontalAlignment(SwingConstants.CENTER);
			label.setBorder(selected
				? BorderFactory.createCompoundBorder(
					BorderFactory.createMatteBorder(0, 0, 2, 0, Brand.GOLD),
					new EmptyBorder(5, 0, 3, 0))
				: new EmptyBorder(5, 0, 5, 0));

			if (tab == Tab.CLAIMS && unseen > 0)
			{
				label.setIcon(PanelIcons.badge(unseen));
				label.setHorizontalTextPosition(SwingConstants.LEADING);
				label.setToolTipText(unseen == 1 ? "1 new decision on your claims" : unseen + " new decisions on your claims");
			}

			addClickListener(label, null, () -> selectTab(tab, board));
			strip.add(label);
		}

		return strip;
	}

	private void selectTab(Tab tab, Boards.Board board)
	{
		selectedTab = tab;
		rebuildPanel.run();
	}
}

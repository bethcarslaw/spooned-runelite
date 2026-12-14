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
import javax.swing.JPanel;
import static rs.spooned.PanelComponents.MUTED;
import static rs.spooned.PanelComponents.createCard;
import static rs.spooned.PanelComponents.createHeading;
import static rs.spooned.PanelComponents.createLabel;
import static rs.spooned.PanelComponents.createWrappedLabel;

/**
 * The first tab of a Skill or Boss of the Week: the player's gain, their
 * place and who to pass next, then the race as a bar for each player, and for
 * each team in an event with teams.
 */
class WeekTab
{
	private static final Font BIG = PanelPaint.BOLD.deriveFont(32f);
	private static final int FIGURES_HEIGHT = 47;
	private static final int ROW_HEIGHT = 26;

	// Where a race row's colour starts, and its name
	private static final int COLOR_X = 25;
	private static final int NAME_X = 39;
	private static final int PAD = 8;

	private final TileCards cards;

	WeekTab(TileCards cards)
	{
		this.cards = cards;
	}

	void addTo(JPanel panel, Boards.Board board, SpoonedPanel.View view)
	{
		Plays.Week week = board.week;
		panel.add(buildCard(board, week, view));

		// A week is one tile, so its sessions belong under the card
		Boards.Tile tile = board.tileAt(1);

		if (tile != null)
		{
			cards.addSessions(panel, board, tile, view);
		}

		if (week.teams != null)
		{
			panel.add(createHeading("Teams", createLabel(week.decider, PanelPaint.SMALL, MUTED)));
			panel.add(buildRace(week.teams));
		}

		if (!week.players().isEmpty())
		{
			panel.add(createHeading(week.race, createLabel(week.scale, PanelPaint.SMALL, MUTED)));
			panel.add(buildRace(week.players()));
		}
	}

	private JComponent buildCard(Boards.Board board, Plays.Week week, SpoonedPanel.View view)
	{
		JPanel card = createCard();
		card.add(cards.buildHeader(week.picture, Brand.GOLD, PanelPaint.EDGE, week.eyebrow, week.name, null));

		if (week.gain != null)
		{
			card.add(PanelPaint.canvas(PanelPaint.CARD_WIDTH, FIGURES_HEIGHT, g -> paintFigures(g, week)));
			card.add(PanelPaint.divider());
		}

		if (week.chase != null)
		{
			card.add(createLabel(week.chase, PanelPaint.SMALL, Color.WHITE));
			card.add(PanelPaint.progressBar(week.chaseShare, false));
		}

		card.add(createWrappedLabel(week.read, MUTED));
		cards.addFollowLinks(card, board, cards.buildOpenLink(board), view.getPins());
		return card;
	}

	private static void paintFigures(Graphics2D g, Plays.Week week)
	{
		PanelPaint.shadowed(g, BIG, Brand.GOLD, week.gain, 0, 30);
		PanelPaint.text(g, PanelPaint.SMALL, MUTED, week.unit, 1, 44);

		if (week.place != null)
		{
			int right = PanelPaint.CARD_WIDTH;
			PanelPaint.shadowed(g, BIG, Color.WHITE, week.place, right - 2 - PanelPaint.widthOf(g, BIG, week.place), 30);
			PanelPaint.text(g, PanelPaint.SMALL, MUTED, week.of, right - PanelPaint.widthOf(g, PanelPaint.SMALL, week.of), 44);
		}
	}

	private static JComponent buildRace(List<Plays.RaceRow> rows)
	{
		int height = rows.size() * ROW_HEIGHT + 4;
		return PanelPaint.canvas(PanelPaint.WIDTH, height, g ->
		{
			g.setColor(PanelPaint.CARD);
			g.fillRect(0, 0, PanelPaint.WIDTH, height);

			for (int i = 0; i < rows.size(); i++)
			{
				paintRow(g, rows.get(i), 2 + i * ROW_HEIGHT);
			}
		});
	}

	private static void paintRow(Graphics2D g, Plays.RaceRow row, int y)
	{
		Color color = PanelPaint.teamColor(row.color);
		int right = PanelPaint.WIDTH - PAD;
		int amountX = right - PanelPaint.widthOf(g, PanelPaint.SMALL, row.amount);

		if (row.yours)
		{
			PanelPaint.box(g, 0, y, PanelPaint.WIDTH, ROW_HEIGHT, PanelPaint.GOLD_FILL, Brand.GOLD);
		}

		PanelPaint.text(g, PanelPaint.SMALL, row.yours || "1".equals(row.place) ? Brand.GOLD : MUTED, row.place, PAD, y + 14);
		g.setColor(color);
		g.fillRect(COLOR_X, y + 6, 8, 8);
		PanelPaint.text(g, PanelPaint.SMALL, Color.WHITE, PanelPaint.fit(g, PanelPaint.SMALL, row.name, amountX - 6 - NAME_X),
			NAME_X, y + 14);
		PanelPaint.text(g, PanelPaint.SMALL, row.yours ? Brand.GOLD : Color.WHITE, row.amount, amountX, y + 14);
		g.setColor(PanelPaint.TRACK);
		g.fillRect(COLOR_X, y + 19, right - COLOR_X, 3);
		g.setColor(color);
		g.fillRect(COLOR_X, y + 19, PanelPaint.shareOf(right - COLOR_X, row.share), 3);
	}
}

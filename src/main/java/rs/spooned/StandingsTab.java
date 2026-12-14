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
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;
import static rs.spooned.PanelComponents.MUTED;
import static rs.spooned.PanelComponents.createCard;
import static rs.spooned.PanelComponents.createColumn;
import static rs.spooned.PanelComponents.createLabel;
import static rs.spooned.PanelComponents.createTeamLabel;
import static rs.spooned.PanelComponents.createWrappedLabel;

/**
 * The Standings tab: every team by place with the player's own outlined, then
 * the bingo's records. Beside each place, the places the team moved since
 * yesterday, as the site and the Discord standings count them. Under a team's
 * name, in some event types, what it is on or has done.
 */
class StandingsTab
{
	// Fits a two-digit place and its arrow with a count, so the team names line up
	private static final int PLACE_WIDTH = 40;
	// Leaves more room for the lines under the names, where there are any
	private static final int NARROW_PLACE_WIDTH = 32;

	private static final Icon UP_ICON = PanelIcons.upArrow(Brand.SUCCESS);
	private static final Icon DOWN_ICON = PanelIcons.downArrow(Brand.DESTRUCTIVE);
	private static final Icon UNCHANGED_ICON = PanelIcons.dash(ColorScheme.MEDIUM_GRAY_COLOR);

	void addTo(JPanel panel, Boards.Board board)
	{
		JPanel list = new JPanel(new DynamicGridLayout(0, 1, 0, 4));
		list.setOpaque(false);
		boolean scoresHidden = false;
		boolean moved = false;
		int placeWidth = board.standings().stream().anyMatch(standing -> standing.line != null)
			? NARROW_PLACE_WIDTH : PLACE_WIDTH;

		for (Boards.Standing standing : board.standings())
		{
			list.add(buildRow(standing, placeWidth));
			scoresHidden |= standing.points == null;
			moved |= standing.moved != null;
		}

		panel.add(list);

		if (moved)
		{
			panel.add(createWrappedLabel("Arrows: places moved since yesterday.", MUTED));
		}

		if (scoresHidden)
		{
			panel.add(createWrappedLabel((board.solo ? "Other players'" : "Other teams'")
				+ " scores are hidden in this event.", MUTED));
		}
		else if (board.othersHidden)
		{
			panel.add(createWrappedLabel("In this event, " + (board.solo ? "players" : "teams")
				+ " see each other's scores but not each other's boards.", MUTED));
		}

		if (!board.records().isEmpty())
		{
			JPanel records = createCard();
			records.add(createLabel("Records", FontManager.getRunescapeBoldFont(), Color.WHITE));

			for (String record : board.records())
			{
				records.add(createWrappedLabel(record, MUTED));
			}

			panel.add(records);
		}
	}

	private static JComponent buildRow(Boards.Standing standing, int placeWidth)
	{
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		row.setBorder(standing.yours
			? BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(Brand.GOLD),
				new EmptyBorder(6, 7, 6, 7))
			: new EmptyBorder(7, 8, 7, 8));

		// "1▲1": the place, then an arrow and how many places it moved, or "3 -" for none
		JPanel place = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		place.setOpaque(false);
		place.add(createLabel(standing.place == null ? "-" : String.valueOf(standing.place),
			FontManager.getRunescapeSmallFont(), Color.WHITE));
		JLabel arrow = createLabel(movedText(standing.moved), FontManager.getRunescapeSmallFont(), movedColor(standing.moved));
		arrow.setIcon(movedIcon(standing.moved));
		arrow.setIconTextGap(1);
		boolean held = standing.moved != null && standing.moved == 0;
		arrow.setBorder(new EmptyBorder(0, held ? 4 : 1, 0, 0));
		place.add(arrow);
		place.setPreferredSize(new Dimension(placeWidth, place.getPreferredSize().height));
		row.add(place, BorderLayout.WEST);

		JPanel words = createColumn(3);
		words.add(createTeamLabel(standing.team, "A team", FontManager.getRunescapeSmallFont()));

		if (standing.line != null)
		{
			words.add(createLabel(standing.line, FontManager.getRunescapeSmallFont(), MUTED));
		}

		row.add(words, BorderLayout.CENTER);
		row.add(createLabel(standing.score, FontManager.getRunescapeBoldFont(), standing.winner ? Brand.GOLD : Color.WHITE),
			BorderLayout.EAST);
		return row;
	}

	// The count beside the arrow; nothing where the team held its place or none are counted yet
	static String movedText(Integer moved)
	{
		return moved == null || moved == 0 ? "" : String.valueOf(Math.abs(moved));
	}

	private static Color movedColor(Integer moved)
	{
		return moved == null || moved == 0 ? MUTED : moved > 0 ? Brand.SUCCESS : Brand.DESTRUCTIVE;
	}

	// An arrow as well as a colour, so it is never colour alone; a dash for a place held
	private static Icon movedIcon(Integer moved)
	{
		if (moved == null)
		{
			return null;
		}

		return moved > 0 ? UP_ICON : moved < 0 ? DOWN_ICON : UNCHANGED_ICON;
	}
}

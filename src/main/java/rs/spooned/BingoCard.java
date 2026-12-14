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
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Instant;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;
import static rs.spooned.PanelComponents.MUTED;
import static rs.spooned.PanelComponents.createLabel;

/**
 * A card for one bingo the logged-in character is signed up to: its name,
 * host and phase, then the team, event code and time left. Clicking the card
 * opens the bingo on the website.
 */
class BingoCard extends JPanel
{
	private static final Color TITLE_BACKGROUND = ColorScheme.DARKER_GRAY_COLOR.darker();

	// Fixed, so the values of every row start at the same x
	private static final int ROW_LABEL_WIDTH = 46;

	private static final Icon LIVE_ICON = PanelIcons.dot(Brand.SUCCESS);
	private static final Icon UPCOMING_ICON = PanelIcons.dot(MUTED);

	BingoCard(Session.Bingo bingo, Color codeColor, Instant now, Runnable onClick)
	{
		super(new BorderLayout());
		boolean live = bingo.isLive();
		JPanel title = buildTitle(bingo, live);

		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		add(title, BorderLayout.NORTH);
		add(buildRows(bingo, live, codeColor, now), BorderLayout.CENTER);

		setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		setToolTipText("Open " + bingo.name + " on the website");
		addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				onClick.run();
			}

			@Override
			public void mouseEntered(MouseEvent e)
			{
				title.setBackground(ColorScheme.DARKER_GRAY_HOVER_COLOR);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				title.setBackground(TITLE_BACKGROUND);
			}
		});
	}

	private static JPanel buildTitle(Session.Bingo bingo, boolean live)
	{
		JPanel title = new JPanel(new BorderLayout(6, 0));
		title.setBackground(TITLE_BACKGROUND);
		title.setBorder(new EmptyBorder(6, 8, 6, 8));

		JPanel names = new JPanel(new DynamicGridLayout(0, 1, 0, 2));
		names.setOpaque(false);
		names.add(createLabel(bingo.name, FontManager.getRunescapeBoldFont(), Color.WHITE));
		names.add(createLabel(bingo.host, FontManager.getRunescapeSmallFont(), MUTED));
		title.add(names, BorderLayout.CENTER);

		JLabel phase = createLabel(live ? "Live" : "Upcoming", FontManager.getRunescapeSmallFont(),
			live ? Brand.SUCCESS : MUTED);
		phase.setIcon(live ? LIVE_ICON : UPCOMING_ICON);
		phase.setVerticalAlignment(SwingConstants.TOP);
		title.add(phase, BorderLayout.EAST);

		return title;
	}

	private static JPanel buildRows(Session.Bingo bingo, boolean live, Color codeColor, Instant now)
	{
		JPanel rows = new JPanel(new DynamicGridLayout(0, 1, 0, 3));
		rows.setOpaque(false);
		rows.setBorder(new EmptyBorder(6, 8, 7, 8));

		// A player who is their own team sees their name above the cards
		if (!bingo.solo)
		{
			rows.add(buildRow("Team", bingo.team == null ? "Not placed yet" : bingo.team.name,
				bingo.team == null ? MUTED : Color.WHITE));
		}

		if (bingo.alt)
		{
			rows.add(buildRow("Alt", altText(bingo), Color.WHITE));
		}

		if (bingo.eventCode != null)
		{
			rows.add(buildRow("Code", createLabel(bingo.eventCode, FontManager.getRunescapeBoldFont(), codeColor)));
		}

		Instant time = Countdown.parse(live ? bingo.endsAt : bingo.startsAt);

		if (time != null)
		{
			rows.add(buildRow(live ? "Ends" : "Starts", Countdown.until(now, time), Color.WHITE));
		}

		// For an alt the Alt row already covers this
		if (live && !bingo.alt && !bingo.claims)
		{
			rows.add(buildRow("Claims", "Plugin claims are off", MUTED));
		}

		return rows;
	}

	private static String altText(Session.Bingo bingo)
	{
		if (bingo.claims && bingo.stats)
		{
			return "Drops and stats count";
		}

		if (bingo.stats)
		{
			return "Only stats count";
		}

		return bingo.claims ? "Only drops count" : "No drops or stats count";
	}

	private static JComponent buildRow(String name, String value, Color color)
	{
		return buildRow(name, createLabel(value, FontManager.getRunescapeSmallFont(), color));
	}

	private static JComponent buildRow(String name, JLabel value)
	{
		JLabel label = createLabel(name, FontManager.getRunescapeSmallFont(), MUTED);
		label.setPreferredSize(new Dimension(ROW_LABEL_WIDTH, label.getPreferredSize().height));

		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setOpaque(false);
		row.add(label, BorderLayout.WEST);
		row.add(value, BorderLayout.CENTER);
		return row;
	}
}

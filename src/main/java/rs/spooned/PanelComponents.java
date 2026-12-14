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
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;

/**
 * Labels, links, cards and rows shared by the side panel's classes. Text from
 * the server is never rendered as HTML: {@link #createLabel} disables HTML and
 * {@link #createWrappedLabel} escapes it.
 */
final class PanelComponents
{
	static final Color MUTED = ColorScheme.LIGHT_GRAY_COLOR;

	// Swing's HTML renderer draws a CSS px as 1.3 pixels
	private static final double CSS_PIXEL = 1.3;

	private static final Icon PENDING_ICON = PanelIcons.clock(Brand.REVIEW);

	private PanelComponents()
	{
	}

	static JLabel createLabel(String text, Font font, Color color)
	{
		JLabel label = new JLabel();
		// Must be set before the text: JLabel decides whether its text is HTML in setText
		label.putClientProperty("html.disable", Boolean.TRUE);
		label.setText(text);
		label.setFont(font);
		label.setForeground(color);
		return label;
	}

	/**
	 * A label in the small font that wraps its text to the width of a card.
	 * Null text is shown as empty.
	 */
	static JLabel createWrappedLabel(String text, Color color)
	{
		return createWrappedLabel(text, color, PanelPaint.CARD_WIDTH);
	}

	static JLabel createWrappedLabel(String text, Color color, int width)
	{
		String escaped = text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
		JLabel label = new JLabel("<html><body style='width:" + (int) ((width - 2) / CSS_PIXEL) + "px'>" + escaped
			+ "</body></html>");
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(color);
		return label;
	}

	/**
	 * A label with a clock icon, for something that is waiting on a person.
	 */
	static JLabel createPendingLabel(String text)
	{
		JLabel label = createLabel(text, FontManager.getRunescapeSmallFont(), Brand.REVIEW);
		label.setIcon(PENDING_ICON);
		return label;
	}

	/**
	 * A team's name beside a square in the team's colour.
	 */
	static JLabel createTeamLabel(Boards.Team team, String fallbackName, Font font)
	{
		JLabel label = createLabel(team == null || team.name == null ? fallbackName : team.name, font, Color.WHITE);
		label.setIcon(PanelIcons.square(PanelPaint.teamColor(team == null ? null : team.color)));
		label.setIconTextGap(6);
		return label;
	}

	static JLabel createLink(String text, Runnable onClick)
	{
		return createLink(text, Brand.GOLD, onClick);
	}

	static JLabel createMutedLink(String text, Runnable onClick)
	{
		return createLink(text, MUTED, onClick);
	}

	private static JLabel createLink(String text, Color color, Runnable onClick)
	{
		JLabel link = createLabel(text, FontManager.getRunescapeSmallFont(), color);
		link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		link.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				onClick.run();
			}

			@Override
			public void mouseEntered(MouseEvent e)
			{
				link.setForeground(Color.WHITE);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				link.setForeground(color);
			}
		});
		return link;
	}

	static JComponent createLinkRow(JLabel... links)
	{
		JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		row.setOpaque(false);

		for (JLabel link : links)
		{
			link.setBorder(new EmptyBorder(0, 0, 0, 10));
			row.add(link);
		}

		return row;
	}

	/** Rows of their own heights, one under another. */
	static JPanel createColumn(int gap)
	{
		JPanel column = new JPanel(new DynamicGridLayout(0, 1, 0, gap));
		column.setOpaque(false);
		return column;
	}

	/** The title of a part of a tab, with something about it on the right. */
	static JComponent createHeading(String title, JLabel right)
	{
		JComponent heading = createSplitRow(createLabel(title, FontManager.getRunescapeBoldFont(), Color.WHITE), right);
		heading.setBorder(new EmptyBorder(4, 1, 0, 1));
		return heading;
	}

	static JPanel createCard()
	{
		JPanel card = new JPanel(new DynamicGridLayout(0, 1, 0, 4));
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(new EmptyBorder(8, 8, 8, 8));
		return card;
	}

	/**
	 * A card holding one sentence, for a section with nothing else to show.
	 */
	static JComponent createNote(String text)
	{
		JPanel card = createCard();
		card.add(createWrappedLabel(text, MUTED));
		return card;
	}

	/**
	 * Puts two components on one line. The right one keeps its preferred
	 * width, so the left one is truncated first.
	 */
	static JComponent createSplitRow(JComponent left, JComponent right)
	{
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setOpaque(false);
		row.add(left, BorderLayout.CENTER);
		row.add(right, BorderLayout.EAST);
		return row;
	}

	/**
	 * Makes a component clickable, with the hand cursor.
	 *
	 * @param hoverTarget highlighted while the mouse is over the component; may be null
	 */
	static void addClickListener(JComponent component, JComponent hoverTarget, Runnable onClick)
	{
		component.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		component.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				onClick.run();
			}

			@Override
			public void mouseEntered(MouseEvent e)
			{
				if (hoverTarget != null)
				{
					hoverTarget.setBackground(ColorScheme.DARKER_GRAY_HOVER_COLOR);
				}
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				if (hoverTarget != null)
				{
					hoverTarget.setBackground(ColorScheme.DARKER_GRAY_COLOR);
				}
			}
		});
	}
}

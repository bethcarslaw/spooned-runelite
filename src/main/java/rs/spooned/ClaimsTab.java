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
import java.awt.Graphics;
import java.awt.Insets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import lombok.Value;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;
import static rs.spooned.PanelComponents.MUTED;
import static rs.spooned.PanelComponents.createLabel;
import static rs.spooned.PanelComponents.createLink;
import static rs.spooned.PanelComponents.createLinkRow;
import static rs.spooned.PanelComponents.createNote;
import static rs.spooned.PanelComponents.createSplitRow;
import static rs.spooned.PanelComponents.createWrappedLabel;

/**
 * The Claims tab: the player's most recent claims with the mod's decision on
 * each, the big drops they shared, and the drops the plugin has not been able
 * to submit.
 */
class ClaimsTab
{
	private static final int MAX_ROWS = 8;

	/**
	 * A row of the tab: a claim, a shared big drop, or a drop that did not
	 * become a claim.
	 */
	@Value
	static class ClaimRow
	{
		String name;
		/** Null when the server's timestamp cannot be parsed. */
		Instant time;
		ClaimStatus status;
		/** The tile's name, the note on a shared big drop, or for a drop that was not submitted, the reason. */
		String detail;
		/** The mod's reason for a rejection or a question. */
		String reason;
		/** Until when a rejected claim can be appealed. Null when it cannot. */
		Instant appealUntil;

		boolean canAppeal(Instant now)
		{
			return status == ClaimStatus.REJECTED && appealUntil != null && appealUntil.isAfter(now);
		}
	}

	private final SpoonedPanel.Actions actions;

	ClaimsTab(SpoonedPanel.Actions actions)
	{
		this.actions = actions;
	}

	void addTo(JPanel panel, Boards.Board board, List<SentEvent> sent, Instant now)
	{
		List<ClaimRow> rows = collectRows(board, sent);

		if (rows.isEmpty())
		{
			panel.add(createNote("No claims yet. Claims you submit from the game, the website or Discord appear here"
				+ " with the mod's decision."));
		}
		else
		{
			JPanel list = new JPanel(new DynamicGridLayout(0, 1, 0, 4));
			list.setOpaque(false);

			for (ClaimRow row : rows)
			{
				list.add(buildRow(board, row, now));
			}

			panel.add(list);
		}

		panel.add(createLinkRow(createLink("All your claims on the website", () -> actions.openClaims(board))));
	}

	/**
	 * Merges the player's claims with the drops in {@code sent} that did not
	 * become a claim, newest first, and keeps the first {@link #MAX_ROWS}.
	 */
	static List<ClaimRow> collectRows(Boards.Board board, List<SentEvent> sent)
	{
		List<ClaimRow> rows = new ArrayList<>();

		for (Boards.Claim claim : board.claims())
		{
			// A shared big drop has no tile, only its note
			String detail = claim.note != null ? claim.note : claim.tile;
			rows.add(new ClaimRow(claim.claim, Countdown.parse(claim.at), ClaimStatus.of(claim.status), detail,
				claim.reason, claim.appealUntil == null ? null : Countdown.parse(claim.appealUntil)));
		}

		for (SentEvent sentEvent : sent)
		{
			// A drop that was DONE is already among the server's claims. A big drop is not a claim at all:
			// one that was shared is listed by the server, and one that was not has nothing to do here.
			Messages.Event event = sentEvent.getEvent();

			if (!(event instanceof Messages.Logout) && !(event instanceof Messages.BigDrop)
				&& sentEvent.getResult() != SendResult.DONE)
			{
				rows.add(new ClaimRow(event.label(), sentEvent.getAt(),
					sentEvent.getResult() == SendResult.RETRYING ? ClaimStatus.RETRYING : ClaimStatus.NOT_SUBMITTED,
					sentEvent.getOutcome(), null, null));
			}
		}

		rows.sort(Comparator.comparing(ClaimRow::getTime, Comparator.nullsLast(Comparator.reverseOrder())));
		return rows.size() > MAX_ROWS ? new ArrayList<>(rows.subList(0, MAX_ROWS)) : rows;
	}

	/**
	 * Counts the claims that were approved, rejected or questioned after
	 * {@code since}. The player's own appeal and a big drop they shared are
	 * not a mod's decision.
	 */
	static int countUnseenDecisions(List<Boards.Claim> claims, Instant since)
	{
		int unseen = 0;

		for (Boards.Claim claim : claims)
		{
			Instant time = Countdown.parse(claim.at);

			if (ClaimStatus.of(claim.status).isDecision() && time != null && time.isAfter(since))
			{
				unseen++;
			}
		}

		return unseen;
	}

	private JComponent buildRow(Boards.Board board, ClaimRow claim, Instant now)
	{
		ClaimStatus status = claim.getStatus();
		JPanel row = new JPanel(new DynamicGridLayout(0, 1, 0, 3));
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		Border edge = status == ClaimStatus.NOT_SUBMITTED
			? new DashedEdge(status.getColor())
			: BorderFactory.createMatteBorder(0, 3, 0, 0, status.getColor());
		row.setBorder(BorderFactory.createCompoundBorder(edge, new EmptyBorder(6, 7, 6, 8)));

		row.add(createSplitRow(createLabel(claim.getName(), FontManager.getRunescapeSmallFont(), Color.WHITE),
			createLabel(claim.getTime() == null ? "" : Countdown.ago(now, claim.getTime()),
				FontManager.getRunescapeSmallFont(), MUTED)));

		JLabel statusLabel = createLabel(status.getLabel(), FontManager.getRunescapeSmallFont(), status.getTextColor());
		statusLabel.setIcon(status.getIcon());
		row.add(statusLabel);

		String detail = claim.getDetail() == null ? "" : claim.getDetail();
		String reason = claim.getReason();

		if (reason != null && !reason.isEmpty())
		{
			detail = detail + (detail.isEmpty() ? "" : " · ") + "\"" + reason + "\"";
		}

		if (!detail.isEmpty())
		{
			row.add(createWrappedLabel(detail, MUTED));
		}

		if (status == ClaimStatus.APPEALED)
		{
			row.add(createWrappedLabel("Waiting for a different mod", MUTED));
		}

		// The appeal and the claim sent again are both made on the website's claims page
		if (claim.canAppeal(now))
		{
			row.add(createLinkRow(createLink("Appeal on the website", () -> actions.openClaims(board))));
		}

		if (status == ClaimStatus.REJECTED || status == ClaimStatus.NEEDS_INFO)
		{
			row.add(createLinkRow(createLink(status == ClaimStatus.REJECTED ? "Resubmit on the website" : "Reply on the website",
				() -> actions.openClaims(board))));
		}

		return row;
	}

	/**
	 * A dashed left edge, marking a row that never became a claim.
	 */
	private static final class DashedEdge extends AbstractBorder
	{
		private final Color color;

		DashedEdge(Color color)
		{
			this.color = color;
		}

		@Override
		public Insets getBorderInsets(Component component)
		{
			return new Insets(0, 3, 0, 0);
		}

		@Override
		public void paintBorder(Component component, Graphics graphics, int x, int y, int width, int height)
		{
			graphics.setColor(color);

			for (int dash = y; dash < y + height; dash += 6)
			{
				graphics.fillRect(x, dash, 3, Math.min(3, y + height - dash));
			}
		}
	}
}

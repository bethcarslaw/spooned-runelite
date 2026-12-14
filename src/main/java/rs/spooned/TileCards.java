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
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import static rs.spooned.PanelComponents.MUTED;
import static rs.spooned.PanelComponents.createColumn;
import static rs.spooned.PanelComponents.createLabel;
import static rs.spooned.PanelComponents.createLink;
import static rs.spooned.PanelComponents.createLinkRow;
import static rs.spooned.PanelComponents.createPendingLabel;
import static rs.spooned.PanelComponents.createWrappedLabel;

/**
 * The parts of a tile's card that every event type's tab shares: its picture
 * and name, the player's claim on it, the starting screenshot it asks for,
 * its links, and the sessions in progress for it.
 */
class TileCards
{
	private static final int PICTURE_WIDTH = 44;
	private static final int PICTURE_HEIGHT = 42;
	private static final int PICTURE_GAP = 8;

	/** The width left beside the picture. */
	static final int WORDS_WIDTH = PanelPaint.CARD_WIDTH - PICTURE_WIDTH - PICTURE_GAP;

	// The player's own clock, as the panel's other times
	private static final DateTimeFormatter SESSION_TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

	private final SpoonedPanel.Actions actions;
	private final Pictures pictures;

	TileCards(SpoonedPanel.Actions actions, Pictures pictures)
	{
		this.actions = actions;
		this.pictures = pictures;
	}

	/**
	 * A picture, with a small line, the name and the details beside it.
	 *
	 * @param picture null for a tile that the player cannot see yet
	 * @param detail may be null. Not shown if it only repeats the name.
	 */
	JComponent buildHeader(Plays.Picture picture, Color tint, Color edge, String eyebrow, String name, String detail)
	{
		return buildHeader(buildPicture(picture, tint, edge, false), createLabel(eyebrow, PanelPaint.SMALL, Brand.GOLD), name,
			detail);
	}

	/**
	 * @param eyebrow the small line over the name; null for none
	 */
	static JComponent buildHeader(JComponent picture, JLabel eyebrow, String name, String detail)
	{
		JPanel words = createColumn(3);

		if (eyebrow != null)
		{
			words.add(eyebrow);
		}

		words.add(createLabel(name, PanelPaint.BOLD, Color.WHITE));

		if (detail != null && !detail.isEmpty() && !detail.equals(name))
		{
			words.add(createWrappedLabel(detail, MUTED, WORDS_WIDTH));
		}

		return buildHeader(picture, words);
	}

	static JComponent buildHeader(JComponent picture, JComponent words)
	{
		JPanel header = new JPanel(new BorderLayout(PICTURE_GAP, 0));
		header.setOpaque(false);
		header.add(atTop(picture), BorderLayout.WEST);
		header.add(atTop(words), BorderLayout.CENTER);
		return header;
	}

	// Stops the shorter of two things side by side being stretched
	private static JComponent atTop(JComponent component)
	{
		JPanel holder = new JPanel(new BorderLayout());
		holder.setOpaque(false);
		holder.add(component, BorderLayout.NORTH);
		return holder;
	}

	JComponent buildPicture(Plays.Picture picture, Color tint, Color edge, boolean dashed)
	{
		return buildPicture(picture, tint, edge, PanelPaint.GREEN_EDGE.equals(edge) ? PanelPaint.GREEN : PanelPaint.SUNK, dashed);
	}

	JComponent buildPicture(Plays.Picture picture, Color tint, Color edge, Color fill, boolean dashed)
	{
		return PanelPaint.canvas(PICTURE_WIDTH, PICTURE_HEIGHT, g ->
		{
			g.setColor(fill);
			g.fillRect(0, 0, PICTURE_WIDTH, PICTURE_HEIGHT);

			if (picture == null)
			{
				PanelPaint.hidden(g, 0, 0, PICTURE_WIDTH, PICTURE_HEIGHT);
			}
			else
			{
				PanelPaint.picture(g, pictures.get(picture, tint), 0, 0, PICTURE_WIDTH, PICTURE_HEIGHT);
			}

			g.setColor(edge);
			g.setStroke(dashed ? PanelPaint.DASHED : PanelPaint.THIN);
			g.drawRect(0, 0, PICTURE_WIDTH - 1, PICTURE_HEIGHT - 1);
		});
	}

	/** The link to the tile, and beside it the link that pins it. A complete tile is not pinned. */
	void addLinks(JPanel card, Boards.Board board, Boards.Tile tile, Pins pins)
	{
		JLabel open = buildOpenLink(board, tile);

		if (pins.has(BingoTabs.bingoId(board), tile.id))
		{
			card.add(createLinkRow(open, createLink("Unpin", () -> actions.togglePin(board, tile))));
		}
		else if (tile.isComplete())
		{
			card.add(createLinkRow(open));
		}
		else if (pins.isFull(BingoTabs.bingoId(board)))
		{
			card.add(createLinkRow(open));
			card.add(createWrappedLabel("You can pin up to " + Pins.MAX_PER_BINGO + " tiles. Unpin a tile to pin this tile.", MUTED));
		}
		else
		{
			card.add(createLinkRow(open, createLink("Pin on screen", () -> actions.togglePin(board, tile))));
		}
	}

	/**
	 * The link to the website, and beside it the link that pins whatever the
	 * team is on, which is a new tile each time it moves on.
	 */
	void addFollowLinks(JPanel card, Boards.Board board, JLabel open, Pins pins)
	{
		if (board.followed == null)
		{
			card.add(createLinkRow(open));
			return;
		}

		boolean pinned = pins.has(BingoTabs.bingoId(board), Pins.FOLLOWED);
		card.add(createLinkRow(open, createLink(pinned ? "Unpin" : board.followed.pin, () -> actions.toggleFollowed(board))));
	}

	JLabel buildOpenLink(Boards.Board board, Boards.Tile tile)
	{
		return createLink("Open on the website", () -> actions.openTile(board, tile));
	}

	JLabel buildOpenLink(Boards.Board board)
	{
		return createLink("Open on the website", () -> actions.openBoard(board));
	}

	/**
	 * Hunting tells the team, as the website's button does; a pin is only for
	 * the player's own screen. So they are two links, and neither does the
	 * other. A complete tile has nothing left to hunt, though a player still
	 * hunting one can stop.
	 *
	 * @param what what the event calls a tile: {@code tile}, {@code contract} or {@code clue}
	 */
	void addHunting(JPanel card, Boards.Board board, Boards.Tile tile, String what)
	{
		if (tile.youHunt)
		{
			card.add(createLinkRow(createLink("Stop hunting", () -> actions.setHunting(board, tile, false))));
		}
		else if (!tile.isComplete())
		{
			card.add(createLinkRow(createLink("I'm hunting this " + what, () -> actions.setHunting(board, tile, true))));
		}
	}

	/** The player's last claim on the tile, then the starting screenshot it asks them for. */
	void addClaim(JPanel card, Boards.Board board, Boards.Tile tile, Instant now)
	{
		Boards.Claim claim = latestClaim(board, tile);

		if (claim != null)
		{
			card.add(createWrappedLabel(formatClaim(claim, now), MUTED));
		}

		// A complete tile takes nothing more, so it asks for nothing more.
		if (tile.start != null && !tile.isComplete())
		{
			addStart(card, board, tile);
		}
	}

	/**
	 * The tile's starting screenshot: whether one is still needed, what it
	 * should show, and the link that takes it. The player opens what it should
	 * show in the game first, so the screenshot is of that.
	 */
	private void addStart(JPanel card, Boards.Board board, Boards.Tile tile)
	{
		Boards.Start start = tile.start;
		Runnable take = () -> actions.takeStartingScreenshot(board, tile);

		if (start.isAdded())
		{
			card.add(createLabel("Starting screenshot added", PanelPaint.SMALL, Brand.SUCCESS));
			card.add(createLinkRow(createLink("Take another", take)));
			return;
		}

		card.add(createLabel(start.refuse ? "Starting screenshot needed" : "Starting screenshot asked for",
			PanelPaint.SMALL, Brand.GOLD));

		if (start.shows != null && !start.shows.isEmpty())
		{
			card.add(createWrappedLabel("It should show: " + start.shows, MUTED));
		}

		card.add(createWrappedLabel(start.forTeam
			? "One starting screenshot from anyone on your team counts for the whole team."
			: "Each player adds their own, and only to do this tile.", MUTED));
		card.add(createWrappedLabel("Open what it should show in the game and type the event code in chat,"
			+ " then take the screenshot.", MUTED));
		card.add(createLinkRow(createLink("Take the starting screenshot", take)));
	}

	/** The sessions in progress for the tile, each in a box under its card. */
	void addSessions(JPanel panel, Boards.Board board, Boards.Tile tile, SpoonedPanel.View view)
	{
		if (tile.id == null || view.getSessions() == null)
		{
			return;
		}

		for (SpoonedPanel.SessionCard session : view.getSessions().getOrDefault(
			SeenWatch.key(BingoTabs.bingoId(board), tile.id), Collections.emptyList()))
		{
			panel.add(buildSessionBox(session));
		}
	}

	/**
	 * A session in progress: what it has counted, since when, when it is
	 * submitted, and a link to submit it now. Drawn like the panel's warnings,
	 * with a yellow edge, because it is play the plugin is holding that is not
	 * submitted yet.
	 */
	private JComponent buildSessionBox(SpoonedPanel.SessionCard session)
	{
		JPanel box = new JPanel(new DynamicGridLayout(0, 1, 0, 4));
		box.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		box.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 3, 0, 0, Brand.GOLD),
			new EmptyBorder(6, 7, 6, 7)));
		box.add(createLabel(session.getTitle(), PanelPaint.SMALL, Brand.GOLD));
		box.add(createWrappedLabel(SeenLines.sessionNote(SESSION_TIME.format(session.getSince()), session.getKind(),
			session.getMinutes()), MUTED));
		box.add(createLinkRow(createLink("Submit now", () -> actions.submitSession(session.getId()))));
		return box;
	}

	static JLabel buildPendingClaims(int count)
	{
		return createPendingLabel(count + (count == 1 ? " claim" : " claims") + " waiting for a mod");
	}

	static String progressText(Boards.Tile tile)
	{
		if (tile.progress != null && !tile.progress.isEmpty())
		{
			return tile.progress;
		}

		return tile.isComplete() ? "Complete" : "Not started";
	}

	/**
	 * "Moss is hunting this tile", "Moss, Kai and Rae are hunting this tile",
	 * and with the player first as "You": "You and Rae are hunting this tile",
	 * "You are hunting this tile". Null when nobody is.
	 *
	 * @param you the player's name on the website. The website lists the
	 *            player among the hunters by that name, so it is left out.
	 * @param what what they hunt: {@code this tile}, or {@code this} where the card says it is a clue
	 */
	static String formatHunters(Boards.Tile tile, String you, String what)
	{
		List<String> hunters = new ArrayList<>(tile.hunters == null ? Collections.emptyList() : tile.hunters);

		if (tile.youHunt)
		{
			hunters.remove(you);
			hunters.add(0, "You");
		}

		if (hunters.isEmpty())
		{
			return null;
		}

		if (hunters.size() == 1)
		{
			return hunters.get(0) + (tile.youHunt ? " are" : " is") + " hunting " + what;
		}

		return String.join(", ", hunters.subList(0, hunters.size() - 1)) + " and "
			+ hunters.get(hunters.size() - 1) + " are hunting " + what;
	}

	private static Boards.Claim latestClaim(Boards.Board board, Boards.Tile tile)
	{
		// The server sorts claims newest first
		for (Boards.Claim claim : board.claims())
		{
			if (tile.id != null && tile.id.equals(claim.tileId))
			{
				return claim;
			}
		}

		return null;
	}

	/**
	 * "Your Dragon warhammer · submitted 2m ago".
	 */
	static String formatClaim(Boards.Claim claim, Instant now)
	{
		String status;

		switch (ClaimStatus.of(claim.status))
		{
			case APPROVED:
				status = "approved";
				break;
			case REJECTED:
				status = "rejected";
				break;
			case APPEALED:
				status = "appealed";
				break;
			case NEEDS_INFO:
				status = "a mod asked a question";
				break;
			default:
				status = "submitted";
				break;
		}

		Instant time = Countdown.parse(claim.at);
		String ago = time == null ? null : Countdown.ago(now, time);
		String when = ago == null ? "" : "now".equals(ago) ? " just now" : " " + ago + " ago";
		return "Your " + claim.claim + " · " + status + when;
	}
}

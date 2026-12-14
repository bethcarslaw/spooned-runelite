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
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.DynamicGridLayout;
import static rs.spooned.PanelComponents.createColumn;
import static rs.spooned.PanelComponents.createLabel;
import static rs.spooned.PanelComponents.createLink;
import static rs.spooned.PanelComponents.createLinkRow;
import static rs.spooned.PanelComponents.createSplitRow;
import static rs.spooned.PanelComponents.createTeamLabel;
import static rs.spooned.PanelComponents.createWrappedLabel;

/**
 * The box over a bingo's tabs while a random event runs: what it asks for,
 * the time left, how far the player's team is and what finishing now would
 * pay. Yellow, so it is seen whichever tab is open.
 */
class RandomEventBox
{
	private static final Color FILL = new Color(0x2c, 0x28, 0x10);
	private static final Color PICTURE_FILL = new Color(0x1e, 0x1b, 0x0a);
	private static final Color TRACK = new Color(0x4a, 0x44, 0x20);
	private static final Color WORDS = new Color(0xc9, 0xc4, 0xa4);
	private static final int PICTURE_SIZE = 42;
	private static final int PICTURE_GAP = 9;

	// The player's own clock, as the panel's other times
	private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

	private final SpoonedPanel.Actions actions;
	private final Pictures pictures;

	/** Shows the time left in the box that is on screen. Null while there is none. */
	private JLabel clock;
	private Instant endsAt;

	RandomEventBox(SpoonedPanel.Actions actions, Pictures pictures)
	{
		this.actions = actions;
		this.pictures = pictures;
	}

	/** Adds the box for the bingo's random event, or nothing while none runs. */
	void addTo(JPanel panel, Boards.Board board, Pins pins, Instant now)
	{
		Boards.RandomEvent random = board.random;
		clock = null;

		if (random == null)
		{
			return;
		}

		JPanel box = new JPanel(new DynamicGridLayout(0, 1, 0, 5));
		box.setBackground(FILL);
		box.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(Brand.GOLD), new EmptyBorder(7, 7, 7, 7)));
		box.add(buildHeader(random, now));

		// A task that a mod judges is done or not, so it has no bar
		if (random.hasProgress())
		{
			box.add(PanelPaint.bar(PanelPaint.CARD_WIDTH, 5, random.share, random.finished ? Brand.SUCCESS : Brand.GOLD, TRACK));
		}

		box.add(buildStanding(random));

		if (random.last != null)
		{
			box.add(buildLastFinish(random.last));
		}

		addLinks(box, board, pins);
		panel.add(box);
	}

	/** Moves the time left on. Called each game tick. */
	void tick(Instant now)
	{
		if (clock != null)
		{
			clock.setText(Countdown.clock(now, endsAt));
		}
	}

	private JComponent buildHeader(Boards.RandomEvent random, Instant now)
	{
		endsAt = Countdown.parse(random.endsAt);
		clock = createLabel(Countdown.clock(now, endsAt), PanelPaint.BOLD, Brand.GOLD);

		JPanel words = createColumn(2);
		words.add(createSplitRow(createLabel("Random event", PanelPaint.NORMAL, Brand.GOLD), clock));
		words.add(createLabel(random.name, PanelPaint.BOLD, Color.WHITE));
		words.add(createWrappedLabel(random.task, WORDS, PanelPaint.CARD_WIDTH - PICTURE_SIZE - PICTURE_GAP));

		// Held at the top, so that a task of two lines does not stretch it
		JPanel picture = new JPanel(new BorderLayout());
		picture.setOpaque(false);
		picture.add(buildPicture(random.picture), BorderLayout.NORTH);

		JPanel header = new JPanel(new BorderLayout(PICTURE_GAP, 0));
		header.setOpaque(false);
		header.add(picture, BorderLayout.WEST);
		header.add(words, BorderLayout.CENTER);
		return header;
	}

	private JComponent buildPicture(Plays.Picture picture)
	{
		return PanelPaint.canvas(PICTURE_SIZE, PICTURE_SIZE, g ->
		{
			PanelPaint.box(g, 0, 0, PICTURE_SIZE, PICTURE_SIZE, PICTURE_FILL, Brand.GOLD);

			if (picture != null)
			{
				PanelPaint.picture(g, pictures.get(picture, Brand.GOLD), 0, 0, PICTURE_SIZE, PICTURE_SIZE);
			}
		});
	}

	/** "17/25", and at the right what finishing now would pay. */
	private static JComponent buildStanding(Boards.RandomEvent random)
	{
		JLabel pays = createLabel(random.pays, PanelPaint.SMALL,
			random.waiting ? Brand.REVIEW : random.finished ? Brand.SUCCESS : WORDS);

		if (!random.hasProgress())
		{
			return pays;
		}

		pays.setHorizontalAlignment(JLabel.RIGHT);
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setOpaque(false);
		row.add(createLabel(random.progress, PanelPaint.NORMAL, Color.WHITE), BorderLayout.WEST);
		row.add(pays, BorderLayout.CENTER);
		return row;
	}

	/** "Sapphire finished 1st at 20:14", beside the team's colour. */
	private static JComponent buildLastFinish(Boards.Finish last)
	{
		Boards.Team team = new Boards.Team();
		team.color = last.color;
		Instant at = Countdown.parse(last.at);
		team.name = last.text + (at == null ? "" : " at " + TIME_FORMAT.format(at));
		JLabel label = createTeamLabel(team, "", PanelPaint.SMALL);
		label.setForeground(WORDS);
		return label;
	}

	private void addLinks(JPanel box, Boards.Board board, Pins pins)
	{
		Boards.RandomEvent random = board.random;
		boolean pinned = pins.has(BingoTabs.bingoId(board), Pins.RANDOM);
		List<JLabel> links = new ArrayList<>();

		// There is nothing left to pin or hunt once the team has finished, though a player can still stop doing either
		if (pinned || !random.finished)
		{
			links.add(createLink(pinned ? "Unpin" : "Pin on screen", () -> actions.toggleRandomPin(board)));
		}

		if (random.hunting || !random.finished)
		{
			links.add(createLink(random.hunting ? "Stop hunting" : "I'm hunting this",
				() -> actions.setHunting(board, random.asTile(), !random.hunting)));
		}

		if (!links.isEmpty())
		{
			links.forEach(link -> link.setFont(PanelPaint.NORMAL));
			box.add(createLinkRow(links.toArray(new JLabel[0])));
		}
	}
}

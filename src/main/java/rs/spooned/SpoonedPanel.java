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
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import lombok.Builder;
import lombok.Value;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import static rs.spooned.PanelComponents.MUTED;
import static rs.spooned.PanelComponents.createCard;
import static rs.spooned.PanelComponents.createLabel;
import static rs.spooned.PanelComponents.createLink;
import static rs.spooned.PanelComponents.createLinkRow;
import static rs.spooned.PanelComponents.createMutedLink;
import static rs.spooned.PanelComponents.createNote;
import static rs.spooned.PanelComponents.createPendingLabel;
import static rs.spooned.PanelComponents.createSplitRow;
import static rs.spooned.PanelComponents.createWrappedLabel;

/**
 * The plugin's side panel: pairing, a card for each bingo the logged-in
 * character is in and, while a bingo is being played, its tabs. The panel is
 * rebuilt from each {@link View}; only what the player has selected is kept
 * between rebuilds. For colour-blind players no state is shown by colour
 * alone: each also has an icon, a shape or text.
 */
class SpoonedPanel extends PluginPanel
{
	private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

	/**
	 * Everything the panel shows. Built on the client thread and rendered on
	 * the EDT.
	 */
	@Value
	@Builder
	static class View
	{
		boolean paired;
		/** The pairing request is being sent; there is no code to show yet. */
		boolean pairing;
		/** As displayed, such as {@code K7Q-M4T}. Null unless a pairing request is waiting for approval. */
		String pairingCode;
		/** The approval page as a person would type it, such as {@code spooned.rs/pair}. */
		String approvalAddress;
		/** The paired account's name. Null until the server has returned it. */
		String pairedTo;
		/** A pairing error to show. */
		String problem;
		/** The logged-in character. Null when logged out. */
		String rsn;
		/** Null until the session response has arrived. */
		Session session;
		/** Why the session request failed. Null while it is in flight or has succeeded. */
		String sessionProblem;
		/** The event code overlay's colour, reused for the code in the panel. */
		Color codeColor;
		/** The time that countdowns and ages are measured from. */
		Instant now;
		/** Settings the player should change so that no drop is missed. */
		List<String> warnings;
		List<SentEvent> sent;
		/** One per bingo being played. Empty when there is none. */
		List<Boards.Board> boards;
		Pins pins;
		/** The sessions in progress, by the key of each tile they count for ({@link SeenWatch#key}). */
		Map<String, List<SessionCard>> sessions;
	}

	/**
	 * A session of laps, tasks, loot or kills in progress, as the box under a
	 * tile's card shows it: "This session: 7 laps", since when, and when it is
	 * submitted.
	 */
	@Value
	static class SessionCard
	{
		/** For "Submit now". */
		int id;
		SeenKind kind;
		Instant since;
		/** "This session: 7 laps". */
		String title;
		/** The minutes with nothing new after which the session ends. */
		int minutes;
	}

	/**
	 * The player's actions, handled by the plugin. Called on the EDT.
	 */
	interface Actions
	{
		void pair();

		void cancelPairing();

		void openApprovalPage();

		void unpair();

		void openBingo(Session.Bingo bingo);

		void openTile(Boards.Board board, Boards.Tile tile);

		/** Opens the bingo's own page. */
		void openBoard(Boards.Board board);

		void openClaims(Boards.Board board);

		void togglePin(Boards.Board board, Boards.Tile tile);

		/** Pins what the team is on and follows it as it moves on, or unpins it. */
		void toggleFollowed(Boards.Board board);

		/** Pins the random event running now, and each one after it, or unpins it. */
		void toggleRandomPin(Boards.Board board);

		/** Pins these tiles of the bingo and no others. */
		void setPins(Boards.Board board, List<Boards.Tile> tiles);

		/** Tells the player's team that they are hunting the tile, or that they have stopped. */
		void setHunting(Boards.Board board, Boards.Tile tile, boolean hunting);

		/** Takes a screenshot of the game now and adds it as the player's starting screenshot for the tile. */
		void takeStartingScreenshot(Boards.Board board, Boards.Tile tile);

		/** Ends a session of laps, tasks, loot or kills now and submits it. */
		void submitSession(int sessionId);

		/** Repeats the session request after it has failed. */
		void retry();

		/** The panel was opened from the sidebar. */
		void opened();
	}

	private final Actions actions;
	private final BingoTabs bingoTabs;

	private View view;

	SpoonedPanel(Actions actions, Pictures pictures)
	{
		this.actions = actions;
		bingoTabs = new BingoTabs(actions, pictures, this::rebuild);
		pictures.setOnArrival(this::repaint);
	}

	@Override
	public void onActivate()
	{
		actions.opened();
	}

	/**
	 * Shows the view. Safe to call from any thread; everything else in the
	 * panel's classes runs on the EDT.
	 */
	void refresh(View view)
	{
		SwingUtilities.invokeLater(() ->
		{
			this.view = view;
			rebuild();
		});
	}

	/** Moves the time left in a random event on, without a rebuild. Safe to call from any thread. */
	void tick()
	{
		SwingUtilities.invokeLater(() -> bingoTabs.tick(Instant.now()));
	}

	private void rebuild()
	{
		removeAll();
		add(buildHeader());

		for (String warning : view.getWarnings())
		{
			add(buildWarning(warning));
		}

		Session session = view.getSession();

		if (session != null && session.notice != null)
		{
			add(buildNotice(session.notice.message));
		}

		if (view.isPaired())
		{
			addBingos();
		}
		else
		{
			add(buildPairingCard());

			if (view.getPairingCode() != null)
			{
				add(buildManualPairingNote());
			}
		}

		// While a bingo is being played, the Claims tab lists these instead
		boolean playing = view.isPaired() && !view.getBoards().isEmpty();

		if (!playing && !view.getSent().isEmpty())
		{
			add(buildSectionTitle("Recently sent"));

			for (SentEvent sent : view.getSent())
			{
				add(buildSentRow(sent));
			}
		}

		revalidate();
		repaint();
	}

	private JComponent buildHeader()
	{
		JPanel header = new JPanel(new BorderLayout());
		header.setOpaque(false);
		header.setBorder(new EmptyBorder(0, 0, 4, 0));
		JLabel wordmark = new JLabel(Brand.wordmarkIcon(17f));
		wordmark.setHorizontalAlignment(JLabel.LEFT);
		header.add(wordmark, BorderLayout.NORTH);

		JPanel status = new JPanel(new BorderLayout());
		status.setOpaque(false);

		if (view.isPaired())
		{
			String pairedTo = view.getPairedTo() == null ? "Paired" : "Paired to " + view.getPairedTo();
			status.add(createLabel(pairedTo, FontManager.getRunescapeSmallFont(), MUTED), BorderLayout.CENTER);
			status.add(createMutedLink("Unpair", actions::unpair), BorderLayout.EAST);
		}
		else
		{
			status.add(createLabel("Not paired", FontManager.getRunescapeSmallFont(), MUTED), BorderLayout.CENTER);
		}

		header.add(status, BorderLayout.SOUTH);
		return header;
	}

	private JComponent buildPairingCard()
	{
		JPanel card = createCard();

		if (view.getPairingCode() == null)
		{
			card.add(createLabel("Pair this computer", FontManager.getRunescapeBoldFont(), Color.WHITE));
			card.add(createWrappedLabel("Press Pair, then approve in your browser. Nothing to type.", MUTED));

			JButton pair = new JButton(view.isPairing() ? "Pairing..." : "Pair");
			pair.setFocusPainted(false);
			// The website's main button: gold, with dark words
			pair.setBackground(Brand.GOLD);
			pair.setForeground(Brand.ON_GOLD);
			pair.setFont(FontManager.getRunescapeBoldFont());
			pair.addActionListener(e -> actions.pair());
			pair.setEnabled(!view.isPairing());
			card.add(pair);
		}
		else
		{
			card.add(createLabel("Approve in your browser", FontManager.getRunescapeBoldFont(), Color.WHITE));
			card.add(createWrappedLabel("Check that the website shows this code:", MUTED));

			JLabel code = createLabel(view.getPairingCode(), FontManager.getRunescapeBoldFont().deriveFont(24f), Color.WHITE);
			code.setHorizontalAlignment(SwingConstants.CENTER);
			code.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
				new EmptyBorder(4, 0, 6, 0)));
			card.add(code);

			card.add(createPendingLabel("Waiting for you"));
			card.add(createWrappedLabel("The request lasts " + Pairing.LIFETIME.toMinutes() + " minutes.", MUTED));
			card.add(createLinkRow(createLink("Open the page again", actions::openApprovalPage),
				createMutedLink("Cancel", actions::cancelPairing)));
		}

		if (view.getProblem() != null)
		{
			card.add(createWrappedLabel(view.getProblem(), Brand.DESTRUCTIVE));
		}

		return card;
	}

	private JComponent buildManualPairingNote()
	{
		String address = view.getApprovalAddress() == null ? "the website" : view.getApprovalAddress();
		JPanel note = new JPanel(new BorderLayout());
		note.setOpaque(false);
		note.setBorder(new EmptyBorder(0, 2, 0, 2));
		note.add(createWrappedLabel("Browser not opening, or signed in to the wrong account? Go to " + address
			+ " on any device and enter the code.", MUTED), BorderLayout.CENTER);
		return note;
	}

	private void addBingos()
	{
		if (view.getRsn() == null)
		{
			JPanel card = createCard();
			card.add(createLabel("Log in to play", FontManager.getRunescapeBoldFont(), Color.WHITE));
			card.add(createWrappedLabel("Log in on the character you signed up with. Your events show here.", MUTED));
			add(card);
			return;
		}

		add(buildSectionTitle(view.getRsn()));
		Session session = view.getSession();

		if (session == null && view.getSessionProblem() != null)
		{
			JPanel card = createCard();
			card.add(createWrappedLabel(view.getSessionProblem(), Brand.DESTRUCTIVE));
			card.add(createLinkRow(createLink("Try again", actions::retry)));
			add(card);
			return;
		}

		if (session == null)
		{
			add(createNote("Checking your events..."));
			return;
		}

		if (session.bingos().isEmpty())
		{
			add(createNote("This character is not in a live or upcoming event."));
		}

		for (Session.Bingo bingo : session.bingos())
		{
			add(new BingoCard(bingo, view.getCodeColor(), view.getNow(), () -> actions.openBingo(bingo)));
		}

		if (!view.getBoards().isEmpty())
		{
			bingoTabs.addTo(this, view);
		}

		if (!session.otherSignups().isEmpty())
		{
			add(buildSectionTitle("Events on your other characters"));
			JPanel others = createCard();

			for (Session.OtherSignup other : session.otherSignups())
			{
				others.add(createSplitRow(createLabel(other.bingo, FontManager.getRunescapeSmallFont(), Color.WHITE),
					createLabel(other.rsn, FontManager.getRunescapeSmallFont(), MUTED)));
			}

			others.add(createWrappedLabel("To play in an event, log in on the character listed beside the event.", MUTED));
			add(others);
		}
	}

	private static JComponent buildSentRow(SentEvent sent)
	{
		JPanel row = new JPanel(new DynamicGridLayout(0, 1, 0, 2));
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		row.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 3, 0, 0, resultColor(sent.getResult())),
			new EmptyBorder(5, 7, 5, 7)));
		row.add(createSplitRow(createLabel(sent.getEvent().label(), FontManager.getRunescapeSmallFont(), Color.WHITE),
			createLabel(TIME_FORMAT.format(sent.getAt()), FontManager.getRunescapeSmallFont(), MUTED)));
		row.add(createWrappedLabel(sent.getOutcome(),
			sent.getResult() == SendResult.FAILED ? Brand.DESTRUCTIVE : MUTED));
		return row;
	}

	private static Color resultColor(SendResult result)
	{
		switch (result)
		{
			case DONE:
				return Brand.SUCCESS;
			case RETRYING:
				return Brand.GOLD;
			case FAILED:
				return Brand.DESTRUCTIVE;
			default:
				return ColorScheme.MEDIUM_GRAY_COLOR;
		}
	}

	/** Something the website's staff are telling everyone: when the website will be down, for one. */
	private static JComponent buildNotice(String message)
	{
		JPanel card = createCard();
		card.add(createLabel("From Spooned", FontManager.getRunescapeSmallFont(), MUTED));
		card.add(createWrappedLabel(message, Color.WHITE));
		return card;
	}

	private static JComponent buildWarning(String warning)
	{
		JPanel card = new JPanel(new DynamicGridLayout(0, 1, 0, 2));
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 3, 0, 0, Brand.GOLD),
			new EmptyBorder(6, 7, 6, 7)));
		card.add(createWrappedLabel(warning, Color.WHITE));
		return card;
	}

	private static JComponent buildSectionTitle(String title)
	{
		JLabel label = createLabel(title, FontManager.getRunescapeSmallFont(), MUTED);
		label.setBorder(new EmptyBorder(8, 0, 0, 0));
		return label;
	}
}

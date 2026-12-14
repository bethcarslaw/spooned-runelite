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
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import static rs.spooned.PanelComponents.MUTED;
import static rs.spooned.PanelComponents.createCard;
import static rs.spooned.PanelComponents.createLabel;
import static rs.spooned.PanelComponents.createWrappedLabel;

/**
 * The test client's panel. Pick a running event and a player on a team, and
 * the plugin plays as them, whichever character the tester is logged in to.
 * Then pick one of the event's tiles and press Fake it: the plugin is handed
 * what the game would do to count toward it. The buttons below make up what
 * the website or the game would tell the plugin. Each press goes through
 * {@link Fakes}, so, like the ::spoon commands, it reaches our plugin and
 * nothing else.
 */
class SpoonedTestPanel extends PluginPanel
{
	private static final int LABEL_WIDTH = 40;
	private static final String LIVE_WEBSITE = "https://spooned.rs";

	/** The player list's first entry: the plugin plays as the character logged in to. */
	static final StandIns.Player MYSELF = new StandIns.Player()
	{
		@Override
		public String toString()
		{
			return "Myself";
		}
	};

	/** What the panel shows about the plugin, read on the client thread. */
	static final class State
	{
		boolean pluginOn;
		boolean paired;
		boolean loggedIn;
		/** The plugin talks to the live website, where the game buttons would reach real events. */
		boolean live;
		/** The event and teams the made-up news names: the first board's, when there is one. */
		String event = "Test event";
		News.Named team = Fakes.named("Test team", null);
		News.Named rival = Fakes.named("Rival team", null);

		/** Call on the client thread: the plugin's state is read and written there. */
		static State of(SpoonedPlugin spooned, SpoonedConfig config, boolean loggedIn)
		{
			State state = new State();
			state.pluginOn = spooned != null;
			state.paired = !config.token().isEmpty();
			state.loggedIn = loggedIn;
			state.live = config.website().trim().startsWith(LIVE_WEBSITE);

			if (spooned == null || spooned.getBoards().isEmpty())
			{
				return state;
			}

			Boards.Board board = spooned.getBoards().get(0);
			state.event = board.bingo != null && board.bingo.name != null ? board.bingo.name : state.event;

			if (board.team != null && board.team.name != null)
			{
				state.team = Fakes.named(board.team.name, board.team.number);
			}

			for (Boards.Standing standing : board.standings())
			{
				if (!standing.yours && standing.team != null && standing.team.name != null)
				{
					state.rival = Fakes.named(standing.team.name, standing.team.number);
					break;
				}
			}

			return state;
		}
	}

	private final SpoonedTestCommandsPlugin plugin;

	private final JComboBox<StandIns.Event> eventBox = new JComboBox<>();
	private final JComboBox<StandIns.Player> playerBox = new JComboBox<>();
	private final JLabel status = createWrappedLabel("Loading the events.", MUTED);
	private final JComboBox<StandIns.Tile> tileBox = new JComboBox<>();
	private final JLabel tileFake = createWrappedLabel("", MUTED);
	private final JButton fakeIt = button("Fake it", this::fakeTile);
	private final JLabel result = createWrappedLabel("", Color.WHITE);

	/** Set while the lists are filled in code, so filling them does not play as anyone. */
	private boolean filling;
	/** The player played as, and their event's tiles; null while playing as the logged-in character. */
	private StandIns.StandIn standIn;
	private State state = new State();
	/** How often each tile has been faked, so the next press makes the next item, kill or lap. */
	private final Map<String, Integer> presses = new HashMap<>();

	SpoonedTestPanel(SpoonedTestCommandsPlugin plugin)
	{
		this.plugin = plugin;

		eventBox.addActionListener(e ->
		{
			if (!filling)
			{
				showPlayers((StandIns.Event) eventBox.getSelectedItem(), null);
			}
		});
		playerBox.addActionListener(e ->
		{
			if (!filling)
			{
				choose((StandIns.Player) playerBox.getSelectedItem());
			}
		});
		tileBox.addActionListener(e -> showTileFake());
		result.setVisible(false);

		JPanel who = createCard();
		who.add(createLabel("Spooned test panel", FontManager.getRunescapeBoldFont(), Color.WHITE));
		who.add(field("Event", eventBox));
		who.add(field("Player", playerBox));
		who.add(status);
		add(who);

		JPanel tile = createCard();
		tile.add(field("Tile", tileBox));
		tile.add(tileFake);
		tile.add(fakeIt);
		tile.add(result);
		add(tile);

		add(heading("The website says"));
		add(grid(
			news("Approved", story -> Fakes.decision(story, "approved", true)),
			news("Rejected", story -> Fakes.decision(story, "rejected", false)),
			news("Mod question", story -> Fakes.decision(story, "needs_more", false)),
			news("Reversed", story -> Fakes.decision(story, "reversed", false)),
			news("Teammate tile", Fakes::teammateTile),
			news("Team line", Fakes::teamLine),
			news("Full board", Fakes::fullBoard),
			news("1st place", Fakes::lead),
			news("1 hour left", Fakes::lastHour),
			news("Event ended", Fakes::ended),
			news("GZ", Fakes::gz),
			news("Sign-up", story -> Fakes.signup(story, true)),
			news("Tiles opened", Fakes::tilesOpened),
			news("Random event", Fakes::randomEvent),
			button("Event code", () ->
			{
				Fakes.Story story = story();
				plugin.fake(fakes -> fakes.newCode(story, "WOLF-42"));
			})));

		add(heading("The game"));
		add(grid(
			button("Log out", () -> plugin.fake(Fakes::logout)),
			button("World hop", () -> plugin.fake(Fakes::hop)),
			button("Death", () -> plugin.fake(Fakes::death)),
			button("Player kill", () -> plugin.fake(Fakes::playerKill))));

		showTiles(null);
	}

	@Override
	public void onActivate()
	{
		load();
	}

	/** Asks the website for the events and players again, keeping what is picked. */
	void load()
	{
		plugin.loadEvents(events -> SwingUtilities.invokeLater(() -> showEvents(events)));
		refresh();
	}

	/** Reads the plugin's state again: whether it is on, paired and logged in. */
	void refresh()
	{
		plugin.readState(read -> SwingUtilities.invokeLater(() -> show(read)));
	}

	void show(State read)
	{
		state = read;
		showStatus();
	}

	/** Says what the last press did. Safe from any thread. */
	void showResult(String line)
	{
		SwingUtilities.invokeLater(() ->
		{
			result.setText(wrap(line));
			result.setVisible(true);
		});
	}

	/** Says what went wrong in loading or playing as someone, where the status goes. Safe from any thread. */
	void showProblem(String line)
	{
		SwingUtilities.invokeLater(() -> status.setText(wrap(line)));
	}

	/** The running events, newest first. Picks the one with the player played as, after a restart too. */
	void showEvents(List<StandIns.Event> events)
	{
		String saved = plugin == null ? null : plugin.savedSignup();
		String playing = standIn != null ? currentSignup() : saved;
		StandIns.Event event = (StandIns.Event) eventBox.getSelectedItem();
		StandIns.Event pick = events.isEmpty() ? null : events.get(0);

		for (StandIns.Event candidate : events)
		{
			if (find(candidate, playing) != null || (playing == null && event != null && candidate.id.equals(event.id)))
			{
				pick = candidate;
			}
		}

		filling = true;
		eventBox.setModel(new DefaultComboBoxModel<>(events.toArray(new StandIns.Event[0])));
		eventBox.setSelectedItem(pick);
		filling = false;
		showPlayers(pick, playing);

		// After a restart the plugin still plays as the saved player: ask again for their tiles and a
		// token. A saved player no longer on a team in a running event is let go.
		StandIns.Player again = pick == null ? null : find(pick, playing);

		if (standIn == null && again != null)
		{
			choose(again);
		}
		else if (standIn == null && saved != null)
		{
			choose(MYSELF);
		}

		if (events.isEmpty())
		{
			status.setText(wrap("No running event has players on teams. Start one on the website first."));
		}
	}

	private void showPlayers(StandIns.Event event, String select)
	{
		List<StandIns.Player> players = event == null ? Collections.emptyList() : event.players();
		DefaultComboBoxModel<StandIns.Player> model = new DefaultComboBoxModel<>();
		model.addElement(MYSELF);
		players.forEach(model::addElement);
		StandIns.Player pick = event == null ? null : find(event, select);

		filling = true;
		playerBox.setModel(model);
		playerBox.setSelectedItem(pick == null ? MYSELF : pick);
		filling = false;
	}

	private void choose(StandIns.Player player)
	{
		if (player == null || player == MYSELF)
		{
			showTiles(null);
			plugin.playAsYourself();
			return;
		}

		status.setText(wrap("Playing as " + player.rsn + "..."));
		plugin.playAs(player, answer -> SwingUtilities.invokeLater(() -> showTiles(answer)));
	}

	/** Shows the player played as and their event's tiles; null for the logged-in character. */
	void showTiles(StandIns.StandIn answer)
	{
		List<StandIns.Tile> tiles = answer == null ? Collections.emptyList() : answer.tiles();
		standIn = answer;
		presses.clear();
		tileBox.setModel(new DefaultComboBoxModel<>(tiles.toArray(new StandIns.Tile[0])));
		tileBox.setEnabled(!tiles.isEmpty());
		fakeIt.setEnabled(!tiles.isEmpty());
		showTileFake();
		showStatus();
	}

	private void showTileFake()
	{
		StandIns.Tile tile = (StandIns.Tile) tileBox.getSelectedItem();
		tileFake.setText(wrap(standIn == null ? "Pick a player to fake play toward their event's tiles."
			: tile == null ? "No tile in " + standIn.event + " takes anything the panel can fake."
			: describe(tile.fake)));
		revalidate();
		repaint();
	}

	private void showStatus()
	{
		status.setText(wrap(status(state, standIn)));
	}

	/** Who the plugin plays as, and what is missing for it to play at all. */
	static String status(State read, StandIns.StandIn standIn)
	{
		if (!read.pluginOn)
		{
			return "The Spooned plugin is off. Turn it on in the plugin list.";
		}

		String who = standIn != null ? "Playing as " + standIn.rsn + " (" + standIn.team + ") in " + standIn.event + "."
			: read.live ? "Playing as yourself on the live website: the game buttons would reach real events."
			+ " Pick a player to use your own copy."
			: read.paired ? "Playing as yourself." : "Playing as yourself, not paired. Press Pair in the Spooned panel.";
		return read.loggedIn ? who : who + " Log in to any character.";
	}

	/** What Fake it will do for a tile, before it is pressed. */
	static String describe(StandIns.Fake fake)
	{
		switch (fake == null ? "" : fake.type)
		{
			case "drop":
				if (fake.items().size() == 1)
				{
					StandIns.Item item = fake.items().get(0);
					return "A drop: " + item.item + (item.source == null ? "." : " from " + item.source + ".");
				}

				return "A drop of one of its " + fake.items().size() + " items, the next one each press.";
			case "kill_count":
				return "A " + fake.boss + " kill count line, one higher each press.";
			case "kill_time":
				return "A " + fake.boss + " kill with a new personal best, faster each press.";
			case "lap":
				return "A lap of " + (fake.course == null ? "Ardougne Rooftop" : fake.course)
					+ ". Laps are submitted when you log out.";
			case "raid":
				return "A " + Fakes.raidOf(fake.raid) + " clear" + (fake.under == null ? "." : ", under the tile's time.");
			case "combat_task":
				return "An " + fake.tier.toLowerCase() + " combat task. Tasks are submitted when you log out.";
			case "diary":
				return "The " + fake.tier + " " + (fake.area == null ? SeenChat.DIARY_AREAS.get(0) : fake.area) + " diary.";
			case "valuable_drop":
				return "A Twisted bow drop. Loot is submitted when you log out.";
			case "player_kill":
				return "A player kill. Kills are submitted when you log out.";
			default:
				return "";
		}
	}

	private void fakeTile()
	{
		StandIns.Tile tile = (StandIns.Tile) tileBox.getSelectedItem();

		if (tile == null)
		{
			return;
		}

		int press = presses.merge(tile.name, 1, Integer::sum) - 1;
		plugin.fake(fakes -> fakes.forTile(tile, press));
	}

	private String currentSignup()
	{
		StandIns.Player player = (StandIns.Player) playerBox.getSelectedItem();
		return player == null || player == MYSELF ? null : player.signupId;
	}

	private static StandIns.Player find(StandIns.Event event, String signupId)
	{
		for (StandIns.Player player : event.players())
		{
			if (player.signupId.equals(signupId))
			{
				return player;
			}
		}

		return null;
	}

	private JButton news(String label, Function<Fakes.Story, News.Notice> notice)
	{
		return button(label, () ->
		{
			Fakes.Story story = story();
			plugin.fake(fakes -> fakes.news(notice.apply(story)));
		});
	}

	/** The news names the event, team and tile picked here, and a teammate from the list. */
	private Fakes.Story story()
	{
		StandIns.Tile tile = (StandIns.Tile) tileBox.getSelectedItem();
		String tileName = tile == null ? "Zulrah uniques" : tile.name;
		String claim = tile != null && tile.fake != null && !tile.fake.items().isEmpty() ? tile.fake.items().get(0).item : tileName;
		String event = standIn == null ? state.event : standIn.event;
		News.Named team = standIn == null ? state.team : Fakes.named(standIn.team, state.team.number);
		return new Fakes.Story(event, team, state.rival, tileName, claim, "The drop is not in the screenshot.", teammate());
	}

	private String teammate()
	{
		StandIns.Event event = (StandIns.Event) eventBox.getSelectedItem();

		if (standIn != null && event != null)
		{
			for (StandIns.Player player : event.players())
			{
				if (player.team.equals(standIn.team) && !player.rsn.equals(standIn.rsn))
				{
					return player.rsn;
				}
			}
		}

		return "Iron Kestrel";
	}

	private static JComponent heading(String title)
	{
		JLabel label = createLabel(title, FontManager.getRunescapeBoldFont(), Color.WHITE);
		label.setBorder(new EmptyBorder(8, 0, 0, 0));
		return label;
	}

	private static JComponent grid(JButton... buttons)
	{
		JPanel grid = new JPanel(new GridLayout(0, 2, 4, 4));
		grid.setOpaque(false);

		for (JButton button : buttons)
		{
			// Half the panel's width holds "Teammate tile" only with narrow margins
			button.setMargin(new Insets(4, 1, 4, 1));
			grid.add(button);
		}

		return grid;
	}

	private static JComponent field(String label, JComponent input)
	{
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setOpaque(false);
		JLabel name = createLabel(label, FontManager.getRunescapeSmallFont(), MUTED);
		name.setPreferredSize(new Dimension(LABEL_WIDTH, name.getPreferredSize().height));
		row.add(name, BorderLayout.WEST);
		row.add(input, BorderLayout.CENTER);
		return row;
	}

	private static JButton button(String label, Runnable onClick)
	{
		JButton button = new JButton(label);
		button.setFocusable(false);
		button.addActionListener(e -> onClick.run());
		return button;
	}

	private static String wrap(String text)
	{
		return createWrappedLabel(text, MUTED).getText();
	}
}

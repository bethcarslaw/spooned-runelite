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

import com.google.inject.Provides;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Named;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.task.Schedule;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.Text;

/**
 * Connects the game to the bingos a player is in on spooned.rs.
 *
 * Nothing is sent until the player pairs the plugin with their account. After
 * that the plugin asks the server which bingos the logged-in character is in,
 * and sends only what those bingos use: a logout or world hop, which is when
 * the hiscores update and stats can be read again, and as claims the drops,
 * collection log items and personal bests that a tile takes, and the laps,
 * raid clears, combat tasks, diaries, loot value and kills a tile counts
 * ({@link SeenWatcher}). A claim is never approved automatically. A mod of the
 * bingo decides each one.
 * A player who switches on "Share my big drops" also sends the drops no tile
 * takes that an event posts in its Discord server; those are never claims.
 *
 * All plugin state is read and written on the client thread. Responses from
 * the server and clicks in the panel are moved onto it.
 */
@Slf4j
@PluginDescriptor(
	name = "Spooned",
	description = "Connects you to your OSRS event: submits drops, laps, raid clears, combat tasks, diaries,"
		+ " loot and kills on the board as claims for a mod to check, keeps your stats current, and shows the event"
		+ " code on screen.",
	tags = {"bingo", "event", "loot", "drops", "stats", "collection log", "personal best", "event code", "agility",
		"raids", "combat achievements", "diary", "pvp", "spooned"}
)
public class SpoonedPlugin extends Plugin
{
	/** How long a session response is used before it is fetched again. */
	private static final Duration SESSION_LIFETIME = Duration.ofMinutes(5);

	/** Opening the panel refreshes a session older than this. */
	private static final Duration PANEL_REFRESH = Duration.ofMinutes(1);

	/** Minimum time between logout reports. The server reads the hiscores far less often. */
	private static final long LOGOUT_INTERVAL_MS = 60_000;

	private static final int NAVIGATION_PRIORITY = 8;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private EventBus eventBus;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private ConfigManager configManager;

	@Inject
	private SpoonedConfig config;

	@Inject
	private SpoonedApi api;

	@Inject
	private EventCodeOverlay eventCodeOverlay;

	@Inject
	private PinnedTilesOverlay pinnedTilesOverlay;

	@Inject
	private SpotlightOverlay spotlightOverlay;

	@Inject
	private Pictures pictures;

	@Inject
	private Screenshots screenshots;

	@Inject
	private DropWatcher dropWatcher;

	@Inject
	private SeenWatcher seenWatcher;

	@Inject
	private EventSender sender;

	@Inject
	private PairingFlow pairingFlow;

	@Inject
	private NewsFeed newsFeed;

	@Inject
	private PanelActions panelActions;

	@Inject
	@Named("developerMode")
	private boolean developerMode;

	private SpoonedPanel panel;
	private NavigationButton navigationButton;

	/** The logged-in account, once its name is known. */
	@Getter(AccessLevel.PACKAGE)
	private Account account;
	/** The server's last response about that account, and when it arrived. */
	@Getter(AccessLevel.PACKAGE)
	private Session session;
	private Instant sessionAt;
	/** Why there is no session to show, while the request for it is failing. */
	private String sessionError;
	/** What is worth sending for the bingos in the session. */
	@Getter(AccessLevel.PACKAGE)
	private Watch watch = Watch.NONE;

	/** Display name of the Spooned account this install is paired to. */
	private String pairedTo;
	/** Epoch milliseconds of the last logout report. */
	private long logoutSentAt;
	/**
	 * The UTC day a new event code was asked for when the day turned, so the
	 * tick asks once. Should that answer not come, the minute's check asks again.
	 */
	private String codeDayAsked;

	@Provides
	SpoonedConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(SpoonedConfig.class);
	}

	@Override
	protected void startUp()
	{
		panel = new SpoonedPanel(panelActions, pictures);
		navigationButton = NavigationButton.builder()
			.tooltip("Spooned")
			.icon(ImageUtil.loadImageResource(getClass(), "panel_icon.png"))
			.priority(NAVIGATION_PRIORITY)
			.panel(panel)
			.build();

		clientToolbar.addNavigation(navigationButton);
		overlayManager.add(eventCodeOverlay);
		overlayManager.add(pinnedTilesOverlay);
		overlayManager.add(spotlightOverlay);
		eventBus.register(dropWatcher);
		eventBus.register(seenWatcher);
		clientThread.invokeLater(() ->
		{
			dropWatcher.start();
			updatePanel();
		});
	}

	@Override
	protected void shutDown()
	{
		eventBus.unregister(dropWatcher);
		eventBus.unregister(seenWatcher);
		clientToolbar.removeNavigation(navigationButton);
		overlayManager.remove(eventCodeOverlay);
		overlayManager.remove(pinnedTilesOverlay);
		overlayManager.remove(spotlightOverlay);
		clientThread.invokeLater(() ->
		{
			pairingFlow.reset();
			clearPairing();
			sender.reset();
			clearAccount();
		});
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		// The player's name is not set on the tick the game reports LOGGED_IN.
		if (account == null)
		{
			detectAccount();
		}

		// An event with a new code each day changes it at 00:00 UTC: ask for the new one at once,
		// so screenshots taken just after midnight show it.
		String today = EventCodeDays.today(Instant.now());

		if (session != null && !today.equals(codeDayAsked) && EventCodeDays.anyStale(session, today))
		{
			codeDayAsked = today;
			refreshSession();
		}

		newsFeed.tick(Instant.now());
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged changed)
	{
		GameState state = changed.getGameState();

		if (state != GameState.LOGIN_SCREEN && state != GameState.HOPPING)
		{
			return;
		}

		// A session of laps, tasks, loot or kills ends here, and is submitted as one claim.
		if (account != null)
		{
			seenWatcher.endSessions(state == GameState.HOPPING ? PlaySession.HOP : PlaySession.LOGOUT);
		}

		long now = System.currentTimeMillis();

		if (account != null && watch.wantsLogout() && now - logoutSentAt >= LOGOUT_INTERVAL_MS)
		{
			logoutSentAt = now;
			sender.reportLogout(account);
		}

		// A hop keeps the account. The login screen may be followed by another one.
		if (state == GameState.LOGIN_SCREEN)
		{
			clearAccount();
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged changed)
	{
		if (!SpoonedConfig.GROUP.equals(changed.getGroup()))
		{
			return;
		}

		// A config change arrives on the thread that made it.
		clientThread.invokeLater(() ->
		{
			// A developer pointed the plugin at another copy of the website. A token
			// and a pairing request are only valid where they were issued.
			if (developerMode && SpoonedConfig.WEBSITE_KEY.equals(changed.getKey()))
			{
				pairingFlow.reset();

				if (api.isPaired())
				{
					clearPairing();
					api.forgetToken();
				}
			}

			updatePanel();
		});
	}

	/** Each RuneLite profile has settings of its own, so each has a pairing of its own. */
	@Subscribe
	public void onProfileChanged(ProfileChanged changed)
	{
		clientThread.invokeLater(() ->
		{
			pairingFlow.reset();
			clearPairing();
			refreshSession();
			updatePanel();
		});
	}

	@Schedule(period = 1, unit = ChronoUnit.MINUTES)
	public void keepSessionCurrent()
	{
		// A failed request is retried every minute. A session is refreshed only while
		// the character is signed up to a bingo: otherwise it is fetched at login and
		// when the panel is opened, and the server is left alone. An event code for a
		// day that has passed is asked for again until the new day's arrives.
		if (session == null || (!session.bingos().isEmpty() && isSessionOlderThan(SESSION_LIFETIME))
			|| EventCodeDays.anyStale(session, EventCodeDays.today(Instant.now())))
		{
			refreshSession();
		}

		if (session != null)
		{
			// Other teams' progress is not sent as news, so the boards are polled.
			newsFeed.refreshBoards();
			// Redraw so the panel's countdowns move.
			updatePanel();
		}
	}

	@Schedule(period = 10, unit = ChronoUnit.SECONDS)
	public void retryFailed()
	{
		sender.retryQueued();
		// Both restart here once a failure's delay has passed.
		newsFeed.pollNews();
		pairingFlow.poll();
	}

	private void detectAccount()
	{
		Player player = client.getLocalPlayer();
		long accountHash = client.getAccountHash();

		if (player != null && player.getName() != null && accountHash != -1)
		{
			// Text.sanitize replaces the non-breaking spaces the game uses in names.
			loggedIn(Account.of(Text.sanitize(player.getName()), accountHash));
		}
	}

	void loggedIn(Account account)
	{
		this.account = account;
		seenWatcher.loggedIn();
		refreshSession();
		updatePanel();
	}

	void refreshSession()
	{
		if (account == null || !api.isPaired())
		{
			return;
		}

		Account requested = account;

		api.session(requested, new SpoonedApi.Listener<Session>()
		{
			@Override
			public void succeeded(Session answer)
			{
				// Logged out, or into another account, before the response arrived.
				if (requested != account)
				{
					return;
				}

				Session before = session;
				session = answer;
				sessionAt = Instant.now();
				sessionError = null;
				pairedTo = answer.displayName;
				setWatch(Watch.of(answer));

				// Said whatever the chat settings: the code is what the player's screenshots must show.
				for (String line : EventCodeDays.changes(before, answer))
				{
					sendChatMessage(line);
				}

				newsFeed.pollNews();
				newsFeed.refreshBoards();
				updatePanel();
			}

			@Override
			public void failed(SpoonedApi.Failure failure, String message)
			{
				if (failure == SpoonedApi.Failure.NOT_PAIRED)
				{
					pairingLost();
					return;
				}

				log.debug("Session request failed: {} {}", failure, message);

				// An earlier session stays in use until a new one arrives.
				if (requested == account && session == null)
				{
					sessionError = sessionProblem(failure, message);
					updatePanel();
				}
			}
		});
	}

	private boolean isSessionOlderThan(Duration age)
	{
		return sessionAt == null || sessionAt.plus(age).isBefore(Instant.now());
	}

	/** Why the panel has no bingos to show, in words for the player. */
	static String sessionProblem(SpoonedApi.Failure failure, String message)
	{
		if (failure == SpoonedApi.Failure.UNREACHABLE)
		{
			return "Could not reach the website. The plugin tries again every minute.";
		}

		return (message != null ? message : "The website could not load your events.")
			+ " The plugin tries again every minute.";
	}

	/** "Try again" in the panel, under why there is nothing to show. */
	void retrySession()
	{
		sessionError = null;
		updatePanel();
		refreshSession();
	}

	void panelOpened()
	{
		// The player may be looking for a bingo they have just signed up to.
		if (session != null && isSessionOlderThan(PANEL_REFRESH))
		{
			refreshSession();
		}
	}

	List<Boards.Board> getBoards()
	{
		return newsFeed.boards();
	}

	/**
	 * Whether what the character does now can count: it is known who is
	 * playing, on a world whose play counts. Leagues, Deadman and the like
	 * have drops and kill counts of their own, which no event asks for.
	 */
	boolean isWatching()
	{
		return account != null && Worlds.countsOnHiscores(client.getWorldType());
	}

	/** Whether the logged-in character is on a team in a live bingo. */
	boolean isPlaying()
	{
		if (account == null || session == null || !api.isPaired())
		{
			return false;
		}

		for (Session.Bingo bingo : session.bingos())
		{
			if (bingo.isPlaying())
			{
				return true;
			}
		}

		return false;
	}

	/**
	 * Adds a line to the chat box as a CONSOLE message. Other plugins do not
	 * parse that type as game chat, so nothing that reads kill counts or
	 * personal bests from chat can mistake it for one.
	 */
	void sendChatMessage(String line)
	{
		String message = new ChatMessageBuilder()
			.append(ChatColorType.HIGHLIGHT)
			.append("Spooned: ")
			.append(ChatColorType.NORMAL)
			.append(line)
			.build();

		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.CONSOLE)
			.runeLiteFormattedMessage(message)
			.build());
	}

	/** Shows a big moment at the top of the game screen, after any already showing. */
	void spotlight(Spotlight spotlight)
	{
		spotlightOverlay.show(spotlight);
	}

	/** Called once the player has approved a pairing request and the token is stored. */
	void paired(String displayName)
	{
		pairedTo = displayName;
		refreshSession();
		updatePanel();
	}

	void unpair()
	{
		clearPairing();
		api.unpair();
		updatePanel();
	}

	/** The server rejected the token, most likely because the player unpaired this install on the website. */
	void pairingLost()
	{
		clearPairing();
		api.forgetToken();
		pairingFlow.fail("This computer is no longer paired. Press Pair to pair the plugin again.");
	}

	/**
	 * Drops what belongs to the pairing: its events, and what was recorded and
	 * waits to be sent for them. Answers and screenshots still to come are
	 * called off, so that nothing is sent afterwards.
	 */
	private void clearPairing()
	{
		api.cancelAll();
		screenshots.cancelAll();
		pairedTo = null;
		clearSession();
		sender.clearQueue();
		seenWatcher.dropSessions();
	}

	void clearAccount()
	{
		account = null;
		clearSession();
		dropWatcher.reset();
		seenWatcher.reset();
		updatePanel();
	}

	private void clearSession()
	{
		session = null;
		sessionAt = null;
		sessionError = null;
		newsFeed.reset();
		spotlightOverlay.clear();
		setWatch(Watch.NONE);
	}

	private void setWatch(Watch watch)
	{
		this.watch = watch;
		eventCodeOverlay.update(watch);
	}

	/** The player's pins, kept in the plugin's config so that they persist, and sent nowhere. */
	Pins pins()
	{
		return Pins.parse(config.pinnedTiles()).withoutClosedContracts(newsFeed.boards());
	}

	void savePins(Pins pins)
	{
		configManager.setConfiguration(SpoonedConfig.GROUP, SpoonedConfig.PINS_KEY, pins.serialize());
		updatePanel();
	}

	/** Moves the panel's countdown of a random event on, between redraws. */
	void tickPanel()
	{
		panel.tick();
	}

	/** Redraws the panel and the pinned tiles overlay from the current state. */
	void updatePanel()
	{
		Pins pins = pins();
		List<Boards.Board> boards = newsFeed.boards();
		pinnedTilesOverlay.update(boards, pins);

		panel.refresh(SpoonedPanel.View.builder()
			.paired(api.isPaired())
			.pairing(pairingFlow.isStarting())
			.pairingCode(pairingFlow.code())
			.approvalAddress(api.approvalAddress())
			.pairedTo(pairedTo)
			.problem(pairingFlow.getError())
			.rsn(account == null ? null : account.name)
			.session(session)
			.sessionProblem(sessionError)
			.codeColor(config.eventCodeColor())
			.now(Instant.now())
			.warnings(dropWatcher.warnings())
			.sent(sender.sent())
			.boards(boards)
			.pins(pins)
			.sessions(seenWatcher.cards())
			.build());
	}
}

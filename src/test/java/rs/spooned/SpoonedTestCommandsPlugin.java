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

import com.google.gson.Gson;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.inject.Inject;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.events.CommandExecuted;
import net.runelite.api.events.GameTick;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;
import okhttp3.OkHttpClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * For trying the plugin without the luck: a side panel of buttons, and chat
 * commands, that make the events a real drop, kill or message would, and
 * hand them to our plugin alone ({@link Fakes}, {@link SpoonedTestPanel}).
 *
 * They are never posted on RuneLite's event bus or added to the chat box,
 * because every installed plugin hears those: a faked drop would reach loot
 * trackers that send it on (RuneProfile did), and a faked personal best
 * would reach RuneLite's own kill count lookups. Our plugin is found among
 * those running and called directly. Lives with the tests, so it
 * is never part of the plugin players install; {@link SpoonedPluginTest}
 * loads it beside the real one.
 *
 * <pre>
 * ::spoon loot Tanzanite fang from Zulrah   a drop, as the Loot Tracker reports it
 * ::spoon clog Pet snakeling                the game's new collection log message
 * ::spoon pet Baby mole                     the game's pet message, then the collection log naming the pet
 * ::spoon pb 1:42.60 Vorkath                a kill count and a new personal best
 * ::spoon kill 1:42.60 Vorkath              a kill count and a kill time that is not a personal best
 * ::spoon kc 312 Vorkath                    the game's kill count line, with this count
 * ::spoon lap 1216 Ardougne Rooftop         the game's lap count line for a course
 * ::spoon game Theatre of Blood total completion time: 24:01.20 (new personal best)
 *                                           any line, as the game itself sends it
 * ::spoon notice Congratulations - your raid is complete!Team size: Solo Duration: 36:04.60 (new personal best)
 *                                           any line, as the notification Chambers of Xeric tells of a clear with
 * ::spoon death                             the player's own death, as in a raid
 * ::spoon pk                                a player kill, with the player's own character as the one killed
 * ::spoon website http://localhost:5173     the copy of the website the plugin talks to
 * </pre>
 *
 * The last one sets the plugin's hidden website setting, which the plugin
 * reads in developer mode only. That is how this client runs, and how no
 * player's does.
 */
@PluginDescriptor(
	name = "Spooned test commands",
	description = "A panel of buttons and ::spoon commands that fake drops, kill counts, raid clears, the website's news"
		+ " and more, for our plugin only, for testing",
	developerPlugin = true
)
public class SpoonedTestCommandsPlugin extends Plugin
{
	private static final String USAGE = "::spoon loot <item> from <source>, ::spoon clog <item>, ::spoon pet <pet>,"
		+ " ::spoon pb <m:ss.hh> <boss>, ::spoon kill <m:ss.hh> <boss>, ::spoon kc <count> <boss>, ::spoon lap <count> <course>,"
		+ " ::spoon game <line>, ::spoon notice <line>, ::spoon death, ::spoon pk, ::spoon website <url>";

	private static final Logger log = LoggerFactory.getLogger(SpoonedTestCommandsPlugin.class);

	/** Below the Spooned panel's own button in the sidebar. */
	private static final int NAVIGATION_PRIORITY = 9;

	/** This plugin's own settings: the player it plays as, which a restart keeps. */
	static final String GROUP = "spoonedtest";
	private static final String STAND_IN_SIGNUP = "standInSignup";
	private static final String STAND_IN_NAME = "standInName";
	private static final String STAND_IN_KEY = "standInKey";

	private static final String LIVE_WEBSITE = "https://spooned.rs";
	/** Where `pnpm dev` serves the website, with the API behind it. */
	private static final String LOCAL_WEBSITE = "http://localhost:5173";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ItemManager itemManager;

	@Inject
	private PluginManager pluginManager;

	@Inject
	private ConfigManager configManager;

	@Inject
	private OkHttpClient okHttpClient;

	@Inject
	private Gson gson;

	private SpoonedTestPanel panel;
	private NavigationButton navigationButton;
	private StandIns standIns;

	/**
	 * The player the plugin plays as, kept in this plugin's own settings so a
	 * restart of the test client plays as them again. Null while the plugin
	 * plays as the logged-in character.
	 */
	private Account standIn;
	/**
	 * The plugin's own token from before the first stand-in, given back by
	 * "Play as yourself again". Kept in memory only, so after a restart there
	 * is none to give back and the tester pairs again.
	 */
	private String ownToken;

	@Override
	protected void startUp()
	{
		standIns = new StandIns(okHttpClient, gson);
		String name = configManager.getConfiguration(GROUP, STAND_IN_NAME);
		String key = configManager.getConfiguration(GROUP, STAND_IN_KEY);
		standIn = name == null || key == null ? null : new Account(name, key);
		panel = new SpoonedTestPanel(this);
		panel.load();
		// The Spooned icon in grey, so the two buttons are told apart
		navigationButton = NavigationButton.builder()
			.tooltip("Spooned test panel")
			.icon(ImageUtil.grayscaleImage(ImageUtil.loadImageResource(SpoonedPlugin.class, "panel_icon.png")))
			.priority(NAVIGATION_PRIORITY)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navigationButton);
	}

	@Override
	protected void shutDown()
	{
		clientToolbar.removeNavigation(navigationButton);
		panel = null;
	}

	/**
	 * Logs our plugin in as the stand-in whenever it has anyone else, which is
	 * after a login and after either plugin starts. The game must still be
	 * logged in: the chat, notifications and overlays need it.
	 */
	@Subscribe
	public void onGameTick(GameTick tick)
	{
		SpoonedPlugin spooned = spooned();

		if (standIn != null && spooned != null && spooned.getAccount() != standIn)
		{
			spooned.clearAccount();
			spooned.loggedIn(standIn);
		}
	}

	@Subscribe
	public void onCommandExecuted(CommandExecuted command)
	{
		String[] args = command.getArguments();

		if (!"spoon".equals(command.getCommand()))
		{
			return;
		}

		boolean alone = args.length == 1 && ("death".equalsIgnoreCase(args[0]) || "pk".equalsIgnoreCase(args[0]));

		if (args.length < 2 && !alone)
		{
			say(USAGE);
			return;
		}

		String rest = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
		String after = args.length < 3 ? "" : String.join(" ", Arrays.copyOfRange(args, 2, args.length));

		if ("website".equals(args[0].toLowerCase(Locale.ROOT)))
		{
			setWebsite(rest);
			return;
		}

		Fakes fakes = fakes();

		if (fakes == null)
		{
			say("Turn the Spooned plugin on first.");
			return;
		}

		switch (args[0].toLowerCase(Locale.ROOT))
		{
			case "loot":
				int from = rest.toLowerCase(Locale.ROOT).indexOf(" from ");
				// Real loot always says where it came from, and tiles often ask
				say(from < 0 ? "Say where it came from, as the Loot Tracker would: ::spoon loot Twisted bow from Chambers of Xeric"
					: fakes.drop(rest.substring(0, from), rest.substring(from + " from ".length())));
				break;
			case "clog":
				say(fakes.collectionLog(rest));
				break;
			case "pet":
				say(fakes.pet(rest));
				break;
			case "pb":
				say(fakes.killTime(after, args[1], true));
				break;
			case "kill":
				say(fakes.killTime(after, args[1], false));
				break;
			case "kc":
				say(fakes.killCount(after, args[1]));
				break;
			case "lap":
				say(fakes.lap(after, args[1]));
				break;
			case "game":
				say(fakes.gameLine(rest));
				break;
			case "notice":
				say(fakes.noticeLine(rest));
				break;
			case "death":
				say(fakes.death());
				break;
			case "pk":
				say(fakes.playerKill());
				break;
			default:
				say(USAGE);
		}
	}

	/** Runs a fake from the panel on the client thread, and says what it did in chat and in the panel. */
	void fake(Function<Fakes, String> fake)
	{
		clientThread.invokeLater(() ->
		{
			Fakes fakes = fakes();
			String line = fakes == null ? "Turn the Spooned plugin on first." : fake.apply(fakes);
			say(line);

			if (panel != null)
			{
				panel.showResult(line);
			}
		});
	}

	/** Reads what the panel shows on the client thread, where the plugin's state lives. */
	void readState(Consumer<SpoonedTestPanel.State> read)
	{
		clientThread.invokeLater(() -> read.accept(SpoonedTestPanel.State.of(spooned(),
			configManager.getConfig(SpoonedConfig.class), client.getLocalPlayer() != null)));
	}

	/**
	 * The copy of the website the panel plays on: the one the plugin talks to,
	 * unless that is the live website, which has no players to play as.
	 */
	private String website()
	{
		String website = configManager.getConfig(SpoonedConfig.class).website().trim();
		return website.isEmpty() || website.startsWith(LIVE_WEBSITE) ? LOCAL_WEBSITE : website;
	}

	/** The running events and the players on their teams, or the problem in the panel. */
	void loadEvents(Consumer<List<StandIns.Event>> show)
	{
		standIns.events(website(), new StandIns.Answer<List<StandIns.Event>>()
		{
			@Override
			public void got(List<StandIns.Event> events)
			{
				show.accept(events);
			}

			@Override
			public void failed(String why)
			{
				problem(why);
			}
		});
	}

	/** The sign-up played as, kept over a restart, or null while playing as the logged-in character. */
	String savedSignup()
	{
		return configManager.getConfiguration(GROUP, STAND_IN_SIGNUP);
	}

	/**
	 * Pairs our plugin to the player's account and plays as their character,
	 * whichever character the tester is logged in to, then hands the panel
	 * their event's tiles. The website makes the token: only a developer's
	 * copy will.
	 */
	void playAs(StandIns.Player player, Consumer<StandIns.StandIn> show)
	{
		String website = website();

		standIns.playAs(website, player.signupId, new StandIns.Answer<StandIns.StandIn>()
		{
			@Override
			public void got(StandIns.StandIn answer)
			{
				clientThread.invokeLater(() ->
				{
					SpoonedPlugin spooned = spooned();

					if (spooned == null)
					{
						problem("The Spooned plugin is off. Turn it on in the plugin list.");
						return;
					}

					// The tester's own pairing, kept from before the first stand-in only
					if (standIn == null)
					{
						String token = configManager.getConfiguration(SpoonedConfig.GROUP, SpoonedConfig.TOKEN_KEY);
						ownToken = token == null ? "" : token;
					}

					standIn = new Account(answer.rsn, answer.accountKey);
					configManager.setConfiguration(GROUP, STAND_IN_SIGNUP, player.signupId);
					configManager.setConfiguration(GROUP, STAND_IN_NAME, answer.rsn);
					configManager.setConfiguration(GROUP, STAND_IN_KEY, answer.accountKey);
					// The next tick logs our plugin in as them
					spooned.clearAccount();

					// The plugin forgets its token a moment after its website changes, on a
					// later turn of the client thread. The token goes in after that.
					if (!website.equals(configManager.getConfig(SpoonedConfig.class).website().trim()))
					{
						configManager.setConfiguration(SpoonedConfig.GROUP, SpoonedConfig.WEBSITE_KEY, website);
					}

					clientThread.invokeLater(() ->
					{
						configManager.setConfiguration(SpoonedConfig.GROUP, SpoonedConfig.TOKEN_KEY, answer.token);
						show.accept(answer);
						refreshSoon();
					});
				});
			}

			@Override
			public void failed(String why)
			{
				problem(why);
			}
		});
	}

	/** Plays as the logged-in character again, paired as before the first stand-in. */
	void playAsYourself()
	{
		clientThread.invokeLater(() ->
		{
			configManager.unsetConfiguration(GROUP, STAND_IN_SIGNUP);
			configManager.unsetConfiguration(GROUP, STAND_IN_NAME);
			configManager.unsetConfiguration(GROUP, STAND_IN_KEY);

			if (standIn == null)
			{
				return;
			}

			standIn = null;

			if (ownToken != null && !ownToken.isEmpty())
			{
				configManager.setConfiguration(SpoonedConfig.GROUP, SpoonedConfig.TOKEN_KEY, ownToken);
			}
			else
			{
				// The token was the stand-in's, and the tester's own is not known after a restart
				configManager.unsetConfiguration(SpoonedConfig.GROUP, SpoonedConfig.TOKEN_KEY);
			}

			ownToken = null;
			SpoonedPlugin spooned = spooned();

			if (spooned != null)
			{
				spooned.clearAccount();
			}

			refreshSoon();
		});
	}

	/** Says what went wrong where the panel's status goes, and in the log for a developer. */
	private void problem(String why)
	{
		log.warn("Test panel: {}", why);

		if (panel != null)
		{
			panel.showProblem(why);
		}
	}

	/** Refreshes the panel now, and again once the plugin has had time to ask for the new session. */
	private void refreshSoon()
	{
		if (panel == null)
		{
			return;
		}

		panel.refresh();
		javax.swing.Timer later = new javax.swing.Timer(3000, e ->
		{
			if (panel != null)
			{
				panel.refresh();
			}
		});
		later.setRepeats(false);
		later.start();
	}

	/** Sets the plugin's hidden website setting, which it reads in developer mode only. */
	private void setWebsite(String address)
	{
		configManager.setConfiguration(SpoonedConfig.GROUP, SpoonedConfig.WEBSITE_KEY, address);
		clientThread.invokeLater(() -> say("The Spooned plugin now talks to " + address + ". Pair it again."));
	}

	/** Our plugin, while it is on: faked events go to it directly, and to nothing else. */
	private SpoonedPlugin spooned()
	{
		for (Plugin plugin : pluginManager.getPlugins())
		{
			if (plugin instanceof SpoonedPlugin && pluginManager.isPluginEnabled(plugin))
			{
				return (SpoonedPlugin) plugin;
			}
		}

		return null;
	}

	private Fakes fakes()
	{
		SpoonedPlugin spooned = spooned();
		return spooned == null ? null : new Fakes(spooned, client, itemManager);
	}

	/** A note to the tester, in the chat box, of a kind no plugin reads. */
	private void say(String message)
	{
		client.addChatMessage(ChatMessageType.CONSOLE, "", message, null);
	}
}

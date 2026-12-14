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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.ScriptID;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.events.ServerNpcLoot;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.client.plugins.loottracker.LootTrackerPlugin;
import net.runelite.client.util.Text;
import net.runelite.http.api.loottracker.LootRecordType;

/**
 * Finds drops worth claiming: loot, new collection log items and personal
 * bests that a tile of a bingo the player is in takes. Kill count lines for
 * bosses a bingo counts from the hiscores are sent too, though they are not
 * claims. For a player who shares big drops, it also finds the drops and pets
 * no tile takes that a bingo posts as big drops.
 *
 * Loot comes from the Loot Tracker's {@link LootReceived}, which covers NPC
 * kills and loot from chests and activities. While the Loot Tracker is off,
 * {@link ServerNpcLoot} is read instead, which covers kills only. New
 * collection log items come from the chat line and the popup, which is the
 * only place a new pet is named. A pet the character has had before is named
 * by the game's untradeable drop line instead.
 *
 * The same loot goes to {@link SeenWatcher} for tiles that count what loot
 * is worth.
 */
@Singleton
class DropWatcher
{
	private final SpoonedPlugin plugin;
	private final Client client;
	private final ClientThread clientThread;
	private final ItemManager itemManager;
	private final PluginManager pluginManager;
	private final SpoonedConfig config;
	private final SeenWatcher seenWatcher;
	private final EventSender sender;

	private final KillTimes killTimes = new KillTimes();
	private final RecentDrops recentDrops = new RecentDrops();
	private final PetNames pets = new PetNames();

	private boolean lootTrackerOn = true;
	/** Tick of the last pickpocket. The server reports its loot the same way as a kill's. */
	private int pickpocketTick = -1;
	/** NOTIFICATION_START has fired; the popup's text is set by the time NOTIFICATION_DELAY does. */
	private boolean popupStarted;
	/** A pet arrived that the game never named, so it could not be claimed. */
	private boolean petUnnamed;
	/** Where the last loot came from, and its tick: a pet's source, which its own message does not say. */
	private String lootSource;
	private int lootTick = -1;
	/** The game's last kill count line, and its tick: which kill a priced drop came from. */
	private GameChat.KillCount lastKill;
	private int lastKillTick = -1;
	/** Tick of the last pet message, to match the pet with loot from about the same time. */
	private int petMessageTick = -1;

	@Inject
	DropWatcher(
		SpoonedPlugin plugin,
		Client client,
		ClientThread clientThread,
		ItemManager itemManager,
		PluginManager pluginManager,
		SpoonedConfig config,
		SeenWatcher seenWatcher,
		EventSender sender)
	{
		this.plugin = plugin;
		this.config = config;
		this.client = client;
		this.clientThread = clientThread;
		this.itemManager = itemManager;
		this.pluginManager = pluginManager;
		this.seenWatcher = seenWatcher;
		this.sender = sender;
	}

	void start()
	{
		lootTrackerOn = isLootTrackerEnabled();
	}

	/** Clears everything tied to the account that was logged in. */
	void reset()
	{
		killTimes.reset();
		recentDrops.clear();
		pickpocketTick = -1;
		popupStarted = false;
		pets.clear();
		petUnnamed = false;
		lootSource = null;
		lootTick = -1;
		lastKill = null;
		lastKillTick = -1;
		petMessageTick = -1;
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (pets.hasExpired(client.getTickCount()))
		{
			String pet = pets.expire();

			if (pet == null)
			{
				petUnnamed = true;
				plugin.updatePanel();
			}
			else
			{
				sharePet(pet);
			}
		}
	}

	@Subscribe
	public void onLootReceived(LootReceived loot)
	{
		// Loot Tracker passes on loot submitted by other plugins with its items as
		// the metadata. Only loot the game itself reported is claimed.
		if (!plugin.isWatching()
			|| loot.getType() == LootRecordType.PLAYER
			|| loot.getType() == LootRecordType.UNKNOWN
			|| loot.getMetadata() instanceof Collection)
		{
			return;
		}

		handleLoot(loot.getName(), loot.getItems());
		// The same loot, for tiles that count what it is worth.
		seenWatcher.loot(loot.getName(), loot.getItems());
	}

	@Subscribe
	public void onServerNpcLoot(ServerNpcLoot loot)
	{
		// Loot Tracker turns this into LootReceived, so it is only read while Loot
		// Tracker is off. Like Loot Tracker, skip the tick of a pickpocket.
		if (!plugin.isWatching() || lootTrackerOn || pickpocketTick == client.getTickCount())
		{
			return;
		}

		String source = Text.removeTags(loot.getComposition().getName());
		handleLoot(source, loot.getItems());
		seenWatcher.loot(source, loot.getItems());
	}

	@Subscribe
	public void onScriptPreFired(ScriptPreFired event)
	{
		if (event.getScriptId() == ScriptID.NOTIFICATION_START)
		{
			popupStarted = true;
		}
		else if (event.getScriptId() == ScriptID.NOTIFICATION_DELAY && popupStarted)
		{
			popupStarted = false;

			if (!plugin.isWatching())
			{
				return;
			}

			if ("Collection log".equalsIgnoreCase(client.getVarcStrValue(VarClientID.NOTIFICATION_TITLE)))
			{
				String item = GameChat.collectionLogPopupItem(
					GameChat.plain(client.getVarcStrValue(VarClientID.NOTIFICATION_MAIN)));

				if (item != null)
				{
					handleCollectionLog(item);
				}
			}
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged changed)
	{
		// The panel warns while the collection log notification is off.
		if (changed.getVarbitId() == VarbitID.OPTION_COLLECTION_NEW_ITEM)
		{
			plugin.updatePanel();
		}
	}

	@Subscribe
	public void onPluginChanged(PluginChanged changed)
	{
		if (changed.getPlugin() instanceof LootTrackerPlugin)
		{
			boolean enabled = changed.isLoaded();

			clientThread.invokeLater(() ->
			{
				lootTrackerOn = enabled;
				plugin.updatePanel();
			});
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage chatMessage)
	{
		if (!plugin.isWatching() || !GameChat.isFromGame(chatMessage))
		{
			return;
		}

		String message = GameChat.plain(chatMessage.getMessage());
		int tick = client.getTickCount();

		if (GameChat.isPickpocket(message))
		{
			pickpocketTick = tick;
			return;
		}

		// The pet message does not name the pet. The collection log does, shortly after.
		if (GameChat.isNewPet(message))
		{
			if (plugin.getWatch() != Watch.NONE)
			{
				pets.petMessage(tick);
				petMessageTick = tick;
			}

			return;
		}

		GameChat.Drop drop = GameChat.dropOf(message);

		if (drop != null)
		{
			handleLoot(drop.source, Collections.singletonList(new ItemStack(drop.itemId, 1)));
			return;
		}

		String item = GameChat.collectionLogItem(message);

		if (item != null)
		{
			handleCollectionLog(item);
			return;
		}

		String untradeable = GameChat.untradeableDrop(message);

		if (untradeable != null)
		{
			if (pets.isWaiting())
			{
				handleUntradeable(untradeable);
			}

			return;
		}

		GameChat.KillCount killCount = GameChat.killCount(message);

		if (killCount != null)
		{
			String boss = killCount.boss;
			lastKill = killCount;
			lastKillTick = tick;
			sendKillCount(killCount);
			handleKillTime(killTimes.killCount(boss, tick));

			GameChat.Drop award = GameChat.awardFor(boss);

			if (award != null)
			{
				handleLoot(award.source, Collections.singletonList(new ItemStack(award.itemId, 1)));
			}

			return;
		}

		GameChat.KillTime time = GameChat.killTime(message);

		if (time != null)
		{
			handleKillTime(killTimes.killTime(time, tick));
		}
	}

	/**
	 * Claims the items of a drop that a bingo's tiles take, and only those.
	 * While a random event takes any item worth enough, such an item is
	 * claimed too, and what is claimed is sent with its price. For a player
	 * who shares big drops, any other item worth a bingo's smallest big drop
	 * is shared instead: a drop is a claim or a big drop, never both.
	 */
	private void handleLoot(String source, Collection<ItemStack> items)
	{
		Watch watch = plugin.getWatch();
		int tick = client.getTickCount();
		List<Messages.Item> wanted = new ArrayList<>();
		boolean screenshot = false;
		// Stacks of one item are valued as one, as the Loot Tracker shows them
		Map<Integer, Integer> unclaimed = new LinkedHashMap<>();

		for (ItemStack stack : items)
		{
			String name = itemManager.getItemComposition(stack.getId()).getName();
			Long price = watch.pricesDrops() ? priceOf(stack.getId()) : null;
			boolean worthClaiming = price != null && watch.isWorthClaiming(price);

			if (watch.wantsItem(name) || worthClaiming)
			{
				if (recentDrops.shouldSendLoot(name, tick))
				{
					wanted.add(new Messages.Item(stack.getId(), name, stack.getQuantity(), price));
					screenshot |= watch.wantsScreenshotOfItem(name) || worthClaiming && watch.wantsScreenshotOfWorth();
				}
			}
			else
			{
				// So the collection log naming it straight after is not taken for a pet's name
				recentDrops.noteLoot(name, tick);
				unclaimed.merge(stack.getId(), stack.getQuantity(), Integer::sum);
			}
		}

		lootSource = source;
		lootTick = tick;

		if (!wanted.isEmpty())
		{
			Integer killCount = watch.pricesDrops() ? killCountOf(source, tick) : null;
			sender.submitClaim(new Messages.Loot(plugin.getAccount(), source, wanted, killCount), screenshot);
		}

		// What no tile takes is priced only for a player who shares big drops
		if (config.shareBigDrops())
		{
			for (Map.Entry<Integer, Integer> stack : unclaimed.entrySet())
			{
				shareIfBig(stack.getKey(), stack.getValue(), source);
			}
		}
	}

	/** The count from the game's kill count line for the kill that dropped the loot, or null if there was none. */
	private Integer killCountOf(String source, int tick)
	{
		// The line comes on the tick of the loot, or the one before
		boolean same = lastKill != null && source != null && tick - lastKillTick <= 1
			&& Names.boss(lastKill.boss).equals(Names.boss(source));
		return same ? lastKill.count : null;
	}

	/**
	 * An item's Grand Exchange price. RuneLite takes it from the OSRS Wiki
	 * unless told not to, and Spooned uses nothing of the wiki's.
	 */
	private long priceOf(int itemId)
	{
		return itemManager.getItemPriceWithSource(itemId, false);
	}

	private void shareIfBig(int itemId, int quantity, String source)
	{
		String name = itemManager.getItemComposition(itemId).getName();
		long gp = priceOf(itemId) * quantity;

		if (plugin.getWatch().isBigDrop(name, gp, false))
		{
			sender.shareBigDrop(new Messages.BigDrop(plugin.getAccount(), name, quantity, gp, source, false));
		}
	}

	/**
	 * Shares a pet as a big drop, for a player who shares them, whatever its
	 * value. A pet a tile counts is claimed as any new collection log item is,
	 * and so is never a big drop.
	 */
	private void sharePet(String item)
	{
		Account account = plugin.getAccount();
		Watch watch = plugin.getWatch();

		if (account == null || !config.shareBigDrops() || watch.wantsItem(item) || !watch.isBigDrop(item, 0, true))
		{
			return;
		}

		// A pet comes with the kill or activity whose loot arrived about when its message did, if any
		boolean same = lootSource != null && Math.abs(lootTick - petMessageTick) <= PetNames.WINDOW_TICKS;
		sender.shareBigDrop(new Messages.BigDrop(account, item, 1, 0, same ? lootSource : null, true));
	}

	private void handleCollectionLog(String item)
	{
		// Decided at the end of the tick. The same drop usually arrives as loot too,
		// and loot from this tick is claimed instead: it has the source and quantity.
		clientThread.invokeAtTickEnd(() -> newItem(item));
	}

	/**
	 * An untradeable drop named while a pet waits for its name. It is the pet
	 * unless the same item came as loot, as a clue scroll from the same kill
	 * does. The collection log does not name a pet the character has had before.
	 */
	private void handleUntradeable(String item)
	{
		clientThread.invokeAtTickEnd(() ->
		{
			if (!recentDrops.wasLooted(item, client.getTickCount()))
			{
				newItem(item);
			}
		});
	}

	private void newItem(String item)
	{
		Account account = plugin.getAccount();
		Watch watch = plugin.getWatch();
		int tick = client.getTickCount();

		if (account != null && watch.wantsItem(item) && recentDrops.shouldSendCollectionLog(item, tick))
		{
			sender.submitClaim(new Messages.CollectionLog(account, item), watch.wantsScreenshotOfItem(item));
		}

		// A pet waiting for its name may be this item
		String pet = pets.collectionLog(item, recentDrops.wasLooted(item, tick));

		if (pet != null)
		{
			sharePet(pet);
		}
	}

	/**
	 * Sends a kill count line for a boss a running bingo counts from the
	 * hiscores, so the count moves the moment it rises. The hiscores confirm
	 * every count before it is final.
	 */
	private void sendKillCount(GameChat.KillCount killCount)
	{
		if (plugin.getWatch().wantsKillCount(killCount.boss))
		{
			sender.sendKillCount(new Messages.KillCount(plugin.getAccount(), killCount.boss, killCount.count));
		}
	}

	private void handleKillTime(KillTimes.Kill kill)
	{
		Watch watch = plugin.getWatch();

		if (kill != null && watch.wantsBoss(kill.boss) && KillTimes.isWorthSending(plugin.getBoards(), kill))
		{
			sender.submitClaim(new Messages.KillTime(plugin.getAccount(), kill.boss, kill.time, kill.personalBest),
				watch.wantsScreenshotOfBoss(kill.boss));
		}
	}

	private boolean isLootTrackerEnabled()
	{
		for (Plugin other : pluginManager.getPlugins())
		{
			if (other instanceof LootTrackerPlugin)
			{
				return pluginManager.isPluginEnabled(other);
			}
		}

		return false;
	}

	/** What the player should change so that no drop is missed, for the panel. */
	List<String> warnings()
	{
		List<String> warnings = new ArrayList<>();

		// Only for a player whose drops would be claimed.
		if (plugin.getWatch() == Watch.NONE)
		{
			return warnings;
		}

		// Then nothing else here matters: no drop is submitted, seen or not.
		if (!config.submitClaims())
		{
			warnings.add("\"Submit claims automatically\" is off in the plugin's settings, so the plugin submits no"
				+ " claims. Submit your claims on the website, or turn the setting on.");
			return warnings;
		}

		if (!lootTrackerOn)
		{
			warnings.add("RuneLite's Loot Tracker plugin is off. The Spooned RuneLite plugin still submits drops from kills,"
				+ " but cannot see loot from chests (raids, Barrows, clues and more)."
				+ " Turn on Loot Tracker in RuneLite's plugin list.");
		}

		if (client.getVarbitValue(VarbitID.OPTION_COLLECTION_NEW_ITEM) == 0)
		{
			warnings.add("Turn on the game setting \"Collection log - New addition notification\"."
				+ " Without this setting, new pets and other new collection log items can be missed.");
		}

		if (petUnnamed)
		{
			warnings.add("You got a pet, but the game did not name the pet, so no claim was submitted."
				+ " Submit a claim for the pet on the website.");
		}

		return warnings;
	}
}

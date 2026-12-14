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

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.WorldView;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.PlayerLootReceived;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;

/**
 * Watches for the play beyond drops that a tile counts, and submits it as
 * claims a mod decides: a session of laps, combat tasks, loot, player kills
 * or Last Man Standing kills, a raid clear, or a diary.
 *
 * A session runs from its first lap, task, drop or kill until the player logs
 * out, hops worlds, does nothing new for the event's minutes, presses
 * "Submit now" in the panel, or the event ends. A session as full as one
 * claim can be is submitted and another started. Sessions are kept in memory
 * only. A raid clear and a diary are each submitted at once. Nothing is
 * watched for that no tile asks for. All state is on the client thread.
 */
@Singleton
class SeenWatcher
{
	/** What a kill in the Wilderness leaves in the inventory, for a player with loot keys on. */
	private static final Set<Integer> LOOT_KEYS = Set.of(ItemID.WILDY_LOOT_KEY0, ItemID.WILDY_LOOT_KEY1,
		ItemID.WILDY_LOOT_KEY2, ItemID.WILDY_LOOT_KEY3, ItemID.WILDY_LOOT_KEY4);

	/** The game may still be sending what the character has and has done for this many ticks after a login. From Dink. */
	private static final int LOGIN_TICKS = 4;

	/** The website's limit on what one item may be worth. */
	private static final long MAX_GP = 2_000_000_000L;

	private final SpoonedPlugin plugin;
	private final Client client;
	private final ItemManager itemManager;
	private final SpoonedConfig config;
	private final Camera camera;
	private final EventSender sender;

	/** Sessions in progress, by kind and, for laps, course. */
	private final Map<String, PlaySession> sessions = new LinkedHashMap<>();
	/** Claims whose play has ended, each submitted once its pictures have come. */
	private final List<Finishing> finishing = new ArrayList<>();
	private final RaidClears raids = new RaidClears();
	private final PlayerKills kills = new PlayerKills();
	/** The diaries and combat tasks complete at login, and since. Null until they are read. */
	private Set<String> diariesDone;
	private Set<Integer> tasksDone;
	private int ticksLoggedIn;
	private int nextSessionId;

	/** A claim whose play has ended, waiting for its last pictures. */
	private static final class Finishing
	{
		/** Taken when the play ended: the account may be logged out by the time the pictures come. */
		final Account account;
		final Shots shots;
		final Function<List<Shots.Shot>, SeenRecords.Record> record;
		final Set<String> said;

		Finishing(Account account, Shots shots, Function<List<Shots.Shot>, SeenRecords.Record> record, Set<String> said)
		{
			this.account = account;
			this.shots = shots;
			this.record = record;
			this.said = said;
		}
	}

	@Inject
	SeenWatcher(SpoonedPlugin plugin, Client client, ItemManager itemManager, SpoonedConfig config, Camera camera,
		EventSender sender)
	{
		this.plugin = plugin;
		this.client = client;
		this.itemManager = itemManager;
		this.config = config;
		this.camera = camera;
		this.sender = sender;
	}

	/** Drops everything tied to the character that was logged in. End its sessions first. */
	void reset()
	{
		dropSessions();
		raids.reset();
		forgetDone();
	}

	/**
	 * What the character had done is read again at the next login or after a
	 * hop: a Leagues or Deadman world has a record of its own.
	 */
	private void forgetDone()
	{
		diariesDone = null;
		tasksDone = null;
		ticksLoggedIn = 0;
	}

	private void readDone()
	{
		diariesDone = Diaries.completed(client::getVarbitValue);
		tasksDone = CombatTasks.completed(client::getVarpValue);
		kills.start(lootKeys(client.getItemContainer(InventoryID.INV)), client.getVarbitValue(VarbitID.BR_KILLCOUNT));
	}

	/** Drops the sessions in progress and the claims waiting for their pictures, submitting none of them. */
	void dropSessions()
	{
		sessions.clear();
		finishing.clear();
		camera.cancelDoubleTakes();
	}

	@Subscribe
	public void onChatMessage(ChatMessage chatMessage)
	{
		ChatMessageType type = chatMessage.getType();

		if (!plugin.isWatching())
		{
			return;
		}

		// A completed diary is told of in a message box, and nothing else is read from one
		if (type == ChatMessageType.MESBOX)
		{
			diary(SeenChat.diary(GameChat.plain(chatMessage.getMessage())));
			return;
		}

		if (!GameChat.isFromGame(chatMessage))
		{
			return;
		}

		String message = GameChat.plain(chatMessage.getMessage());
		// Chambers of Xeric tells of a completed raid in the friends chat, and only that line is
		// read from there.
		SeenChat.RaidLine raid = SeenChat.raid(message);

		if (raid != null)
		{
			if (type != ChatMessageType.FRIENDSCHATNOTIFICATION || SeenChat.CHAMBERS.equals(raid.raid))
			{
				raidClear(raids.line(raid, client.getTickCount()));
			}

			return;
		}

		if (type == ChatMessageType.FRIENDSCHATNOTIFICATION)
		{
			return;
		}

		SeenChat.Lap lap = SeenChat.lap(message);

		if (lap != null)
		{
			lap(lap);
			return;
		}

		SeenChat.CombatTask task = SeenChat.combatTask(message);

		if (task != null)
		{
			task(task);
		}
	}

	@Subscribe
	public void onActorDeath(ActorDeath death)
	{
		if (death.getActor() == client.getLocalPlayer())
		{
			raids.died();
		}
	}

	/**
	 * A player died where their loot showed to this player, which is how
	 * RuneLite tells of a kill. Who died is not looked at: a claim says only
	 * how many, and when.
	 */
	@Subscribe
	public void onPlayerLootReceived(PlayerLootReceived loot)
	{
		int keys = (int) loot.getItems().stream().filter(item -> LOOT_KEYS.contains(item.getId())).count();

		if (kills.loot(keys, client.getTickCount()))
		{
			playerKill(client.getVarbitValue(VarbitID.BR_INGAME) == 1);
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged changed)
	{
		if (tasksDone != null && changed.getContainerId() == InventoryID.INV
			&& kills.lootKeys(lootKeys(changed.getItemContainer()), client.getTickCount()))
		{
			playerKill(false);
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged changed)
	{
		if (tasksDone != null && changed.getVarbitId() == VarbitID.BR_KILLCOUNT
			&& kills.lmsCount(changed.getValue(), client.getTickCount()))
		{
			playerKill(true);
		}
	}

	private static int lootKeys(ItemContainer inventory)
	{
		int keys = 0;

		for (int key : LOOT_KEYS)
		{
			keys += inventory == null ? 0 : inventory.count(key);
		}

		return keys;
	}

	/** @param lms the kill was in Last Man Standing, and counts only there */
	private void playerKill(boolean lms)
	{
		// Last Man Standing is played on worlds of its own, where nothing else counts
		if (lms ? plugin.getAccount() == null : !plugin.isWatching())
		{
			return;
		}

		SeenWatch watch = plugin.getWatch().seen();
		boolean wilderness = !lms && client.getVarbitValue(VarbitID.INSIDE_WILDERNESS) == 1;
		SeenKind kind = lms ? SeenKind.LMS : SeenKind.KILLS;
		List<SeenWatch.Tile> tiles = lms ? watch.tiles(SeenKind.LMS) : watch.killTiles(wilderness);
		PlaySession session = sessionFor(kind, null, tiles);

		if (session == null)
		{
			return;
		}

		Instant now = Instant.now();
		session.kill(wilderness, now);
		pictureOf(session, tiles, now);
		changed(session);
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (plugin.getAccount() == null)
		{
			return;
		}

		if (tasksDone == null && ++ticksLoggedIn >= LOGIN_TICKS)
		{
			readDone();
		}

		WorldView world = client.getTopLevelWorldView();
		Instant now = Instant.now();
		raidClear(raids.tick(world != null && world.isInstance(), client.getTickCount(), now));

		// A session also ends when an event it counts for does, so its play is submitted while
		// the website still takes it. The website calls that idle too.
		for (PlaySession session : new ArrayList<>(sessions.values()))
		{
			if (session.isIdle(now, SeenWatch.sessionMinutes(tilesOf(session))) || session.hasOutlivedEvent(now))
			{
				end(session, PlaySession.IDLE);
			}
		}
	}

	/** A drop that the Loot Tracker, or the game while it is off, reported. From {@link DropWatcher}. */
	void loot(String source, Collection<ItemStack> items)
	{
		List<SeenWatch.Tile> tiles = plugin.getWatch().seen().lootTiles(source);

		if (plugin.getAccount() == null || tiles.isEmpty())
		{
			return;
		}

		List<SeenRecords.PricedItem> priced = price(items);
		PlaySession session = priced.isEmpty() ? null : sessionFor(SeenKind.LOOT, null, tiles);

		if (session == null)
		{
			return;
		}

		Instant now = Instant.now();
		Shots.Shot shot = null;

		if (SeenWatch.screenshots(tiles) && SeenWatch.isWorthAShot(tiles, priced))
		{
			shot = session.shots.drop(now, worth(tiles, priced));
			take(session.shots, shot, tiles);
		}

		session.drop(source, priced, now, shot);
		changed(session);
	}

	/**
	 * Ends every session at a logout or a world hop. Pictures still to come
	 * are not waited for: they would show the login screen or a loading world.
	 */
	void endSessions(String how)
	{
		for (PlaySession session : new ArrayList<>(sessions.values()))
		{
			end(session, how);
		}

		for (Finishing claim : finishing)
		{
			claim.shots.dropWaiting();
		}

		flush();
		forgetDone();
	}

	/** "Submit now" in the panel: the session ends here and is submitted once its pictures are in. */
	void submitNow(int sessionId)
	{
		for (PlaySession session : new ArrayList<>(sessions.values()))
		{
			if (session.id == sessionId)
			{
				end(session, PlaySession.NOW);
			}
		}
	}

	/** The panel's box for each session in progress, by the key of each tile the session counts for. */
	Map<String, List<SpoonedPanel.SessionCard>> cards()
	{
		Map<String, List<SpoonedPanel.SessionCard>> cards = new HashMap<>();

		for (PlaySession session : sessions.values())
		{
			List<SeenWatch.Tile> tiles = tilesOf(session);
			int minutes = SeenWatch.sessionMinutes(tiles);

			for (SeenWatch.Tile tile : tiles)
			{
				cards.computeIfAbsent(tile.key(), key -> new ArrayList<>()).add(new SpoonedPanel.SessionCard(
					session.id, session.kind, session.startedAt(), SeenLines.sessionTitle(SeenLines.counted(session, tile)),
					minutes));
			}
		}

		return cards;
	}

	private void lap(SeenChat.Lap lap)
	{
		List<SeenWatch.Tile> tiles = plugin.getWatch().seen().lapTiles(lap.course);
		PlaySession session = sessionFor(SeenKind.LAPS, lap.course, tiles);
		Instant now = Instant.now();

		// The same count told twice is one lap.
		if (session != null && session.lap(lap.count, now))
		{
			pictureOf(session, tiles, now);
			changed(session);
		}
	}

	private void task(SeenChat.CombatTask task)
	{
		// The game can announce a task each time it is done again. Only the first time counts.
		if (tasksDone == null || task.id != null && !tasksDone.add(task.id))
		{
			return;
		}

		List<SeenWatch.Tile> tiles = plugin.getWatch().seen().combatTiles(task.tier);
		PlaySession session = sessionFor(SeenKind.COMBAT_TASKS, null, tiles);

		if (session != null)
		{
			Instant now = Instant.now();
			session.task(task, now);
			pictureOf(session, tiles, now);
			changed(session);
		}
	}

	private void raidClear(RaidClears.Clear clear)
	{
		List<SeenWatch.Tile> tiles = clear == null ? Collections.emptyList() : plugin.getWatch().seen().raidTiles(clear.raid);

		if (tiles.isEmpty() || !config.submitClaims())
		{
			return;
		}

		// The plugin knows the tile asks for no deaths, so it says so now. The website says the same
		// when it refuses the claim, and that line is then not said again.
		Set<String> said = new HashSet<>();

		if (clear.deaths > 0)
		{
			for (SeenWatch.Tile tile : tiles)
			{
				String line = SeenLines.died(clear.raid, tile.name);

				if ("player".equals(tile.measure.deathless) && said.add(line))
				{
					say(line);
				}
			}
		}

		Instant endedAt = Instant.now();
		moment(tiles, endedAt, pictures -> new SeenRecords.Raid(clear.raid, clear.time, clear.enteredAt, endedAt,
			clear.deaths, Shots.describe(pictures)), said);
	}

	private void diary(SeenChat.Diary diary)
	{
		// One already complete at login is not news, and none is claimed twice.
		if (diary == null || diariesDone == null || !diariesDone.add(Diaries.key(diary.area, diary.tier)))
		{
			return;
		}

		List<SeenWatch.Tile> tiles = plugin.getWatch().seen().diaryTiles(diary.area, diary.tier);

		if (tiles.isEmpty() || !config.submitClaims())
		{
			return;
		}

		moment(tiles, Instant.now(), pictures -> new SeenRecords.Diary(diary.area, diary.tier,
			Shots.describe(pictures)), Collections.emptySet());
	}

	/**
	 * A raid clear or a diary: a claim of its own, with a screenshot of its
	 * completion and that one's double take, submitted once they are in.
	 */
	private void moment(List<SeenWatch.Tile> tiles, Instant at, Function<List<Shots.Shot>, SeenRecords.Record> record,
		Set<String> said)
	{
		Shots shots = new Shots(SeenWatch.doubleTake(tiles) != null);

		if (SeenWatch.screenshots(tiles))
		{
			take(shots, shots.completion(at), tiles);
		}

		// Submitted here when no picture was asked for. A picture comes a frame later at the
		// soonest, and the camera calls flush again then.
		finishing.add(new Finishing(plugin.getAccount(), shots, record, said));
		flush();
	}

	/**
	 * The session of this kind (and course) in progress, or a new one, which
	 * the chat names. Null when no tile counts it, or claims are not submitted.
	 */
	private PlaySession sessionFor(SeenKind kind, String course, List<SeenWatch.Tile> tiles)
	{
		if (tiles.isEmpty() || !config.submitClaims())
		{
			return null;
		}

		String key = kind.wire + (course == null ? "" : "/" + SeenWatch.nameKey(course));
		PlaySession session = sessions.get(key);

		if (session == null)
		{
			session = new PlaySession(++nextSessionId, kind, course, SeenWatch.doubleTake(tiles) != null);
			sessions.put(key, session);
			say(SeenLines.started(kind, course, SeenWatch.names(tiles)));
		}

		session.countsUntil(SeenWatch.endsAt(tiles));
		return session;
	}

	/** The tiles a session counts for now: those its panel box shows under, and whose minutes end it. */
	private List<SeenWatch.Tile> tilesOf(PlaySession session)
	{
		SeenWatch watch = plugin.getWatch().seen();
		return session.kind == SeenKind.LAPS ? watch.lapTiles(session.course) : watch.tiles(session.kind);
	}

	/** The session's first lap, task or kill, or its latest, where a tile's event keeps screenshots. */
	private void pictureOf(PlaySession session, List<SeenWatch.Tile> tiles, Instant at)
	{
		if (SeenWatch.screenshots(tiles))
		{
			take(session.shots, session.shots.next(at), tiles);
		}
	}

	private void take(Shots shots, Shots.Shot shot, List<SeenWatch.Tile> tiles)
	{
		if (shot != null)
		{
			camera.take(shots, shot, SeenWatch.doubleTake(tiles), this::flush);
		}
	}

	/** A session took a lap, task, drop or kill: submitted at once when it is as full as a claim can be. */
	private void changed(PlaySession session)
	{
		if (session.isFull())
		{
			end(session, PlaySession.FULL);
		}

		plugin.updatePanel();
	}

	private void end(PlaySession session, String how)
	{
		sessions.values().remove(session);
		Account account = plugin.getAccount();

		if (!session.hasStarted() || account == null)
		{
			return;
		}

		session.end(Instant.now(), how);

		if (PlaySession.LOGOUT.equals(how) || PlaySession.HOP.equals(how))
		{
			session.shots.dropWaiting();
		}

		finishing.add(new Finishing(account, session.shots, session::record, Collections.emptySet()));
		flush();
		plugin.updatePanel();
	}

	/** Submits each claim whose play has ended and whose pictures have all come. */
	private void flush()
	{
		for (Iterator<Finishing> it = finishing.iterator(); it.hasNext(); )
		{
			Finishing claim = it.next();

			if (claim.shots.isWaiting())
			{
				continue;
			}

			it.remove();
			List<Shots.Shot> pictures = Shots.fit(claim.shots.taken(), SpoonedApi.MAX_SCREENSHOTS_BYTES);
			List<byte[]> pngs = new ArrayList<>();

			for (Shots.Shot picture : pictures)
			{
				pngs.add(picture.png());
			}

			sender.submitSeen(new Messages.Seen(claim.account, claim.record.apply(pictures), claim.said), pngs);
		}
	}

	/**
	 * Each item priced at RuneLite's own Grand Exchange price and at high
	 * alchemy. RuneLite takes its prices from the OSRS Wiki unless told not
	 * to, and Spooned uses nothing of the wiki's, so the price is asked for
	 * with the wiki's turned off.
	 */
	private List<SeenRecords.PricedItem> price(Collection<ItemStack> items)
	{
		List<SeenRecords.PricedItem> priced = new ArrayList<>();

		for (ItemStack stack : items)
		{
			if (stack.getQuantity() <= 0 || priced.size() >= SeenRecords.MAX_ITEMS)
			{
				continue;
			}

			int id = itemManager.canonicalize(stack.getId());
			ItemComposition item = itemManager.getItemComposition(id);
			long ge = itemManager.getItemPriceWithSource(id, false);
			// Coins and platinum tokens cannot be alchemised; they are worth what they are.
			long alch = id == ItemID.COINS ? 1 : id == ItemID.PLATINUM ? 1000 : item.getHaPrice();
			priced.add(new SeenRecords.PricedItem(id, item.getName(), stack.getQuantity(),
				Math.max(0, Math.min(MAX_GP, ge)), Math.max(0, Math.min(MAX_GP, alch))));
		}

		return priced;
	}

	/** What a drop is worth for these tiles, at the higher of their prices: a bigger drop takes a smaller one's picture. */
	private static long worth(List<SeenWatch.Tile> tiles, List<SeenRecords.PricedItem> items)
	{
		long worth = 0;

		for (SeenWatch.Tile tile : tiles)
		{
			worth = Math.max(worth, SeenWatch.value(items, tile.measure.price));
		}

		return worth;
	}

	private void say(String line)
	{
		if (config.chatClaims())
		{
			plugin.sendChatMessage(line);
		}
	}
}

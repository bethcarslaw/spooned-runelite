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
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ItemComposition;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.client.events.PlayerLootReceived;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.http.api.loottracker.LootRecordType;

/**
 * What the game or the website would tell our plugin, made up and handed to
 * it alone. The ::spoon commands and the test panel's buttons both use these.
 *
 * Nothing here is posted on RuneLite's event bus or added to the chat box as
 * the game's: every installed plugin hears those, and a faked drop would reach
 * loot trackers that send it on (RuneProfile did), and a faked personal best
 * RuneLite's own kill count lookups. Each method returns a line for the
 * tester saying what it did. Call them on the client thread.
 */
final class Fakes
{
	/** What a team, a tile and a claim are called in the website's made-up news. */
	static final class Story
	{
		final String event;
		final News.Named team;
		final News.Named rival;
		final String tile;
		final String claim;
		final String reason;
		final String teammate;

		Story(String event, News.Named team, News.Named rival, String tile, String claim, String reason, String teammate)
		{
			this.event = event;
			this.team = team;
			this.rival = rival;
			this.tile = tile;
			this.claim = claim;
			this.reason = reason;
			this.teammate = teammate;
		}
	}

	private static final int BLACK_DEMON_MASK = 20026;
	// Past every real task's, and a new one each time: a task is counted once
	private static int nextTaskId = 10_000;

	private final SpoonedPlugin spooned;
	private final Client client;
	private final ItemManager itemManager;

	Fakes(SpoonedPlugin spooned, Client client, ItemManager itemManager)
	{
		this.spooned = spooned;
		this.client = client;
		this.itemManager = itemManager;
	}

	// From the game. These go through the plugin's own handlers, so what a tile
	// takes is sent to the website the plugin talks to, as in play.

	/** A drop as the Loot Tracker reports it. A loot session and a big drop come from this too. */
	String drop(String item, String source)
	{
		if (item.trim().isEmpty() || source.trim().isEmpty())
		{
			return "Name the item and where it came from, as the Loot Tracker would: Twisted bow from Chambers of Xeric.";
		}

		int id = itemId(item);

		if (id < 0)
		{
			return "No item is called " + item + ".";
		}

		spooned.getInjector().getInstance(DropWatcher.class).onLootReceived(new LootReceived(source.trim(), 0, LootRecordType.NPC,
			Collections.singletonList(new ItemStack(id, 1)), 1, null));
		return "Faked a drop for our plugin only: " + item.trim() + " from " + source.trim() + ".";
	}

	/** The game's message for a new collection log slot. */
	String collectionLog(String item)
	{
		game("New item added to your collection log: <col=ef1020>" + item.trim() + "</col>");
		return "Faked a new collection log slot: " + item.trim() + ".";
	}

	/** The game names no pet in its own message; the collection log does, on the same tick here. */
	String pet(String pet)
	{
		game("You have a funny feeling like you're being followed.");
		game("New item added to your collection log: <col=ef1020>" + pet.trim() + "</col>");
		return "Faked a new pet for our plugin only: " + pet.trim() + ".";
	}

	/** The kill count and the time, on one tick, as the game says them after a kill. */
	String killTime(String boss, String time, boolean personalBest)
	{
		if (boss.trim().isEmpty() || time.trim().isEmpty())
		{
			return "Name the boss and the time, as m:ss.hh.";
		}

		game("Your " + boss.trim() + " kill count is: <col=ff0000>100</col>.");
		game(personalBest
			? "Fight duration: <col=ff0000>" + time.trim() + "</col> (new personal best)"
			: "Fight duration: <col=ff0000>" + time.trim() + "</col>. Personal best: <col=ff0000>0:30.00</col>");
		return "Faked a " + (personalBest ? "personal best" : "kill time") + " for our plugin only: "
			+ boss.trim() + " in " + time.trim() + ".";
	}

	/** The game's kill count line alone, with this count. */
	String killCount(String boss, String count)
	{
		if (boss.trim().isEmpty() || count.trim().isEmpty())
		{
			return "Name the boss and the count.";
		}

		game("Your " + boss.trim() + " kill count is: <col=ff0000>" + count.trim() + "</col>.");
		return "Faked a kill count line for our plugin only: " + boss.trim() + " " + count.trim() + ".";
	}

	/** The game's lap count line for a course. */
	String lap(String course, String count)
	{
		if (course.trim().isEmpty() || count.trim().isEmpty())
		{
			return "Name the course and the lap count.";
		}

		game("Your " + course.trim() + " lap count is: <col=ff0000>" + count.trim() + "</col>.");
		return "Faked a lap for our plugin only: " + course.trim() + " " + count.trim() + ".";
	}

	/** A raid's completion lines, as each raid says them. */
	String raidClear(String raid, String time)
	{
		if (time.trim().isEmpty())
		{
			return "Give the raid's time, as m:ss.hh.";
		}

		switch (raid)
		{
			case SeenChat.CHAMBERS:
				// Chambers of Xeric tells of a clear as a notification of its own, over two lines
				line(ChatMessageType.FRIENDSCHATNOTIFICATION, "Congratulations - your raid is complete!<br>"
					+ "Team size: Solo Duration: <col=ff0000>" + time.trim() + "</col> Personal best: 20:00.00");
				break;
			case SeenChat.THEATRE:
				// The final wave's line carries the challenge time, then a line of its own the total
				game("Wave 'The Final Challenge' (Normal Mode) complete!<br>Duration: <col=ff0000>3:10.20</col><br>"
					+ "Theatre of Blood completion time: <col=ff0000>" + time.trim() + "</col>. Personal best: 18:00.00");
				game("Theatre of Blood total completion time: <col=ff0000>" + time.trim() + "</col>. Personal best: 20:00.00");
				break;
			case SeenChat.TOMBS:
				game("Tombs of Amascut: Expert Mode total completion time: <col=ff0000>" + time.trim()
					+ "</col>. Personal best: 20:00.00");
				break;
			default:
				return "No raid is called " + raid + ".";
		}

		return "Faked a " + raid + " clear for our plugin only, in " + time.trim() + ".";
	}

	/** The player's own death. A raid counts only deaths inside an instance. */
	String death()
	{
		spooned.getInjector().getInstance(SeenWatcher.class).onActorDeath(new ActorDeath(client.getLocalPlayer()));
		return "Faked your death for our plugin only. A raid counts it only inside an instance.";
	}

	/** RuneLite tells of a player kill by the loot it shows; the player's own character stands in for the one killed. */
	String playerKill()
	{
		spooned.getInjector().getInstance(SeenWatcher.class).onPlayerLootReceived(
			new PlayerLootReceived(client.getLocalPlayer(), Collections.emptyList()));
		return "Faked a player kill for our plugin only, with your own character as the one killed.";
	}

	/** The game's combat task line, with the points of the task's tier. */
	String combatTask(String tier, String task)
	{
		int place = SeenChat.COMBAT_TIERS.indexOf(tier);

		if (place < 0 || task.trim().isEmpty())
		{
			return "Pick a tier and name the task.";
		}

		int points = place + 1;
		String lower = tier.toLowerCase(Locale.ROOT);
		String article = lower.startsWith("e") ? "an " : "a ";
		game("CA_ID:" + nextTaskId++ + "|Congratulations, you've completed " + article + lower + " combat task: @ach_comp@"
			+ task.trim() + "</col> (" + points + (points == 1 ? " point)." : " points)."));
		return "Faked " + article + lower + " combat task for our plugin only: " + task.trim() + ".";
	}

	/** The game's message box for a completed diary. One already complete at login is never claimed. */
	String diary(String tier, String area)
	{
		line(ChatMessageType.MESBOX, "Congratulations! You have completed all of the " + tier.toLowerCase(Locale.ROOT) + " tasks in the "
			+ area + " area. Speak to the diary's keeper to claim your reward.");
		return "Faked the " + tier + " " + area + " diary for our plugin only.";
	}

	/**
	 * A logout, as the game reports one. The plugin forgets the account, as it
	 * would at the login screen, and finds it again on the next tick, since the
	 * character is still logged in.
	 */
	String logout()
	{
		spooned.onGameStateChanged(state(GameState.LOGIN_SCREEN));
		return "Faked a logout for our plugin only. Its sessions end, and the logout is sent while an event counts"
			+ " your stats, at most once a minute.";
	}

	/** A world hop, which keeps the account. */
	String hop()
	{
		spooned.onGameStateChanged(state(GameState.HOPPING));
		return "Faked a world hop for our plugin only. Its sessions end, and the hop is sent while an event counts"
			+ " your stats, at most once a minute.";
	}

	/** Any line, as the game itself sends it. */
	String gameLine(String message)
	{
		game(message);
		return "Faked a game line for our plugin only.";
	}

	/** Any line, as the notification Chambers of Xeric tells of a clear with. */
	String noticeLine(String message)
	{
		line(ChatMessageType.FRIENDSCHATNOTIFICATION, message);
		return "Faked a notification line, as Chambers of Xeric sends one, for our plugin only.";
	}

	/** Where a faked drop comes from when the tile does not say: the website records it with the claim. */
	static final String TEST_SOURCE = "Spooned test panel";
	private static final int FIRST_COUNT = 100;
	private static final int TWO_MINUTES = 12_000;
	private static final int RAID_TIME = 150_000;
	private static final String IN_A_SESSION = " It is submitted when the session ends: press Log out to end it now.";

	/**
	 * What the game would do to count toward one of the test panel's tiles, as
	 * the website described it. Each press makes the next one: the tile's next
	 * item, one more kill or lap, or a faster time than the last.
	 */
	String forTile(StandIns.Tile tile, int press)
	{
		StandIns.Fake fake = tile.fake;

		switch (fake == null ? "" : fake.type)
		{
			case "drop":
				if (fake.items().isEmpty())
				{
					return tile.name + " names no item.";
				}

				StandIns.Item item = fake.items().get(press % fake.items().size());
				return drop(item.item, item.source == null ? TEST_SOURCE : item.source);
			case "kill_count":
				return killCount(fake.boss, String.valueOf(FIRST_COUNT + press));
			case "kill_time":
				return killTime(fake.boss, time(TWO_MINUTES - 100 * press), true);
			case "lap":
				return lap(fake.course == null ? "Ardougne Rooftop" : fake.course, String.valueOf(FIRST_COUNT + press))
					+ IN_A_SESSION;
			case "raid":
				return raidClear(raidOf(fake.raid), time((fake.under == null ? RAID_TIME : fake.under) - 1000 - 100 * press));
			case "combat_task":
				return combatTask(fake.tier, "Noxious Foe") + IN_A_SESSION;
			case "diary":
				return diary(fake.tier, fake.area == null ? SeenChat.DIARY_AREAS.get(0) : fake.area);
			case "valuable_drop":
				return drop("Twisted bow", fake.source == null ? TEST_SOURCE : fake.source) + IN_A_SESSION;
			case "player_kill":
				return playerKill() + IN_A_SESSION;
			default:
				return "The test panel cannot fake play toward " + tile.name + ".";
		}
	}

	/** The raid as the game names it in its completion lines; a mode's name starts with its raid's. */
	static String raidOf(String raid)
	{
		for (String name : Arrays.asList(SeenChat.CHAMBERS, SeenChat.THEATRE, SeenChat.TOMBS))
		{
			if (raid != null && raid.startsWith(name))
			{
				return name;
			}
		}

		return raid;
	}

	/** Hundredths of a second as the game writes a time: 1:42.60. */
	static String time(int hundredths)
	{
		int at = Math.max(hundredths, 100);
		return String.format(Locale.ROOT, "%d:%02d.%02d", at / 6000, at / 100 % 60, at % 100);
	}

	// From the website. Made up here and handled as if the server had sent
	// them: nothing is sent.

	/** A notice, as the news long-poll brings it. Chat, notification and spotlight follow the plugin's settings. */
	String news(News.Notice notice)
	{
		spooned.getInjector().getInstance(NewsFeed.class).handleNews(Collections.singletonList(notice));
		return "Faked news from the website (" + notice.kind + (notice.verdict == null ? "" : ", " + notice.verdict)
			+ "). Nothing was sent.";
	}

	/** The website's answer to a claim, as if one had just been sent. */
	String receipt(Messages.Event event, SpoonedApi.Receipt receipt)
	{
		spooned.getInjector().getInstance(EventSender.class).received(event, receipt);
		return "Faked the website's answer to \"" + event.label() + "\". Nothing was sent.";
	}

	/** The line said once per login with the team's standing in each event being played. */
	String standing(Story story, String place, int points, String gap)
	{
		Boards.Board board = new Boards.Board();
		board.bingo = new Boards.Bingo();
		board.bingo.name = story.event;
		board.team = new Boards.Team();
		board.team.name = story.team.name;
		board.standing = new Boards.TeamStanding();
		board.standing.place = place;
		board.standing.points = points;
		board.standing.gap = gap;
		spooned.sendChatMessage(NewsLines.standing(board));
		return "Faked the standing said at login. Nothing was sent.";
	}

	/** The line said when an event with a new code each day changes it at 00:00 UTC. */
	String newCode(Story story, String code)
	{
		spooned.sendChatMessage(SeenLines.codeChanged(story.event, code, EventCodeDays.today(Instant.now())));
		return "Faked the new day's event code. Nothing was sent.";
	}

	// The notices the website sends, one of each kind, built from one story.

	/** A mod's decision: approved (completing the tile or not), rejected, needs_more or reversed. */
	static News.Notice decision(Story story, String verdict, boolean completes)
	{
		News.Notice notice = notice("claim_decided", story);
		notice.verdict = verdict;
		notice.was = "reversed".equals(verdict) ? "approved" : null;
		notice.completes = completes;
		notice.points = completes ? 3 : 2;
		notice.reason = "approved".equals(verdict) ? null : story.reason;
		return notice;
	}

	static News.Notice teammateTile(Story story)
	{
		return notice("team_tile", story);
	}

	static News.Notice teamLine(Story story)
	{
		News.Notice notice = notice("team_line", story);
		notice.line = "row 2";
		notice.points = 5;
		return notice;
	}

	static News.Notice fullBoard(Story story)
	{
		News.Notice notice = notice("team_board", story);
		notice.points = 20;
		return notice;
	}

	static News.Notice lead(Story story)
	{
		News.Notice notice = notice("lead", story);
		notice.points = 87;
		notice.ahead = 3;
		notice.second = story.rival;
		return notice;
	}

	static News.Notice lastHour(Story story)
	{
		News.Notice notice = notice("last_hour", story);
		notice.leader = new News.Leader();
		notice.leader.team = story.team;
		notice.leader.by = 3;
		return notice;
	}

	static News.Notice ended(Story story)
	{
		News.Notice notice = notice("ended", story);
		notice.first = story.team;
		notice.reviewHours = 24;
		return notice;
	}

	static News.Notice gz(Story story)
	{
		News.Notice notice = notice("gz", story);
		notice.count = 7;
		return notice;
	}

	static News.Notice signup(Story story, boolean accepted)
	{
		News.Notice notice = notice("signup_decided", story);
		notice.accepted = accepted;
		notice.reason = accepted ? null : story.reason;
		return notice;
	}

	static News.Notice placed(Story story)
	{
		return notice("placed", story);
	}

	static News.Notice yourPick(Story story)
	{
		return notice("your_pick", story);
	}

	static News.Notice tilesOpened(Story story)
	{
		News.Notice notice = notice("tile_opened", story);
		notice.tiles = Arrays.asList(named(story.tile, null), named("Barrows chest", null));
		return notice;
	}

	static News.Notice randomEvent(Story story)
	{
		News.Notice notice = notice("random_fired", story);
		notice.random = new News.RandomEvent();
		notice.random.name = "Drill Demon";
		notice.random.task = "25 Zulrah kills";
		notice.random.picture = Plays.Picture.ofItem(BLACK_DEMON_MASK);
		notice.pays = "First three teams score +5, +3 and +1. 1 hour.";
		return notice;
	}

	private static News.Notice notice(String kind, Story story)
	{
		News.Notice notice = new News.Notice();
		notice.kind = kind;
		notice.bingo = named(story.event, null);
		notice.team = story.team;
		notice.tile = named(story.tile, null);
		notice.claim = story.claim;
		notice.player = story.teammate;
		notice.points = 3;
		return notice;
	}

	static News.Named named(String name, Integer number)
	{
		News.Named named = new News.Named();
		named.name = name;
		named.number = number;
		return named;
	}

	/** An account for an event that is never sent: the logged-in one, or a stand-in. */
	Account account()
	{
		return spooned.getAccount() != null ? spooned.getAccount() : Account.of("Tester", 1L);
	}

	/**
	 * The id of the item with this name, looked for through every item the
	 * client knows, untradeable ones such as pets included. Notes and bank
	 * placeholders share the name and are skipped.
	 */
	private int itemId(String name)
	{
		for (int id = 0; id < client.getItemCount(); id++)
		{
			ItemComposition item = itemManager.getItemComposition(id);

			boolean itself = item.getNote() == -1 && item.getPlaceholderTemplateId() == -1;

			if (itself && item.getName().equalsIgnoreCase(name.trim()))
			{
				return id;
			}
		}

		return -1;
	}

	private static GameStateChanged state(GameState state)
	{
		GameStateChanged changed = new GameStateChanged();
		changed.setGameState(state);
		return changed;
	}

	/** A message as the game itself sends one. */
	private void game(String message)
	{
		line(ChatMessageType.GAMEMESSAGE, message);
	}

	/** A line of the game's, handed to both of our plugin's watchers and nothing else. */
	private void line(ChatMessageType type, String message)
	{
		ChatMessage chatMessage = new ChatMessage(null, type, "", message, null, 0);
		spooned.getInjector().getInstance(DropWatcher.class).onChatMessage(chatMessage);
		spooned.getInjector().getInstance(SeenWatcher.class).onChatMessage(chatMessage);
	}
}

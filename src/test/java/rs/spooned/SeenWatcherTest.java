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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import org.junit.Before;
import org.junit.Test;

/** From the game's events to the claims submitted, for play a tile counts. */
public class SeenWatcherTest
{
	private static final int LOGIN_TICKS = 5;
	private static final String DIARY = "Congratulations! You have completed all of the hard tasks in the %s area. Speak to"
		+ " someone to claim your reward.";
	private static final String TASK = "CA_ID:%d|Congratulations, you've completed an easy combat task: @ach_comp@%s</col>"
		+ " (1 point).";

	private final Map<Integer, Integer> varbits = new HashMap<>();
	private final Map<Integer, Integer> varps = new HashMap<>();
	private final List<SeenRecords.Record> submitted = new ArrayList<>();
	private int tick = 100;
	private SeenWatcher watcher;

	private static final class Plugin extends SpoonedPlugin
	{
		private final Watch watch = Watch.of(new Gson().fromJson("{\"bingos\":[{\"id\":\"b1\",\"name\":\"Winter Bingo\","
			+ "\"phase\":\"live\",\"team\":{\"name\":\"Wolves\"},\"claims\":true,\"screenshots\":false,\"sessionMinutes\":10,"
			+ "\"seen\":["
			+ "{\"tileId\":\"ca\",\"tile\":\"Tasks\",\"measure\":{\"kind\":\"combat_tasks\",\"by\":\"tasks\",\"tier\":\"Easy\"}},"
			+ "{\"tileId\":\"diary\",\"tile\":\"Diary\",\"measure\":{\"kind\":\"diary\",\"tier\":\"Hard\",\"area\":"
			+ "\"Western Provinces\"}},"
			+ "{\"tileId\":\"lms\",\"tile\":\"LMS\",\"measure\":{\"kind\":\"lms\"}}]}]}", Session.class));

		@Override
		Account getAccount()
		{
			return Account.of("Zezima", 1);
		}

		@Override
		Watch getWatch()
		{
			return watch;
		}

		@Override
		boolean isWatching()
		{
			return true;
		}

		@Override
		void updatePanel()
		{
		}

		@Override
		void sendChatMessage(String message)
		{
		}
	}

	@Before
	public void logIn()
	{
		SpoonedConfig config = new SpoonedConfig()
		{
		};
		EventSender sender = new EventSender(null, null, config, null, null)
		{
			@Override
			void submitSeen(Messages.Seen event, List<byte[]> pictures)
			{
				submitted.add(event.record);
			}
		};

		watcher = new SeenWatcher(new Plugin(), client(), null, config, null, sender);
		// Into the Den of Giants, task 398, was done before
		varps.put(VarPlayerID.CA_TASK_COMPLETED_12, 1 << 14);
		varbits.put(VarbitID.BR_KILLCOUNT, 3);
		wait(LOGIN_TICKS);
	}

	@Test
	public void claimsADiaryFromItsMessageBox()
	{
		say(ChatMessageType.MESBOX, String.format(DIARY, "Western Province"));

		assertEquals(1, submitted.size());
		assertEquals("Western Provinces", ((SeenRecords.Diary) submitted.get(0)).area);

		say(ChatMessageType.MESBOX, String.format(DIARY, "Western Province"));
		assertEquals("a diary is complete once", 1, submitted.size());
	}

	@Test
	public void countsACombatTaskButNotOneDoneAgain()
	{
		say(ChatMessageType.GAMEMESSAGE, String.format(TASK, 398, "Into the Den of Giants"));
		say(ChatMessageType.GAMEMESSAGE, String.format(TASK, 12, "Noxious Foe"));
		say(ChatMessageType.GAMEMESSAGE, String.format(TASK, 12, "Noxious Foe"));
		watcher.endSessions(PlaySession.LOGOUT);

		List<SeenRecords.Task> tasks = ((SeenRecords.CombatTasks) submitted.get(0)).tasks;
		assertEquals(1, tasks.size());
		assertEquals("Noxious Foe", tasks.get(0).name);
	}

	@Test
	public void readsWhatWasDoneAgainAfterAHop()
	{
		watcher.endSessions(PlaySession.HOP);
		// The other world's record comes a moment after the login
		wait(1);
		varps.put(VarPlayerID.CA_TASK_COMPLETED_0, 1 << 12);
		wait(LOGIN_TICKS);

		say(ChatMessageType.GAMEMESSAGE, String.format(TASK, 12, "Noxious Foe"));
		watcher.endSessions(PlaySession.LOGOUT);

		assertTrue(submitted.isEmpty());
	}

	@Test
	public void countsLastManStandingKillsFromTheGamesOwnCount()
	{
		lmsCount(0);
		lmsCount(1);
		lmsCount(2);
		watcher.endSessions(PlaySession.LOGOUT);

		assertEquals(2, ((SeenRecords.Kills) submitted.get(0)).kills.size());
	}

	@Test
	public void leavesAnotherPluginsLineAlone()
	{
		watcher.onChatMessage(new ChatMessage(null, ChatMessageType.GAMEMESSAGE, "", String.format(TASK, 12, "Noxious Foe"),
			"runelite", 0));
		watcher.endSessions(PlaySession.LOGOUT);

		assertEquals(Collections.emptyList(), submitted);
	}

	private void wait(int ticks)
	{
		for (int i = 0; i < ticks; i++)
		{
			tick++;
			watcher.onGameTick(new GameTick());
		}
	}

	private void say(ChatMessageType type, String message)
	{
		watcher.onChatMessage(new ChatMessage(null, type, "", message, null, 0));
	}

	private void lmsCount(int count)
	{
		VarbitChanged changed = new VarbitChanged();
		changed.setVarbitId(VarbitID.BR_KILLCOUNT);
		changed.setValue(count);
		tick += 5;
		watcher.onVarbitChanged(changed);
	}

	/** A client that answers only what the watcher asks of it. */
	private Client client()
	{
		return (Client) Proxy.newProxyInstance(Client.class.getClassLoader(), new Class<?>[]{Client.class}, (self, method, args) ->
		{
			switch (method.getName())
			{
				case "getTickCount":
					return tick;
				case "getVarbitValue":
					return varbits.getOrDefault((Integer) args[0], 0);
				case "getVarpValue":
					return varps.getOrDefault((Integer) args[0], 0);
				case "getItemContainer":
				case "getTopLevelWorldView":
					return null;
				default:
					throw new UnsupportedOperationException(method.getName());
			}
		});
	}
}

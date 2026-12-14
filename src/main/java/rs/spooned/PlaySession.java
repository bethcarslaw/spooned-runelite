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

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One session of laps, combat tasks, loot, player kills or Last Man Standing
 * kills: what the plugin saw from the first to the last, submitted as one
 * claim when the session ends. Kept in memory only, as the Plugin Hub
 * expects, and used on the client thread only.
 */
final class PlaySession
{
	/** How a session ends, as the website writes it. */
	static final String LOGOUT = "logout";
	static final String HOP = "hop";
	static final String IDLE = "idle";
	static final String NOW = "now";
	/** As much as one claim may carry: the next lap, task, drop or kill starts another session. */
	static final String FULL = "full";

	/** The most tasks or kills one claim may carry. */
	static final int MAX_EVENTS = 200;
	/** The most drops one claim may carry. */
	static final int MAX_DROPS = 500;
	/** The most laps one claim may carry. */
	static final int MAX_LAPS = 10_000;
	/**
	 * The website reads at most 192 KB of a claim's message. A loot session
	 * ends before its record could grow past this, leaving room for the rest.
	 */
	static final int MAX_LOOT_BYTES = 180 * 1024;

	// The website's limit on the longest gap, in seconds: a day
	private static final long MAX_GAP = 24 * 60 * 60;

	/** For the panel's "Submit now", which names a session by it. */
	final int id;
	final SeenKind kind;
	/** For laps: the course. Each course has a session of its own. */
	final String course;
	final Shots shots;

	private Instant startedAt;
	private Instant lastAt;
	private long longestGap;

	private int fromCount;
	private int toCount;
	private final List<SeenRecords.Task> tasks = new ArrayList<>();
	private final List<SeenDrop> drops = new ArrayList<>();
	private int lootBytes;
	private final List<SeenRecords.Kill> kills = new ArrayList<>();

	/** The soonest end of an event this session counts for, or null where none was known. */
	private Instant eventEnds;

	private Instant endedAt;
	private String ended;

	/** A drop, and the screenshot taken of it, if any. */
	private static final class SeenDrop
	{
		final String source;
		final Instant at;
		final List<SeenRecords.PricedItem> items;
		final Shots.Shot shot;

		SeenDrop(String source, Instant at, List<SeenRecords.PricedItem> items, Shots.Shot shot)
		{
			this.source = source;
			this.at = at;
			this.items = items;
			this.shot = shot;
		}
	}

	PlaySession(int id, SeenKind kind, String course, boolean doubleTakes)
	{
		this.id = id;
		this.kind = kind;
		this.course = course;
		this.shots = new Shots(doubleTakes);
	}

	/**
	 * A lap, with the game's lap count after it. Returns false for a count
	 * that is not past the last one, which is the same lap told again.
	 */
	boolean lap(int count, Instant at)
	{
		if (startedAt == null)
		{
			fromCount = count;
		}
		else if (count <= toCount)
		{
			return false;
		}

		toCount = count;
		touch(at);
		return true;
	}

	void task(SeenChat.CombatTask task, Instant at)
	{
		tasks.add(new SeenRecords.Task(task.name, task.tier, task.points));
		touch(at);
	}

	/**
	 * A drop, with the screenshot taken of it, or null. Whether the picture is
	 * sent is only known at the end: a bigger drop may take its place.
	 */
	void drop(String source, List<SeenRecords.PricedItem> items, Instant at, Shots.Shot shot)
	{
		drops.add(new SeenDrop(source, at, items, shot));
		lootBytes += jsonLength(source) + 100;

		for (SeenRecords.PricedItem item : items)
		{
			lootBytes += jsonLength(item.name) + 90;
		}

		touch(at);
	}

	/** A player killed. Who it was is not kept, and never sent. */
	void kill(boolean wilderness, Instant at)
	{
		kills.add(new SeenRecords.Kill(at, wilderness));
		touch(at);
	}

	private void touch(Instant at)
	{
		if (startedAt == null)
		{
			startedAt = at;
		}
		else
		{
			longestGap = Math.min(MAX_GAP, Math.max(longestGap, Duration.between(lastAt, at).getSeconds()));
		}

		lastAt = at;
	}

	boolean hasStarted()
	{
		return startedAt != null;
	}

	Instant startedAt()
	{
		return startedAt;
	}

	/** Laps, tasks, drops or kills so far. */
	int count()
	{
		switch (kind)
		{
			case LAPS:
				return startedAt == null ? 0 : toCount - fromCount + 1;
			case COMBAT_TASKS:
				return tasks.size();
			case LOOT:
				return drops.size();
			default:
				return kills.size();
		}
	}

	List<SeenRecords.Task> tasks()
	{
		return Collections.unmodifiableList(tasks);
	}

	List<SeenRecords.Kill> kills()
	{
		return Collections.unmodifiableList(kills);
	}

	/** Every drop's items so far, one list per drop, with where each drop came from. */
	List<List<SeenRecords.PricedItem>> dropItems()
	{
		List<List<SeenRecords.PricedItem>> items = new ArrayList<>();

		for (SeenDrop drop : drops)
		{
			items.add(drop.items);
		}

		return items;
	}

	List<String> dropSources()
	{
		List<String> sources = new ArrayList<>();

		for (SeenDrop drop : drops)
		{
			sources.add(drop.source);
		}

		return sources;
	}

	/**
	 * An event this session counts for ends then. Kept here, so the session
	 * still ends with the event once the website no longer lists the event.
	 */
	void countsUntil(Instant end)
	{
		if (end != null && (eventEnds == null || end.isBefore(eventEnds)))
		{
			eventEnds = end;
		}
	}

	/** An event it counts for has ended: the session ends with it, so its play is submitted in time. */
	boolean hasOutlivedEvent(Instant now)
	{
		return eventEnds != null && !now.isBefore(eventEnds);
	}

	/** Nothing new for the minutes the event sets. */
	boolean isIdle(Instant now, int minutes)
	{
		return lastAt != null && !now.isBefore(lastAt.plus(Duration.ofMinutes(minutes)));
	}

	/**
	 * As much as one claim may carry: the session is submitted, and the next
	 * lap, task, drop or kill starts another.
	 */
	boolean isFull()
	{
		switch (kind)
		{
			case LAPS:
				return count() >= MAX_LAPS;
			case LOOT:
				return drops.size() >= MAX_DROPS || lootBytes >= MAX_LOOT_BYTES;
			case COMBAT_TASKS:
				return tasks.size() >= MAX_EVENTS;
			default:
				return kills.size() >= MAX_EVENTS;
		}
	}

	void end(Instant at, String how)
	{
		if (endedAt == null)
		{
			endedAt = at;
			ended = how;
		}
	}

	String ended()
	{
		return ended;
	}

	/**
	 * What the session recorded, with the pictures that will be sent, in
	 * their order. Only for a session that has started and ended.
	 */
	SeenRecords.Record record(List<Shots.Shot> pictures)
	{
		SeenRecords.SessionTimes times = new SeenRecords.SessionTimes(startedAt, lastAt, endedAt, ended, longestGap);
		List<SeenRecords.Shot> shots = Shots.describe(pictures);

		switch (kind)
		{
			case LAPS:
				return new SeenRecords.Laps(course, fromCount, toCount, times, shots);
			case COMBAT_TASKS:
				return new SeenRecords.CombatTasks(new ArrayList<>(tasks), times, shots);
			case LOOT:
				List<SeenRecords.Drop> sent = new ArrayList<>();

				for (SeenDrop drop : drops)
				{
					sent.add(new SeenRecords.Drop(drop.source, drop.at, drop.items,
						drop.shot != null && pictures.contains(drop.shot)));
				}

				return new SeenRecords.Loot(sent, times, shots);
			default:
				return new SeenRecords.Kills(kind, new ArrayList<>(kills), times, shots);
		}
	}

	/**
	 * At most how long a string is once written as JSON: Gson writes quotes,
	 * backslashes and HTML's special characters as six-character escapes, and
	 * other characters past ASCII take up to three bytes.
	 */
	static int jsonLength(String text)
	{
		if (text == null)
		{
			return 4;
		}

		int length = 2;

		for (int index = 0; index < text.length(); index++)
		{
			char c = text.charAt(index);
			length += "\"\\<>&='".indexOf(c) >= 0 || c < 0x20 ? 6 : c < 0x80 ? 1 : 3;
		}

		return length;
	}
}

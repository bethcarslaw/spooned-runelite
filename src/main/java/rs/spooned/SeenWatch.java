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
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Which play beyond drops is worth watching for, from the tiles of the events
 * the character is playing in. A lap, a raid clear, a task, a diary, a drop or
 * a kill is recorded only when a tile here counts it, so the plugin sends
 * nothing a tile does not ask for. Which tile a record fills is still the
 * website's to decide.
 */
final class SeenWatch
{
	static final SeenWatch NONE = new SeenWatch(Collections.emptyList());

	/** Used when an answer from the website carries no session length. */
	static final int DEFAULT_SESSION_MINUTES = 10;

	/** One tile part the plugin watches for, and the event it is on. */
	static final class Tile
	{
		final Session.Bingo bingo;
		final String tileId;
		final String name;
		final SeenKind kind;
		final Session.Measure measure;

		Tile(Session.Bingo bingo, Session.SeenTile seen, SeenKind kind)
		{
			this.bingo = bingo;
			this.tileId = seen.tileId;
			this.name = seen.tile == null ? seen.tileId : seen.tile;
			this.kind = kind;
			this.measure = seen.measure;
		}

		/** How the panel finds the tile: the event's id and the tile's. */
		String key()
		{
			return SeenWatch.key(bingo.id, tileId);
		}
	}

	private static final Pattern APOSTROPHES = Pattern.compile("['’]");
	private static final Pattern BETWEEN_WORDS = Pattern.compile("[^a-z0-9&]+");

	private final List<Tile> tiles;

	private SeenWatch(List<Tile> tiles)
	{
		this.tiles = tiles;
	}

	static SeenWatch of(List<Session.Bingo> playing)
	{
		List<Tile> tiles = new ArrayList<>();

		for (Session.Bingo bingo : playing)
		{
			// As with drops: an event that takes no claims from this character asks for nothing.
			if (!bingo.claims)
			{
				continue;
			}

			for (Session.SeenTile seen : bingo.seen())
			{
				SeenKind kind = seen.measure == null ? null : SeenKind.of(seen.measure.kind);

				if (kind != null && seen.tileId != null)
				{
					tiles.add(new Tile(bingo, seen, kind));
				}
			}
		}

		return tiles.isEmpty() ? NONE : new SeenWatch(tiles);
	}

	static String key(String bingoId, String tileId)
	{
		return bingoId + "/" + tileId;
	}

	List<Tile> tiles(SeenKind kind)
	{
		return select(tile -> tile.kind == kind);
	}

	/** Tiles counting laps of the course, or of any course. */
	List<Tile> lapTiles(String course)
	{
		return select(tile -> tile.kind == SeenKind.LAPS
			&& (tile.measure.course == null || sameName(tile.measure.course, course)));
	}

	List<Tile> raidTiles(String raid)
	{
		return select(tile -> tile.kind == SeenKind.RAID && sameName(tile.measure.raid, raid));
	}

	/** Tiles counting combat tasks of this tier: every tile that counts points, and those of the tier or easier. */
	List<Tile> combatTiles(String tier)
	{
		int rank = SeenChat.COMBAT_TIERS.indexOf(tier);

		return select(tile -> tile.kind == SeenKind.COMBAT_TASKS
			&& ("points".equals(tile.measure.by) || rank >= SeenChat.COMBAT_TIERS.indexOf(tile.measure.tier)));
	}

	List<Tile> diaryTiles(String area, String tier)
	{
		return select(tile -> tile.kind == SeenKind.DIARY
			&& tier.equalsIgnoreCase(tile.measure.tier)
			&& (tile.measure.area == null || sameName(tile.measure.area, area)));
	}

	/** Tiles counting loot from this source, or from anywhere. The source may be null. */
	List<Tile> lootTiles(String source)
	{
		return select(tile -> tile.kind == SeenKind.LOOT
			&& (tile.measure.source == null || (source != null && sameName(tile.measure.source, source))));
	}

	List<Tile> killTiles(boolean wilderness)
	{
		return select(tile -> tile.kind == SeenKind.KILLS && (wilderness || !"wilderness".equals(tile.measure.where)));
	}

	private List<Tile> select(Predicate<Tile> wanted)
	{
		List<Tile> selected = new ArrayList<>();

		for (Tile tile : tiles)
		{
			if (wanted.test(tile))
			{
				selected.add(tile);
			}
		}

		return selected;
	}

	/** Whether an event of one of these tiles keeps screenshots with its claims. */
	static boolean screenshots(List<Tile> tiles)
	{
		for (Tile tile : tiles)
		{
			if (tile.bingo.screenshots)
			{
				return true;
			}
		}

		return false;
	}

	/**
	 * The seconds to the double take, where an event of one of these tiles
	 * asks for one: the shortest, which shows the game moving as well as any.
	 * Null when none asks.
	 */
	static Integer doubleTake(List<Tile> tiles)
	{
		Integer shortest = null;

		for (Tile tile : tiles)
		{
			Integer seconds = tile.bingo.doubleTake;

			if (seconds != null && seconds > 0 && (shortest == null || seconds < shortest))
			{
				shortest = seconds;
			}
		}

		return shortest;
	}

	/**
	 * After how many minutes with nothing new a session for these tiles ends:
	 * the shortest any of their events sets. Ending early only splits the
	 * session into two claims, where ending late would join two an event
	 * wants apart.
	 */
	static int sessionMinutes(List<Tile> tiles)
	{
		int shortest = Integer.MAX_VALUE;

		for (Tile tile : tiles)
		{
			if (tile.bingo.sessionMinutes > 0)
			{
				shortest = Math.min(shortest, tile.bingo.sessionMinutes);
			}
		}

		return shortest == Integer.MAX_VALUE ? DEFAULT_SESSION_MINUTES : shortest;
	}

	/** The soonest end of these tiles' events, or null where none says when it ends. */
	static Instant endsAt(List<Tile> tiles)
	{
		Instant soonest = null;

		for (Tile tile : tiles)
		{
			Instant end = Countdown.parse(tile.bingo.endsAt);

			if (end != null && (soonest == null || end.isBefore(soonest)))
			{
				soonest = end;
			}
		}

		return soonest;
	}

	/** Whether a drop is worth a screenshot for one of these loot tiles, at the tile's own price. */
	static boolean isWorthAShot(List<Tile> lootTiles, List<SeenRecords.PricedItem> items)
	{
		for (Tile tile : lootTiles)
		{
			if (value(items, tile.measure.price) >= tile.measure.shotsFrom)
			{
				return true;
			}
		}

		return false;
	}

	/** What a drop is worth at a price: {@code ge} or {@code alch}. */
	static long value(List<SeenRecords.PricedItem> items, String price)
	{
		long sum = 0;

		for (SeenRecords.PricedItem item : items)
		{
			sum += (long) item.quantity * ("alch".equals(price) ? item.alch : item.ge);
		}

		return sum;
	}

	/** The tiles' names, each once, in board order: for "Counting laps for Rooftop Run". */
	static List<String> names(List<Tile> tiles)
	{
		Set<String> names = new LinkedHashSet<>();

		for (Tile tile : tiles)
		{
			names.add(tile.name);
		}

		return new ArrayList<>(names);
	}

	/**
	 * A name as the game or a tile might write it, made comparable, as the
	 * website's {@code gameNameKey} does: "Seers' Village Rooftop" and
	 * "seers village rooftop" are one course.
	 */
	static String nameKey(String name)
	{
		String letters = APOSTROPHES.matcher(name.toLowerCase(Locale.ROOT)).replaceAll("");
		return BETWEEN_WORDS.matcher(letters).replaceAll(" ").trim();
	}

	static boolean sameName(String a, String b)
	{
		return a != null && b != null && nameKey(a).equals(nameKey(b));
	}
}

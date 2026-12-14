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
import java.util.Collections;
import java.util.List;

/**
 * The tiles pinned to the game screen, in the order pinned. Stored in the
 * plugin's config as comma-separated {@code bingoId/tileId} keys, and never
 * sent to the server.
 */
final class Pins
{
	static final int MAX_PER_BINGO = 3;

	/** In place of a tile's id, pins whatever the team is on: {@link Boards.Board#followed}. */
	static final String FOLLOWED = "@followed";

	/**
	 * In place of a tile's id, pins the random event running now, and each one
	 * after it. It takes none of the bingo's {@link #MAX_PER_BINGO} places, and
	 * stays when the tiles pinned beside it change.
	 */
	static final String RANDOM = "@random";

	/** Pins of ended bingos are never removed, so the oldest are dropped beyond this many. */
	static final int MAX_KEPT = 30;

	static final Pins NONE = new Pins(Collections.emptyList());

	private final List<String> keys;

	private Pins(List<String> keys)
	{
		this.keys = keys;
	}

	static Pins parse(String saved)
	{
		List<String> keys = new ArrayList<>();

		if (saved != null)
		{
			for (String key : saved.split(","))
			{
				String trimmed = key.trim();

				if (trimmed.indexOf('/') > 0 && !keys.contains(trimmed) && keys.size() < MAX_KEPT)
				{
					keys.add(trimmed);
				}
			}
		}

		return new Pins(keys);
	}

	String serialize()
	{
		return String.join(",", keys);
	}

	boolean has(String bingoId, String tileId)
	{
		return keys.contains(key(bingoId, tileId));
	}

	boolean isFull(String bingoId)
	{
		return tilesOf(bingoId).size() >= MAX_PER_BINGO;
	}

	/** Returns this instance if the tile is not pinned and its bingo is full. */
	Pins toggle(String bingoId, String tileId)
	{
		String key = key(bingoId, tileId);
		List<String> changed = new ArrayList<>(keys);

		if (!changed.remove(key))
		{
			if (isFull(bingoId) && !RANDOM.equals(tileId))
			{
				return this;
			}

			changed.add(key);

			if (changed.size() > MAX_KEPT)
			{
				changed.remove(0);
			}
		}

		return new Pins(changed);
	}

	/** With these tiles of the bingo pinned and no others. */
	Pins set(String bingoId, List<String> tileIds)
	{
		List<String> changed = new ArrayList<>(keys);
		changed.removeIf(key -> key.startsWith(bingoId + "/") && !key.equals(key(bingoId, RANDOM)));
		tileIds.forEach(tileId -> changed.add(key(bingoId, tileId)));
		return new Pins(changed);
	}

	/** Without the pins of contracts that have closed, which the panel no longer shows. */
	Pins withoutClosedContracts(List<Boards.Board> boards)
	{
		Pins kept = this;

		for (Boards.Board board : boards)
		{
			if (board.contracts == null)
			{
				continue;
			}

			List<String> open = new ArrayList<>();

			for (Plays.Contract contract : board.contracts.open())
			{
				Boards.Tile tile = board.tileAt(contract.tile);

				if (tile != null)
				{
					open.add(tile.id);
				}
			}

			List<String> pinned = tilesOf(BingoTabs.bingoId(board));
			pinned.retainAll(open);
			kept = kept.set(BingoTabs.bingoId(board), pinned);
		}

		return kept;
	}

	/** Tile ids, in the order pinned, without {@link #RANDOM}. */
	List<String> tilesOf(String bingoId)
	{
		List<String> tiles = new ArrayList<>();
		String prefix = bingoId + "/";

		for (String key : keys)
		{
			if (key.startsWith(prefix) && !key.equals(prefix + RANDOM))
			{
				tiles.add(key.substring(prefix.length()));
			}
		}

		return tiles;
	}

	private static String key(String bingoId, String tileId)
	{
		return bingoId + "/" + tileId;
	}
}

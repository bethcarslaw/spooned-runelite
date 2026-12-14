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
import java.util.Comparator;
import java.util.List;

/**
 * The screenshots of one claim of play beyond drops: which are taken, which
 * are kept, and the order they are sent in.
 *
 * <ul>
 * <li>A session of laps, tasks or kills keeps its first one and its latest
 * one, with the latest one's double take. Until there is a second, the first
 * keeps its own double take.</li>
 * <li>A raid clear or a diary keeps its completion and its double take.</li>
 * <li>A loot session keeps the drops worth a screenshot, each with its double
 * take, and a bigger drop takes the place of the smallest when there is no
 * room.</li>
 * </ul>
 *
 * A picture arrives a frame or a few seconds after it is asked for, so each is
 * a slot first, filled in when its picture comes. Kept in memory only, and
 * used on the client thread only.
 */
final class Shots
{
	/** The most pictures the website takes with one claim. */
	static final int MAX = 4;

	enum Kind
	{
		FIRST("first"),
		LAST("last"),
		COMPLETION("completion"),
		DROP("drop"),
		DOUBLE("double");

		final String wire;

		Kind(String wire)
		{
			this.wire = wire;
		}
	}

	static final class Shot
	{
		final Kind kind;
		final Instant at;
		/** The shot a double take repeats. Null for any other. */
		final Shot of;
		/** What a pictured drop is worth, so a bigger drop can take the place of a smaller one. */
		final long worth;
		private byte[] png;

		private Shot(Kind kind, Instant at, Shot of, long worth)
		{
			this.kind = kind;
			this.at = at;
			this.of = of;
			this.worth = worth;
		}

		boolean isTaken()
		{
			return png != null;
		}

		byte[] png()
		{
			return png;
		}
	}

	private final boolean doubleTakes;
	private final List<Shot> shots = new ArrayList<>();

	/**
	 * @param doubleTakes whether each kept shot gets a double take
	 */
	Shots(boolean doubleTakes)
	{
		this.doubleTakes = doubleTakes;
	}

	/**
	 * The shot of a session's lap, task or kill: the session's first, then
	 * each later one as the last, in place of the last before it.
	 */
	Shot next(Instant at)
	{
		Shot first = find(Kind.FIRST);
		Shot last = find(Kind.LAST);

		// A first whose picture never came is not replaced by a later lap: that one is a last.
		if (first == null && last == null)
		{
			Shot shot = new Shot(Kind.FIRST, at, null, 0);
			shots.add(0, shot);
			return shot;
		}

		// The first keeps its double take only while it is the only one.
		remove(doubleOf(first));
		remove(last);

		Shot shot = new Shot(Kind.LAST, at, null, 0);
		shots.add(shot);
		return shot;
	}

	/** The completion of a raid or a diary. Null if it already has one. */
	Shot completion(Instant at)
	{
		if (find(Kind.COMPLETION) != null)
		{
			return null;
		}

		Shot shot = new Shot(Kind.COMPLETION, at, null, 0);
		shots.add(shot);
		return shot;
	}

	/**
	 * A drop worth a screenshot. When there is no room, it takes the place of
	 * the smallest drops that make room, if they are each worth less. Null
	 * when it gets no picture.
	 */
	Shot drop(Instant at, long worth)
	{
		int needed = doubleTakes ? 2 : 1;
		int free = MAX - slotsUsed();
		List<Shot> smaller = new ArrayList<>();

		if (free < needed)
		{
			List<Shot> drops = new ArrayList<>();

			for (Shot shot : shots)
			{
				if (shot.kind == Kind.DROP && shot.worth < worth)
				{
					drops.add(shot);
				}
			}

			drops.sort(Comparator.comparingLong(shot -> shot.worth));

			for (Shot drop : drops)
			{
				if (free >= needed)
				{
					break;
				}

				smaller.add(drop);
				free += doubleTakes ? 2 : 1;
			}

			if (free < needed)
			{
				return null;
			}
		}

		for (Shot drop : smaller)
		{
			remove(drop);
		}

		Shot shot = new Shot(Kind.DROP, at, null, worth);
		shots.add(shot);
		return shot;
	}

	/**
	 * A double take of a shot whose picture has come: the same view again a
	 * few seconds later, kept right after it. Null when the shot is no longer
	 * kept, already has one, or is a first that a last has replaced as the
	 * session's latest.
	 */
	Shot doubleTake(Shot shot, Instant at)
	{
		if (!doubleTakes || !shots.contains(shot) || !shot.isTaken() || shot.kind == Kind.DOUBLE
			|| doubleOf(shot) != null || (shot.kind == Kind.FIRST && find(Kind.LAST) != null)
			|| shots.size() >= MAX)
		{
			return null;
		}

		Shot again = new Shot(Kind.DOUBLE, at, shot, 0);
		shots.add(shots.indexOf(shot) + 1, again);
		return again;
	}

	/** The shot's picture has come. Nothing changes for a shot no longer kept. */
	void taken(Shot shot, byte[] png)
	{
		if (shots.contains(shot))
		{
			shot.png = png;
		}
	}

	/** No picture came for the shot, so it is not kept, and nor is its double take. */
	void failed(Shot shot)
	{
		remove(shot);
	}

	boolean has(Shot shot)
	{
		return shots.contains(shot);
	}

	/** Some picture is still to come. */
	boolean isWaiting()
	{
		for (Shot shot : shots)
		{
			if (!shot.isTaken())
			{
				return true;
			}
		}

		return false;
	}

	/** Stops waiting: after a logout or a hop, a picture still to come would not show the game. */
	void dropWaiting()
	{
		for (Shot shot : new ArrayList<>(shots))
		{
			if (!shot.isTaken())
			{
				remove(shot);
			}
		}
	}

	/** The pictures to send, in order. */
	List<Shot> taken()
	{
		List<Shot> taken = new ArrayList<>();

		for (Shot shot : shots)
		{
			if (shot.isTaken())
			{
				taken.add(shot);
			}
		}

		return taken;
	}

	/**
	 * As many of the pictures as one claim carries, in order: at most
	 * {@link #MAX}, and at most this many bytes together.
	 */
	static List<Shot> fit(List<Shot> pictures, int maxBytes)
	{
		List<Shot> fitted = new ArrayList<>();
		long bytes = 0;

		for (Shot picture : pictures)
		{
			if (fitted.size() >= MAX || bytes + picture.png.length > maxBytes)
			{
				break;
			}

			fitted.add(picture);
			bytes += picture.png.length;
		}

		return fitted;
	}

	/** The pictures as a record names them, in the same order. */
	static List<SeenRecords.Shot> describe(List<Shot> pictures)
	{
		List<SeenRecords.Shot> described = new ArrayList<>();

		for (Shot picture : pictures)
		{
			described.add(new SeenRecords.Shot(picture.kind.wire, picture.at));
		}

		return described;
	}

	// The slots in use, counting the double takes still to come of drops and completions,
	// so a drop is only pictured where its double take has room too.
	private int slotsUsed()
	{
		int used = shots.size();

		if (doubleTakes)
		{
			for (Shot shot : shots)
			{
				if ((shot.kind == Kind.DROP || shot.kind == Kind.COMPLETION) && doubleOf(shot) == null)
				{
					used++;
				}
			}
		}

		return used;
	}

	private Shot find(Kind kind)
	{
		for (Shot shot : shots)
		{
			if (shot.kind == kind)
			{
				return shot;
			}
		}

		return null;
	}

	private Shot doubleOf(Shot shot)
	{
		for (Shot again : shots)
		{
			if (shot != null && again.of == shot)
			{
				return again;
			}
		}

		return null;
	}

	private void remove(Shot shot)
	{
		if (shot != null)
		{
			shots.remove(doubleOf(shot));
			shots.remove(shot);
		}
	}
}

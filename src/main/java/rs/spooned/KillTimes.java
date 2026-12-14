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

import java.util.List;

/**
 * Matches a kill time to its boss, and decides whether it is worth sending.
 * The game sends the time ("Fight duration: 1:42.60. Personal best: 1:30.00")
 * and the boss ("Your Vorkath kill count is: 312.") as separate messages on
 * the same tick, in either order.
 */
final class KillTimes
{
	/**
	 * How many ticks a time waits for its kill count, as some bosses' kill
	 * count comes a little after. A kill count does not wait for a time.
	 */
	static final int TIME_WAIT_TICKS = 10;

	static final class Kill
	{
		final String boss;
		/** In hundredths of a second. */
		final int time;
		final boolean personalBest;

		Kill(String boss, GameChat.KillTime time)
		{
			this.boss = boss;
			this.time = time.time;
			this.personalBest = time.personalBest;
		}
	}

	private String lastBoss;
	private int lastBossTick = -1;
	private GameChat.KillTime pendingTime;
	private int pendingTimeTick = -1;

	/** Returns the kill if its time arrived up to TIME_WAIT_TICKS earlier, otherwise null. */
	Kill killCount(String boss, int tick)
	{
		lastBoss = boss;
		lastBossTick = tick;

		if (pendingTime != null && tick - pendingTimeTick <= TIME_WAIT_TICKS)
		{
			Kill kill = new Kill(boss, pendingTime);
			pendingTime = null;
			return kill;
		}

		return null;
	}

	/** Returns the kill if its kill count arrived earlier this tick, otherwise null. */
	Kill killTime(GameChat.KillTime time, int tick)
	{
		if (lastBoss != null && lastBossTick == tick)
		{
			return new Kill(lastBoss, time);
		}

		pendingTime = time;
		pendingTimeTick = tick;
		return null;
	}

	void reset()
	{
		lastBoss = null;
		lastBossTick = -1;
		pendingTime = null;
		pendingTimeTick = -1;
	}

	/**
	 * Whether a kill time can count for the team in a bingo being played: at
	 * or under the slowest time the board says still counts at that boss.
	 * Until the boards have arrived, only a new personal best is sent.
	 */
	static boolean isWorthSending(List<Boards.Board> boards, Kill kill)
	{
		if (boards.isEmpty())
		{
			return kill.personalBest;
		}

		String boss = Names.boss(kill.boss);

		for (Boards.Board board : boards)
		{
			for (Boards.RecordTarget target : board.recordTargets())
			{
				if (boss.equals(Names.boss(target.boss)) && (target.maxTime == null || kill.time <= target.maxTime))
				{
					return true;
				}
			}
		}

		return false;
	}
}

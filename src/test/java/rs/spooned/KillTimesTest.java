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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class KillTimesTest
{
	private static final GameChat.KillTime BEST = new GameChat.KillTime(10260, true);
	private static final GameChat.KillTime ORDINARY = new GameChat.KillTime(9520, false);

	private final KillTimes killTimes = new KillTimes();

	@Test
	public void pairsATimeWithTheKillCountBeforeIt()
	{
		assertNull(killTimes.killCount("Vorkath", 100));

		KillTimes.Kill kill = killTimes.killTime(BEST, 100);

		assertEquals("Vorkath", kill.boss);
		assertEquals(10260, kill.time);
		assertTrue(kill.personalBest);
	}

	@Test
	public void pairsATimeWithTheKillCountAfterIt()
	{
		assertNull(killTimes.killTime(ORDINARY, 100));

		KillTimes.Kill kill = killTimes.killCount("Zulrah", 100);

		assertEquals("Zulrah", kill.boss);
		assertEquals(9520, kill.time);
		assertFalse(kill.personalBest);
	}

	@Test
	public void doesNotPairMessagesFromDifferentTicks()
	{
		killTimes.killCount("Vorkath", 100);

		assertNull(killTimes.killTime(BEST, 101));
		assertNull(killTimes.killCount("Vorkath", 140));
	}

	@Test
	public void letsATimeWaitForItsKillCount()
	{
		assertNull(killTimes.killTime(BEST, 100));
		assertEquals("Theatre of Blood", killTimes.killCount("Theatre of Blood", 100 + KillTimes.TIME_WAIT_TICKS).boss);

		assertNull(killTimes.killTime(BEST, 200));
		assertNull(killTimes.killCount("Vorkath", 201 + KillTimes.TIME_WAIT_TICKS));
	}

	@Test
	public void usesATimeOnce()
	{
		killTimes.killTime(BEST, 100);
		killTimes.killCount("Vorkath", 100);

		assertNull(killTimes.killCount("Vorkath", 100));
	}

	@Test
	public void forgetsEverythingOnReset()
	{
		killTimes.killCount("Vorkath", 100);
		killTimes.reset();

		assertNull(killTimes.killTime(BEST, 100));
	}

	@Test
	public void sendsATimeAtOrUnderWhatTheBoardSaysStillCounts()
	{
		List<Boards.Board> boards = boards("[{\"boss\":\"vorkath\",\"maxTime\":9520}]");

		assertTrue(KillTimes.isWorthSending(boards, kill("Vorkath", 9520, false)));
		assertFalse(KillTimes.isWorthSending(boards, kill("Vorkath", 9521, true)));
		// A boss the board does not list has nothing left to win.
		assertFalse(KillTimes.isWorthSending(boards, kill("Zulrah", 5000, true)));
	}

	@Test
	public void sendsAnyTimeWhereTheTeamHasNone()
	{
		List<Boards.Board> boards = boards("[{\"boss\":\"the corrupted gauntlet\",\"maxTime\":null}]");

		assertTrue(KillTimes.isWorthSending(boards, kill("Corrupted Gauntlet", 99999, false)));
	}

	@Test
	public void sendsOnlyANewPersonalBestUntilTheBoardsArrive()
	{
		assertTrue(KillTimes.isWorthSending(Collections.emptyList(), kill("Vorkath", 9000, true)));
		assertFalse(KillTimes.isWorthSending(Collections.emptyList(), kill("Vorkath", 9000, false)));
	}

	private static KillTimes.Kill kill(String boss, int time, boolean personalBest)
	{
		return new KillTimes.Kill(boss, new GameChat.KillTime(time, personalBest));
	}

	private static List<Boards.Board> boards(String targets)
	{
		return new Gson().fromJson("{\"boards\":[{\"recordTargets\":" + targets + "}]}", Boards.class).list();
	}
}

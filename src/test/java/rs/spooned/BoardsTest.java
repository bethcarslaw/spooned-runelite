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

import com.google.gson.Gson;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/** When a new answer of boards means the session is out of date. */
public class BoardsTest
{
	private static final String WINTER = "{\"bingo\":{\"id\":\"winter\"},\"settings\":\"a1\"}";
	private static final String WINTER_CHANGED = "{\"bingo\":{\"id\":\"winter\"},\"settings\":\"b2\"}";
	private static final String MINI = "{\"bingo\":{\"id\":\"mini\"},\"settings\":\"c3\"}";

	private static Boards boards(String... boards)
	{
		return new Gson().fromJson("{\"boards\":[" + String.join(",", boards) + "]}", Boards.class);
	}

	@Test
	public void staysTheSameWhileNothingChangedWhateverTheOrder()
	{
		assertFalse(boards(WINTER, MINI).settingsChangedSince(boards(MINI, WINTER)));
		assertFalse(boards().settingsChangedSince(boards()));
	}

	@Test
	public void changesWithABingosSettings()
	{
		assertTrue(boards(WINTER_CHANGED, MINI).settingsChangedSince(boards(WINTER, MINI)));
	}

	@Test
	public void changesWhenABingoStartsOrEnds()
	{
		assertTrue(boards(WINTER, MINI).settingsChangedSince(boards(WINTER)));
		assertTrue(boards(WINTER).settingsChangedSince(boards(WINTER, MINI)));
	}
}

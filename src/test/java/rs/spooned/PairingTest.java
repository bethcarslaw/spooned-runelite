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
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.security.SecureRandom;
import java.time.Instant;
import org.junit.Test;

public class PairingTest
{
	private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");

	@Test
	public void makesACodeFromLettersAndDigitsThatCannotBeMisread()
	{
		Pairing pairing = Pairing.start(new SecureRandom(), NOW);

		assertEquals(Pairing.CODE_LENGTH, pairing.code.length());

		for (char character : pairing.code.toCharArray())
		{
			assertTrue("not in the alphabet: " + character, Pairing.CODE_ALPHABET.indexOf(character) >= 0);
		}
	}

	@Test
	public void showsTheCodeInTwoHalves()
	{
		Pairing pairing = Pairing.start(new SecureRandom(), NOW);

		assertEquals(pairing.code.substring(0, 3) + "-" + pairing.code.substring(3), pairing.displayCode());
	}

	@Test
	public void makesARequestAndASecretThatSitInAnAddressAsTheyAre()
	{
		Pairing pairing = Pairing.start(new SecureRandom(), NOW);

		assertTrue(pairing.request.matches("[A-Za-z0-9_-]{22}"));
		assertTrue(pairing.secret.matches("[A-Za-z0-9_-]{43}"));
		assertNotEquals(pairing.request, pairing.secret);
	}

	@Test
	public void makesADifferentRequestEachTime()
	{
		SecureRandom random = new SecureRandom();

		assertNotEquals(Pairing.start(random, NOW).request, Pairing.start(random, NOW).request);
	}

	@Test
	public void runsOutAfterTenMinutes()
	{
		Pairing pairing = Pairing.start(new SecureRandom(), NOW);

		assertFalse(pairing.isExpired(NOW.plusSeconds(599)));
		assertTrue(pairing.isExpired(NOW.plusSeconds(600)));
	}
}

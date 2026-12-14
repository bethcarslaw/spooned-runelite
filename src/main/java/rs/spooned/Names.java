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

import java.util.Locale;
import java.util.regex.Pattern;

/** Normalizes item and boss names the same way the server does before it compares them. */
final class Names
{
	/**
	 * The server uses JavaScript's {@code /^the\s+/i}. JavaScript's \s matches
	 * more than Java's, including the no-break space found in some of the
	 * game's names, so the whitespace is listed in full.
	 */
	private static final Pattern LEADING_THE = Pattern.compile(
		"^the[\\s\\u00a0\\u1680\\u2000-\\u200a\\u2028\\u2029\\u202f\\u205f\\u3000\\ufeff]+",
		Pattern.CASE_INSENSITIVE);

	private static final Pattern NOT_ALPHANUMERIC = Pattern.compile("[^a-z0-9]");

	private Names()
	{
	}

	/**
	 * Tiles use the hiscores' boss names, which have "The Corrupted Gauntlet"
	 * where the kill count message has "Corrupted Gauntlet", so a leading
	 * "The" is ignored.
	 */
	static String boss(String name)
	{
		return plain(LEADING_THE.matcher(name).replaceFirst(""));
	}

	/** Lower case, with everything but a-z and 0-9 removed: "K'ril Tsutsaroth" is "kriltsutsaroth". */
	static String plain(String name)
	{
		return NOT_ALPHANUMERIC.matcher(name.toLowerCase(Locale.ROOT)).replaceAll("");
	}
}

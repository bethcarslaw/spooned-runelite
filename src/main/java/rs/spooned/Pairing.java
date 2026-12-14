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

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

/**
 * A pairing request. The request id, the secret and the code are all
 * generated here, so the URL opened in the browser contains nothing from a
 * server response.
 */
final class Pairing
{
	/** No 0, O, 1, I or L, which are easy to misread. */
	static final String CODE_ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
	static final int CODE_LENGTH = 6;

	/** How long the server keeps a request open. */
	static final Duration LIFETIME = Duration.ofMinutes(10);

	private static final int REQUEST_BYTES = 16;
	private static final int SECRET_BYTES = 32;

	/** Identifies the request in the approval page's URL. */
	final String request;
	/** Never displayed. Required to collect the token once the request is approved. */
	final String secret;
	/** Shown in the panel. The player compares it with the approval page, or types it on the website. */
	final String code;
	final Instant expiresAt;

	private Pairing(String request, String secret, String code, Instant expiresAt)
	{
		this.request = request;
		this.secret = secret;
		this.code = code;
		this.expiresAt = expiresAt;
	}

	static Pairing start(SecureRandom random, Instant now)
	{
		StringBuilder code = new StringBuilder(CODE_LENGTH);

		for (int i = 0; i < CODE_LENGTH; i++)
		{
			code.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
		}

		return new Pairing(token(random, REQUEST_BYTES), token(random, SECRET_BYTES), code.toString(),
			now.plus(LIFETIME));
	}

	/** {@code K7QM4T} as {@code K7Q-M4T}. */
	String displayCode()
	{
		return code.substring(0, 3) + "-" + code.substring(3);
	}

	boolean isExpired(Instant now)
	{
		return !now.isBefore(expiresAt);
	}

	// URL-safe Base64, so the value can go in a URL unescaped
	private static String token(SecureRandom random, int bytes)
	{
		byte[] value = new byte[bytes];
		random.nextBytes(value);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
	}
}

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
import java.time.Instant;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.client.util.LinkBrowser;

/**
 * Pairs this install with a Spooned account, with nothing typed. The plugin
 * makes a request (an id, a secret and a short code), registers it with the
 * server and opens the approval page in the browser. The player checks that
 * the code on the page matches the code in the panel and approves; the plugin
 * long-polls until then, and is given a token.
 *
 * Used on the client thread only.
 */
@Singleton
class PairingFlow
{
	private final SpoonedPlugin plugin;
	private final SpoonedApi api;
	private final SecureRandom random = new SecureRandom();

	/** The request awaiting approval, or null. */
	private Pairing request;
	/** The server has the request, so the player can approve it. */
	private boolean registered;
	private boolean pollPending;
	/** Why pairing failed or was lost, for the panel. Null when there is nothing to say. */
	@Getter
	private String error;

	@Inject
	PairingFlow(SpoonedPlugin plugin, SpoonedApi api)
	{
		this.plugin = plugin;
		this.api = api;
	}

	/** The request has been made but the server has not accepted it yet. */
	boolean isStarting()
	{
		return request != null && !registered;
	}

	/** The code to show while waiting for approval, or null. */
	String code()
	{
		return request != null && registered ? request.displayCode() : null;
	}

	void start()
	{
		Pairing started = Pairing.start(random, Instant.now());
		request = started;
		registered = false;
		error = null;
		plugin.updatePanel();

		api.startPairing(started, new SpoonedApi.Listener<Object>()
		{
			@Override
			public void succeeded(Object answer)
			{
				if (request != started)
				{
					return;
				}

				registered = true;
				openApprovalPage();
				poll();
				plugin.updatePanel();
			}

			@Override
			public void failed(SpoonedApi.Failure failure, String message)
			{
				if (request != started)
				{
					return;
				}

				fail(describe(failure, message));
			}
		});
	}

	/**
	 * Long-polls for the player's approval. Also called every few seconds by
	 * the plugin, which restarts the poll after the server could not be
	 * reached and expires a request nobody approved.
	 */
	void poll()
	{
		Pairing polled = request;

		if (polled == null || !registered || pollPending)
		{
			return;
		}

		if (polled.isExpired(Instant.now()))
		{
			fail("The pairing request ran out. Press Pair to try again.");
			return;
		}

		pollPending = true;
		long polledAt = System.currentTimeMillis();

		api.waitForPairing(polled, new SpoonedApi.Listener<SpoonedApi.PairingAnswer>()
		{
			@Override
			public void succeeded(SpoonedApi.PairingAnswer answer)
			{
				// Cancelled or replaced while this poll was open. A token in it is not kept.
				if (request != polled)
				{
					return;
				}

				pollPending = false;

				if (answer.is("paired") && (answer.token == null || answer.token.isEmpty()))
				{
					fail(describe(SpoonedApi.Failure.REFUSED, null));
				}
				else if (answer.is("paired"))
				{
					api.rememberToken(answer.token);
					clear();
					plugin.paired(answer.displayName);
				}
				else if (answer.is("declined"))
				{
					fail("The pairing request was turned down on the website. Press Pair to try again.");
				}
				else if (answer.is("expired"))
				{
					fail("The pairing request ran out. Press Pair to try again.");
				}
				else if (System.currentTimeMillis() - polledAt >= SpoonedApi.QUICK_RESPONSE_MS)
				{
					poll();
				}
				// Otherwise the server did not hold the request open, and the
				// plugin's timer polls again rather than this looping.
			}

			@Override
			public void failed(SpoonedApi.Failure failure, String message)
			{
				if (request != polled)
				{
					return;
				}

				pollPending = false;

				// Unreachable is temporary: the plugin's timer polls again.
				if (failure != SpoonedApi.Failure.UNREACHABLE)
				{
					fail(describe(failure, message));
				}
			}
		});
	}

	void openApprovalPage()
	{
		if (request != null)
		{
			String page = api.approvalPage(request);

			if (page != null)
			{
				LinkBrowser.browse(page);
			}
		}
	}

	/** Stops waiting for approval. The request expires on the server unused. */
	void cancel()
	{
		clear();
		plugin.updatePanel();
	}

	/** Ends any request and shows the panel why. */
	void fail(String why)
	{
		clear();
		error = why;
		plugin.updatePanel();
	}

	/** Drops any request and error, without touching the panel. */
	void reset()
	{
		clear();
		error = null;
	}

	private void clear()
	{
		api.cancelPairingWait();
		request = null;
		registered = false;
		pollPending = false;
	}

	private static String describe(SpoonedApi.Failure failure, String message)
	{
		if (message != null)
		{
			return message;
		}

		if (failure == SpoonedApi.Failure.UNREACHABLE)
		{
			return "Could not reach the website. Try again in a moment.";
		}

		return "The website could not start pairing. Press Pair to try again.";
	}
}

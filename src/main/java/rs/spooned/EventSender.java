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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;

/**
 * Sends what the watchers find to the website, as the player's settings
 * allow: claims, kill counts, logins and logouts. What could not be sent is
 * kept for another try, and the last few are kept for the panel.
 *
 * Used on the client thread only.
 */
@Slf4j
@Singleton
class EventSender
{
	private static final String CLAIMS_OFF =
		"Not submitted, because \"Submit claims automatically\" is off in the plugin's settings.";

	/** How many sent events the panel lists. */
	private static final int HISTORY = 5;

	private final SpoonedPlugin plugin;
	private final SpoonedApi api;
	private final SpoonedConfig config;
	private final Screenshots screenshots;
	private final NewsFeed newsFeed;

	private final Outbox outbox = new Outbox();
	private final Deque<SentEvent> sent = new ArrayDeque<>();

	@Inject
	EventSender(SpoonedPlugin plugin, SpoonedApi api, SpoonedConfig config, Screenshots screenshots, NewsFeed newsFeed)
	{
		this.plugin = plugin;
		this.api = api;
		this.config = config;
		this.screenshots = screenshots;
		this.newsFeed = newsFeed;
	}

	/** Drops what is waiting to be sent again: it belongs to a pairing that has ended. */
	void clearQueue()
	{
		outbox.clear();
	}

	/** Drops everything, as the plugin stops. */
	void reset()
	{
		outbox.clear();
		sent.clear();
	}

	/** The last few events sent, the latest first. */
	List<SentEvent> sent()
	{
		return new ArrayList<>(sent);
	}

	/**
	 * Says that the account logged out or hopped worlds, with its experience
	 * then. The hiscores update then, which is when an event that counts
	 * stats can read them again.
	 */
	void reportLogout(Account account, Map<String, Integer> xp)
	{
		deliver(new Messages.Logout(account, xp), Collections.emptyList(), 1);
	}

	/**
	 * Says that the account logged in from the login screen, with its
	 * experience then. The hiscores still show its last logout, which is
	 * where its session starts. Never retried: a login that arrives late
	 * would be dated late.
	 */
	void reportLogin(Account account, Map<String, Integer> xp)
	{
		deliver(new Messages.Login(account, xp), Collections.emptyList(), 1);
	}

	/**
	 * Says that the account was in game when an event began to count its
	 * stats, or when something opened that counts its experience from then
	 * on, with its experience then. Never retried, as a login is not: the
	 * website takes the experience as of when it arrives.
	 */
	void reportPlaying(Account account, Map<String, Integer> xp)
	{
		deliver(new Messages.Playing(account, xp), Collections.emptyList(), 1);
	}

	/**
	 * Sends an event that a mod will review, unless the player turned
	 * automatic claims off. A screenshot goes with it when a bingo taking the
	 * claim keeps them.
	 */
	void submitClaim(Messages.Event event, boolean screenshot)
	{
		if (!config.submitClaims())
		{
			return;
		}

		if (screenshot)
		{
			// Read again once the frame is in: the setting may have been turned off while it was taken.
			screenshots.take(png ->
			{
				if (config.submitClaims())
				{
					deliver(event, png == null ? Collections.emptyList() : Collections.singletonList(png), 1);
				}
			});
		}
		else
		{
			deliver(event, Collections.emptyList(), 1);
		}
	}

	/**
	 * Submits play beyond a drop that a session, a raid clear or a diary
	 * recorded, with its screenshots in the order the record names them.
	 */
	void submitSeen(Messages.Seen event, List<byte[]> pictures)
	{
		// Read again: the setting may have been turned off while the session ran.
		if (config.submitClaims())
		{
			deliver(event, pictures, 1);
		}
	}

	/**
	 * Sends a kill count line, unless the player turned automatic claims off:
	 * with that setting off the plugin counts nothing. It is not a claim, and
	 * the website counts it only provisionally until the hiscores confirm it,
	 * so the panel and the chat say nothing of it.
	 */
	void sendKillCount(Messages.KillCount killCount)
	{
		if (config.submitClaims())
		{
			deliver(killCount, Collections.emptyList(), 1);
		}
	}

	/** Why an event is no longer to be sent, or null if it still is: its setting was turned off since. */
	private String stoppedBySetting(Messages.Event event)
	{
		return event instanceof Messages.Stats || config.submitClaims() ? null : CLAIMS_OFF;
	}

	private void deliver(Messages.Event event, List<byte[]> pictures, int attempt)
	{
		long sentAt = System.currentTimeMillis();

		// A retry whose pictures could not be kept no longer names them.
		if (event instanceof Messages.Seen && pictures.isEmpty())
		{
			((Messages.Seen) event).record.forgetShots();
		}

		api.send(event, pictures, new SpoonedApi.Listener<SpoonedApi.Receipt>()
		{
			@Override
			public void succeeded(SpoonedApi.Receipt receipt)
			{
				log.debug("Sent \"{}\" in {} ms", event.label(), System.currentTimeMillis() - sentAt);
				received(event, receipt);
			}

			@Override
			public void failed(SpoonedApi.Failure failure, String message)
			{
				if (failure == SpoonedApi.Failure.UNREACHABLE
					&& !(event instanceof Messages.Login || event instanceof Messages.Playing)
					&& outbox.retryLater(event, pictures, attempt, System.currentTimeMillis()))
				{
					recordSent(event, "Cannot reach the website. Retrying soon.", SendResult.RETRYING);
					return;
				}

				if (failure == SpoonedApi.Failure.NOT_PAIRED)
				{
					plugin.pairingLost();
				}

				String why = failure == SpoonedApi.Failure.UNREACHABLE
					? "Could not reach the website."
					: "The website did not accept the request.";
				recordSent(event, message != null ? message : why, SendResult.FAILED);
			}
		});
	}

	/** What the server made of a sent event: the panel's list, a fresh board, and the chat lines. */
	void received(Messages.Event event, SpoonedApi.Receipt receipt)
	{
		recordSent(event, outcome(event, receipt), resultOf(receipt));

		// The new claim shows in the panel as waiting for a mod.
		if (receipt.claimed > 0)
		{
			newsFeed.refreshBoards();
		}

		if (config.chatClaims())
		{
			for (String line : ChatLines.forReceipt(event, receipt))
			{
				plugin.sendChatMessage(line);
			}
		}
	}

	/** The line the panel shows under a sent event. */
	static String outcome(Messages.Event event, SpoonedApi.Receipt receipt)
	{
		if (event instanceof Messages.Stats)
		{
			return receipt.pinged > 0 ? "Your stats will be refreshed" : "Your stats were refreshed recently";
		}

		if (receipt.claimed == 0)
		{
			// When a tile wanted the drop but the claim was refused, the server says why.
			return receipt.refused != null ? receipt.refused : "No matching tile on the board";
		}

		return receipt.claimed == 1 ? "Claim submitted" : receipt.claimed + " claims submitted";
	}

	static SendResult resultOf(SpoonedApi.Receipt receipt)
	{
		if (receipt.claimed > 0 || receipt.pinged > 0)
		{
			return SendResult.DONE;
		}

		return receipt.refused != null ? SendResult.FAILED : SendResult.IGNORED;
	}

	/** Adds a sent event to the panel's list, replacing an earlier attempt at the same event. */
	private void recordSent(Messages.Event event, String outcome, SendResult result)
	{
		// A kill count line comes with every kill, and being found in game asks for nothing:
		// neither is anything for the player to act on.
		if (event instanceof Messages.KillCount || event instanceof Messages.Playing)
		{
			return;
		}

		sent.removeIf(earlier -> earlier.getEvent() == event);
		sent.addFirst(new SentEvent(event, Instant.now(), outcome, result));

		while (sent.size() > HISTORY)
		{
			sent.removeLast();
		}

		plugin.updatePanel();
	}

	/** Sends again what is due to be. Called every few seconds. */
	void retryQueued()
	{
		for (Outbox.Pending pending : outbox.takeDue(System.currentTimeMillis()))
		{
			// Read the settings again: what was queued before one was turned off is not sent.
			String stopped = stoppedBySetting(pending.event);

			if (stopped != null)
			{
				recordSent(pending.event, stopped, SendResult.FAILED);
				continue;
			}

			deliver(pending.event, pending.screenshots, pending.attempts + 1);
		}
	}
}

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
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.Notifier;

/**
 * Keeps the panel's boards current and reports news in chat while the player
 * is in a live bingo.
 *
 * News (a mod's decision, a teammate's tile) comes from a long-poll that the
 * server holds open until there is some. The boards are fetched again after
 * any news or claim and once a minute, because other teams' progress is not
 * sent as news.
 *
 * Used on the client thread only.
 */
@Slf4j
@Singleton
class NewsFeed
{
	/** Delay before polling again after a failure. Doubles up to the maximum. */
	private static final long RETRY_MS = 5_000;
	private static final long RETRY_MAX_MS = 60_000;

	/** Quick responses in a row before the poll backs off. */
	private static final int QUICK_RESPONSES_ALLOWED = 3;

	private final SpoonedPlugin plugin;
	private final SpoonedApi api;
	private final SpoonedConfig config;
	private final Notifier notifier;

	private Boards boards;
	private boolean boardsPending;
	/** Something changed while the boards were being fetched, so fetch them again. */
	private boolean boardsStale;
	/** The login standings line has been sent to chat. */
	private boolean standingsAnnounced;
	/** The last random event whose time ran out here, so that the boards are asked for once when it does. */
	private String endedRandomEvent;

	/** Where the last news ended. Null starts from now. */
	private String cursor;
	private boolean newsPending;
	private int failures;
	private int quickResponses;
	/** Earliest time of the next poll after backing off, in epoch milliseconds. */
	private long retryAt;

	@Inject
	NewsFeed(SpoonedPlugin plugin, SpoonedApi api, SpoonedConfig config, Notifier notifier)
	{
		this.plugin = plugin;
		this.api = api;
		this.config = config;
		this.notifier = notifier;
	}

	List<Boards.Board> boards()
	{
		return boards == null ? Collections.emptyList() : boards.list();
	}

	/** Stops the poll and drops everything tied to the account that was logged in. */
	void reset()
	{
		api.cancelFeed();
		newsPending = false;
		boardsPending = false;
		boardsStale = false;
		standingsAnnounced = false;
		boards = null;
		cursor = null;
		failures = 0;
		quickResponses = 0;
		retryAt = 0;
	}

	/** Starts the long-poll if it is not running and the player is in a live bingo. */
	void pollNews()
	{
		if (newsPending || !plugin.isPlaying() || System.currentTimeMillis() < retryAt)
		{
			return;
		}

		newsPending = true;
		Account account = plugin.getAccount();
		long polledAt = System.currentTimeMillis();

		api.news(account, cursor, new SpoonedApi.Listener<News>()
		{
			@Override
			public void succeeded(News news)
			{
				newsPending = false;

				// Not for an account that logged out while the poll was open.
				if (account == plugin.getAccount())
				{
					failures = 0;
					cursor = news.cursor;
					handleNews(news.list());
				}

				// The server holds the poll open until there is news. Responses that
				// keep coming straight back mean it is not, so back off.
				boolean quick = System.currentTimeMillis() - polledAt < SpoonedApi.QUICK_RESPONSE_MS;
				quickResponses = quick ? quickResponses + 1 : 0;

				if (quickResponses >= QUICK_RESPONSES_ALLOWED)
				{
					retryAt = System.currentTimeMillis() + retryDelay(quickResponses - QUICK_RESPONSES_ALLOWED + 1);
					return;
				}

				pollNews();
			}

			@Override
			public void failed(SpoonedApi.Failure failure, String message)
			{
				newsPending = false;

				if (failure == SpoonedApi.Failure.NOT_PAIRED)
				{
					plugin.pairingLost();
					return;
				}

				// The server did not accept the cursor: start again from now.
				if (failure == SpoonedApi.Failure.REFUSED)
				{
					cursor = null;
				}

				failures++;
				retryAt = System.currentTimeMillis() + retryDelay(failures);
				log.debug("News poll failed: {} {}", failure, message);
			}
		});
	}

	/** Doubling from RETRY_MS to RETRY_MAX_MS, plus up to a quarter more so clients do not retry in step. */
	private static long retryDelay(int attempt)
	{
		long delay = Math.min(RETRY_MAX_MS, RETRY_MS << Math.min(attempt - 1, 4));
		return delay + ThreadLocalRandom.current().nextLong(delay / 4);
	}

	/** Says each notice in chat, notifies a decision and spotlights a big moment, as the settings allow. */
	void handleNews(List<News.Notice> notices)
	{
		for (News.Notice notice : notices)
		{
			String line = NewsLines.line(notice);

			if (line == null)
			{
				continue;
			}

			boolean aboutTeam = NewsLines.about(notice) == NewsLines.Audience.TEAM;

			if (aboutTeam ? config.chatTeam() : config.chatClaims())
			{
				plugin.sendChatMessage(line);
			}

			if (NewsLines.isDecision(notice))
			{
				notifier.notify(config.notifyDecisions(), line);
			}

			// A big moment also gets a card on the game screen; the chat line stays in the history
			Spotlight spotlight = Spotlight.wanted(notice.kind, config) ? Spotlight.of(notice, boards()) : null;
			if (spotlight != null)
			{
				plugin.spotlight(spotlight);
			}
		}

		if (!notices.isEmpty())
		{
			refreshBoards();
		}
	}

	/** Fetches the boards, standings and claims of the bingos being played. */
	void refreshBoards()
	{
		if (!plugin.isPlaying())
		{
			if (boards != null)
			{
				boards = null;
				plugin.updatePanel();
			}

			return;
		}

		if (boardsPending)
		{
			boardsStale = true;
			return;
		}

		boardsPending = true;
		Account account = plugin.getAccount();

		api.boards(account, new SpoonedApi.Listener<Boards>()
		{
			@Override
			public void succeeded(Boards answer)
			{
				boardsPending = false;

				if (account == plugin.getAccount())
				{
					// The session says which drops to submit, and a random event changes that as it starts and ends
					boolean changed = boards != null && !openRandomEvents(boards).equals(openRandomEvents(answer));
					boards = answer;
					announceStandings();
					plugin.updatePanel();

					if (changed)
					{
						plugin.refreshSession();
					}
				}

				if (boardsStale)
				{
					boardsStale = false;
					refreshBoards();
				}
			}

			@Override
			public void failed(SpoonedApi.Failure failure, String message)
			{
				boardsPending = false;
				boardsStale = false;

				if (failure == SpoonedApi.Failure.NOT_PAIRED)
				{
					plugin.pairingLost();
				}
				else
				{
					log.debug("Boards request failed: {} {}", failure, message);
				}
			}
		});
	}

	/**
	 * Called each tick. A random event's box counts down in seconds, so it is
	 * redrawn here and not with the panel. Once its time is up the boards are
	 * fetched again, because the next random event may already be running.
	 */
	void tick(Instant now)
	{
		for (Boards.Board board : boards())
		{
			if (board.random == null)
			{
				continue;
			}

			Instant endsAt = Countdown.parse(board.random.endsAt);
			plugin.tickPanel();

			if (endsAt != null && !now.isBefore(endsAt) && !board.random.id.equals(endedRandomEvent))
			{
				endedRandomEvent = board.random.id;
				refreshBoards();
			}
		}
	}

	/** The random events the team can still finish. */
	private static List<String> openRandomEvents(Boards boards)
	{
		return boards.list().stream().filter(board -> board.random != null && !board.random.finished)
			.map(board -> board.random.id).collect(Collectors.toList());
	}

	/** Once per login: the team's standing in each bingo being played. */
	private void announceStandings()
	{
		if (standingsAnnounced || boards.list().isEmpty())
		{
			return;
		}

		standingsAnnounced = true;

		if (config.chatTeam())
		{
			for (Boards.Board board : boards.list())
			{
				plugin.sendChatMessage(NewsLines.standing(board));
			}
		}
	}
}

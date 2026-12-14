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

/**
 * Builds the chat messages for {@link News} notices. The wording matches the
 * website's own notifications.
 */
final class NewsLines
{
	private NewsLines()
	{
	}

	/** Which chat option a notice is under: {@link SpoonedConfig#chatClaims} or {@link SpoonedConfig#chatTeam}. */
	enum Audience
	{
		PLAYER,
		TEAM,
	}

	static Audience about(News.Notice notice)
	{
		if (notice.kind == null)
		{
			return Audience.PLAYER;
		}

		switch (notice.kind)
		{
			// A tile opening is the team's news, like a teammate completing one.
			case "team_tile":
			case "tile_opened":
			case "team_line":
			case "team_board":
			case "lead":
			case "last_hour":
			case "ended":
			case "random_fired":
				return Audience.TEAM;
			default:
				return Audience.PLAYER;
		}
	}

	/** Returns null for a kind this version of the plugin does not know. */
	static String line(News.Notice notice)
	{
		if (notice.kind == null)
		{
			return null;
		}

		switch (notice.kind)
		{
			case "claim_decided":
				return decided(notice);
			case "team_tile":
				return notice.player + " completed " + name(notice.tile, "a tile") + won(notice.points) + ".";
			case "placed":
				return "You're on " + name(notice.team, "a team") + " in " + name(notice.bingo, "your event") + ".";
			case "signup_decided":
				return notice.accepted
					? "You're in " + name(notice.bingo, "your event") + ". You'll get a message here when you are placed on a team."
					: "Your sign-up for " + name(notice.bingo, "your event") + " was declined." + quoted(notice.reason);
			case "your_pick":
				return "It's your pick for " + name(notice.team, "a team") + " in " + name(notice.bingo, "your event") + ".";
			case "team_line":
				return name(notice.team, "Your team") + " completed a line: " + (notice.line == null ? "a line" : notice.line)
					+ won(notice.points) + ".";
			case "team_board":
				return name(notice.team, "Your team") + " completed the full board" + won(notice.points) + ".";
			case "lead":
				return name(notice.team, "A team") + " took 1st place in " + name(notice.bingo, "your event") + ".";
			case "last_hour":
				return "One hour left in " + name(notice.bingo, "your event") + "."
					+ (notice.leader == null ? "" : " " + name(notice.leader.team, "A team") + " leads by " + notice.leader.by
						+ (notice.leader.by == 1 ? " point." : " points."));
			case "ended":
				return name(notice.bingo, "Your event") + " has ended."
					+ (notice.first == null ? "" : " " + name(notice.first, "A team") + " finished first.")
					+ " " + Spotlight.claimsLine(notice.reviewHours);
			case "gz":
				return notice.count + (notice.count == 1 ? " person said" : " people said") + " GZ on your " + notice.claim + ".";
			case "tile_opened":
				return opened(notice);
			case "random_fired":
				return notice.random == null ? null
					: "A random event has started. " + notice.random.title() + ". " + notice.pays;
			default:
				return null;
		}
	}

	/**
	 * "Winter Bingo is live. Iron Wolves are 2nd with 87 points, 3 behind
	 * Sapphire Sharks." Where points are not what the event counts: "Spring
	 * Trail is live. Iron Wolves are 2nd. Clue 9 of 17 · 3 clues behind
	 * Sapphire Sharks.", or "Boss of the Week is live. You are 3rd of 12
	 * players with +97 kills gained."
	 */
	static String standing(Boards.Board board)
	{
		String bingo = board.bingo == null || board.bingo.name == null ? "Your event" : board.bingo.name;
		String team = board.team == null || board.team.name == null ? "Your team" : board.team.name;
		Boards.TeamStanding standing = board.standing;
		String line = bingo + " is live. ";

		if (standing == null || standing.points == null)
		{
			return line + "You're on " + team + ".";
		}

		if (board.week != null)
		{
			String gain = board.week.gain == null ? null : board.week.gain + " " + board.week.unit;
			return line + (gain == null ? "You are playing."
				: board.week.place == null ? "You have " + gain + "."
				: "You are " + board.week.place + " " + board.week.of + " with " + gain + ".");
		}

		if (board.trail != null || board.bounties != null && board.bounties.note != null)
		{
			return line + (standing.rank == null ? "" : team + " are " + standing.rank + ". ") + standing.line + ".";
		}

		String points = standing.points + (standing.points == 1 ? " point" : " points");

		if (standing.place == null)
		{
			return line + team + " have " + points + ".";
		}

		return line + team + " are " + standing.place + " with " + points
			+ (standing.gap == null ? "" : ", " + standing.gap) + ".";
	}

	static boolean isDecision(News.Notice notice)
	{
		return "claim_decided".equals(notice.kind);
	}

	private static String decided(News.Notice notice)
	{
		String claim = notice.claim;
		String tile = name(notice.tile, "a tile");

		if (notice.verdict == null)
		{
			return null;
		}

		switch (notice.verdict)
		{
			case "approved":
				if (notice.completes)
				{
					return "Approved: your " + claim + ". " + tile + " is complete" + won(notice.points) + ".";
				}

				return notice.points > 0
					? "Approved: your " + claim + ". +" + notice.points + " on " + tile + "."
					: "Approved: your " + claim + ". Your claim counts toward " + tile + ".";
			case "rejected":
				return "Rejected: your " + claim + " for " + tile + "." + quoted(notice.reason)
					+ " Resubmit the claim on the website.";
			case "needs_more":
				return "A mod has a question about your " + claim + "." + quoted(notice.reason) + " Reply on the website.";
			case "reversed":
				return "Reversed: the " + ("rejected".equals(notice.was) ? "rejection" : "approval")
					+ " of your " + claim + "." + quoted(notice.reason) + " Your claim is waiting for a mod again.";
			default:
				return null;
		}
	}

	/** "Vorkath's head is open for Ruby.", or "Kraken and Zulrah are open for Ruby." */
	private static String opened(News.Notice notice)
	{
		if (notice.tiles == null || notice.tiles.isEmpty())
		{
			return null;
		}

		StringBuilder names = new StringBuilder();
		for (int i = 0; i < notice.tiles.size(); i++)
		{
			if (i > 0)
			{
				names.append(i == notice.tiles.size() - 1 ? " and " : ", ");
			}
			names.append(name(notice.tiles.get(i), "a tile"));
		}

		String verb = notice.tiles.size() == 1 ? " is open for " : " are open for ";
		return names + verb + name(notice.team, "your team") + ".";
	}

	private static String name(News.Named named, String otherwise)
	{
		return named == null || named.name == null ? otherwise : named.name;
	}

	private static String won(int points)
	{
		return points > 0 ? ", +" + points : "";
	}

	private static String quoted(String reason)
	{
		return reason == null || reason.isEmpty() ? "" : " \"" + reason + "\"";
	}
}

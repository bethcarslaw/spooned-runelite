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

import java.awt.Color;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Value;
import net.runelite.client.ui.ColorScheme;

/**
 * A card shown at the top of the game screen for a big moment: something
 * the player's team completed or won, a random event starting, or the event's
 * last hour or end. Made from the news the plugin already asks for, so nothing
 * new is sent.
 */
@Value
@AllArgsConstructor
class Spotlight
{
	/** The shape drawn at the card's left, beside the words. */
	enum Mark
	{
		TILE,
		LINE,
		BOARD,
		LEAD,
		HOUR,
		END,
		/** A random event's own picture, in place of a shape. */
		PICTURE,
	}

	/** Green for what a team completed, the game's yellow for 1st place and the clock. */
	static final Color DONE = new Color(0x43, 0xe0, 0x7b);

	/** The event's name, small, over the title. */
	String event;
	String title;
	/** The line under the title, or null. */
	String detail;
	/** Large, at the right: {@code 1st} for 1st place; null for nothing. */
	String corner;
	Mark mark;
	/** The team's colour for its own moments; RuneLite's orange for the event's. */
	Color edge;
	/** For {@link Mark#PICTURE}. Null otherwise. */
	Plays.Picture picture;

	Spotlight(String event, String title, String detail, String corner, Mark mark, Color edge)
	{
		this(event, title, detail, corner, mark, edge, null);
	}

	/**
	 * The spotlight a notice stands for, or null for news that has none (a
	 * claim approved without completing a tile, a sign-up, a pick). {@code boards}
	 * gives the teams' colours.
	 */
	static Spotlight of(News.Notice notice, List<Boards.Board> boards)
	{
		if (notice.kind == null)
		{
			return null;
		}

		String event = name(notice.bingo, "Your event");

		switch (notice.kind)
		{
			case "claim_decided":
				if (!"approved".equals(notice.verdict) || !notice.completes)
				{
					return null;
				}
				return new Spotlight(event, name(notice.team, "Your team") + " completed " + name(notice.tile, "a tile"),
					points(notice.points) + "with your " + notice.claim, null, Mark.TILE, colourOf(notice.team, boards));
			case "team_tile":
				return new Spotlight(event, teamOf(notice.bingo, boards) + " completed " + name(notice.tile, "a tile"),
					points(notice.points) + "with " + possessive(notice.player) + " " + notice.claim, null, Mark.TILE,
					ownColour(boardOf(notice.bingo, boards)));
			case "team_line":
				return new Spotlight(event, name(notice.team, "Your team") + " completed a line",
					capitalised(notice.line == null ? "a line" : notice.line) + ": +" + notice.points
						+ (notice.points == 1 ? " point" : " points"),
					null, Mark.LINE, colourOf(notice.team, boards));
			case "team_board":
				return new Spotlight(event, name(notice.team, "Your team") + " completed the full board",
					notice.points > 0 ? "+" + notice.points + (notice.points == 1 ? " point" : " points") : null,
					null, Mark.BOARD, colourOf(notice.team, boards));
			case "lead":
				return new Spotlight(event, name(notice.team, "A team") + " took 1st place",
					notice.points + (notice.points == 1 ? " point" : " points")
						+ (notice.second == null || notice.ahead <= 0 ? "" : ", " + notice.ahead + " ahead of " + name(notice.second, "2nd")),
					"1st", Mark.LEAD, colourOf(notice.team, boards));
			case "last_hour":
				return new Spotlight(event, "One hour left in " + event,
					notice.leader == null ? null
						: name(notice.leader.team, "A team") + " leads by " + notice.leader.by
							+ (notice.leader.by == 1 ? " point" : " points"),
					null, Mark.HOUR, ColorScheme.BRAND_ORANGE);
			case "ended":
				return new Spotlight(event, event + " has ended",
					(notice.first == null ? "" : name(notice.first, "A team") + " finished first. ") + claimsLine(notice.reviewHours),
					null, Mark.END, ColorScheme.BRAND_ORANGE);
			case "random_fired":
				return notice.random == null ? null : new Spotlight(event, notice.random.title(), notice.pays, null, Mark.PICTURE,
					ColorScheme.BRAND_ORANGE, notice.random.picture);
			default:
				return null;
		}
	}

	/**
	 * Whether the player wants a spotlight for news of this kind. Their own
	 * claim completing a tile always shows while spotlights are on; each other
	 * moment has its own setting.
	 */
	static boolean wanted(String kind, SpoonedConfig config)
	{
		if (kind == null || !config.spotlight())
		{
			return false;
		}

		switch (kind)
		{
			case "team_tile":
				return config.spotlightTeammates();
			case "team_line":
			case "team_board":
				return config.spotlightLines();
			case "lead":
				return config.spotlightLead();
			case "last_hour":
			case "ended":
				return config.spotlightReminders();
			case "random_fired":
				return config.spotlightRandomEvents();
			default:
				return true;
		}
	}

	/** "Claims close in 24 hours.", or "Claims are closed." */
	static String claimsLine(int reviewHours)
	{
		return reviewHours <= 0 ? "Claims are closed."
			: "Claims close in " + reviewHours + (reviewHours == 1 ? " hour." : " hours.");
	}

	private static String points(int points)
	{
		return points > 0 ? "+" + points + (points == 1 ? " point, " : " points, ") : "";
	}

	private static String possessive(String name)
	{
		if (name == null)
		{
			return "a teammate's";
		}
		return name.endsWith("s") ? name + "'" : name + "'s";
	}

	private static String capitalised(String text)
	{
		return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
	}

	private static String name(News.Named named, String otherwise)
	{
		return named == null || named.name == null ? otherwise : named.name;
	}

	private static Boards.Board boardOf(News.Named bingo, List<Boards.Board> boards)
	{
		for (Boards.Board board : boards)
		{
			if (bingo != null && board.bingo != null && bingo.name != null && bingo.name.equals(board.bingo.name))
			{
				return board;
			}
		}
		return null;
	}

	private static String teamOf(News.Named bingo, List<Boards.Board> boards)
	{
		Boards.Board board = boardOf(bingo, boards);
		return board == null || board.team == null || board.team.name == null ? "Your team" : board.team.name;
	}

	// A team's colour from the standings the panel already has, matched by its number
	private static Color colourOf(News.Named team, List<Boards.Board> boards)
	{
		for (Boards.Board board : boards)
		{
			for (Boards.Standing standing : board.standings())
			{
				if (team != null && team.number != null && standing.team != null
					&& standing.team.number == team.number)
				{
					return PanelPaint.teamColor(standing.team.color, ColorScheme.BRAND_ORANGE);
				}
			}
		}
		return ColorScheme.BRAND_ORANGE;
	}

	// The player's own team's colour on a board
	private static Color ownColour(Boards.Board board)
	{
		return PanelPaint.teamColor(board == null || board.team == null ? null : board.team.color, ColorScheme.BRAND_ORANGE);
	}
}

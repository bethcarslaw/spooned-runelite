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
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.MenuAction;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws what the player pinned from the panel: each team with its place, then
 * the random event with its time left while one runs, then
 * a line for each tile, or for the one the team is on, with a thin bar, and only
 * the lines in the compact style. Nothing is drawn behind them unless the player chooses the
 * website's dark glass, so the box covers as little of the game as it can.
 */
class PinnedTilesOverlay extends Overlay
{
	private static final int WIDTH = 200;
	private static final int PAD = 9;
	private static final int COMPACT_WIDTH = 190;
	/** Each of a random event's two lines, which have no bar under them. */
	private static final int RANDOM_ROW = 19;
	private static final int COMPACT_RANDOM_ROW = 16;
	// Dark, so a bar reads over grass, snow or sand alike
	private static final Color TRACK = new Color(0, 0, 0, 150);
	private static final Color DIVIDER = new Color(0, 0, 0, 120);

	static final class Group
	{
		final String team;
		/** The team's colour, or null. */
		final Color color;
		/** "1st · 90", or null. */
		final String rank;
		/** The random event running now, or null with none running or none pinned. */
		final Boards.RandomEvent random;
		final List<Line> lines;

		Group(String team, Color color, String rank, Boards.RandomEvent random, List<Line> lines)
		{
			this.team = team;
			this.color = color;
			this.rank = rank;
			this.random = random;
			this.lines = lines;
		}
	}

	/** A pinned tile, a contract with its time left, or what the team is on now. */
	static final class Line
	{
		final String name;
		/** May be null, as may {@code progress}. */
		final String points;
		final String progress;
		final double fraction;
		final boolean complete;
		final int waiting;

		Line(String name, String points, String progress, double fraction, boolean complete, int waiting)
		{
			this.name = name;
			this.points = points;
			this.progress = progress;
			this.fraction = fraction;
			this.complete = complete;
			this.waiting = waiting;
		}

		boolean isWaiting()
		{
			return !complete && waiting > 0;
		}
	}

	private final SpoonedConfig config;

	// Client thread only, which is also the thread overlays render on
	private List<Group> groups = Collections.emptyList();

	@Inject
	PinnedTilesOverlay(SpoonedPlugin plugin, SpoonedConfig config)
	{
		super(plugin);
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		addMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, OverlayManager.OPTION_CONFIGURE, "Spooned pinned tiles");
	}

	void update(List<Boards.Board> boards, Pins pins)
	{
		groups = groupsOf(boards, pins);
	}

	static List<Group> groupsOf(List<Boards.Board> boards, Pins pins)
	{
		List<Group> groups = new ArrayList<>();

		for (Boards.Board board : boards)
		{
			Plays.Followed followed = board.followed;
			Boards.RandomEvent random = pins.has(BingoTabs.bingoId(board), Pins.RANDOM) ? board.random : null;

			if (followed != null && pins.has(BingoTabs.bingoId(board), Pins.FOLLOWED))
			{
				Line line = new Line(followed.text, followed.points, followed.progress == null ? "" : followed.progress,
					followed.fraction, false, followed.waiting);
				groups.add(followed.title == null
					? new Group(teamName(board), teamColor(board), followed.rank, random, Collections.singletonList(line))
					: new Group(followed.title, null, followed.rank, random, Collections.singletonList(line)));
				continue;
			}

			List<Line> lines = new ArrayList<>();

			for (String tileId : pins.tilesOf(BingoTabs.bingoId(board)))
			{
				for (Boards.Tile tile : board.tiles())
				{
					if (tileId.equals(tile.id))
					{
						lines.add(lineOf(board, tile));
					}
				}
			}

			if (!lines.isEmpty() || random != null)
			{
				groups.add(new Group(teamName(board), teamColor(board), board.standing == null ? null : board.standing.rank, random,
					lines));
			}
		}

		return groups;
	}

	private static String teamName(Boards.Board board)
	{
		return board.team == null || board.team.name == null ? "Your team" : board.team.name;
	}

	private static Color teamColor(Boards.Board board)
	{
		return board.team == null || board.team.color == null ? null : PanelPaint.teamColor(board.team.color);
	}

	private static Line lineOf(Boards.Board board, Boards.Tile tile)
	{
		if (board.contracts != null)
		{
			for (Plays.Contract contract : board.contracts.open())
			{
				if (contract.tile == tile.position)
				{
					return new Line(tile.name, contract.worth, contract.left + " left", tile.fraction, tile.isComplete(), tile.waiting);
				}
			}
		}

		String progress = tile.progress == null || tile.progress.isEmpty() ? "Not started" : tile.progress;
		return new Line(tile.name, tile.points, progress, tile.fraction, tile.isComplete(), tile.waiting);
	}

	// A random event in fewer words, with what finishing now would pay
	private static Line lineOf(Boards.RandomEvent random)
	{
		return new Line(random.pin, random.worth, random.progress == null ? "" : random.progress, random.share, random.finished,
			random.waiting ? 1 : 0);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showPinnedTiles() || groups.isEmpty())
		{
			return null;
		}
		return paint(graphics, groups, Instant.now(), new Look(config.pinnedStyle(), config.pinnedBackground(),
			config.pinnedOpacity(), config.pinnedPoints(), config.pinnedBarColor()));
	}

	/** How a player has chosen to see their pinned tiles. */
	static final class Look
	{
		static final Look DEFAULT = new Look(SpoonedConfig.Style.STANDARD, SpoonedConfig.Background.NONE,
			Brand.GLASS_OPACITY, true, Brand.SUCCESS);

		final SpoonedConfig.Style style;
		final SpoonedConfig.Background background;
		/** How solid the glass is, from 0 to 100, when there is glass. */
		final int opacity;
		final boolean points;
		final Color bar;

		Look(SpoonedConfig.Style style, SpoonedConfig.Background background, int opacity, boolean points, Color bar)
		{
			this.style = style;
			this.background = background;
			this.opacity = opacity;
			this.points = points;
			this.bar = bar;
		}
	}

	/**
	 * @param now what a random event's time left is measured from
	 */
	static Dimension paint(Graphics2D graphics, List<Group> groups, Instant now, Look look)
	{
		boolean compact = look.style == SpoonedConfig.Style.COMPACT;
		boolean glass = look.background == SpoonedConfig.Background.GLASS;
		int width = compact ? COMPACT_WIDTH : WIDTH;
		int pad = glass ? PAD : 0;

		Graphics2D g = (Graphics2D) graphics.create();
		Brand.smooth(g);
		// The game's own fonts, drawn crisp, as every other box on the game screen
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
		Font bold = FontManager.getRunescapeBoldFont();
		Font regular = FontManager.getRunescapeFont();

		int height = height(groups, compact) + pad * 2;
		// The glass keeps its room at any opacity, so sliding it never moves the tiles
		if (glass)
		{
			Brand.glass(g, width, height, 16, look.opacity);
		}
		// A light line between teams on solid glass; a dark one over the game, as on faint glass
		Color divider = glass && look.opacity >= 50 ? Brand.GLASS_EDGE : DIVIDER;

		int left = pad;
		int right = width - pad;
		int y = pad;
		boolean first = true;
		for (Group group : groups)
		{
			if (!first)
			{
				g.setColor(divider);
				g.fillRect(left, y + 1, right - left, 1);
				y += 7;
			}
			first = false;

			if (!compact)
			{
				// The team, in its colour as the panel shows it, and its place in gold
				int name = left;
				if (group.color != null)
				{
					g.setColor(Color.BLACK);
					g.fill(new RoundRectangle2D.Float(name + 1, y + 4, 8, 8, 3, 3));
					g.setColor(group.color);
					g.fill(new RoundRectangle2D.Float(name, y + 3, 8, 8, 3, 3));
					name += 13;
				}
				PanelPaint.shadowed(g, bold, Brand.INK, group.team, name, y + 12);
				if (group.rank != null)
				{
					PanelPaint.shadowed(g, bold, Brand.GOLD, group.rank, right - g.getFontMetrics(bold).stringWidth(group.rank), y + 12);
				}
				y += 20;
			}

			if (group.random != null)
			{
				String time = Countdown.clock(now, Countdown.parse(group.random.endsAt));
				int timeWidth = g.getFontMetrics(regular).stringWidth(time);
				String name = PanelPaint.fit(g, regular, group.random.name, right - left - timeWidth - 8);
				PanelPaint.shadowed(g, regular, Brand.GOLD, name, left, y + 11);
				PanelPaint.shadowed(g, regular, Brand.GOLD, time, right - timeWidth, y + 11);
				y += compact ? COMPACT_RANDOM_ROW : RANDOM_ROW;
				words(g, lineOf(group.random), look, left, right, y + 11);
				y += (compact ? COMPACT_RANDOM_ROW : RANDOM_ROW) + (group.lines.isEmpty() ? 0 : 3);
			}

			for (Line line : group.lines)
			{
				words(g, line, look, left, right, y + 11);
				y += compact ? 14 : 15;

				bar(g, left, y, right - left, compact ? 2 : 4, line.complete ? 1 : line.fraction,
					line.isWaiting() ? Brand.REVIEW : look.bar);
				y += compact ? 6 : 11;
			}
		}
		g.dispose();
		return new Dimension(width, height);
	}

	// The line's name and what it is worth, and at the right how far along it is
	private static void words(Graphics2D g, Line line, Look look, int left, int right, int baseline)
	{
		Font regular = FontManager.getRunescapeFont();
		Font small = FontManager.getRunescapeSmallFont();
		FontMetrics smallMetrics = g.getFontMetrics(small);
		String progress = line.isWaiting()
			? line.waiting + (line.waiting == 1 ? " claim waiting" : " claims waiting")
			: line.complete ? "Complete" : line.progress;
		Color tone = line.complete ? look.bar : line.isWaiting() ? Brand.REVIEW : Brand.MUTED;

		int progressWidth = smallMetrics.stringWidth(progress);
		String points = look.points && line.points != null ? line.points : "";
		int pointsWidth = points.isEmpty() ? 0 : smallMetrics.stringWidth(points) + 5;
		String name = PanelPaint.fit(g, regular, line.name, right - left - progressWidth - pointsWidth - 8);
		PanelPaint.shadowed(g, regular, Brand.INK, name, left, baseline);
		if (!points.isEmpty())
		{
			PanelPaint.shadowed(g, small, Brand.MUTED, points, left + g.getFontMetrics(regular).stringWidth(name) + 5, baseline);
		}
		PanelPaint.shadowed(g, small, tone, progress, right - progressWidth, baseline);
	}

	// A thin bar in a dark track, outlined so it reads over any scene
	private static void bar(Graphics2D g, int x, int y, int width, int thickness, double share, Color color)
	{
		g.setColor(TRACK);
		g.fill(new RoundRectangle2D.Float(x - 1, y - 1, width + 2, thickness + 2, thickness + 2, thickness + 2));
		double filled = Math.max(0, Math.min(1, share));
		if (filled > 0)
		{
			g.setColor(color);
			g.fill(new RoundRectangle2D.Float(x, y, Math.max(thickness, (float) (width * filled)), thickness, thickness, thickness));
		}
	}

	private static int height(List<Group> groups, boolean compact)
	{
		int height = -4;
		for (int i = 0; i < groups.size(); i++)
		{
			Group group = groups.get(i);
			height += (i == 0 ? 0 : 7) + (compact ? 0 : 20) + group.lines.size() * (compact ? 20 : 26);

			if (group.random != null)
			{
				height += 2 * (compact ? COMPACT_RANDOM_ROW : RANDOM_ROW) + (group.lines.isEmpty() ? 0 : 3);
			}
		}
		return height;
	}
}

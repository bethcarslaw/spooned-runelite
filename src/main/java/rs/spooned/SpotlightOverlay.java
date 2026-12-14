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

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Deque;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.Point;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws a spotlight at the top of the game screen: a card in the website's
 * dark glass that drops in from the top, pops its mark, shows for the time
 * the player chose (six seconds unless they change it) with a gold line
 * along its foot running down, then lifts away. The player may choose a
 * one-line compact card, and a simpler animation or none. Several at once
 * come one after another, each leaving before the next arrives.
 */
class SpotlightOverlay extends Overlay
{
	static final long ENTER_MS = 380;
	static final long SHOW_MS = 6_000;
	static final long LEAVE_MS = 300;

	static final int WIDTH = 420;
	static final int HEIGHT = 76;
	private static final int RADIUS = 10;
	private static final int BADGE = 44;
	private static final int PAD = 16;

	// The compact card: one line, as wide as its words
	static final int COMPACT_HEIGHT = 40;
	private static final int COMPACT_BADGE = 28;
	private static final int COMPACT_PAD = 6;
	private static final int COMPACT_MIN_WIDTH = 220;

	// The longest a frame may move the clock, so a spotlight waits while the client is minimised
	private static final long LONGEST_FRAME_MS = 250;

	/** How a player has chosen to see spotlights. */
	static final class Look
	{
		static final Look DEFAULT = new Look(SpoonedConfig.Style.STANDARD, SpoonedConfig.Animation.FULL, SHOW_MS);

		final SpoonedConfig.Style style;
		final SpoonedConfig.Animation animation;
		final long showMs;

		Look(SpoonedConfig.Style style, SpoonedConfig.Animation animation, long showMs)
		{
			this.style = style;
			this.animation = animation;
			this.showMs = showMs;
		}

		long enterMs()
		{
			return animation == SpoonedConfig.Animation.NONE ? 0 : ENTER_MS;
		}

		long leaveMs()
		{
			return animation == SpoonedConfig.Animation.NONE ? 0 : LEAVE_MS;
		}

		long totalMs()
		{
			return enterMs() + showMs + leaveMs();
		}
	}

	private final Client client;
	private final SpoonedConfig config;
	private final Pictures pictures;

	// Client thread only, which is also the thread overlays render on
	private final Deque<Spotlight> waiting = new ArrayDeque<>();
	private Spotlight showing;
	// How far into its own time the one showing is, and when the last frame was drawn
	private long clock;
	private long lastFrame;

	@Inject
	SpotlightOverlay(SpoonedPlugin plugin, Client client, SpoonedConfig config, Pictures pictures)
	{
		super(plugin);
		this.client = client;
		this.config = config;
		this.pictures = pictures;
		setPosition(OverlayPosition.TOP_CENTER);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
		// Last in the top-centre stack, so it never pushes another overlay there down as it comes and goes
		setPriority(PRIORITY_LOW);
		addMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, OverlayManager.OPTION_CONFIGURE, "Spooned spotlight");
	}

	void show(Spotlight spotlight)
	{
		waiting.add(spotlight);
	}

	void clear()
	{
		waiting.clear();
		showing = null;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.spotlight())
		{
			clear();
			return null;
		}

		Look look = new Look(config.spotlightStyle(), config.spotlightAnimation(), config.spotlightSeconds() * 1000L);
		long now = System.currentTimeMillis();
		long frame = Math.min(LONGEST_FRAME_MS, Math.max(0, now - lastFrame));
		lastFrame = now;

		if (showing != null)
		{
			// Resting the mouse on it holds it up while it is fully shown
			boolean held = clock >= look.enterMs() && clock < look.enterMs() + look.showMs && hovered();
			clock += held ? 0 : frame;

			if (clock >= look.totalMs())
			{
				showing = null;
			}
		}

		if (showing == null)
		{
			showing = waiting.poll();
			clock = 0;
		}

		if (showing == null)
		{
			return null;
		}

		// Null until the game has drawn it, and the badge is empty for that moment
		BufferedImage picture = showing.getPicture() == null ? null : pictures.get(showing.getPicture(), Brand.GOLD);
		return paint(graphics, showing, picture, clock, look);
	}

	private boolean hovered()
	{
		Point mouse = client.getMouseCanvasPosition();
		return mouse != null && getBounds().contains(mouse.getX(), mouse.getY());
	}

	static Dimension paint(Graphics2D graphics, Spotlight spotlight, long at)
	{
		return paint(graphics, spotlight, null, at, Look.DEFAULT);
	}

	/**
	 * Draws the spotlight as it looks {@code at} milliseconds after it began to
	 * come in; returns the card's size.
	 *
	 * @param picture in the badge of a random event's card; null for any other
	 */
	static Dimension paint(Graphics2D graphics, Spotlight spotlight, BufferedImage picture, long at, Look look)
	{
		boolean compact = look.style == SpoonedConfig.Style.COMPACT;
		boolean full = look.animation == SpoonedConfig.Animation.FULL;
		boolean still = look.animation == SpoonedConfig.Animation.NONE;

		Graphics2D g = (Graphics2D) graphics.create();
		Brand.smooth(g);
		int width = compact ? compactWidth(g, spotlight) : WIDTH;
		int height = compact ? COMPACT_HEIGHT : HEIGHT;
		Dimension size = new Dimension(width, height);

		double in = still ? 1 : easeOut(share(at, 0, look.enterMs()));
		double out = still ? 0 : easeIn(share(at, look.enterMs() + look.showMs, look.leaveMs()));
		float alpha = still ? 1f : (float) (share(at, 0, 240) * (1 - out));
		if (alpha <= 0 || at >= look.totalMs())
		{
			g.dispose();
			return size;
		}

		// In from just above, and away the same way
		g.translate(0, -18 * (1 - in) - 12 * out);
		g.setComposite(AlphaComposite.SrcOver.derive(alpha));

		int radius = compact ? 8 : RADIUS;
		Shape card = new RoundRectangle2D.Float(0, 0, width, height, radius * 2, radius * 2);
		shadow(g, width, height, radius);
		g.setPaint(new GradientPaint(0, 0, Brand.GLASS_TOP, 0, height, Brand.GLASS));
		g.fill(card);
		if (full)
		{
			sheen(g, card, width, height, at);
		}
		g.setColor(Brand.GLASS_EDGE);
		g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, width - 1, height - 1, radius * 2, radius * 2));
		g.setColor(Brand.GLASS_LIGHT);
		g.drawLine(radius, 1, width - radius, 1);

		Color tone = tone(spotlight.getMark());
		int badge = compact ? COMPACT_BADGE : BADGE;
		int badgeX = compact ? COMPACT_PAD : PAD;
		int badgeY = (height - badge) / 2;
		badge(g, spotlight.getMark(), picture, tone, badgeX, badgeY, badge, full ? pop(at) : 1);
		if (full && celebrates(spotlight.getMark()))
		{
			sparks(g, tone, badgeX + badge / 2.0, badgeY + badge / 2.0, badge, at);
		}

		if (compact)
		{
			compactWords(g, spotlight, width);
		}
		else
		{
			words(g, spotlight);
		}

		// The time left, running down along the foot
		double left = 1 - share(at, look.enterMs(), look.showMs);
		Shape clip = g.getClip();
		g.clip(card);
		g.setPaint(new GradientPaint(0, 0, Brand.GOLD_DEEP, width, 0, Brand.GOLD));
		g.fill(new Rectangle2D.Double(0, height - (compact ? 2 : 3), width * left, 3));
		g.setClip(clip);
		g.dispose();
		return size;
	}

	private static void words(Graphics2D g, Spotlight spotlight)
	{
		int left = PAD + BADGE + 14;
		int right = WIDTH - PAD;

		if (spotlight.getCorner() != null)
		{
			Font corner = Brand.extraBold(28f);
			FontMetrics metrics = g.getFontMetrics(corner);
			int width = metrics.stringWidth(spotlight.getCorner());
			g.setFont(corner);
			g.setColor(Brand.GOLD);
			g.drawString(spotlight.getCorner(), right - width, HEIGHT / 2 + 10);
			right -= width + 14;
		}

		boolean detail = spotlight.getDetail() != null;
		int eyebrow = detail ? 23 : 30;
		int title = detail ? 43 : 51;

		// The wordmark, then the event
		int mark = Brand.wordmark(g, 12f, Brand.INK, left, eyebrow);
		Font small = Brand.medium(12f);
		g.setFont(small);
		g.setColor(Brand.MUTED);
		int at = left + mark + 7;
		g.drawString("·", at, eyebrow);
		at += g.getFontMetrics().stringWidth("·") + 7;
		g.drawString(PanelPaint.fit(g, small, spotlight.getEvent(), right - at), at, eyebrow);

		int titleLeft = teamSquare(g, spotlight, left, title);
		Font heading = Brand.bold(16f);
		g.setFont(heading);
		g.setColor(Brand.INK);
		g.drawString(PanelPaint.fit(g, heading, spotlight.getTitle(), right - titleLeft), titleLeft, title);

		if (detail)
		{
			Font body = Brand.medium(13f);
			g.setFont(body);
			g.setColor(Brand.MUTED);
			g.drawString(PanelPaint.fit(g, body, spotlight.getDetail(), right - left), left, 61);
		}
	}

	// One line: the team's colour and the moment. The title already says 1st place, so the corner is left off.
	private static void compactWords(Graphics2D g, Spotlight spotlight, int width)
	{
		int left = COMPACT_PAD + COMPACT_BADGE + 10;
		int baseline = 25;
		int titleLeft = teamSquare(g, spotlight, left, baseline);
		Font heading = Brand.bold(14f);
		g.setFont(heading);
		g.setColor(Brand.INK);
		g.drawString(PanelPaint.fit(g, heading, spotlight.getTitle(), width - 14 - titleLeft), titleLeft, baseline);
	}

	// The compact card is as wide as its words, within the standard card's width
	private static int compactWidth(Graphics2D g, Spotlight spotlight)
	{
		int width = COMPACT_PAD + COMPACT_BADGE + 10 + g.getFontMetrics(Brand.bold(14f)).stringWidth(spotlight.getTitle()) + 14;
		if (hasTeam(spotlight))
		{
			width += 15;
		}
		return Math.max(COMPACT_MIN_WIDTH, Math.min(WIDTH, width));
	}

	// A team's own moments carry its colour, as the panel and the website show teams; returns where the words start
	private static int teamSquare(Graphics2D g, Spotlight spotlight, int left, int baseline)
	{
		if (!hasTeam(spotlight))
		{
			return left;
		}
		g.setColor(spotlight.getEdge());
		g.fill(new RoundRectangle2D.Float(left, baseline - 10, 9, 9, 3, 3));
		return left + 15;
	}

	private static boolean hasTeam(Spotlight spotlight)
	{
		return spotlight.getEdge() != null && spotlight.getEdge() != ColorScheme.BRAND_ORANGE;
	}

	// A soft shadow under the card, so it sits above the game rather than on it
	private static void shadow(Graphics2D g, int width, int height, int radius)
	{
		for (int spread = 8; spread >= 1; spread--)
		{
			g.setColor(new Color(0, 0, 0, 9));
			g.fill(new RoundRectangle2D.Float(-spread, -spread + 5, width + spread * 2, height + spread * 2,
				(radius + spread) * 2, (radius + spread) * 2));
		}
	}

	// One narrow band of light across the glass as it arrives
	private static void sheen(Graphics2D g, Shape card, int width, int height, long at)
	{
		double share = easeOut(share(at, 300, 640));
		if (share <= 0 || share >= 1)
		{
			return;
		}

		Graphics2D light = (Graphics2D) g.create();
		light.clip(card);
		double x = -60 + share * (width + 120);
		light.transform(AffineTransform.getShearInstance(-0.45, 0));
		light.translate(height * 0.45, 0);
		light.setPaint(new GradientPaint((float) x - 22, 0, new Color(255, 255, 255, 0),
			(float) x, 0, new Color(255, 255, 255, 46), true));
		light.fill(new Rectangle2D.Double(x - 22, 0, 44, height));
		light.dispose();
	}

	// Green for what a team completed; gold for 1st place, the clock and the end
	private static Color tone(Spotlight.Mark mark)
	{
		return mark == Spotlight.Mark.TILE || mark == Spotlight.Mark.LINE || mark == Spotlight.Mark.BOARD
			? Brand.SUCCESS : Brand.GOLD;
	}

	private static boolean celebrates(Spotlight.Mark mark)
	{
		return mark != Spotlight.Mark.HOUR && mark != Spotlight.Mark.END;
	}

	// The badge's size as it pops in: small, a little past full, then settled
	private static double pop(long at)
	{
		double share = share(at, 100, 520);
		double c = 2.4;
		double t = share - 1;
		return 0.55 + 0.45 * (1 + (c + 1) * t * t * t + c * t * t);
	}

	/**
	 * The mark on a tile-shaped badge, as a board shows a tile: a tick for a
	 * tile, a row of the board for a line, the whole board for a full board.
	 * Each moment has its own shape, so it never rests on colour alone. A random
	 * event has its own picture.
	 */
	private static void badge(Graphics2D graphics, Spotlight.Mark mark, BufferedImage picture, Color tone, int x, int y,
		int size, double scale)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		// Drawn on the standard badge's square, scaled to the size asked for
		g.translate(x + size / 2.0, y + size / 2.0);
		g.scale(scale * size / BADGE, scale * size / BADGE);
		g.translate(-BADGE / 2.0, -BADGE / 2.0);

		g.setColor(withAlpha(tone, 40));
		g.fill(new RoundRectangle2D.Float(0, 0, BADGE, BADGE, 16, 16));
		g.setColor(withAlpha(tone, 150));
		g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, BADGE - 1, BADGE - 1, 16, 16));

		if (mark == Spotlight.Mark.LINE || mark == Spotlight.Mark.BOARD)
		{
			grid(g, tone, mark == Spotlight.Mark.BOARD);
		}
		else if (mark == Spotlight.Mark.PICTURE)
		{
			PanelPaint.picture(g, picture, 4, 4, BADGE - 8, BADGE - 8);
		}
		else
		{
			g.translate(10, 10);
			g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.setColor(tone);
			g.draw(shape(mark));
		}
		g.dispose();
	}

	// A small board: the middle row lit for a line, every tile for a full board
	private static void grid(Graphics2D g, Color tone, boolean full)
	{
		int size = 7;
		int gap = 2;
		int start = (BADGE - (size * 3 + gap * 2)) / 2;
		for (int row = 0; row < 3; row++)
		{
			for (int column = 0; column < 3; column++)
			{
				RoundRectangle2D.Float tile = new RoundRectangle2D.Float(start + column * (size + gap),
					start + row * (size + gap), size, size, 3, 3);
				if (full || row == 1)
				{
					g.setColor(tone);
					g.fill(tile);
				}
				else
				{
					g.setColor(withAlpha(tone, 90));
					g.draw(tile);
				}
			}
		}
	}

	// Specks bursting from the badge, in its colour and the website's bright gold
	private static void sparks(Graphics2D g, Color tone, double cx, double cy, int badge, long at)
	{
		double share = share(at, 280, 860);
		if (share <= 0 || share >= 1)
		{
			return;
		}

		double reach = (27 + 10 * easeOut(share)) * badge / BADGE;
		double size = (3.4 * (1 - share) + 0.8) * Math.max(0.75, badge / (double) BADGE);
		int alpha = (int) Math.round(255 * Math.pow(1 - share, 1.4));
		for (int i = 0; i < 10; i++)
		{
			// Fixed, uneven angles, so the burst looks thrown rather than drawn with a ruler
			double angle = Math.toRadians(i * 36 + ((i * 47) % 17) - 8);
			double distance = reach * (i % 2 == 0 ? 1 : 0.88);
			double x = cx + Math.cos(angle) * distance;
			double y = cy + Math.sin(angle) * distance;
			g.setColor(withAlpha(i % 2 == 0 ? Brand.GOLD_BRIGHT : tone, alpha));
			g.fill(new Ellipse2D.Double(x - size / 2, y - size / 2, size, size));
		}
	}

	// The marks drawn on a 24-unit square, as the panel's icons are
	private static Shape shape(Spotlight.Mark mark)
	{
		Path2D shape = new Path2D.Double();
		switch (mark)
		{
			case TILE:
				shape.moveTo(4, 12.5);
				shape.lineTo(9.5, 18);
				shape.lineTo(20, 6.5);
				break;
			case END:
				// A trophy: the cup, a handle either side, the stem and the base
				shape.moveTo(18, 2);
				shape.lineTo(6, 2);
				shape.lineTo(6, 9);
				shape.curveTo(6, 12.31, 8.69, 15, 12, 15);
				shape.curveTo(15.31, 15, 18, 12.31, 18, 9);
				shape.closePath();
				shape.moveTo(6, 9);
				shape.lineTo(4.5, 9);
				shape.curveTo(3.12, 9, 2, 7.88, 2, 6.5);
				shape.curveTo(2, 5.12, 3.12, 4, 4.5, 4);
				shape.lineTo(6, 4);
				shape.moveTo(18, 9);
				shape.lineTo(19.5, 9);
				shape.curveTo(20.88, 9, 22, 7.88, 22, 6.5);
				shape.curveTo(22, 5.12, 20.88, 4, 19.5, 4);
				shape.lineTo(18, 4);
				shape.moveTo(12, 15);
				shape.lineTo(12, 19);
				shape.moveTo(7, 22);
				shape.lineTo(17, 22);
				break;
			case LEAD:
				shape.moveTo(3, 7);
				shape.lineTo(6.5, 17);
				shape.lineTo(17.5, 17);
				shape.lineTo(21, 7);
				shape.lineTo(15, 11.5);
				shape.lineTo(12, 4);
				shape.lineTo(9, 11.5);
				shape.closePath();
				shape.moveTo(6.5, 21);
				shape.lineTo(17.5, 21);
				break;
			case HOUR:
			default:
				shape.append(new Ellipse2D.Double(2, 2, 20, 20), false);
				shape.moveTo(12, 6.5);
				shape.lineTo(12, 12);
				shape.lineTo(15.5, 14);
				break;
		}
		return shape;
	}

	private static Color withAlpha(Color color, int alpha)
	{
		return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.max(0, Math.min(255, alpha)));
	}

	// How far through a stretch of time a moment is, from 0 before it to 1 after it
	private static double share(long at, long from, long length)
	{
		return Math.max(0, Math.min(1, (at - from) / (double) length));
	}

	private static double easeOut(double t)
	{
		return 1 - Math.pow(1 - t, 3);
	}

	private static double easeIn(double t)
	{
		return t * t * t;
	}
}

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
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import javax.inject.Inject;
import net.runelite.api.MenuAction;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws the event codes of the running bingos the player is in, with the
 * date and time, so that every screenshot shows which bingo it is for and
 * when it was taken.
 */
class EventCodeOverlay extends Overlay
{
	// UTC, like the game's clock. The month is in words so the day cannot be read as the month.
	private static final DateTimeFormatter DATE_TIME = DateTimeFormatter
		.ofPattern("d MMM yyyy HH:mm 'UTC'", Locale.ENGLISH)
		.withZone(ZoneOffset.UTC);

	// With seconds, while a claim's double take must show a different time from its first screenshot
	private static final DateTimeFormatter DATE_TIME_SECONDS = DateTimeFormatter
		.ofPattern("d MMM yyyy HH:mm:ss 'UTC'", Locale.ENGLISH)
		.withZone(ZoneOffset.UTC);

	private static final int HEIGHT = 26;
	private static final int PAD = 9;
	private static final int GAP = 9;

	private final SpoonedConfig config;

	// Client thread only, which is also the thread overlays render on
	private List<Session.Bingo> bingos = Collections.emptyList();
	private boolean seconds;

	@Inject
	EventCodeOverlay(SpoonedPlugin plugin, SpoonedConfig config)
	{
		super(plugin);
		this.config = config;
		setPosition(OverlayPosition.TOP_CENTER);
		addMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, OverlayManager.OPTION_CONFIGURE, "Spooned event code");
	}

	void update(Watch watch)
	{
		bingos = watch.bingosWithEventCode();
		seconds = watch.showsSeconds();
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		Instant now = Instant.now();
		String codes = codes(bingos, EventCodeDays.today(now));

		if (!config.showEventCode() || codes.isEmpty())
		{
			return null;
		}

		String dateTime = config.showDateTime() ? dateTime(now, seconds) : "";
		return paint(graphics, codes, dateTime, config.eventCodeColor(), config.dateTimeColor(), config.eventCodeBackground(),
			config.eventCodeOpacity());
	}

	/** Draws the code and time at the overlay's corner and returns their size. */
	static Dimension paint(Graphics2D graphics, String codes, String dateTime, Color codeColor, Color dateColor,
		SpoonedConfig.Background background, int opacity)
	{
		boolean glass = background == SpoonedConfig.Background.GLASS;
		int pad = glass ? PAD : 0;
		int height = glass ? HEIGHT : 16;

		Graphics2D g = (Graphics2D) graphics.create();
		Brand.smooth(g);
		Font code = FontManager.getRunescapeBoldFont();
		Font time = FontManager.getRunescapeFont();
		FontMetrics codeMetrics = g.getFontMetrics(code);
		FontMetrics timeMetrics = g.getFontMetrics(time);

		int width = pad + codeMetrics.stringWidth(codes) + pad + 1;
		if (!dateTime.isEmpty())
		{
			width += GAP + timeMetrics.stringWidth(dateTime);
		}

		// The glass keeps its room at any opacity, so sliding it never moves the words
		if (glass)
		{
			Brand.glass(g, width, height, 14, opacity);
		}

		// The game's own fonts for the code and time, crisp in any screenshot
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
		int baseline = glass ? 18 : 13;
		int x = pad;
		PanelPaint.shadowed(g, code, codeColor, codes, x, baseline);
		x += codeMetrics.stringWidth(codes) + GAP;
		if (!dateTime.isEmpty())
		{
			PanelPaint.shadowed(g, time, dateColor, dateTime, x, baseline);
		}
		g.dispose();
		return new Dimension(width, height);
	}

	/**
	 * The codes to show today. A code for a day that has passed is left out
	 * until the new day's arrives, so a screenshot never shows yesterday's code
	 * beside today's date.
	 */
	static String codes(List<Session.Bingo> bingos, String today)
	{
		return bingos.stream()
			.filter(bingo -> !EventCodeDays.isStale(bingo, today))
			.map(bingo -> bingo.eventCode)
			.collect(Collectors.joining("  "));
	}

	static String dateTime(Instant now, boolean seconds)
	{
		return (seconds ? DATE_TIME_SECONDS : DATE_TIME).format(now);
	}
}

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
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import net.runelite.api.Skill;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SkillIconManager;
import net.runelite.client.util.AsyncBufferedImage;

/**
 * The game's own item pictures and skill icons, each in shades of one colour,
 * as the website draws them: green for a complete tile, gold for the one being
 * played. The game draws an item's picture on its own thread, so one can
 * arrive after it is first asked for. Asked for on the EDT by the panel and on
 * the client thread by the spotlight, so the pictures kept here are locked.
 */
@Singleton
class Pictures
{
	/** For a tile with work left on it: the website's quiet green. */
	static final Color SAGE = new Color(0x7d, 0xbe, 0x92);
	/** For a tile that is locked, or that the team went past. */
	static final Color DIM = new Color(0x4f, 0x5c, 0x53);

	// What the game draws an item's shadow in
	private static final int SHADOW = 0x302020;

	private static final double[] BLACK = {0, 0, 0};
	private static final double[] WHITE = {255, 255, 255};

	private final ItemManager itemManager;
	private final SkillIconManager skillIconManager;

	// A null value is a picture that has been asked for and has not arrived
	private final Map<String, BufferedImage> pictures = new HashMap<>();
	private Runnable onArrival = () -> { };

	@Inject
	Pictures(ItemManager itemManager, SkillIconManager skillIconManager)
	{
		this.itemManager = itemManager;
		this.skillIconManager = skillIconManager;
	}

	/**
	 * @param onArrival run when a picture that was not ready when it was asked for is
	 */
	void setOnArrival(Runnable onArrival)
	{
		this.onArrival = onArrival;
	}

	/**
	 * The picture in shades of the colour, cut to its edges. Null while the
	 * game has not drawn it yet.
	 */
	synchronized BufferedImage get(Plays.Picture picture, Color color)
	{
		String key = picture.item + "/" + picture.quantity + "/" + picture.skill + "/" + color.getRGB();

		if (!pictures.containsKey(key))
		{
			pictures.put(key, null);
			load(picture, image -> keep(key, cut(recolor(image, color))));
		}

		return pictures.get(key);
	}

	private synchronized void keep(String key, BufferedImage picture)
	{
		pictures.put(key, picture);
	}

	/** Gives the game's own picture to {@code onLoaded}, at once or later. Overridden in tests, which have no game. */
	void load(Plays.Picture picture, Consumer<BufferedImage> onLoaded)
	{
		if (picture.item != null)
		{
			AsyncBufferedImage image = itemManager.getImage(picture.item, picture.quantity, false);
			image.onLoaded(() -> SwingUtilities.invokeLater(() ->
			{
				onLoaded.accept(image);
				onArrival.run();
			}));
			return;
		}

		for (Skill skill : Skill.values())
		{
			if (picture.skill != null && skill.name().equals(picture.skill.toUpperCase(Locale.ENGLISH)))
			{
				onLoaded.accept(skillIconManager.getSkillImage(skill));
			}
		}
	}

	/**
	 * Keeps how light each pixel is and replaces its colour. The picture's own
	 * range of shades is stretched first, so that a dark item such as a whip
	 * keeps its detail. Its outline stays black, and its shadow is drawn half
	 * see-through.
	 */
	static BufferedImage recolor(BufferedImage image, Color color)
	{
		int width = image.getWidth();
		int height = image.getHeight();
		int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
		double[] shades = Arrays.stream(pixels).filter(Pictures::isShaded).mapToDouble(Pictures::shadeOf).sorted().toArray();
		// Not the very darkest and lightest, which can be a pixel or two
		double darkest = shades.length == 0 ? 0 : shades[(int) (shades.length * 0.04)];
		double lightest = shades.length == 0 ? 1 : shades[(int) (shades.length * 0.97)];
		double range = Math.max(lightest - darkest, 0.08);
		double[][] ramp = rampOf(color);

		for (int i = 0; i < pixels.length; i++)
		{
			int pixel = pixels[i];

			if (isClear(pixel))
			{
				pixels[i] = 0;
			}
			else if (isShaded(pixel))
			{
				double shade = 0.14 + 0.84 * (shadeOf(pixel) - darkest) / range;
				pixels[i] = 0xff << 24 | colorAt(ramp, Math.max(0.1, Math.min(1, shade)));
			}
			else
			{
				pixels[i] = (isShadow(pixel) ? 0x80 : 0xff) << 24 | colorAt(ramp, 0);
			}
		}

		BufferedImage recolored = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		recolored.setRGB(0, 0, width, height, pixels, 0, width);
		return recolored;
	}

	private static boolean isClear(int pixel)
	{
		return pixel >>> 24 < 128;
	}

	private static boolean isShadow(int pixel)
	{
		return (pixel & 0xffffff) == SHADOW;
	}

	// Part of the item itself, inside its black outline
	private static boolean isShaded(int pixel)
	{
		return !isClear(pixel) && !isShadow(pixel) && shadeOf(pixel) >= 0.02;
	}

	// From 0 for black to 1 for white, as bright as the colour looks
	private static double shadeOf(int pixel)
	{
		return (0.3 * (pixel >> 16 & 0xff) + 0.59 * (pixel >> 8 & 0xff) + 0.11 * (pixel & 0xff)) / 255;
	}

	// Six steps from almost black, through the colour, to almost white
	private static double[][] rampOf(Color color)
	{
		double[] middle = {color.getRed(), color.getGreen(), color.getBlue()};
		return new double[][]{
			{4, 10, 7},
			mix(BLACK, middle, 0.3),
			mix(BLACK, middle, 0.62),
			middle,
			mix(middle, WHITE, 0.45),
			mix(middle, WHITE, 0.82)
		};
	}

	private static int colorAt(double[][] ramp, double shade)
	{
		double at = shade * (ramp.length - 1);
		int step = Math.min(ramp.length - 2, (int) at);
		double[] rgb = mix(ramp[step], ramp[step + 1], at - step);
		return (int) Math.round(rgb[0]) << 16 | (int) Math.round(rgb[1]) << 8 | (int) Math.round(rgb[2]);
	}

	private static double[] mix(double[] from, double[] to, double share)
	{
		double[] mixed = new double[from.length];

		for (int i = 0; i < mixed.length; i++)
		{
			mixed[i] = from[i] + (to[i] - from[i]) * share;
		}

		return mixed;
	}

	// Without the empty space around it, so that it can be centred by what is seen of it
	private static BufferedImage cut(BufferedImage image)
	{
		int left = image.getWidth();
		int top = image.getHeight();
		int right = 0;
		int bottom = 0;

		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				if (image.getRGB(x, y) >>> 24 != 0)
				{
					left = Math.min(left, x);
					right = Math.max(right, x + 1);
					top = Math.min(top, y);
					bottom = Math.max(bottom, y + 1);
				}
			}
		}

		return right == 0 ? image : image.getSubimage(left, top, right - left, bottom - top);
	}
}

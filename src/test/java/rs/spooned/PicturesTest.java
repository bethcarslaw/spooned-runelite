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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import org.junit.Test;

public class PicturesTest
{
	// What the game draws an item's outline and shadow in
	private static final int OUTLINE = 0xff000001;
	private static final int SHADOW = 0xff302020;

	@Test
	public void drawsAnItemInShadesOfOneColour()
	{
		BufferedImage image = new BufferedImage(5, 1, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(0, 0, 5, 1, new int[]{0, OUTLINE, SHADOW, 0xff401010, 0xffe0c0c0}, 0, 5);

		BufferedImage drawn = Pictures.recolor(image, new Color(0x42, 0xd9, 0x73));

		assertEquals("what is clear stays clear", 0, drawn.getRGB(0, 0));
		assertTrue("the outline stays dark", brightness(drawn.getRGB(1, 0)) < 12);
		assertEquals("the shadow is half see-through", 0x80, drawn.getRGB(2, 0) >>> 24);
		assertTrue("the light part is lighter than the dark", brightness(drawn.getRGB(4, 0)) > brightness(drawn.getRGB(3, 0)) + 100);

		for (int x = 3; x < 5; x++)
		{
			Color shade = new Color(drawn.getRGB(x, 0));
			assertTrue("a red item turns green", shade.getGreen() > shade.getRed());
		}
	}

	@Test
	public void drawsAnItemOfOneShade()
	{
		BufferedImage image = new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(0, 0, 0xff808080);

		assertEquals(0xff, Pictures.recolor(image, Brand.GOLD).getRGB(0, 0) >>> 24);
		// Nothing in it at all
		Pictures.recolor(new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB), Brand.GOLD);
	}

	private static int brightness(int pixel)
	{
		Color color = new Color(pixel);
		return (color.getRed() + color.getGreen() + color.getBlue()) / 3;
	}
}

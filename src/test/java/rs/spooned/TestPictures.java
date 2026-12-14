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
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

/**
 * Pictures for tests, which have no game to draw them. Set the
 * SPOONED_ITEM_PICTURES environment variable to a directory of the game's own
 * pictures, named by item id and by skill ({@code 4151.png},
 * {@code slayer.png}), to draw those. Without it every picture is the same
 * plain shape.
 */
class TestPictures extends Pictures
{
	TestPictures()
	{
		super(null, null);
	}

	@Override
	void load(Plays.Picture picture, Consumer<BufferedImage> onLoaded)
	{
		String folder = System.getenv("SPOONED_ITEM_PICTURES");
		File file = new File(String.valueOf(folder), (picture.item == null ? picture.skill : picture.item) + ".png");

		try
		{
			onLoaded.accept(file.isFile() ? ImageIO.read(file) : plainShape());
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}

	// A grey disc, darker at the bottom, with the space around it that an item's picture has
	private static BufferedImage plainShape()
	{
		BufferedImage image = new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setColor(Color.GRAY);
		g.fillOval(8, 6, 20, 20);
		g.setColor(Color.DARK_GRAY);
		g.fillArc(8, 6, 20, 20, 200, 140);
		g.dispose();
		return image;
	}
}

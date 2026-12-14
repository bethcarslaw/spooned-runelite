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

import java.awt.Image;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.ui.DrawManager;
import net.runelite.client.util.ImageUtil;

/**
 * Captures the next frame, overlays included, as a PNG in memory, using
 * {@link DrawManager} as ScreenshotPlugin does. Nothing is written to disk.
 *
 * Used on the client thread only, which is also the one that draws frames.
 */
@Slf4j
@Singleton
class Screenshots
{
	/** The server's size limit for a screenshot. */
	static final int MAX_BYTES = 10 * 1024 * 1024;

	// A minimised client may draw no frame. The event is then sent without a screenshot.
	private static final long FRAME_TIMEOUT_MILLIS = 2_000;

	private final DrawManager drawManager;
	private final ScheduledExecutorService executor;
	private final ClientThread clientThread;

	/** Who waits for a screenshot, each with the time limit on its frame. */
	private final Map<Consumer<byte[]>, ScheduledFuture<?>> waiting = new HashMap<>();

	@Inject
	Screenshots(DrawManager drawManager, ScheduledExecutorService executor, ClientThread clientThread)
	{
		this.drawManager = drawManager;
		this.executor = executor;
		this.clientThread = clientThread;
	}

	/**
	 * Passes the next frame to the consumer as PNG bytes, on the client
	 * thread. Passes null if no frame arrives in time, or if the frame cannot
	 * be encoded within {@link #MAX_BYTES}.
	 */
	void take(Consumer<byte[]> then)
	{
		waiting.put(then, executor.schedule(
			() -> clientThread.invokeLater(() -> finish(then, null)), FRAME_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS));

		drawManager.requestNextFrameListener(frame ->
		{
			ScheduledFuture<?> timeLimit = waiting.get(then);

			// Too late, or called off
			if (timeLimit == null)
			{
				return;
			}

			timeLimit.cancel(false);
			// Encode off the client thread
			executor.execute(() ->
			{
				byte[] png = png(frame);
				clientThread.invokeLater(() -> finish(then, png));
			});
		});
	}

	/** Calls off every screenshot still to come. Nobody waiting for one is called. */
	void cancelAll()
	{
		waiting.values().forEach(timeLimit -> timeLimit.cancel(false));
		waiting.clear();
	}

	private void finish(Consumer<byte[]> then, byte[] png)
	{
		if (waiting.remove(then) != null)
		{
			then.accept(png);
		}
	}

	private static byte[] png(Image frame)
	{
		try
		{
			ByteArrayOutputStream png = new ByteArrayOutputStream();
			ImageIO.write(ImageUtil.bufferedImageFromImage(frame), "png", png);

			if (png.size() > MAX_BYTES)
			{
				log.debug("Screenshot too large to send: {} bytes", png.size());
				return null;
			}

			return png.toByteArray();
		}
		catch (IOException e)
		{
			log.warn("Could not make the screenshot into a PNG", e);
			return null;
		}
	}
}

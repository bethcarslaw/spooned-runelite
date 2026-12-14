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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import net.runelite.client.ui.DrawManager;
import org.junit.After;
import org.junit.Test;

/** A screenshot is of the next frame, is given up on when no frame comes, and can be called off. */
public class ScreenshotsTest
{
	private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G'};

	private final DrawManager drawManager = new DrawManager();
	private final ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1);
	private final QueuedClientThread clientThread = new QueuedClientThread();
	private final Screenshots screenshots = new Screenshots(drawManager, executor, clientThread);
	private final List<byte[]> taken = new ArrayList<>();

	@After
	public void stop()
	{
		executor.shutdownNow();
	}

	@Test
	public void passesTheNextFrameOn() throws Exception
	{
		screenshots.take(taken::add);
		drawFrame();

		assertEquals(1, taken.size());
		assertArrayEquals(PNG_SIGNATURE, Arrays.copyOf(taken.get(0), 4));
	}

	@Test
	public void passesNothingOnWhenNoFrameCame() throws Exception
	{
		screenshots.take(taken::add);
		runTimeLimit();
		clientThread.run();

		assertEquals(1, taken.size());
		assertNull(taken.get(0));

		drawFrame();
		assertEquals("a late frame is not a second answer", 1, taken.size());
	}

	@Test
	public void callsNobodyOnceCalledOff() throws Exception
	{
		screenshots.take(taken::add);
		screenshots.cancelAll();
		drawFrame();

		// And one whose frame was being encoded
		screenshots.take(taken::add);
		drawManager.processDrawComplete(() -> new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB));
		screenshots.cancelAll();
		waitForExecutor();
		clientThread.run();

		assertTrue(taken.isEmpty());
	}

	private void drawFrame() throws Exception
	{
		drawManager.processDrawComplete(() -> new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB));
		waitForExecutor();
		clientThread.run();
	}

	private void waitForExecutor() throws Exception
	{
		executor.submit(() -> { }).get();
	}

	/** The only thing scheduled is the frame's time limit. Run early, so the test does not wait for it. */
	private void runTimeLimit()
	{
		executor.getQueue().peek().run();
	}
}

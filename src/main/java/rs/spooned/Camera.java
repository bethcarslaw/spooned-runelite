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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.client.callback.ClientThread;

/**
 * Takes a claim's screenshots into its {@link Shots}, and each one's double
 * take: the same view again a few seconds later, so a mod sees the game move
 * and the event code's clock tick on. Pictures are kept in memory only.
 */
@Singleton
class Camera
{
	private final Screenshots screenshots;
	private final ScheduledExecutorService executor;
	private final ClientThread clientThread;
	private final Client client;

	/** The double takes still to come. */
	private final List<Future<?>> doubleTakes = new ArrayList<>();

	@Inject
	Camera(Screenshots screenshots, ScheduledExecutorService executor, ClientThread clientThread, Client client)
	{
		this.screenshots = screenshots;
		this.executor = executor;
		this.clientThread = clientThread;
		this.client = client;
	}

	/**
	 * Takes the shot's picture from the next frame and, where the event asks
	 * for one, its double take after that many seconds. {@code changed} runs
	 * on the client thread whenever a picture comes or does not, so a claim
	 * waiting on its pictures can be submitted.
	 *
	 * @param doubleTake seconds to the double take, or null for none
	 */
	void take(Shots shots, Shots.Shot shot, Integer doubleTake, Runnable changed)
	{
		screenshots.take(png ->
		{
			if (png == null)
			{
				shots.failed(shot);
			}
			else
			{
				shots.taken(shot, png);

				if (doubleTake != null)
				{
					// Its place is kept from now, so a claim that ends meanwhile waits for it.
					Shots.Shot again = shots.doubleTake(shot, Instant.now().plusSeconds(doubleTake));

					if (again != null)
					{
						doubleTakes.removeIf(Future::isDone);
						doubleTakes.add(executor.schedule(
							() -> clientThread.invokeLater(() -> takeAgain(shots, again, changed)),
							doubleTake, TimeUnit.SECONDS));
					}
				}
			}

			changed.run();
		});
	}

	/** Calls off the double takes still to come, once the claims they are for are gone. */
	void cancelDoubleTakes()
	{
		doubleTakes.forEach(doubleTake -> doubleTake.cancel(false));
		doubleTakes.clear();
	}

	private void takeAgain(Shots shots, Shots.Shot again, Runnable changed)
	{
		// Replaced by a later lap meanwhile, or the claim was submitted without it.
		if (!shots.has(again))
		{
			return;
		}

		// A frame from the login screen or a loading world would not show the game.
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			shots.failed(again);
			changed.run();
			return;
		}

		screenshots.take(png ->
		{
			if (png == null)
			{
				shots.failed(again);
			}
			else
			{
				shots.taken(again, png);
			}

			changed.run();
		});
	}
}

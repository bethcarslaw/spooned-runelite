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

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.util.LinkBrowser;

/**
 * What a press in the panel does. Presses arrive on the EDT, and anything
 * that touches the plugin's state is moved to the client thread.
 */
@Singleton
class PanelActions implements SpoonedPanel.Actions
{
	private final SpoonedPlugin plugin;
	private final SpoonedApi api;
	private final ClientThread clientThread;
	private final PairingFlow pairingFlow;
	private final SeenWatcher seenWatcher;
	private final NewsFeed newsFeed;
	private final Screenshots screenshots;

	@Inject
	PanelActions(
		SpoonedPlugin plugin,
		SpoonedApi api,
		ClientThread clientThread,
		PairingFlow pairingFlow,
		SeenWatcher seenWatcher,
		NewsFeed newsFeed,
		Screenshots screenshots)
	{
		this.plugin = plugin;
		this.api = api;
		this.clientThread = clientThread;
		this.pairingFlow = pairingFlow;
		this.seenWatcher = seenWatcher;
		this.newsFeed = newsFeed;
		this.screenshots = screenshots;
	}

	@Override
	public void pair()
	{
		clientThread.invokeLater(pairingFlow::start);
	}

	@Override
	public void cancelPairing()
	{
		clientThread.invokeLater(pairingFlow::cancel);
	}

	@Override
	public void openApprovalPage()
	{
		clientThread.invokeLater(pairingFlow::openApprovalPage);
	}

	@Override
	public void unpair()
	{
		clientThread.invokeLater(plugin::unpair);
	}

	@Override
	public void openBingo(Session.Bingo bingo)
	{
		browse(api.bingoPage(bingo));
	}

	@Override
	public void openTile(Boards.Board board, Boards.Tile tile)
	{
		browse(api.tilePage(board, tile));
	}

	@Override
	public void openBoard(Boards.Board board)
	{
		browse(api.boardPage(board));
	}

	@Override
	public void openClaims(Boards.Board board)
	{
		browse(api.claimsPage(board));
	}

	@Override
	public void togglePin(Boards.Board board, Boards.Tile tile)
	{
		clientThread.invokeLater(() -> pinOrUnpin(board, tile));
	}

	@Override
	public void toggleFollowed(Boards.Board board)
	{
		clientThread.invokeLater(() ->
		{
			String bingoId = BingoTabs.bingoId(board);
			Pins pins = plugin.pins();
			plugin.savePins(pins.set(bingoId, pins.has(bingoId, Pins.FOLLOWED)
				? Collections.emptyList() : Collections.singletonList(Pins.FOLLOWED)));
		});
	}

	@Override
	public void toggleRandomPin(Boards.Board board)
	{
		clientThread.invokeLater(() -> plugin.savePins(plugin.pins().toggle(BingoTabs.bingoId(board), Pins.RANDOM)));
	}

	@Override
	public void setPins(Boards.Board board, List<Boards.Tile> tiles)
	{
		List<String> ids = tiles.stream().map(tile -> tile.id).collect(Collectors.toList());
		clientThread.invokeLater(() -> plugin.savePins(plugin.pins().set(BingoTabs.bingoId(board), ids)));
	}

	@Override
	public void setHunting(Boards.Board board, Boards.Tile tile, boolean hunting)
	{
		clientThread.invokeLater(() -> sendHunting(board, tile, hunting));
	}

	@Override
	public void takeStartingScreenshot(Boards.Board board, Boards.Tile tile)
	{
		clientThread.invokeLater(() -> sendStartingScreenshot(board, tile));
	}

	@Override
	public void submitSession(int sessionId)
	{
		clientThread.invokeLater(() -> seenWatcher.submitNow(sessionId));
	}

	@Override
	public void retry()
	{
		clientThread.invokeLater(plugin::retrySession);
	}

	@Override
	public void opened()
	{
		clientThread.invokeLater(plugin::panelOpened);
	}

	/** Pins are kept in the plugin's config, so they persist, and are not sent anywhere. */
	private void pinOrUnpin(Boards.Board board, Boards.Tile tile)
	{
		if (board.bingo == null || board.bingo.id == null || tile.id == null)
		{
			return;
		}

		plugin.savePins(plugin.pins().toggle(board.bingo.id, tile.id));
	}

	/**
	 * Takes a screenshot of the game as it is now and adds it as the player's
	 * starting screenshot for the tile. The player opens what the tile asks to
	 * see first, such as their bank, then presses the link in the panel. This
	 * is the player's own press, so it is sent whatever the automatic claims
	 * setting is, and the chat says what became of it.
	 */
	private void sendStartingScreenshot(Boards.Board board, Boards.Tile tile)
	{
		Account account = plugin.getAccount();

		if (account == null || board.bingo == null || tile.id == null)
		{
			plugin.sendChatMessage("Log in to the game to take a starting screenshot.");
			return;
		}

		Messages.StartingScreenshotRequest message =
			new Messages.StartingScreenshotRequest(account, board.bingo.id, tile.id);

		screenshots.take(png ->
		{
			if (png == null)
			{
				plugin.sendChatMessage("The plugin could not take a screenshot. Add your starting screenshot for "
					+ tile.name + " on the website.");
				return;
			}

			api.startingScreenshot(message, png, new SpoonedApi.Listener<SpoonedApi.StartingAnswer>()
			{
				@Override
				public void succeeded(SpoonedApi.StartingAnswer answer)
				{
					plugin.sendChatMessage("Your starting screenshot for " + tile.name + " was added.");
					newsFeed.refreshBoards();
				}

				@Override
				public void failed(SpoonedApi.Failure failure, String why)
				{
					if (failure == SpoonedApi.Failure.NOT_PAIRED)
					{
						plugin.pairingLost();
					}

					plugin.sendChatMessage(why != null ? why
						: "Your starting screenshot for " + tile.name + " was not added. Add it on the website.");
				}
			});
		});
	}

	/**
	 * Tells the player's team that they are hunting the tile, or that they
	 * have stopped, as the website's own button does. Like a starting
	 * screenshot, this is the player's own press, so it is sent whatever the
	 * automatic claims setting is. The panel shows it once the board is
	 * fetched again.
	 */
	private void sendHunting(Boards.Board board, Boards.Tile tile, boolean hunting)
	{
		Account account = plugin.getAccount();

		if (account == null || board.bingo == null || board.bingo.id == null || tile.id == null)
		{
			return;
		}

		Messages.HuntRequest message = new Messages.HuntRequest(account, board.bingo.id, tile.id, hunting);

		api.hunt(message, new SpoonedApi.Listener<Void>()
		{
			@Override
			public void succeeded(Void answer)
			{
				newsFeed.refreshBoards();
			}

			@Override
			public void failed(SpoonedApi.Failure failure, String why)
			{
				if (failure == SpoonedApi.Failure.NOT_PAIRED)
				{
					plugin.pairingLost();
				}

				plugin.sendChatMessage(why != null ? why : hunting
					? "Your team was not told that you are hunting " + tile.name + ". Try again in a moment."
					: "Your team was not told that you stopped hunting " + tile.name + ". Try again in a moment.");
			}
		});
	}

	/** A null page is one that could not be built, and opens nothing. */
	private static void browse(String page)
	{
		if (page != null)
		{
			LinkBrowser.browse(page);
		}
	}
}

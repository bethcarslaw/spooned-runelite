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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Builds the chat messages shown after the server has responded to an event. */
final class ChatLines
{
	private ChatLines()
	{
	}

	/**
	 * One line per claim the server created from the event, or one line with
	 * its reason if it refused. For a big drop, one line per event it was
	 * shared in. Empty for a logout, a kill count, and a drop that matched no tile.
	 */
	static List<String> forReceipt(Messages.Event event, SpoonedApi.Receipt receipt)
	{
		List<String> lines = new ArrayList<>();

		if (event instanceof Messages.Logout || event instanceof Messages.KillCount)
		{
			return lines;
		}

		if (event instanceof Messages.BigDrop)
		{
			for (String bingo : receipt.shared())
			{
				lines.add(sharedLine((Messages.BigDrop) event, bingo));
			}

			return lines;
		}

		if (receipt.sent != null && !receipt.sent.isEmpty())
		{
			// Name the bingo only when the claims went to more than one
			boolean name = bingos(receipt.sent) > 1;

			for (SpoonedApi.SentClaim sent : receipt.sent)
			{
				lines.add(sentLine(sent, name));
			}
		}
		else if (receipt.claimed == 0 && receipt.refused != null && !alreadySaid(event, receipt.refused))
		{
			lines.add(event.label() + " was not submitted. " + receipt.refused);
		}

		return lines;
	}

	// The plugin says some reasons itself, the moment it knows them, such as a death in a raid
	// that asks for none. The website's word for the same reason is not said again.
	private static boolean alreadySaid(Messages.Event event, String line)
	{
		return event instanceof Messages.Seen && ((Messages.Seen) event).said.contains(line);
	}

	private static String sentLine(SpoonedApi.SentClaim sent, boolean nameBingo)
	{
		String tile = nameBingo ? sent.tile + " in " + sent.bingo : sent.tile;

		// Where the progress is known it says the most, a full tile's "50/50" included.
		if (sent.after != null)
		{
			return sent.claim + " submitted for " + tile + ": " + sent.after
				+ (sent.waiting > 0 ? " once all waiting claims are approved." : " once approved.");
		}

		return sent.completes
			? sent.claim + " submitted for " + tile + ". The tile is complete once a mod approves the claim."
			: sent.claim + " submitted for " + tile + ". The claim counts once a mod approves it.";
	}

	/** "Your Abyssal whip (1.6M) was shared in Winter Bingo's big drops channel." A pet's value is not given: it has none. */
	private static String sharedLine(Messages.BigDrop drop, String bingo)
	{
		String quantity = drop.quantity > 1 ? String.format(Locale.ENGLISH, "%,d × ", drop.quantity) : "";
		String value = drop.pet ? "" : " (" + shortGp(drop.gp) + ")";
		return "Your " + quantity + drop.item + value + " was shared in " + bingo + "'s big drops channel.";
	}

	/** A value as the Discord post of a big drop writes it: 850K, 1.6M, 2B. */
	private static String shortGp(long gp)
	{
		return SeenLines.shortGp(gp).toUpperCase(Locale.ENGLISH);
	}

	private static int bingos(List<SpoonedApi.SentClaim> sent)
	{
		Set<String> names = new HashSet<>();

		for (SpoonedApi.SentClaim claim : sent)
		{
			names.add(claim.bingo);
		}

		return names.size();
	}
}

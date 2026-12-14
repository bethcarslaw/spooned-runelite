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

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.ChatMessageType;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.util.Text;

/**
 * Parses the game messages the plugin acts on. Messages are passed in as
 * {@link #plain}, and a parser returns null for a message it does not match.
 */
final class GameChat
{
	// The game also colours words with marks that are not tags, as in "@ach_comp@Perfect Zulrah"
	private static final Pattern COLOUR_MARK = Pattern.compile("@\\w+@");

	// Some lines carry their values in tags: "<int_0=1204>Your Zulrah kill count is: <int_0:spacer>."
	// The first tag sets a value, and the second shows it. After a colon is how to write it.
	private static final Pattern VALUE = Pattern.compile("<(?<name>(?:int|long|str)_\\w+)(?:=(?<value>[^>]*)|:[^>]*)?>");

	// How RuneLite marks a line that another plugin added to the chat box. Some write the game's own
	// lines, such as a pet's, for drops that never came. From the Dink plugin.
	private static final String FROM_A_PLUGIN = "runelite";

	// From ChatCommandsPlugin, with the count captured too. A raid's "Your completed Chambers of
	// Xeric count is: 51." is its kill count, as the hiscores count raids.
	private static final Pattern KILL_COUNT = Pattern.compile(
		"Your (?:completion count for |subdued |completed )?(?<boss>.+?) "
			+ "(?:(?:kill|harvest|lap|completion|success|Total Ticket) )?(?:count )?is: ?(?<count>[0-9,]+)\\.?");

	// From ChatCommandsPlugin's KILL_DURATION_PATTERN and NEW_PB_PATTERN, capturing the kill's own
	// time in both. A raid's line has no full stop before "Personal best". ToA's time is its "total
	// completion time": its challenge time comes on the last room's line, which is never read. ToB's
	// total is left out, because its challenge time, which players compare, comes first.
	private static final Pattern KILL_TIME = Pattern.compile(
		"(?i)(?:(?:fight |lap |challenge |corrupted challenge )?duration:|subdued in|(?<!total )completion time:"
			+ "|The Fractured Archive: Total completion time:|Tombs of Amascut(?:: [a-z]+ Mode)? total completion time:) "
			+ "(?<time>[0-9]+(?::[0-9]+)*(?:\\.[0-9]+)?)(?:(?<best> \\(new personal best\\))|\\.? Personal best: )");

	// Only sent if the player has the game's collection log chat notification on
	private static final Pattern COLLECTION_LOG = Pattern.compile(
		"New item added to your collection log: (?<item>.+)");

	// Only sent if the player has the game's untradeable loot notifications on
	private static final Pattern UNTRADEABLE_DROP = Pattern.compile("Untradeable drop: (?<item>.+)");

	// From the Dink plugin's PetNotifier
	private static final Pattern PET = Pattern.compile(
		"You (?:have a funny feeling like you|feel something weird sneaking).*");

	// From LootTrackerPlugin
	private static final Pattern PICKPOCKET = Pattern.compile("You pick (the )?(?<target>.+)'s? pocket.*");

	// ToA reports each room's time ("Challenge complete: The Wardens. Duration: 4:12. Personal
	// best: 3:40") on the same tick as the raid's own, so a room time must never be read as the raid's.
	private static final String ROOM_TIME = "Challenge complete:";

	// ToB's last message gives the final wave's duration before the raid's completion time.
	// From Dink's KillCountNotifier, which reads from "Theatre of Blood" on.
	private static final String FINAL_WAVE = "Wave";
	private static final String TOB = "Theatre of Blood";

	// Rewards handed over after the fight, which fire no loot event; the collection log names them
	// only the first time. Keyed by the kill count's boss.
	private static final Map<String, Drop> AWARDS_BY_BOSS = Map.of(
		"TzTok-Jad", new Drop(ItemID.TZHAAR_CAPE_FIRE, "TzTok-Jad"),
		"TzKal-Zuk", new Drop(ItemID.INFERNAL_CAPE, "TzKal-Zuk"));

	// The collection log popup's text is "New item:<br>Pet snakeling"
	private static final String POPUP_PREFIX = "New item:";

	/** A kill count line: the boss as the game names it, and the count. */
	static final class KillCount
	{
		final String boss;
		final int count;

		KillCount(String boss, int count)
		{
			this.boss = boss;
			this.count = count;
		}
	}

	/** A kill's time, in hundredths of a second. */
	static final class KillTime
	{
		final int time;
		final boolean personalBest;

		KillTime(int time, boolean personalBest)
		{
			this.time = time;
			this.personalBest = personalBest;
		}
	}

	/** A drop that is only announced in chat and fires no loot event. */
	static final class Drop
	{
		final int itemId;
		final String source;

		Drop(int itemId, String source)
		{
			this.itemId = itemId;
			this.source = source;
		}
	}

	// From the Dink plugin's LootNotifier
	private static final Map<String, Drop> DROPS_BY_MESSAGE = Map.of(
		"You have found a Pharaoh's sceptre! It fell on the floor.",
		new Drop(ItemID.PHARAOHS_SCEPTRE, "Pyramid Plunder"),
		"You catch a giant blue krill!", new Drop(ItemID.POH_TROPHYDROP_GIANT_KRILL, "Deep sea trawling"),
		"You catch a golden haddock!", new Drop(ItemID.POH_TROPHYDROP_HADDOCK, "Deep sea trawling"),
		"You catch a orangefin!", new Drop(ItemID.POH_TROPHYDROP_YELLOWFIN, "Deep sea trawling"),
		"You catch a huge halibut!", new Drop(ItemID.POH_TROPHYDROP_HALIBUT, "Deep sea trawling"),
		"You catch a purplefin!", new Drop(ItemID.POH_TROPHYDROP_BLUEFIN, "Deep sea trawling"),
		"You catch a swift marlin!", new Drop(ItemID.POH_TROPHYDROP_MARLIN, "Deep sea trawling"));

	private GameChat()
	{
	}

	/**
	 * Whether the game itself wrote a line in the chat box, as no other
	 * player can. The types are those ChatCommandsPlugin reads kill counts
	 * and personal bests from.
	 */
	static boolean isFromGame(ChatMessage message)
	{
		ChatMessageType type = message.getType();

		return (type == ChatMessageType.GAMEMESSAGE
			|| type == ChatMessageType.SPAM
			|| type == ChatMessageType.FRIENDSCHATNOTIFICATION)
			&& !FROM_A_PLUGIN.equalsIgnoreCase(message.getName())
			&& !FROM_A_PLUGIN.equalsIgnoreCase(message.getSender());
	}

	/** A game message as the player reads it: its values filled in, its tags and colour marks removed. */
	static String plain(String message)
	{
		String text = fillIn(message).replace("<br>", " ");
		return COLOUR_MARK.matcher(Text.removeTags(text)).replaceAll("");
	}

	private static String fillIn(String message)
	{
		Map<String, String> values = new HashMap<>();
		Matcher matcher = VALUE.matcher(message);
		StringBuilder text = new StringBuilder();

		while (matcher.find())
		{
			String value = matcher.group("value");

			if (value != null)
			{
				values.put(matcher.group("name"), value);
			}

			String shown = value == null ? values.getOrDefault(matcher.group("name"), "") : "";
			matcher.appendReplacement(text, Matcher.quoteReplacement(shown));
		}

		return matcher.appendTail(text).toString();
	}

	static KillCount killCount(String message)
	{
		Matcher matcher = KILL_COUNT.matcher(message);

		if (!matcher.find())
		{
			return null;
		}

		// "1,204" is 1204. A count too long for an int is no count the game gives.
		String digits = matcher.group("count").replace(",", "");

		return digits.length() > 9 ? null : new KillCount(matcher.group("boss"), Integer.parseInt(digits));
	}

	static KillTime killTime(String message)
	{
		if (message.startsWith(ROOM_TIME))
		{
			return null;
		}

		int raid = message.indexOf(TOB);
		Matcher matcher = KILL_TIME.matcher(message.startsWith(FINAL_WAVE) && raid >= 0 ? message.substring(raid) : message);

		return matcher.find() ? new KillTime(hundredths(matcher.group("time")), matcher.group("best") != null) : null;
	}

	static String collectionLogItem(String message)
	{
		Matcher matcher = COLLECTION_LOG.matcher(message);

		return matcher.find() ? matcher.group("item").trim() : null;
	}

	static String untradeableDrop(String message)
	{
		Matcher matcher = UNTRADEABLE_DROP.matcher(message);

		return matcher.matches() ? matcher.group("item").trim() : null;
	}

	static boolean isNewPet(String message)
	{
		// "You have a funny feeling like you would have been followed..." is a duplicate pet,
		// which the player does not receive
		return PET.matcher(message).matches() && !message.contains("would have been");
	}

	static boolean isPickpocket(String message)
	{
		return PICKPOCKET.matcher(message).matches();
	}

	static String collectionLogPopupItem(String text)
	{
		return text.startsWith(POPUP_PREFIX) ? text.substring(POPUP_PREFIX.length()).trim() : null;
	}

	static Drop dropOf(String message)
	{
		return DROPS_BY_MESSAGE.get(message);
	}

	/** The reward a kill count line means was handed over, or null. */
	static Drop awardFor(String boss)
	{
		return AWARDS_BY_BOSS.get(boss);
	}

	/** Converts a time to hundredths of a second: "1:42.60" is 10260, "1:02:03" is 372300. */
	static int hundredths(String time)
	{
		String[] wholeAndFraction = time.split("\\.", 2);
		int seconds = 0;

		for (String part : wholeAndFraction[0].split(":"))
		{
			seconds = seconds * 60 + Integer.parseInt(part);
		}

		int fraction = 0;

		if (wholeAndFraction.length == 2)
		{
			// Pad or truncate to two digits: ".6" and ".60" are both 60
			String digits = (wholeAndFraction[1] + "00").substring(0, 2);
			fraction = Integer.parseInt(digits);
		}

		return seconds * 100 + fraction;
	}
}

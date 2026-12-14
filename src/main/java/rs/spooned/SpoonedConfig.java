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
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Notification;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(SpoonedConfig.GROUP)
public interface SpoonedConfig extends Config
{
	String GROUP = "spooned";

	String TOKEN_KEY = "token";

	/** Only read in developer mode, to use a local server. */
	String WEBSITE_KEY = "website";

	String PINS_KEY = "pinnedTiles";

	/** How large a box on the game screen is drawn. */
	enum Style
	{
		STANDARD("Standard"),
		COMPACT("Compact");

		private final String label;

		Style(String label)
		{
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	/** How a spotlight comes and goes. */
	enum Animation
	{
		FULL("Full"),
		SIMPLE("Simple"),
		NONE("None");

		private final String label;

		Animation(String label)
		{
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	/** What is drawn behind a box's words: nothing, as most boxes on the game screen, or the website's dark glass. */
	enum Background
	{
		NONE("None"),
		GLASS("Dark glass");

		private final String label;

		Background(String label)
		{
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	@ConfigSection(
		name = "Event code",
		description = "Shows the event code on the game screen, so every screenshot includes it.",
		position = 1
	)
	String eventCodeSection = "eventCode";

	@ConfigSection(
		name = "Spotlight",
		description = "The card at the top of the game screen for your team's big moments.",
		position = 2
	)
	String spotlightSection = "spotlight";

	@ConfigSection(
		name = "Pinned tiles",
		description = "The tiles you pin from the panel, shown on the game screen.",
		position = 3
	)
	String pinnedSection = "pinned";

	@ConfigSection(
		name = "In game",
		description = "Chat messages and notifications from the Spooned RuneLite plugin.",
		position = 4
	)
	String inGameSection = "inGame";

	@ConfigSection(
		name = "Big drops",
		description = "Shares your big drops in your event's Discord server. Nothing is shared until you switch it on.",
		position = 5
	)
	String bigDropsSection = "bigDrops";

	@ConfigItem(
		keyName = "submitClaims",
		name = "Submit claims automatically",
		description = "Take a screenshot and submit a claim when you get a drop, a new collection log item or a kill time"
			+ " that a tile on your event's board takes, and when you clear a raid, complete a diary, or end a session of"
			+ " laps, combat tasks, loot or player kills that a tile counts. A mod checks every claim. The screenshot"
			+ " shows your whole game screen, including chat. With this setting off, submit your claims on the website.",
		position = 0
	)
	default boolean submitClaims()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showEventCode",
		name = "Show the event code",
		description = "While an event you play in is live, show its event code on the game screen.",
		section = eventCodeSection,
		position = 0
	)
	default boolean showEventCode()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showDateTime",
		name = "Show the date and time",
		description = "Show the date and time (UTC) beside the event code, so a screenshot also shows when it was taken.",
		section = eventCodeSection,
		position = 1
	)
	default boolean showDateTime()
	{
		return true;
	}

	@ConfigItem(
		keyName = "eventCodeColor",
		name = "Event code colour",
		description = "The colour of the event code.",
		section = eventCodeSection,
		position = 2
	)
	default Color eventCodeColor()
	{
		return Brand.GOLD;
	}

	@ConfigItem(
		keyName = "dateTimeColor",
		name = "Date and time colour",
		description = "The colour of the date and time.",
		section = eventCodeSection,
		position = 3
	)
	default Color dateTimeColor()
	{
		return Brand.INK;
	}

	@ConfigItem(
		keyName = "eventCodeBackground",
		name = "Background",
		description = "What is drawn behind the event code.",
		section = eventCodeSection,
		position = 4
	)
	default Background eventCodeBackground()
	{
		return Background.NONE;
	}

	@Range(max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "eventCodeOpacity",
		name = "Background opacity",
		description = "How solid the dark glass behind the event code is, from 0 (clear) to 100 (solid)."
			+ " Used when the background is dark glass.",
		section = eventCodeSection,
		position = 5
	)
	default int eventCodeOpacity()
	{
		return Brand.GLASS_OPACITY;
	}

	@ConfigItem(
		keyName = "chatClaims",
		name = "Chat: my claims",
		description = "Show a chat message when a drop is submitted for a tile or cannot be submitted,"
			+ " when the plugin starts counting laps, tasks, loot or kills for a tile,"
			+ " when a mod decides one of your claims, when you are placed on a team,"
			+ " and when players say GZ on your drop.",
		section = inGameSection,
		position = 0
	)
	default boolean chatClaims()
	{
		return true;
	}

	@ConfigItem(
		keyName = "chatTeam",
		name = "Chat: my team's tiles",
		description = "Show a chat message when someone on your team completes a tile or a line,"
			+ " when 1st place changes hands with your team in it, when a random event starts,"
			+ " when the event has an hour left or ends,"
			+ " and your team's standing when you log in.",
		section = inGameSection,
		position = 1
	)
	default boolean chatTeam()
	{
		return true;
	}

	@ConfigItem(
		keyName = "notifyDecisions",
		name = "Notify me of decisions",
		description = "Send a RuneLite notification when a mod decides one of your claims.",
		section = inGameSection,
		position = 2
	)
	default Notification notifyDecisions()
	{
		return Notification.ON;
	}

	@ConfigItem(
		keyName = "showPinnedTiles",
		name = "Show pinned tiles",
		description = "Show the tiles you pin from the panel, up to three, and the random event if you pin it,"
			+ " on the game screen.",
		section = pinnedSection,
		position = 0
	)
	default boolean showPinnedTiles()
	{
		return true;
	}

	@ConfigItem(
		keyName = "pinnedStyle",
		name = "Style",
		description = "Standard shows your team, its place, each tile's points and a bar."
			+ " Compact shows one line for each tile.",
		section = pinnedSection,
		position = 1
	)
	default Style pinnedStyle()
	{
		return Style.STANDARD;
	}

	@ConfigItem(
		keyName = "pinnedPoints",
		name = "Show points",
		description = "Show each tile's points beside its name.",
		section = pinnedSection,
		position = 2
	)
	default boolean pinnedPoints()
	{
		return true;
	}

	@ConfigItem(
		keyName = "pinnedBarColor",
		name = "Progress colour",
		description = "The colour of each tile's progress.",
		section = pinnedSection,
		position = 3
	)
	default Color pinnedBarColor()
	{
		return Brand.SUCCESS;
	}

	@ConfigItem(
		keyName = "pinnedBackground",
		name = "Background",
		description = "What is drawn behind the pinned tiles.",
		section = pinnedSection,
		position = 4
	)
	default Background pinnedBackground()
	{
		return Background.NONE;
	}

	@Range(max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "pinnedOpacity",
		name = "Background opacity",
		description = "How solid the dark glass behind the pinned tiles is, from 0 (clear) to 100 (solid)."
			+ " Used when the background is dark glass.",
		section = pinnedSection,
		position = 5
	)
	default int pinnedOpacity()
	{
		return Brand.GLASS_OPACITY;
	}

	@ConfigItem(
		keyName = "spotlight",
		name = "Show spotlights",
		description = "Show a card at the top of the game screen when your team completes a tile or a line,"
			+ " 1st place changes hands with your team in it, a random event starts,"
			+ " or the event has an hour left or ends.",
		section = spotlightSection,
		position = 0
	)
	default boolean spotlight()
	{
		return true;
	}

	@ConfigItem(
		keyName = "spotlightTeammates",
		name = "Teammates' tiles",
		description = "Spotlight a tile a teammate completes, as well as your own.",
		section = spotlightSection,
		position = 1
	)
	default boolean spotlightTeammates()
	{
		return true;
	}

	@ConfigItem(
		keyName = "spotlightLines",
		name = "Lines and full boards",
		description = "Spotlight a line or a full board your team completes.",
		section = spotlightSection,
		position = 2
	)
	default boolean spotlightLines()
	{
		return true;
	}

	@ConfigItem(
		keyName = "spotlightLead",
		name = "1st place",
		description = "Spotlight 1st place changing hands with your team in it.",
		section = spotlightSection,
		position = 3
	)
	default boolean spotlightLead()
	{
		return true;
	}

	@ConfigItem(
		keyName = "spotlightRandomEvents",
		name = "Random events",
		description = "Spotlight a random event when it starts: what it asks for and what it pays.",
		section = spotlightSection,
		position = 4
	)
	default boolean spotlightRandomEvents()
	{
		return true;
	}

	@ConfigItem(
		keyName = "spotlightReminders",
		name = "Last hour and the end",
		description = "Spotlight the event's last hour and its end.",
		section = spotlightSection,
		position = 5
	)
	default boolean spotlightReminders()
	{
		return true;
	}

	@Range(min = 3, max = 20)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "spotlightSeconds",
		name = "Time on screen",
		description = "How long each spotlight stays on the game screen. Resting the mouse on one keeps it there.",
		section = spotlightSection,
		position = 6
	)
	default int spotlightSeconds()
	{
		return 6;
	}

	@ConfigItem(
		keyName = "spotlightStyle",
		name = "Style",
		description = "Standard shows the event, the moment and what it was worth. Compact shows one line.",
		section = spotlightSection,
		position = 7
	)
	default Style spotlightStyle()
	{
		return Style.STANDARD;
	}

	@ConfigItem(
		keyName = "spotlightAnimation",
		name = "Animation",
		description = "Full: the card drops in, its mark pops with sparks, and it lifts away."
			+ " Simple: it slides and fades in and out. None: it appears and goes.",
		section = spotlightSection,
		position = 8
	)
	default Animation spotlightAnimation()
	{
		return Animation.FULL;
	}

	// Sends more than claims do, so it is off until the player switches it on, and RuneLite asks
	// "Are you sure?" with the warning whenever it is changed. Never rename its key once published.
	@ConfigItem(
		keyName = "shareBigDrops",
		name = "Share my big drops",
		description = "Post each drop worth at least your event's smallest big drop in the event's Discord server."
			+ " A drop a tile counts is submitted as a claim instead. Off until you switch it on.",
		warning = "Share my big drops sends each drop worth at least the event's smallest big drop, with your"
			+ " character's name, to spooned.rs.\nThe bot posts each one in the event's Discord server, where everyone"
			+ " in the server can read it.",
		section = bigDropsSection,
		position = 0
	)
	default boolean shareBigDrops()
	{
		return false;
	}

	@ConfigItem(
		keyName = WEBSITE_KEY,
		name = "",
		description = "",
		hidden = true
	)
	default String website()
	{
		return "https://spooned.rs";
	}

	@ConfigItem(
		keyName = TOKEN_KEY,
		name = "",
		description = "",
		hidden = true
	)
	default String token()
	{
		return "";
	}

	@ConfigItem(
		keyName = PINS_KEY,
		name = "",
		description = "",
		hidden = true
	)
	default String pinnedTiles()
	{
		return "";
	}
}

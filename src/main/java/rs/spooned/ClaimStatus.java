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
import javax.swing.Icon;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.client.ui.ColorScheme;

/**
 * The status of a row on the Claims tab, with the label, colour and icon it
 * is shown with.
 */
@Getter
@RequiredArgsConstructor
enum ClaimStatus
{
	APPROVED("Approved", Brand.SUCCESS, PanelIcons.tick(Brand.SUCCESS)),
	REJECTED("Rejected", Brand.DESTRUCTIVE, PanelIcons.cross(Brand.DESTRUCTIVE)),
	NEEDS_INFO("? A mod has a question", Brand.GOLD, null),
	PENDING("Waiting for a mod", Brand.REVIEW, PanelIcons.clock(Brand.REVIEW)),
	// Rejected, then appealed: waiting for a mod again, as a pending claim is
	APPEALED("Appealed", Brand.REVIEW, PanelIcons.clock(Brand.REVIEW)),
	// A big drop the player shared. Not a claim, so it has none of a claim's colours
	SHARED("Shared in Discord", Brand.GOLD, PanelIcons.speechBubble(Brand.GOLD)),
	// The last two are drops the plugin has not turned into a claim, so the server never reports them
	RETRYING("Retrying soon", Brand.GOLD, PanelIcons.clock(Brand.GOLD)),
	NOT_SUBMITTED("Not submitted", ColorScheme.MEDIUM_GRAY_COLOR, null);

	private final String label;
	private final Color color;
	private final Icon icon;

	Color getTextColor()
	{
		// MEDIUM_GRAY_COLOR is too dark to read as text on a card
		return color == ColorScheme.MEDIUM_GRAY_COLOR ? PanelComponents.MUTED : color;
	}

	/** Whether a mod decided it: approved, rejected or asked about. */
	boolean isDecision()
	{
		return this == APPROVED || this == REJECTED || this == NEEDS_INFO;
	}

	/**
	 * Maps the status string of a claim from the server. Anything that is not
	 * a decision, a question, an appeal or a shared drop is {@link #PENDING}.
	 */
	static ClaimStatus of(String status)
	{
		if (status == null)
		{
			return PENDING;
		}

		switch (status)
		{
			case "approved":
				return APPROVED;
			case "rejected":
				return REJECTED;
			case "needs_info":
				return NEEDS_INFO;
			case "appealed":
				return APPEALED;
			case "shared":
				return SHARED;
			default:
				return PENDING;
		}
	}
}

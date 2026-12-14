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
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;

/**
 * The groups of a Treasure Trail as a list, the last at the top, each with
 * the teams in it. The group that the player's team is in is edged in gold.
 */
class GroupList extends Squares
{
	private static final int HEIGHT = 30;
	private static final int MARGIN = 8;
	// From one team's marker to the next
	private static final int STEP = 18;

	private static final Color EDGE = new Color(0x3a, 0x3a, 0x3a);

	private final List<Plays.Group> groups;
	private final int open;

	/**
	 * @param open the place in the list of the group whose card is shown, counted from 1
	 */
	GroupList(List<Plays.Group> groups, int open, IntConsumer onSelect, Runnable onOpen)
	{
		super(new Dimension(PanelPaint.WIDTH, groups.size() * (HEIGHT + PanelPaint.GAP) - PanelPaint.GAP),
			rowsOf(groups), onSelect, onOpen);
		this.groups = groups;
		this.open = open;
	}

	private static List<Rectangle> rowsOf(List<Plays.Group> groups)
	{
		List<Rectangle> rows = new ArrayList<>();

		for (int i = 0; i < groups.size(); i++)
		{
			rows.add(new Rectangle(0, i * (HEIGHT + PanelPaint.GAP), PanelPaint.WIDTH, HEIGHT));
		}

		return rows;
	}

	@Override
	String nameOf(int place)
	{
		Plays.Group group = groups.get(place - 1);
		return group.teams().isEmpty() ? group.name
			: group.name + " · " + group.teams().stream().map(team -> team.name).collect(Collectors.joining(", "));
	}

	@Override
	void paintSquare(Graphics2D g, int place, Rectangle row)
	{
		Plays.Group group = groups.get(place - 1);
		PanelPaint.box(g, row.x, row.y, row.width, row.height, groundOf(group.look),
			group.here ? Brand.GOLD : place == open ? Color.WHITE : EDGE);

		List<Plays.GroupTeam> teams = group.teams();
		int fits = Math.max(1, (row.width - 2 * MARGIN) / 2 / STEP);
		// The player's own team is the last, so the ones left out are the first
		int hidden = teams.size() <= fits ? 0 : teams.size() - fits + 1;
		int right = row.width - MARGIN;

		for (int i = teams.size() - 1; i >= hidden; i--)
		{
			PanelPaint.boldMarker(g, teams.get(i).name, teams.get(i).color, right - PanelPaint.MARKER_SIZE, row.y + 7);
			right -= STEP;
		}

		if (hidden > 0)
		{
			String more = "+" + hidden;
			right -= PanelPaint.widthOf(g, PanelPaint.SMALL, more);
			PanelPaint.shadowed(g, PanelPaint.SMALL, Color.WHITE, more, right, row.y + 19);
		}

		String name = PanelPaint.fit(g, group.here ? PanelPaint.BOLD : PanelPaint.NORMAL, group.name, right - 2 * MARGIN);
		PanelPaint.shadowed(g, group.here ? PanelPaint.BOLD : PanelPaint.NORMAL, group.here ? Brand.GOLD : Color.WHITE, name,
			MARGIN, row.y + 20);
	}

	// The look the organizer chose for the group, as the website colours its ground
	private static Color groundOf(String look)
	{
		switch (look == null ? "plain" : look)
		{
			case "grass":
				return new Color(0x19, 0x33, 0x1e);
			case "desert":
				return new Color(0x48, 0x39, 0x1e);
			case "swamp":
				return new Color(0x2b, 0x23, 0x34);
			case "wilderness":
				return new Color(0x35, 0x1c, 0x18);
			case "snow":
				return new Color(0x2c, 0x39, 0x44);
			case "sea":
				return new Color(0x14, 0x2f, 0x39);
			case "city":
				return new Color(0x34, 0x32, 0x2d);
			default:
				return new Color(0x13, 0x18, 0x15);
		}
	}
}

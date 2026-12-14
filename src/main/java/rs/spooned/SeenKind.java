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

/**
 * The kinds of play beyond drops that a tile can count. Laps, combat tasks,
 * loot and kills come in runs, so each run is one session and one claim. A
 * raid clear and a diary are moments of their own, one claim each.
 */
enum SeenKind
{
	LAPS("laps", true),
	RAID("raid", false),
	COMBAT_TASKS("combat_tasks", true),
	DIARY("diary", false),
	LOOT("loot", true),
	KILLS("kills", true),
	LMS("lms", true);

	/** As the website writes it. */
	final String wire;
	/** Counted in sessions, as opposed to sent the moment it happens. */
	final boolean session;

	SeenKind(String wire, boolean session)
	{
		this.wire = wire;
		this.session = session;
	}

	/** The kind the website names, or null for one this version of the plugin does not know. */
	static SeenKind of(String wire)
	{
		for (SeenKind kind : values())
		{
			if (kind.wire.equals(wire))
			{
				return kind;
			}
		}

		return null;
	}
}

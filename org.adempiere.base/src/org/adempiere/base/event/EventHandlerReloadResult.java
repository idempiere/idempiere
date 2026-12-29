/***********************************************************************
 * This file is part of iDempiere ERP Open Source                      *
 * http://www.idempiere.org                                            *
 *                                                                     *
 * Copyright (C) Contributors                                          *
 *                                                                     *
 * This program is free software; you can redistribute it and/or       *
 * modify it under the terms of the GNU General Public License         *
 * as published by the Free Software Foundation; either version 2      *
 * of the License, or (at your option) any later version.              *
 *                                                                     *
 * This program is distributed in the hope that it will be useful,     *
 * but WITHOUT ANY WARRANTY; without even the implied warranty of      *
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the        *
 * GNU General Public License for more details.                        *
 *                                                                     *
 * You should have received a copy of the GNU General Public License   *
 * along with this program; if not, write to the Free Software         *
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston,          *
 * MA 02110-1301, USA.                                                 *
 **********************************************************************/
package org.adempiere.base.event;

import java.util.List;

import org.adempiere.base.UnmatchedBlackListEntry;

/**
 * Result of reloading {@code event.handlers.blacklist} from disk.
 *
 * @param newlyDisabled handler topic subscriptions disabled by this reload ({@code className[topic]})
 * @param newlyEnabled  handler topic subscriptions re-enabled by this reload ({@code className[topic]})
 * @param unmatched     unmatched or malformed entries in {@code event.handlers.blacklist}
 */
public record EventHandlerReloadResult(
		List<String> newlyDisabled,
		List<String> newlyEnabled,
		List<UnmatchedBlackListEntry> unmatched
) {
	public EventHandlerReloadResult {
		newlyDisabled = newlyDisabled == null ? List.of() : List.copyOf(newlyDisabled);
		newlyEnabled = newlyEnabled == null ? List.of() : List.copyOf(newlyEnabled);
		unmatched = unmatched == null ? List.of() : List.copyOf(unmatched);
	}
}

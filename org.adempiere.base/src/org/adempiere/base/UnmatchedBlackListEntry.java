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
package org.adempiere.base;

import java.util.List;

/**
 * Diagnostic information for an entry in a blacklist file that did not match
 * any currently loaded component or registered event handler, or had invalid syntax.
 *
 * @param entry       raw or normalized blacklist entry
 * @param reason      human-readable explanation of why the entry did not match
 * @param suggestions closest-match suggestions from currently loaded candidates
 */
public record UnmatchedBlackListEntry(String entry, String reason, List<String> suggestions) {

	public UnmatchedBlackListEntry {
		suggestions = suggestions == null ? List.of() : List.copyOf(suggestions);
	}
}

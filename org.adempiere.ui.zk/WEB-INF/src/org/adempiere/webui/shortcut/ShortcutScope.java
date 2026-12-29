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
package org.adempiere.webui.shortcut;

/**
 * Dispatch scopes for keyboard shortcuts, ordered by priority from lowest to highest.
 */
public enum ShortcutScope {
	/** Desktop-wide shortcuts always active unless shadowed by a higher scope. */
	GLOBAL(10),
	/** Active AD window or tab scope (shared by ADWindowToolbar, BreadCrumb, DetailPane, ADWindowContent). */
	WINDOW(20),
	/** Active InfoPanel scope. */
	INFO(25),
	/** Active QuickGridView scope inside WQuickForm (shadows WINDOW). */
	QUICKGRID(30),
	/** Topmost open modal window or popup scope (highest priority). */
	MODAL(40);

	private final int priority;

	ShortcutScope(int priority) {
		this.priority = priority;
	}

	/**
	 * @return numeric dispatch priority (higher values take precedence)
	 */
	public int getPriority() {
		return priority;
	}
}

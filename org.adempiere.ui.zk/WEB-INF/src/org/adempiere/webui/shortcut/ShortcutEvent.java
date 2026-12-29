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

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.event.Event;

/**
 * Event fired when a registered semantic keyboard shortcut is triggered.
 */
public class ShortcutEvent extends Event {

	private static final long serialVersionUID = 1L;

	public static final String ON_SHORTCUT = "onShortcut";

	private final String actionId;
	private final ShortcutScope scope;
	private final String combo;
	private final boolean ctrlKey;
	private final boolean altKey;
	private final boolean shiftKey;
	private final boolean metaKey;
	private boolean consumed;

	public ShortcutEvent(Component target, String actionId, ShortcutScope scope, String combo,
			boolean ctrlKey, boolean altKey, boolean shiftKey, boolean metaKey) {
		super(ON_SHORTCUT, target, actionId);
		this.actionId = actionId;
		this.scope = scope;
		this.combo = combo;
		this.ctrlKey = ctrlKey;
		this.altKey = altKey;
		this.shiftKey = shiftKey;
		this.metaKey = metaKey;
	}

	public String getActionId() {
		return actionId;
	}

	public ShortcutScope getScope() {
		return scope;
	}

	public String getCombo() {
		return combo;
	}

	public boolean isCtrlKey() {
		return ctrlKey;
	}

	public boolean isAltKey() {
		return altKey;
	}

	public boolean isShiftKey() {
		return shiftKey;
	}

	public boolean isMetaKey() {
		return metaKey;
	}

	public boolean isConsumed() {
		return consumed;
	}

	public void consume() {
		this.consumed = true;
		stopPropagation();
	}
}

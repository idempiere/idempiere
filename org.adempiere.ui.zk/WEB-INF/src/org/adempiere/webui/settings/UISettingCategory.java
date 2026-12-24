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
package org.adempiere.webui.settings;

import java.util.Objects;

/**
 * Immutable descriptor for a category displayed in the UI Settings sidebar.
 */
public final class UISettingCategory {

	/** Personal preferences (AD_UserPreference) */
	public static final String ID_PERSONAL = "personal";
	/** Dashboard gadgets and dashboard layout */
	public static final String ID_DASHBOARD = "dashboard";
	/** User-owned grid, listbox, and value preference customizations */
	public static final String ID_MY_CUSTOMIZATIONS = "my-customizations";
	/** Theme, branding, logos, and colors (admin AD_SysConfig) */
	public static final String ID_APPEARANCE = "appearance";
	/** Desktop header, tabs, menu, and navigation (admin AD_SysConfig) */
	public static final String ID_DESKTOP = "desktop";
	/** Windows, forms, grids, info windows, mobile, and reports (admin AD_SysConfig) */
	public static final String ID_WINDOWS_GRIDS = "windows-grids";
	/** Admin hub for AD_UserDef_*, toolbar restrictions, styles, status lines, context help */
	public static final String ID_ADMIN_CUSTOMIZATIONS = "admin-customizations";

	private final String id;
	private final String labelKey;
	private final String defaultLabel;
	private final String iconSclass;
	private final int sequence;
	private final boolean adminSection;

	/**
	 * @param id unique category identifier
	 * @param labelKey AD_Message / translation key
	 * @param defaultLabel English fallback label
	 * @param iconSclass FontAwesome / ZK icon CSS class (e.g. {@code z-icon-sliders})
	 * @param sequence display sort order
	 * @param adminSection true if this category belongs under Administration in the sidebar
	 */
	public UISettingCategory(String id, String labelKey, String defaultLabel, String iconSclass,
			int sequence, boolean adminSection) {
		this.id = Objects.requireNonNull(id, "id must not be null");
		this.labelKey = labelKey;
		this.defaultLabel = Objects.requireNonNull(defaultLabel, "defaultLabel must not be null");
		this.iconSclass = iconSclass;
		this.sequence = sequence;
		this.adminSection = adminSection;
	}

	/**
	 * @return unique category identifier
	 */
	public String getId() {
		return id;
	}

	/**
	 * @return message/translation key for the category label
	 */
	public String getLabelKey() {
		return labelKey;
	}

	/**
	 * @return fallback English label when message key is not defined
	 */
	public String getDefaultLabel() {
		return defaultLabel;
	}

	/**
	 * @return CSS icon class for sidebar rendering
	 */
	public String getIconSclass() {
		return iconSclass;
	}

	/**
	 * @return sort order
	 */
	public int getSequence() {
		return sequence;
	}

	/**
	 * @return true if this category is grouped under Administration
	 */
	public boolean isAdminSection() {
		return adminSection;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o)
			return true;
		if (!(o instanceof UISettingCategory other))
			return false;
		return id.equals(other.id);
	}

	@Override
	public int hashCode() {
		return id.hashCode();
	}

	@Override
	public String toString() {
		return "UISettingCategory[" + id + ", " + defaultLabel + "]";
	}
}

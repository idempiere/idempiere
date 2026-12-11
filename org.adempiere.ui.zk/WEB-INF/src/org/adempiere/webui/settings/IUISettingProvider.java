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

import java.util.List;

/**
 * OSGi service interface for contributing categories and curated {@code AD_SysConfig}
 * UI setting descriptors to the unified UI Settings center.
 * <p>
 * Plugins can register implementations of this interface as OSGi services to surface
 * their own UI configuration keys alongside core settings without modifying
 * {@code AD_SysConfig} schema.
 */
public interface IUISettingProvider {

	/**
	 * @return additional or built-in categories to display in the UI Settings sidebar
	 */
	default List<UISettingCategory> getCategories() {
		return List.of();
	}

	/**
	 * @return curated {@code AD_SysConfig} UI setting descriptors
	 */
	default List<UISettingDescriptor> getSysConfigSettings() {
		return List.of();
	}
}

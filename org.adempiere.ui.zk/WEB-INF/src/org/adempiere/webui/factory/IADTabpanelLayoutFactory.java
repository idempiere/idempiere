/******************************************************************************
 * Copyright (C) 2026 iDempiere Contributors                                  *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 *****************************************************************************/
package org.adempiere.webui.factory;

import org.adempiere.webui.adwindow.IADTabpanelLayout;
import org.compiere.model.GridTab;

/**
 * OSGi service interface to instantiate {@link IADTabpanelLayout} implementations
 * based on layout type (e.g., G = legacy Grid, C = CSS Grid, or custom plugin keys).
 */
public interface IADTabpanelLayoutFactory {

	/**
	 * Create a layout engine instance for the given layout type and tab.
	 * @param layoutType resolved layout type key (from AD_UserDef_Tab, AD_Tab, or SysConfig)
	 * @param gridTab target GridTab (may be null in preview contexts)
	 * @return new {@link IADTabpanelLayout} instance, or null if this factory does not handle layoutType
	 */
	IADTabpanelLayout getInstance(String layoutType, GridTab gridTab);
}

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

import org.adempiere.webui.adwindow.CssGridTabpanelLayout;
import org.adempiere.webui.adwindow.GridTabpanelLayout;
import org.adempiere.webui.adwindow.IADTabpanelLayout;
import org.compiere.model.GridTab;
import org.compiere.model.X_AD_Tab;

/**
 * Default implementation of {@link IADTabpanelLayoutFactory} providing the legacy ZK Grid layout
 * ({@link X_AD_Tab#FORMLAYOUTTYPE_GridLegacy}) and the responsive CSS Grid layout
 * ({@link X_AD_Tab#FORMLAYOUTTYPE_CSSGrid}).
 */
public class DefaultADTabpanelLayoutFactory implements IADTabpanelLayoutFactory {

	@Override
	public IADTabpanelLayout getInstance(String layoutType, GridTab gridTab) {
		String normalized = layoutType != null ? layoutType.trim() : null;
		if (X_AD_Tab.FORMLAYOUTTYPE_CSSGrid.equalsIgnoreCase(normalized)) {
			return new CssGridTabpanelLayout();
		}
		if (normalized == null || normalized.isEmpty()
				|| X_AD_Tab.FORMLAYOUTTYPE_GridLegacy.equalsIgnoreCase(normalized)) {
			return new GridTabpanelLayout();
		}
		return null;
	}
}

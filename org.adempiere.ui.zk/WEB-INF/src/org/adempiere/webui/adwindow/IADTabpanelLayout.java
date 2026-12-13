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
package org.adempiere.webui.adwindow;

import java.util.Collections;
import java.util.List;

import org.adempiere.webui.component.Grid;
import org.adempiere.webui.component.Group;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.HtmlBasedComponent;

/**
 * Pluggable form layout strategy for {@link ADTabpanel}.
 * Implementations build and maintain the form view DOM while {@link ADTabpanel}
 * owns {@link org.compiere.model.GridTab}, editors, tree navigation, grid view,
 * and detail pane coordination.
 */
public interface IADTabpanelLayout {

	/**
	 * Initialize layout components before {@link #buildLayout(ADTabpanelLayoutContext, boolean)}.
	 * @param context layout context
	 */
	void init(ADTabpanelLayoutContext context);

	/**
	 * Attach layout root component(s) into the form parent container (the center Vlayout).
	 * @param container form parent container
	 */
	void attachTo(Component container);

	/**
	 * Primary root component for the form view (receives swipe listeners and slide animation CSS).
	 * @return root component
	 */
	HtmlBasedComponent getRootComponent();

	/**
	 * Build or rebuild the form layout from {@link org.compiere.model.GridTab} fields.
	 * @param context layout context
	 * @param update true when rebuilding an existing UI (reusing editors)
	 */
	void buildLayout(ADTabpanelLayoutContext context, boolean update);

	/**
	 * Update row, section, group, and tab visibility after editor visibility/mandatory state changes.
	 * @param context layout context
	 * @param col changed column index (or <= 0 for full refresh)
	 */
	void dynamicDisplay(ADTabpanelLayoutContext context, int col);

	/**
	 * Toggle form layout visibility when switching between form view and list/grid view.
	 * @param visible true to show form view
	 */
	void setVisible(boolean visible);

	/**
	 * @return true if the form layout is currently visible
	 */
	boolean isVisible();

	/**
	 * Optional callback when client viewport/device info changes.
	 * @param context layout context
	 */
	default void onClientInfo(ADTabpanelLayoutContext context) {
	}

	/**
	 * Backward-compatibility hook returning the underlying ZK {@link Grid} when the legacy
	 * grid layout is active, or null for non-grid layouts.
	 * @return legacy Grid or null
	 */
	default Grid getLegacyGrid() {
		return null;
	}

	/**
	 * Backward-compatibility hook returning legacy collapsible ZK {@link Group} instances.
	 * @return list of collapsible groups (never null)
	 */
	default List<Group> getCollapsibleGroups() {
		return Collections.emptyList();
	}
}

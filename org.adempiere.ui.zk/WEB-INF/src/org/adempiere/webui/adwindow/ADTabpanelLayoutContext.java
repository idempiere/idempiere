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

import java.util.List;

import org.adempiere.webui.editor.WEditor;
import org.compiere.model.GridField;
import org.compiere.model.GridTab;
import org.zkoss.zk.ui.Component;

/**
 * Context bridge providing {@link IADTabpanelLayout} implementations with access to
 * {@link ADTabpanel} metadata and centralized editor creation/lookup.
 */
public interface ADTabpanelLayoutContext {

	/**
	 * @return owning ADTabpanel (may be null in preview mode)
	 */
	ADTabpanel getTabpanel();

	/**
	 * @return GridTab backing this layout (may be null in preview mode)
	 */
	GridTab getGridTab();

	/**
	 * @return ordered GridFields for layout (defaults to {@link GridTab#getFields()})
	 */
	default GridField[] getFields() {
		GridTab tab = getGridTab();
		return tab != null ? tab.getFields() : new GridField[0];
	}

	/**
	 * @return number of columns for relational layout (defaults to {@link GridTab#getNumColumns()})
	 */
	default int getNumColumns() {
		GridTab tab = getGridTab();
		return tab != null ? tab.getNumColumns() : 6;
	}

	/**
	 * @return owning window content panel (may be null in preview mode)
	 */
	AbstractADWindowContent getWindowPanel();

	/**
	 * @return window number
	 */
	int getWindowNo();

	/**
	 * Obtain or create a wired form {@link WEditor} for a field (including help tooltips,
	 * popup menus, zoom listener, data binder, and default focus tracking).
	 * <p>This method does <b>not</b> register toolbar buttons: for fields where
	 * {@link GridField#isToolbarButton()} is {@code true}, strategies must call
	 * {@link #handleToolbarButton(GridField, boolean)} first and skip calling this method
	 * when it returns {@code true} (toolbar-only button).
	 * @param field GridField
	 * @param update true when rebuilding existing UI
	 * @return wired form WEditor or null
	 */
	WEditor getOrCreateEditor(GridField field, boolean update);

	/**
	 * Register a toolbar-only or toolbar+form button editor when encountered in field iteration.
	 * @param field GridField with {@link GridField#isToolbarButton()} == true
	 * @param update true when rebuilding existing UI
	 * @return true if field is toolbar-only (should not be rendered in the form body)
	 */
	boolean handleToolbarButton(GridField field, boolean update);

	/**
	 * Create a styled heading component for a heading-only {@link GridField}.
	 * @param field heading GridField
	 * @return heading Div component
	 */
	Component createHeadingComponent(GridField field);

	/**
	 * @return true if labels should be rendered above inputs by default
	 */
	boolean isLabelAboveInput();

	/**
	 * @return true if current client is mobile
	 */
	boolean isMobile();

	/**
	 * @return list of registered editors
	 */
	List<WEditor> getEditors();

	/**
	 * @return list of registered editor components
	 */
	List<Component> getEditorComponents();

	/**
	 * Find editor by field
	 * @param field GridField
	 * @return WEditor or null
	 */
	WEditor findEditor(GridField field);

	/**
	 * Find editor by its ZK component
	 * @param component editor component
	 * @return WEditor or null
	 */
	WEditor findEditorByComponent(Component component);

	/**
	 * Trigger a full dynamicDisplay refresh after layout rebuild (e.g. on client info change).
	 * @param col column index (0 for full refresh)
	 */
	void refreshDynamicDisplay(int col);
}

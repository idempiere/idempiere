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

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.model.MTabCustomization;
import org.adempiere.model.MWlistboxCustomization;
import org.compiere.model.MCtxHelp;
import org.compiere.model.MDashboardContent;
import org.compiere.model.MDashboardPreference;
import org.compiere.model.MForm;
import org.compiere.model.MInfoWindow;
import org.compiere.model.MPreference;
import org.compiere.model.MProcess;
import org.compiere.model.MRole;
import org.compiere.model.MStatusLine;
import org.compiere.model.MStyle;
import org.compiere.model.MTab;
import org.compiere.model.MTable;
import org.compiere.model.MToolBarButtonRestrict;
import org.compiere.model.MUserDefForm;
import org.compiere.model.MUserDefInfo;
import org.compiere.model.MUserDefProc;
import org.compiere.model.MUserDefTheme;
import org.compiere.model.MUserDefWin;
import org.compiere.model.MUserPreference;
import org.compiere.model.MWindow;
import org.compiere.model.Query;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Util;

/**
 * Service encapsulating personal user preferences ({@code AD_UserPreference}),
 * dashboard gadget visibility ({@code PA_DashboardPreference}), user-owned UI
 * customizations ({@code AD_Tab_Customization}, {@code AD_Wlistbox_Customization},
 * {@code AD_Preference}), and Admin Customization Hub metadata.
 */
public class UserCustomizationService {

	/**
	 * Summary of a dashboard gadget and its active state for the current user and role.
	 */
	public static final class DashboardGadgetItem {
		private final int dashboardContentId;
		private final String name;
		private final String description;
		private final boolean enabled;

		public DashboardGadgetItem(int dashboardContentId, String name, String description, boolean enabled) {
			this.dashboardContentId = dashboardContentId;
			this.name = name;
			this.description = description;
			this.enabled = enabled;
		}

		public int getDashboardContentId() {
			return dashboardContentId;
		}

		public String getName() {
			return name;
		}

		public String getDescription() {
			return description;
		}

		public boolean isEnabled() {
			return enabled;
		}
	}

	/**
	 * Summary of a user-owned {@code AD_Tab_Customization} record.
	 */
	public static final class TabCustomizationItem {
		private final int tabCustomizationId;
		private final int tabId;
		private final int windowId;
		private final String windowName;
		private final String tabName;
		private final boolean quickForm;
		private final String displayedGrid;

		public TabCustomizationItem(int tabCustomizationId, int tabId, int windowId,
				String windowName, String tabName, boolean quickForm, String displayedGrid) {
			this.tabCustomizationId = tabCustomizationId;
			this.tabId = tabId;
			this.windowId = windowId;
			this.windowName = windowName;
			this.tabName = tabName;
			this.quickForm = quickForm;
			this.displayedGrid = displayedGrid;
		}

		public int getTabCustomizationId() {
			return tabCustomizationId;
		}

		public int getTabId() {
			return tabId;
		}

		public int getWindowId() {
			return windowId;
		}

		public String getWindowName() {
			return windowName;
		}

		public String getTabName() {
			return tabName;
		}

		public boolean isQuickForm() {
			return quickForm;
		}

		public String getDisplayedGrid() {
			return displayedGrid;
		}
	}

	/**
	 * Summary of a user-owned {@code AD_Wlistbox_Customization} record.
	 */
	public static final class ListboxCustomizationItem {
		private final int listboxCustomizationId;
		private final String listboxName;
		private final String customSummary;

		public ListboxCustomizationItem(int listboxCustomizationId, String listboxName, String customSummary) {
			this.listboxCustomizationId = listboxCustomizationId;
			this.listboxName = listboxName;
			this.customSummary = customSummary;
		}

		public int getListboxCustomizationId() {
			return listboxCustomizationId;
		}

		public String getListboxName() {
			return listboxName;
		}

		public String getCustomSummary() {
			return customSummary;
		}
	}

	/**
	 * Summary of a user-owned {@code AD_Preference} value preference record.
	 */
	public static final class ValuePreferenceItem {
		private final int preferenceId;
		private final String attribute;
		private final String value;
		private final String targetName;
		private final String preferenceFor;

		public ValuePreferenceItem(int preferenceId, String attribute, String value,
				String targetName, String preferenceFor) {
			this.preferenceId = preferenceId;
			this.attribute = attribute;
			this.value = value;
			this.targetName = targetName;
			this.preferenceFor = preferenceFor;
		}

		public int getPreferenceId() {
			return preferenceId;
		}

		public String getAttribute() {
			return attribute;
		}

		public String getValue() {
			return value;
		}

		public String getTargetName() {
			return targetName;
		}

		public String getPreferenceFor() {
			return preferenceFor;
		}
	}

	/**
	 * Metadata for a card in the Admin UI Customization Hub.
	 */
	public static final class AdminHubItem {
		private final int tableId;
		private final String tableName;
		private final int windowId;
		private final String title;
		private final String description;
		private final String iconSclass;
		private final int recordCount;

		public AdminHubItem(int tableId, String tableName, int windowId, String title,
				String description, String iconSclass, int recordCount) {
			this.tableId = tableId;
			this.tableName = tableName;
			this.windowId = windowId;
			this.title = title;
			this.description = description;
			this.iconSclass = iconSclass;
			this.recordCount = recordCount;
		}

		public int getTableId() {
			return tableId;
		}

		public String getTableName() {
			return tableName;
		}

		public int getWindowId() {
			return windowId;
		}

		public String getTitle() {
			return title;
		}

		public String getDescription() {
			return description;
		}

		public String getIconSclass() {
			return iconSclass;
		}

		public int getRecordCount() {
			return recordCount;
		}
	}

	/**
	 * Check whether the current role can edit {@code AD_UserPreference}.
	 * @param ctx context
	 * @return true if user has window access to User Preference
	 */
	public boolean canEditUserPreferences(Properties ctx) {
		int windowId = Env.getZoomWindowID(MUserPreference.Table_ID, 0);
		if (windowId <= 0)
			return false;
		Boolean access = MRole.getDefault(ctx, false).getWindowAccess(windowId);
		return Boolean.TRUE.equals(access);
	}

	/**
	 * Load or create the {@link MUserPreference} record for the current user and tenant.
	 * @param ctx context
	 * @param trxName optional transaction name
	 * @return user preference model
	 */
	public MUserPreference getUserPreference(Properties ctx, String trxName) {
		return MUserPreference.getUserPreference(Env.getAD_User_ID(ctx), Env.getAD_Client_ID(ctx), trxName);
	}

	/**
	 * List all dashboard gadgets accessible to the current user and role, along with
	 * whether each gadget is currently enabled in {@code PA_DashboardPreference}.
	 * @param ctx context
	 * @return sorted list of dashboard gadgets
	 */
	public List<DashboardGadgetItem> listDashboardGadgets(Properties ctx) {
		int clientId = Env.getAD_Client_ID(ctx);
		int roleId = Env.getAD_Role_ID(ctx);
		int userId = Env.getAD_User_ID(ctx);

		Map<Integer, Boolean> enabledByContentId = new HashMap<>();
		List<MDashboardPreference> prefs = new Query(ctx, MDashboardPreference.Table_Name,
				"AD_User_ID=? AND AD_Role_ID=? AND AD_Client_ID=? AND AD_Org_ID=0 AND IsActive='Y'", null)
				.setParameters(userId, roleId, clientId)
				.list();
		for (MDashboardPreference pref : prefs) {
			enabledByContentId.put(pref.getPA_DashboardContent_ID(), Boolean.TRUE);
		}

		String sql = "SELECT ct.PA_DashboardContent_ID "
				+ "FROM PA_DashboardContent ct "
				+ "WHERE ct.AD_Client_ID IN (0, ?) "
				+ "  AND ct.IsActive = 'Y' "
				+ "  AND (ct.PA_DashboardContent_ID NOT IN (SELECT cta.PA_DashboardContent_ID "
				+ "          FROM PA_DashboardContent_Access cta "
				+ "          WHERE cta.IsActive = 'N' "
				+ "            AND COALESCE(cta.AD_Role_ID, ?) = ? "
				+ "            AND COALESCE(cta.AD_User_ID, ?) = ? "
				+ "            AND cta.AD_Client_ID IN (0, ?)) "
				+ "       OR ct.PA_DashboardContent_ID IN (SELECT cta.PA_DashboardContent_ID "
				+ "          FROM PA_DashboardContent_Access cta "
				+ "          WHERE cta.IsActive = 'Y' "
				+ "            AND COALESCE(cta.AD_Role_ID, ?) = ? "
				+ "            AND COALESCE(cta.AD_User_ID, ?) = ? "
				+ "            AND cta.AD_Client_ID IN (0, ?)))";

		List<DashboardGadgetItem> items = new ArrayList<>();
		PreparedStatement pstmt = null;
		ResultSet rs = null;
		try {
			pstmt = DB.prepareStatement(sql, null);
			pstmt.setInt(1, clientId);
			pstmt.setInt(2, roleId);
			pstmt.setInt(3, roleId);
			pstmt.setInt(4, userId);
			pstmt.setInt(5, userId);
			pstmt.setInt(6, clientId);
			pstmt.setInt(7, roleId);
			pstmt.setInt(8, roleId);
			pstmt.setInt(9, userId);
			pstmt.setInt(10, userId);
			pstmt.setInt(11, clientId);
			rs = pstmt.executeQuery();
			while (rs.next()) {
				int contentId = rs.getInt(1);
				MDashboardContent content = new MDashboardContent(ctx, contentId, null);
				String name = content.get_Translation(MDashboardContent.COLUMNNAME_Name);
				String desc = content.get_Translation(MDashboardContent.COLUMNNAME_Description);
				boolean enabled = Boolean.TRUE.equals(enabledByContentId.get(contentId));
				items.add(new DashboardGadgetItem(contentId,
						!Util.isEmpty(name) ? name : content.getName(),
						desc != null ? desc : "",
						enabled));
			}
		} catch (Exception e) {
			throw new AdempiereException("Error loading dashboard gadgets: " + e.getMessage(), e);
		} finally {
			DB.close(rs, pstmt);
		}

		items.sort(Comparator.comparing(DashboardGadgetItem::getName, String.CASE_INSENSITIVE_ORDER));
		return items;
	}

	/**
	 * Enable or disable a dashboard gadget for the current user and role.
	 * @param ctx context
	 * @param dashboardContentId PA_DashboardContent_ID
	 * @param enabled true to show gadget, false to hide
	 * @param trxName optional transaction name
	 */
	public void setGadgetEnabled(Properties ctx, int dashboardContentId, boolean enabled, String trxName) {
		int clientId = Env.getAD_Client_ID(ctx);
		int roleId = Env.getAD_Role_ID(ctx);
		int userId = Env.getAD_User_ID(ctx);

		MDashboardPreference pref = new Query(ctx, MDashboardPreference.Table_Name,
				"PA_DashboardContent_ID=? AND AD_User_ID=? AND AD_Role_ID=? AND AD_Client_ID=? AND AD_Org_ID=0",
				trxName)
				.setOnlyActiveRecords(false)
				.setParameters(dashboardContentId, userId, roleId, clientId)
				.first();

		if (pref == null) {
			if (!enabled)
				return;
			MDashboardContent content = new MDashboardContent(ctx, dashboardContentId, trxName);
			if (content.get_ID() <= 0)
				throw new AdempiereException("Dashboard content not found: " + dashboardContentId);
			pref = new MDashboardPreference(ctx, 0, trxName);
			pref.setAD_Org_ID(0);
			pref.setAD_User_ID(userId);
			pref.setAD_Role_ID(roleId);
			pref.setPA_DashboardContent_ID(dashboardContentId);
			pref.setColumnNo(content.getColumnNo());
			pref.setLine(content.getLine() != null ? content.getLine() : BigDecimal.ZERO);
			pref.setIsCollapsedByDefault(content.isCollapsedByDefault());
			pref.setIsShowInDashboard(content.isShowInDashboard());
			pref.setIsActive(true);
		} else {
			pref.setIsActive(enabled);
		}
		pref.saveEx(trxName);
	}

	/**
	 * List all grid/tab customizations owned by the current user in the active tenant.
	 * @param ctx context
	 * @param trxName optional transaction name
	 * @return list of tab customization items
	 */
	public List<TabCustomizationItem> listTabCustomizations(Properties ctx, String trxName) {
		int userId = Env.getAD_User_ID(ctx);
		List<MTabCustomization> rows = new Query(ctx, MTabCustomization.Table_Name, "AD_User_ID=?", trxName)
				.setClient_ID()
				.setOnlyActiveRecords(true)
				.setParameters(userId)
				.setOrderBy(MTabCustomization.COLUMNNAME_AD_Tab_ID)
				.list();

		List<TabCustomizationItem> result = new ArrayList<>(rows.size());
		for (MTabCustomization row : rows) {
			MTab tab = MTab.get(row.getAD_Tab_ID());
			int windowId = tab != null ? tab.getAD_Window_ID() : 0;
			MWindow win = windowId > 0 ? MWindow.get(ctx, windowId) : null;
			String windowName = win != null ? win.get_Translation(MWindow.COLUMNNAME_Name) : ("Window #" + windowId);
			String tabName = tab != null ? tab.get_Translation(MTab.COLUMNNAME_Name) : ("Tab #" + row.getAD_Tab_ID());
			result.add(new TabCustomizationItem(
					row.getAD_Tab_Customization_ID(),
					row.getAD_Tab_ID(),
					windowId,
					windowName,
					tabName,
					row.isQuickForm(),
					row.getIsDisplayedGrid()));
		}
		result.sort(Comparator.comparing(TabCustomizationItem::getWindowName, String.CASE_INSENSITIVE_ORDER)
				.thenComparing(TabCustomizationItem::getTabName, String.CASE_INSENSITIVE_ORDER));
		return result;
	}

	/**
	 * Delete a tab customization record after verifying ownership by the current user.
	 * @param ctx context
	 * @param tabCustomizationId AD_Tab_Customization_ID
	 * @param trxName optional transaction name
	 * @return true if deleted
	 */
	public boolean deleteTabCustomization(Properties ctx, int tabCustomizationId, String trxName) {
		MTabCustomization row = new MTabCustomization(ctx, tabCustomizationId, trxName);
		if (row.get_ID() <= 0)
			return false;
		if (row.getAD_User_ID() != Env.getAD_User_ID(ctx) || row.getAD_Client_ID() != Env.getAD_Client_ID(ctx)) {
			throw new AdempiereException(Msg.getMsg(ctx, "AccessCannotUpdate"));
		}
		row.deleteEx(true, trxName);
		return true;
	}

	/**
	 * List all listbox column-width customizations owned by the current user.
	 * @param ctx context
	 * @param trxName optional transaction name
	 * @return list of listbox customization items
	 */
	public List<ListboxCustomizationItem> listListboxCustomizations(Properties ctx, String trxName) {
		int userId = Env.getAD_User_ID(ctx);
		List<MWlistboxCustomization> rows = new Query(ctx, MWlistboxCustomization.Table_Name, "AD_User_ID=?", trxName)
				.setClient_ID()
				.setOnlyActiveRecords(true)
				.setParameters(userId)
				.setOrderBy(MWlistboxCustomization.COLUMNNAME_WlistboxName)
				.list();

		List<ListboxCustomizationItem> result = new ArrayList<>(rows.size());
		for (MWlistboxCustomization row : rows) {
			result.add(new ListboxCustomizationItem(
					row.getAD_Wlistbox_Customization_ID(),
					row.getWlistboxName(),
					row.getCustom() != null ? row.getCustom() : ""));
		}
		return result;
	}

	/**
	 * Delete a listbox customization record after verifying ownership by the current user.
	 * @param ctx context
	 * @param listboxCustomizationId AD_Wlistbox_Customization_ID
	 * @param trxName optional transaction name
	 * @return true if deleted
	 */
	public boolean deleteListboxCustomization(Properties ctx, int listboxCustomizationId, String trxName) {
		MWlistboxCustomization row = new MWlistboxCustomization(ctx, listboxCustomizationId, trxName);
		if (row.get_ID() <= 0)
			return false;
		if (row.getAD_User_ID() != Env.getAD_User_ID(ctx) || row.getAD_Client_ID() != Env.getAD_Client_ID(ctx)) {
			throw new AdempiereException(Msg.getMsg(ctx, "AccessCannotUpdate"));
		}
		row.deleteEx(true, trxName);
		return true;
	}

	/**
	 * List user-owned field/value preferences ({@code AD_Preference}), excluding internal
	 * {@code RecentMenuItems} tracking entries.
	 * @param ctx context
	 * @param trxName optional transaction name
	 * @return list of value preference items
	 */
	public List<ValuePreferenceItem> listValuePreferences(Properties ctx, String trxName) {
		int userId = Env.getAD_User_ID(ctx);
		List<MPreference> rows = new Query(ctx, MPreference.Table_Name,
				"AD_User_ID=? AND Attribute NOT LIKE ?", trxName)
				.setClient_ID()
				.setOnlyActiveRecords(true)
				.setParameters(userId, "%|RecentMenuItems")
				.setOrderBy(MPreference.COLUMNNAME_Attribute)
				.list();

		List<ValuePreferenceItem> result = new ArrayList<>(rows.size());
		for (MPreference row : rows) {
			result.add(new ValuePreferenceItem(
					row.getAD_Preference_ID(),
					row.getAttribute(),
					row.getValue() != null ? row.getValue() : "",
					resolvePreferenceTargetName(ctx, row),
					row.getPreferenceFor()));
		}
		return result;
	}

	/**
	 * Delete a value preference record after verifying ownership by the current user.
	 * @param ctx context
	 * @param preferenceId AD_Preference_ID
	 * @param trxName optional transaction name
	 * @return true if deleted
	 */
	public boolean deleteValuePreference(Properties ctx, int preferenceId, String trxName) {
		MPreference row = new MPreference(ctx, preferenceId, trxName);
		if (row.get_ID() <= 0)
			return false;
		if (row.getAD_User_ID() != Env.getAD_User_ID(ctx) || row.getAD_Client_ID() != Env.getAD_Client_ID(ctx)) {
			throw new AdempiereException(Msg.getMsg(ctx, "AccessCannotUpdate"));
		}
		row.deleteEx(true, trxName);
		return true;
	}

	/**
	 * Build the list of Admin UI Customization Hub cards accessible to the current role,
	 * with live active record counts.
	 * @param ctx context
	 * @return list of accessible admin hub items
	 */
	public List<AdminHubItem> listAdminHubTargets(Properties ctx) {
		List<AdminHubItem> items = new ArrayList<>();
		addHubItem(ctx, items, MUserDefWin.Table_ID, MUserDefWin.Table_Name,
				"Window, Tab & Field Customization",
				"Customize window titles, tab layouts, field labels, visibility, read-only rules, and defaults per role or user.",
				"z-icon-window-maximize");
		addHubItem(ctx, items, MUserDefInfo.Table_ID, MUserDefInfo.Table_Name,
				"Info Window Customization",
				"Override Info Window columns, search criteria, and related info panels.",
				"z-icon-info-circle");
		addHubItem(ctx, items, MUserDefProc.Table_ID, MUserDefProc.Table_Name,
				"Process Customization",
				"Customize process names, help text, and parameter defaults or visibility.",
				"z-icon-cogs");
		addHubItem(ctx, items, MUserDefForm.Table_ID, MUserDefForm.Table_Name,
				"Form Customization",
				"Customize special form titles, descriptions, and help content.",
				"z-icon-wpforms");
		addHubItem(ctx, items, MUserDefTheme.Table_ID, MUserDefTheme.Table_Name,
				"Theme Customization",
				"Attach custom CSS stylesheets and override theme icons or images per tenant, role, or user.",
				"z-icon-paint-brush");
		addHubItem(ctx, items, MToolBarButtonRestrict.Table_ID, MToolBarButtonRestrict.Table_Name,
				"Toolbar Button Restrictions",
				"Hide or restrict specific toolbar actions on windows, tabs, processes, or info windows per role.",
				"z-icon-ban");
		addHubItem(ctx, items, MStyle.Table_ID, MStyle.Table_Name,
				"UI Styles",
				"Define dynamic CSS style rules applied to fields, rows, or status indicators.",
				"z-icon-css3");
		addHubItem(ctx, items, MStatusLine.Table_ID, MStatusLine.Table_Name,
				"Status Lines",
				"Configure contextual SQL-driven status messages displayed in windows and quick info panels.",
				"z-icon-commenting-o");
		addHubItem(ctx, items, MCtxHelp.Table_ID, MCtxHelp.Table_Name,
				"Context Help",
				"Maintain contextual help messages shown in the Help side panel for windows, tabs, processes, and forms.",
				"z-icon-question-circle");
		return items;
	}

	/**
	 * Check whether the current role can open the given window for the specified table,
	 * taking window access, table access, and advanced tab restrictions into account.
	 * @param ctx context
	 * @param windowId AD_Window_ID
	 * @param tableId AD_Table_ID (or &lt;= 0 to check any top-level tab)
	 * @return true if the role can open the window
	 */
	public boolean canAccessWindow(Properties ctx, int windowId, int tableId) {
		if (windowId <= 0)
			return false;
		MRole role = MRole.getDefault(ctx, false);
		if (role == null || role.getWindowAccess(windowId) == null)
			return false;
		MWindow window = MWindow.get(ctx, windowId);
		if (window == null || !window.isActive())
			return false;
		for (MTab tab : window.getTabs(false, null)) {
			if (!tab.isActive())
				continue;
			if (tableId > 0 && tab.getAD_Table_ID() != tableId)
				continue;
			if (tableId <= 0 && tab.getTabLevel() != 0)
				continue;
			if (tab.isAdvancedTab() && !role.isAccessAdvanced())
				continue;
			if (!role.isTableAccess(tab.getAD_Table_ID(), true))
				continue;
			MTable table = MTable.get(ctx, tab.getAD_Table_ID());
			if (table != null && !role.canView(ctx, table.getAccessLevel()))
				continue;
			return true;
		}
		return false;
	}

	private void addHubItem(Properties ctx, List<AdminHubItem> items, int tableId, String tableName,
			String fallbackTitle, String description, String iconSclass) {
		int windowId = Env.getZoomWindowID(tableId, 0);
		if (!canAccessWindow(ctx, windowId, tableId))
			return;

		MWindow win = MWindow.get(ctx, windowId);
		String title = win != null ? win.get_Translation(MWindow.COLUMNNAME_Name) : fallbackTitle;
		if (Util.isEmpty(title, true))
			title = fallbackTitle;

		int count = 0;
		try {
			count = new Query(ctx, tableName, null, null)
					.setOnlyActiveRecords(true)
					.setApplyAccessFilter(true, false)
					.count();
		} catch (Exception ignored) {
			count = 0;
		}
		items.add(new AdminHubItem(tableId, tableName, windowId, title, description, iconSclass, count));
	}

	private String resolvePreferenceTargetName(Properties ctx, MPreference row) {
		if (row.getAD_Window_ID() > 0) {
			MWindow win = MWindow.get(ctx, row.getAD_Window_ID());
			return win != null ? win.get_Translation(MWindow.COLUMNNAME_Name) : ("Window #" + row.getAD_Window_ID());
		}
		if (row.getAD_InfoWindow_ID() > 0) {
			MInfoWindow info = MInfoWindow.get(row.getAD_InfoWindow_ID(), null);
			return info != null ? info.get_Translation(MInfoWindow.COLUMNNAME_Name) : ("Info #" + row.getAD_InfoWindow_ID());
		}
		if (row.getAD_Process_ID() > 0) {
			MProcess proc = MProcess.get(ctx, row.getAD_Process_ID());
			return proc != null ? proc.get_Translation(MProcess.COLUMNNAME_Name) : ("Process #" + row.getAD_Process_ID());
		}
		if (row.getAD_Form_ID() > 0) {
			MForm form = MForm.get(ctx, row.getAD_Form_ID());
			return form != null ? form.get_Translation(MForm.COLUMNNAME_Name) : ("Form #" + row.getAD_Form_ID());
		}
		return "Global";
	}
}

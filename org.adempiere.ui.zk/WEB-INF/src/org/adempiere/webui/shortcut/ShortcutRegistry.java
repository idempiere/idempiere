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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import org.adempiere.base.Service;
import org.compiere.model.MToolBarButton;
import org.compiere.util.CLogger;
import org.compiere.util.Util;

/**
 * Registry of all built-in, custom {@link MToolBarButton}, and OSGi {@link IShortcutProvider} shortcut actions.
 */
public final class ShortcutRegistry {

	private static final CLogger log = CLogger.getCLogger(ShortcutRegistry.class);

	// Category AD_Message keys
	public static final String CAT_DESKTOP = "ShortcutCat_Desktop";
	public static final String CAT_WINDOW_TOOLBAR = "ShortcutCat_WindowToolbar";
	public static final String CAT_NAVIGATION = "ShortcutCat_Navigation";
	public static final String CAT_DETAIL_PANE = "ShortcutCat_DetailPane";
	public static final String CAT_QUICK_FORM = "ShortcutCat_QuickForm";
	public static final String CAT_INFO_PANEL = "ShortcutCat_InfoPanel";

	// Desktop (GLOBAL) action IDs
	public static final String DESKTOP_MENU = "desktop.menu";
	public static final String DESKTOP_GLOBAL_SEARCH = "desktop.globalSearch";
	public static final String DESKTOP_WINDOW_LIST = "desktop.windowList";
	public static final String DESKTOP_TAB_NEXT = "desktop.tabNext";
	public static final String DESKTOP_TAB_PREV = "desktop.tabPrev";
	public static final String DESKTOP_EMAIL_SUPPORT = "desktop.emailSupport";
	public static final String DESKTOP_CREATE_REQUEST = "desktop.createRequest";
	public static final String DESKTOP_SHORTCUTS_HELP = "desktop.shortcutsHelp";

	// Window Toolbar (WINDOW) action IDs
	public static final String WINDOW_TOOLBAR_HELP = "window.toolbar.help";
	public static final String WINDOW_TOOLBAR_NEW = "window.toolbar.new";
	public static final String WINDOW_TOOLBAR_COPY = "window.toolbar.copy";
	public static final String WINDOW_TOOLBAR_DELETE = "window.toolbar.delete";
	public static final String WINDOW_TOOLBAR_SAVE = "window.toolbar.save";
	public static final String WINDOW_TOOLBAR_SAVE_AND_CREATE = "window.toolbar.saveAndCreate";
	public static final String WINDOW_TOOLBAR_IGNORE = "window.toolbar.ignore";
	public static final String WINDOW_TOOLBAR_REFRESH = "window.toolbar.refresh";
	public static final String WINDOW_TOOLBAR_FIND = "window.toolbar.find";
	public static final String WINDOW_TOOLBAR_GRID_TOGGLE = "window.toolbar.gridToggle";
	public static final String WINDOW_TOOLBAR_PARENT_RECORD = "window.toolbar.parentRecord";
	public static final String WINDOW_TOOLBAR_DETAIL_RECORD = "window.toolbar.detailRecord";
	public static final String WINDOW_TOOLBAR_REPORT = "window.toolbar.report";
	public static final String WINDOW_TOOLBAR_PRINT = "window.toolbar.print";
	public static final String WINDOW_TOOLBAR_PROCESS = "window.toolbar.process";
	public static final String WINDOW_TOOLBAR_CUSTOMIZE = "window.toolbar.customize";
	public static final String WINDOW_TOOLBAR_QUICK_FORM = "window.toolbar.quickForm";
	public static final String WINDOW_TOOLBAR_QUICK_FORM_DETAIL = "window.toolbar.quickFormDetail";
	public static final String WINDOW_CLOSE = "window.close";
	public static final String WINDOW_TOOLBAR_CUSTOM_PREFIX = "window.toolbar.custom.";

	// Navigation (WINDOW) action IDs
	public static final String WINDOW_NAV_PREVIOUS = "window.nav.previous";
	public static final String WINDOW_NAV_NEXT = "window.nav.next";
	public static final String WINDOW_NAV_FIRST = "window.nav.first";
	public static final String WINDOW_NAV_LAST = "window.nav.last";
	public static final String WINDOW_NAV_RECORD_SWITCHER = "window.nav.recordSwitcher";

	// Detail Pane (WINDOW) action IDs
	public static final String WINDOW_DETAIL_NEW = "window.detail.new";
	public static final String WINDOW_DETAIL_TOGGLE = "window.detail.toggle";
	public static final String WINDOW_DETAIL_EDIT = "window.detail.edit";
	public static final String WINDOW_DETAIL_SAVE = "window.detail.save";
	public static final String WINDOW_DETAIL_DELETE = "window.detail.delete";
	public static final String WINDOW_DETAIL_PROCESS = "window.detail.process";
	public static final String WINDOW_DETAIL_QUICK_FORM = "window.detail.quickForm";
	public static final String WINDOW_DETAIL_FIRST = "window.detail.first";
	public static final String WINDOW_DETAIL_PREVIOUS = "window.detail.previous";
	public static final String WINDOW_DETAIL_NEXT = "window.detail.next";
	public static final String WINDOW_DETAIL_LAST = "window.detail.last";
	public static final String WINDOW_DETAIL_CUSTOM_PREFIX = "window.detail.custom.";

	// QuickGrid (QUICKGRID) action IDs
	public static final String QUICKGRID_SAVE_AND_CLOSE = "quickgrid.saveAndClose";
	public static final String QUICKGRID_SAVE = "quickgrid.save";
	public static final String QUICKGRID_DELETE = "quickgrid.delete";
	public static final String QUICKGRID_IGNORE = "quickgrid.ignore";
	public static final String QUICKGRID_REFRESH = "quickgrid.refresh";
	public static final String QUICKGRID_CANCEL = "quickgrid.cancel";
	public static final String QUICKGRID_CUSTOMIZE = "quickgrid.customize";
	public static final String QUICKGRID_UNSORT = "quickgrid.unsort";

	// Info Panel (INFO) action IDs
	public static final String INFO_FOCUS_RESULTS = "info.focusResults";

	// Fixed structural (non-customizable) action IDs
	public static final String SYSTEM_ESCAPE = "system.escape";
	public static final String WINDOW_ENTER = "window.enter";
	public static final String QUICKGRID_NAV_UP = "quickgrid.nav.up";
	public static final String QUICKGRID_NAV_DOWN = "quickgrid.nav.down";
	public static final String QUICKGRID_NAV_LEFT = "quickgrid.nav.left";
	public static final String QUICKGRID_NAV_RIGHT = "quickgrid.nav.right";
	public static final String QUICKGRID_NAV_HOME = "quickgrid.nav.home";
	public static final String QUICKGRID_NAV_END = "quickgrid.nav.end";
	public static final String QUICKGRID_NAV_ENTER = "quickgrid.nav.enter";

	private static final Map<String, ShortcutAction> CORE_ACTIONS = createCoreActions();

	private static final Map<String, String> STANDARD_WINDOW_BUTTON_ACTIONS = Map.ofEntries(
			Map.entry("Help", WINDOW_TOOLBAR_HELP),
			Map.entry("New", WINDOW_TOOLBAR_NEW),
			Map.entry("Copy", WINDOW_TOOLBAR_COPY),
			Map.entry("Delete", WINDOW_TOOLBAR_DELETE),
			Map.entry("Save", WINDOW_TOOLBAR_SAVE),
			Map.entry("SaveCreate", WINDOW_TOOLBAR_SAVE_AND_CREATE),
			Map.entry("Ignore", WINDOW_TOOLBAR_IGNORE),
			Map.entry("Refresh", WINDOW_TOOLBAR_REFRESH),
			Map.entry("Find", WINDOW_TOOLBAR_FIND),
			Map.entry("Toggle", WINDOW_TOOLBAR_GRID_TOGGLE),
			Map.entry("ParentRecord", WINDOW_TOOLBAR_PARENT_RECORD),
			Map.entry("DetailRecord", WINDOW_TOOLBAR_DETAIL_RECORD),
			Map.entry("Report", WINDOW_TOOLBAR_REPORT),
			Map.entry("Print", WINDOW_TOOLBAR_PRINT),
			Map.entry("Process", WINDOW_TOOLBAR_PROCESS),
			Map.entry("Customize", WINDOW_TOOLBAR_CUSTOMIZE),
			Map.entry("QuickForm", WINDOW_TOOLBAR_QUICK_FORM)
	);

	private static final Map<String, String> STANDARD_DETAIL_BUTTON_ACTIONS = Map.ofEntries(
			Map.entry("New", WINDOW_DETAIL_NEW),
			Map.entry("Toggle", WINDOW_DETAIL_TOGGLE),
			Map.entry("Edit", WINDOW_DETAIL_EDIT),
			Map.entry("Save", WINDOW_DETAIL_SAVE),
			Map.entry("Delete", WINDOW_DETAIL_DELETE),
			Map.entry("Process", WINDOW_DETAIL_PROCESS),
			Map.entry("QuickForm", WINDOW_DETAIL_QUICK_FORM)
	);

	private ShortcutRegistry() {
	}

	private static Map<String, ShortcutAction> createCoreActions() {
		Map<String, ShortcutAction> map = new LinkedHashMap<>();

		// Desktop (GLOBAL)
		add(map, DESKTOP_MENU, ShortcutScope.GLOBAL, CAT_DESKTOP, "Menu", "alt+m", false, false, true);
		add(map, DESKTOP_GLOBAL_SEARCH, ShortcutScope.GLOBAL, CAT_DESKTOP, "Shortcut_GlobalSearch", "alt+g", false, false, true);
		add(map, DESKTOP_WINDOW_LIST, ShortcutScope.GLOBAL, CAT_DESKTOP, "ShowAllWindow", "alt+w", false, false, true);
		add(map, DESKTOP_TAB_NEXT, ShortcutScope.GLOBAL, CAT_DESKTOP, "Shortcut_TabNext", "alt+pgdn", true, false, true);
		add(map, DESKTOP_TAB_PREV, ShortcutScope.GLOBAL, CAT_DESKTOP, "Shortcut_TabPrev", "alt+pgup", true, false, true);
		add(map, DESKTOP_EMAIL_SUPPORT, ShortcutScope.GLOBAL, CAT_DESKTOP, "EMailSupport", "alt+u", false, false, true);
		add(map, DESKTOP_CREATE_REQUEST, ShortcutScope.GLOBAL, CAT_DESKTOP, "RequestNew", "ctrl+u", false, false, true);
		add(map, DESKTOP_SHORTCUTS_HELP, ShortcutScope.GLOBAL, CAT_DESKTOP, "Shortcut_Help", "alt+/", false, false, true);

		// Window Toolbar (WINDOW)
		add(map, WINDOW_TOOLBAR_HELP, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Help", "alt+h", false, false, true);
		add(map, WINDOW_TOOLBAR_NEW, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "New", "alt+n", true, false, true);
		add(map, WINDOW_TOOLBAR_COPY, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Copy", "alt+c", true, false, true);
		add(map, WINDOW_TOOLBAR_DELETE, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Delete", "alt+d", true, false, true);
		add(map, WINDOW_TOOLBAR_SAVE, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Save", "alt+s", true, false, true);
		add(map, WINDOW_TOOLBAR_SAVE_AND_CREATE, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "SaveCreate", "alt+a", true, false, true);
		add(map, WINDOW_TOOLBAR_IGNORE, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Ignore", "alt+z", true, false, true);
		add(map, WINDOW_TOOLBAR_REFRESH, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Refresh", "alt+e", true, false, true);
		add(map, WINDOW_TOOLBAR_FIND, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Find", "alt+f", true, false, true);
		add(map, WINDOW_TOOLBAR_GRID_TOGGLE, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Toggle", "alt+t", true, false, true);
		add(map, WINDOW_TOOLBAR_PARENT_RECORD, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "ParentRecord", "alt+up", true, false, true);
		add(map, WINDOW_TOOLBAR_DETAIL_RECORD, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "DetailRecord", "alt+down", true, false, true);
		add(map, WINDOW_TOOLBAR_REPORT, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Report", "alt+r", true, false, true);
		add(map, WINDOW_TOOLBAR_PRINT, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Print", "alt+p", true, false, true);
		add(map, WINDOW_TOOLBAR_PROCESS, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Process", "alt+o", true, false, true);
		add(map, WINDOW_TOOLBAR_CUSTOMIZE, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Customize", "alt+l", false, false, true);
		add(map, WINDOW_TOOLBAR_QUICK_FORM, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "QuickForm", "shift+f2", true, false, true);
		add(map, WINDOW_TOOLBAR_QUICK_FORM_DETAIL, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Shortcut_QuickFormDetail", "ctrl+f2", true, false, true);
		add(map, WINDOW_CLOSE, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Shortcut_CloseWindow", "alt+x", true, false, true);

		// Navigation (WINDOW)
		add(map, WINDOW_NAV_PREVIOUS, ShortcutScope.WINDOW, CAT_NAVIGATION, "Previous", "alt+left", true, false, true);
		add(map, WINDOW_NAV_NEXT, ShortcutScope.WINDOW, CAT_NAVIGATION, "Next", "alt+right", true, false, true);
		add(map, WINDOW_NAV_FIRST, ShortcutScope.WINDOW, CAT_NAVIGATION, "First", "alt+home", true, false, true);
		add(map, WINDOW_NAV_LAST, ShortcutScope.WINDOW, CAT_NAVIGATION, "Last", "alt+end", true, false, true);
		add(map, WINDOW_NAV_RECORD_SWITCHER, ShortcutScope.WINDOW, CAT_NAVIGATION, "Shortcut_RecordSwitcher", "alt+j", false, false, true);

		// Detail Pane (WINDOW)
		add(map, WINDOW_DETAIL_NEW, ShortcutScope.WINDOW, CAT_DETAIL_PANE, "New", "alt+shift+n", true, false, true);
		add(map, WINDOW_DETAIL_TOGGLE, ShortcutScope.WINDOW, CAT_DETAIL_PANE, "Toggle", "alt+shift+t", true, false, true);
		add(map, WINDOW_DETAIL_EDIT, ShortcutScope.WINDOW, CAT_DETAIL_PANE, "Edit", "alt+shift+e", true, false, true);
		add(map, WINDOW_DETAIL_SAVE, ShortcutScope.WINDOW, CAT_DETAIL_PANE, "Save", "alt+shift+s", true, false, true);
		add(map, WINDOW_DETAIL_DELETE, ShortcutScope.WINDOW, CAT_DETAIL_PANE, "Delete", "alt+shift+d", true, false, true);
		add(map, WINDOW_DETAIL_PROCESS, ShortcutScope.WINDOW, CAT_DETAIL_PANE, "Process", "alt+shift+o", true, false, true);
		add(map, WINDOW_DETAIL_QUICK_FORM, ShortcutScope.WINDOW, CAT_DETAIL_PANE, "QuickForm", "alt+shift+f", true, false, true);
		add(map, WINDOW_DETAIL_FIRST, ShortcutScope.WINDOW, CAT_DETAIL_PANE, "First", "alt+shift+home", true, false, true);
		add(map, WINDOW_DETAIL_PREVIOUS, ShortcutScope.WINDOW, CAT_DETAIL_PANE, "Previous", "alt+shift+left", true, false, true);
		add(map, WINDOW_DETAIL_NEXT, ShortcutScope.WINDOW, CAT_DETAIL_PANE, "Next", "alt+shift+right", true, false, true);
		add(map, WINDOW_DETAIL_LAST, ShortcutScope.WINDOW, CAT_DETAIL_PANE, "Last", "alt+shift+end", true, false, true);

		// Quick Form (QUICKGRID)
		add(map, QUICKGRID_SAVE_AND_CLOSE, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "Shortcut_SaveAndClose", "alt+k", true, false, true);
		add(map, QUICKGRID_SAVE, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "Save", "alt+s", true, false, true);
		add(map, QUICKGRID_DELETE, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "Delete", "alt+d", true, false, true);
		add(map, QUICKGRID_IGNORE, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "Ignore", "alt+z", true, false, true);
		add(map, QUICKGRID_REFRESH, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "Refresh", "alt+e", true, false, true);
		add(map, QUICKGRID_CANCEL, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "Cancel", "alt+x", true, false, true);
		add(map, QUICKGRID_CUSTOMIZE, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "Customize", "alt+l", false, false, true);
		add(map, QUICKGRID_UNSORT, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "UnSort", "alt+r", false, false, true);

		// Info Panel (INFO)
		add(map, INFO_FOCUS_RESULTS, ShortcutScope.INFO, CAT_INFO_PANEL, "Shortcut_FocusResults", "alt+shift+down", false, false, true);

		// Fixed structural keys (non-customizable)
		add(map, SYSTEM_ESCAPE, ShortcutScope.GLOBAL, CAT_DESKTOP, "Close", "esc", false, true, false);
		add(map, WINDOW_ENTER, ShortcutScope.WINDOW, CAT_WINDOW_TOOLBAR, "Enter", "enter", true, false, false);
		add(map, QUICKGRID_NAV_UP, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "Up", "up", true, true, false);
		add(map, QUICKGRID_NAV_DOWN, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "Down", "down", true, true, false);
		add(map, QUICKGRID_NAV_LEFT, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "Left", "left", true, true, false);
		add(map, QUICKGRID_NAV_RIGHT, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "Right", "right", true, true, false);
		add(map, QUICKGRID_NAV_HOME, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "Home", "home", true, true, false);
		add(map, QUICKGRID_NAV_END, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "End", "end", true, true, false);
		add(map, QUICKGRID_NAV_ENTER, ShortcutScope.QUICKGRID, CAT_QUICK_FORM, "Enter", "enter", true, true, false);

		return Collections.unmodifiableMap(map);
	}

	private static void add(Map<String, ShortcutAction> map, String id, ShortcutScope scope,
			String categoryKey, String labelKey, String defaultBinding,
			boolean commitFocus, boolean allowInInput, boolean customizable) {
		map.put(id, ShortcutAction.builder(id, scope)
				.category(categoryKey)
				.label(labelKey)
				.defaultBinding(defaultBinding)
				.commitFocus(commitFocus)
				.allowInInput(allowInInput)
				.customizable(customizable)
				.build());
	}

	/**
	 * Build the full action ID for a custom Window {@link MToolBarButton}.
	 * @param componentName AD_ToolBarButton.ComponentName
	 * @return canonical action ID
	 */
	public static String customToolbarActionId(String componentName) {
		return WINDOW_TOOLBAR_CUSTOM_PREFIX + componentName;
	}

	/**
	 * Build the full action ID for a custom Detail {@link MToolBarButton}.
	 * @param componentName AD_ToolBarButton.ComponentName
	 * @return canonical action ID
	 */
	public static String customDetailToolbarActionId(String componentName) {
		return WINDOW_DETAIL_CUSTOM_PREFIX + componentName;
	}

	/**
	 * @param componentName AD_ToolBarButton.ComponentName
	 * @return built-in Window toolbar action ID if standard, or null
	 */
	public static String getStandardWindowActionId(String componentName) {
		return componentName != null ? STANDARD_WINDOW_BUTTON_ACTIONS.get(componentName) : null;
	}

	/**
	 * @param componentName AD_ToolBarButton.ComponentName
	 * @return built-in Detail toolbar action ID if standard, or null
	 */
	public static String getStandardDetailActionId(String componentName) {
		return componentName != null ? STANDARD_DETAIL_BUTTON_ACTIONS.get(componentName) : null;
	}

	/**
	 * @return all built-in core actions
	 */
	public static Collection<ShortcutAction> getCoreActions() {
		return CORE_ACTIONS.values();
	}

	/**
	 * Resolve all active actions: built-in core actions, {@link MToolBarButton} entries (Window and Detail),
	 * and OSGi {@link IShortcutProvider} extensions.
	 * @return ordered map of {@code actionId -> ShortcutAction}
	 */
	public static Map<String, ShortcutAction> getAllActions() {
		Map<String, ShortcutAction> map = new LinkedHashMap<>(CORE_ACTIONS);

		// Add Window ("W") and Detail ("D") toolbar buttons from AD_ToolBarButton
		loadToolbarButtonShortcuts(map, "W", CAT_WINDOW_TOOLBAR, STANDARD_WINDOW_BUTTON_ACTIONS, false);
		loadToolbarButtonShortcuts(map, "D", CAT_DETAIL_PANE, STANDARD_DETAIL_BUTTON_ACTIONS, true);

		// Merge OSGi IShortcutProvider services
		try {
			List<IShortcutProvider> providers = Service.locator().list(IShortcutProvider.class).getServices();
			if (providers != null) {
				List<ShortcutAction> pluginActions = new ArrayList<>();
				for (IShortcutProvider provider : providers) {
					List<ShortcutAction> provided = provider.getShortcuts();
					if (provided != null) {
						pluginActions.addAll(provided);
					}
				}
				for (ShortcutAction action : pluginActions) {
					if (action != null && !map.containsKey(action.getActionId())) {
						map.put(action.getActionId(), action);
					}
				}
			}
		} catch (Exception e) {
			log.log(Level.WARNING, "Failed to load IShortcutProvider extensions", e);
		}

		return map;
	}

	private static void loadToolbarButtonShortcuts(Map<String, ShortcutAction> map, String actionType,
			String categoryKey, Map<String, String> standardActionMap, boolean isDetail) {
		try {
			MToolBarButton[] buttons = MToolBarButton.getToolbarButtons(actionType, null);
			if (buttons == null)
				return;
			for (MToolBarButton btn : buttons) {
				if (!btn.isActive() || Util.isEmpty(btn.getComponentName(), true))
					continue;
				String compName = btn.getComponentName();
				String defaultKey = !Util.isEmpty(btn.getShortcutKey(), true)
						? ShortcutKeyUtil.normalizeOrEmpty(btn.getShortcutKey())
						: "";
				if (btn.isCustomization()) {
					String id = isDetail ? customDetailToolbarActionId(compName) : customToolbarActionId(compName);
					String label = !Util.isEmpty(btn.getName(), true) ? btn.getName() : compName;
					map.putIfAbsent(id, ShortcutAction.builder(id, ShortcutScope.WINDOW)
							.category(categoryKey)
							.label(compName)
							.labelFallback(label)
							.defaultBinding(defaultKey)
							.commitFocus(true)
							.customizable(true)
							.build());
				} else if (!defaultKey.isEmpty()) {
					String standardId = standardActionMap.get(compName);
					if (standardId != null && map.containsKey(standardId)) {
						ShortcutAction existing = map.get(standardId);
						map.put(standardId, ShortcutAction.builder(existing.getActionId(), existing.getScope())
								.category(existing.getCategoryKey())
								.label(existing.getLabelKey())
								.labelFallback(existing.getLabelFallback())
								.defaultBinding(defaultKey)
								.commitFocus(existing.isCommitFocus())
								.allowInInput(existing.isAllowInInput())
								.customizable(existing.isCustomizable())
								.build());
					} else {
						String id = isDetail ? customDetailToolbarActionId(compName) : customToolbarActionId(compName);
						String label = !Util.isEmpty(btn.getName(), true) ? btn.getName() : compName;
						map.putIfAbsent(id, ShortcutAction.builder(id, ShortcutScope.WINDOW)
								.category(categoryKey)
								.label(compName)
								.labelFallback(label)
								.defaultBinding(defaultKey)
								.commitFocus(true)
								.customizable(true)
								.build());
					}
				}
			}
		} catch (Exception e) {
			log.log(Level.WARNING, "Failed to load toolbar button shortcuts for action=" + actionType, e);
		}
	}
}

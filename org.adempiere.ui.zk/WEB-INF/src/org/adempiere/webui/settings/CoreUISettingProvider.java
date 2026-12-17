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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.adempiere.webui.settings.UISettingDescriptor.ReloadBehavior;
import org.adempiere.webui.settings.UISettingDescriptor.ValueType;
import org.adempiere.webui.theme.ITheme;
import org.compiere.model.MSysConfig;
import org.compiere.util.ValueNamePair;
import org.osgi.service.component.annotations.Component;

/**
 * Core {@link IUISettingProvider} registering the built-in UI Settings categories
 * and curated UI-related {@code AD_SysConfig} descriptors.
 */
@Component(immediate = true, service = IUISettingProvider.class)
public class CoreUISettingProvider implements IUISettingProvider {

	private static final List<UISettingCategory> CATEGORIES;
	private static final List<UISettingDescriptor> SETTINGS;

	static {
		List<UISettingCategory> cats = new ArrayList<>();
		cats.add(new UISettingCategory(
				UISettingCategory.ID_PERSONAL, "PersonalPreferences", "Personal Preferences",
				"z-icon-user", 10, false));
		cats.add(new UISettingCategory(
				UISettingCategory.ID_DASHBOARD, "DashboardGadgets", "Dashboard & Gadgets",
				"z-icon-th-large", 20, false));
		cats.add(new UISettingCategory(
				UISettingCategory.ID_MY_CUSTOMIZATIONS, "MyCustomizations", "My Customizations",
				"z-icon-sliders", 30, false));
		cats.add(new UISettingCategory(
				UISettingCategory.ID_APPEARANCE, "AppearanceAndTheme", "Appearance & Theme",
				"z-icon-paint-brush", 40, true));
		cats.add(new UISettingCategory(
				UISettingCategory.ID_DESKTOP, "DesktopAndNavigation", "Desktop & Navigation",
				"z-icon-desktop", 50, true));
		cats.add(new UISettingCategory(
				UISettingCategory.ID_WINDOWS_GRIDS, "WindowsGridsForms", "Windows, Grids & Forms",
				"z-icon-columns", 60, true));
		cats.add(new UISettingCategory(
				UISettingCategory.ID_ADMIN_CUSTOMIZATIONS, "WindowAndUICustomizations", "Window & UI Customizations",
				"z-icon-wrench", 70, true));
		CATEGORIES = Collections.unmodifiableList(cats);

		List<ValueNamePair> reportOutputChoices = List.of(
				new ValueNamePair("PDF", "PDF"),
				new ValueNamePair("HTML", "HTML"),
				new ValueNamePair("XLS", "XLS"),
				new ValueNamePair("XLSX", "XLSX"),
				new ValueNamePair("CSV", "CSV"));
		List<ValueNamePair> jasperReportOutputChoices = List.of(
				new ValueNamePair("PDF", "PDF"),
				new ValueNamePair("HTML", "HTML"),
				new ValueNamePair("XLS", "XLS"),
				new ValueNamePair("XLSX", "XLSX"),
				new ValueNamePair("CSV", "CSV"),
				new ValueNamePair("SSV", "SSV"));

		List<UISettingDescriptor> list = new ArrayList<>();
		int seq = 10;

		// --- Appearance & Theme ---
		list.add(UISettingDescriptor.builder(MSysConfig.ZK_THEME, UISettingCategory.ID_APPEARANCE, ValueType.EDITABLE_CHOICE)
				.group("UISettings_ThemeAndVisuals", "Theme & Visuals")
				.label("Web UI Theme")
				.description("Active ZK theme name (e.g. iceblue_c or default, or a custom theme plugin name).")
				.choice("iceblue_c", "IceBlue Compact (iceblue_c)")
				.choice("default", "Breeze Default (default)")
				.defaultValue(ITheme.ZK_THEME_DEFAULT)
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_THEME_USE_FONT_ICON_FOR_IMAGE, UISettingCategory.ID_APPEARANCE, ValueType.BOOLEAN)
				.group("UISettings_ThemeAndVisuals", "Theme & Visuals")
				.label("Use Font Icons")
				.description("Render FontAwesome vector icons instead of PNG image icons in toolbars and buttons.")
				.defaultValue("Y")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_BUTTON_STYLE, UISettingCategory.ID_APPEARANCE, ValueType.CHOICE)
				.group("UISettings_ThemeAndVisuals", "Theme & Visuals")
				.label("Dialog Button Style")
				.description("Display icons, text labels, or both on standard action buttons.")
				.choice("I", "Icon Only (I)")
				.choice("T", "Text Only (T)")
				.choice("IT", "Icon & Text (IT)")
				.defaultValue("I")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_DESKTOP_HEADER_BACKGROUND_COLOR, UISettingCategory.ID_APPEARANCE, ValueType.COLOR)
				.group("UISettings_ThemeAndVisuals", "Theme & Visuals")
				.label("Desktop Header Background Color")
				.description("Custom CSS color for the top desktop header bar (leave blank for theme default).")
				.defaultValue("")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_DESKTOP_HEADER_MESSAGE_VALUE, UISettingCategory.ID_APPEARANCE, ValueType.STRING)
				.group("UISettings_BrandingAndHeader", "Branding & Header")
				.label("Desktop Header Message")
				.description("Optional banner text or AD_Message key shown in the desktop header (e.g. environment indicator).")
				.defaultValue("")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_BROWSER_TITLE, UISettingCategory.ID_APPEARANCE, ValueType.STRING)
				.group("UISettings_BrandingAndHeader", "Branding & Header")
				.label("Browser Tab Title")
				.description("Title text displayed in the web browser tab.")
				.defaultValue("iDempiere")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_BROWSER_ICON, UISettingCategory.ID_APPEARANCE, ValueType.STRING)
				.group("UISettings_BrandingAndHeader", "Branding & Header")
				.label("Browser Favicon URL")
				.description("Custom URL or resource path for the browser tab icon.")
				.defaultValue("")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_LOGO_LARGE, UISettingCategory.ID_APPEARANCE, ValueType.STRING)
				.group("UISettings_BrandingAndHeader", "Branding & Header")
				.label("Login Logo URL (Large)")
				.description("Custom logo image URL shown on the login screen.")
				.defaultValue("")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_LOGO_SMALL, UISettingCategory.ID_APPEARANCE, ValueType.STRING)
				.group("UISettings_BrandingAndHeader", "Branding & Header")
				.label("Header Logo URL (Small)")
				.description("Custom logo image URL shown in the desktop header bar.")
				.defaultValue("")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.WEBUI_LOGOURL, UISettingCategory.ID_APPEARANCE, ValueType.STRING)
				.group("UISettings_BrandingAndHeader", "Branding & Header")
				.label("Fallback Web UI Logo URL")
				.description("Fallback header logo URL used when ZK_LOGO_SMALL is not configured.")
				.defaultValue("")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.APPLICATION_LOGIN_LEFT_PANEL_SHOWN, UISettingCategory.ID_APPEARANCE, ValueType.BOOLEAN)
				.group("UISettings_BrandingAndHeader", "Branding & Header")
				.label("Show Login Left Panel")
				.description("Display the branding/information panel on the left side of the login page.")
				.defaultValue("Y")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_USER_INITIALS_LENGTH, UISettingCategory.ID_APPEARANCE, ValueType.INTEGER)
				.group("UISettings_BrandingAndHeader", "Branding & Header")
				.label("User Avatar Initials Length")
				.description("Length of user initials in the user avatar button (1 or 2).")
				.defaultValue("2")
				.range(1, 2)
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		// --- Desktop & Navigation ---
		list.add(UISettingDescriptor.builder(MSysConfig.ZK_DESKTOP_SHOW_HOME_BUTTON, UISettingCategory.ID_DESKTOP, ValueType.BOOLEAN)
				.group("UISettings_TabsAndHeader", "Tabs & Header")
				.label("Show Home Button")
				.description("Display the Home button on the desktop tab bar.")
				.defaultValue("Y")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_DESKTOP_SHOW_TAB_LIST_BUTTON, UISettingCategory.ID_DESKTOP, ValueType.BOOLEAN)
				.group("UISettings_TabsAndHeader", "Tabs & Header")
				.label("Show Open Tabs Dropdown Button")
				.description("Display the quick tab-switcher dropdown button on the desktop tab bar.")
				.defaultValue("Y")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_DESKTOP_TAB_AUTO_SHRINK_TO_FIT, UISettingCategory.ID_DESKTOP, ValueType.BOOLEAN)
				.group("UISettings_TabsAndHeader", "Tabs & Header")
				.label("Auto-Shrink Desktop Tabs")
				.description("Automatically shrink open desktop tab widths to fit without horizontal scrolling.")
				.defaultValue("N")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_DESKTOP_TAB_MAX_TITLE_LENGTH, UISettingCategory.ID_DESKTOP, ValueType.INTEGER)
				.group("UISettings_TabsAndHeader", "Tabs & Header")
				.label("Max Desktop Tab Title Length")
				.description("Maximum number of characters shown before truncating a desktop tab title.")
				.defaultValue("30")
				.range(10, 120)
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_FLAT_VIEW_MENU_TREE, UISettingCategory.ID_DESKTOP, ValueType.BOOLEAN)
				.group("UISettings_MenuAndShortcuts", "Menu & Shortcuts")
				.label("Flat View Menu Tree")
				.description("Display the application menu tree in a flattened list view.")
				.defaultValue("N")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.USE_ESC_FOR_TAB_CLOSING, UISettingCategory.ID_DESKTOP, ValueType.BOOLEAN)
				.group("UISettings_MenuAndShortcuts", "Menu & Shortcuts")
				.label("Close Active Tab with ESC Key")
				.description("Allow pressing the Escape key to close the active desktop tab.")
				.defaultValue("N")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.RecentItems_MaxSaved, UISettingCategory.ID_DESKTOP, ValueType.INTEGER)
				.group("UISettings_RecentItems", "Recent Items")
				.label("Max Saved Recent Items")
				.description("Maximum number of recently visited records stored per user.")
				.defaultValue("50")
				.range(0, 500)
				.reload(ReloadBehavior.IMMEDIATE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.RecentItems_MaxShown, UISettingCategory.ID_DESKTOP, ValueType.INTEGER)
				.group("UISettings_RecentItems", "Recent Items")
				.label("Max Shown Recent Items")
				.description("Maximum number of recent items displayed in the Recent Items gadget.")
				.defaultValue("10")
				.range(0, 100)
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		// --- Dashboard (Admin SysConfigs shown under Dashboard category) ---
		list.add(UISettingDescriptor.builder(MSysConfig.DASHBOARD_LAYOUT_ORIENTATION, UISettingCategory.ID_DASHBOARD, ValueType.CHOICE)
				.group("UISettings_DashboardLayoutRefresh", "Dashboard Layout & Refresh")
				.label("Dashboard Layout Orientation")
				.description("Arrange dashboard gadgets primarily in columns or in rows.")
				.choice("C", "Columns (C)")
				.choice("R", "Rows (R)")
				.defaultValue("R")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_DASHBOARD_REFRESH_INTERVAL, UISettingCategory.ID_DASHBOARD, ValueType.INTEGER)
				.group("UISettings_DashboardLayoutRefresh", "Dashboard Layout & Refresh")
				.label("Dashboard Refresh Interval (ms)")
				.description("Milliseconds to wait before running dashboard refresh in the ZK Web UI.")
				.defaultValue("60000")
				.range(1000, 86400000)
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_DASHBOARD_PERFORMANCE_REFRESH_INTERVAL, UISettingCategory.ID_DASHBOARD, ValueType.INTEGER)
				.group("UISettings_DashboardLayoutRefresh", "Dashboard Layout & Refresh")
				.label("Performance Indicator Refresh Interval (ms)")
				.description("Automatic refresh interval for performance indicator gadgets in milliseconds.")
				.defaultValue("1800000")
				.range(0, 86400000)
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_DASHBOARD_CALENDAR_REQUEST_DISPLAY_MODE, UISettingCategory.ID_DASHBOARD, ValueType.MULTI_CHOICE)
				.group("UISettings_DashboardLayoutRefresh", "Dashboard Layout & Refresh")
				.label("Calendar Request Display Mode")
				.description("Select which requests appear on the Calendar gadget (combination of C, S, and U).")
				.choice("C", "Created By (C)")
				.choice("S", "Sales Rep (S)")
				.choice("U", "User/Contact (U)")
				.multiChoiceDelimiter("")
				.validator(val -> val.isEmpty() ? "At least one Calendar Request Display Mode (C, S, or U) must be selected." : null)
				.defaultValue("CSU")
				.reload(ReloadBehavior.RELOAD_PAGE)
				.sequence(seq += 10).build());

		// --- Windows, Grids & Forms ---
		list.add(UISettingDescriptor.builder(MSysConfig.ZK_FIELD_LABEL_ABOVE_INPUT, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("UISettings_FormsAndEditing", "Forms & Editing")
				.label("Place Field Labels Above Inputs")
				.description("Render form field labels above their input controls instead of to the left.")
				.defaultValue("N")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_AUTO_SAVE_CHANGES, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("UISettings_FormsAndEditing", "Forms & Editing")
				.label("Auto-Save Unsaved Changes")
				.description("Automatically save dirty record changes when leaving a field or switching records.")
				.defaultValue("N")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_AUTO_SAVE_TABS_EXCLUDED, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.STRING)
				.group("UISettings_FormsAndEditing", "Forms & Editing")
				.label("Auto-Save Excluded Tabs")
				.description("Comma-separated list of tabs (AD_Tab_ID or AD_Tab_UU) excluded from auto-save.")
				.defaultValue("344,402")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_TOOLBAR_SHOW_MORE_VERTICAL, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("UISettings_FormsAndEditing", "Forms & Editing")
				.label("Vertical Toolbar Overflow Popup")
				.description("Display overflow window toolbar actions vertically in the More popup.")
				.defaultValue("Y")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_DECIMALBOX_PROCESS_DOTKEYPAD, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("UISettings_FormsAndEditing", "Forms & Editing")
				.label("Map Numpad Dot to Locale Decimal")
				.description("Convert numeric keypad dot presses to the user locale's decimal separator in numeric fields.")
				.defaultValue("Y")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_ERROR_MSG_LIFETIME_MILLISECONDS, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.INTEGER)
				.group("UISettings_FormsAndEditing", "Forms & Editing")
				.label("Error Notification Lifetime (ms)")
				.description("Lifetime in milliseconds for popup error messages on windows (0 keeps the popup open until manually closed).")
				.defaultValue("3500")
				.range(0, 120000)
				.reload(ReloadBehavior.IMMEDIATE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_GRID_AFTER_FIND, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("UISettings_GridViewAndPaging", "Grid View & Paging")
				.label("Switch to Grid View After Find")
				.description("Default behavior to switch to grid mode after executing a Find search (when user preference is Default).")
				.defaultValue("N")
				.reload(ReloadBehavior.IMMEDIATE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_GRID_AUTO_HIDE_EMPTY_COLUMNS, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("UISettings_GridViewAndPaging", "Grid View & Paging")
				.label("Auto-Hide Empty Grid Columns")
				.description("Automatically hide grid columns that contain no values on the current page.")
				.defaultValue("N")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_GRID_EDIT_MODELESS, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("UISettings_GridViewAndPaging", "Grid View & Paging")
				.label("Modeless Grid Editing")
				.description("Allow editing cells directly in grid view without switching to form view.")
				.defaultValue("N")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_GRID_VIEW_USE_DEFER_RENDERING, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("UISettings_GridViewAndPaging", "Grid View & Paging")
				.label("Defer Grid View Rendering")
				.description("Defer rendering off-screen grid rows to improve window load performance.")
				.defaultValue("N")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_PAGING_SIZE, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.INTEGER)
				.group("UISettings_GridViewAndPaging", "Grid View & Paging")
				.label("Grid Page Size")
				.description("Number of rows displayed per page in main window grid views.")
				.defaultValue("25")
				.range(10, 5000)
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_PAGING_DETAIL_SIZE, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.STRING)
				.group("UISettings_GridViewAndPaging", "Grid View & Paging")
				.label("Detail Tab Grid Page Size")
				.description("Default paging size for embedded detail tab grids. Specify a positive integer or a semicolon-separated list with per-tab overrides as [AD_Tab_ID|AD_Tab_UU|AD_TableName]:[size] (e.g. 10;C_OrderLine:25).")
				.pattern("^([1-9]\\d*|[^:;\\s]+:[1-9]\\d*)(;([1-9]\\d*|[^:;\\s]+:[1-9]\\d*))*$",
						"Expected a positive integer or semicolon-separated entries of [AD_Tab_ID|AD_Tab_UU|AD_TableName]:[size].")
				.defaultValue("10")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.QUICKFORM_PAGE_SIZE, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.INTEGER)
				.group("UISettings_GridViewAndPaging", "Grid View & Paging")
				.label("Quick Entry Form Page Size")
				.description("Number of rows per page in Quick Form grids.")
				.defaultValue("25")
				.range(5, 500)
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.MAX_TEXT_LENGTH_ON_GRID_VIEW, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.INTEGER)
				.group("UISettings_GridViewAndPaging", "Grid View & Paging")
				.label("Max Text Length in Grid Cells")
				.description("Maximum character length rendered per cell in grid view before truncating.")
				.defaultValue("60")
				.range(10, 2000)
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_INFO_AUTO_COLLAPSED_PARAMETER_PANEL, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("AD_InfoWindow_ID", "Info Window")
				.label("Auto-Collapse Info Parameter Panel")
				.description("Automatically collapse the search criteria panel in Info Windows after querying.")
				.defaultValue("N")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_INFO_AUTO_HIDE_EMPTY_COLUMNS, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("AD_InfoWindow_ID", "Info Window")
				.label("Auto-Hide Empty Info Columns")
				.description("Automatically hide columns with no data in Info Window results.")
				.defaultValue("N")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_SEARCH_AUTO_COMPLETE_MAX_ROWS, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.INTEGER)
				.group("AD_InfoWindow_ID", "Info Window")
				.label("Search Autocomplete Max Rows")
				.description("Maximum number of rows to retrieve and display for a search field's autocomplete list.")
				.defaultValue("500")
				.range(5, 5000)
				.reload(ReloadBehavior.IMMEDIATE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_SEARCH_AUTO_COMPLETE_TIMEOUT, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.INTEGER)
				.group("AD_InfoWindow_ID", "Info Window")
				.label("Search Autocomplete Timeout (seconds)")
				.description("Maximum time in seconds to retrieve and display a search field's autocomplete list.")
				.defaultValue("1")
				.range(1, 60)
				.reload(ReloadBehavior.IMMEDIATE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_FIELD_MOBILE_LABEL_ABOVE_INPUT, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("UISettings_MobileUI", "Mobile UI")
				.label("Mobile: Labels Above Inputs")
				.description("Place form field labels above input fields on mobile screens.")
				.defaultValue("N")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_GRID_MOBILE_EDITABLE, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("UISettings_MobileUI", "Mobile UI")
				.label("Mobile: Editable Grid View")
				.description("Allow inline editing in grid view on mobile devices.")
				.defaultValue("N")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_GRID_MOBILE_AUTO_HIDE_EMPTY_COLUMNS, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("UISettings_MobileUI", "Mobile UI")
				.label("Mobile: Auto-Hide Empty Columns")
				.description("Automatically hide empty grid columns on mobile screens.")
				.defaultValue("Y")
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_GRID_MOBILE_MAX_COLUMNS, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.INTEGER)
				.group("UISettings_MobileUI", "Mobile UI")
				.label("Mobile: Max Grid Columns")
				.description("Maximum number of columns displayed in grid view on mobile devices.")
				.defaultValue("10")
				.range(1, 20)
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_MOBILE_PAGING_SIZE, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.INTEGER)
				.group("UISettings_MobileUI", "Mobile UI")
				.label("Mobile: Grid Page Size")
				.description("Number of rows per page in grid views on mobile devices.")
				.defaultValue("20")
				.range(5, 200)
				.reload(ReloadBehavior.REOPEN_WINDOW)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_REPORT_FORM_OUTPUT_TYPE, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.CHOICE)
				.group("Reports", "Reports")
				.label("Default Form Report Output")
				.description("Default output format when printing document/form reports.")
				.choices(reportOutputChoices)
				.defaultValue("PDF")
				.reload(ReloadBehavior.IMMEDIATE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_REPORT_TABLE_OUTPUT_TYPE, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.CHOICE)
				.group("Reports", "Reports")
				.label("Default Table Report Output")
				.description("Default output format when running tabular reports.")
				.choices(reportOutputChoices)
				.defaultValue("HTML")
				.reload(ReloadBehavior.IMMEDIATE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_REPORT_JASPER_OUTPUT_TYPE, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.CHOICE)
				.group("Reports", "Reports")
				.label("Default Jasper Report Output")
				.description("Default output format for JasperReports.")
				.choices(jasperReportOutputChoices)
				.defaultValue("PDF")
				.reload(ReloadBehavior.IMMEDIATE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_REPORT_TABLE_OPEN_IN_NEW_TAB, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("Reports", "Reports")
				.label("Open Table Reports in New Tab")
				.description("Open HTML table reports in a new desktop tab instead of replacing the current view.")
				.defaultValue("N")
				.reload(ReloadBehavior.IMMEDIATE)
				.sequence(seq += 10).build());

		list.add(UISettingDescriptor.builder(MSysConfig.ZK_USE_PDF_JS_VIEWER, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
				.group("Reports", "Reports")
				.label("Use Built-In PDF.js Viewer")
				.description("Preview PDF documents and reports using the bundled PDF.js viewer instead of the browser's native plugin.")
				.defaultValue("Y")
				.reload(ReloadBehavior.IMMEDIATE)
				.sequence(seq += 10).build());

		SETTINGS = Collections.unmodifiableList(list);
	}

	@Override
	public List<UISettingCategory> getCategories() {
		return CATEGORIES;
	}

	@Override
	public List<UISettingDescriptor> getSysConfigSettings() {
		return SETTINGS;
	}
}

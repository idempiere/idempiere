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

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;

import org.adempiere.webui.ClientInfo;
import org.adempiere.webui.LayoutUtils;
import org.adempiere.webui.adwindow.ADWindow;
import org.adempiere.webui.adwindow.ADWindowContent;
import org.adempiere.webui.adwindow.IADTabbox;
import org.adempiere.webui.adwindow.IADTabpanel;
import org.adempiere.webui.apps.AEnv;
import org.adempiere.webui.apps.AbstractProcessDialog;
import org.adempiere.webui.component.Button;
import org.adempiere.webui.component.Checkbox;
import org.adempiere.webui.component.Combobox;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.ListItem;
import org.adempiere.webui.component.Listbox;
import org.adempiere.webui.component.Tab.DecorateInfo;
import org.adempiere.webui.component.Textbox;
import org.adempiere.webui.component.ToolBarButton;
import org.adempiere.webui.component.Window;
import org.adempiere.webui.panel.ADForm;
import org.adempiere.webui.panel.InfoPanel;
import org.adempiere.webui.session.SessionManager;
import org.adempiere.webui.settings.SysConfigSettingService.SysConfigResolution;
import org.adempiere.webui.settings.SysConfigSettingService.ValueSource;
import org.adempiere.webui.settings.UISettingDescriptor.ReloadBehavior;
import org.adempiere.webui.settings.UISettingDescriptor.ValueType;
import org.adempiere.webui.settings.UserCustomizationService.AdminHubItem;
import org.adempiere.webui.settings.UserCustomizationService.DashboardGadgetItem;
import org.adempiere.webui.settings.UserCustomizationService.ListboxCustomizationItem;
import org.adempiere.webui.settings.UserCustomizationService.TabCustomizationItem;
import org.adempiere.webui.settings.UserCustomizationService.ValuePreferenceItem;
import org.adempiere.webui.util.Icon;
import org.adempiere.webui.util.ZKUpdateUtil;
import org.adempiere.webui.window.Dialog;
import org.adempiere.webui.window.WGadgets;
import org.compiere.model.GridTab;
import org.compiere.model.MForm;
import org.compiere.model.MInfoWindow;
import org.compiere.model.MMenu;
import org.compiere.model.MProcess;
import org.compiere.model.MQuery;
import org.compiere.model.MRole;
import org.compiere.model.MSysConfig;
import org.compiere.model.MTab;
import org.compiere.model.MTable;
import org.compiere.model.MToolBarButtonRestrict;
import org.compiere.model.MUserDefForm;
import org.compiere.model.MUserDefInfo;
import org.compiere.model.MUserDefProc;
import org.compiere.model.MUserDefWin;
import org.compiere.model.MUserPreference;
import org.compiere.model.MWindow;
import org.compiere.model.Query;
import org.compiere.model.SystemIDs;
import org.compiere.model.X_AD_UserPreference;
import org.idempiere.db.util.SQLFragment;
import org.compiere.util.CLogger;
import org.compiere.util.Env;
import org.compiere.util.KeyNamePair;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.compiere.util.ValueNamePair;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Desktop;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.event.InputEvent;
import org.zkoss.zk.ui.sys.ComponentCtrl;
import org.zkoss.zul.Comboitem;
import org.zkoss.zul.Div;
import org.zkoss.zul.Intbox;
import org.zkoss.zul.Listitem;
import org.zkoss.zul.Span;
import org.zkoss.zul.Tabpanel;
import org.zkoss.zul.Toolbarbutton;

/**
 * Unified, role-aware UI Settings and Customization Center displayed as an embedded desktop tab.
 */
public class WUISettingsWindow extends Window {

	private static final long serialVersionUID = 1L;
	private static final CLogger log = CLogger.getCLogger(WUISettingsWindow.class);
	private static final String DESKTOP_ATTR_KEY = "org.adempiere.webui.settings.WUISettingsWindow";

	/**
	 * Type of active UI component captured when the user opens UI Settings.
	 * Note that reports use {@link #PROCESS} and are distinguished by {@link ActiveWindowContext#isReport()}.
	 */
	public enum ActiveTargetType {
		/** Application Dictionary window ({@code AD_Window}). */
		WINDOW,
		/** Info Window ({@code AD_InfoWindow}). */
		INFO_WINDOW,
		/** Process or Report ({@code AD_Process}); reports are distinguished by {@link ActiveWindowContext#isReport()}. */
		PROCESS,
		/** Custom Form ({@code AD_Form}). */
		FORM
	}

	/**
	 * Snapshot of the active window, info window, process/report dialog, or form
	 * when the user opened UI Settings.
	 * Reports use {@link ActiveTargetType#PROCESS} and are distinguished by {@link #isReport()}.
	 */
	public static final class ActiveWindowContext {
		private final ActiveTargetType targetType;
		private final int targetId;
		private final String windowTitle;
		private final int activeTabId;
		private final String activeTabName;
		private final boolean report;

		/**
		 * Create a snapshot for an active {@code AD_Window} and tab.
		 * @param adWindowId {@code AD_Window_ID}
		 * @param windowTitle display title of the window
		 * @param activeTabId active {@code AD_Tab_ID}, or {@code 0} if none
		 * @param activeTabName display name of the active tab, or {@code null}
		 */
		public ActiveWindowContext(int adWindowId, String windowTitle, int activeTabId, String activeTabName) {
			this(ActiveTargetType.WINDOW, adWindowId, windowTitle, activeTabId, activeTabName, false);
		}

		/**
		 * Create a snapshot for an active UI component of the given target type.
		 * Reports should pass {@link ActiveTargetType#PROCESS} with {@code report = true}.
		 * @param targetType target type (defaults to {@link ActiveTargetType#WINDOW} if {@code null})
		 * @param targetId record ID of the target ({@code AD_Window_ID}, {@code AD_InfoWindow_ID}, {@code AD_Process_ID}, or {@code AD_Form_ID})
		 * @param title display title of the active component
		 * @param activeTabId active {@code AD_Tab_ID} for windows, or {@code 0} for other target types
		 * @param activeTabName display name of the active tab for windows, or {@code null}
		 * @param report {@code true} if this {@link ActiveTargetType#PROCESS} target is a report
		 */
		public ActiveWindowContext(ActiveTargetType targetType, int targetId, String title,
				int activeTabId, String activeTabName, boolean report) {
			this.targetType = targetType != null ? targetType : ActiveTargetType.WINDOW;
			this.targetId = targetId;
			this.windowTitle = title;
			this.activeTabId = activeTabId;
			this.activeTabName = activeTabName;
			this.report = report;
		}

		/**
		 * Get the captured target type. Reports return {@link ActiveTargetType#PROCESS}
		 * and are distinguished by {@link #isReport()}.
		 * @return target type (never {@code null})
		 */
		public ActiveTargetType getTargetType() {
			return targetType;
		}

		/**
		 * Get the dictionary record ID corresponding to {@link #getTargetType()}.
		 * @return target ID ({@code AD_Window_ID}, {@code AD_InfoWindow_ID}, {@code AD_Process_ID}, or {@code AD_Form_ID})
		 */
		public int getTargetId() {
			return targetId;
		}

		/**
		 * Get the {@code AD_Window_ID} of the captured window.
		 * @return {@code AD_Window_ID} when {@link #getTargetType()} is {@link ActiveTargetType#WINDOW}, or {@code 0} for any other target type
		 */
		public int getAD_Window_ID() {
			return targetType == ActiveTargetType.WINDOW ? targetId : 0;
		}

		/**
		 * Get the {@code AD_InfoWindow_ID} of the captured info window.
		 * @return {@code AD_InfoWindow_ID} when {@link #getTargetType()} is {@link ActiveTargetType#INFO_WINDOW}, or {@code 0} for any other target type
		 */
		public int getAD_InfoWindow_ID() {
			return targetType == ActiveTargetType.INFO_WINDOW ? targetId : 0;
		}

		/**
		 * Get the {@code AD_Process_ID} of the captured process or report.
		 * @return {@code AD_Process_ID} when {@link #getTargetType()} is {@link ActiveTargetType#PROCESS}, or {@code 0} for any other target type
		 */
		public int getAD_Process_ID() {
			return targetType == ActiveTargetType.PROCESS ? targetId : 0;
		}

		/**
		 * Get the {@code AD_Form_ID} of the captured custom form.
		 * @return {@code AD_Form_ID} when {@link #getTargetType()} is {@link ActiveTargetType#FORM}, or {@code 0} for any other target type
		 */
		public int getAD_Form_ID() {
			return targetType == ActiveTargetType.FORM ? targetId : 0;
		}

		/**
		 * Get the display title of the captured component.
		 * @return component title, or {@code null}
		 */
		public String getWindowTitle() {
			return windowTitle;
		}

		/**
		 * Get the active {@code AD_Tab_ID} for a window snapshot.
		 * @return active {@code AD_Tab_ID}, or {@code 0} if not applicable
		 */
		public int getActiveTabId() {
			return activeTabId;
		}

		/**
		 * Get the display name of the active tab for a window snapshot.
		 * @return active tab name, or {@code null} if not applicable
		 */
		public String getActiveTabName() {
			return activeTabName;
		}

		/**
		 * Whether this snapshot represents a report rather than a regular process.
		 * Reports use {@link ActiveTargetType#PROCESS} with this flag set to {@code true}.
		 * @return {@code true} if the captured process target is a report
		 */
		public boolean isReport() {
			return report;
		}

		/**
		 * Capture context from an active desktop component (Window, Info Window,
		 * Process/Report Dialog, or Form), or return null if unsupported.
		 * @param activeComp active component from {@code IDesktop.getActiveWindow()}
		 * @return snapshot or null
		 */
		public static ActiveWindowContext from(Component activeComp) {
			if (activeComp == null || activeComp instanceof WUISettingsWindow)
				return null;

			ADWindow adWin = ADWindow.findADWindow(activeComp);
			if (adWin != null)
				return from(adWin);

			if (activeComp instanceof InfoPanel infoPanel) {
				int infoWindowId = infoPanel.getAD_InfoWindow_ID();
				if (infoWindowId > 0) {
					MInfoWindow infoWin = MInfoWindow.get(infoWindowId, null);
					String title = infoWin != null ? infoWin.get_Translation(MInfoWindow.COLUMNNAME_Name) : null;
					if (Util.isEmpty(title, true))
						title = infoWin != null ? infoWin.getName() : infoPanel.getTitle();
					if (Util.isEmpty(title, true))
						title = getText(Env.getCtx(), "UISettings_FallbackInfoWindowTitle", "Info Window #{0}", String.valueOf(infoWindowId));
					return new ActiveWindowContext(ActiveTargetType.INFO_WINDOW, infoWindowId, title, 0, null, false);
				}
				return null;
			}

			if (activeComp instanceof AbstractProcessDialog procDialog) {
				int processId = procDialog.getAD_Process_ID();
				if (processId > 0) {
					MProcess proc = MProcess.get(Env.getCtx(), processId);
					boolean isReport = proc != null && proc.isReport();
					String title = procDialog.getName();
					if (Util.isEmpty(title, true) && proc != null)
						title = proc.get_Translation(MProcess.COLUMNNAME_Name);
					if (Util.isEmpty(title, true))
						title = isReport
								? getText(Env.getCtx(), "UISettings_FallbackReportTitle", "Report #{0}", String.valueOf(processId))
								: getText(Env.getCtx(), "UISettings_FallbackProcessTitle", "Process #{0}", String.valueOf(processId));
					return new ActiveWindowContext(ActiveTargetType.PROCESS, processId, title, 0, null, isReport);
				}
				return null;
			}

			if (activeComp instanceof ADForm form) {
				int formId = form.getAD_Form_ID();
				if (formId > 0) {
					String title = form.getFormName();
					if (Util.isEmpty(title, true)) {
						MForm mForm = MForm.get(Env.getCtx(), formId);
						title = mForm != null ? mForm.get_Translation(MForm.COLUMNNAME_Name) : null;
					}
					if (Util.isEmpty(title, true))
						title = getText(Env.getCtx(), "UISettings_FallbackFormTitle", "Form #{0}", String.valueOf(formId));
					return new ActiveWindowContext(ActiveTargetType.FORM, formId, title, 0, null, false);
				}
				return null;
			}

			return null;
		}

		/**
		 * Capture context from an {@link ADWindow}, or return null if not an ADWindow.
		 * @param adWindow active ADWindow or null
		 * @return snapshot or null
		 */
		public static ActiveWindowContext from(ADWindow adWindow) {
			if (adWindow == null || adWindow.getAD_Window_ID() <= 0)
				return null;
			int tabId = 0;
			String tabName = null;
			ADWindowContent content = adWindow.getADWindowContent();
			if (content != null) {
				GridTab activeTab = content.getActiveGridTab();
				if (activeTab != null) {
					tabId = activeTab.getAD_Tab_ID();
					tabName = activeTab.getName();
				}
			}
			return new ActiveWindowContext(adWindow.getAD_Window_ID(), adWindow.getTitle(), tabId, tabName);
		}
	}

	private final Properties ctx;
	private final SysConfigSettingService sysConfigService = new SysConfigSettingService();
	private final UserCustomizationService customizationService = new UserCustomizationService();

	private final boolean canEditUserPrefs;
	private final boolean canManageSysConfig;
	private final List<AdminHubItem> adminHubItems;
	private final List<UISettingCategory> visibleCategories = new ArrayList<>();
	private final Map<String, Toolbarbutton> navButtons = new LinkedHashMap<>();

	private ActiveWindowContext activeWindowContext;
	private String selectedCategoryId;
	private String searchQuery = "";
	private int targetOrgId = 0;

	private boolean reloadPageRequired = false;
	private boolean reopenWindowRequired = false;
	private final Set<String> changedReloadLabels = new LinkedHashSet<>();

	private Div rootDiv;
	private Div sidebarDiv;
	private Textbox searchBox;
	private ToolBarButton clearSearchBtn;
	private Listbox mobileCategoryCombo;
	private Div reloadBanner;
	private Label reloadBannerLabel;
	private Button reloadNowBtn;
	private Div contentBody;

	/**
	 * Open a new UI Settings tab or focus the already-open instance on the current desktop.
	 * @param activeWindowContext snapshot of the active ADWindow (may be null)
	 */
	public static void openOrFocus(ActiveWindowContext activeWindowContext) {
		Desktop desktop = Executions.getCurrent() != null ? Executions.getCurrent().getDesktop() : null;
		if (desktop != null) {
			Object existingObj = desktop.getAttribute(DESKTOP_ATTR_KEY);
			if (existingObj instanceof WUISettingsWindow existing && existing.getPage() != null) {
				existing.setActiveWindowContext(activeWindowContext);
				Component parent = existing.getParent();
				if (parent instanceof Tabpanel tabpanel && tabpanel.getLinkedTab() != null) {
					tabpanel.getLinkedTab().setSelected(true);
				}
				return;
			}
		}

		WUISettingsWindow win = new WUISettingsWindow(activeWindowContext);
		win.setTitle(getText(Env.getCtx(), "UISettings", "UI Settings"));
		win.setAttribute(Window.MODE_KEY, Window.Mode.EMBEDDED);
		win.setAttribute(Window.DECORATE_INFO, new DecorateInfo(Icon.PREFERENCE));
		if (desktop != null) {
			desktop.setAttribute(DESKTOP_ATTR_KEY, win);
		}
		SessionManager.getAppDesktop().showWindow(win);
	}

	/**
	 * @param activeWindowContext optional snapshot of the active ADWindow
	 */
	public WUISettingsWindow(ActiveWindowContext activeWindowContext) {
		super();
		this.ctx = Env.getCtx();
		this.activeWindowContext = activeWindowContext;
		this.canEditUserPrefs = customizationService.canEditUserPreferences(ctx);
		this.canManageSysConfig = sysConfigService.canManageSysConfig(ctx);
		this.adminHubItems = customizationService.listAdminHubTargets(ctx);

		buildVisibleCategories();
		if (!visibleCategories.isEmpty()) {
			selectedCategoryId = visibleCategories.get(0).getId();
		}

		initUI();
		renderCurrentView();

		if (this instanceof ComponentCtrl) {
			this.addCallback(ComponentCtrl.AFTER_PAGE_DETACHED, evt -> {
				Desktop d = getDesktop();
				if (d != null && d.getAttribute(DESKTOP_ATTR_KEY) == WUISettingsWindow.this) {
					d.removeAttribute(DESKTOP_ATTR_KEY);
				}
			});
		}
	}

	/**
	 * Update the captured active window context and refresh if currently showing the Admin Hub.
	 * @param activeWindowContext active window snapshot
	 */
	public void setActiveWindowContext(ActiveWindowContext activeWindowContext) {
		this.activeWindowContext = activeWindowContext;
		if (UISettingCategory.ID_ADMIN_CUSTOMIZATIONS.equals(selectedCategoryId) && Util.isEmpty(searchQuery, true)) {
			renderCurrentView();
		}
	}

	private void buildVisibleCategories() {
		visibleCategories.clear();
		for (UISettingCategory cat : UISettingRegistry.getCategories()) {
			if (UISettingCategory.ID_PERSONAL.equals(cat.getId())) {
				if (canEditUserPrefs)
					visibleCategories.add(cat);
			} else if (UISettingCategory.ID_DASHBOARD.equals(cat.getId())
					|| UISettingCategory.ID_MY_CUSTOMIZATIONS.equals(cat.getId())) {
				visibleCategories.add(cat);
			} else if (UISettingCategory.ID_ADMIN_CUSTOMIZATIONS.equals(cat.getId())) {
				if (!adminHubItems.isEmpty())
					visibleCategories.add(cat);
			} else if (cat.isAdminSection()) {
				if (canManageSysConfig)
					visibleCategories.add(cat);
			} else {
				visibleCategories.add(cat);
			}
		}
	}

	private void initUI() {
		setSclass("ui-settings-window");
		ZKUpdateUtil.setWidth(this, "100%");
		ZKUpdateUtil.setHeight(this, "100%");

		rootDiv = new Div();
		rootDiv.setSclass("ui-settings-root");
		if (ClientInfo.isMobile()) {
			LayoutUtils.addSclass("mobile", rootDiv);
		}
		appendChild(rootDiv);

		// --- Left Sidebar ---
		sidebarDiv = new Div();
		sidebarDiv.setSclass("ui-settings-sidebar");
		rootDiv.appendChild(sidebarDiv);

		Div sidebarHeader = new Div();
		sidebarHeader.setSclass("ui-settings-sidebar-header");
		Span titleIcon = new Span();
		titleIcon.setSclass("z-icon-sliders ui-settings-title-icon");
		sidebarHeader.appendChild(titleIcon);
		Label titleLbl = new Label(getText(ctx, "UISettings", "UI Settings"));
		titleLbl.setSclass("ui-settings-title");
		sidebarHeader.appendChild(titleLbl);
		sidebarDiv.appendChild(sidebarHeader);

		// Search box
		Div searchWrap = new Div();
		searchWrap.setSclass("ui-settings-search-wrap");
		Span searchIcon = new Span();
		searchIcon.setSclass("z-icon-search ui-settings-search-icon");
		searchWrap.appendChild(searchIcon);

		searchBox = new Textbox();
		searchBox.setSclass("ui-settings-search-input");
		searchBox.setPlaceholder(getText(ctx, "SearchSettings", "Search settings or SysConfig keys..."));
		searchBox.addEventListener(Events.ON_CHANGING, evt -> {
			if (evt instanceof InputEvent ie) {
				onSearchChanged(ie.getValue());
			}
		});
		searchBox.addEventListener(Events.ON_OK, evt -> onSearchChanged(searchBox.getValue()));
		searchWrap.appendChild(searchBox);

		clearSearchBtn = new ToolBarButton();
		clearSearchBtn.setSclass("ui-settings-search-clear");
		clearSearchBtn.setIconSclass("z-icon-times");
		clearSearchBtn.setVisible(false);
		clearSearchBtn.addEventListener(Events.ON_CLICK, evt -> {
			searchBox.setValue("");
			onSearchChanged("");
		});
		searchWrap.appendChild(clearSearchBtn);
		sidebarDiv.appendChild(searchWrap);

		// Mobile category dropdown
		if (ClientInfo.isMobile()) {
			mobileCategoryCombo = new Listbox();
			mobileCategoryCombo.setMold("select");
			mobileCategoryCombo.setSclass("ui-settings-mobile-nav");
			for (UISettingCategory cat : visibleCategories) {
				ListItem item = mobileCategoryCombo.appendItem(getCategoryLabel(cat), cat.getId());
				if (cat.getId().equals(selectedCategoryId)) {
					mobileCategoryCombo.setSelectedItem(item);
				}
			}
			mobileCategoryCombo.addEventListener(Events.ON_SELECT, evt -> {
				Listitem sel = mobileCategoryCombo.getSelectedItem();
				if (sel != null) {
					selectCategory(sel.getValue());
				}
			});
			sidebarDiv.appendChild(mobileCategoryCombo);
		} else {
			buildSidebarNavList();
		}

		// --- Right Main Area ---
		Div mainDiv = new Div();
		mainDiv.setSclass("ui-settings-main");
		rootDiv.appendChild(mainDiv);

		// Reload banner (hidden by default)
		reloadBanner = new Div();
		reloadBanner.setSclass("ui-settings-reload-banner");
		reloadBanner.setVisible(false);

		Span bannerIcon = new Span();
		bannerIcon.setSclass("z-icon-info-circle ui-settings-reload-icon");
		reloadBanner.appendChild(bannerIcon);

		reloadBannerLabel = new Label();
		reloadBannerLabel.setSclass("ui-settings-reload-text");
		reloadBanner.appendChild(reloadBannerLabel);

		Div bannerActions = new Div();
		bannerActions.setSclass("ui-settings-reload-actions");
		reloadNowBtn = new Button(getText(ctx, "ReloadPage", "Reload Page"));
		reloadNowBtn.setSclass("ui-settings-btn-primary");
		reloadNowBtn.addEventListener(Events.ON_CLICK, evt -> Executions.sendRedirect(""));
		bannerActions.appendChild(reloadNowBtn);

		ToolBarButton dismissBtn = new ToolBarButton();
		dismissBtn.setIconSclass("z-icon-times");
		dismissBtn.setSclass("ui-settings-reload-dismiss");
		dismissBtn.addEventListener(Events.ON_CLICK, evt -> {
			reloadBanner.setVisible(false);
			changedReloadLabels.clear();
			reloadPageRequired = false;
			reopenWindowRequired = false;
		});
		bannerActions.appendChild(dismissBtn);
		reloadBanner.appendChild(bannerActions);
		mainDiv.appendChild(reloadBanner);

		// Scrollable content body
		contentBody = new Div();
		contentBody.setSclass("ui-settings-content");
		mainDiv.appendChild(contentBody);
	}

	private void buildSidebarNavList() {
		Div navContainer = new Div();
		navContainer.setSclass("ui-settings-nav");
		sidebarDiv.appendChild(navContainer);

		List<UISettingCategory> personalCats = new ArrayList<>();
		List<UISettingCategory> adminCats = new ArrayList<>();
		for (UISettingCategory cat : visibleCategories) {
			if (cat.isAdminSection())
				adminCats.add(cat);
			else
				personalCats.add(cat);
		}

		if (!personalCats.isEmpty()) {
			appendNavGroup(navContainer, getText(ctx, "Personal", "Personal"), personalCats);
		}
		if (!adminCats.isEmpty()) {
			appendNavGroup(navContainer, getText(ctx, "Administration", "Administration"), adminCats);
		}
	}

	private void appendNavGroup(Div navContainer, String groupTitle, List<UISettingCategory> cats) {
		Label header = new Label(groupTitle);
		header.setSclass("ui-settings-nav-group-title");
		navContainer.appendChild(header);

		for (UISettingCategory cat : cats) {
			Toolbarbutton btn = new Toolbarbutton(getCategoryLabel(cat));
			btn.setSclass("ui-settings-nav-item");
			if (!Util.isEmpty(cat.getIconSclass(), true)) {
				btn.setIconSclass(cat.getIconSclass());
			}
			if (cat.getId().equals(selectedCategoryId)) {
				LayoutUtils.addSclass("active", btn);
			}
			btn.addEventListener(Events.ON_CLICK, evt -> {
				if (!Util.isEmpty(searchQuery, true)) {
					searchQuery = "";
					searchBox.setValue("");
					clearSearchBtn.setVisible(false);
				}
				selectCategory(cat.getId());
			});
			navButtons.put(cat.getId(), btn);
			navContainer.appendChild(btn);
		}
	}

	private void selectCategory(String categoryId) {
		this.selectedCategoryId = categoryId;
		for (Map.Entry<String, Toolbarbutton> entry : navButtons.entrySet()) {
			if (entry.getKey().equals(categoryId)) {
				LayoutUtils.addSclass("active", entry.getValue());
			} else {
				LayoutUtils.removeSclass("active", entry.getValue());
			}
		}
		if (mobileCategoryCombo != null) {
			for (Listitem item : mobileCategoryCombo.getItems()) {
				if (categoryId.equals(item.getValue())) {
					mobileCategoryCombo.setSelectedItem(item);
					break;
				}
			}
		}
		renderCurrentView();
	}

	private void onSearchChanged(String rawQuery) {
		this.searchQuery = rawQuery != null ? rawQuery.trim() : "";
		clearSearchBtn.setVisible(!this.searchQuery.isEmpty());
		renderCurrentView();
	}

	private void renderCurrentView() {
		contentBody.getChildren().clear();

		if (!Util.isEmpty(searchQuery, true)) {
			renderSearchResults(searchQuery);
			return;
		}
		if (selectedCategoryId == null)
			return;

		if (UISettingCategory.ID_PERSONAL.equals(selectedCategoryId)) {
			renderPersonalPreferencesView(null);
		} else if (UISettingCategory.ID_DASHBOARD.equals(selectedCategoryId)) {
			renderDashboardView();
		} else if (UISettingCategory.ID_MY_CUSTOMIZATIONS.equals(selectedCategoryId)) {
			renderMyCustomizationsView();
		} else if (UISettingCategory.ID_ADMIN_CUSTOMIZATIONS.equals(selectedCategoryId)) {
			renderAdminHubView();
		} else {
			renderSysConfigCategoryView(selectedCategoryId);
		}
	}

	// =========================================================================
	// Search View
	// =========================================================================

	private void renderSearchResults(String query) {
		String needle = query.toLowerCase(Locale.ROOT);
		appendSectionHeader(
				getText(ctx, "SearchResults", "Search Results") + " — \"" + query + "\"",
				getText(ctx, "UISettings_SearchSubtitle", "Matching settings across all categories accessible to your role."));

		int totalMatches = 0;

		if (canEditUserPrefs) {
			int matchedPrefs = renderPersonalPreferencesView(needle);
			totalMatches += matchedPrefs;
		}

		if (canManageSysConfig) {
			int clientId = Env.getAD_Client_ID(ctx);
			int effectiveOrgId = (clientId == 0) ? 0 : targetOrgId;
			List<UISettingDescriptor> matches = new ArrayList<>();
			Map<String, SysConfigResolution> preResolved = new LinkedHashMap<>();
			for (UISettingDescriptor desc : UISettingRegistry.getAllSysConfigSettings()) {
				SysConfigResolution res = sysConfigService.resolve(ctx, desc, clientId, effectiveOrgId, null);
				if (containsIgnoreCase(desc.getKey(), needle)
						|| containsIgnoreCase(getDescriptorLabel(desc), needle)
						|| containsIgnoreCase(getDescriptorDescription(desc, res), needle)
						|| containsIgnoreCase(getText(ctx, desc.getGroupKey(), desc.getGroupName()), needle)) {
					matches.add(desc);
					preResolved.put(desc.getKey(), res);
				}
			}
			if (!matches.isEmpty()) {
				appendScopeSelectorBar();
				renderSysConfigList(matches, preResolved);
				totalMatches += matches.size();
			}
		}

		List<AdminHubItem> matchedHub = new ArrayList<>();
		for (AdminHubItem item : adminHubItems) {
			if (containsIgnoreCase(item.getTitle(), needle)
					|| containsIgnoreCase(item.getDescription(), needle)
					|| containsIgnoreCase(item.getTableName(), needle)) {
				matchedHub.add(item);
			}
		}
		if (!matchedHub.isEmpty()) {
			Div card = createCard(getText(ctx, "WindowAndUICustomizations", "Window & UI Customizations"));
			renderAdminHubGrid(card, matchedHub);
			contentBody.appendChild(card);
			totalMatches += matchedHub.size();
		}

		if (totalMatches == 0) {
			Div empty = new Div();
			empty.setSclass("ui-settings-empty");
			empty.appendChild(new Label(getText(ctx, "NoMatchingSettings", "No settings matched \"" + query + "\".")));
			contentBody.appendChild(empty);
		}
	}

	// =========================================================================
	// 1. Personal Preferences (AD_UserPreference — excluding dev switches)
	// =========================================================================

	private int renderPersonalPreferencesView(String searchFilter) {
		if (!canEditUserPrefs)
			return 0;

		MUserPreference pref = customizationService.getUserPreference(ctx, null);
		int matches = 0;

		if (searchFilter == null) {
			appendSectionHeader(
					getText(ctx, "PersonalPreferences", "Personal Preferences"),
					getText(ctx, "UISettings_PersonalSubtitle", "Personal behavior and display preferences stored for your user account."));
		}

		// Navigation & Saving
		Div navCard = createCard(getText(ctx, "UISettings_NavigationAndEditing", "Navigation & Editing"));
		int navCount = 0;
		if (matchesFilter(searchFilter, "Save on Navigate", "AutoCommit", "Automatically save changes when navigating")) {
			navCard.appendChild(createUserPrefBoolRow(
					"Save on Navigate",
					"Automatically save changes to the current record upon navigation.",
					pref.isAutoCommit(),
					val -> saveUserPref(p -> p.setAutoCommit(val))));
			navCount++;
		}
		if (matchesFilter(searchFilter, "Automatic New Record", "AutoNew", "Automatically open a new record")) {
			navCard.appendChild(createUserPrefBoolRow(
					"Automatic New Record",
					"Automatically enter new-record mode when opening a window with no matching records.",
					pref.isAutoNew(),
					val -> saveUserPref(p -> p.setAutoNew(val))));
			navCount++;
		}
		if (matchesFilter(searchFilter, "Toggle on Double Click", "ToggleOnDoubleClick", "grid mode form view")) {
			navCard.appendChild(createUserPrefBoolRow(
					"Toggle on Double Click",
					"Double-clicking a cell in grid view switches directly to form view.",
					pref.isToggleOnDoubleClick(),
					val -> saveUserPref(p -> p.setToggleOnDoubleClick(val))));
			navCount++;
		}
		if (matchesFilter(searchFilter, "Detailed Zoom Across", "IsDetailedZoomAcross", "Show record counts in Zoom Across")) {
			navCard.appendChild(createUserPrefBoolRow(
					"Detailed Zoom Across",
					"Display detailed sub-entries and record counts in the Zoom Across menu.",
					pref.isDetailedZoomAcross(),
					val -> saveUserPref(p -> p.setIsDetailedZoomAcross(val))));
			navCount++;
		}
		if (navCount > 0) {
			contentBody.appendChild(navCard);
			matches += navCount;
		}

		// Find & Search
		Div findCard = createCard(getText(ctx, "UISettings_FindAndSearch", "Find & Search"));
		int findCount = 0;
		final Intbox[] thresholdBoxHolder = new Intbox[1];
		if (matchesFilter(searchFilter, "View Find Result", "ViewFindResult", "grid mode after Find panel")) {
			List<ValueNamePair> viewFindChoices = List.of(
					new ValueNamePair(X_AD_UserPreference.VIEWFINDRESULT_Default, "Default (System Setting)"),
					new ValueNamePair(X_AD_UserPreference.VIEWFINDRESULT_AlwaysInGridView, "Always in Grid View"),
					new ValueNamePair(X_AD_UserPreference.VIEWFINDRESULT_AccordingToThreshold, "According to Threshold"));
			String currentViewFind = Util.isEmpty(pref.getViewFindResult(), true)
					? X_AD_UserPreference.VIEWFINDRESULT_Default : pref.getViewFindResult();
			findCard.appendChild(createUserPrefChoiceRow(
					"View Find Result",
					"Controls whether windows switch to grid view after closing the Find dialog.",
					viewFindChoices,
					currentViewFind,
					val -> {
						saveUserPref(p -> p.setViewFindResult(val));
						if (thresholdBoxHolder[0] != null) {
							thresholdBoxHolder[0].setDisabled(!X_AD_UserPreference.VIEWFINDRESULT_AccordingToThreshold.equals(val));
						}
					}));
			findCount++;
		}
		if (matchesFilter(searchFilter, "Grid After Find Threshold", "GridAfterFindThreshold", "records exceed threshold")) {
			boolean thresholdEnabled = X_AD_UserPreference.VIEWFINDRESULT_AccordingToThreshold.equals(pref.getViewFindResult());
			Div row = createUserPrefIntRow(
					"Grid After Find Threshold",
					"Switch to grid view when Find results exceed this number of records (used when View Find Result is 'According to Threshold').",
					pref.getGridAfterFindThreshold(),
					0, 100000,
					!thresholdEnabled,
					thresholdBoxHolder,
					val -> saveUserPref(p -> p.setGridAfterFindThreshold(val)));
			findCard.appendChild(row);
			findCount++;
		}
		if (matchesFilter(searchFilter, "Use Similar To", "IsUseSimilarTo", "regular expression search")) {
			findCard.appendChild(createUserPrefBoolRow(
					"Use Similar To in Search",
					"Enable SQL SIMILAR TO pattern matching in Find dialogs.",
					pref.isUseSimilarTo(),
					val -> saveUserPref(p -> p.setIsUseSimilarTo(val))));
			findCount++;
		}
		if (findCount > 0) {
			contentBody.appendChild(findCard);
			matches += findCount;
		}

		// Display, Export & Session
		Div dispCard = createCard(getText(ctx, "UISettings_DisplayExportSession", "Display, Export & Session"));
		int dispCount = 0;
		if (matchesFilter(searchFilter, "Automatic Decimal Places for Amounts", "AutomaticDecimalPlacesForAmoun", "decimal point")) {
			dispCard.appendChild(createUserPrefIntRow(
					"Automatic Decimal Places for Amounts",
					"Automatically insert a decimal point after this many digits when entering amounts (0 disables).",
					pref.getAutomaticDecimalPlacesForAmoun(),
					0, 6,
					false,
					null,
					val -> saveUserPref(p -> p.setAutomaticDecimalPlacesForAmoun(val))));
			dispCount++;
		}
		if (matchesFilter(searchFilter, "Excel Export with Parameters", "IsExcelExportWithParameters", "report parameters Excel header")) {
			List<ValueNamePair> excelChoices = List.of(
					new ValueNamePair("", "System Default"),
					new ValueNamePair(X_AD_UserPreference.ISEXCELEXPORTWITHPARAMETERS_Yes, "Yes"),
					new ValueNamePair(X_AD_UserPreference.ISEXCELEXPORTWITHPARAMETERS_No, "No"));
			String currentExcel = pref.getIsExcelExportWithParameters() != null ? pref.getIsExcelExportWithParameters() : "";
			dispCard.appendChild(createUserPrefChoiceRow(
					"Excel Export with Parameters",
					"Include or exclude report parameters in the Excel export header.",
					excelChoices,
					currentExcel,
					val -> saveUserPref(p -> p.setIsExcelExportWithParameters(Util.isEmpty(val, true) ? null : val))));
			dispCount++;
		}
		if (matchesFilter(searchFilter, "Show Technical Information on Help", "IsShowTechnicalInfOnHelp", "table column names")) {
			dispCard.appendChild(createUserPrefBoolRow(
					"Show Technical Information on Help",
					"Display table names, column names, and technical metadata in the Help panel.",
					pref.isShowTechnicalInfOnHelp(),
					val -> saveUserPref(p -> p.setIsShowTechnicalInfOnHelp(val))));
			dispCount++;
		}
		if (matchesFilter(searchFilter, "Read Only Session", "IsReadOnlySession", "prevent edits session")) {
			dispCard.appendChild(createUserPrefBoolRow(
					"Read-Only Session",
					"Restrict your current session to read-only mode to prevent accidental record modifications.",
					pref.isReadOnlySession(),
					val -> {
						saveUserPref(p -> p.setIsReadOnlySession(val));
						markReloadNeeded(ReloadBehavior.REOPEN_WINDOW, "Read-Only Session");
					}));
			dispCount++;
		}
		if (dispCount > 0) {
			contentBody.appendChild(dispCard);
			matches += dispCount;
		}

		// Quick links (only in non-search view)
		if (searchFilter == null) {
			MMenu myProfileMenu = MMenu.get(SystemIDs.MY_PROFILE_MENU_ID);
			int profileWinId = myProfileMenu != null ? myProfileMenu.getAD_Window_ID() : 0;
			Boolean profileAccess = profileWinId > 0 ? MRole.getDefault(ctx, false).getWindowAccess(profileWinId) : null;
			if (Boolean.TRUE.equals(profileAccess)) {
				Div profileCard = createCard(getText(ctx, "UISettings_AccountAndProfile", "Account & Profile"));
				Div row = new Div();
				row.setSclass("ui-settings-row");
				Div info = new Div();
				info.setSclass("ui-settings-row-info");
				Label lbl = new Label(myProfileMenu.get_Translation(MMenu.COLUMNNAME_Name));
				lbl.setSclass("ui-settings-row-label");
				info.appendChild(lbl);
				Label desc = new Label("Update your password, email, notification preferences, and MFA settings.");
				desc.setSclass("ui-settings-row-desc");
				info.appendChild(desc);
				row.appendChild(info);

				Button btn = new Button(getText(ctx, "Open", "Open"));
				btn.setSclass("ui-settings-btn-secondary");
				btn.addEventListener(Events.ON_CLICK, evt -> AEnv.zoom(profileWinId, null));
				row.appendChild(btn);
				profileCard.appendChild(row);
				contentBody.appendChild(profileCard);
			}
		}

		return matches;
	}

	@FunctionalInterface
	private interface UserPrefMutator {
		void apply(MUserPreference pref);
	}

	private void saveUserPref(UserPrefMutator mutator) {
		MUserPreference pref = customizationService.getUserPreference(ctx, null);
		mutator.apply(pref);
		pref.saveEx();
	}

	private Div createUserPrefBoolRow(String label, String description, boolean initialValue,
			java.util.function.Consumer<Boolean> onSave) {
		Div row = new Div();
		row.setSclass("ui-settings-row");

		Div info = new Div();
		info.setSclass("ui-settings-row-info");
		Label lbl = new Label(label);
		lbl.setSclass("ui-settings-row-label");
		info.appendChild(lbl);
		if (!Util.isEmpty(description, true)) {
			Label desc = new Label(description);
			desc.setSclass("ui-settings-row-desc");
			info.appendChild(desc);
		}
		row.appendChild(info);

		Div controlWrap = new Div();
		controlWrap.setSclass("ui-settings-row-control");
		Label savedPill = createSavedPill();
		controlWrap.appendChild(savedPill);

		Checkbox cb = new Checkbox();
		cb.setChecked(initialValue);
		cb.setSclass("ui-settings-checkbox");
		cb.addEventListener(Events.ON_CHECK, evt -> {
			try {
				onSave.accept(cb.isChecked());
				showSavedPill(savedPill);
			} catch (Exception e) {
				log.log(Level.WARNING, e.getMessage(), e);
				Dialog.error(0, e.getLocalizedMessage());
			}
		});
		controlWrap.appendChild(cb);
		row.appendChild(controlWrap);
		return row;
	}

	private Div createUserPrefChoiceRow(String label, String description, List<ValueNamePair> choices,
			String initialValue, java.util.function.Consumer<String> onSave) {
		Div row = new Div();
		row.setSclass("ui-settings-row");

		Div info = new Div();
		info.setSclass("ui-settings-row-info");
		Label lbl = new Label(label);
		lbl.setSclass("ui-settings-row-label");
		info.appendChild(lbl);
		Label desc = new Label(description);
		desc.setSclass("ui-settings-row-desc");
		info.appendChild(desc);
		row.appendChild(info);

		Div controlWrap = new Div();
		controlWrap.setSclass("ui-settings-row-control");
		Label savedPill = createSavedPill();
		controlWrap.appendChild(savedPill);

		Listbox select = new Listbox();
		select.setMold("select");
		select.setSclass("ui-settings-combo");
		for (ValueNamePair pair : choices) {
			ListItem item = select.appendItem(pair.getName(), pair.getValue());
			if (pair.getValue().equals(initialValue)) {
				select.setSelectedItem(item);
			}
		}
		select.addEventListener(Events.ON_SELECT, evt -> {
			Listitem sel = select.getSelectedItem();
			if (sel != null) {
				try {
					onSave.accept(sel.getValue());
					showSavedPill(savedPill);
				} catch (Exception e) {
					log.log(Level.WARNING, e.getMessage(), e);
					Dialog.error(0, e.getLocalizedMessage());
				}
			}
		});
		controlWrap.appendChild(select);
		row.appendChild(controlWrap);
		return row;
	}

	private Div createUserPrefIntRow(String label, String description, int initialValue,
			int min, int max, boolean disabled, Intbox[] boxRef, java.util.function.Consumer<Integer> onSave) {
		Div row = new Div();
		row.setSclass("ui-settings-row");

		Div info = new Div();
		info.setSclass("ui-settings-row-info");
		Label lbl = new Label(label);
		lbl.setSclass("ui-settings-row-label");
		info.appendChild(lbl);
		Label desc = new Label(description);
		desc.setSclass("ui-settings-row-desc");
		info.appendChild(desc);
		row.appendChild(info);

		Div controlWrap = new Div();
		controlWrap.setSclass("ui-settings-row-control");
		Label savedPill = createSavedPill();
		controlWrap.appendChild(savedPill);

		Intbox box = new Intbox(initialValue);
		box.setSclass("ui-settings-intbox");
		box.setDisabled(disabled);
		if (boxRef != null && boxRef.length > 0) {
			boxRef[0] = box;
		}
		Runnable commit = () -> {
			int val = box.getValue() != null ? box.getValue() : 0;
			if (val < min)
				val = min;
			if (val > max)
				val = max;
			box.setValue(val);
			try {
				onSave.accept(val);
				showSavedPill(savedPill);
			} catch (Exception e) {
				log.log(Level.WARNING, e.getMessage(), e);
				Dialog.error(0, e.getLocalizedMessage());
			}
		};
		box.addEventListener(Events.ON_CHANGE, evt -> commit.run());
		box.addEventListener(Events.ON_OK, evt -> commit.run());
		controlWrap.appendChild(box);
		row.appendChild(controlWrap);
		return row;
	}

	// =========================================================================
	// 2. Dashboard & Gadgets
	// =========================================================================

	private void renderDashboardView() {
		appendSectionHeader(
				getText(ctx, "DashboardGadgets", "Dashboard & Gadgets"),
				getText(ctx, "UISettings_DashboardSubtitle", "Choose which gadgets appear on your Home dashboard, or rearrange their column layout."));

		Div gadgetCard = new Div();
		gadgetCard.setSclass("ui-settings-card");

		Div cardHeader = new Div();
		cardHeader.setSclass("ui-settings-card-header ui-settings-card-header-flex");
		Label cardTitle = new Label(getText(ctx, "ManageGadgets", "Dashboard Gadgets"));
		cardTitle.setSclass("ui-settings-card-title");
		cardHeader.appendChild(cardTitle);

		Button manageOrderBtn = new Button(getText(ctx, "ManageLayoutOrder", "Manage Layout & Order..."));
		manageOrderBtn.setSclass("ui-settings-btn-secondary");
		manageOrderBtn.addEventListener(Events.ON_CLICK, evt -> openManageGadgetsDialog());
		cardHeader.appendChild(manageOrderBtn);
		gadgetCard.appendChild(cardHeader);

		List<DashboardGadgetItem> gadgets = customizationService.listDashboardGadgets(ctx);
		if (gadgets.isEmpty()) {
			Div empty = new Div();
			empty.setSclass("ui-settings-empty-inline");
			empty.appendChild(new Label(getText(ctx, "UISettings_NoDashboardGadgets", "No dashboard gadgets are configured for your role.")));
			gadgetCard.appendChild(empty);
		} else {
			for (DashboardGadgetItem gadget : gadgets) {
				Div row = new Div();
				row.setSclass("ui-settings-row");

				Div info = new Div();
				info.setSclass("ui-settings-row-info");
				Label lbl = new Label(gadget.getName());
				lbl.setSclass("ui-settings-row-label");
				info.appendChild(lbl);
				if (!Util.isEmpty(gadget.getDescription(), true)) {
					Label desc = new Label(gadget.getDescription());
					desc.setSclass("ui-settings-row-desc");
					info.appendChild(desc);
				}
				row.appendChild(info);

				Div controlWrap = new Div();
				controlWrap.setSclass("ui-settings-row-control");
				Label savedPill = createSavedPill();
				controlWrap.appendChild(savedPill);

				Checkbox cb = new Checkbox();
				cb.setChecked(gadget.isEnabled());
				cb.setSclass("ui-settings-checkbox");
				cb.addEventListener(Events.ON_CHECK, evt -> {
					try {
						customizationService.setGadgetEnabled(ctx, gadget.getDashboardContentId(), cb.isChecked(), null);
						SessionManager.getAppDesktop().renderHomeTab();
						showSavedPill(savedPill);
					} catch (Exception e) {
						log.log(Level.WARNING, e.getMessage(), e);
						Dialog.error(0, e.getLocalizedMessage());
					}
				});
				controlWrap.appendChild(cb);
				row.appendChild(controlWrap);
				gadgetCard.appendChild(row);
			}
		}
		contentBody.appendChild(gadgetCard);

		if (canManageSysConfig) {
			List<UISettingDescriptor> dashConfigs = UISettingRegistry.getSysConfigSettingsByCategory(UISettingCategory.ID_DASHBOARD);
			if (!dashConfigs.isEmpty()) {
				appendScopeSelectorBar();
				renderSysConfigList(dashConfigs);
			}
		}
	}

	private void openManageGadgetsDialog() {
		WGadgets gadgets = new WGadgets();
		gadgets.setClosable(true);
		gadgets.setSizable(true);
		if (ClientInfo.maxWidth(ClientInfo.SMALL_WIDTH - 1))
			ZKUpdateUtil.setWidth(gadgets, "90%");
		else if (ClientInfo.maxWidth(ClientInfo.MEDIUM_WIDTH - 1))
			ZKUpdateUtil.setWidth(gadgets, "70%");
		else
			ZKUpdateUtil.setWidth(gadgets, "50%");
		if (ClientInfo.maxHeight(ClientInfo.MEDIUM_HEIGHT - 1))
			ZKUpdateUtil.setHeight(gadgets, "80%");
		else
			ZKUpdateUtil.setHeight(gadgets, "60%");
		gadgets.setTitle(Msg.translate(ctx, "DashboardGadgets"));
		gadgets.setAttribute(Window.MODE_KEY, Window.Mode.HIGHLIGHTED);
		gadgets.addEventListener(Events.ON_CLOSE, evt -> renderCurrentView());
		if (gadgets instanceof ComponentCtrl) {
			gadgets.addCallback(ComponentCtrl.AFTER_PAGE_DETACHED, evt -> {
				if (UISettingCategory.ID_DASHBOARD.equals(selectedCategoryId)) {
					renderCurrentView();
				}
			});
		}
		AEnv.showWindow(gadgets);
		gadgets.focus();
	}

	// =========================================================================
	// 3. My Customizations (Grid Views, Listboxes, Field Value Preferences)
	// =========================================================================

	private void renderMyCustomizationsView() {
		appendSectionHeader(
				getText(ctx, "MyCustomizations", "My Customizations"),
				getText(ctx, "UISettings_MyCustomizationsSubtitle", "Inspect and reset personal grid column layouts, listbox widths, and saved field default preferences."));

		// Grid View Customizations
		List<TabCustomizationItem> tabCusts = customizationService.listTabCustomizations(ctx, null);
		Div tabCard = createCard(getText(ctx, "UISettings_SavedGridViewLayouts", "Saved Grid View Layouts") + " (" + tabCusts.size() + ")");
		if (tabCusts.isEmpty()) {
			appendEmptyInline(tabCard, getText(ctx, "UISettings_NoTabCustomizations", "You have no customized window grid layouts."));
		} else {
			for (TabCustomizationItem item : tabCusts) {
				Div row = new Div();
				row.setSclass("ui-settings-row");

				Div info = new Div();
				info.setSclass("ui-settings-row-info");
				Label lbl = new Label(item.getWindowName() + " \u2022 " + item.getTabName());
				lbl.setSclass("ui-settings-row-label");
				info.appendChild(lbl);

				String meta = item.isQuickForm() ? "Quick Form layout" : "Grid View layout";
				if (!Util.isEmpty(item.getDisplayedGrid(), true)) {
					meta += " \u2022 Default Grid: " + item.getDisplayedGrid();
				}
				Label desc = new Label(meta);
				desc.setSclass("ui-settings-row-desc");
				info.appendChild(desc);
				row.appendChild(info);

				Div actions = new Div();
				actions.setSclass("ui-settings-row-actions");
				if (item.getWindowId() > 0) {
					Button openBtn = new Button(getText(ctx, "Open", "Open"));
					openBtn.setSclass("ui-settings-btn-secondary");
					openBtn.addEventListener(Events.ON_CLICK, evt -> AEnv.zoom(item.getWindowId(), null));
					actions.appendChild(openBtn);
				}
				Button resetBtn = new Button(getText(ctx, "Reset", "Reset"));
				resetBtn.setSclass("ui-settings-btn-danger");
				resetBtn.addEventListener(Events.ON_CLICK, evt ->
						Dialog.ask(0, "DeleteRecord?", ok -> {
							if (ok) {
								customizationService.deleteTabCustomization(ctx, item.getTabCustomizationId(), null);
								renderCurrentView();
							}
						}));
				actions.appendChild(resetBtn);
				row.appendChild(actions);
				tabCard.appendChild(row);
			}
		}
		contentBody.appendChild(tabCard);

		// Listbox Column Customizations
		List<ListboxCustomizationItem> listCusts = customizationService.listListboxCustomizations(ctx, null);
		Div listCard = createCard(getText(ctx, "UISettings_SavedListboxWidths", "Saved Listbox Widths") + " (" + listCusts.size() + ")");
		if (listCusts.isEmpty()) {
			appendEmptyInline(listCard, getText(ctx, "UISettings_NoListboxCustomizations", "You have no saved listbox column-width customizations."));
		} else {
			for (ListboxCustomizationItem item : listCusts) {
				Div row = new Div();
				row.setSclass("ui-settings-row");

				Div info = new Div();
				info.setSclass("ui-settings-row-info");
				Label lbl = new Label(item.getListboxName());
				lbl.setSclass("ui-settings-row-label");
				info.appendChild(lbl);
				if (!Util.isEmpty(item.getCustomSummary(), true)) {
					String summary = item.getCustomSummary().length() > 90
							? item.getCustomSummary().substring(0, 90) + "..."
							: item.getCustomSummary();
					Label desc = new Label(summary);
					desc.setSclass("ui-settings-row-desc ui-settings-mono");
					info.appendChild(desc);
				}
				row.appendChild(info);

				Button resetBtn = new Button(getText(ctx, "Reset", "Reset"));
				resetBtn.setSclass("ui-settings-btn-danger");
				resetBtn.addEventListener(Events.ON_CLICK, evt ->
						Dialog.ask(0, "DeleteRecord?", ok -> {
							if (ok) {
								customizationService.deleteListboxCustomization(ctx, item.getListboxCustomizationId(), null);
								renderCurrentView();
							}
						}));
				row.appendChild(resetBtn);
				listCard.appendChild(row);
			}
		}
		contentBody.appendChild(listCard);

		// Field Value Preferences
		List<ValuePreferenceItem> valPrefs = customizationService.listValuePreferences(ctx, null);
		Div prefCard = createCard(getText(ctx, "UISettings_SavedFieldValuePreferences", "Saved Field Value Preferences") + " (" + valPrefs.size() + ")");
		if (valPrefs.isEmpty()) {
			appendEmptyInline(prefCard, getText(ctx, "UISettings_NoValuePreferences", "You have no saved field value preferences."));
		} else {
			for (ValuePreferenceItem item : valPrefs) {
				Div row = new Div();
				row.setSclass("ui-settings-row");

				Div info = new Div();
				info.setSclass("ui-settings-row-info");
				Label lbl = new Label(item.getAttribute() + " = " + item.getValue());
				lbl.setSclass("ui-settings-row-label");
				info.appendChild(lbl);
				Label desc = new Label("Scope: " + item.getTargetName());
				desc.setSclass("ui-settings-row-desc");
				info.appendChild(desc);
				row.appendChild(info);

				Button resetBtn = new Button(getText(ctx, "Reset", "Reset"));
				resetBtn.setSclass("ui-settings-btn-danger");
				resetBtn.addEventListener(Events.ON_CLICK, evt ->
						Dialog.ask(0, "DeleteRecord?", ok -> {
							if (ok) {
								customizationService.deleteValuePreference(ctx, item.getPreferenceId(), null);
								renderCurrentView();
							}
						}));
				row.appendChild(resetBtn);
				prefCard.appendChild(row);
			}
		}
		contentBody.appendChild(prefCard);
	}

	// =========================================================================
	// 4. Admin AD_SysConfig Categories
	// =========================================================================

	private void renderSysConfigCategoryView(String categoryId) {
		UISettingCategory cat = null;
		for (UISettingCategory c : visibleCategories) {
			if (c.getId().equals(categoryId)) {
				cat = c;
				break;
			}
		}
		String title = cat != null ? getCategoryLabel(cat) : categoryId;
		appendSectionHeader(title,
				getText(ctx, "UISettings_SysConfigSubtitle", "Configure UI System Configurator (AD_SysConfig) settings with automatic scope and inheritance tracking."));

		appendScopeSelectorBar();

		List<UISettingDescriptor> descriptors = UISettingRegistry.getSysConfigSettingsByCategory(categoryId);
		if (descriptors.isEmpty()) {
			Div empty = new Div();
			empty.setSclass("ui-settings-empty");
			empty.appendChild(new Label(getText(ctx, "UISettings_NoSettingsInCategory", "No settings registered in this category.")));
			contentBody.appendChild(empty);
			return;
		}
		renderSysConfigList(descriptors);
	}

	private void appendScopeSelectorBar() {
		int clientId = Env.getAD_Client_ID(ctx);
		Div bar = new Div();
		bar.setSclass("ui-settings-scope-bar");

		Span icon = new Span();
		icon.setSclass("z-icon-sitemap ui-settings-scope-icon");
		bar.appendChild(icon);

		Label lbl = new Label(getText(ctx, "UISettings_EditingScope", "Editing Scope:"));
		lbl.setSclass("ui-settings-scope-label");
		bar.appendChild(lbl);

		if (clientId == 0) {
			Label sysBadge = new Label(getText(ctx, "System", "System"));
			sysBadge.setSclass("ui-settings-source-badge source-system");
			bar.appendChild(sysBadge);
		} else {
			Listbox scopeSelect = new Listbox();
			scopeSelect.setMold("select");
			scopeSelect.setSclass("ui-settings-scope-combo");
			List<KeyNamePair> orgs = sysConfigService.getAccessibleOrganizations(ctx);
			boolean matched = false;
			for (KeyNamePair org : orgs) {
				ListItem item = scopeSelect.appendItem(org.getName(), Integer.valueOf(org.getKey()));
				if (org.getKey() == targetOrgId) {
					scopeSelect.setSelectedItem(item);
					matched = true;
				}
			}
			if (!matched && !scopeSelect.getItems().isEmpty()) {
				targetOrgId = 0;
				scopeSelect.setSelectedIndex(0);
			}
			scopeSelect.addEventListener(Events.ON_SELECT, evt -> {
				Listitem sel = scopeSelect.getSelectedItem();
				if (sel != null && sel.getValue() instanceof Integer orgId) {
					targetOrgId = orgId;
					renderCurrentView();
				}
			});
			bar.appendChild(scopeSelect);
		}

		contentBody.appendChild(bar);
	}

	private void renderSysConfigList(List<UISettingDescriptor> descriptors) {
		renderSysConfigList(descriptors, null);
	}

	private void renderSysConfigList(List<UISettingDescriptor> descriptors,
			Map<String, SysConfigResolution> preResolved) {
		Map<String, List<UISettingDescriptor>> grouped = new LinkedHashMap<>();
		for (UISettingDescriptor desc : descriptors) {
			grouped.computeIfAbsent(desc.getGroupName(), k -> new ArrayList<>()).add(desc);
		}

		int clientId = Env.getAD_Client_ID(ctx);
		int effectiveOrgId = (clientId == 0) ? 0 : targetOrgId;

		for (Map.Entry<String, List<UISettingDescriptor>> entry : grouped.entrySet()) {
			UISettingDescriptor first = entry.getValue().get(0);
			String groupTitle = getText(ctx, first.getGroupKey(), entry.getKey());
			Div card = createCard(groupTitle);
			for (UISettingDescriptor desc : entry.getValue()) {
				SysConfigResolution res = preResolved != null ? preResolved.get(desc.getKey()) : null;
				if (res == null) {
					res = sysConfigService.resolve(ctx, desc, clientId, effectiveOrgId, null);
				}
				card.appendChild(createSysConfigRow(desc, res, clientId, effectiveOrgId));
			}
			contentBody.appendChild(card);
		}
	}

	private Div createSysConfigRow(UISettingDescriptor desc, SysConfigResolution res,
			int clientId, int effectiveOrgId) {
		Div row = new Div();
		row.setSclass("ui-settings-row");

		// Left info block
		Div info = new Div();
		info.setSclass("ui-settings-row-info");

		Div titleLine = new Div();
		titleLine.setSclass("ui-settings-row-title-line");
		Label lbl = new Label(getDescriptorLabel(desc));
		lbl.setSclass("ui-settings-row-label");
		titleLine.appendChild(lbl);

		Label sourceBadge = new Label(formatSourceLabel(ctx, res.getValueSource()));
		sourceBadge.setSclass("ui-settings-source-badge " + getSourceBadgeClass(res.getValueSource()));
		titleLine.appendChild(sourceBadge);

		if (!res.isEditableAtScope()) {
			Label lockBadge = new Label(MSysConfig.CONFIGURATIONLEVEL_System.equals(res.getConfigurationLevel())
					? getText(ctx, "UISettings_SystemOnly", "System Only")
					: getText(ctx, "UISettings_TenantSystemOnly", "Tenant/System Only"));
			lockBadge.setSclass("ui-settings-lock-badge");
			lockBadge.setTooltiptext("Configuration Level '" + res.getConfigurationLevel()
					+ "' restricts editing this parameter at the currently selected scope.");
			titleLine.appendChild(lockBadge);
		}
		info.appendChild(titleLine);

		String descText = getDescriptorDescription(desc, res);
		if (!Util.isEmpty(descText, true)) {
			Label descLbl = new Label(descText);
			descLbl.setSclass("ui-settings-row-desc");
			info.appendChild(descLbl);
		}

		Label keyBadge = new Label(desc.getKey());
		keyBadge.setSclass("ui-settings-key-badge");
		info.appendChild(keyBadge);
		row.appendChild(info);

		// Right control block
		Div controlWrap = new Div();
		controlWrap.setSclass("ui-settings-row-control");

		Label savedPill = createSavedPill();
		controlWrap.appendChild(savedPill);

		boolean disabled = !res.isEditableAtScope();
		final ToolBarButton[] resetBtnRef = new ToolBarButton[1];
		java.util.function.Predicate<String> saveHandler = newVal -> {
			try {
				sysConfigService.saveValue(ctx, desc, clientId, effectiveOrgId, newVal, null);
				showSavedPill(savedPill);
				SysConfigResolution updated = sysConfigService.resolve(ctx, desc, clientId, effectiveOrgId, null);
				sourceBadge.setValue(formatSourceLabel(ctx, updated.getValueSource()));
				sourceBadge.setSclass("ui-settings-source-badge " + getSourceBadgeClass(updated.getValueSource()));
				markReloadNeeded(desc.getReloadBehavior(), getDescriptorLabel(desc));
				if (resetBtnRef[0] != null) {
					resetBtnRef[0].setVisible(updated.isCanResetToInherited());
				}
				return true;
			} catch (Exception e) {
				log.log(Level.WARNING, e.getMessage(), e);
				Dialog.error(0, e.getLocalizedMessage());
				return false;
			}
		};

		controlWrap.appendChild(createSysConfigEditor(desc, res.getEffectiveValue(), disabled, saveHandler));

		ToolBarButton resetBtn = new ToolBarButton();
		resetBtnRef[0] = resetBtn;
		resetBtn.setIconSclass("z-icon-undo");
		resetBtn.setSclass("ui-settings-reset-icon-btn");
		resetBtn.setTooltiptext(clientId == 0
				? getText(ctx, "UISettings_ResetToDefault", "Reset to default value")
				: getText(ctx, "UISettings_ResetToInherited", "Reset override to inherited value"));
		resetBtn.setVisible(res.isCanResetToInherited());
		resetBtn.addEventListener(Events.ON_CLICK, evt -> {
			try {
				if (sysConfigService.resetOverride(ctx, desc, clientId, effectiveOrgId, null)) {
					markReloadNeeded(desc.getReloadBehavior(), getDescriptorLabel(desc));
					renderCurrentView();
				}
			} catch (Exception e) {
				log.log(Level.WARNING, e.getMessage(), e);
				Dialog.error(0, e.getLocalizedMessage());
			}
		});
		controlWrap.appendChild(resetBtn);

		row.appendChild(controlWrap);
		return row;
	}

	private Component createSysConfigEditor(UISettingDescriptor desc, String value, boolean disabled,
			java.util.function.Predicate<String> onSave) {
		ValueType type = desc.getValueType();
		if (type == ValueType.BOOLEAN) {
			Checkbox cb = new Checkbox();
			cb.setSclass("ui-settings-checkbox");
			cb.setChecked("Y".equalsIgnoreCase(value) || "true".equalsIgnoreCase(value));
			cb.setDisabled(disabled);
			cb.addEventListener(Events.ON_CHECK, evt -> {
				if (!onSave.test(cb.isChecked() ? "Y" : "N")) {
					cb.setChecked(!cb.isChecked());
				}
			});
			return cb;
		}
		if (type == ValueType.INTEGER) {
			Intbox box = new Intbox();
			box.setSclass("ui-settings-intbox");
			if (!Util.isEmpty(value, true)) {
				try {
					box.setValue(Integer.parseInt(value.trim()));
				} catch (NumberFormatException ignored) {
					// leave blank if non-numeric
				}
			}
			box.setDisabled(disabled);
			Runnable commit = () -> {
				String strVal = box.getValue() != null ? Integer.toString(box.getValue()) : "";
				onSave.test(strVal);
			};
			box.addEventListener(Events.ON_CHANGE, evt -> commit.run());
			box.addEventListener(Events.ON_OK, evt -> commit.run());
			return box;
		}
		if (type == ValueType.CHOICE) {
			Listbox select = new Listbox();
			select.setMold("select");
			select.setSclass("ui-settings-combo");
			select.setDisabled(disabled);
			boolean matched = false;
			for (ValueNamePair choice : desc.getChoices()) {
				ListItem item = select.appendItem(choice.getName(), choice.getValue());
				if (choice.getValue().equals(value)) {
					select.setSelectedItem(item);
					matched = true;
				}
			}
			if (!matched && !Util.isEmpty(value, true)) {
				ListItem legacy = select.appendItem(value, value);
				select.setSelectedItem(legacy);
			}
			final Listitem[] previousSel = new Listitem[] { select.getSelectedItem() };
			select.addEventListener(Events.ON_SELECT, evt -> {
				Listitem sel = select.getSelectedItem();
				if (sel != null) {
					if (onSave.test(sel.getValue())) {
						previousSel[0] = sel;
					} else if (previousSel[0] != null) {
						select.setSelectedItem(previousSel[0]);
					}
				}
			});
			return select;
		}
		if (type == ValueType.EDITABLE_CHOICE) {
			Combobox combo = new Combobox();
			combo.setSclass("ui-settings-combo");
			combo.setDisabled(disabled);
			boolean matched = false;
			for (ValueNamePair choice : desc.getChoices()) {
				Comboitem item = new Comboitem(choice.getName());
				item.setValue(choice.getValue());
				combo.appendChild(item);
				if (choice.getValue().equals(value)) {
					combo.setSelectedItem(item);
					matched = true;
				}
			}
			if (!matched && !Util.isEmpty(value, true)) {
				combo.setValue(value);
			}
			combo.addEventListener(Events.ON_SELECT, evt -> {
				Comboitem sel = combo.getSelectedItem();
				if (sel != null) {
					onSave.test(sel.getValue());
				}
			});
			combo.addEventListener(Events.ON_CHANGE, evt -> {
				Comboitem sel = combo.getSelectedItem();
				String v = sel != null ? sel.getValue() : combo.getValue();
				onSave.test(v != null ? v.trim() : "");
			});
			return combo;
		}
		if (type == ValueType.MULTI_CHOICE) {
			Div group = new Div();
			group.setSclass("ui-settings-multichoice");
			Set<String> selected = SysConfigSettingService.parseMultiChoiceValues(desc, value);
			List<Checkbox> checkboxes = new ArrayList<>();
			for (ValueNamePair choice : desc.getChoices()) {
				Checkbox cb = new Checkbox();
				cb.setLabel(choice.getName());
				cb.setSclass("ui-settings-multichoice-item");
				cb.setAttribute("choiceValue", choice.getValue());
				cb.setChecked(selected.contains(choice.getValue()));
				cb.setDisabled(disabled);
				checkboxes.add(cb);
				group.appendChild(cb);
			}
			for (Checkbox cb : checkboxes) {
				cb.addEventListener(Events.ON_CHECK, evt -> {
					List<String> chosen = new ArrayList<>();
					for (Checkbox item : checkboxes) {
						if (item.isChecked()) {
							chosen.add((String) item.getAttribute("choiceValue"));
						}
					}
					String joined = String.join(desc.getMultiChoiceDelimiter(), chosen);
					if (!onSave.test(joined)) {
						cb.setChecked(!cb.isChecked());
					}
				});
			}
			return group;
		}
		if (type == ValueType.COLOR) {
			Div colorWrap = new Div();
			colorWrap.setSclass("ui-settings-color-wrap");

			Div swatch = new Div();
			swatch.setSclass("ui-settings-color-swatch");
			if (!Util.isEmpty(value, true) && isSafeCssColor(value.trim())) {
				swatch.setStyle("background-color: " + value.trim() + ";");
			}

			Textbox text = new Textbox(value != null ? value : "");
			text.setSclass("ui-settings-color-text");
			text.setPlaceholder(getText(ctx, "UISettings_ColorPlaceholder", "#ffffff"));
			text.setDisabled(disabled);

			Runnable commitText = () -> {
				String v = text.getValue() != null ? text.getValue().trim() : "";
				swatch.setStyle((!v.isEmpty() && isSafeCssColor(v)) ? "background-color: " + v + ";" : "");
				onSave.test(v);
			};
			text.addEventListener(Events.ON_CHANGE, evt -> commitText.run());
			text.addEventListener(Events.ON_OK, evt -> commitText.run());

			colorWrap.appendChild(swatch);
			colorWrap.appendChild(text);
			return colorWrap;
		}

		// Default: STRING
		Textbox tb = new Textbox(value != null ? value : "");
		tb.setSclass("ui-settings-textbox");
		tb.setDisabled(disabled);
		tb.addEventListener(Events.ON_CHANGE, evt -> onSave.test(tb.getValue()));
		tb.addEventListener(Events.ON_OK, evt -> onSave.test(tb.getValue()));
		return tb;
	}

	// =========================================================================
	// 5. Admin Window & UI Customizations Hub
	// =========================================================================

	private void renderAdminHubView() {
		appendSectionHeader(
				getText(ctx, "WindowAndUICustomizations", "Window & UI Customizations"),
				getText(ctx, "UISettings_AdminHubSubtitle", "Central hub for window, tab, field, info window, process, form, theme, toolbar, style, status line, and context help customizations."));

		// Contextual Active Window / Info / Process / Form Card
		if (activeWindowContext != null && activeWindowContext.getTargetId() > 0) {
			Div ctxCard = new Div();
			ctxCard.setSclass("ui-settings-context-card");

			Div ctxInfo = new Div();
			ctxInfo.setSclass("ui-settings-context-info");
			String badgeText;
			switch (activeWindowContext.getTargetType()) {
			case INFO_WINDOW:
				badgeText = getText(ctx, "UISettings_ActiveInfoWindow", "ACTIVE INFO WINDOW");
				break;
			case PROCESS:
				badgeText = activeWindowContext.isReport()
						? getText(ctx, "UISettings_ActiveReport", "ACTIVE REPORT")
						: getText(ctx, "UISettings_ActiveProcess", "ACTIVE PROCESS");
				break;
			case FORM:
				badgeText = getText(ctx, "UISettings_ActiveForm", "ACTIVE FORM");
				break;
			case WINDOW:
			default:
				badgeText = getText(ctx, "UISettings_ActiveWindow", "ACTIVE WINDOW");
				break;
			}
			Label badge = new Label(badgeText);
			badge.setSclass("ui-settings-context-badge");
			ctxInfo.appendChild(badge);

			String winLabel = activeWindowContext.getWindowTitle();
			if (activeWindowContext.getTargetType() == ActiveTargetType.WINDOW
					&& !Util.isEmpty(activeWindowContext.getActiveTabName(), true)) {
				winLabel += " \u2022 " + activeWindowContext.getActiveTabName();
			}
			Label title = new Label(winLabel);
			title.setSclass("ui-settings-context-title");
			ctxInfo.appendChild(title);
			ctxCard.appendChild(ctxInfo);

			Div ctxActions = new Div();
			ctxActions.setSclass("ui-settings-context-actions");

			switch (activeWindowContext.getTargetType()) {
			case WINDOW: {
				int userDefWinId = Env.getZoomWindowID(MUserDefWin.Table_ID, 0);
				if (customizationService.canAccessWindow(ctx, userDefWinId, MUserDefWin.Table_ID)) {
					Button custWinBtn = new Button(getText(ctx, "UISettings_CustomizeWindow", "Customize Window"));
					custWinBtn.setSclass("ui-settings-btn-primary");
					custWinBtn.addEventListener(Events.ON_CLICK, evt ->
							openOrCreateCustomizationRecord(userDefWinId, MUserDefWin.Table_Name,
									MUserDefWin.COLUMNNAME_AD_Window_ID, activeWindowContext.getAD_Window_ID()));
					ctxActions.appendChild(custWinBtn);
				}

				int toolbarRestrictWinId = Env.getZoomWindowID(MToolBarButtonRestrict.Table_ID, 0);
				if (customizationService.canAccessWindow(ctx, toolbarRestrictWinId, MToolBarButtonRestrict.Table_ID)) {
					Button restrictBtn = new Button(getText(ctx, "UISettings_ToolbarRestrictions", "Toolbar Restrictions"));
					restrictBtn.setSclass("ui-settings-btn-secondary");
					restrictBtn.addEventListener(Events.ON_CLICK, evt ->
							openOrCreateCustomizationRecord(toolbarRestrictWinId, MToolBarButtonRestrict.Table_Name,
									MToolBarButtonRestrict.COLUMNNAME_AD_Window_ID, activeWindowContext.getAD_Window_ID()));
					ctxActions.appendChild(restrictBtn);
				}

				Button myCustBtn = new Button(getText(ctx, "UISettings_MyGridLayouts", "My Grid Layouts"));
				myCustBtn.setSclass("ui-settings-btn-secondary");
				myCustBtn.addEventListener(Events.ON_CLICK, evt -> selectCategory(UISettingCategory.ID_MY_CUSTOMIZATIONS));
				ctxActions.appendChild(myCustBtn);
				break;
			}
			case INFO_WINDOW: {
				int userDefInfoWinId = Env.getZoomWindowID(MUserDefInfo.Table_ID, 0);
				if (customizationService.canAccessWindow(ctx, userDefInfoWinId, MUserDefInfo.Table_ID)) {
					Button custInfoBtn = new Button(getText(ctx, "UISettings_CustomizeInfoWindow", "Customize Info Window"));
					custInfoBtn.setSclass("ui-settings-btn-primary");
					custInfoBtn.addEventListener(Events.ON_CLICK, evt ->
							openOrCreateCustomizationRecord(userDefInfoWinId, MUserDefInfo.Table_Name,
									MUserDefInfo.COLUMNNAME_AD_InfoWindow_ID, activeWindowContext.getAD_InfoWindow_ID()));
					ctxActions.appendChild(custInfoBtn);
				}

				Button myCustBtn = new Button(getText(ctx, "UISettings_MyGridLayouts", "My Grid Layouts"));
				myCustBtn.setSclass("ui-settings-btn-secondary");
				myCustBtn.addEventListener(Events.ON_CLICK, evt -> selectCategory(UISettingCategory.ID_MY_CUSTOMIZATIONS));
				ctxActions.appendChild(myCustBtn);
				break;
			}
			case PROCESS: {
				int userDefProcWinId = Env.getZoomWindowID(MUserDefProc.Table_ID, 0);
				if (customizationService.canAccessWindow(ctx, userDefProcWinId, MUserDefProc.Table_ID)) {
					Button custProcBtn = new Button(activeWindowContext.isReport()
							? getText(ctx, "UISettings_CustomizeReport", "Customize Report")
							: getText(ctx, "UISettings_CustomizeProcess", "Customize Process"));
					custProcBtn.setSclass("ui-settings-btn-primary");
					custProcBtn.addEventListener(Events.ON_CLICK, evt ->
							openOrCreateCustomizationRecord(userDefProcWinId, MUserDefProc.Table_Name,
									MUserDefProc.COLUMNNAME_AD_Process_ID, activeWindowContext.getAD_Process_ID()));
					ctxActions.appendChild(custProcBtn);
				}

				int toolbarRestrictWinId = Env.getZoomWindowID(MToolBarButtonRestrict.Table_ID, 0);
				if (customizationService.canAccessWindow(ctx, toolbarRestrictWinId, MToolBarButtonRestrict.Table_ID)) {
					Button restrictBtn = new Button(getText(ctx, "UISettings_ToolbarRestrictions", "Toolbar Restrictions"));
					restrictBtn.setSclass("ui-settings-btn-secondary");
					restrictBtn.addEventListener(Events.ON_CLICK, evt ->
							openOrCreateCustomizationRecord(toolbarRestrictWinId, MToolBarButtonRestrict.Table_Name,
									MToolBarButtonRestrict.COLUMNNAME_AD_Process_ID, activeWindowContext.getAD_Process_ID()));
					ctxActions.appendChild(restrictBtn);
				}
				break;
			}
			case FORM: {
				int userDefFormWinId = Env.getZoomWindowID(MUserDefForm.Table_ID, 0);
				if (customizationService.canAccessWindow(ctx, userDefFormWinId, MUserDefForm.Table_ID)) {
					Button custFormBtn = new Button(getText(ctx, "UISettings_CustomizeForm", "Customize Form"));
					custFormBtn.setSclass("ui-settings-btn-primary");
					custFormBtn.addEventListener(Events.ON_CLICK, evt ->
							openOrCreateCustomizationRecord(userDefFormWinId, MUserDefForm.Table_Name,
									MUserDefForm.COLUMNNAME_AD_Form_ID, activeWindowContext.getAD_Form_ID()));
					ctxActions.appendChild(custFormBtn);
				}
				break;
			}
			}

			if (!ctxActions.getChildren().isEmpty()) {
				ctxCard.appendChild(ctxActions);
				contentBody.appendChild(ctxCard);
			}
		}

		// Hub Grid
		Div gridWrap = new Div();
		renderAdminHubGrid(gridWrap, adminHubItems);
		contentBody.appendChild(gridWrap);
	}

	/**
	 * Open the customization window filtered to existing active records for the target ID,
	 * or open it in new-record mode pre-populated with {@code columnName = targetId} when none exist.
	 * Handles both header-tab windows (e.g. {@code AD_UserDef_Win}) and detail-tab windows
	 * (e.g. {@code AD_ToolBarButtonRestrict} under {@code AD_Role}).
	 */
	private void openOrCreateCustomizationRecord(int targetWindowId, String tableName, String columnName, int targetId) {
		int existingCount = new Query(ctx, tableName, columnName + "=?", null)
				.setParameters(targetId)
				.setOnlyActiveRecords(true)
				.setApplyAccessFilter(true, false)
				.count();

		MWindow targetWindow = MWindow.get(ctx, targetWindowId);
		MTab[] tabs = targetWindow != null ? targetWindow.getTabs(false, null) : null;
		MRole role = MRole.getDefault(ctx, false);
		boolean allowAdvanced = role != null && role.isAccessAdvanced();
		MTab headerTab = null;
		boolean isHeaderTab = false;
		String detailTabUU = null;
		if (tabs != null) {
			for (MTab tab : tabs) {
				if (!tab.isActive() || (tab.isAdvancedTab() && !allowAdvanced))
					continue;
				if (headerTab == null)
					headerTab = tab;
				MTable tabTable = MTable.get(ctx, tab.getAD_Table_ID());
				if (tabTable != null && tableName.equalsIgnoreCase(tabTable.getTableName())) {
					if (tab == headerTab) {
						isHeaderTab = true;
					} else if (detailTabUU == null) {
						detailTabUU = tab.getAD_Tab_UU();
					}
					break;
				}
			}
		}

		if (existingCount > 0) {
			MQuery q = new MQuery(tableName);
			q.addRestriction(columnName, MQuery.EQUAL, targetId);
			if (!isHeaderTab) {
				q.setZoomTableName(tableName);
				q.setZoomColumnName(columnName);
				q.setZoomValue(Integer.valueOf(targetId));
			}
			q.setRecordCount(existingCount);
			SessionManager.getAppDesktop().openWindow(targetWindowId, q, null);
			return;
		}

		if (isHeaderTab) {
			MQuery q = new MQuery(tableName);
			q.addRestriction(new SQLFragment("1=2"));
			q.setRecordCount(0);
			final String targetHeaderTabUU = headerTab != null ? headerTab.getAD_Tab_UU() : null;
			SessionManager.getAppDesktop().openWindow(targetWindowId, q, result -> {
				if (result == null)
					return;
				ADWindowContent content = result.getADWindowContent();
				if (content == null)
					return;
				createAndPrefillNewRecord(content, targetHeaderTabUU, columnName, targetId);
			});
		} else if (!Util.isEmpty(detailTabUU, true)) {
			MQuery q = null;
			MTable headerTable = headerTab != null ? MTable.get(ctx, headerTab.getAD_Table_ID()) : null;
			if (headerTable != null && MRole.Table_Name.equalsIgnoreCase(headerTable.getTableName())) {
				q = new MQuery(MRole.Table_Name);
				q.addRestriction(MRole.COLUMNNAME_AD_Role_ID, MQuery.EQUAL, Env.getAD_Role_ID(ctx));
				q.setRecordCount(1);
			}
			final String targetDetailTabUU = detailTabUU;
			SessionManager.getAppDesktop().openWindow(targetWindowId, q, result -> {
				if (result == null)
					return;
				ADWindowContent content = result.getADWindowContent();
				if (content == null)
					return;
				IADTabbox adTab = content.getADTab();
				int targetDetailIdx = -1;
				for (int i = 0; i < adTab.getTabCount(); i++) {
					IADTabpanel panel = adTab.getADTabpanel(i);
					GridTab gt = panel != null ? panel.getGridTab() : null;
					if (gt != null && targetDetailTabUU.equals(gt.getAD_Tab_UU())) {
						targetDetailIdx = i;
						break;
					}
				}
				if (targetDetailIdx > 0) {
					adTab.updateSelectedIndex(0, targetDetailIdx);
					createAndPrefillNewRecord(content, targetDetailTabUU, columnName, targetId);
				}
			});
		} else {
			AEnv.zoom(targetWindowId, null);
		}
	}

	private void createAndPrefillNewRecord(ADWindowContent content, String targetTabUU, String columnName, int targetId) {
		if (Util.isEmpty(targetTabUU, true))
			return;
		GridTab activeTab = content.getActiveGridTab();
		if (activeTab == null || !targetTabUU.equals(activeTab.getAD_Tab_UU()))
			return;
		if (activeTab.isNew()) {
			activeTab.setValue(columnName, Integer.valueOf(targetId));
			return;
		}
		content.onNew(created -> {
			if (!Boolean.TRUE.equals(created))
				return;
			GridTab currentTab = content.getActiveGridTab();
			if (currentTab != null && targetTabUU.equals(currentTab.getAD_Tab_UU()) && currentTab.isNew()) {
				currentTab.setValue(columnName, Integer.valueOf(targetId));
			}
		});
	}

	private void renderAdminHubGrid(Div parent, List<AdminHubItem> items) {
		Div grid = new Div();
		grid.setSclass("ui-settings-hub-grid");

		for (AdminHubItem item : items) {
			Div card = new Div();
			card.setSclass("ui-settings-hub-card");

			Div top = new Div();
			top.setSclass("ui-settings-hub-card-top");
			Span icon = new Span();
			icon.setSclass(item.getIconSclass() + " ui-settings-hub-icon");
			top.appendChild(icon);

			Label countBadge = new Label(Integer.toString(item.getRecordCount()));
			countBadge.setSclass("ui-settings-hub-count");
			countBadge.setTooltiptext(item.getRecordCount() + " active records");
			top.appendChild(countBadge);
			card.appendChild(top);

			Label title = new Label(item.getTitle());
			title.setSclass("ui-settings-hub-title");
			card.appendChild(title);

			Label desc = new Label(item.getDescription());
			desc.setSclass("ui-settings-hub-desc");
			card.appendChild(desc);

			Div footer = new Div();
			footer.setSclass("ui-settings-hub-footer");
			Button openBtn = new Button(getText(ctx, "Open", "Open"));
			openBtn.setSclass("ui-settings-btn-secondary");
			openBtn.addEventListener(Events.ON_CLICK, evt -> AEnv.zoom(item.getWindowId(), null));
			footer.appendChild(openBtn);
			card.appendChild(footer);

			grid.appendChild(card);
		}
		parent.appendChild(grid);
	}

	// =========================================================================
	// Shared UI Helpers
	// =========================================================================

	private void appendSectionHeader(String title, String subtitle) {
		Div header = new Div();
		header.setSclass("ui-settings-section-header");
		Label titleLbl = new Label(title);
		titleLbl.setSclass("ui-settings-section-title");
		header.appendChild(titleLbl);
		if (!Util.isEmpty(subtitle, true)) {
			Label subLbl = new Label(subtitle);
			subLbl.setSclass("ui-settings-section-subtitle");
			header.appendChild(subLbl);
		}
		contentBody.appendChild(header);
	}

	private Div createCard(String title) {
		Div card = new Div();
		card.setSclass("ui-settings-card");
		if (!Util.isEmpty(title, true)) {
			Div header = new Div();
			header.setSclass("ui-settings-card-header");
			Label lbl = new Label(title);
			lbl.setSclass("ui-settings-card-title");
			header.appendChild(lbl);
			card.appendChild(header);
		}
		return card;
	}

	private void appendEmptyInline(Div card, String message) {
		Div empty = new Div();
		empty.setSclass("ui-settings-empty-inline");
		empty.appendChild(new Label(message));
		card.appendChild(empty);
	}

	private Label createSavedPill() {
		Label pill = new Label(getText(ctx, "Saved", "Saved"));
		pill.setSclass("ui-settings-saved-pill");
		pill.setVisible(false);
		return pill;
	}

	private void showSavedPill(Label pill) {
		pill.setVisible(true);
	}

	private void markReloadNeeded(ReloadBehavior behavior, String settingLabel) {
		if (behavior == null || behavior == ReloadBehavior.IMMEDIATE)
			return;
		changedReloadLabels.add(settingLabel);
		if (behavior == ReloadBehavior.RELOAD_PAGE) {
			reloadPageRequired = true;
		} else if (behavior == ReloadBehavior.REOPEN_WINDOW) {
			reopenWindowRequired = true;
		}
		updateReloadBanner();
	}

	private void updateReloadBanner() {
		if (!reloadPageRequired && !reopenWindowRequired) {
			reloadBanner.setVisible(false);
			return;
		}
		String names = String.join(", ", changedReloadLabels);
		if (reloadPageRequired) {
			reloadBannerLabel.setValue("Reload required for changes to take full effect (" + names + ").");
			reloadNowBtn.setVisible(true);
		} else {
			reloadBannerLabel.setValue("Reopen open windows for changes to take effect (" + names + ").");
			reloadNowBtn.setVisible(false);
		}
		reloadBanner.setVisible(true);
	}

	private String getCategoryLabel(UISettingCategory cat) {
		return getText(ctx, cat.getLabelKey(), cat.getDefaultLabel());
	}

	private String getDescriptorLabel(UISettingDescriptor desc) {
		return getText(ctx, desc.getLabelKey(), desc.getDefaultLabel());
	}

	private String getDescriptorDescription(UISettingDescriptor desc, SysConfigResolution res) {
		if (res != null && !Util.isEmpty(res.getDbDescription(), true))
			return res.getDbDescription();
		String base = getText(ctx, desc.getDescriptionKey(), desc.getDefaultDescription());
		return base != null ? base : "";
	}

	private static String formatSourceLabel(Properties ctx, ValueSource source) {
		return switch (source) {
			case ORG -> getText(ctx, "AD_Org_ID", "Org");
			case TENANT -> getText(ctx, "AD_Client_ID", "Tenant");
			case SYSTEM -> getText(ctx, "System", "System");
			case DEFAULT -> getText(ctx, "Default", "Default");
		};
	}

	private static String getSourceBadgeClass(ValueSource source) {
		return switch (source) {
			case ORG -> "source-org";
			case TENANT -> "source-tenant";
			case SYSTEM -> "source-system";
			case DEFAULT -> "source-default";
		};
	}

	private static boolean matchesFilter(String filterLower, String... texts) {
		if (Util.isEmpty(filterLower, true))
			return true;
		for (String t : texts) {
			if (containsIgnoreCase(t, filterLower))
				return true;
		}
		return false;
	}

	private static boolean isSafeCssColor(String value) {
		return value != null && value.matches("^(#[0-9a-fA-F]{3,8}|[a-zA-Z]{3,20}|rgba?\\([0-9.,%\\s]+\\)|hsla?\\([0-9.,%\\s]+\\))$");
	}

	private static boolean containsIgnoreCase(String text, String needleLower) {
		return text != null && text.toLowerCase(Locale.ROOT).contains(needleLower);
	}

	/**
	 * Resolve an AD_Message / translation key with a graceful English fallback when the
	 * message key does not yet exist in the database.
	 * @param ctx context
	 * @param key message key (may be null)
	 * @param fallback English fallback text
	 * @return translated text or fallback
	 */
	public static String getText(Properties ctx, String key, String fallback) {
		if (Util.isEmpty(key, true))
			return fallback;
		String msg = Msg.getMsg(ctx, key);
		if (!Util.isEmpty(msg, true) && !msg.equals(key))
			return Util.cleanAmp(msg);
		String trl = Msg.translate(ctx, key);
		if (!Util.isEmpty(trl, true) && !trl.equals(key))
			return Util.cleanAmp(trl);
		return fallback;
	}

	/**
	 * Resolve a parameterized {@code AD_Message} key with {@link MessageFormat} arguments,
	 * falling back to formatting {@code fallbackPattern} when the message key is not defined.
	 * @param ctx context
	 * @param key {@code AD_Message.Value}
	 * @param fallbackPattern fallback {@link MessageFormat} pattern
	 * @param args format arguments
	 * @return formatted localized text
	 */
	public static String getText(Properties ctx, String key, String fallbackPattern, Object... args) {
		if (!Util.isEmpty(key, true)) {
			String msg = Msg.getMsg(ctx, key, args);
			if (!Util.isEmpty(msg, true) && !msg.equals(key))
				return Util.cleanAmp(msg);
		}
		return fallbackPattern != null ? MessageFormat.format(fallbackPattern, args) : "";
	}
}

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
 *                                                                     *
 * Contributors:                                                       *
 * - Carlos Ruiz - globalqss - bxservice                               *
 **********************************************************************/

package org.adempiere.webui.apps.form;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Vector;
import java.util.logging.Level;

import org.adempiere.base.ComponentBlackListService;
import org.adempiere.base.ComponentBlackListService.ComponentInfo;
import org.adempiere.base.ComponentBlackListService.ReloadResult;
import org.adempiere.base.UnmatchedBlackListEntry;
import org.adempiere.base.event.EventHandlerInfo;
import org.adempiere.base.event.EventHandlerReloadResult;
import org.adempiere.base.event.EventManager;
import org.adempiere.base.event.IEventManager;
import org.adempiere.exceptions.AdempiereException;
import org.adempiere.webui.WebUIActivator;
import org.adempiere.webui.component.Button;
import org.adempiere.webui.component.Checkbox;
import org.adempiere.webui.component.FlexVlayout;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.ListModelTable;
import org.adempiere.webui.component.Listbox;
import org.adempiere.webui.component.ListboxFactory;
import org.adempiere.webui.component.Tab;
import org.adempiere.webui.component.Tabbox;
import org.adempiere.webui.component.Tabpanel;
import org.adempiere.webui.component.Tabpanels;
import org.adempiere.webui.component.Tabs;
import org.adempiere.webui.component.Textbox;
import org.adempiere.webui.component.WListbox;
import org.adempiere.webui.factory.ButtonFactory;
import org.adempiere.webui.panel.ADForm;
import org.adempiere.webui.util.ZKUpdateUtil;
import org.adempiere.webui.window.Dialog;
import org.compiere.minigrid.IDColumn;
import org.compiere.util.CLogger;
import org.compiere.util.Env;
import org.compiere.util.KeyNamePair;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.framework.BundleException;
import org.osgi.framework.wiring.BundleRevision;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zul.Div;
import org.zkoss.zul.Hlayout;
import org.zkoss.zul.Listitem;

/**
 * A Custom Form to manage plugins, OSGi DS component blacklists, and OSGi event handler blacklists in iDempiere.
 *
 * @author Carlos Ruiz - globalqss - bxservice
 *
 */
@org.idempiere.ui.zk.annotation.Form
public class WPluginManager extends ADForm implements EventListener<Event> {
	/**
	 * generated serial id
	 */
	private static final long serialVersionUID = 7491823650148293617L;

	/** Log. */
	private static final CLogger log = CLogger.getCLogger(WPluginManager.class);

	private Tabbox tabbox;
	private Tab tabPlugins;
	private Tab tabComponents;
	private Tab tabEventHandlers;

	// --- Tab 1: Plugins ---
	/** Center of Plugins tab */
	private WListbox pluginsTable;
	/** Available actions for plugins */
	private Listbox pluginActions;
	/** Button to apply {@link #pluginActions} to bundle */
	private Button pluginProcess;
	/** Data for {@link #pluginsTable} */
	private Vector<Vector<Object>> pluginData;
	/** Column headers of {@link #pluginsTable} */
	private Vector<String> pluginColumnNames;
	/** filter by bundle symbolic name (using contains) */
	private Textbox fFilter = new Textbox();
	private Button btnRefresh = null;

	private static final int PLUGIN_ACTION_NONE = 0;
	private static final int PLUGIN_ACTION_STOP = 1;
	private static final int PLUGIN_ACTION_START = 2;
	private static final int PLUGIN_ACTION_UPDATE = 3;
	private static final int PLUGIN_ACTION_UNINSTALL = 4;
	private static final int PLUGIN_ACTION_INSTALL = 5;

	// --- Tab 2: Components ---
	private Textbox compFilter = new Textbox();
	private Listbox compStatusFilter;
	private Checkbox compPersistCheckbox;
	private Button btnCompRefresh;
	private Button btnCompReload;
	private Div compWarningBanner;
	private Label compWarningLabel;
	private WListbox componentsTable;
	private Vector<Vector<Object>> compData;
	private Vector<String> compColumnNames;
	private final List<ComponentRowRef> compRowRefs = new ArrayList<>();
	private Button btnCompDisable;
	private Button btnCompEnable;
	private boolean componentsLoaded = false;

	// --- Tab 3: Event Handlers ---
	private Textbox handlerFilter = new Textbox();
	private Listbox handlerStatusFilter;
	private Checkbox handlerPersistCheckbox;
	private Button btnHandlerRefresh;
	private Button btnHandlerReload;
	private Div handlerWarningBanner;
	private Label handlerWarningLabel;
	private WListbox handlersTable;
	private Vector<Vector<Object>> handlerData;
	private Vector<String> handlerColumnNames;
	private final List<HandlerRowRef> handlerRowRefs = new ArrayList<>();
	private Button btnHandlerDisableTopic;
	private Button btnHandlerDisableAll;
	private Button btnHandlerEnableTopic;
	private Button btnHandlerEnableAll;
	private boolean handlersLoaded = false;

	private record ComponentRowRef(ComponentInfo component, UnmatchedBlackListEntry unmatched) {
		boolean isUnmatched() {
			return unmatched != null;
		}
	}

	private record HandlerRowRef(EventHandlerInfo handler, UnmatchedBlackListEntry unmatched) {
		boolean isUnmatched() {
			return unmatched != null;
		}
	}

	/**
	 * Default constructor.
	 */
	public WPluginManager() {
		super();
	}

	private static String getMsg(Properties ctx, String key, String fallback) {
		String msg = Msg.getMsg(ctx, key);
		if (Util.isEmpty(msg, true) || key.equals(msg)) {
			return fallback;
		}
		return Util.cleanAmp(msg);
	}

	@Override
	protected void initForm() {
		Properties ctx = Env.getCtx();

		tabbox = new Tabbox();
		ZKUpdateUtil.setHflex(tabbox, "1");
		ZKUpdateUtil.setVflex(tabbox, "1");
		tabbox.addEventListener(Events.ON_SELECT, e -> {
			org.zkoss.zul.Tab selected = tabbox.getSelectedTab();
			if (selected == tabComponents && !componentsLoaded) {
				refreshComponentsTable();
			} else if (selected == tabEventHandlers && !handlersLoaded) {
				refreshHandlersTable();
			}
		});

		Tabs tabs = new Tabs();
		tabPlugins = new Tab(getMsg(ctx, "Plugins", "Plugins"));
		tabComponents = new Tab(getMsg(ctx, "Components", "Components"));
		tabEventHandlers = new Tab(getMsg(ctx, "EventHandlers", "Event Handlers"));
		tabs.appendChild(tabPlugins);
		tabs.appendChild(tabComponents);
		tabs.appendChild(tabEventHandlers);
		tabbox.appendChild(tabs);

		Tabpanels tabpanels = new Tabpanels();
		Tabpanel pluginsPanel = new Tabpanel();
		pluginsPanel.appendChild(buildPluginsTab(ctx));
		tabpanels.appendChild(pluginsPanel);

		Tabpanel componentsPanel = new Tabpanel();
		componentsPanel.appendChild(buildComponentsTab(ctx));
		tabpanels.appendChild(componentsPanel);

		Tabpanel handlersPanel = new Tabpanel();
		handlersPanel.appendChild(buildEventHandlersTab(ctx));
		tabpanels.appendChild(handlersPanel);

		tabbox.appendChild(tabpanels);
		this.appendChild(tabbox);
	}

	private FlexVlayout buildPluginsTab(Properties ctx) {
		FlexVlayout vbox = new FlexVlayout();
		ZKUpdateUtil.setHflex(vbox, "1");
		ZKUpdateUtil.setVflex(vbox, "1");

		fFilter.setPlaceholder(Msg.getMsg(ctx, "filter.by"));
		fFilter.addEventListener(Events.ON_CHANGE, this);
		btnRefresh = ButtonFactory.createNamedButton("Refresh");
		btnRefresh.addEventListener(Events.ON_CLICK, this);

		Hlayout hl = new Hlayout();
		hl.setValign("middle");
		hl.appendChild(fFilter);
		hl.appendChild(btnRefresh);
		vbox.appendChild(hl);

		pluginColumnNames = new Vector<String>();
		pluginColumnNames.add("");
		pluginColumnNames.add(Msg.getMsg(ctx, "Id"));
		pluginColumnNames.add(Msg.getMsg(ctx, "State"));
		pluginColumnNames.add(Msg.getCleanMsg(ctx, "Name"));
		pluginColumnNames.add(Msg.getMsg(ctx, "Version"));

		pluginsTable = ListboxFactory.newDataTableAutoSize();
		pluginData = new Vector<Vector<Object>>();
		int i = 0;
		pluginsTable.setColumnClass(i++, IDColumn.class, true); // 0-bundleId
		pluginsTable.setColumnClass(i++, Integer.class, true); // 1-bundleId
		pluginsTable.setColumnClass(i++, String.class, true); // 2-State
		pluginsTable.setColumnClass(i++, String.class, true); // 3-SymbolicName
		pluginsTable.setColumnClass(i++, String.class, true); // 4-Version
		vbox.appendChild(pluginsTable);
		ZKUpdateUtil.setVflex(pluginsTable, "1");
		ZKUpdateUtil.setHflex(pluginsTable, "1");
		refreshPluginTable();
		pluginsTable.addEventListener(Events.ON_SELECT, this);

		pluginActions = new Listbox(new KeyNamePair[] { new KeyNamePair(PLUGIN_ACTION_NONE, ""),
				new KeyNamePair(PLUGIN_ACTION_STOP, Msg.getMsg(ctx, "Stop")),
				new KeyNamePair(PLUGIN_ACTION_START, Msg.getMsg(ctx, "Start")),
				new KeyNamePair(PLUGIN_ACTION_UPDATE, Msg.getMsg(ctx, "Update")),
				new KeyNamePair(PLUGIN_ACTION_UNINSTALL, Msg.getMsg(ctx, "Uninstall")),
				new KeyNamePair(PLUGIN_ACTION_INSTALL, Msg.getMsg(ctx, "Install")) });
		pluginActions.setId("pluginActions");
		pluginActions.setRows(0);
		pluginActions.setMold("select");
		ZKUpdateUtil.setWidth(pluginActions, "200px");
		refreshActionList();
		pluginProcess = new Button(Msg.getMsg(ctx, "Process"));
		pluginProcess.addEventListener(Events.ON_CLICK, this);
		Div div = new Div();
		div.setStyle("text-align: right;");
		div.appendChild(pluginActions);
		div.appendChild(pluginProcess);
		vbox.appendChild(div);

		return vbox;
	}

	private FlexVlayout buildComponentsTab(Properties ctx) {
		FlexVlayout vbox = new FlexVlayout();
		ZKUpdateUtil.setHflex(vbox, "1");
		ZKUpdateUtil.setVflex(vbox, "1");

		compFilter.setPlaceholder(Msg.getMsg(ctx, "filter.by"));
		ZKUpdateUtil.setWidth(compFilter, "260px");
		compFilter.addEventListener(Events.ON_CHANGE, this);
		compFilter.addEventListener(Events.ON_OK, this);

		compStatusFilter = new Listbox();
		compStatusFilter.setMold("select");
		compStatusFilter.setRows(0);
		compStatusFilter.appendItem(getMsg(ctx, "All", "All"), "All");
		compStatusFilter.appendItem(getMsg(ctx, "Enabled", "Enabled"), "Enabled");
		compStatusFilter.appendItem(getMsg(ctx, "Blacklisted", "Blacklisted"), "Blacklisted");
		compStatusFilter.appendItem(getMsg(ctx, "Unmatched", "Unmatched"), "Unmatched");
		compStatusFilter.setSelectedIndex(0);
		compStatusFilter.addEventListener(Events.ON_SELECT, this);

		compPersistCheckbox = new Checkbox();
		compPersistCheckbox.setLabel(getMsg(ctx, "PersistToFile", "Persist to file"));
		compPersistCheckbox.setChecked(true);
		compPersistCheckbox.addEventListener(Events.ON_CHECK, this);

		btnCompRefresh = ButtonFactory.createNamedButton("Refresh");
		btnCompRefresh.addEventListener(Events.ON_CLICK, this);

		btnCompReload = new Button(getMsg(ctx, "ReloadFromFile", "Reload from File"));
		btnCompReload.addEventListener(Events.ON_CLICK, this);

		Hlayout hl = new Hlayout();
		hl.setValign("middle");
		hl.setSpacing("8px");
		hl.appendChild(compFilter);
		hl.appendChild(compStatusFilter);
		hl.appendChild(compPersistCheckbox);
		hl.appendChild(btnCompRefresh);
		hl.appendChild(btnCompReload);
		vbox.appendChild(hl);

		compWarningBanner = new Div();
		compWarningBanner.setStyle("padding:6px 10px;background:#fef3c7;border:1px solid #f59e0b;color:#92400e;border-radius:4px;");
		compWarningLabel = new Label();
		compWarningBanner.appendChild(compWarningLabel);
		compWarningBanner.setVisible(false);
		vbox.appendChild(compWarningBanner);

		compColumnNames = new Vector<>();
		compColumnNames.add(Msg.getCleanMsg(ctx, "Name"));
		compColumnNames.add(getMsg(ctx, "Bundle", "Bundle"));
		compColumnNames.add(Msg.getMsg(ctx, "State"));
		compColumnNames.add(getMsg(ctx, "Services", "Services"));
		compColumnNames.add(getMsg(ctx, "Status", "Status"));

		componentsTable = ListboxFactory.newDataTableAutoSize();
		compData = new Vector<>();
		for (int i = 0; i < compColumnNames.size(); i++) {
			componentsTable.setColumnClass(i, String.class, true);
		}
		ZKUpdateUtil.setHflex(componentsTable, "1");
		ZKUpdateUtil.setVflex(componentsTable, "1");
		componentsTable.addEventListener(Events.ON_SELECT, this);
		vbox.appendChild(componentsTable);

		btnCompDisable = new Button(getMsg(ctx, "Disable", "Disable"));
		btnCompDisable.addEventListener(Events.ON_CLICK, this);
		btnCompDisable.setDisabled(true);

		btnCompEnable = new Button(getMsg(ctx, "Enable", "Enable"));
		btnCompEnable.addEventListener(Events.ON_CLICK, this);
		btnCompEnable.setDisabled(true);

		Div actions = new Div();
		actions.setStyle("text-align: right; padding-top: 4px;");
		actions.appendChild(btnCompDisable);
		actions.appendChild(btnCompEnable);
		vbox.appendChild(actions);

		return vbox;
	}

	private FlexVlayout buildEventHandlersTab(Properties ctx) {
		FlexVlayout vbox = new FlexVlayout();
		ZKUpdateUtil.setHflex(vbox, "1");
		ZKUpdateUtil.setVflex(vbox, "1");

		handlerFilter.setPlaceholder(Msg.getMsg(ctx, "filter.by"));
		ZKUpdateUtil.setWidth(handlerFilter, "260px");
		handlerFilter.addEventListener(Events.ON_CHANGE, this);
		handlerFilter.addEventListener(Events.ON_OK, this);

		handlerStatusFilter = new Listbox();
		handlerStatusFilter.setMold("select");
		handlerStatusFilter.setRows(0);
		handlerStatusFilter.appendItem(getMsg(ctx, "All", "All"), "All");
		handlerStatusFilter.appendItem(getMsg(ctx, "Active", "Active"), "Active");
		handlerStatusFilter.appendItem(getMsg(ctx, "Blacklisted", "Blacklisted"), "Blacklisted");
		handlerStatusFilter.appendItem(getMsg(ctx, "Unmatched", "Unmatched"), "Unmatched");
		handlerStatusFilter.setSelectedIndex(0);
		handlerStatusFilter.addEventListener(Events.ON_SELECT, this);

		handlerPersistCheckbox = new Checkbox();
		handlerPersistCheckbox.setLabel(getMsg(ctx, "PersistToFile", "Persist to file"));
		handlerPersistCheckbox.setChecked(true);
		handlerPersistCheckbox.addEventListener(Events.ON_CHECK, this);

		btnHandlerRefresh = ButtonFactory.createNamedButton("Refresh");
		btnHandlerRefresh.addEventListener(Events.ON_CLICK, this);

		btnHandlerReload = new Button(getMsg(ctx, "ReloadFromFile", "Reload from File"));
		btnHandlerReload.addEventListener(Events.ON_CLICK, this);

		Hlayout hl = new Hlayout();
		hl.setValign("middle");
		hl.setSpacing("8px");
		hl.appendChild(handlerFilter);
		hl.appendChild(handlerStatusFilter);
		hl.appendChild(handlerPersistCheckbox);
		hl.appendChild(btnHandlerRefresh);
		hl.appendChild(btnHandlerReload);
		vbox.appendChild(hl);

		handlerWarningBanner = new Div();
		handlerWarningBanner.setStyle("padding:6px 10px;background:#fef3c7;border:1px solid #f59e0b;color:#92400e;border-radius:4px;");
		handlerWarningLabel = new Label();
		handlerWarningBanner.appendChild(handlerWarningLabel);
		handlerWarningBanner.setVisible(false);
		vbox.appendChild(handlerWarningBanner);

		handlerColumnNames = new Vector<>();
		handlerColumnNames.add(getMsg(ctx, "HandlerClass", "Handler Class"));
		handlerColumnNames.add(getMsg(ctx, "EventTopic", "Event Topic"));
		handlerColumnNames.add(getMsg(ctx, "Filter", "Filter"));
		handlerColumnNames.add(getMsg(ctx, "Status", "Status"));

		handlersTable = ListboxFactory.newDataTableAutoSize();
		handlerData = new Vector<>();
		for (int i = 0; i < handlerColumnNames.size(); i++) {
			handlersTable.setColumnClass(i, String.class, true);
		}
		ZKUpdateUtil.setHflex(handlersTable, "1");
		ZKUpdateUtil.setVflex(handlersTable, "1");
		handlersTable.addEventListener(Events.ON_SELECT, this);
		vbox.appendChild(handlersTable);

		btnHandlerDisableTopic = new Button(getMsg(ctx, "DisableTopic", "Disable Topic"));
		btnHandlerDisableTopic.addEventListener(Events.ON_CLICK, this);
		btnHandlerDisableTopic.setDisabled(true);

		btnHandlerDisableAll = new Button(getMsg(ctx, "DisableAllTopics", "Disable All (*)"));
		btnHandlerDisableAll.addEventListener(Events.ON_CLICK, this);
		btnHandlerDisableAll.setDisabled(true);

		btnHandlerEnableTopic = new Button(getMsg(ctx, "EnableTopic", "Enable Topic"));
		btnHandlerEnableTopic.addEventListener(Events.ON_CLICK, this);
		btnHandlerEnableTopic.setDisabled(true);

		btnHandlerEnableAll = new Button(getMsg(ctx, "EnableAllTopics", "Enable All (*)"));
		btnHandlerEnableAll.addEventListener(Events.ON_CLICK, this);
		btnHandlerEnableAll.setDisabled(true);

		Div actions = new Div();
		actions.setStyle("text-align: right; padding-top: 4px;");
		actions.appendChild(btnHandlerDisableTopic);
		actions.appendChild(btnHandlerDisableAll);
		actions.appendChild(btnHandlerEnableTopic);
		actions.appendChild(btnHandlerEnableAll);
		vbox.appendChild(actions);

		return vbox;
	}

	/**
	 * @param state
	 * @return Text for bundle state
	 */
	private String state(int state) {
		switch (state) {
		case Bundle.ACTIVE:
			return "ACTIVE";
		case Bundle.INSTALLED:
			return "INSTALLED";
		case Bundle.RESOLVED:
			return "RESOLVED";
		case Bundle.STARTING:
			return "STARTING";
		case Bundle.STOPPING:
			return "STOPPING";
		case Bundle.UNINSTALLED:
			return "UNINSTALLED";
		default:
			return "UNKNOWN";
		}
	}

	/**
	 * Refresh {@link #pluginActions}
	 */
	private void refreshActionList() {
		pluginActions.getItemAtIndex(PLUGIN_ACTION_UPDATE).setVisible(false); // not implemented yet
		pluginActions.getItemAtIndex(PLUGIN_ACTION_UNINSTALL).setVisible(false); // not implemented yet
		pluginActions.getItemAtIndex(PLUGIN_ACTION_INSTALL).setVisible(false); // not implemented yet
		pluginActions.getItemAtIndex(PLUGIN_ACTION_STOP).setVisible(false);
		pluginActions.getItemAtIndex(PLUGIN_ACTION_START).setVisible(false);
		pluginActions.setSelectedItem(null);
		Bundle bundle = getSelectedBundle();
		if (bundle == null)
			return;
		int state = bundle.getState();
		boolean isFragment = false;
		BundleRevision rev = bundle.adapt(BundleRevision.class);
		if (rev != null) {
			isFragment = (rev.getTypes() & BundleRevision.TYPE_FRAGMENT) != 0;
		}
		if (bundle.getBundleId() == 0) {
			// bundle 0 cannot be stopped
		} else if (state == Bundle.ACTIVE) {
			pluginActions.getItemAtIndex(PLUGIN_ACTION_STOP).setVisible(true);
		} else if (state == Bundle.RESOLVED) {
			if (!isFragment) {
				pluginActions.getItemAtIndex(PLUGIN_ACTION_START).setVisible(true);
			}
		} else if (state == Bundle.INSTALLED) {
			if (!isFragment) {
				pluginActions.getItemAtIndex(PLUGIN_ACTION_START).setVisible(true);
			}
		} else if (state == Bundle.STARTING) {
			if (!isFragment) {
				pluginActions.getItemAtIndex(PLUGIN_ACTION_START).setVisible(true);
			}
		} else if (state == Bundle.STOPPING) {
			// no options yet for stopping
		} else if (state == Bundle.UNINSTALLED) {
			// no options yet for uninstalled
		}
	}

	/**
	 * @return selected {@link Bundle}
	 */
	private Bundle getSelectedBundle() {
		Bundle retValue = null;
		int idx = pluginsTable.getSelectedIndex();
		if (idx >= 0) {
			Vector<Object> pluginVector = pluginData.get(idx);
			int pluginId = ((IDColumn) pluginVector.get(0)).getRecord_ID();
			BundleContext bundleCtx = WebUIActivator.getBundleContext();
			retValue = bundleCtx.getBundle(pluginId);
		}
		return retValue;
	}

	/**
	 * Apply selected {@link #pluginActions} to selected {@link Bundle} (from selected {@link #pluginsTable} row).
	 */
	private void processPlugin() {
		Listitem actionItem = pluginActions.getSelectedItem();
		if (actionItem != null && actionItem.getValue() instanceof Integer) {
			int action = (Integer) actionItem.getValue();
			Bundle bundle = getSelectedBundle();
			if (action == PLUGIN_ACTION_STOP && bundle != null) {
				try {
					if (log.isLoggable(Level.INFO))
						log.info("Stopping plugin " + bundle.getSymbolicName());
					bundle.stop();
				} catch (BundleException e) {
					throw new AdempiereException(e);
				}
			} else if (action == PLUGIN_ACTION_START && bundle != null) {
				try {
					if (log.isLoggable(Level.INFO))
						log.info("Starting plugin " + bundle.getSymbolicName());
					bundle.start();
				} catch (BundleException e) {
					throw new AdempiereException(e);
				}
			} else if (action == PLUGIN_ACTION_UPDATE && bundle != null) {
				// PLUGIN_ACTION_UPDATE not implemented yet
			} else if (action == PLUGIN_ACTION_UNINSTALL && bundle != null) {
				// PLUGIN_ACTION_UNINSTALL not implemented yet
			} else if (action == PLUGIN_ACTION_INSTALL && bundle != null) {
				// PLUGIN_ACTION_INSTALL not implemented yet
			}
		}
		refreshAll();
	}

	/**
	 * Refresh {@link #pluginsTable}.
	 * Bundle list is loaded from {@link BundleContext#getBundles()}.
	 */
	private void refreshPluginTable() {
		int idx = pluginsTable.getSelectedIndex();
		pluginsTable.getModel().removeAll(pluginData);
		pluginData.removeAllElements();

		BundleContext bundleCtx = WebUIActivator.getBundleContext();
		for (Bundle bundle : bundleCtx.getBundles()) {

			if (!Util.isEmpty(fFilter.getValue()) && !bundle.getSymbolicName().toUpperCase().contains(fFilter.getValue().toUpperCase()))
				continue;

			Vector<Object> line = new Vector<Object>();
			Integer bundl = Long.valueOf(bundle.getBundleId()).intValue();
			line.add(new IDColumn(bundl));
			line.add(bundl);
			line.add(state(bundle.getState()));
			line.add(bundle.getSymbolicName());
			line.add(bundle.getVersion());
			pluginData.add(line);
		}
		ListModelTable model = new ListModelTable(pluginData);
		pluginsTable.setData(model, pluginColumnNames);
		pluginsTable.setSelectedIndex(idx);
	}

	/**
	 * Call {@link #refreshPluginTable()} and {@link #refreshActionList()}.
	 */
	private void refreshAll() {
		refreshPluginTable();
		refreshActionList();
	}

	// --- Components Tab Logic ---

	private String getSelectedStatusValue(Listbox listbox) {
		Listitem item = listbox.getSelectedItem();
		return item != null && item.getValue() != null ? item.getValue().toString() : "All";
	}

	private void refreshComponentsTable() {
		componentsLoaded = true;
		String filter = compFilter.getValue() != null ? compFilter.getValue().trim() : "";
		String filterLower = filter.toLowerCase(Locale.ROOT);
		String status = getSelectedStatusValue(compStatusFilter);

		List<UnmatchedBlackListEntry> unmatched = ComponentBlackListService.getUnmatchedEntries();
		updateWarningBanner(compWarningBanner, compWarningLabel, ComponentBlackListService.BLACKLIST_FILE_NAME, unmatched);

		compData.clear();
		compRowRefs.clear();

		if ("All".equals(status) || "Unmatched".equals(status)) {
			for (UnmatchedBlackListEntry u : unmatched) {
				if (!filterLower.isEmpty() && !u.entry().toLowerCase(Locale.ROOT).contains(filterLower)) {
					continue;
				}
				Vector<Object> row = new Vector<>();
				row.add(u.entry());
				row.add("-");
				row.add("UNMATCHED");
				row.add(u.suggestions().isEmpty() ? u.reason() : u.reason() + " (Did you mean: " + String.join(", ", u.suggestions()) + "?)");
				row.add("Unmatched");
				compData.add(row);
				compRowRefs.add(new ComponentRowRef(null, u));
			}
		}

		if (!"Unmatched".equals(status)) {
			for (ComponentInfo info : ComponentBlackListService.getComponents(filter)) {
				if ("Enabled".equals(status) && (info.blacklisted() || !info.enabled())) {
					continue;
				}
				if ("Blacklisted".equals(status) && !info.blacklisted()) {
					continue;
				}
				Vector<Object> row = new Vector<>();
				row.add(info.name());
				row.add(info.bundleSymbolicName());
				row.add(info.state());
				row.add(info.serviceInterfaces().isEmpty() ? "-" : String.join(", ", info.serviceInterfaces()));
				String blStatus = info.protectedComponent()
						? "Protected"
						: (info.blacklisted()
								? (info.persisted() ? "Blacklisted (File)" : "Blacklisted (Temp)")
								: "Enabled");
				row.add(blStatus);
				compData.add(row);
				compRowRefs.add(new ComponentRowRef(info, null));
			}
		}

		componentsTable.setData(new ListModelTable(compData), compColumnNames);
		componentsTable.setSelectedIndex(-1);
		updateComponentButtons();
	}

	private ComponentRowRef getSelectedComponentRow() {
		int idx = componentsTable.getSelectedIndex();
		if (idx >= 0 && idx < compRowRefs.size()) {
			return compRowRefs.get(idx);
		}
		return null;
	}

	private void updateComponentButtons() {
		Properties ctx = Env.getCtx();
		ComponentRowRef ref = getSelectedComponentRow();
		if (ref == null) {
			btnCompDisable.setDisabled(true);
			btnCompEnable.setDisabled(true);
			btnCompEnable.setLabel(getMsg(ctx, "Enable", "Enable"));
			return;
		}
		if (ref.isUnmatched()) {
			btnCompDisable.setDisabled(true);
			btnCompEnable.setDisabled(false);
			btnCompEnable.setLabel(getMsg(ctx, "Remove", "Remove"));
			return;
		}
		ComponentInfo info = ref.component();
		btnCompEnable.setLabel(getMsg(ctx, "Enable", "Enable"));
		if (info.protectedComponent()) {
			btnCompDisable.setDisabled(true);
			btnCompEnable.setDisabled(true);
		} else if (info.blacklisted()) {
			// Allow persisting a temporarily blacklisted component when persist checkbox is checked
			btnCompDisable.setDisabled(info.persisted() || !compPersistCheckbox.isChecked());
			btnCompEnable.setDisabled(false);
		} else {
			btnCompDisable.setDisabled(false);
			btnCompEnable.setDisabled(true);
		}
	}

	private void onDisableComponent() {
		ComponentRowRef ref = getSelectedComponentRow();
		if (ref == null || ref.isUnmatched()) {
			return;
		}
		ComponentInfo info = ref.component();
		boolean persist = compPersistCheckbox.isChecked();
		String confirmMsg = "Disable component '" + info.name() + "'"
				+ (persist ? " and persist to " + ComponentBlackListService.BLACKLIST_FILE_NAME : " (temporary, in-memory only)") + "?";
		Dialog.ask(getTitle(), m_WindowNo, "", confirmMsg, ok -> {
			if (Boolean.TRUE.equals(ok)) {
				try {
					ComponentBlackListService.disableComponent(info.name(), persist);
					refreshComponentsTable();
				} catch (IllegalArgumentException | IllegalStateException e) {
					Dialog.error(m_WindowNo, "Error", e.getMessage());
				}
			}
		});
	}

	private void onEnableComponent() {
		ComponentRowRef ref = getSelectedComponentRow();
		if (ref == null) {
			return;
		}
		boolean persist = compPersistCheckbox.isChecked();
		try {
			if (ref.isUnmatched()) {
				ComponentBlackListService.removeBlackListEntry(ref.unmatched().entry(), true);
			} else {
				ComponentBlackListService.enableComponent(ref.component().name(), persist);
			}
			refreshComponentsTable();
		} catch (IllegalArgumentException | IllegalStateException e) {
			Dialog.error(m_WindowNo, "Error", e.getMessage());
		}
	}

	private void onReloadComponents() {
		try {
			ReloadResult res = ComponentBlackListService.reload();
			refreshComponentsTable();
			String summary = "Reloaded " + ComponentBlackListService.BLACKLIST_FILE_NAME
					+ "\nDisabled: " + res.newlyDisabled().size()
					+ ", Enabled: " + res.newlyEnabled().size()
					+ ", Unmatched: " + res.unmatched().size();
			Dialog.info(m_WindowNo, "", summary);
		} catch (IllegalStateException e) {
			Dialog.error(m_WindowNo, "Error", e.getMessage());
		}
	}

	// --- Event Handlers Tab Logic ---

	private void refreshHandlersTable() {
		handlersLoaded = true;
		String filter = handlerFilter.getValue() != null ? handlerFilter.getValue().trim() : "";
		String filterLower = filter.toLowerCase(Locale.ROOT);
		String status = getSelectedStatusValue(handlerStatusFilter);

		IEventManager em = EventManager.getInstance();
		List<UnmatchedBlackListEntry> unmatched = em.getUnmatchedBlackListEntries();
		updateWarningBanner(handlerWarningBanner, handlerWarningLabel, EventManager.BLACKLIST_FILE_NAME, unmatched);

		handlerData.clear();
		handlerRowRefs.clear();

		if ("All".equals(status) || "Unmatched".equals(status)) {
			for (UnmatchedBlackListEntry u : unmatched) {
				if (!filterLower.isEmpty() && !u.entry().toLowerCase(Locale.ROOT).contains(filterLower)) {
					continue;
				}
				Vector<Object> row = new Vector<>();
				row.add(u.entry());
				row.add("-");
				row.add(u.suggestions().isEmpty() ? u.reason() : u.reason() + " (Did you mean: " + String.join(", ", u.suggestions()) + "?)");
				row.add("Unmatched");
				handlerData.add(row);
				handlerRowRefs.add(new HandlerRowRef(null, u));
			}
		}

		if (!"Unmatched".equals(status)) {
			for (EventHandlerInfo info : em.getRegisteredEventHandlers()) {
				if ("Active".equals(status) && !info.active()) {
					continue;
				}
				if ("Blacklisted".equals(status) && !info.blacklisted()) {
					continue;
				}
				if (!filterLower.isEmpty()) {
					boolean matches = info.className().toLowerCase(Locale.ROOT).contains(filterLower)
							|| info.topic().toLowerCase(Locale.ROOT).contains(filterLower)
							|| info.filter().toLowerCase(Locale.ROOT).contains(filterLower);
					if (!matches) {
						continue;
					}
				}
				Vector<Object> row = new Vector<>();
				row.add(info.className());
				row.add(info.topic());
				row.add(Util.isEmpty(info.filter()) ? "-" : info.filter());
				String blStatus = info.blacklisted()
						? ((info.persisted() ? "Blacklisted (File)" : "Blacklisted (Temp)")
								+ (info.wildcardBlacklisted() ? " [*]" : ""))
						: "Active";
				row.add(blStatus);
				handlerData.add(row);
				handlerRowRefs.add(new HandlerRowRef(info, null));
			}
		}

		handlersTable.setData(new ListModelTable(handlerData), handlerColumnNames);
		handlersTable.setSelectedIndex(-1);
		updateHandlerButtons();
	}

	private HandlerRowRef getSelectedHandlerRow() {
		int idx = handlersTable.getSelectedIndex();
		if (idx >= 0 && idx < handlerRowRefs.size()) {
			return handlerRowRefs.get(idx);
		}
		return null;
	}

	private void updateHandlerButtons() {
		Properties ctx = Env.getCtx();
		HandlerRowRef ref = getSelectedHandlerRow();
		if (ref == null) {
			btnHandlerDisableTopic.setDisabled(true);
			btnHandlerDisableAll.setDisabled(true);
			btnHandlerEnableTopic.setDisabled(true);
			btnHandlerEnableAll.setDisabled(true);
			btnHandlerEnableTopic.setLabel(getMsg(ctx, "EnableTopic", "Enable Topic"));
			return;
		}
		if (ref.isUnmatched()) {
			btnHandlerDisableTopic.setDisabled(true);
			btnHandlerDisableAll.setDisabled(true);
			btnHandlerEnableTopic.setDisabled(false);
			btnHandlerEnableTopic.setLabel(getMsg(ctx, "Remove", "Remove"));
			btnHandlerEnableAll.setDisabled(true);
			return;
		}
		EventHandlerInfo info = ref.handler();
		btnHandlerEnableTopic.setLabel(getMsg(ctx, "EnableTopic", "Enable Topic"));
		if (info.blacklisted()) {
			btnHandlerDisableTopic.setDisabled(info.persisted() || !handlerPersistCheckbox.isChecked());
			btnHandlerDisableAll.setDisabled(info.wildcardBlacklisted() && info.persisted());
			btnHandlerEnableTopic.setDisabled(false);
			btnHandlerEnableAll.setDisabled(false);
		} else {
			btnHandlerDisableTopic.setDisabled(false);
			btnHandlerDisableAll.setDisabled(false);
			btnHandlerEnableTopic.setDisabled(true);
			btnHandlerEnableAll.setDisabled(true);
		}
	}

	private void onDisableHandler(boolean allTopics) {
		HandlerRowRef ref = getSelectedHandlerRow();
		if (ref == null || ref.isUnmatched()) {
			return;
		}
		EventHandlerInfo info = ref.handler();
		String topic = allTopics ? "*" : info.topic();
		boolean persist = handlerPersistCheckbox.isChecked();
		String confirmMsg = "Disable event handler '" + info.className() + "[" + topic + "]'"
				+ (persist ? " and persist to " + EventManager.BLACKLIST_FILE_NAME : " (temporary, in-memory only)") + "?";
		Dialog.ask(getTitle(), m_WindowNo, "", confirmMsg, ok -> {
			if (Boolean.TRUE.equals(ok)) {
				try {
					EventManager.getInstance().disableEventHandler(info.className(), topic, persist);
					refreshHandlersTable();
				} catch (IllegalArgumentException | IllegalStateException e) {
					Dialog.error(m_WindowNo, "Error", e.getMessage());
				}
			}
		});
	}

	private void onEnableHandler(boolean allTopics) {
		HandlerRowRef ref = getSelectedHandlerRow();
		if (ref == null) {
			return;
		}
		boolean persist = handlerPersistCheckbox.isChecked();
		try {
			if (ref.isUnmatched()) {
				EventManager.getInstance().removeEventHandlerBlackListEntry(ref.unmatched().entry(), true);
			} else {
				String topic = allTopics ? "*" : ref.handler().topic();
				EventManager.getInstance().enableEventHandler(ref.handler().className(), topic, persist);
			}
			refreshHandlersTable();
		} catch (IllegalArgumentException | IllegalStateException e) {
			Dialog.error(m_WindowNo, "Error", e.getMessage());
		}
	}

	private void onReloadHandlers() {
		try {
			EventHandlerReloadResult res = EventManager.getInstance().reloadEventHandlerBlackList();
			refreshHandlersTable();
			String summary = "Reloaded " + EventManager.BLACKLIST_FILE_NAME
					+ "\nDisabled: " + res.newlyDisabled().size()
					+ ", Enabled: " + res.newlyEnabled().size()
					+ ", Unmatched: " + res.unmatched().size();
			Dialog.info(m_WindowNo, "", summary);
		} catch (IllegalStateException e) {
			Dialog.error(m_WindowNo, "Error", e.getMessage());
		}
	}

	private void updateWarningBanner(Div banner, Label label, String fileName, List<UnmatchedBlackListEntry> unmatched) {
		if (unmatched == null || unmatched.isEmpty()) {
			banner.setVisible(false);
			label.setValue("");
			return;
		}
		StringBuilder sb = new StringBuilder();
		sb.append("Warning: ").append(unmatched.size()).append(" unmatched/malformed entry(s) in ").append(fileName).append(": ");
		int shown = Math.min(3, unmatched.size());
		for (int i = 0; i < shown; i++) {
			if (i > 0) sb.append("; ");
			UnmatchedBlackListEntry u = unmatched.get(i);
			sb.append(u.entry());
			if (!u.suggestions().isEmpty()) {
				sb.append(" -> ").append(u.suggestions().get(0));
			}
		}
		if (unmatched.size() > shown) {
			sb.append(" (+").append(unmatched.size() - shown).append(" more)");
		}
		label.setValue(sb.toString());
		banner.setVisible(true);
	}

	@Override
	public void onEvent(Event event) throws Exception {
		super.onEvent(event);

		Object target = event.getTarget();
		String name = event.getName();

		if (Events.ON_SELECT.equals(name) && target == pluginsTable) {
			refreshActionList();
		} else if (Events.ON_CHECK.equals(name) && target == compPersistCheckbox) {
			updateComponentButtons();
		} else if (Events.ON_CHECK.equals(name) && target == handlerPersistCheckbox) {
			updateHandlerButtons();
		} else if (Events.ON_CLICK.equals(name) && target == pluginProcess) {
			processPlugin();
		} else if (Events.ON_CLICK.equals(name) && target == btnRefresh) {
			refreshAll();
		} else if (Events.ON_CHANGE.equals(name) && target == fFilter) {
			pluginsTable.setSelectedIndex(-1);
			refreshAll();
		} else if ((Events.ON_CHANGE.equals(name) || Events.ON_OK.equals(name)) && target == compFilter) {
			refreshComponentsTable();
		} else if (Events.ON_SELECT.equals(name) && target == compStatusFilter) {
			refreshComponentsTable();
		} else if (Events.ON_CLICK.equals(name) && target == btnCompRefresh) {
			refreshComponentsTable();
		} else if (Events.ON_CLICK.equals(name) && target == btnCompReload) {
			onReloadComponents();
		} else if (Events.ON_SELECT.equals(name) && target == componentsTable) {
			updateComponentButtons();
		} else if (Events.ON_CLICK.equals(name) && target == btnCompDisable) {
			onDisableComponent();
		} else if (Events.ON_CLICK.equals(name) && target == btnCompEnable) {
			onEnableComponent();
		} else if ((Events.ON_CHANGE.equals(name) || Events.ON_OK.equals(name)) && target == handlerFilter) {
			refreshHandlersTable();
		} else if (Events.ON_SELECT.equals(name) && target == handlerStatusFilter) {
			refreshHandlersTable();
		} else if (Events.ON_CLICK.equals(name) && target == btnHandlerRefresh) {
			refreshHandlersTable();
		} else if (Events.ON_CLICK.equals(name) && target == btnHandlerReload) {
			onReloadHandlers();
		} else if (Events.ON_SELECT.equals(name) && target == handlersTable) {
			updateHandlerButtons();
		} else if (Events.ON_CLICK.equals(name) && target == btnHandlerDisableTopic) {
			onDisableHandler(false);
		} else if (Events.ON_CLICK.equals(name) && target == btnHandlerDisableAll) {
			onDisableHandler(true);
		} else if (Events.ON_CLICK.equals(name) && target == btnHandlerEnableTopic) {
			onEnableHandler(false);
		} else if (Events.ON_CLICK.equals(name) && target == btnHandlerEnableAll) {
			onEnableHandler(true);
		}
	}
}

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
package org.adempiere.webui.window;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.webui.ClientInfo;
import org.adempiere.webui.apps.AEnv;
import org.adempiere.webui.component.Button;
import org.adempiere.webui.component.ConfirmPanel;
import org.adempiere.webui.component.Grid;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.Listbox;
import org.adempiere.webui.component.Row;
import org.adempiere.webui.component.Rows;
import org.adempiere.webui.component.Textbox;
import org.adempiere.webui.component.ToolBarButton;
import org.adempiere.webui.component.Window;
import org.adempiere.webui.shortcut.ShortcutAction;
import org.adempiere.webui.shortcut.ShortcutKeyUtil;
import org.adempiere.webui.shortcut.ShortcutManager;
import org.adempiere.webui.shortcut.ShortcutManager.EditScope;
import org.adempiere.webui.shortcut.ShortcutRegistry;
import org.adempiere.webui.shortcut.ShortcutScope;
import org.adempiere.webui.theme.ThemeManager;
import org.adempiere.webui.util.Icon;
import org.adempiere.webui.util.ZKUpdateUtil;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.zkoss.zk.ui.Page;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.event.InputEvent;
import org.zkoss.zk.ui.util.Clients;
import org.zkoss.zul.Borderlayout;
import org.zkoss.zul.Center;
import org.zkoss.zul.Column;
import org.zkoss.zul.Columns;
import org.zkoss.zul.Div;
import org.zkoss.zul.North;
import org.zkoss.zul.South;
import org.zkoss.zul.Span;
import org.zkoss.zul.Style;

/**
 * Unified Keyboard Shortcuts cheat sheet and interactive key-capture editor modal.
 * Supports editing User Preferences and, for authorized administrators, Tenant or System defaults.
 */
public class WKeyboardShortcuts extends Window implements EventListener<Event> {

	private static final long serialVersionUID = 2L;
	private static final String ON_KEY_CAPTURE = "onKeyCapture";
	private static final String DESKTOP_OPEN_ATTR = "org.adempiere.webui.window.WKeyboardShortcuts.open";

	private final ShortcutManager manager;
	private final List<EditScope> editableScopes;
	private EditScope selectedScope = EditScope.USER;
	private final Map<String, String> workingOverrides = new LinkedHashMap<>();
	private final List<ShortcutAction> customizableActions = new ArrayList<>();

	private Listbox scopeSelector;
	private Textbox searchBox;
	private Listbox categoryFilter;
	private Button btnPresetClassic;
	private Button btnPresetModern;
	private Button btnPresetMac;
	private Button btnResetAll;
	private Rows rows;
	private Label statusLabel;
	private ConfirmPanel confirmPanel;

	private String capturingActionId;
	private String searchQuery = "";
	private boolean dirty;
	private String infoStatus;

	/**
	 * Open (or focus if already open) the Keyboard Shortcuts dialog on the current desktop.
	 */
	public static void openDialog() {
		ShortcutManager manager = ShortcutManager.getCurrent();
		if (manager == null) {
			return;
		}
		if (org.zkoss.zk.ui.Executions.getCurrent() != null) {
			Object existing = org.zkoss.zk.ui.Executions.getCurrent().getDesktop().getAttribute(DESKTOP_OPEN_ATTR);
			if (existing instanceof WKeyboardShortcuts win && win.getPage() != null) {
				win.focus();
				return;
			}
		}
		WKeyboardShortcuts win = new WKeyboardShortcuts(manager);
		win.setAttribute(Window.MODE_KEY, Mode.HIGHLIGHTED);
		AEnv.showWindow(win);
		win.focus();
	}

	public WKeyboardShortcuts(ShortcutManager manager) {
		super();
		this.manager = manager;
		this.editableScopes = manager.getEditableScopes();
		this.customizableActions.addAll(manager.getCustomizableActions());
		this.workingOverrides.putAll(manager.getOverridesForScope(selectedScope));
		initUI();
		renderRows();
	}

	private void initUI() {
		setTitle(Msg.getMsg(Env.getCtx(), "KeyboardShortcuts"));
		setBorder("normal");
		setClosable(true);
		setSizable(true);
		setMaximizable(true);
		if (ClientInfo.maxWidth(ClientInfo.SMALL_WIDTH - 1)) {
			ZKUpdateUtil.setWidth(this, "96%");
		} else if (ClientInfo.maxWidth(ClientInfo.MEDIUM_WIDTH - 1)) {
			ZKUpdateUtil.setWidth(this, "85%");
		} else {
			ZKUpdateUtil.setWidth(this, "920px");
		}
		ZKUpdateUtil.setHeight(this, "80%");
		setSclass("keyboard-shortcuts-dialog");

		Style style = new Style();
		style.setContent(
				".keyboard-shortcuts-dialog .ks-toolbar { display: flex; flex-direction: column; gap: 8px; padding: 10px 12px; border-bottom: 1px solid #e2e8f0; background: #f8fafc; }"
				+ ".keyboard-shortcuts-dialog .ks-toolbar-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }"
				+ ".keyboard-shortcuts-dialog .ks-search { flex: 1 1 200px; min-width: 160px; }"
				+ ".keyboard-shortcuts-dialog .ks-preset-btn.z-button { background: #ffffff; color: #334155; border: 1px solid #cbd5e1; box-shadow: none; font-weight: 500; padding: 4px 10px; min-height: 28px; }"
				+ ".keyboard-shortcuts-dialog .ks-preset-btn.z-button:hover { background: #f1f5f9; border-color: #94a3b8; color: #0f172a; }"
				+ ".keyboard-shortcuts-dialog .ks-scope-badge { display: inline-block; padding: 2px 7px; font-size: 10px; font-weight: 600; letter-spacing: 0.03em; color: #475569; background: #f1f5f9; border: 1px solid #e2e8f0; border-radius: 10px; }"
				+ ".keyboard-shortcuts-dialog .ks-key-box { display: inline-flex; align-items: center; gap: 3px; min-height: 28px; min-width: 130px; padding: 3px 8px; border: 1px solid #cbd5e1; border-radius: 5px; background: #ffffff; cursor: pointer; box-sizing: border-box; transition: border-color 0.15s, background-color 0.15s; }"
				+ ".keyboard-shortcuts-dialog .ks-key-box:hover { border-color: #3b82f6; background: #f8fafc; }"
				+ ".keyboard-shortcuts-dialog .ks-key-box.ks-modified { border-color: #93c5fd; background: #f0f9ff; }"
				+ ".keyboard-shortcuts-dialog .ks-key-box.ks-unbound { border-style: dashed; background: #f8fafc; color: #94a3b8; font-style: italic; font-size: 12px; }"
				+ ".keyboard-shortcuts-dialog .ks-key-box.ks-capturing { border: 2px solid #2563eb; background: #eff6ff; color: #1d4ed8; font-style: italic; font-size: 12px; }"
				+ ".keyboard-shortcuts-dialog .ks-kbd { display: inline-block; padding: 1px 6px; font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace; font-size: 12px; font-weight: 600; line-height: 1.4; color: #1e293b; background: #f8fafc; border: 1px solid #cbd5e1; border-bottom-width: 2px; border-radius: 4px; }"
				+ ".keyboard-shortcuts-dialog .ks-plus { color: #94a3b8; font-size: 11px; font-weight: 600; padding: 0 1px; }"
				+ ".keyboard-shortcuts-dialog .ks-ops { display: inline-flex; align-items: center; justify-content: center; gap: 4px; }"
				+ ".keyboard-shortcuts-dialog .ks-op-btn { padding: 3px 6px; border-radius: 4px; color: #475569; }"
				+ ".keyboard-shortcuts-dialog .ks-op-btn:hover:not([disabled]) { background: #e2e8f0; color: #0f172a; }"
				+ ".keyboard-shortcuts-dialog .ks-op-btn.ks-disabled { opacity: 0.3; pointer-events: none; }"
				+ ".keyboard-shortcuts-dialog .ks-cat-row > td { background-color: #f1f5f9 !important; border-top: 1px solid #e2e8f0; border-bottom: 1px solid #e2e8f0; padding: 6px 10px !important; }"
				+ ".keyboard-shortcuts-dialog .ks-footer { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 8px 12px; border-top: 1px solid #e2e8f0; }");
		appendChild(style);

		Borderlayout layout = new Borderlayout();
		ZKUpdateUtil.setWidth(layout, "100%");
		ZKUpdateUtil.setHeight(layout, "100%");
		appendChild(layout);

		// Top bar: scope selector (when admin), search, category filter, presets, reset all
		North north = new North();
		north.setBorder("none");
		layout.appendChild(north);

		Div topBar = new Div();
		topBar.setSclass("ks-toolbar");
		north.appendChild(topBar);

		Div filterRow = new Div();
		filterRow.setSclass("ks-toolbar-row");
		topBar.appendChild(filterRow);

		if (editableScopes.size() > 1) {
			scopeSelector = new Listbox();
			scopeSelector.setMold("select");
			for (EditScope scope : editableScopes) {
				scopeSelector.appendItem(getEditScopeLabel(scope), scope.name());
			}
			scopeSelector.setSelectedIndex(0);
			scopeSelector.addEventListener(Events.ON_SELECT, this);
			scopeSelector.addEventListener(Events.ON_FOCUS, this);
			filterRow.appendChild(scopeSelector);
		}

		searchBox = new Textbox();
		searchBox.setPlaceholder(Util.cleanAmp(Msg.getMsg(Env.getCtx(), "Search")) + "...");
		searchBox.setSclass("ks-search");
		searchBox.addEventListener(Events.ON_CHANGING, this);
		searchBox.addEventListener(Events.ON_FOCUS, this);
		filterRow.appendChild(searchBox);

		categoryFilter = new Listbox();
		categoryFilter.setMold("select");
		categoryFilter.appendItem(Msg.getMsg(Env.getCtx(), "Shortcut_AllCategories"), "");
		Set<String> categories = new LinkedHashSet<>();
		for (ShortcutAction action : customizableActions) {
			if (!Util.isEmpty(action.getCategoryKey(), true)) {
				categories.add(action.getCategoryKey());
			}
		}
		for (String catKey : categories) {
			categoryFilter.appendItem(manager.getCategoryLabel(catKey), catKey);
		}
		categoryFilter.setSelectedIndex(0);
		categoryFilter.addEventListener(Events.ON_SELECT, this);
		categoryFilter.addEventListener(Events.ON_FOCUS, this);
		filterRow.appendChild(categoryFilter);

		Div actionRow = new Div();
		actionRow.setSclass("ks-toolbar-row");
		topBar.appendChild(actionRow);

		btnPresetClassic = new Button(Msg.getMsg(Env.getCtx(), "Shortcut_PresetClassic"));
		btnPresetClassic.setSclass("ks-preset-btn");
		btnPresetClassic.addEventListener(Events.ON_CLICK, this);
		actionRow.appendChild(btnPresetClassic);

		btnPresetModern = new Button(getMsgOrFallback("Shortcut_PresetModern", "Modern (Ctrl)"));
		btnPresetModern.setSclass("ks-preset-btn");
		btnPresetModern.addEventListener(Events.ON_CLICK, this);
		actionRow.appendChild(btnPresetModern);

		btnPresetMac = new Button(Msg.getMsg(Env.getCtx(), "Shortcut_PresetMacOS"));
		btnPresetMac.setSclass("ks-preset-btn");
		btnPresetMac.addEventListener(Events.ON_CLICK, this);
		actionRow.appendChild(btnPresetMac);

		btnResetAll = new Button(Msg.getMsg(Env.getCtx(), "Shortcut_ResetAll"));
		btnResetAll.setSclass("ks-preset-btn");
		btnResetAll.addEventListener(Events.ON_CLICK, this);
		actionRow.appendChild(btnResetAll);

		// Center: grouped grid of shortcuts (vflex="true" keeps column headers pinned while body scrolls)
		Center center = new Center();
		center.setBorder("none");
		layout.appendChild(center);

		Grid grid = new Grid();
		ZKUpdateUtil.setHflex(grid, "true");
		ZKUpdateUtil.setVflex(grid, "true");
		grid.setSizedByContent(false);
		center.appendChild(grid);

		Columns columns = new Columns();
		grid.appendChild(columns);

		Column colAction = new Column(Msg.translate(Env.getCtx(), "Action"));
		colAction.setHflex("3");
		columns.appendChild(colAction);

		Column colScope = new Column(getMsgOrFallback("Shortcut_Scope", "Scope"));
		colScope.setWidth("100px");
		colScope.setAlign("center");
		columns.appendChild(colScope);

		Column colKey = new Column(Msg.translate(Env.getCtx(), "ShortcutKey"));
		colKey.setWidth("210px");
		columns.appendChild(colKey);

		Column colStatus = new Column("");
		colStatus.setHflex("2");
		columns.appendChild(colStatus);

		Column colOps = new Column("");
		colOps.setWidth("80px");
		colOps.setAlign("center");
		columns.appendChild(colOps);

		rows = new Rows();
		grid.appendChild(rows);

		// Bottom bar: status message + Save / Cancel
		South south = new South();
		south.setBorder("none");
		south.setSclass("dialog-footer");
		layout.appendChild(south);

		Div footer = new Div();
		footer.setSclass("ks-footer");
		south.appendChild(footer);

		statusLabel = new Label("");
		statusLabel.setStyle("color: #c62828; font-weight: 500; flex: 1;");
		footer.appendChild(statusLabel);

		confirmPanel = new ConfirmPanel(true);
		confirmPanel.addActionListener(this);
		footer.appendChild(confirmPanel);

		addEventListener(ON_KEY_CAPTURE, this);
		addEventListener(Events.ON_CLOSE, this);
	}

	private static String getMsgOrFallback(String adMessage, String fallback) {
		String msg = Msg.getMsg(Env.getCtx(), adMessage);
		return (Util.isEmpty(msg, true) || adMessage.equals(msg)) ? fallback : msg;
	}

	private static String getEditScopeLabel(EditScope scope) {
		return switch (scope) {
		case USER -> getMsgOrFallback("Shortcut_ScopeUser", "My Preferences");
		case TENANT -> getMsgOrFallback("Shortcut_ScopeTenant", "Tenant Default");
		case SYSTEM -> getMsgOrFallback("Shortcut_ScopeSystem", "System Default");
		};
	}

	private void selectScope(EditScope newScope) {
		stopCapture();
		selectedScope = newScope;
		workingOverrides.clear();
		workingOverrides.putAll(manager.getOverridesForScope(selectedScope));
		dirty = false;
		infoStatus = null;
		renderRows();
	}

	private void applyPresetToWorkingOverrides(Map<String, String> targetBindings) {
		Map<String, String> base = manager.getBaseBindingsForScope(selectedScope);
		workingOverrides.clear();
		for (ShortcutAction action : customizableActions) {
			String id = action.getActionId();
			String desired = targetBindings.getOrDefault(id, manager.getBuiltInDefaults().getOrDefault(id, ""));
			String baseVal = base.getOrDefault(id, "");
			if (!desired.equals(baseVal)) {
				workingOverrides.put(id, desired);
			}
		}
		dirty = true;
	}

	@Override
	public void onPageAttached(Page newpage, Page oldpage) {
		super.onPageAttached(newpage, oldpage);
		if (newpage != null) {
			newpage.getDesktop().setAttribute(DESKTOP_OPEN_ATTR, this);
			manager.pushModalScope(this);
			manager.registerHandler(ShortcutScope.MODAL, this, ShortcutRegistry.SYSTEM_ESCAPE, evt -> {
				if (capturingActionId != null) {
					stopCapture();
				} else {
					detach();
				}
				return true;
			});
		}
	}

	@Override
	public void onPageDetached(Page page) {
		stopCapture();
		manager.popModalScope(this);
		manager.unregisterHandler(this);
		if (page != null && page.getDesktop() != null) {
			page.getDesktop().removeAttribute(DESKTOP_OPEN_ATTR);
		}
		super.onPageDetached(page);
	}

	private void renderRows() {
		rows.getChildren().clear();

		Map<String, String> effective = manager.previewEffectiveBindings(selectedScope, workingOverrides);
		Map<String, String> base = manager.getBaseBindingsForScope(selectedScope);
		Map<String, List<String>> conflicts = ShortcutKeyUtil.findSameScopeConflicts(effective, manager.getActions());
		Map<String, String> globalShadows = ShortcutKeyUtil.findGlobalShadowWarnings(effective, customizableActions);
		boolean isMac = manager.isMac();

		String query = searchQuery != null ? searchQuery.trim().toLowerCase(Locale.ROOT) : "";
		Object selectedCatVal = categoryFilter.getSelectedItem() != null
				? categoryFilter.getSelectedItem().getValue()
				: null;
		String selectedCat = selectedCatVal != null ? selectedCatVal.toString() : "";

		// Group actions by category
		Map<String, List<ShortcutAction>> grouped = new LinkedHashMap<>();
		for (ShortcutAction action : customizableActions) {
			String catKey = action.getCategoryKey();
			if (!selectedCat.isEmpty() && !selectedCat.equals(catKey)) {
				continue;
			}
			String label = manager.getActionLabel(action);
			String catLabel = manager.getCategoryLabel(catKey);
			String combo = effective.getOrDefault(action.getActionId(), "");
			String displayCombo = ShortcutKeyUtil.formatForDisplay(combo, isMac);

			if (!query.isEmpty()) {
				String hay = (label + " " + catLabel + " " + displayCombo + " " + combo + " " + action.getActionId())
						.toLowerCase(Locale.ROOT);
				if (!hay.contains(query)) {
					continue;
				}
			}
			grouped.computeIfAbsent(catKey, k -> new ArrayList<>()).add(action);
		}

		String unboundText = Msg.getMsg(Env.getCtx(), "Shortcut_Unbound");
		String pressKeyText = Msg.getMsg(Env.getCtx(), "Shortcut_PressKey");
		String clearTip = Util.cleanAmp(getMsgOrFallback("Shortcut_Clear", "Clear"));
		String resetTip = Util.cleanAmp(Msg.getMsg(Env.getCtx(), "Reset"));

		for (Map.Entry<String, List<ShortcutAction>> entry : grouped.entrySet()) {
			Row headerRow = new Row();
			headerRow.setSclass("ks-cat-row");
			org.zkoss.zul.Cell headerCell = new org.zkoss.zul.Cell();
			headerCell.setColspan(5);
			Label catLbl = new Label(manager.getCategoryLabel(entry.getKey()));
			catLbl.setStyle("font-weight: 600; color: #334155;");
			headerCell.appendChild(catLbl);
			headerRow.appendChild(headerCell);
			rows.appendChild(headerRow);

			for (ShortcutAction action : entry.getValue()) {
				String id = action.getActionId();
				String combo = effective.getOrDefault(id, "");
				String baseCombo = base.getOrDefault(id, "");
				List<String> displayTokens = ShortcutKeyUtil.formatDisplayTokens(combo, isMac);
				boolean isCapturing = id.equals(capturingActionId);
				boolean isModified = !combo.equals(baseCombo);

				Row row = new Row();

				Label lblName = new Label(manager.getActionLabel(action));
				if (isModified) {
					lblName.setStyle("font-weight: 600; color: #0f172a;");
				}
				row.appendChild(lblName);

				Span scopeBadge = new Span();
				scopeBadge.setSclass("ks-scope-badge");
				scopeBadge.appendChild(new Label(action.getScope().name()));
				row.appendChild(scopeBadge);

				// Clickable keycap display
				Div keyBox = new Div();
				keyBox.setTabindex(0);
				keyBox.setTooltiptext(pressKeyText);
				if (isCapturing) {
					keyBox.setSclass("ks-key-box ks-capturing");
					keyBox.appendChild(new Label(pressKeyText));
				} else if (displayTokens.isEmpty()) {
					keyBox.setSclass("ks-key-box ks-unbound");
					keyBox.appendChild(new Label(unboundText));
				} else {
					keyBox.setSclass(isModified ? "ks-key-box ks-modified" : "ks-key-box");
					for (int i = 0; i < displayTokens.size(); i++) {
						if (i > 0 && !isMac) {
							Span plus = new Span();
							plus.setSclass("ks-plus");
							plus.appendChild(new Label("+"));
							keyBox.appendChild(plus);
						}
						Span kbd = new Span();
						kbd.setSclass("ks-kbd");
						kbd.appendChild(new Label(displayTokens.get(i)));
						keyBox.appendChild(kbd);
					}
				}
				keyBox.addEventListener(Events.ON_CLICK, evt -> startCapture(id));
				row.appendChild(keyBox);

				// Conflict / warning status column
				Div statusDiv = new Div();
				List<String> conflictIds = conflicts.get(id);
				if (conflictIds != null && !conflictIds.isEmpty()) {
					ShortcutAction other = manager.getAction(conflictIds.get(0));
					String otherLabel = other != null ? manager.getActionLabel(other) : conflictIds.get(0);
					Label err = new Label(Msg.getMsg(Env.getCtx(), "Shortcut_ConflictError",
							new Object[] { otherLabel, action.getScope().name() }));
					err.setStyle("color: #c62828; font-size: 11px; font-weight: 500;");
					statusDiv.appendChild(err);
				} else if (globalShadows.containsKey(id)) {
					ShortcutAction globalAction = manager.getAction(globalShadows.get(id));
					String globalLabel = globalAction != null ? manager.getActionLabel(globalAction) : globalShadows.get(id);
					Label warn = new Label(Msg.getMsg(Env.getCtx(), "Shortcut_GlobalShadowWarning",
							new Object[] { globalLabel }));
					warn.setStyle("color: #b45309; font-size: 11px;");
					statusDiv.appendChild(warn);
				} else if (ShortcutKeyUtil.isBrowserReserved(combo, isMac)) {
					Label warn = new Label(Msg.getMsg(Env.getCtx(), "Shortcut_BrowserReservedWarning"));
					warn.setStyle("color: #b45309; font-size: 11px;");
					statusDiv.appendChild(warn);
				}
				row.appendChild(statusDiv);

				// Compact icon buttons for Clear and Reset
				Div ops = new Div();
				ops.setSclass("ks-ops");

				ToolBarButton btnClear = createRowOpButton(Icon.ERASER, clearTip, combo.isEmpty());
				btnClear.addEventListener(Events.ON_CLICK, evt -> {
					stopCapture();
					workingOverrides.put(id, "");
					dirty = true;
					infoStatus = null;
					renderRows();
				});
				ops.appendChild(btnClear);

				ToolBarButton btnReset = createRowOpButton(Icon.RESET, resetTip, !isModified);
				btnReset.addEventListener(Events.ON_CLICK, evt -> {
					stopCapture();
					workingOverrides.remove(id);
					dirty = true;
					infoStatus = null;
					renderRows();
				});
				ops.appendChild(btnReset);
				row.appendChild(ops);

				rows.appendChild(row);
			}
		}

		// Update conflict banner and Save button state
		boolean hasConflicts = !conflicts.isEmpty();
		confirmPanel.getOKButton().setDisabled(hasConflicts);
		if (hasConflicts) {
			statusLabel.setStyle("color: #c62828; font-weight: 500; flex: 1;");
			statusLabel.setValue(Msg.getMsg(Env.getCtx(), "Shortcut_ConflictsCannotSave"));
		} else if (!Util.isEmpty(infoStatus, true)) {
			statusLabel.setStyle("color: #1d4ed8; font-weight: 500; flex: 1;");
			statusLabel.setValue(infoStatus);
		} else {
			statusLabel.setValue("");
		}
	}

	private static ToolBarButton createRowOpButton(String iconName, String tooltip, boolean disabled) {
		ToolBarButton btn = new ToolBarButton();
		if (ThemeManager.isUseFontIconForImage()) {
			btn.setIconSclass(Icon.getIconSclass(iconName));
		} else {
			btn.setLabel(tooltip);
		}
		btn.setTooltiptext(tooltip);
		btn.setDisabled(disabled);
		btn.setSclass(disabled ? "ks-op-btn ks-disabled" : "ks-op-btn");
		return btn;
	}

	private void startCapture(String actionId) {
		capturingActionId = actionId;
		manager.setCaptureMode(true);
		renderRows();
		String wgtUuid = getUuid();
		String js = "(function(){"
				+ "if(window._idShortcutCaptureFn){document.removeEventListener('keydown',window._idShortcutCaptureFn,true);}"
				+ "window._idShortcutCaptureFn=function(e){"
				+ "if(e.isComposing||e.keyCode===229)return;"
				+ "var k=e.key||'';"
				+ "if(k==='Shift'||k==='Control'||k==='Alt'||k==='Meta')return;"
				+ "e.preventDefault();e.stopPropagation();"
				+ "if(k==='Escape'){"
				+ "document.removeEventListener('keydown',window._idShortcutCaptureFn,true);window._idShortcutCaptureFn=null;"
				+ "zAu.send(new zk.Event(zk.Widget.$('" + wgtUuid + "'),'" + ON_KEY_CAPTURE + "',{combo:'',cancelled:true},{toServer:true}));"
				+ "return false;}"
				+ "var combo=(zkforge&&zkforge.keylistener&&zkforge.keylistener.KeyListener.normalizeEvent)"
				+ "?zkforge.keylistener.KeyListener.normalizeEvent(e):'';"
				+ "if(!combo)return false;"
				+ "document.removeEventListener('keydown',window._idShortcutCaptureFn,true);window._idShortcutCaptureFn=null;"
				+ "zAu.send(new zk.Event(zk.Widget.$('" + wgtUuid + "'),'" + ON_KEY_CAPTURE + "',{combo:combo,cancelled:false},{toServer:true}));"
				+ "return false;};"
				+ "document.addEventListener('keydown',window._idShortcutCaptureFn,true);"
				+ "})();";
		Clients.evalJavaScript(js);
	}

	private void stopCapture() {
		if (capturingActionId != null) {
			capturingActionId = null;
			manager.setCaptureMode(false);
			Clients.evalJavaScript("if(window._idShortcutCaptureFn){document.removeEventListener('keydown',window._idShortcutCaptureFn,true);window._idShortcutCaptureFn=null;}");
		}
	}

	private void confirmSwitchScope(EditScope newScope) {
		if (newScope == selectedScope) {
			return;
		}
		if (!dirty) {
			selectScope(newScope);
			return;
		}
		Dialog.ask(0, "SaveChanges?", getEditScopeLabel(selectedScope), confirmed -> {
			if (confirmed) {
				try {
					manager.saveOverrides(selectedScope, workingOverrides);
					selectScope(newScope);
				} catch (IllegalArgumentException | SecurityException | AdempiereException ex) {
					statusLabel.setStyle("color: #c62828; font-weight: 500; flex: 1;");
					statusLabel.setValue(ex.getMessage());
					if (scopeSelector != null) {
						scopeSelector.setSelectedIndex(editableScopes.indexOf(selectedScope));
					}
				}
			} else {
				selectScope(newScope);
			}
		});
	}

	@Override
	public void onEvent(Event event) throws Exception {
		if (scopeSelector != null && event.getTarget() == scopeSelector && Events.ON_SELECT.equals(event.getName())) {
			if (scopeSelector.getSelectedItem() != null) {
				Object scopeVal = scopeSelector.getSelectedItem().getValue();
				if (scopeVal != null) {
					EditScope next = EditScope.valueOf(scopeVal.toString());
					confirmSwitchScope(next);
				}
			}
		} else if (event.getTarget() == searchBox && Events.ON_CHANGING.equals(event.getName())) {
			if (event instanceof InputEvent ie) {
				searchQuery = ie.getValue() != null ? ie.getValue() : "";
			}
			renderRows();
		} else if ((event.getTarget() == searchBox || event.getTarget() == categoryFilter
				|| (scopeSelector != null && event.getTarget() == scopeSelector))
				&& Events.ON_FOCUS.equals(event.getName())) {
			if (capturingActionId != null) {
				stopCapture();
				renderRows();
			}
		} else if (event.getTarget() == categoryFilter && Events.ON_SELECT.equals(event.getName())) {
			renderRows();
		} else if (event.getTarget() == btnPresetClassic) {
			stopCapture();
			applyPresetToWorkingOverrides(manager.getBuiltInDefaults());
			infoStatus = btnPresetClassic.getLabel() + " (" + getEditScopeLabel(selectedScope) + ")";
			renderRows();
		} else if (event.getTarget() == btnPresetModern) {
			stopCapture();
			applyPresetToWorkingOverrides(ShortcutKeyUtil.getModernPreset());
			infoStatus = btnPresetModern.getLabel() + " (" + getEditScopeLabel(selectedScope) + ")";
			renderRows();
		} else if (event.getTarget() == btnPresetMac) {
			stopCapture();
			applyPresetToWorkingOverrides(ShortcutKeyUtil.getMacOSPreset());
			infoStatus = btnPresetMac.getLabel() + " (" + getEditScopeLabel(selectedScope) + ")";
			renderRows();
		} else if (event.getTarget() == btnResetAll) {
			stopCapture();
			workingOverrides.clear();
			dirty = true;
			infoStatus = btnResetAll.getLabel() + " (" + getEditScopeLabel(selectedScope) + ")";
			renderRows();
		} else if (ON_KEY_CAPTURE.equals(event.getName())) {
			String actionId = capturingActionId;
			stopCapture();
			if (actionId != null && event.getData() instanceof Map<?, ?> data) {
				boolean cancelled = Boolean.TRUE.equals(data.get("cancelled"));
				String combo = data.get("combo") != null ? data.get("combo").toString() : "";
				if (!cancelled && !combo.isEmpty()) {
					String norm = ShortcutKeyUtil.normalizeOrEmpty(combo);
					if (!norm.isEmpty()) {
						workingOverrides.put(actionId, norm);
						dirty = true;
						infoStatus = null;
					}
				}
			}
			renderRows();
		} else if (event.getTarget() == confirmPanel.getOKButton()) {
			stopCapture();
			try {
				manager.saveOverrides(selectedScope, workingOverrides);
				dirty = false;
				detach();
			} catch (IllegalArgumentException | SecurityException | AdempiereException ex) {
				statusLabel.setStyle("color: #c62828; font-weight: 500; flex: 1;");
				statusLabel.setValue(ex.getMessage());
			}
		} else if (event.getTarget() == confirmPanel.getButton(ConfirmPanel.A_CANCEL) || Events.ON_CLOSE.equals(event.getName())) {
			stopCapture();
			detach();
		}
	}
}

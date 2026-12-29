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

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

import org.adempiere.webui.ClientInfo;
import org.adempiere.webui.IWebClient;
import org.adempiere.webui.LayoutUtils;
import org.adempiere.webui.apps.GlobalSearch;
import org.adempiere.webui.session.SessionManager;
import org.compiere.model.MRole;
import org.compiere.model.MSysConfig;
import org.compiere.model.MUserPreference;
import org.compiere.model.Query;
import org.compiere.util.CLogger;
import org.compiere.util.CacheMgt;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.zkforge.keylistener.Keylistener;
import org.zkoss.json.JSONArray;
import org.zkoss.json.JSONObject;
import org.zkoss.json.JSONValue;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.HtmlBasedComponent;
import org.zkoss.zk.ui.sys.ComponentCtrl;

/**
 * Per-Desktop manager for semantic keyboard shortcuts, binding resolution, scope routing,
 * dynamic tooltip updates, and client synchronization via {@link Keylistener}.
 */
public class ShortcutManager {

	private static final CLogger log = CLogger.getCLogger(ShortcutManager.class);
	/** Maximum length of {@code AD_SysConfig.Value} column (VARCHAR(4000) / VARCHAR2(4000 CHAR)). */
	private static final int MAX_SYSCONFIG_VALUE_LENGTH = 4000;

	/**
	 * Administrative/user editing level for shortcut overrides.
	 */
	public enum EditScope {
		/** Current user's personal preference ({@code AD_UserPreference.ShortcutKeys}). */
		USER,
		/** Current tenant's default overrides ({@code AD_SysConfig} {@code ZK_SHORTCUT_KEYS} for current {@code AD_Client_ID}). */
		TENANT,
		/** System-wide default overrides ({@code AD_SysConfig} {@code ZK_SHORTCUT_KEYS} for {@code AD_Client_ID = 0}). */
		SYSTEM
	}

	private final Keylistener keyListener;
	private final Map<String, ShortcutAction> actions = new LinkedHashMap<>();
	private final Map<String, String> builtInDefaults = new LinkedHashMap<>();
	private final Map<String, String> systemOverrides = new LinkedHashMap<>();
	private final Map<String, String> tenantOverrides = new LinkedHashMap<>();
	private final Map<String, String> defaultBindings = new LinkedHashMap<>();
	private final Map<String, String> userOverrides = new LinkedHashMap<>();
	private final Map<String, String> effectiveBindings = new LinkedHashMap<>();

	private final List<HandlerRegistration> handlers = new ArrayList<>();
	private final Deque<WeakReference<Component>> modalStack = new ArrayDeque<>();
	private final Deque<QuickGridEntry> quickGridStack = new ArrayDeque<>();
	private ShortcutScope activeTabScope;
	private WeakReference<Component> activeTabOwner;

	private final List<TooltipBinding> tooltipBindings = new ArrayList<>();
	private final List<PlaceholderBinding> placeholderBindings = new ArrayList<>();

	private boolean captureMode;
	private boolean isMac;

	/**
	 * @return current desktop's {@link ShortcutManager}, or null if unavailable
	 */
	public static ShortcutManager getCurrent() {
		IWebClient app = SessionManager.getSessionApplication();
		return app != null ? app.getShortcutManager() : null;
	}

	/**
	 * Create a ShortcutManager attached to the desktop's {@link Keylistener}.
	 * @param keyListener upgraded desktop key listener transport
	 */
	public ShortcutManager(Keylistener keyListener) {
		this.keyListener = keyListener;
		this.isMac = ClientInfo.isMac();
		if (this.keyListener != null) {
			this.keyListener.addEventListener(ShortcutEvent.ON_SHORTCUT, event -> {
				if (event instanceof ShortcutEvent se) {
					dispatch(se);
				}
			});
		}
		reload();
	}

	/**
	 * @return underlying {@link Keylistener} transport
	 */
	public Keylistener getKeylistener() {
		return keyListener;
	}

	/**
	 * @return true if the client browser is on macOS
	 */
	public boolean isMac() {
		return isMac;
	}

	/**
	 * Reload action definitions, SysConfig defaults, and user overrides, then push config to client.
	 */
	public void reload() {
		actions.clear();
		actions.putAll(ShortcutRegistry.getAllActions());
		isMac = ClientInfo.isMac();

		int clientId = Env.getAD_Client_ID(Env.getCtx());
		int userId = Env.getAD_User_ID(Env.getCtx());

		builtInDefaults.clear();
		for (ShortcutAction action : actions.values()) {
			builtInDefaults.put(action.getActionId(), action.getDefaultBinding());
		}

		systemOverrides.clear();
		systemOverrides.putAll(parseOverridesJson(getSysConfigValueExact(0)));

		tenantOverrides.clear();
		if (clientId > 0) {
			tenantOverrides.putAll(parseOverridesJson(getSysConfigValueExact(clientId)));
		}

		MUserPreference pref = MUserPreference.getUserPreference(userId, clientId);
		Map<String, String> savedUserOverrides = pref != null ? parseOverridesJson(pref.getShortcutKeys()) : Collections.emptyMap();

		defaultBindings.clear();
		userOverrides.clear();
		userOverrides.putAll(savedUserOverrides);

		for (ShortcutAction action : actions.values()) {
			String id = action.getActionId();
			String base = builtInDefaults.getOrDefault(id, "");
			if (action.isCustomizable()) {
				if (systemOverrides.containsKey(id))
					base = systemOverrides.get(id);
				if (tenantOverrides.containsKey(id))
					base = tenantOverrides.get(id);
			}
			defaultBindings.put(id, base);
		}

		recomputeEffectiveBindings();
		syncToClient();
		refreshTooltips();
	}

	private MSysConfig getSysConfigRecordExact(int clientId) {
		return new Query(Env.getCtx(), MSysConfig.Table_Name, "Name=? AND AD_Client_ID=? AND AD_Org_ID=0", null)
				.setParameters(MSysConfig.ZK_SHORTCUT_KEYS, clientId)
				.firstOnly();
	}

	private String getSysConfigValueExact(int clientId) {
		MSysConfig cfg = getSysConfigRecordExact(clientId);
		return (cfg != null && cfg.isActive()) ? cfg.getValue() : "";
	}

	/**
	 * @return true if the current role can edit tenant-level {@code ZK_SHORTCUT_KEYS}
	 */
	public boolean canEditTenantDefaults() {
		int clientId = Env.getAD_Client_ID(Env.getCtx());
		if (clientId <= 0)
			return false;
		MSysConfig sysCfg = getSysConfigRecordExact(0);
		if (sysCfg != null && MSysConfig.CONFIGURATIONLEVEL_System.equals(sysCfg.getConfigurationLevel()))
			return false;
		return canEditSysConfig(clientId);
	}

	/**
	 * @return true if the current role can edit system-level {@code ZK_SHORTCUT_KEYS}
	 */
	public boolean canEditSystemDefaults() {
		int clientId = Env.getAD_Client_ID(Env.getCtx());
		if (clientId != 0)
			return false;
		return canEditSysConfig(0);
	}

	private boolean canEditSysConfig(int clientId) {
		MRole role = MRole.getDefault();
		if (role == null)
			return false;
		int windowId = Env.getZoomWindowID(MSysConfig.Table_ID, 0);
		if (windowId <= 0)
			return false;
		Boolean access = role.getWindowAccess(windowId);
		return Boolean.TRUE.equals(access) && role.canUpdate(clientId, 0, MSysConfig.Table_ID, 0, false);
	}

	/**
	 * @return list of edit scopes available to the current user/role
	 */
	public List<EditScope> getEditableScopes() {
		List<EditScope> scopes = new ArrayList<>();
		scopes.add(EditScope.USER);
		if (canEditTenantDefaults()) {
			scopes.add(EditScope.TENANT);
		}
		if (canEditSystemDefaults()) {
			scopes.add(EditScope.SYSTEM);
		}
		return scopes;
	}

	/**
	 * @return unmodifiable map of built-in defaults (core + AD_ToolBarButton + IShortcutProvider)
	 */
	public Map<String, String> getBuiltInDefaults() {
		return Collections.unmodifiableMap(builtInDefaults);
	}

	/**
	 * @param scope edit scope
	 * @return unmodifiable map of saved overrides for the given scope
	 */
	public Map<String, String> getOverridesForScope(EditScope scope) {
		return switch (scope) {
		case SYSTEM -> Collections.unmodifiableMap(systemOverrides);
		case TENANT -> Collections.unmodifiableMap(tenantOverrides);
		case USER -> Collections.unmodifiableMap(userOverrides);
		};
	}

	/**
	 * Compute the inherited base bindings for a given edit scope (excluding that scope's own overrides).
	 * @param scope edit scope
	 * @return map of {@code actionId -> canonicalCombo}
	 */
	public Map<String, String> getBaseBindingsForScope(EditScope scope) {
		Map<String, String> base = new LinkedHashMap<>();
		for (ShortcutAction action : actions.values()) {
			String id = action.getActionId();
			String val = builtInDefaults.getOrDefault(id, "");
			if (action.isCustomizable()) {
				if (scope == EditScope.TENANT || scope == EditScope.USER) {
					if (systemOverrides.containsKey(id))
						val = systemOverrides.get(id);
				}
				if (scope == EditScope.USER) {
					if (tenantOverrides.containsKey(id))
						val = tenantOverrides.get(id);
				}
			}
			base.put(id, val != null ? val : "");
		}
		return base;
	}

	/**
	 * @param scope edit scope
	 * @return true if the inherited base layer for {@code scope} differs from built-in defaults
	 */
	public boolean hasInheritedOverrides(EditScope scope) {
		if (scope == EditScope.SYSTEM)
			return false;
		Map<String, String> base = getBaseBindingsForScope(scope);
		for (ShortcutAction action : actions.values()) {
			if (!action.isCustomizable())
				continue;
			String id = action.getActionId();
			if (!base.getOrDefault(id, "").equals(builtInDefaults.getOrDefault(id, ""))) {
				return true;
			}
		}
		return false;
	}

	private void recomputeEffectiveBindings() {
		effectiveBindings.clear();
		for (ShortcutAction action : actions.values()) {
			String id = action.getActionId();
			String binding = defaultBindings.getOrDefault(id, "");
			if (action.isCustomizable() && userOverrides.containsKey(id)) {
				binding = userOverrides.get(id);
			}
			effectiveBindings.put(id, binding != null ? binding : "");
		}
	}

	/**
	 * Resolve effective bindings given candidate user overrides without mutating manager state.
	 * @param candidateOverrides map of {@code actionId -> canonicalCombo} (empty string unbinds)
	 * @return effective map of {@code actionId -> canonicalCombo}
	 */
	public Map<String, String> previewEffectiveBindings(Map<String, String> candidateOverrides) {
		return previewEffectiveBindings(EditScope.USER, candidateOverrides);
	}

	/**
	 * Resolve effective bindings for an edit scope given candidate overrides without mutating manager state.
	 * @param scope edit scope
	 * @param candidateOverrides map of {@code actionId -> canonicalCombo} (empty string unbinds)
	 * @return effective map of {@code actionId -> canonicalCombo}
	 */
	public Map<String, String> previewEffectiveBindings(EditScope scope, Map<String, String> candidateOverrides) {
		Map<String, String> base = getBaseBindingsForScope(scope);
		Map<String, String> preview = new LinkedHashMap<>();
		for (ShortcutAction action : actions.values()) {
			String id = action.getActionId();
			String binding = base.getOrDefault(id, "");
			if (action.isCustomizable() && candidateOverrides != null && candidateOverrides.containsKey(id)) {
				binding = ShortcutKeyUtil.normalizeOrEmpty(candidateOverrides.get(id));
			}
			preview.put(id, binding != null ? binding : "");
		}
		return preview;
	}

	/**
	 * Validate and persist user shortcut overrides to {@code AD_UserPreference.ShortcutKeys},
	 * update client config, and refresh all bound tooltips/placeholders live.
	 *
	 * @param newOverrides map of {@code actionId -> canonicalCombo} (empty string unbinds)
	 * @throws IllegalArgumentException if same-scope conflicts exist or a binding is malformed
	 */
	public void saveUserOverrides(Map<String, String> newOverrides) {
		saveOverrides(EditScope.USER, newOverrides);
	}

	/**
	 * Validate and persist shortcut overrides for the specified {@link EditScope}.
	 *
	 * @param scope edit scope ({@link EditScope#USER}, {@link EditScope#TENANT}, or {@link EditScope#SYSTEM})
	 * @param newOverrides map of {@code actionId -> canonicalCombo} (empty string unbinds)
	 * @throws SecurityException if the current role lacks permission to edit the target scope
	 * @throws IllegalArgumentException if same-scope conflicts exist or a binding is malformed
	 */
	public void saveOverrides(EditScope scope, Map<String, String> newOverrides) {
		if (scope == EditScope.TENANT && !canEditTenantDefaults()) {
			throw new SecurityException(Msg.getMsg(Env.getCtx(), "AccessTableNoUpdate"));
		}
		if (scope == EditScope.SYSTEM && !canEditSystemDefaults()) {
			throw new SecurityException(Msg.getMsg(Env.getCtx(), "AccessTableNoUpdate"));
		}

		Map<String, String> base = getBaseBindingsForScope(scope);
		Map<String, String> cleaned = new LinkedHashMap<>();
		if (newOverrides != null) {
			for (Map.Entry<String, String> entry : newOverrides.entrySet()) {
				String actionId = entry.getKey();
				ShortcutAction action = actions.get(actionId);
				if (action == null || !action.isCustomizable())
					continue;
				String normalized = ShortcutKeyUtil.normalize(entry.getValue());
				String def = base.getOrDefault(actionId, "");
				// Store only differences from the inherited base layer
				if (!normalized.equals(def)) {
					cleaned.put(actionId, normalized);
				}
			}
		}

		Map<String, String> candidate = previewEffectiveBindings(scope, cleaned);
		Map<String, List<String>> conflicts = ShortcutKeyUtil.findSameScopeConflicts(candidate, actions.values());
		if (!conflicts.isEmpty()) {
			throw new IllegalArgumentException(Msg.getMsg(Env.getCtx(), "Shortcut_ConflictsCannotSave"));
		}

		int clientId = Env.getAD_Client_ID(Env.getCtx());
		if (scope == EditScope.USER) {
			int userId = Env.getAD_User_ID(Env.getCtx());
			MUserPreference pref = MUserPreference.getUserPreference(userId, clientId);
			pref.setShortcutKeys(cleaned.isEmpty() ? null : toOverridesJson(cleaned));
			pref.saveEx();
			userOverrides.clear();
			userOverrides.putAll(cleaned);
			recomputeEffectiveBindings();
			syncToClient();
			refreshTooltips();
		} else {
			int targetClientId = scope == EditScope.SYSTEM ? 0 : clientId;
			saveSysConfigOverrides(targetClientId, cleaned);
			reload();
		}
	}

	private void saveSysConfigOverrides(int targetClientId, Map<String, String> cleaned) {
		MSysConfig cfg = getSysConfigRecordExact(targetClientId);
		if (cleaned.isEmpty()) {
			if (targetClientId > 0) {
				if (cfg != null) {
					cfg.deleteEx(true);
				}
			} else if (cfg != null) {
				cfg.setValue("{}");
				cfg.setIsActive(true);
				cfg.saveEx();
			}
		} else {
			String json = toOverridesJson(cleaned);
			if (json.length() > MAX_SYSCONFIG_VALUE_LENGTH) {
				throw new IllegalArgumentException(Msg.getElement(Env.getCtx(), MSysConfig.COLUMNNAME_Value)
						+ " > " + MAX_SYSCONFIG_VALUE_LENGTH + " (" + json.length() + ")");
			}
			if (cfg == null) {
				cfg = new MSysConfig(Env.getCtx(), 0, null);
				cfg.set_ValueNoCheck("AD_Client_ID", targetClientId);
				cfg.setAD_Org_ID(0);
				cfg.setName(MSysConfig.ZK_SHORTCUT_KEYS);
				cfg.setConfigurationLevel(MSysConfig.CONFIGURATIONLEVEL_Client);
				cfg.setEntityType("U");
				cfg.setDescription("JSON map of System or Tenant default keyboard shortcut overrides");
			}
			cfg.setIsActive(true);
			cfg.setValue(json);
			cfg.saveEx();
		}
		CacheMgt.get().reset(MSysConfig.Table_Name);
	}

	/**
	 * Clear all user shortcut overrides and revert to System/Tenant defaults.
	 */
	public void resetUserOverrides() {
		saveUserOverrides(Collections.emptyMap());
	}

	/**
	 * @return all registered actions
	 */
	public Collection<ShortcutAction> getActions() {
		return Collections.unmodifiableCollection(actions.values());
	}

	/**
	 * @return all customizable actions
	 */
	public List<ShortcutAction> getCustomizableActions() {
		List<ShortcutAction> list = new ArrayList<>();
		for (ShortcutAction action : actions.values()) {
			if (action.isCustomizable())
				list.add(action);
		}
		return list;
	}

	/**
	 * @param actionId action ID
	 * @return {@link ShortcutAction} or null
	 */
	public ShortcutAction getAction(String actionId) {
		return actions.get(actionId);
	}

	/**
	 * @return unmodifiable map of default bindings (after System/Tenant SysConfig)
	 */
	public Map<String, String> getDefaultBindings() {
		return Collections.unmodifiableMap(defaultBindings);
	}

	/**
	 * @return unmodifiable map of user overrides
	 */
	public Map<String, String> getUserOverrides() {
		return Collections.unmodifiableMap(userOverrides);
	}

	/**
	 * @return unmodifiable map of current effective bindings
	 */
	public Map<String, String> getEffectiveBindings() {
		return Collections.unmodifiableMap(effectiveBindings);
	}

	/**
	 * @param actionId action ID
	 * @return canonical binding string, or {@code ""} if unbound
	 */
	public String getBinding(String actionId) {
		return effectiveBindings.getOrDefault(actionId, "");
	}

	/**
	 * @param actionId action ID
	 * @return OS-formatted display label for the active binding, or {@code ""} if unbound
	 */
	public String getDisplayBinding(String actionId) {
		return ShortcutKeyUtil.formatForDisplay(getBinding(actionId), isMac);
	}

	/**
	 * Resolve a localized human-readable label for a shortcut action.
	 */
	public String getActionLabel(ShortcutAction action) {
		if (action == null)
			return "";
		String msg = Util.cleanAmp(Msg.getMsg(Env.getCtx(), action.getLabelKey()));
		if (Util.isEmpty(msg, true) || msg.equals(action.getLabelKey())) {
			if (!Util.isEmpty(action.getLabelFallback(), true))
				return action.getLabelFallback();
		}
		return msg;
	}

	/**
	 * Resolve a localized category label.
	 */
	public String getCategoryLabel(String categoryKey) {
		if (Util.isEmpty(categoryKey, true))
			return "";
		String msg = Msg.getMsg(Env.getCtx(), categoryKey);
		return Util.isEmpty(msg, true) ? categoryKey : msg;
	}

	/**
	 * Enable or disable key-capture mode (suspends shortcut interception while user records a key combo).
	 */
	public void setCaptureMode(boolean captureMode) {
		if (this.captureMode != captureMode) {
			this.captureMode = captureMode;
			if (keyListener != null) {
				keyListener.setCaptureMode(captureMode);
			}
		}
	}

	public boolean isCaptureMode() {
		return captureMode;
	}

	/**
	 * Register a scoped shortcut handler bound to an owner component's lifecycle.
	 * Automatically unregisters on {@code afterPageDetached}.
	 *
	 * @param scope scope of the handler
	 * @param owner owning ZK component (used for visibility check and automatic cleanup)
	 * @param actionIds set of action IDs handled (or empty set to receive all actions in that scope)
	 * @param handler handler callback
	 */
	public void registerHandler(ShortcutScope scope, Component owner, Set<String> actionIds, IShortcutHandler handler) {
		if (owner == null || handler == null)
			return;
		HandlerRegistration reg = new HandlerRegistration(scope, owner, actionIds, handler);
		handlers.add(reg);
		attachDetachCallback(owner, () -> unregisterHandler(owner));
		if (scope == ShortcutScope.MODAL || ((scope == ShortcutScope.WINDOW || scope == ShortcutScope.INFO) && !isInsideDesktopTabpanel(owner))) {
			syncToClient();
		}
	}

	/**
	 * Register a handler for a single action ID.
	 */
	public void registerHandler(ShortcutScope scope, Component owner, String actionId, IShortcutHandler handler) {
		registerHandler(scope, owner, Collections.singleton(actionId), handler);
	}

	/**
	 * Remove all handler registrations owned by {@code owner}.
	 */
	public void unregisterHandler(Component owner) {
		if (owner == null)
			return;
		boolean needsSync = false;
		for (Iterator<HandlerRegistration> it = handlers.iterator(); it.hasNext();) {
			HandlerRegistration reg = it.next();
			Component o = reg.ownerRef.get();
			if (o == null || o == owner) {
				if (reg.scope == ShortcutScope.MODAL || ((reg.scope == ShortcutScope.WINDOW || reg.scope == ShortcutScope.INFO) && (o == null || !isInsideDesktopTabpanel(o)))) {
					needsSync = true;
				}
				it.remove();
			}
		}
		if (needsSync) {
			syncToClient();
		}
	}

	/**
	 * Push a modal component onto the modal scope stack (blocks underlying tab shortcuts).
	 */
	public void pushModalScope(Component modalOwner) {
		if (modalOwner == null)
			return;
		modalStack.removeIf(ref -> ref.get() == null || ref.get() == modalOwner);
		modalStack.push(new WeakReference<>(modalOwner));
		attachDetachCallback(modalOwner, () -> popModalScope(modalOwner));
		syncToClient();
	}

	/**
	 * Pop a modal component from the modal scope stack.
	 */
	public void popModalScope(Component modalOwner) {
		if (modalOwner == null)
			return;
		boolean changed = modalStack.removeIf(ref -> ref.get() == null || ref.get() == modalOwner);
		if (changed) {
			syncToClient();
		}
	}

	/**
	 * Activate a {@link ShortcutScope#QUICKGRID} handler (supports nested Quick Forms).
	 */
	public void activateQuickGridScope(Component qgvOwner, IShortcutHandler handler) {
		if (qgvOwner == null || handler == null)
			return;
		quickGridStack.removeIf(e -> e.ownerRef.get() == null || e.ownerRef.get() == qgvOwner);
		quickGridStack.push(new QuickGridEntry(qgvOwner, handler));
		attachDetachCallback(qgvOwner, () -> deactivateQuickGridScope(qgvOwner));
		syncToClient();
	}

	/**
	 * Deactivate a {@link ShortcutScope#QUICKGRID} handler, restoring any parent Quick Form below it.
	 */
	public void deactivateQuickGridScope(Component qgvOwner) {
		if (qgvOwner == null)
			return;
		boolean changed = quickGridStack.removeIf(e -> e.ownerRef.get() == null || e.ownerRef.get() == qgvOwner);
		if (changed) {
			syncToClient();
		}
	}

	/**
	 * Update the currently selected desktop tab scope so only relevant scopes are active on the client.
	 */
	public void setActiveTabScope(ShortcutScope scope, Component tabOwner) {
		this.activeTabScope = scope;
		this.activeTabOwner = tabOwner != null ? new WeakReference<>(tabOwner) : null;
		syncToClient();
	}

	/**
	 * Dispatch a semantic {@link ShortcutEvent} top-down through the active scope stack.
	 */
	public void dispatch(ShortcutEvent event) {
		if (event == null || captureMode)
			return;

		String actionId = event.getActionId();
		// Prune dead modal references
		modalStack.removeIf(ref -> ref.get() == null || ref.get().getPage() == null);
		quickGridStack.removeIf(e -> e.ownerRef.get() == null || e.ownerRef.get().getPage() == null);

		// 1. Topmost modal scope (only handles MODAL handlers; blocks tab shortcuts for ESC etc.)
		if (!modalStack.isEmpty()) {
			Component topModal = modalStack.peek().get();
			if (dispatchToOwner(ShortcutScope.MODAL, topModal, actionId, event)) {
				return;
			}
			// Do not let ESC or window shortcuts leak through an open modal dialog
			if (ShortcutRegistry.SYSTEM_ESCAPE.equals(actionId) || event.getScope() != ShortcutScope.GLOBAL) {
				return;
			}
		}

		// 2. Active QuickGridView scope (shadows WINDOW)
		if (!quickGridStack.isEmpty() && event.getScope() == ShortcutScope.QUICKGRID) {
			QuickGridEntry top = quickGridStack.peek();
			Component owner = top.ownerRef.get();
			if (owner != null && owner.getPage() != null && LayoutUtils.isReallyVisible(owner)) {
				if (top.handler.onShortcut(event)) {
					event.consume();
					return;
				}
			}
		}

		// 3. Active tab scope (WINDOW / INFO)
		ShortcutScope targetScope = event.getScope();
		if (targetScope == ShortcutScope.WINDOW || targetScope == ShortcutScope.INFO) {
			Component tabOwner = activeTabOwner != null ? activeTabOwner.get() : null;
			for (int i = handlers.size() - 1; i >= 0; i--) {
				HandlerRegistration reg = handlers.get(i);
				Component owner = reg.ownerRef.get();
				if (owner == null || owner.getPage() == null) {
					handlers.remove(i);
					continue;
				}
				if (reg.scope != targetScope && !(targetScope == ShortcutScope.WINDOW && reg.scope == ShortcutScope.INFO))
					continue;
				if (!reg.matches(actionId))
					continue;
				if (tabOwner != null && isInsideDesktopTabpanel(owner) && !isDescendantOrSame(owner, tabOwner))
					continue;
				if (!LayoutUtils.isReallyVisible(owner))
					continue;
				if (reg.handler.onShortcut(event)) {
					event.consume();
					return;
				}
			}
		}

		// 4. Global scope
		if (targetScope == ShortcutScope.GLOBAL) {
			for (int i = handlers.size() - 1; i >= 0; i--) {
				HandlerRegistration reg = handlers.get(i);
				Component owner = reg.ownerRef.get();
				if (owner == null || owner.getPage() == null) {
					handlers.remove(i);
					continue;
				}
				if (reg.scope != ShortcutScope.GLOBAL)
					continue;
				if (!reg.matches(actionId))
					continue;
				if (reg.handler.onShortcut(event)) {
					event.consume();
					return;
				}
			}
			// Also allow ESC to fall through to active WINDOW/INFO tab when USE_ESC_FOR_TAB_CLOSING is enabled
			if (ShortcutRegistry.SYSTEM_ESCAPE.equals(actionId)) {
				Component tabOwner = activeTabOwner != null ? activeTabOwner.get() : null;
				for (int i = handlers.size() - 1; i >= 0; i--) {
					HandlerRegistration reg = handlers.get(i);
					Component owner = reg.ownerRef.get();
					if (owner == null || owner.getPage() == null) {
						handlers.remove(i);
						continue;
					}
					if (reg.scope != ShortcutScope.WINDOW && reg.scope != ShortcutScope.INFO)
						continue;
					if (!reg.matches(actionId))
						continue;
					if (tabOwner != null && isInsideDesktopTabpanel(owner) && !isDescendantOrSame(owner, tabOwner))
						continue;
					if (!LayoutUtils.isReallyVisible(owner))
						continue;
					if (reg.handler.onShortcut(event)) {
						event.consume();
						return;
					}
				}
			}
		}
	}

	private boolean dispatchToOwner(ShortcutScope scope, Component targetOwner, String actionId, ShortcutEvent event) {
		for (int i = handlers.size() - 1; i >= 0; i--) {
			HandlerRegistration reg = handlers.get(i);
			Component owner = reg.ownerRef.get();
			if (owner == null || owner.getPage() == null) {
				handlers.remove(i);
				continue;
			}
			if (reg.scope == scope && owner == targetOwner && reg.matches(actionId)) {
				if (reg.handler.onShortcut(event)) {
					event.consume();
					return true;
				}
			}
		}
		return false;
	}

	private static boolean isDescendantOrSame(Component candidate, Component ancestor) {
		Component c = candidate;
		while (c != null) {
			if (c == ancestor)
				return true;
			c = c.getParent();
		}
		return false;
	}

	private static boolean isInsideDesktopTabpanel(Component comp) {
		Component c = comp;
		while (c != null) {
			if (c instanceof org.zkoss.zul.Tabpanel tp
					&& tp.getSclass() != null && tp.getSclass().contains("desktop-tabpanel")) {
				return true;
			}
			c = c.getParent();
		}
		return false;
	}

	private boolean hasVisibleFloatingHandler(ShortcutScope scope) {
		for (HandlerRegistration reg : handlers) {
			Component owner = reg.ownerRef.get();
			if (owner != null && owner.getPage() != null && reg.scope == scope
					&& !isInsideDesktopTabpanel(owner) && LayoutUtils.isReallyVisible(owner)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Bind a component's tooltip to an action's active shortcut binding and update it live on save.
	 *
	 * @param comp target component
	 * @param actionId action ID
	 * @param baseTooltip base localized tooltip text (without hardcoded shortcut suffix)
	 */
	public void bindTooltip(HtmlBasedComponent comp, String actionId, String baseTooltip) {
		if (comp == null || Util.isEmpty(actionId, true))
			return;
		String cleanBase = baseTooltip != null ? baseTooltip : "";
		tooltipBindings.removeIf(b -> b.compRef.get() == null || (b.compRef.get() == comp && b.actionId.equals(actionId)));
		TooltipBinding binding = new TooltipBinding(comp, actionId, cleanBase);
		tooltipBindings.add(binding);
		applyTooltip(binding);
		attachDetachCallback(comp, () -> tooltipBindings.removeIf(b -> b.compRef.get() == null || b.compRef.get() == comp));
	}

	/**
	 * Bind a {@link GlobalSearch} placeholder and tooltip to an action's active shortcut binding.
	 */
	public void bindPlaceholder(GlobalSearch search, String actionId) {
		if (search == null || Util.isEmpty(actionId, true))
			return;
		placeholderBindings.removeIf(b -> b.searchRef.get() == null || b.searchRef.get() == search);
		PlaceholderBinding binding = new PlaceholderBinding(search, actionId);
		placeholderBindings.add(binding);
		applyPlaceholder(binding);
		attachDetachCallback(search, () -> placeholderBindings.removeIf(b -> b.searchRef.get() == null || b.searchRef.get() == search));
	}

	/**
	 * Refresh all registered tooltips and placeholders from the current effective bindings.
	 */
	public void refreshTooltips() {
		for (Iterator<TooltipBinding> it = tooltipBindings.iterator(); it.hasNext();) {
			TooltipBinding b = it.next();
			if (b.compRef.get() == null) {
				it.remove();
			} else {
				applyTooltip(b);
			}
		}
		for (Iterator<PlaceholderBinding> it = placeholderBindings.iterator(); it.hasNext();) {
			PlaceholderBinding b = it.next();
			if (b.searchRef.get() == null) {
				it.remove();
			} else {
				applyPlaceholder(b);
			}
		}
	}

	private void applyTooltip(TooltipBinding binding) {
		HtmlBasedComponent comp = binding.compRef.get();
		if (comp == null)
			return;
		String display = getDisplayBinding(binding.actionId);
		if (display.isEmpty()) {
			comp.setTooltiptext(binding.baseTooltip);
		} else if (binding.baseTooltip.isEmpty()) {
			comp.setTooltiptext(display);
		} else {
			comp.setTooltiptext(binding.baseTooltip + "    " + display);
		}
	}

	private void applyPlaceholder(PlaceholderBinding binding) {
		GlobalSearch search = binding.searchRef.get();
		if (search == null)
			return;
		String display = getDisplayBinding(binding.actionId);
		search.setPlaceHolderText(display);
		search.setTooltipText(display);
	}

	/**
	 * Push active scopes and effective shortcut bindings as JSON to {@link Keylistener}.
	 */
	@SuppressWarnings("unchecked")
	public void syncToClient() {
		if (keyListener == null)
			return;

		modalStack.removeIf(ref -> ref.get() == null || ref.get().getPage() == null);
		quickGridStack.removeIf(e -> e.ownerRef.get() == null || e.ownerRef.get().getPage() == null);

		JSONObject root = new JSONObject();

		// Ordered top-to-bottom (highest priority first)
		JSONArray activeScopes = new JSONArray();
		if (!modalStack.isEmpty()) {
			// Suppress underlying WINDOW, INFO, and QUICKGRID shortcuts while a modal is active
			activeScopes.add(ShortcutScope.MODAL.name());
			activeScopes.add(ShortcutScope.GLOBAL.name());
		} else {
			if (!quickGridStack.isEmpty()) {
				activeScopes.add(ShortcutScope.QUICKGRID.name());
			}
			if (activeTabScope == ShortcutScope.INFO) {
				activeScopes.add(ShortcutScope.INFO.name());
				if (hasVisibleFloatingHandler(ShortcutScope.WINDOW)) {
					activeScopes.add(ShortcutScope.WINDOW.name());
				}
			} else if (activeTabScope == ShortcutScope.WINDOW) {
				activeScopes.add(ShortcutScope.WINDOW.name());
				if (hasVisibleFloatingHandler(ShortcutScope.INFO)) {
					activeScopes.add(ShortcutScope.INFO.name());
				}
			} else if (activeTabOwner == null) {
				// Default before first explicit tab selection
				activeScopes.add(ShortcutScope.WINDOW.name());
				activeScopes.add(ShortcutScope.INFO.name());
			} else {
				// Home / Dashboard tab: only include WINDOW or INFO if a floating window is visible
				if (hasVisibleFloatingHandler(ShortcutScope.INFO)) {
					activeScopes.add(ShortcutScope.INFO.name());
				}
				if (hasVisibleFloatingHandler(ShortcutScope.WINDOW)) {
					activeScopes.add(ShortcutScope.WINDOW.name());
				}
			}
			activeScopes.add(ShortcutScope.GLOBAL.name());
		}
		root.put("activeScopes", activeScopes);

		JSONObject bindingsByScope = new JSONObject();
		for (ShortcutScope scope : ShortcutScope.values()) {
			bindingsByScope.put(scope.name(), new JSONObject());
		}

		for (ShortcutAction action : actions.values()) {
			String combo = effectiveBindings.getOrDefault(action.getActionId(), "");
			if (combo.isEmpty())
				continue;
			JSONObject scopeMap = (JSONObject) bindingsByScope.get(action.getScope().name());
			putBindingEntry(scopeMap, combo, action);
		}

		// Allow WINDOW_CLOSE inside INFO tab scope without pulling all WINDOW shortcuts (e.g. WINDOW_ENTER)
		ShortcutAction closeAction = actions.get(ShortcutRegistry.WINDOW_CLOSE);
		if (closeAction != null) {
			String closeCombo = effectiveBindings.getOrDefault(closeAction.getActionId(), "");
			if (!closeCombo.isEmpty()) {
				JSONObject infoMap = (JSONObject) bindingsByScope.get(ShortcutScope.INFO.name());
				if (!infoMap.containsKey(closeCombo)) {
					putBindingEntry(infoMap, closeCombo, closeAction);
				}
			}
		}

		// Populate MODAL scope bindings with actions explicitly registered by the topmost modal
		if (!modalStack.isEmpty()) {
			Component topModal = modalStack.peek().get();
			JSONObject modalMap = (JSONObject) bindingsByScope.get(ShortcutScope.MODAL.name());
			for (HandlerRegistration reg : handlers) {
				if (reg.scope == ShortcutScope.MODAL && reg.ownerRef.get() == topModal) {
					for (String actionId : reg.actionIds) {
						ShortcutAction action = actions.get(actionId);
						if (action == null)
							continue;
						String combo = effectiveBindings.getOrDefault(actionId, "");
						if (!combo.isEmpty()) {
							putBindingEntry(modalMap, combo, action);
						}
					}
				}
			}
		}

		root.put("bindings", bindingsByScope);

		keyListener.setShortcutConfig(root.toJSONString());
	}

	@SuppressWarnings("unchecked")
	private static void putBindingEntry(JSONObject scopeMap, String combo, ShortcutAction action) {
		JSONObject entry = new JSONObject();
		entry.put("id", action.getActionId());
		entry.put("commitFocus", action.isCommitFocus());
		entry.put("allowInInput", action.isAllowInInput());
		scopeMap.put(combo, entry);
	}

	/**
	 * Parse a JSON overrides object string into a normalized map.
	 */
	public static Map<String, String> parseOverridesJson(String json) {
		Map<String, String> result = new LinkedHashMap<>();
		if (Util.isEmpty(json, true)) {
			return result;
		}
		try {
			Object parsed = JSONValue.parse(json);
			if (parsed instanceof JSONObject obj) {
				for (Object k : obj.keySet()) {
					if (k == null)
						continue;
					String actionId = k.toString().trim();
					Object v = obj.get(k);
					String rawCombo = v != null ? v.toString().trim() : "";
					if (rawCombo.isEmpty()) {
						result.put(actionId, "");
					} else {
						try {
							result.put(actionId, ShortcutKeyUtil.normalize(rawCombo));
						} catch (IllegalArgumentException ex) {
							log.log(Level.WARNING, "Ignoring invalid shortcut binding for " + actionId + ": " + rawCombo);
						}
					}
				}
			}
		} catch (Exception e) {
			log.log(Level.WARNING, "Failed to parse shortcut overrides JSON: " + json, e);
		}
		return result;
	}

	/**
	 * Serialize an overrides map into a compact JSON string.
	 */
	@SuppressWarnings("unchecked")
	public static String toOverridesJson(Map<String, String> overrides) {
		JSONObject obj = new JSONObject();
		if (overrides != null) {
			for (Map.Entry<String, String> entry : overrides.entrySet()) {
				obj.put(entry.getKey(), entry.getValue() != null ? entry.getValue() : "");
			}
		}
		return obj.toJSONString();
	}

	private static void attachDetachCallback(Component comp, Runnable cleanup) {
		if (comp instanceof ComponentCtrl ctrl) {
			ctrl.addCallback(ComponentCtrl.AFTER_PAGE_DETACHED, data -> cleanup.run());
		}
	}

	private static final class HandlerRegistration {
		final ShortcutScope scope;
		final WeakReference<Component> ownerRef;
		final Set<String> actionIds;
		final IShortcutHandler handler;

		HandlerRegistration(ShortcutScope scope, Component owner, Set<String> actionIds, IShortcutHandler handler) {
			this.scope = scope;
			this.ownerRef = new WeakReference<>(owner);
			this.actionIds = actionIds != null ? actionIds : Collections.emptySet();
			this.handler = handler;
		}

		boolean matches(String actionId) {
			return actionIds.isEmpty() || actionIds.contains(actionId);
		}
	}

	private static final class QuickGridEntry {
		final WeakReference<Component> ownerRef;
		final IShortcutHandler handler;

		QuickGridEntry(Component owner, IShortcutHandler handler) {
			this.ownerRef = new WeakReference<>(owner);
			this.handler = handler;
		}
	}

	private static final class TooltipBinding {
		final WeakReference<HtmlBasedComponent> compRef;
		final String actionId;
		final String baseTooltip;

		TooltipBinding(HtmlBasedComponent comp, String actionId, String baseTooltip) {
			this.compRef = new WeakReference<>(comp);
			this.actionId = actionId;
			this.baseTooltip = baseTooltip;
		}
	}

	private static final class PlaceholderBinding {
		final WeakReference<GlobalSearch> searchRef;
		final String actionId;

		PlaceholderBinding(GlobalSearch search, String actionId) {
			this.searchRef = new WeakReference<>(search);
			this.actionId = actionId;
		}
	}
}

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
import java.util.List;
import java.util.Objects;
import java.util.Properties;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.webui.settings.UISettingDescriptor.ValueType;
import org.compiere.model.MOrg;
import org.compiere.model.MRole;
import org.compiere.model.MSysConfig;
import org.compiere.model.MTab;
import org.compiere.model.MTable;
import org.compiere.model.MUserDefTab;
import org.compiere.model.MWindow;
import org.compiere.model.Query;
import org.compiere.util.CacheMgt;
import org.compiere.util.Env;
import org.compiere.util.KeyNamePair;
import org.compiere.util.Msg;
import org.compiere.util.Util;

/**
 * Service encapsulating role-based permission checks, System / Tenant / Organization
 * scope resolution, persistence, and cache invalidation for curated {@code AD_SysConfig}
 * UI settings.
 */
public class SysConfigSettingService {

	/**
	 * Indicates which scope currently supplies the effective value of a setting.
	 */
	public enum ValueSource {
		ORG,
		TENANT,
		SYSTEM,
		DEFAULT
	}

	/**
	 * Resolved state of a single {@link UISettingDescriptor} at a given target scope.
	 */
	public static final class SysConfigResolution {
		private final UISettingDescriptor descriptor;
		private final String effectiveValue;
		private final ValueSource valueSource;
		private final String configurationLevel;
		private final boolean editableAtScope;
		private final boolean hasDirectOverride;
		private final boolean canResetToInherited;
		private final String dbDescription;

		public SysConfigResolution(UISettingDescriptor descriptor, String effectiveValue, ValueSource valueSource,
				String configurationLevel, boolean editableAtScope, boolean hasDirectOverride,
				boolean canResetToInherited, String dbDescription) {
			this.descriptor = descriptor;
			this.effectiveValue = effectiveValue;
			this.valueSource = valueSource;
			this.configurationLevel = configurationLevel;
			this.editableAtScope = editableAtScope;
			this.hasDirectOverride = hasDirectOverride;
			this.canResetToInherited = canResetToInherited;
			this.dbDescription = dbDescription;
		}

		public UISettingDescriptor getDescriptor() {
			return descriptor;
		}

		public String getEffectiveValue() {
			return effectiveValue;
		}

		public ValueSource getValueSource() {
			return valueSource;
		}

		public String getConfigurationLevel() {
			return configurationLevel;
		}

		public boolean isEditableAtScope() {
			return editableAtScope;
		}

		public boolean isHasDirectOverride() {
			return hasDirectOverride;
		}

		public boolean isCanResetToInherited() {
			return canResetToInherited;
		}

		public String getDbDescription() {
			return dbDescription;
		}
	}

	/**
	 * Check whether the current login role has read/write access to System Configurator
	 * ({@code AD_SysConfig}).
	 * @param ctx context
	 * @return true if the role can manage AD_SysConfig records
	 */
	public boolean canManageSysConfig(Properties ctx) {
		MRole role = MRole.getDefault(ctx, false);
		if (role == null)
			return false;
		if (!role.isTableAccess(MSysConfig.Table_ID, false))
			return false;
		int windowId = Env.getZoomWindowID(MSysConfig.Table_ID, 0);
		if (windowId <= 0)
			return false;
		Boolean access = role.getWindowAccess(windowId);
		if (!Boolean.TRUE.equals(access))
			return false;
		MWindow window = MWindow.get(ctx, windowId);
		if (window == null || !window.isActive() || MWindow.WINDOWTYPE_QueryOnly.equals(window.getWindowType()))
			return false;
		MTable table = MTable.get(ctx, MSysConfig.Table_ID);
		if (table != null && !role.canView(ctx, table.getAccessLevel()))
			return false;
		for (MTab tab : window.getTabs(false, null)) {
			if (!tab.isActive() || tab.getAD_Table_ID() != MSysConfig.Table_ID)
				continue;
			if (tab.isAdvancedTab() && !role.isAccessAdvanced())
				continue;
			boolean readOnly = tab.isReadOnly();
			MUserDefTab userDef = MUserDefTab.get(ctx, tab.getAD_Tab_ID(), windowId);
			if (userDef != null && userDef.getIsReadOnly() != null)
				readOnly = MUserDefTab.ISREADONLY_Yes.equals(userDef.getIsReadOnly());
			if (!readOnly)
				return true;
		}
		return false;
	}

	/**
	 * List target organizations available in the scope switcher for a tenant administrator.
	 * Entry 0 represents {@code AD_Org_ID = 0} (Tenant level).
	 * @param ctx context
	 * @return list of accessible scope targets
	 */
	public List<KeyNamePair> getAccessibleOrganizations(Properties ctx) {
		List<KeyNamePair> result = new ArrayList<>();
		int clientId = Env.getAD_Client_ID(ctx);
		if (clientId == 0) {
			result.add(new KeyNamePair(0, "* (System)"));
			return result;
		}
		result.add(new KeyNamePair(0, "* (Tenant Level)"));
		MRole role = MRole.getDefault(ctx, false);
		List<MOrg> orgs = new Query(ctx, MOrg.Table_Name, "AD_Client_ID=? AND IsSummary='N'", null)
				.setOnlyActiveRecords(true)
				.setParameters(clientId)
				.setOrderBy(MOrg.COLUMNNAME_Name)
				.list();
		for (MOrg org : orgs) {
			if (role == null || role.isOrgAccess(org.getAD_Org_ID(), true)) {
				result.add(new KeyNamePair(org.getAD_Org_ID(), org.getName()));
			}
		}
		return result;
	}

	/**
	 * Resolve effective value, source scope, configuration level, and editability for a
	 * setting descriptor at the requested {@code (targetClientId, targetOrgId)} scope.
	 * @param ctx context
	 * @param desc setting descriptor
	 * @param targetClientId target tenant ID (0 for System)
	 * @param targetOrgId target organization ID (0 for System/Tenant)
	 * @param trxName optional transaction name
	 * @return resolved setting state
	 */
	public SysConfigResolution resolve(Properties ctx, UISettingDescriptor desc,
			int targetClientId, int targetOrgId, String trxName) {
		Objects.requireNonNull(desc, "descriptor must not be null");

		MSysConfig sysRow = null;
		MSysConfig clientRow = null;
		MSysConfig orgRow = null;

		List<MSysConfig> rows = new Query(ctx, MSysConfig.Table_Name,
				"Name=? AND ((AD_Client_ID=0 AND AD_Org_ID=0) OR (AD_Client_ID=? AND AD_Org_ID IN (0, ?)))",
				trxName)
				.setOnlyActiveRecords(true)
				.setParameters(desc.getKey(), targetClientId, targetOrgId)
				.list();

		for (MSysConfig row : rows) {
			if (row.getAD_Client_ID() == 0 && row.getAD_Org_ID() == 0) {
				sysRow = row;
			} else if (row.getAD_Client_ID() == targetClientId && row.getAD_Org_ID() == 0) {
				clientRow = row;
			} else if (row.getAD_Client_ID() == targetClientId && targetOrgId > 0 && row.getAD_Org_ID() == targetOrgId) {
				orgRow = row;
			}
		}

		// Determine effective value and source (Org -> Tenant -> System -> Code Default)
		String effectiveValue;
		ValueSource source;
		if (targetClientId > 0 && targetOrgId > 0 && orgRow != null) {
			effectiveValue = orgRow.getValue();
			source = ValueSource.ORG;
		} else if (targetClientId > 0 && clientRow != null) {
			effectiveValue = clientRow.getValue();
			source = ValueSource.TENANT;
		} else if (sysRow != null) {
			effectiveValue = sysRow.getValue();
			source = ValueSource.SYSTEM;
		} else {
			effectiveValue = desc.getDefaultValue() != null ? desc.getDefaultValue() : "";
			source = ValueSource.DEFAULT;
		}

		// Determine ConfigurationLevel (System record dictates, then Tenant, fallback Client)
		String configLevel = null;
		if (sysRow != null && !Util.isEmpty(sysRow.getConfigurationLevel(), true)) {
			configLevel = sysRow.getConfigurationLevel();
		} else if (clientRow != null && !Util.isEmpty(clientRow.getConfigurationLevel(), true)) {
			configLevel = clientRow.getConfigurationLevel();
		} else if (orgRow != null && !Util.isEmpty(orgRow.getConfigurationLevel(), true)) {
			configLevel = orgRow.getConfigurationLevel();
		} else {
			configLevel = MSysConfig.CONFIGURATIONLEVEL_Client;
		}

		boolean editable;
		if (targetClientId == 0) {
			editable = true;
		} else if (targetOrgId == 0) {
			editable = MSysConfig.CONFIGURATIONLEVEL_Client.equals(configLevel)
					|| MSysConfig.CONFIGURATIONLEVEL_Organization.equals(configLevel);
		} else {
			editable = MSysConfig.CONFIGURATIONLEVEL_Organization.equals(configLevel);
		}

		MSysConfig directRow = (targetClientId == 0) ? sysRow : (targetOrgId == 0 ? clientRow : orgRow);
		boolean hasDirectOverride = directRow != null;
		boolean canReset;
		if (targetClientId == 0) {
			canReset = editable && hasDirectOverride && desc.getDefaultValue() != null
					&& !desc.getDefaultValue().equals(effectiveValue);
		} else {
			canReset = editable && hasDirectOverride;
		}

		String dbDesc = null;
		if (directRow != null && !Util.isEmpty(directRow.getDescription(), true)) {
			dbDesc = directRow.getDescription();
		} else if (sysRow != null && !Util.isEmpty(sysRow.getDescription(), true)) {
			dbDesc = sysRow.getDescription();
		}

		return new SysConfigResolution(desc, effectiveValue != null ? effectiveValue : "", source,
				configLevel, editable, hasDirectOverride, canReset, dbDesc);
	}

	/**
	 * Save a new value for the given setting descriptor at the specified scope.
	 * Enforces role permissions, {@code ConfigurationLevel}, and integer bounds.
	 * @param ctx context
	 * @param desc setting descriptor
	 * @param targetClientId target tenant ID (must match session tenant)
	 * @param targetOrgId target organization ID
	 * @param newValue raw string value to persist
	 * @param trxName optional transaction name
	 */
	public void saveValue(Properties ctx, UISettingDescriptor desc,
			int targetClientId, int targetOrgId, String newValue, String trxName) {
		Objects.requireNonNull(desc, "descriptor must not be null");
		if (!canManageSysConfig(ctx)) {
			throw new AdempiereException(Msg.getMsg(ctx, "AccessCannotUpdate"));
		}
		int sessionClientId = Env.getAD_Client_ID(ctx);
		if (targetClientId != sessionClientId) {
			throw new AdempiereException("Target tenant does not match active session tenant");
		}
		if (targetClientId == 0 && targetOrgId != 0) {
			throw new AdempiereException("System-level SysConfig must use AD_Org_ID = 0");
		}
		if (targetOrgId > 0) {
			MRole role = MRole.getDefault(ctx, false);
			if (role != null && !role.isOrgAccess(targetOrgId, true)) {
				throw new AdempiereException(Msg.getMsg(ctx, "AccessCannotUpdate"));
			}
		}

		SysConfigResolution resolution = resolve(ctx, desc, targetClientId, targetOrgId, trxName);
		if (!resolution.isEditableAtScope()) {
			throw new AdempiereException(Msg.getMsg(ctx,
					targetOrgId > 0 ? "ThisIsSystemOrTenantParameter" : "ThisIsSystemParameter"));
		}

		String normalized = normalizeAndValidate(desc, newValue);

		MSysConfig record = new Query(ctx, MSysConfig.Table_Name,
				"Name=? AND AD_Client_ID=? AND AD_Org_ID=?", trxName)
				.setOnlyActiveRecords(false)
				.setParameters(desc.getKey(), targetClientId, targetOrgId)
				.first();

		if (record == null) {
			record = new MSysConfig(ctx, 0, trxName);
			record.setAD_Org_ID(targetOrgId);
			record.setName(desc.getKey());
			record.setConfigurationLevel(resolution.getConfigurationLevel());
			if (!Util.isEmpty(desc.getDefaultDescription(), true)) {
				record.setDescription(desc.getDefaultDescription());
			}
			record.setEntityType(targetClientId == 0 ? "D" : "U");
		} else if (!record.isActive()) {
			record.setIsActive(true);
		}

		record.setValue(normalized);
		record.saveEx(trxName);
		resetSysConfigCache();
	}

	/**
	 * Reset an override at the specified scope.
	 * For Tenant/Org scopes, deletes the direct override record so the setting inherits from its parent.
	 * For System scope, resets the value to the descriptor's code default.
	 * @param ctx context
	 * @param desc setting descriptor
	 * @param targetClientId target tenant ID
	 * @param targetOrgId target organization ID
	 * @param trxName optional transaction name
	 * @return true if a record was reset or deleted
	 */
	public boolean resetOverride(Properties ctx, UISettingDescriptor desc,
			int targetClientId, int targetOrgId, String trxName) {
		Objects.requireNonNull(desc, "descriptor must not be null");
		if (!canManageSysConfig(ctx)) {
			throw new AdempiereException(Msg.getMsg(ctx, "AccessCannotUpdate"));
		}
		if (targetClientId != Env.getAD_Client_ID(ctx)) {
			throw new AdempiereException("Target tenant does not match active session tenant");
		}

		MSysConfig record = new Query(ctx, MSysConfig.Table_Name,
				"Name=? AND AD_Client_ID=? AND AD_Org_ID=?", trxName)
				.setOnlyActiveRecords(false)
				.setParameters(desc.getKey(), targetClientId, targetOrgId)
				.first();
		if (record == null)
			return false;

		if (targetClientId == 0) {
			if (desc.getDefaultValue() == null)
				return false;
			record.setIsActive(true);
			record.setValue(desc.getDefaultValue());
			record.saveEx(trxName);
		} else {
			record.deleteEx(true, trxName);
		}
		resetSysConfigCache();
		return true;
	}

	/**
	 * Validate and normalize a user-supplied value against the descriptor's {@link ValueType}.
	 */
	private String normalizeAndValidate(UISettingDescriptor desc, String rawValue) {
		String val = rawValue != null ? rawValue.trim() : "";
		if (desc.getValueType() == ValueType.BOOLEAN) {
			return ("Y".equalsIgnoreCase(val) || "true".equalsIgnoreCase(val)) ? "Y" : "N";
		}
		if (desc.getValueType() == ValueType.INTEGER) {
			if (val.isEmpty()) {
				val = desc.getDefaultValue() != null ? desc.getDefaultValue() : "0";
			}
			int parsed;
			try {
				parsed = Integer.parseInt(val);
			} catch (NumberFormatException e) {
				throw new AdempiereException("Invalid integer value for " + desc.getKey() + ": " + val);
			}
			if (desc.getMinInt() != null && parsed < desc.getMinInt()) {
				throw new AdempiereException(desc.getDefaultLabel() + " must be at least " + desc.getMinInt());
			}
			if (desc.getMaxInt() != null && parsed > desc.getMaxInt()) {
				throw new AdempiereException(desc.getDefaultLabel() + " must be at most " + desc.getMaxInt());
			}
			return Integer.toString(parsed);
		}
		return val;
	}

	private void resetSysConfigCache() {
		CacheMgt.get().reset(MSysConfig.Table_Name);
	}
}

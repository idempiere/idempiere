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
package org.idempiere.test.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.model.MTabCustomization;
import org.adempiere.model.MWlistboxCustomization;
import org.adempiere.webui.settings.SysConfigSettingService;
import org.adempiere.webui.settings.SysConfigSettingService.SysConfigResolution;
import org.adempiere.webui.settings.SysConfigSettingService.ValueSource;
import org.adempiere.webui.settings.UISettingCategory;
import org.adempiere.webui.settings.UISettingDescriptor;
import org.adempiere.webui.settings.UISettingDescriptor.ValueType;
import org.adempiere.webui.settings.UISettingRegistry;
import org.adempiere.webui.settings.UserCustomizationService;
import org.adempiere.webui.settings.UserCustomizationService.AdminHubItem;
import org.adempiere.webui.settings.UserCustomizationService.ListboxCustomizationItem;
import org.adempiere.webui.settings.UserCustomizationService.TabCustomizationItem;
import org.adempiere.webui.settings.UserCustomizationService.ValuePreferenceItem;
import org.adempiere.webui.settings.WUISettingsWindow.ActiveTargetType;
import org.adempiere.webui.settings.WUISettingsWindow.ActiveWindowContext;
import org.compiere.model.MPreference;
import org.compiere.model.MSysConfig;
import org.compiere.model.MUserDefWin;
import org.compiere.model.MUserPreference;
import org.compiere.model.PO;
import org.compiere.model.SystemIDs;
import org.compiere.util.Env;
import org.compiere.util.KeyNamePair;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link UISettingRegistry}, {@link SysConfigSettingService}, and
 * {@link UserCustomizationService}.
 */
public class UISettingsServiceTest extends AbstractTestCase {

	@Test
	public void testRegistryLoadsCoreCategoriesAndDescriptors() {
		List<UISettingCategory> categories = UISettingRegistry.getCategories();
		assertFalse(categories.isEmpty(), "Expected core UI setting categories");

		Set<String> categoryIds = new HashSet<>();
		for (UISettingCategory cat : categories) {
			assertTrue(categoryIds.add(cat.getId()), "Duplicate category id: " + cat.getId());
		}

		List<UISettingDescriptor> descriptors = UISettingRegistry.getAllSysConfigSettings();
		assertFalse(descriptors.isEmpty(), "Expected curated UI SysConfig descriptors");

		Set<String> keys = new HashSet<>();
		for (UISettingDescriptor desc : descriptors) {
			assertTrue(keys.add(desc.getKey()), "Duplicate SysConfig key: " + desc.getKey());
			assertTrue(categoryIds.contains(desc.getCategoryId()),
					"Descriptor " + desc.getKey() + " references unknown category " + desc.getCategoryId());
		}

		List<UISettingDescriptor> pagingMatches = UISettingRegistry.search("ZK_PAGING_SIZE");
		assertFalse(pagingMatches.isEmpty(), "Search by raw key ZK_PAGING_SIZE should match");
		assertEquals(MSysConfig.ZK_PAGING_SIZE, pagingMatches.get(0).getKey());

		List<UISettingDescriptor> themeMatches = UISettingRegistry.search("theme");
		assertFalse(themeMatches.isEmpty(), "Search by label 'theme' should match");
	}

	@Test
	public void testSysConfigScopeResolutionSaveAndReset() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		int clientId = getAD_Client_ID();
		int orgId = getAD_Org_ID();

		SysConfigSettingService service = new SysConfigSettingService();
		assertTrue(service.canManageSysConfig(ctx), "GardenWorld Admin should have SysConfig write access");

		List<KeyNamePair> orgs = service.getAccessibleOrganizations(ctx);
		assertFalse(orgs.isEmpty(), "Expected at least Tenant Level scope entry");
		assertEquals(0, orgs.get(0).getKey(), "First scope entry should be AD_Org_ID=0 (Tenant Level)");

		String syntheticKey = "TEST_UI_SETTING_" + System.nanoTime();
		UISettingDescriptor desc = UISettingDescriptor.builder(
				syntheticKey, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.INTEGER)
				.label("Synthetic Test Setting")
				.description("Synthetic setting for unit test")
				.defaultValue("42")
				.range(1, 500)
				.build();

		// 1. Default resolution (no DB rows yet -> System level, not editable at Tenant scope)
		SysConfigResolution resDefault = service.resolve(ctx, desc, clientId, 0, trxName);
		assertEquals("42", resDefault.getEffectiveValue());
		assertEquals(ValueSource.DEFAULT, resDefault.getValueSource());
		assertEquals(MSysConfig.CONFIGURATIONLEVEL_System, resDefault.getConfigurationLevel());
		assertFalse(resDefault.isEditableAtScope(), "Missing AD_SysConfig key should default to System level");
		assertFalse(resDefault.isHasDirectOverride());
		assertThrows(AdempiereException.class,
				() -> service.saveValue(ctx, desc, clientId, 0, "100", trxName),
				"Saving missing AD_SysConfig key at Tenant scope should be rejected");

		// Seed a System-level record with ConfigurationLevel = 'C' so Tenant scope can override it
		MSysConfig sysRow;
		PO.setCrossTenantSafe();
		try {
			sysRow = new MSysConfig(ctx, 0, trxName);
			sysRow.set_ValueNoCheck(MSysConfig.COLUMNNAME_AD_Client_ID, 0);
			sysRow.setAD_Org_ID(0);
			sysRow.setName(syntheticKey);
			sysRow.setValue("42");
			sysRow.setDescription("System AD_SysConfig description");
			sysRow.setConfigurationLevel(MSysConfig.CONFIGURATIONLEVEL_Client);
			sysRow.saveEx(trxName);
		} finally {
			PO.clearCrossTenantSafe();
		}

		SysConfigResolution resSystem = service.resolve(ctx, desc, clientId, 0, trxName);
		assertEquals("42", resSystem.getEffectiveValue());
		assertEquals(ValueSource.SYSTEM, resSystem.getValueSource());
		assertEquals("System AD_SysConfig description", resSystem.getDbDescription());
		assertTrue(resSystem.isEditableAtScope());
		assertFalse(resSystem.isHasDirectOverride());

		// 2. Out-of-range integer validation
		assertThrows(AdempiereException.class,
				() -> service.saveValue(ctx, desc, clientId, 0, "999", trxName),
				"Value above maxInt should be rejected");

		// 3. Save at Tenant level (inherits ConfigurationLevel = 'C' from System row)
		service.saveValue(ctx, desc, clientId, 0, "100", trxName);
		SysConfigResolution resTenant = service.resolve(ctx, desc, clientId, 0, trxName);
		assertEquals("100", resTenant.getEffectiveValue());
		assertEquals(ValueSource.TENANT, resTenant.getValueSource());
		assertTrue(resTenant.isHasDirectOverride());
		assertTrue(resTenant.isCanResetToInherited());

		// 4. ConfigurationLevel 'C' should block saving at Org level
		SysConfigResolution resOrgBlocked = service.resolve(ctx, desc, clientId, orgId, trxName);
		assertEquals("100", resOrgBlocked.getEffectiveValue(), "Org should inherit Tenant value");
		assertEquals(ValueSource.TENANT, resOrgBlocked.getValueSource());
		assertFalse(resOrgBlocked.isEditableAtScope(), "C-level parameter should not be editable at Org scope");
		assertThrows(AdempiereException.class,
				() -> service.saveValue(ctx, desc, clientId, orgId, "150", trxName),
				"Saving C-level parameter at Org scope should throw");

		// 5. Promote System row to ConfigurationLevel 'O' and save an Org override
		PO.setCrossTenantSafe();
		try {
			sysRow.setConfigurationLevel(MSysConfig.CONFIGURATIONLEVEL_Organization);
			sysRow.saveEx(trxName);
		} finally {
			PO.clearCrossTenantSafe();
		}

		service.saveValue(ctx, desc, clientId, orgId, "200", trxName);
		SysConfigResolution resOrg = service.resolve(ctx, desc, clientId, orgId, trxName);
		assertEquals("200", resOrg.getEffectiveValue());
		assertEquals(ValueSource.ORG, resOrg.getValueSource());
		assertTrue(resOrg.isEditableAtScope());
		assertTrue(resOrg.isCanResetToInherited());

		// 6. Reset Org override -> falls back to Tenant value
		assertTrue(service.resetOverride(ctx, desc, clientId, orgId, trxName));
		SysConfigResolution resAfterOrgReset = service.resolve(ctx, desc, clientId, orgId, trxName);
		assertEquals("100", resAfterOrgReset.getEffectiveValue());
		assertEquals(ValueSource.TENANT, resAfterOrgReset.getValueSource());
		assertFalse(resAfterOrgReset.isHasDirectOverride());

		// 7. Reset Tenant override -> falls back to System value
		assertTrue(service.resetOverride(ctx, desc, clientId, 0, trxName));
		SysConfigResolution resAfterTenantReset = service.resolve(ctx, desc, clientId, 0, trxName);
		assertEquals("42", resAfterTenantReset.getEffectiveValue());
		assertEquals(ValueSource.SYSTEM, resAfterTenantReset.getValueSource());
	}

	@Test
	public void testUserCustomizationServicePersonalAndHub() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		int userId = Env.getAD_User_ID(ctx);

		UserCustomizationService service = new UserCustomizationService();
		assertTrue(service.canEditUserPreferences(ctx), "GardenWorld Admin should have access to User Preference");

		// UserPreference: verify MigrationScriptComment is untouched when updating another preference
		MUserPreference pref = service.getUserPreference(ctx, trxName);
		String originalComment = pref.getMigrationScriptComment();
		boolean origToggle = pref.isToggleOnDoubleClick();
		pref.setToggleOnDoubleClick(!origToggle);
		pref.saveEx(trxName);
		assertEquals(originalComment, pref.getMigrationScriptComment());

		// Tab Customization list & delete
		MTabCustomization tabCust = new MTabCustomization(ctx, 0, trxName);
		tabCust.setAD_User_ID(userId);
		tabCust.setAD_Tab_ID(DictionaryIDs.AD_Tab.SALES_ORDER_ORDER.id);
		tabCust.setCustom("100,101");
		tabCust.saveEx(trxName);

		List<TabCustomizationItem> tabItems = service.listTabCustomizations(ctx, trxName);
		assertTrue(tabItems.stream().anyMatch(i -> i.getTabCustomizationId() == tabCust.get_ID()),
				"Created tab customization should appear in list");
		assertTrue(service.deleteTabCustomization(ctx, tabCust.get_ID(), trxName));
		assertFalse(service.listTabCustomizations(ctx, trxName).stream()
				.anyMatch(i -> i.getTabCustomizationId() == tabCust.get_ID()),
				"Deleted tab customization should no longer appear");

		// Listbox Customization list & delete
		String lbName = "TestListbox_" + System.nanoTime();
		MWlistboxCustomization lbCust = new MWlistboxCustomization(ctx, 0, trxName);
		lbCust.set_ValueNoCheck(MWlistboxCustomization.COLUMNNAME_AD_User_ID, userId);
		lbCust.setWlistboxName(lbName);
		lbCust.setCustom("Col1=120px");
		lbCust.saveEx(trxName);

		List<ListboxCustomizationItem> lbItems = service.listListboxCustomizations(ctx, trxName);
		assertTrue(lbItems.stream().anyMatch(i -> i.getListboxCustomizationId() == lbCust.get_ID()));
		assertTrue(service.deleteListboxCustomization(ctx, lbCust.get_ID(), trxName));

		// Value Preference list (should include normal preferences and exclude RecentMenuItems)
		String attrName = "TestAttr_" + System.nanoTime();
		MPreference valPref = new MPreference(ctx, attrName, "TestVal", trxName);
		valPref.setAD_User_ID(userId);
		valPref.setAD_Window_ID(SystemIDs.WINDOW_SALES_ORDER);
		valPref.setPreferenceFor("W");
		valPref.saveEx(trxName);

		List<ValuePreferenceItem> prefItems = service.listValuePreferences(ctx, trxName);
		assertTrue(prefItems.stream().anyMatch(i -> i.getPreferenceId() == valPref.get_ID()));
		assertTrue(prefItems.stream().noneMatch(i -> i.getAttribute() != null && i.getAttribute().endsWith("|RecentMenuItems")),
				"Internal RecentMenuItems entries should be excluded");
		assertTrue(service.deleteValuePreference(ctx, valPref.get_ID(), trxName));

		// Admin Hub targets
		List<AdminHubItem> hubItems = service.listAdminHubTargets(ctx);
		assertFalse(hubItems.isEmpty(), "GardenWorld Admin should see Admin Customization Hub targets");
		for (AdminHubItem item : hubItems) {
			assertTrue(item.getWindowId() > 0, "Hub item should have valid window ID: " + item.getTableName());
			assertTrue(item.getRecordCount() >= 0, "Hub item count should be non-negative: " + item.getTableName());
		}
	}

	@Test
	public void testActiveWindowContextTargetTypes() {
		ActiveWindowContext winCtx = new ActiveWindowContext(SystemIDs.WINDOW_SALES_ORDER, "Sales Order", DictionaryIDs.AD_Tab.SALES_ORDER_ORDER.id, "Order");
		assertEquals(ActiveTargetType.WINDOW, winCtx.getTargetType());
		assertEquals(SystemIDs.WINDOW_SALES_ORDER, winCtx.getAD_Window_ID());
		assertEquals(0, winCtx.getAD_InfoWindow_ID());
		assertEquals(0, winCtx.getAD_Process_ID());
		assertEquals(0, winCtx.getAD_Form_ID());

		ActiveWindowContext infoCtx = new ActiveWindowContext(ActiveTargetType.INFO_WINDOW, 200001, "Product Info", 0, null, false);
		assertEquals(ActiveTargetType.INFO_WINDOW, infoCtx.getTargetType());
		assertEquals(200001, infoCtx.getAD_InfoWindow_ID());
		assertEquals(0, infoCtx.getAD_Window_ID());

		ActiveWindowContext procCtx = new ActiveWindowContext(ActiveTargetType.PROCESS, 100, "Verify Document Types", 0, null, false);
		assertEquals(ActiveTargetType.PROCESS, procCtx.getTargetType());
		assertEquals(100, procCtx.getAD_Process_ID());
		assertFalse(procCtx.isReport());

		ActiveWindowContext reportCtx = new ActiveWindowContext(ActiveTargetType.PROCESS, 101, "Order Detail Report", 0, null, true);
		assertEquals(ActiveTargetType.PROCESS, reportCtx.getTargetType());
		assertEquals(101, reportCtx.getAD_Process_ID());
		assertTrue(reportCtx.isReport());

		ActiveWindowContext formCtx = new ActiveWindowContext(ActiveTargetType.FORM, 100, "Generate Invoices", 0, null, false);
		assertEquals(ActiveTargetType.FORM, formCtx.getTargetType());
		assertEquals(100, formCtx.getAD_Form_ID());
		assertEquals(0, formCtx.getAD_Window_ID());

		assertNull(ActiveWindowContext.from((org.zkoss.zk.ui.Component) null));
	}

	@Test
	public void testNotAdvancedRoleCannotManageSysConfig() {
		Properties ctx = Env.getCtx();
		int originalRoleId = Env.getAD_Role_ID(ctx);
		int clientId = getAD_Client_ID();
		String trxName = getTrxName();

		try {
			Env.setContext(ctx, Env.AD_ROLE_ID, DictionaryIDs.AD_Role.GARDEN_WORLD_ADMIN_NOT_ADVANCED.id);

			SysConfigSettingService sysConfigService = new SysConfigSettingService();
			assertFalse(sysConfigService.canManageSysConfig(ctx),
					"GardenWorld Admin Not Advanced role should not have SysConfig write access");

			UISettingDescriptor desc = UISettingDescriptor.builder(
					"TEST_NOT_ADVANCED_" + System.nanoTime(), UISettingCategory.ID_WINDOWS_GRIDS, ValueType.BOOLEAN)
					.label("Test Not Advanced")
					.defaultValue("N")
					.build();

			assertThrows(AdempiereException.class,
					() -> sysConfigService.saveValue(ctx, desc, clientId, 0, "Y", trxName),
					"Not-Advanced role should be blocked from saving AD_SysConfig");
			assertThrows(AdempiereException.class,
					() -> sysConfigService.resetOverride(ctx, desc, clientId, 0, trxName),
					"Not-Advanced role should be blocked from resetting AD_SysConfig");

			UserCustomizationService customizationService = new UserCustomizationService();
			List<AdminHubItem> hubItems = customizationService.listAdminHubTargets(ctx);
			assertTrue(hubItems.stream().noneMatch(i -> MUserDefWin.Table_Name.equals(i.getTableName())),
					"Not-Advanced role should not see advanced Window Customization hub item");
		} finally {
			Env.setContext(ctx, Env.AD_ROLE_ID, originalRoleId);
		}
	}

	@Test
	public void testSysConfigValidationAndMultiChoice() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		int clientId = getAD_Client_ID();
		SysConfigSettingService service = new SysConfigSettingService();

		// 1. Verify ZK_DASHBOARD_CALENDAR_REQUEST_DISPLAY_MODE is registered as MULTI_CHOICE with validator
		UISettingDescriptor calMode = UISettingRegistry.search(MSysConfig.ZK_DASHBOARD_CALENDAR_REQUEST_DISPLAY_MODE)
				.stream()
				.filter(d -> MSysConfig.ZK_DASHBOARD_CALENDAR_REQUEST_DISPLAY_MODE.equals(d.getKey()))
				.findFirst()
				.orElseThrow();
		assertEquals(ValueType.MULTI_CHOICE, calMode.getValueType());
		assertEquals("", calMode.getMultiChoiceDelimiter());
		assertEquals(Set.of("C", "S", "U"), SysConfigSettingService.parseMultiChoiceValues(calMode, "CSU"));
		assertEquals(Set.of("C", "S"), SysConfigSettingService.parseMultiChoiceValues(calMode, "CSX"));

		// Seed a synthetic multi-choice key (empty delimiter, like CSU) editable at Tenant level
		String flagKey = "TEST_MULTI_FLAG_" + System.nanoTime();
		seedClientLevelSysConfig(ctx, flagKey, "CSU", trxName);
		UISettingDescriptor flagDesc = UISettingDescriptor.builder(
				flagKey, UISettingCategory.ID_DASHBOARD, ValueType.MULTI_CHOICE)
				.label("Calendar Mode Test")
				.choice("C", "Created By (C)")
				.choice("S", "Sales Rep (S)")
				.choice("U", "User/Contact (U)")
				.multiChoiceDelimiter("")
				.validator(val -> val.isEmpty() ? "At least one option is required" : null)
				.defaultValue("CSU")
				.build();

		// Canonical ordering & deduplication
		service.saveValue(ctx, flagDesc, clientId, 0, "UCC", trxName);
		assertEquals("CU", service.resolve(ctx, flagDesc, clientId, 0, trxName).getEffectiveValue());

		// Invalid character rejected
		assertThrows(AdempiereException.class,
				() -> service.saveValue(ctx, flagDesc, clientId, 0, "CSX", trxName),
				"Invalid flag character should be rejected");

		// Empty selection rejected by custom validator
		AdempiereException emptyEx = assertThrows(AdempiereException.class,
				() -> service.saveValue(ctx, flagDesc, clientId, 0, "", trxName),
				"Empty selection should be rejected by custom validator");
		assertTrue(emptyEx.getMessage().contains("At least one option is required"));

		// 2. Comma-delimited MULTI_CHOICE (default delimiter)
		String csvKey = "TEST_MULTI_CSV_" + System.nanoTime();
		seedClientLevelSysConfig(ctx, csvKey, "PDF", trxName);
		UISettingDescriptor csvDesc = UISettingDescriptor.builder(
				csvKey, UISettingCategory.ID_WINDOWS_GRIDS, ValueType.MULTI_CHOICE)
				.label("Allowed Formats")
				.choice("PDF", "PDF")
				.choice("HTML", "HTML")
				.choice("CSV", "CSV")
				.defaultValue("PDF")
				.build();

		service.saveValue(ctx, csvDesc, clientId, 0, "CSV, PDF", trxName);
		assertEquals("PDF,CSV", service.resolve(ctx, csvDesc, clientId, 0, trxName).getEffectiveValue());
		assertEquals(Set.of("PDF", "CSV"), SysConfigSettingService.parseMultiChoiceValues(csvDesc, "PDF,CSV"));

		assertThrows(AdempiereException.class,
				() -> service.saveValue(ctx, csvDesc, clientId, 0, "PDF,DOCX", trxName),
				"Unlisted multi-choice token should be rejected");

		// Empty multi-choice is rejected cleanly because AD_SysConfig.Value is NOT NULL
		assertThrows(AdempiereException.class,
				() -> service.saveValue(ctx, csvDesc, clientId, 0, "", trxName),
				"Empty multi-choice value should be rejected");

		// 3. CHOICE validation
		String choiceKey = "TEST_CHOICE_" + System.nanoTime();
		seedClientLevelSysConfig(ctx, choiceKey, "A", trxName);
		UISettingDescriptor choiceDesc = UISettingDescriptor.builder(
				choiceKey, UISettingCategory.ID_APPEARANCE, ValueType.CHOICE)
				.label("Choice Test")
				.choice("A", "Option A")
				.choice("B", "Option B")
				.defaultValue("A")
				.build();

		service.saveValue(ctx, choiceDesc, clientId, 0, "B", trxName);
		assertEquals("B", service.resolve(ctx, choiceDesc, clientId, 0, trxName).getEffectiveValue());
		assertThrows(AdempiereException.class,
				() -> service.saveValue(ctx, choiceDesc, clientId, 0, "Z", trxName),
				"Unlisted CHOICE value should be rejected");

		// 4. Pattern and custom ValueValidator hooks
		String patternKey = "TEST_PATTERN_" + System.nanoTime();
		seedClientLevelSysConfig(ctx, patternKey, "AB-12", trxName);
		UISettingDescriptor patternDesc = UISettingDescriptor.builder(
				patternKey, UISettingCategory.ID_APPEARANCE, ValueType.STRING)
				.label("Pattern Test")
				.pattern("^[A-Z]{2}-\\d{2}$", "Expected format AA-99")
				.build();

		service.saveValue(ctx, patternDesc, clientId, 0, "XY-99", trxName);
		assertEquals("XY-99", service.resolve(ctx, patternDesc, clientId, 0, trxName).getEffectiveValue());
		AdempiereException patEx = assertThrows(AdempiereException.class,
				() -> service.saveValue(ctx, patternDesc, clientId, 0, "invalid", trxName),
				"Non-matching pattern value should be rejected");
		assertTrue(patEx.getMessage().contains("Expected format AA-99"));
	}

	@Test
	public void testTabReadOnlyLogicEvaluation() {
		Properties ctx = new Properties();
		Env.setContext(ctx, "#AD_Role_ID", 102);
		Env.setContext(ctx, "#AD_User_ID", 100);

		// Empty / blank logic is not read-only
		assertFalse(SysConfigSettingService.isReadOnlyByLogic(ctx, null));
		assertFalse(SysConfigSettingService.isReadOnlyByLogic(ctx, "   "));

		// Session context expressions
		assertTrue(SysConfigSettingService.isReadOnlyByLogic(ctx, "@#AD_Role_ID@=102"));
		assertFalse(SysConfigSettingService.isReadOnlyByLogic(ctx, "@#AD_Role_ID@=999"));
		assertTrue(SysConfigSettingService.isReadOnlyByLogic(ctx, "@#AD_User_ID@=100 & @#AD_Role_ID@=102"));
		assertFalse(SysConfigSettingService.isReadOnlyByLogic(ctx, "@#AD_User_ID@=101 & @#AD_Role_ID@=102"));

		// Constant expressions
		assertTrue(SysConfigSettingService.isReadOnlyByLogic(ctx, "1=1"));
		assertFalse(SysConfigSettingService.isReadOnlyByLogic(ctx, "1=2"));

		// Record/window-dependent variables fail closed (treated as read-only)
		assertTrue(SysConfigSettingService.isReadOnlyByLogic(ctx, "@Name@='ZK_THEME'"));
		assertTrue(SysConfigSettingService.isReadOnlyByLogic(ctx, "@ConfigurationLevel@='S'"));
		assertTrue(SysConfigSettingService.isReadOnlyByLogic(ctx, "@AD_Client_ID@=0"));
		assertTrue(SysConfigSettingService.isReadOnlyByLogic(ctx, "@#AD_Role_ID@=102 & @Name@='ZK_THEME'"));

		// SQL logic and invalid expressions fail closed (treated as read-only)
		assertTrue(SysConfigSettingService.isReadOnlyByLogic(ctx, "@SQL=SELECT 'Y' FROM Dual"));
		assertTrue(SysConfigSettingService.isReadOnlyByLogic(ctx, "@#AD_Role_ID@="));
	}

	private void seedClientLevelSysConfig(Properties ctx, String key, String value, String trxName) {
		PO.setCrossTenantSafe();
		try {
			MSysConfig row = new MSysConfig(ctx, 0, trxName);
			row.set_ValueNoCheck(MSysConfig.COLUMNNAME_AD_Client_ID, 0);
			row.setAD_Org_ID(0);
			row.setName(key);
			row.setValue(value);
			row.setConfigurationLevel(MSysConfig.CONFIGURATIONLEVEL_Client);
			row.saveEx(trxName);
		} finally {
			PO.clearCrossTenantSafe();
		}
	}
}

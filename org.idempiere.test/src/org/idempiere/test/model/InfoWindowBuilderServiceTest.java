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
package org.idempiere.test.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.Properties;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.model.MInfoProcess;
import org.compiere.model.AccessSqlParser;
import org.compiere.model.AccessSqlParser.TableInfo;
import org.compiere.model.MInfoColumn;
import org.compiere.model.MInfoWindow;
import org.compiere.model.MMenu;
import org.compiere.model.MOrder;
import org.compiere.model.MProcess;
import org.compiere.model.MRole;
import org.compiere.model.MTable;
import org.compiere.model.MTableAccess;
import org.compiere.model.MTest;
import org.compiere.model.MUserDefInfo;
import org.compiere.model.PO;
import org.compiere.model.Query;
import org.compiere.util.DB;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.InfoColumnSpec;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.InfoProcessSpec;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.InfoRelatedSpec;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.JoinSpec;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.JoinSuggestion;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.ValidationResult;
import org.idempiere.ad.infowindow.InfoWindowBuilderService;
import org.idempiere.ad.infowindow.InfoWindowBuilderService.TableColumnsGroup;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * Unit and integration tests for {@link InfoWindowBuilderService}.
 */
public class InfoWindowBuilderServiceTest extends AbstractTestCase {

	private final InfoWindowBuilderService service = new InfoWindowBuilderService();

	@Test
	public void testCreateForTableSeedsSmartDefaults() {
		InfoWindowBuilderModel orderModel = service.createForTable(Env.getCtx(), MOrder.Table_ID, getTrxName());
		assertEquals(MOrder.Table_ID, orderModel.getAdTableId());
		assertEquals("C_Order a", orderModel.getFromClause());
		assertTrue(orderModel.getAdWindowId() > 0, "C_Order should auto-populate AD_Window_ID");
		assertTrue(orderModel.getPoWindowId() > 0, "C_Order should auto-populate PO_Window_ID");
		assertFalse(orderModel.getColumns().isEmpty(), "Smart defaults should seed columns");

		boolean hasKey = orderModel.getColumns().stream()
				.anyMatch(c -> "C_Order_ID".equalsIgnoreCase(c.getColumnName()) && c.isKey() && !c.isDisplayed());
		assertTrue(hasKey, "Key column C_Order_ID should be seeded with IsKey=true, IsDisplayed=false");

		boolean hasAudit = orderModel.getColumns().stream()
				.anyMatch(c -> "Created".equalsIgnoreCase(c.getColumnName())
						|| "Updated".equalsIgnoreCase(c.getColumnName())
						|| "AD_Client_ID".equalsIgnoreCase(c.getColumnName()));
		assertFalse(hasAudit, "Audit columns should be excluded from smart defaults");

		Optional<InfoColumnSpec> docNo = orderModel.getColumns().stream()
				.filter(c -> "DocumentNo".equalsIgnoreCase(c.getColumnName()))
				.findFirst();
		assertTrue(docNo.isPresent(), "DocumentNo should be seeded for C_Order");
		assertTrue(docNo.get().isDisplayed());
		assertTrue(docNo.get().isQueryCriteria());
		assertEquals("Like", docNo.get().getQueryOperator());
		assertEquals("Upper", docNo.get().getQueryFunction());

		InfoWindowBuilderModel testModel = service.createForTable(Env.getCtx(), MTest.Table_ID, getTrxName());
		assertEquals("Test a", testModel.getFromClause());
		assertFalse(testModel.getColumns().isEmpty());
	}

	@Test
	public void testSuggestForeignKeyJoinsAndBuildFromClause() {
		InfoWindowBuilderModel model = service.createForTable(Env.getCtx(), MOrder.Table_ID, getTrxName());
		List<JoinSuggestion> suggestions = service.suggestForeignKeyJoins(Env.getCtx(), model);
		assertFalse(suggestions.isEmpty(), "C_Order should have FK join suggestions");

		Optional<JoinSuggestion> bpSuggestion = suggestions.stream()
				.filter(s -> "C_BPartner".equalsIgnoreCase(s.getTargetTableName()))
				.findFirst();
		assertTrue(bpSuggestion.isPresent(), "Should suggest FK join to C_BPartner");

		boolean hasRefList = suggestions.stream()
				.anyMatch(s -> "AD_Ref_List".equalsIgnoreCase(s.getTargetTableName()));
		assertFalse(hasRefList, "Should exclude AD_Ref_List from FK join suggestions");

		JoinSuggestion bp = bpSuggestion.get();
		JoinSpec js = new JoinSpec();
		js.setJoinType(bp.getRecommendedJoinType());
		js.setLeftAlias(bp.getFromAlias());
		js.setLeftColumnName(bp.getFromColumnName());
		js.setRightTableId(bp.getTargetTableId());
		js.setRightTableName(bp.getTargetTableName());
		js.setRightAlias(bp.getSuggestedAlias());
		js.setRightColumnName(bp.getTargetKeyColumnName());
		model.getJoins().add(js);

		String from = service.buildFromClause(Env.getCtx(), model);
		assertTrue(from.contains("C_Order a"));
		assertTrue(from.contains("C_BPartner " + bp.getSuggestedAlias()));

		AccessSqlParser parser = new AccessSqlParser("SELECT * FROM " + from);
		TableInfo[] infos = parser.getTableInfo(0);
		assertNotNull(infos);
		assertEquals(2, infos.length, "Built FROM clause should parse into 2 tables");
	}

	@Test
	public void testValidateTransientInfoWindowInMemory() {
		int countBefore = DB.getSQLValueEx(getTrxName(), "SELECT COUNT(*) FROM AD_InfoWindow");

		InfoWindowBuilderModel model = service.createForTable(Env.getCtx(), MTest.Table_ID, getTrxName());
		model.setName("Transient Validation Test");
		ValidationResult validResult = service.validate(Env.getCtx(), model);
		assertTrue(validResult.isValid(), "Smart defaults on Test table should validate cleanly: " + validResult.getErrorMessage());
		assertTrue(validResult.getGeneratedSql().contains("FROM Test a"));

		// Add an invalid SQL column and verify validation fails cleanly
		InfoColumnSpec badCol = new InfoColumnSpec();
		badCol.setColumnName("BadCol");
		badCol.setName("Bad Column");
		badCol.setSelectClause("a.NonExistentColumn_XYZ_123");
		badCol.setAdReferenceId(DisplayType.String);
		badCol.setDisplayed(true);
		badCol.setSeqNo(999);
		model.getColumns().add(badCol);

		ValidationResult invalidResult = service.validate(Env.getCtx(), model);
		assertFalse(invalidResult.isValid(), "Non-existent column should fail SQL validation");
		assertFalse(invalidResult.getErrorMessage().isEmpty());

		int countAfter = DB.getSQLValueEx(getTrxName(), "SELECT COUNT(*) FROM AD_InfoWindow");
		assertEquals(countBefore, countAfter, "In-memory validation must not write any AD_InfoWindow rows");

		// Unsaved transient columns must have positive synthetic AD_InfoColumn_IDs so live preview
		// includes hidden key columns in InfoWindow.addMoreColumnToQuery / InfoPanel.columnDataIndex
		MInfoColumn[] transientCols = service.buildTransientInfoWindow(Env.getCtx(), service.createForTable(Env.getCtx(), MTest.Table_ID, getTrxName()))
				.getInfoColumns();
		assertTrue(transientCols.length > 0);
		for (MInfoColumn tc : transientCols) {
			assertTrue(tc.getAD_InfoColumn_ID() > 0, "Transient column must have positive synthetic ID: " + tc.getColumnName());
		}
	}

	@Test
	public void testSaveAndLoadRoundTripWithChildren() {
		InfoWindowBuilderModel model = service.createForTable(Env.getCtx(), MTest.Table_ID, getTrxName());
		model.setName("IWB RoundTrip Test");
		model.setDescription("Automated builder round-trip test");

		// Attach a process
		MProcess anyProcess = new Query(Env.getCtx(), MProcess.Table_Name, null, getTrxName())
				.setOnlyActiveRecords(true)
				.setOrderBy("AD_Process_ID")
				.first();
		assertNotNull(anyProcess);
		InfoProcessSpec ps = new InfoProcessSpec();
		ps.setAdProcessId(anyProcess.getAD_Process_ID());
		ps.setLayoutType(MInfoProcess.LAYOUTTYPE_Button);
		ps.setSeqNo(10);
		model.getProcesses().add(ps);

		// Attach a related info window if one exists with columns
		MInfoWindow anyExistingIW = new Query(Env.getCtx(), MInfoWindow.Table_Name, "IsValid='Y'", getTrxName())
				.setOnlyActiveRecords(true)
				.setOrderBy("AD_InfoWindow_ID")
				.first();
		MInfoColumn anyRelCol = anyExistingIW != null
				? new Query(Env.getCtx(), MInfoColumn.Table_Name, "AD_InfoWindow_ID=?", getTrxName())
						.setParameters(anyExistingIW.getAD_InfoWindow_ID())
						.setOnlyActiveRecords(true)
						.first()
				: null;
		if (anyExistingIW != null && anyRelCol != null) {
			InfoRelatedSpec rs = new InfoRelatedSpec();
			rs.setName("Related Test");
			rs.setRelatedInfoId(anyExistingIW.getAD_InfoWindow_ID());
			rs.setRelatedColumnId(anyRelCol.getAD_InfoColumn_ID());
			rs.setParentColumnNameRef(model.getColumns().get(0).getColumnName());
			rs.setSeqNo(10);
			model.getRelatedInfos().add(rs);
		}

		// Configure optional menu under a summary folder
		MMenu summaryMenu = new Query(Env.getCtx(), MMenu.Table_Name, "IsSummary='Y' AND AD_Client_ID=0", getTrxName())
				.setOnlyActiveRecords(true)
				.setOrderBy("AD_Menu_ID")
				.first();
		model.setCreateMenu(true);
		model.setMenuName("IWB RoundTrip Menu");
		if (summaryMenu != null) {
			model.setParentMenuId(summaryMenu.getAD_Menu_ID());
		}

		MInfoWindow saved;
		try {
			PO.setCrossTenantSafe();
			saved = service.save(Env.getCtx(), model, getTrxName());
		} finally {
			PO.clearCrossTenantSafe();
		}

		assertNotNull(saved);
		assertTrue(saved.getAD_InfoWindow_ID() > 0);
		assertTrue(saved.isValid(), "Saved Info Window should be valid");

		// Reload via loadFromExisting
		InfoWindowBuilderModel reloaded = service.loadFromExisting(Env.getCtx(), saved.getAD_InfoWindow_ID(), getTrxName());
		assertEquals("IWB RoundTrip Test", reloaded.getName());
		assertEquals(model.getColumns().size(), reloaded.getColumns().size());
		assertEquals(1, reloaded.getProcesses().size());
		if (anyExistingIW != null && anyRelCol != null) {
			assertEquals(1, reloaded.getRelatedInfos().size());
		}
		assertTrue(reloaded.isCreateMenu());
		assertTrue(reloaded.getExistingMenuId() > 0);
		if (summaryMenu != null) {
			assertEquals(summaryMenu.getAD_Menu_ID(), reloaded.getParentMenuId());
		}

		// Modify: remove last non-key column, add custom SQL column, and re-save
		int beforeColCount = reloaded.getColumns().size();
		assertTrue(beforeColCount >= 2);
		InfoColumnSpec removedCol = reloaded.getColumns().remove(beforeColCount - 1);
		int removedColId = removedCol.getAdInfoColumnId();
		assertTrue(removedColId > 0);

		InfoColumnSpec customCol = new InfoColumnSpec();
		customCol.setColumnName("CustomTag");
		customCol.setName("Custom Tag");
		customCol.setSelectClause("'TAG'");
		customCol.setAdReferenceId(DisplayType.String);
		customCol.setDisplayed(true);
		customCol.setSeqNo(900);
		reloaded.getColumns().add(customCol);
		if (summaryMenu != null) {
			reloaded.setParentMenuId(0);
		}

		try {
			PO.setCrossTenantSafe();
			service.save(Env.getCtx(), reloaded, getTrxName());
		} finally {
			PO.clearCrossTenantSafe();
		}

		int dbColCount = DB.getSQLValueEx(getTrxName(),
				"SELECT COUNT(*) FROM AD_InfoColumn WHERE AD_InfoWindow_ID=?",
				saved.getAD_InfoWindow_ID());
		assertEquals(beforeColCount, dbColCount, "Reconciliation should delete removed column and insert new column");

		InfoWindowBuilderModel afterSecondSave = service.loadFromExisting(Env.getCtx(), saved.getAD_InfoWindow_ID(), getTrxName());
		assertFalse(afterSecondSave.getColumns().stream().anyMatch(c -> c.getAdInfoColumnId() == removedColId),
				"Removed column should no longer exist after reconciliation: AD_InfoColumn_ID=" + removedColId);
		InfoColumnSpec reloadedCustom = afterSecondSave.getColumns().stream()
				.filter(c -> "CustomTag".equals(c.getColumnName()))
				.findFirst()
				.orElse(null);
		assertNotNull(reloadedCustom, "Newly added CustomTag column should exist after save");
		assertEquals("'TAG'", reloadedCustom.getSelectClause());
		if (summaryMenu != null) {
			assertEquals(0, afterSecondSave.getParentMenuId(), "Selecting (Root) should move existing menu node to parent 0");
		}
	}

	@Test
	public void testRawFromClauseFallbackOnComplexSql() {
		MInfoWindow iw = new MInfoWindow(Env.getCtx(), 0, getTrxName());
		iw.setAD_Table_ID(MOrder.Table_ID);
		iw.setName("IWB Complex From Test");
		iw.setFromClause("C_Order a RIGHT OUTER JOIN C_BPartner bp ON (a.C_BPartner_ID=bp.C_BPartner_ID)");
		try {
			PO.setCrossTenantSafe();
			iw.saveEx(getTrxName());
		} finally {
			PO.clearCrossTenantSafe();
		}

		InfoWindowBuilderModel loaded = service.loadFromExisting(Env.getCtx(), iw.getAD_InfoWindow_ID(), getTrxName());
		assertTrue(loaded.isRawFromOverride(), "RIGHT OUTER JOIN should trigger rawFromOverride fallback");
		assertEquals(iw.getFromClause(), loaded.getFromClause());

		List<TableColumnsGroup> groups = service.getAvailableTableColumns(Env.getCtx(), loaded);
		assertEquals(2, groups.size(), "Available table columns should still resolve both tables via AccessSqlParser");
		assertEquals(MTable.getTableName(Env.getCtx(), MOrder.Table_ID), groups.get(0).getTable().getTableName());
	}

	@Test
	public void testUserDefInfoCustomizationRoundTrip() {
		MInfoWindow baseIW = new Query(Env.getCtx(), MInfoWindow.Table_Name, "IsValid='Y'", getTrxName())
				.setOnlyActiveRecords(true)
				.setOrderBy("AD_InfoWindow_ID")
				.first();
		assertNotNull(baseIW, "Expected at least one valid AD_InfoWindow in GardenWorld");

		MUserDefInfo udi = new MUserDefInfo(Env.getCtx(), 0, getTrxName());
		udi.setAD_InfoWindow_ID(baseIW.getAD_InfoWindow_ID());
		udi.saveEx(getTrxName());

		InfoWindowBuilderModel model = service.loadFromUserDefInfo(Env.getCtx(), udi.getAD_UserDef_Info_ID(), getTrxName());
		assertTrue(model.isCustomizationMode());
		assertEquals(udi.getAD_UserDef_Info_ID(), model.getAdUserDefInfoId());
		assertEquals(baseIW.getAD_InfoWindow_ID(), model.getAdInfoWindowId());
		assertFalse(model.getColumns().isEmpty());

		InfoColumnSpec firstCol = model.getColumns().get(0);
		assertFalse(service.isColumnCustomized(model, firstCol));

		// Customize header name and first column
		model.setName("Custom Info Title");
		firstCol.setName("Custom Col Label");
		boolean origDisplayed = firstCol.isDisplayed();
		firstCol.setDisplayed(!origDisplayed);
		assertTrue(service.isColumnCustomized(model, firstCol));

		MUserDefInfo saved = service.saveUserDefInfo(Env.getCtx(), model, getTrxName());
		assertEquals("Custom Info Title", saved.getName());

		int overrideCount = DB.getSQLValueEx(getTrxName(),
				"SELECT COUNT(*) FROM AD_UserDef_Info_Column WHERE AD_UserDef_Info_ID=?",
				saved.getAD_UserDef_Info_ID());
		assertEquals(1, overrideCount, "Only the single modified column should produce an AD_UserDef_Info_Column row");

		// Reload and verify overrides
		InfoWindowBuilderModel reloaded = service.loadFromUserDefInfo(Env.getCtx(), saved.getAD_UserDef_Info_ID(), getTrxName());
		assertEquals("Custom Info Title", reloaded.getName());
		InfoColumnSpec reloadedCol = reloaded.getColumns().stream()
				.filter(c -> c.getAdInfoColumnId() == firstCol.getAdInfoColumnId())
				.findFirst()
				.orElse(null);
		assertNotNull(reloadedCol);
		assertEquals("Custom Col Label", reloadedCol.getName());
		assertEquals(!origDisplayed, reloadedCol.isDisplayed());
		assertTrue(service.isColumnCustomized(reloaded, reloadedCol));

		// Reset column to base and re-save -> override row should be deleted
		service.resetColumnToBase(reloaded, reloadedCol);
		assertFalse(service.isColumnCustomized(reloaded, reloadedCol));
		service.saveUserDefInfo(Env.getCtx(), reloaded, getTrxName());

		int afterResetCount = DB.getSQLValueEx(getTrxName(),
				"SELECT COUNT(*) FROM AD_UserDef_Info_Column WHERE AD_UserDef_Info_ID=?",
				saved.getAD_UserDef_Info_ID());
		assertEquals(0, afterResetCount, "Resetting column to base should delete its AD_UserDef_Info_Column row");

		// Clearing a non-empty inherited string in customization mode stores null (inherits base)
		// and does not create an empty override row
		String origBaseName = reloadedCol.getName();
		assertFalse(origBaseName == null || origBaseName.isEmpty(), "Expected non-empty base column name");
		reloadedCol.setName("");
		assertFalse(service.isColumnCustomized(reloaded, reloadedCol),
				"Empty string should inherit base value rather than creating an override");
		reloaded.setDescription("Custom Desc");
		MUserDefInfo savedDesc = service.saveUserDefInfo(Env.getCtx(), reloaded, getTrxName());
		assertEquals("Custom Desc", savedDesc.getDescription());
		reloaded.setDescription("");
		MUserDefInfo savedEmpty = service.saveUserDefInfo(Env.getCtx(), reloaded, getTrxName());
		assertNull(savedEmpty.getDescription(), "Empty header string should be saved as null to inherit base");
		int afterEmptyCount = DB.getSQLValueEx(getTrxName(),
				"SELECT COUNT(*) FROM AD_UserDef_Info_Column WHERE AD_UserDef_Info_ID=?",
				savedEmpty.getAD_UserDef_Info_ID());
		assertEquals(0, afterEmptyCount, "Clearing inherited column string should not create an AD_UserDef_Info_Column row");
		InfoWindowBuilderModel reloadedAfterEmpty = service.loadFromUserDefInfo(Env.getCtx(), savedEmpty.getAD_UserDef_Info_ID(), getTrxName());
		assertEquals(baseIW.getDescription() != null ? baseIW.getDescription() : "", reloadedAfterEmpty.getDescription(),
				"Reload should inherit base description when override is null");
	}

	@Test
	public void testParseExistingBusinessPartnerInfoFromClause() {
		MInfoWindow bpInfo = new Query(Env.getCtx(), MInfoWindow.Table_Name, "Name=?", getTrxName())
				.setParameters("Business Partner Info")
				.setOnlyActiveRecords(true)
				.first();
		assertNotNull(bpInfo, "Expected seeded Business Partner Info window");

		InfoWindowBuilderModel loaded = service.loadFromExisting(Env.getCtx(), bpInfo.getAD_InfoWindow_ID(), getTrxName());
		assertFalse(loaded.isRawFromOverride(), "Business Partner Info FROM clause should parse into guided joins: " + loaded.getFromClause());
		assertTrue(loaded.getJoins().size() >= 2, "Expected Business Partner Info joins to be populated");
	}

	@Test
	public void testSaveSystemInfoWindowBlockedInTenantSession() {
		assertTrue(Env.getAD_Client_ID(Env.getCtx()) > 0, "Test runs in tenant session");
		InfoWindowBuilderModel model = service.createForTable(Env.getCtx(), MTest.Table_ID, getTrxName());
		model.setName("Tenant Blocked Save Test");
		assertThrows(AdempiereException.class, () -> service.save(Env.getCtx(), model, getTrxName()),
				"Saving AD_InfoWindow from a tenant session must be rejected");
	}

	@Test
	public void testSummaryMenusClientScoping() {
		MMenu tenantSummary = new MMenu(Env.getCtx(), 0, getTrxName());
		tenantSummary.setName("IWB Tenant Summary Folder");
		tenantSummary.setIsSummary(true);
		tenantSummary.setEntityType("U");
		tenantSummary.saveEx(getTrxName());
		assertEquals(Env.getAD_Client_ID(Env.getCtx()), tenantSummary.getAD_Client_ID());

		// System context (AD_Client_ID=0) must NOT see tenant-level summary menus
		Properties sysCtx = new Properties();
		sysCtx.putAll(Env.getCtx());
		Env.setContext(sysCtx, Env.AD_CLIENT_ID, 0);
		List<MMenu> sysMenus = service.getSummaryMenus(sysCtx, getTrxName());
		boolean sysSeesTenant = sysMenus.stream()
				.anyMatch(m -> m.getAD_Menu_ID() == tenantSummary.getAD_Menu_ID());
		assertFalse(sysSeesTenant, "System summary menus must not include tenant-level menus");

		// Tenant context sees its own summary menu
		List<MMenu> tenantMenus = service.getSummaryMenus(Env.getCtx(), getTrxName());
		boolean tenantSeesOwn = tenantMenus.stream()
				.anyMatch(m -> m.getAD_Menu_ID() == tenantSummary.getAD_Menu_ID());
		assertTrue(tenantSeesOwn, "Tenant summary menus should include its own tenant menu");
	}

	@Test
	public void testValidateRespectsTableAccessAndSanitizesDbErrorsInTenantSession() {
		assertTrue(Env.getAD_Client_ID(Env.getCtx()) > 0, "Test runs in tenant session");

		// 1. Invalid column SQL in tenant session must not leak raw DB column/table error details
		InfoWindowBuilderModel badColModel = service.createForTable(Env.getCtx(), MTest.Table_ID, getTrxName());
		badColModel.setName("Tenant Sanitized Error Test");
		InfoColumnSpec badCol = new InfoColumnSpec();
		badCol.setColumnName("BadCol");
		badCol.setName("Bad Column");
		badCol.setSelectClause("a.NonExistentColumn_XYZ_123");
		badCol.setAdReferenceId(DisplayType.String);
		badCol.setDisplayed(true);
		badCol.setSeqNo(999);
		badColModel.getColumns().add(badCol);

		ValidationResult badResult = service.validate(Env.getCtx(), badColModel);
		assertFalse(badResult.isValid());
		assertFalse(badResult.getErrorMessage().toLowerCase().contains("nonexistentcolumn_xyz_123"),
				"Tenant validation error must not leak raw database column error text: " + badResult.getErrorMessage());

		// 2. Unmapped/raw DB catalog table must be rejected before JDBC execution
		InfoWindowBuilderModel rawCatalogModel = service.createForTable(Env.getCtx(), MTest.Table_ID, getTrxName());
		rawCatalogModel.setName("Tenant Raw Catalog Test");
		rawCatalogModel.setFromClause("Test a CROSS JOIN information_schema_fake_tbl s");
		ValidationResult unmappedResult = service.validate(Env.getCtx(), rawCatalogModel);
		assertFalse(unmappedResult.isValid());
		assertEquals(Msg.getMsg(Env.getCtx(), "AccessTableNoView"), unmappedResult.getErrorMessage());

		// 3. Lowercase subquery in FROM clause referencing an excluded table must be rejected
		MTableAccess excludeTa = new MTableAccess(Env.getCtx(), 0, getTrxName());
		excludeTa.setAD_Table_ID(MOrder.Table_ID);
		excludeTa.setAD_Role_ID(DictionaryIDs.AD_Role.GARDEN_WORLD_USER.id);
		excludeTa.setIsExclude(true);
		excludeTa.setIsReadOnly(false);
		excludeTa.setAccessTypeRule(MTableAccess.ACCESSTYPERULE_Accessing);
		excludeTa.saveEx(getTrxName());

		Properties restrictedCtx = new Properties();
		restrictedCtx.putAll(Env.getCtx());
		Env.setContext(restrictedCtx, Env.AD_ROLE_ID, DictionaryIDs.AD_Role.GARDEN_WORLD_USER.id);
		MRole restrictedRole = new MRole(restrictedCtx, DictionaryIDs.AD_Role.GARDEN_WORLD_USER.id, getTrxName());
		restrictedRole.loadAccess(true);

		try (MockedStatic<MRole> mockedRole = Mockito.mockStatic(MRole.class, Mockito.CALLS_REAL_METHODS)) {
			mockedRole.when(() -> MRole.get(restrictedCtx, DictionaryIDs.AD_Role.GARDEN_WORLD_USER.id, Env.getAD_User_ID(restrictedCtx), false))
					.thenReturn(restrictedRole);

			InfoWindowBuilderModel excludedTableModel = service.createForTable(restrictedCtx, MOrder.Table_ID, getTrxName());
			excludedTableModel.setName("Restricted Role Order Test");
			ValidationResult deniedPrimary = service.validate(restrictedCtx, excludedTableModel);
			assertFalse(deniedPrimary.isValid(), "Validation must reject primary table denied by role table access");
			assertEquals(Msg.getMsg(restrictedCtx, "AccessTableNoView"), deniedPrimary.getErrorMessage());

			InfoWindowBuilderModel subqueryModel = service.createForTable(restrictedCtx, MTest.Table_ID, getTrxName());
			subqueryModel.setName("Restricted Role Subquery Test");
			subqueryModel.setFromClause("Test a left join (select C_Order_ID from C_Order) o on (a.Test_ID=o.C_Order_ID)");
			ValidationResult deniedSubquery = service.validate(restrictedCtx, subqueryModel);
			assertFalse(deniedSubquery.isValid(), "Validation must reject subquery referencing excluded table");
			assertEquals(Msg.getMsg(restrictedCtx, "AccessTableNoView"), deniedSubquery.getErrorMessage());
		}

		// 4. Valid query in tenant session includes role access SQL (matching InfoWindow preview)
		InfoWindowBuilderModel validModel = service.createForTable(Env.getCtx(), MTest.Table_ID, getTrxName());
		validModel.setName("Tenant Valid SQL Test");
		ValidationResult validResult = service.validate(Env.getCtx(), validModel);
		assertTrue(validResult.isValid(), "Valid query should succeed: " + validResult.getErrorMessage());
		assertTrue(validResult.getGeneratedSql().contains("AD_Client_ID"),
				"Validation SQL should apply role access SQL: " + validResult.getGeneratedSql());
	}

	@Test
	public void testSaveUserDefInfoIdentityFieldsSetOnlyOnNew() {
		MInfoWindow baseIW = new Query(Env.getCtx(), MInfoWindow.Table_Name, "IsValid='Y'", getTrxName())
				.setOnlyActiveRecords(true)
				.setOrderBy("AD_InfoWindow_ID")
				.first();
		assertNotNull(baseIW, "Expected at least one valid AD_InfoWindow in GardenWorld");

		InfoWindowBuilderModel newModel = service.loadFromExisting(Env.getCtx(), baseIW.getAD_InfoWindow_ID(), getTrxName());
		newModel.setCustomizationMode(true);
		newModel.setAdUserDefInfoId(0);
		newModel.setUserDefRoleId(DictionaryIDs.AD_Role.GARDEN_WORLD_USER.id);
		newModel.setUserDefUserId(DictionaryIDs.AD_User.GARDEN_USER.id);
		newModel.setUserDefLanguage("en_US");
		newModel.setName("Scoped New Customization");

		MUserDefInfo created = service.saveUserDefInfo(Env.getCtx(), newModel, getTrxName());
		assertEquals(DictionaryIDs.AD_Role.GARDEN_WORLD_USER.id, created.getAD_Role_ID());
		assertEquals(DictionaryIDs.AD_User.GARDEN_USER.id, created.getAD_User_ID());
		assertEquals("en_US", created.getAD_Language());

		// Reload, mutate identity fields on the model, and update -> DB identity fields must stay unchanged
		InfoWindowBuilderModel reloaded = service.loadFromUserDefInfo(Env.getCtx(), created.getAD_UserDef_Info_ID(), getTrxName());
		assertEquals(DictionaryIDs.AD_Role.GARDEN_WORLD_USER.id, reloaded.getUserDefRoleId());
		assertEquals(DictionaryIDs.AD_User.GARDEN_USER.id, reloaded.getUserDefUserId());
		assertEquals("en_US", reloaded.getUserDefLanguage());

		reloaded.setUserDefRoleId(0);
		reloaded.setUserDefUserId(0);
		reloaded.setUserDefLanguage("");
		reloaded.setName("Scoped Updated Customization");
		MUserDefInfo updated = service.saveUserDefInfo(Env.getCtx(), reloaded, getTrxName());
		assertEquals(DictionaryIDs.AD_Role.GARDEN_WORLD_USER.id, updated.getAD_Role_ID());
		assertEquals(DictionaryIDs.AD_User.GARDEN_USER.id, updated.getAD_User_ID());
		assertEquals("en_US", updated.getAD_Language());
		assertEquals("Scoped Updated Customization", updated.getName());
	}

	@Test
	public void testParseFromClausePreservesWhitespaceInLiterals() {
		MInfoWindow iw = new MInfoWindow(Env.getCtx(), 0, getTrxName());
		iw.setAD_Table_ID(MOrder.Table_ID);
		iw.setName("IWB Literal Whitespace Test");
		iw.setFromClause("C_Order a\nLEFT JOIN C_BPartner bp ON (a.C_BPartner_ID=bp.C_BPartner_ID AND bp.Name='A  B')");
		try {
			PO.setCrossTenantSafe();
			iw.saveEx(getTrxName());
		} finally {
			PO.clearCrossTenantSafe();
		}

		InfoWindowBuilderModel loaded = service.loadFromExisting(Env.getCtx(), iw.getAD_InfoWindow_ID(), getTrxName());
		assertFalse(loaded.isRawFromOverride(), "Guided parser should handle literal in ON clause");
		assertEquals(1, loaded.getJoins().size());
		assertEquals("a.C_BPartner_ID=bp.C_BPartner_ID AND bp.Name='A  B'", loaded.getJoins().get(0).getCustomOnClause());
		String rebuilt = service.buildFromClause(loaded);
		assertTrue(rebuilt.contains("bp.Name='A  B'"), "Rebuilt FROM clause should preserve whitespace inside SQL literal: " + rebuilt);
	}

	@Test
	public void testRenameAliasReferences() {
		InfoWindowBuilderModel model = service.createForTable(Env.getCtx(), MOrder.Table_ID, getTrxName());
		model.setWhereClause("a.IsSOTrx='Y' AND a.Description<>'a.Literal' AND foo_a.Bar=1 /* a.Comment */ -- a.Line\nAND @a.Ctx@='X'");
		model.setOrderByClause("a.DocumentNo, a.DateOrdered");
		model.setOtherClause("GROUP BY a.DocumentNo");

		JoinSpec join1 = new JoinSpec();
		join1.setRightTableName("C_BPartner");
		join1.setRightAlias("bp");
		join1.setLeftAlias("a");
		join1.setLeftColumnName("C_BPartner_ID");
		join1.setRightColumnName("C_BPartner_ID");
		join1.setCustomOnClause("a.C_BPartner_ID=bp.C_BPartner_ID AND bp.Name='bp.Test'");
		model.getJoins().add(join1);

		JoinSpec join2 = new JoinSpec();
		join2.setRightTableName("C_BPartner_Location");
		join2.setRightAlias("bpl");
		join2.setLeftAlias("bp");
		join2.setLeftColumnName("C_BPartner_ID");
		join2.setRightColumnName("C_BPartner_ID");
		model.getJoins().add(join2);

		InfoColumnSpec colSubCorr = new InfoColumnSpec();
		colSubCorr.setColumnName("CorrName");
		colSubCorr.setSelectClause("(SELECT x.Name FROM C_BPartner x WHERE x.C_BPartner_ID=a.C_BPartner_ID)");
		colSubCorr.setSourceTableAlias("a");
		model.getColumns().add(colSubCorr);

		InfoColumnSpec colSubShadow = new InfoColumnSpec();
		colSubShadow.setColumnName("ShadowName");
		colSubShadow.setSelectClause("(SELECT a.Name FROM C_BPartner a WHERE a.IsActive='Y')");
		model.getColumns().add(colSubShadow);

		InfoColumnSpec colQuoted = new InfoColumnSpec();
		colQuoted.setColumnName("QuotedCol");
		colQuoted.setSelectClause("\"a.Weird\" || a.DocumentNo");
		model.getColumns().add(colQuoted);

		InfoColumnSpec colJoin = new InfoColumnSpec();
		colJoin.setColumnName("BPName");
		colJoin.setSelectClause("bp.Name");
		colJoin.setSourceTableAlias("bp");
		model.getColumns().add(colJoin);

		// Rename primary alias a -> ord
		int updated = service.renameAliasReferences(model, "a", "ord");
		assertTrue(updated > 0);
		assertEquals("ord.IsSOTrx='Y' AND ord.Description<>'a.Literal' AND foo_a.Bar=1 /* a.Comment */ -- a.Line\nAND @a.Ctx@='X'",
				model.getWhereClause());
		assertEquals("ord.DocumentNo, ord.DateOrdered", model.getOrderByClause());
		assertEquals("GROUP BY ord.DocumentNo", model.getOtherClause());
		assertEquals("ord", join1.getLeftAlias());
		assertEquals("ord.C_BPartner_ID=bp.C_BPartner_ID AND bp.Name='bp.Test'", join1.getCustomOnClause());
		assertEquals("(SELECT x.Name FROM C_BPartner x WHERE x.C_BPartner_ID=ord.C_BPartner_ID)", colSubCorr.getSelectClause());
		assertEquals("ord", colSubCorr.getSourceTableAlias());
		assertEquals("(SELECT a.Name FROM C_BPartner a WHERE a.IsActive='Y')", colSubShadow.getSelectClause());
		assertEquals("\"a.Weird\" || ord.DocumentNo", colQuoted.getSelectClause());

		// Rename join alias bp -> partner
		int joinUpdated = service.renameAliasReferences(model, "bp", "partner");
		assertTrue(joinUpdated > 0);
		assertEquals("ord.C_BPartner_ID=partner.C_BPartner_ID AND partner.Name='bp.Test'", join1.getCustomOnClause());
		assertEquals("partner", join2.getLeftAlias());
		assertEquals("partner.Name", colJoin.getSelectClause());
		assertEquals("partner", colJoin.getSourceTableAlias());

		// Verify rebuilt FROM + validate succeeds for renamed primary alias on freshly seeded model
		InfoWindowBuilderModel seeded = service.createForTable(Env.getCtx(), MOrder.Table_ID, getTrxName());
		seeded.setPrimaryAlias("ord");
		service.renameAliasReferences(seeded, "a", "ord");
		service.buildFromClause(Env.getCtx(), seeded);
		ValidationResult result = service.validate(Env.getCtx(), seeded);
		assertTrue(result.isValid(), "Validation should pass after primary alias rename: " + result.getErrorMessage());
		assertTrue(result.getGeneratedSql().contains("FROM C_Order ord"));
	}

	@Test
	public void testLinkedColumnIdsPersistedAndSurviveRename() {
		InfoWindowBuilderModel model = service.createForTable(Env.getCtx(), MTest.Table_ID, getTrxName());
		model.setName("IWB Linked Col Rename Test");

		InfoColumnSpec linkedCol = new InfoColumnSpec();
		linkedCol.setColumnName("LinkColOrig");
		linkedCol.setName("Link Col");
		linkedCol.setSelectClause("'L'");
		linkedCol.setAdReferenceId(DisplayType.String);
		linkedCol.setDisplayed(true);
		linkedCol.setSeqNo(900);
		model.getColumns().add(linkedCol);

		InfoColumnSpec otherCol = model.getColumns().get(0);

		MProcess anyProcess = new Query(Env.getCtx(), MProcess.Table_Name, null, getTrxName())
				.setOnlyActiveRecords(true)
				.setOrderBy("AD_Process_ID")
				.first();
		assertNotNull(anyProcess);

		InfoProcessSpec psLinked = new InfoProcessSpec();
		psLinked.setAdProcessId(anyProcess.getAD_Process_ID());
		psLinked.setLayoutType(MInfoProcess.LAYOUTTYPE_Button);
		psLinked.setColumnNameRef("LinkColOrig");
		psLinked.setAdInfoColumnId(0);
		psLinked.setSeqNo(10);
		model.getProcesses().add(psLinked);

		InfoProcessSpec psOther = new InfoProcessSpec();
		psOther.setAdProcessId(anyProcess.getAD_Process_ID());
		psOther.setLayoutType(MInfoProcess.LAYOUTTYPE_Button);
		psOther.setColumnNameRef(otherCol.getColumnName());
		psOther.setAdInfoColumnId(0);
		psOther.setSeqNo(20);
		model.getProcesses().add(psOther);

		MInfoWindow anyExistingIW = new Query(Env.getCtx(), MInfoWindow.Table_Name, "IsValid='Y'", getTrxName())
				.setOnlyActiveRecords(true)
				.setOrderBy("AD_InfoWindow_ID")
				.first();
		MInfoColumn anyRelCol = anyExistingIW != null
				? new Query(Env.getCtx(), MInfoColumn.Table_Name, "AD_InfoWindow_ID=?", getTrxName())
						.setParameters(anyExistingIW.getAD_InfoWindow_ID())
						.setOnlyActiveRecords(true)
						.first()
				: null;
		InfoRelatedSpec rsLinked = null;
		if (anyExistingIW != null && anyRelCol != null) {
			rsLinked = new InfoRelatedSpec();
			rsLinked.setName("Related Link Test");
			rsLinked.setRelatedInfoId(anyExistingIW.getAD_InfoWindow_ID());
			rsLinked.setRelatedColumnId(anyRelCol.getAD_InfoColumn_ID());
			rsLinked.setParentColumnNameRef("LinkColOrig");
			rsLinked.setParentRelatedColumnId(0);
			rsLinked.setSeqNo(10);
			model.getRelatedInfos().add(rsLinked);
		}

		MInfoWindow saved;
		try {
			PO.setCrossTenantSafe();
			saved = service.save(Env.getCtx(), model, getTrxName());
		} finally {
			PO.clearCrossTenantSafe();
		}

		assertTrue(linkedCol.getAdInfoColumnId() > 0);
		assertTrue(otherCol.getAdInfoColumnId() > 0);
		assertEquals(linkedCol.getAdInfoColumnId(), psLinked.getAdInfoColumnId(),
				"save should write back resolved AD_InfoColumn_ID on InfoProcessSpec");
		assertEquals(otherCol.getAdInfoColumnId(), psOther.getAdInfoColumnId(),
				"save should write back resolved AD_InfoColumn_ID on unrelated InfoProcessSpec");
		if (rsLinked != null) {
			assertEquals(linkedCol.getAdInfoColumnId(), rsLinked.getParentRelatedColumnId(),
					"save should write back resolved ParentRelatedColumn_ID on InfoRelatedSpec");
		}

		// Rename the linked column and re-save -> resolved IDs must remain intact
		linkedCol.setColumnName("LinkColRenamed");
		try {
			PO.setCrossTenantSafe();
			service.save(Env.getCtx(), model, getTrxName());
		} finally {
			PO.clearCrossTenantSafe();
		}

		int dbProcColId = DB.getSQLValueEx(getTrxName(),
				"SELECT AD_InfoColumn_ID FROM AD_InfoProcess WHERE AD_InfoProcess_ID=?",
				psLinked.getAdInfoProcessId());
		assertEquals(linkedCol.getAdInfoColumnId(), dbProcColId,
				"Process column link should survive renaming the column after save");
		int dbOtherProcColId = DB.getSQLValueEx(getTrxName(),
				"SELECT AD_InfoColumn_ID FROM AD_InfoProcess WHERE AD_InfoProcess_ID=?",
				psOther.getAdInfoProcessId());
		assertEquals(otherCol.getAdInfoColumnId(), dbOtherProcColId,
				"Unrelated process column link must be preserved");
		if (rsLinked != null) {
			int dbRelParentColId = DB.getSQLValueEx(getTrxName(),
					"SELECT ParentRelatedColumn_ID FROM AD_InfoRelated WHERE AD_InfoRelated_ID=?",
					rsLinked.getAdInfoRelatedId());
			assertEquals(linkedCol.getAdInfoColumnId(), dbRelParentColId,
					"Related info parent column link should survive renaming the column after save");
		}
	}

	@Test
	public void testParseRawFromClauseBeforeAddingJoin() {
		InfoWindowBuilderModel model = service.createForTable(Env.getCtx(), MOrder.Table_ID, getTrxName());
		model.setRawFromOverride(true);
		model.setFromClause("C_Order a\nLEFT JOIN C_BPartner bp ON (a.C_BPartner_ID=bp.C_BPartner_ID)");
		assertTrue(service.parseFromClauseIntoModel(Env.getCtx(), model),
				"Guided-compatible raw FROM should parse into model joins");
		assertFalse(model.isRawFromOverride());
		assertEquals(1, model.getJoins().size());
		assertEquals("C_BPartner", model.getJoins().get(0).getRightTableName());
		assertEquals("bp", model.getJoins().get(0).getRightAlias());

		// Unrepresentable raw FROM must stay in raw mode and preserve existing model joins
		model.setRawFromOverride(true);
		model.setFromClause("C_Order a\nRIGHT OUTER JOIN C_BPartner bp ON (a.C_BPartner_ID=bp.C_BPartner_ID)");
		assertFalse(service.parseFromClauseIntoModel(Env.getCtx(), model),
				"Unsupported raw FROM must return false and stay in raw mode");
		assertTrue(model.isRawFromOverride());
		assertEquals(1, model.getJoins().size(), "Existing joins must be preserved when raw FROM parse fails");
	}

	@Test
	public void testUnaliasedJoinPreservesOnClause() {
		InfoWindowBuilderModel model = service.createForTable(Env.getCtx(), MOrder.Table_ID, getTrxName());
		model.setFromClause("C_Order a LEFT JOIN C_BPartner ON a.C_BPartner_ID=C_BPartner.C_BPartner_ID");
		assertTrue(service.parseFromClauseIntoModel(Env.getCtx(), model));
		assertEquals(1, model.getJoins().size());
		assertEquals("a.C_BPartner_ID=C_BPartner.C_BPartner_ID", model.getJoins().get(0).getEffectiveOnClause());
		String rebuilt = service.buildFromClause(Env.getCtx(), model);
		assertEquals("C_Order a\nLEFT OUTER JOIN C_BPartner ON (a.C_BPartner_ID=C_BPartner.C_BPartner_ID)", rebuilt);

		// Reversed equality orientation
		model.setFromClause("C_Order a LEFT JOIN C_BPartner ON C_BPartner.C_BPartner_ID=a.C_BPartner_ID");
		assertTrue(service.parseFromClauseIntoModel(Env.getCtx(), model));
		assertEquals("a.C_BPartner_ID=C_BPartner.C_BPartner_ID", model.getJoins().get(0).getEffectiveOnClause());
		assertEquals("C_Order a\nLEFT OUTER JOIN C_BPartner ON (a.C_BPartner_ID=C_BPartner.C_BPartner_ID)",
				service.buildFromClause(Env.getCtx(), model));

		// Aliased join behavior preserved
		model.setFromClause("C_Order a LEFT JOIN C_BPartner bp ON a.C_BPartner_ID=bp.C_BPartner_ID");
		assertTrue(service.parseFromClauseIntoModel(Env.getCtx(), model));
		assertEquals("bp", model.getJoins().get(0).getRightAlias());
		assertEquals("C_Order a\nLEFT OUTER JOIN C_BPartner bp ON (a.C_BPartner_ID=bp.C_BPartner_ID)",
				service.buildFromClause(Env.getCtx(), model));
	}
}

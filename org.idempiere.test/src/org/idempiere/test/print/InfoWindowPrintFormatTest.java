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
package org.idempiere.test.print;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.FileInputStream;
import java.io.StringWriter;
import java.util.List;
import java.util.Properties;

import org.adempiere.exceptions.AdempiereException;
import org.apache.ecs.ConcreteElement;
import org.apache.ecs.xhtml.a;
import org.apache.ecs.xhtml.body;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.compiere.model.AccessSqlParser;
import org.compiere.model.AccessSqlParser.TableInfo;
import org.compiere.model.MInfoColumn;
import org.compiere.model.MInfoWindow;
import org.compiere.model.MPInstance;
import org.compiere.model.MPInstancePara;
import org.compiere.model.MProcess;
import org.compiere.model.MProcessPara;
import org.compiere.model.MQuery;
import org.compiere.model.MRefTable;
import org.compiere.model.MReference;
import org.compiere.model.MReportView;
import org.compiere.model.MRole;
import org.compiere.model.MTable;
import org.compiere.model.PrintInfo;
import org.compiere.model.Query;
import org.compiere.model.X_AD_InfoRelated;
import org.compiere.print.DataEngine;
import org.compiere.print.IHTMLExtension;
import org.compiere.print.MPrintFormat;
import org.compiere.print.MPrintFormatItem;
import org.compiere.print.PrintData;
import org.compiere.print.PrintDataElement;
import org.compiere.print.PrintFormatUtil;
import org.compiere.print.ReportEngine;
import org.compiere.print.layout.LayoutEngine;
import org.compiere.util.DB;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.KeyNamePair;
import org.idempiere.db.util.SQLFragment;
import org.idempiere.print.renderer.HTMLReportRenderer;
import org.idempiere.print.renderer.HTMLReportRendererConfiguration;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * Integration tests for Info Window backed Print Formats (IDEMPIERE-7270).
 */
public class InfoWindowPrintFormatTest extends AbstractTestCase {

	private MInfoWindow getBusinessPartnerInfoWindow() {
		MInfoWindow iw = MInfoWindow.get("C_BPartner", getTrxName());
		assertNotNull(iw, "Expected accessible C_BPartner Info Window in GardenWorld");
		assertTrue(iw.isValid(), "Expected C_BPartner Info Window to be valid");
		return iw;
	}

	private void setDefaultPrintSettings(MPrintFormat pf) {
		MPrintFormat existing = MPrintFormat.get(Env.getCtx(), 118, false);
		assertNotNull(existing, "Expected base Print Format 118 in seed DB");
		pf.setAD_PrintColor_ID(existing.getAD_PrintColor_ID());
		pf.setAD_PrintFont_ID(existing.getAD_PrintFont_ID());
		pf.setAD_PrintPaper_ID(existing.getAD_PrintPaper_ID());
	}

	@Test
	public void testCreateFromInfoWindowAndItems() {
		MInfoWindow iw = getBusinessPartnerInfoWindow();
		MPrintFormat pf = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), iw.getAD_InfoWindow_ID(), 0, "Test BP Info PF", false, getTrxName());
		assertNotNull(pf, "PrintFormat should be created from Info Window");
		assertEquals(iw.getAD_InfoWindow_ID(), pf.getAD_InfoWindow_ID());
		assertEquals(iw.getAD_Table_ID(), pf.getAD_Table_ID(), "AD_Table_ID must sync from Info Window");

		MPrintFormatItem[] items = pf.getAllItems();
		assertEquals(iw.getInfoColumns().length, items.length,
			"Expected one PrintFormatItem per active AD_InfoColumn");

		boolean foundPrinted = false;
		MPrintFormatItem sampleItem = null;
		for (MPrintFormatItem item : items) {
			assertTrue(item.getAD_InfoColumn_ID() > 0, "Item must reference AD_InfoColumn_ID");
			assertEquals(0, item.getAD_Column_ID(), "Item must not reference AD_Column_ID");
			assertNotNull(item.getColumnName(), "getColumnName() must resolve from AD_InfoColumn");
			if (item.isPrinted()) {
				foundPrinted = true;
				assertTrue(item.getSeqNo() > 0);
			} else {
				assertEquals(0, item.getSeqNo());
			}
			if (sampleItem == null && item.isPrinted())
				sampleItem = item;
		}
		assertTrue(foundPrinted, "At least one displayed Info Column should be printed");

		// PrintFormatUtil.addMissingColumns should add 0 when complete, and 1 after deleting an item
		PrintFormatUtil util = new PrintFormatUtil(Env.getCtx());
		assertEquals(0, util.addMissingColumns(pf), "No missing info columns expected");

		assertNotNull(sampleItem);
		sampleItem.deleteEx(true, getTrxName());
		assertEquals(1, util.addMissingColumns(pf), "Deleted info column should be re-added");

		// Calling createFromInfoWindow with an existing AD_PrintFormat_ID and no missing columns
		// must retain all existing items in the returned format's cache (not replace with empty array).
		int expectedCount = pf.getAllItems().length;
		MPrintFormat refreshed = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), iw.getAD_InfoWindow_ID(), pf.getAD_PrintFormat_ID(), "Test BP Info PF", false, getTrxName());
		assertNotNull(refreshed);
		assertEquals(expectedCount, refreshed.getItemCount(),
			"Existing items must stay in cache when createFromInfoWindow runs on an existing PrintFormat");
	}

	@Test
	public void testValidationMutualExclusivity() {
		MInfoWindow iw = getBusinessPartnerInfoWindow();
		MReportView rv = new Query(Env.getCtx(), MReportView.Table_Name, null, getTrxName())
			.setOnlyActiveRecords(true)
			.first();
		assertNotNull(rv, "Expected at least one active AD_ReportView");

		MPrintFormat pf = new MPrintFormat(Env.getCtx(), 0, getTrxName());
		pf.setName("Test Mutual Exclusivity PF");
		setDefaultPrintSettings(pf);
		assertFalse(pf.isUseInfoWindow(), "IsUseInfoWindow must default to false");
		assertEquals(0, pf.getAD_InfoWindow_ID(), "AD_InfoWindow_ID must default to null/0");

		pf.setIsUseInfoWindow(true);
		assertFalse(pf.save(), "Should reject IsUseInfoWindow=Y without AD_InfoWindow_ID");

		pf.setAD_InfoWindow_ID(iw.getAD_InfoWindow_ID());
		pf.setAD_ReportView_ID(rv.getAD_ReportView_ID());
		assertFalse(pf.save(), "Should reject setting both AD_InfoWindow_ID and AD_ReportView_ID");

		pf.setAD_ReportView_ID(0);
		pf.setAD_Table_ID(MTable.getTable_ID("C_Order"));
		assertTrue(pf.save(), "Should save with only AD_InfoWindow_ID set");
		assertTrue(pf.isUseInfoWindow(), "IsUseInfoWindow must be true when AD_InfoWindow_ID is set");
		assertEquals(iw.getAD_Table_ID(), pf.getAD_Table_ID(), "beforeSave must sync AD_Table_ID from Info Window");
	}

	@Test
	public void testAccessiblePrintFormatsIsolation() {
		MInfoWindow iw = getBusinessPartnerInfoWindow();
		MPrintFormat iwPf = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), iw.getAD_InfoWindow_ID(), 0, "Isolated BP Info PF", false, getTrxName());
		assertNotNull(iwPf);

		List<KeyNamePair> tableFormats = MPrintFormat.getAccessiblePrintFormats(iw.getAD_Table_ID(), 0, getTrxName(), false);
		assertTrue(tableFormats.stream().noneMatch(p -> p.getKey() == iwPf.getAD_PrintFormat_ID()),
			"Table-based getAccessiblePrintFormats must exclude Info Window print formats");

		MPrintFormat defaultTablePf = MPrintFormat.get(Env.getCtx(), 0, iw.getAD_Table_ID());
		assertTrue(defaultTablePf == null || defaultTablePf.getAD_InfoWindow_ID() == 0,
			"MPrintFormat.get(ctx, 0, tableId) must exclude Info Window print formats");

		List<KeyNamePair> iwFormats = MPrintFormat.getAccessiblePrintFormatsForInfoWindow(
			iw.getAD_InfoWindow_ID(), getTrxName(), false);
		assertTrue(iwFormats.stream().anyMatch(p -> p.getKey() == iwPf.getAD_PrintFormat_ID()),
			"getAccessiblePrintFormatsForInfoWindow must include the Info Window print format");
	}

	@Test
	public void testDataEngineLoadPrintData() {
		MInfoWindow iw = getBusinessPartnerInfoWindow();
		String tableName = MTable.getTableName(Env.getCtx(), iw.getAD_Table_ID());
		MPrintFormat pf = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), iw.getAD_InfoWindow_ID(), 0, "DataEngine BP Info PF", false, getTrxName());
		assertNotNull(pf);

		// Add descending SortNo on Name item if present
		MPrintFormatItem nameItem = null;
		for (MPrintFormatItem item : pf.getAllItems()) {
			if ("Name".equalsIgnoreCase(item.getColumnName()) && item.isPrinted()) {
				nameItem = item;
				break;
			}
		}
		if (nameItem != null) {
			nameItem.setIsOrderBy(true);
			nameItem.setSortNo(10);
			nameItem.setIsDesc(true);
			nameItem.saveEx();
			pf.reloadItems();
			int[] orderIds = pf.getOrderAD_PrintFormatItem_IDs();
			assertEquals(1, orderIds.length);
			assertEquals(nameItem.getAD_PrintFormatItem_ID(), orderIds[0]);
		}

		// Load unfiltered data
		DataEngine de = new DataEngine(pf.getLanguage(), getTrxName());
		MQuery emptyQuery = new MQuery(tableName);
		PrintData pdAll = de.getPrintData(Env.getCtx(), pf, emptyQuery, false, null);
		assertNotNull(pdAll, "DataEngine should return PrintData for Info Window format");
		assertTrue(pdAll.getRowCount() > 0, "Expected Business Partner rows in GardenWorld");

		// Load with outer MQuery filter on Name
		MQuery outerQuery = new MQuery(tableName);
		outerQuery.addRestriction("Name", MQuery.LIKE, "%Joe%");
		PrintData pdOuter = new DataEngine(pf.getLanguage(), getTrxName())
			.getPrintData(Env.getCtx(), pf, outerQuery, false, null);
		assertNotNull(pdOuter);
		assertTrue(pdOuter.getRowCount() > 0, "Expected rows matching outer MQuery LIKE %Joe%");
		assertTrue(pdOuter.getRowCount() < pdAll.getRowCount(),
			"Outer MQuery LIKE %Joe% must filter out non-matching Business Partners");
		String expectedJoeName = DB.getSQLValueStringEx(getTrxName(),
			"SELECT Name FROM C_BPartner WHERE C_BPartner_ID=?", DictionaryIDs.C_BPartner.JOE_BLOCK.id);
		assertNotNull(expectedJoeName);
		List<String> outerNames = new java.util.ArrayList<>();
		for (int i = 0; i < pdOuter.getRowCount(); i++) {
			pdOuter.setRowIndex(i);
			Object nameNode = pdOuter.getNode("Name");
			assertTrue(nameNode instanceof PrintDataElement, "Expected Name node in outer filtered row " + i);
			String nameVal = ((PrintDataElement) nameNode).getValueDisplay(pf.getLanguage());
			assertTrue(nameVal != null && nameVal.toLowerCase().contains("joe"),
				"Outer filtered row " + i + " should match %Joe%: " + nameVal);
			outerNames.add(nameVal);
		}
		assertTrue(outerNames.contains(expectedJoeName),
			"Outer filtered result should contain seed partner " + expectedJoeName + ": " + outerNames);

		// Load with inner infoWindowFilter using bound parameter
		AccessSqlParser parser = new AccessSqlParser("SELECT * FROM " + iw.getFromClause());
		TableInfo[] tis = parser.getTableInfo(0);
		String alias = (tis != null && tis.length > 0 && tis[0].getSynonym() != null && !tis[0].getSynonym().isEmpty())
			? tis[0].getSynonym()
			: tableName;
		SQLFragment innerFilter = new SQLFragment("UPPER(" + alias + ".Name) LIKE UPPER(?)", List.of("%Joe%"));
		PrintData pdInner = new DataEngine(pf.getLanguage(), getTrxName())
			.getPrintData(Env.getCtx(), pf, emptyQuery, false, innerFilter);
		assertNotNull(pdInner);
		assertEquals(pdOuter.getRowCount(), pdInner.getRowCount(),
			"Inner bound filter and outer MQuery should return matching row counts");
		List<String> innerNames = new java.util.ArrayList<>();
		for (int i = 0; i < pdInner.getRowCount(); i++) {
			pdInner.setRowIndex(i);
			Object nameNode = pdInner.getNode("Name");
			assertTrue(nameNode instanceof PrintDataElement, "Expected Name node in inner filtered row " + i);
			String nameVal = ((PrintDataElement) nameNode).getValueDisplay(pf.getLanguage());
			assertTrue(nameVal != null && nameVal.toLowerCase().contains("joe"),
				"Inner filtered row " + i + " should match %Joe%: " + nameVal);
			innerNames.add(nameVal);
		}
		assertEquals(outerNames, innerNames,
			"Inner bound filter and outer MQuery should return the same matching Business Partner names");
	}

	@Test
	public void testMQueryWithInfoWindowParameters() {
		int bpTableId = MTable.getTable_ID("C_BPartner");
		int origClientId = Env.getAD_Client_ID(Env.getCtx());
		int origOrgId = Env.getAD_Org_ID(Env.getCtx());
		int origRoleId = Env.getAD_Role_ID(Env.getCtx());
		int origUserId = Env.getAD_User_ID(Env.getCtx());
		MInfoWindow iw = null;
		MInfoColumn joinedCol = null;
		MProcess proc = null;
		MProcessPara para = null;
		MPInstance pi = null;
		MPInstancePara pip = null;
		try {
			// AD_InfoWindow.afterSave inserts AD_InfoWindow_Access for all roles including System (client 0)
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, 100);

			iw = new MInfoWindow(Env.getCtx(), 0, null);
			iw.setName("Test MQuery Info PF " + System.currentTimeMillis());
			iw.setAD_Table_ID(bpTableId);
			iw.setFromClause("C_BPartner bp LEFT JOIN C_BP_Group bpg ON (bp.C_BP_Group_ID=bpg.C_BP_Group_ID)");
			iw.setIsValid(true);
			iw.saveEx();

			joinedCol = new MInfoColumn(iw);
			joinedCol.set_TrxName(null);
			joinedCol.setName("Group Name");
			joinedCol.setColumnName("BPGroupName");
			joinedCol.setSelectClause("bpg.Name");
			joinedCol.setAD_Reference_ID(DisplayType.String);
			joinedCol.setIsDisplayed(true);
			joinedCol.setSeqNo(10);
			joinedCol.saveEx();

			proc = new MProcess(Env.getCtx(), 0, null);
			proc.setValue("TestInfoPFProc_" + System.currentTimeMillis());
			proc.setName("Test Info PF Process");
			proc.setIsReport(true);
			proc.setAccessLevel(MProcess.ACCESSLEVEL_All);
			proc.saveEx();

			para = new MProcessPara(proc);
			para.set_TrxName(null);
			para.setName("Group Name");
			para.setColumnName("BPGroupName");
			para.setAD_Reference_ID(DisplayType.String);
			para.setSeqNo(10);
			para.saveEx();

			pi = new MPInstance(Env.getCtx(), proc.getAD_Process_ID(), bpTableId, 0, null);
			pi.saveEx();

			pip = new MPInstancePara(pi, 10);
			pip.set_TrxName(null);
			pip.setParameter("BPGroupName", "Standard");
			pip.saveEx();

			MQuery qWithoutIW = MQuery.get(Env.getCtx(), pi.getAD_PInstance_ID(), "C_BPartner", 0);
			MQuery qWithIW = MQuery.get(Env.getCtx(), pi.getAD_PInstance_ID(), "C_BPartner", iw.getAD_InfoWindow_ID());
			assertEquals(0, qWithoutIW.getRestrictionCount(),
				"Non-table parameter without InfoWindow should be display-only");
			assertEquals(1, qWithIW.getRestrictionCount(),
				"Parameter matching active AD_InfoColumn should become a SQL restriction");
			assertEquals("BPGroupName", qWithIW.getColumnName(0));
		} finally {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, 100);
			if (pip != null && pip.get_ID() > 0) pip.deleteEx(true, null);
			if (pi != null && pi.get_ID() > 0) pi.deleteEx(true, null);
			if (para != null && para.get_ID() > 0) para.deleteEx(true, null);
			if (proc != null && proc.get_ID() > 0) proc.deleteEx(true, null);
			if (joinedCol != null && joinedCol.get_ID() > 0) joinedCol.deleteEx(true, null);
			if (iw != null && iw.get_ID() > 0) {
				DB.executeUpdateEx("DELETE FROM AD_InfoWindow_Access WHERE AD_InfoWindow_ID=?", new Object[] {iw.getAD_InfoWindow_ID()}, null);
				iw.deleteEx(true, null);
			}
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, origClientId);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, origOrgId);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, origRoleId);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, origUserId);
		}
	}

	@Test
	public void testDataEngineDuplicateColumnNames() {
		// Create a minimal Info Window in trx (System ctx for AD_InfoWindow_Access cross-tenant check)
		int bpTableId = MTable.getTable_ID("C_BPartner");
		int origClientId = Env.getAD_Client_ID(Env.getCtx());
		int origOrgId = Env.getAD_Org_ID(Env.getCtx());
		int origRoleId = Env.getAD_Role_ID(Env.getCtx());
		int origUserId = Env.getAD_User_ID(Env.getCtx());
		MInfoWindow iw;
		try {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, 100);

			iw = new MInfoWindow(Env.getCtx(), 0, getTrxName());
			iw.setName("Test DupCol Info PF");
			iw.setAD_Table_ID(bpTableId);
			iw.setFromClause("C_BPartner bp LEFT JOIN C_BP_Group bpg ON (bp.C_BP_Group_ID=bpg.C_BP_Group_ID)");
			iw.setIsDistinct(true);
			iw.setIsValid(true);
			iw.saveEx();

			MInfoColumn keyCol = new MInfoColumn(iw);
			keyCol.setName("Business Partner");
			keyCol.setColumnName("C_BPartner_ID");
			keyCol.setSelectClause("bp.C_BPartner_ID");
			keyCol.setAD_Reference_ID(DisplayType.ID);
			keyCol.setIsKey(true);
			keyCol.setIsDisplayed(false);
			keyCol.setSeqNo(10);
			keyCol.saveEx();

			MInfoColumn bpName = new MInfoColumn(iw);
			bpName.setName("BP Name");
			bpName.setColumnName("Name");
			bpName.setSelectClause("bp.Name AS BPName");
			bpName.setAD_Reference_ID(DisplayType.String);
			bpName.setIsDisplayed(true);
			bpName.setSeqNo(20);
			bpName.saveEx();

			MInfoColumn grpName = new MInfoColumn(iw);
			grpName.setName("Group Name");
			grpName.setColumnName("Name");
			grpName.setSelectClause("bpg.Name AS GroupName");
			grpName.setAD_Reference_ID(DisplayType.String);
			grpName.setIsDisplayed(true);
			grpName.setSeqNo(30);
			grpName.saveEx();

			iw.setIsValid(true);
			iw.saveEx();
		} finally {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, origClientId);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, origOrgId);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, origRoleId);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, origUserId);
		}

		MRole realRole = MRole.getDefault(Env.getCtx(), false);
		MRole spyRole = Mockito.spy(realRole);
		Mockito.doReturn(Boolean.TRUE).when(spyRole).getInfoAccess(iw.getAD_InfoWindow_ID());

		try (MockedStatic<MRole> roleMock = Mockito.mockStatic(MRole.class, Mockito.CALLS_REAL_METHODS)) {
			roleMock.when(() -> MRole.getDefault(Env.getCtx(), false)).thenReturn(spyRole);
			roleMock.when(MRole::getDefault).thenReturn(spyRole);

			MPrintFormat pf = MPrintFormat.createFromInfoWindow(
				Env.getCtx(), iw.getAD_InfoWindow_ID(), 0, "DupCol Report", false, getTrxName());
			assertNotNull(pf);

			PrintData pd = new DataEngine(pf.getLanguage(), getTrxName())
				.getPrintData(Env.getCtx(), pf, new MQuery("C_BPartner"), false, null);
			assertNotNull(pd, "DataEngine must handle duplicate ColumnName and trailing AS aliases");
			assertTrue(pd.getRowCount() > 0, "Expected rows for duplicate ColumnName Info Window");
			assertTrue(pd.getSQLClause().sqlClause().contains("SELECT DISTINCT "),
				"Expected DISTINCT in inner derived table SQL");
		}
	}

	@Test
	public void testRoleInfoAccessCheck() {
		MInfoWindow iw = getBusinessPartnerInfoWindow();
		MPrintFormat pf = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), iw.getAD_InfoWindow_ID(), 0, "NoAccess BP Info PF", false, getTrxName());
		assertNotNull(pf);

		MRole realRole = MRole.getDefault(Env.getCtx(), false);
		MRole spyRole = Mockito.spy(realRole);
		Mockito.doReturn(Boolean.FALSE).when(spyRole).getInfoAccess(iw.getAD_InfoWindow_ID());

		try (MockedStatic<MRole> roleMock = Mockito.mockStatic(MRole.class, Mockito.CALLS_REAL_METHODS)) {
			roleMock.when(() -> MRole.getDefault(Env.getCtx(), false)).thenReturn(spyRole);
			roleMock.when(MRole::getDefault).thenReturn(spyRole);

			PrintData pd = new DataEngine(pf.getLanguage(), getTrxName())
				.getPrintData(Env.getCtx(), pf, new MQuery("C_BPartner"), false, null);
			assertNull(pd, "DataEngine must return null when role lacks Info Window access");

			List<KeyNamePair> formats = MPrintFormat.getAccessiblePrintFormatsForInfoWindow(
				iw.getAD_InfoWindow_ID(), getTrxName(), false);
			assertTrue(formats.isEmpty(), "getAccessiblePrintFormatsForInfoWindow must return empty list when denied");
		}
	}

	@Test
	public void testProductInfoWithAndWithoutWarehouseContext() {
		MInfoWindow iw = MInfoWindow.get("M_Product", getTrxName());
		assertNotNull(iw, "Expected accessible M_Product Info Window in GardenWorld");
		assertTrue(iw.isValid(), "Expected M_Product Info Window to be valid");

		// Include all columns to mirror New Report with All Columns on Product Info
		MPrintFormat pf = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), iw.getAD_InfoWindow_ID(), 0, "Product Info PF Test", true, getTrxName());
		assertNotNull(pf);

		// Without M_Warehouse_ID in window/global context (even if 1113|M_Warehouse_ID is set)
		int testWindowNo = 99;
		Properties infoCtx = new Properties(Env.getCtx());
		infoCtx.setProperty("M_Warehouse_ID", "");
		infoCtx.setProperty("#M_Warehouse_ID", "");
		Env.setContext(infoCtx, testWindowNo, Env.TAB_INFO, "M_Warehouse_ID", Integer.toString(DictionaryIDs.M_Warehouse.HQ.id));
		DataEngine deWithoutWh = new DataEngine(pf.getLanguage(), getTrxName(), testWindowNo);
		PrintData pdWithoutWh = deWithoutWh.getPrintData(infoCtx, pf, new MQuery("M_Product"), false, null);
		assertNotNull(pdWithoutWh, "Product Info report must succeed without M_Warehouse_ID in window/global context");
		assertTrue(pdWithoutWh.getRowCount() > 0, "Expected M_Product rows in GardenWorld");
		String sqlWithoutWh = pdWithoutWh.getSQLClause().sqlClause();
		assertFalse(sqlWithoutWh.contains("@1113|M_Warehouse_ID@"),
			"Unresolved @1113|M_Warehouse_ID@ token must not remain in SQL: " + sqlWithoutWh);
		assertFalse(sqlWithoutWh.contains("@M_Warehouse_ID@"),
			"Unresolved @M_Warehouse_ID@ token must not remain in SQL: " + sqlWithoutWh);
		assertTrue(sqlWithoutWh.contains("CAST(NULL AS NUMERIC) AS QtyAvailable"),
			"DataEngine must ignore 1113| TAB_INFO context and substitute typed NULL when M_Warehouse_ID is unset");
		pdWithoutWh.setRowIndex(0);
		assertNull(pdWithoutWh.getNode("M_Warehouse_ID"),
			"Warehouse column must be empty when M_Warehouse_ID is unset in window/global context");

		// With M_Warehouse_ID set in window context (no 1113| prefix)
		Env.setContext(infoCtx, testWindowNo, "M_Warehouse_ID", DictionaryIDs.M_Warehouse.HQ.id);
		DataEngine deWithWindowWh = new DataEngine(pf.getLanguage(), getTrxName(), testWindowNo);
		PrintData pdWithWindowWh = deWithWindowWh.getPrintData(infoCtx, pf, new MQuery("M_Product"), false, null);
		assertNotNull(pdWithWindowWh, "Product Info report must succeed with M_Warehouse_ID in window context");
		assertTrue(pdWithWindowWh.getRowCount() > 0, "Expected M_Product rows in GardenWorld");
		String sqlWithWindowWh = pdWithWindowWh.getSQLClause().sqlClause();
		assertFalse(sqlWithWindowWh.contains("@1113|M_Warehouse_ID@"),
			"Resolved @1113|M_Warehouse_ID@ token must not remain in SQL: " + sqlWithWindowWh);
		assertFalse(sqlWithWindowWh.contains("CAST(NULL AS NUMERIC) AS QtyAvailable"),
			"QtyAvailable should use live SelectClause when M_Warehouse_ID is in window context");
		assertTrue(pdWithWindowWh.getSQLClause().parameters().contains(DictionaryIDs.M_Warehouse.HQ.id),
			"Expected HQ M_Warehouse_ID bound parameter in SQL");
		pdWithWindowWh.setRowIndex(0);
		Object whNode = pdWithWindowWh.getNode("M_Warehouse_ID");
		assertNotNull(whNode, "Warehouse column should display selected warehouse instead of remaining empty");
		assertTrue(whNode instanceof PrintDataElement, "Expected PrintDataElement for M_Warehouse_ID");
		KeyNamePair whValue = (KeyNamePair) ((PrintDataElement) whNode).getValue();
		assertEquals(DictionaryIDs.M_Warehouse.HQ.id, whValue.getKey(), "Warehouse ID should match HQ Warehouse");
		assertEquals("HQ Warehouse", whValue.getName(), "Warehouse display name should match HQ Warehouse");

		// With M_Warehouse_ID set only in global context (#M_Warehouse_ID)
		Properties globalCtx = new Properties(Env.getCtx());
		globalCtx.setProperty("M_Warehouse_ID", "");
		globalCtx.setProperty("#M_Warehouse_ID", Integer.toString(DictionaryIDs.M_Warehouse.HQ.id));
		DataEngine deWithGlobalWh = new DataEngine(pf.getLanguage(), getTrxName(), testWindowNo + 1);
		PrintData pdWithGlobalWh = deWithGlobalWh.getPrintData(globalCtx, pf, new MQuery("M_Product"), false, null);
		assertNotNull(pdWithGlobalWh, "Product Info report must succeed with #M_Warehouse_ID in global context");
		assertTrue(pdWithGlobalWh.getRowCount() > 0, "Expected M_Product rows in GardenWorld");
		String sqlWithGlobalWh = pdWithGlobalWh.getSQLClause().sqlClause();
		assertFalse(sqlWithGlobalWh.contains("CAST(NULL AS NUMERIC) AS QtyAvailable"),
			"QtyAvailable should resolve from global #M_Warehouse_ID after stripping 1113|");
		assertTrue(pdWithGlobalWh.getSQLClause().parameters().contains(DictionaryIDs.M_Warehouse.HQ.id),
			"Expected HQ M_Warehouse_ID bound parameter from global context");
		pdWithGlobalWh.setRowIndex(0);
		Object globalWhNode = pdWithGlobalWh.getNode("M_Warehouse_ID");
		assertNotNull(globalWhNode, "Warehouse column should display #M_Warehouse_ID from global context");
		assertEquals(DictionaryIDs.M_Warehouse.HQ.id,
			((KeyNamePair) ((PrintDataElement) globalWhNode).getValue()).getKey());
	}

	@Test
	public void testInfoRelatedSubReport() {
		MInfoWindow bpIw = getBusinessPartnerInfoWindow();
		X_AD_InfoRelated infoRel = new Query(Env.getCtx(), X_AD_InfoRelated.Table_Name,
			"AD_InfoWindow_ID=? AND RelatedColumn_ID IS NOT NULL", getTrxName())
			.setParameters(bpIw.getAD_InfoWindow_ID())
			.setOnlyActiveRecords(true)
			.setOrderBy("SeqNo")
			.first();
		assertNotNull(infoRel, "Expected active AD_InfoRelated for Business Partner Info");

		MInfoWindow relIw = MInfoWindow.getInfoWindow(infoRel.getRelatedInfo_ID());
		assertNotNull(relIw, "Expected related Info Window");

		MPrintFormat childPf = null;
		MPrintFormat parentPf = null;
		MPrintFormatItem relItem = null;
		try {
			// Commit formats so LayoutEngine's MPrintFormat.get(..., false) can load childPf
			childPf = MPrintFormat.createFromInfoWindow(
				Env.getCtx(), relIw.getAD_InfoWindow_ID(), 0, "Test Rel Child PF " + System.currentTimeMillis(), false, null);
			assertNotNull(childPf);

			parentPf = MPrintFormat.createFromInfoWindow(
				Env.getCtx(), bpIw.getAD_InfoWindow_ID(), 0, "Test Rel Parent PF " + System.currentTimeMillis(), false, null);
			assertNotNull(parentPf);
			parentPf.setIsForm(true);
			parentPf.saveEx();

			// Negative check: mismatched child format must be rejected
			MPrintFormatItem badItem = new MPrintFormatItem(Env.getCtx(), 0, null);
			badItem.setAD_PrintFormat_ID(parentPf.getAD_PrintFormat_ID());
			badItem.setName("Bad Related");
			badItem.setPrintName("Bad Related");
			badItem.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_PrintFormat);
			badItem.setAD_InfoRelated_ID(infoRel.getAD_InfoRelated_ID());
			badItem.setAD_PrintFormatChild_ID(parentPf.getAD_PrintFormat_ID());
			badItem.setSeqNo(900);
			badItem.setIsPrinted(true);
			assertFalse(badItem.save(), "Should reject AD_PrintFormatChild_ID whose InfoWindow differs from RelatedInfo_ID");

			// Positive check: clearing AD_InfoRelated_ID when PrintFormatType != 'P'
			MPrintFormatItem nonPfItem = new MPrintFormatItem(Env.getCtx(), 0, null);
			nonPfItem.setAD_PrintFormat_ID(parentPf.getAD_PrintFormat_ID());
			nonPfItem.setName("Non PF");
			nonPfItem.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			nonPfItem.setAD_InfoRelated_ID(infoRel.getAD_InfoRelated_ID());
			nonPfItem.setSeqNo(910);
			assertTrue(nonPfItem.save());
			assertEquals(0, nonPfItem.getAD_InfoRelated_ID(), "AD_InfoRelated_ID must clear when PrintFormatType != P");
			nonPfItem.deleteEx(true, null);

			// Valid included related info item (ParentRelatedColumn_ID null falls back to parent key column)
			relItem = new MPrintFormatItem(Env.getCtx(), 0, null);
			relItem.setAD_PrintFormat_ID(parentPf.getAD_PrintFormat_ID());
			relItem.setName(infoRel.getName());
			relItem.setPrintName(infoRel.getName());
			relItem.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_PrintFormat);
			relItem.setAD_InfoRelated_ID(infoRel.getAD_InfoRelated_ID());
			relItem.setAD_PrintFormatChild_ID(childPf.getAD_PrintFormat_ID());
			relItem.setSeqNo(999);
			relItem.setIsPrinted(true);
			relItem.setIsRelativePosition(true);
			assertTrue(relItem.save(), "Valid AD_InfoRelated print format item should save");
			if (infoRel.getParentRelatedColumn_ID() > 0)
				assertEquals(infoRel.getParentRelatedColumn_ID(), relItem.getAD_InfoColumn_ID(),
					"beforeSave must sync AD_InfoColumn_ID from ParentRelatedColumn_ID");

			parentPf.reloadItems();
			MQuery query = new MQuery("C_BPartner");
			query.addRestriction("C_BPartner_ID", MQuery.EQUAL, DictionaryIDs.C_BPartner.JOE_BLOCK.id);
			DataEngine de = new DataEngine(parentPf.getLanguage(), null);
			PrintData pd = de.getPrintData(Env.getCtx(), parentPf, query, false, null);
			assertNotNull(pd);
			assertEquals(1, pd.getRowCount(), "Expected single Joe Block BP row");

			PrintInfo pi = new PrintInfo(parentPf.getName(), parentPf.getAD_Table_ID(), 0, null);
			LayoutEngine le = new LayoutEngine(parentPf, pd, query, pi, null);
			assertTrue(le.getNumberOfPages() >= 1, "LayoutEngine must render form with included AD_InfoRelated sub-report");
		} finally {
			if (relItem != null && relItem.get_ID() > 0) relItem.deleteEx(true, null);
			if (parentPf != null && parentPf.get_ID() > 0) parentPf.deleteEx(true, null);
			if (childPf != null && childPf.get_ID() > 0) childPf.deleteEx(true, null);
		}
	}

	@Test
	public void testCreateFromInfoWindowWithRelatedInfo() {
		MInfoWindow bpIw = getBusinessPartnerInfoWindow();
		List<X_AD_InfoRelated> accessible = MPrintFormat.getAccessibleInfoRelated(
			Env.getCtx(), bpIw.getAD_InfoWindow_ID(), null);
		assertFalse(accessible.isEmpty(), "Expected accessible AD_InfoRelated entries for Business Partner Info");

		int[] relIds = new int[] { accessible.get(0).getAD_InfoRelated_ID() };
		MPrintFormat pf = null;
		int createdChildPfId = 0;
		List<KeyNamePair> existingRelFormats = MPrintFormat.getAccessiblePrintFormatsForInfoWindow(
			accessible.get(0).getRelatedInfo_ID(), null, false);
		boolean childExisted = !existingRelFormats.isEmpty();

		try {
			pf = MPrintFormat.createFromInfoWindow(
				Env.getCtx(), bpIw.getAD_InfoWindow_ID(), 0,
				"Test BP With Related PF " + System.currentTimeMillis(), false, relIds, null);
			assertNotNull(pf);
			assertTrue(pf.isForm(), "Format created with related info must be Form type (IsForm=Y)");
			assertTrue(pf.isBreakPagePerRecord(), "Form created with related info should break page per record");

			MPrintFormatItem foundRelItem = null;
			MPrintFormatItem foundLine = null;
			MPrintFormatItem foundTitle = null;
			int printedFieldCount = 0;
			for (MPrintFormatItem item : pf.getAllItems()) {
				if (item.getAD_InfoRelated_ID() == relIds[0])
					foundRelItem = item;
				else if (MPrintFormatItem.PRINTFORMATTYPE_Line.equals(item.getPrintFormatType()))
					foundLine = item;
				else if (MPrintFormatItem.PRINTFORMATTYPE_Text.equals(item.getPrintFormatType()))
					foundTitle = item;
				else if (item.isPrinted() && item.isTypeField()) {
					assertNull(item.getPrintNameSuffix(), "Header fields should not put ':' in PrintNameSuffix");
					assertTrue(item.getPrintName() != null && item.getPrintName().endsWith(":"),
						"Header fields should end PrintName with ':'");
					assertEquals(MPrintFormatItem.FIELDALIGNMENTTYPE_LeadingLeft, item.getFieldAlignmentType(),
						"Header fields should be left-aligned");
					assertEquals(250, item.getMaxWidth(), "Header fields should use 2-column width");
					assertTrue(item.isFixedWidth(), "Header fields should use fixed column width");
					boolean expectLeft = (printedFieldCount % 2 == 0);
					assertEquals(expectLeft, item.isNextLine(), "Header fields should alternate left/right columns");
					printedFieldCount++;
				}
			}
			assertTrue(printedFieldCount > 0, "Expected printed header fields");
			assertNotNull(foundLine, "Expected divider line between header and related info detail");
			assertNotNull(foundTitle, "Expected section title before related info detail");
			assertNotNull(foundRelItem, "Expected PrintFormatItem linked to selected AD_InfoRelated_ID");
			assertEquals(MPrintFormatItem.PRINTFORMATTYPE_PrintFormat, foundRelItem.getPrintFormatType());
			assertTrue(foundRelItem.getAD_PrintFormatChild_ID() > 0, "Expected child print format ID");
			assertTrue(foundRelItem.isPrinted(), "Related info sub-report item should be printed");
			if (!childExisted)
				createdChildPfId = foundRelItem.getAD_PrintFormatChild_ID();

			MQuery query = new MQuery("C_BPartner");
			query.addRestriction("C_BPartner_ID", MQuery.EQUAL, DictionaryIDs.C_BPartner.JOE_BLOCK.id);
			DataEngine de = new DataEngine(pf.getLanguage(), null);
			PrintData pd = de.getPrintData(Env.getCtx(), pf, query, false, null);
			assertNotNull(pd);
			assertEquals(1, pd.getRowCount());

			PrintInfo pi = new PrintInfo(pf.getName(), pf.getAD_Table_ID(), 0, null);
			LayoutEngine le = new LayoutEngine(pf, pd, query, pi, null);
			assertTrue(le.getNumberOfPages() >= 1, "LayoutEngine must render Form report with related info");

			// Verify child Order Info C_BPartner_ID displays name rather than raw ID
			MPrintFormat childFormat = MPrintFormat.get(Env.getCtx(), foundRelItem.getAD_PrintFormatChild_ID(), false);
			MQuery childQuery = new MQuery(childFormat.getAD_Table_ID());
			childQuery.addRestriction("C_BPartner_ID", MQuery.EQUAL, DictionaryIDs.C_BPartner.C_AND_W.id);
			PrintData childPd = new DataEngine(childFormat.getLanguage(), null)
				.getPrintData(Env.getCtx(), childFormat, childQuery, false, null);
			assertNotNull(childPd, "Expected child PrintData for Order Info");
			assertTrue(childPd.getRowCount() > 0, "Expected Order Info rows for C&W Construction");
			childPd.setRowIndex(0);
			Object bpNode = childPd.getNode("C_BPartner_ID");
			assertTrue(bpNode instanceof PrintDataElement,
				"Expected C_BPartner_ID PrintDataElement node in child Order Info row");
			String bpDisplay = ((PrintDataElement) bpNode).getValueDisplay(childFormat.getLanguage());
			String expectedBpName = DB.getSQLValueStringEx(null,
				"SELECT Name FROM C_BPartner WHERE C_BPartner_ID=?", DictionaryIDs.C_BPartner.C_AND_W.id);
			assertNotNull(expectedBpName);
			assertEquals(expectedBpName, bpDisplay,
				"Order Info C_BPartner_ID should display partner name, not raw ID");

			// Verify single-record Form + related info XLSX layout (no overwritten values or diagonal drift)
			MQuery singleBpQuery = new MQuery("C_BPartner");
			singleBpQuery.addRestriction("C_BPartner_ID", MQuery.EQUAL, DictionaryIDs.C_BPartner.C_AND_W.id);
			ReportEngine singleRe = new ReportEngine(Env.getCtx(), pf, singleBpQuery, pi, false, null, 0);
			File singleXlsx = File.createTempFile("InfoWindowSingleFormTest", ".xlsx");
			try {
				singleRe.createXLSX(singleXlsx, pf.getLanguage());
				assertTrue(singleXlsx.length() > 0, "XLSX export of single-record Form should produce non-empty file");
				try (FileInputStream fis = new FileInputStream(singleXlsx); Workbook wb = new XSSFWorkbook(fis)) {
					Sheet sheet = wb.getSheetAt(0);
					Row r1 = sheet.getRow(1);
					assertNotNull(r1, "First Form header row should exist at row 1");
					Cell r1c0 = r1.getCell(0);
					Cell r1c1 = r1.getCell(1);
					Cell r1c2 = r1.getCell(2);
					Cell r1c3 = r1.getCell(3);
					assertNotNull(r1c0, "Row 1 col 0 should hold first field label");
					assertNotNull(r1c1, "Row 1 col 1 should hold first field value (not overwritten)");
					assertEquals("C&W", r1c1.toString(), "First field value should be preserved in col 1");
					assertNotNull(r1c2, "Row 1 col 2 should hold second field label");
					assertTrue(r1c2.toString().endsWith(":"), "Second field label should end with ':': " + r1c2);
					assertNotNull(r1c3, "Row 1 col 3 should hold second field value");
					Row r2 = sheet.getRow(2);
					assertNotNull(r2, "Second Form header row should exist at row 2");
					assertNotNull(r2.getCell(0), "Row 2 should reset to col 0 on isNextLine");
					assertTrue(r2.getCell(0).toString().endsWith(":"), "Row 2 col 0 should be a field label: " + r2.getCell(0));
				}
			} finally {
				singleXlsx.delete();
			}

			// Verify multi-record Form XLSX export does not hit SXSSF already-flushed row error
			// AND loads per-row related info orders (not overwritten by last partner's empty orders)
			MQuery multiQuery = new MQuery("C_BPartner");
			ReportEngine re = new ReportEngine(Env.getCtx(), pf, multiQuery, pi, false, null, 0);
			File xlsxFile = File.createTempFile("InfoWindowFormTest", ".xlsx");
			try {
				re.createXLSX(xlsxFile, pf.getLanguage());
				assertTrue(xlsxFile.length() > 0, "XLSX export of multi-record Form should produce non-empty file");
				try (FileInputStream fis = new FileInputStream(xlsxFile); Workbook wb = new XSSFWorkbook(fis)) {
					Sheet sheet = wb.getSheetAt(0);
					boolean foundOrder800000 = false;
					boolean foundOrder8000 = false;
					for (Row r : sheet) {
						for (Cell c : r) {
							String text = c.toString();
							if ("800000".equals(text))
								foundOrder800000 = true;
							else if ("8000".equals(text))
								foundOrder8000 = true;
						}
					}
					assertTrue(foundOrder800000 || foundOrder8000,
						"Multi-record XLSX export should include per-partner Orders rows (e.g. TreeFarm 800000/8000)");
				}
			} finally {
				xlsxFile.delete();
			}

			// Verify HTML viewer rendering with IHTMLExtension (isExport=false) does not NPE
			// and omits raw parent key links from AD_InfoRelated_ID items
			IHTMLExtension viewerExt = new IHTMLExtension() {
				@Override public String getClassPrefix() { return "rp"; }
				@Override public String getStyleURL() { return null; }
				@Override public String getScriptURL() { return null; }
				@Override public void extendRowElement(ConcreteElement row, PrintData printData) {}
				@Override public void extendIDColumn(int row, ConcreteElement columnElement, a href, PrintDataElement dataElement) {}
				@Override public void setWebAttribute(body reportBody) {}
				@Override public String getFullPathStyle() { return null; }
				@Override public String getWebFontLinks() { return null; }
			};
			StringWriter htmlOut = new StringWriter();
			HTMLReportRendererConfiguration htmlCfg = new HTMLReportRendererConfiguration()
				.setLanguage(pf.getLanguage())
				.setOutputWriter(htmlOut)
				.setOnlyTable(true)
				.setExtension(viewerExt)
				.setExport(false);
			new HTMLReportRenderer().renderReport(re, htmlCfg);
			String html = htmlOut.toString();
			assertTrue(html.length() > 0, "HTML render of Form with related info should succeed");
			assertFalse(html.contains("C_BPartner_ID_"),
				"HTML table render should omit raw parent C_BPartner_ID key column for AD_InfoRelated_ID sub-report");
		} catch (Exception e) {
			throw new RuntimeException(e);
		} finally {
			if (pf != null && pf.get_ID() > 0) pf.deleteEx(true, null);
			if (createdChildPfId > 0) {
				MPrintFormat childPf = new MPrintFormat(Env.getCtx(), createdChildPfId, null);
				if (childPf.get_ID() == createdChildPfId)
					childPf.deleteEx(true, null);
			}
		}
	}

	@Test
	public void testInfoWindowOrderByExpressionWithCommasAndQuotes() {
		int bpTableId = MTable.getTable_ID("C_BPartner");
		int origClientId = Env.getAD_Client_ID(Env.getCtx());
		int origOrgId = Env.getAD_Org_ID(Env.getCtx());
		int origRoleId = Env.getAD_Role_ID(Env.getCtx());
		int origUserId = Env.getAD_User_ID(Env.getCtx());
		MInfoWindow iw;
		try {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, 100);

			iw = new MInfoWindow(Env.getCtx(), 0, getTrxName());
			iw.setName("Test OrderBy Expr Info PF");
			iw.setAD_Table_ID(bpTableId);
			iw.setFromClause("C_BPartner bp");
			iw.setOrderByClause("COALESCE(bp.Name, bp.Value) DESC, COALESCE(bp.Description, 'a, ''b''') ASC, bp.Value");
			iw.setIsValid(true);
			iw.saveEx();

			MInfoColumn keyCol = new MInfoColumn(iw);
			keyCol.setName("Business Partner");
			keyCol.setColumnName("C_BPartner_ID");
			keyCol.setSelectClause("bp.C_BPartner_ID");
			keyCol.setAD_Reference_ID(DisplayType.ID);
			keyCol.setIsKey(true);
			keyCol.setIsDisplayed(false);
			keyCol.setSeqNo(10);
			keyCol.saveEx();

			MInfoColumn exprCol = new MInfoColumn(iw);
			exprCol.setName("Display Name");
			exprCol.setColumnName("DisplayName");
			exprCol.setSelectClause("COALESCE(bp.Name, bp.Value)");
			exprCol.setAD_Reference_ID(DisplayType.String);
			exprCol.setIsDisplayed(true);
			exprCol.setSeqNo(20);
			exprCol.saveEx();

			MInfoColumn quotedCol = new MInfoColumn(iw);
			quotedCol.setName("Quoted Desc");
			quotedCol.setColumnName("QuotedDesc");
			quotedCol.setSelectClause("COALESCE(bp.Description, 'a, ''b''')");
			quotedCol.setAD_Reference_ID(DisplayType.String);
			quotedCol.setIsDisplayed(true);
			quotedCol.setSeqNo(30);
			quotedCol.saveEx();

			MInfoColumn valCol = new MInfoColumn(iw);
			valCol.setName("Search Key");
			valCol.setColumnName("Value");
			valCol.setSelectClause("bp.Value");
			valCol.setAD_Reference_ID(DisplayType.String);
			valCol.setIsDisplayed(true);
			valCol.setSeqNo(40);
			valCol.saveEx();

			iw.setIsValid(true);
			iw.saveEx();
		} finally {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, origClientId);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, origOrgId);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, origRoleId);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, origUserId);
		}

		MRole realRole = MRole.getDefault(Env.getCtx(), false);
		MRole spyRole = Mockito.spy(realRole);
		Mockito.doReturn(Boolean.TRUE).when(spyRole).getInfoAccess(iw.getAD_InfoWindow_ID());

		try (MockedStatic<MRole> roleMock = Mockito.mockStatic(MRole.class, Mockito.CALLS_REAL_METHODS)) {
			roleMock.when(() -> MRole.getDefault(Env.getCtx(), false)).thenReturn(spyRole);
			roleMock.when(MRole::getDefault).thenReturn(spyRole);

			MPrintFormat pf = MPrintFormat.createFromInfoWindow(
				Env.getCtx(), iw.getAD_InfoWindow_ID(), 0, "OrderBy Expr Report", false, getTrxName());
			assertNotNull(pf);

			PrintData pd = new DataEngine(pf.getLanguage(), getTrxName())
				.getPrintData(Env.getCtx(), pf, new MQuery("C_BPartner"), false, null);
			assertNotNull(pd, "DataEngine must preserve OrderByClause expressions containing commas and quotes");
			assertTrue(pd.getRowCount() > 0, "Expected Business Partner rows");
			String sql = pd.getSQLClause().sqlClause();
			assertTrue(sql.endsWith(" ORDER BY C_BPartner.DisplayName DESC, C_BPartner.QuotedDesc ASC, C_BPartner.Value"),
				"Expected mapped ORDER BY clause in SQL: " + sql);
		}
	}

	@Test
	public void testDirectSqlRestrictionPushDownAndFallback() {
		MInfoWindow iw = MInfoWindow.get("M_Product", getTrxName());
		assertNotNull(iw, "Expected accessible M_Product Info Window in GardenWorld");

		MPrintFormat pf = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), iw.getAD_InfoWindow_ID(), 0, "Product DirectSQL PF Test", false, getTrxName());
		assertNotNull(pf);

		// Keep only Name printed so Value is NOT in the default printed items
		MPrintFormatItem[] items = pf.getAllItems();
		for (MPrintFormatItem item : items) {
			if (!"Name".equalsIgnoreCase(item.getColumnName())) {
				item.setIsPrinted(false);
				item.setSeqNo(0);
				item.saveEx();
			}
		}
		pf.reloadItems();

		// Look up two active product Values/Names from GardenWorld seed data
		String azaleaValue = DB.getSQLValueStringEx(getTrxName(),
			"SELECT Value FROM M_Product WHERE M_Product_ID=?", DictionaryIDs.M_Product.AZALEA_BUSH.id);
		String oakName = DB.getSQLValueStringEx(getTrxName(),
			"SELECT Name FROM M_Product WHERE M_Product_ID=?", DictionaryIDs.M_Product.OAK.id);
		assertNotNull(azaleaValue, "Expected active AZALEA_BUSH product Value");
		assertNotNull(oakName, "Expected active OAK product Name");

		// 1. Standalone top-level AND direct SQLFragment referencing unprinted M_Product.Value:
		//    must push down into inner WHERE (no outer SQL error, parameter preserved)
		MQuery pushDownQuery = new MQuery("M_Product");
		pushDownQuery.addRestriction(new SQLFragment("M_Product.Value = ?", List.of(azaleaValue)));
		PrintData pdPushDown = new DataEngine(pf.getLanguage(), getTrxName())
			.getPrintData(Env.getCtx(), pf, pushDownQuery, false, null);
		assertNotNull(pdPushDown, "Direct SQLFragment restriction should succeed when Value is unprinted");
		assertEquals(1, pdPushDown.getRowCount(), "Expected single matching product row");
		String pushDownSql = pdPushDown.getSQLClause().sqlClause();
		assertFalse(pushDownSql.contains(") M_Product WHERE"),
			"Standalone AND direct base-table restriction should be pushed into inner WHERE: " + pushDownSql);
		assertTrue(pdPushDown.getSQLClause().parameters().contains(azaleaValue),
			"Bound parameter must be preserved after push-down");

		// 2. OR-coupled direct SQLFragment referencing unprinted M_Product.Value:
		//    must fall back to projecting Value into derived table and keep OR in outer WHERE
		MQuery orQuery = new MQuery("M_Product");
		orQuery.addRestriction(new SQLFragment("M_Product.Value = ?", List.of(azaleaValue)), true, 0);
		orQuery.addRestriction(new SQLFragment("M_Product.Name = ?", List.of(oakName)), false, 0);
		PrintData pdOr = new DataEngine(pf.getLanguage(), getTrxName())
			.getPrintData(Env.getCtx(), pf, orQuery, false, null);
		assertNotNull(pdOr, "OR-coupled direct SQLFragment restrictions should project unprinted columns");
		assertEquals(2, pdOr.getRowCount(), "Expected two matching rows for OR query");
		String orSql = pdOr.getSQLClause().sqlClause();
		assertTrue(orSql.contains(" OR "), "OR grouping must stay intact in outer WHERE: " + orSql);
		assertTrue(pdOr.getSQLClause().parameters().contains(azaleaValue)
			&& pdOr.getSQLClause().parameters().contains(oakName),
			"All bound parameters must be preserved in fallback outer WHERE");
	}

	@Test
	public void testDefaultOrderByProjectsUnprintedColumnAndRespectsGroupBy() {
		int bpTableId = MTable.getTable_ID("C_BPartner");
		int origClientId = Env.getAD_Client_ID(Env.getCtx());
		int origOrgId = Env.getAD_Org_ID(Env.getCtx());
		int origRoleId = Env.getAD_Role_ID(Env.getCtx());
		int origUserId = Env.getAD_User_ID(Env.getCtx());
		MInfoWindow iw;
		try {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, 100);

			iw = new MInfoWindow(Env.getCtx(), 0, getTrxName());
			iw.setName("Test Default OrderBy Unprinted");
			iw.setAD_Table_ID(bpTableId);
			iw.setFromClause("C_BPartner bp");
			iw.setOrderByClause("bp.Value DESC");
			iw.setIsValid(true);
			iw.saveEx();

			MInfoColumn nameCol = new MInfoColumn(iw);
			nameCol.setName("Name");
			nameCol.setColumnName("Name");
			nameCol.setSelectClause("bp.Name");
			nameCol.setAD_Reference_ID(DisplayType.String);
			nameCol.setIsDisplayed(true);
			nameCol.setSeqNo(10);
			nameCol.saveEx();

			MInfoColumn valCol = new MInfoColumn(iw);
			valCol.setName("Value");
			valCol.setColumnName("Value");
			valCol.setSelectClause("bp.Value");
			valCol.setAD_Reference_ID(DisplayType.String);
			valCol.setIsDisplayed(true);
			valCol.setSeqNo(20);
			valCol.saveEx();

			iw.setIsValid(true);
			iw.saveEx();
		} finally {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, origClientId);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, origOrgId);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, origRoleId);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, origUserId);
		}

		MRole realRole = MRole.getDefault(Env.getCtx(), false);
		MRole spyRole = Mockito.spy(realRole);
		Mockito.doReturn(Boolean.TRUE).when(spyRole).getInfoAccess(iw.getAD_InfoWindow_ID());

		try (MockedStatic<MRole> roleMock = Mockito.mockStatic(MRole.class, Mockito.CALLS_REAL_METHODS)) {
			roleMock.when(() -> MRole.getDefault(Env.getCtx(), false)).thenReturn(spyRole);
			roleMock.when(MRole::getDefault).thenReturn(spyRole);

			MPrintFormat pf = MPrintFormat.createFromInfoWindow(
				Env.getCtx(), iw.getAD_InfoWindow_ID(), 0, "Default OrderBy PF", false, getTrxName());
			assertNotNull(pf);
			for (MPrintFormatItem item : pf.getAllItems()) {
				if (!"Name".equalsIgnoreCase(item.getName())) {
					item.setIsPrinted(false);
					item.setSeqNo(0);
					item.saveEx();
				}
			}
			pf.reloadItems();

			// 1. Plain Info Window: unprinted Value should be projected so default ORDER BY is kept
			PrintData pd = new DataEngine(pf.getLanguage(), getTrxName())
				.getPrintData(Env.getCtx(), pf, new MQuery("C_BPartner"), false, null);
			assertNotNull(pd);
			assertTrue(pd.getRowCount() > 0);
			String sql = pd.getSQLClause().sqlClause();
			assertTrue(sql.endsWith(" ORDER BY C_BPartner.Value DESC"),
				"Expected unprinted OrderByClause column to be projected and ordered: " + sql);

			// 2. GROUP BY in OtherClause: must NOT project ungrouped Value (avoids GROUP BY SQL error)
			try {
				Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, 0);
				Env.setContext(Env.getCtx(), Env.AD_ORG_ID, 0);
				Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, 0);
				Env.setContext(Env.getCtx(), Env.AD_USER_ID, 100);
				iw.setOtherClause("GROUP BY bp.Name");
				iw.saveEx();
			} finally {
				Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, origClientId);
				Env.setContext(Env.getCtx(), Env.AD_ORG_ID, origOrgId);
				Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, origRoleId);
				Env.setContext(Env.getCtx(), Env.AD_USER_ID, origUserId);
			}
			PrintData pdGroupBy = new DataEngine(pf.getLanguage(), getTrxName())
				.getPrintData(Env.getCtx(), pf, new MQuery("C_BPartner"), false, null);
			assertNotNull(pdGroupBy, "GROUP BY Info Window must succeed without projecting unprinted OrderByClause column");
			assertTrue(pdGroupBy.getRowCount() > 0);
			assertFalse(pdGroupBy.getSQLClause().sqlClause().contains(" ORDER BY "),
				"Should skip unprinted OrderByClause column when OtherClause uses GROUP BY");
		}
	}

	@Test
	public void testInfoWindowPrintFormatValidation() {
		int bpTableId = MTable.getTable_ID("C_BPartner");
		int origClientId = Env.getAD_Client_ID(Env.getCtx());
		int origOrgId = Env.getAD_Org_ID(Env.getCtx());
		int origRoleId = Env.getAD_Role_ID(Env.getCtx());
		int origUserId = Env.getAD_User_ID(Env.getCtx());
		MInfoWindow iwCtxVar;
		MInfoWindow iwBadSql;
		MInfoWindow iwNoDisp;
		MInfoWindow iwGroupBy;
		try {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, 100);

			// 1. Unresolved context variable in WhereClause
			iwCtxVar = new MInfoWindow(Env.getCtx(), 0, getTrxName());
			iwCtxVar.setName("Test Unresolved Ctx Var");
			iwCtxVar.setAD_Table_ID(bpTableId);
			iwCtxVar.setFromClause("C_BPartner bp");
			iwCtxVar.setWhereClause("bp.C_BPartner_ID=@NoSuchCtxVar_7270@");
			iwCtxVar.setIsValid(true);
			iwCtxVar.saveEx();
			MInfoColumn c1 = new MInfoColumn(iwCtxVar);
			c1.setName("Name"); c1.setColumnName("Name"); c1.setSelectClause("bp.Name");
			c1.setAD_Reference_ID(DisplayType.String); c1.setIsDisplayed(true); c1.setSeqNo(10); c1.saveEx();
			iwCtxVar.setIsValid(true); iwCtxVar.saveEx();

			// 2. Invalid SQL in SelectClause caught by zero-row dry run
			iwBadSql = new MInfoWindow(Env.getCtx(), 0, getTrxName());
			iwBadSql.setName("Test Bad SQL DryRun");
			iwBadSql.setAD_Table_ID(bpTableId);
			iwBadSql.setFromClause("C_BPartner bp");
			iwBadSql.setIsValid(true);
			iwBadSql.saveEx();
			MInfoColumn c2 = new MInfoColumn(iwBadSql);
			c2.setName("BadCol"); c2.setColumnName("BadCol"); c2.setSelectClause("bp.NoSuchCol_7270");
			c2.setAD_Reference_ID(DisplayType.String); c2.setIsDisplayed(true); c2.setSeqNo(10); c2.saveEx();
			iwBadSql.setIsValid(true); iwBadSql.saveEx();

			// 3. No displayed/key columns
			iwNoDisp = new MInfoWindow(Env.getCtx(), 0, getTrxName());
			iwNoDisp.setName("Test No Displayed Cols");
			iwNoDisp.setAD_Table_ID(bpTableId);
			iwNoDisp.setFromClause("C_BPartner bp");
			iwNoDisp.setIsValid(true);
			iwNoDisp.saveEx();
			MInfoColumn c3 = new MInfoColumn(iwNoDisp);
			c3.setName("Hidden"); c3.setColumnName("Name"); c3.setSelectClause("bp.Name");
			c3.setAD_Reference_ID(DisplayType.String); c3.setIsDisplayed(false); c3.setIsKey(false); c3.setSeqNo(10); c3.saveEx();
			iwNoDisp.setIsValid(true); iwNoDisp.saveEx();

			// 4. GROUP BY parent Info Window without key column for AD_InfoRelated
			iwGroupBy = new MInfoWindow(Env.getCtx(), 0, getTrxName());
			iwGroupBy.setName("Test GroupBy No Key");
			iwGroupBy.setAD_Table_ID(bpTableId);
			iwGroupBy.setFromClause("C_BPartner bp");
			iwGroupBy.setOtherClause("GROUP BY bp.Name");
			iwGroupBy.setIsValid(true);
			iwGroupBy.saveEx();
			MInfoColumn c4 = new MInfoColumn(iwGroupBy);
			c4.setName("Name"); c4.setColumnName("Name"); c4.setSelectClause("bp.Name");
			c4.setAD_Reference_ID(DisplayType.String); c4.setIsDisplayed(true); c4.setSeqNo(10); c4.saveEx();
			iwGroupBy.setIsValid(true); iwGroupBy.saveEx();
		} finally {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, origClientId);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, origOrgId);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, origRoleId);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, origUserId);
		}

		// Find an active AD_InfoRelated target for testing #4
		MInfoWindow bpIw = getBusinessPartnerInfoWindow();
		X_AD_InfoRelated bpRel = new Query(Env.getCtx(), X_AD_InfoRelated.Table_Name,
			"AD_InfoWindow_ID=? AND RelatedColumn_ID IS NOT NULL", getTrxName())
			.setParameters(bpIw.getAD_InfoWindow_ID())
			.setOnlyActiveRecords(true)
			.first();
		assertNotNull(bpRel);

		X_AD_InfoRelated groupByRel;
		try {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, 100);
			groupByRel = new X_AD_InfoRelated(Env.getCtx(), 0, getTrxName());
			groupByRel.setAD_InfoWindow_ID(iwGroupBy.getAD_InfoWindow_ID());
			groupByRel.setName("Orders GroupBy");
			groupByRel.setRelatedInfo_ID(bpRel.getRelatedInfo_ID());
			groupByRel.setRelatedColumn_ID(bpRel.getRelatedColumn_ID());
			groupByRel.setSeqNo(10);
			groupByRel.saveEx();
		} finally {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, origClientId);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, origOrgId);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, origRoleId);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, origUserId);
		}

		MRole realRole = MRole.getDefault(Env.getCtx(), false);
		MRole spyRole = Mockito.spy(realRole);
		Mockito.doReturn(Boolean.TRUE).when(spyRole).getInfoAccess(iwCtxVar.getAD_InfoWindow_ID());
		Mockito.doReturn(Boolean.TRUE).when(spyRole).getInfoAccess(iwBadSql.getAD_InfoWindow_ID());
		Mockito.doReturn(Boolean.TRUE).when(spyRole).getInfoAccess(iwNoDisp.getAD_InfoWindow_ID());
		Mockito.doReturn(Boolean.TRUE).when(spyRole).getInfoAccess(iwGroupBy.getAD_InfoWindow_ID());

		try (MockedStatic<MRole> roleMock = Mockito.mockStatic(MRole.class, Mockito.CALLS_REAL_METHODS)) {
			roleMock.when(() -> MRole.getDefault(Env.getCtx(), false)).thenReturn(spyRole);
			roleMock.when(MRole::getDefault).thenReturn(spyRole);

			AdempiereException exCtx = assertThrows(AdempiereException.class, () ->
				MPrintFormat.createFromInfoWindow(Env.getCtx(), iwCtxVar.getAD_InfoWindow_ID(), 0, "CtxVar PF", false, getTrxName()));
			assertTrue(exCtx.getMessage().contains("@NoSuchCtxVar_7270@"),
				"Expected unresolved variable name in error: " + exCtx.getMessage());
			assertEquals(0, DB.getSQLValueEx(getTrxName(),
				"SELECT COUNT(*) FROM AD_PrintFormat WHERE AD_InfoWindow_ID=?", iwCtxVar.getAD_InfoWindow_ID()),
				"No orphan Print Format should remain on validation failure");

			AdempiereException exSql = assertThrows(AdempiereException.class, () ->
				MPrintFormat.createFromInfoWindow(Env.getCtx(), iwBadSql.getAD_InfoWindow_ID(), 0, "BadSql PF", false, getTrxName()));
			assertTrue(exSql.getMessage().contains("Test Bad SQL DryRun"),
				"Expected Info Window name in dry-run error: " + exSql.getMessage());
			assertEquals(0, DB.getSQLValueEx(getTrxName(),
				"SELECT COUNT(*) FROM AD_PrintFormat WHERE AD_InfoWindow_ID=?", iwBadSql.getAD_InfoWindow_ID()),
				"No orphan Print Format should remain on dry-run failure");

			assertThrows(AdempiereException.class, () ->
				MPrintFormat.createFromInfoWindow(Env.getCtx(), iwNoDisp.getAD_InfoWindow_ID(), 0, "NoDisp PF", false, getTrxName()));
			assertEquals(0, DB.getSQLValueEx(getTrxName(),
				"SELECT COUNT(*) FROM AD_PrintFormat WHERE AD_InfoWindow_ID=?", iwNoDisp.getAD_InfoWindow_ID()),
				"No orphan Print Format should remain when no columns are displayed");

			MPrintFormat groupByPf = MPrintFormat.createFromInfoWindow(
				Env.getCtx(), iwGroupBy.getAD_InfoWindow_ID(), 0, "GroupBy PF", false, getTrxName());
			assertNotNull(groupByPf, "Valid GROUP BY Info Window without Related Info should pass");

			MPrintFormatItem relItem = new MPrintFormatItem(Env.getCtx(), 0, getTrxName());
			relItem.setAD_PrintFormat_ID(groupByPf.getAD_PrintFormat_ID());
			relItem.setName("Orders GroupBy");
			relItem.setPrintName("Orders GroupBy");
			relItem.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_PrintFormat);
			relItem.setAD_InfoRelated_ID(groupByRel.getAD_InfoRelated_ID());
			relItem.setSeqNo(99);
			relItem.setIsPrinted(true);
			assertFalse(relItem.save(), "Should reject AD_InfoRelated on GROUP BY Info Window lacking parent key column");
		}
	}

	@Test
	public void testChosenMultiSelectTableDirIdentifier() {
		int bpTableId = MTable.getTable_ID("C_BPartner");
		int tabTableId = MTable.getTable_ID("AD_Tab");
		MTable tabTable = MTable.get(Env.getCtx(), tabTableId);
		int tabIdColId = tabTable.getColumn("AD_Tab_ID").getAD_Column_ID();
		int sampleTabId = DB.getSQLValueEx(getTrxName(),
			"SELECT AD_Tab_ID FROM AD_Tab WHERE AD_Window_ID=123 AND IsActive='Y' ORDER BY SeqNo FETCH FIRST 1 ROWS ONLY");
		int sampleWindowId = DB.getSQLValueEx(getTrxName(),
			"SELECT AD_Window_ID FROM AD_Tab WHERE AD_Tab_ID=?", sampleTabId);
		String sampleWindowName = DB.getSQLValueStringEx(getTrxName(),
			"SELECT Name FROM AD_Window WHERE AD_Window_ID=?", sampleWindowId);
		assertTrue(sampleTabId > 0 && sampleWindowId > 0 && sampleWindowName != null);

		int origClientId = Env.getAD_Client_ID(Env.getCtx());
		int origOrgId = Env.getAD_Org_ID(Env.getCtx());
		int origRoleId = Env.getAD_Role_ID(Env.getCtx());
		int origUserId = Env.getAD_User_ID(Env.getCtx());
		MReference ref = null;
		MRefTable rt = null;
		MInfoWindow iw;
		try {
			try {
				Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, 0);
				Env.setContext(Env.getCtx(), Env.AD_ORG_ID, 0);
				Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, 0);
				Env.setContext(Env.getCtx(), Env.AD_USER_ID, 100);

				ref = new MReference(Env.getCtx(), 0, null);
				ref.setName("Test AD_Tab MultiSelect " + System.currentTimeMillis());
				ref.setValidationType(MReference.VALIDATIONTYPE_TableValidation);
				ref.saveEx();

				rt = new MRefTable(Env.getCtx(), 0, null);
				rt.setAD_Reference_ID(ref.getAD_Reference_ID());
				rt.setAD_Table_ID(tabTableId);
				rt.setAD_Key(tabIdColId);
				rt.setAD_Display(tabIdColId); // showID = true -> uses AD_Tab identifier columns (includes AD_Window_ID TableDir)
				rt.saveEx();

				iw = new MInfoWindow(Env.getCtx(), 0, getTrxName());
				iw.setName("Test MultiSelect TableDir ID");
				iw.setAD_Table_ID(bpTableId);
				iw.setFromClause("C_BPartner bp");
				iw.setWhereClause("bp.C_BPartner_ID=" + DictionaryIDs.C_BPartner.JOE_BLOCK.id);
				iw.setIsValid(true);
				iw.saveEx();

				MInfoColumn col = new MInfoColumn(iw);
				col.setName("Tabs");
				col.setColumnName("Tabs");
				col.setSelectClause("'" + sampleTabId + "'");
				col.setAD_Reference_ID(DisplayType.ChosenMultipleSelectionTable);
				col.setAD_Reference_Value_ID(ref.getAD_Reference_ID());
				col.setIsDisplayed(true);
				col.setSeqNo(10);
				col.saveEx();

				iw.setIsValid(true);
				iw.saveEx();
			} finally {
				Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, origClientId);
				Env.setContext(Env.getCtx(), Env.AD_ORG_ID, origOrgId);
				Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, origRoleId);
				Env.setContext(Env.getCtx(), Env.AD_USER_ID, origUserId);
			}

			MRole realRole = MRole.getDefault(Env.getCtx(), false);
			MRole spyRole = Mockito.spy(realRole);
			Mockito.doReturn(Boolean.TRUE).when(spyRole).getInfoAccess(iw.getAD_InfoWindow_ID());

			try (MockedStatic<MRole> roleMock = Mockito.mockStatic(MRole.class, Mockito.CALLS_REAL_METHODS)) {
				roleMock.when(() -> MRole.getDefault(Env.getCtx(), false)).thenReturn(spyRole);
				roleMock.when(MRole::getDefault).thenReturn(spyRole);

				MPrintFormat pf = MPrintFormat.createFromInfoWindow(
					Env.getCtx(), iw.getAD_InfoWindow_ID(), 0, "MultiSelect TableDir PF", false, getTrxName());
				assertNotNull(pf);

				PrintData pd = new DataEngine(pf.getLanguage(), getTrxName())
					.getPrintData(Env.getCtx(), pf, new MQuery("C_BPartner"), false, null);
				assertNotNull(pd);
				assertEquals(1, pd.getRowCount());
				pd.setRowIndex(0);
				PrintDataElement pde = (PrintDataElement) pd.getNode("Tabs");
				assertNotNull(pde);
				String display = pde.getValueDisplay(pf.getLanguage());
				assertTrue(display.contains(sampleWindowName),
					"TableDir identifier AD_Window_ID should display window name '" + sampleWindowName + "', got: " + display);
			}
		} finally {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, 100);
			if (rt != null && rt.get_ID() > 0) rt.deleteEx(true, null);
			if (ref != null && ref.get_ID() > 0) ref.deleteEx(true, null);
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, origClientId);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, origOrgId);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, origRoleId);
			Env.setContext(Env.getCtx(), Env.AD_USER_ID, origUserId);
		}
	}

	@Test
	public void testCopyItemsKeepsRelatedSubReportSeparateFromKeyField() throws Exception {
		MInfoWindow bpIw = getBusinessPartnerInfoWindow();
		List<X_AD_InfoRelated> accessible = MPrintFormat.getAccessibleInfoRelated(
			Env.getCtx(), bpIw.getAD_InfoWindow_ID(), getTrxName());
		assertFalse(accessible.isEmpty(), "Expected accessible AD_InfoRelated for BP Info");
		X_AD_InfoRelated infoRel = accessible.get(0);

		int parentColId = infoRel.getParentRelatedColumn_ID();
		if (parentColId <= 0) {
			parentColId = DB.getSQLValueEx(getTrxName(),
				"SELECT AD_InfoColumn_ID FROM AD_InfoColumn WHERE AD_InfoWindow_ID=? AND IsKey='Y' AND IsActive='Y' ORDER BY SeqNo",
				bpIw.getAD_InfoWindow_ID());
		}
		if (parentColId <= 0) {
			parentColId = DB.getSQLValueEx(getTrxName(),
				"SELECT AD_InfoColumn_ID FROM AD_InfoColumn WHERE AD_InfoWindow_ID=? AND IsActive='Y' ORDER BY SeqNo",
				bpIw.getAD_InfoWindow_ID());
		}
		assertTrue(parentColId > 0, "Expected parent AD_InfoColumn_ID");

		MPrintFormat childPf = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), infoRel.getRelatedInfo_ID(), 0, "CopyRel Child PF " + System.currentTimeMillis(), false, getTrxName());
		MPrintFormat srcPf = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), bpIw.getAD_InfoWindow_ID(), 0, "CopyRel Src PF " + System.currentTimeMillis(), false, getTrxName());
		MPrintFormat dstPf = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), bpIw.getAD_InfoWindow_ID(), 0, "CopyRel Dst PF " + System.currentTimeMillis(), false, getTrxName());
		assertNotNull(childPf);
		assertNotNull(srcPf);
		assertNotNull(dstPf);

		// Ensure BOTH src and dst contain a Field item referencing parentColId
		int existingSrcKey = DB.getSQLValueEx(getTrxName(),
			"SELECT COUNT(*) FROM AD_PrintFormatItem WHERE AD_PrintFormat_ID=? AND AD_InfoColumn_ID=? AND PrintFormatType='F'",
			srcPf.getAD_PrintFormat_ID(), parentColId);
		if (existingSrcKey == 0) {
			MPrintFormatItem k1 = new MPrintFormatItem(Env.getCtx(), 0, getTrxName());
			k1.setAD_PrintFormat_ID(srcPf.getAD_PrintFormat_ID());
			k1.setName("ParentKey"); k1.setPrintName("ParentKey");
			k1.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			k1.setAD_InfoColumn_ID(parentColId); k1.setSeqNo(900); k1.setIsPrinted(false);
			k1.saveEx();
		}
		int existingDstKey = DB.getSQLValueEx(getTrxName(),
			"SELECT COUNT(*) FROM AD_PrintFormatItem WHERE AD_PrintFormat_ID=? AND AD_InfoColumn_ID=? AND PrintFormatType='F'",
			dstPf.getAD_PrintFormat_ID(), parentColId);
		if (existingDstKey == 0) {
			MPrintFormatItem k2 = new MPrintFormatItem(Env.getCtx(), 0, getTrxName());
			k2.setAD_PrintFormat_ID(dstPf.getAD_PrintFormat_ID());
			k2.setName("ParentKey"); k2.setPrintName("ParentKey");
			k2.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			k2.setAD_InfoColumn_ID(parentColId); k2.setSeqNo(900); k2.setIsPrinted(false);
			k2.saveEx();
		}

		// Add related sub-report item to srcPf carrying the same AD_InfoColumn_ID as the field item
		MPrintFormatItem relItem = MPrintFormatItem.createFromInfoRelated(srcPf, infoRel, childPf.getAD_PrintFormat_ID(), 950);
		if (relItem.getAD_InfoColumn_ID() != parentColId) {
			relItem.setAD_InfoColumn_ID(parentColId);
			relItem.saveEx();
		}
		assertEquals(parentColId, relItem.getAD_InfoColumn_ID(), "Related item should carry parent AD_InfoColumn_ID");

		java.lang.reflect.Method copyItems = MPrintFormat.class.getDeclaredMethod("copyItems", MPrintFormat.class, MPrintFormat.class);
		copyItems.setAccessible(true);
		MPrintFormatItem[] copied = (MPrintFormatItem[]) copyItems.invoke(null, srcPf, dstPf);
		assertEquals(1, copied.length,
			"Copying items must include related sub-report even when destination already has the parent key field");
		assertEquals(infoRel.getAD_InfoRelated_ID(), copied[0].getAD_InfoRelated_ID());
		assertEquals(MPrintFormatItem.PRINTFORMATTYPE_PrintFormat, copied[0].getPrintFormatType());

		// Second copy must now exclude the already-copied related sub-report
		MPrintFormatItem[] copiedAgain = (MPrintFormatItem[]) copyItems.invoke(null, srcPf, dstPf);
		assertEquals(0, copiedAgain.length,
			"Copying items again must exclude the already-present related sub-report");
	}

	private static MPrintFormatItem mockHtmlItem(int id, String printName, boolean typePrintFormat, int infoRelatedId,
			boolean nextLine, int belowColumn) {
		MPrintFormatItem item = Mockito.mock(MPrintFormatItem.class);
		Mockito.when(item.getAD_PrintFormatItem_ID()).thenReturn(id);
		Mockito.when(item.isPrinted()).thenReturn(true);
		Mockito.when(item.isTypePrintFormat()).thenReturn(typePrintFormat);
		Mockito.when(item.isTypeField()).thenReturn(!typePrintFormat);
		Mockito.when(item.getAD_InfoRelated_ID()).thenReturn(infoRelatedId);
		Mockito.when(item.isNextLine()).thenReturn(nextLine);
		Mockito.when(item.getBelowColumn()).thenReturn(belowColumn);
		Mockito.when(item.getPrintName(Mockito.any())).thenReturn(printName);
		Mockito.when(item.getName()).thenReturn(printName);
		Mockito.when(item.getColumnName()).thenReturn(printName);
		return item;
	}

	private static String renderHtmlOnlyTable(MPrintFormatItem... items) {
		MPrintFormat pf = Mockito.mock(MPrintFormat.class);
		Mockito.when(pf.getItemCount()).thenReturn(items.length);
		for (int i = 0; i < items.length; i++) {
			Mockito.when(pf.getItem(i)).thenReturn(items[i]);
		}
		Mockito.when(pf.isForm()).thenReturn(false);

		PrintData pd = Mockito.mock(PrintData.class);
		Mockito.when(pd.getRowCount()).thenReturn(1);
		Mockito.when(pd.isFunctionRow()).thenReturn(false);
		Mockito.when(pd.isFunctionRow(Mockito.anyInt())).thenReturn(false);
		for (MPrintFormatItem item : items) {
			if (!item.isTypePrintFormat()) {
				String val = "val_" + item.getName();
				PrintDataElement pde = new PrintDataElement(item.getAD_PrintFormatItem_ID(), item.getName(), val, DisplayType.String, false, false, null);
				Mockito.when(pd.getNodeByPrintFormatItemId(item.getAD_PrintFormatItem_ID())).thenReturn(pde);
			}
		}

		ReportEngine re = Mockito.mock(ReportEngine.class);
		Mockito.when(re.getPrintFormat()).thenReturn(pf);
		Mockito.when(re.getPrintData()).thenReturn(pd);
		Mockito.when(re.getQuery()).thenReturn(null);
		Mockito.when(re.getLayout()).thenReturn(null);

		StringWriter out = new StringWriter();
		HTMLReportRendererConfiguration cfg = new HTMLReportRendererConfiguration()
			.setLanguage(Env.getLoginLanguage(Env.getCtx()))
			.setOutputWriter(out)
			.setOnlyTable(true)
			.setExport(true);
		new HTMLReportRenderer().renderReport(re, cfg);
		return out.toString();
	}

	@Test
	public void testHtmlBelowColumnRemappedAfterRemovingRelatedInfo() {
		// Case 1: [A, relatedInfo, B, C] where C has NextLine + BelowColumn=3 (original 1-based position of B)
		MPrintFormatItem itemA = mockHtmlItem(1001, "ColA", false, 0, false, 0);
		MPrintFormatItem related = mockHtmlItem(1002, "RelInfo", true, 500, false, 0);
		MPrintFormatItem itemB = mockHtmlItem(1003, "ColB", false, 0, false, 0);
		MPrintFormatItem itemC = mockHtmlItem(1004, "ColC", false, 0, true, 3);

		String html = renderHtmlOnlyTable(itemA, related, itemB, itemC);
		assertTrue(html.contains("ColA") && html.contains("ColB"), "Header should contain ColA and ColB");
		assertFalse(html.contains("RelInfo"), "Related info item should be omitted from flat HTML table");
		assertFalse(html.matches("(?s).*<th[^>]*>\\s*ColC\\s*</th>.*"),
			"ColC should not appear as a separate header column when placed below ColB");
		assertTrue(html.contains("val_ColB") && html.contains("val_ColC"),
			"ColC value must not disappear after removing related-info item");
		assertTrue(html.indexOf("val_ColC") > html.indexOf("val_ColB") && html.matches("(?s).*<td[^>]*>\\s*val_ColB\\s*<div[^>]*>\\s*val_ColC\\s*</div>\\s*</td>.*"),
			"ColC value should render inside a div below ColB: " + html);

		// Case 2: [A, relatedInfo, B, C] where C points to the removed relatedInfo itself (BelowColumn=2)
		MPrintFormatItem itemCPointToRemoved = mockHtmlItem(1005, "ColC", false, 0, true, 2);
		String htmlRemovedTarget = renderHtmlOnlyTable(itemA, related, itemB, itemCPointToRemoved);
		assertTrue(htmlRemovedTarget.matches("(?s).*<th[^>]*>\\s*ColC\\s*</th>.*") && htmlRemovedTarget.matches("(?s).*<td[^>]*>\\s*val_ColC\\s*</td>.*"),
			"ColC should fall back to a regular column when its BelowColumn target was removed: " + htmlRemovedTarget);

		// Case 3: No related-info removed: [A, B, C] with BelowColumn=2 (original behavior preserved)
		MPrintFormatItem itemCNoRel = mockHtmlItem(1006, "ColC", false, 0, true, 2);
		String htmlNoRel = renderHtmlOnlyTable(itemA, itemB, itemCNoRel);
		assertFalse(htmlNoRel.matches("(?s).*<th[^>]*>\\s*ColC\\s*</th>.*"), "ColC should stay below ColB when no items are removed");
		assertTrue(htmlNoRel.matches("(?s).*<td[^>]*>\\s*val_ColB\\s*<div[^>]*>\\s*val_ColC\\s*</div>\\s*</td>.*"),
			"ColC value should render in a div below ColB when no items are removed: " + htmlNoRel);
	}

	@Test
	public void testReportProcessQueryRenderedWithEmptyOuterQuery() throws Exception {
		MInfoWindow iw = getBusinessPartnerInfoWindow();
		String tableName = MTable.getTableName(Env.getCtx(), iw.getAD_Table_ID());
		MPrintFormat pf = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), iw.getAD_InfoWindow_ID(), 0, "ParamDisplay BP Info PF " + System.currentTimeMillis(), false, getTrxName());
		assertNotNull(pf);

		// Empty outer query paired with display-only reportProcessQuery (simulating Info Window search criteria)
		MQuery outerQuery = new MQuery(tableName);
		assertFalse(outerQuery.isActive(), "Outer MQuery should remain empty");
		MQuery displayQuery = new MQuery(tableName);
		displayQuery.addRestriction("Name", MQuery.LIKE, "%Joe%", "Search Name", "Joe");
		outerQuery.setReportProcessQuery(displayQuery);

		// DataEngine must NOT apply display-only reportProcessQuery to SQL
		PrintData pdAll = new DataEngine(pf.getLanguage(), getTrxName())
			.getPrintData(Env.getCtx(), pf, new MQuery(tableName), false, null);
		PrintData pdWithDisplayQuery = new DataEngine(pf.getLanguage(), getTrxName())
			.getPrintData(Env.getCtx(), pf, outerQuery, false, null);
		assertEquals(pdAll.getRowCount(), pdWithDisplayQuery.getRowCount(),
			"Display-only reportProcessQuery must not filter DataEngine SQL results");

		PrintInfo pi = new PrintInfo(pf.getName(), pf.getAD_Table_ID(), 0, null);
		ReportEngine re = new ReportEngine(Env.getCtx(), pf, outerQuery, pi, false, getTrxName(), 0);

		// HTML renderer must render parameter table with label, operator, and display value
		StringWriter htmlOut = new StringWriter();
		HTMLReportRendererConfiguration htmlCfg = new HTMLReportRendererConfiguration()
			.setLanguage(pf.getLanguage())
			.setOutputWriter(htmlOut)
			.setOnlyTable(false)
			.setExport(true);
		new HTMLReportRenderer().renderReport(re, htmlCfg);
		String html = htmlOut.toString();
		assertTrue(html.contains("parameter-table"), "HTML output should include parameter-table: " + html);
		assertTrue(html.contains("Search Name") && html.contains("Joe"),
			"HTML parameter table should include display label and value: " + html);

		// XLSX export must include parameter header row
		File xlsxFile = File.createTempFile("InfoWindowParamTest", ".xlsx");
		try {
			re.createXLSX(xlsxFile, pf.getLanguage());
			try (FileInputStream fis = new FileInputStream(xlsxFile); Workbook wb = new XSSFWorkbook(fis)) {
				Sheet sheet = wb.getSheetAt(0);
				boolean foundLabel = false;
				boolean foundValue = false;
				for (Row r : sheet) {
					if (r.getRowNum() > 2)
						break;
					for (Cell c : r) {
						String text = c.toString();
						if ("Search Name".equals(text))
							foundLabel = true;
						else if ("Joe".equals(text))
							foundValue = true;
					}
				}
				assertTrue(foundLabel && foundValue,
					"XLSX export should include reportProcessQuery parameter label and value in top rows");
			}
		} finally {
			xlsxFile.delete();
		}

		// LayoutEngine (PDF) must include a ParameterElement without error
		LayoutEngine le = new LayoutEngine(pf, pdWithDisplayQuery, outerQuery, pi, getTrxName());
		assertTrue(le.getNumberOfPages() >= 1, "LayoutEngine should render report with reportProcessQuery");
	}

	@Test
	public void testUpdateExistingInfoWindowFormatWithRelatedIsIdempotentAndAtomic() {
		MInfoWindow bpIw = getBusinessPartnerInfoWindow();
		List<X_AD_InfoRelated> accessible = MPrintFormat.getAccessibleInfoRelated(
			Env.getCtx(), bpIw.getAD_InfoWindow_ID(), getTrxName());
		assertFalse(accessible.isEmpty(), "Expected at least one accessible AD_InfoRelated on Business Partner Info");
		X_AD_InfoRelated infoRel = accessible.get(0);
		int relId = infoRel.getAD_InfoRelated_ID();

		// Ensure child format exists for the related info window
		List<KeyNamePair> existingChild = MPrintFormat.getAccessiblePrintFormatsForInfoWindow(
			infoRel.getRelatedInfo_ID(), getTrxName(), true);
		if (existingChild.isEmpty()) {
			MPrintFormat childPf = MPrintFormat.createFromInfoWindow(
				Env.getCtx(), infoRel.getRelatedInfo_ID(), 0, "Idem Child PF " + System.currentTimeMillis(), false, getTrxName());
			assertNotNull(childPf);
		}

		// Create initial format with the related sub-report (passing duplicate relId in same call)
		MPrintFormat pf = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), bpIw.getAD_InfoWindow_ID(), 0, "Idem Parent PF " + System.currentTimeMillis(),
			false, new int[] { relId, relId }, getTrxName());
		assertNotNull(pf);
		int initialCount = pf.getAllItems().length;
		int initialRelCount = 0;
		MPrintFormatItem customizedField = null;
		for (MPrintFormatItem item : pf.getAllItems()) {
			if (item.isTypePrintFormat() && item.getAD_InfoRelated_ID() == relId)
				initialRelCount++;
			if (customizedField == null && item.isPrinted() && item.isTypeField())
				customizedField = item;
		}
		assertEquals(1, initialRelCount, "Duplicate AD_InfoRelated_ID in same call must produce only one sub-report item");
		assertNotNull(customizedField, "Expected a printed field item");

		// Customize an existing header item to verify re-running does NOT re-layout/overwrite it
		customizedField.setMaxWidth(123);
		customizedField.setXSpace(42);
		customizedField.setPrintName("CustomLabel");
		customizedField.saveEx();

		// Re-run createFromInfoWindow on the existing format with the same related ID
		MPrintFormat updated = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), bpIw.getAD_InfoWindow_ID(), pf.getAD_PrintFormat_ID(), pf.getName(),
			false, new int[] { relId }, getTrxName());
		assertNotNull(updated);
		MPrintFormatItem[] afterItems = updated.getAllItems();
		assertEquals(initialCount, afterItems.length,
			"Re-running createFromInfoWindow with existing AD_InfoRelated_ID must not duplicate divider/title/sub-report items");
		int afterRelCount = 0;
		MPrintFormatItem reloadedField = null;
		for (MPrintFormatItem item : afterItems) {
			if (item.isTypePrintFormat() && item.getAD_InfoRelated_ID() == relId)
				afterRelCount++;
			if (item.getAD_PrintFormatItem_ID() == customizedField.getAD_PrintFormatItem_ID())
				reloadedField = item;
		}
		assertEquals(1, afterRelCount, "Expected exactly one related sub-report item after idempotent update");
		assertNotNull(reloadedField);
		assertEquals(123, reloadedField.getMaxWidth(), "Existing header item MaxWidth must not be overwritten");
		assertEquals(42, reloadedField.getXSpace(), "Existing header item XSpace must not be overwritten");
		assertEquals("CustomLabel", reloadedField.getPrintName(), "Existing header item PrintName must not be overwritten");

		// Create a tabular existing format and verify savepoint rollback leaves it untouched when validation fails
		MPrintFormat tabPf = MPrintFormat.createFromInfoWindow(
			Env.getCtx(), bpIw.getAD_InfoWindow_ID(), 0, "Atomic Tab PF " + System.currentTimeMillis(),
			false, null, getTrxName());
		assertNotNull(tabPf);
		assertFalse(tabPf.isForm());
		int tabInitialItemCount = tabPf.getAllItems().length;
		String originalName = tabPf.getName();

		try (MockedStatic<DataEngine> mockedDe = Mockito.mockStatic(DataEngine.class, Mockito.CALLS_REAL_METHODS)) {
			mockedDe.when(() -> DataEngine.validateInfoWindowPrintFormat(
				Mockito.any(), Mockito.any(), Mockito.any(), Mockito.anyInt(), Mockito.any()))
				.thenReturn("Simulated SQL validation failure");
			AdempiereException ex = assertThrows(AdempiereException.class, () ->
				MPrintFormat.createFromInfoWindow(
					Env.getCtx(), bpIw.getAD_InfoWindow_ID(), tabPf.getAD_PrintFormat_ID(), "ShouldRollback",
					false, new int[] { relId }, getTrxName()));
			assertTrue(ex.getMessage().contains("Simulated SQL validation failure"));
		}

		MPrintFormat reloadedTabPf = new MPrintFormat(Env.getCtx(), tabPf.getAD_PrintFormat_ID(), getTrxName());
		assertFalse(reloadedTabPf.isForm(), "Failed update must roll back IsForm change on existing format");
		assertEquals(originalName, reloadedTabPf.getName(), "Failed update must roll back Name change on existing format");
		assertEquals(tabInitialItemCount, reloadedTabPf.getAllItems().length,
			"Failed update must roll back appended related items on existing format");
	}
}

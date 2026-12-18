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
 * - iDempiere Contributors                                            *
 **********************************************************************/
package org.idempiere.test.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.adempiere.util.GridRowCtx;
import org.adempiere.webui.adwindow.BreadCrumbParentContextHelper;
import org.adempiere.webui.adwindow.BreadCrumbParentContextHelper.FieldEntry;
import org.compiere.model.GridField;
import org.compiere.model.GridFieldVO;
import org.compiere.model.GridTab;
import org.compiere.model.GridWindow;
import org.compiere.model.GridWindowVO;
import org.compiere.model.Lookup;
import org.compiere.model.MBPartner;
import org.compiere.model.MBPartnerLocation;
import org.compiere.model.MOrder;
import org.compiere.model.MOrgInfo;
import org.compiere.model.MQuery;
import org.compiere.model.MTable;
import org.compiere.model.Obscure;
import org.compiere.model.SystemIDs;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.KeyNamePair;
import org.compiere.util.ValueNamePair;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * Unit tests for {@link BreadCrumbParentContextHelper}.
 */
public class BreadCrumbParentContextHelperTest extends AbstractTestCase {

	private static final int SALES_ORDER_ID = 102; // GardenWorld Sales Order 80002

	private final List<GridWindow> openWindows = new ArrayList<>();

	@AfterEach
	public void disposeOpenWindows() {
		for (GridWindow gridWindow : openWindows) {
			if (gridWindow == null) {
				continue;
			}
			for (int i = 0; i < gridWindow.getTabCount(); i++) {
				if (gridWindow.isTabInitialized(i)) {
					GridTab tab = gridWindow.getTab(i);
					if (tab != null) {
						tab.dataIgnore();
					}
				}
			}
			gridWindow.dispose();
		}
		openWindows.clear();
	}

	private GridWindow createGridWindow(int adWindowId) {
		GridWindowVO gWindowVO = GridWindowVO.create(Env.getCtx(), 1, adWindowId);
		GridWindow gridWindow = new GridWindow(gWindowVO, true);
		openWindows.add(gridWindow);
		for (int i = 0; i < gridWindow.getTabCount(); i++) {
			gridWindow.initTab(i);
		}
		return gridWindow;
	}

	private GridWindow loadRecordWindow(int adWindowId, String tableName, String keyColumn, int recordId) {
		GridWindow gridWindow = createGridWindow(adWindowId);
		GridTab tab = gridWindow.getTab(0);
		tab.setUpdateWindowContext(true);

		MQuery query = new MQuery(tableName);
		query.addRestriction(keyColumn, MQuery.EQUAL, recordId);
		tab.setQuery(query);
		tab.query(false, 0, 0);
		assertEquals(1, tab.getRowCount(), "Expected fixed " + tableName + " record " + recordId);
		assertEquals(recordId, tab.getRecord_ID(), "Loaded record must match fixed " + tableName + " " + recordId);
		return gridWindow;
	}

	private GridWindow loadBusinessPartnerWindow(int bpartnerId) {
		return loadRecordWindow(SystemIDs.WINDOW_BUSINESS_PARTNER, MBPartner.Table_Name,
				MBPartner.COLUMNNAME_C_BPartner_ID, bpartnerId);
	}

	private GridTab loadBusinessPartnerTab(int bpartnerId) {
		return loadBusinessPartnerWindow(bpartnerId).getTab(0);
	}

	private GridTab loadSalesOrderTab(int orderId) {
		return loadRecordWindow(SystemIDs.WINDOW_SALES_ORDER, MOrder.Table_Name,
				MOrder.COLUMNNAME_C_Order_ID, orderId).getTab(0);
	}

	@Test
	public void testNullAndEmptyEdgeCases() {
		assertFalse(BreadCrumbParentContextHelper.hasRecordContext(null));
		assertEquals("", BreadCrumbParentContextHelper.getInlineSummary(null));
		assertTrue(BreadCrumbParentContextHelper.getPopoverFields(null).isEmpty());
		assertNull(BreadCrumbParentContextHelper.getParentStatusLine(null));

		GridWindow gridWindow = createGridWindow(SystemIDs.WINDOW_BUSINESS_PARTNER);
		GridTab bpartnerTab = gridWindow.getTab(0);
		// Query with impossible ID -> 0 rows
		MQuery emptyQuery = new MQuery(MBPartner.Table_Name);
		emptyQuery.addRestriction(MBPartner.COLUMNNAME_C_BPartner_ID, MQuery.EQUAL, -999999);
		bpartnerTab.setQuery(emptyQuery);
		bpartnerTab.query(false, 0, 0);

		assertEquals(0, bpartnerTab.getRowCount());
		assertFalse(BreadCrumbParentContextHelper.hasRecordContext(bpartnerTab));
		assertEquals("", BreadCrumbParentContextHelper.getInlineSummary(bpartnerTab));
		assertTrue(BreadCrumbParentContextHelper.getPopoverFields(bpartnerTab).isEmpty());
		assertNull(BreadCrumbParentContextHelper.getParentStatusLine(bpartnerTab));

		// Unsaved new record -> no parent record context
		bpartnerTab.dataNew(false);
		assertTrue(bpartnerTab.isNew());
		assertFalse(BreadCrumbParentContextHelper.hasRecordContext(bpartnerTab));
		assertEquals("", BreadCrumbParentContextHelper.getInlineSummary(bpartnerTab));
		assertTrue(BreadCrumbParentContextHelper.getPopoverFields(bpartnerTab).isEmpty());
		bpartnerTab.dataIgnore();
	}

	@Test
	public void testLevel0InlineSummaryAndTruncation() {
		GridTab bpartnerTab = loadBusinessPartnerTab(DictionaryIDs.C_BPartner.JOE_BLOCK.id);
		assertTrue(BreadCrumbParentContextHelper.hasRecordContext(bpartnerTab));

		String summary = BreadCrumbParentContextHelper.getInlineSummary(bpartnerTab);
		assertFalse(summary.isEmpty(), "Expected non-empty inline summary for Business Partner");
		assertTrue(summary.contains("Joe Block"), "Expected Business Partner name in summary: " + summary);

		// Truncation with ellipsis
		String truncated = BreadCrumbParentContextHelper.getInlineSummary(bpartnerTab, 8);
		assertTrue(truncated.length() <= 8, "Truncated summary exceeded max length: " + truncated);
		assertTrue(truncated.endsWith("\u2026"), "Expected ellipsis at end of truncated summary: " + truncated);
	}

	@Test
	public void testLevel0AndLevel1InlineSummary() {
		final int bpartnerId = DictionaryIDs.C_BPartner.C_AND_W.id;
		final int locationId = DictionaryIDs.C_BPartner_Location.C_AND_W_STAMFORD.id;

		MBPartner bpartner = MBPartner.get(Env.getCtx(), bpartnerId);
		assertNotNull(bpartner, "Expected fixed Business Partner C&W");
		MBPartnerLocation bpLoc = new MBPartnerLocation(Env.getCtx(), locationId, getTrxName());
		assertEquals(locationId, bpLoc.get_ID(), "Expected fixed C_BPartner_Location fixture 112");
		assertEquals(bpartnerId, bpLoc.getC_BPartner_ID(), "Location 112 must belong to C&W");
		assertNotNull(bpLoc.getName());
		assertFalse(bpLoc.getName().isBlank(), "Expected non-blank Name on location 112");

		GridWindow gridWindow = loadBusinessPartnerWindow(bpartnerId);
		GridTab bpartnerTab = gridWindow.getTab(0);

		// Query fixed Level 1 Location record by ID
		GridTab locationTab = null;
		for (int i = 1; i < gridWindow.getTabCount(); i++) {
			GridTab t = gridWindow.getTab(i);
			if (t.getTabLevel() == 1 && MBPartnerLocation.Table_Name.equals(t.getTableName())) {
				locationTab = t;
				break;
			}
		}
		assertNotNull(locationTab, "Expected C_BPartner_Location level 1 tab");
		MQuery locQuery = new MQuery(MBPartnerLocation.Table_Name);
		locQuery.addRestriction(MBPartnerLocation.COLUMNNAME_C_BPartner_Location_ID, MQuery.EQUAL, locationId);
		locationTab.setQuery(locQuery);
		locationTab.query(false, 0, 0);
		assertEquals(1, locationTab.getRowCount(), "Expected fixed location 112 for C&W");
		assertEquals(locationId, locationTab.getRecord_ID(), "Loaded location must match fixed ID 112");

		String level0Summary = BreadCrumbParentContextHelper.getInlineSummary(bpartnerTab);
		assertFalse(level0Summary.isEmpty(), "Level 0 should produce identifier summary");
		assertTrue(level0Summary.contains(bpartner.getName()),
				"Level 0 should include Business Partner name '" + bpartner.getName() + "': " + level0Summary);

		String level1Summary = BreadCrumbParentContextHelper.getInlineSummary(locationTab);
		assertEquals(bpLoc.getName(), level1Summary,
				"Level 1 summary must match fixed location identifier rather than tab title");
		assertNotEquals(locationTab.getName(), level1Summary,
				"Level 1 summary must not fall back to the tab title");
	}

	@Test
	public void testPopoverFieldsOnSalesOrder() {
		MOrder order = new MOrder(Env.getCtx(), SALES_ORDER_ID, getTrxName());
		assertEquals(SALES_ORDER_ID, order.get_ID(), "Expected GardenWorld Sales Order fixture 102");
		MBPartner bpartner = MBPartner.get(Env.getCtx(), order.getC_BPartner_ID());
		assertNotNull(bpartner, "Expected Business Partner for Sales Order 102");

		GridTab orderTab = loadSalesOrderTab(SALES_ORDER_ID);

		String summary = BreadCrumbParentContextHelper.getInlineSummary(orderTab);
		assertFalse(summary.isEmpty(), "Expected non-empty inline summary for Sales Order");
		assertTrue(summary.contains(order.getDocumentNo()), "Expected DocumentNo in inline summary: " + summary);

		List<FieldEntry> fields = BreadCrumbParentContextHelper.getPopoverFields(orderTab);
		assertFalse(fields.isEmpty(), "Expected popover fields for Sales Order");
		assertTrue(fields.size() <= BreadCrumbParentContextHelper.DEFAULT_MAX_POPOVER_FIELDS);

		// Verify no blank labels or values
		for (FieldEntry entry : fields) {
			assertNotNull(entry.label());
			assertFalse(entry.label().isBlank());
			assertNotNull(entry.value());
			assertFalse(entry.value().isBlank());
		}

		// Verify lookup field renders resolved display text rather than raw ID
		GridField bpartnerField = orderTab.getField(MOrder.COLUMNNAME_C_BPartner_ID);
		assertNotNull(bpartnerField, "Expected C_BPartner_ID field on Sales Order tab");
		FieldEntry bpartnerEntry = fields.stream()
				.filter(e -> bpartnerField.getHeader().equals(e.label()))
				.findFirst()
				.orElse(null);
		assertNotNull(bpartnerEntry, "Expected Business Partner lookup field in popover fields: " + fields);
		assertTrue(bpartnerEntry.value().contains(bpartner.getName()),
				"Expected Business Partner display name '" + bpartner.getName() + "' but got: " + bpartnerEntry.value());
		assertNotEquals(String.valueOf(order.getC_BPartner_ID()), bpartnerEntry.value(),
				"Lookup field must render display text, not raw ID");

		// Verify explicit maxFields cap returns the first 3 eligible fields in priority order
		assertTrue(fields.size() >= 3, "Expected at least 3 eligible popover fields for Sales Order 102: " + fields);
		List<FieldEntry> capped = BreadCrumbParentContextHelper.getPopoverFields(orderTab, 3);
		assertEquals(3, capped.size(), "Explicit maxFields=3 cap must return exactly 3 entries");
		assertEquals(fields.subList(0, 3), capped, "Capped result must match first 3 eligible fields in priority order");
	}

	@Test
	public void testPopoverDeduplicatesByColumnNotLabel() {
		MOrder order = new MOrder(Env.getCtx(), SALES_ORDER_ID, getTrxName());
		assertEquals(SALES_ORDER_ID, order.get_ID(), "Expected GardenWorld Sales Order fixture 102");
		MBPartner bpartner = MBPartner.get(Env.getCtx(), order.getC_BPartner_ID());
		assertNotNull(bpartner, "Expected Business Partner for Sales Order 102");

		GridTab orderTab = loadSalesOrderTab(SALES_ORDER_ID);

		GridField docNoField = orderTab.getField(MOrder.COLUMNNAME_DocumentNo);
		GridField bpartnerField = orderTab.getField(MOrder.COLUMNNAME_C_BPartner_ID);
		assertNotNull(docNoField, "Expected DocumentNo field on Sales Order tab");
		assertNotNull(bpartnerField, "Expected C_BPartner_ID field on Sales Order tab");

		String origDocNoHeader = docNoField.getVO().Header;
		boolean origDocNoSelection = docNoField.getVO().IsSelectionColumn;
		boolean origDocNoGrid = docNoField.getVO().IsDisplayedGrid;
		String origBPartnerHeader = bpartnerField.getVO().Header;
		final String sharedHeader = "Shared Context Header";

		try {
			// Ensure DocumentNo spans all three tiers (IsIdentifier + IsSelectionColumn + IsDisplayedGrid)
			docNoField.getVO().IsSelectionColumn = true;
			docNoField.getVO().IsDisplayedGrid = true;
			// Share identical localized header across two distinct columns
			docNoField.getVO().Header = sharedHeader;
			bpartnerField.getVO().Header = sharedHeader;

			List<FieldEntry> fields = BreadCrumbParentContextHelper.getPopoverFields(orderTab);
			List<FieldEntry> sharedEntries = fields.stream()
					.filter(e -> sharedHeader.equals(e.label()))
					.toList();
			assertEquals(2, sharedEntries.size(),
					"Expected repeated column once and both distinct columns with shared header preserved: " + sharedEntries);
			assertEquals(1, sharedEntries.stream().filter(e -> order.getDocumentNo().equals(e.value())).count(),
					"Expected DocumentNo to appear once despite spanning multiple priority tiers: " + sharedEntries);
			assertEquals(1, sharedEntries.stream().filter(e -> e.value().contains(bpartner.getName())).count(),
					"Expected C_BPartner_ID to remain despite sharing a label with DocumentNo: " + sharedEntries);
		} finally {
			docNoField.getVO().Header = origDocNoHeader;
			docNoField.getVO().IsSelectionColumn = origDocNoSelection;
			docNoField.getVO().IsDisplayedGrid = origDocNoGrid;
			bpartnerField.getVO().Header = origBPartnerHeader;
		}
	}

	@Test
	public void testGridOnlyFieldEligibility() {
		GridTab orderTab = loadSalesOrderTab(SALES_ORDER_ID);

		GridField bpartnerField = orderTab.getField(MOrder.COLUMNNAME_C_BPartner_ID);
		assertNotNull(bpartnerField, "Expected C_BPartner_ID field on Sales Order tab");
		boolean origDisplayed = bpartnerField.getVO().IsDisplayed;
		boolean origDisplayedGrid = bpartnerField.getVO().IsDisplayedGrid;
		try {
			bpartnerField.getVO().IsDisplayed = false;
			bpartnerField.getVO().IsDisplayedGrid = true;

			List<FieldEntry> gridOnlyFields = BreadCrumbParentContextHelper.getPopoverFields(orderTab);
			boolean foundGridOnly = gridOnlyFields.stream()
					.anyMatch(e -> bpartnerField.getHeader().equals(e.label()));
			assertTrue(foundGridOnly, "Expected grid-only field to be preserved in popover fields: " + gridOnlyFields);

			bpartnerField.getVO().IsDisplayed = false;
			bpartnerField.getVO().IsDisplayedGrid = false;

			List<FieldEntry> hiddenFields = BreadCrumbParentContextHelper.getPopoverFields(orderTab);
			boolean foundHidden = hiddenFields.stream()
					.anyMatch(e -> bpartnerField.getHeader().equals(e.label()));
			assertFalse(foundHidden, "Expected field hidden in both form and grid to be excluded");
		} finally {
			bpartnerField.getVO().IsDisplayed = origDisplayed;
			bpartnerField.getVO().IsDisplayedGrid = origDisplayedGrid;
		}
	}

	@Test
	public void testTruncatePreservesSurrogatePairs() {
		GridTab bpartnerTab = loadBusinessPartnerTab(DictionaryIDs.C_BPartner.JOE_BLOCK.id);

		int row = bpartnerTab.getCurrentRow();
		int nameCol = bpartnerTab.getTableModel().findColumn(MBPartner.COLUMNNAME_Name);
		assertTrue(nameCol >= 0, "Expected Name column on Business Partner tab");

		try {
			// Isolate Name as the sole non-empty identifier column for deterministic truncation offsets
			MTable table = MTable.get(Env.getCtx(), bpartnerTab.getAD_Table_ID());
			for (String idCol : table.getIdentifierColumns()) {
				if (!MBPartner.COLUMNNAME_Name.equals(idCol)) {
					int colIdx = bpartnerTab.getTableModel().findColumn(idCol);
					if (colIdx >= 0) {
						bpartnerTab.getTableModel().setValueAt(null, row, colIdx, true);
					}
				}
			}

			// Case 1: cut falls inside surrogate pair at default limit 40
			bpartnerTab.getTableModel().setValueAt("a".repeat(38) + "\uD83D\uDE00X", row, nameCol, true);
			String truncatedSplit = BreadCrumbParentContextHelper.getInlineSummary(bpartnerTab, 40);
			assertEquals("a".repeat(38) + "\u2026", truncatedSplit,
					"Truncation must not leave an unpaired high surrogate");

			// Case 2: cut falls after full surrogate pair
			bpartnerTab.getTableModel().setValueAt("a".repeat(37) + "\uD83D\uDE00XY", row, nameCol, true);
			String truncatedKeep = BreadCrumbParentContextHelper.getInlineSummary(bpartnerTab, 40);
			assertEquals("a".repeat(37) + "\uD83D\uDE00\u2026", truncatedKeep,
					"Truncation should preserve complete surrogate pair when it fits");

			// Case 3: maxLength == 2 starting with surrogate pair
			bpartnerTab.getTableModel().setValueAt("\uD83D\uDE00X", row, nameCol, true);
			String truncatedShort = BreadCrumbParentContextHelper.getInlineSummary(bpartnerTab, 2);
			assertEquals("\u2026", truncatedShort,
					"Truncation at maxLength=2 starting with surrogate pair should return ellipsis only");
		} finally {
			bpartnerTab.dataIgnore();
		}
	}

	@Test
	public void testInlineSummaryNoTruncationDisablesFieldCap() {
		GridTab bpartnerTab = loadBusinessPartnerTab(DictionaryIDs.C_BPartner.JOE_BLOCK.id);

		String longName = "X".repeat(160);
		int nameCol = bpartnerTab.getTableModel().findColumn(MBPartner.COLUMNNAME_Name);
		assertTrue(nameCol >= 0, "Expected Name column on Business Partner tab");
		GridField nameField = bpartnerTab.getField(MBPartner.COLUMNNAME_Name);
		assertNotNull(nameField, "Expected Name field on Business Partner tab");

		try {
			bpartnerTab.getTableModel().setValueAt(longName, bpartnerTab.getCurrentRow(), nameCol, true);
			assertEquals(longName, bpartnerTab.getValue(bpartnerTab.getCurrentRow(), MBPartner.COLUMNNAME_Name));

			// Non-positive maxLength must disable truncation completely (not cap at 120)
			String untruncated = BreadCrumbParentContextHelper.getInlineSummary(bpartnerTab, 0);
			assertTrue(untruncated.contains(longName),
					"Expected full 160-char identifier without truncation, got length " + untruncated.length());

			// Popover field entry must still enforce DEFAULT_MAX_FIELD_VALUE_LENGTH
			List<FieldEntry> popoverFields = BreadCrumbParentContextHelper.getPopoverFields(bpartnerTab);
			FieldEntry nameEntry = popoverFields.stream()
					.filter(e -> nameField.getHeader().equals(e.label()))
					.findFirst()
					.orElse(null);
			assertNotNull(nameEntry, "Expected Name entry in popover fields");
			assertEquals("X".repeat(BreadCrumbParentContextHelper.DEFAULT_MAX_FIELD_VALUE_LENGTH - 1) + "\u2026",
					nameEntry.value(),
					"Popover value must truncate at DEFAULT_MAX_FIELD_VALUE_LENGTH");
		} finally {
			bpartnerTab.dataIgnore();
		}
	}

	@Test
	public void testEncryptedAndObscuredFieldsExcluded() {
		GridTab orderTab = loadSalesOrderTab(SALES_ORDER_ID);
		GridField grandTotalField = orderTab.getField(MOrder.COLUMNNAME_GrandTotal);
		GridField docNoField = orderTab.getField(MOrder.COLUMNNAME_DocumentNo);
		GridField bpartnerField = orderTab.getField(MOrder.COLUMNNAME_C_BPartner_ID);
		assertNotNull(grandTotalField, "Expected GrandTotal field on Sales Order tab");
		assertNotNull(docNoField, "Expected DocumentNo field on Sales Order tab");
		assertNotNull(bpartnerField, "Expected C_BPartner_ID field on Sales Order tab");

		List<FieldEntry> initialAll = BreadCrumbParentContextHelper.getPopoverFields(orderTab, 50);
		assertTrue(initialAll.stream().anyMatch(e -> grandTotalField.getHeader().equals(e.label())),
				"Expected GrandTotal to be eligible initially");
		assertTrue(initialAll.stream().anyMatch(e -> bpartnerField.getHeader().equals(e.label())),
				"Expected C_BPartner_ID to be eligible initially");

		String origGrandTotalObscure = grandTotalField.getVO().ObscureType;
		String origDocNoObscure = docNoField.getVO().ObscureType;
		boolean origBPartnerEncryptedField = bpartnerField.getVO().IsEncryptedField;
		boolean origBPartnerEncryptedColumn = bpartnerField.getVO().IsEncryptedColumn;

		try {
			// Obscured numeric field must be excluded
			grandTotalField.getVO().ObscureType = Obscure.OBSCURETYPE_ObscureDigitsButLast4;
			List<FieldEntry> obscuredNumeric = BreadCrumbParentContextHelper.getPopoverFields(orderTab, 50);
			assertFalse(obscuredNumeric.stream().anyMatch(e -> grandTotalField.getHeader().equals(e.label())),
					"Obscured numeric field must be excluded from popover");
			grandTotalField.getVO().ObscureType = origGrandTotalObscure;

			// Obscured string identifier field must be excluded from both popover and inline summary
			String docNoValue = String.valueOf(orderTab.getValue(orderTab.getCurrentRow(), MOrder.COLUMNNAME_DocumentNo));
			docNoField.getVO().ObscureType = Obscure.OBSCURETYPE_ObscureAlphaNumericButLast4;
			List<FieldEntry> obscuredDocNo = BreadCrumbParentContextHelper.getPopoverFields(orderTab, 50);
			assertFalse(obscuredDocNo.stream().anyMatch(e -> docNoField.getHeader().equals(e.label())),
					"Obscured identifier field must be excluded from popover");
			String summaryWithoutDocNo = BreadCrumbParentContextHelper.getInlineSummary(orderTab);
			assertFalse(summaryWithoutDocNo.contains(docNoValue),
					"Obscured identifier field must be excluded from inline summary: " + summaryWithoutDocNo);
			docNoField.getVO().ObscureType = origDocNoObscure;

			// Encrypted field (AD_Field.IsEncrypted) must be excluded
			bpartnerField.getVO().IsEncryptedField = true;
			List<FieldEntry> encryptedField = BreadCrumbParentContextHelper.getPopoverFields(orderTab, 50);
			assertFalse(encryptedField.stream().anyMatch(e -> bpartnerField.getHeader().equals(e.label())),
					"Encrypted field must be excluded from popover");
			bpartnerField.getVO().IsEncryptedField = origBPartnerEncryptedField;

			// Encrypted column (AD_Column.IsEncrypted) must be excluded
			bpartnerField.getVO().IsEncryptedColumn = true;
			List<FieldEntry> encryptedCol = BreadCrumbParentContextHelper.getPopoverFields(orderTab, 50);
			assertFalse(encryptedCol.stream().anyMatch(e -> bpartnerField.getHeader().equals(e.label())),
					"Encrypted column must be excluded from popover");
		} finally {
			grandTotalField.getVO().ObscureType = origGrandTotalObscure;
			docNoField.getVO().ObscureType = origDocNoObscure;
			bpartnerField.getVO().IsEncryptedField = origBPartnerEncryptedField;
			bpartnerField.getVO().IsEncryptedColumn = origBPartnerEncryptedColumn;
		}
	}

	@Test
	public void testPopoverFieldPriorityOrderIndependentOfCap() {
		GridTab orderTab = loadSalesOrderTab(SALES_ORDER_ID);
		MTable orderTable = MTable.get(Env.getCtx(), orderTab.getAD_Table_ID());
		assertNotNull(orderTable, "Expected MTable for C_Order");
		List<String> idCols = Arrays.asList(orderTable.getIdentifierColumns());

		GridField docNoField = orderTab.getField(MOrder.COLUMNNAME_DocumentNo);
		GridField bpartnerField = orderTab.getField(MOrder.COLUMNNAME_C_BPartner_ID);
		GridField grandTotalField = orderTab.getField(MOrder.COLUMNNAME_GrandTotal);
		assertNotNull(docNoField, "Expected DocumentNo field");
		assertNotNull(bpartnerField, "Expected C_BPartner_ID field");
		assertNotNull(grandTotalField, "Expected GrandTotal field");
		assertTrue(idCols.contains(MOrder.COLUMNNAME_DocumentNo), "DocumentNo must be a Tier 1 identifier column");
		assertFalse(idCols.contains(MOrder.COLUMNNAME_C_BPartner_ID), "C_BPartner_ID must not be a Tier 1 identifier");
		assertFalse(idCols.contains(MOrder.COLUMNNAME_GrandTotal), "GrandTotal must not be a Tier 1 identifier");

		int row = orderTab.getCurrentRow();
		GridRowCtx rowCtx = new GridRowCtx(Env.getCtx(), orderTab, row);
		List<String> expectedIdHeaders = new ArrayList<>();
		for (String idCol : idCols) {
			GridField f = orderTab.getField(idCol);
			if (f != null && f.isDisplayedGrid(rowCtx, true) && orderTab.getValue(row, idCol) != null) {
				expectedIdHeaders.add(f.getHeader());
			}
		}
		assertFalse(expectedIdHeaders.isEmpty(), "Expected at least one non-empty Tier 1 identifier");
		assertEquals(docNoField.getHeader(), expectedIdHeaders.get(0), "DocumentNo must be first Tier 1 identifier");

		Map<GridField, Boolean> origSelection = new HashMap<>();
		Map<GridField, Integer> origSeqSelection = new HashMap<>();
		for (GridField f : orderTab.getFields()) {
			if (f != null) {
				origSelection.put(f, f.getVO().IsSelectionColumn);
				origSeqSelection.put(f, f.getVO().SeqNoSelection);
			}
		}

		try {
			for (GridField f : orderTab.getFields()) {
				if (f != null) {
					f.getVO().IsSelectionColumn = false;
				}
			}
			bpartnerField.getVO().IsSelectionColumn = true;
			bpartnerField.getVO().SeqNoSelection = 10;
			grandTotalField.getVO().IsSelectionColumn = true;
			grandTotalField.getVO().SeqNoSelection = 20;

			int cap = expectedIdHeaders.size() + 2;
			List<FieldEntry> uncapped1 = BreadCrumbParentContextHelper.getPopoverFields(orderTab);
			List<FieldEntry> capped1 = BreadCrumbParentContextHelper.getPopoverFields(orderTab, cap);
			assertEquals(uncapped1.subList(0, cap), capped1, "Capped result must match uncapped prefix");

			List<String> expectedOrder1 = new ArrayList<>(expectedIdHeaders);
			expectedOrder1.add(bpartnerField.getHeader());
			expectedOrder1.add(grandTotalField.getHeader());
			assertEquals(expectedOrder1, capped1.stream().map(FieldEntry::label).toList(),
					"Expected Tier 1 identifiers followed by Tier 2 selection columns sorted by SeqNoSelection");

			// Swap SeqNoSelection to prove selection ordering is enforced independently of uncapped prefix
			bpartnerField.getVO().SeqNoSelection = 20;
			grandTotalField.getVO().SeqNoSelection = 10;

			List<FieldEntry> capped2 = BreadCrumbParentContextHelper.getPopoverFields(orderTab, cap);
			List<String> expectedOrder2 = new ArrayList<>(expectedIdHeaders);
			expectedOrder2.add(grandTotalField.getHeader());
			expectedOrder2.add(bpartnerField.getHeader());
			assertEquals(expectedOrder2, capped2.stream().map(FieldEntry::label).toList(),
					"Swapping SeqNoSelection must reverse Tier 2 selection column order");
		} finally {
			for (Map.Entry<GridField, Boolean> e : origSelection.entrySet()) {
				e.getKey().getVO().IsSelectionColumn = e.getValue();
			}
			for (Map.Entry<GridField, Integer> e : origSeqSelection.entrySet()) {
				e.getKey().getVO().SeqNoSelection = e.getValue();
			}
		}
	}

	@Test
	public void testNumericFormattingUsesWebUIFormattingLocale() {
		GridTab orderTab = loadSalesOrderTab(SALES_ORDER_ID);
		GridField grandTotalField = orderTab.getField(MOrder.COLUMNNAME_GrandTotal);
		assertNotNull(grandTotalField, "Expected GrandTotal field on Sales Order tab");
		int grandTotalCol = orderTab.getTableModel().findColumn(MOrder.COLUMNNAME_GrandTotal);
		assertTrue(grandTotalCol >= 0, "Expected GrandTotal column on Sales Order tab");

		String origLocale = Env.getContext(Env.getCtx(), Env.LOCALE);
		String origPattern = grandTotalField.getVO().FormatPattern;
		try {
			Env.setContext(Env.getCtx(), Env.LOCALE, "de_DE");
			grandTotalField.getVO().FormatPattern = null;
			orderTab.getTableModel().setValueAt(new BigDecimal("1234.50"), orderTab.getCurrentRow(), grandTotalCol, true);

			List<FieldEntry> fields = BreadCrumbParentContextHelper.getPopoverFields(orderTab, 50);
			FieldEntry totalEntry = fields.stream()
					.filter(e -> grandTotalField.getHeader().equals(e.label()))
					.findFirst()
					.orElse(null);
			assertNotNull(totalEntry, "Expected GrandTotal entry in popover fields");
			assertEquals("1.234,50", totalEntry.value(),
					"Expected numeric field to format using Web UI formatting locale de_DE");
		} finally {
			Env.setContext(Env.getCtx(), Env.LOCALE, origLocale);
			grandTotalField.getVO().FormatPattern = origPattern;
			orderTab.dataIgnore();
		}
	}

	@Test
	public void testTimestampWithTimeZoneExplicitPatternUsesEditorTimeZone() {
		GridTab orderTab = loadSalesOrderTab(SALES_ORDER_ID);
		GridField dateOrderedField = orderTab.getField(MOrder.COLUMNNAME_DateOrdered);
		assertNotNull(dateOrderedField, "Expected DateOrdered field on Sales Order tab");
		int dateCol = orderTab.getTableModel().findColumn(MOrder.COLUMNNAME_DateOrdered);
		assertTrue(dateCol >= 0, "Expected DateOrdered column on Sales Order tab");

		int origDisplayType = dateOrderedField.getVO().displayType;
		String origPattern = dateOrderedField.getVO().FormatPattern;
		String origClientTz = Env.getContext(Env.getCtx(), Env.CLIENT_INFO_TIME_ZONE);

		MOrgInfo mockOrgInfo = mock(MOrgInfo.class);
		when(mockOrgInfo.getTimeZone()).thenReturn("America/New_York");

		try (MockedStatic<MOrgInfo> mockedOrgInfo = mockStatic(MOrgInfo.class)) {
			mockedOrgInfo.when(() -> MOrgInfo.get(Env.getCtx(), Env.getAD_Org_ID(Env.getCtx()))).thenReturn(mockOrgInfo);
			Env.setContext(Env.getCtx(), Env.CLIENT_INFO_TIME_ZONE, "Asia/Tokyo");
			dateOrderedField.getVO().displayType = DisplayType.TimestampWithTimeZone;
			dateOrderedField.getVO().FormatPattern = "yyyy-MM-dd HH:mm";
			orderTab.getTableModel().setValueAt(
					Timestamp.from(Instant.parse("2025-01-15T12:00:00Z")),
					orderTab.getCurrentRow(), dateCol, true);

			List<FieldEntry> fields = BreadCrumbParentContextHelper.getPopoverFields(orderTab, 50);
			FieldEntry dateEntry = fields.stream()
					.filter(e -> dateOrderedField.getHeader().equals(e.label()))
					.findFirst()
					.orElse(null);
			assertNotNull(dateEntry, "Expected DateOrdered entry in popover fields");
			assertEquals("2025-01-15 07:00", dateEntry.value(),
					"TimestampWithTimeZone with explicit FormatPattern must apply resolved organization time zone");
		} finally {
			Env.setContext(Env.getCtx(), Env.CLIENT_INFO_TIME_ZONE, origClientTz);
			dateOrderedField.getVO().displayType = origDisplayType;
			dateOrderedField.getVO().FormatPattern = origPattern;
			orderTab.dataIgnore();
		}
	}

	@Test
	public void testChosenMultipleSelectionPreservesQuotedKeysAndSplitsOrdinaryList() {
		GridFieldVO vo = mock(GridFieldVO.class);
		vo.IsDisplayedGrid = true;
		vo.IsDisplayed = true;
		vo.IsSelectionColumn = true;
		vo.SeqNoSelection = 10;

		Lookup listLookup = mock(Lookup.class);
		when(listLookup.get("A,B")).thenReturn(new ValueNamePair("A,B", "Combined A/B"));
		when(listLookup.get("A")).thenReturn(new ValueNamePair("A", "Alpha"));
		when(listLookup.get("B")).thenReturn(new ValueNamePair("B", "Beta"));
		when(listLookup.get("C")).thenReturn(new ValueNamePair("C", "Gamma"));
		when(listLookup.getDisplay(any())).thenThrow(
				new AssertionError("Should resolve each parsed key via lookup.get(key) without re-splitting in getDisplay"));

		GridField chosenField = mock(GridField.class);
		when(chosenField.getVO()).thenReturn(vo);
		when(chosenField.getColumnName()).thenReturn("ChosenList");
		when(chosenField.getHeader()).thenReturn("Chosen List");
		when(chosenField.isSelectionColumn()).thenReturn(true);
		when(chosenField.isDisplayedGrid(any(GridRowCtx.class), eq(true))).thenReturn(true);
		when(chosenField.getDisplayType()).thenReturn(DisplayType.ChosenMultipleSelectionList);
		when(chosenField.getLookup()).thenReturn(listLookup);

		GridTab tab = mock(GridTab.class);
		when(tab.getRowCount()).thenReturn(1);
		when(tab.getCurrentRow()).thenReturn(0);
		when(tab.isNew()).thenReturn(false);
		when(tab.getAD_Table_ID()).thenReturn(0);
		when(tab.getWindowNo()).thenReturn(1);
		when(tab.getFields()).thenReturn(new GridField[] { chosenField });
		when(tab.getField("ChosenList")).thenReturn(chosenField);

		// Single quoted key containing a comma
		when(tab.getValue(0, "ChosenList")).thenReturn("\"A,B\"");
		List<FieldEntry> quotedOnly = BreadCrumbParentContextHelper.getPopoverFields(tab, 10);
		assertEquals(1, quotedOnly.size());
		assertEquals("Combined A/B", quotedOnly.get(0).value());

		// Quoted key mixed with another key (and surrounding whitespace)
		when(tab.getValue(0, "ChosenList")).thenReturn(" \"A,B\" , C ");
		List<FieldEntry> quotedAndUnquoted = BreadCrumbParentContextHelper.getPopoverFields(tab, 10);
		assertEquals(1, quotedAndUnquoted.size());
		assertEquals("Combined A/B, Gamma", quotedAndUnquoted.get(0).value());

		// Ordinary unquoted comma-separated list of two keys
		when(tab.getValue(0, "ChosenList")).thenReturn("A,B");
		List<FieldEntry> ordinaryList = BreadCrumbParentContextHelper.getPopoverFields(tab, 10);
		assertEquals(1, ordinaryList.size());
		assertEquals("Alpha, Beta", ordinaryList.get(0).value());

		// Integer-keyed ChosenMultipleSelectionTable
		Lookup tableLookup = mock(Lookup.class);
		when(tableLookup.get(100)).thenReturn(new KeyNamePair(100, "First Record"));
		when(tableLookup.get(101)).thenReturn(new KeyNamePair(101, "Second Record"));
		when(chosenField.getDisplayType()).thenReturn(DisplayType.ChosenMultipleSelectionTable);
		when(chosenField.getLookup()).thenReturn(tableLookup);
		when(tab.getValue(0, "ChosenList")).thenReturn("100,101");
		List<FieldEntry> tableList = BreadCrumbParentContextHelper.getPopoverFields(tab, 10);
		assertEquals(1, tableList.size());
		assertEquals("First Record, Second Record", tableList.get(0).value());
	}
}

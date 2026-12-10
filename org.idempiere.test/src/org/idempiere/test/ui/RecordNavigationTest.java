/******************************************************************************
 * This file is part of iDempiere ERP Open Source                               *
 * http://www.idempiere.org                                                     *
 *                                                                            *
 * Copyright (C) Contributors                                                   *
 *                                                                            *
 * This program is free software; you can redistribute it and/or modify it     *
 * under the terms of the GNU General Public License as published by the       *
 * Free Software Foundation; either version 2 of the License, or (at your       *
 * option) any later version.                                                  *
 *                                                                            *
 * This program is distributed in the hope that it will be useful, but         *
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY *
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License     *
 * for more details.                                                           *
 *                                                                            *
 * You should have received a copy of the GNU General Public License along     *
 * with this program; if not, write to the Free Software Foundation, Inc.,      *
 * 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301 USA.                   *
 *****************************************************************************/
package org.idempiere.test.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.adempiere.model.MTabCustomization;
import org.adempiere.util.Callback;
import org.adempiere.webui.adwindow.AbstractADWindowContent;
import org.adempiere.webui.adwindow.BreadCrumb;
import org.adempiere.webui.adwindow.RecordSummaryBuilder;
import org.adempiere.webui.adwindow.RecordSummaryBuilder.FilterResult;
import org.adempiere.webui.adwindow.RecordSummaryBuilder.RecordSummary;
import org.adempiere.webui.component.ToolBarButton;
import org.compiere.model.GridField;
import org.compiere.model.GridTab;
import org.compiere.model.GridTable;
import org.compiere.model.Lookup;
import org.compiere.model.MTable;
import org.compiere.util.DisplayType;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

/**
 * Unit tests for RecordSummaryBuilder and BreadCrumb searchable record switcher.
 */
public class RecordNavigationTest {

	private static void setField(Object target, String name, Object value) throws Exception {
		Class<?> cls = target.getClass();
		while (cls != null) {
			try {
				Field f = cls.getDeclaredField(name);
				f.setAccessible(true);
				f.set(target, value);
				return;
			} catch (NoSuchFieldException e) {
				cls = cls.getSuperclass();
			}
		}
		throw new NoSuchFieldException(name);
	}

	private static GridField mockField(int fieldId, String colName, int displayType, int seqNoGrid,
			boolean displayedGrid, boolean encrypted, Lookup lookup) {
		GridField f = mock(GridField.class);
		when(f.getAD_Field_ID()).thenReturn(fieldId);
		when(f.getColumnName()).thenReturn(colName);
		when(f.getHeader()).thenReturn(colName);
		when(f.getDisplayType()).thenReturn(displayType);
		when(f.getSeqNoGrid()).thenReturn(seqNoGrid);
		when(f.isDisplayedGrid()).thenReturn(displayedGrid);
		when(f.isDisplayed()).thenReturn(true);
		when(f.isDisplayed(any(), anyBoolean())).thenReturn(true);
		when(f.isDisplayedGrid(any(), anyBoolean())).thenReturn(displayedGrid);
		when(f.isEncryptedField()).thenReturn(encrypted);
		when(f.isEncrypted()).thenReturn(encrypted);
		when(f.isHeading()).thenReturn(false);
		when(f.isToolbarOnlyButton()).thenReturn(false);
		when(f.getLookup()).thenReturn(lookup);
		return f;
	}

	@Test
	public void testRecordSummaryBuilderFormattingFilterAndCache() {
		GridTab gridTab = mock(GridTab.class);
		when(gridTab.getAD_Table_ID()).thenReturn(259);
		when(gridTab.getAD_Tab_ID()).thenReturn(186);
		when(gridTab.getRowCount()).thenReturn(3);
		when(gridTab.getCurrentRow()).thenReturn(0);

		Lookup statusLookup = mock(Lookup.class);
		when(statusLookup.getDisplay("CO")).thenReturn("Completed");
		when(statusLookup.getDisplay("DR")).thenReturn("Drafted");

		GridField fDocNo = mockField(1, "DocumentNo", DisplayType.String, 10, true, false, null);
		GridField fDesc = mockField(2, "Description", DisplayType.String, 20, true, false, null);
		GridField fSecret = mockField(3, "SecretCode", DisplayType.String, 30, true, true, null);
		GridField fStatus = mockField(4, "DocStatus", DisplayType.List, 40, true, false, statusLookup);
		GridField fActive = mockField(5, "IsActive", DisplayType.YesNo, 50, false, false, null);

		when(gridTab.getFields()).thenReturn(new GridField[] { fDocNo, fDesc, fSecret, fStatus, fActive });
		when(gridTab.getField("DocumentNo")).thenReturn(fDocNo);
		when(gridTab.getField("Description")).thenReturn(fDesc);
		when(gridTab.getField("SecretCode")).thenReturn(fSecret);
		when(gridTab.getField("DocStatus")).thenReturn(fStatus);
		when(gridTab.getField("IsActive")).thenReturn(fActive);

		when(gridTab.getValue(0, "DocumentNo")).thenReturn("SO-1001");
		when(gridTab.getValue(0, "Description")).thenReturn("Acme Order");
		when(gridTab.getValue(0, "SecretCode")).thenReturn("TOPSECRET");
		when(gridTab.getValue(0, "DocStatus")).thenReturn("CO");
		when(gridTab.getValue(0, "IsActive")).thenReturn("Y");

		when(gridTab.getValue(1, "DocumentNo")).thenReturn("SO-1002");
		when(gridTab.getValue(1, "Description")).thenReturn("Beta Order");
		when(gridTab.getValue(1, "SecretCode")).thenReturn("XYZ");
		when(gridTab.getValue(1, "DocStatus")).thenReturn("DR");
		when(gridTab.getValue(1, "IsActive")).thenReturn("N");

		when(gridTab.getValue(2, "DocumentNo")).thenReturn("SO-1003");
		when(gridTab.getValue(2, "Description")).thenReturn("Acme Repeat");
		when(gridTab.getValue(2, "SecretCode")).thenReturn("123");
		when(gridTab.getValue(2, "DocStatus")).thenReturn("CO");
		when(gridTab.getValue(2, "IsActive")).thenReturn("Y");

		MTable mTable = mock(MTable.class);
		when(mTable.getIdentifierColumns()).thenReturn(new String[] { "DocumentNo" });

		try (MockedStatic<MTable> tableMock = mockStatic(MTable.class);
			 MockedStatic<MTabCustomization> custMock = mockStatic(MTabCustomization.class)) {
			tableMock.when(() -> MTable.get(any(), eq(259))).thenReturn(mTable);
			custMock.when(() -> MTabCustomization.get(any(), anyInt(), eq(186), isNull())).thenReturn(null);

			RecordSummaryBuilder builder = new RecordSummaryBuilder(gridTab);

			RecordSummary s0 = builder.getSummary(0);
			assertNotNull(s0);
			assertEquals("SO-1001", s0.title);
			assertEquals("Acme Order", s0.subtitle);
			assertFalse(s0.subtitle.contains("********"));
			assertFalse(s0.subtitle.contains("TOPSECRET"));
			assertFalse(s0.searchableText.contains("topsecret"));
			assertEquals("Completed", s0.statusLabel);
			assertEquals("CO", s0.statusCode);
			assertFalse(s0.inactive);

			RecordSummary s1 = builder.getSummary(1);
			assertNotNull(s1);
			assertTrue(s1.inactive);
			assertEquals("Drafted", s1.statusLabel);

			// Substring filter (case-insensitive)
			FilterResult acme = builder.filter("acme", 10);
			assertEquals(2, acme.items.size());
			assertEquals(2, acme.totalMatches);
			assertFalse(acme.truncated);

			// Truncation at maxResults
			FilterResult capped = builder.filter("so-", 2);
			assertEquals(2, capped.items.size());
			assertEquals(3, capped.totalMatches);
			assertTrue(capped.truncated);

			// Direct #row jump
			assertEquals(1, builder.parseDirectRowJump("#2"));
			assertEquals(-1, builder.parseDirectRowJump("#99"));
			FilterResult jump = builder.filter("#2", 10);
			assertEquals(1, jump.items.size());
			assertEquals(1, jump.items.get(0).rowIndex);

			// Single-row cache invalidation
			when(gridTab.getValue(0, "DocumentNo")).thenReturn("SO-1001-REV");
			assertEquals("SO-1001", builder.getSummary(0).title); // still cached
			builder.invalidateRow(0);
			assertEquals("SO-1001-REV", builder.getSummary(0).title);
		}
	}

	@Test
	public void testBreadCrumbRecordSwitcherEnablement() throws Exception {
		BreadCrumb breadCrumb = mock(BreadCrumb.class, CALLS_REAL_METHODS);
		ToolBarButton btnRecordInfo = mock(ToolBarButton.class);
		ToolBarButton btnRecordSwitcher = mock(ToolBarButton.class);

		setField(breadCrumb, "btnRecordInfo", btnRecordInfo);
		setField(breadCrumb, "btnRecordSwitcher", btnRecordSwitcher);

		GridTab singleRowTab = mock(GridTab.class);
		when(singleRowTab.isSortTab()).thenReturn(false);
		when(singleRowTab.getRowCount()).thenReturn(1);
		breadCrumb.setStatusDB("1/1", null, singleRowTab);

		GridTab sortTab = mock(GridTab.class);
		when(sortTab.isSortTab()).thenReturn(true);
		when(sortTab.getRowCount()).thenReturn(10);
		breadCrumb.setStatusDB("1/10", null, sortTab);

		verify(btnRecordSwitcher, times(2)).setDisabled(true);

		GridTab multiRowTab = mock(GridTab.class);
		when(multiRowTab.isSortTab()).thenReturn(false);
		when(multiRowTab.getRowCount()).thenReturn(12);
		breadCrumb.setStatusDB("1/12", null, multiRowTab);
		verify(btnRecordSwitcher).setDisabled(false);
	}

	@Test
	public void testFullTextSearchObscuredMaskingAndGridOnlyField() {
		GridTab gridTab = mock(GridTab.class);
		when(gridTab.getAD_Table_ID()).thenReturn(259);
		when(gridTab.getAD_Tab_ID()).thenReturn(186);
		when(gridTab.getRowCount()).thenReturn(1);
		when(gridTab.getCurrentRow()).thenReturn(0);

		GridField fDocNo = mockField(1, "DocumentNo", DisplayType.String, 10, true, false, null);
		// Form-hidden (isDisplayed=false) but grid-visible (isDisplayedGrid=true)
		GridField fDesc = mockField(2, "Description", DisplayType.String, 20, true, false, null);
		when(fDesc.isDisplayed()).thenReturn(false);
		when(fDesc.isDisplayed(any(), anyBoolean())).thenReturn(false);
		when(fDesc.isDisplayedGrid(any(), anyBoolean())).thenReturn(true);
		// Obscured field: isEncryptedField() == false, isEncrypted() == true
		GridField fObscured = mockField(3, "TaxID", DisplayType.String, 30, true, false, null);
		when(fObscured.isEncryptedField()).thenReturn(false);
		when(fObscured.isEncrypted()).thenReturn(true);

		when(gridTab.getFields()).thenReturn(new GridField[] { fDocNo, fDesc, fObscured });
		when(gridTab.getField("DocumentNo")).thenReturn(fDocNo);
		when(gridTab.getField("Description")).thenReturn(fDesc);
		when(gridTab.getField("TaxID")).thenReturn(fObscured);

		String longDesc = "012345678901234567890123456789012345678901234567890123456789-NEEDLE";
		when(gridTab.getValue(0, "DocumentNo")).thenReturn("SO-9001");
		when(gridTab.getValue(0, "Description")).thenReturn(longDesc);
		when(gridTab.getValue(0, "TaxID")).thenReturn("123-45-6789");

		MTable mTable = mock(MTable.class);
		when(mTable.getIdentifierColumns()).thenReturn(new String[] { "DocumentNo" });

		try (MockedStatic<MTable> tableMock = mockStatic(MTable.class);
			 MockedStatic<MTabCustomization> custMock = mockStatic(MTabCustomization.class)) {
			tableMock.when(() -> MTable.get(any(), eq(259))).thenReturn(mTable);
			custMock.when(() -> MTabCustomization.get(any(), anyInt(), eq(186), isNull())).thenReturn(null);

			RecordSummaryBuilder builder = new RecordSummaryBuilder(gridTab);
			RecordSummary s0 = builder.getSummary(0);
			assertNotNull(s0);
			// Grid-only field is included and display text is truncated at 60 chars
			assertEquals(longDesc.substring(0, 57) + "...", s0.subtitle);
			assertFalse(s0.subtitle.contains("NEEDLE"));
			// Obscured field is excluded from summary and searchableText
			assertFalse(s0.subtitle.contains("********"));
			assertFalse(s0.subtitle.contains("123-45-6789"));
			assertFalse(s0.searchableText.contains("123-45-6789"));
			assertFalse(s0.searchableText.contains("********"));

			// Substring beyond char 60 still matches via full searchableText
			FilterResult found = builder.filter("needle", 10);
			assertEquals(1, found.items.size());
			assertEquals(0, found.items.get(0).rowIndex);
		}
	}

	@Test
	public void testFilterSkipsUnloadedRows() {
		GridTab gridTab = mock(GridTab.class);
		GridTable tableModel = mock(GridTable.class);
		when(gridTab.getTableModel()).thenReturn(tableModel);
		when(gridTab.getAD_Table_ID()).thenReturn(259);
		when(gridTab.getAD_Tab_ID()).thenReturn(186);
		when(gridTab.getRowCount()).thenReturn(3);
		when(gridTab.getCurrentRow()).thenReturn(0);

		when(tableModel.isRowLoaded(0)).thenReturn(true);
		when(tableModel.isRowLoaded(1)).thenReturn(false);
		when(tableModel.isRowLoaded(2)).thenReturn(true);

		GridField fDocNo = mockField(1, "DocumentNo", DisplayType.String, 10, true, false, null);
		when(gridTab.getFields()).thenReturn(new GridField[] { fDocNo });
		when(gridTab.getField("DocumentNo")).thenReturn(fDocNo);
		when(gridTab.getValue(0, "DocumentNo")).thenReturn("MATCH-0");
		when(gridTab.getValue(2, "DocumentNo")).thenReturn("MATCH-2");

		MTable mTable = mock(MTable.class);
		when(mTable.getIdentifierColumns()).thenReturn(new String[] { "DocumentNo" });

		try (MockedStatic<MTable> tableMock = mockStatic(MTable.class);
			 MockedStatic<MTabCustomization> custMock = mockStatic(MTabCustomization.class)) {
			tableMock.when(() -> MTable.get(any(), eq(259))).thenReturn(mTable);
			custMock.when(() -> MTabCustomization.get(any(), anyInt(), eq(186), isNull())).thenReturn(null);

			RecordSummaryBuilder builder = new RecordSummaryBuilder(gridTab);
			FilterResult result = builder.filter("match", 10);
			assertEquals(2, result.items.size());
			assertTrue(result.partialScan);
			assertEquals(2, result.loadedCount);
			// Empty result on partially loaded tab still reports partialScan and loadedCount
			FilterResult emptyPartial = builder.filter("nonexistent", 10);
			assertEquals(0, emptyPartial.items.size());
			assertTrue(emptyPartial.partialScan);
			assertEquals(2, emptyPartial.loadedCount);
			// Direct #row preview for unloaded row 1 must return a lightweight placeholder without loading
			FilterResult jumpUnloaded = builder.filter("#2", 10);
			assertEquals(1, jumpUnloaded.items.size());
			assertEquals(1, jumpUnloaded.items.get(0).rowIndex);
			assertEquals("#2", jumpUnloaded.items.get(0).title);
			// Unloaded row 1 must never be read via getValue
			verify(gridTab, never()).getValue(eq(1), any());
		}
	}

	@Test
	@SuppressWarnings("unchecked")
	public void testOnRecordNavigatePreservesKeyAndUUIDAcrossNewRowCleanup() {
		// Case 1: Single-key table [A(100), new(-1), B(200), C(300)] -> cleanup removes index 1 -> B is now at index 1
		AbstractADWindowContent contentId = mock(AbstractADWindowContent.class, CALLS_REAL_METHODS);
		List<Integer> idRows = new ArrayList<Integer>(Arrays.asList(100, -1, 200, 300));
		GridTab gtId = mock(GridTab.class);
		when(gtId.getRowCount()).thenAnswer(inv -> idRows.size());
		when(gtId.getKeyID(anyInt())).thenAnswer(inv -> {
			int idx = inv.getArgument(0);
			return (idx >= 0 && idx < idRows.size()) ? idRows.get(idx) : -1;
		});
		when(gtId.isNew()).thenAnswer(inv -> idRows.contains(-1));
		when(gtId.getCurrentRow()).thenReturn(1);

		doAnswer(inv -> {
			idRows.remove(1); // simulate saveAndNavigate removing the untouched new row
			Callback<Boolean> cb = inv.getArgument(0);
			cb.onCallback(Boolean.TRUE);
			return null;
		}).when(contentId).saveAndNavigate(any(Callback.class));

		contentId.onRecordNavigate(gtId, 2, null);
		InOrder idOrder = inOrder(contentId, gtId);
		idOrder.verify(contentId).saveAndNavigate(any(Callback.class));
		idOrder.verify(gtId).navigate(1);

		// Case 2: Composite-key table (getKeyID <= 0) resolved via UUID column
		AbstractADWindowContent contentUU = mock(AbstractADWindowContent.class, CALLS_REAL_METHODS);
		List<String> uuRows = new ArrayList<String>(Arrays.asList("uuid-A", null, "uuid-B", "uuid-C"));
		GridTab gtUU = mock(GridTab.class);
		GridTable tmUU = mock(GridTable.class);
		when(gtUU.getTableModel()).thenReturn(tmUU);
		when(gtUU.getRowCount()).thenAnswer(inv -> uuRows.size());
		when(gtUU.getKeyID(anyInt())).thenReturn(-1);
		when(tmUU.getKeyUUID(anyInt())).thenAnswer(inv -> {
			int idx = inv.getArgument(0);
			return (idx >= 0 && idx < uuRows.size()) ? uuRows.get(idx) : null;
		});
		when(gtUU.isNew()).thenAnswer(inv -> uuRows.contains(null));
		when(gtUU.getCurrentRow()).thenReturn(1);

		doAnswer(inv -> {
			uuRows.remove(1); // simulate saveAndNavigate removing the untouched new row
			Callback<Boolean> cb = inv.getArgument(0);
			cb.onCallback(Boolean.TRUE);
			return null;
		}).when(contentUU).saveAndNavigate(any(Callback.class));

		contentUU.onRecordNavigate(gtUU, 2, null);
		InOrder uuOrder = inOrder(contentUU, gtUU);
		uuOrder.verify(contentUU).saveAndNavigate(any(Callback.class));
		uuOrder.verify(gtUU).navigate(1);
	}
}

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
import static org.mockito.ArgumentMatchers.intThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.clearInvocations;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
import org.compiere.model.MLookup;
import org.compiere.model.MLookupInfo;
import org.compiere.model.MTable;
import org.compiere.util.DisplayType;
import org.compiere.util.KeyNamePair;
import org.compiere.util.NamePair;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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
		when(gridTab.getRowCount()).thenReturn(4);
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

		when(gridTab.getValue(3, "DocumentNo")).thenReturn("SO-1004");
		when(gridTab.getValue(3, "Description")).thenReturn("Delta Order");
		when(gridTab.getValue(3, "SecretCode")).thenReturn("456");
		when(gridTab.getValue(3, "DocStatus")).thenReturn("CO");
		when(gridTab.getValue(3, "IsActive")).thenReturn("Y");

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
			assertEquals(Arrays.asList(0, 2), Arrays.asList(acme.items.get(0).rowIndex, acme.items.get(1).rowIndex));
			assertEquals(2, acme.totalMatches);
			assertEquals(2, acme.minMatches);
			assertFalse(acme.truncated);

			// Truncation at maxResults (4 rows match "so-", cap=2 stops early with lower bound 3)
			FilterResult capped = builder.filter("so-", 2);
			assertEquals(2, capped.items.size());
			assertEquals(Arrays.asList(0, 1), Arrays.asList(capped.items.get(0).rowIndex, capped.items.get(1).rowIndex));
			assertEquals(-1, capped.totalMatches);
			assertEquals(3, capped.minMatches);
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
		verify(btnRecordSwitcher).setDisabled(true);
		clearInvocations(btnRecordSwitcher);

		GridTab sortTab = mock(GridTab.class);
		when(sortTab.isSortTab()).thenReturn(true);
		when(sortTab.getRowCount()).thenReturn(10);
		breadCrumb.setStatusDB("1/10", null, sortTab);
		verify(btnRecordSwitcher).setDisabled(true);
		clearInvocations(btnRecordSwitcher);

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
			assertEquals(Arrays.asList(0, 2), Arrays.asList(result.items.get(0).rowIndex, result.items.get(1).rowIndex));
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
		when(gtId.getKeyColumnName()).thenReturn("C_Order_ID");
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
			uuRows.clear();
			uuRows.addAll(Arrays.asList("uuid-B", "uuid-C", "uuid-A")); // remove draft and reorder surviving rows
			Callback<Boolean> cb = inv.getArgument(0);
			cb.onCallback(Boolean.TRUE);
			return null;
		}).when(contentUU).saveAndNavigate(any(Callback.class));

		contentUU.onRecordNavigate(gtUU, 2, null);
		InOrder uuOrder = inOrder(contentUU, gtUU);
		uuOrder.verify(contentUU).saveAndNavigate(any(Callback.class));
		uuOrder.verify(gtUU).navigate(0);

		// Case 3: Zero-ID system record on a MTable.isZeroIDTable (AD_Org) is accepted and tracked across cleanup
		AbstractADWindowContent contentZero = mock(AbstractADWindowContent.class, CALLS_REAL_METHODS);
		List<Integer> zeroRows = new ArrayList<Integer>(Arrays.asList(11, -1, 0, 12));
		GridTab gtZero = mock(GridTab.class);
		when(gtZero.getTableName()).thenReturn("AD_Org");
		when(gtZero.getKeyColumnName()).thenReturn("AD_Org_ID");
		when(gtZero.getRowCount()).thenAnswer(inv -> zeroRows.size());
		when(gtZero.getKeyID(anyInt())).thenAnswer(inv -> {
			int idx = inv.getArgument(0);
			return (idx >= 0 && idx < zeroRows.size()) ? zeroRows.get(idx) : -1;
		});
		when(gtZero.isNew()).thenAnswer(inv -> zeroRows.contains(-1));
		when(gtZero.getCurrentRow()).thenReturn(1);
		when(gtZero.navigate(anyInt())).thenAnswer(inv -> inv.getArgument(0));
		doAnswer(inv -> {
			zeroRows.remove(1); // untouched new row discarded; ID 0 shifts from index 2 to index 1
			Callback<Boolean> cb = inv.getArgument(0);
			cb.onCallback(Boolean.TRUE);
			return null;
		}).when(contentZero).saveAndNavigate(any(Callback.class));
		Callback<Boolean> zeroCb = mock(Callback.class);

		contentZero.onRecordNavigate(gtZero, 2, zeroCb);
		verify(gtZero).navigate(1);
		verify(zeroCb).onCallback(Boolean.TRUE);
	}

	@Test
	@SuppressWarnings("unchecked")
	public void testOnRecordNavigateStopsOnLoadTimeoutAndDeletedRecord() {
		// Case 1: Direct jump target fails to load (waitLoadingForRow shrinks rowCount below rowIndex)
		AbstractADWindowContent contentTimeout = mock(AbstractADWindowContent.class, CALLS_REAL_METHODS);
		int[] rowCount = new int[] { 1000 };
		GridTab gtTimeout = mock(GridTab.class);
		when(gtTimeout.getKeyColumnName()).thenReturn("C_Order_ID");
		when(gtTimeout.getRowCount()).thenAnswer(inv -> rowCount[0]);
		when(gtTimeout.getKeyID(999)).thenAnswer(inv -> {
			rowCount[0] = 50; // simulate GridTable.waitLoadingForRow timeout
			return -1;
		});
		Callback<Boolean> afterNav = mock(Callback.class);

		contentTimeout.onRecordNavigate(gtTimeout, 999, afterNav);
		verify(contentTimeout, never()).saveAndNavigate(any(Callback.class));
		verify(gtTimeout, never()).navigate(anyInt());
		verify(afterNav).onCallback(Boolean.FALSE);

		// Case 2: Valid keyless row (no ID/UUID) still navigates via positional fallback
		AbstractADWindowContent contentKeyless = mock(AbstractADWindowContent.class, CALLS_REAL_METHODS);
		int[] keylessCount = new int[] { 4 };
		GridTab gtKeyless = mock(GridTab.class);
		when(gtKeyless.getRowCount()).thenAnswer(inv -> keylessCount[0]);
		when(gtKeyless.getKeyID(anyInt())).thenReturn(-1);
		when(gtKeyless.isNew()).thenReturn(true);
		when(gtKeyless.getCurrentRow()).thenReturn(1);
		doAnswer(inv -> {
			keylessCount[0] = 3; // untouched new row discarded
			Callback<Boolean> cb = inv.getArgument(0);
			cb.onCallback(Boolean.TRUE);
			return null;
		}).when(contentKeyless).saveAndNavigate(any(Callback.class));

		contentKeyless.onRecordNavigate(gtKeyless, 2, null);
		verify(gtKeyless).navigate(1);

		// Case 3: Captured key ID deleted during saveAndNavigate must not fall back to another row
		AbstractADWindowContent contentDeleted = mock(AbstractADWindowContent.class, CALLS_REAL_METHODS);
		List<Integer> idRows = new ArrayList<Integer>(Arrays.asList(100, -1, 200, 300));
		GridTab gtDeleted = mock(GridTab.class);
		when(gtDeleted.getKeyColumnName()).thenReturn("C_Order_ID");
		when(gtDeleted.getRowCount()).thenAnswer(inv -> idRows.size());
		when(gtDeleted.getKeyID(anyInt())).thenAnswer(inv -> {
			int idx = inv.getArgument(0);
			return (idx >= 0 && idx < idRows.size()) ? idRows.get(idx) : -1;
		});
		when(gtDeleted.isNew()).thenAnswer(inv -> idRows.contains(-1));
		when(gtDeleted.getCurrentRow()).thenReturn(1);
		doAnswer(inv -> {
			idRows.clear();
			idRows.addAll(Arrays.asList(100, 300)); // new row discarded AND 200 deleted externally
			Callback<Boolean> cb = inv.getArgument(0);
			cb.onCallback(Boolean.TRUE);
			return null;
		}).when(contentDeleted).saveAndNavigate(any(Callback.class));

		Callback<Boolean> deletedCb = mock(Callback.class);
		contentDeleted.onRecordNavigate(gtDeleted, 2, deletedCb);
		verify(gtDeleted, never()).navigate(anyInt());
		verify(deletedCb).onCallback(Boolean.FALSE);

		// Case 5: Selecting the current untouched draft is a no-op (must not discard draft or navigate to B)
		AbstractADWindowContent contentDraft = mock(AbstractADWindowContent.class, CALLS_REAL_METHODS);
		GridTab gtDraft = mock(GridTab.class);
		when(gtDraft.getRowCount()).thenReturn(3);
		when(gtDraft.getCurrentRow()).thenReturn(1);
		when(gtDraft.isNew()).thenReturn(true);
		Callback<Boolean> draftCb = mock(Callback.class);

		contentDraft.onRecordNavigate(gtDraft, 1, draftCb);
		verify(contentDraft, never()).saveAndNavigate(any(Callback.class));
		verify(gtDraft, never()).navigate(anyInt());
		verify(draftCb).onCallback(Boolean.TRUE);

		// Case 4: Virtual table [A(100), B(200), C(300)] where B is deleted externally during getKeyID(1),
		// shifting C into index 1: must NOT fall back to reading C's UUID or navigate to C
		AbstractADWindowContent contentShifted = mock(AbstractADWindowContent.class, CALLS_REAL_METHODS);
		List<Integer> shiftedIds = new ArrayList<Integer>(Arrays.asList(100, 200, 300));
		List<String> shiftedUUs = new ArrayList<String>(Arrays.asList("uuid-A", "uuid-B", "uuid-C"));
		GridTab gtShifted = mock(GridTab.class);
		GridTable tmShifted = mock(GridTable.class);
		when(gtShifted.getTableModel()).thenReturn(tmShifted);
		when(gtShifted.getKeyColumnName()).thenReturn("C_Order_ID");
		when(gtShifted.getRowCount()).thenAnswer(inv -> shiftedIds.size());
		when(gtShifted.getKeyID(1)).thenAnswer(inv -> {
			// simulate GridTable.fillBuffer removing deleted B from m_sort and returning -1
			shiftedIds.remove(1);
			shiftedUUs.remove(1);
			return -1;
		});
		when(tmShifted.getKeyUUID(anyInt())).thenAnswer(inv -> {
			int idx = inv.getArgument(0);
			return (idx >= 0 && idx < shiftedUUs.size()) ? shiftedUUs.get(idx) : null;
		});
		Callback<Boolean> afterShifted = mock(Callback.class);

		contentShifted.onRecordNavigate(gtShifted, 1, afterShifted);
		verify(tmShifted, never()).getKeyUUID(anyInt());
		verify(contentShifted, never()).saveAndNavigate(any(Callback.class));
		verify(gtShifted, never()).navigate(anyInt());
		verify(afterShifted).onCallback(Boolean.FALSE);

		// Case 6: Key read returns -1 without shrinking getRowCount(): invalid-ID guard must still abort
		AbstractADWindowContent contentInvalidId = mock(AbstractADWindowContent.class, CALLS_REAL_METHODS);
		GridTab gtInvalidId = mock(GridTab.class);
		when(gtInvalidId.getKeyColumnName()).thenReturn("C_Order_ID");
		when(gtInvalidId.getRowCount()).thenReturn(3);
		when(gtInvalidId.getCurrentRow()).thenReturn(0);
		when(gtInvalidId.getKeyID(1)).thenReturn(-1);
		Callback<Boolean> afterInvalidId = mock(Callback.class);

		contentInvalidId.onRecordNavigate(gtInvalidId, 1, afterInvalidId);
		verify(contentInvalidId, never()).saveAndNavigate(any(Callback.class));
		verify(gtInvalidId, never()).navigate(anyInt());
		verify(afterInvalidId).onCallback(Boolean.FALSE);
	}

	@Test
	public void testFilterBatchesDirectLookupAndSkipsSqlDisplayLogicDuringBroadScan() {
		GridTab gridTab = mock(GridTab.class);
		when(gridTab.getAD_Table_ID()).thenReturn(259);
		when(gridTab.getAD_Tab_ID()).thenReturn(186);
		when(gridTab.getRowCount()).thenReturn(3);
		when(gridTab.getCurrentRow()).thenReturn(0);

		MLookupInfo bpInfo = new MLookupInfo("SELECT C_BPartner_ID, Value, Name, IsActive FROM C_BPartner",
				"C_BPartner", "C_BPartner_ID", 0, 0, null);
		bpInfo.QueryDirect = "SELECT C_BPartner_ID, Value, Name, IsActive FROM C_BPartner WHERE C_BPartner_ID=?";

		Map<Object, NamePair> bpEntries = new HashMap<Object, NamePair>();
		bpEntries.put(1001, new KeyNamePair(1001, "Acme Corp"));
		bpEntries.put(1002, new KeyNamePair(1002, "Beta LLC"));
		bpEntries.put(1003, new KeyNamePair(1003, "Gamma Inc"));

		MLookup bpLookup = mock(MLookup.class);
		when(bpLookup.getLookupInfo()).thenReturn(bpInfo);
		when(bpLookup.getNoDirect(any())).thenReturn(null);
		when(bpLookup.getDirect(any(Object[].class))).thenAnswer(inv -> {
			Object[] requested = inv.getArgument(0);
			List<NamePair> found = new ArrayList<NamePair>();
			for (Object k : requested) {
				NamePair np = bpEntries.get(k);
				if (np != null)
					found.add(np);
			}
			return found.toArray(new NamePair[0]);
		});
		when(bpLookup.getDisplay(1001)).thenReturn("Acme Corp");
		when(bpLookup.getDisplay(1002)).thenReturn("Beta LLC");
		when(bpLookup.getDisplay(1003)).thenReturn("Gamma Inc");

		MLookup statusLookup = mock(MLookup.class);
		when(statusLookup.getNoDirect("CO")).thenReturn(new KeyNamePair(1, "Completed"));
		when(statusLookup.getDisplay("CO")).thenReturn("Completed");

		GridField fDocNo = mockField(1, "DocumentNo", DisplayType.String, 10, true, false, null);
		GridField fBP = mockField(2, "C_BPartner_ID", DisplayType.Search, 20, true, false, bpLookup);
		GridField fSqlLogic = mockField(3, "DynamicNote", DisplayType.String, 25, true, false, null);
		when(fSqlLogic.getDisplayLogic()).thenReturn("@SQL=SELECT 1 FROM Dual WHERE @C_Order_ID@>0");
		GridField fStatus = mockField(4, "DocStatus", DisplayType.List, 30, true, false, statusLookup);

		when(gridTab.getFields()).thenReturn(new GridField[] { fDocNo, fBP, fSqlLogic, fStatus });
		when(gridTab.getField("DocumentNo")).thenReturn(fDocNo);
		when(gridTab.getField("C_BPartner_ID")).thenReturn(fBP);
		when(gridTab.getField("DynamicNote")).thenReturn(fSqlLogic);
		when(gridTab.getField("DocStatus")).thenReturn(fStatus);

		when(gridTab.getValue(0, "DocumentNo")).thenReturn("SO-1001");
		when(gridTab.getValue(0, "C_BPartner_ID")).thenReturn(1001);
		when(gridTab.getValue(0, "DynamicNote")).thenReturn("SQL-SECRET-0");
		when(gridTab.getValue(0, "DocStatus")).thenReturn("CO");

		when(gridTab.getValue(1, "DocumentNo")).thenReturn("SO-1002");
		when(gridTab.getValue(1, "C_BPartner_ID")).thenReturn(1002);
		when(gridTab.getValue(1, "DynamicNote")).thenReturn("SQL-SECRET-1");
		when(gridTab.getValue(1, "DocStatus")).thenReturn("CO");

		when(gridTab.getValue(2, "DocumentNo")).thenReturn("SO-1003");
		when(gridTab.getValue(2, "C_BPartner_ID")).thenReturn(1003);
		when(gridTab.getValue(2, "DynamicNote")).thenReturn("SQL-SECRET-2");
		when(gridTab.getValue(2, "DocStatus")).thenReturn("CO");

		MTable mTable = mock(MTable.class);
		when(mTable.getIdentifierColumns()).thenReturn(new String[] { "DocumentNo" });

		try (MockedStatic<MTable> tableMock = mockStatic(MTable.class);
			 MockedStatic<MTabCustomization> custMock = mockStatic(MTabCustomization.class)) {
			tableMock.when(() -> MTable.get(any(), eq(259))).thenReturn(mTable);
			custMock.when(() -> MTabCustomization.get(any(), anyInt(), eq(186), isNull())).thenReturn(null);

			RecordSummaryBuilder builder = new RecordSummaryBuilder(gridTab);

			// Before any row is cached, searching @SQL= display-logic field text returns no match
			assertEquals(0, builder.filter("SQL-SECRET-1", 10).items.size());

			// Search by Search-lookup display text works for unpreviewed rows via one batched getDirect(Object[]) call
			FilterResult matchedByPartner = builder.filter("Beta LLC", 10);
			assertEquals(1, matchedByPartner.items.size());
			assertEquals(1, matchedByPartner.items.get(0).rowIndex);
			assertTrue(matchedByPartner.items.get(0).subtitle.contains("Beta LLC"));
			assertTrue(matchedByPartner.items.get(0).subtitle.contains("SQL-SECRET-1"));
			ArgumentCaptor<Object[]> batchCaptor = ArgumentCaptor.forClass(Object[].class);
			verify(bpLookup, times(1)).getDirect(batchCaptor.capture());
			assertEquals(Arrays.asList(1001, 1002, 1003), Arrays.asList(batchCaptor.getValue()));
			// Per-row getDisplay is only called for the matched row, never for non-matching rows
			verify(bpLookup, times(1)).getDisplay(1002);
			verify(bpLookup, never()).getDisplay(1001);
			verify(bpLookup, never()).getDisplay(1003);

			// Repeating @SQL= field search after row 1 is cached still returns 0 matches (independent of preview history)
			assertEquals(0, builder.filter("SQL-SECRET-1", 10).items.size());
			assertEquals(0, builder.filter("SQL-SECRET-2", 10).items.size());
			verify(bpLookup, times(1)).getDirect(any(Object[].class));
			// fSqlLogic.isDisplayedGrid was only called when building full summary for matched row 1
			verify(fSqlLogic, times(1)).isDisplayedGrid(any(), eq(true));
		}
	}

	@Test
	public void testTruncatePreservesSurrogatePairs() {
		GridTab gridTab = mock(GridTab.class);
		when(gridTab.getAD_Table_ID()).thenReturn(259);
		when(gridTab.getAD_Tab_ID()).thenReturn(186);
		when(gridTab.getRowCount()).thenReturn(1);
		when(gridTab.getCurrentRow()).thenReturn(0);

		GridField fDocNo = mockField(1, "DocumentNo", DisplayType.String, 10, true, false, null);
		when(gridTab.getFields()).thenReturn(new GridField[] { fDocNo });
		when(gridTab.getField("DocumentNo")).thenReturn(fDocNo);

		// 56 ASCII chars + supplementary emoji (2 UTF-16 code units at indices 56..57) + tail -> length > 60
		String prefix56 = "a".repeat(56);
		String withEmoji = prefix56 + "\uD83D\uDE00" + "trailing-text";
		when(gridTab.getValue(0, "DocumentNo")).thenReturn(withEmoji);

		MTable mTable = mock(MTable.class);
		when(mTable.getIdentifierColumns()).thenReturn(new String[] { "DocumentNo" });

		try (MockedStatic<MTable> tableMock = mockStatic(MTable.class);
			 MockedStatic<MTabCustomization> custMock = mockStatic(MTabCustomization.class)) {
			tableMock.when(() -> MTable.get(any(), eq(259))).thenReturn(mTable);
			custMock.when(() -> MTabCustomization.get(any(), anyInt(), eq(186), isNull())).thenReturn(null);

			RecordSummaryBuilder builder = new RecordSummaryBuilder(gridTab);
			RecordSummary summary = builder.getSummary(0);
			assertNotNull(summary);
			assertEquals(prefix56 + "...", summary.title);
			assertFalse(Character.isHighSurrogate(summary.title.charAt(summary.title.length() - 4)));
		}
	}

	@Test
	public void testSearchTextRefreshedOnFullSummaryAndMultiSelectNumericKeyNormalized() {
		GridTab gridTab = mock(GridTab.class);
		when(gridTab.getAD_Table_ID()).thenReturn(259);
		when(gridTab.getAD_Tab_ID()).thenReturn(186);
		when(gridTab.getRowCount()).thenReturn(2);
		when(gridTab.getCurrentRow()).thenReturn(0);

		// Lookup 1: initial batch getDirect fails (returns empty), later direct getDisplay succeeds
		MLookupInfo bpInfo = new MLookupInfo("SELECT C_BPartner_ID, Value, Name, IsActive FROM C_BPartner",
				"C_BPartner", "C_BPartner_ID", 0, 0, null);
		bpInfo.QueryDirect = "SELECT C_BPartner_ID, Value, Name, IsActive FROM C_BPartner WHERE C_BPartner_ID=?";
		MLookup bpLookup = mock(MLookup.class);
		when(bpLookup.getLookupInfo()).thenReturn(bpInfo);
		when(bpLookup.getNoDirect(any())).thenReturn(null);
		when(bpLookup.getDirect(any(Object[].class))).thenReturn(new NamePair[0]);
		when(bpLookup.getDisplay(1001)).thenReturn("Recovered Corp");

		// Lookup 2: ChosenMultipleSelectionTable with numeric _ID key where 2001 is cached locally as Integer
		MLookupInfo tagInfo = new MLookupInfo("SELECT M_Product_ID, Value, Name, IsActive FROM M_Product",
				"M_Product", "M_Product_ID", 0, 0, null);
		tagInfo.QueryDirect = "SELECT M_Product_ID, Value, Name, IsActive FROM M_Product WHERE M_Product_ID=?";
		MLookup multiLookup = mock(MLookup.class);
		when(multiLookup.getLookupInfo()).thenReturn(tagInfo);
		// Only Integer key 2001 hits local cache (String "2001" returns null, matching MLookup)
		when(multiLookup.getNoDirect(Integer.valueOf(2001))).thenReturn(new KeyNamePair(2001, "Local Widget"));
		when(multiLookup.getDirect(any(Object[].class))).thenReturn(new NamePair[] {
				new KeyNamePair(2002, "Remote Gadget")
		});
		when(multiLookup.getDisplay("2001,2002")).thenReturn("Local Widget, Remote Gadget");

		GridField fDocNo = mockField(1, "DocumentNo", DisplayType.String, 10, true, false, null);
		GridField fBP = mockField(2, "C_BPartner_ID", DisplayType.Search, 20, true, false, bpLookup);
		GridField fMulti = mockField(3, "Tags", DisplayType.ChosenMultipleSelectionTable, 30, true, false, multiLookup);

		when(gridTab.getFields()).thenReturn(new GridField[] { fDocNo, fBP, fMulti });
		when(gridTab.getField("DocumentNo")).thenReturn(fDocNo);
		when(gridTab.getField("C_BPartner_ID")).thenReturn(fBP);
		when(gridTab.getField("Tags")).thenReturn(fMulti);

		when(gridTab.getValue(0, "DocumentNo")).thenReturn("SO-1");
		when(gridTab.getValue(0, "C_BPartner_ID")).thenReturn(1001);
		when(gridTab.getValue(0, "Tags")).thenReturn(null);

		when(gridTab.getValue(1, "DocumentNo")).thenReturn("SO-2");
		when(gridTab.getValue(1, "C_BPartner_ID")).thenReturn(null);
		when(gridTab.getValue(1, "Tags")).thenReturn("2001, 2002");

		MTable mTable = mock(MTable.class);
		when(mTable.getIdentifierColumns()).thenReturn(new String[] { "DocumentNo" });

		try (MockedStatic<MTable> tableMock = mockStatic(MTable.class);
			 MockedStatic<MTabCustomization> custMock = mockStatic(MTabCustomization.class)) {
			tableMock.when(() -> MTable.get(any(), eq(259))).thenReturn(mTable);
			custMock.when(() -> MTabCustomization.get(any(), anyInt(), eq(186), isNull())).thenReturn(null);

			RecordSummaryBuilder builder = new RecordSummaryBuilder(gridTab);

			// Initial scan misses "Recovered Corp" because batch getDirect returned empty (simulated DB failure)
			assertEquals(0, builder.filter("Recovered Corp", 10).items.size());

			// After DB recovers, editing/re-running filter retries getDirect without needing getSummary(0) first
			when(bpLookup.getDirect(any(Object[].class))).thenReturn(new NamePair[] {
					new KeyNamePair(1001, "Recovered Corp")
			});
			FilterResult afterRecovery = builder.filter("Recovered Corp", 10);
			assertEquals(1, afterRecovery.items.size());
			assertEquals(0, afterRecovery.items.get(0).rowIndex);
			assertEquals("Recovered Corp", afterRecovery.items.get(0).subtitle);

			// Multi-select numeric key "2001" normalized to Integer hits local MLookup cache; "2002" hits batch cache
			FilterResult localHit = builder.filter("Local Widget", 10);
			assertEquals(1, localHit.items.size());
			assertEquals(1, localHit.items.get(0).rowIndex);
			assertEquals("Local Widget, Remote Gadget", localHit.items.get(0).subtitle);
			FilterResult remoteHit = builder.filter("Remote Gadget", 10);
			assertEquals(1, remoteHit.items.size());
			assertEquals(1, remoteHit.items.get(0).rowIndex);
			assertEquals("Local Widget, Remote Gadget", remoteHit.items.get(0).subtitle);
			ArgumentCaptor<Object[]> multiBatch = ArgumentCaptor.forClass(Object[].class);
			verify(multiLookup, times(1)).getDirect(multiBatch.capture());
			assertEquals(Arrays.asList(Integer.valueOf(2002)), Arrays.asList(multiBatch.getValue()));
		}
	}

	@Test
	public void testLocatorDisplayAndChunkedLookupStopsAtResultCap() {
		GridTab gridTab = mock(GridTab.class);
		when(gridTab.getAD_Table_ID()).thenReturn(259);
		when(gridTab.getAD_Tab_ID()).thenReturn(186);
		when(gridTab.getRowCount()).thenReturn(250);
		when(gridTab.getCurrentRow()).thenReturn(0);

		Lookup locatorLookup = mock(Lookup.class);
		when(locatorLookup.getDisplay(123)).thenReturn("A-01");

		MLookupInfo bpInfo = new MLookupInfo("SELECT C_BPartner_ID, Value, Name, IsActive FROM C_BPartner",
				"C_BPartner", "C_BPartner_ID", 0, 0, null);
		bpInfo.QueryDirect = "SELECT C_BPartner_ID, Value, Name, IsActive FROM C_BPartner WHERE C_BPartner_ID=?";
		MLookup bpLookup = mock(MLookup.class);
		when(bpLookup.getLookupInfo()).thenReturn(bpInfo);
		when(bpLookup.getNoDirect(any())).thenReturn(null);
		when(bpLookup.getDirect(any(Object[].class))).thenAnswer(inv -> {
			Object[] keys = inv.getArgument(0);
			NamePair[] pairs = new NamePair[keys.length];
			for (int i = 0; i < keys.length; i++) {
				int id = ((Integer) keys[i]).intValue();
				pairs[i] = new KeyNamePair(id, "Partner-" + id);
			}
			return pairs;
		});
		when(bpLookup.getDisplay(any())).thenAnswer(inv -> "Partner-" + inv.getArgument(0));

		GridField fDocNo = mockField(1, "DocumentNo", DisplayType.String, 10, true, false, null);
		GridField fLocator = mockField(2, "M_Locator_ID", DisplayType.Locator, 20, true, false, locatorLookup);
		GridField fBP = mockField(3, "C_BPartner_ID", DisplayType.Search, 30, true, false, bpLookup);

		when(gridTab.getFields()).thenReturn(new GridField[] { fDocNo, fLocator, fBP });
		when(gridTab.getField("DocumentNo")).thenReturn(fDocNo);
		when(gridTab.getField("M_Locator_ID")).thenReturn(fLocator);
		when(gridTab.getField("C_BPartner_ID")).thenReturn(fBP);

		when(gridTab.getValue(anyInt(), eq("DocumentNo"))).thenAnswer(inv -> "INV-" + inv.getArgument(0));
		when(gridTab.getValue(anyInt(), eq("M_Locator_ID"))).thenReturn(123);
		when(gridTab.getValue(anyInt(), eq("C_BPartner_ID"))).thenAnswer(inv -> 1000 + (Integer) inv.getArgument(0));

		MTable mTable = mock(MTable.class);
		when(mTable.getIdentifierColumns()).thenReturn(new String[] { "DocumentNo" });

		try (MockedStatic<MTable> tableMock = mockStatic(MTable.class);
			 MockedStatic<MTabCustomization> custMock = mockStatic(MTabCustomization.class)) {
			tableMock.when(() -> MTable.get(any(), eq(259))).thenReturn(mTable);
			custMock.when(() -> MTabCustomization.get(any(), anyInt(), eq(186), isNull())).thenReturn(null);

			RecordSummaryBuilder builder = new RecordSummaryBuilder(gridTab);

			// Filter with maxResults=2 should stop in chunk 1 ([0,100)) and never read rows in chunks [100,250)
			FilterResult capped = builder.filter("INV-", 2);
			assertEquals(2, capped.items.size());
			assertEquals(Arrays.asList(0, 1), Arrays.asList(capped.items.get(0).rowIndex, capped.items.get(1).rowIndex));
			assertTrue(capped.truncated);
			// Locator display text is formatted as "A-01" on matched cards, not raw "123"
			assertTrue(capped.items.get(0).subtitle.startsWith("A-01"));
			assertFalse(capped.items.get(0).subtitle.contains("123"));
			// Rows in later chunks (>= 100) were never read or preloaded
			verify(gridTab, never()).getValue(intThat(idx -> idx >= 100), any());
		}
	}
}

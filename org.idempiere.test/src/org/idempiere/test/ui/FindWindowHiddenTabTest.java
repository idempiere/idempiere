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
 * - Alan Lescano                                                      *
 **********************************************************************/
package org.idempiere.test.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.adempiere.webui.adwindow.AbstractADWindowContent;
import org.adempiere.webui.component.Checkbox;
import org.adempiere.webui.component.Combobox;
import org.adempiere.webui.component.Listbox;
import org.adempiere.webui.component.ToolBarButton;
import org.adempiere.webui.component.Window;
import org.adempiere.webui.part.MultiTabPart;
import org.adempiere.webui.window.Dialog;
import org.adempiere.webui.window.FindWindow;
import org.compiere.model.GridWindow;
import org.compiere.model.GridWindowVO;
import org.compiere.model.MQuery;
import org.compiere.model.MTab;
import org.compiere.model.MUserQuery;
import org.compiere.util.Env;
import org.idempiere.db.util.SQLFragment;
import org.idempiere.test.AbstractTestCase;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.zkoss.zk.ui.Component;

/**
 * The advanced search must only offer the tabs that the window shows.<br/>
 * https://idempiere.atlassian.net/browse/IDEMPIERE-6796
 */
public class FindWindowHiddenTabTest extends AbstractTestCase {

	private static final int WINDOW_NO = 1;
	private static final int AD_WINDOW_ID_CHARGE = 161;
	private static final int AD_TAB_ID_CHARGE = 237;
	private static final int AD_TAB_ID_CHARGE_ACCT = 331;
	private static final int AD_TAB_ID_CHARGE_TRL = 53210;
	private static final String NEW_CRITERION = "new";

	/** Exposes the protected members needed by the tests, the ZK components are mocked */
	private static class TestFindWindow extends FindWindow {
		private static final long serialVersionUID = 1L;
		private List<String> columns;
		private List<Component> rows;
		private boolean okClicked;
		private int selectedQuery;

		private TestFindWindow() {
			super(0, 0, "", 0, "", (SQLFragment) null, null, 0, 0, null);
		}

		void configure(AbstractADWindowContent panel) {
			m_AD_Tab_ID = AD_TAB_ID_CHARGE;
			m_windowPanel = panel;
			m_query = new MQuery("C_Charge");
			winMain = mock(MultiTabPart.class, RETURNS_DEEP_STUBS);
			when(winMain.getComponent().getSelectedIndex()).thenReturn(1);
			winAdvanced = mock(Window.class);
			btnSave = mock(ToolBarButton.class);
			btnMoreOptions = mock(ToolBarButton.class);
			chkShare = mock(Checkbox.class);
			chkSaveDefault = mock(Checkbox.class);
			fQueryName = mock(Combobox.class);
			when(fQueryName.getSelectedIndex()).thenAnswer(invocation -> selectedQuery);
			doAnswer(invocation -> {
				selectedQuery = invocation.getArgument(0);
				return null;
			}).when(fQueryName).setSelectedIndex(anyInt());
			columns = new ArrayList<>();
			// header and one criterion of a previous query
			rows = new ArrayList<>(List.of(mock(Component.class), mock(Component.class)));
			advancedPanel = mock(Listbox.class);
			doReturn(rows).when(advancedPanel).getChildren();
		}

		@Override
		protected void createFields() {
			columns.add(NEW_CRITERION);
		}

		@Override
		protected void createFields(String[] fields, int row) {
			columns.add(fields[0]);
		}

		@Override
		protected void showAdvanced() {
		}

		@Override
		protected void cmd_ok_Advanced() {
			okClicked = true;
		}

		List<Integer> tabs() {
			initTabs();
			return Arrays.stream(m_tabs).map(MTab::getAD_Tab_ID).toList();
		}

		void select(MUserQuery query) {
			userQueries = new MUserQuery[] {query};
			selectedQuery = 1;
		}
	}

	/** The translation tab is always hidden, showing it depends also on the settings of the tenant */
	private TestFindWindow createFindWindow(boolean showAcct) {
		Env.setContext(Env.getCtx(), Env.SHOW_TRANSLATION, false);
		Env.setContext(Env.getCtx(), Env.SHOW_ACCOUNTING, showAcct);
		GridWindowVO vo = GridWindowVO.create(Env.getCtx(), WINDOW_NO, AD_WINDOW_ID_CHARGE);
		assertNotNull(vo, "Charge window not available for the test role");
		AbstractADWindowContent panel = mock(AbstractADWindowContent.class);
		when(panel.getGridWindow()).thenReturn(new GridWindow(vo));
		TestFindWindow findWindow = mock(TestFindWindow.class, CALLS_REAL_METHODS);
		findWindow.configure(panel);
		return findWindow;
	}

	/** @return query without saving, with a criterion for the charge and a criterion for the tab */
	private MUserQuery createQuery(int AD_Tab_ID) {
		MUserQuery query = new MUserQuery(Env.getCtx(), 0, getTrxName());
		query.setCode(segment("IsActive", "Y", AD_TAB_ID_CHARGE) + "<~>" + segment("Description", "Test", AD_Tab_ID));
		return query;
	}

	private String segment(String columnName, String value, int AD_Tab_ID) {
		return columnName + "<^>=<^>" + value + "<^><^>AND<^><^><^>" + MTab.get(AD_Tab_ID).getAD_Tab_UU();
	}

	@Test
	public void hiddenTranslationTabIsNotListed() {
		assertEquals(List.of(AD_TAB_ID_CHARGE, AD_TAB_ID_CHARGE_ACCT), createFindWindow(true).tabs());
	}

	@Test
	public void hiddenAccountingTabIsNotListed() {
		assertEquals(List.of(AD_TAB_ID_CHARGE), createFindWindow(false).tabs());
	}

	@Test
	public void allTabsAreListedWithoutWindow() {
		TestFindWindow findWindow = mock(TestFindWindow.class, CALLS_REAL_METHODS);
		findWindow.configure(null);
		assertEquals(List.of(AD_TAB_ID_CHARGE, AD_TAB_ID_CHARGE_ACCT, AD_TAB_ID_CHARGE_TRL), findWindow.tabs());
	}

	/** The query must not be applied to the target tab, and the criteria of the previous query must be cleared */
	@Test
	public void savedQueryWithHiddenTabIsRejected() {
		TestFindWindow findWindow = createFindWindow(true);
		findWindow.select(createQuery(AD_TAB_ID_CHARGE_TRL));

		try (MockedStatic<Dialog> dialog = mockStatic(Dialog.class)) {
			findWindow.onSelectedQueryChanged();
			dialog.verify(() -> Dialog.error(anyInt(), eq("AccessTableNoView"), anyString()));
		}
		assertEquals(0, findWindow.selectedQuery, "Selected query");
		assertEquals(1, findWindow.rows.size(), "Only the header must remain");
		assertEquals(List.of(NEW_CRITERION), findWindow.columns);
	}

	/** Used by the toolbar and by the default query when opening the window: no exception and nothing to execute */
	@Test
	public void savedQueryWithHiddenTabIsNotExecuted() {
		TestFindWindow findWindow = createFindWindow(true);
		findWindow.select(createQuery(AD_TAB_ID_CHARGE_TRL));

		try (MockedStatic<Dialog> dialog = mockStatic(Dialog.class)) {
			findWindow.advancedOkClick();
			dialog.verify(() -> Dialog.error(anyInt(), eq("AccessTableNoView"), anyString()));
		}
		assertFalse(findWindow.okClicked, "Query executed");
		assertNull(findWindow.getQuery());
		assertTrue(findWindow.isCancel());
	}

	@Test
	public void savedQueryWithShownTabIsExecuted() {
		TestFindWindow findWindow = createFindWindow(true);
		findWindow.select(createQuery(AD_TAB_ID_CHARGE_ACCT));

		try (MockedStatic<Dialog> dialog = mockStatic(Dialog.class)) {
			findWindow.advancedOkClick();
			dialog.verifyNoInteractions();
		}
		assertTrue(findWindow.okClicked, "Query not executed");
		assertEquals(1, findWindow.selectedQuery, "Selected query");
		assertEquals(List.of("IsActive", "Description"), findWindow.columns);
	}
}

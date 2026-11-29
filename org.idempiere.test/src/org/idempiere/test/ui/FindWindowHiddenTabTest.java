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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.webui.adwindow.AbstractADWindowContent;
import org.adempiere.webui.component.Combobox;
import org.adempiere.webui.component.Listbox;
import org.adempiere.webui.component.Window;
import org.adempiere.webui.part.MultiTabPart;
import org.adempiere.webui.window.FindWindow;
import org.compiere.model.GridWindow;
import org.compiere.model.GridWindowVO;
import org.compiere.model.MTab;
import org.compiere.model.MUserQuery;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.idempiere.db.util.SQLFragment;
import org.idempiere.test.AbstractTestCase;
import org.junit.jupiter.api.Test;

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

	/** Exposes the protected members needed by the tests, the ZK components are mocked */
	private static class TestFindWindow extends FindWindow {
		private static final long serialVersionUID = 1L;
		private List<String> rows;

		private TestFindWindow() {
			super(0, 0, "", 0, "", (SQLFragment) null, null, 0, 0, null);
		}

		void configure(AbstractADWindowContent panel) {
			m_AD_Tab_ID = AD_TAB_ID_CHARGE;
			m_windowPanel = panel;
			fQueryName = mock(Combobox.class);
			winMain = mock(MultiTabPart.class, RETURNS_DEEP_STUBS);
			winAdvanced = mock(Window.class);
			advancedPanel = mock(Listbox.class);
			when(advancedPanel.getChildren()).thenReturn(new ArrayList<>());
			rows = new ArrayList<>();
		}

		@Override
		protected void createFields(String[] fields, int row) {
			rows.add(fields[0]);
		}

		List<Integer> tabs() {
			initTabs();
			return Arrays.stream(m_tabs).map(MTab::getAD_Tab_ID).toList();
		}

		void parse(MUserQuery query) {
			parseUserQuery(query);
		}

		List<String> rows() {
			return rows;
		}

		Combobox queryName() {
			return fQueryName;
		}

		Listbox panel() {
			return advancedPanel;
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

	/** The query must not be applied to the target tab, nor without the criterion of the hidden tab */
	@Test
	public void savedQueryWithHiddenTabIsRejected() {
		TestFindWindow findWindow = createFindWindow(true);
		MUserQuery query = createQuery(AD_TAB_ID_CHARGE_TRL);

		AdempiereException ex = assertThrows(AdempiereException.class, () -> findWindow.parse(query));
		assertTrue(ex.getMessage().startsWith(Msg.getMsg(Env.getCtx(), "AccessTableNoView")), ex.getMessage());
		verify(findWindow.queryName()).setSelectedIndex(0);
		verify(findWindow.panel(), never()).getChildren();
		assertTrue(findWindow.rows().isEmpty(), "Rows created: " + findWindow.rows());
	}

	@Test
	public void savedQueryWithShownTabIsApplied() {
		TestFindWindow findWindow = createFindWindow(true);

		findWindow.parse(createQuery(AD_TAB_ID_CHARGE_ACCT));
		assertEquals(List.of("IsActive", "Description"), findWindow.rows());
		verify(findWindow.queryName(), never()).setSelectedIndex(0);
	}
}

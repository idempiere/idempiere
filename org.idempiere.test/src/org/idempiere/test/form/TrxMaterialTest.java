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
 **********************************************************************/
package org.idempiere.test.form;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;

import org.compiere.apps.IStatusBar;
import org.compiere.apps.form.TrxMaterial;
import org.compiere.model.GridTab;
import org.compiere.model.MRole;
import org.compiere.util.Env;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * Regression test for IDEMPIERE-7283, Material Transactions query limit.
 */
public class TrxMaterialTest extends AbstractTestCase {

	@ParameterizedTest
	@ValueSource(ints = {1, 10})
	void testQueryLimitOnOpeningAndRefresh(int roleLimit) throws Exception {
		TrxMaterial form = new TrxMaterial();
		form.m_WindowNo = 1;
		IStatusBar statusBar = mock(IStatusBar.class);
		MRole role = spy(MRole.getDefault());
		doReturn(roleLimit).when(role).getMaxQueryRecords();

		try (MockedStatic<MRole> mockedRole = mockStatic(MRole.class, Mockito.CALLS_REAL_METHODS)) {
			mockedRole.when(MRole::getDefault).thenReturn(role);
			form.dynInit(statusBar);
			assertNotNull(form.m_mTab);
			int limit = form.m_mTab.getMaxQueryRecords();
			assertTrue(limit > 0 && limit <= roleLimit);
			assertBoundedQuery(form, limit);
			assertEquals(0, form.m_mTab.getRowCount());

			// Refresh without filters, then narrow the search and clear the filter again.
			form.refresh(null, null, null, null, null, null, statusBar);
			assertBoundedQuery(form, limit);
			form.refresh(null, null, DictionaryIDs.M_Product.HOLLY_BUSH.id, null, null, null, statusBar);
			assertBoundedQuery(form, limit);
			form.refresh(null, null, null, null, null, null, statusBar);
			assertBoundedQuery(form, limit);
		} finally {
			if (form.m_mWindow != null)
				form.m_mWindow.dispose();
			Env.clearWinContext(form.m_WindowNo);
		}
	}

	private void assertBoundedQuery(TrxMaterial form, int limit) throws Exception {
		GridTab tab = form.m_mTab;
		tab.getTableModel().waitLoading(10000);
		String sql = Env.getContext(Env.getCtx(), form.m_WindowNo, tab.getTabNo(), GridTab.CTX_SQL);
		// The database may return one extra row so GridTable can detect overflow.
		assertTrue(sql.endsWith("FETCH FIRST " + (limit + 1) + " ROWS ONLY"), sql);
		assertTrue(tab.getRowCount() <= limit, "The grid must not load more than " + limit + " rows");
	}
}

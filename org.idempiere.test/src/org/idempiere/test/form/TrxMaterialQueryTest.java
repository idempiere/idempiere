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

import static org.compiere.model.SystemIDs.WINDOW_MATERIALTRANSACTIONS_INDIRECTUSER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Properties;

import org.compiere.apps.IStatusBar;
import org.compiere.apps.form.TrxMaterial;
import org.compiere.db.AdempiereDatabase;
import org.compiere.model.GridTab;
import org.compiere.model.GridWindow;
import org.compiere.model.GridWindowVO;
import org.compiere.model.MQuery;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

/**
 * Regression test of the form's query contract without database access.
 */
public class TrxMaterialQueryTest {

	@ParameterizedTest
	@ValueSource(ints = {0, 1, 10})
	void testOpeningAndRefreshUseConfiguredLimit(int limit) {
		Properties ctx = new Properties();
		GridTab tab = mock(GridTab.class);
		when(tab.getMaxQueryRecords()).thenReturn(limit);
		doCallRealMethod().when(tab).query(false);
		AdempiereDatabase database = mock(AdempiereDatabase.class);
		when(database.quoteColumnName(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
		GridWindowVO windowVO = mock(GridWindowVO.class);
		IStatusBar statusBar = mock(IStatusBar.class);

		try (MockedStatic<Env> env = mockStatic(Env.class);
				MockedStatic<Msg> msg = mockStatic(Msg.class);
				MockedStatic<DB> db = mockStatic(DB.class);
				MockedConstruction<GridWindow> windows = mockConstruction(GridWindow.class,
						(window, context) -> when(window.getTab(0)).thenReturn(tab))) {
			db.when(DB::getDatabase).thenReturn(database);
			env.when(Env::getCtx).thenReturn(ctx);
			env.when(() -> Env.getAD_Client_ID(ctx)).thenReturn(DictionaryIDs.AD_Client.GARDEN_WORLD.id);
			env.when(() -> Env.getMWindowVO(1, WINDOW_MATERIALTRANSACTIONS_INDIRECTUSER, 0)).thenReturn(windowVO);
			msg.when(() -> Msg.getMsg(ctx, "StartSearch")).thenReturn("StartSearch");

			TrxMaterial form = new TrxMaterial();
			form.m_WindowNo = 1;
			form.dynInit(statusBar);
			form.refresh(null, null, null, null, null, null, statusBar);
			form.refresh(null, null, null, "V+", null, null, statusBar);

			verify(tab, times(3)).query(false, 0, limit);
			ArgumentCaptor<MQuery> queries = ArgumentCaptor.forClass(MQuery.class);
			verify(tab, times(3)).setQuery(queries.capture());
			assertEquals(List.of(DictionaryIDs.AD_Client.GARDEN_WORLD.id), queries.getAllValues().get(1).getSQLFilter(true).parameters());
			var filtered = queries.getAllValues().get(2).getSQLFilter(true);
			assertTrue(filtered.sqlClause().contains("AD_Client_ID=? AND MovementType=?"));
			assertEquals(List.of(DictionaryIDs.AD_Client.GARDEN_WORLD.id, "V+"), filtered.parameters());
		}
	}
}

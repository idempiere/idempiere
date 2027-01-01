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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicReference;

import org.adempiere.webui.component.FlexHlayout;
import org.adempiere.webui.editor.WEditor;
import org.adempiere.webui.panel.StatusBarPanel;
import org.adempiere.webui.window.Dialog;
import org.adempiere.webui.window.WAccountDialog;
import org.compiere.model.DataStatusEvent;
import org.compiere.model.DataStatusListener;
import org.compiere.model.GridTab;
import org.compiere.model.GridTable;
import org.compiere.model.MQuery;
import org.compiere.model.MSysConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Desktop;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;

/** Query limits and background notifications in the account combination dialog. */
public class WAccountDialogTest {

	private WAccountDialog dialog(GridTab tab) throws Exception {
		WAccountDialog dialog = mock(WAccountDialog.class, CALLS_REAL_METHODS);
		setField(dialog, "m_mTab", tab);
		return dialog;
	}

	private void setField(WAccountDialog dialog, String name, Object value) throws Exception {
		var field = WAccountDialog.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(dialog, value);
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 1, 10})
	void testEffectiveLimit(int limit) throws Exception {
		GridTab tab = mock(GridTab.class);
		when(tab.getMaxQueryRecords()).thenReturn(limit);
		var query = WAccountDialog.class.getDeclaredMethod("queryAccounts");
		query.setAccessible(true);
		query.invoke(dialog(tab));
		verify(tab).query(false, 0, limit);
	}

	@Test
	void testRefreshAndImplicitSearchAfterSave() throws Exception {
		GridTab tab = mock(GridTab.class);
		GridTable table = mock(GridTable.class);
		when(tab.getTableModel()).thenReturn(table);
		when(tab.getMaxQueryRecords()).thenReturn(10);
		WAccountDialog dialog = dialog(tab);
		doReturn(mock(Desktop.class)).when(dialog).getDesktop();
		WEditor combination = mock(WEditor.class);
		when(combination.getValue()).thenReturn("abc");
		setField(dialog, "f_Combination", combination);
		setField(dialog, "statusBar", mock(StatusBarPanel.class));
		setField(dialog, "northPanel", mock(FlexHlayout.class));
		MQuery schema = new MQuery();
		schema.addRestriction("C_AcctSchema_ID", MQuery.EQUAL, 1);
		setField(dialog, "m_query", schema);

		Component refresh = mock(Component.class);
		when(refresh.getId()).thenReturn("Refresh");
		try (var config = mockStatic(MSysConfig.class)) {
			dialog.onEvent(new Event("onClick", refresh));
			var find = WAccountDialog.class.getDeclaredMethod("action_Find", boolean.class);
			find.setAccessible(true);
			find.invoke(dialog, false);
		}
		var queries = ArgumentCaptor.forClass(MQuery.class);
		verify(tab, times(2)).setQuery(queries.capture());
		MQuery search = queries.getAllValues().get(0);
		assertEquals(2, search.getRestrictionCount());
		assertEquals("UPPER(Combination)", search.getColumnName(1));
		assertEquals(MQuery.LIKE, search.getOperator(1));
		assertEquals("ABC%", search.getCode(1));
		MQuery afterSave = queries.getValue();
		assertEquals(1, afterSave.getRestrictionCount(), "Save omits the combination filter");
		for (MQuery query : queries.getAllValues()) {
			assertEquals("C_AcctSchema_ID", query.getColumnName(0));
			assertEquals(schema.getCode(0), query.getCode(0));
		}
		verify(tab, times(2)).query(false, 0, 10);
		verify(tab, never()).query(anyBoolean());
		var listener = ArgumentCaptor.forClass(DataStatusListener.class);
		verify(table).addDataStatusListener(listener.capture());
		verify(table).removeDataStatusListener(listener.getValue());
	}

	@ParameterizedTest
	@ValueSource(strings = {"current", "replaced", "closed"})
	void testDeferredWarning(String scenario) throws Exception {
		GridTab tab = mock(GridTab.class);
		GridTable table = mock(GridTable.class);
		when(tab.getTableModel()).thenReturn(table);
		MQuery query = new MQuery();
		when(tab.getQuery()).thenReturn(query);
		WAccountDialog dialog = dialog(tab);
		Desktop desktop = mock(Desktop.class);
		when(desktop.isAlive()).thenReturn(true);
		doReturn(desktop).when(dialog).getDesktop();
		AtomicReference<EventListener<Event>> queued = new AtomicReference<>();
		try (var executions = mockStatic(Executions.class); var dialogs = mockStatic(Dialog.class)) {
			executions.when(() -> Executions.schedule(eq(desktop), any(), any())).thenAnswer(call -> {
				queued.set(call.getArgument(1));
				return null;
			});
			var register = WAccountDialog.class.getDeclaredMethod("listenForQueryLimit", MQuery.class);
			register.setAccessible(true);
			register.invoke(dialog, query);
			var listener = ArgumentCaptor.forClass(DataStatusListener.class);
			verify(table).addDataStatusListener(listener.capture());
			DataStatusEvent event = new DataStatusEvent(table, 10, false, false, false);
			listener.getValue().dataStatusChanged(event);
			assertNull(queued.get(), "Ordinary status events must not schedule warnings");
			event.setInfo(GridTable.FIND_OVER_MAX_ERROR_MESSAGE, " > 10", false, true);
			listener.getValue().dataStatusChanged(event);
			verify(table).removeDataStatusListener(listener.getValue());
			assertNotNull(queued.get());
			if ("replaced".equals(scenario))
				when(tab.getQuery()).thenReturn(new MQuery());
			if ("closed".equals(scenario))
				doReturn(null).when(dialog).getDesktop();
			queued.get().onEvent(new Event("onAccountQueryLimit"));
			dialogs.verify(() -> Dialog.warn(0, GridTable.FIND_OVER_MAX_ERROR_MESSAGE, " > 10", null),
					times("current".equals(scenario) ? 1 : 0));
			verify(tab, never()).query(anyBoolean());
			verify(tab, never()).query(anyBoolean(), anyInt(), anyInt());
		}
	}
}

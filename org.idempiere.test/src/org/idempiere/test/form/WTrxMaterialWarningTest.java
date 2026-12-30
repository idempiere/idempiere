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

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicReference;

import org.adempiere.webui.apps.form.WTrxMaterial;
import org.adempiere.webui.desktop.IDesktop;
import org.adempiere.webui.panel.ADForm;
import org.adempiere.webui.session.SessionManager;
import org.adempiere.webui.window.Dialog;
import org.compiere.model.DataStatusEvent;
import org.compiere.model.DataStatusListener;
import org.compiere.model.GridTab;
import org.compiere.model.GridTable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.zkoss.zk.ui.Desktop;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;

/**
 * Regression tests for deferred Material Transactions query limit warnings.
 */
public class WTrxMaterialWarningTest {

	@ParameterizedTest
	@ValueSource(strings = {"current", "stale-before-schedule", "stale-after-schedule", "disposed"})
	void testDeferredWarning(String scenario) throws Exception {
		GridTable table = mock(GridTable.class);
		GridTab tab = mock(GridTab.class);
		when(tab.getTableModel()).thenReturn(table);
		Desktop desktop = mock(Desktop.class);
		when(desktop.isAlive()).thenReturn(true);
		ADForm ui = mock(ADForm.class);
		when(ui.getDesktop()).thenReturn(desktop);
		WTrxMaterial form = mock(WTrxMaterial.class, CALLS_REAL_METHODS);
		doReturn(ui).when(form).getForm();
		form.m_mTab = tab;
		form.m_WindowNo = 1;
		DataStatusEvent warning = new DataStatusEvent(table, 10, false, false, false);
		warning.setInfo(GridTable.FIND_OVER_MAX_ERROR_MESSAGE, " > 10", false, true);
		when(table.isCurrentQuery(warning)).thenReturn(!scenario.equals("stale-before-schedule"));
		AtomicReference<EventListener<Event>> queued = new AtomicReference<>();

		try (MockedStatic<Executions> executions = mockStatic(Executions.class);
				MockedStatic<Dialog> dialog = mockStatic(Dialog.class);
				MockedStatic<SessionManager> session = mockStatic(SessionManager.class)) {
			session.when(SessionManager::getAppDesktop).thenReturn(mock(IDesktop.class));
			executions.when(() -> Executions.schedule(eq(desktop), any(), any())).thenAnswer(invocation -> {
				queued.set(invocation.getArgument(1));
				return null;
			});

			var register = WTrxMaterial.class.getDeclaredMethod("registerQueryLimitListener", GridTable.class, Desktop.class);
			register.setAccessible(true);
			register.invoke(form, table, desktop);
			ArgumentCaptor<DataStatusListener> listener = ArgumentCaptor.forClass(DataStatusListener.class);
			verify(table).addDataStatusListener(listener.capture());
			listener.getValue().dataStatusChanged(warning);

			if (scenario.equals("stale-before-schedule")) {
				assertNull(queued.get());
			} else {
				assertNotNull(queued.get());
				if (scenario.equals("stale-after-schedule"))
					when(table.isCurrentQuery(warning)).thenReturn(false);
				if (scenario.equals("disposed")) {
					form.dispose();
					verify(table).removeDataStatusListener(listener.getValue());
				}
				queued.get().onEvent(new Event("onMaterialQueryLimit"));
			}
			dialog.verify(() -> Dialog.warn(1, GridTable.FIND_OVER_MAX_ERROR_MESSAGE, " > 10", null),
					times(scenario.equals("current") ? 1 : 0));
		}
	}
}

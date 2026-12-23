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
package org.idempiere.test.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import java.lang.reflect.Field;

import org.adempiere.webui.ClientInfo;
import org.adempiere.webui.IWebClient;
import org.adempiere.webui.component.BPartnerLocationbox;
import org.adempiere.webui.component.Button;
import org.adempiere.webui.component.Combobox;
import org.adempiere.webui.component.ConfirmPanel;
import org.adempiere.webui.component.Listbox;
import org.adempiere.webui.component.Textbox;
import org.adempiere.webui.desktop.IDesktop;
import org.adempiere.webui.editor.WBPartnerLocationEditor;
import org.adempiere.webui.editor.WEditor;
import org.adempiere.webui.editor.WTableDirEditor;
import org.adempiere.webui.factory.DefaultEditorFactory;
import org.adempiere.webui.session.SessionManager;
import org.adempiere.webui.window.WAutoCompleterCity;
import org.adempiere.webui.window.WLocationDialog;
import org.compiere.model.GridField;
import org.compiere.model.GridTab;
import org.compiere.model.GridWindow;
import org.compiere.model.GridWindowVO;
import org.compiere.model.MBPartnerLocation;
import org.compiere.model.MLocation;
import org.compiere.model.MOrder;
import org.compiere.model.MTable;
import org.compiere.util.Env;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.mockito.MockedStatic;
import org.zkoss.zk.ui.WebApps;

/**
 * Unit tests for {@link WBPartnerLocationEditor}, {@link BPartnerLocationbox},
 * and read-only mode of {@link WLocationDialog}.
 */
@Isolated
public class WBPartnerLocationEditorTest extends AbstractTestCase {

	private MockedStatic<WebApps> webAppsMock;
	private MockedStatic<SessionManager> sessionManagerMock;
	private DefaultEditorFactory factory;

	@BeforeEach
	public void setUpMocks() {
		webAppsMock = ZkWebAppMock.install();
		sessionManagerMock = mockStatic(SessionManager.class);
		sessionManagerMock.when(SessionManager::getAppDesktop).thenReturn(mock(IDesktop.class));
		IWebClient webClient = mock(IWebClient.class);
		org.mockito.Mockito.when(webClient.getClientInfo()).thenReturn(new ClientInfo());
		sessionManagerMock.when(SessionManager::getSessionApplication).thenReturn(webClient);
		factory = new DefaultEditorFactory();
	}

	@AfterEach
	public void tearDownMocks() {
		if (sessionManagerMock != null)
			sessionManagerMock.close();
		if (webAppsMock != null)
			webAppsMock.close();
	}

	private GridTab loadSalesOrderTab() {
		int windowId = MTable.get(Env.getCtx(), MOrder.Table_Name).getAD_Window_ID();
		assertTrue(windowId > 0, "Sales Order AD_Window_ID should exist");
		GridWindowVO windowVO = GridWindowVO.create(Env.getCtx(), 1, windowId);
		assertNotNull(windowVO, "Sales Order GridWindowVO should load");
		GridWindow gridWindow = new GridWindow(windowVO, true);
		gridWindow.initTab(0);
		return gridWindow.getTab(0);
	}

	@Test
	public void testDefaultEditorFactoryReturnsBPartnerLocationEditorInWindowTab() {
		GridTab orderTab = loadSalesOrderTab();
		GridField bpLocField = orderTab.getField(MOrder.COLUMNNAME_C_BPartner_Location_ID);
		GridField billLocField = orderTab.getField(MOrder.COLUMNNAME_Bill_Location_ID);
		GridField warehouseField = orderTab.getField(MOrder.COLUMNNAME_M_Warehouse_ID);

		assertNotNull(bpLocField);
		assertNotNull(billLocField);
		assertNotNull(warehouseField);

		// Form view and grid view inside a window tab
		assertInstanceOf(WBPartnerLocationEditor.class, factory.getEditor(orderTab, bpLocField, false));
		assertInstanceOf(WBPartnerLocationEditor.class, factory.getEditor(orderTab, bpLocField, true));
		assertInstanceOf(WBPartnerLocationEditor.class, factory.getEditor(orderTab, billLocField, false));
		assertInstanceOf(WBPartnerLocationEditor.class, factory.getEditor(orderTab, billLocField, true));

		// Outside a window tab (gridTab == null)
		assertInstanceOf(WTableDirEditor.class, factory.getEditor(null, bpLocField, false));

		// Non-BPartner-Location TableDir field
		assertInstanceOf(WTableDirEditor.class, factory.getEditor(orderTab, warehouseField, false));
	}

	@Test
	public void testButtonVisibilityAndAddressTooltipLifecycle() {
		GridTab orderTab = loadSalesOrderTab();
		GridField bpLocField = orderTab.getField(MOrder.COLUMNNAME_C_BPartner_Location_ID);
		assertNotNull(bpLocField);

		WBPartnerLocationEditor editor = (WBPartnerLocationEditor) factory.getEditor(orderTab, bpLocField, false);
		BPartnerLocationbox box = editor.getComponent();

		// Empty state: button hidden/detached, tooltip falls back to AD Description
		editor.setValue(null);
		assertFalse(box.isButtonVisible(), "Location button should be hidden when value is empty");
		assertEquals(editor.getDescription(), box.getCombobox().getTooltiptext());
		assertEquals(editor.getDescription(), box.getButton().getTooltiptext());

		// Populated state: button visible/attached, tooltip shows formatted multi-line address + country
		int bplId = DictionaryIDs.C_BPartner_Location.C_AND_W_STAMFORD.id;
		MBPartnerLocation bpl = new MBPartnerLocation(Env.getCtx(), bplId, getTrxName());
		assertTrue(bpl.getC_BPartner_Location_ID() > 0);
		MLocation loc = MLocation.get(Env.getCtx(), bpl.getC_Location_ID(), getTrxName());
		assertNotNull(loc);

		// setReadWrite(false) keeps button visible & enabled when a value is selected
		editor.setReadWrite(false);
		editor.setValue(Integer.valueOf(bplId));
		assertFalse(box.getCombobox().isEnabled(), "Combobox should be disabled when read-only");
		assertTrue(box.isButtonVisible(), "Location button should remain visible when read-only with a selection");
		assertTrue(box.getButton().isEnabled(), "Location button should remain clickable when read-only with a selection");

		String comboTooltip = box.getCombobox().getTooltiptext();
		String btnTooltip = box.getButton().getTooltiptext();
		assertEquals(comboTooltip, btnTooltip, "Combobox and button should share the same formatted address tooltip");
		assertNotNull(comboTooltip);
		assertTrue(comboTooltip.contains("\n"), "Formatted address tooltip should be multi-line: " + comboTooltip);
		String expectedCountry = loc.getCountry(false, Env.getAD_Language(Env.getCtx()));
		assertTrue(comboTooltip.contains(expectedCountry),
				"Tooltip should include country '" + expectedCountry + "': " + comboTooltip);
		if (loc.getCity() != null && !loc.getCity().isEmpty()) {
			assertTrue(comboTooltip.contains(loc.getCity()),
					"Tooltip should include city '" + loc.getCity() + "': " + comboTooltip);
		}

		// Clearing back to null hides the button and restores AD Description
		editor.setValue(null);
		assertFalse(box.isButtonVisible(), "Location button should hide when value is cleared");
		assertEquals(editor.getDescription(), box.getCombobox().getTooltiptext());
	}

	@Test
	public void testIsComponentOfEditor() {
		GridTab orderTab = loadSalesOrderTab();
		GridField bpLocField = orderTab.getField(MOrder.COLUMNNAME_C_BPartner_Location_ID);
		WEditor editor = factory.getEditor(orderTab, bpLocField, false);
		assertInstanceOf(WBPartnerLocationEditor.class, editor);

		BPartnerLocationbox box = ((WBPartnerLocationEditor) editor).getComponent();
		assertTrue(editor.isComponentOfEditor(box));
		assertTrue(editor.isComponentOfEditor(box.getCombobox()));
		assertTrue(editor.isComponentOfEditor(box.getButton()));
		assertFalse(editor.isComponentOfEditor(new Button()));
	}

	@Test
	public void testLocationDialogReadOnlyMode() throws Exception {
		MLocation location = new MLocation(Env.getCtx(), DictionaryIDs.C_Location.ORG_WH_HQ.id, getTrxName());
		assertTrue(location.getC_Location_ID() > 0);

		WLocationDialog roDialog = new WLocationDialog("Location", location, null, true);
		assertTrue(roDialog.isReadOnly());

		assertTrue(getField(roDialog, "txtAddress1", Textbox.class).isReadonly());
		assertTrue(getField(roDialog, "txtAddress2", Textbox.class).isReadonly());
		assertTrue(getField(roDialog, "txtAddress3", Textbox.class).isReadonly());
		assertTrue(getField(roDialog, "txtAddress4", Textbox.class).isReadonly());
		assertTrue(getField(roDialog, "txtAddress5", Textbox.class).isReadonly());
		assertTrue(getField(roDialog, "txtComments", Textbox.class).isReadonly());
		assertTrue(getField(roDialog, "txtPostal", Textbox.class).isReadonly());
		assertTrue(getField(roDialog, "txtPostalAdd", Textbox.class).isReadonly());

		WAutoCompleterCity roCity = getField(roDialog, "txtCity", WAutoCompleterCity.class);
		assertTrue(roCity.isReadonly());
		assertFalse(roCity.isButtonVisible());

		assertTrue(getField(roDialog, "lstCountry", Listbox.class).isDisabled());
		assertTrue(getField(roDialog, "lstRegion", Listbox.class).isDisabled());
		assertTrue(getField(roDialog, "lstAddressValidation", Listbox.class).isDisabled());

		ConfirmPanel roConfirm = getField(roDialog, "confirmPanel", ConfirmPanel.class);
		assertFalse(roConfirm.getOKButton().isVisible(), "OK button must be hidden in read-only mode");
		assertTrue(roConfirm.getButton(ConfirmPanel.A_CANCEL).isVisible(), "Cancel button must stay visible");

		assertFalse(getField(roDialog, "btnOnline", Button.class).isVisible(), "Validate Address button must be hidden");
		assertFalse(getField(roDialog, "toLink", Button.class).isDisabled(), "Map button must remain enabled");
		assertFalse(getField(roDialog, "toRoute", Button.class).isDisabled(), "Route button must remain enabled");

		// Editable mode
		WLocationDialog rwDialog = new WLocationDialog("Location", location, null, false);
		assertFalse(rwDialog.isReadOnly());
		assertFalse(getField(rwDialog, "txtAddress1", Textbox.class).isReadonly());
		assertFalse(getField(rwDialog, "lstCountry", Listbox.class).isDisabled());
		ConfirmPanel rwConfirm = getField(rwDialog, "confirmPanel", ConfirmPanel.class);
		assertTrue(rwConfirm.getOKButton().isVisible(), "OK button must be visible in editable mode");
	}

	@Test
	public void testSharedLookupRefreshUpdatesSiblingTooltip() {
		GridTab orderTab = loadSalesOrderTab();
		GridField bpLocField = orderTab.getField(MOrder.COLUMNNAME_C_BPartner_Location_ID);
		assertNotNull(bpLocField);

		WBPartnerLocationEditor editorA = (WBPartnerLocationEditor) factory.getEditor(orderTab, bpLocField, false);
		WBPartnerLocationEditor editorB = (WBPartnerLocationEditor) factory.getEditor(orderTab, bpLocField, true);

		int bplId = DictionaryIDs.C_BPartner_Location.C_AND_W_STAMFORD.id;
		editorA.setReadWrite(true);
		editorB.setReadWrite(false);
		editorB.setValue(Integer.valueOf(bplId));

		String expectedTooltip = editorB.getComponent().getCombobox().getTooltiptext();
		assertNotNull(expectedTooltip);
		assertTrue(expectedTooltip.contains("\n"), "Expected multi-line tooltip: " + expectedTooltip);

		// Simulate a stale tooltip on editorB; calling setValue with the same ID hits the cache guard
		editorB.getComponent().setToolTipText("stale address");
		editorB.setValue(Integer.valueOf(bplId));
		assertEquals("stale address", editorB.getComponent().getCombobox().getTooltiptext(),
				"Cache guard should skip tooltip rebuild when ID is unchanged");

		// Refreshing editorA triggers contentsChanged() on the shared lookup, rebuilding editorB's tooltip
		editorA.actionRefresh();
		assertEquals(expectedTooltip, editorB.getComponent().getCombobox().getTooltiptext(),
				"Sibling editor combobox tooltip should rebuild on shared lookup contentsChanged");
		assertEquals(expectedTooltip, editorB.getComponent().getButton().getTooltiptext(),
				"Sibling editor button tooltip should rebuild on shared lookup contentsChanged");
	}

	@Test
	public void testWTableDirEditorBackwardCompatibility() {
		GridTab orderTab = loadSalesOrderTab();
		GridField warehouseField = orderTab.getField(MOrder.COLUMNNAME_M_Warehouse_ID);
		WEditor editor = factory.getEditor(orderTab, warehouseField, false);
		assertInstanceOf(WTableDirEditor.class, editor);
		Combobox comp = ((WTableDirEditor) editor).getComponent();
		assertNotNull(comp);
	}

	private <T> T getField(Object target, String fieldName, Class<T> type) throws Exception {
		Field field = target.getClass().getDeclaredField(fieldName);
		field.setAccessible(true);
		return type.cast(field.get(target));
	}
}

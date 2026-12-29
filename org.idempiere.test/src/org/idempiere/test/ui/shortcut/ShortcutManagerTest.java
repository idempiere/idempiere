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
package org.idempiere.test.ui.shortcut;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;

import org.adempiere.webui.shortcut.ShortcutManager;
import org.adempiere.webui.shortcut.ShortcutManager.EditScope;
import org.adempiere.webui.shortcut.ShortcutRegistry;
import org.compiere.model.I_AD_UserPreference;
import org.compiere.model.MUserPreference;
import org.compiere.util.Env;
import org.idempiere.test.AbstractTestCase;
import org.junit.jupiter.api.Test;

/**
 * Integration tests for {@link ShortcutManager} JSON serialization and {@link MUserPreference#COLUMNNAME_ShortcutKeys}.
 */
public class ShortcutManagerTest extends AbstractTestCase {

	@Test
	public void testOverridesJsonRoundTrip() {
		Map<String, String> overrides = new LinkedHashMap<>();
		overrides.put(ShortcutRegistry.WINDOW_TOOLBAR_SAVE, "ctrl+s");
		overrides.put(ShortcutRegistry.DESKTOP_GLOBAL_SEARCH, "meta+k");
		overrides.put(ShortcutRegistry.WINDOW_TOOLBAR_PRINT, ""); // explicit unbind

		String json = ShortcutManager.toOverridesJson(overrides);
		Map<String, String> parsed = ShortcutManager.parseOverridesJson(json);
		assertEquals("ctrl+s", parsed.get(ShortcutRegistry.WINDOW_TOOLBAR_SAVE));
		assertEquals("meta+k", parsed.get(ShortcutRegistry.DESKTOP_GLOBAL_SEARCH));
		assertTrue(parsed.containsKey(ShortcutRegistry.WINDOW_TOOLBAR_PRINT));
		assertEquals("", parsed.get(ShortcutRegistry.WINDOW_TOOLBAR_PRINT));
	}

	@Test
	public void testInvalidJsonEntriesAreIgnored() {
		String json = "{\"window.toolbar.save\":\"CTRL+S\",\"bad.action\":\"alt+f99\"}";
		Map<String, String> parsed = ShortcutManager.parseOverridesJson(json);
		assertEquals("ctrl+s", parsed.get("window.toolbar.save"));
		assertTrue(!parsed.containsKey("bad.action"));
	}

	@Test
	public void testUserPreferenceShortcutKeysExcludedFromContext() {
		MUserPreference pref = MUserPreference.getUserPreference(getAD_User_ID(), getAD_Client_ID(), getTrxName());
		pref.setShortcutKeys("{\"window.toolbar.save\":\"ctrl+s\"}");
		pref.saveEx();

		assertEquals("{\"window.toolbar.save\":\"ctrl+s\"}", pref.getShortcutKeys());
		assertEquals("", Env.getContext(Env.getCtx(), I_AD_UserPreference.COLUMNNAME_ShortcutKeys));
		assertEquals("", Env.getContext(Env.getCtx(), "P|" + I_AD_UserPreference.COLUMNNAME_ShortcutKeys));
	}

	@Test
	public void testEditScopesAndBaseBindings() {
		ShortcutManager sm = new ShortcutManager(null);
		assertTrue(sm.getEditableScopes().contains(EditScope.USER));
		assertEquals("alt+s", sm.getBuiltInDefaults().get(ShortcutRegistry.WINDOW_TOOLBAR_SAVE));
		assertEquals("alt+s", sm.getBaseBindingsForScope(EditScope.SYSTEM).get(ShortcutRegistry.WINDOW_TOOLBAR_SAVE));
		assertEquals(sm.getBaseBindingsForScope(EditScope.USER).get(ShortcutRegistry.WINDOW_TOOLBAR_SAVE),
				sm.previewEffectiveBindings(EditScope.USER, Map.of()).get(ShortcutRegistry.WINDOW_TOOLBAR_SAVE));
		// GardenWorld test session cannot edit Client 0 system defaults
		assertTrue(!sm.canEditSystemDefaults());
		assertThrows(SecurityException.class, () -> sm.saveOverrides(EditScope.SYSTEM, Map.of(ShortcutRegistry.WINDOW_TOOLBAR_SAVE, "ctrl+s")));
	}
}

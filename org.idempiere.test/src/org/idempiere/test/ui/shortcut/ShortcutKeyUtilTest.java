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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.adempiere.webui.shortcut.ShortcutAction;
import org.adempiere.webui.shortcut.ShortcutKeyUtil;
import org.adempiere.webui.shortcut.ShortcutRegistry;
import org.adempiere.webui.shortcut.ShortcutScope;
import org.junit.jupiter.api.Test;
import org.zkforge.keylistener.Keylistener;
import org.zkoss.zk.ui.WrongValueException;

/**
 * Unit tests for {@link ShortcutKeyUtil} and upgraded {@link Keylistener} parsing.
 */
public class ShortcutKeyUtilTest {

	@Test
	public void testNormalize() {
		assertEquals("", ShortcutKeyUtil.normalize(null));
		assertEquals("", ShortcutKeyUtil.normalize("   "));
		assertEquals("alt+s", ShortcutKeyUtil.normalize("Alt+S"));
		assertEquals("ctrl+alt+shift+meta+k", ShortcutKeyUtil.normalize("Command+Shift+Option+Control+K"));
		assertEquals("alt+shift+n", ShortcutKeyUtil.normalize("Shift+Alt+N"));
		assertEquals("alt+up", ShortcutKeyUtil.normalize("Alt+ArrowUp"));
		assertEquals("alt+pgdn", ShortcutKeyUtil.normalize("Alt+PageDown"));
		assertEquals("ctrl+f2", ShortcutKeyUtil.normalize("Ctrl+F2"));
		assertEquals("ctrl++", ShortcutKeyUtil.normalize("Ctrl++"));
		assertEquals("alt+/", ShortcutKeyUtil.normalize("Alt+/"));

		assertThrows(IllegalArgumentException.class, () -> ShortcutKeyUtil.normalize("Ctrl+Alt"));
		assertThrows(IllegalArgumentException.class, () -> ShortcutKeyUtil.normalize("Alt+F13"));
		assertThrows(IllegalArgumentException.class, () -> ShortcutKeyUtil.normalize("Alt+UnknownKey"));
		assertThrows(IllegalArgumentException.class, () -> ShortcutKeyUtil.normalize("Alt+a+b"));
	}

	@Test
	public void testFormatForDisplay() {
		assertEquals("", ShortcutKeyUtil.formatForDisplay("", false));
		assertEquals("", ShortcutKeyUtil.formatForDisplay("", true));
		assertEquals("Alt+S", ShortcutKeyUtil.formatForDisplay("alt+s", false));
		assertEquals("Alt+Shift+N", ShortcutKeyUtil.formatForDisplay("alt+shift+n", false));
		assertEquals("Ctrl+F2", ShortcutKeyUtil.formatForDisplay("ctrl+f2", false));
		assertEquals("Alt+PgDn", ShortcutKeyUtil.formatForDisplay("alt+pgdn", false));

		assertEquals("\u2325S", ShortcutKeyUtil.formatForDisplay("alt+s", true));
		assertEquals("\u2325\u21e7N", ShortcutKeyUtil.formatForDisplay("alt+shift+n", true));
		assertEquals("\u2318K", ShortcutKeyUtil.formatForDisplay("meta+k", true));
		assertEquals("\u2303\u2325\u2190", ShortcutKeyUtil.formatForDisplay("ctrl+alt+left", true));
	}

	@Test
	public void testConflictDetectionAndGlobalShadow() {
		ShortcutAction globalMenu = ShortcutAction.builder("desktop.menu", ShortcutScope.GLOBAL).defaultBinding("alt+m").build();
		ShortcutAction winSave = ShortcutAction.builder("window.toolbar.save", ShortcutScope.WINDOW).defaultBinding("alt+s").build();
		ShortcutAction detailSave = ShortcutAction.builder("window.detail.save", ShortcutScope.WINDOW).defaultBinding("alt+shift+s").build();
		ShortcutAction qgSave = ShortcutAction.builder("quickgrid.save", ShortcutScope.QUICKGRID).defaultBinding("alt+s").build();
		List<ShortcutAction> actions = List.of(globalMenu, winSave, detailSave, qgSave);

		// Default: WINDOW and QUICKGRID sharing alt+s is allowed (different scopes)
		Map<String, String> okBindings = new LinkedHashMap<>();
		okBindings.put("desktop.menu", "alt+m");
		okBindings.put("window.toolbar.save", "alt+s");
		okBindings.put("window.detail.save", "alt+shift+s");
		okBindings.put("quickgrid.save", "alt+s");
		assertTrue(ShortcutKeyUtil.findSameScopeConflicts(okBindings, actions).isEmpty());
		assertTrue(ShortcutKeyUtil.findGlobalShadowWarnings(okBindings, actions).isEmpty());

		// Duplicate inside shared WINDOW scope (toolbar + detail pane) is blocked
		Map<String, String> conflictBindings = new LinkedHashMap<>(okBindings);
		conflictBindings.put("window.detail.save", "alt+s");
		Map<String, List<String>> conflicts = ShortcutKeyUtil.findSameScopeConflicts(conflictBindings, actions);
		assertTrue(conflicts.containsKey("window.toolbar.save"));
		assertTrue(conflicts.containsKey("window.detail.save"));

		// Shadowing GLOBAL emits warning
		Map<String, String> shadowBindings = new LinkedHashMap<>(okBindings);
		shadowBindings.put("window.toolbar.save", "alt+m");
		Map<String, String> shadows = ShortcutKeyUtil.findGlobalShadowWarnings(shadowBindings, actions);
		assertEquals("desktop.menu", shadows.get("window.toolbar.save"));

		// Binding a customizable action to a fixed structural key in the same scope is blocked
		ShortcutAction winEnter = ShortcutAction.builder(ShortcutRegistry.WINDOW_ENTER, ShortcutScope.WINDOW)
				.defaultBinding("enter").customizable(false).build();
		List<ShortcutAction> withFixed = List.of(winSave, winEnter);
		Map<String, String> fixedConflictBindings = new LinkedHashMap<>();
		fixedConflictBindings.put("window.toolbar.save", "enter");
		fixedConflictBindings.put(ShortcutRegistry.WINDOW_ENTER, "enter");
		Map<String, List<String>> fixedConflicts = ShortcutKeyUtil.findSameScopeConflicts(fixedConflictBindings, withFixed);
		assertTrue(fixedConflicts.containsKey("window.toolbar.save"));
		assertTrue(fixedConflicts.containsKey(ShortcutRegistry.WINDOW_ENTER));
	}

	@Test
	public void testBrowserReserved() {
		assertTrue(ShortcutKeyUtil.isBrowserReserved("ctrl+w", false));
		assertTrue(ShortcutKeyUtil.isBrowserReserved("ctrl+t", false));
		assertTrue(ShortcutKeyUtil.isBrowserReserved("ctrl+shift+n", false));
		assertTrue(ShortcutKeyUtil.isBrowserReserved("ctrl+shift+t", false));
		assertFalse(ShortcutKeyUtil.isBrowserReserved("alt+s", false));
		assertFalse(ShortcutKeyUtil.isBrowserReserved("meta+w", false));
		assertTrue(ShortcutKeyUtil.isBrowserReserved("meta+w", true));
		assertTrue(ShortcutKeyUtil.isBrowserReserved("meta+q", true));
		assertFalse(ShortcutKeyUtil.isBrowserReserved("ctrl+shift+n", true));
		assertFalse(ShortcutKeyUtil.isBrowserReserved("ctrl+shift+t", true));
		assertTrue(ShortcutKeyUtil.isBrowserReserved("ctrl+tab", true));
	}

	@Test
	public void testPresetsHaveNoSameScopeConflicts() {
		List<ShortcutAction> allCore = List.copyOf(ShortcutRegistry.getCoreActions());

		Map<String, String> classicPreset = ShortcutKeyUtil.getClassicPreset();
		assertEquals("alt+s", classicPreset.get(ShortcutRegistry.WINDOW_TOOLBAR_SAVE));

		Map<String, String> classic = new LinkedHashMap<>();
		for (ShortcutAction action : allCore) {
			classic.put(action.getActionId(), action.getDefaultBinding());
		}
		assertTrue(ShortcutKeyUtil.findSameScopeConflicts(classic, allCore).isEmpty(),
				"Classic defaults must have no same-scope conflicts");

		Map<String, String> modern = new LinkedHashMap<>(classic);
		modern.putAll(ShortcutKeyUtil.getModernPreset());
		assertEquals("ctrl+s", modern.get(ShortcutRegistry.WINDOW_TOOLBAR_SAVE));
		assertEquals("ctrl+k", modern.get(ShortcutRegistry.DESKTOP_GLOBAL_SEARCH));
		assertTrue(ShortcutKeyUtil.findSameScopeConflicts(modern, allCore).isEmpty(),
				"Modern preset must have no same-scope conflicts");
		assertTrue(ShortcutKeyUtil.findGlobalShadowWarnings(modern, allCore).isEmpty(),
				"Modern preset must have no global shadow warnings");
		for (Map.Entry<String, String> entry : ShortcutKeyUtil.getModernPreset().entrySet()) {
			assertFalse(ShortcutKeyUtil.isBrowserReserved(entry.getValue(), false),
					"Modern preset binding for " + entry.getKey() + " should not be browser-reserved: " + entry.getValue());
		}

		Map<String, String> mac = new LinkedHashMap<>(classic);
		mac.putAll(ShortcutKeyUtil.getMacOSPreset());
		assertTrue(ShortcutKeyUtil.findSameScopeConflicts(mac, allCore).isEmpty(),
				"macOS preset must have no same-scope conflicts");
		for (Map.Entry<String, String> entry : ShortcutKeyUtil.getMacOSPreset().entrySet()) {
			assertFalse(ShortcutKeyUtil.isBrowserReserved(entry.getValue(), true),
					"macOS preset binding for " + entry.getKey() + " should not be macOS browser-reserved: " + entry.getValue());
		}
	}

	@Test
	public void testKeylistenerCtrlKeysParsing() {
		Keylistener kl = new Keylistener();
		// Classic single-modifier syntax
		kl.setCtrlKeys("@a@s#left#enter^u$#f2^#f2#esc");
		assertEquals("@a@s#left#enter^u$#f2^#f2#esc", kl.getCtrlKeys());
		assertFalse(kl.isLegacyEnabled());

		// Legacy ON_CTRL_KEY listener (both 2-arg and 3-arg priority overload) enables legacy mode
		org.zkoss.zk.ui.event.EventListener<org.zkoss.zk.ui.event.Event> l1 = e -> {};
		org.zkoss.zk.ui.event.EventListener<org.zkoss.zk.ui.event.Event> l2 = e -> {};
		kl.addEventListener(org.zkoss.zk.ui.event.Events.ON_CTRL_KEY, l1);
		assertTrue(kl.isLegacyEnabled());
		kl.addEventListener(100, org.zkoss.zk.ui.event.Events.ON_CTRL_KEY, l2);
		assertTrue(kl.isLegacyEnabled());
		kl.removeEventListener(org.zkoss.zk.ui.event.Events.ON_CTRL_KEY, l1);
		assertTrue(kl.isLegacyEnabled());
		kl.removeEventListener(org.zkoss.zk.ui.event.Events.ON_CTRL_KEY, l2);
		assertFalse(kl.isLegacyEnabled());

		// Newly supported multi-modifier and Meta syntax
		kl.setCtrlKeys("^$a@$#f2^@s!k");
		assertEquals("^$a@$#f2^@s!k", kl.getCtrlKeys());

		// Invalid syntax still fails
		assertThrows(WrongValueException.class, () -> kl.setCtrlKeys("$a"));
		assertThrows(WrongValueException.class, () -> kl.setCtrlKeys("#f99"));
	}
}

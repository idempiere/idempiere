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
package org.adempiere.webui.shortcut;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Utility methods for normalizing, formatting, validating, and generating presets for keyboard shortcuts.
 */
public final class ShortcutKeyUtil {

	private static final Set<String> BROWSER_RESERVED_NON_MAC = Set.of(
			"ctrl+w", "ctrl+t", "ctrl+n", "ctrl+r", "ctrl+shift+t", "ctrl+shift+n", "ctrl+q",
			"ctrl+tab", "ctrl+shift+tab", "ctrl+f4", "ctrl+l", "alt+f4"
	);

	private static final Set<String> BROWSER_RESERVED_MAC = Set.of(
			"meta+w", "meta+t", "meta+n", "meta+r", "meta+shift+t", "meta+shift+n", "meta+q",
			"meta+h", "meta+m", "meta+l", "meta+shift+w", "ctrl+tab", "ctrl+shift+tab"
	);

	private static final Map<String, String> KEY_ALIASES = Map.ofEntries(
			Map.entry("control", "ctrl"),
			Map.entry("ctl", "ctrl"),
			Map.entry("option", "alt"),
			Map.entry("opt", "alt"),
			Map.entry("cmd", "meta"),
			Map.entry("command", "meta"),
			Map.entry("super", "meta"),
			Map.entry("win", "meta"),
			Map.entry("arrowup", "up"),
			Map.entry("arrowdown", "down"),
			Map.entry("arrowleft", "left"),
			Map.entry("arrowright", "right"),
			Map.entry("pageup", "pgup"),
			Map.entry("pagedown", "pgdn"),
			Map.entry("insert", "ins"),
			Map.entry("delete", "del"),
			Map.entry("escape", "esc"),
			Map.entry("return", "enter"),
			Map.entry(" ", "space"),
			Map.entry("spacebar", "space"),
			Map.entry("plus", "+")
	);

	private static final Map<String, String> DISPLAY_KEY_NAMES = Map.ofEntries(
			Map.entry("up", "Up"),
			Map.entry("down", "Down"),
			Map.entry("left", "Left"),
			Map.entry("right", "Right"),
			Map.entry("pgup", "PgUp"),
			Map.entry("pgdn", "PgDn"),
			Map.entry("home", "Home"),
			Map.entry("end", "End"),
			Map.entry("ins", "Ins"),
			Map.entry("del", "Del"),
			Map.entry("enter", "Enter"),
			Map.entry("esc", "Esc"),
			Map.entry("backspace", "Backspace"),
			Map.entry("tab", "Tab"),
			Map.entry("space", "Space")
	);

	private static final Map<String, String> MAC_DISPLAY_KEY_NAMES = Map.ofEntries(
			Map.entry("up", "\u2191"),
			Map.entry("down", "\u2193"),
			Map.entry("left", "\u2190"),
			Map.entry("right", "\u2192"),
			Map.entry("pgup", "PgUp"),
			Map.entry("pgdn", "PgDn"),
			Map.entry("home", "Home"),
			Map.entry("end", "End"),
			Map.entry("ins", "Ins"),
			Map.entry("del", "\u2326"),
			Map.entry("enter", "\u21a9"),
			Map.entry("esc", "Esc"),
			Map.entry("backspace", "\u232b"),
			Map.entry("tab", "\u21e5"),
			Map.entry("space", "Space")
	);

	private ShortcutKeyUtil() {
	}

	/**
	 * Normalize a shortcut combo into canonical lowercase format {@code ctrl+alt+shift+meta+<key>}.
	 * Returns empty string for null or blank input.
	 * Throws {@link IllegalArgumentException} if the syntax is invalid.
	 *
	 * @param raw raw combo string
	 * @return canonical combo string, or {@code ""} if unbound
	 */
	public static String normalize(String raw) {
		if (raw == null) {
			return "";
		}
		String trimmed = raw.trim();
		if (trimmed.isEmpty()) {
			return "";
		}

		// Handle trailing literal "+" (e.g. "ctrl++")
		List<String> tokens = splitCombo(trimmed);
		boolean ctrl = false;
		boolean alt = false;
		boolean shift = false;
		boolean meta = false;
		String mainKey = null;

		for (String token : tokens) {
			String lower = token.toLowerCase(Locale.ROOT);
			String mapped = KEY_ALIASES.getOrDefault(lower, lower);
			switch (mapped) {
			case "ctrl":
				ctrl = true;
				break;
			case "alt":
				alt = true;
				break;
			case "shift":
				shift = true;
				break;
			case "meta":
				meta = true;
				break;
			default:
				if (mainKey != null) {
					throw new IllegalArgumentException("Multiple non-modifier keys in shortcut: " + raw);
				}
				if (!isValidKeyToken(mapped)) {
					throw new IllegalArgumentException("Invalid key token '" + token + "' in shortcut: " + raw);
				}
				mainKey = mapped;
				break;
			}
		}

		if (mainKey == null) {
			throw new IllegalArgumentException("Shortcut must include a non-modifier key: " + raw);
		}

		StringBuilder sb = new StringBuilder();
		if (ctrl)
			sb.append("ctrl+");
		if (alt)
			sb.append("alt+");
		if (shift)
			sb.append("shift+");
		if (meta)
			sb.append("meta+");
		sb.append(mainKey);
		return sb.toString();
	}

	/**
	 * Safely normalize a shortcut combo, returning {@code ""} if invalid.
	 */
	public static String normalizeOrEmpty(String raw) {
		try {
			return normalize(raw);
		} catch (IllegalArgumentException e) {
			return "";
		}
	}

	/**
	 * @return true if the canonical combo includes at least one modifier key (ctrl, alt, shift, meta)
	 */
	public static boolean hasModifier(String canonicalCombo) {
		if (canonicalCombo == null || canonicalCombo.isEmpty())
			return false;
		return canonicalCombo.startsWith("ctrl+")
				|| canonicalCombo.startsWith("alt+")
				|| canonicalCombo.startsWith("shift+")
				|| canonicalCombo.startsWith("meta+");
	}

	private static List<String> splitCombo(String input) {
		List<String> tokens = new ArrayList<>();
		if (input.equals("+")) {
			tokens.add("+");
			return tokens;
		}
		StringBuilder current = new StringBuilder();
		for (int i = 0; i < input.length(); i++) {
			char c = input.charAt(i);
			if (c == '+') {
				if (current.length() > 0) {
					tokens.add(current.toString().trim());
					current.setLength(0);
				} else if (i == input.length() - 1 || input.charAt(i + 1) == '+') {
					// Literal '+' key (e.g. "ctrl++")
					tokens.add("+");
					if (i + 1 < input.length() && input.charAt(i + 1) == '+') {
						i++;
					}
				}
			} else {
				current.append(c);
			}
		}
		if (current.length() > 0) {
			String s = current.toString().trim();
			if (!s.isEmpty()) {
				tokens.add(s);
			}
		}
		return tokens;
	}

	private static boolean isValidKeyToken(String key) {
		if (key == null || key.isEmpty())
			return false;
		if (key.length() == 1) {
			char c = key.charAt(0);
			return c >= 0x21 && c <= 0x7E;
		}
		if (DISPLAY_KEY_NAMES.containsKey(key))
			return true;
		if (key.charAt(0) == 'f' && key.length() <= 3) {
			try {
				int num = Integer.parseInt(key.substring(1));
				return num >= 1 && num <= 12;
			} catch (NumberFormatException e) {
				return false;
			}
		}
		return false;
	}

	/**
	 * Format a canonical shortcut string into individual OS-formatted display tokens
	 * (e.g. {@code ["Alt", "Shift", "N"]} or {@code ["⌥", "⇧", "N"]} on macOS).
	 *
	 * @param canonicalCombo canonical combo string
	 * @param isMac true for macOS symbol formatting
	 * @return list of display key tokens, or empty list if unbound
	 */
	public static List<String> formatDisplayTokens(String canonicalCombo, boolean isMac) {
		String norm = normalizeOrEmpty(canonicalCombo);
		if (norm.isEmpty()) {
			return Collections.emptyList();
		}

		List<String> tokens = splitCombo(norm);
		boolean ctrl = false;
		boolean alt = false;
		boolean shift = false;
		boolean meta = false;
		String key = "";

		for (String token : tokens) {
			switch (token) {
			case "ctrl":
				ctrl = true;
				break;
			case "alt":
				alt = true;
				break;
			case "shift":
				shift = true;
				break;
			case "meta":
				meta = true;
				break;
			default:
				key = token;
				break;
			}
		}

		List<String> parts = new ArrayList<>();
		if (isMac) {
			if (ctrl)
				parts.add("\u2303");
			if (alt)
				parts.add("\u2325");
			if (shift)
				parts.add("\u21e7");
			if (meta)
				parts.add("\u2318");
			parts.add(formatKeyPart(key, true));
		} else {
			if (ctrl)
				parts.add("Ctrl");
			if (alt)
				parts.add("Alt");
			if (shift)
				parts.add("Shift");
			if (meta)
				parts.add("Meta");
			parts.add(formatKeyPart(key, false));
		}
		return parts;
	}

	/**
	 * Format a canonical shortcut string for user display.
	 * On macOS, uses symbols ({@code ⌃}, {@code ⌥}, {@code ⇧}, {@code ⌘}); elsewhere uses text ({@code Ctrl+Alt+Shift+S}).
	 *
	 * @param canonicalCombo canonical combo string
	 * @param isMac true for macOS symbol formatting
	 * @return formatted label, or {@code ""} if unbound
	 */
	public static String formatForDisplay(String canonicalCombo, boolean isMac) {
		List<String> parts = formatDisplayTokens(canonicalCombo, isMac);
		if (parts.isEmpty()) {
			return "";
		}
		return isMac ? String.join("", parts) : String.join("+", parts);
	}

	private static String formatKeyPart(String key, boolean isMac) {
		if (isMac && MAC_DISPLAY_KEY_NAMES.containsKey(key)) {
			return MAC_DISPLAY_KEY_NAMES.get(key);
		}
		if (DISPLAY_KEY_NAMES.containsKey(key)) {
			return DISPLAY_KEY_NAMES.get(key);
		}
		if (key.length() >= 2 && key.charAt(0) == 'f' && Character.isDigit(key.charAt(1))) {
			return key.toUpperCase(Locale.ROOT);
		}
		return key.length() == 1 ? key.toUpperCase(Locale.ROOT) : key;
	}

	/**
	 * Detect duplicate bindings among actions within the same scope.
	 *
	 * @param effectiveBindings map of {@code actionId -> canonicalCombo}
	 * @param actions registered actions (including non-customizable structural actions)
	 * @return map of {@code actionId -> list of conflicting actionIds in the same scope}
	 */
	public static Map<String, List<String>> findSameScopeConflicts(
			Map<String, String> effectiveBindings, Collection<ShortcutAction> actions) {
		Map<String, List<String>> byScopeCombo = new LinkedHashMap<>();
		for (ShortcutAction action : actions) {
			String combo = effectiveBindings.getOrDefault(action.getActionId(), "");
			if (combo.isEmpty())
				continue;
			String key = action.getScope().name() + "|" + combo;
			byScopeCombo.computeIfAbsent(key, k -> new ArrayList<>()).add(action.getActionId());
		}

		Map<String, List<String>> conflicts = new LinkedHashMap<>();
		for (List<String> ids : byScopeCombo.values()) {
			if (ids.size() > 1) {
				for (String id : ids) {
					List<String> others = new ArrayList<>();
					for (String other : ids) {
						if (!other.equals(id))
							others.add(other);
					}
					conflicts.put(id, others);
				}
			}
		}
		return conflicts;
	}

	/**
	 * Detect non-global actions whose binding shadows an active {@link ShortcutScope#GLOBAL} action.
	 *
	 * @param effectiveBindings map of {@code actionId -> canonicalCombo}
	 * @param actions registered actions
	 * @return map of {@code actionId -> shadowed GLOBAL actionId}
	 */
	public static Map<String, String> findGlobalShadowWarnings(
			Map<String, String> effectiveBindings, Collection<ShortcutAction> actions) {
		Map<String, String> globalByCombo = new LinkedHashMap<>();
		for (ShortcutAction action : actions) {
			if (action.getScope() == ShortcutScope.GLOBAL) {
				String combo = effectiveBindings.getOrDefault(action.getActionId(), "");
				if (!combo.isEmpty()) {
					globalByCombo.put(combo, action.getActionId());
				}
			}
		}

		Map<String, String> warnings = new LinkedHashMap<>();
		for (ShortcutAction action : actions) {
			if (action.getScope() != ShortcutScope.GLOBAL) {
				String combo = effectiveBindings.getOrDefault(action.getActionId(), "");
				if (!combo.isEmpty() && globalByCombo.containsKey(combo)) {
					warnings.put(action.getActionId(), globalByCombo.get(combo));
				}
			}
		}
		return warnings;
	}

	/**
	 * @param canonicalCombo canonical combo string
	 * @param isMac true when checking macOS browser-reserved combinations
	 * @return true if the combination is commonly reserved by browsers or the OS
	 */
	public static boolean isBrowserReserved(String canonicalCombo, boolean isMac) {
		String norm = normalizeOrEmpty(canonicalCombo);
		if (norm.isEmpty())
			return false;
		return isMac ? BROWSER_RESERVED_MAC.contains(norm) : BROWSER_RESERVED_NON_MAC.contains(norm);
	}

	/**
	 * @return Classic Alt preset overrides containing all built-in customizable core defaults
	 *         (explicitly overrides any System/Tenant {@code ZK_SHORTCUT_KEYS} preset)
	 */
	public static Map<String, String> getClassicPreset() {
		Map<String, String> map = new LinkedHashMap<>();
		for (ShortcutAction action : ShortcutRegistry.getCoreActions()) {
			if (action.isCustomizable()) {
				map.put(action.getActionId(), action.getDefaultBinding());
			}
		}
		return Collections.unmodifiableMap(map);
	}

	/**
	 * @return Windows/Linux modern preset overrides using familiar {@code ctrl+*} bindings
	 *         where browsers allow ({@code ctrl+s}, {@code ctrl+f}, {@code ctrl+p}, {@code ctrl+k}, {@code ctrl+/})
	 *         and {@code ctrl+alt+*} / {@code alt+*} for browser-reserved or text-editing keys
	 */
	public static Map<String, String> getModernPreset() {
		Map<String, String> map = new LinkedHashMap<>(getClassicPreset());
		// Global
		map.put("desktop.globalSearch", "ctrl+k");
		map.put("desktop.shortcutsHelp", "ctrl+/");
		// ADWindow Toolbar
		map.put("window.toolbar.save", "ctrl+s");
		map.put("window.toolbar.saveAndCreate", "ctrl+shift+s");
		map.put("window.toolbar.find", "ctrl+f");
		map.put("window.toolbar.print", "ctrl+p");
		map.put("window.toolbar.help", "ctrl+alt+h");
		map.put("window.toolbar.new", "ctrl+alt+n");
		map.put("window.toolbar.copy", "ctrl+alt+c");
		map.put("window.toolbar.delete", "ctrl+alt+d");
		map.put("window.toolbar.ignore", "ctrl+alt+z");
		map.put("window.toolbar.refresh", "ctrl+alt+e");
		map.put("window.toolbar.gridToggle", "ctrl+alt+t");
		map.put("window.toolbar.report", "ctrl+alt+r");
		map.put("window.toolbar.process", "ctrl+alt+o");
		map.put("window.toolbar.customize", "ctrl+alt+l");
		// QuickGridView
		map.put("quickgrid.save", "ctrl+s");
		map.put("quickgrid.saveAndClose", "ctrl+shift+s");
		map.put("quickgrid.delete", "ctrl+alt+d");
		map.put("quickgrid.ignore", "ctrl+alt+z");
		map.put("quickgrid.refresh", "ctrl+alt+e");
		map.put("quickgrid.customize", "ctrl+alt+l");
		map.put("quickgrid.unsort", "ctrl+alt+r");
		return Collections.unmodifiableMap(map);
	}

	/**
	 * @return macOS-friendly preset overrides using {@code ctrl+alt+*} / {@code ctrl+shift+*}
	 *         to avoid macOS Option special characters and browser Cmd tab shortcuts
	 */
	public static Map<String, String> getMacOSPreset() {
		Map<String, String> map = new LinkedHashMap<>();
		// Global
		map.put("desktop.menu", "ctrl+alt+m");
		map.put("desktop.globalSearch", "ctrl+alt+g");
		map.put("desktop.windowList", "ctrl+alt+w");
		map.put("desktop.tabNext", "ctrl+alt+pgdn");
		map.put("desktop.tabPrev", "ctrl+alt+pgup");
		map.put("desktop.emailSupport", "ctrl+alt+u");
		map.put("desktop.createRequest", "ctrl+shift+u");
		map.put("desktop.shortcutsHelp", "ctrl+alt+/");
		// ADWindow Toolbar
		map.put("window.toolbar.help", "ctrl+alt+h");
		map.put("window.toolbar.new", "ctrl+alt+n");
		map.put("window.toolbar.copy", "ctrl+alt+c");
		map.put("window.toolbar.delete", "ctrl+alt+d");
		map.put("window.toolbar.save", "ctrl+alt+s");
		map.put("window.toolbar.saveAndCreate", "ctrl+alt+a");
		map.put("window.toolbar.ignore", "ctrl+alt+z");
		map.put("window.toolbar.refresh", "ctrl+alt+e");
		map.put("window.toolbar.find", "ctrl+alt+f");
		map.put("window.toolbar.gridToggle", "ctrl+alt+t");
		map.put("window.toolbar.parentRecord", "ctrl+alt+up");
		map.put("window.toolbar.detailRecord", "ctrl+alt+down");
		map.put("window.toolbar.report", "ctrl+alt+r");
		map.put("window.toolbar.print", "ctrl+alt+p");
		map.put("window.toolbar.process", "ctrl+alt+o");
		map.put("window.toolbar.customize", "ctrl+alt+l");
		map.put("window.close", "ctrl+alt+x");
		// Navigation
		map.put("window.nav.previous", "ctrl+alt+left");
		map.put("window.nav.next", "ctrl+alt+right");
		map.put("window.nav.first", "ctrl+alt+home");
		map.put("window.nav.last", "ctrl+alt+end");
		map.put("window.nav.recordSwitcher", "ctrl+alt+j");
		// Detail Pane
		map.put("window.detail.new", "ctrl+shift+n");
		map.put("window.detail.toggle", "ctrl+shift+t");
		map.put("window.detail.edit", "ctrl+shift+e");
		map.put("window.detail.save", "ctrl+shift+s");
		map.put("window.detail.delete", "ctrl+shift+d");
		map.put("window.detail.process", "ctrl+shift+o");
		map.put("window.detail.quickForm", "ctrl+shift+f");
		map.put("window.detail.first", "ctrl+shift+home");
		map.put("window.detail.previous", "ctrl+shift+left");
		map.put("window.detail.next", "ctrl+shift+right");
		map.put("window.detail.last", "ctrl+shift+end");
		// QuickGridView
		map.put("quickgrid.saveAndClose", "ctrl+alt+k");
		map.put("quickgrid.save", "ctrl+alt+s");
		map.put("quickgrid.delete", "ctrl+alt+d");
		map.put("quickgrid.ignore", "ctrl+alt+z");
		map.put("quickgrid.refresh", "ctrl+alt+e");
		map.put("quickgrid.cancel", "ctrl+alt+x");
		map.put("quickgrid.customize", "ctrl+alt+l");
		map.put("quickgrid.unsort", "ctrl+alt+r");
		// Info Panel
		map.put("info.focusResults", "ctrl+shift+down");
		return Collections.unmodifiableMap(map);
	}
}

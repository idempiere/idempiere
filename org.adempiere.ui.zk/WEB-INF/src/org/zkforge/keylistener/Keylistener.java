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
package org.zkforge.keylistener;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.adempiere.webui.shortcut.ShortcutEvent;
import org.adempiere.webui.shortcut.ShortcutScope;
import org.zkoss.lang.Objects;
import org.zkoss.mesg.MCommon;
import org.zkoss.zk.au.AuRequest;
import org.zkoss.zk.ui.HtmlBasedComponent;
import org.zkoss.zk.ui.UiException;
import org.zkoss.zk.ui.WrongValueException;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.sys.ContentRenderer;

/**
 * Keylistener component supporting both semantic JSON shortcut dispatching ({@code onShortcut})
 * and backward-compatible ZK {@code ctrlKeys} ({@code onCtrlKey}) including multi-modifier and
 * Meta/Cmd combinations.
 *
 * @author boha
 */
public class Keylistener extends HtmlBasedComponent {

	private static final long serialVersionUID = 4611014738053691844L;

	public static final String ON_SHORTCUT = ShortcutEvent.ON_SHORTCUT;

	private String _ctrlKeys;
	private String _jsCtrlKeys;
	private boolean _autoBlur = true;
	private String _shortcutConfig;
	private boolean _captureMode;
	private int _legacyListenerCount;

	static {
		addClientEvent(Keylistener.class, ON_SHORTCUT, CE_IMPORTANT);
	}

	/**
	 * Is auto blur active
	 * @return true if autoBlur is enable, false otherwise
	 */
	public boolean isAutoBlur() {
		return _autoBlur;
	}

	/**
	 * Set auto blur. If auto blur is set, focus will be moved to keylistener
	 * component before onCtrlKey event is triggered.
	 * @param autoBlur the autoBlur to set
	 */
	public void setAutoBlur(boolean autoBlur) {
		this._autoBlur = autoBlur;
		smartUpdate("autoblur", _autoBlur);
	}

	/**
	 * Get control keys
	 * @return the ctrlKeys
	 */
	public String getCtrlKeys() {
		return _ctrlKeys;
	}

	/**
	 * Set control keys to listen for (supports single and combined modifiers:
	 * {@code ^} Ctrl, {@code @} Alt, {@code $} Shift, {@code !} Meta/Cmd).
	 * @param ctrlKeys the ctrlKeys to set
	 */
	public void setCtrlKeys(String ctrlKeys) {
		if (ctrlKeys != null && ctrlKeys.length() == 0)
			ctrlKeys = null;
		if (!Objects.equals(this._ctrlKeys, ctrlKeys)) {
			parseCtrlKeys(ctrlKeys);
			smartUpdate("ctrlKeys", _jsCtrlKeys);
			smartUpdate("legacyEnabled", isLegacyEnabled());
		}
	}

	/**
	 * Get semantic shortcut config JSON string.
	 * @return JSON string or null
	 */
	public String getShortcutConfig() {
		return _shortcutConfig;
	}

	/**
	 * Push semantic shortcut configuration JSON (activeScopes + bindings per scope) to the client.
	 * @param shortcutConfig JSON configuration string
	 */
	public void setShortcutConfig(String shortcutConfig) {
		if (!Objects.equals(this._shortcutConfig, shortcutConfig)) {
			this._shortcutConfig = shortcutConfig;
			smartUpdate("shortcutConfig", _shortcutConfig);
		}
	}

	/**
	 * @return true if key-capture mode is active
	 */
	public boolean isCaptureMode() {
		return _captureMode;
	}

	/**
	 * Suspend or resume client-side shortcut interception (used during key recording).
	 * @param captureMode true to pause shortcut dispatch
	 */
	public void setCaptureMode(boolean captureMode) {
		if (this._captureMode != captureMode) {
			this._captureMode = captureMode;
			smartUpdate("captureMode", _captureMode);
		}
	}

	/**
	 * @return true if legacy {@code onCtrlKey} forwarding should be active on the client
	 */
	public boolean isLegacyEnabled() {
		return _legacyListenerCount > 0 && _jsCtrlKeys != null && !_jsCtrlKeys.isEmpty();
	}

	@Override
	public boolean addEventListener(int priority, String evtnm, EventListener<? extends Event> listener) {
		boolean added = super.addEventListener(priority, evtnm, listener);
		if (added && Events.ON_CTRL_KEY.equals(evtnm)) {
			_legacyListenerCount++;
			if (_legacyListenerCount == 1) {
				smartUpdate("legacyEnabled", isLegacyEnabled());
			}
		}
		return added;
	}

	@Override
	public boolean removeEventListener(String evtnm, EventListener<? extends Event> listener) {
		boolean removed = super.removeEventListener(evtnm, listener);
		if (removed && Events.ON_CTRL_KEY.equals(evtnm)) {
			if (_legacyListenerCount > 0)
				_legacyListenerCount--;
			if (_legacyListenerCount == 0) {
				smartUpdate("legacyEnabled", isLegacyEnabled());
			}
		}
		return removed;
	}

	@Override
	protected void renderProperties(ContentRenderer renderer) throws IOException {
		super.renderProperties(renderer);
		render(renderer, "ctrlKeys", _jsCtrlKeys);
		render(renderer, "autoblur", _autoBlur);
		render(renderer, "shortcutConfig", _shortcutConfig);
		render(renderer, "captureMode", _captureMode);
		render(renderer, "legacyEnabled", isLegacyEnabled());
	}

	@Override
	public void service(AuRequest request, boolean everError) {
		final String cmd = request.getCommand();
		if (ON_SHORTCUT.equals(cmd)) {
			Map<String, Object> data = request.getData();
			String actionId = data != null && data.get("actionId") != null ? data.get("actionId").toString() : "";
			String scopeName = data != null && data.get("scope") != null ? data.get("scope").toString() : ShortcutScope.GLOBAL.name();
			String combo = data != null && data.get("combo") != null ? data.get("combo").toString() : "";
			boolean ctrlKey = Boolean.TRUE.equals(data != null ? data.get("ctrlKey") : null);
			boolean altKey = Boolean.TRUE.equals(data != null ? data.get("altKey") : null);
			boolean shiftKey = Boolean.TRUE.equals(data != null ? data.get("shiftKey") : null);
			boolean metaKey = Boolean.TRUE.equals(data != null ? data.get("metaKey") : null);

			ShortcutScope scope;
			try {
				scope = ShortcutScope.valueOf(scopeName);
			} catch (IllegalArgumentException e) {
				scope = ShortcutScope.GLOBAL;
			}

			if (!actionId.isEmpty()) {
				Events.postEvent(new ShortcutEvent(this, actionId, scope, combo, ctrlKey, altKey, shiftKey, metaKey));
			}
			return;
		}
		super.service(request, everError);
	}

	/**
	 * Parse ZK {@code ctrlKeys} syntax into legacy + multi-modifier client representation.
	 * Package-private for unit testing.
	 */
	void parseCtrlKeys(String keys) throws UiException {
		if (keys == null || keys.length() == 0) {
			_ctrlKeys = _jsCtrlKeys = null;
			return;
		}

		final StringBuilder sbctl = new StringBuilder();
		final StringBuilder sbsft = new StringBuilder();
		final StringBuilder sbalt = new StringBuilder();
		final StringBuilder sbmeta = new StringBuilder();
		final StringBuilder sbext = new StringBuilder();
		final List<String> multiCombos = new ArrayList<>();

		boolean modCtrl = false;
		boolean modAlt = false;
		boolean modShift = false;
		boolean modMeta = false;
		int modCount = 0;

		for (int j = 0, len = keys.length(); j < len; ++j) {
			char cc = keys.charAt(j);
			switch (cc) {
			case '^':
				if (!modCtrl) {
					modCtrl = true;
					modCount++;
				}
				break;
			case '@':
				if (!modAlt) {
					modAlt = true;
					modCount++;
				}
				break;
			case '$':
				if (!modShift) {
					modShift = true;
					modCount++;
				}
				break;
			case '!':
				if (!modMeta) {
					modMeta = true;
					modCount++;
				}
				break;
			case '#': {
				int k = j + 1;
				for (; k < len; ++k) {
					final char c2 = keys.charAt(k);
					if ((c2 > 'Z' || c2 < 'A') && (c2 > 'z' || c2 < 'a')
							&& (c2 > '9' || c2 < '0'))
						break;
				}
				if (k == j + 1)
					throw new WrongValueException(MCommon.UNEXPECTED_CHARACTER,
							new Object[] { Character.valueOf(cc), keys });

				final String s = keys.substring(j + 1, k).toLowerCase();
				if ("pgup".equals(s))
					cc = 'A';
				else if ("pgdn".equals(s))
					cc = 'B';
				else if ("end".equals(s))
					cc = 'C';
				else if ("home".equals(s))
					cc = 'D';
				else if ("left".equals(s))
					cc = 'E';
				else if ("up".equals(s))
					cc = 'F';
				else if ("right".equals(s))
					cc = 'G';
				else if ("down".equals(s))
					cc = 'H';
				else if ("ins".equals(s))
					cc = 'I';
				else if ("del".equals(s))
					cc = 'J';
				else if ("enter".equals(s))
					cc = 'K';
				else if ("esc".equals(s))
					cc = 'L';
				else if (s.length() > 1 && s.charAt(0) == 'f') {
					final int v;
					try {
						v = Integer.parseInt(s.substring(1));
					} catch (Throwable ex) {
						throw new WrongValueException("Unknown #" + s + " in " + keys);
					}
					if (v == 0 || v > 12)
						throw new WrongValueException("Unsupported function key: #f" + v);
					cc = (char) ('O' + v); // 'P': F1 ... 'Z'/[12]: F12
				} else {
					throw new WrongValueException("Unknown #" + s + " in " + keys);
				}

				appendParsedKey(sbctl, sbsft, sbalt, sbmeta, sbext, multiCombos,
						modCtrl, modAlt, modShift, modMeta, modCount, cc);
				modCtrl = modAlt = modShift = modMeta = false;
				modCount = 0;
				j = k - 1;
				break;
			}
			default:
				if (modCount == 0
						|| ((cc > 'Z' || cc < 'A') && (cc > 'z' || cc < 'a') && (cc > '9' || cc < '0')))
					throw new WrongValueException(MCommon.UNEXPECTED_CHARACTER,
							new Object[] { Character.valueOf(cc), keys });
				if (modCount == 1 && modShift)
					throw new WrongValueException("$" + cc + " not supported: " + keys);

				if (cc <= 'Z' && cc >= 'A')
					cc = (char) (cc + ('a' - 'A'));
				appendParsedKey(sbctl, sbsft, sbalt, sbmeta, sbext, multiCombos,
						modCtrl, modAlt, modShift, modMeta, modCount, cc);
				modCtrl = modAlt = modShift = modMeta = false;
				modCount = 0;
				break;
			}
		}

		StringBuilder js = new StringBuilder();
		js.append('^').append(sbctl).append(';')
			.append('@').append(sbalt).append(';')
			.append('$').append(sbsft).append(';')
			.append('#').append(sbext).append(';')
			.append('!').append(sbmeta).append(';');
		if (!multiCombos.isEmpty()) {
			js.append('&').append(String.join(",", multiCombos)).append(';');
		}
		_jsCtrlKeys = js.toString();
		_ctrlKeys = keys;
	}

	private static void appendParsedKey(StringBuilder sbctl, StringBuilder sbsft, StringBuilder sbalt,
			StringBuilder sbmeta, StringBuilder sbext, List<String> multiCombos,
			boolean modCtrl, boolean modAlt, boolean modShift, boolean modMeta, int modCount, char cc) {
		if (modCount == 0) {
			sbext.append(cc);
		} else if (modCount == 1) {
			if (modCtrl)
				sbctl.append(cc);
			else if (modAlt)
				sbalt.append(cc);
			else if (modShift)
				sbsft.append(cc);
			else if (modMeta)
				sbmeta.append(cc);
		} else {
			StringBuilder combo = new StringBuilder();
			if (modCtrl)
				combo.append('^');
			if (modAlt)
				combo.append('@');
			if (modShift)
				combo.append('$');
			if (modMeta)
				combo.append('!');
			combo.append(cc);
			multiCombos.add(combo.toString());
		}
	}

	/**
	 * Package-private accessor for unit testing the serialized client ctrlKeys representation.
	 */
	String getJsCtrlKeys() {
		return _jsCtrlKeys;
	}

	@Override
	public boolean isChildable() {
		return false;
	}
}

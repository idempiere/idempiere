/* KeyListener.js

{{IS_NOTE
	Purpose:
		zkforge.keylistener.KeyListener
	Description:
		Upgraded Keylistener component for iDempiere ZK client.
		Supports semantic action-based shortcut dispatching (onShortcut) with
		multi-modifier, Meta/Cmd, hybrid evt.key/evt.code international matching,
		IME/AltGr safety, and input-context filtering, plus backward-compatible
		legacy ctrlKeys (onCtrlKey) forwarding when legacy listeners exist.
}}IS_NOTE

Copyright 2007 by Easit AB. All rights reserved.
Modifications Copyright (C) iDempiere Contributors.

{{IS_RIGHT
	This program is distributed under GPL Version 2.0 in the hope that
	it will be useful, but WITHOUT ANY WARRANTY.
}}IS_RIGHT
*/

zk.$package('zkforge.keylistener');
zkforge.keylistener.KeyListener = zk.$extends(zul.Widget, {
	_ctrlKeys: null,
	_autoBlur: true,
	_shortcutConfig: null,
	_parsedConfig: null,
	_captureMode: false,
	_legacyEnabled: false,
	_boundKeyDown: null,

	getCtrlKeys: function() {
		return this._ctrlKeys;
	},

	setCtrlKeys: function(ctrlKeys) {
		if (this._ctrlKeys != ctrlKeys) {
			this._ctrlKeys = ctrlKeys;
		}
	},

	getAutoBlur: function() {
		return this._autoBlur;
	},

	setAutoBlur: function(autoBlur) {
		if (this._autoBlur != autoBlur) {
			this._autoBlur = autoBlur;
		}
	},

	getShortcutConfig: function() {
		return this._shortcutConfig;
	},

	setShortcutConfig: function(shortcutConfig) {
		if (this._shortcutConfig != shortcutConfig) {
			this._shortcutConfig = shortcutConfig;
			if (shortcutConfig) {
				try {
					this._parsedConfig = typeof shortcutConfig === 'string'
						? JSON.parse(shortcutConfig)
						: shortcutConfig;
				} catch (e) {
					this._parsedConfig = null;
				}
			} else {
				this._parsedConfig = null;
			}
		}
	},

	getCaptureMode: function() {
		return this._captureMode;
	},

	setCaptureMode: function(captureMode) {
		this._captureMode = !!captureMode;
	},

	getLegacyEnabled: function() {
		return this._legacyEnabled;
	},

	setLegacyEnabled: function(legacyEnabled) {
		this._legacyEnabled = !!legacyEnabled;
	},

	bind_: function(desktop, skipper, after) {
		this.$supers('bind_', arguments);
		var self = this;
		this._boundKeyDown = function(evt) {
			self.keyDown(evt);
		};
		// Use bubbling phase so ZK widget doKeyDown_ handlers (Combobox, GlobalSearch,
		// RecordSwitcherPopup, Window onOk/onCancel, etc.) run before desktop shortcuts.
		document.addEventListener('keydown', this._boundKeyDown, false);
	},

	unbind_: function(skipper, after) {
		if (this._boundKeyDown) {
			document.removeEventListener('keydown', this._boundKeyDown, false);
			this._boundKeyDown = null;
		}
		this.$supers('unbind_', arguments);
	},

	keyDownHandle: function(evt) {
		var self = evt.data;
		self.keyDown(evt);
	},

	keyDown: function(evt) {
		if (!evt) evt = window.event;
		if (!evt) return true;

		// Suspend interception while WKeyboardShortcuts is recording a key combination
		if (this._captureMode) {
			return true;
		}

		// Ignore IME composition events
		if (evt.isComposing || evt.keyCode === 229) {
			return true;
		}

		// Ignore pure modifier presses
		var rawKey = evt.key;
		if (rawKey === 'Shift' || rawKey === 'Control' || rawKey === 'Alt' || rawKey === 'Meta'
				|| evt.keyCode === 16 || evt.keyCode === 17 || evt.keyCode === 18 || evt.keyCode === 91 || evt.keyCode === 93) {
			return true;
		}

		var target = evt.target || document.activeElement;
		var editable = this._isEditableTarget(target);

		// Ignore AltGraph typing inside text inputs (e.g. '@', '€' on European layouts)
		if (editable && evt.getModifierState && evt.getModifierState('AltGraph')) {
			return true;
		}

		// 1. Semantic shortcut matching
		if (this._parsedConfig && this._parsedConfig.activeScopes && this._parsedConfig.bindings) {
			var hasModifier = !!(evt.ctrlKey || evt.altKey || evt.metaKey);
			var isFnKey = /^F([1-9]|1[0-2])$/.test(rawKey || '');
			// If a ZK widget already handled and prevented default for an unmodified key, do not intercept
			if (!hasModifier && !isFnKey && evt.defaultPrevented) {
				return true;
			}
			var match = this._findSemanticMatch(evt, target, editable, hasModifier, isFnKey);
			if (match) {
				if (this._autoBlur) {
					this.tabIndex = 32000;
					this.focus();
					this.tabIndex = 0;
				}
				if (match.id !== 'system.escape') {
					evt.preventDefault();
				}

				if (match.commitFocus && zk.currentFocus) {
					id.zk.Extend.fakeOnchange(zk.currentFocus);
				}

				zAu.send(new zk.Event(this, 'onShortcut', {
					actionId: match.id,
					scope: match.scope,
					combo: match.combo,
					ctrlKey: !!evt.ctrlKey,
					altKey: !!evt.altKey,
					shiftKey: !!evt.shiftKey,
					metaKey: !!evt.metaKey
				}, {toServer: true}));
				return false;
			}
		}

		// 2. Legacy ON_CTRL_KEY fallback (only when a legacy listener is attached)
		if (this._legacyEnabled && this._ctrlKeys) {
			return this._handleLegacyKeyDown(evt);
		}
		return true;
	},

	_findSemanticMatch: function(evt, target, editable, hasModifier, isFnKey) {
		var cfg = this._parsedConfig;
		var primaryKey = zkforge.keylistener.KeyListener.normalizeKeyFromEvent(evt, false);
		var primaryCombo = zkforge.keylistener.KeyListener.buildCombo(evt, primaryKey);

		var match = primaryCombo ? this._lookupInScopes(cfg, primaryCombo, target, editable, hasModifier, isFnKey) : null;
		if (match) {
			return match;
		}

		// Fallback to physical evt.code for macOS Option dead-keys/symbols or non-Latin layouts
		var rawKey = evt.key || '';
		var needsCodeFallback = rawKey === 'Dead' || rawKey.length !== 1 || /[^\x20-\x7E]/.test(rawKey);
		if (needsCodeFallback && evt.code) {
			var fallbackKey = zkforge.keylistener.KeyListener.normalizeKeyFromEvent(evt, true);
			if (fallbackKey && fallbackKey !== primaryKey) {
				var fallbackCombo = zkforge.keylistener.KeyListener.buildCombo(evt, fallbackKey);
				if (fallbackCombo) {
					return this._lookupInScopes(cfg, fallbackCombo, target, editable, hasModifier, isFnKey);
				}
			}
		}
		return null;
	},

	_lookupInScopes: function(cfg, combo, target, editable, hasModifier, isFnKey) {
		var scopes = cfg.activeScopes;
		var bindings = cfg.bindings;
		for (var i = 0; i < scopes.length; i++) {
			var scopeName = scopes[i];
			var scopeMap = bindings[scopeName];
			if (!scopeMap) continue;
			var entry = scopeMap[combo];
			if (entry) {
				// Filter plain/non-modifier shortcuts inside editable targets unless explicitly allowed
				if (editable && !hasModifier && !isFnKey && !entry.allowInInput) {
					return null;
				}
				// Do not steal plain Enter from buttons/links/selects or modal/popup dialogs
				if (entry.id === 'window.enter' && !hasModifier && this._shouldSkipWindowEnter(target)) {
					return null;
				}
				// Allow newline insertion with Enter inside multiline textareas in QuickGrid
				if (entry.id === 'quickgrid.nav.enter' && !hasModifier && target
						&& (target.tagName || '').toUpperCase() === 'TEXTAREA') {
					return null;
				}
				return {
					id: entry.id,
					scope: scopeName,
					combo: combo,
					commitFocus: !!entry.commitFocus,
					allowInInput: !!entry.allowInInput
				};
			}
		}
		return null;
	},

	_shouldSkipWindowEnter: function(el) {
		if (!el) return false;
		var tag = (el.tagName || '').toUpperCase();
		if (tag === 'BUTTON' || tag === 'A' || tag === 'SELECT' || tag === 'TEXTAREA') {
			return true;
		}
		if (el.closest && el.closest('.z-window-modal, .z-window-highlighted, .z-popup, .z-menupopup, .z-combobox-popup, .z-bandbox-popup')) {
			return true;
		}
		return false;
	},

	_isEditableTarget: function(el) {
		if (!el) return false;
		var tag = (el.tagName || '').toUpperCase();
		if (tag === 'TEXTAREA') return true;
		if (tag === 'INPUT') {
			var type = (el.type || 'text').toLowerCase();
			return type !== 'checkbox' && type !== 'radio' && type !== 'button'
				&& type !== 'submit' && type !== 'reset' && type !== 'image';
		}
		if (el.isContentEditable) return true;
		if (el.getAttribute && el.getAttribute('contenteditable') === 'true') return true;
		if (el.ownerDocument && el.ownerDocument.body && el.ownerDocument.body.isContentEditable) return true;
		return false;
	},

	_handleLegacyKeyDown: function(evt) {
		var keycode = evt.keyCode;
		var zkcode = '';
		switch (keycode) {
			case 13: // ENTER
				zkcode = 'K';
				break;
			case 27: // ESC (fixed: was empty string)
				zkcode = 'L';
				break;
			case 16: // Shift
			case 17: // Ctrl
			case 18: // Alt
			case 91: // Meta left
			case 93: // Meta right
				return true;
			case 45: // Ins (fixed: was 44)
				zkcode = 'I';
				break;
			case 46: // Del (fixed: was 45)
				zkcode = 'J';
				break;
			default:
				if (keycode >= 33 && keycode <= 40) { // PgUp, PgDn, End, Home, L, U, R, D
					zkcode = String.fromCharCode('A'.charCodeAt(0) + (keycode - 33));
					break;
				} else if (keycode >= 112 && keycode <= 123) { // F1-F12
					zkcode = String.fromCharCode('P'.charCodeAt(0) + (keycode - 112));
					break;
				} else if (evt.ctrlKey || evt.altKey || evt.metaKey) {
					var normKey = zkforge.keylistener.KeyListener.normalizeKeyFromEvent(evt, true);
					if (normKey && normKey.length === 1) {
						zkcode = normKey;
					} else {
						zkcode = String.fromCharCode(keycode).toLowerCase();
					}
					break;
				}
				return true;
		}

		if (this.inCtrlKeys(evt, zkcode, this._ctrlKeys)) {
			if (this._autoBlur === true) {
				this.tabIndex = 32000;
				this.focus();
				this.tabIndex = 0;
			}
			evt.preventDefault();
			if (zk.currentFocus)
				id.zk.Extend.fakeOnchange(zk.currentFocus);
			zAu.send(new zk.Event(zk.Widget.$(this), 'onCtrlKey', {
				keyCode: keycode,
				ctrlKey: !!evt.ctrlKey,
				shiftKey: !!evt.shiftKey,
				altKey: !!evt.altKey,
				metaKey: !!evt.metaKey
			}, {toServer: true}));
			return false;
		}
		return true;
	},

	inCtrlKeys: function(evt, zkcode, keys) {
		if (!keys || !zkcode) return false;
		var modCount = (evt.ctrlKey ? 1 : 0) + (evt.altKey ? 1 : 0) + (evt.shiftKey ? 1 : 0) + (evt.metaKey ? 1 : 0);

		if (modCount <= 1) {
			var cc = evt.ctrlKey ? '^' : evt.altKey ? '@' : evt.shiftKey ? '$' : evt.metaKey ? '!' : '#';
			var j = keys.indexOf(cc);
			if (j >= 0) {
				var k = keys.indexOf(';', j + 1);
				if (k >= 0 && keys.substring(j + 1, k).indexOf(zkcode) >= 0) {
					return true;
				}
			}
			// Backward compatibility: legacy callers registered Shift+Alt combos under '@' only
			if (evt.altKey && !evt.ctrlKey && !evt.metaKey) {
				return false;
			}
		} else {
			var prefix = (evt.ctrlKey ? '^' : '') + (evt.altKey ? '@' : '') + (evt.shiftKey ? '$' : '') + (evt.metaKey ? '!' : '') + zkcode;
			var mi = keys.indexOf('&');
			if (mi >= 0) {
				var mk = keys.indexOf(';', mi + 1);
				if (mk >= 0) {
					var list = keys.substring(mi + 1, mk).split(',');
					if (list.indexOf(prefix) >= 0) return true;
				}
			}
			// Legacy fallback: allow Shift+Alt under '@' if no explicit '&' entry matched
			if (evt.altKey && evt.shiftKey && !evt.ctrlKey && !evt.metaKey) {
				var aj = keys.indexOf('@');
				if (aj >= 0) {
					var ak = keys.indexOf(';', aj + 1);
					if (ak >= 0 && keys.substring(aj + 1, ak).indexOf(zkcode) >= 0) {
						return true;
					}
				}
			}
		}
		return false;
	}
}, {
	/**
	 * Normalize a KeyboardEvent's main key token (shared with WKeyboardShortcuts key capture).
	 * @param evt KeyboardEvent
	 * @param useCodeFallback when true, derive letters/digits from physical evt.code
	 */
	normalizeKeyFromEvent: function(evt, useCodeFallback) {
		if (!evt) return '';
		if (useCodeFallback && evt.code) {
			if (/^Key([A-Z])$/.test(evt.code)) {
				return evt.code.charAt(3).toLowerCase();
			}
			if (/^Digit([0-9])$/.test(evt.code)) {
				return evt.code.charAt(5);
			}
			if (evt.code === 'Slash') return '/';
			if (evt.code === 'Backslash') return '\\';
			if (evt.code === 'Comma') return ',';
			if (evt.code === 'Period') return '.';
			if (evt.code === 'Semicolon') return ';';
			if (evt.code === 'Quote') return '\'';
			if (evt.code === 'BracketLeft') return '[';
			if (evt.code === 'BracketRight') return ']';
			if (evt.code === 'Minus') return '-';
			if (evt.code === 'Equal') return '=';
			if (evt.code === 'Backquote') return '`';
		}

		var key = evt.key || '';
		switch (key) {
			case 'ArrowUp': return 'up';
			case 'ArrowDown': return 'down';
			case 'ArrowLeft': return 'left';
			case 'ArrowRight': return 'right';
			case 'PageUp': return 'pgup';
			case 'PageDown': return 'pgdn';
			case 'Home': return 'home';
			case 'End': return 'end';
			case 'Insert': return 'ins';
			case 'Delete': return 'del';
			case 'Enter': return 'enter';
			case 'Escape': return 'esc';
			case 'Backspace': return 'backspace';
			case 'Tab': return 'tab';
			case ' ':
			case 'Spacebar': return 'space';
			default:
				if (/^F([1-9]|1[0-2])$/.test(key)) {
					return key.toLowerCase();
				}
				if (key.length === 1) {
					return key.toLowerCase();
				}
				return '';
		}
	},

	/**
	 * Build canonical combo string: ctrl+alt+shift+meta+<key>
	 */
	buildCombo: function(evt, normalizedKey) {
		if (!evt || !normalizedKey) return '';
		var parts = [];
		if (evt.ctrlKey) parts.push('ctrl');
		if (evt.altKey) parts.push('alt');
		if (evt.shiftKey) parts.push('shift');
		if (evt.metaKey) parts.push('meta');
		parts.push(normalizedKey);
		return parts.join('+');
	},

	/**
	 * Convenience method returning the canonical combo from a KeyboardEvent,
	 * automatically using evt.code fallback for non-ASCII/dead keys.
	 */
	normalizeEvent: function(evt) {
		if (!evt) return '';
		var key = evt.key || '';
		if (key === 'Shift' || key === 'Control' || key === 'Alt' || key === 'Meta') return '';
		var useFallback = key === 'Dead' || key.length !== 1 || /[^\x20-\x7E]/.test(key);
		var normKey = zkforge.keylistener.KeyListener.normalizeKeyFromEvent(evt, useFallback);
		if (!normKey && evt.code) {
			normKey = zkforge.keylistener.KeyListener.normalizeKeyFromEvent(evt, true);
		}
		return zkforge.keylistener.KeyListener.buildCombo(evt, normKey);
	}
});

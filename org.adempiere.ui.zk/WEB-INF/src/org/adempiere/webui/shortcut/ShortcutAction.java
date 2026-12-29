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

import java.util.Objects;

/**
 * Immutable definition of a keyboard shortcut action.
 */
public final class ShortcutAction {

	private final String actionId;
	private final ShortcutScope scope;
	private final String categoryKey;
	private final String labelKey;
	private final String labelFallback;
	private final String defaultBinding;
	private final boolean commitFocus;
	private final boolean allowInInput;
	private final boolean customizable;

	private ShortcutAction(Builder builder) {
		this.actionId = Objects.requireNonNull(builder.actionId, "actionId must not be null");
		this.scope = Objects.requireNonNull(builder.scope, "scope must not be null");
		this.categoryKey = builder.categoryKey != null ? builder.categoryKey : "";
		this.labelKey = builder.labelKey != null ? builder.labelKey : builder.actionId;
		this.labelFallback = builder.labelFallback;
		this.defaultBinding = builder.defaultBinding != null ? ShortcutKeyUtil.normalize(builder.defaultBinding) : "";
		this.commitFocus = builder.commitFocus;
		this.allowInInput = builder.allowInInput;
		this.customizable = builder.customizable;
	}

	/**
	 * @return canonical namespaced action ID (e.g. {@code window.toolbar.save})
	 */
	public String getActionId() {
		return actionId;
	}

	/**
	 * @return dispatch scope for this action
	 */
	public ShortcutScope getScope() {
		return scope;
	}

	/**
	 * @return AD_Message key for the action category
	 */
	public String getCategoryKey() {
		return categoryKey;
	}

	/**
	 * @return AD_Message key for the action label
	 */
	public String getLabelKey() {
		return labelKey;
	}

	/**
	 * @return optional literal fallback label when AD_Message lookup is unavailable (e.g. custom toolbar button name)
	 */
	public String getLabelFallback() {
		return labelFallback;
	}

	/**
	 * @return canonical default key binding, or empty string if unbound by default
	 */
	public String getDefaultBinding() {
		return defaultBinding;
	}

	/**
	 * @return true to flush uncommitted editor input via {@code id.zk.Extend.fakeOnchange} before firing
	 */
	public boolean isCommitFocus() {
		return commitFocus;
	}

	/**
	 * @return true if non-modifier bindings for this action are allowed while focus is inside an editable input
	 */
	public boolean isAllowInInput() {
		return allowInInput;
	}

	/**
	 * @return true if users and administrators may rebind or clear this shortcut
	 */
	public boolean isCustomizable() {
		return customizable;
	}

	public static Builder builder(String actionId, ShortcutScope scope) {
		return new Builder(actionId, scope);
	}

	/**
	 * Fluent builder for {@link ShortcutAction}.
	 */
	public static final class Builder {
		private final String actionId;
		private final ShortcutScope scope;
		private String categoryKey;
		private String labelKey;
		private String labelFallback;
		private String defaultBinding = "";
		private boolean commitFocus;
		private boolean allowInInput;
		private boolean customizable = true;

		private Builder(String actionId, ShortcutScope scope) {
			this.actionId = actionId;
			this.scope = scope;
		}

		public Builder category(String categoryKey) {
			this.categoryKey = categoryKey;
			return this;
		}

		public Builder label(String labelKey) {
			this.labelKey = labelKey;
			return this;
		}

		public Builder labelFallback(String labelFallback) {
			this.labelFallback = labelFallback;
			return this;
		}

		public Builder defaultBinding(String defaultBinding) {
			this.defaultBinding = defaultBinding;
			return this;
		}

		public Builder commitFocus(boolean commitFocus) {
			this.commitFocus = commitFocus;
			return this;
		}

		public Builder allowInInput(boolean allowInInput) {
			this.allowInInput = allowInInput;
			return this;
		}

		public Builder customizable(boolean customizable) {
			this.customizable = customizable;
			return this;
		}

		public ShortcutAction build() {
			return new ShortcutAction(this);
		}
	}
}

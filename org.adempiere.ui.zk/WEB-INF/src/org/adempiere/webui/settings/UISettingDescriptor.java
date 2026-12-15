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
package org.adempiere.webui.settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.compiere.util.ValueNamePair;

/**
 * Immutable descriptor for a curated {@code AD_SysConfig} UI setting.
 */
public final class UISettingDescriptor {

	/**
	 * Editor control type used to render and validate the setting.
	 */
	public enum ValueType {
		BOOLEAN,
		INTEGER,
		STRING,
		CHOICE,
		EDITABLE_CHOICE,
		MULTI_CHOICE,
		COLOR
	}

	/**
	 * Custom validation hook for a setting value before persistence.
	 */
	@FunctionalInterface
	public interface ValueValidator {
		/**
		 * Validate a normalized setting value.
		 * @param ctx context (for translations or dictionary lookups if needed)
		 * @param value normalized value to validate
		 * @return {@code null} (or empty string) if valid, or a user-facing error message if invalid
		 */
		String validate(Properties ctx, String value);
	}

	/**
	 * Indicates when a change to this setting takes effect in the web client.
	 */
	public enum ReloadBehavior {
		IMMEDIATE,
		REOPEN_WINDOW,
		RELOAD_PAGE
	}

	private final String key;
	private final String categoryId;
	private final String groupKey;
	private final String groupName;
	private final String labelKey;
	private final String defaultLabel;
	private final String descriptionKey;
	private final String defaultDescription;
	private final ValueType valueType;
	private final List<ValueNamePair> choices;
	private final String multiChoiceDelimiter;
	private final String defaultValue;
	private final ReloadBehavior reloadBehavior;
	private final Integer minInt;
	private final Integer maxInt;
	private final ValueValidator validator;
	private final int sequence;

	private UISettingDescriptor(Builder builder) {
		this.key = Objects.requireNonNull(builder.key, "key must not be null");
		this.categoryId = Objects.requireNonNull(builder.categoryId, "categoryId must not be null");
		this.groupKey = builder.groupKey;
		this.groupName = builder.groupName != null ? builder.groupName : "General";
		this.labelKey = builder.labelKey;
		this.defaultLabel = Objects.requireNonNull(builder.defaultLabel, "defaultLabel must not be null");
		this.descriptionKey = builder.descriptionKey;
		this.defaultDescription = builder.defaultDescription != null ? builder.defaultDescription : "";
		this.valueType = Objects.requireNonNull(builder.valueType, "valueType must not be null");
		this.choices = builder.choices != null
				? Collections.unmodifiableList(new ArrayList<>(builder.choices))
				: List.of();
		this.multiChoiceDelimiter = builder.multiChoiceDelimiter != null ? builder.multiChoiceDelimiter : ",";
		this.defaultValue = builder.defaultValue;
		this.reloadBehavior = builder.reloadBehavior != null ? builder.reloadBehavior : ReloadBehavior.IMMEDIATE;
		this.minInt = builder.minInt;
		this.maxInt = builder.maxInt;
		this.validator = builder.validator;
		this.sequence = builder.sequence;
	}

	/**
	 * Create a new builder for a setting descriptor.
	 * @param key AD_SysConfig Name
	 * @param categoryId target {@link UISettingCategory#getId()}
	 * @param valueType editor type
	 * @return new builder
	 */
	public static Builder builder(String key, String categoryId, ValueType valueType) {
		return new Builder(key, categoryId, valueType);
	}

	public String getKey() {
		return key;
	}

	public String getCategoryId() {
		return categoryId;
	}

	public String getGroupKey() {
		return groupKey;
	}

	public String getGroupName() {
		return groupName;
	}

	public String getLabelKey() {
		return labelKey;
	}

	public String getDefaultLabel() {
		return defaultLabel;
	}

	public String getDescriptionKey() {
		return descriptionKey;
	}

	public String getDefaultDescription() {
		return defaultDescription;
	}

	public ValueType getValueType() {
		return valueType;
	}

	public List<ValueNamePair> getChoices() {
		return choices;
	}

	/**
	 * @return delimiter used to join and split {@link ValueType#MULTI_CHOICE} values (defaults to {@code ","};
	 *         empty string {@code ""} means single-character/concatenated flags such as {@code "CSU"})
	 */
	public String getMultiChoiceDelimiter() {
		return multiChoiceDelimiter;
	}

	public String getDefaultValue() {
		return defaultValue;
	}

	public ReloadBehavior getReloadBehavior() {
		return reloadBehavior;
	}

	public Integer getMinInt() {
		return minInt;
	}

	public Integer getMaxInt() {
		return maxInt;
	}

	/**
	 * @return optional custom validator invoked before persisting a value, or {@code null}
	 */
	public ValueValidator getValidator() {
		return validator;
	}

	public int getSequence() {
		return sequence;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o)
			return true;
		if (!(o instanceof UISettingDescriptor other))
			return false;
		return key.equals(other.key);
	}

	@Override
	public int hashCode() {
		return key.hashCode();
	}

	@Override
	public String toString() {
		return "UISettingDescriptor[" + key + ", category=" + categoryId + "]";
	}

	/**
	 * Fluent builder for {@link UISettingDescriptor}.
	 */
	public static final class Builder {
		private final String key;
		private final String categoryId;
		private final ValueType valueType;
		private String groupKey;
		private String groupName = "General";
		private String labelKey;
		private String defaultLabel;
		private String descriptionKey;
		private String defaultDescription = "";
		private List<ValueNamePair> choices;
		private String multiChoiceDelimiter = ",";
		private String defaultValue;
		private ReloadBehavior reloadBehavior = ReloadBehavior.IMMEDIATE;
		private Integer minInt;
		private Integer maxInt;
		private ValueValidator validator;
		private int sequence = 100;

		private Builder(String key, String categoryId, ValueType valueType) {
			this.key = key;
			this.categoryId = categoryId;
			this.valueType = valueType;
			this.defaultLabel = key;
		}

		public Builder group(String groupName) {
			this.groupName = groupName;
			return this;
		}

		public Builder group(String groupKey, String defaultGroupName) {
			this.groupKey = groupKey;
			this.groupName = defaultGroupName;
			return this;
		}

		public Builder label(String defaultLabel) {
			this.defaultLabel = defaultLabel;
			return this;
		}

		public Builder label(String labelKey, String defaultLabel) {
			this.labelKey = labelKey;
			this.defaultLabel = defaultLabel;
			return this;
		}

		public Builder description(String defaultDescription) {
			this.defaultDescription = defaultDescription;
			return this;
		}

		public Builder description(String descriptionKey, String defaultDescription) {
			this.descriptionKey = descriptionKey;
			this.defaultDescription = defaultDescription;
			return this;
		}

		public Builder defaultValue(String defaultValue) {
			this.defaultValue = defaultValue;
			return this;
		}

		public Builder choice(String value, String label) {
			if (this.choices == null)
				this.choices = new ArrayList<>();
			this.choices.add(new ValueNamePair(value, label));
			return this;
		}

		public Builder choices(List<ValueNamePair> choices) {
			this.choices = choices != null ? new ArrayList<>(choices) : null;
			return this;
		}

		/**
		 * Set the delimiter used to join and split {@link ValueType#MULTI_CHOICE} values.
		 * Use {@code ""} for concatenated flag characters (e.g. {@code "CSU"}).
		 * @param delimiter delimiter string (defaults to {@code ","})
		 * @return this builder
		 */
		public Builder multiChoiceDelimiter(String delimiter) {
			this.multiChoiceDelimiter = delimiter != null ? delimiter : "";
			return this;
		}

		public Builder reload(ReloadBehavior reloadBehavior) {
			this.reloadBehavior = reloadBehavior;
			return this;
		}

		public Builder range(Integer minInt, Integer maxInt) {
			this.minInt = minInt;
			this.maxInt = maxInt;
			return this;
		}

		/**
		 * Register a custom validation hook evaluated before persisting a value.
		 * @param validator validator returning {@code null} when valid or an error message when invalid
		 * @return this builder
		 */
		public Builder validator(ValueValidator validator) {
			this.validator = validator;
			return this;
		}

		/**
		 * Convenience overload for a context-free validation hook.
		 * @param validator function returning {@code null} when valid or an error message when invalid
		 * @return this builder
		 */
		public Builder validator(Function<String, String> validator) {
			this.validator = validator != null ? (ctx, value) -> validator.apply(value) : null;
			return this;
		}

		/**
		 * Register a regular-expression validation rule.
		 * @param regex full-match regular expression
		 * @param errorMessage user-facing error message when the value does not match
		 * @return this builder
		 */
		public Builder pattern(String regex, String errorMessage) {
			Objects.requireNonNull(regex, "regex must not be null");
			Pattern compiled = Pattern.compile(regex);
			String msg = errorMessage != null ? errorMessage : ("Invalid format (must match " + regex + ")");
			return validator((ctx, value) -> compiled.matcher(value != null ? value : "").matches() ? null : msg);
		}

		public Builder sequence(int sequence) {
			this.sequence = sequence;
			return this;
		}

		public UISettingDescriptor build() {
			return new UISettingDescriptor(this);
		}
	}
}

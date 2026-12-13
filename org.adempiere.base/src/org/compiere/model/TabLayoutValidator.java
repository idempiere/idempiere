/******************************************************************************
 * Copyright (C) 2026 iDempiere Contributors                                  *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 *****************************************************************************/
package org.compiere.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.compiere.util.Util;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

/**
 * Validator and CSS-safety sanitizer for {@link TabLayoutConfig} JSON definitions.
 */
public final class TabLayoutValidator {

	public static final int MIN_COLUMNS = 1;
	public static final int MAX_COLUMNS = 24;
	public static final int MAX_NESTING_DEPTH = 12;

	private static final Set<String> VALID_NODE_TYPES = Set.of(
			TabLayoutNode.TYPE_GRID,
			TabLayoutNode.TYPE_SECTION,
			TabLayoutNode.TYPE_TABS,
			TabLayoutNode.TYPE_TAB,
			TabLayoutNode.TYPE_FIELD,
			TabLayoutNode.TYPE_FIELD_GROUP,
			TabLayoutNode.TYPE_REMAINING,
			TabLayoutNode.TYPE_SPACER,
			TabLayoutNode.TYPE_DIVIDER);

	private static final Set<String> VALID_VARIANTS = Set.of(
			TabLayoutNode.VARIANT_PLAIN,
			TabLayoutNode.VARIANT_LABEL,
			TabLayoutNode.VARIANT_COLLAPSIBLE,
			TabLayoutNode.VARIANT_CARD,
			TabLayoutNode.VARIANT_ACCORDION);

	private static final Set<String> VALID_DENSITIES = Set.of(
			TabLayoutConfig.DENSITY_COMPACT,
			TabLayoutConfig.DENSITY_COMFORTABLE,
			TabLayoutConfig.DENSITY_SPACIOUS);

	private static final Set<String> VALID_LABEL_PLACEMENTS = Set.of(
			TabLayoutConfig.LABEL_LEFT,
			TabLayoutConfig.LABEL_ABOVE,
			TabLayoutConfig.LABEL_NONE);

	private static final Set<String> VALID_UNREFERENCED = Set.of(
			TabLayoutConfig.UNREFERENCED_APPEND,
			TabLayoutConfig.UNREFERENCED_HIDE);

	/** Safe CSS class token list (e.g. "my-card summary_box") */
	private static final Pattern SAFE_SCLASS_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]+(\\s+[a-zA-Z0-9_-]+)*$");

	/** Safe CSS length, pair of lengths, or clamp() expression */
	private static final Pattern SAFE_CSS_LENGTH_PATTERN = Pattern.compile(
			"^(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch))(?:\\s+(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch)))?$|^clamp\\(\\s*(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch))\\s*,\\s*(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch|cqi|vw))\\s*,\\s*(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch))\\s*\\)$");

	/** Safe CSS grid-template-columns track list (rejects ; { } url( expression( /* quotes) */
	private static final Pattern SAFE_COLUMN_TEMPLATE_PATTERN = Pattern.compile(
			"^[0-9a-zA-Z.%(),\\s-]+$");

	private static final Pattern FORBIDDEN_CSS_TOKENS = Pattern.compile(
			"(?i)(url\\s*\\(|expression\\s*\\(|javascript:|@import|/\\*|\\*/|;|\\{|\\}|\"|'|\\\\)");

	private TabLayoutValidator() {
	}

	/**
	 * Result of validating a layout configuration.
	 */
	public static class ValidationResult {
		private final boolean valid;
		private final List<String> errors;
		private final TabLayoutConfig config;

		private ValidationResult(boolean valid, List<String> errors, TabLayoutConfig config) {
			this.valid = valid;
			this.errors = errors;
			this.config = config;
		}

		/**
		 * @return true if valid
		 */
		public boolean isValid() {
			return valid;
		}

		/**
		 * @return list of validation error messages
		 */
		public List<String> getErrors() {
			return errors;
		}

		/**
		 * @return joined error message string
		 */
		public String getErrorMessage() {
			return String.join("; ", errors);
		}

		/**
		 * @return parsed {@link TabLayoutConfig} when valid (or null if input was blank/invalid)
		 */
		public TabLayoutConfig getConfig() {
			return config;
		}
	}

	/**
	 * Parse and validate a JSON layout configuration string.
	 * Blank/null strings are considered valid (no custom JSON layout).
	 * @param json JSON string
	 * @return validation result
	 */
	public static ValidationResult validate(String json) {
		List<String> errors = new ArrayList<>();
		if (Util.isEmpty(json, true)) {
			return new ValidationResult(true, errors, null);
		}

		try {
			JsonElement element = JsonParser.parseString(json);
			if (element == null || !element.isJsonObject()) {
				errors.add("Root JSON value must be an object");
				return new ValidationResult(false, errors, null);
			}
		} catch (JsonSyntaxException e) {
			errors.add("Malformed JSON: " + e.getMessage());
			return new ValidationResult(false, errors, null);
		}

		TabLayoutConfig config;
		try {
			config = TabLayoutConfig.fromJson(json);
		} catch (JsonSyntaxException e) {
			errors.add("Invalid layout structure: " + e.getMessage());
			return new ValidationResult(false, errors, null);
		}

		if (config == null) {
			errors.add("Root JSON object could not be parsed");
			return new ValidationResult(false, errors, null);
		}

		validateConfig(config, errors);
		return new ValidationResult(errors.isEmpty(), errors, errors.isEmpty() ? config : null);
	}

	/**
	 * Validate an already-parsed {@link TabLayoutConfig} object.
	 * @param config layout config
	 * @return validation result
	 */
	public static ValidationResult validate(TabLayoutConfig config) {
		List<String> errors = new ArrayList<>();
		if (config == null) {
			return new ValidationResult(true, errors, null);
		}
		validateConfig(config, errors);
		return new ValidationResult(errors.isEmpty(), errors, errors.isEmpty() ? config : null);
	}

	private static void validateConfig(TabLayoutConfig config, List<String> errors) {
		if (config.getVersion() != null && config.getVersion().intValue() != TabLayoutConfig.CURRENT_VERSION) {
			errors.add("Unsupported version: " + config.getVersion() + " (expected " + TabLayoutConfig.CURRENT_VERSION + ")");
		}
		if (config.getColumns() != null && (config.getColumns() < MIN_COLUMNS || config.getColumns() > MAX_COLUMNS)) {
			errors.add("columns must be between " + MIN_COLUMNS + " and " + MAX_COLUMNS);
		}
		if (!Util.isEmpty(config.getColumnTemplate()) && !isSafeColumnTemplate(config.getColumnTemplate())) {
			errors.add("Invalid columnTemplate CSS value");
		}
		if (!Util.isEmpty(config.getGap()) && !isSafeCssLength(config.getGap())) {
			errors.add("Invalid gap CSS value: " + config.getGap());
		}
		if (!Util.isEmpty(config.getDensity()) && !VALID_DENSITIES.contains(config.getDensity())) {
			errors.add("Invalid density: " + config.getDensity());
		}
		if (!Util.isEmpty(config.getLabelPlacement()) && !VALID_LABEL_PLACEMENTS.contains(config.getLabelPlacement())) {
			errors.add("Invalid labelPlacement: " + config.getLabelPlacement());
		}
		if (!Util.isEmpty(config.getLabelWidth()) && !isSafeCssLength(config.getLabelWidth())) {
			errors.add("Invalid labelWidth CSS value: " + config.getLabelWidth());
		}
		if (!Util.isEmpty(config.getUnreferencedFields()) && !VALID_UNREFERENCED.contains(config.getUnreferencedFields())) {
			errors.add("Invalid unreferencedFields: " + config.getUnreferencedFields());
		}

		if (config.getBreakpoints() != null) {
			for (Map.Entry<String, TabLayoutBreakpoint> entry : config.getBreakpoints().entrySet()) {
				String key = entry.getKey();
				TabLayoutBreakpoint bp = entry.getValue();
				if (bp == null)
					continue;
				if (bp.getMaxWidth() != null && (bp.getMaxWidth() < 100 || bp.getMaxWidth() > 10000)) {
					errors.add("breakpoints." + key + ".maxWidth must be between 100 and 10000");
				}
				if (bp.getColumns() != null && (bp.getColumns() < MIN_COLUMNS || bp.getColumns() > MAX_COLUMNS)) {
					errors.add("breakpoints." + key + ".columns must be between " + MIN_COLUMNS + " and " + MAX_COLUMNS);
				}
				if (!Util.isEmpty(bp.getLabelPlacement()) && !VALID_LABEL_PLACEMENTS.contains(bp.getLabelPlacement())) {
					errors.add("breakpoints." + key + ".labelPlacement is invalid: " + bp.getLabelPlacement());
				}
			}
		}

		if (config.getItems() != null) {
			for (int i = 0; i < config.getItems().size(); i++) {
				validateNode(config.getItems().get(i), "items[" + i + "]", 1, errors);
			}
		}
	}

	private static void validateNode(TabLayoutNode node, String path, int depth, List<String> errors) {
		if (node == null) {
			errors.add(path + " must not be null");
			return;
		}
		if (depth > MAX_NESTING_DEPTH) {
			errors.add(path + " exceeds maximum nesting depth (" + MAX_NESTING_DEPTH + ")");
			return;
		}
		if (Util.isEmpty(node.getType()) || !VALID_NODE_TYPES.contains(node.getType())) {
			errors.add(path + ".type is invalid: " + node.getType());
			return;
		}

		if (TabLayoutNode.TYPE_SECTION.equals(node.getType())
				&& !Util.isEmpty(node.getVariant())
				&& !VALID_VARIANTS.contains(node.getVariant())) {
			errors.add(path + ".variant is invalid: " + node.getVariant());
		}
		if (TabLayoutNode.TYPE_FIELD.equals(node.getType()) && Util.isEmpty(node.getColumnName(), true)) {
			errors.add(path + ".columnName is required for field nodes");
		}
		if (TabLayoutNode.TYPE_FIELD_GROUP.equals(node.getType())
				&& Util.isEmpty(node.getFieldGroupUU(), true)
				&& Util.isEmpty(node.getFieldGroup(), true)) {
			errors.add(path + " requires fieldGroupUU or fieldGroup for fieldGroup nodes");
		}
		if (node.getColumns() != null && (node.getColumns() < MIN_COLUMNS || node.getColumns() > MAX_COLUMNS)) {
			errors.add(path + ".columns must be between " + MIN_COLUMNS + " and " + MAX_COLUMNS);
		}
		if (node.getColStart() != null && (node.getColStart() < MIN_COLUMNS || node.getColStart() > MAX_COLUMNS)) {
			errors.add(path + ".colStart must be between " + MIN_COLUMNS + " and " + MAX_COLUMNS);
		}
		if (node.getColSpan() != null && (node.getColSpan() < MIN_COLUMNS || node.getColSpan() > MAX_COLUMNS)) {
			errors.add(path + ".colSpan must be between " + MIN_COLUMNS + " and " + MAX_COLUMNS);
		}
		if (node.getRowSpan() != null && (node.getRowSpan() < MIN_COLUMNS || node.getRowSpan() > MAX_COLUMNS)) {
			errors.add(path + ".rowSpan must be between " + MIN_COLUMNS + " and " + MAX_COLUMNS);
		}
		if (!Util.isEmpty(node.getColumnTemplate()) && !isSafeColumnTemplate(node.getColumnTemplate())) {
			errors.add(path + ".columnTemplate is not a safe CSS track template");
		}
		if (!Util.isEmpty(node.getGap()) && !isSafeCssLength(node.getGap())) {
			errors.add(path + ".gap is not a safe CSS length: " + node.getGap());
		}
		if (!Util.isEmpty(node.getLabelPlacement()) && !VALID_LABEL_PLACEMENTS.contains(node.getLabelPlacement())) {
			errors.add(path + ".labelPlacement is invalid: " + node.getLabelPlacement());
		}
		if (!Util.isEmpty(node.getLabelWidth()) && !isSafeCssLength(node.getLabelWidth())) {
			errors.add(path + ".labelWidth is not a safe CSS length: " + node.getLabelWidth());
		}
		if (!Util.isEmpty(node.getSclass()) && !isSafeSclass(node.getSclass())) {
			errors.add(path + ".sclass contains invalid CSS class characters: " + node.getSclass());
		}

		if (node.getItems() != null) {
			for (int i = 0; i < node.getItems().size(); i++) {
				TabLayoutNode child = node.getItems().get(i);
				if (TabLayoutNode.TYPE_TABS.equals(node.getType())
						&& child != null
						&& !TabLayoutNode.TYPE_TAB.equals(child.getType())) {
					errors.add(path + ".items[" + i + "] inside tabs must have type 'tab'");
				}
				validateNode(child, path + ".items[" + i + "]", depth + 1, errors);
			}
		}
	}

	/**
	 * Check whether a CSS class list is safe to emit into a component's sclass attribute.
	 * @param sclass space-separated CSS class tokens
	 * @return true if safe
	 */
	public static boolean isSafeSclass(String sclass) {
		if (Util.isEmpty(sclass, true))
			return false;
		return SAFE_SCLASS_PATTERN.matcher(sclass.trim()).matches();
	}

	/**
	 * Check whether a CSS length or clamp() value is safe to emit into a CSS custom property.
	 * @param value CSS length string
	 * @return true if safe
	 */
	public static boolean isSafeCssLength(String value) {
		if (Util.isEmpty(value, true))
			return false;
		String trimmed = value.trim();
		if (FORBIDDEN_CSS_TOKENS.matcher(trimmed).find())
			return false;
		return SAFE_CSS_LENGTH_PATTERN.matcher(trimmed).matches();
	}

	/**
	 * Check whether a CSS grid-template-columns value is safe to emit into a CSS custom property.
	 * @param value CSS track template
	 * @return true if safe
	 */
	public static boolean isSafeColumnTemplate(String value) {
		if (Util.isEmpty(value, true))
			return false;
		String trimmed = value.trim();
		if (FORBIDDEN_CSS_TOKENS.matcher(trimmed).find())
			return false;
		return SAFE_COLUMN_TEMPLATE_PATTERN.matcher(trimmed).matches();
	}
}

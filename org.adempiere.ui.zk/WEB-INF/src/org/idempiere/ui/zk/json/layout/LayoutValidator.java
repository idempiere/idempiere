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
package org.idempiere.ui.zk.json.layout;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.compiere.util.Util;

import com.google.gson.JsonParseException;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

/**
 * Validator and CSS-safety sanitizer for {@link LayoutConfig} JSON definitions.
 */
public final class LayoutValidator {

	public static final int MIN_COLUMNS = 1;
	public static final int MAX_COLUMNS = 24;
	public static final int MAX_NESTING_DEPTH = 12;
	/** Maximum raw JSON object/array nesting depth permitted before invoking Gson parser */
	private static final int MAX_JSON_STRUCTURAL_DEPTH = MAX_NESTING_DEPTH * 4;
	/** PostgreSQL JSONB numeric limits (131,072 digits before decimal point, 16,383 after, |exp| < INT_MAX/2) */
	private static final int PG_NUMERIC_MAX_INT_DIGITS = 131072;
	private static final int PG_NUMERIC_MAX_FRAC_DIGITS = 16383;
	private static final int PG_NUMERIC_MAX_EXPONENT = Integer.MAX_VALUE / 2 - 1;
	/** Maximum raw numeric literal length supported (kept safely below Gson JsonReader's 1024-char buffer) */
	public static final int MAX_JSON_NUMBER_LENGTH = 1000;
	/** Strict RFC 8259 JSON number grammar */
	private static final Pattern STRICT_JSON_NUMBER_PATTERN = Pattern.compile(
			"^-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?$");

	private static final Set<String> VALID_NODE_TYPES = Set.of(
			LayoutNode.TYPE_GRID,
			LayoutNode.TYPE_SECTION,
			LayoutNode.TYPE_TABS,
			LayoutNode.TYPE_TAB,
			LayoutNode.TYPE_FIELD,
			LayoutNode.TYPE_FIELD_GROUP,
			LayoutNode.TYPE_REMAINING,
			LayoutNode.TYPE_SPACER,
			LayoutNode.TYPE_DIVIDER);

	private static final Set<String> DISPLAY_LOGIC_NODE_TYPES = Set.of(
			LayoutNode.TYPE_GRID,
			LayoutNode.TYPE_SECTION,
			LayoutNode.TYPE_TABS,
			LayoutNode.TYPE_TAB,
			LayoutNode.TYPE_REMAINING);

	private static final Set<String> CONTAINER_NODE_TYPES = Set.of(
			LayoutNode.TYPE_GRID,
			LayoutNode.TYPE_SECTION,
			LayoutNode.TYPE_TABS,
			LayoutNode.TYPE_TAB);

	private static final Set<String> VALID_VARIANTS = Set.of(
			LayoutNode.VARIANT_PLAIN,
			LayoutNode.VARIANT_LABEL,
			LayoutNode.VARIANT_COLLAPSIBLE,
			LayoutNode.VARIANT_CARD,
			LayoutNode.VARIANT_ACCORDION);

	private static final Set<String> VALID_DENSITIES = Set.of(
			LayoutConfig.DENSITY_COMPACT,
			LayoutConfig.DENSITY_COMFORTABLE,
			LayoutConfig.DENSITY_SPACIOUS);

	private static final Set<String> VALID_LABEL_PLACEMENTS = Set.of(
			LayoutConfig.LABEL_LEFT,
			LayoutConfig.LABEL_ABOVE,
			LayoutConfig.LABEL_NONE);

	private static final Set<String> VALID_UNREFERENCED = Set.of(
			LayoutConfig.UNREFERENCED_APPEND,
			LayoutConfig.UNREFERENCED_HIDE);

	private static final Set<String> VALID_MOBILE_MODES = Set.of(
			LayoutConfig.MOBILE_MODE_RESPONSIVE,
			LayoutConfig.MOBILE_MODE_RELATIONAL,
			LayoutConfig.MOBILE_MODE_LEGACY);

	/** Safe CSS class token list (e.g. "my-card summary_box") */
	private static final Pattern SAFE_SCLASS_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]+([ \\t]+[a-zA-Z0-9_-]+)*$");

	/** Safe CSS length, pair of lengths, or clamp() expression (for gap) */
	private static final Pattern SAFE_CSS_LENGTH_PATTERN = Pattern.compile(
			"^(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch))(?:[ \\t]+(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch)))?$|^clamp\\([ \\t]*(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch))[ \\t]*,[ \\t]*(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch|cqi|vw))[ \\t]*,[ \\t]*(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch))[ \\t]*\\)$");

	/** Safe single CSS length or clamp() expression (for single-track lengths such as labelWidth) */
	private static final Pattern SAFE_SINGLE_CSS_LENGTH_PATTERN = Pattern.compile(
			"^(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch))$|^clamp\\([ \\t]*(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch))[ \\t]*,[ \\t]*(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch|cqi|vw))[ \\t]*,[ \\t]*(?:0|\\d+(?:\\.\\d+)?(?:px|rem|em|%|ch))[ \\t]*\\)$");

	/** Maximum allowed length for a CSS columnTemplate value */
	public static final int MAX_COLUMN_TEMPLATE_LENGTH = 256;
	/** Maximum parenthesis nesting depth for a CSS columnTemplate value */
	private static final int MAX_COLUMN_TEMPLATE_PAREN_DEPTH = 6;
	/** Allowlisted CSS track functions in columnTemplate */
	private static final Set<String> ALLOWED_COLUMN_TEMPLATE_FUNCTIONS = Set.of(
			"repeat", "minmax", "fit-content", "clamp", "min", "max", "calc");

	/** Safe CSS grid-template-columns track list (rejects ; { } url( expression( /* quotes) */
	private static final Pattern SAFE_COLUMN_TEMPLATE_PATTERN = Pattern.compile(
			"^[0-9a-zA-Z.%(), \\t+\\-*/]+$");

	private static final Pattern FORBIDDEN_CSS_TOKENS = Pattern.compile(
			"(?i)(url\\s*\\(|expression\\s*\\(|javascript:|@import|/\\*|\\*/|;|\\{|\\}|\"|'|\\\\)");

	private LayoutValidator() {
	}

	/**
	 * Result of validating a layout configuration.
	 */
	public static class ValidationResult {
		private final boolean valid;
		private final List<String> errors;
		private final LayoutConfig config;

		private ValidationResult(boolean valid, List<String> errors, LayoutConfig config) {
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
		 * @return parsed {@link LayoutConfig} when valid (or null if input was blank/invalid)
		 */
		public LayoutConfig getConfig() {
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

		if (!validateStrictJsonSyntaxAndDepth(json, errors)) {
			return new ValidationResult(false, errors, null);
		}

		LayoutConfig config;
		try {
			config = LayoutConfig.fromJson(json);
		} catch (JsonParseException e) {
			errors.add("Invalid layout structure: " + sanitizeForError(e.getMessage()));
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
	 * Iteratively validate strict RFC 8259 JSON syntax (matching PostgreSQL JSONB) and
	 * bound structural nesting depth before invoking Gson's recursive tree/object binding.
	 */
	private static boolean validateStrictJsonSyntaxAndDepth(String json, List<String> errors) {
		if (!validateStrictJsonLexicalRules(json, errors)) {
			return false;
		}
		try (JsonReader reader = new JsonReader(new StringReader(json))) {
			reader.setLenient(false);
			if (reader.peek() != JsonToken.BEGIN_OBJECT) {
				errors.add("Root JSON value must be an object");
				return false;
			}
			int depth = 0;
			while (true) {
				JsonToken token = reader.peek();
				switch (token) {
					case BEGIN_OBJECT -> {
						depth++;
						if (depth > MAX_JSON_STRUCTURAL_DEPTH) {
							errors.add("JSON exceeds maximum nesting depth (" + MAX_NESTING_DEPTH + ")");
							return false;
						}
						reader.beginObject();
					}
					case END_OBJECT -> {
						reader.endObject();
						depth--;
					}
					case BEGIN_ARRAY -> {
						depth++;
						if (depth > MAX_JSON_STRUCTURAL_DEPTH) {
							errors.add("JSON exceeds maximum nesting depth (" + MAX_NESTING_DEPTH + ")");
							return false;
						}
						reader.beginArray();
					}
					case END_ARRAY -> {
						reader.endArray();
						depth--;
					}
					case NAME -> {
						if (!validateJsonbSafeString(reader.nextName(), errors)) {
							return false;
						}
					}
					case STRING -> {
						if (!validateJsonbSafeString(reader.nextString(), errors)) {
							return false;
						}
					}
					case NUMBER -> {
						if (!validateJsonbSafeNumber(reader.nextString(), errors)) {
							return false;
						}
					}
					case BOOLEAN -> reader.nextBoolean();
					case NULL -> reader.nextNull();
					case END_DOCUMENT -> {
						return true;
					}
				}
			}
		} catch (IOException | JsonParseException | IllegalStateException | NumberFormatException e) {
			errors.add("Malformed JSON: " + sanitizeForError(e.getMessage()));
			return false;
		}
	}

	/**
	 * Validate a raw JSON number token against RFC 8259 grammar and PostgreSQL JSONB
	 * {@code numeric} range/scale limits without lossy {@code double} conversion.
	 */
	private static boolean validateJsonbSafeNumber(String raw, List<String> errors) {
		if (raw == null || !STRICT_JSON_NUMBER_PATTERN.matcher(raw).matches()) {
			errors.add("Malformed JSON: invalid number");
			return false;
		}
		int eIdx = raw.indexOf('e');
		if (eIdx < 0) {
			eIdx = raw.indexOf('E');
		}
		String mantissa = eIdx >= 0 ? raw.substring(0, eIdx) : raw;
		if (mantissa.startsWith("-")) {
			mantissa = mantissa.substring(1);
		}

		long exp = 0;
		if (eIdx >= 0) {
			String expStr = raw.substring(eIdx + 1);
			boolean negExp = false;
			int expPos = 0;
			if (expStr.charAt(0) == '-') {
				negExp = true;
				expPos = 1;
			} else if (expStr.charAt(0) == '+') {
				expPos = 1;
			}
			while (expPos < expStr.length() && expStr.charAt(expPos) == '0') {
				expPos++;
			}
			if (expPos < expStr.length()) {
				String sigExp = expStr.substring(expPos);
				if (sigExp.length() > 10) {
					errors.add("Malformed JSON: numeric exponent out of range");
					return false;
				}
				exp = Long.parseLong(sigExp);
				if (negExp) {
					exp = -exp;
				}
				if (exp < -PG_NUMERIC_MAX_EXPONENT || exp > PG_NUMERIC_MAX_EXPONENT) {
					errors.add("Malformed JSON: numeric exponent out of range");
					return false;
				}
			}
		}

		int dotIdx = mantissa.indexOf('.');
		String intPart = dotIdx >= 0 ? mantissa.substring(0, dotIdx) : mantissa;
		String fracPart = dotIdx >= 0 ? mantissa.substring(dotIdx + 1) : "";

		long dscale = fracPart.length() - exp;
		if (dscale > PG_NUMERIC_MAX_FRAC_DIGITS) {
			errors.add("Malformed JSON: numeric scale exceeds PostgreSQL JSONB limit (" + PG_NUMERIC_MAX_FRAC_DIGITS + ")");
			return false;
		}

		long digitsBeforeDecimal = 0;
		int firstNonZero = -1;
		for (int i = 0; i < intPart.length(); i++) {
			if (intPart.charAt(i) != '0') {
				firstNonZero = i;
				break;
			}
		}
		if (firstNonZero >= 0) {
			digitsBeforeDecimal = (intPart.length() - firstNonZero) + exp;
		} else {
			for (int i = 0; i < fracPart.length(); i++) {
				if (fracPart.charAt(i) != '0') {
					firstNonZero = i;
					break;
				}
			}
			if (firstNonZero >= 0) {
				digitsBeforeDecimal = -firstNonZero + exp;
			}
		}
		if (digitsBeforeDecimal > PG_NUMERIC_MAX_INT_DIGITS) {
			errors.add("Malformed JSON: numeric magnitude exceeds PostgreSQL JSONB limit (" + PG_NUMERIC_MAX_INT_DIGITS + " digits)");
			return false;
		}
		return true;
	}

	/**
	 * Reject decoded strings that PostgreSQL JSONB cannot store ({@code \u0000} and unpaired UTF-16 surrogates).
	 */
	private static boolean validateJsonbSafeString(String value, List<String> errors) {
		if (value == null) {
			return true;
		}
		int len = value.length();
		for (int i = 0; i < len; i++) {
			char c = value.charAt(i);
			if (c == '\u0000') {
				errors.add("Malformed JSON: string contains unsupported null character (\\u0000)");
				return false;
			}
			if (Character.isHighSurrogate(c)) {
				if (i + 1 >= len || !Character.isLowSurrogate(value.charAt(i + 1))) {
					errors.add("Malformed JSON: string contains unpaired UTF-16 high surrogate");
					return false;
				}
				i++; // consume valid low surrogate pair
			} else if (Character.isLowSurrogate(c)) {
				errors.add("Malformed JSON: string contains unpaired UTF-16 low surrogate");
				return false;
			}
		}
		return true;
	}

	/**
	 * Enforce RFC 8259 / PostgreSQL JSONB lexical rules that Gson 2.9's {@code setLenient(false)}
	 * does not reject:
	 * <ul>
	 *   <li>No unescaped control characters (U+0000–U+001F) inside strings</li>
	 *   <li>Only RFC 8259 escape sequences inside strings</li>
	 *   <li>Only lowercase {@code true}, {@code false}, {@code null} keywords outside strings</li>
	 * </ul>
	 */
	private static boolean validateStrictJsonLexicalRules(String json, List<String> errors) {
		int len = json.length();
		int i = 0;
		while (i < len) {
			char c = json.charAt(i);
			if (c == '"') {
				i++;
				boolean closed = false;
				while (i < len) {
					char sc = json.charAt(i);
					if (sc < 0x20) {
						errors.add("Malformed JSON: unescaped control character in string");
						return false;
					}
					if (sc == '\\') {
						if (i + 1 >= len) {
							errors.add("Malformed JSON: unterminated escape sequence in string");
							return false;
						}
						char esc = json.charAt(i + 1);
						switch (esc) {
							case '"', '\\', '/', 'b', 'f', 'n', 'r', 't' -> i += 2;
							case 'u' -> {
								if (i + 5 >= len
										|| !isHexDigit(json.charAt(i + 2))
										|| !isHexDigit(json.charAt(i + 3))
										|| !isHexDigit(json.charAt(i + 4))
										|| !isHexDigit(json.charAt(i + 5))) {
									errors.add("Malformed JSON: invalid unicode escape in string");
									return false;
								}
								i += 6;
							}
							default -> {
								errors.add("Malformed JSON: invalid escape sequence in string");
								return false;
							}
						}
					} else if (sc == '"') {
						i++;
						closed = true;
						break;
					} else {
						i++;
					}
				}
				if (!closed) {
					errors.add("Malformed JSON: unterminated string literal");
					return false;
				}
			} else if (c == '-' || (c >= '0' && c <= '9')) {
				int start = i;
				i++;
				while (i < len) {
					char nc = json.charAt(i);
					if ((nc >= '0' && nc <= '9') || nc == '.' || nc == 'e' || nc == 'E' || nc == '+' || nc == '-') {
						i++;
					} else {
						break;
					}
				}
				if (i - start > MAX_JSON_NUMBER_LENGTH) {
					String numToken = json.substring(start, i);
					if (STRICT_JSON_NUMBER_PATTERN.matcher(numToken).matches()) {
						errors.add("Numeric literal exceeds maximum supported length (" + MAX_JSON_NUMBER_LENGTH + " characters)");
					} else {
						errors.add("Malformed JSON: invalid number");
					}
					return false;
				}
			} else if (Character.isLetter(c)) {
				int start = i;
				while (i < len && Character.isLetter(json.charAt(i))) {
					i++;
				}
				String keyword = json.substring(start, i);
				if (!"true".equals(keyword) && !"false".equals(keyword) && !"null".equals(keyword)) {
					errors.add("Malformed JSON: invalid keyword '" + sanitizeForError(keyword) + "' (must be lowercase true, false, or null)");
					return false;
				}
			} else if (c == ' ' || c == '\t' || c == '\n' || c == '\r'
					|| c == '{' || c == '}' || c == '[' || c == ']' || c == ':' || c == ',') {
				i++;
			} else {
				errors.add("Malformed JSON: unexpected character outside string");
				return false;
			}
		}
		return true;
	}

	private static boolean isHexDigit(char c) {
		return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
	}

	/**
	 * Sanitize untrusted text before including it in validation error messages so plain-text
	 * callers remain free of HTML entities while HTML-capable dialogs cannot interpret markup.
	 */
	private static String sanitizeForError(String text) {
		if (text == null) {
			return "";
		}
		int limit = Math.min(text.length(), 80);
		StringBuilder sb = new StringBuilder(limit);
		for (int i = 0; i < limit; i++) {
			char c = text.charAt(i);
			if (c == '<' || c == '>' || c == '&' || c == '"' || c == '\'' || c < 0x20 || c == 0x7F) {
				sb.append(' ');
			} else {
				sb.append(c);
			}
		}
		if (text.length() > limit) {
			sb.append("...");
		}
		return sb.toString().trim();
	}

	/**
	 * Validate an already-parsed {@link LayoutConfig} object.
	 * @param config layout config
	 * @return validation result
	 */
	public static ValidationResult validate(LayoutConfig config) {
		List<String> errors = new ArrayList<>();
		if (config == null) {
			return new ValidationResult(true, errors, null);
		}
		validateConfig(config, errors);
		return new ValidationResult(errors.isEmpty(), errors, errors.isEmpty() ? config : null);
	}

	private static void validateConfig(LayoutConfig config, List<String> errors) {
		if (config.getVersion() != null && config.getVersion().intValue() != LayoutConfig.CURRENT_VERSION) {
			errors.add("Unsupported version: " + config.getVersion() + " (expected " + LayoutConfig.CURRENT_VERSION + ")");
		}
		if (config.getColumns() != null && (config.getColumns() < MIN_COLUMNS || config.getColumns() > MAX_COLUMNS)) {
			errors.add("columns must be between " + MIN_COLUMNS + " and " + MAX_COLUMNS);
		}
		if (!Util.isEmpty(config.getColumnTemplate()) && !isSafeColumnTemplate(config.getColumnTemplate())) {
			errors.add("Invalid columnTemplate CSS value");
		}
		if (!Util.isEmpty(config.getGap()) && !isSafeCssLength(config.getGap())) {
			errors.add("Invalid gap CSS value");
		}
		if (!Util.isEmpty(config.getDensity()) && !VALID_DENSITIES.contains(config.getDensity())) {
			errors.add("Invalid density (expected compact, comfortable, or spacious)");
		}
		if (!Util.isEmpty(config.getLabelPlacement()) && !VALID_LABEL_PLACEMENTS.contains(config.getLabelPlacement())) {
			errors.add("Invalid labelPlacement (expected left, above, or none)");
		}
		if (!Util.isEmpty(config.getLabelWidth()) && !isSafeSingleCssLength(config.getLabelWidth())) {
			errors.add("Invalid labelWidth CSS value");
		}
		if (!Util.isEmpty(config.getUnreferencedFields()) && !VALID_UNREFERENCED.contains(config.getUnreferencedFields())) {
			errors.add("Invalid unreferencedFields (expected append or hide)");
		}
		if (config.getMobileMode() != null && !VALID_MOBILE_MODES.contains(config.getMobileMode())) {
			errors.add("Invalid mobileMode (expected responsive, relational, or legacy)");
		}

		if (config.getBreakpoints() != null) {
			List<Map.Entry<String, LayoutBreakpoint>> columnBreakpoints = new ArrayList<>();
			List<Map.Entry<String, LayoutBreakpoint>> labelPlacementBreakpoints = new ArrayList<>();
			for (Map.Entry<String, LayoutBreakpoint> entry : config.getBreakpoints().entrySet()) {
				String key = entry.getKey();
				if (Util.isEmpty(key, true)) {
					errors.add("breakpoints key must not be empty");
					continue;
				}
				String safeKey = sanitizeForError(key);
				LayoutBreakpoint bp = entry.getValue();
				if (bp == null) {
					errors.add("breakpoints." + safeKey + " must not be null");
					continue;
				}
				boolean validWidth = true;
				if (bp.getMaxWidth() == null) {
					errors.add("breakpoints." + safeKey + ".maxWidth is required");
					validWidth = false;
				} else if (bp.getMaxWidth() < 100 || bp.getMaxWidth() > 10000) {
					errors.add("breakpoints." + safeKey + ".maxWidth must be between 100 and 10000");
					validWidth = false;
				}
				boolean validCols = true;
				if (bp.getColumns() != null && (bp.getColumns() < MIN_COLUMNS || bp.getColumns() > MAX_COLUMNS)) {
					errors.add("breakpoints." + safeKey + ".columns must be between " + MIN_COLUMNS + " and " + MAX_COLUMNS);
					validCols = false;
				}
				boolean validLabelPlacement = true;
				if (!Util.isEmpty(bp.getLabelPlacement()) && !VALID_LABEL_PLACEMENTS.contains(bp.getLabelPlacement())) {
					errors.add("breakpoints." + safeKey + ".labelPlacement is invalid (expected left, above, or none)");
					validLabelPlacement = false;
				}
				if (validWidth && validCols && bp.getMaxWidth() != null && bp.getColumns() != null) {
					columnBreakpoints.add(entry);
				}
				if (validWidth && validLabelPlacement && bp.getMaxWidth() != null && !Util.isEmpty(bp.getLabelPlacement())) {
					labelPlacementBreakpoints.add(entry);
				}
			}
			// Column caps must be non-increasing as maxWidth decreases
			columnBreakpoints.sort(Comparator.<Map.Entry<String, LayoutBreakpoint>>comparingInt(e -> e.getValue().getMaxWidth()).reversed()
					.thenComparing(Map.Entry::getKey));
			String prevKey = null;
			int prevWidth = Integer.MAX_VALUE;
			int prevCols = Integer.MAX_VALUE;
			for (Map.Entry<String, LayoutBreakpoint> entry : columnBreakpoints) {
				String key = sanitizeForError(entry.getKey());
				int width = entry.getValue().getMaxWidth();
				int cols = entry.getValue().getColumns();
				if (prevKey != null) {
					if (width == prevWidth && cols != prevCols) {
						errors.add("breakpoints." + key + " has duplicate maxWidth " + width + " with conflicting columns");
					} else if (width < prevWidth && cols > prevCols) {
						errors.add("breakpoints." + key + ".columns (" + cols + ") must not exceed wider breakpoint "
								+ prevKey + ".columns (" + prevCols + ")");
					}
				}
				if (cols <= prevCols) {
					prevKey = key;
					prevWidth = width;
					prevCols = cols;
				}
			}
			// Equal-width breakpoints must not specify conflicting labelPlacement values
			labelPlacementBreakpoints.sort(Comparator.<Map.Entry<String, LayoutBreakpoint>>comparingInt(e -> e.getValue().getMaxWidth()).reversed()
					.thenComparing(Map.Entry::getKey));
			int prevLpWidth = Integer.MAX_VALUE;
			String prevLp = null;
			for (Map.Entry<String, LayoutBreakpoint> entry : labelPlacementBreakpoints) {
				int width = entry.getValue().getMaxWidth();
				String lp = entry.getValue().getLabelPlacement();
				if (width == prevLpWidth && !lp.equals(prevLp)) {
					errors.add("breakpoints." + sanitizeForError(entry.getKey()) + " has duplicate maxWidth " + width + " with conflicting labelPlacement");
				} else if (width != prevLpWidth) {
					prevLpWidth = width;
					prevLp = lp;
				}
			}
		}

		if (config.getItems() != null) {
			Set<String> seenFieldColumns = new HashSet<>();
			for (int i = 0; i < config.getItems().size(); i++) {
				validateNode(config.getItems().get(i), null, "items[" + i + "]", 1, seenFieldColumns, errors);
			}
		}
	}

	private static void validateNode(LayoutNode node, String parentType, String path, int depth,
			Set<String> seenFieldColumns, List<String> errors) {
		if (node == null) {
			errors.add(path + " must not be null");
			return;
		}
		if (depth > MAX_NESTING_DEPTH) {
			errors.add(path + " exceeds maximum nesting depth (" + MAX_NESTING_DEPTH + ")");
			return;
		}
		if (Util.isEmpty(node.getType()) || !VALID_NODE_TYPES.contains(node.getType())) {
			errors.add(path + ".type is invalid");
			return;
		}
		if (LayoutNode.TYPE_TAB.equals(node.getType()) && !LayoutNode.TYPE_TABS.equals(parentType)) {
			errors.add(path + " of type 'tab' must be a direct child of a 'tabs' node");
		}

		if (LayoutNode.TYPE_SECTION.equals(node.getType())
				&& !Util.isEmpty(node.getVariant())
				&& !VALID_VARIANTS.contains(node.getVariant())) {
			errors.add(path + ".variant is invalid");
		}
		if (LayoutNode.TYPE_FIELD.equals(node.getType())) {
			if (Util.isEmpty(node.getColumnName(), true)) {
				errors.add(path + ".columnName is required for field nodes");
			} else {
				String key = node.getColumnName().trim().toLowerCase(Locale.ROOT);
				if (!seenFieldColumns.add(key)) {
					errors.add(path + ".columnName is duplicated: " + sanitizeForError(node.getColumnName()));
				}
			}
		}
		if (LayoutNode.TYPE_FIELD_GROUP.equals(node.getType())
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
			errors.add(path + ".gap is not a safe CSS length");
		}
		if (!Util.isEmpty(node.getLabelPlacement()) && !VALID_LABEL_PLACEMENTS.contains(node.getLabelPlacement())) {
			errors.add(path + ".labelPlacement is invalid (expected left, above, or none)");
		}
		if (!Util.isEmpty(node.getLabelWidth()) && !isSafeSingleCssLength(node.getLabelWidth())) {
			errors.add(path + ".labelWidth is not a safe CSS length");
		}
		if (!Util.isEmpty(node.getSclass()) && !isSafeSclass(node.getSclass())) {
			errors.add(path + ".sclass contains invalid CSS class characters");
		}
		if (!Util.isEmpty(node.getDisplayLogic(), true) && !DISPLAY_LOGIC_NODE_TYPES.contains(node.getType())) {
			errors.add(path + ".displayLogic is not supported on '" + node.getType()
					+ "' nodes (use AD_Field Display Logic for fields)");
		}

		if (node.getItems() != null) {
			if (!CONTAINER_NODE_TYPES.contains(node.getType())) {
				if (!node.getItems().isEmpty()) {
					errors.add(path + ".items is not supported on '" + node.getType() + "' nodes");
				}
			} else {
				boolean isAccordion = LayoutNode.TYPE_SECTION.equals(node.getType())
						&& LayoutNode.VARIANT_ACCORDION.equals(node.getVariant());
				for (int i = 0; i < node.getItems().size(); i++) {
					LayoutNode child = node.getItems().get(i);
					if (LayoutNode.TYPE_TABS.equals(node.getType())
							&& child != null
							&& !LayoutNode.TYPE_TAB.equals(child.getType())) {
						errors.add(path + ".items[" + i + "] inside tabs must have type 'tab'");
					}
					if (isAccordion && child != null) {
						if (!LayoutNode.TYPE_SECTION.equals(child.getType())) {
							errors.add(path + ".items[" + i + "] inside an accordion must have type 'section'");
						} else if (LayoutNode.VARIANT_ACCORDION.equals(child.getVariant())) {
							errors.add(path + ".items[" + i + "] inside an accordion cannot have variant 'accordion'");
						}
					}
					validateNode(child, node.getType(), path + ".items[" + i + "]", depth + 1, seenFieldColumns, errors);
				}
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
	 * Check whether a CSS length, pair of lengths, or clamp() value is safe to emit into a CSS custom property.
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
	 * Check whether a single CSS length or clamp() value (excluding whitespace-separated pairs)
	 * is safe to emit into a single-track CSS custom property such as {@code --adtab-label-width}.
	 * @param value CSS length string
	 * @return true if safe
	 */
	public static boolean isSafeSingleCssLength(String value) {
		if (Util.isEmpty(value, true))
			return false;
		String trimmed = value.trim();
		if (FORBIDDEN_CSS_TOKENS.matcher(trimmed).find())
			return false;
		return SAFE_SINGLE_CSS_LENGTH_PATTERN.matcher(trimmed).matches();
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
		if (trimmed.length() > MAX_COLUMN_TEMPLATE_LENGTH)
			return false;
		if (FORBIDDEN_CSS_TOKENS.matcher(trimmed).find())
			return false;
		if (!SAFE_COLUMN_TEMPLATE_PATTERN.matcher(trimmed).matches())
			return false;

		Deque<String> funcStack = new ArrayDeque<>();
		int calcDepth = 0;
		int repeatDepth = 0;
		int len = trimmed.length();

		for (int i = 0; i < len; i++) {
			char c = trimmed.charAt(i);
			if (c == '(') {
				int start = i;
				while (start > 0 && isCssIdentChar(trimmed.charAt(start - 1))) {
					start--;
				}
				String funcName = trimmed.substring(start, i).toLowerCase(Locale.ROOT);
				if (funcName.isEmpty()) {
					// Grouping parentheses are only allowed inside calc(...)
					if (calcDepth <= 0) {
						return false;
					}
				} else {
					if (!ALLOWED_COLUMN_TEMPLATE_FUNCTIONS.contains(funcName)) {
						return false;
					}
					if ("repeat".equals(funcName)) {
						if (repeatDepth > 0 || !isValidRepeatArgs(trimmed, i + 1)) {
							return false;
						}
						repeatDepth++;
					} else if ("calc".equals(funcName)) {
						calcDepth++;
					}
				}
				if (funcStack.size() >= MAX_COLUMN_TEMPLATE_PAREN_DEPTH) {
					return false;
				}
				funcStack.push(funcName);

				// Reject empty parentheses such as minmax() or calc()
				int nextNonSpace = i + 1;
				while (nextNonSpace < len && Character.isWhitespace(trimmed.charAt(nextNonSpace))) {
					nextNonSpace++;
				}
				if (nextNonSpace >= len || trimmed.charAt(nextNonSpace) == ')') {
					return false;
				}
			} else if (c == ')') {
				if (funcStack.isEmpty()) {
					return false;
				}
				String closed = funcStack.pop();
				if ("repeat".equals(closed)) {
					repeatDepth--;
				} else if ("calc".equals(closed)) {
					calcDepth--;
				}
			}
		}

		return funcStack.isEmpty();
	}

	private static boolean isCssIdentChar(char ch) {
		return (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
				|| (ch >= '0' && ch <= '9') || ch == '-' || ch == '_';
	}

	private static boolean isValidRepeatArgs(String template, int argsStart) {
		int depth = 0;
		int commaIndex = -1;
		int closeIndex = -1;
		for (int i = argsStart; i < template.length(); i++) {
			char c = template.charAt(i);
			if (c == '(') {
				depth++;
			} else if (c == ')') {
				if (depth == 0) {
					closeIndex = i;
					break;
				}
				depth--;
			} else if (c == ',' && depth == 0 && commaIndex < 0) {
				commaIndex = i;
			}
		}
		if (commaIndex < 0 || closeIndex < 0) {
			return false;
		}
		String firstArg = template.substring(argsStart, commaIndex).trim().toLowerCase(Locale.ROOT);
		String trackList = template.substring(commaIndex + 1, closeIndex).trim();
		if (firstArg.isEmpty() || trackList.isEmpty()) {
			return false;
		}
		if ("auto-fill".equals(firstArg) || "auto-fit".equals(firstArg)) {
			return true;
		}
		int count = 0;
		for (int i = 0; i < firstArg.length(); i++) {
			char ch = firstArg.charAt(i);
			if (ch < '0' || ch > '9') {
				return false;
			}
			count = count * 10 + (ch - '0');
			if (count > MAX_COLUMNS) {
				return false;
			}
		}
		return count >= 1;
	}
}

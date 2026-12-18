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
 *                                                                     *
 * Contributors:                                                       *
 * - iDempiere Contributors                                            *
 **********************************************************************/
package org.adempiere.webui.adwindow;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TimeZone;

import org.adempiere.util.GridRowCtx;
import org.adempiere.webui.apps.AEnv;
import org.compiere.model.GridField;
import org.compiere.model.GridFieldVO;
import org.compiere.model.GridTab;
import org.compiere.model.Lookup;
import org.compiere.model.MClientInfo;
import org.compiere.model.MOrgInfo;
import org.compiere.model.MTable;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.Language;
import org.compiere.util.Msg;
import org.compiere.util.NamePair;
import org.compiere.util.Util;

/**
 * Helper to extract inline summary text, key popover fields, and status line
 * from an ancestor {@link GridTab} for display in {@link BreadCrumb}.
 */
public final class BreadCrumbParentContextHelper {

	/** Default maximum length for the inline summary shown in the breadcrumb path */
	public static final int DEFAULT_MAX_INLINE_LENGTH = 40;

	/** Default maximum number of fields shown in the parent context popover */
	public static final int DEFAULT_MAX_POPOVER_FIELDS = 12;

	/** Default maximum length for a single formatted field value in the popover */
	public static final int DEFAULT_MAX_FIELD_VALUE_LENGTH = 120;

	private static final String[] FALLBACK_IDENTIFIER_COLUMNS = new String[] { "DocumentNo", "Value", "Name" };

	/**
	 * Immutable label/value pair displayed in the parent context popover.
	 * @param label localized field header
	 * @param value formatted display value
	 */
	public record FieldEntry(String label, String value) {
	}

	private BreadCrumbParentContextHelper() {
	}

	/**
	 * Check whether the parent tab currently has a saved/loaded record to summarize.
	 * @param parentTab ancestor {@link GridTab}
	 * @return true if parentTab has a valid, non-new current row
	 */
	public static boolean hasRecordContext(GridTab parentTab) {
		return parentTab != null
				&& parentTab.getRowCount() > 0
				&& parentTab.getCurrentRow() >= 0
				&& !parentTab.isNew();
	}

	/**
	 * Build a concise inline summary for an ancestor tab using {@link #DEFAULT_MAX_INLINE_LENGTH}.
	 * @param parentTab ancestor {@link GridTab}
	 * @return inline summary string, or empty string if unavailable
	 */
	public static String getInlineSummary(GridTab parentTab) {
		return getInlineSummary(parentTab, DEFAULT_MAX_INLINE_LENGTH);
	}

	/**
	 * Build a concise inline summary for an ancestor tab.
	 * <p>
	 * Uses the table's {@code IsIdentifier} columns ({@link MTable#getIdentifierColumns()}),
	 * falling back to {@code DocumentNo}, {@code Value}, {@code Name}.
	 * </p>
	 * @param parentTab ancestor {@link GridTab}
	 * @param maxLength maximum length before truncating with ellipsis (non-positive disables truncation)
	 * @return inline summary string, or empty string if unavailable
	 */
	public static String getInlineSummary(GridTab parentTab, int maxLength) {
		if (!hasRecordContext(parentTab)) {
			return "";
		}

		Properties ctx = Env.getCtx();
		int currentRow = parentTab.getCurrentRow();
		GridRowCtx rowCtx = new GridRowCtx(ctx, parentTab, currentRow);

		// Primary: IsIdentifier columns
		MTable table = MTable.get(ctx, parentTab.getAD_Table_ID());
		String[] idColumns = table != null ? table.getIdentifierColumns() : new String[0];
		String summary = joinFormattedColumns(parentTab, idColumns, currentRow, rowCtx, true);

		// Fallback: DocumentNo / Value / Name
		if (Util.isEmpty(summary, true)) {
			summary = joinFormattedColumns(parentTab, FALLBACK_IDENTIFIER_COLUMNS, currentRow, rowCtx, true);
		}

		return truncate(normalizeWhitespace(summary), maxLength);
	}

	/**
	 * Extract up to {@link #DEFAULT_MAX_POPOVER_FIELDS} key fields from the parent tab for the detail popover.
	 * @param parentTab ancestor {@link GridTab}
	 * @return ordered list of {@link FieldEntry} items
	 */
	public static List<FieldEntry> getPopoverFields(GridTab parentTab) {
		return getPopoverFields(parentTab, DEFAULT_MAX_POPOVER_FIELDS);
	}

	/**
	 * Extract key fields from the parent tab for the detail popover.
	 * <p>
	 * Priority order (deduplicated by column name):
	 * <ol>
	 * <li>{@code IsIdentifier} columns ordered by {@code AD_Column.SeqNo}</li>
	 * <li>{@code IsSelectionColumn} fields ordered by {@code SeqNoSelection}, then {@code SeqNo}</li>
	 * <li>{@code IsDisplayedGrid} fields ordered by {@code SeqNoGrid} (and {@code IsDisplayed} fields ordered by {@code SeqNo} if still empty) to fill remaining slots up to {@code maxFields}</li>
	 * </ol>
	 * </p>
	 * @param parentTab ancestor {@link GridTab}
	 * @param maxFields maximum number of entries to return
	 * @return ordered list of {@link FieldEntry} items
	 */
	public static List<FieldEntry> getPopoverFields(GridTab parentTab, int maxFields) {
		if (!hasRecordContext(parentTab) || maxFields <= 0) {
			return Collections.emptyList();
		}

		Properties ctx = Env.getCtx();
		int currentRow = parentTab.getCurrentRow();
		GridRowCtx rowCtx = new GridRowCtx(ctx, parentTab, currentRow);

		Map<String, Boolean> primaryCandidates = new LinkedHashMap<>();

		// Tier 1: IsIdentifier columns
		MTable table = MTable.get(ctx, parentTab.getAD_Table_ID());
		if (table != null) {
			for (String colName : table.getIdentifierColumns()) {
				primaryCandidates.putIfAbsent(colName, Boolean.TRUE);
			}
		}

		// Tier 2: IsSelectionColumn fields ordered by SeqNoSelection, then SeqNo
		List<GridField> selectionFields = new ArrayList<>();
		GridField[] allFields = parentTab.getFields();
		if (allFields != null) {
			for (GridField field : allFields) {
				if (field != null && field.isSelectionColumn()) {
					selectionFields.add(field);
				}
			}
		}
		selectionFields.sort(Comparator
				.comparingInt((GridField f) -> f.getVO().SeqNoSelection)
				.thenComparingInt(f -> f.getVO().SeqNo));
		for (GridField field : selectionFields) {
			primaryCandidates.putIfAbsent(field.getColumnName(), Boolean.FALSE);
		}

		List<FieldEntry> entries = new ArrayList<>();
		Set<String> includedColumns = new LinkedHashSet<>();

		for (Map.Entry<String, Boolean> candidate : primaryCandidates.entrySet()) {
			if (entries.size() >= maxFields) {
				break;
			}
			GridField field = parentTab.getField(candidate.getKey());
			boolean isIdentifier = Boolean.TRUE.equals(candidate.getValue());
			addFieldEntryIfEligible(parentTab, field, currentRow, rowCtx, isIdentifier, includedColumns, entries);
		}

		// Tier 3: Fill remaining slots from IsDisplayedGrid (and fallback to IsDisplayed if empty)
		if (entries.size() < maxFields && allFields != null) {
			List<GridField> gridFields = new ArrayList<>();
			for (GridField field : allFields) {
				if (field != null && field.getVO().IsDisplayedGrid) {
					gridFields.add(field);
				}
			}
			gridFields.sort(Comparator
					.comparingInt((GridField f) -> f.getVO().SeqNoGrid)
					.thenComparingInt(f -> f.getVO().SeqNo));
			for (GridField field : gridFields) {
				if (entries.size() >= maxFields) {
					break;
				}
				addFieldEntryIfEligible(parentTab, field, currentRow, rowCtx, false, includedColumns, entries);
			}

			if (entries.isEmpty()) {
				List<GridField> formFields = new ArrayList<>();
				for (GridField field : allFields) {
					if (field != null && field.getVO().IsDisplayed) {
						formFields.add(field);
					}
				}
				formFields.sort(Comparator.comparingInt(f -> f.getVO().SeqNo));
				for (GridField field : formFields) {
					if (entries.size() >= maxFields) {
						break;
					}
					addFieldEntryIfEligible(parentTab, field, currentRow, rowCtx, false, includedColumns, entries);
				}
			}
		}

		return entries;
	}

	/**
	 * Retrieve the configured status line for the parent tab, if any.
	 * @param parentTab ancestor {@link GridTab}
	 * @return raw status line string (callers must sanitize before rendering HTML), or null
	 */
	public static String getParentStatusLine(GridTab parentTab) {
		if (!hasRecordContext(parentTab)) {
			return null;
		}
		String sl = parentTab.getStatusLine();
		return Util.isEmpty(sl, true) ? null : sl;
	}

	/**
	 * Format and join a list of column names with {@code " - "}.
	 */
	private static String joinFormattedColumns(GridTab parentTab, String[] columnNames, int row,
			GridRowCtx rowCtx, boolean isIdentifier) {
		if (columnNames == null || columnNames.length == 0) {
			return "";
		}
		List<String> parts = new ArrayList<>();
		for (String colName : columnNames) {
			GridField field = parentTab.getField(colName);
			String formatted = formatFieldValue(parentTab, field, row, rowCtx, isIdentifier);
			if (!Util.isEmpty(formatted, true)) {
				parts.add(formatted);
			}
		}
		return String.join(" - ", parts);
	}

	private static void addFieldEntryIfEligible(GridTab parentTab, GridField field, int row, GridRowCtx rowCtx,
			boolean isIdentifier, Set<String> includedColumns, List<FieldEntry> entries) {
		if (field == null || includedColumns.contains(field.getColumnName())) {
			return;
		}
		String formatted = formatFieldValue(parentTab, field, row, rowCtx, isIdentifier);
		if (!Util.isEmpty(formatted, true)) {
			String header = field.getHeader();
			if (Util.isEmpty(header, true)) {
				header = field.getColumnName();
			}
			includedColumns.add(field.getColumnName());
			entries.add(new FieldEntry(header, truncate(formatted, DEFAULT_MAX_FIELD_VALUE_LENGTH)));
		}
	}

	/**
	 * Determine whether a {@link GridField} is eligible for display in parent context summary/popover.
	 */
	static boolean isEligibleField(GridField field, GridRowCtx rowCtx, boolean isIdentifier) {
		if (field == null) {
			return false;
		}
		// isEncrypted() covers IsEncryptedField, non-empty ObscureType, and Password columns
		if (field.isHeading() || field.isEncrypted() || field.isEncryptedColumn()) {
			return false;
		}
		// isDisplayedGrid(ctx, true) returns true when either IsDisplayedGrid or IsDisplayed is true
		// and evaluates row-aware DisplayLogic, preserving grid-only fields as well as form-only fallbacks.
		if (!field.isDisplayedGrid(rowCtx, true)) {
			return false;
		}
		if ("AD_Client_ID".equals(field.getColumnName())) {
			return false;
		}
		if (field.isKey() && !isIdentifier) {
			return false;
		}
		GridFieldVO vo = field.getVO();
		if (vo != null && vo.IsHtml) {
			return false;
		}
		int dt = field.getDisplayType();
		if (dt == DisplayType.Button
				|| dt == DisplayType.Image
				|| dt == DisplayType.Binary
				|| dt == DisplayType.Chart
				|| dt == DisplayType.DashboardContent
				|| dt == DisplayType.SingleSelectionGrid
				|| dt == DisplayType.MultipleSelectionGrid
				|| dt == DisplayType.JSON) {
			return false;
		}
		return true;
	}

	/**
	 * Format a field value from the parent tab's current row.
	 */
	static String formatFieldValue(GridTab parentTab, GridField field, int row, GridRowCtx rowCtx, boolean isIdentifier) {
		if (!isEligibleField(field, rowCtx, isIdentifier)) {
			return "";
		}

		Object value = parentTab.getValue(row, field.getColumnName());
		if (value == null) {
			return "";
		}

		Properties ctx = Env.getCtx();
		int dt = field.getDisplayType();
		String text;

		if (DisplayType.isChosenMultipleSelection(dt)) {
			text = formatChosenMultipleSelection(field, value);
		} else if (DisplayType.isLookup(dt)
				|| dt == DisplayType.Location
				|| dt == DisplayType.Account
				|| dt == DisplayType.PAttribute
				|| dt == DisplayType.Locator
				|| dt == DisplayType.Assignment) {
			Lookup lookup = field.getLookup();
			if (lookup != null) {
				String disp = lookup.getDisplay(value);
				text = (disp == null || "<0>".equals(disp)) ? "" : disp;
			} else {
				text = value.toString();
			}
		} else if (dt == DisplayType.YesNo) {
			boolean b = value instanceof Boolean
					? (Boolean) value
					: ("Y".equalsIgnoreCase(value.toString()) || "true".equalsIgnoreCase(value.toString()));
			text = Msg.getMsg(ctx, b ? "Yes" : "No");
		} else if (DisplayType.isDate(dt) && value instanceof Date) {
			Language lang = Env.getLanguage(ctx);
			SimpleDateFormat sdf = DisplayType.getDateFormat(dt, lang, field.getVO().FormatPattern);
			if (DisplayType.isTimestampWithTimeZone(dt)) {
				TimeZone tz = resolveEditorTimeZone(ctx);
				if (tz != null) {
					sdf = new SimpleDateFormat(sdf.toPattern(), lang.getLocale());
					sdf.setTimeZone(tz);
				}
			}
			text = sdf.format((Date) value);
		} else if (DisplayType.isNumeric(dt) && value instanceof Number) {
			Language lang = AEnv.getLanguage(ctx);
			DecimalFormat df = DisplayType.getNumberFormat(dt, lang, field.getVO().FormatPattern);
			text = df.format(value);
		} else {
			text = value.toString();
		}

		return normalizeWhitespace(text);
	}

	/**
	 * Resolve time zone for {@link DisplayType#TimestampWithTimeZone} using the same order as
	 * {@code WDatetimeEditor}: organization time zone, then client time zone, then client context time zone.
	 */
	private static TimeZone resolveEditorTimeZone(Properties ctx) {
		MOrgInfo orgInfo = MOrgInfo.get(ctx, Env.getAD_Org_ID(ctx));
		String timezoneId = orgInfo != null ? orgInfo.getTimeZone() : null;
		if (Util.isEmpty(timezoneId, true)) {
			MClientInfo clientInfo = MClientInfo.get(ctx);
			timezoneId = clientInfo != null ? clientInfo.getTimeZone() : null;
			if (Util.isEmpty(timezoneId, true)) {
				timezoneId = Env.getContext(ctx, Env.CLIENT_INFO_TIME_ZONE);
			}
		}
		if (!Util.isEmpty(timezoneId, true)) {
			TimeZone tz = TimeZone.getTimeZone(timezoneId);
			if (tz != null && timezoneId.equals(tz.getID())) {
				return tz;
			}
		}
		return null;
	}

	private static String formatChosenMultipleSelection(GridField field, Object value) {
		Lookup lookup = field.getLookup();
		String raw = value.toString();
		if (lookup == null) {
			return raw;
		}
		List<String> tokens = parseChosenSelectionTokens(raw);
		List<String> resolved = new ArrayList<>();
		int dt = field.getDisplayType();
		for (String token : tokens) {
			Object key = token;
			if (dt != DisplayType.ChosenMultipleSelectionList) {
				try {
					key = Integer.valueOf(token);
				} catch (NumberFormatException ignored) {
					key = token;
				}
			}
			NamePair pair = lookup.get(key);
			String disp = pair != null ? pair.toString() : "<" + key + ">";
			if (!Util.isEmpty(disp, true) && !"<0>".equals(disp)) {
				resolved.add(disp);
			}
		}
		return String.join(", ", resolved);
	}

	/**
	 * Parse a comma-separated chosen multiple-selection value, preserving keys enclosed in double quotes
	 * (as written by {@code WChosenboxListEditor} when a key contains a comma).
	 */
	static List<String> parseChosenSelectionTokens(String raw) {
		List<String> tokens = new ArrayList<>();
		if (Util.isEmpty(raw, true)) {
			return tokens;
		}
		StringBuilder current = new StringBuilder();
		boolean inQuotes = false;
		boolean wasQuoted = false;
		int len = raw.length();
		for (int i = 0; i < len; i++) {
			char c = raw.charAt(i);
			if (inQuotes) {
				if (c == '"') {
					if (i + 1 < len && raw.charAt(i + 1) == '"') {
						current.append('"');
						i++;
					} else {
						inQuotes = false;
					}
				} else {
					current.append(c);
				}
			} else if (c == ',') {
				String token = wasQuoted ? current.toString() : current.toString().trim();
				if (!token.isEmpty()) {
					tokens.add(token);
				}
				current.setLength(0);
				wasQuoted = false;
			} else if (c == '"' && !wasQuoted && current.toString().trim().isEmpty()) {
				current.setLength(0);
				inQuotes = true;
				wasQuoted = true;
			} else if (wasQuoted && Character.isWhitespace(c)) {
				// ignore trailing whitespace after closing quote
			} else {
				current.append(c);
			}
		}
		String token = wasQuoted ? current.toString() : current.toString().trim();
		if (!token.isEmpty()) {
			tokens.add(token);
		}
		return tokens;
	}

	private static String normalizeWhitespace(String text) {
		if (text == null) {
			return "";
		}
		return text.replaceAll("\\s+", " ").trim();
	}

	static String truncate(String text, int maxLength) {
		if (text == null) {
			return "";
		}
		if (maxLength <= 0 || text.length() <= maxLength) {
			return text;
		}
		if (maxLength == 1) {
			return "\u2026";
		}
		int cut = maxLength - 1;
		if (cut > 0 && Character.isHighSurrogate(text.charAt(cut - 1)) && Character.isLowSurrogate(text.charAt(cut))) {
			cut--;
		}
		return text.substring(0, cut).trim() + "\u2026";
	}
}

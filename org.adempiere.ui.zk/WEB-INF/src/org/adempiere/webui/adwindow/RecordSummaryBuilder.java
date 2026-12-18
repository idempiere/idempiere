/******************************************************************************
 * This file is part of iDempiere ERP Open Source                               *
 * http://www.idempiere.org                                                     *
 *                                                                            *
 * Copyright (C) Contributors                                                   *
 *                                                                            *
 * This program is free software; you can redistribute it and/or modify it     *
 * under the terms of the GNU General Public License as published by the       *
 * Free Software Foundation; either version 2 of the License, or (at your       *
 * option) any later version.                                                  *
 *                                                                            *
 * This program is distributed in the hope that it will be useful, but         *
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY *
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License     *
 * for more details.                                                           *
 *                                                                            *
 * You should have received a copy of the GNU General Public License along     *
 * with this program; if not, write to the Free Software Foundation, Inc.,      *
 * 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301 USA.                   *
 *****************************************************************************/
package org.adempiere.webui.adwindow;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.adempiere.model.MTabCustomization;
import org.adempiere.util.GridRowCtx;
import org.compiere.model.GridField;
import org.compiere.model.GridTab;
import org.compiere.model.GridTable;
import org.compiere.model.Lookup;
import org.compiere.model.MColumn;
import org.compiere.model.MLookup;
import org.compiere.model.MLookupInfo;
import org.compiere.model.MTable;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.KeyNamePair;
import org.compiere.util.NamePair;
import org.compiere.util.Util;

/**
 * Builds and caches compact row summaries (title, subtitle, status badge, active state)
 * for {@link RecordSwitcherPopup}.
 */
public class RecordSummaryBuilder {

	private static final int MAX_SUBTITLE_FIELDS = 3;
	private static final int MAX_FIELD_TEXT_LENGTH = 60;
	private static final int DIRECT_LOOKUP_BATCH_SIZE = 50;
	private static final int SCAN_CHUNK_SIZE = 100;
	private static final Pattern ROW_NUMBER_PATTERN = Pattern.compile("^#(\\d+)$");

	public static final class RecordSummary {
		public final int rowIndex;
		public final String title;
		public final String subtitle;
		public final String statusLabel;
		public final String statusCode;
		public final boolean inactive;
		public final String searchableText;

		public RecordSummary(int rowIndex, String title, String subtitle, String statusLabel,
				String statusCode, boolean inactive, String searchableText) {
			this.rowIndex = rowIndex;
			this.title = title;
			this.subtitle = subtitle;
			this.statusLabel = statusLabel;
			this.statusCode = statusCode;
			this.inactive = inactive;
			this.searchableText = searchableText;
		}
	}

	public static final class FilterResult {
		public final List<RecordSummary> items;
		/** Exact match count (or total tab rows for an unfiltered window), or {@code -1} when text-filter scanning stopped early at the result cap. */
		public final int totalMatches;
		/** Guaranteed lower bound on matching rows (equals {@link #totalMatches} when exact, or {@code items.size() + 1} when text-filter scanning stopped early). */
		public final int minMatches;
		public final boolean truncated;
		public final boolean partialScan;
		public final int loadedCount;
		public final int totalRows;

		public FilterResult(List<RecordSummary> items, int totalMatches, boolean truncated) {
			this(items, totalMatches, totalMatches, truncated, false, totalMatches, Math.max(0, totalMatches));
		}

		public FilterResult(List<RecordSummary> items, int totalMatches, boolean truncated, boolean partialScan) {
			this(items, totalMatches, totalMatches, truncated, partialScan, totalMatches, Math.max(0, totalMatches));
		}

		public FilterResult(List<RecordSummary> items, int totalMatches, boolean truncated, boolean partialScan,
				int loadedCount) {
			this(items, totalMatches, totalMatches, truncated, partialScan, loadedCount, Math.max(loadedCount, Math.max(0, totalMatches)));
		}

		public FilterResult(List<RecordSummary> items, int totalMatches, int minMatches, boolean truncated,
				boolean partialScan, int loadedCount) {
			this(items, totalMatches, minMatches, truncated, partialScan, loadedCount, Math.max(loadedCount, Math.max(0, totalMatches)));
		}

		public FilterResult(List<RecordSummary> items, int totalMatches, int minMatches, boolean truncated,
				boolean partialScan, int loadedCount, int totalRows) {
			this.items = items;
			this.totalMatches = totalMatches;
			this.minMatches = minMatches;
			this.truncated = truncated;
			this.partialScan = partialScan;
			this.loadedCount = loadedCount;
			this.totalRows = totalRows;
		}
	}

	private final GridTab gridTab;
	private final Map<Integer, RecordSummary> cache = new HashMap<Integer, RecordSummary>();
	private final Map<Integer, String> searchTextCache = new HashMap<Integer, String>();
	private final Map<GridField, Map<Object, String>> directLookupCache = new HashMap<GridField, Map<Object, String>>();
	private List<GridField> titleFields;
	private List<GridField> subtitleFields;
	private GridField statusField;
	private GridField activeField;
	private boolean columnsLoaded = false;

	public RecordSummaryBuilder(GridTab gridTab) {
		this.gridTab = gridTab;
	}

	public GridTab getGridTab() {
		return gridTab;
	}

	public void invalidateAll() {
		cache.clear();
		searchTextCache.clear();
		directLookupCache.clear();
	}

	public void invalidateRow(int rowIndex) {
		cache.remove(rowIndex);
		searchTextCache.remove(rowIndex);
	}

	public void reloadColumns() {
		columnsLoaded = false;
		cache.clear();
		searchTextCache.clear();
		directLookupCache.clear();
	}

	private void ensureColumnsLoaded() {
		if (columnsLoaded || gridTab == null)
			return;

		titleFields = new ArrayList<GridField>();
		subtitleFields = new ArrayList<GridField>();
		statusField = gridTab.getField("DocStatus");
		activeField = gridTab.getField("IsActive");

		List<GridField> orderedGridFields = resolveOrderedGridFields();
		Set<String> usedColumns = new HashSet<String>();

		if (gridTab.getAD_Table_ID() > 0) {
			MTable table = MTable.get(Env.getCtx(), gridTab.getAD_Table_ID());
			if (table != null) {
				String[] idCols = table.getIdentifierColumns();
				if (idCols != null) {
					for (String colName : idCols) {
						GridField field = gridTab.getField(colName);
						if (isSummaryEligible(field) && usedColumns.add(field.getColumnName())) {
							titleFields.add(field);
						}
					}
				}
			}
		}

		if (titleFields.isEmpty() && !orderedGridFields.isEmpty()) {
			for (GridField field : orderedGridFields) {
				if (isSummaryEligible(field) && !isStatusOrActive(field) && usedColumns.add(field.getColumnName())) {
					titleFields.add(field);
					break;
				}
			}
		}

		for (GridField field : orderedGridFields) {
			if (subtitleFields.size() >= MAX_SUBTITLE_FIELDS)
				break;
			if (isSummaryEligible(field) && !isStatusOrActive(field) && usedColumns.add(field.getColumnName())) {
				subtitleFields.add(field);
			}
		}
		columnsLoaded = true;
	}

	private List<GridField> resolveOrderedGridFields() {
		List<GridField> result = new ArrayList<GridField>();
		GridField[] allFields = gridTab.getFields();
		if (allFields == null || allFields.length == 0)
			return result;

		MTabCustomization tabCustomization = gridTab.getAD_Tab_ID() > 0
				? MTabCustomization.get(Env.getCtx(), Env.getAD_User_ID(Env.getCtx()), gridTab.getAD_Tab_ID(), null)
				: null;
		boolean hasCustom = tabCustomization != null && tabCustomization.getAD_Tab_Customization_ID() > 0
				&& !Util.isEmpty(tabCustomization.getCustom(), true);

		if (hasCustom) {
			String[] customParts = tabCustomization.getCustom().trim().split(";");
			if (customParts.length > 0 && !Util.isEmpty(customParts[0], true)) {
				String[] fieldIds = customParts[0].split("[,]");
				for (String idStr : fieldIds) {
					idStr = idStr.trim();
					if (idStr.isEmpty())
						continue;
					try {
						int fieldId = Integer.parseInt(idStr);
						for (GridField field : allFields) {
							if (field.getAD_Field_ID() == fieldId) {
								if ((field.isDisplayedGrid() || field.isDisplayed()) && !field.isToolbarOnlyButton()) {
									result.add(field);
								}
								break;
							}
						}
					} catch (NumberFormatException e) {
						// ignore malformed customization entry
					}
				}
			}
		}

		if (result.isEmpty()) {
			for (GridField field : allFields) {
				if (field.isDisplayedGrid() && !field.isToolbarOnlyButton()) {
					result.add(field);
				}
			}
			result.sort(Comparator.comparingInt(GridField::getSeqNoGrid));
		}
		return result;
	}

	private boolean isStatusOrActive(GridField field) {
		if (field == null)
			return false;
		String col = field.getColumnName();
		return "DocStatus".equals(col) || "IsActive".equals(col);
	}

	private boolean isSummaryEligible(GridField field) {
		if (field == null || field.isHeading() || field.isToolbarOnlyButton() || field.isEncrypted())
			return false;
		int dt = field.getDisplayType();
		return dt != DisplayType.Button && dt != DisplayType.Image && dt != DisplayType.Binary;
	}

	public RecordSummary getSummary(int rowIndex) {
		if (gridTab == null || rowIndex < 0 || rowIndex >= gridTab.getRowCount())
			return null;
		RecordSummary cached = cache.get(rowIndex);
		if (cached != null)
			return cached;

		boolean[] unresolvedLookup = new boolean[1];
		RecordSummary summary = buildSummary(rowIndex, true, unresolvedLookup);
		if (summary != null && !unresolvedLookup[0]) {
			cache.put(rowIndex, summary);
			searchTextCache.put(rowIndex, summary.searchableText);
		}
		return summary;
	}

	private RecordSummary buildSummary(int rowIndex, boolean allowDirectLookup, boolean[] unresolvedLookup) {
		ensureColumnsLoaded();

		GridRowCtx rowCtx = new GridRowCtx(Env.getCtx(), gridTab, rowIndex);
		StringBuilder searchBuf = new StringBuilder();
		searchBuf.append('#').append(rowIndex + 1);

		StringBuilder titleBuf = new StringBuilder();
		for (GridField field : titleFields) {
			String text = formatFieldValue(field, rowIndex, rowCtx, allowDirectLookup, unresolvedLookup);
			if (!Util.isEmpty(text, true)) {
				if (titleBuf.length() > 0)
					titleBuf.append(" - ");
				titleBuf.append(truncate(text));
				if (isSearchableInBroadScan(field))
					searchBuf.append(' ').append(text);
			}
		}
		String title = titleBuf.length() > 0 ? titleBuf.toString() : ("#" + (rowIndex + 1));

		StringBuilder subBuf = new StringBuilder();
		for (GridField field : subtitleFields) {
			String text = formatFieldValue(field, rowIndex, rowCtx, allowDirectLookup, unresolvedLookup);
			if (!Util.isEmpty(text, true)) {
				if (subBuf.length() > 0)
					subBuf.append(" \u00b7 ");
				subBuf.append(truncate(text));
				if (isSearchableInBroadScan(field))
					searchBuf.append(' ').append(text);
			}
		}
		String subtitle = subBuf.toString();

		String statusCode = null;
		String statusLabel = null;
		if (statusField != null) {
			Object statusVal = gridTab.getValue(rowIndex, statusField.getColumnName());
			if (statusVal != null) {
				statusCode = statusVal.toString();
				String fullStatus = formatFieldValue(statusField, rowIndex, rowCtx, allowDirectLookup, unresolvedLookup);
				statusLabel = truncate(fullStatus);
				if (!Util.isEmpty(fullStatus, true) && isSearchableInBroadScan(statusField))
					searchBuf.append(' ').append(fullStatus);
			}
		}

		boolean inactive = false;
		if (activeField != null && !activeField.isEncrypted()) {
			Object activeVal = gridTab.getValue(rowIndex, activeField.getColumnName());
			if (activeVal != null) {
				String s = activeVal.toString();
				inactive = "N".equalsIgnoreCase(s) || "false".equalsIgnoreCase(s);
			}
		}

		return new RecordSummary(rowIndex, title, subtitle, statusLabel, statusCode,
				inactive, searchBuf.toString().toLowerCase(Locale.ROOT));
	}

	private String truncate(String text) {
		if (text == null)
			return "";
		if (text.length() > MAX_FIELD_TEXT_LENGTH) {
			int cut = MAX_FIELD_TEXT_LENGTH - 3;
			if (cut > 0 && Character.isHighSurrogate(text.charAt(cut - 1)))
				cut--;
			return text.substring(0, cut) + "...";
		}
		return text;
	}

	private boolean hasSqlDisplayLogic(GridField field) {
		String displayLogic = field != null ? field.getDisplayLogic() : null;
		return displayLogic != null && displayLogic.startsWith(MColumn.VIRTUAL_UI_COLUMN_PREFIX);
	}

	private boolean isDirectLookupType(int displayType) {
		return displayType == DisplayType.Search || displayType == DisplayType.SearchUU
				|| displayType == DisplayType.ChosenMultipleSelectionSearch
				|| displayType == DisplayType.Location || displayType == DisplayType.Locator
				|| displayType == DisplayType.Account || displayType == DisplayType.PAttribute
				|| displayType == DisplayType.Assignment;
	}

	private boolean isMultiSelectLookupType(int displayType) {
		return displayType == DisplayType.ChosenMultipleSelectionList
				|| displayType == DisplayType.ChosenMultipleSelectionSearch
				|| displayType == DisplayType.ChosenMultipleSelectionTable;
	}

	private boolean isLookupFieldType(int displayType) {
		return DisplayType.isLookup(displayType) || isDirectLookupType(displayType);
	}

	private boolean isSearchableInBroadScan(GridField field) {
		if (field == null || field.isEncrypted() || hasSqlDisplayLogic(field))
			return false;
		int dt = field.getDisplayType();
		if (isLookupFieldType(dt)) {
			Lookup lookup = field.getLookup();
			if (lookup != null && !(lookup instanceof MLookup) && isDirectLookupType(dt))
				return false;
		}
		return true;
	}

	private String formatFieldValue(GridField field, int rowIndex, GridRowCtx rowCtx, boolean allowDirectLookup,
			boolean[] unresolvedLookup) {
		if (!allowDirectLookup && hasSqlDisplayLogic(field))
			return "";
		if (!field.isDisplayedGrid(rowCtx, true))
			return "";
		Object value = gridTab.getValue(rowIndex, field.getColumnName());
		if (value == null)
			return "";
		if (field.isEncrypted())
			return "";

		int dt = field.getDisplayType();
		String text;
		if (isLookupFieldType(dt)) {
			Lookup lookup = field.getLookup();
			text = formatLookupValue(field, lookup, dt, value, allowDirectLookup, unresolvedLookup);
		} else if (DisplayType.isDate(dt) && value instanceof Date) {
			text = DisplayType.getDateFormat(dt).format((Date) value);
		} else if (DisplayType.isNumeric(dt) && value instanceof Number) {
			text = DisplayType.getNumberFormat(dt).format(value);
		} else if (dt == DisplayType.YesNo) {
			String s = value.toString();
			text = ("true".equalsIgnoreCase(s) || "Y".equalsIgnoreCase(s)) ? field.getHeader() : "";
		} else {
			text = value.toString();
		}

		if (text == null)
			return "";
		return text.trim();
	}

	private String formatLookupValue(GridField field, Lookup lookup, int displayType, Object value,
			boolean allowDirectLookup, boolean[] unresolvedLookup) {
		if (lookup == null)
			return value.toString();
		if (allowDirectLookup) {
			Object displayKey = normalizeDirectDisplayKey(lookup, displayType, value);
			String display = lookup.getDisplay(displayKey);
			if (unresolvedLookup != null && isLookupDisplayFallback(displayType, displayKey, display))
				unresolvedLookup[0] = true;
			return display;
		}
		if (lookup instanceof MLookup mlookup) {
			Map<Object, String> fieldCache = directLookupCache.get(field);
			if (isMultiSelectLookupType(displayType)) {
				StringBuilder builder = new StringBuilder();
				String[] keys = value.toString().split("[,]");
				for (String k : keys) {
					String display = resolveCachedMLookupValue(mlookup, fieldCache, k, unresolvedLookup);
					if (!Util.isEmpty(display, true)) {
						if (builder.length() > 0)
							builder.append(", ");
						builder.append(display);
					}
				}
				return builder.toString();
			}
			return resolveCachedMLookupValue(mlookup, fieldCache, value, unresolvedLookup);
		}
		if (isDirectLookupType(displayType)) {
			return "";
		}
		return lookup.getDisplay(value);
	}

	private Object normalizeDirectDisplayKey(Lookup lookup, int displayType, Object value) {
		if (value != null && lookup instanceof MLookup mlookup && isNumberLookupKey(mlookup)
				&& isMultiSelectLookupType(displayType)) {
			StringBuilder normalized = new StringBuilder();
			for (String part : value.toString().split("[,]")) {
				String trimmed = part.trim();
				if (trimmed.isEmpty())
					continue;
				if (normalized.length() > 0)
					normalized.append(',');
				normalized.append(trimmed);
			}
			return normalized.toString();
		}
		return value;
	}

	private boolean isLookupDisplayFallback(int displayType, Object value, String display) {
		if (value == null)
			return false;
		if (display == null)
			return true;
		if (isMultiSelectLookupType(displayType)) {
			for (String part : value.toString().split("[,]")) {
				String trimmedPart = part.trim();
				if (trimmedPart.isEmpty())
					continue;
				if (display.contains("<" + part + ">") || display.contains("<" + trimmedPart + ">"))
					return true;
			}
			return false;
		}
		String trimmedDisplay = display.trim();
		String raw = value.toString();
		return ("<" + raw + ">").equals(trimmedDisplay) || ("<" + raw.trim() + ">").equals(trimmedDisplay);
	}

	private boolean isNumberLookupKey(MLookup mlookup) {
		MLookupInfo info = mlookup != null ? mlookup.getLookupInfo() : null;
		return info != null && info.KeyColumn != null && info.KeyColumn.endsWith("_ID");
	}

	private Object normalizeLookupKey(Object rawKey, boolean isNumberKey) {
		if (rawKey == null)
			return null;
		if (isNumberKey) {
			if (rawKey instanceof Integer i) {
				return i.intValue() == -1 ? null : i;
			}
			String strKey = rawKey.toString().trim();
			if (strKey.isEmpty() || "-1".equals(strKey))
				return null;
			try {
				int parsed = Integer.parseInt(strKey);
				return parsed == -1 ? null : Integer.valueOf(parsed);
			} catch (NumberFormatException e) {
				return null;
			}
		}
		if (rawKey instanceof String s) {
			String trimmed = s.trim();
			return trimmed.isEmpty() ? null : trimmed;
		}
		return rawKey;
	}

	private String resolveCachedMLookupValue(MLookup mlookup, Map<Object, String> fieldCache, Object key,
			boolean[] unresolvedLookup) {
		if (key == null)
			return "";
		Object lookupKey = normalizeLookupKey(key, isNumberLookupKey(mlookup));
		if (lookupKey != null) {
			NamePair np = mlookup.getNoDirect(lookupKey);
			if (np != null)
				return np.toString();
		}
		if (fieldCache != null) {
			String cached = lookupKey != null ? fieldCache.get(lookupKey) : null;
			if (cached == null)
				cached = fieldCache.get(key);
			if (cached == null)
				cached = fieldCache.get(key.toString().trim());
			if (cached != null)
				return cached;
		}
		if (unresolvedLookup != null && lookupKey != null) {
			MLookupInfo info = mlookup.getLookupInfo();
			if (info != null && !Util.isEmpty(info.QueryDirect, true))
				unresolvedLookup[0] = true;
		}
		return "";
	}

	private void preloadDirectLookups(int startRow, int endRow, BitSet loadedRows) {
		if (gridTab == null || startRow >= endRow)
			return;
		ensureColumnsLoaded();

		List<GridField> summaryFields = new ArrayList<GridField>(titleFields.size() + subtitleFields.size() + 1);
		summaryFields.addAll(titleFields);
		summaryFields.addAll(subtitleFields);
		if (statusField != null)
			summaryFields.add(statusField);

		for (GridField field : summaryFields) {
			if (field == null || field.isEncrypted() || hasSqlDisplayLogic(field))
				continue;
			int dt = field.getDisplayType();
			if (!DisplayType.isLookup(dt))
				continue;
			Lookup lookup = field.getLookup();
			if (!(lookup instanceof MLookup mlookup))
				continue;
			MLookupInfo info = mlookup.getLookupInfo();
			if (info == null || Util.isEmpty(info.QueryDirect, true))
				continue;

			boolean isMulti = isMultiSelectLookupType(dt);
			boolean isNumberKey = info.KeyColumn != null && info.KeyColumn.endsWith("_ID");

			boolean hasDisplayLogic = !Util.isEmpty(field.getDisplayLogic(), true);
			Map<Object, String> fieldCache = directLookupCache.computeIfAbsent(field, k -> new HashMap<Object, String>());
			Set<Object> missingKeys = new LinkedHashSet<Object>();
			for (int i = startRow; i < endRow; i++) {
				if (!loadedRows.get(i) || cache.containsKey(i) || searchTextCache.containsKey(i))
					continue;
				if (hasDisplayLogic && !field.isDisplayedGrid(new GridRowCtx(Env.getCtx(), gridTab, i), true))
					continue;
				Object val = gridTab.getValue(i, field.getColumnName());
				if (val == null)
					continue;
				if (isMulti) {
					for (String part : val.toString().split("[,]")) {
						collectMissingKey(mlookup, fieldCache, missingKeys, part, isNumberKey);
					}
				} else {
					collectMissingKey(mlookup, fieldCache, missingKeys, val, isNumberKey);
				}
			}
			if (missingKeys.isEmpty())
				continue;

			List<Object> keyList = new ArrayList<Object>(missingKeys);
			for (int start = 0; start < keyList.size(); start += DIRECT_LOOKUP_BATCH_SIZE) {
				int end = Math.min(keyList.size(), start + DIRECT_LOOKUP_BATCH_SIZE);
				Object[] batch = keyList.subList(start, end).toArray(new Object[0]);
				NamePair[] pairs = mlookup.getDirect(batch);
				if (pairs != null && pairs.length > 0) {
					for (NamePair np : pairs) {
						if (np == null || Util.isEmpty(np.getName(), true))
							continue;
						String display = np.toString();
						if (np instanceof KeyNamePair knp) {
							fieldCache.put(knp.getKey(), display);
							fieldCache.put(String.valueOf(knp.getKey()), display);
						} else {
							fieldCache.put(np.getID(), display);
						}
					}
				}
			}
		}
	}

	private void collectMissingKey(MLookup mlookup, Map<Object, String> fieldCache, Set<Object> missingKeys,
			Object rawKey, boolean isNumberKey) {
		Object lookupKey = normalizeLookupKey(rawKey, isNumberKey);
		if (lookupKey == null)
			return;
		String strKey = lookupKey.toString();
		if (fieldCache.containsKey(lookupKey) || fieldCache.containsKey(strKey))
			return;
		if (mlookup.getNoDirect(lookupKey) != null)
			return;
		missingKeys.add(lookupKey);
	}

	private BitSet snapshotLoadedRows(int rowCount) {
		BitSet loaded = new BitSet(rowCount);
		GridTable tableModel = gridTab != null ? gridTab.getTableModel() : null;
		if (tableModel == null) {
			loaded.set(0, rowCount);
			return loaded;
		}
		for (int i = 0; i < rowCount; i++) {
			if (tableModel.isRowLoaded(i))
				loaded.set(i);
		}
		return loaded;
	}

	/**
	 * Return true if the query uses direct {@code #N} row-number syntax.
	 * @param query raw user query
	 * @return true if query matches {@code #N}
	 */
	public boolean isDirectRowJumpQuery(String query) {
		return !Util.isEmpty(query, true) && ROW_NUMBER_PATTERN.matcher(query.trim()).matches();
	}

	/**
	 * Parse direct row-number syntax such as {@code #15}.
	 * @param query raw user query
	 * @return 0-based row index if query is a valid {@code #N} reference, or -1 otherwise
	 */
	public int parseDirectRowJump(String query) {
		if (Util.isEmpty(query, true) || gridTab == null)
			return -1;
		String trimmed = query.trim();
		var matcher = ROW_NUMBER_PATTERN.matcher(trimmed);
		if (!matcher.matches())
			return -1;
		try {
			int oneBased = Integer.parseInt(matcher.group(1));
			if (oneBased >= 1 && oneBased <= gridTab.getRowCount())
				return oneBased - 1;
		} catch (NumberFormatException e) {
			// ignore overflow
		}
		return -1;
	}

	/**
	 * Filter loaded rows by substring or {@code #N} row number.
	 * @param query filter text (null/blank returns unfiltered window)
	 * @param maxResults maximum items to return ({@code <= 0} for all)
	 * @return {@link FilterResult}
	 */
	public FilterResult filter(String query, int maxResults) {
		List<RecordSummary> items = new ArrayList<RecordSummary>();
		if (gridTab == null || gridTab.getRowCount() <= 0)
			return new FilterResult(items, 0, false);

		int rowCount = gridTab.getRowCount();
		if (!Util.isEmpty(query, true)) {
			String trimmed = query.trim();
			if (ROW_NUMBER_PATTERN.matcher(trimmed).matches()) {
				int targetRow = parseDirectRowJump(trimmed);
				int loaded = 0;
				if (targetRow >= 0 && targetRow < rowCount) {
					GridTable tableModel = gridTab.getTableModel();
					if (tableModel == null || tableModel.isRowLoaded(targetRow)) {
						loaded = 1;
						RecordSummary s = getSummary(targetRow);
						if (s != null)
							items.add(s);
					} else {
						String label = "#" + (targetRow + 1);
						items.add(new RecordSummary(targetRow, label, "", null, null, false, label));
					}
				}
				return new FilterResult(items, items.size(), items.size(), false, false, loaded, rowCount);
			}
		}

		BitSet loadedRows = snapshotLoadedRows(rowCount);
		int loadedCount = loadedRows.cardinality();
		boolean partialScan = loadedCount < rowCount;

		if (Util.isEmpty(query, true)) {
			if (maxResults <= 0 || rowCount <= maxResults) {
				for (int i = 0; i < rowCount; i++) {
					if (!loadedRows.get(i))
						continue;
					RecordSummary s = getSummary(i);
					if (s != null)
						items.add(s);
				}
				return new FilterResult(items, rowCount, rowCount, false, partialScan, loadedCount, rowCount);
			}
			int currentRow = Math.max(0, Math.min(gridTab.getCurrentRow(), rowCount - 1));
			int windowStart = (currentRow / maxResults) * maxResults;
			int windowEnd = Math.min(rowCount, windowStart + maxResults);
			for (int i = windowStart; i < windowEnd; i++) {
				if (!loadedRows.get(i))
					continue;
				RecordSummary s = getSummary(i);
				if (s != null)
					items.add(s);
			}
			return new FilterResult(items, rowCount, rowCount, rowCount > maxResults, partialScan, loadedCount, rowCount);
		}

		String needle = query.trim().toLowerCase(Locale.ROOT);
		int matches = 0;
		boolean truncated = false;
		for (int chunkStart = 0; chunkStart < rowCount && !truncated; chunkStart += SCAN_CHUNK_SIZE) {
			int chunkEnd = Math.min(rowCount, chunkStart + SCAN_CHUNK_SIZE);
			preloadDirectLookups(chunkStart, chunkEnd, loadedRows);
			for (int i = chunkStart; i < chunkEnd; i++) {
				if (!loadedRows.get(i))
					continue;
				String searchableText = getSearchableText(i);
				if (searchableText != null && searchableText.contains(needle)) {
					matches++;
					if (maxResults <= 0 || items.size() < maxResults) {
						RecordSummary full = getSummary(i);
						if (full != null)
							items.add(full);
					} else {
						truncated = true;
						break;
					}
				}
			}
		}
		int totalMatches = truncated ? -1 : matches;
		return new FilterResult(items, totalMatches, matches, truncated, partialScan, loadedCount, rowCount);
	}

	private String getSearchableText(int rowIndex) {
		String cachedText = searchTextCache.get(rowIndex);
		if (cachedText != null)
			return cachedText;
		RecordSummary cachedSummary = cache.get(rowIndex);
		if (cachedSummary != null) {
			searchTextCache.put(rowIndex, cachedSummary.searchableText);
			return cachedSummary.searchableText;
		}
		boolean[] unresolvedLookup = new boolean[1];
		RecordSummary scanSummary = buildSummary(rowIndex, false, unresolvedLookup);
		if (scanSummary == null)
			return null;
		if (!unresolvedLookup[0])
			searchTextCache.put(rowIndex, scanSummary.searchableText);
		return scanSummary.searchableText;
	}
}

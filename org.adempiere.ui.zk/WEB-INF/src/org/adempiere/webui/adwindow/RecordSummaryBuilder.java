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
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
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
import org.compiere.model.MTable;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.Util;

/**
 * Builds and caches compact row summaries (title, subtitle, status badge, active state)
 * for {@link RecordSwitcherPopup}.
 */
public class RecordSummaryBuilder {

	private static final int MAX_SUBTITLE_FIELDS = 3;
	private static final int MAX_FIELD_TEXT_LENGTH = 60;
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
		public final int totalMatches;
		public final boolean truncated;
		public final boolean partialScan;
		public final int loadedCount;

		public FilterResult(List<RecordSummary> items, int totalMatches, boolean truncated) {
			this(items, totalMatches, truncated, false, totalMatches);
		}

		public FilterResult(List<RecordSummary> items, int totalMatches, boolean truncated, boolean partialScan) {
			this(items, totalMatches, truncated, partialScan, totalMatches);
		}

		public FilterResult(List<RecordSummary> items, int totalMatches, boolean truncated, boolean partialScan,
				int loadedCount) {
			this.items = items;
			this.totalMatches = totalMatches;
			this.truncated = truncated;
			this.partialScan = partialScan;
			this.loadedCount = loadedCount;
		}
	}

	private final GridTab gridTab;
	private final Map<Integer, RecordSummary> cache = new HashMap<Integer, RecordSummary>();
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
	}

	public void invalidateRow(int rowIndex) {
		cache.remove(rowIndex);
	}

	public void reloadColumns() {
		columnsLoaded = false;
		cache.clear();
	}

	private void ensureColumnsLoaded() {
		if (columnsLoaded || gridTab == null)
			return;
		columnsLoaded = true;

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

		ensureColumnsLoaded();

		GridRowCtx rowCtx = new GridRowCtx(Env.getCtx(), gridTab, rowIndex);
		StringBuilder searchBuf = new StringBuilder();
		searchBuf.append('#').append(rowIndex + 1);

		StringBuilder titleBuf = new StringBuilder();
		for (GridField field : titleFields) {
			String text = formatFieldValue(field, rowIndex, rowCtx);
			if (!Util.isEmpty(text, true)) {
				if (titleBuf.length() > 0)
					titleBuf.append(" - ");
				titleBuf.append(truncate(text));
				if (!field.isEncrypted())
					searchBuf.append(' ').append(text);
			}
		}
		String title = titleBuf.length() > 0 ? titleBuf.toString() : ("#" + (rowIndex + 1));

		StringBuilder subBuf = new StringBuilder();
		for (GridField field : subtitleFields) {
			String text = formatFieldValue(field, rowIndex, rowCtx);
			if (!Util.isEmpty(text, true)) {
				if (subBuf.length() > 0)
					subBuf.append(" \u00b7 ");
				subBuf.append(truncate(text));
				if (!field.isEncrypted())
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
				String fullStatus = formatFieldValue(statusField, rowIndex, rowCtx);
				statusLabel = truncate(fullStatus);
				if (!Util.isEmpty(fullStatus, true) && !statusField.isEncrypted())
					searchBuf.append(' ').append(fullStatus);
			}
		}

		boolean inactive = false;
		if (activeField != null) {
			Object activeVal = gridTab.getValue(rowIndex, activeField.getColumnName());
			if (activeVal != null) {
				String s = activeVal.toString();
				inactive = "N".equalsIgnoreCase(s) || "false".equalsIgnoreCase(s);
			}
		}

		RecordSummary summary = new RecordSummary(rowIndex, title, subtitle, statusLabel, statusCode,
				inactive, searchBuf.toString().toLowerCase(Locale.ROOT));
		cache.put(rowIndex, summary);
		return summary;
	}

	private String truncate(String text) {
		if (text == null)
			return "";
		if (text.length() > MAX_FIELD_TEXT_LENGTH)
			return text.substring(0, MAX_FIELD_TEXT_LENGTH - 3) + "...";
		return text;
	}

	private String formatFieldValue(GridField field, int rowIndex, GridRowCtx rowCtx) {
		if (!field.isDisplayedGrid(rowCtx, true))
			return "";
		Object value = gridTab.getValue(rowIndex, field.getColumnName());
		if (value == null)
			return "";
		if (field.isEncrypted())
			return "";

		int dt = field.getDisplayType();
		String text;
		if (DisplayType.isLookup(dt)) {
			Lookup lookup = field.getLookup();
			text = lookup != null ? lookup.getDisplay(value) : value.toString();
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

	private boolean isRowLoaded(int rowIndex) {
		GridTable tableModel = gridTab != null ? gridTab.getTableModel() : null;
		return tableModel == null || tableModel.isRowLoaded(rowIndex);
	}

	private int countLoadedRows(int rowCount) {
		GridTable tableModel = gridTab != null ? gridTab.getTableModel() : null;
		if (tableModel == null)
			return rowCount;
		int loaded = 0;
		for (int i = 0; i < rowCount; i++) {
			if (tableModel.isRowLoaded(i))
				loaded++;
		}
		return loaded;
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
		int loadedCount = countLoadedRows(rowCount);
		boolean partialScan = loadedCount < rowCount;

		if (Util.isEmpty(query, true)) {
			if (maxResults <= 0 || rowCount <= maxResults) {
				for (int i = 0; i < rowCount; i++) {
					if (!isRowLoaded(i))
						continue;
					RecordSummary s = getSummary(i);
					if (s != null)
						items.add(s);
				}
				return new FilterResult(items, rowCount, false, partialScan, loadedCount);
			}
			int currentRow = Math.max(0, Math.min(gridTab.getCurrentRow(), rowCount - 1));
			int windowStart = (currentRow / maxResults) * maxResults;
			int windowEnd = Math.min(rowCount, windowStart + maxResults);
			for (int i = windowStart; i < windowEnd; i++) {
				if (!isRowLoaded(i))
					continue;
				RecordSummary s = getSummary(i);
				if (s != null)
					items.add(s);
			}
			return new FilterResult(items, rowCount, rowCount > maxResults, partialScan, loadedCount);
		}

		String trimmed = query.trim();
		if (ROW_NUMBER_PATTERN.matcher(trimmed).matches()) {
			int targetRow = parseDirectRowJump(trimmed);
			if (targetRow >= 0) {
				if (isRowLoaded(targetRow)) {
					RecordSummary s = getSummary(targetRow);
					if (s != null)
						items.add(s);
				} else {
					String label = "#" + (targetRow + 1);
					items.add(new RecordSummary(targetRow, label, "", null, null, false, label));
				}
			}
			return new FilterResult(items, items.size(), false, false, loadedCount);
		}

		String needle = trimmed.toLowerCase(Locale.ROOT);
		int matches = 0;
		boolean truncated = false;
		for (int i = 0; i < rowCount; i++) {
			if (!isRowLoaded(i))
				continue;
			RecordSummary s = getSummary(i);
			if (s != null && s.searchableText.contains(needle)) {
				matches++;
				if (maxResults <= 0 || items.size() < maxResults) {
					items.add(s);
				} else {
					truncated = true;
					break;
				}
			}
		}
		return new FilterResult(items, matches, truncated, partialScan, loadedCount);
	}
}

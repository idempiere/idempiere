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
package org.adempiere.report.jasper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.compiere.model.MColumn;
import org.compiere.model.MReportView;
import org.compiere.model.MTable;
import org.compiere.model.Query;
import org.compiere.model.X_AD_ReportView_Col;
import org.compiere.print.MPrintFormat;
import org.compiere.print.MPrintFormatItem;
import org.compiere.util.CLogger;
import org.compiere.util.DB;
import org.compiere.util.DisplayType;
import org.compiere.util.Util;

/**
 * Builds a portable (PostgreSQL and Oracle) JasperReports SQL query and field
 * metadata from an {@link MPrintFormat}.
 */
class PrintFormatQueryBuilder {

	private static final CLogger log = CLogger.getCLogger(PrintFormatQueryBuilder.class);
	private static final Pattern LOGIC_TOKEN_PATTERN = Pattern.compile("@([A-Za-z0-9_]+)@");
	private static final Pattern CONTEXT_TOKEN_PATTERN = Pattern.compile("'?@([#$]?[A-Za-z0-9_]+(?::[^'@\\s]*)?)@'?");
	private static final String SQL_SCRIPT_PREFIX = "@SQL=";

	static final class FieldInfo {
		private final String fieldName;
		private final Class<?> valueClass;
		private final MColumn column;
		private final int displayType;
		private final String selectExpression;
		private final boolean groupFunction;
		private final boolean sqlScript;

		FieldInfo(String fieldName, Class<?> valueClass, MColumn column, int displayType,
				String selectExpression, boolean groupFunction, boolean sqlScript) {
			this.fieldName = fieldName;
			this.valueClass = valueClass;
			this.column = column;
			this.displayType = displayType;
			this.selectExpression = selectExpression;
			this.groupFunction = groupFunction;
			this.sqlScript = sqlScript;
		}

		String getFieldName() {
			return fieldName;
		}

		Class<?> getValueClass() {
			return valueClass;
		}

		MColumn getColumn() {
			return column;
		}

		int getDisplayType() {
			return displayType;
		}

		String getSelectExpression() {
			return selectExpression;
		}

		boolean isGroupFunction() {
			return groupFunction;
		}

		boolean isSqlScript() {
			return sqlScript;
		}
	}

	static final class QueryResult {
		private final String tableName;
		private final String sql;
		private final String keyColumnName;
		private final Class<?> keyColumnClass;
		private final List<FieldInfo> fields;
		private final Map<Integer, FieldInfo> fieldByItemId;
		private final Map<String, FieldInfo> fieldByColumnName;

		QueryResult(String tableName, String sql, String keyColumnName, Class<?> keyColumnClass,
				List<FieldInfo> fields, Map<Integer, FieldInfo> fieldByItemId,
				Map<String, FieldInfo> fieldByColumnName) {
			this.tableName = tableName;
			this.sql = sql;
			this.keyColumnName = keyColumnName;
			this.keyColumnClass = keyColumnClass;
			this.fields = fields;
			this.fieldByItemId = fieldByItemId;
			this.fieldByColumnName = fieldByColumnName;
		}

		String getTableName() {
			return tableName;
		}

		String getSql() {
			return sql;
		}

		String getKeyColumnName() {
			return keyColumnName;
		}

		Class<?> getKeyColumnClass() {
			return keyColumnClass;
		}

		String getFormParameterName() {
			return isUuidKeyColumn(keyColumnName, keyColumnClass) ? "RECORD_UU" : "RECORD_ID";
		}

		List<FieldInfo> getFields() {
			return fields;
		}

		FieldInfo getFieldForItem(int printFormatItemId) {
			return fieldByItemId.get(Integer.valueOf(printFormatItemId));
		}

		FieldInfo getFieldByColumnName(String columnName) {
			if (columnName == null)
				return null;
			return fieldByColumnName.get(columnName.toUpperCase());
		}
	}

	/**
	 * Build SQL query and field list for the given print format.
	 *
	 * @param ctx context
	 * @param format print format
	 * @param trxName transaction name
	 * @param isSubreport true when building query for an included child print format
	 * @param joinColumnName parent-child join column name (required when isSubreport is true)
	 * @return query result with SQL text and field metadata
	 */
	QueryResult build(Properties ctx, MPrintFormat format, String trxName,
			boolean isSubreport, String joinColumnName) {
		MReportView reportView = null;
		int tableId = format.getAD_Table_ID();
		if (format.getAD_ReportView_ID() > 0) {
			reportView = new MReportView(ctx, format.getAD_ReportView_ID(), trxName);
			if (reportView.get_ID() > 0 && reportView.getAD_Table_ID() > 0) {
				tableId = reportView.getAD_Table_ID();
			}
		}

		MTable table = MTable.get(ctx, tableId, trxName);
		if (table == null || table.get_ID() <= 0) {
			throw new IllegalArgumentException("Table not found for Print Format: " + format.getName());
		}
		String baseTableName = table.getTableName();
		String queryTableName = baseTableName;
		boolean useTranslationView = false;
		Pattern translateTablePattern = null;
		if (format.isTranslationView() && baseTableName.toLowerCase().endsWith("_v")) {
			if (DB.isTableOrViewExists(baseTableName + "t")) {
				queryTableName = baseTableName + "t";
				useTranslationView = true;
				translateTablePattern = Pattern.compile("\\b" + Pattern.quote(baseTableName) + "\\b", Pattern.CASE_INSENSITIVE);
			}
		}

		Map<Integer, X_AD_ReportView_Col> rvColByColumnId = new HashMap<Integer, X_AD_ReportView_Col>();
		if (reportView != null && reportView.get_ID() > 0) {
			List<X_AD_ReportView_Col> rvCols = new Query(ctx, X_AD_ReportView_Col.Table_Name,
					X_AD_ReportView_Col.COLUMNNAME_AD_ReportView_ID + "=?", trxName)
					.setParameters(Integer.valueOf(reportView.get_ID()))
					.setOnlyActiveRecords(true)
					.list();
			for (X_AD_ReportView_Col rvCol : rvCols) {
				rvColByColumnId.put(Integer.valueOf(rvCol.getAD_Column_ID()), rvCol);
			}
		}

		MPrintFormatItem[] items = PrintFormatToJasperConverter.getPrintFormatItems(format);
		Set<String> referencedLogicColumns = collectDisplayLogicColumns(items);

		Map<String, FieldInfo> fieldsByName = new LinkedHashMap<String, FieldInfo>();
		Map<Integer, FieldInfo> fieldByItemId = new HashMap<Integer, FieldInfo>();
		Map<String, FieldInfo> fieldByColumnName = new HashMap<String, FieldInfo>();
		List<String> groupByExpressions = new ArrayList<String>();
		boolean hasGroupFunction = false;

		for (MPrintFormatItem item : items) {
			if (!item.isActive())
				continue;

			String pft = item.getPrintFormatType();
			if (MPrintFormatItem.PRINTFORMATTYPE_Script.equals(pft)) {
				String script = item.getScript();
				if (script != null && script.trim().startsWith(SQL_SCRIPT_PREFIX)) {
					if (item.isPrinted() || item.isGroupBy() || item.getSortNo() != 0) {
						String sqlExpr = script.trim().substring(SQL_SCRIPT_PREFIX.length()).trim();
						if (!Util.isEmpty(sqlExpr, true)) {
							sqlExpr = replaceContextParams(sqlExpr, "Script of " + item.getName());
							if (translateTablePattern != null) {
								sqlExpr = translateTablePattern.matcher(sqlExpr).replaceAll(queryTableName);
							}
							String fieldName = sanitizeIdentifier("script_" + item.getAD_PrintFormatItem_ID());
							FieldInfo fi = new FieldInfo(fieldName, String.class, null, DisplayType.String,
									"(" + sqlExpr + ") AS " + fieldName, false, true);
							fieldsByName.put(fieldName.toUpperCase(), fi);
							fieldByItemId.put(Integer.valueOf(item.getAD_PrintFormatItem_ID()), fi);
							groupByExpressions.add("(" + sqlExpr + ")");
						}
					}
				} else if (item.isPrinted() && !Util.isEmpty(script, true)) {
					log.warning("Skipping non-SQL BeanShell script item in V1 conversion: "
							+ format.getName() + " / " + item.getName());
				}
				continue;
			}

			int columnId = item.getAD_Column_ID();
			if (columnId <= 0)
				continue;

			MColumn column = MColumn.get(ctx, columnId, trxName);
			if (column == null || column.get_ID() <= 0)
				continue;

			String colName = column.getColumnName();
			boolean needed = item.isPrinted()
					|| item.isGroupBy()
					|| item.getSortNo() != 0
					|| MPrintFormatItem.PRINTFORMATTYPE_PrintFormat.equals(pft)
					|| column.isKey()
					|| referencedLogicColumns.contains(colName.toUpperCase());

			if (!needed)
				continue;

			FieldInfo fi = addColumnField(column, rvColByColumnId, fieldsByName, fieldByColumnName, groupByExpressions,
					translateTablePattern, queryTableName);
			if (fi != null) {
				fieldByItemId.put(Integer.valueOf(item.getAD_PrintFormatItem_ID()), fi);
				if (fi.isGroupFunction()) {
					hasGroupFunction = true;
				}
			}
		}

		// Ensure columns referenced in DisplayLogic exist even if no PrintFormatItem maps them
		for (String logicColUpper : referencedLogicColumns) {
			if (!fieldByColumnName.containsKey(logicColUpper)) {
				MColumn column = findColumnIgnoreCase(table, logicColUpper);
				if (column != null) {
					FieldInfo fi = addColumnField(column, rvColByColumnId, fieldsByName, fieldByColumnName, groupByExpressions,
							translateTablePattern, queryTableName);
					if (fi != null && fi.isGroupFunction()) {
						hasGroupFunction = true;
					}
				}
			}
		}

		// Resolve key/filter column
		String filterColName = null;
		Class<?> filterColClass = Integer.class;
		if (isSubreport && !Util.isEmpty(joinColumnName, true)) {
			filterColName = joinColumnName;
			MColumn joinCol = table.getColumn(joinColumnName);
			if (joinCol != null) {
				FieldInfo fi = addColumnField(joinCol, rvColByColumnId, fieldsByName, fieldByColumnName, groupByExpressions,
						translateTablePattern, queryTableName);
				if (fi != null) {
					filterColClass = fi.getValueClass();
				}
			}
		} else if (format.isForm()) {
			MColumn keyCol = resolveFormKeyColumn(table);
			if (keyCol != null) {
				filterColName = keyCol.getColumnName();
				FieldInfo fi = addColumnField(keyCol, rvColByColumnId, fieldsByName, fieldByColumnName, groupByExpressions,
						translateTablePattern, queryTableName);
				if (fi != null) {
					filterColClass = fi.getValueClass();
				}
			}
		}

		// Ensure at least one column is selected so SQL stays valid
		if (fieldsByName.isEmpty()) {
			MColumn fallback = resolveFormKeyColumn(table);
			if (fallback == null && table.getColumns(false).length > 0) {
				fallback = table.getColumns(false)[0];
			}
			if (fallback != null) {
				addColumnField(fallback, rvColByColumnId, fieldsByName, fieldByColumnName, groupByExpressions,
						translateTablePattern, queryTableName);
			}
		}

		List<FieldInfo> fields = new ArrayList<FieldInfo>(fieldsByName.values());
		StringBuilder sql = new StringBuilder();
		sql.append("SELECT ");
		for (int i = 0; i < fields.size(); i++) {
			if (i > 0) {
				sql.append(",\n       ");
			}
			sql.append(fields.get(i).getSelectExpression());
		}
		sql.append("\nFROM ").append(queryTableName);

		// WHERE clause
		List<String> whereParts = new ArrayList<String>();
		if (isSubreport) {
			if (!Util.isEmpty(filterColName, true)) {
				whereParts.add(queryTableName + "." + filterColName + " = $P{" + filterColName + "}");
			}
		} else if (format.isForm()) {
			if (Util.isEmpty(filterColName, true)) {
				throw new IllegalStateException("Cannot resolve key column for form Print Format '"
						+ format.getName() + "' (table " + baseTableName + ")");
			}
			String formParam = isUuidKeyColumn(filterColName, filterColClass) ? "RECORD_UU" : "RECORD_ID";
			whereParts.add(queryTableName + "." + filterColName + " = $P{" + formParam + "}");
		}

		if (table.getColumn("AD_Client_ID") != null) {
			String accessLevel = table.getAccessLevel();
			if (MTable.ACCESSLEVEL_SystemOnly.equals(accessLevel)
					|| MTable.ACCESSLEVEL_SystemPlusClient.equals(accessLevel)
					|| MTable.ACCESSLEVEL_All.equals(accessLevel)) {
				whereParts.add(queryTableName + ".AD_Client_ID IN (0, $P{AD_CLIENT_ID})");
			} else {
				whereParts.add(queryTableName + ".AD_Client_ID = $P{AD_CLIENT_ID}");
			}
		}

		if (table.getColumn("AD_Org_ID") != null) {
			whereParts.add(buildRoleOrgAccessPredicate(queryTableName));
		}

		if (useTranslationView) {
			whereParts.add(queryTableName + ".AD_Language = $P{CURRENT_LANG}");
		}

		if (reportView != null && !Util.isEmpty(reportView.getWhereClause(), true)) {
			String wc = replaceContextParams(reportView.getWhereClause().trim(), "ReportView WHERE clause");
			if (translateTablePattern != null) {
				wc = translateTablePattern.matcher(wc).replaceAll(queryTableName);
			}
			whereParts.add("(" + wc + ")");
		}

		if (!whereParts.isEmpty()) {
			sql.append("\nWHERE ");
			for (int i = 0; i < whereParts.size(); i++) {
				if (i > 0) {
					sql.append("\n  AND ");
				}
				sql.append(whereParts.get(i));
			}
		}

		// GROUP BY clause (when AD_ReportView_Col defines group functions)
		if (hasGroupFunction && !groupByExpressions.isEmpty()) {
			sql.append("\nGROUP BY ");
			for (int i = 0; i < groupByExpressions.size(); i++) {
				if (i > 0) {
					sql.append(", ");
				}
				sql.append(groupByExpressions.get(i));
			}
		}

		// ORDER BY clause: IsGroupBy columns first (in SeqNo order), then SortNo items
		String orderBy = buildOrderBy(items, fieldByItemId);
		if (!Util.isEmpty(orderBy, true)) {
			sql.append("\nORDER BY ").append(orderBy);
		}

		return new QueryResult(baseTableName, sql.toString(), filterColName, filterColClass,
				fields, fieldByItemId, fieldByColumnName);
	}

	private FieldInfo addColumnField(MColumn column, Map<Integer, X_AD_ReportView_Col> rvColByColumnId,
			Map<String, FieldInfo> fieldsByName, Map<String, FieldInfo> fieldByColumnName,
			List<String> groupByExpressions, Pattern translateTablePattern, String queryTableName) {
		String colName = column.getColumnName();
		String upper = colName.toUpperCase();
		FieldInfo existing = fieldByColumnName.get(upper);
		if (existing != null) {
			return existing;
		}

		X_AD_ReportView_Col rvCol = rvColByColumnId.get(Integer.valueOf(column.getAD_Column_ID()));
		boolean isGroupFunc = rvCol != null && rvCol.isGroupFunction();
		String fnCol = rvCol != null ? rvCol.getFunctionColumn() : null;
		String columnSql = column.getColumnSQL();
		String baseExpr;
		boolean isVirtual = !Util.isEmpty(columnSql, true);
		if (isVirtual) {
			String cleaned = columnSql.trim();
			if (cleaned.startsWith(MColumn.VIRTUAL_SEARCH_COLUMN_PREFIX)) {
				cleaned = cleaned.substring(MColumn.VIRTUAL_SEARCH_COLUMN_PREFIX.length()).trim();
			}
			if (cleaned.startsWith(MColumn.VIRTUAL_UI_COLUMN_PREFIX)) {
				cleaned = "NULL";
			}
			cleaned = replaceContextParams(cleaned, "ColumnSQL of " + colName);
			if (translateTablePattern != null) {
				cleaned = translateTablePattern.matcher(cleaned).replaceAll(queryTableName);
			}
			baseExpr = "(" + cleaned + ")";
		} else {
			baseExpr = queryTableName + "." + colName;
		}

		String selectExpr;
		String groupExpr;
		if (!Util.isEmpty(fnCol, true)) {
			String fnExpr = replaceContextParams(fnCol.trim(), "FunctionColumn of " + colName).replace("@", baseExpr);
			selectExpr = fnExpr + " AS " + colName;
			groupExpr = isGroupFunc ? null : fnExpr;
		} else if (isVirtual) {
			selectExpr = baseExpr + " AS " + colName;
			groupExpr = isGroupFunc ? null : baseExpr;
		} else {
			selectExpr = baseExpr;
			groupExpr = isGroupFunc ? null : baseExpr;
		}

		int displayType = column.getAD_Reference_ID();
		Class<?> valueClass = mapDisplayTypeToJavaClass(displayType);
		FieldInfo fi = new FieldInfo(colName, valueClass, column, displayType, selectExpr, isGroupFunc, false);
		fieldsByName.put(upper, fi);
		fieldByColumnName.put(upper, fi);
		if (groupExpr != null) {
			groupByExpressions.add(groupExpr);
		}
		return fi;
	}

	private String buildOrderBy(MPrintFormatItem[] items, Map<Integer, FieldInfo> fieldByItemId) {
		List<MPrintFormatItem> groupItems = new ArrayList<MPrintFormatItem>();
		List<MPrintFormatItem> sortItems = new ArrayList<MPrintFormatItem>();
		for (MPrintFormatItem item : items) {
			if (!item.isActive())
				continue;
			FieldInfo fi = fieldByItemId.get(Integer.valueOf(item.getAD_PrintFormatItem_ID()));
			if (fi == null)
				continue;
			if (item.isGroupBy()) {
				groupItems.add(item);
			}
			if (item.getSortNo() != 0) {
				sortItems.add(item);
			}
		}

		groupItems.sort(Comparator.comparingInt(MPrintFormatItem::getSeqNo));
		sortItems.sort(Comparator.comparingInt(i -> Math.abs(i.getSortNo())));

		List<String> orderClauses = new ArrayList<String>();
		Set<String> added = new HashSet<String>();
		for (MPrintFormatItem item : groupItems) {
			FieldInfo fi = fieldByItemId.get(Integer.valueOf(item.getAD_PrintFormatItem_ID()));
			String key = fi.getFieldName().toUpperCase();
			if (added.add(key)) {
				boolean desc = item.isDesc() || item.getSortNo() < 0;
				orderClauses.add(fi.getFieldName() + (desc ? " DESC" : " ASC"));
			}
		}
		for (MPrintFormatItem item : sortItems) {
			FieldInfo fi = fieldByItemId.get(Integer.valueOf(item.getAD_PrintFormatItem_ID()));
			String key = fi.getFieldName().toUpperCase();
			if (added.add(key)) {
				boolean desc = item.isDesc() || item.getSortNo() < 0;
				orderClauses.add(fi.getFieldName() + (desc ? " DESC" : " ASC"));
			}
		}
		return String.join(", ", orderClauses);
	}

	private String buildRoleOrgAccessPredicate(String queryTableName) {
		return "(" + queryTableName + ".AD_Org_ID = 0"
				+ " OR EXISTS (SELECT 1 FROM AD_Role r"
				+ " WHERE r.AD_Role_ID = $P{AD_ROLE_ID} AND r.IsActive = 'Y'"
				+ " AND (r.IsAccessAllOrgs = 'Y'"
				+ " OR (r.IsUseUserOrgAccess = 'N' AND EXISTS ("
				+ "SELECT 1 FROM AD_Role_OrgAccess oa"
				+ " WHERE oa.AD_Role_ID = r.AD_Role_ID"
				+ " AND oa.AD_Org_ID = " + queryTableName + ".AD_Org_ID"
				+ " AND oa.AD_Client_ID = $P{AD_CLIENT_ID}"
				+ " AND oa.IsActive = 'Y'))"
				+ " OR (r.IsUseUserOrgAccess = 'Y' AND EXISTS ("
				+ "SELECT 1 FROM AD_User_OrgAccess uo"
				+ " WHERE uo.AD_User_ID = $P{AD_USER_ID}"
				+ " AND uo.AD_Org_ID = " + queryTableName + ".AD_Org_ID"
				+ " AND uo.AD_Client_ID = $P{AD_CLIENT_ID}"
				+ " AND uo.IsActive = 'Y')))))";
	}

	private MColumn resolveFormKeyColumn(MTable table) {
		String[] keys = table.getKeyColumns();
		if (keys != null && keys.length == 1) {
			MColumn col = table.getColumn(keys[0]);
			if (col != null)
				return col;
		}
		// Views like C_Order_Header_v have no IsKey column; prefer <BaseName>_ID then first parent/ID column
		String tableName = table.getTableName();
		String candidate = null;
		String upper = tableName.toUpperCase();
		if (upper.endsWith("_HEADER_VT")) {
			candidate = tableName.substring(0, tableName.length() - 10) + "_ID";
		} else if (upper.endsWith("_HEADER_V")) {
			candidate = tableName.substring(0, tableName.length() - 9) + "_ID";
		} else if (upper.endsWith("_VT")) {
			candidate = tableName.substring(0, tableName.length() - 3) + "_ID";
		} else if (upper.endsWith("_V")) {
			candidate = tableName.substring(0, tableName.length() - 2) + "_ID";
		}
		if (candidate != null) {
			MColumn col = findColumnIgnoreCase(table, candidate);
			if (col != null)
				return col;
		}
		for (MColumn col : table.getColumns(false)) {
			if (col.isParent() && col.getColumnName().toUpperCase().endsWith("_ID")) {
				return col;
			}
		}
		return null;
	}

	private static boolean isUuidKeyColumn(String columnName, Class<?> columnClass) {
		return String.class.equals(columnClass)
				|| (columnName != null && columnName.toUpperCase().endsWith("_UU"));
	}

	private MColumn findColumnIgnoreCase(MTable table, String columnName) {
		for (MColumn col : table.getColumns(false)) {
			if (col.getColumnName().equalsIgnoreCase(columnName)) {
				return col;
			}
		}
		return null;
	}

	private Set<String> collectDisplayLogicColumns(MPrintFormatItem[] items) {
		Set<String> cols = new HashSet<String>();
		for (MPrintFormatItem item : items) {
			if (!item.isActive() || !item.isPrinted())
				continue;
			addColumnTokens(item.getDisplayLogic(), cols);
			if (item.isTypeImage() && !item.isImageField() && !item.isImageIsAttached()) {
				addColumnTokens(item.getImageURL(), cols);
			}
		}
		return cols;
	}

	private void addColumnTokens(String text, Set<String> cols) {
		if (Util.isEmpty(text, true))
			return;
		Matcher m = LOGIC_TOKEN_PATTERN.matcher(text);
		while (m.find()) {
			String token = m.group(1);
			if (!token.startsWith("*") && !token.startsWith("#")) {
				cols.add(token.toUpperCase());
			}
		}
	}

	private String replaceContextParams(String sql, String sourceDescription) {
		if (sql == null)
			return "";
		Matcher m = CONTEXT_TOKEN_PATTERN.matcher(sql);
		StringBuffer sb = new StringBuffer();
		List<String> unresolved = new ArrayList<String>();
		while (m.find()) {
			String rawMatch = m.group(0);
			String token = m.group(1);
			boolean quoted = rawMatch.startsWith("'") && rawMatch.endsWith("'");
			String replacement = mapStandardSqlContextParam(token, quoted);
			if (replacement != null) {
				m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
			} else {
				unresolved.add("@" + token + "@");
				m.appendReplacement(sb, Matcher.quoteReplacement(rawMatch));
			}
		}
		m.appendTail(sb);
		if (!unresolved.isEmpty()) {
			throw new IllegalStateException("Unresolved context variable(s) in " + sourceDescription
					+ ": " + unresolved);
		}
		return sb.toString();
	}

	private static String mapStandardSqlContextParam(String token, boolean quoted) {
		String normalized = token;
		int defaultIdx = normalized.indexOf(':');
		if (defaultIdx > 0) {
			normalized = normalized.substring(0, defaultIdx);
		}
		if (normalized.startsWith("#") || normalized.startsWith("$")) {
			normalized = normalized.substring(1);
		}
		if ("AD_Client_ID".equalsIgnoreCase(normalized)) {
			return quoted ? "'$P{AD_CLIENT_ID}'" : "$P{AD_CLIENT_ID}";
		}
		if ("AD_Org_ID".equalsIgnoreCase(normalized)) {
			return quoted ? "'$P{AD_ORG_ID}'" : "$P{AD_ORG_ID}";
		}
		if ("AD_User_ID".equalsIgnoreCase(normalized)) {
			return quoted ? "'$P{AD_USER_ID}'" : "$P{AD_USER_ID}";
		}
		if ("AD_Role_ID".equalsIgnoreCase(normalized)) {
			return quoted ? "'$P{AD_ROLE_ID}'" : "$P{AD_ROLE_ID}";
		}
		if ("AD_Language".equalsIgnoreCase(normalized) || "CURRENT_LANG".equalsIgnoreCase(normalized)) {
			return "$P{CURRENT_LANG}";
		}
		if ("AD_Client_Name".equalsIgnoreCase(normalized)) {
			return "$P{AD_CLIENT_NAME}";
		}
		if ("AD_Org_Name".equalsIgnoreCase(normalized)) {
			return "$P{AD_ORG_NAME}";
		}
		if ("AD_User_Name".equalsIgnoreCase(normalized)) {
			return "$P{AD_USER_NAME}";
		}
		if ("AD_Role_Name".equalsIgnoreCase(normalized)) {
			return "$P{AD_ROLE_NAME}";
		}
		return null;
	}

	static Class<?> mapDisplayTypeToJavaClass(int displayType) {
		if (displayType == DisplayType.Amount
				|| displayType == DisplayType.Number
				|| displayType == DisplayType.Quantity
				|| displayType == DisplayType.CostPrice) {
			return java.math.BigDecimal.class;
		}
		if (displayType == DisplayType.Integer
				|| displayType == DisplayType.ID
				|| displayType == DisplayType.Table
				|| displayType == DisplayType.TableDir
				|| displayType == DisplayType.Search
				|| displayType == DisplayType.Location
				|| displayType == DisplayType.Account
				|| displayType == DisplayType.Locator
				|| displayType == DisplayType.PAttribute
				|| displayType == DisplayType.Image
				|| displayType == DisplayType.Assignment
				|| displayType == DisplayType.Chart
				|| displayType == DisplayType.Color
				|| displayType == DisplayType.RecordID) {
			return Integer.class;
		}
		if (DisplayType.isDate(displayType)) {
			return java.sql.Timestamp.class;
		}
		if (displayType == DisplayType.Binary) {
			return java.io.InputStream.class;
		}
		return String.class;
	}

	static String sanitizeIdentifier(String raw) {
		if (Util.isEmpty(raw, true))
			return "field";
		String s = raw.replaceAll("[^A-Za-z0-9_]", "_");
		if (Character.isDigit(s.charAt(0))) {
			s = "_" + s;
		}
		return s;
	}
}

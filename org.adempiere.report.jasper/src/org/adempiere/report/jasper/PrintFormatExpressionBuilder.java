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
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.adempiere.report.jasper.PrintFormatQueryBuilder.FieldInfo;
import org.adempiere.report.jasper.PrintFormatQueryBuilder.QueryResult;
import org.compiere.model.MColumn;
import org.compiere.print.MPrintFormatItem;
import org.compiere.util.CLogger;
import org.compiere.util.DisplayType;
import org.compiere.util.Language;
import org.compiere.util.Msg;
import org.compiere.util.Util;

/**
 * Generates Java 1.5-compatible, Jaspersoft Studio-safe JRXML expressions
 * using iDempiere's {@link MsgResourceBundle} ({@code str()}) and
 * {@link ColumnLookup} ({@code $P{COLUMN_LOOKUP}}).
 */
class PrintFormatExpressionBuilder {

	private static final CLogger log = CLogger.getCLogger(PrintFormatExpressionBuilder.class);
	private static final Pattern TOKEN_PATTERN = Pattern.compile("@(\\*?[A-Za-z0-9_]+)@");
	private static final Pattern PAGE_COUNT_TOKEN_PATTERN = Pattern.compile("@\\*PageCount@", Pattern.CASE_INSENSITIVE);
	private static final Pattern NUMERIC_LITERAL = Pattern.compile("^-?\\d+(?:\\.\\d+)?$");
	private static final Pattern SIMPLE_LOGIC_TERM = Pattern.compile(
			"^\\s*@(\\*?[A-Za-z0-9_]+)@\\s*(!=|<>|>=|<=|=|!|\\^|>|<)\\s*('[^']*'|\"[^\"]*\"|@\\*?[A-Za-z0-9_]+@|[^'\"@\\s,&|()=!^<>~]+)\\s*$");

	/**
	 * Result of building a label expression that may require report-time evaluation
	 * for {@code @*PageCount@} (either as a single report-evaluated field or split into
	 * an immediate text field and a companion report-evaluated text field).
	 */
	static final class LabelExpression {
		final String nowExpression;
		final String reportExpression;
		final boolean reportFirst;
		final int reportExtraChars;

		private LabelExpression(String nowExpression, String reportExpression, boolean reportFirst, int reportExtraChars) {
			this.nowExpression = nowExpression;
			this.reportExpression = reportExpression;
			this.reportFirst = reportFirst;
			this.reportExtraChars = reportExtraChars;
		}

		static LabelExpression nowOnly(String expr) {
			return new LabelExpression(expr, null, false, 0);
		}

		static LabelExpression reportOnly(String expr) {
			return new LabelExpression(null, expr, false, 0);
		}

		static LabelExpression split(String nowExpr, String reportExpr, boolean reportFirst, int reportExtraChars) {
			return new LabelExpression(nowExpr, reportExpr, reportFirst, reportExtraChars);
		}

		boolean hasReportExpression() {
			return reportExpression != null;
		}

		boolean isSplit() {
			return nowExpression != null && reportExpression != null;
		}
	}

	/**
	 * Build a Studio-safe resource bundle lookup expression:
	 * {@code (str("key") != null ? str("key") : "fallback")}
	 */
	String buildStrExpression(String key, String fallback) {
		String safeKey = escapeJavaString(key);
		String safeFallback = escapeJavaString(fallback != null ? fallback : key);
		return "(str(\"" + safeKey + "\") != null ? str(\"" + safeKey + "\") : \"" + safeFallback + "\")";
	}

	private String normalizeLabelTemplate(MPrintFormatItem item, Language lang) {
		String printName = item.getPrintName(lang);
		if (printName == null) {
			return "";
		}
		// Match LayoutEngine: strip <s>...</s> summary-row suffix for non-function rows
		int summaryTagStart = printName.indexOf("<s>");
		int summaryTagEnd = summaryTagStart >= 0 ? printName.indexOf("</s>", summaryTagStart) : -1;
		if (summaryTagStart >= 0 && summaryTagEnd > summaryTagStart) {
			printName = printName.substring(0, summaryTagStart);
		}
		return printName;
	}

	/**
	 * Build label expression parts, separating {@code @*PageCount@} into a report-time
	 * component so it evaluates to total pages rather than the current page number.
	 */
	LabelExpression buildLabelExpressionParts(MPrintFormatItem item, MColumn column, Language lang,
			QueryResult queryResult, String reportTitle) {
		String printName = normalizeLabelTemplate(item, lang);
		Matcher pcMatcher = PAGE_COUNT_TOKEN_PATTERN.matcher(printName);
		if (!pcMatcher.find()) {
			return LabelExpression.nowOnly(buildLabelExpression(item, column, lang, queryResult, reportTitle));
		}

		int pcStart = pcMatcher.start();
		int pcEnd = pcMatcher.end();
		boolean hasImmediateBefore = containsImmediateToken(printName.substring(0, pcStart), queryResult);
		boolean hasImmediateAfter = containsImmediateToken(printName.substring(pcEnd), queryResult);

		if (!hasImmediateBefore && !hasImmediateAfter) {
			return LabelExpression.reportOnly(buildTokenizedExpression(printName, lang, queryResult, reportTitle, true));
		}

		if (hasImmediateBefore && !hasImmediateAfter) {
			String nowTemplate = printName.substring(0, pcStart);
			String reportTemplate = printName.substring(pcStart);
			int extraChars = Math.max(0, reportTemplate.length() - (pcEnd - pcStart));
			return LabelExpression.split(
					buildTokenizedExpression(nowTemplate, lang, queryResult, reportTitle, false),
					buildTokenizedExpression(reportTemplate, lang, queryResult, reportTitle, true),
					false, extraChars);
		}

		// @*PageCount@ precedes an immediate token (e.g. "@*PageCount@ / @*Page@")
		String reportTemplate = printName.substring(0, pcEnd);
		String nowTemplate = printName.substring(pcEnd);
		return LabelExpression.split(
				buildTokenizedExpression(nowTemplate, lang, queryResult, reportTitle, false),
				buildTokenizedExpression(reportTemplate, lang, queryResult, reportTitle, true),
				true, pcStart);
	}

	/**
	 * Build label expression for a column header or text print format item.
	 */
	String buildLabelExpression(MPrintFormatItem item, MColumn column, Language lang,
			QueryResult queryResult, String reportTitle) {
		String printName = normalizeLabelTemplate(item, lang);

		// Match LayoutEngine: preserve custom PrintName (e.g. " - ", "Customer No\t:") even if
		// IsCentrallyMaintained is true; only resolve via AD_Element/AD_Message when PrintName is
		// blank or matches the column's base name.
		if (item.isCentrallyMaintained() && column != null && !printName.contains("@")) {
			String colName = column.getName() != null ? column.getName().trim() : "";
			if (Util.isEmpty(printName, true) || printName.trim().equals(colName)) {
				String fallback = !Util.isEmpty(printName, false) ? printName : column.getName();
				return buildStrExpression(column.getColumnName(), fallback);
			}
		}

		// Parse @Token@ placeholders (e.g. @*Page@, @*ReportName@, @*CurrentDateTime@, @ColumnName@)
		if (printName.contains("@")) {
			return buildTokenizedExpression(printName, lang, queryResult, reportTitle, false);
		}

		if (Util.isEmpty(printName, false)) {
			if (column != null) {
				return buildStrExpression(column.getColumnName(), column.getName());
			}
			return "\"\"";
		}

		// Normalize tabs in PrintName so PDF rendering doesn't collapse them
		String normalizedPrintName = printName.replace('\t', ' ');

		// Custom text: use str() if a matching translation key exists, otherwise preserve literal
		if (lang != null && Msg.hasTranslation(lang.getAD_Language(), normalizedPrintName.trim())) {
			return buildStrExpression(normalizedPrintName.trim(), normalizedPrintName);
		}
		return "\"" + escapeJavaString(normalizedPrintName) + "\"";
	}

	private boolean containsImmediateToken(String segment, QueryResult queryResult) {
		if (Util.isEmpty(segment, true)) {
			return false;
		}
		Matcher m = TOKEN_PATTERN.matcher(segment);
		while (m.find()) {
			String token = m.group(1);
			if ("*Page".equalsIgnoreCase(token)) {
				return true;
			}
			if (!"*PageCount".equalsIgnoreCase(token)
					&& !"*ReportName".equalsIgnoreCase(token)
					&& !"*CurrentDateTime".equalsIgnoreCase(token)
					&& !"*Header".equalsIgnoreCase(token)
					&& !"*CopyInfo".equalsIgnoreCase(token)
					&& !"*MultiPageInfo".equalsIgnoreCase(token)
					&& queryResult != null && queryResult.getFieldByColumnName(token) != null) {
				return true;
			}
		}
		return false;
	}

	private String buildTokenizedExpression(String template, Language lang,
			QueryResult queryResult, String reportTitle, boolean evaluatePageCount) {
		Matcher m = TOKEN_PATTERN.matcher(template);
		List<String> parts = new ArrayList<String>();
		int lastEnd = 0;
		while (m.find()) {
			if (m.start() > lastEnd) {
				parts.add("\"" + escapeJavaString(template.substring(lastEnd, m.start())) + "\"");
			}
			String token = m.group(1);
			if ("*Page".equalsIgnoreCase(token)) {
				parts.add("String.valueOf($V{PAGE_NUMBER})");
			} else if ("*PageCount".equalsIgnoreCase(token)) {
				if (!evaluatePageCount) {
					log.warning("Evaluating @*PageCount@ without report-time evaluation");
				}
				parts.add("String.valueOf($V{PAGE_NUMBER})");
			} else if ("*ReportName".equalsIgnoreCase(token)) {
				parts.add("\"" + escapeJavaString(reportTitle != null ? reportTitle : "") + "\"");
			} else if ("*CurrentDateTime".equalsIgnoreCase(token)) {
				parts.add("String.valueOf(new java.util.Date())");
			} else if ("*Header".equalsIgnoreCase(token)) {
				parts.add("($P{AD_CLIENT_NAME} != null ? $P{AD_CLIENT_NAME} : \"\")");
			} else if ("*CopyInfo".equalsIgnoreCase(token)) {
				parts.add("($P{COPY_INFO} != null ? $P{COPY_INFO} : \"\")");
			} else if ("*MultiPageInfo".equalsIgnoreCase(token)) {
				parts.add("($P{MULTI_PAGE_INFO} != null ? $P{MULTI_PAGE_INFO} : \"\")");
			} else {
				FieldInfo fi = queryResult != null ? queryResult.getFieldByColumnName(token) : null;
				if (fi != null) {
					parts.add("($F{" + fi.getFieldName() + "} != null ? "
							+ buildRawOrLookupExpression(fi, queryResult.getTableName()) + " : \"\")");
				} else {
					parts.add(buildStrExpression(token, token));
				}
			}
			lastEnd = m.end();
		}
		if (lastEnd < template.length()) {
			parts.add("\"" + escapeJavaString(template.substring(lastEnd)) + "\"");
		}
		if (parts.isEmpty()) {
			return "\"\"";
		}
		if (parts.size() == 1) {
			return parts.get(0);
		}
		return String.join(" + ", parts);
	}

	/**
	 * Determine whether a column should be formatted through {@code $P{COLUMN_LOOKUP}}.
	 * Per the updated V1 plan, numeric and date columns use raw {@code $F{...}} with
	 * native JasperReports {@code pattern} attributes instead.
	 */
	boolean usesColumnLookup(FieldInfo fieldInfo) {
		if (fieldInfo == null || fieldInfo.getColumn() == null || fieldInfo.isSqlScript()) {
			return false;
		}
		int refId = fieldInfo.getDisplayType();
		if (DisplayType.isNumeric(refId) || DisplayType.isDate(refId)) {
			return false;
		}
		return DisplayType.isList(refId)
				|| DisplayType.isLookup(refId)
				|| refId == DisplayType.ChosenMultipleSelectionList
				|| refId == DisplayType.ChosenMultipleSelectionSearch
				|| refId == DisplayType.ChosenMultipleSelectionTable
				|| refId == DisplayType.Location
				|| refId == DisplayType.Account
				|| refId == DisplayType.Locator
				|| refId == DisplayType.PAttribute
				|| refId == DisplayType.YesNo
				|| refId == DisplayType.Image;
	}

	/**
	 * Build a text field expression for a data column, applying {@code $P{COLUMN_LOOKUP}}
	 * for reference/lookup types and raw {@code $F{...}} for plain, numeric, and date columns.
	 */
	String buildFieldValueExpression(FieldInfo fieldInfo, String tableName) {
		String fieldRef = "$F{" + fieldInfo.getFieldName() + "}";
		if (!usesColumnLookup(fieldInfo)) {
			return fieldRef;
		}
		String lookupKey = escapeJavaString(tableName + "." + fieldInfo.getColumn().getColumnName());
		return "(" + fieldRef + " != null ? ($P{COLUMN_LOOKUP} != null ? String.valueOf($P{COLUMN_LOOKUP}.apply(\""
				+ lookupKey + "\", " + fieldRef + ")) : String.valueOf(" + fieldRef + ")) : null)";
	}

	private String buildRawOrLookupExpression(FieldInfo fieldInfo, String tableName) {
		if (usesColumnLookup(fieldInfo)) {
			String lookupKey = escapeJavaString(tableName + "." + fieldInfo.getColumn().getColumnName());
			String fieldRef = "$F{" + fieldInfo.getFieldName() + "}";
			return "($P{COLUMN_LOOKUP} != null ? String.valueOf($P{COLUMN_LOOKUP}.apply(\""
					+ lookupKey + "\", " + fieldRef + ")) : String.valueOf(" + fieldRef + "))";
		}
		return "String.valueOf($F{" + fieldInfo.getFieldName() + "})";
	}

	/**
	 * Build a single multi-line Java 1.5-compatible expression for a coalesced Form block
	 * (such as an address stack: {@code BPGreeting + Name / Name2 / BPContactGreeting + Title + ContactName / C_Location_ID}).
	 * Inline items on the same line are separated by a single space; non-empty lines are separated by {@code \n}.
	 * Null or whitespace-only values are skipped cleanly so there is no leading indent or blank line gap.
	 */
	String buildCoalescedBlockExpression(List<List<FieldInfo>> lines, String tableName) {
		List<String> lineConds = new ArrayList<String>();
		List<String> lineExprs = new ArrayList<String>();

		for (List<FieldInfo> line : lines) {
			if (line == null || line.isEmpty()) {
				continue;
			}
			List<String> itemConds = new ArrayList<String>();
			List<String> itemVals = new ArrayList<String>();
			for (FieldInfo fi : line) {
				String ref = "$F{" + fi.getFieldName() + "}";
				String cond = (fi.getValueClass() == String.class)
						? "(" + ref + " != null && " + ref + ".trim().length() > 0)"
						: "(" + ref + " != null)";
				String val = (fi.getValueClass() == String.class && !usesColumnLookup(fi))
						? ref + ".trim()"
						: buildRawOrLookupExpression(fi, tableName);
				itemConds.add(cond);
				itemVals.add(val);
			}

			String lineCond = joinConditionsOr(itemConds);
			String lineExpr;
			if (itemVals.size() == 1) {
				lineExpr = itemVals.get(0);
			} else {
				StringBuilder lb = new StringBuilder();
				for (int i = 0; i < itemVals.size(); i++) {
					if (i > 0) {
						lb.append(" + ");
					}
					if (i == 0) {
						lb.append("(").append(itemConds.get(i)).append(" ? ").append(itemVals.get(i)).append(" : \"\")");
					} else {
						String prevAny = joinConditionsOr(itemConds.subList(0, i));
						lb.append("(").append(itemConds.get(i)).append(" ? (").append(prevAny)
								.append(" ? \" \" : \"\") + ").append(itemVals.get(i)).append(" : \"\")");
					}
				}
				lineExpr = lb.toString();
			}
			lineConds.add(lineCond);
			lineExprs.add(lineExpr);
		}

		if (lineExprs.isEmpty()) {
			return null;
		}
		if (lineExprs.size() == 1) {
			return "(" + lineConds.get(0) + " ? " + lineExprs.get(0) + " : null)";
		}
		String allCond = joinConditionsOr(lineConds);
		StringBuilder bb = new StringBuilder();
		bb.append("(").append(allCond).append(" ? ");
		for (int i = 0; i < lineExprs.size(); i++) {
			if (i > 0) {
				bb.append(" + ");
			}
			if (i == 0) {
				bb.append("(").append(lineConds.get(i)).append(" ? ").append(lineExprs.get(i)).append(" : \"\")");
			} else {
				String prevAny = joinConditionsOr(lineConds.subList(0, i));
				bb.append("(").append(lineConds.get(i)).append(" ? (").append(prevAny)
						.append(" ? \"\\n\" : \"\") + ").append(lineExprs.get(i)).append(" : \"\")");
			}
		}
		bb.append(" : null)");
		return bb.toString();
	}

	private String joinConditionsOr(List<String> conds) {
		if (conds.size() == 1) {
			return conds.get(0);
		}
		StringBuilder sb = new StringBuilder("(");
		for (int i = 0; i < conds.size(); i++) {
			if (i > 0) {
				sb.append(" || ");
			}
			sb.append(conds.get(i));
		}
		sb.append(")");
		return sb.toString();
	}

	/**
	 * Build an image expression using {@code $P{COLUMN_LOOKUP}} for an AD_Image ID column.
	 */
	String buildImageFieldExpression(FieldInfo fieldInfo, String tableName) {
		String fieldRef = "$F{" + fieldInfo.getFieldName() + "}";
		String lookupKey = escapeJavaString(tableName + "." + fieldInfo.getColumn().getColumnName());
		return "(" + fieldRef + " != null && $P{COLUMN_LOOKUP} != null ? (java.awt.Image) $P{COLUMN_LOOKUP}.apply(\""
				+ lookupKey + "\", " + fieldRef + ") : null)";
	}

	/**
	 * Build a text field expression that converts blank strings to {@code null}
	 * so JasperReports {@code isRemoveLineWhenBlank="true"} reliably collapses empty stacked rows.
	 */
	String buildCollapsibleFieldValueExpression(FieldInfo fieldInfo, String tableName) {
		String base = buildFieldValueExpression(fieldInfo, tableName);
		if (usesColumnLookup(fieldInfo)) {
			String fieldRef = "$F{" + fieldInfo.getFieldName() + "}";
			String lookupKey = escapeJavaString(tableName + "." + fieldInfo.getColumn().getColumnName());
			String lookupExpr = "($P{COLUMN_LOOKUP} != null ? String.valueOf($P{COLUMN_LOOKUP}.apply(\""
					+ lookupKey + "\", " + fieldRef + ")) : String.valueOf(" + fieldRef + "))";
			return "(" + fieldRef + " != null && " + lookupExpr + ".trim().length() > 0 ? " + lookupExpr + " : null)";
		}
		if (fieldInfo.getValueClass() == String.class) {
			String fieldRef = "$F{" + fieldInfo.getFieldName() + "}";
			return "(" + fieldRef + " != null && " + fieldRef + ".trim().length() > 0 ? " + fieldRef + " : null)";
		}
		return base;
	}

	/**
	 * Build a Form field expression that optionally prepends {@code PrintName} and appends
	 * {@code PrintNameSuffix}, respecting {@code IsSuppressNull}.
	 * Mirrors {@code StringElement}: inserts a single space between label and value, and
	 * formats numeric/date values using their resolved JasperReports pattern.
	 */
	String buildFormFieldExpression(MPrintFormatItem item, FieldInfo fieldInfo, Language lang,
			QueryResult queryResult, String reportTitle) {
		String printName = item.getPrintName(lang);
		String suffix = item.getPrintNameSuffix(lang);
		boolean hasPrefix = !Util.isEmpty(printName, false);
		boolean hasSuffix = !Util.isEmpty(suffix, false);

		String valueExpr = buildFieldValueExpression(fieldInfo, queryResult.getTableName());
		if (!hasPrefix && !hasSuffix) {
			return valueExpr;
		}

		// When combining with label/suffix, text field class becomes String
		String fieldRef = "$F{" + fieldInfo.getFieldName() + "}";
		String valueStrExpr = buildFormattedValueStringExpression(item, fieldInfo, queryResult.getTableName());

		StringBuilder combined = new StringBuilder();
		if (hasPrefix) {
			combined.append(buildLabelExpression(item, fieldInfo.getColumn(), lang, queryResult, reportTitle));
			if (!printName.endsWith(" ") && !printName.endsWith("\t")) {
				combined.append(" + \" \"");
			}
			combined.append(" + ");
		}
		combined.append(valueStrExpr);
		if (hasSuffix) {
			combined.append(" + \"").append(escapeJavaString(suffix)).append("\"");
		}

		if (item.isSuppressNull()) {
			return "(" + fieldRef + " != null ? " + combined.toString() + " : null)";
		}
		return combined.toString();
	}

	private String buildFormattedValueStringExpression(MPrintFormatItem item, FieldInfo fieldInfo, String tableName) {
		String fieldRef = "$F{" + fieldInfo.getFieldName() + "}";
		if (usesColumnLookup(fieldInfo)) {
			return "(" + fieldRef + " != null ? " + buildRawOrLookupExpression(fieldInfo, tableName) + " : \"\")";
		}
		int refId = fieldInfo.getDisplayType();
		if (DisplayType.isDate(refId)) {
			String pattern = resolveFormatPattern(item, fieldInfo);
			if (!Util.isEmpty(pattern, true)) {
				return "(" + fieldRef + " != null ? new java.text.SimpleDateFormat(\""
						+ escapeJavaString(pattern)
						+ "\", ($P{REPORT_LOCALE} != null ? $P{REPORT_LOCALE} : java.util.Locale.getDefault())).format("
						+ fieldRef + ") : \"\")";
			}
		} else if (DisplayType.isNumeric(refId)) {
			String pattern = resolveFormatPattern(item, fieldInfo);
			if (!Util.isEmpty(pattern, true)) {
				return "(" + fieldRef + " != null ? new java.text.DecimalFormat(\""
						+ escapeJavaString(pattern)
						+ "\", new java.text.DecimalFormatSymbols($P{REPORT_LOCALE} != null ? $P{REPORT_LOCALE} : java.util.Locale.getDefault())).format("
						+ fieldRef + ") : \"\")";
			}
		}
		return "(" + fieldRef + " != null ? String.valueOf(" + fieldRef + ") : \"\")";
	}

	/**
	 * Return the native JasperReports pattern for numeric or date columns.
	 * Uses {@link MPrintFormatItem#getFormatPattern()} or {@link MColumn#getFormatPattern()}
	 * when set, otherwise a sensible {@link DisplayType} default pattern.
	 */
	String resolveFormatPattern(MPrintFormatItem item, FieldInfo fieldInfo) {
		if (item != null && !Util.isEmpty(item.getFormatPattern(), true)) {
			return item.getFormatPattern().trim();
		}
		MColumn col = fieldInfo != null ? fieldInfo.getColumn() : null;
		if (col != null && !Util.isEmpty(col.getFormatPattern(), true)) {
			return col.getFormatPattern().trim();
		}
		int refId = fieldInfo != null ? fieldInfo.getDisplayType() : DisplayType.String;
		if (refId == DisplayType.Amount || refId == DisplayType.CostPrice) {
			return "#,##0.00";
		}
		if (refId == DisplayType.Quantity || refId == DisplayType.Number) {
			return "#,##0.##";
		}
		if (refId == DisplayType.Integer) {
			return "#,##0";
		}
		if (refId == DisplayType.Date) {
			return "yyyy-MM-dd";
		}
		if (refId == DisplayType.DateTime || DisplayType.isTimestampWithTimeZone(refId)) {
			return "yyyy-MM-dd HH:mm";
		}
		if (refId == DisplayType.Time) {
			return "HH:mm";
		}
		return null;
	}

	/**
	 * Translate standard iDempiere {@code DisplayLogic} into a Java boolean expression
	 * for {@code <printWhenExpression>}. Returns {@code null} if empty or unsupported.
	 */
	String translateDisplayLogic(String displayLogic, QueryResult queryResult) {
		if (Util.isEmpty(displayLogic, true)) {
			return null;
		}
		List<String> tokens = new ArrayList<String>();
		List<String> operators = new ArrayList<String>();

		StringBuilder current = new StringBuilder();
		boolean inSingleQuote = false;
		boolean inDoubleQuote = false;
		for (int i = 0; i < displayLogic.length(); i++) {
			char c = displayLogic.charAt(i);
			if (c == '\'' && !inDoubleQuote) {
				inSingleQuote = !inSingleQuote;
				current.append(c);
			} else if (c == '"' && !inSingleQuote) {
				inDoubleQuote = !inDoubleQuote;
				current.append(c);
			} else if (!inSingleQuote && !inDoubleQuote && (c == '&' || c == '|')) {
				tokens.add(current.toString());
				current.setLength(0);
				operators.add(c == '&' ? " && " : " || ");
			} else {
				current.append(c);
			}
		}
		tokens.add(current.toString());

		String accumulated = null;
		for (int i = 0; i < tokens.size(); i++) {
			String javaTerm = translateLogicTerm(tokens.get(i), queryResult);
			if (javaTerm == null) {
				log.warning("Skipping unsupported DisplayLogic expression: " + displayLogic);
				return null;
			}
			if (i == 0) {
				accumulated = javaTerm;
			} else {
				accumulated = "(" + accumulated + operators.get(i - 1) + javaTerm + ")";
			}
		}
		return "Boolean.valueOf(" + accumulated + ")";
	}

	private static final class LogicOperand {
		final String expr;
		final Class<?> valueClass;
		final boolean isToken;
		final boolean isPage;
		final boolean isNumericLiteral;
		final String rawLiteral;

		LogicOperand(String expr, Class<?> valueClass, boolean isToken, boolean isPage,
				boolean isNumericLiteral, String rawLiteral) {
			this.expr = expr;
			this.valueClass = valueClass;
			this.isToken = isToken;
			this.isPage = isPage;
			this.isNumericLiteral = isNumericLiteral;
			this.rawLiteral = rawLiteral;
		}
	}

	private String translateLogicTerm(String term, QueryResult queryResult) {
		Matcher m = SIMPLE_LOGIC_TERM.matcher(term);
		if (!m.matches()) {
			return null;
		}
		String leftToken = m.group(1);
		String op = m.group(2);
		String rightToken = m.group(3);

		LogicOperand left = resolveLogicOperand(leftToken, queryResult);
		if (left == null) {
			return null;
		}

		LogicOperand right;
		if (rightToken.startsWith("@") && rightToken.endsWith("@")) {
			String rightName = rightToken.substring(1, rightToken.length() - 1);
			right = resolveLogicOperand(rightName, queryResult);
			if (right == null) {
				return null;
			}
		} else if ((rightToken.startsWith("'") && rightToken.endsWith("'"))
				|| (rightToken.startsWith("\"") && rightToken.endsWith("\""))) {
			String literal = rightToken.substring(1, rightToken.length() - 1);
			right = new LogicOperand("\"" + escapeJavaString(literal) + "\"", String.class, false, false, false, literal);
		} else if (NUMERIC_LITERAL.matcher(rightToken).matches()) {
			right = new LogicOperand(rightToken, Double.class, false, false, true, rightToken);
		} else {
			right = new LogicOperand("\"" + escapeJavaString(rightToken) + "\"", String.class, false, false, false, rightToken);
		}

		boolean isOrderingOp = ">".equals(op) || "<".equals(op) || ">=".equals(op) || "<=".equals(op);
		boolean useNumeric = isOrderingOp
				|| left.isPage || right.isPage
				|| (right.isNumericLiteral && left.valueClass != null && Number.class.isAssignableFrom(left.valueClass));

		if (useNumeric) {
			String leftNum = toNumericExpr(left);
			String rightNum = toNumericExpr(right);
			if (leftNum != null && rightNum != null) {
				return "(" + leftNum + " " + mapNumericOperator(op) + " " + rightNum + ")";
			}
			if (isOrderingOp) {
				return null;
			}
		}

		String leftStr = toStringExpr(left);
		String rightStr = toStringExpr(right);
		if ("=".equals(op)) {
			return rightStr + ".equals(" + leftStr + ")";
		}
		if ("!=".equals(op) || "<>".equals(op) || "!".equals(op) || "^".equals(op)) {
			return "!" + rightStr + ".equals(" + leftStr + ")";
		}
		return null;
	}

	private LogicOperand resolveLogicOperand(String token, QueryResult queryResult) {
		if ("*Page".equalsIgnoreCase(token) || "*PageCount".equalsIgnoreCase(token)) {
			return new LogicOperand("$V{PAGE_NUMBER}", Integer.class, true, true, false, null);
		}
		FieldInfo fi = queryResult != null ? queryResult.getFieldByColumnName(token) : null;
		if (fi != null) {
			return new LogicOperand("$F{" + fi.getFieldName() + "}", fi.getValueClass(), true, false, false, null);
		}
		return null;
	}

	private String toNumericExpr(LogicOperand op) {
		if (op.isPage) {
			return "(" + op.expr + " != null ? " + op.expr + ".doubleValue() : 0d)";
		}
		if (op.isNumericLiteral) {
			return op.expr;
		}
		if (!op.isToken) {
			if (op.rawLiteral != null && NUMERIC_LITERAL.matcher(op.rawLiteral.trim()).matches()) {
				return op.rawLiteral.trim();
			}
			return null;
		}
		if (op.valueClass != null && Number.class.isAssignableFrom(op.valueClass)) {
			return "(" + op.expr + " != null ? " + op.expr + ".doubleValue() : 0d)";
		}
		if (op.valueClass == String.class) {
			return "(" + op.expr + " != null && " + op.expr
					+ ".trim().matches(\"-?\\\\d+(?:\\\\.\\\\d+)?\") ? Double.parseDouble("
					+ op.expr + ".trim()) : 0d)";
		}
		if (op.valueClass == Object.class) {
			return "(" + op.expr + " instanceof Number ? ((Number) " + op.expr + ").doubleValue() : 0d)";
		}
		return null;
	}

	private String toStringExpr(LogicOperand op) {
		if (op.isToken) {
			return "(" + op.expr + " != null ? String.valueOf(" + op.expr + ") : \"\")";
		}
		if (op.isNumericLiteral) {
			return "\"" + escapeJavaString(op.expr) + "\"";
		}
		return op.expr;
	}

	private String mapNumericOperator(String op) {
		if ("=".equals(op))
			return "==";
		if ("<>".equals(op) || "!".equals(op) || "^".equals(op))
			return "!=";
		return op;
	}

	/**
	 * Escape a string literal for embedding inside a Java double-quoted string.
	 */
	static String escapeJavaString(String s) {
		if (s == null)
			return "";
		return s.replace("\\", "\\\\")
				.replace("\"", "\\\"")
				.replace("\r", "\\r")
				.replace("\n", "\\n")
				.replace("\t", "\\t");
	}
}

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
import java.util.Map;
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

import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.design.JasperDesign;
import net.sf.jasperreports.engine.type.EvaluationTimeEnum;

/**
 * Generates Java 1.5-compatible, Jaspersoft Studio-safe JRXML expressions
 * using iDempiere's {@link MsgResourceBundle} ({@code str()}) and
 * {@link ColumnLookup} ({@code $P{COLUMN_LOOKUP}}).
 */
class PrintFormatExpressionBuilder {

	private static final CLogger log = CLogger.getCLogger(PrintFormatExpressionBuilder.class);
	private static final Pattern TOKEN_PATTERN = Pattern.compile("@(\\*?[A-Za-z0-9_]+)@");
	private static final Pattern PAGE_COUNT_TOKEN_PATTERN = Pattern.compile("@\\*PageCount@", Pattern.CASE_INSENSITIVE);
	private static final Pattern MULTI_PAGE_INFO_TOKEN_PATTERN = Pattern.compile("@\\*MultiPageInfo@", Pattern.CASE_INSENSITIVE);
	private static final Pattern NUMERIC_LITERAL = Pattern.compile("^-?\\d+(?:\\.\\d+)?$");

	/**
	 * A single contiguous segment of a {@link LabelExpression} with its own evaluation timing.
	 */
	static final class LabelSegment {
		final String expression;
		final EvaluationTimeEnum evaluationTime;
		final int estimatedChars;

		LabelSegment(String expression, EvaluationTimeEnum evaluationTime, int estimatedChars) {
			this.expression = expression;
			this.evaluationTime = evaluationTime != null ? evaluationTime : EvaluationTimeEnum.NOW;
			this.estimatedChars = Math.max(1, estimatedChars);
		}
	}

	/**
	 * Result of building a label expression that may require report-time or master-time evaluation
	 * for {@code @*PageCount@} / {@code @*MultiPageInfo@} (either as a single text field or split
	 * into adjacent text fields).
	 */
	static final class LabelExpression {
		final List<LabelSegment> segments;

		private LabelExpression(List<LabelSegment> segments) {
			this.segments = segments;
		}

		static LabelExpression single(String expr, EvaluationTimeEnum evaluationTime, int estimatedChars) {
			List<LabelSegment> list = new ArrayList<LabelSegment>(1);
			list.add(new LabelSegment(expr, evaluationTime, estimatedChars));
			return new LabelExpression(list);
		}

		static LabelExpression of(List<LabelSegment> segments) {
			return new LabelExpression(segments);
		}

		boolean isSplit() {
			return segments.size() > 1;
		}
	}

	/**
	 * One item inside a coalesced Form field block (same-line or stacked address lines).
	 */
	static final class CoalescedSegment {
		final MPrintFormatItem item;
		final FieldInfo fieldInfo;
		final String separatorBefore;

		CoalescedSegment(MPrintFormatItem item, FieldInfo fieldInfo, String separatorBefore) {
			this.item = item;
			this.fieldInfo = fieldInfo;
			this.separatorBefore = separatorBefore != null ? separatorBefore : " ";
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
	 * Build label expression parts, separating {@code @*PageCount@} into report-time
	 * segment(s) and evaluating {@code @*MultiPageInfo@} at master time (using
	 * {@code MASTER_CURRENT_PAGE} / {@code MASTER_TOTAL_PAGES} so single-page reports
	 * suppress page numbers, matching {@code Page.java}).
	 */
	LabelExpression buildLabelExpressionParts(MPrintFormatItem item, MColumn column, Language lang,
			QueryResult queryResult, String reportTitle) {
		String printName = normalizeLabelTemplate(item, lang);
		Matcher mpMatcher = MULTI_PAGE_INFO_TOKEN_PATTERN.matcher(printName);
		List<int[]> mpRanges = new ArrayList<int[]>();
		while (mpMatcher.find()) {
			mpRanges.add(new int[] { mpMatcher.start(), mpMatcher.end() });
		}
		Matcher pcMatcher = PAGE_COUNT_TOKEN_PATTERN.matcher(printName);
		List<int[]> pcRanges = new ArrayList<int[]>();
		while (pcMatcher.find()) {
			pcRanges.add(new int[] { pcMatcher.start(), pcMatcher.end() });
		}

		if (!pcRanges.isEmpty() && !mpRanges.isEmpty()) {
			// Mixed @*PageCount@ (REPORT) and @*MultiPageInfo@ (MASTER): isolate each delayed token in order.
			List<int[]> delayed = new ArrayList<int[]>(pcRanges.size() + mpRanges.size());
			for (int[] r : pcRanges) {
				delayed.add(new int[] { r[0], r[1], 1 }); // 1 = REPORT
			}
			for (int[] r : mpRanges) {
				delayed.add(new int[] { r[0], r[1], 2 }); // 2 = MASTER
			}
			delayed.sort((a, b) -> Integer.compare(a[0], b[0]));

			List<LabelSegment> segs = new ArrayList<LabelSegment>(delayed.size() * 2 + 1);
			int cursor = 0;
			for (int[] range : delayed) {
				if (range[0] > cursor) {
					String nowPart = printName.substring(cursor, range[0]);
					segs.add(new LabelSegment(
							buildTokenizedExpression(nowPart, lang, queryResult, reportTitle, false),
							EvaluationTimeEnum.NOW, estimateRenderedChars(nowPart)));
				}
				String tokenPart = printName.substring(range[0], range[1]);
				boolean isReport = (range[2] == 1);
				segs.add(new LabelSegment(
						buildTokenizedExpression(tokenPart, lang, queryResult, reportTitle, isReport),
						isReport ? EvaluationTimeEnum.REPORT : EvaluationTimeEnum.MASTER,
						isReport ? 3 : 12));
				cursor = range[1];
			}
			if (cursor < printName.length()) {
				String tailPart = printName.substring(cursor);
				segs.add(new LabelSegment(
						buildTokenizedExpression(tailPart, lang, queryResult, reportTitle, false),
						EvaluationTimeEnum.NOW, estimateRenderedChars(tailPart)));
			}
			return LabelExpression.of(segs);
		}

		if (pcRanges.isEmpty() && !mpRanges.isEmpty()) {
			if (!containsImmediateToken(printName, queryResult)) {
				return LabelExpression.single(
						buildTokenizedExpression(printName, lang, queryResult, reportTitle, false),
						EvaluationTimeEnum.MASTER, estimateRenderedChars(printName));
			}
			List<LabelSegment> segs = new ArrayList<LabelSegment>(mpRanges.size() * 2 + 1);
			int cursor = 0;
			for (int[] range : mpRanges) {
				if (range[0] > cursor) {
					String nowPart = printName.substring(cursor, range[0]);
					segs.add(new LabelSegment(
							buildTokenizedExpression(nowPart, lang, queryResult, reportTitle, false),
							EvaluationTimeEnum.NOW, estimateRenderedChars(nowPart)));
				}
				String mpPart = printName.substring(range[0], range[1]);
				segs.add(new LabelSegment(
						buildTokenizedExpression(mpPart, lang, queryResult, reportTitle, false),
						EvaluationTimeEnum.MASTER, 12));
				cursor = range[1];
			}
			if (cursor < printName.length()) {
				String tailPart = printName.substring(cursor);
				segs.add(new LabelSegment(
						buildTokenizedExpression(tailPart, lang, queryResult, reportTitle, false),
						EvaluationTimeEnum.NOW, estimateRenderedChars(tailPart)));
			}
			return LabelExpression.of(segs);
		}

		if (pcRanges.isEmpty()) {
			return LabelExpression.single(
					buildLabelExpression(item, column, lang, queryResult, reportTitle),
					EvaluationTimeEnum.NOW, printName.length());
		}

		if (pcRanges.size() == 1) {
			int pcStart = pcRanges.get(0)[0];
			int pcEnd = pcRanges.get(0)[1];
			String before = printName.substring(0, pcStart);
			String after = printName.substring(pcEnd);
			boolean hasImmediateBefore = containsImmediateToken(before, queryResult);
			boolean hasImmediateAfter = containsImmediateToken(after, queryResult);

			if (!hasImmediateBefore && !hasImmediateAfter) {
				return LabelExpression.single(
						buildTokenizedExpression(printName, lang, queryResult, reportTitle, true),
						EvaluationTimeEnum.REPORT, estimateRenderedChars(printName));
			}

			if (hasImmediateBefore && !hasImmediateAfter) {
				String reportTemplate = printName.substring(pcStart);
				List<LabelSegment> segs = new ArrayList<LabelSegment>(2);
				segs.add(new LabelSegment(
						buildTokenizedExpression(before, lang, queryResult, reportTitle, false),
						EvaluationTimeEnum.NOW, estimateRenderedChars(before)));
				segs.add(new LabelSegment(
						buildTokenizedExpression(reportTemplate, lang, queryResult, reportTitle, true),
						EvaluationTimeEnum.REPORT, estimateRenderedChars(reportTemplate)));
				return LabelExpression.of(segs);
			}

			if (!hasImmediateBefore && hasImmediateAfter) {
				String reportTemplate = printName.substring(0, pcEnd);
				List<LabelSegment> segs = new ArrayList<LabelSegment>(2);
				segs.add(new LabelSegment(
						buildTokenizedExpression(reportTemplate, lang, queryResult, reportTitle, true),
						EvaluationTimeEnum.REPORT, estimateRenderedChars(reportTemplate)));
				segs.add(new LabelSegment(
						buildTokenizedExpression(after, lang, queryResult, reportTitle, false),
						EvaluationTimeEnum.NOW, estimateRenderedChars(after)));
				return LabelExpression.of(segs);
			}
		}

		// Immediate tokens on both sides of @*PageCount@ (or multiple @*PageCount@ occurrences):
		// isolate each @*PageCount@ token into its own report-time segment.
		if (!containsImmediateToken(printName, queryResult)) {
			return LabelExpression.single(
					buildTokenizedExpression(printName, lang, queryResult, reportTitle, true),
					EvaluationTimeEnum.REPORT, estimateRenderedChars(printName));
		}

		List<LabelSegment> segs = new ArrayList<LabelSegment>(pcRanges.size() * 2 + 1);
		int cursor = 0;
		for (int[] range : pcRanges) {
			if (range[0] > cursor) {
				String nowPart = printName.substring(cursor, range[0]);
				segs.add(new LabelSegment(
						buildTokenizedExpression(nowPart, lang, queryResult, reportTitle, false),
						EvaluationTimeEnum.NOW, estimateRenderedChars(nowPart)));
			}
			String pcPart = printName.substring(range[0], range[1]);
			segs.add(new LabelSegment(
					buildTokenizedExpression(pcPart, lang, queryResult, reportTitle, true),
					EvaluationTimeEnum.REPORT, 3));
			cursor = range[1];
		}
		if (cursor < printName.length()) {
			String tailPart = printName.substring(cursor);
			segs.add(new LabelSegment(
					buildTokenizedExpression(tailPart, lang, queryResult, reportTitle, false),
					EvaluationTimeEnum.NOW, estimateRenderedChars(tailPart)));
		}
		return LabelExpression.of(segs);
	}

	private int estimateRenderedChars(String template) {
		if (template == null || template.isEmpty()) {
			return 1;
		}
		// Replace @*Page@ / @*PageCount@ with ~3 chars and other @Tokens@ with ~8 chars for width proportioning
		String approx = PAGE_COUNT_TOKEN_PATTERN.matcher(template).replaceAll("999");
		approx = TOKEN_PATTERN.matcher(approx).replaceAll("12345678");
		return Math.max(1, approx.length());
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

		// Preserve tabs so JasperReports tab stops (30pt, matching StringElement.getTabPos) align colons
		if (printName.indexOf('\t') >= 0) {
			return "\"" + escapeJavaString(printName) + "\"";
		}

		// Custom text: use str() if a matching translation key exists, otherwise preserve literal
		if (lang != null && Msg.hasTranslation(lang.getAD_Language(), printName.trim())) {
			return buildStrExpression(printName.trim(), printName);
		}
		return "\"" + escapeJavaString(printName) + "\"";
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
			} else if ("*MsgPage".equalsIgnoreCase(token)) {
				parts.add(buildStrExpression("Page", "Page"));
			} else if ("*MsgOf".equalsIgnoreCase(token)) {
				parts.add(buildStrExpression("of", "of"));
			} else if ("*Header".equalsIgnoreCase(token)) {
				parts.add("($P{HEADER_INFO} != null && $P{HEADER_INFO}.length() > 0 ? $P{HEADER_INFO} : "
						+ "(($P{AD_USER_NAME} != null ? $P{AD_USER_NAME} : \"\") + \"@\" "
						+ "+ ($P{AD_CLIENT_NAME} != null ? $P{AD_CLIENT_NAME} : \"\") + \".\" "
						+ "+ ($P{AD_ORG_NAME} != null ? $P{AD_ORG_NAME} : \"\")))");
			} else if ("*CopyInfo".equalsIgnoreCase(token)) {
				parts.add("($P{COPY_INFO} != null ? $P{COPY_INFO} : \"\")");
			} else if ("*MultiPageInfo".equalsIgnoreCase(token)) {
				parts.add("($P{MULTI_PAGE_INFO} != null && $P{MULTI_PAGE_INFO}.length() > 0 ? $P{MULTI_PAGE_INFO} : "
						+ "($V{MASTER_TOTAL_PAGES} != null && $V{MASTER_TOTAL_PAGES}.intValue() > 1 ? "
						+ buildStrExpression("Page", "Page") + " + \" \" + String.valueOf($V{MASTER_CURRENT_PAGE}) + \" \" + "
						+ buildStrExpression("of", "of") + " + \" \" + String.valueOf($V{MASTER_TOTAL_PAGES}) : \"\"))");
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
	 * Build a single Java 1.5-compatible expression for a coalesced Form block
	 * (such as an address stack or an inline document title row like
	 * {@code DocumentType + DocumentNo + MovementDate}).
	 * Inline items on the same line use their configured separator; non-empty lines
	 * are separated by {@code \n}. Null or whitespace-only values are skipped cleanly.
	 */
	String buildCoalescedBlockExpression(List<List<CoalescedSegment>> lines, Language lang,
			QueryResult queryResult, String reportTitle) {
		String tableName = queryResult.getTableName();
		List<String> lineConds = new ArrayList<String>();
		List<String> lineExprs = new ArrayList<String>();

		for (List<CoalescedSegment> line : lines) {
			if (line == null || line.isEmpty()) {
				continue;
			}
			List<String> itemConds = new ArrayList<String>();
			List<String> itemVals = new ArrayList<String>();
			List<String> itemSeps = new ArrayList<String>();
			for (CoalescedSegment seg : line) {
				MPrintFormatItem segItem = seg.item;
				FieldInfo fi = seg.fieldInfo;
				String ref = "$F{" + fi.getFieldName() + "}";
				String cond = (fi.getValueClass() == String.class)
						? "(" + ref + " != null && " + ref + ".trim().length() > 0)"
						: "(" + ref + " != null)";
				String printName = segItem != null ? segItem.getPrintName(lang) : null;
				String suffix = segItem != null ? segItem.getPrintNameSuffix(lang) : null;
				boolean hasAffix = !Util.isEmpty(printName, false) || !Util.isEmpty(suffix, false);
				String val;
				if (hasAffix) {
					val = buildFormFieldExpression(segItem, fi, lang, queryResult, reportTitle);
				} else if (DisplayType.isDate(fi.getDisplayType()) || DisplayType.isNumeric(fi.getDisplayType())) {
					val = buildFormattedValueStringExpression(segItem, fi, tableName);
				} else if (fi.getValueClass() == String.class && !usesColumnLookup(fi)) {
					val = ref + ".trim()";
				} else {
					val = buildRawOrLookupExpression(fi, tableName);
				}
				itemConds.add(cond);
				itemVals.add(val);
				itemSeps.add(seg.separatorBefore);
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
						String sepLiteral = "\"" + escapeJavaString(itemSeps.get(i)) + "\"";
						lb.append("(").append(itemConds.get(i)).append(" ? (").append(prevAny)
								.append(" ? ").append(sepLiteral).append(" : \"\") + ").append(itemVals.get(i)).append(" : \"\")");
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
	 * Build an image expression for an {@code IsImageField=Y} item:
	 * uses {@code $P{COLUMN_LOOKUP}} (cast to {@link java.awt.Image}) for {@code DisplayType.Image}
	 * columns, or passes the string URL/path value directly for text columns (mirroring {@code LayoutEngine}).
	 */
	String buildImageFieldExpression(FieldInfo fieldInfo, String tableName) {
		String fieldRef = "$F{" + fieldInfo.getFieldName() + "}";
		if (fieldInfo.getDisplayType() == DisplayType.Image) {
			String lookupKey = escapeJavaString(tableName + "." + fieldInfo.getColumn().getColumnName());
			return "(" + fieldRef + " != null && $P{COLUMN_LOOKUP} != null ? (java.awt.Image) $P{COLUMN_LOOKUP}.apply(\""
					+ lookupKey + "\", " + fieldRef + ") : null)";
		}
		if (fieldInfo.getValueClass() == String.class) {
			return "(" + fieldRef + " != null && " + fieldRef + ".trim().length() > 0 ? " + fieldRef + ".trim() : null)";
		}
		return "(" + fieldRef + " != null ? String.valueOf(" + fieldRef + ") : null)";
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
	 * for {@code <printWhenExpression>}. Returns {@code null} only when {@code displayLogic}
	 * is empty; returns {@code "Boolean.FALSE"} if a non-empty expression cannot be translated
	 * so the element is suppressed rather than printed unconditionally.
	 */
	String translateDisplayLogic(String displayLogic, QueryResult queryResult) {
		return translateDisplayLogic(displayLogic, queryResult, null);
	}

	/**
	 * Translate standard iDempiere {@code DisplayLogic} into a Java boolean expression
	 * for {@code <printWhenExpression>}, resolving both table fields and declared report
	 * parameters (such as {@code @#AD_Client_ID@}, {@code @#AD_User_ID@}, {@code @#AD_Role_ID@}).
	 * Returns {@code null} only when {@code displayLogic} is empty; returns {@code "Boolean.FALSE"}
	 * if a non-empty expression cannot be translated.
	 */
	String translateDisplayLogic(String displayLogic, QueryResult queryResult, JasperDesign design) {
		if (Util.isEmpty(displayLogic, true)) {
			return null;
		}
		DisplayLogicParser parser = new DisplayLogicParser(displayLogic, queryResult, design);
		String javaExpr = parser.parse();
		if (javaExpr == null) {
			log.warning("Suppressing element with unsupported DisplayLogic expression: " + displayLogic);
			return "Boolean.FALSE";
		}
		return "Boolean.valueOf(" + javaExpr + ")";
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

	private final class DisplayLogicParser {
		private final String src;
		private final int len;
		private final QueryResult queryResult;
		private final JasperDesign design;
		private int pos;

		DisplayLogicParser(String src, QueryResult queryResult, JasperDesign design) {
			this.src = src;
			this.len = src.length();
			this.queryResult = queryResult;
			this.design = design;
			this.pos = 0;
		}

		String parse() {
			String expr = parseExpr();
			skipWhitespace();
			if (expr == null || pos != len) {
				return null;
			}
			return expr;
		}

		private String parseExpr() {
			String left = parseUnary();
			if (left == null) {
				return null;
			}
			while (true) {
				skipWhitespace();
				if (pos < len && (src.charAt(pos) == '&' || src.charAt(pos) == '|')) {
					String javaOp = src.charAt(pos) == '&' ? " && " : " || ";
					pos++;
					String right = parseUnary();
					if (right == null) {
						return null;
					}
					left = "(" + left + javaOp + right + ")";
				} else {
					break;
				}
			}
			return left;
		}

		private String parseUnary() {
			skipWhitespace();
			if (pos >= len) {
				return null;
			}
			if (pos + 1 < len && src.charAt(pos) == '$' && src.charAt(pos + 1) == '!') {
				pos += 2;
				String inner = parseUnary();
				return inner != null ? "!(" + inner + ")" : null;
			}
			if (src.charAt(pos) == '!') {
				pos++;
				String inner = parseUnary();
				return inner != null ? "!(" + inner + ")" : null;
			}
			if (matchesPrefixKeyword("NOT")) {
				pos += 3;
				String inner = parseUnary();
				return inner != null ? "!(" + inner + ")" : null;
			}
			if (src.charAt(pos) == '(') {
				pos++;
				String inner = parseExpr();
				skipWhitespace();
				if (inner == null || pos >= len || src.charAt(pos) != ')') {
					return null;
				}
				pos++;
				return inner;
			}
			if (matchesStandaloneBoolean("true")) {
				pos += 4;
				return "true";
			}
			if (matchesStandaloneBoolean("false")) {
				pos += 5;
				return "false";
			}
			return parseComparison();
		}

		private String parseComparison() {
			LogicOperand left = parseLeftOperand();
			if (left == null) {
				return null;
			}
			skipWhitespace();
			String op = parseComparator();
			if (op == null) {
				return null;
			}
			boolean allowCsv = "=".equals(op) || "!=".equals(op) || "<>".equals(op) || "!".equals(op) || "^".equals(op);
			boolean isRegex = "~".equals(op);

			List<LogicOperand> rights = new ArrayList<LogicOperand>();
			LogicOperand first = parseRightValue(allowCsv, isRegex);
			if (first == null) {
				return null;
			}
			rights.add(first);
			if (allowCsv) {
				while (true) {
					skipWhitespace();
					if (pos < len && src.charAt(pos) == ',') {
						pos++;
						LogicOperand next = parseRightValue(true, false);
						if (next == null) {
							return null;
						}
						rights.add(next);
					} else {
						break;
					}
				}
			}

			if (rights.size() > 1) {
				StringBuilder sb = new StringBuilder();
				for (int i = 0; i < rights.size(); i++) {
					String eq = translateSingleComparison(left, "=", rights.get(i));
					if (eq == null) {
						return null;
					}
					if (i > 0) {
						sb.append(" || ");
					}
					sb.append(eq);
				}
				return "=".equals(op) ? "(" + sb + ")" : "!(" + sb + ")";
			}
			return translateSingleComparison(left, op, rights.get(0));
		}

		private LogicOperand parseLeftOperand() {
			skipWhitespace();
			if (pos >= len) {
				return null;
			}
			char c = src.charAt(pos);
			if (c == '@') {
				return parseVariableOperand();
			}
			if (c == '\'' || c == '"') {
				return parseQuotedOperand();
			}
			int start = pos;
			while (pos < len) {
				char ch = src.charAt(pos);
				if (Character.isWhitespace(ch) || ch == '&' || ch == '|' || ch == '(' || ch == ')'
						|| ch == '=' || ch == '!' || ch == '^' || ch == '<' || ch == '>' || ch == '~' || ch == ',') {
					break;
				}
				pos++;
			}
			if (pos == start) {
				return null;
			}
			String raw = src.substring(start, pos);
			if (NUMERIC_LITERAL.matcher(raw).matches()) {
				return new LogicOperand(raw, Double.class, false, false, true, raw);
			}
			return new LogicOperand("\"" + escapeJavaString(raw) + "\"", String.class, false, false, false, raw);
		}

		private LogicOperand parseRightValue(boolean allowCsv, boolean isRegex) {
			skipWhitespace();
			if (pos >= len) {
				return new LogicOperand("\"\"", String.class, false, false, false, "");
			}
			char c = src.charAt(pos);
			if (c == '&' || c == '|' || c == ')' || (allowCsv && c == ',')) {
				return new LogicOperand("\"\"", String.class, false, false, false, "");
			}
			if (c == '@') {
				return parseVariableOperand();
			}
			if (c == '\'' || c == '"') {
				return parseQuotedOperand();
			}
			int start = pos;
			while (pos < len) {
				char ch = src.charAt(pos);
				if (ch == '&' || ch == '|' || ch == ')' || (allowCsv && ch == ',')) {
					break;
				}
				if (!isRegex && (ch == '(' || ch == '=' || ch == '!' || ch == '^' || ch == '<' || ch == '>' || ch == '~')) {
					return null;
				}
				pos++;
			}
			String raw = src.substring(start, pos).trim();
			if (!isRegex && NUMERIC_LITERAL.matcher(raw).matches()) {
				return new LogicOperand(raw, Double.class, false, false, true, raw);
			}
			return new LogicOperand("\"" + escapeJavaString(raw) + "\"", String.class, false, false, false, raw);
		}

		private LogicOperand parseVariableOperand() {
			if (pos >= len || src.charAt(pos) != '@') {
				return null;
			}
			int close = src.indexOf('@', pos + 1);
			if (close <= pos + 1) {
				return null;
			}
			String token = src.substring(pos + 1, close);
			pos = close + 1;
			return resolveLogicOperand(token, queryResult, design);
		}

		private LogicOperand parseQuotedOperand() {
			char quote = src.charAt(pos);
			int close = src.indexOf(quote, pos + 1);
			if (close < 0) {
				return null;
			}
			String literal = src.substring(pos + 1, close);
			pos = close + 1;
			return new LogicOperand("\"" + escapeJavaString(literal) + "\"", String.class, false, false, false, literal);
		}

		private String parseComparator() {
			if (pos >= len) {
				return null;
			}
			if (pos + 1 < len) {
				String two = src.substring(pos, pos + 2);
				if ("!=".equals(two) || "<>".equals(two) || ">=".equals(two) || "<=".equals(two)) {
					pos += 2;
					return two;
				}
			}
			char c = src.charAt(pos);
			if (c == '=' || c == '!' || c == '^' || c == '>' || c == '<' || c == '~') {
				pos++;
				return String.valueOf(c);
			}
			return null;
		}

		private boolean matchesPrefixKeyword(String keyword) {
			int klen = keyword.length();
			if (pos + klen >= len || !src.regionMatches(true, pos, keyword, 0, klen)) {
				return false;
			}
			char next = src.charAt(pos + klen);
			return Character.isWhitespace(next) || next == '(';
		}

		private boolean matchesStandaloneBoolean(String literal) {
			int llen = literal.length();
			if (pos + llen > len || !src.regionMatches(true, pos, literal, 0, llen)) {
				return false;
			}
			if (pos + llen < len) {
				char next = src.charAt(pos + llen);
				if (Character.isLetterOrDigit(next) || next == '_') {
					return false;
				}
			}
			int lookahead = pos + llen;
			while (lookahead < len && Character.isWhitespace(src.charAt(lookahead))) {
				lookahead++;
			}
			if (lookahead < len) {
				char next = src.charAt(lookahead);
				if (next == '=' || next == '!' || next == '^' || next == '<' || next == '>' || next == '~') {
					return false;
				}
			}
			return true;
		}

		private void skipWhitespace() {
			while (pos < len && Character.isWhitespace(src.charAt(pos))) {
				pos++;
			}
		}
	}

	private String translateSingleComparison(LogicOperand left, String op, LogicOperand right) {
		if ("~".equals(op)) {
			return "java.util.regex.Pattern.matches(" + toStringExpr(right) + ", " + toStringExpr(left) + ")";
		}
		boolean isOrderingOp = ">".equals(op) || "<".equals(op) || ">=".equals(op) || "<=".equals(op);
		boolean leftIsNumeric = left.isPage || left.isNumericLiteral
				|| (left.valueClass != null && Number.class.isAssignableFrom(left.valueClass));
		boolean rightIsNumeric = right.isPage || right.isNumericLiteral
				|| (right.valueClass != null && Number.class.isAssignableFrom(right.valueClass));
		boolean useNumeric = (isOrderingOp && (leftIsNumeric || rightIsNumeric))
				|| left.isPage || right.isPage
				|| (right.isNumericLiteral && left.valueClass != null && Number.class.isAssignableFrom(left.valueClass))
				|| (left.isNumericLiteral && right.valueClass != null && Number.class.isAssignableFrom(right.valueClass));

		if (useNumeric) {
			String leftNum = toNumericExpr(left);
			String rightNum = toNumericExpr(right);
			if (leftNum != null && rightNum != null) {
				return "(" + leftNum + " " + mapNumericOperator(op) + " " + rightNum + ")";
			}
		}

		String leftStr = toStringExpr(left);
		String rightStr = toStringExpr(right);
		if (isOrderingOp) {
			return "(" + leftStr + ".compareTo(" + rightStr + ") " + op + " 0)";
		}
		if ("=".equals(op)) {
			return rightStr + ".equals(" + leftStr + ")";
		}
		if ("!=".equals(op) || "<>".equals(op) || "!".equals(op) || "^".equals(op)) {
			return "!" + rightStr + ".equals(" + leftStr + ")";
		}
		return null;
	}

	private LogicOperand resolveLogicOperand(String token, QueryResult queryResult, JasperDesign design) {
		if ("*Page".equalsIgnoreCase(token) || "*PageCount".equalsIgnoreCase(token)) {
			return new LogicOperand("$V{PAGE_NUMBER}", Integer.class, true, true, false, null);
		}
		FieldInfo fi = queryResult != null ? queryResult.getFieldByColumnName(token) : null;
		if (fi != null) {
			return new LogicOperand("$F{" + fi.getFieldName() + "}", fi.getValueClass(), true, false, false, null);
		}
		String normalized = token;
		if (normalized.startsWith("#") || normalized.startsWith("$")) {
			normalized = normalized.substring(1);
		}
		LogicOperand paramOp = resolveParameterOperand(normalized, design);
		if (paramOp != null) {
			return paramOp;
		}
		return null;
	}

	private LogicOperand resolveParameterOperand(String name, JasperDesign design) {
		String mappedName = null;
		Class<?> mappedClass = null;
		if ("AD_Client_ID".equalsIgnoreCase(name)) {
			mappedName = "AD_CLIENT_ID";
			mappedClass = Integer.class;
		} else if ("AD_Org_ID".equalsIgnoreCase(name)) {
			mappedName = "AD_ORG_ID";
			mappedClass = Integer.class;
		} else if ("AD_User_ID".equalsIgnoreCase(name)) {
			mappedName = "AD_USER_ID";
			mappedClass = Integer.class;
		} else if ("AD_Role_ID".equalsIgnoreCase(name)) {
			mappedName = "AD_ROLE_ID";
			mappedClass = Integer.class;
		} else if ("AD_Language".equalsIgnoreCase(name) || "CURRENT_LANG".equalsIgnoreCase(name)) {
			mappedName = "CURRENT_LANG";
			mappedClass = String.class;
		} else if ("AD_Client_Name".equalsIgnoreCase(name)) {
			mappedName = "AD_CLIENT_NAME";
			mappedClass = String.class;
		} else if ("AD_Org_Name".equalsIgnoreCase(name)) {
			mappedName = "AD_ORG_NAME";
			mappedClass = String.class;
		} else if ("AD_User_Name".equalsIgnoreCase(name)) {
			mappedName = "AD_USER_NAME";
			mappedClass = String.class;
		} else if ("AD_Role_Name".equalsIgnoreCase(name)) {
			mappedName = "AD_ROLE_NAME";
			mappedClass = String.class;
		}

		if (mappedName != null) {
			if (design == null || design.getParametersMap().containsKey(mappedName)) {
				return new LogicOperand("$P{" + mappedName + "}", mappedClass, true, false, false, null);
			}
			return null;
		}

		if (design != null) {
			Map<String, JRParameter> params = design.getParametersMap();
			JRParameter exact = params.get(name);
			if (exact != null && !exact.isSystemDefined()) {
				return new LogicOperand("$P{" + exact.getName() + "}", exact.getValueClass(), true, false, false, null);
			}
			for (JRParameter p : params.values()) {
				if (!p.isSystemDefined() && p.getName().equalsIgnoreCase(name)) {
					return new LogicOperand("$P{" + p.getName() + "}", p.getValueClass(), true, false, false, null);
				}
			}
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

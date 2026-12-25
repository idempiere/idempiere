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

import java.awt.Color;
import java.awt.Font;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.adempiere.base.Core;
import org.adempiere.base.IResourceFinder;
import org.adempiere.exceptions.AdempiereException;
import org.adempiere.report.jasper.PrintFormatExpressionBuilder.CoalescedSegment;
import org.adempiere.report.jasper.PrintFormatExpressionBuilder.LabelExpression;
import org.adempiere.report.jasper.PrintFormatQueryBuilder.FieldInfo;
import org.adempiere.report.jasper.PrintFormatQueryBuilder.QueryResult;
import org.compiere.model.AttachmentData;
import org.compiere.model.MAttachment;
import org.compiere.model.MAttachmentEntry;
import org.compiere.model.MClientInfo;
import org.compiere.model.MColumn;
import org.compiere.model.MRole;
import org.compiere.model.MSysConfig;
import org.compiere.print.CPaper;
import org.compiere.print.MPrintColor;
import org.compiere.print.MPrintFont;
import org.compiere.print.MPrintFormat;
import org.compiere.print.MPrintFormatItem;
import org.compiere.print.MPrintPaper;
import org.compiere.print.MPrintTableFormat;
import org.compiere.util.CLogger;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.Language;
import org.compiere.util.Util;

import net.sf.jasperreports.components.ComponentsExtensionsRegistryFactory;
import net.sf.jasperreports.components.barbecue.StandardBarbecueComponent;
import net.sf.jasperreports.components.barcode4j.QRCodeComponent;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRLineBox;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.component.ComponentKey;
import net.sf.jasperreports.engine.design.JRDesignBand;
import net.sf.jasperreports.engine.design.JRDesignBreak;
import net.sf.jasperreports.engine.design.JRDesignComponentElement;
import net.sf.jasperreports.engine.design.JRDesignElement;
import net.sf.jasperreports.engine.design.JRDesignEllipse;
import net.sf.jasperreports.engine.design.JRDesignExpression;
import net.sf.jasperreports.engine.design.JRDesignField;
import net.sf.jasperreports.engine.design.JRDesignGroup;
import net.sf.jasperreports.engine.design.JRDesignImage;
import net.sf.jasperreports.engine.design.JRDesignLine;
import net.sf.jasperreports.engine.design.JRDesignParameter;
import net.sf.jasperreports.engine.design.JRDesignQuery;
import net.sf.jasperreports.engine.design.JRDesignRectangle;
import net.sf.jasperreports.engine.design.JRDesignSection;
import net.sf.jasperreports.engine.design.JRDesignStyle;
import net.sf.jasperreports.engine.design.JRDesignSubreport;
import net.sf.jasperreports.engine.design.JRDesignSubreportParameter;
import net.sf.jasperreports.engine.design.JRDesignTextElement;
import net.sf.jasperreports.engine.design.JRDesignTextField;
import net.sf.jasperreports.engine.design.JRDesignVariable;
import net.sf.jasperreports.engine.design.JasperDesign;
import net.sf.jasperreports.engine.type.BreakTypeEnum;
import net.sf.jasperreports.engine.type.CalculationEnum;
import net.sf.jasperreports.engine.type.EvaluationTimeEnum;
import net.sf.jasperreports.engine.type.HorizontalTextAlignEnum;
import net.sf.jasperreports.engine.type.LineStyleEnum;
import net.sf.jasperreports.engine.type.ModeEnum;
import net.sf.jasperreports.engine.type.OnErrorTypeEnum;
import net.sf.jasperreports.engine.type.OrientationEnum;
import net.sf.jasperreports.engine.type.PositionTypeEnum;
import net.sf.jasperreports.engine.type.ResetTypeEnum;
import net.sf.jasperreports.engine.type.ScaleImageEnum;
import net.sf.jasperreports.engine.type.StretchTypeEnum;
import net.sf.jasperreports.engine.type.TextAdjustEnum;
import net.sf.jasperreports.engine.type.VerticalTextAlignEnum;
import net.sf.jasperreports.engine.type.WhenNoDataTypeEnum;
import net.sf.jasperreports.engine.xml.JRXmlWriter;

/**
 * Converts an iDempiere {@link MPrintFormat} (both Tabular and Form layouts,
 * including recursive Included Print Formats as subreports) into JasperReports
 * JRXML design file(s) using {@link MsgResourceBundle} ({@code str()}) and
 * {@link ColumnLookup} ({@code $P{COLUMN_LOOKUP}}).
 */
public class PrintFormatToJasperConverter {

	private static final CLogger log = CLogger.getCLogger(PrintFormatToJasperConverter.class);

	private static final int MIN_COL_WIDTH = 30;
	private static final int DEFAULT_HEADER_HEIGHT = 18;
	private static final int DEFAULT_ROW_HEIGHT = 14;
	private static final int DEFAULT_TEXT_HEIGHT = 14;
	private static final int DEFAULT_IMAGE_HEIGHT = 40;
	private static final int DEFAULT_BARCODE_HEIGHT = 42;
	private static final int DEFAULT_SUBREPORT_HEIGHT = 24;
	private static final int DEFAULT_FORM_ELEMENT_WIDTH = 120;
	private static final int DEFAULT_BAND_PADDING = 4;

	private static final String STYLE_DEFAULT = "DefaultStyle";
	private static final String STYLE_COLUMN_HEADER = "ColumnHeaderStyle";
	private static final String STYLE_DETAIL = "DetailStyle";
	private static final String STYLE_FUNCTION = "FunctionStyle";
	private static final String STYLE_PAGE_HEADER = "PageHeaderStyle";
	private static final String STYLE_PAGE_FOOTER = "PageFooterStyle";

	private final PrintFormatQueryBuilder queryBuilder = new PrintFormatQueryBuilder();
	private final PrintFormatExpressionBuilder exprBuilder = new PrintFormatExpressionBuilder();

	/**
	 * Output bundle produced by {@link #convert(Properties, MPrintFormat, String)}.
	 */
	public static class ConversionResult {
		private final String mainFileName;
		private final String mainJrxml;
		private final Map<String, String> subreportJrxmls;
		private final Map<String, byte[]> resources;

		ConversionResult(String mainFileName, String mainJrxml,
				Map<String, String> subreportJrxmls, Map<String, byte[]> resources) {
			this.mainFileName = mainFileName;
			this.mainJrxml = mainJrxml;
			this.subreportJrxmls = subreportJrxmls;
			this.resources = resources;
		}

		public String getMainFileName() {
			return mainFileName;
		}

		public String getMainJrxml() {
			return mainJrxml;
		}

		public Map<String, String> getSubreportJrxmls() {
			return subreportJrxmls;
		}

		public Map<String, byte[]> getResources() {
			return resources;
		}

		public boolean hasAdditionalFiles() {
			return !subreportJrxmls.isEmpty() || !resources.isEmpty();
		}

		/**
		 * Write either a single {@code .jrxml} file or a {@code .zip} archive (when
		 * subreports or attached image resources exist) into {@code targetDir}.
		 */
		public File writeOutputFile(File targetDir) throws IOException {
			if (!targetDir.exists()) {
				targetDir.mkdirs();
			}
			if (!hasAdditionalFiles()) {
				File outFile = new File(targetDir, mainFileName);
				Files.write(outFile.toPath(), mainJrxml.getBytes(StandardCharsets.UTF_8));
				return outFile;
			}
			String baseName = stripExtension(mainFileName);
			File zipFile = new File(targetDir, baseName + ".zip");
			try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile))) {
				writeZipEntry(zos, mainFileName, mainJrxml.getBytes(StandardCharsets.UTF_8));
				for (Map.Entry<String, String> entry : subreportJrxmls.entrySet()) {
					writeZipEntry(zos, entry.getKey(), entry.getValue().getBytes(StandardCharsets.UTF_8));
				}
				for (Map.Entry<String, byte[]> entry : resources.entrySet()) {
					writeZipEntry(zos, entry.getKey(), entry.getValue());
				}
			}
			return zipFile;
		}

		/**
		 * Write a {@code .zip} archive into {@code targetDir} containing the main
		 * {@code .jrxml} and its compiled {@code .jasper} binary, all subreport
		 * {@code .jrxml} and compiled {@code .jasper} binaries, and any bundled resources.
		 *
		 * @param targetDir destination directory for the archive
		 * @return generated {@code .zip} archive
		 * @throws IOException if writing temporary or archive files fails
		 * @throws JRException if compiling any generated JRXML fails
		 */
		public File writeCompiledOutputFile(File targetDir) throws IOException, JRException {
			if (!targetDir.exists()) {
				targetDir.mkdirs();
			}
			Path stageDir = Files.createTempDirectory(targetDir.toPath(), "compile_");
			try {
				byte[] mainJrxmlBytes = mainJrxml.getBytes(StandardCharsets.UTF_8);
				byte[] mainJasperBytes = compileJrxmlToBytes(stageDir, mainFileName, mainJrxmlBytes);
				String mainJasperName = stripExtension(mainFileName) + ".jasper";

				Map<String, byte[]> compiledSubreports = new LinkedHashMap<String, byte[]>();
				for (Map.Entry<String, String> entry : subreportJrxmls.entrySet()) {
					byte[] subJrxmlBytes = entry.getValue().getBytes(StandardCharsets.UTF_8);
					String subJasperName = stripExtension(entry.getKey()) + ".jasper";
					compiledSubreports.put(subJasperName, compileJrxmlToBytes(stageDir, entry.getKey(), subJrxmlBytes));
				}

				String baseName = stripExtension(mainFileName);
				File zipFile = new File(targetDir, baseName + ".zip");
				try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile))) {
					writeZipEntry(zos, mainFileName, mainJrxmlBytes);
					writeZipEntry(zos, mainJasperName, mainJasperBytes);
					for (Map.Entry<String, String> entry : subreportJrxmls.entrySet()) {
						writeZipEntry(zos, entry.getKey(), entry.getValue().getBytes(StandardCharsets.UTF_8));
						String subJasperName = stripExtension(entry.getKey()) + ".jasper";
						writeZipEntry(zos, subJasperName, compiledSubreports.get(subJasperName));
					}
					for (Map.Entry<String, byte[]> entry : resources.entrySet()) {
						writeZipEntry(zos, entry.getKey(), entry.getValue());
					}
				}
				return zipFile;
			} finally {
				deleteDirectoryQuietly(stageDir);
			}
		}

		private byte[] compileJrxmlToBytes(Path stageDir, String jrxmlFileName, byte[] jrxmlBytes)
				throws IOException, JRException {
			File jrxmlFile = stageDir.resolve(jrxmlFileName).toFile();
			File jasperFile = stageDir.resolve(stripExtension(jrxmlFileName) + ".jasper").toFile();
			Files.write(jrxmlFile.toPath(), jrxmlBytes);
			JasperCompilerUtil.compileReport(jrxmlFile, jasperFile);
			return Files.readAllBytes(jasperFile.toPath());
		}

		private void deleteDirectoryQuietly(Path dir) {
			if (dir == null || !Files.exists(dir)) {
				return;
			}
			try (Stream<Path> walk = Files.walk(dir)) {
				walk.sorted(Comparator.reverseOrder()).forEach(path -> {
					try {
						Files.deleteIfExists(path);
					} catch (IOException e) {
						// ignore best-effort staging cleanup failure
					}
				});
			} catch (IOException e) {
				// ignore best-effort staging cleanup failure
			}
		}

		private void writeZipEntry(ZipOutputStream zos, String name, byte[] bytes) throws IOException {
			ZipEntry entry = new ZipEntry(name);
			zos.putNextEntry(entry);
			zos.write(bytes);
			zos.closeEntry();
		}
	}

	private static final class ConversionContext {
		final Properties ctx;
		final String trxName;
		final Language rootLanguage;
		final boolean translationView;
		final Map<String, String> subreportJrxmls = new LinkedHashMap<String, String>();
		final Map<String, byte[]> resources = new LinkedHashMap<String, byte[]>();
		final Set<String> usedFileNames = new HashSet<String>();
		final Set<Integer> activeFormatIds = new HashSet<Integer>();

		ConversionContext(Properties ctx, String trxName, MPrintFormat rootFormat) {
			this.ctx = ctx;
			this.trxName = trxName;
			this.rootLanguage = rootFormat != null ? rootFormat.getLanguage() : null;
			this.translationView = rootFormat != null && rootFormat.isTranslationView();
		}

		String allocateUniqueFileName(String rawBase, String ext) {
			String base = sanitizeFileName(rawBase);
			String candidate = base + ext;
			int seq = 2;
			while (!usedFileNames.add(candidate.toLowerCase())) {
				candidate = base + "_" + seq + ext;
				seq++;
			}
			return candidate;
		}
	}

	/**
	 * Convert a print format into JRXML string(s) and optional bundled resources.
	 *
	 * @param ctx context
	 * @param format print format
	 * @param trxName transaction name
	 * @return conversion result
	 */
	public ConversionResult convert(Properties ctx, MPrintFormat format, String trxName) {
		if (format == null || format.get_ID() <= 0) {
			throw new IllegalArgumentException("Valid MPrintFormat is required");
		}
		ConversionContext convCtx = new ConversionContext(ctx, trxName, format);
		String mainFileName = convCtx.allocateUniqueFileName(format.getName(), ".jrxml");
		JasperDesign design = buildDesignInternal(convCtx, format, false, null, null);
		String mainJrxml = writeJrxml(design);
		return new ConversionResult(mainFileName, mainJrxml, convCtx.subreportJrxmls, convCtx.resources);
	}

	/**
	 * Build a {@link JasperDesign} model for the given print format.
	 *
	 * @param ctx context
	 * @param format print format
	 * @param trxName transaction name
	 * @return JasperDesign
	 */
	public JasperDesign buildJasperDesign(Properties ctx, MPrintFormat format, String trxName) {
		if (format == null || format.get_ID() <= 0) {
			throw new IllegalArgumentException("Valid MPrintFormat is required");
		}
		ConversionContext convCtx = new ConversionContext(ctx, trxName, format);
		return buildDesignInternal(convCtx, format, false, null, null);
	}

	private JasperDesign buildDesignInternal(ConversionContext convCtx, MPrintFormat format,
			boolean isSubreport, String joinColumnName, Integer overrideColumnWidth) {
		convCtx.activeFormatIds.add(Integer.valueOf(format.get_ID()));
		try {
			JasperDesign design = new JasperDesign();
			design.setName(PrintFormatQueryBuilder.sanitizeIdentifier(format.getName()));
			design.setLanguage("java");
			design.setWhenNoDataType(isSubreport ? WhenNoDataTypeEnum.NO_PAGES : WhenNoDataTypeEnum.ALL_SECTIONS_NO_DETAIL);

			Language lang = format.getLanguage() != null ? format.getLanguage() : Env.getLanguage(convCtx.ctx);
			MPrintTableFormat tableFormat = resolveTableFormat(convCtx.ctx, format);

			configurePageLayout(design, format, isSubreport, overrideColumnWidth);
			registerStyles(design, format, tableFormat);

			QueryResult queryResult = queryBuilder.build(convCtx.ctx, format, convCtx.trxName, isSubreport, joinColumnName);
			addStandardParameters(design, format, lang, isSubreport, queryResult);
			addQueryAndFields(design, queryResult);

			if (!isSubreport && format.isStandardHeaderFooter()) {
				buildStandardHeaderFooter(design, format, tableFormat, lang);
			}

			if (format.isForm()) {
				buildFormLayout(convCtx, design, format, tableFormat, queryResult, lang, isSubreport);
			} else {
				buildTabularLayout(convCtx, design, format, tableFormat, queryResult, lang, isSubreport);
			}

			return design;
		} catch (JRException e) {
			throw new AdempiereException("Failed to build JasperDesign for Print Format: " + format.getName(), e);
		} finally {
			convCtx.activeFormatIds.remove(Integer.valueOf(format.get_ID()));
		}
	}

	private MPrintTableFormat resolveTableFormat(Properties ctx, MPrintFormat format) {
		MPrintTableFormat tf = null;
		if (format.getAD_PrintTableFormat_ID() > 0) {
			tf = MPrintTableFormat.get(ctx, format.getAD_PrintTableFormat_ID(), format.getAD_PrintFont_ID());
		}
		if (tf == null) {
			tf = MPrintTableFormat.getDefault(ctx);
			if (tf != null && format.getAD_PrintFont_ID() > 0) {
				MPrintFont pf = MPrintFont.get(format.getAD_PrintFont_ID());
				if (pf != null && pf.getFont() != null) {
					tf.setStandard_Font(pf.getFont());
				}
			}
		}
		return tf;
	}

	private void configurePageLayout(JasperDesign design, MPrintFormat format,
			boolean isSubreport, Integer overrideColumnWidth) {
		MPrintPaper printPaper = format.getAD_PrintPaper_ID() > 0 ? MPrintPaper.get(format.getAD_PrintPaper_ID()) : null;
		CPaper cpaper = printPaper != null ? printPaper.getCPaper() : new CPaper(false);

		if (isSubreport) {
			int colWidth = overrideColumnWidth != null && overrideColumnWidth.intValue() > 0
					? overrideColumnWidth.intValue()
					: Math.max(100, (int) Math.round(cpaper.getImageableWidth(true)));
			design.setPageWidth(colWidth);
			design.setColumnWidth(colWidth);
			design.setPageHeight(Math.max(100, (int) Math.round(cpaper.getImageableHeight(true))));
			design.setLeftMargin(0);
			design.setRightMargin(0);
			design.setTopMargin(0);
			design.setBottomMargin(0);
			design.setOrientation(OrientationEnum.PORTRAIT);
			return;
		}

		int pageWidth = Math.max(100, (int) Math.round(cpaper.getWidth(true)));
		int pageHeight = Math.max(100, (int) Math.round(cpaper.getHeight(true)));
		int leftMargin = Math.max(0, (int) Math.round(cpaper.getImageableX(true)));
		int topMargin = Math.max(0, (int) Math.round(cpaper.getImageableY(true)));
		int rightMargin = Math.max(0, pageWidth - leftMargin - (int) Math.round(cpaper.getImageableWidth(true)));
		int bottomMargin = Math.max(0, pageHeight - topMargin - (int) Math.round(cpaper.getImageableHeight(true)));
		int columnWidth = Math.max(100, pageWidth - leftMargin - rightMargin);

		design.setPageWidth(pageWidth);
		design.setPageHeight(pageHeight);
		design.setLeftMargin(leftMargin);
		design.setRightMargin(rightMargin);
		design.setTopMargin(topMargin);
		design.setBottomMargin(bottomMargin);
		design.setColumnWidth(columnWidth);
		design.setOrientation(cpaper.isLandscape() ? OrientationEnum.LANDSCAPE : OrientationEnum.PORTRAIT);
	}

	private void registerStyles(JasperDesign design, MPrintFormat format, MPrintTableFormat tf) throws JRException {
		Font baseFont = format.getAD_PrintFont_ID() > 0 && MPrintFont.get(format.getAD_PrintFont_ID()) != null
				? MPrintFont.get(format.getAD_PrintFont_ID()).getFont()
				: new Font("SansSerif", Font.PLAIN, 9);
		Color baseColor = format.getAD_PrintColor_ID() > 0 && MPrintColor.get(format.getCtx(), format.getAD_PrintColor_ID()) != null
				? MPrintColor.get(format.getCtx(), format.getAD_PrintColor_ID()).getColor()
				: Color.BLACK;

		JRDesignStyle defaultStyle = new JRDesignStyle();
		defaultStyle.setName(STYLE_DEFAULT);
		defaultStyle.setDefault(true);
		applyAwtFontToStyle(defaultStyle, baseFont);
		defaultStyle.setForecolor(baseColor);
		defaultStyle.setVerticalTextAlign(VerticalTextAlignEnum.MIDDLE);
		defaultStyle.getParagraph().setTabStopWidth(Integer.valueOf(30));
		design.addStyle(defaultStyle);

		JRDesignStyle headerStyle = new JRDesignStyle();
		headerStyle.setName(STYLE_COLUMN_HEADER);
		headerStyle.setParentStyle(defaultStyle);
		if (tf != null) {
			applyAwtFontToStyle(headerStyle, tf.getHeader_Font());
			headerStyle.setForecolor(tf.getHeaderFG_Color());
			if (tf.getHeaderBG_Color() != null && !Color.WHITE.equals(tf.getHeaderBG_Color())) {
				headerStyle.setBackcolor(tf.getHeaderBG_Color());
				headerStyle.setMode(ModeEnum.OPAQUE);
			}
			// Top/bottom header rules are drawn at full table width in colHeader
			// so wrapped headers (e.g. "Trade Discount") stay perfectly aligned.
		} else {
			headerStyle.setBold(Boolean.TRUE);
		}
		headerStyle.getLineBox().setTopPadding(Integer.valueOf(1));
		headerStyle.getLineBox().setBottomPadding(Integer.valueOf(1));
		headerStyle.getLineBox().setLeftPadding(Integer.valueOf(2));
		headerStyle.getLineBox().setRightPadding(Integer.valueOf(3));
		design.addStyle(headerStyle);

		JRDesignStyle detailStyle = new JRDesignStyle();
		detailStyle.setName(STYLE_DETAIL);
		detailStyle.setParentStyle(defaultStyle);
		if (tf != null) {
			JRLineBox box = detailStyle.getLineBox();
			if (tf.isPaintHLines()) {
				float width = tf.getLineStroke() != null ? Math.max(0.25f, tf.getLineStroke().floatValue() / 2f) : 0.5f;
				box.getBottomPen().setLineWidth(width);
				box.getBottomPen().setLineStyle(mapLineStyle(tf.getLineStrokeType()));
				box.getBottomPen().setLineColor(tf.getHLine_Color());
			}
			if (tf.isPaintVLines()) {
				float width = tf.getVLineStroke() != null ? Math.max(0.25f, tf.getVLineStroke().floatValue() / 2f) : 0.5f;
				box.getRightPen().setLineWidth(width);
				box.getRightPen().setLineStyle(mapLineStyle(tf.getLineStrokeType()));
				box.getRightPen().setLineColor(tf.getVLine_Color());
			}
			if (tf.isPaintBoundaryLines()) {
				float width = 0.5f;
				box.getTopPen().setLineWidth(width);
				box.getTopPen().setLineColor(tf.getHLine_Color());
				box.getLeftPen().setLineWidth(width);
				box.getLeftPen().setLineColor(tf.getVLine_Color());
				box.getBottomPen().setLineWidth(width);
				box.getBottomPen().setLineColor(tf.getHLine_Color());
				box.getRightPen().setLineWidth(width);
				box.getRightPen().setLineColor(tf.getVLine_Color());
			}
		}
		detailStyle.getLineBox().setTopPadding(Integer.valueOf(1));
		detailStyle.getLineBox().setBottomPadding(Integer.valueOf(1));
		detailStyle.getLineBox().setLeftPadding(Integer.valueOf(2));
		detailStyle.getLineBox().setRightPadding(Integer.valueOf(3));
		design.addStyle(detailStyle);

		JRDesignStyle funcStyle = new JRDesignStyle();
		funcStyle.setName(STYLE_FUNCTION);
		funcStyle.setParentStyle(defaultStyle);
		if (tf != null) {
			applyAwtFontToStyle(funcStyle, tf.getFunct_Font());
			funcStyle.setForecolor(tf.getFunctFG_Color());
			if (tf.getFunctBG_Color() != null && !Color.WHITE.equals(tf.getFunctBG_Color())) {
				funcStyle.setBackcolor(tf.getFunctBG_Color());
				funcStyle.setMode(ModeEnum.OPAQUE);
			}
		} else {
			funcStyle.setBold(Boolean.TRUE);
			funcStyle.setItalic(Boolean.TRUE);
		}
		funcStyle.getLineBox().setTopPadding(Integer.valueOf(1));
		funcStyle.getLineBox().setBottomPadding(Integer.valueOf(1));
		funcStyle.getLineBox().setLeftPadding(Integer.valueOf(2));
		funcStyle.getLineBox().setRightPadding(Integer.valueOf(3));
		design.addStyle(funcStyle);

		JRDesignStyle pageHdrStyle = new JRDesignStyle();
		pageHdrStyle.setName(STYLE_PAGE_HEADER);
		pageHdrStyle.setParentStyle(defaultStyle);
		if (tf != null) {
			applyAwtFontToStyle(pageHdrStyle, tf.getPageHeader_Font());
			pageHdrStyle.setForecolor(tf.getPageHeaderFG_Color());
		} else {
			pageHdrStyle.setBold(Boolean.TRUE);
		}
		design.addStyle(pageHdrStyle);

		JRDesignStyle pageFtrStyle = new JRDesignStyle();
		pageFtrStyle.setName(STYLE_PAGE_FOOTER);
		pageFtrStyle.setParentStyle(defaultStyle);
		if (tf != null) {
			applyAwtFontToStyle(pageFtrStyle, tf.getPageFooter_Font());
			pageFtrStyle.setForecolor(tf.getPageFooterFG_Color());
		} else {
			pageFtrStyle.setFontSize(Float.valueOf(Math.max(6f, baseFont.getSize2D() - 2f)));
		}
		design.addStyle(pageFtrStyle);
	}

	private void addStandardParameters(JasperDesign design, MPrintFormat format, Language lang,
			boolean isSubreport, QueryResult queryResult) throws JRException {
		addParameter(design, "COLUMN_LOOKUP", BiFunction.class, false, null);
		String defaultLang = lang != null ? lang.getAD_Language() : "en_US";
		addParameter(design, "CURRENT_LANG", String.class, false,
				"\"" + PrintFormatExpressionBuilder.escapeJavaString(defaultLang) + "\"");
		addParameter(design, "SUBREPORT_DIR", String.class, false, "\"./\"");
		addParameter(design, "RESOURCE_DIR", String.class, false, "\"./\"");
		addParameter(design, "AD_CLIENT_ID", Integer.class, false, null);
		addParameter(design, "AD_ORG_ID", Integer.class, false, null);
		addParameter(design, "AD_USER_ID", Integer.class, false, null);
		addParameter(design, "AD_ROLE_ID", Integer.class, false, null);
		addParameter(design, "AD_CLIENT_NAME", String.class, false, null);
		addParameter(design, "AD_ORG_NAME", String.class, false, null);
		addParameter(design, "AD_USER_NAME", String.class, false, null);
		addParameter(design, "AD_ROLE_NAME", String.class, false, null);
		addParameter(design, "HEADER_INFO", String.class, false, "\"\"");
		addParameter(design, "COPY_INFO", String.class, false, "\"\"");
		addParameter(design, "MULTI_PAGE_INFO", String.class, false, "\"\"");

		if (isSubreport && !Util.isEmpty(queryResult.getKeyColumnName(), true)) {
			addParameter(design, queryResult.getKeyColumnName(), queryResult.getKeyColumnClass(), false, null);
		} else if (!isSubreport && format.isForm()) {
			Class<?> keyClass = queryResult.getKeyColumnClass() != null ? queryResult.getKeyColumnClass() : Integer.class;
			addParameter(design, queryResult.getFormParameterName(), keyClass, true, null);
		}
	}

	private void addParameter(JasperDesign design, String name, Class<?> valueClass,
			boolean forPrompting, String defaultExpr) throws JRException {
		JRDesignParameter p = new JRDesignParameter();
		p.setName(name);
		p.setValueClass(valueClass);
		p.setForPrompting(forPrompting);
		if (!Util.isEmpty(defaultExpr, true)) {
			p.setDefaultValueExpression(newExpr(defaultExpr));
		}
		design.addParameter(p);
	}

	private void addQueryAndFields(JasperDesign design, QueryResult queryResult) throws JRException {
		JRDesignQuery query = new JRDesignQuery();
		query.setText(queryResult.getSql());
		design.setQuery(query);

		for (FieldInfo fi : queryResult.getFields()) {
			JRDesignField field = new JRDesignField();
			field.setName(fi.getFieldName());
			field.setValueClass(fi.getValueClass());
			design.addField(field);
		}
	}

	private void buildStandardHeaderFooter(JasperDesign design, MPrintFormat format,
			MPrintTableFormat tf, Language lang) {
		int colWidth = design.getColumnWidth();
		JRDesignStyle hdrStyle = (JRDesignStyle) design.getStylesMap().get(STYLE_PAGE_HEADER);
		JRDesignStyle ftrStyle = (JRDesignStyle) design.getStylesMap().get(STYLE_PAGE_FOOTER);

		// Page Header (mirrors StandardHeaderFooter.java)
		JRDesignBand headerBand = new JRDesignBand();
		headerBand.setHeight(DEFAULT_HEADER_HEIGHT + 4);

		int logoId = 0;
		MClientInfo ci = MClientInfo.get(format.getCtx(), format.getAD_Client_ID());
		if (ci != null) {
			logoId = ci.getLogoReport_ID();
		}
		if (logoId > 0) {
			JRDesignImage logo = new JRDesignImage(design);
			logo.setX(0);
			logo.setY(2);
			logo.setWidth(48);
			logo.setHeight(15);
			logo.setScaleImage(ScaleImageEnum.RETAIN_SHAPE);
			logo.setOnErrorType(OnErrorTypeEnum.BLANK);
			logo.setExpression(newExpr("($P{COLUMN_LOOKUP} != null ? (java.awt.Image) $P{COLUMN_LOOKUP}.apply(\"Image\", Integer.valueOf(" + logoId + ")) : null)"));
			headerBand.addElement(logo);
		}

		int titleX = logoId > 0 ? 52 : 0;
		int rightWidth = 100;
		int titleWidth = Math.max(40, colWidth - titleX - rightWidth - 20);
		JRDesignTextField titleField = new JRDesignTextField();
		titleField.setX(titleX);
		titleField.setY(2);
		titleField.setWidth(titleWidth);
		titleField.setHeight(16);
		titleField.setStyle(hdrStyle);
		titleField.setHorizontalTextAlign(HorizontalTextAlignEnum.CENTER);
		String reportTitle = format.get_Translation(MPrintFormat.COLUMNNAME_Name, lang.getAD_Language());
		titleField.setExpression(newExpr("\"" + PrintFormatExpressionBuilder.escapeJavaString(reportTitle) + "\""));
		headerBand.addElement(titleField);

		JRDesignTextField pageField = new JRDesignTextField();
		pageField.setX(Math.max(0, colWidth - rightWidth - 20));
		pageField.setY(2);
		pageField.setWidth(rightWidth);
		pageField.setHeight(16);
		pageField.setStyle(hdrStyle);
		pageField.setHorizontalTextAlign(HorizontalTextAlignEnum.RIGHT);
		pageField.setExpression(newExpr(
				exprBuilder.buildStrExpression("Page", "Page") + " + \" \" + $V{PAGE_NUMBER} + \" \" + "
						+ exprBuilder.buildStrExpression("of", "of") + " + \" \""));
		headerBand.addElement(pageField);

		JRDesignTextField pageCountField = new JRDesignTextField();
		pageCountField.setX(Math.max(0, colWidth - 20));
		pageCountField.setY(2);
		pageCountField.setWidth(20);
		pageCountField.setHeight(16);
		pageCountField.setStyle(hdrStyle);
		pageCountField.setHorizontalTextAlign(HorizontalTextAlignEnum.LEFT);
		pageCountField.setEvaluationTime(EvaluationTimeEnum.REPORT);
		pageCountField.setExpression(newExpr("$V{PAGE_NUMBER}"));
		headerBand.addElement(pageCountField);

		design.setPageHeader(headerBand);

		// Page Footer (mirrors StandardHeaderFooter.java)
		JRDesignBand footerBand = new JRDesignBand();
		footerBand.setHeight(DEFAULT_HEADER_HEIGHT + 2);
		int third = Math.max(40, colWidth / 3);

		JRDesignTextField leftFooter = new JRDesignTextField();
		leftFooter.setX(0);
		leftFooter.setY(2);
		leftFooter.setWidth(third);
		leftFooter.setHeight(14);
		leftFooter.setStyle(ftrStyle);
		leftFooter.setHorizontalTextAlign(HorizontalTextAlignEnum.LEFT);
		String trademark = Env.getStandardReportFooterTrademarkText();
		leftFooter.setExpression(newExpr("\"" + PrintFormatExpressionBuilder.escapeJavaString(trademark) + "\""));
		footerBand.addElement(leftFooter);

		JRDesignTextField centerFooter = new JRDesignTextField();
		centerFooter.setX(third);
		centerFooter.setY(2);
		centerFooter.setWidth(third);
		centerFooter.setHeight(14);
		centerFooter.setStyle(ftrStyle);
		centerFooter.setHorizontalTextAlign(HorizontalTextAlignEnum.CENTER);
		String footerMsg = MSysConfig.getValue(MSysConfig.ZK_FOOTER_SERVER_MSG, "", Env.getAD_Client_ID(format.getCtx()));
		if (!Util.isEmpty(footerMsg, true)) {
			centerFooter.setExpression(newExpr("\"" + PrintFormatExpressionBuilder.escapeJavaString(footerMsg) + "\""));
		} else {
			centerFooter.setExpression(newExpr("($P{AD_CLIENT_NAME} != null ? $P{AD_CLIENT_NAME} : \"\") + ($P{AD_ORG_NAME} != null ? \" / \" + $P{AD_ORG_NAME} : \"\")"));
		}
		footerBand.addElement(centerFooter);

		JRDesignTextField rightFooter = new JRDesignTextField();
		rightFooter.setX(third * 2);
		rightFooter.setY(2);
		rightFooter.setWidth(Math.max(40, colWidth - third * 2));
		rightFooter.setHeight(14);
		rightFooter.setStyle(ftrStyle);
		rightFooter.setHorizontalTextAlign(HorizontalTextAlignEnum.RIGHT);
		String dtPattern = MSysConfig.getValue(MSysConfig.ZK_FOOTER_SERVER_DATETIME_FORMAT, Env.getAD_Client_ID(format.getCtx()));
		rightFooter.setPattern(!Util.isEmpty(dtPattern, true) ? dtPattern : "yyyy-MM-dd HH:mm");
		rightFooter.setExpression(newExpr("new java.util.Date()"));
		footerBand.addElement(rightFooter);

		design.setPageFooter(footerBand);
	}

	// =========================================================================
	// TABULAR LAYOUT (IsForm = N)
	// =========================================================================

	private static final class TabularColumn {
		final List<MPrintFormatItem> items = new ArrayList<MPrintFormatItem>();
		int preferredWidth;
		int x;
		int width;
	}

	private void buildTabularLayout(ConversionContext convCtx, JasperDesign design, MPrintFormat format,
			MPrintTableFormat tf, QueryResult queryResult, Language lang, boolean isSubreport) throws JRException {
		MPrintFormatItem[] allItems = getPrintFormatItems(format);
		List<MPrintFormatItem> contentItems = new ArrayList<MPrintFormatItem>();
		for (MPrintFormatItem item : allItems) {
			if (item.isActive() && item.isPrinted() && item.isContent()) {
				if (MPrintFormatItem.PRINTFORMATTYPE_PrintFormat.equals(item.getPrintFormatType())) {
					continue;
				}
				contentItems.add(item);
			}
		}
		contentItems.sort(Comparator.comparingInt(MPrintFormatItem::getSeqNo));
		if (contentItems.isEmpty()) {
			return;
		}

		// Group items stacked with BelowColumn > 0 under their target 1-based column
		List<TabularColumn> columns = new ArrayList<TabularColumn>();
		for (MPrintFormatItem item : contentItems) {
			int belowCol = item.getBelowColumn();
			if (belowCol > 0 && belowCol <= columns.size()) {
				columns.get(belowCol - 1).items.add(item);
			} else {
				TabularColumn col = new TabularColumn();
				col.items.add(item);
				columns.add(col);
			}
		}

		// Estimate preferred widths and scale to fit columnWidth with 30pt floor
		int totalPreferred = 0;
		for (TabularColumn col : columns) {
			int maxPref = MIN_COL_WIDTH;
			for (MPrintFormatItem item : col.items) {
				int pref = estimatePreferredWidth(item, queryResult.getFieldForItem(item.getAD_PrintFormatItem_ID()));
				if (pref > maxPref) {
					maxPref = pref;
				}
			}
			col.preferredWidth = maxPref;
			totalPreferred += maxPref;
		}

		int availWidth = design.getColumnWidth();
		int minTotal = columns.size() * MIN_COL_WIDTH;
		if (!isSubreport && minTotal > availWidth) {
			int extra = minTotal - availWidth;
			design.setPageWidth(design.getPageWidth() + extra);
			design.setColumnWidth(minTotal);
			availWidth = minTotal;
		}

		if (totalPreferred <= 0) {
			totalPreferred = minTotal;
		}

		int usedWidth = 0;
		for (int i = 0; i < columns.size(); i++) {
			TabularColumn col = columns.get(i);
			int w;
			if (totalPreferred <= availWidth) {
				w = col.preferredWidth;
			} else {
				double scale = (double) availWidth / (double) totalPreferred;
				w = Math.max(MIN_COL_WIDTH, (int) Math.floor(col.preferredWidth * scale));
			}
			col.width = w;
			usedWidth += w;
		}

		// Trim excess width if floor clamping pushed sum past availWidth
		int overflow = usedWidth - availWidth;
		if (overflow > 0) {
			for (int i = columns.size() - 1; i >= 0 && overflow > 0; i--) {
				TabularColumn col = columns.get(i);
				int reducible = col.width - MIN_COL_WIDTH;
				if (reducible > 0) {
					int delta = Math.min(reducible, overflow);
					col.width -= delta;
					overflow -= delta;
				}
			}
		}

		// If there is still slack when scaled down, give remaining pixels to the last column
		int curX = 0;
		for (int i = 0; i < columns.size(); i++) {
			TabularColumn col = columns.get(i);
			col.x = curX;
			if (i == columns.size() - 1 && totalPreferred > availWidth && curX + col.width < availWidth) {
				col.width = availWidth - curX;
			}
			curX += col.width;
		}

		JRDesignStyle hdrStyle = (JRDesignStyle) design.getStylesMap().get(STYLE_COLUMN_HEADER);
		JRDesignStyle dtlStyle = (JRDesignStyle) design.getStylesMap().get(STYLE_DETAIL);
		JRDesignStyle funcStyle = (JRDesignStyle) design.getStylesMap().get(STYLE_FUNCTION);
		String reportTitle = format.get_Translation(MPrintFormat.COLUMNNAME_Name, lang.getAD_Language());

		// Column Header Band (primary column items only; BelowColumn items do not get stacked headers)
		JRDesignBand colHeader = new JRDesignBand();
		int hdrLineTopOffset = (tf == null || tf.isPaintHeaderLines()) ? 2 : 0;
		int hdrHeight = DEFAULT_HEADER_HEIGHT;
		for (TabularColumn col : columns) {
			MPrintFormatItem primary = col.items.get(0);
			FieldInfo fi = queryResult.getFieldForItem(primary.getAD_PrintFormatItem_ID());
			MColumn mcol = fi != null ? fi.getColumn() : null;
			JRDesignTextField hdr = new JRDesignTextField();
			hdr.setX(col.x);
			hdr.setY(hdrLineTopOffset);
			hdr.setWidth(Math.max(1, col.width));
			hdr.setHeight(hdrHeight);
			hdr.setStyle(hdrStyle);
			hdr.setTextAdjust(TextAdjustEnum.STRETCH_HEIGHT);
			hdr.setStretchType(StretchTypeEnum.CONTAINER_HEIGHT);
			hdr.setHorizontalTextAlign(mapAlignment(primary, fi));
			applyItemColorsAndFont(hdr, primary);
			LabelExpression hdrExpr = exprBuilder.buildLabelExpressionParts(primary, mcol, lang, queryResult, reportTitle);
			List<JRDesignTextField> hdrCompanions = applyLabelExpression(hdr, primary, hdrExpr);
			colHeader.addElement(hdr);
			for (JRDesignTextField hdrCompanion : hdrCompanions) {
				hdrCompanion.setStretchType(StretchTypeEnum.CONTAINER_HEIGHT);
				colHeader.addElement(hdrCompanion);
			}
		}
		int maxHeaderHeight = hdrLineTopOffset + hdrHeight + hdrLineTopOffset;
		if (tf == null || tf.isPaintHeaderLines()) {
			float hdrStroke = (tf != null && tf.getHdrStroke() != null)
					? Math.max(0.5f, Math.min(1.5f, tf.getHdrStroke().floatValue()))
					: 1.0f;
			LineStyleEnum hdrStyleEnum = tf != null ? mapLineStyle(tf.getHdrStrokeType()) : LineStyleEnum.SOLID;
			Color hdrLineColor = tf != null ? tf.getHeaderLine_Color() : Color.BLACK;
			addHorizontalLine(colHeader, 0, 0, availWidth, hdrStroke, hdrStyleEnum, hdrLineColor, false);
			addHorizontalLine(colHeader, 0, maxHeaderHeight - 1, availWidth, hdrStroke, hdrStyleEnum, hdrLineColor, true);
		}
		colHeader.setHeight(maxHeaderHeight);
		design.setColumnHeader(colHeader);

		// Detail Band
		JRDesignBand detailBand = new JRDesignBand();
		int maxDetailHeight = DEFAULT_ROW_HEIGHT;
		for (TabularColumn col : columns) {
			int y = 0;
			for (int idx = 0; idx < col.items.size(); idx++) {
				MPrintFormatItem item = col.items.get(idx);
				boolean isBelowItem = idx > 0;
				FieldInfo fi = queryResult.getFieldForItem(item.getAD_PrintFormatItem_ID());
				int h = item.getMaxHeight() > 0 ? item.getMaxHeight() : DEFAULT_ROW_HEIGHT;
				String printWhen = exprBuilder.translateDisplayLogic(item.getDisplayLogic(), queryResult, design);
				if (item.isBarcode() && fi != null) {
					h = item.getMaxHeight() > 0 ? item.getMaxHeight() : DEFAULT_BARCODE_HEIGHT;
					JRDesignElement bc = createBarcodeElement(design, item, fi, col.x, y, col.width, h, queryResult);
					if (bc != null) {
						if (isBelowItem) {
							bc.setPositionType(PositionTypeEnum.FLOAT);
							bc.setRemoveLineWhenBlank(true);
						}
						bc.setPrintWhenExpression(newExpr(buildBarcodePrintWhen(fi, printWhen)));
						detailBand.addElement(bc);
						y += h;
						continue;
					}
				} else if (item.isTypeImage()) {
					h = item.getMaxHeight() > 0 ? item.getMaxHeight() : DEFAULT_IMAGE_HEIGHT;
					JRDesignImage img = createImageElement(convCtx, design, item, fi, col.x, y, col.width, h, queryResult);
					if (img != null) {
						if (isBelowItem) {
							img.setPositionType(PositionTypeEnum.FLOAT);
							img.setRemoveLineWhenBlank(true);
						}
						if (printWhen != null) {
							img.setPrintWhenExpression(newExpr(printWhen));
						}
						detailBand.addElement(img);
						y += h;
						continue;
					}
				}

				JRDesignTextField tfEl = new JRDesignTextField();
				tfEl.setX(col.x);
				tfEl.setY(y);
				tfEl.setWidth(Math.max(1, col.width));
				tfEl.setHeight(h);
				tfEl.setStyle(dtlStyle);
				// Avoid ELEMENT_GROUP_HEIGHT so empty BelowColumn vertical slices collapse cleanly
				tfEl.setStretchType(StretchTypeEnum.NO_STRETCH);
				tfEl.setTextAdjust(item.isHeightOneLine() ? TextAdjustEnum.CUT_TEXT : TextAdjustEnum.STRETCH_HEIGHT);
				tfEl.setBlankWhenNull(item.isSuppressNull() || isBelowItem || fi != null);
				tfEl.setPrintRepeatedValues(!item.isSuppressRepeats());
				if (isBelowItem) {
					tfEl.setPositionType(PositionTypeEnum.FLOAT);
					tfEl.setRemoveLineWhenBlank(true);
				} else if (item.isSuppressNull()) {
					tfEl.setRemoveLineWhenBlank(true);
				}
				tfEl.setHorizontalTextAlign(mapAlignment(item, fi));
				applyItemColorsAndFont(tfEl, item);

				List<JRDesignTextField> tfCompanions = Collections.emptyList();
				if (fi != null) {
					String valExpr = (isBelowItem || item.isSuppressNull())
							? exprBuilder.buildCollapsibleFieldValueExpression(fi, queryResult.getTableName())
							: exprBuilder.buildFieldValueExpression(fi, queryResult.getTableName());
					tfEl.setExpression(newExpr(valExpr));
					if (!exprBuilder.usesColumnLookup(fi)) {
						String pattern = exprBuilder.resolveFormatPattern(item, fi);
						if (!Util.isEmpty(pattern, true)) {
							tfEl.setPattern(pattern);
						}
					}
				} else if (MPrintFormatItem.PRINTFORMATTYPE_Text.equals(item.getPrintFormatType())) {
					LabelExpression lblExpr = exprBuilder.buildLabelExpressionParts(item, null, lang, queryResult, reportTitle);
					tfCompanions = applyLabelExpression(tfEl, item, lblExpr);
				} else {
					tfEl.setExpression(newExpr(isBelowItem ? "null" : "\"\""));
				}

				if (printWhen != null) {
					tfEl.setPrintWhenExpression(newExpr(printWhen));
				}

				detailBand.addElement(tfEl);
				for (JRDesignTextField tfCompanion : tfCompanions) {
					tfCompanion.setStretchType(StretchTypeEnum.NO_STRETCH);
					tfCompanion.setPrintRepeatedValues(!item.isSuppressRepeats());
					if (isBelowItem) {
						tfCompanion.setPositionType(PositionTypeEnum.FLOAT);
						tfCompanion.setRemoveLineWhenBlank(true);
					} else if (item.isSuppressNull()) {
						tfCompanion.setRemoveLineWhenBlank(true);
					}
					if (printWhen != null) {
						tfCompanion.setPrintWhenExpression(newExpr(printWhen));
					}
					detailBand.addElement(tfCompanion);
				}
				y += h;
			}
			if (y > maxDetailHeight) {
				maxDetailHeight = y;
			}
		}
		detailBand.setHeight(maxDetailHeight);
		((JRDesignSection) design.getDetailSection()).addBand(detailBand);

		// Groups (IsGroupBy)
		List<MPrintFormatItem> groupItems = new ArrayList<MPrintFormatItem>();
		for (MPrintFormatItem item : allItems) {
			if (item.isActive() && item.isGroupBy()) {
				FieldInfo fi = queryResult.getFieldForItem(item.getAD_PrintFormatItem_ID());
				if (fi != null) {
					groupItems.add(item);
				}
			}
		}
		groupItems.sort(Comparator.comparingInt(MPrintFormatItem::getSeqNo));

		Map<String, JRDesignGroup> groupsByName = new LinkedHashMap<String, JRDesignGroup>();
		for (MPrintFormatItem gItem : groupItems) {
			FieldInfo fi = queryResult.getFieldForItem(gItem.getAD_PrintFormatItem_ID());
			String groupName = "Group_" + fi.getFieldName();
			JRDesignGroup existingGroup = groupsByName.get(groupName);
			if (existingGroup != null) {
				if (gItem.isPageBreak()) {
					existingGroup.setStartNewPage(true);
				}
				continue;
			}
			JRDesignGroup group = new JRDesignGroup();
			group.setName(groupName);
			group.setExpression(newExpr("$F{" + fi.getFieldName() + "}"));
			group.setStartNewPage(gItem.isPageBreak());
			design.addGroup(group);
			groupsByName.put(groupName, group);
		}
		List<JRDesignGroup> groups = new ArrayList<JRDesignGroup>(groupsByName.values());

		// Core aggregate functions (V1): Sum, Average, Count, Min, Max + RunningTotal
		boolean showSymbols = tf == null || tf.isPrintFunctionSymbols();
		List<CalculationEnum> activeCalcs = Arrays.asList(
				CalculationEnum.SUM,
				CalculationEnum.AVERAGE,
				CalculationEnum.COUNT,
				CalculationEnum.LOWEST,
				CalculationEnum.HIGHEST);

		Map<CalculationEnum, Map<TabularColumn, String>> summaryVars = new LinkedHashMap<CalculationEnum, Map<TabularColumn, String>>();
		Map<JRDesignGroup, Map<CalculationEnum, Map<TabularColumn, String>>> groupVars =
				new LinkedHashMap<JRDesignGroup, Map<CalculationEnum, Map<TabularColumn, String>>>();
		for (JRDesignGroup g : groups) {
			groupVars.put(g, new LinkedHashMap<CalculationEnum, Map<TabularColumn, String>>());
		}

		Map<TabularColumn, String> runningTotalVars = new LinkedHashMap<TabularColumn, String>();

		for (TabularColumn col : columns) {
			MPrintFormatItem primary = col.items.get(0);
			FieldInfo fi = queryResult.getFieldForItem(primary.getAD_PrintFormatItem_ID());
			if (fi == null)
				continue;

			for (CalculationEnum calc : activeCalcs) {
				if (!isCalcEnabled(primary, calc))
					continue;
				String varName = PrintFormatQueryBuilder.sanitizeIdentifier(fi.getFieldName() + "_" + calc.getName());
				addAggregateVariable(design, varName, fi, calc, ResetTypeEnum.REPORT, null);
				summaryVars.computeIfAbsent(calc, k -> new LinkedHashMap<TabularColumn, String>()).put(col, varName);

				for (JRDesignGroup g : groups) {
					String gVarName = PrintFormatQueryBuilder.sanitizeIdentifier(
							g.getName() + "_" + fi.getFieldName() + "_" + calc.getName());
					addAggregateVariable(design, gVarName, fi, calc, ResetTypeEnum.GROUP, g);
					groupVars.get(g).computeIfAbsent(calc, k -> new LinkedHashMap<TabularColumn, String>()).put(col, gVarName);
				}
			}

			if (primary.isRunningTotal()) {
				String rtVarName = PrintFormatQueryBuilder.sanitizeIdentifier(fi.getFieldName() + "_RunningTotal");
				addAggregateVariable(design, rtVarName, fi, CalculationEnum.SUM, ResetTypeEnum.REPORT, null);
				runningTotalVars.put(col, rtVarName);
			}
		}

		// Group Footer Bands
		for (JRDesignGroup g : groups) {
			Map<CalculationEnum, Map<TabularColumn, String>> gMap = groupVars.get(g);
			if (gMap != null && !gMap.isEmpty()) {
				JRDesignBand gFooter = buildAggregateBand(gMap, columns, availWidth, queryResult, funcStyle, tf, showSymbols);
				((JRDesignSection) g.getGroupFooterSection()).addBand(gFooter);
			}
		}

		// Summary Band
		if (!summaryVars.isEmpty()) {
			design.setSummary(buildAggregateBand(summaryVars, columns, availWidth, queryResult, funcStyle, tf, showSymbols));
		}

		// Column Footer Band for Running Totals
		if (!runningTotalVars.isEmpty()) {
			JRDesignBand colFooter = new JRDesignBand();
			colFooter.setHeight(DEFAULT_ROW_HEIGHT + 4);
			for (Map.Entry<TabularColumn, String> entry : runningTotalVars.entrySet()) {
				TabularColumn col = entry.getKey();
				MPrintFormatItem primary = col.items.get(0);
				FieldInfo fi = queryResult.getFieldForItem(primary.getAD_PrintFormatItem_ID());
				JRDesignTextField rtField = createAggregateTextField(col, primary, fi, entry.getValue(),
						CalculationEnum.SUM, 0, funcStyle, showSymbols);
				colFooter.addElement(rtField);
			}
			design.setColumnFooter(colFooter);
		}
	}

	private boolean isCalcEnabled(MPrintFormatItem item, CalculationEnum calc) {
		switch (calc) {
		case SUM:
			return item.isSummarized();
		case AVERAGE:
			return item.isAveraged();
		case COUNT:
			return item.isCounted();
		case LOWEST:
			return item.isMinCalc();
		case HIGHEST:
			return item.isMaxCalc();
		default:
			return false;
		}
	}

	private void addAggregateVariable(JasperDesign design, String varName, FieldInfo fi,
			CalculationEnum calc, ResetTypeEnum resetType, JRDesignGroup resetGroup) throws JRException {
		if (design.getVariablesMap().containsKey(varName)) {
			return;
		}
		JRDesignVariable var = new JRDesignVariable();
		var.setName(varName);
		var.setCalculation(calc);
		var.setResetType(resetType);
		if (resetGroup != null) {
			var.setResetGroup(resetGroup);
		}
		if (calc == CalculationEnum.COUNT) {
			var.setValueClass(Integer.class);
		} else if (calc == CalculationEnum.AVERAGE) {
			var.setValueClass(BigDecimal.class);
		} else {
			var.setValueClass(fi.getValueClass() == Integer.class ? Integer.class : BigDecimal.class);
		}
		var.setExpression(newExpr("$F{" + fi.getFieldName() + "}"));
		design.addVariable(var);
	}

	private JRDesignBand buildAggregateBand(Map<CalculationEnum, Map<TabularColumn, String>> calcMap,
			List<TabularColumn> columns, int tableWidth, QueryResult queryResult,
			JRDesignStyle funcStyle, MPrintTableFormat tf, boolean showSymbols) {
		JRDesignBand band = new JRDesignBand();
		Color lineColor = tf != null ? tf.getHeaderLine_Color() : Color.BLACK;
		addHorizontalLine(band, 0, 0, tableWidth, 0.5f, LineStyleEnum.SOLID, lineColor, false);

		int y = 2;
		int rowHeight = DEFAULT_ROW_HEIGHT + 4;
		for (Map.Entry<CalculationEnum, Map<TabularColumn, String>> entry : calcMap.entrySet()) {
			CalculationEnum calc = entry.getKey();
			int firstAggX = tableWidth;
			for (Map.Entry<TabularColumn, String> colEntry : entry.getValue().entrySet()) {
				TabularColumn col = colEntry.getKey();
				if (col.x < firstAggX) {
					firstAggX = col.x;
				}
				MPrintFormatItem primary = col.items.get(0);
				FieldInfo fi = queryResult.getFieldForItem(primary.getAD_PrintFormatItem_ID());
				band.addElement(createAggregateTextField(col, primary, fi, colEntry.getValue(), calc, y, funcStyle, showSymbols));
			}

			String labelKey = getFunctionName(calc);
			if (labelKey != null && firstAggX >= MIN_COL_WIDTH) {
				JRDesignTextField labelEl = new JRDesignTextField();
				labelEl.setX(0);
				labelEl.setY(y);
				labelEl.setWidth(firstAggX);
				labelEl.setHeight(rowHeight);
				labelEl.setStyle(funcStyle);
				labelEl.setTextAdjust(TextAdjustEnum.STRETCH_HEIGHT);
				labelEl.setHorizontalTextAlign(HorizontalTextAlignEnum.LEFT);
				labelEl.setExpression(newExpr(exprBuilder.buildStrExpression(labelKey, labelKey)));
				band.addElement(labelEl);
			}
			y += rowHeight;
		}
		addHorizontalLine(band, 0, y, tableWidth, 1.0f, LineStyleEnum.SOLID, lineColor, true);
		band.setHeight(Math.max(DEFAULT_ROW_HEIGHT, y + 2));
		return band;
	}

	private String getFunctionName(CalculationEnum calc) {
		switch (calc) {
		case SUM:
			return "Sum";
		case AVERAGE:
			return "Mean";
		case COUNT:
			return "Count";
		case LOWEST:
			return "Min";
		case HIGHEST:
			return "Max";
		default:
			return null;
		}
	}

	private void addHorizontalLine(JRDesignBand band, int x, int y, int width, float strokeWidth,
			LineStyleEnum lineStyle, Color lineColor, boolean floatPos) {
		JRDesignLine line = new JRDesignLine();
		line.setX(x);
		line.setY(Math.max(0, y));
		line.setWidth(Math.max(1, width));
		line.setHeight(1);
		line.getLinePen().setLineWidth(strokeWidth);
		line.getLinePen().setLineStyle(lineStyle != null ? lineStyle : LineStyleEnum.SOLID);
		if (lineColor != null) {
			line.setForecolor(lineColor);
			line.getLinePen().setLineColor(lineColor);
		}
		if (floatPos) {
			line.setPositionType(PositionTypeEnum.FLOAT);
		}
		band.addElement(line);
	}

	private JRDesignTextField createAggregateTextField(TabularColumn col, MPrintFormatItem item, FieldInfo fi,
			String varName, CalculationEnum calc, int y, JRDesignStyle funcStyle, boolean showSymbols) {
		JRDesignTextField tfEl = new JRDesignTextField();
		tfEl.setX(col.x);
		tfEl.setY(y);
		tfEl.setWidth(Math.max(1, col.width));
		tfEl.setHeight(DEFAULT_ROW_HEIGHT + 4);
		tfEl.setStyle(funcStyle);
		tfEl.setTextAdjust(TextAdjustEnum.STRETCH_HEIGHT);
		tfEl.setBlankWhenNull(true);
		tfEl.setHorizontalTextAlign(HorizontalTextAlignEnum.RIGHT);
		tfEl.setExpression(newExpr("$V{" + varName + "}"));

		String pattern = (calc == CalculationEnum.COUNT) ? "#,##0" : exprBuilder.resolveFormatPattern(item, fi);
		if (Util.isEmpty(pattern, true)) {
			pattern = "#,##0.00";
		}
		if (showSymbols) {
			String symbol = getFunctionSymbol(calc);
			if (symbol != null) {
				pattern = symbol + " " + pattern;
			}
		}
		tfEl.setPattern(pattern);
		return tfEl;
	}

	private String getFunctionSymbol(CalculationEnum calc) {
		switch (calc) {
		case SUM:
			return "\u03A3";
		case AVERAGE:
			return "\u03BC";
		case COUNT:
			return "\u2116";
		case LOWEST:
			return "\u2193";
		case HIGHEST:
			return "\u2191";
		default:
			return null;
		}
	}

	private int estimatePreferredWidth(MPrintFormatItem item, FieldInfo fi) {
		if (item.getMaxWidth() > 0) {
			return Math.max(MIN_COL_WIDTH, item.getMaxWidth());
		}
		if (item.isBarcode()) {
			return 90;
		}
		if (item.isTypeImage()) {
			return 50;
		}
		if (fi == null || fi.getColumn() == null) {
			String pn = item.getPrintName();
			int len = pn != null ? pn.length() : 10;
			return Math.max(MIN_COL_WIDTH, Math.min(160, len * 6 + 10));
		}
		int refId = fi.getDisplayType();
		if (refId == DisplayType.YesNo)
			return 45;
		if (refId == DisplayType.Date || refId == DisplayType.Time)
			return 65;
		if (refId == DisplayType.DateTime || DisplayType.isTimestampWithTimeZone(refId))
			return 90;
		if (refId == DisplayType.Integer || refId == DisplayType.ID)
			return 60;
		if (DisplayType.isNumeric(refId))
			return 75;
		if (refId == DisplayType.Location)
			return 140;
		if (refId == DisplayType.PAttribute)
			return 110;
		int fieldLen = fi.getColumn().getFieldLength();
		if (fieldLen > 0) {
			return Math.max(60, Math.min(160, fieldLen * 5));
		}
		return 100;
	}

	// =========================================================================
	// FORM LAYOUT (IsForm = Y)
	// =========================================================================

	private void buildFormLayout(ConversionContext convCtx, JasperDesign design, MPrintFormat format,
			MPrintTableFormat tf, QueryResult queryResult, Language lang, boolean isSubreport) {
		List<MPrintFormatItem> headerItems = new ArrayList<MPrintFormatItem>();
		List<MPrintFormatItem> contentItems = new ArrayList<MPrintFormatItem>();
		List<MPrintFormatItem> footerItems = new ArrayList<MPrintFormatItem>();

		for (MPrintFormatItem item : getPrintFormatItems(format)) {
			if (!item.isActive() || !item.isPrinted())
				continue;
			if (item.isHeader()) {
				headerItems.add(item);
			} else if (item.isFooter()) {
				footerItems.add(item);
			} else {
				contentItems.add(item);
			}
		}

		Comparator<MPrintFormatItem> bySeq = Comparator.comparingInt(MPrintFormatItem::getSeqNo);
		headerItems.sort(bySeq);
		contentItems.sort(bySeq);
		footerItems.sort(bySeq);

		if (!isSubreport && !headerItems.isEmpty()) {
			JRDesignBand band = design.getPageHeader() instanceof JRDesignBand
					? (JRDesignBand) design.getPageHeader()
					: new JRDesignBand();
			int startY = band.getHeight();
			populateFormBand(convCtx, design, format, band, headerItems, queryResult, lang, startY, false);
			design.setPageHeader(band);
		}

		JRDesignBand detailBand = new JRDesignBand();
		populateFormBand(convCtx, design, format, detailBand, contentItems, queryResult, lang, 0, format.isBreakPagePerRecord() && !isSubreport);
		((JRDesignSection) design.getDetailSection()).addBand(detailBand);

		if (!isSubreport && !footerItems.isEmpty()) {
			JRDesignBand band = design.getPageFooter() instanceof JRDesignBand
					? (JRDesignBand) design.getPageFooter()
					: new JRDesignBand();
			int startY = band.getHeight();
			populateFormBand(convCtx, design, format, band, footerItems, queryResult, lang, startY, false);
			design.setPageFooter(band);
		}
	}

	private void populateFormBand(ConversionContext convCtx, JasperDesign design, MPrintFormat format,
			JRDesignBand band, List<MPrintFormatItem> items, QueryResult queryResult, Language lang,
			int initialY, boolean breakBeforeNextRecord) {
		int colWidth = design.getColumnWidth();
		int cursorX = 0;
		int cursorY = initialY;
		int tempNLX = 0;
		int lineMaxHeight = 0;
		int lastWidth = 0;
		int maxBottom = initialY;
		boolean hasStretchingAbove = false;
		String reportTitle = format.get_Translation(MPrintFormat.COLUMNNAME_Name, lang.getAD_Language());
		JRDesignStyle dtlStyle = (JRDesignStyle) design.getStylesMap().get(STYLE_DEFAULT);

		// Match LayoutEngine: break BEFORE rows after the first (never append a trailing blank page)
		if (breakBeforeNextRecord) {
			JRDesignBreak pageBreak = new JRDesignBreak();
			pageBreak.setType(BreakTypeEnum.PAGE);
			pageBreak.setX(0);
			pageBreak.setY(Math.max(0, initialY));
			pageBreak.setWidth(colWidth);
			pageBreak.setHeight(1);
			pageBreak.setPrintWhenExpression(newExpr("Boolean.valueOf($V{REPORT_COUNT}.intValue() > 1)"));
			band.addElement(pageBreak);
		}

		for (int idx = 0; idx < items.size(); idx++) {
			MPrintFormatItem item = items.get(idx);
			if (item.isSetNLPosition() && item.isRelativePosition()) {
				tempNLX = 0;
			}
			if (item.isNextLine()) {
				cursorX = tempNLX;
				cursorY += lineMaxHeight;
				lineMaxHeight = 0;
				lastWidth = 0;
			} else {
				cursorX += lastWidth;
			}
			if (item.isNextPage()) {
				JRDesignBreak pageBreak = new JRDesignBreak();
				pageBreak.setType(BreakTypeEnum.PAGE);
				pageBreak.setX(0);
				pageBreak.setY(Math.max(0, cursorY));
				pageBreak.setWidth(colWidth);
				pageBreak.setHeight(1);
				if (hasStretchingAbove) {
					pageBreak.setPositionType(PositionTypeEnum.FLOAT);
				}
				band.addElement(pageBreak);
				cursorY += 2;
				maxBottom = Math.max(maxBottom, cursorY);
			}

			int x;
			int y;
			if (item.isRelativePosition()) {
				cursorX += item.getXSpace();
				cursorY += item.getYSpace();
				x = cursorX;
				y = cursorY;
			} else {
				x = item.getXPosition();
				y = initialY + item.getYPosition();
				cursorX = x;
				cursorY = y;
				if (item.isSetNLPosition()) {
					tempNLX = x;
				}
			}

			String alignment = item.getFieldAlignmentType();
			int width = item.getMaxWidth();
			boolean lineAligned = false;
			if (item.isRelativePosition()) {
				if (item.isLineAlignLeading()) {
					alignment = MPrintFormatItem.FIELDALIGNMENTTYPE_LeadingLeft;
					x = 0;
					width = colWidth;
					lineAligned = true;
				} else if (item.isLineAlignCenter()) {
					alignment = MPrintFormatItem.FIELDALIGNMENTTYPE_Center;
					x = 0;
					width = colWidth;
					lineAligned = true;
				} else if (item.isLineAlignTrailing()) {
					alignment = MPrintFormatItem.FIELDALIGNMENTTYPE_TrailingRight;
					x = 0;
					width = colWidth;
					lineAligned = true;
				}
			}

			FieldInfo fi = queryResult.getFieldForItem(item.getAD_PrintFormatItem_ID());
			boolean explicitWidth = width > 0;
			if (!explicitWidth) {
				width = estimateFormElementWidth(item, fi, lang, colWidth, x);
			}

			// Auto-wrap relative items that exceed column width
			if (item.isRelativePosition() && !lineAligned && x > 0 && x + width > colWidth) {
				cursorX = tempNLX + item.getXSpace();
				cursorY += lineMaxHeight;
				lineMaxHeight = 0;
				x = cursorX;
				y = cursorY;
				if (!explicitWidth) {
					width = estimateFormElementWidth(item, fi, lang, colWidth, x);
				}
			}

			// Clamp to band bounds so JasperCompileManager always accepts the design
			if (x < 0)
				x = 0;
			if (y < 0)
				y = 0;
			if (x >= colWidth)
				x = Math.max(0, colWidth - MIN_COL_WIDTH);
			if (x + width > colWidth)
				width = Math.max(1, colWidth - x);

			int height = item.getMaxHeight();
			if (height <= 0) {
				height = estimateFormElementHeight(item, fi);
			}

			// Coalesce consecutive Form fields with matching style:
			// 1) Multi-line address stacks (e.g. BPGreeting + Name / Name2 / Contact / C_Location_ID)
			//    so null parts leave no static indent or blank gap.
			// 2) Same-line document title runs (e.g. DocumentType + DocumentNo + MovementDate)
			//    so proportional text sits cleanly adjacent with configured XSpace rather than wide static gaps.
			if (isCoalesceableFormField(item, fi, lang, lineAligned)) {
				List<List<CoalescedSegment>> blockLines = new ArrayList<List<CoalescedSegment>>();
				List<CoalescedSegment> currentLine = new ArrayList<CoalescedSegment>();
				currentLine.add(new CoalescedSegment(item, fi, ""));
				blockLines.add(currentLine);

				boolean hasSuppressNull = item.isSuppressNull();
				boolean endsWithLocation = (fi.getDisplayType() == DisplayType.Location);
				boolean isPlainAnchor = isPlainMultiLineCoalesceable(item, fi, lang);
				int blockCount = 1;
				int currentLineWidth = estimateFormElementWidth(item, fi, lang, colWidth, x);
				int blockWidth = currentLineWidth;
				int currentLineHeight = height;
				int blockSumHeight = height;
				int lookahead = idx + 1;

				while (lookahead < items.size()) {
					MPrintFormatItem next = items.get(lookahead);
					FieldInfo nextFi = queryResult.getFieldForItem(next.getAD_PrintFormatItem_ID());
					if (!isCoalesceableFollower(item, next, nextFi, lang)) {
						break;
					}
					int nextW = estimateFormElementWidth(next, nextFi, lang, colWidth, x);
					int nextH = next.getMaxHeight() > 0 ? next.getMaxHeight() : estimateFormElementHeight(next, nextFi);
					if (!next.isNextLine()) {
						if (endsWithLocation || nextFi.getDisplayType() == DisplayType.Location) {
							break;
						}
						String sep = computeInlineSeparator(item, next, lang);
						currentLine.add(new CoalescedSegment(next, nextFi, sep));
						currentLineWidth += next.getXSpace() + nextW;
						blockWidth = Math.max(blockWidth, currentLineWidth);
						currentLineHeight = Math.max(currentLineHeight, nextH);
						hasSuppressNull = hasSuppressNull || next.isSuppressNull();
						blockCount++;
						lookahead++;
					} else {
						if (endsWithLocation || !isPlainAnchor || !isPlainMultiLineCoalesceable(next, nextFi, lang)) {
							break;
						}
						if (next.getXSpace() != 0) {
							break;
						}
						// Only fold across newlines when at least one item suppresses nulls
						// and we stay within the same plain address-like stack.
						if (!hasSuppressNull && !next.isSuppressNull()) {
							break;
						}
						blockSumHeight += nextH;
						currentLine = new ArrayList<CoalescedSegment>();
						currentLine.add(new CoalescedSegment(next, nextFi, ""));
						blockLines.add(currentLine);
						currentLineWidth = nextW;
						blockWidth = Math.max(blockWidth, currentLineWidth);
						currentLineHeight = nextH;
						hasSuppressNull = hasSuppressNull || next.isSuppressNull();
						endsWithLocation = (nextFi.getDisplayType() == DisplayType.Location);
						blockCount++;
						lookahead++;
					}
				}

				if (blockCount > 1) {
					int totalW = Math.min(Math.max(MIN_COL_WIDTH, colWidth - x), blockWidth);
					int totalH = (blockLines.size() > 1)
							? Math.min(Math.max(DEFAULT_TEXT_HEIGHT, blockSumHeight), DEFAULT_TEXT_HEIGHT * 4)
							: currentLineHeight;
					String coalescedExpr = exprBuilder.buildCoalescedBlockExpression(blockLines, lang, queryResult, reportTitle);
					JRDesignTextField tfEl = new JRDesignTextField();
					tfEl.setX(x);
					tfEl.setY(y);
					tfEl.setWidth(totalW);
					tfEl.setHeight(totalH);
					tfEl.setStyle(dtlStyle);
					tfEl.setTextAdjust(TextAdjustEnum.STRETCH_HEIGHT);
					tfEl.setBlankWhenNull(true);
					if (hasSuppressNull) {
						tfEl.setRemoveLineWhenBlank(true);
					}
					tfEl.setHorizontalTextAlign(mapAlignmentString(alignment, fi));
					applyItemColorsAndFont(tfEl, item);
					tfEl.setExpression(newExpr(coalescedExpr));
					if (hasStretchingAbove) {
						tfEl.setPositionType(PositionTypeEnum.FLOAT);
					}
					String printWhen = exprBuilder.translateDisplayLogic(item.getDisplayLogic(), queryResult, design);
					if (printWhen != null) {
						tfEl.setPrintWhenExpression(newExpr(printWhen));
					}
					band.addElement(tfEl);
					hasStretchingAbove = true;
					lastWidth = totalW;
					lineMaxHeight = totalH;
					maxBottom = Math.max(maxBottom, y + totalH);
					idx = lookahead - 1;
					continue;
				}
			}

			JRDesignElement element = null;
			List<JRDesignTextField> extraElements = Collections.emptyList();
			boolean stretches = false;
			String pft = item.getPrintFormatType();

			if (MPrintFormatItem.PRINTFORMATTYPE_PrintFormat.equals(pft) && item.getAD_PrintFormatChild_ID() > 0) {
				element = createSubreportElement(convCtx, design, item, fi, x, y, width, height, queryResult);
				stretches = true;
			} else if (item.isBarcode() && fi != null) {
				element = createBarcodeElement(design, item, fi, x, y, width, height, queryResult);
			} else if (MPrintFormatItem.PRINTFORMATTYPE_Line.equals(pft)) {
				element = createLineElement(item, x, y, width, height);
			} else if (MPrintFormatItem.PRINTFORMATTYPE_Rectangle.equals(pft)) {
				element = createShapeElement(design, item, x, y, width, height);
			} else if (item.isTypeImage()) {
				element = createImageElement(convCtx, design, item, fi, x, y, width, height, queryResult);
			} else if (MPrintFormatItem.PRINTFORMATTYPE_Text.equals(pft)) {
				JRDesignTextField textEl = new JRDesignTextField();
				textEl.setX(x);
				textEl.setY(y);
				textEl.setWidth(width);
				textEl.setHeight(height);
				textEl.setStyle(dtlStyle);
				textEl.setTextAdjust(item.isHeightOneLine() ? TextAdjustEnum.CUT_TEXT : TextAdjustEnum.STRETCH_HEIGHT);
				textEl.setBlankWhenNull(true);
				textEl.setHorizontalTextAlign(mapAlignmentString(alignment, fi));
				applyItemColorsAndFont(textEl, item);
				LabelExpression lblExpr = exprBuilder.buildLabelExpressionParts(item, null, lang, queryResult, reportTitle);
				extraElements = applyLabelExpression(textEl, item, lblExpr);
				element = textEl;
				stretches = !item.isHeightOneLine();
			} else if (fi != null) {
				JRDesignTextField tfEl = new JRDesignTextField();
				tfEl.setX(x);
				tfEl.setY(y);
				tfEl.setWidth(width);
				tfEl.setHeight(height);
				tfEl.setStyle(dtlStyle);
				tfEl.setTextAdjust(item.isHeightOneLine() ? TextAdjustEnum.CUT_TEXT : TextAdjustEnum.STRETCH_HEIGHT);
				tfEl.setBlankWhenNull(true);
				if (item.isSuppressNull() && (item.isFieldAlignBlock() || width >= colWidth)) {
					tfEl.setRemoveLineWhenBlank(true);
				}
				tfEl.setHorizontalTextAlign(mapAlignmentString(alignment, fi));
				applyItemColorsAndFont(tfEl, item);

				String printName = item.getPrintName(lang);
				String suffix = item.getPrintNameSuffix(lang);
				boolean hasAffix = !Util.isEmpty(printName, false) || !Util.isEmpty(suffix, false);
				if (hasAffix) {
					tfEl.setExpression(newExpr(exprBuilder.buildFormFieldExpression(item, fi, lang, queryResult, reportTitle)));
				} else {
					tfEl.setExpression(newExpr(exprBuilder.buildFieldValueExpression(fi, queryResult.getTableName())));
					if (!exprBuilder.usesColumnLookup(fi)) {
						String pattern = exprBuilder.resolveFormatPattern(item, fi);
						if (!Util.isEmpty(pattern, true)) {
							tfEl.setPattern(pattern);
						}
					}
				}
				element = tfEl;
				stretches = !item.isHeightOneLine();
			}

			if (element != null) {
				if (hasStretchingAbove) {
					element.setPositionType(PositionTypeEnum.FLOAT);
				}
				String printWhen = exprBuilder.translateDisplayLogic(item.getDisplayLogic(), queryResult, design);
				if (item.isBarcode() && fi != null) {
					element.setPrintWhenExpression(newExpr(buildBarcodePrintWhen(fi, printWhen)));
				} else if (printWhen != null) {
					element.setPrintWhenExpression(newExpr(printWhen));
				}
				band.addElement(element);
				for (JRDesignTextField extraElement : extraElements) {
					if (hasStretchingAbove) {
						extraElement.setPositionType(PositionTypeEnum.FLOAT);
					}
					if (printWhen != null) {
						extraElement.setPrintWhenExpression(newExpr(printWhen));
					}
					band.addElement(extraElement);
				}
				if (stretches) {
					hasStretchingAbove = true;
				}
				lastWidth = lineAligned ? 0 : width;
				lineMaxHeight = Math.max(lineMaxHeight, height);
				maxBottom = Math.max(maxBottom, y + height);
				if (!item.isRelativePosition()) {
					lineMaxHeight = height;
				}
			}
		}

		band.setHeight(Math.max(0, maxBottom + (items.isEmpty() ? 0 : DEFAULT_BAND_PADDING)));
	}

	private boolean isCoalesceableFormField(MPrintFormatItem item, FieldInfo fi, Language lang, boolean lineAligned) {
		if (fi == null || lineAligned || item.isBarcode() || item.isTypeImage() || item.isTypePrintFormat()
				|| item.isTypeBox() || !MPrintFormatItem.PRINTFORMATTYPE_Field.equals(item.getPrintFormatType())) {
			return false;
		}
		if (item.getMaxWidth() > 0 || item.isFieldAlignBlock()) {
			return false;
		}
		int refId = fi.getDisplayType();
		if (refId == DisplayType.Location) {
			return false;
		}
		String printName = item.getPrintName(lang);
		if (printName != null && printName.indexOf('\t') >= 0) {
			return false;
		}
		return true;
	}

	private boolean isPlainMultiLineCoalesceable(MPrintFormatItem item, FieldInfo fi, Language lang) {
		int refId = fi.getDisplayType();
		if (DisplayType.isNumeric(refId) || DisplayType.isDate(refId)) {
			return false;
		}
		if (!Util.isEmpty(item.getPrintName(lang), true) || !Util.isEmpty(item.getPrintNameSuffix(lang), true)) {
			return false;
		}
		return true;
	}

	private boolean isCoalesceableFollower(MPrintFormatItem anchor, MPrintFormatItem next, FieldInfo nextFi, Language lang) {
		if (nextFi == null || !next.isRelativePosition() || next.isNextPage() || next.isSetNLPosition()) {
			return false;
		}
		if (next.getYSpace() != 0 || next.getMaxWidth() > 0) {
			return false;
		}
		if (next.isLineAlignLeading() || next.isLineAlignCenter() || next.isLineAlignTrailing() || next.isFieldAlignBlock()) {
			return false;
		}
		if (next.isBarcode() || next.isTypeImage() || next.isTypePrintFormat() || next.isTypeBox()
				|| !MPrintFormatItem.PRINTFORMATTYPE_Field.equals(next.getPrintFormatType())) {
			return false;
		}
		if (nextFi.getDisplayType() == DisplayType.Location && !next.isNextLine()) {
			return false;
		}
		String nextPrintName = next.getPrintName(lang);
		if (nextPrintName != null && nextPrintName.indexOf('\t') >= 0) {
			return false;
		}
		if (next.getAD_PrintFont_ID() != anchor.getAD_PrintFont_ID()
				|| next.getAD_PrintColor_ID() != anchor.getAD_PrintColor_ID()) {
			return false;
		}
		String aAlign = anchor.getFieldAlignmentType();
		String nAlign = next.getFieldAlignmentType();
		if ((aAlign == null ? "" : aAlign).equals(nAlign == null ? "" : nAlign) == false) {
			return false;
		}
		String aLogic = anchor.getDisplayLogic() != null ? anchor.getDisplayLogic().trim() : "";
		String nLogic = next.getDisplayLogic() != null ? next.getDisplayLogic().trim() : "";
		if (!aLogic.equals(nLogic)) {
			return false;
		}
		return true;
	}

	private String computeInlineSeparator(MPrintFormatItem anchor, MPrintFormatItem next, Language lang) {
		int xSpace = next.getXSpace();
		String nextPrintName = next.getPrintName(lang);
		boolean startsWithSpace = nextPrintName != null && nextPrintName.startsWith(" ");
		if (xSpace <= 0) {
			return startsWithSpace ? "" : " ";
		}
		float fontSize = getItemFontSize(anchor);
		int spaces = Math.max(1, (int) Math.round(xSpace / Math.max(2.5f, fontSize * 0.35f)));
		if (startsWithSpace && spaces > 1) {
			spaces--;
		}
		StringBuilder sb = new StringBuilder(spaces);
		for (int i = 0; i < spaces; i++) {
			sb.append(' ');
		}
		return sb.toString();
	}

	private int estimateFormElementWidth(MPrintFormatItem item, FieldInfo fi, Language lang, int colWidth, int x) {
		int remaining = Math.max(MIN_COL_WIDTH, colWidth - Math.max(0, x));
		if (item.isTypePrintFormat() || item.isTypeBox() || item.isFieldAlignBlock()) {
			return colWidth;
		}
		if (item.isBarcode()) {
			return Math.min(130, remaining);
		}
		if (item.isTypeImage()) {
			return Math.min(80, remaining);
		}
		String label = item.getPrintName(lang);
		float fontSize = getItemFontSize(item);
		float charWidth = 5.5f * (fontSize / 9.0f);
		int labelWidth = 0;
		if (label != null && label.length() > 0) {
			int tabIdx = label.indexOf('\t');
			if (tabIdx >= 0) {
				int beforeTab = (int) Math.ceil(tabIdx * charWidth);
				int snapped = ((beforeTab / 30) + 1) * 30;
				int afterTab = (int) Math.ceil((label.length() - tabIdx - 1) * charWidth);
				labelWidth = snapped + afterTab + 6;
			} else {
				labelWidth = (int) Math.ceil(label.length() * charWidth) + 6;
			}
		}
		if (MPrintFormatItem.PRINTFORMATTYPE_Text.equals(item.getPrintFormatType())) {
			return Math.min(remaining, Math.max(MIN_COL_WIDTH, labelWidth > 0 ? labelWidth : DEFAULT_FORM_ELEMENT_WIDTH));
		}
		int valueWidth = 90;
		if (fi != null) {
			int refId = fi.getDisplayType();
			String colName = fi.getColumn() != null ? fi.getColumn().getColumnName() : "";
			if (refId == DisplayType.Location) {
				valueWidth = 180;
			} else if (refId == DisplayType.Date || refId == DisplayType.Time) {
				valueWidth = (int) Math.ceil(65 * (fontSize / 9.0f));
			} else if (refId == DisplayType.DateTime || DisplayType.isTimestampWithTimeZone(refId)) {
				valueWidth = (int) Math.ceil(95 * (fontSize / 9.0f));
			} else if (DisplayType.isNumeric(refId)) {
				valueWidth = (int) Math.ceil(65 * (fontSize / 9.0f));
			} else if (refId == DisplayType.YesNo) {
				valueWidth = 40;
			} else if (colName.toLowerCase().contains("greeting") || colName.equalsIgnoreCase("Title")
					|| colName.equalsIgnoreCase("ISO_Code")) {
				valueWidth = 35;
			} else if (colName.equalsIgnoreCase("DocumentNo")) {
				valueWidth = (int) Math.ceil(65 * (fontSize / 9.0f));
			} else if (colName.equalsIgnoreCase("DocumentType")) {
				valueWidth = (int) Math.ceil(135 * (fontSize / 9.0f));
			} else if (fi.getColumn() != null) {
				int len = fi.getColumn().getFieldLength();
				if (len >= 100 && item.isNextLine()) {
					// Block-width narrative fields (e.g. Description, DocumentNote, PaymentTermNote)
					return remaining;
				}
				if (len > 0) {
					valueWidth = Math.max(55, Math.min(160, (int) Math.ceil(len * 3.5 * (fontSize / 9.0f))));
				}
			}
		}
		return Math.min(remaining, Math.max(MIN_COL_WIDTH, labelWidth + valueWidth));
	}

	private int estimateFormElementHeight(MPrintFormatItem item, FieldInfo fi) {
		if (item.isTypePrintFormat()) {
			return DEFAULT_SUBREPORT_HEIGHT;
		}
		if (item.isBarcode()) {
			return DEFAULT_BARCODE_HEIGHT;
		}
		if (item.isTypeImage()) {
			return DEFAULT_IMAGE_HEIGHT;
		}
		if (MPrintFormatItem.PRINTFORMATTYPE_Line.equals(item.getPrintFormatType())) {
			return Math.max(1, item.getLineWidth());
		}
		if (fi != null && fi.getDisplayType() == DisplayType.Location) {
			return DEFAULT_TEXT_HEIGHT * 4;
		}
		float fontSize = getItemFontSize(item);
		return Math.max(DEFAULT_TEXT_HEIGHT, (int) Math.ceil(fontSize * 1.4f));
	}

	private float getItemFontSize(MPrintFormatItem item) {
		if (item != null && item.getAD_PrintFont_ID() > 0) {
			MPrintFont pf = MPrintFont.get(item.getAD_PrintFont_ID());
			if (pf != null && pf.getFont() != null) {
				return pf.getFont().getSize2D();
			}
		}
		return 9.0f;
	}

	private JRDesignElement createLineElement(MPrintFormatItem item, int x, int y, int width, int height) {
		JRDesignLine line = new JRDesignLine();
		line.setX(x);
		line.setY(y);
		line.setWidth(Math.max(1, width));
		line.setHeight(Math.max(1, height));
		line.getLinePen().setLineWidth((float) Math.max(0.5, item.getLineWidth()));
		Color c = getItemColor(item);
		if (c != null) {
			line.setForecolor(c);
			line.getLinePen().setLineColor(c);
		}
		return line;
	}

	private JRDesignElement createShapeElement(JasperDesign design, MPrintFormatItem item, int x, int y, int width, int height) {
		Color c = getItemColor(item);
		boolean filled = item.isFilledRectangle();
		float lineWidth = (float) Math.max(0.5, item.getLineWidth());

		if (MPrintFormatItem.SHAPETYPE_Oval.equals(item.getShapeType())) {
			JRDesignEllipse ellipse = new JRDesignEllipse(design);
			ellipse.setX(x);
			ellipse.setY(y);
			ellipse.setWidth(Math.max(1, width));
			ellipse.setHeight(Math.max(1, height));
			ellipse.getLinePen().setLineWidth(lineWidth);
			ellipse.setMode(filled ? ModeEnum.OPAQUE : ModeEnum.TRANSPARENT);
			if (c != null) {
				ellipse.setForecolor(c);
				ellipse.getLinePen().setLineColor(c);
				if (filled) {
					ellipse.setBackcolor(c);
				}
			}
			return ellipse;
		}

		JRDesignRectangle rect = new JRDesignRectangle();
		rect.setX(x);
		rect.setY(y);
		rect.setWidth(Math.max(1, width));
		rect.setHeight(Math.max(1, height));
		rect.getLinePen().setLineWidth(lineWidth);
		rect.setMode(filled ? ModeEnum.OPAQUE : ModeEnum.TRANSPARENT);
		if (MPrintFormatItem.SHAPETYPE_RoundRectangle.equals(item.getShapeType()) && item.getArcDiameter() > 0) {
			rect.setRadius(Integer.valueOf(Math.max(1, item.getArcDiameter() / 2)));
		}
		if (c != null) {
			rect.setForecolor(c);
			rect.getLinePen().setLineColor(c);
			if (filled) {
				rect.setBackcolor(c);
			}
		}
		return rect;
	}

	private JRDesignImage createImageElement(ConversionContext convCtx, JasperDesign design,
			MPrintFormatItem item, FieldInfo fi, int x, int y, int width, int height, QueryResult queryResult) {
		String expr = null;
		if (item.isImageField() && fi != null) {
			expr = exprBuilder.buildImageFieldExpression(fi, queryResult.getTableName());
		} else if (item.isImageIsAttached()) {
			try (MAttachment attachment = MAttachment.get(convCtx.ctx, MPrintFormatItem.Table_ID,
					item.get_ID(), item.get_UUID(), convCtx.trxName)) {
				if (attachment != null && attachment.getEntryCount() > 0) {
					MAttachmentEntry entry = attachment.getEntry(0);
					byte[] data = entry.getData();
					if (data != null && data.length > 0) {
						String ext = extractExtension(entry.getName(), ".png");
						String resName = convCtx.allocateUniqueFileName(item.getName() + "_" + item.get_ID(), ext);
						convCtx.resources.put(resName, data);
						expr = "($P{RESOURCE_DIR} != null ? $P{RESOURCE_DIR} : \"\") + \""
								+ PrintFormatExpressionBuilder.escapeJavaString(resName) + "\"";
					}
				}
			}
		} else if (!Util.isEmpty(item.getImageURL(), true)) {
			String url = item.getImageURL().trim();
			if (url.contains("@")) {
				// Direct substitution for URL containing @Col@ tokens
				expr = "\"" + PrintFormatExpressionBuilder.escapeJavaString(url) + "\"";
				for (FieldInfo f : queryResult.getFields()) {
					String marker = "@" + f.getFieldName() + "@";
					if (url.contains(marker)) {
						expr = expr.replace(marker, "\" + ($F{" + f.getFieldName() + "} != null ? String.valueOf($F{" + f.getFieldName() + "}) : \"\") + \"");
					}
				}
			} else {
				byte[] data = loadImageResourceBytes(url);
				if (data != null && data.length > 0) {
					String ext = extractExtension(url, ".png");
					String resName = convCtx.allocateUniqueFileName(item.getName() + "_" + item.get_ID(), ext);
					convCtx.resources.put(resName, data);
					expr = "($P{RESOURCE_DIR} != null ? $P{RESOURCE_DIR} : \"\") + \""
							+ PrintFormatExpressionBuilder.escapeJavaString(resName) + "\"";
				} else {
					expr = "\"" + PrintFormatExpressionBuilder.escapeJavaString(url) + "\"";
				}
			}
		}

		if (expr == null) {
			return null;
		}
		JRDesignImage img = new JRDesignImage(design);
		img.setX(x);
		img.setY(y);
		img.setWidth(Math.max(1, width));
		img.setHeight(Math.max(1, height));
		img.setScaleImage(ScaleImageEnum.RETAIN_SHAPE);
		img.setUsingCache(Boolean.TRUE);
		img.setOnErrorType(OnErrorTypeEnum.BLANK);
		img.setExpression(newExpr(expr));
		return img;
	}

	private byte[] loadImageResourceBytes(String urlString) {
		if (Util.isEmpty(urlString, true)) {
			return null;
		}
		try {
			if (MAttachment.isAttachmentURLPath(urlString)) {
				AttachmentData attachmentData = MAttachment.getDataFromAttachmentURLPath(urlString);
				return attachmentData != null ? attachmentData.data() : null;
			}
			if (urlString.indexOf("://") == -1) {
				URL resourceUrl = MPrintFormatItem.class.getClassLoader().getResource(urlString);
				if (resourceUrl == null) {
					IResourceFinder finder = Core.getResourceFinder();
					if (finder != null) {
						resourceUrl = finder.getResource(urlString);
					}
				}
				if (resourceUrl != null) {
					try (InputStream is = resourceUrl.openStream()) {
						return is.readAllBytes();
					}
				}
			}
		} catch (Exception e) {
			log.warning("Failed to load image resource '" + urlString + "': " + e.getMessage());
		}
		return null;
	}

	private JRDesignElement createBarcodeElement(JasperDesign design, MPrintFormatItem item, FieldInfo fi,
			int x, int y, int width, int height, QueryResult queryResult) {
		String type = item.getBarcodeType();
		if (Util.isEmpty(type, true) || fi == null) {
			return null;
		}
		String codeExpr = "($F{" + fi.getFieldName() + "} != null && !String.valueOf($F{" + fi.getFieldName()
				+ "}).trim().isEmpty() ? String.valueOf($F{" + fi.getFieldName() + "}).trim() : null)";

		if (MPrintFormatItem.BARCODETYPE_QRCode.equals(type)) {
			QRCodeComponent qr = new QRCodeComponent();
			qr.setCodeExpression(newExpr(codeExpr));
			JRDesignComponentElement comp = new JRDesignComponentElement(design);
			comp.setX(x);
			comp.setY(y);
			comp.setWidth(Math.max(20, width));
			comp.setHeight(Math.max(20, height));
			comp.setRemoveLineWhenBlank(true);
			comp.setComponentKey(new ComponentKey(ComponentsExtensionsRegistryFactory.NAMESPACE, "jr", "QRCode"));
			comp.setComponent(qr);
			return comp;
		}

		String barbecueType = mapBarbecueType(type);
		if (barbecueType == null) {
			log.warning("Skipping unsupported barcode type in V1 conversion: " + type + " on item " + item.getName());
			return null;
		}

		StandardBarbecueComponent bc = new StandardBarbecueComponent();
		bc.setType(barbecueType);
		bc.setCodeExpression(newExpr(codeExpr));
		if (MPrintFormatItem.BARCODETYPE_UCC128.equals(type)) {
			bc.setApplicationIdentifierExpression(newExpr("\"01\""));
		}
		bc.setDrawText(item.isPrintBarcodeText());
		bc.setChecksumRequired(isBarcodeChecksumRequired(type));
		JRDesignComponentElement comp = new JRDesignComponentElement(design);
		comp.setX(x);
		comp.setY(y);
		comp.setWidth(Math.max(20, width));
		comp.setHeight(Math.max(20, height));
		comp.setRemoveLineWhenBlank(true);
		comp.setComponentKey(new ComponentKey(ComponentsExtensionsRegistryFactory.NAMESPACE, "jr",
				ComponentsExtensionsRegistryFactory.BARBECUE_COMPONENT_NAME));
		comp.setComponent(bc);
		return comp;
	}

	private String buildBarcodePrintWhen(FieldInfo fi, String displayLogicExpr) {
		String nonBlank = "($F{" + fi.getFieldName() + "} != null && !String.valueOf($F{" + fi.getFieldName()
				+ "}).trim().isEmpty())";
		if (Util.isEmpty(displayLogicExpr, true)) {
			return "Boolean.valueOf(" + nonBlank + ")";
		}
		return "Boolean.valueOf(" + nonBlank + " && Boolean.TRUE.equals(" + displayLogicExpr + "))";
	}

	private String mapBarbecueType(String type) {
		if (MPrintFormatItem.BARCODETYPE_Codabar2Of7Linear.equals(type))
			return "2of7";
		if (MPrintFormatItem.BARCODETYPE_CodabarMonarchLinear.equals(type))
			return "Monarch";
		if (MPrintFormatItem.BARCODETYPE_CodabarNW_7Linear.equals(type))
			return "NW7";
		if (MPrintFormatItem.BARCODETYPE_CodabarUSD_4Linear.equals(type))
			return "USD4";
		if (MPrintFormatItem.BARCODETYPE_CodeabarLinear.equals(type))
			return "Codabar";
		if (MPrintFormatItem.BARCODETYPE_Code128DynamicallySwitching.equals(type))
			return "Code128";
		if (MPrintFormatItem.BARCODETYPE_Code128ACharacterSet.equals(type))
			return "Code128A";
		if (MPrintFormatItem.BARCODETYPE_Code128BCharacterSet.equals(type))
			return "Code128B";
		if (MPrintFormatItem.BARCODETYPE_Code128CCharacterSet.equals(type))
			return "Code128C";
		if (MPrintFormatItem.BARCODETYPE_Code39LinearWithChecksum.equals(type)
				|| MPrintFormatItem.BARCODETYPE_Code39LinearWOChecksum.equals(type)
				|| MPrintFormatItem.BARCODETYPE_Code39WithChecksum.equals(type)
				|| MPrintFormatItem.BARCODETYPE_Code39WOChecksum.equals(type))
			return "Code39";
		if (MPrintFormatItem.BARCODETYPE_Code393Of9LinearWithChecksum.equals(type)
				|| MPrintFormatItem.BARCODETYPE_Code393Of9LinearWOChecksum.equals(type))
			return "3of9";
		if (MPrintFormatItem.BARCODETYPE_Code39USD3WithChecksum.equals(type)
				|| MPrintFormatItem.BARCODETYPE_Code39USD3WOChecksum.equals(type))
			return "USD3";
		if (MPrintFormatItem.BARCODETYPE_EAN13.equals(type))
			return "EAN13";
		if (MPrintFormatItem.BARCODETYPE_EAN128.equals(type))
			return "EAN128";
		if (MPrintFormatItem.BARCODETYPE_GlobalTradeItemNoGTINUCCEAN128.equals(type))
			return "GlobalTradeItemNumber";
		if (MPrintFormatItem.BARCODETYPE_PDF417TwoDimensional.equals(type))
			return "PDF417";
		if (MPrintFormatItem.BARCODETYPE_SCC_14ShippingCodeUCCEAN128.equals(type))
			return "SCC14ShippingCode";
		if (MPrintFormatItem.BARCODETYPE_ShipmentIDNumberUCCEAN128.equals(type))
			return "ShipmentIdentificationNumber";
		if (MPrintFormatItem.BARCODETYPE_SSCC_18NumberUCCEAN128.equals(type))
			return "SSCC18";
		if (MPrintFormatItem.BARCODETYPE_UCC128.equals(type))
			return "UCC128";
		if (MPrintFormatItem.BARCODETYPE_UPC_A.equals(type))
			return "UPCA";
		if (MPrintFormatItem.BARCODETYPE_USPostalServiceUCCEAN128.equals(type))
			return "USPS";
		return null;
	}

	private boolean isBarcodeChecksumRequired(String type) {
		return MPrintFormatItem.BARCODETYPE_Code39LinearWithChecksum.equals(type)
				|| MPrintFormatItem.BARCODETYPE_Code39WithChecksum.equals(type)
				|| MPrintFormatItem.BARCODETYPE_Code393Of9LinearWithChecksum.equals(type)
				|| MPrintFormatItem.BARCODETYPE_Code39USD3WithChecksum.equals(type);
	}

	private JRDesignElement createSubreportElement(ConversionContext convCtx, JasperDesign parentDesign,
			MPrintFormatItem item, FieldInfo joinFieldInfo, int x, int y, int width, int height,
			QueryResult parentQueryResult) {
		int childId = item.getAD_PrintFormatChild_ID();
		if (convCtx.activeFormatIds.contains(Integer.valueOf(childId))) {
			log.warning("Skipping circular subreport reference AD_PrintFormatChild_ID=" + childId);
			return null;
		}
		MPrintFormat childFormat = new MPrintFormat(convCtx.ctx, childId, convCtx.trxName);
		if (childFormat.get_ID() <= 0) {
			log.warning("Included Print Format not found: AD_PrintFormatChild_ID=" + childId);
			return null;
		}
		int clientId = Env.getAD_Client_ID(convCtx.ctx);
		if (childFormat.getAD_Client_ID() != 0 && childFormat.getAD_Client_ID() != clientId) {
			log.warning("Skipping cross-tenant included Print Format: AD_PrintFormatChild_ID=" + childId);
			return null;
		}
		MRole role = MRole.getDefault(convCtx.ctx, false);
		if (role != null && childFormat.getAD_Table_ID() > 0 && !role.isTableAccess(childFormat.getAD_Table_ID(), true)) {
			log.warning("Skipping included Print Format without role table access: AD_PrintFormatChild_ID=" + childId);
			return null;
		}
		if (convCtx.rootLanguage != null) {
			childFormat.setLanguage(convCtx.rootLanguage);
		}
		if (convCtx.translationView && convCtx.rootLanguage != null) {
			childFormat.setTranslationLanguage(convCtx.rootLanguage);
		}

		String joinColName = joinFieldInfo != null ? joinFieldInfo.getFieldName() : null;
		String childFileName = convCtx.allocateUniqueFileName(childFormat.getName(), ".jrxml");
		JasperDesign childDesign = buildDesignInternal(convCtx, childFormat, true, joinColName, Integer.valueOf(width));
		convCtx.subreportJrxmls.put(childFileName, writeJrxml(childDesign));

		String childJasperName = stripExtension(childFileName) + ".jasper";
		JRDesignSubreport sub = new JRDesignSubreport(parentDesign);
		sub.setX(x);
		sub.setY(y);
		sub.setWidth(Math.max(10, width));
		sub.setHeight(Math.max(10, height));
		sub.setUsingCache(Boolean.FALSE);
		sub.setConnectionExpression(newExpr("$P{REPORT_CONNECTION}"));
		sub.setExpression(newExpr("($P{SUBREPORT_DIR} != null ? $P{SUBREPORT_DIR} : \"\") + \""
				+ PrintFormatExpressionBuilder.escapeJavaString(childJasperName) + "\""));

		try {
			if (!Util.isEmpty(joinColName, true)) {
				addSubreportParam(sub, joinColName, "$F{" + joinColName + "}");
			}
			addSubreportParam(sub, "COLUMN_LOOKUP", "$P{COLUMN_LOOKUP}");
			addSubreportParam(sub, JRParameter.REPORT_RESOURCE_BUNDLE, "$P{REPORT_RESOURCE_BUNDLE}");
			addSubreportParam(sub, JRParameter.REPORT_LOCALE, "$P{REPORT_LOCALE}");
			addSubreportParam(sub, "CURRENT_LANG", "$P{CURRENT_LANG}");
			addSubreportParam(sub, "SUBREPORT_DIR", "$P{SUBREPORT_DIR}");
			addSubreportParam(sub, "RESOURCE_DIR", "$P{RESOURCE_DIR}");
			addSubreportParam(sub, "AD_CLIENT_ID", "$P{AD_CLIENT_ID}");
			addSubreportParam(sub, "AD_ORG_ID", "$P{AD_ORG_ID}");
			addSubreportParam(sub, "AD_USER_ID", "$P{AD_USER_ID}");
			addSubreportParam(sub, "AD_ROLE_ID", "$P{AD_ROLE_ID}");
			addSubreportParam(sub, "AD_CLIENT_NAME", "$P{AD_CLIENT_NAME}");
			addSubreportParam(sub, "AD_ORG_NAME", "$P{AD_ORG_NAME}");
			addSubreportParam(sub, "AD_USER_NAME", "$P{AD_USER_NAME}");
			addSubreportParam(sub, "AD_ROLE_NAME", "$P{AD_ROLE_NAME}");
			addSubreportParam(sub, "HEADER_INFO", "$P{HEADER_INFO}");
			addSubreportParam(sub, "COPY_INFO", "$P{COPY_INFO}");
			addSubreportParam(sub, "MULTI_PAGE_INFO", "$P{MULTI_PAGE_INFO}");
		} catch (JRException e) {
			throw new AdempiereException("Failed to add subreport parameters for " + childFormat.getName(), e);
		}
		return sub;
	}

	private void addSubreportParam(JRDesignSubreport sub, String name, String expr) throws JRException {
		JRDesignSubreportParameter param = new JRDesignSubreportParameter();
		param.setName(name);
		param.setExpression(newExpr(expr));
		sub.addParameter(param);
	}

	// =========================================================================
	// HELPERS
	// =========================================================================

	private String writeJrxml(JasperDesign design) {
		ClassLoader cl1 = Thread.currentThread().getContextClassLoader();
		ClassLoader cl2 = JasperReport.class.getClassLoader();
		try {
			if (!cl1.equals(cl2)) {
				Thread.currentThread().setContextClassLoader(cl2);
			}
			return JRXmlWriter.writeReport(design, "UTF-8");
		} finally {
			if (!cl1.equals(Thread.currentThread().getContextClassLoader())) {
				Thread.currentThread().setContextClassLoader(cl1);
			}
		}
	}

	static MPrintFormatItem[] getPrintFormatItems(MPrintFormat format) {
		int count = format.getItemCount();
		MPrintFormatItem[] items = new MPrintFormatItem[count];
		for (int i = 0; i < count; i++) {
			items[i] = format.getItem(i);
		}
		return items;
	}

	private void applyAwtFontToStyle(JRDesignStyle style, Font font) {
		if (font == null)
			return;
		style.setFontName(font.getFamily());
		style.setFontSize(Float.valueOf(font.getSize2D()));
		style.setBold(Boolean.valueOf(font.isBold()));
		style.setItalic(Boolean.valueOf(font.isItalic()));
	}

	private void applyItemColorsAndFont(JRDesignTextElement el, MPrintFormatItem item) {
		if (item.getAD_PrintFont_ID() > 0) {
			MPrintFont pf = MPrintFont.get(item.getAD_PrintFont_ID());
			if (pf != null && pf.getFont() != null) {
				Font f = pf.getFont();
				el.setFontName(f.getFamily());
				el.setFontSize(Float.valueOf(f.getSize2D()));
				el.setBold(Boolean.valueOf(f.isBold()));
				el.setItalic(Boolean.valueOf(f.isItalic()));
			}
		}
		Color c = getItemColor(item);
		if (c != null) {
			el.setForecolor(c);
		}
	}

	/**
	 * Apply a {@link LabelExpression} to {@code primaryEl}. When the label mixes immediate
	 * tokens (such as {@code @*Page@} or field tokens) with {@code @*PageCount@}, splits
	 * the element width across adjacent text fields so each {@code @*PageCount@} segment
	 * uses {@link EvaluationTimeEnum#REPORT} while immediate segments evaluate at NOW time.
	 */
	private List<JRDesignTextField> applyLabelExpression(JRDesignTextField primaryEl, MPrintFormatItem item,
			LabelExpression labelExpr) {
		List<PrintFormatExpressionBuilder.LabelSegment> segs = labelExpr.segments;
		if (segs.size() == 1) {
			PrintFormatExpressionBuilder.LabelSegment only = segs.get(0);
			if (only.evaluationTime != EvaluationTimeEnum.NOW) {
				primaryEl.setEvaluationTime(only.evaluationTime);
			}
			primaryEl.setExpression(newExpr(only.expression));
			return Collections.emptyList();
		}

		int count = segs.size();
		int totalWidth = Math.max(count, primaryEl.getWidth());
		int[] widths = new int[count];
		int totalChars = 0;
		for (PrintFormatExpressionBuilder.LabelSegment seg : segs) {
			totalChars += seg.estimatedChars;
		}
		int usedWidth = 0;
		for (int i = 0; i < count; i++) {
			int remainingSlots = count - 1 - i;
			if (i == count - 1) {
				widths[i] = Math.max(1, totalWidth - usedWidth);
			} else {
				int proportional = (int) Math.round((double) totalWidth * segs.get(i).estimatedChars / Math.max(1, totalChars));
				int minW = segs.get(i).evaluationTime != EvaluationTimeEnum.NOW ? Math.min(20, totalWidth / count) : 1;
				int maxW = Math.max(1, totalWidth - usedWidth - remainingSlots);
				widths[i] = Math.max(minW, Math.min(proportional, maxW));
				usedWidth += widths[i];
			}
		}

		List<JRDesignTextField> companions = new ArrayList<JRDesignTextField>(count - 1);
		int cursorX = primaryEl.getX();
		for (int i = 0; i < count; i++) {
			PrintFormatExpressionBuilder.LabelSegment seg = segs.get(i);
			JRDesignTextField tf;
			if (i == 0) {
				tf = primaryEl;
			} else {
				tf = new JRDesignTextField();
				tf.setY(primaryEl.getY());
				tf.setHeight(primaryEl.getHeight());
				tf.setStyle(primaryEl.getStyle());
				tf.setTextAdjust(primaryEl.getTextAdjust());
				tf.setBlankWhenNull(primaryEl.isBlankWhenNull());
				applyItemColorsAndFont(tf, item);
				companions.add(tf);
			}
			tf.setX(cursorX);
			tf.setWidth(widths[i]);
			cursorX += widths[i];
			if (i == 0) {
				tf.setHorizontalTextAlign(HorizontalTextAlignEnum.RIGHT);
			} else if (i == count - 1) {
				tf.setHorizontalTextAlign(HorizontalTextAlignEnum.LEFT);
			} else {
				tf.setHorizontalTextAlign(HorizontalTextAlignEnum.CENTER);
			}
			if (seg.evaluationTime != EvaluationTimeEnum.NOW) {
				tf.setEvaluationTime(seg.evaluationTime);
			}
			tf.setExpression(newExpr(seg.expression));
		}
		return companions;
	}

	private Color getItemColor(MPrintFormatItem item) {
		if (item.getAD_PrintColor_ID() > 0) {
			MPrintColor pc = MPrintColor.get(item.getCtx(), item.getAD_PrintColor_ID());
			if (pc != null) {
				return pc.getColor();
			}
		}
		return null;
	}

	private LineStyleEnum mapLineStyle(String strokeType) {
		if (MPrintTableFormat.HDRSTROKETYPE_DashedLine.equals(strokeType)
				|| MPrintTableFormat.HDRSTROKETYPE_Dash_DottedLine.equals(strokeType)) {
			return LineStyleEnum.DASHED;
		}
		if (MPrintTableFormat.HDRSTROKETYPE_DottedLine.equals(strokeType)) {
			return LineStyleEnum.DOTTED;
		}
		return LineStyleEnum.SOLID;
	}

	private HorizontalTextAlignEnum mapAlignment(MPrintFormatItem item, FieldInfo fi) {
		return mapAlignmentString(item.getFieldAlignmentType(), fi);
	}

	private HorizontalTextAlignEnum mapAlignmentString(String alignment, FieldInfo fi) {
		if (MPrintFormatItem.FIELDALIGNMENTTYPE_Center.equals(alignment))
			return HorizontalTextAlignEnum.CENTER;
		if (MPrintFormatItem.FIELDALIGNMENTTYPE_TrailingRight.equals(alignment))
			return HorizontalTextAlignEnum.RIGHT;
		if (MPrintFormatItem.FIELDALIGNMENTTYPE_Block.equals(alignment))
			return HorizontalTextAlignEnum.JUSTIFIED;
		if (MPrintFormatItem.FIELDALIGNMENTTYPE_LeadingLeft.equals(alignment))
			return HorizontalTextAlignEnum.LEFT;
		// Default alignment by DisplayType
		if (fi != null) {
			int refId = fi.getDisplayType();
			if (DisplayType.isNumeric(refId))
				return HorizontalTextAlignEnum.RIGHT;
			if (refId == DisplayType.YesNo)
				return HorizontalTextAlignEnum.CENTER;
		}
		return HorizontalTextAlignEnum.LEFT;
	}

	private JRDesignExpression newExpr(String text) {
		JRDesignExpression expr = new JRDesignExpression();
		expr.setText(text);
		return expr;
	}

	private static String sanitizeFileName(String raw) {
		if (Util.isEmpty(raw, true)) {
			return "report";
		}
		String s = raw.trim().replaceAll("[^A-Za-z0-9._-]+", "_").replaceAll("_+", "_");
		s = s.replaceAll("^[_.-]+|[_.-]+$", "");
		return s.isEmpty() ? "report" : s;
	}

	private static String stripExtension(String fileName) {
		int idx = fileName.lastIndexOf('.');
		return idx > 0 ? fileName.substring(0, idx) : fileName;
	}

	private static String extractExtension(String fileName, String defaultExt) {
		if (fileName == null)
			return defaultExt;
		int idx = fileName.lastIndexOf('.');
		if (idx > 0 && idx < fileName.length() - 1) {
			return fileName.substring(idx);
		}
		return defaultExt;
	}
}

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
package org.idempiere.test.jasper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.adempiere.report.jasper.PrintFormatJasperProcess;
import org.adempiere.report.jasper.PrintFormatToJasperConverter;
import org.adempiere.report.jasper.PrintFormatToJasperConverter.ConversionResult;
import org.adempiere.util.ProcessUtil;
import org.compiere.model.MAttachment;
import org.compiere.model.MColumn;
import org.compiere.model.MOrder;
import org.compiere.model.MProcess;
import org.compiere.model.MReportView;
import org.compiere.model.MRole;
import org.compiere.model.MTable;
import org.compiere.model.MTestUU;
import org.compiere.model.PO;
import org.compiere.model.X_AD_ReportView_Col;
import org.compiere.print.MPrintFormat;
import org.compiere.print.MPrintFormatItem;
import org.compiere.process.ProcessInfo;
import org.compiere.process.ProcessInfoParameter;
import org.compiere.util.Env;
import org.compiere.util.Language;
import org.compiere.util.Trx;
import org.idempiere.test.AbstractTestCase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import net.sf.jasperreports.engine.JRPrintElement;
import net.sf.jasperreports.engine.JRPrintImage;
import net.sf.jasperreports.engine.JRPrintPage;
import net.sf.jasperreports.engine.JRPrintText;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.util.JRLoader;

/**
 * Integration tests for {@link PrintFormatToJasperConverter} and {@link PrintFormatJasperProcess}.
 */
@Isolated
public class PrintFormatToJasperTest extends AbstractTestCase {

	private static final int PF_ORDER_HEADER_TEMPLATE = 118;
	private static final int ORDER_ID_GARDENWORLD = 108;
	private static final int PF_INVOICE_HEADER_GW = 120;
	private static final int INVOICE_ID_GARDENWORLD = 103;
	private static final int PF_SHIPMENT_HEADER_GW = 122;
	private static final int SHIPMENT_ID_GARDENWORLD = 103;

	// Minimal valid 1x1 transparent PNG
	private static final byte[] MINIMAL_PNG = Base64.getDecoder().decode(
			"iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=");

	private MProcess setupJasperProcess(Properties ctx, String trxName, String jasperReport) {
		MProcess process = new MProcess(ctx, 0, trxName);
		process.set_ValueNoCheck("AD_Client_ID", 0);
		process.setAD_Org_ID(0);
		process.setJasperReport(jasperReport);
		process.setName("Test PF Jasper " + System.nanoTime());
		process.setValue("Test_PF_Jasper_" + System.nanoTime());
		process.saveCrossTenantSafeEx();
		commit();
		return process;
	}

	private void deleteJasperProcess(Properties ctx, MProcess process) {
		if (process == null)
			return;
		int oldRole = Env.getAD_Role_ID(ctx);
		try {
			PO.setCrossTenantSafe();
			Env.setContext(ctx, Env.AD_ROLE_ID, 0);
			process.deleteEx(true);
		} finally {
			Env.setContext(ctx, Env.AD_ROLE_ID, oldRole);
			PO.clearCrossTenantSafe();
		}
		commit();
	}

	private String toFileUrl(File file) {
		String path = file.getAbsolutePath().replace("\\", "/");
		if (!path.startsWith("/")) {
			path = "/" + path;
		}
		return "file://" + path;
	}

	private final List<File> tempDirs = new ArrayList<File>();

	@AfterEach
	public void cleanupTempDirs() {
		for (File dir : tempDirs) {
			deleteDirectoryQuietly(dir);
		}
		tempDirs.clear();
	}

	private File createTrackedTempDir(String prefix) throws IOException {
		File dir = Files.createTempDirectory(prefix).toFile();
		tempDirs.add(dir);
		return dir;
	}

	private void deleteDirectoryQuietly(File dir) {
		if (dir == null || !dir.exists()) {
			return;
		}
		try (Stream<Path> walk = Files.walk(dir.toPath())) {
			walk.sorted(Comparator.reverseOrder()).forEach(path -> {
				try {
					Files.deleteIfExists(path);
				} catch (IOException e) {
					// ignore cleanup failure in test teardown
				}
			});
		} catch (IOException e) {
			// ignore cleanup failure in test teardown
		}
	}

	private File writeToTempDir(ConversionResult result, String prefix) throws Exception {
		File dir = createTrackedTempDir(prefix);
		Files.write(new File(dir, result.getMainFileName()).toPath(),
				result.getMainJrxml().getBytes(StandardCharsets.UTF_8));
		for (Map.Entry<String, String> entry : result.getSubreportJrxmls().entrySet()) {
			Files.write(new File(dir, entry.getKey()).toPath(),
					entry.getValue().getBytes(StandardCharsets.UTF_8));
		}
		for (Map.Entry<String, byte[]> entry : result.getResources().entrySet()) {
			Files.write(new File(dir, entry.getKey()).toPath(), entry.getValue());
		}
		return dir;
	}

	@Test
	public void testConvertFormPrintFormatWithSubreportAndRun() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MProcess process = null;
		try {
			MPrintFormat orderHeader = new MPrintFormat(ctx, PF_ORDER_HEADER_TEMPLATE, trxName);
			assertTrue(orderHeader.get_ID() > 0, "Order_Header template print format not found");
			assertTrue(orderHeader.isForm(), "Order_Header should be a Form print format");

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, orderHeader, trxName);

			assertNotNull(result.getMainJrxml());
			assertTrue(result.hasAdditionalFiles(), "Expected child subreport(s) to be generated");
			assertFalse(result.getSubreportJrxmls().isEmpty(), "Expected Order_LineTax subreport");

			String jrxml = result.getMainJrxml();
			String subJrxml = result.getSubreportJrxmls().values().iterator().next();
			assertTrue(jrxml.contains("name=\"COLUMN_LOOKUP\""), "Missing COLUMN_LOOKUP parameter");
			assertTrue(jrxml.contains("$P{COLUMN_LOOKUP}"), "Missing $P{COLUMN_LOOKUP} usage");
			assertTrue(jrxml.contains("str(") || subJrxml.contains("str("), "Missing str() resource bundle usage");
			assertTrue(subJrxml.contains("str(\"Sum\")"), "Missing Sum label in subreport summary");
			assertTrue(jrxml.contains("<subreport"), "Missing <subreport element");
			assertTrue(jrxml.contains("REPORT_RESOURCE_BUNDLE"), "Missing REPORT_RESOURCE_BUNDLE subreport param");
			assertTrue(jrxml.contains("<parameter name=\"AD_USER_ID\" class=\"java.lang.Integer\""),
					"Missing AD_USER_ID Integer parameter declaration");
			assertTrue(jrxml.contains("<parameter name=\"AD_ROLE_ID\" class=\"java.lang.Integer\""),
					"Missing AD_ROLE_ID Integer parameter declaration");
			assertTrue(jrxml.contains("<subreportParameter name=\"AD_USER_ID\">"),
					"Missing AD_USER_ID subreport forwarding");
			assertTrue(jrxml.contains("<subreportParameter name=\"AD_ROLE_ID\">"),
					"Missing AD_ROLE_ID subreport forwarding");
			assertTrue(subJrxml.contains("<parameter name=\"AD_USER_ID\" class=\"java.lang.Integer\""),
					"Missing AD_USER_ID parameter declaration in subreport");
			assertTrue(subJrxml.contains("<parameter name=\"AD_ROLE_ID\" class=\"java.lang.Integer\""),
					"Missing AD_ROLE_ID parameter declaration in subreport");

			File zipDir = createTrackedTempDir("pf_zip_");
			File zipFile = result.writeOutputFile(zipDir);
			assertTrue(zipFile.getName().endsWith(".zip"), "Expected zip archive output");
			assertTrue(zipFile.length() > 0);
			Set<String> entryNames = new HashSet<String>();
			try (ZipFile zf = new ZipFile(zipFile)) {
				zf.stream().map(ZipEntry::getName).forEach(entryNames::add);
			}
			assertTrue(entryNames.contains(result.getMainFileName()));
			for (String subName : result.getSubreportJrxmls().keySet()) {
				assertTrue(entryNames.contains(subName));
			}

			// Compile and execute end-to-end via ReportStarter against GardenWorld order
			File runDir = writeToTempDir(result, "pf_form_run_");
			File mainFile = new File(runDir, result.getMainFileName());
			process = setupJasperProcess(ctx, trxName, toFileUrl(mainFile));

			ProcessInfo pi = new ProcessInfo(process.getName(), process.getAD_Process_ID());
			pi.setClassName(ProcessUtil.JASPER_STARTER_CLASS);
			pi.setAD_User_ID(getAD_User_ID());
			pi.setAD_Client_ID(getAD_Client_ID());
			pi.setPrintPreview(false);
			pi.setIsBatch(true);
			pi.setRecord_ID(ORDER_ID_GARDENWORLD);

			ProcessUtil.startJavaProcess(ctx, pi, Trx.get(trxName, false), false);
			assertFalse(pi.isError(), "ReportStarter failed: " + pi.getSummary());
			assertNotNull(pi.getPDFReport(), "Expected PDF output from ReportStarter");
			assertTrue(pi.getPDFReport().length() > 0, "Generated PDF is empty");

			assertTrue(jrxml.contains("name=\"COPY_INFO\""), "Missing COPY_INFO parameter");
			assertTrue(jrxml.contains("REPORT_COUNT"), "Expected page break condition on REPORT_COUNT");
		} finally {
			rollback();
			deleteJasperProcess(ctx, process);
		}
	}

	@Test
	public void testInvoiceHeaderAddressAndDocumentNote() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MProcess process = null;
		try {
			MPrintFormat pf = MPrintFormat.get(ctx, PF_INVOICE_HEADER_GW, false);
			assertNotNull(pf, "GardenWorld Invoice Header (120) must exist");
			assertTrue(pf.isForm(), "Invoice Header should be a Form print format");

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			// DocumentTypeNote follows a full-width block field (PaymentTermNote) with IsNextLine=N;
			// after auto-wrap its width must be recalculated to full column width (540), not stale MIN_COL_WIDTH (30).
			assertTrue(jrxml.contains("width=\"540\" height=\"14\" isRemoveLineWhenBlank=\"true\""),
					"Expected full-width collapsible DocumentTypeNote/PaymentTermNote field in JRXML:\n" + jrxml);
			assertFalse(jrxml.contains("width=\"30\" height=\"14\""),
					"DocumentTypeNote must not collapse to 30pt stale width after auto-wrap");

			// Address stack (BPGreeting + Name / Name2 / BPContactGreeting + Title + ContactName / C_Location_ID)
			// must be coalesced into one block at x=20, y=100 so null greeting/contact lines leave no indent or blank gap.
			assertTrue(jrxml.contains("$F{BPGreeting}") && jrxml.contains("$F{Name}") && jrxml.contains("$F{Name2}")
					&& jrxml.contains("$F{C_Location_ID}") && jrxml.contains("\\n"),
					"Expected coalesced multi-line address block expression in JRXML");
			assertTrue(jrxml.contains("x=\"20\" y=\"100\"") && jrxml.contains("isRemoveLineWhenBlank=\"true\""),
					"Expected coalesced address block starting at x=20, y=100");
			assertFalse(jrxml.contains("x=\"55\" y=\"100\""),
					"Name must not be indented at static x=55 when BPGreeting is coalesced");

			File runDir = writeToTempDir(result, "pf_inv_run_");
			File mainFile = new File(runDir, result.getMainFileName());
			process = setupJasperProcess(ctx, trxName, toFileUrl(mainFile));

			ProcessInfo pi = new ProcessInfo(process.getName(), process.getAD_Process_ID());
			pi.setClassName(ProcessUtil.JASPER_STARTER_CLASS);
			pi.setAD_User_ID(getAD_User_ID());
			pi.setAD_Client_ID(getAD_Client_ID());
			pi.setPrintPreview(false);
			pi.setIsBatch(true);
			pi.setRecord_ID(INVOICE_ID_GARDENWORLD);

			ProcessUtil.startJavaProcess(ctx, pi, Trx.get(trxName, false), false);
			assertFalse(pi.isError(), "ReportStarter failed for Invoice Header: " + pi.getSummary());
			assertNotNull(pi.getPDFReport(), "Expected PDF output from ReportStarter");
			assertTrue(pi.getPDFReport().length() > 0, "Generated Invoice PDF is empty");
		} finally {
			rollback();
			deleteJasperProcess(ctx, process);
		}
	}

	@Test
	public void testShipmentHeaderBarcodePositionAndNullLineBarcodeSuppression() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MProcess process = null;
		try {
			MPrintFormat pf = MPrintFormat.get(ctx, PF_SHIPMENT_HEADER_GW, false);
			assertNotNull(pf, "GardenWorld Shipment Header (122) must exist");
			assertTrue(pf.isForm(), "Shipment Header should be a Form print format");

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();
			assertFalse(result.getSubreportJrxmls().isEmpty(), "Expected Shipment Line subreport");
			String subJrxml = result.getSubreportJrxmls().values().iterator().next();

			// 1. Header logo resource (images/header-logo.png) must be bundled and referenced via RESOURCE_DIR
			assertFalse(result.getResources().isEmpty(),
					"Expected Shipment Header logo resource (images/header-logo.png) to be bundled");
			assertTrue(jrxml.contains("$P{RESOURCE_DIR}") && jrxml.contains("<image "),
					"Expected bundled header logo image element in JRXML:\n" + jrxml);

			// 2. Sales Order / Customer No block must preserve tabs and configure 30pt tab stops
			assertTrue(jrxml.contains("tabStopWidth=\"30\""),
					"Default style must configure 30pt tab stops matching StringElement.getTabPos");
			assertTrue(jrxml.contains("Sales Order \\t:") && jrxml.contains("Customer No\\t:")
					&& jrxml.contains("Order Reference\\t:"),
					"Tab characters in PrintName must be preserved for colon alignment:\n" + jrxml);

			// 3. Document Type + Document No + Movement Date must coalesce into one inline title textField
			int docTypeIdx = jrxml.indexOf("$F{DocumentType}");
			assertTrue(docTypeIdx > 0, "Missing DocumentType in Shipment Header JRXML");
			String titleBlock = extractTextFieldBlock(jrxml, docTypeIdx);
			assertTrue(titleBlock.contains("$F{DocumentNo}") && titleBlock.contains("$F{MovementDate}"),
					"DocumentType, DocumentNo, and MovementDate should coalesce into one inline textField:\n" + titleBlock);

			// 4. Header must emit the NW7 DocumentNo barcode above block-aligned Description
			int bcStart = jrxml.indexOf("<componentElement");
			int bcEnd = jrxml.indexOf("</componentElement>", bcStart);
			assertTrue(bcStart > 0 && bcEnd > bcStart, "Missing NW7 DocumentNo barcode in Shipment Header JRXML:\n" + jrxml);
			String bcBlock = jrxml.substring(bcStart, bcEnd);
			assertTrue(bcBlock.contains("type=\"NW7\"") && bcBlock.contains("drawText=\"true\""),
					"Expected NW7 barcode with drawText=true:\n" + bcBlock);
			assertTrue(bcBlock.contains("$F{DocumentNo}") && bcBlock.contains("isRemoveLineWhenBlank=\"true\""),
					"Expected DocumentNo barcode with blank-line removal:\n" + bcBlock);
			assertTrue(bcBlock.contains("<printWhenExpression>") && bcBlock.contains("trim().isEmpty()"),
					"Expected non-blank guard on header barcode:\n" + bcBlock);

			// Description follows DocumentNo Barcode with IsNextLine=N and FieldAlignmentType=Block:
			// it must wrap below the barcode at x=0, y >= barcode height, not sit to its right at y=0.
			int descIdx = jrxml.indexOf("$F{Description}");
			assertTrue(descIdx > 0, "Missing Description field in Shipment Header JRXML");
			String descBlock = extractTextFieldBlock(jrxml, descIdx);
			assertTrue(descBlock.contains("x=\"0\"") && !descBlock.contains("y=\"0\""),
					"Block-aligned Description must wrap below the DocumentNo barcode at x=0:\n" + descBlock);

			// 5. Shipment Line subreport UPC barcode (EAN128) must suppress null/blank UPC values
			int subBcStart = subJrxml.indexOf("<componentElement");
			int subBcEnd = subJrxml.indexOf("</componentElement>", subBcStart);
			assertTrue(subBcStart > 0 && subBcEnd > subBcStart, "Missing UPC barcode in Shipment Line subreport");
			String subBcBlock = subJrxml.substring(subBcStart, subBcEnd);
			assertTrue(subBcBlock.contains("type=\"EAN128\"") && subBcBlock.contains("$F{UPC}"),
					"Expected EAN128 UPC barcode in subreport:\n" + subBcBlock);
			assertTrue(subBcBlock.contains("<printWhenExpression>") && subBcBlock.contains("trim().isEmpty()"),
					"Subreport UPC barcode must suppress null/blank UPC so no bogus (01) barcode prints:\n" + subBcBlock);
			assertTrue(subBcBlock.contains("isRemoveLineWhenBlank=\"true\""),
					"Subreport UPC barcode must collapse blank space when suppressed:\n" + subBcBlock);

			// 6. End-to-end fill against GardenWorld Shipment 600002 (M_InOut_ID=103, 1 page, null UPC on lines)
			File runDir = writeToTempDir(result, "pf_ship_run_");
			File mainFile = new File(runDir, result.getMainFileName());
			process = setupJasperProcess(ctx, trxName, toFileUrl(mainFile));

			ProcessInfo pi = new ProcessInfo(process.getName(), process.getAD_Process_ID());
			pi.setClassName(ProcessUtil.JASPER_STARTER_CLASS);
			pi.setAD_User_ID(getAD_User_ID());
			pi.setAD_Client_ID(getAD_Client_ID());
			pi.setPrintPreview(false);
			pi.setExport(true);
			pi.setExportFileExtension("JasperPrint");
			pi.setRecord_ID(SHIPMENT_ID_GARDENWORLD);

			ProcessUtil.startJavaProcess(ctx, pi, Trx.get(trxName, false), false);
			assertFalse(pi.isError(), "ReportStarter failed for Shipment Header: " + pi.getSummary());
			JasperPrint jp = (JasperPrint) pi.getInternalReportObject();
			assertNotNull(jp, "Expected filled JasperPrint for Shipment Header");
			assertEquals(1, jp.getPages().size(), "Expected single-page Delivery Note");

			JRPrintPage page = jp.getPages().get(0);
			int descY = -1;
			boolean foundCoalescedTitle = false;
			boolean foundPageNoText = false;
			boolean foundHeaderLogo = false;
			List<JRPrintImage> barcodeImages = new ArrayList<JRPrintImage>();
			for (JRPrintElement el : page.getElements()) {
				if (el instanceof JRPrintText) {
					String text = ((JRPrintText) el).getFullText();
					if (text != null) {
						if (text.contains("This is urgent!")) {
							descY = el.getY();
						}
						if (text.contains("Delivery Note") && text.contains("600002") && text.contains("- ")) {
							foundCoalescedTitle = true;
						}
						if (text.contains("Page 1")) {
							foundPageNoText = true;
						}
					}
				} else if (el instanceof JRPrintImage) {
					JRPrintImage img = (JRPrintImage) el;
					if (img.getRenderer() != null
							&& img.getRenderer().getClass().getName().contains("Barbecue")) {
						barcodeImages.add(img);
					} else if (img.getRenderer() != null && img.getY() < 80) {
						foundHeaderLogo = true;
					}
				}
			}
			assertTrue(foundHeaderLogo, "Expected header logo image to render at top of page");
			assertTrue(foundCoalescedTitle, "Expected Delivery Note, 600002, and date in one coalesced title element");
			assertFalse(foundPageNoText, "@*MultiPageInfo@ must not display 'Page 1 of 1' on a single-page report");
			assertTrue(descY > 0, "Expected 'This is urgent!' description text on page");
			assertEquals(1, barcodeImages.size(),
					"Expected exactly 1 barcode (DocumentNo 600002 in header; null UPC lines must be suppressed)");
			JRPrintImage headerBarcode = barcodeImages.get(0);
			assertTrue(headerBarcode.getY() < descY,
					"Header barcode (y=" + headerBarcode.getY() + ") must appear above Description (y=" + descY + ")");
			assertTrue(headerBarcode.getX() <= 40,
					"Header barcode must be left-aligned (x=" + headerBarcode.getX() + ")");
		} finally {
			rollback();
			deleteJasperProcess(ctx, process);
		}
	}

	@Test
	public void testConvertTabularPrintFormatWithGroupsAggregatesAndRun() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MProcess process = null;
		MPrintFormat pf = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test Tabular Order Report " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(false);
			pf.setIsTableBased(true);
			pf.setIsStandardHeaderFooter(true);
			pf.saveEx();

			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_C_BPartner_ID, 10, true, true, false, false, false, false, false, false, null);
			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_C_DocType_ID, 20, false, false, false, false, false, false, false, false, null);
			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_DocumentNo, 30, false, false, false, true, false, false, false, false, null);
			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_DateOrdered, 40, false, false, false, false, false, false, false, false, null);
			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_IsSOTrx, 50, false, false, false, false, false, false, false, false, null);
			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_TotalLines, 60, false, false, true, false, true, false, false, false, "#,##0.000");
			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_GrandTotal, 70, false, false, true, false, false, true, true, true, null);
			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);

			String jrxml = result.getMainJrxml();
			assertFalse(result.hasAdditionalFiles(), "Tabular format without subreports should be single jrxml");
			assertTrue(jrxml.contains("<group name=\"Group_C_BPartner_ID\""), "Missing group definition in:\n" + jrxml);
			assertTrue(jrxml.contains("isStartNewPage=\"true\""), "Missing page break on group");
			assertTrue(jrxml.contains("calculation=\"Sum\""), "Missing Sum variable");
			assertTrue(jrxml.contains("calculation=\"Average\""), "Missing Average variable");
			assertTrue(jrxml.contains("calculation=\"Count\""), "Missing Count variable");
			assertTrue(jrxml.contains("calculation=\"Lowest\""), "Missing Min/Lowest variable");
			assertTrue(jrxml.contains("calculation=\"Highest\""), "Missing Max/Highest variable");
			assertTrue(jrxml.contains("str(\"C_BPartner_ID\")"), "Missing str() label expression");
			assertTrue(jrxml.contains("$P{COLUMN_LOOKUP}.apply(\"C_Order.C_DocType_ID\""), "Missing COLUMN_LOOKUP on lookup");
			assertTrue(jrxml.contains("$P{COLUMN_LOOKUP}.apply(\"C_Order.IsSOTrx\""), "Missing COLUMN_LOOKUP on YesNo");
			assertTrue(jrxml.contains("pattern=\"#,##0.000\""), "Missing custom FormatPattern on TotalLines");
			assertTrue(jrxml.contains("pattern=\"#,##0.00\""), "Missing default numeric pattern on GrandTotal");
			assertTrue(jrxml.contains("pattern=\"yyyy-MM-dd\""), "Missing default date pattern on DateOrdered");
			assertFalse(jrxml.contains("$P{COLUMN_LOOKUP}.apply(\"C_Order.GrandTotal\""), "GrandTotal should use raw $F with pattern");
			assertFalse(jrxml.contains("$P{COLUMN_LOOKUP}.apply(\"C_Order.DateOrdered\""), "DateOrdered should use raw $F with pattern");

			// Write single jrxml and run via ReportStarter
			File runDir = writeToTempDir(result, "pf_tabular_run_");
			File mainFile = new File(runDir, result.getMainFileName());
			process = setupJasperProcess(ctx, trxName, toFileUrl(mainFile));

			ProcessInfo pi = new ProcessInfo(process.getName(), process.getAD_Process_ID());
			pi.setClassName(ProcessUtil.JASPER_STARTER_CLASS);
			pi.setAD_User_ID(getAD_User_ID());
			pi.setAD_Client_ID(getAD_Client_ID());
			pi.setPrintPreview(false);
			pi.setIsBatch(true);

			ProcessUtil.startJavaProcess(ctx, pi, Trx.get(trxName, false), false);
			assertFalse(pi.isError(), "ReportStarter failed: " + pi.getSummary());
			assertNotNull(pi.getPDFReport(), "Expected PDF output from ReportStarter");
			assertTrue(pi.getPDFReport().length() > 0, "Generated PDF is empty");
		} finally {
			rollback();
			deletePrintFormat(pf);
			deleteJasperProcess(ctx, process);
		}
	}

	@Test
	public void testSpecializedItemsBarcodesShapesImagesDisplayLogicAndScripts() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		MProcess process = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test Specialized Form " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(true);
			pf.setIsTableBased(false);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			// 1. Code128 Barcode
			MPrintFormatItem bc128 = newItem(pf, "DocNo Barcode", 10);
			bc128.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			bc128.setAD_Column_ID(orderTable.getColumn(MOrder.COLUMNNAME_DocumentNo).getAD_Column_ID());
			bc128.setBarcodeType(MPrintFormatItem.BARCODETYPE_Code128DynamicallySwitching);
			bc128.setIsPrintBarcodeText(true);
			bc128.setMaxWidth(150);
			bc128.setMaxHeight(40);
			bc128.saveEx();

			// 2. QRCode Barcode
			MPrintFormatItem qr = newItem(pf, "DocNo QR", 20);
			qr.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			qr.setAD_Column_ID(orderTable.getColumn(MOrder.COLUMNNAME_DocumentNo).getAD_Column_ID());
			qr.setBarcodeType(MPrintFormatItem.BARCODETYPE_QRCode);
			qr.setMaxWidth(60);
			qr.setMaxHeight(60);
			qr.saveEx();

			// 3. Shapes (Line, NormalRect, RoundRect, Oval)
			MPrintFormatItem line = newItem(pf, "HLine", 30);
			line.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Line);
			line.setMaxWidth(200);
			line.setMaxHeight(1);
			line.saveEx();

			MPrintFormatItem rrect = newItem(pf, "RoundBox", 40);
			rrect.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Rectangle);
			rrect.setShapeType(MPrintFormatItem.SHAPETYPE_RoundRectangle);
			rrect.setArcDiameter(10);
			rrect.setIsFilledRectangle(true);
			rrect.setMaxWidth(100);
			rrect.setMaxHeight(20);
			rrect.saveEx();

			MPrintFormatItem oval = newItem(pf, "Oval", 50);
			oval.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Rectangle);
			oval.setShapeType(MPrintFormatItem.SHAPETYPE_Oval);
			oval.setMaxWidth(40);
			oval.setMaxHeight(20);
			oval.saveEx();

			// 4. Attached image
			MPrintFormatItem attImg = newItem(pf, "LogoAtt", 60);
			attImg.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Image);
			attImg.setImageIsAttached(true);
			attImg.setMaxWidth(40);
			attImg.setMaxHeight(40);
			attImg.saveEx();
			try (MAttachment att = new MAttachment(ctx, MPrintFormatItem.Table_ID, attImg.get_ID(), attImg.get_UUID(), trxName)) {
				att.addEntry("logo.png", MINIMAL_PNG);
				att.saveEx();
			}
			// 5. Text with custom PrintName and DisplayLogic
			MPrintFormatItem txt = newItem(pf, "CustomText", 70);
			txt.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			txt.setIsCentrallyMaintained(false);
			txt.setPrintName("Sales Only Label");
			txt.setDisplayLogic("@IsSOTrx@='Y'");
			txt.setMaxWidth(120);
			txt.saveEx();

			// 6. @SQL= script item
			MPrintFormatItem sqlScript = newItem(pf, "SqlCalc", 80);
			sqlScript.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Script);
			sqlScript.setScript("@SQL=1+1");
			sqlScript.setMaxWidth(80);
			sqlScript.saveEx();

			// 7. Non-SQL BeanShell script (should be skipped without error)
			MPrintFormatItem bshScript = newItem(pf, "BshCalc", 85);
			bshScript.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Script);
			bshScript.setScript("result = \"ignore\";");
			bshScript.setMaxWidth(80);
			bshScript.saveEx();

			// 8. Circular subreport reference (must not infinite-loop)
			MPrintFormatItem selfSub = newItem(pf, "SelfSub", 90);
			selfSub.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_PrintFormat);
			selfSub.setAD_Column_ID(orderTable.getColumn(MOrder.COLUMNNAME_C_Order_ID).getAD_Column_ID());
			selfSub.setAD_PrintFormatChild_ID(pf.getAD_PrintFormat_ID());
			selfSub.saveEx();

			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			assertTrue(jrxml.contains("jr:barbecue"), "Missing Barbecue component");
			assertTrue(jrxml.contains("jr:QRCode"), "Missing QRCode component");
			assertTrue(jrxml.contains("<line>"), "Missing line element");
			assertTrue(jrxml.contains("radius=\"5\""), "Missing rounded rectangle radius");
			assertTrue(jrxml.contains("<ellipse>"), "Missing ellipse element");
			assertTrue(jrxml.contains("<image "), "Missing image element");
			assertTrue(result.hasAdditionalFiles(), "Expected attached PNG in resources");
			assertEquals(1, result.getResources().size(), "Expected 1 bundled image resource");
			assertTrue(jrxml.contains("<printWhenExpression>"), "Missing DisplayLogic printWhenExpression");
			assertTrue(jrxml.contains("(1+1) AS script_"), "Missing @SQL= script column");
			assertTrue(jrxml.contains("Sales Only Label"), "Missing custom PrintName literal");

			// Compile & fill end-to-end via ReportStarter returning JasperPrint
			// (avoids JRPdfExporter's Batik SVG sniffer dependency missing in Tycho surefire)
			File runDir = writeToTempDir(result, "pf_spec_run_");
			File mainFile = new File(runDir, result.getMainFileName());
			process = setupJasperProcess(ctx, trxName, toFileUrl(mainFile));

			ProcessInfo pi = new ProcessInfo(process.getName(), process.getAD_Process_ID());
			pi.setClassName(ProcessUtil.JASPER_STARTER_CLASS);
			pi.setAD_User_ID(getAD_User_ID());
			pi.setAD_Client_ID(getAD_Client_ID());
			pi.setPrintPreview(false);
			pi.setExport(true);
			pi.setExportFileExtension("JasperPrint");
			pi.setRecord_ID(ORDER_ID_GARDENWORLD);

			ProcessUtil.startJavaProcess(ctx, pi, Trx.get(trxName, false), false);
			assertFalse(pi.isError(), "ReportStarter failed to compile/fill specialized form: " + pi.getSummary());
			assertNotNull(pi.getInternalReportObject(), "Expected filled JasperPrint object");
		} finally {
			rollback();
			deletePrintFormat(pf);
			deleteJasperProcess(ctx, process);
		}
	}

	@Test
	public void testProcessExecutionByRecordIdAndParameter() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		Trx trx = Trx.get(trxName, false);
		MPrintFormat simplePf = null;
		try {
			// 1. Toolbar flow: via Record_ID (Order_Header with Order_LineTax subreport)
			ProcessInfo piToolbar = new ProcessInfo("Create Jasper", 0);
			piToolbar.setClassName(PrintFormatJasperProcess.class.getName());
			piToolbar.setRecord_ID(PF_ORDER_HEADER_TEMPLATE);
			ProcessUtil.startJavaProcess(ctx, piToolbar, trx, false);
			assertFalse(piToolbar.isError(), piToolbar.getSummary());
			assertNotNull(piToolbar.getExportFile());
			tempDirs.add(piToolbar.getExportFile().getParentFile());
			assertTrue(piToolbar.getExportFile().length() > 0);
			assertTrue(piToolbar.getExportFile().getName().endsWith(".zip"));
			assertCompiledZipContainsValidJasperFiles(piToolbar.getExportFile(), 2);

			// 2. Menu flow: via AD_PrintFormat_ID parameter
			ProcessInfo piMenu = new ProcessInfo("Create Jasper", 0);
			piMenu.setClassName(PrintFormatJasperProcess.class.getName());
			piMenu.setParameter(new ProcessInfoParameter[] {
					new ProcessInfoParameter(MPrintFormat.COLUMNNAME_AD_PrintFormat_ID,
							Integer.valueOf(PF_ORDER_HEADER_TEMPLATE), null, null, null)
			});
			ProcessUtil.startJavaProcess(ctx, piMenu, trx, false);
			assertFalse(piMenu.isError(), piMenu.getSummary());
			assertNotNull(piMenu.getExportFile());
			tempDirs.add(piMenu.getExportFile().getParentFile());
			assertTrue(piMenu.getExportFile().length() > 0);
			assertTrue(piMenu.getExportFile().getName().endsWith(".zip"));
			assertCompiledZipContainsValidJasperFiles(piMenu.getExportFile(), 2);

			// 3. Single tabular report without subreports: process still outputs .zip with both .jrxml and .jasper
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			simplePf = new MPrintFormat(ctx, 0, trxName);
			simplePf.setName("Simple Tabular Jasper Test " + System.nanoTime());
			simplePf.setAD_Table_ID(orderTable.getAD_Table_ID());
			simplePf.setAD_PrintPaper_ID(100);
			simplePf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			simplePf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			simplePf.setIsForm(false);
			simplePf.setIsTableBased(true);
			simplePf.setIsStandardHeaderFooter(false);
			simplePf.saveEx();
			addColumnItem(simplePf, orderTable, MOrder.COLUMNNAME_DocumentNo, 10,
					false, false, false, false, false, false, false, false, null);
			simplePf.reloadItems();

			ProcessInfo piSimple = new ProcessInfo("Create Jasper", 0);
			piSimple.setClassName(PrintFormatJasperProcess.class.getName());
			piSimple.setRecord_ID(simplePf.getAD_PrintFormat_ID());
			ProcessUtil.startJavaProcess(ctx, piSimple, trx, false);
			assertFalse(piSimple.isError(), piSimple.getSummary());
			assertNotNull(piSimple.getExportFile());
			tempDirs.add(piSimple.getExportFile().getParentFile());
			assertTrue(piSimple.getExportFile().length() > 0);
			assertTrue(piSimple.getExportFile().getName().endsWith(".zip"));
			assertCompiledZipContainsValidJasperFiles(piSimple.getExportFile(), 1);
		} finally {
			rollback();
			deletePrintFormat(simplePf);
		}
	}

	private void assertCompiledZipContainsValidJasperFiles(File zipFile, int expectedJrxmlCount) throws Exception {
		Set<String> entryNames = new HashSet<String>();
		try (ZipFile zf = new ZipFile(zipFile)) {
			zf.stream().map(ZipEntry::getName).forEach(entryNames::add);
			List<String> jrxmlEntries = new ArrayList<String>();
			for (String name : entryNames) {
				if (name.endsWith(".jrxml")) {
					jrxmlEntries.add(name);
				}
			}
			assertEquals(expectedJrxmlCount, jrxmlEntries.size(),
					"Unexpected .jrxml count in archive: " + entryNames);
			for (String jrxmlName : jrxmlEntries) {
				String jasperName = jrxmlName.substring(0, jrxmlName.length() - ".jrxml".length()) + ".jasper";
				assertTrue(entryNames.contains(jasperName),
						"Missing compiled " + jasperName + " in archive: " + entryNames);
				ZipEntry jasperEntry = zf.getEntry(jasperName);
				assertNotNull(jasperEntry);
				try (InputStream is = zf.getInputStream(jasperEntry)) {
					JasperReport compiled = (JasperReport) JRLoader.loadObject(is);
					assertNotNull(compiled, "Failed to load compiled JasperReport: " + jasperName);
					assertNotNull(compiled.getName());
				}
			}
		}
	}

	@Test
	public void testTabularBarcodeAndImageDisplayLogic() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test Tabular Barcode Image DisplayLogic " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(false);
			pf.setIsTableBased(true);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_IsSOTrx, 10, false, false, false, false, false, false, false, false, null);

			MPrintFormatItem bc = newItem(pf, "DocNo Barcode", 20);
			bc.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			bc.setAD_Column_ID(orderTable.getColumn(MOrder.COLUMNNAME_DocumentNo).getAD_Column_ID());
			bc.setBarcodeType(MPrintFormatItem.BARCODETYPE_Code128DynamicallySwitching);
			bc.setDisplayLogic("@IsSOTrx@='Y'");
			bc.setMaxWidth(120);
			bc.setMaxHeight(30);
			bc.saveEx();

			MPrintFormatItem img = newItem(pf, "LogoAtt", 30);
			img.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Image);
			img.setImageIsAttached(true);
			img.setDisplayLogic("@IsSOTrx@='Y'");
			img.setMaxWidth(40);
			img.setMaxHeight(30);
			img.saveEx();
			try (MAttachment att = new MAttachment(ctx, MPrintFormatItem.Table_ID, img.get_ID(), img.get_UUID(), trxName)) {
				att.addEntry("logo.png", MINIMAL_PNG);
				att.saveEx();
			}

			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			int compStart = jrxml.indexOf("<componentElement");
			int compEnd = jrxml.indexOf("</componentElement>", compStart);
			assertTrue(compStart > 0 && compEnd > compStart, "Missing tabular barcode componentElement");
			String compBlock = jrxml.substring(compStart, compEnd);
			assertTrue(compBlock.contains("<printWhenExpression>") && compBlock.contains("$F{IsSOTrx}"),
					"Tabular barcode element must apply DisplayLogic printWhenExpression:\n" + compBlock);

			int imgStart = jrxml.indexOf("<image");
			int imgEnd = jrxml.indexOf("</image>", imgStart);
			assertTrue(imgStart > 0 && imgEnd > imgStart, "Missing tabular image element");
			String imgBlock = jrxml.substring(imgStart, imgEnd);
			assertTrue(imgBlock.contains("<printWhenExpression>") && imgBlock.contains("$F{IsSOTrx}"),
					"Tabular image element must apply DisplayLogic printWhenExpression:\n" + imgBlock);
		} finally {
			rollback();
			deletePrintFormat(pf);
		}
	}

	@Test
	public void testFormCoalescingRequiresMatchingDisplayLogic() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test Form Coalesce DisplayLogic " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(true);
			pf.setIsTableBased(false);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			// Conditional anchor followed by unconditional follower: must NOT coalesce
			MPrintFormatItem condAnchor = newItem(pf, "DocNoCond", 10);
			condAnchor.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			condAnchor.setAD_Column_ID(orderTable.getColumn(MOrder.COLUMNNAME_DocumentNo).getAD_Column_ID());
			condAnchor.setIsCentrallyMaintained(false);
			condAnchor.setPrintName(null);
			condAnchor.setDisplayLogic("@IsSOTrx@='Y'");
			condAnchor.setIsNextLine(true);
			condAnchor.setXPosition(20);
			condAnchor.setYPosition(20);
			condAnchor.saveEx();

			MPrintFormatItem uncondFollower = newItem(pf, "PORefUncond", 20);
			uncondFollower.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			uncondFollower.setAD_Column_ID(orderTable.getColumn(MOrder.COLUMNNAME_POReference).getAD_Column_ID());
			uncondFollower.setIsCentrallyMaintained(false);
			uncondFollower.setPrintName(null);
			uncondFollower.setIsNextLine(false);
			uncondFollower.saveEx();

			// Two fields with identical DisplayLogic: SHOULD coalesce
			MPrintFormatItem sameAnchor = newItem(pf, "DescCond1", 30);
			sameAnchor.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			sameAnchor.setAD_Column_ID(orderTable.getColumn(MOrder.COLUMNNAME_Description).getAD_Column_ID());
			sameAnchor.setIsCentrallyMaintained(false);
			sameAnchor.setPrintName(null);
			sameAnchor.setDisplayLogic("@IsSOTrx@='Y'");
			sameAnchor.setIsNextLine(true);
			sameAnchor.saveEx();

			MPrintFormatItem sameFollower = newItem(pf, "DocStatusCond2", 40);
			sameFollower.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			sameFollower.setAD_Column_ID(orderTable.getColumn(MOrder.COLUMNNAME_DocStatus).getAD_Column_ID());
			sameFollower.setIsCentrallyMaintained(false);
			sameFollower.setPrintName(null);
			sameFollower.setDisplayLogic("@IsSOTrx@='Y'");
			sameFollower.setIsNextLine(false);
			sameFollower.saveEx();

			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			// POReference must be in its own textField without DocumentNo and without printWhenExpression
			int poIdx = jrxml.indexOf("$F{POReference}");
			assertTrue(poIdx > 0, "Missing POReference field in JRXML");
			String poBlock = extractTextFieldBlock(jrxml, poIdx);
			assertFalse(poBlock.contains("$F{DocumentNo}"),
					"Unconditional follower must not coalesce into conditional anchor:\n" + poBlock);
			assertFalse(poBlock.contains("<printWhenExpression>"),
					"Unconditional follower must not inherit anchor DisplayLogic:\n" + poBlock);

			// Description + DocStatus share identical DisplayLogic and should coalesce into one textField
			int descIdx = jrxml.indexOf("$F{Description}");
			assertTrue(descIdx > 0, "Missing Description field in JRXML");
			String descBlock = extractTextFieldBlock(jrxml, descIdx);
			assertTrue(descBlock.contains("$F{DocStatus}") && descBlock.contains("<printWhenExpression>"),
					"Fields with identical DisplayLogic should coalesce and retain printWhenExpression:\n" + descBlock);
		} finally {
			rollback();
			deletePrintFormat(pf);
		}
	}

	@Test
	public void testPageAndPageCountEvaluationTime() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test PageCount EvalTime " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(true);
			pf.setIsTableBased(false);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			// Include DocumentNo field so @DocumentNo@ resolves in tokenized text labels
			MPrintFormatItem docNoField = newItem(pf, "DocumentNoField", 5);
			docNoField.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			docNoField.setAD_Column_ID(orderTable.getColumn("DocumentNo").getAD_Column_ID());
			docNoField.setIsCentrallyMaintained(false);
			docNoField.setPrintName("");
			docNoField.setMaxWidth(100);
			docNoField.setIsNextLine(true);
			docNoField.saveEx();

			// Combined "@*Page@ of @*PageCount@" must split into NOW + Report textFields
			MPrintFormatItem combined = newItem(pf, "PageOfPages", 10);
			combined.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			combined.setIsCentrallyMaintained(false);
			combined.setPrintName("@*Page@ of @*PageCount@");
			combined.setMaxWidth(120);
			combined.setIsNextLine(true);
			combined.saveEx();

			// Standalone "@*PageCount@" must use Report evaluationTime directly
			MPrintFormatItem totalOnly = newItem(pf, "TotalPages", 20);
			totalOnly.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			totalOnly.setIsCentrallyMaintained(false);
			totalOnly.setPrintName("Total: @*PageCount@");
			totalOnly.setMaxWidth(100);
			totalOnly.setIsNextLine(true);
			totalOnly.saveEx();

			// Immediate tokens on BOTH sides of @*PageCount@ must split into 3 segments:
			// NOW ("Page @*Page@ of ") + Report ("@*PageCount@") + NOW (" - @DocumentNo@")
			MPrintFormatItem bothSides = newItem(pf, "PageOfPagesDocNo", 30);
			bothSides.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			bothSides.setIsCentrallyMaintained(false);
			bothSides.setPrintName("Page @*Page@ of @*PageCount@ - @DocumentNo@");
			bothSides.setMaxWidth(220);
			bothSides.setIsNextLine(true);
			bothSides.saveEx();

			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			// First textField: immediate evaluation for "@*Page@ of "
			int ofIdx = jrxml.indexOf("\" of \"");
			assertTrue(ofIdx > 0, "Missing split current-page expression in JRXML:\n" + jrxml);
			String ofBlock = extractTextFieldBlock(jrxml, ofIdx);
			assertFalse(ofBlock.contains("evaluationTime=\"Report\""),
					"Current-page portion must use immediate evaluation:\n" + ofBlock);

			// Companion textField right after it: Report evaluation for "@*PageCount@"
			int ofEnd = jrxml.indexOf("</textField>", ofIdx);
			int nextTfStart = jrxml.indexOf("<textField", ofEnd);
			int nextTfEnd = jrxml.indexOf("</textField>", nextTfStart);
			assertTrue(nextTfStart > 0 && nextTfEnd > nextTfStart, "Missing companion report-time textField");
			String companionBlock = jrxml.substring(nextTfStart, nextTfEnd);
			assertTrue(companionBlock.contains("evaluationTime=\"Report\"") && companionBlock.contains("$V{PAGE_NUMBER}"),
					"Total-page companion must use evaluationTime=\"Report\":\n" + companionBlock);

			// Standalone "Total: @*PageCount@": single textField with Report evaluation
			int totalIdx = jrxml.indexOf("\"Total: \"");
			assertTrue(totalIdx > 0, "Missing standalone PageCount textField in JRXML:\n" + jrxml);
			String totalBlock = extractTextFieldBlock(jrxml, totalIdx);
			assertTrue(totalBlock.contains("evaluationTime=\"Report\"") && totalBlock.contains("$V{PAGE_NUMBER}"),
					"Standalone @*PageCount@ textField must use evaluationTime=\"Report\":\n" + totalBlock);

			// Both sides: "Page @*Page@ of @*PageCount@ - @DocumentNo@" -> 3 textFields (NOW, Report, NOW)
			int pagePrefixIdx = jrxml.indexOf("\"Page \"");
			assertTrue(pagePrefixIdx > 0, "Missing 3-segment leading NOW textField in JRXML:\n" + jrxml);
			String seg1Block = extractTextFieldBlock(jrxml, pagePrefixIdx);
			assertFalse(seg1Block.contains("evaluationTime=\"Report\""),
					"Leading @*Page@ segment must use immediate evaluation:\n" + seg1Block);
			assertTrue(seg1Block.contains("$V{PAGE_NUMBER}") && seg1Block.contains("\" of \""),
					"Leading segment must contain @*Page@ and ' of ':\n" + seg1Block);

			int seg1End = jrxml.indexOf("</textField>", pagePrefixIdx);
			int seg2Start = jrxml.indexOf("<textField", seg1End);
			int seg2End = jrxml.indexOf("</textField>", seg2Start);
			assertTrue(seg2Start > 0 && seg2End > seg2Start, "Missing middle report-time @*PageCount@ textField");
			String seg2Block = jrxml.substring(seg2Start, seg2End);
			assertTrue(seg2Block.contains("evaluationTime=\"Report\"") && seg2Block.contains("$V{PAGE_NUMBER}"),
					"Middle @*PageCount@ segment must use evaluationTime=\"Report\":\n" + seg2Block);
			assertFalse(seg2Block.contains("\"Page \""),
					"Middle @*PageCount@ segment must not absorb leading @*Page@:\n" + seg2Block);

			int seg3Start = jrxml.indexOf("<textField", seg2End);
			int seg3End = jrxml.indexOf("</textField>", seg3Start);
			assertTrue(seg3Start > 0 && seg3End > seg3Start, "Missing trailing immediate @DocumentNo@ textField");
			String seg3Block = jrxml.substring(seg3Start, seg3End);
			assertFalse(seg3Block.contains("evaluationTime=\"Report\""),
					"Trailing @DocumentNo@ segment must use immediate evaluation:\n" + seg3Block);
			assertTrue(seg3Block.contains("$F{DocumentNo}"),
					"Trailing segment must render @DocumentNo@:\n" + seg3Block);
		} finally {
			rollback();
			deletePrintFormat(pf);
		}
	}

	private String extractTextFieldBlock(String jrxml, String marker) {
		int innerIdx = jrxml.indexOf(marker);
		assertTrue(innerIdx >= 0, "Missing expected marker '" + marker + "' in JRXML:\n" + jrxml);
		return extractTextFieldBlock(jrxml, innerIdx);
	}

	private String extractTextFieldBlock(String jrxml, int innerIdx) {
		int spaceStart = jrxml.lastIndexOf("<textField ", innerIdx);
		int closeStart = jrxml.lastIndexOf("<textField>", innerIdx);
		int tfStart = Math.max(spaceStart, closeStart);
		int tfEnd = jrxml.indexOf("</textField>", innerIdx);
		assertTrue(tfStart >= 0 && tfEnd > tfStart, "Unable to locate enclosing <textField> element");
		return jrxml.substring(tfStart, tfEnd);
	}

	@Test
	public void testReportViewFunctionColumnExpansion() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);

			MReportView rv = new MReportView(ctx, 0, trxName);
			rv.setName("Test RV FunctionColumn " + System.nanoTime());
			rv.setAD_Table_ID(orderTable.getAD_Table_ID());
			rv.saveEx();

			// Non-group function override: UPPER(@) with IsGroupFunction=N
			X_AD_ReportView_Col rvDocNo = new X_AD_ReportView_Col(ctx, 0, trxName);
			rvDocNo.setAD_ReportView_ID(rv.getAD_ReportView_ID());
			rvDocNo.setAD_Column_ID(orderTable.getColumn(MOrder.COLUMNNAME_DocumentNo).getAD_Column_ID());
			rvDocNo.setFunctionColumn("UPPER(@)");
			rvDocNo.setIsGroupFunction(false);
			rvDocNo.saveEx();

			// Group function override: SUM(@) with IsGroupFunction=Y
			X_AD_ReportView_Col rvTotal = new X_AD_ReportView_Col(ctx, 0, trxName);
			rvTotal.setAD_ReportView_ID(rv.getAD_ReportView_ID());
			rvTotal.setAD_Column_ID(orderTable.getColumn(MOrder.COLUMNNAME_GrandTotal).getAD_Column_ID());
			rvTotal.setFunctionColumn("SUM(@)");
			rvTotal.setIsGroupFunction(true);
			rvTotal.saveEx();

			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test RV PF " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_ReportView_ID(rv.getAD_ReportView_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(false);
			pf.setIsTableBased(true);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_DocumentNo, 10, false, false, false, false, false, false, false, false, null);
			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_GrandTotal, 20, false, false, false, false, false, false, false, false, null);
			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			assertTrue(jrxml.contains("FROM C_Order\n"),
					"FROM clause must retain C_Order without hiding it behind an alias:\n" + jrxml);
			assertTrue(jrxml.contains("SUM(C_Order.GrandTotal) AS GrandTotal"),
					"Group FunctionColumn @ placeholder must expand to C_Order.GrandTotal:\n" + jrxml);
			assertTrue(jrxml.contains("UPPER(C_Order.DocumentNo) AS DocumentNo"),
					"Non-group FunctionColumn override must expand @ to C_Order.DocumentNo:\n" + jrxml);
			assertFalse(jrxml.contains("SUM(@)") || jrxml.contains("UPPER(@)"),
					"Unexpanded @ placeholder must not appear in SQL:\n" + jrxml);
			assertTrue(jrxml.contains("GROUP BY UPPER(C_Order.DocumentNo)"),
					"Non-group FunctionColumn expression must appear in GROUP BY:\n" + jrxml);
		} finally {
			rollback();
			deletePrintFormat(pf);
		}
	}

	@Test
	public void testFieldToFieldDisplayLogicComparison() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test FieldToField DisplayLogic " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(true);
			pf.setIsTableBased(false);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			MPrintFormatItem eqItem = newItem(pf, "SameBPartner", 10);
			eqItem.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			eqItem.setIsCentrallyMaintained(false);
			eqItem.setPrintName("Same BP");
			eqItem.setDisplayLogic("@C_BPartner_ID@=@Bill_BPartner_ID@");
			eqItem.setMaxWidth(100);
			eqItem.saveEx();

			MPrintFormatItem neqItem = newItem(pf, "DiffBPartner", 20);
			neqItem.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			neqItem.setIsCentrallyMaintained(false);
			neqItem.setPrintName("Different BP");
			neqItem.setDisplayLogic("@C_BPartner_ID@!=@Bill_BPartner_ID@");
			neqItem.setMaxWidth(100);
			neqItem.saveEx();

			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			String expectedEq = "($F{Bill_BPartner_ID} != null ? String.valueOf($F{Bill_BPartner_ID}) : \"\").equals(($F{C_BPartner_ID} != null ? String.valueOf($F{C_BPartner_ID}) : \"\"))";
			assertTrue(jrxml.contains("Boolean.valueOf(" + expectedEq + ")"),
					"Field-to-field = comparison must normalize both operands null-safely:\n" + jrxml);
			assertTrue(jrxml.contains("Boolean.valueOf(!" + expectedEq + ")"),
					"Field-to-field != comparison must normalize both operands null-safely:\n" + jrxml);
		} finally {
			rollback();
			deletePrintFormat(pf);
		}
	}

	@Test
	public void testUnquotedAndBangOperatorDisplayLogic() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test Unquoted Bang DisplayLogic " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(true);
			pf.setIsTableBased(false);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			MPrintFormatItem unquotedEq = newItem(pf, "UnquotedEq", 10);
			unquotedEq.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			unquotedEq.setIsCentrallyMaintained(false);
			unquotedEq.setPrintName("Sales Only");
			unquotedEq.setDisplayLogic("@IsSOTrx@=Y");
			unquotedEq.setMaxWidth(100);
			unquotedEq.saveEx();

			MPrintFormatItem bangNotEq = newItem(pf, "BangNotEq", 20);
			bangNotEq.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			bangNotEq.setIsCentrallyMaintained(false);
			bangNotEq.setPrintName("Not Processed");
			bangNotEq.setDisplayLogic("@Processed@!Y");
			bangNotEq.setMaxWidth(100);
			bangNotEq.saveEx();

			MPrintFormatItem numBang = newItem(pf, "NumBang", 30);
			numBang.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			numBang.setIsCentrallyMaintained(false);
			numBang.setPrintName("NonZero Total");
			numBang.setDisplayLogic("@GrandTotal@!0");
			numBang.setMaxWidth(100);
			numBang.saveEx();

			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			assertTrue(jrxml.contains("Boolean.valueOf(\"Y\".equals(($F{IsSOTrx} != null ? String.valueOf($F{IsSOTrx}) : \"\")))"),
					"Unquoted @IsSOTrx@=Y must produce printWhenExpression:\n" + jrxml);
			assertTrue(jrxml.contains("Boolean.valueOf(!\"Y\".equals(($F{Processed} != null ? String.valueOf($F{Processed}) : \"\")))"),
					"Bare ! operator @Processed@!Y must produce negated printWhenExpression:\n" + jrxml);
			assertTrue(jrxml.contains("!= 0"),
					"Numeric @GrandTotal@!0 must map ! to !=:\n" + jrxml);
		} finally {
			rollback();
			deletePrintFormat(pf);
		}
	}

	@Test
	public void testRepeatedTabularColumnsReuseGroupsAndAggregateVariables() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test Repeated Tabular Columns " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(false);
			pf.setIsTableBased(true);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			// Two items on C_BPartner_ID with IsGroupBy=Y (second sets IsPageBreak=Y)
			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_C_BPartner_ID, 10, true, false, false, false, false, false, false, false, null);
			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_C_BPartner_ID, 20, true, true, false, false, false, false, false, false, null);
			// Two items on GrandTotal both with Sum and RunningTotal enabled
			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_GrandTotal, 30, false, false, true, false, false, false, false, true, null);
			addColumnItem(pf, orderTable, MOrder.COLUMNNAME_GrandTotal, 40, false, false, true, false, false, false, false, true, null);
			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			// Only one group declaration, preserving startNewPage from second item
			int firstGroup = jrxml.indexOf("<group name=\"Group_C_BPartner_ID\"");
			assertTrue(firstGroup > 0, "Missing Group_C_BPartner_ID:\n" + jrxml);
			assertEquals(-1, jrxml.indexOf("<group name=\"Group_C_BPartner_ID\"", firstGroup + 1),
					"Duplicate group declaration should not be emitted");
			assertTrue(jrxml.contains("isStartNewPage=\"true\""), "Expected startNewPage preserved on reused group");

			// Only one declaration each for GrandTotal_Sum and GrandTotal_RunningTotal
			int firstSumVar = jrxml.indexOf("<variable name=\"GrandTotal_Sum\"");
			assertTrue(firstSumVar > 0, "Missing GrandTotal_Sum variable");
			assertEquals(-1, jrxml.indexOf("<variable name=\"GrandTotal_Sum\"", firstSumVar + 1),
					"Duplicate GrandTotal_Sum variable should not be emitted");

			int firstRtVar = jrxml.indexOf("<variable name=\"GrandTotal_RunningTotal\"");
			assertTrue(firstRtVar > 0, "Missing GrandTotal_RunningTotal variable");
			assertEquals(-1, jrxml.indexOf("<variable name=\"GrandTotal_RunningTotal\"", firstRtVar + 1),
					"Duplicate GrandTotal_RunningTotal variable should not be emitted");
		} finally {
			rollback();
			deletePrintFormat(pf);
		}
	}

	@Test
	public void testTranslationViewResolvedForParentAndChildSubreport() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		try {
			MPrintFormat orderHeader = new MPrintFormat(ctx, PF_ORDER_HEADER_TEMPLATE, trxName);
			assertTrue(orderHeader.get_ID() > 0, "Order_Header template print format not found");
			Language nonBaseLang = Language.getLanguage("es_MX");
			orderHeader.setTranslationLanguage(nonBaseLang);
			assertTrue(orderHeader.isTranslationView(), "Translation view must be enabled for non-base language");

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, orderHeader, trxName);

			String mainJrxml = result.getMainJrxml();
			assertTrue(mainJrxml.contains("FROM C_Order_Header_vt\n"),
					"Parent query must switch to C_Order_Header_vt:\n" + mainJrxml);
			assertTrue(mainJrxml.contains("C_Order_Header_vt.AD_Language = $P{CURRENT_LANG}"),
					"Parent query must filter by AD_Language = $P{CURRENT_LANG}:\n" + mainJrxml);

			assertFalse(result.getSubreportJrxmls().isEmpty(), "Expected Order_LineTax child subreport");
			String subJrxml = result.getSubreportJrxmls().values().iterator().next();
			assertTrue(subJrxml.contains("FROM C_Order_LineTax_vt\n"),
					"Child subreport query must switch to C_Order_LineTax_vt:\n" + subJrxml);
			assertTrue(subJrxml.contains("C_Order_LineTax_vt.AD_Language = $P{CURRENT_LANG}"),
					"Child subreport query must filter by AD_Language = $P{CURRENT_LANG}:\n" + subJrxml);
		} finally {
			rollback();
		}
	}

	@Test
	public void testAffixedDateAndAmountUseReportLocale() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test Affixed Locale " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(true);
			pf.setIsTableBased(false);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			MPrintFormatItem dateItem = newItem(pf, "DateLabel", 10);
			dateItem.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			dateItem.setAD_Column_ID(orderTable.getColumn(MOrder.COLUMNNAME_DateOrdered).getAD_Column_ID());
			dateItem.setIsCentrallyMaintained(false);
			dateItem.setPrintName("Date:");
			dateItem.setFormatPattern("dd MMM yyyy");
			dateItem.saveEx();

			MPrintFormatItem amtItem = newItem(pf, "TotalLabel", 20);
			amtItem.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			amtItem.setAD_Column_ID(orderTable.getColumn(MOrder.COLUMNNAME_GrandTotal).getAD_Column_ID());
			amtItem.setIsCentrallyMaintained(false);
			amtItem.setPrintName("Total:");
			amtItem.setFormatPattern("#,##0.00");
			amtItem.saveEx();

			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			assertTrue(jrxml.contains("new java.text.SimpleDateFormat(\"dd MMM yyyy\", ($P{REPORT_LOCALE} != null ? $P{REPORT_LOCALE} : java.util.Locale.getDefault()))"),
					"Affixed date formatting must use $P{REPORT_LOCALE}:\n" + jrxml);
			assertTrue(jrxml.contains("new java.text.DecimalFormat(\"#,##0.00\", new java.text.DecimalFormatSymbols($P{REPORT_LOCALE} != null ? $P{REPORT_LOCALE} : java.util.Locale.getDefault()))"),
					"Affixed numeric formatting must use DecimalFormatSymbols with $P{REPORT_LOCALE}:\n" + jrxml);
		} finally {
			rollback();
			deletePrintFormat(pf);
		}
	}

	@Test
	public void testTypedDisplayLogicNumericAndStringOperands() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test Typed DisplayLogic " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(true);
			pf.setIsTableBased(false);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			// List (String) field compared to numeric literal: must compare as String, not instanceof Number
			MPrintFormatItem listNum = newItem(pf, "ListNumEq", 10);
			listNum.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			listNum.setIsCentrallyMaintained(false);
			listNum.setPrintName("Delivery 1");
			listNum.setDisplayLogic("@DeliveryViaRule@=1");
			listNum.setMaxWidth(100);
			listNum.saveEx();

			// Numeric field compared to right-hand page operand: must not emit .intValue() instanceof Number
			MPrintFormatItem rightPage = newItem(pf, "RightPageCmp", 20);
			rightPage.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			rightPage.setIsCentrallyMaintained(false);
			rightPage.setPrintName("Total GT Page");
			rightPage.setDisplayLogic("@GrandTotal@>@*Page@");
			rightPage.setMaxWidth(100);
			rightPage.saveEx();

			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			assertFalse(jrxml.contains("instanceof Number"),
					"Typed String/Number/Page operands must not emit invalid instanceof Number casts:\n" + jrxml);
			assertTrue(jrxml.contains("\"1\".equals(($F{DeliveryViaRule} != null ? String.valueOf($F{DeliveryViaRule}) : \"\"))"),
					"String list field @DeliveryViaRule@=1 must compare as String:\n" + jrxml);
			assertTrue(jrxml.contains("(($F{GrandTotal} != null ? $F{GrandTotal}.doubleValue() : 0d) > ($V{PAGE_NUMBER} != null ? $V{PAGE_NUMBER}.doubleValue() : 0d))"),
					"Numeric field vs right-hand @*Page@ must use null-safe doubleValue():\n" + jrxml);
		} finally {
			rollback();
			deletePrintFormat(pf);
		}
	}

	@Test
	public void testMixedAndOrDisplayLogicLeftToRightOrder() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test Mixed DisplayLogic " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(true);
			pf.setIsTableBased(false);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			MPrintFormatItem item = newItem(pf, "MixedLogic", 10);
			item.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			item.setIsCentrallyMaintained(false);
			item.setPrintName("Mixed");
			item.setDisplayLogic("@IsSOTrx@=Y|@Processed@=Y&@GrandTotal@>0");
			item.setMaxWidth(100);
			item.saveEx();

			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			String termA = "\"Y\".equals(($F{IsSOTrx} != null ? String.valueOf($F{IsSOTrx}) : \"\"))";
			String termB = "\"Y\".equals(($F{Processed} != null ? String.valueOf($F{Processed}) : \"\"))";
			String termC = "(($F{GrandTotal} != null ? $F{GrandTotal}.doubleValue() : 0d) > 0)";
			String expected = "Boolean.valueOf(((" + termA + " || " + termB + ") && " + termC + "))";
			assertTrue(jrxml.contains(expected),
					"Mixed | and & DisplayLogic must group left-to-right as ((A || B) && C):\n" + jrxml);
		} finally {
			rollback();
			deletePrintFormat(pf);
		}
	}

	@Test
	public void testClientAndRoleOrgAccessFilteringAndUnresolvedFormKey() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat unkeyedForm = null;
		try {
			// 1. Form + child subreport must both enforce AD_Client_ID and role/org access
			MPrintFormat orderHeader = new MPrintFormat(ctx, PF_ORDER_HEADER_TEMPLATE, trxName);
			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, orderHeader, trxName);

			String mainJrxml = result.getMainJrxml();
			assertTrue(mainJrxml.contains("C_Order_Header_v.AD_Client_ID = $P{AD_CLIENT_ID}"),
					"Form query must enforce AD_Client_ID filtering:\n" + mainJrxml);
			assertTrue(mainJrxml.contains("AD_Role_OrgAccess") && mainJrxml.contains("AD_User_OrgAccess")
					&& mainJrxml.contains("r.AD_Role_ID = $P{AD_ROLE_ID}"),
					"Form query must enforce role/org access filtering:\n" + mainJrxml);

			String subJrxml = result.getSubreportJrxmls().values().iterator().next();
			assertTrue(subJrxml.contains("C_Order_LineTax_v.AD_Client_ID = $P{AD_CLIENT_ID}"),
					"Subreport query must enforce AD_Client_ID filtering:\n" + subJrxml);
			assertTrue(subJrxml.contains("AD_Role_OrgAccess") && subJrxml.contains("r.AD_Role_ID = $P{AD_ROLE_ID}"),
					"Subreport query must enforce role/org access filtering:\n" + subJrxml);

			// 2. Form on a table/view without a resolvable key column must fail instead of emitting unfiltered SQL
			MTable rvFactAcctDay = MTable.get(ctx, "RV_Fact_Acct_Day", trxName);
			assertNotNull(rvFactAcctDay, "RV_Fact_Acct_Day table must exist");
			unkeyedForm = new MPrintFormat(ctx, 0, trxName);
			unkeyedForm.setName("Test Unkeyed Form " + System.nanoTime());
			unkeyedForm.setAD_Table_ID(rvFactAcctDay.getAD_Table_ID());
			unkeyedForm.setAD_PrintPaper_ID(100);
			unkeyedForm.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			unkeyedForm.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			unkeyedForm.setIsForm(true);
			unkeyedForm.setIsTableBased(false);
			unkeyedForm.setIsStandardHeaderFooter(false);
			unkeyedForm.saveEx();

			final MPrintFormat targetForm = unkeyedForm;
			IllegalStateException ex = assertThrows(IllegalStateException.class,
					() -> converter.convert(ctx, targetForm, trxName),
					"Form without resolvable key column must fail conversion clearly");
			assertTrue(ex.getMessage().contains("Cannot resolve key column"), ex.getMessage());
		} finally {
			rollback();
			deletePrintFormat(unkeyedForm);
		}
	}

	@Test
	public void testFullDisplayLogicGrammarAndFailClosedSuppression() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test Full DisplayLogic " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(true);
			pf.setIsTableBased(false);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			// 1. Parentheses overriding left-to-right precedence
			MPrintFormatItem parens = newItem(pf, "ParensLogic", 10);
			parens.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			parens.setIsCentrallyMaintained(false);
			parens.setPrintName("PARENS_TAG");
			parens.setDisplayLogic("@IsSOTrx@=Y|(@GrandTotal@=0 & @PaymentRule@=X)");
			parens.setMaxWidth(100);
			parens.saveEx();

			// 2. Unary negation (!, $!, NOT)
			MPrintFormatItem negBang = newItem(pf, "NegBangLogic", 20);
			negBang.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			negBang.setIsCentrallyMaintained(false);
			negBang.setPrintName("NEGBANG_TAG");
			negBang.setDisplayLogic("!(@IsSOTrx@=Y)");
			negBang.setMaxWidth(100);
			negBang.saveEx();

			MPrintFormatItem negDollar = newItem(pf, "NegDollarLogic", 30);
			negDollar.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			negDollar.setIsCentrallyMaintained(false);
			negDollar.setPrintName("NEGDOLLAR_TAG");
			negDollar.setDisplayLogic("$!(@Processed@=Y)");
			negDollar.setMaxWidth(100);
			negDollar.saveEx();

			MPrintFormatItem negNot = newItem(pf, "NegNotLogic", 40);
			negNot.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			negNot.setIsCentrallyMaintained(false);
			negNot.setPrintName("NEGNOT_TAG");
			negNot.setDisplayLogic("NOT (@IsSOTrx@=Y)");
			negNot.setMaxWidth(100);
			negNot.saveEx();

			// 3. Comma-separated value lists (= and !)
			MPrintFormatItem csvEq = newItem(pf, "CsvEqLogic", 50);
			csvEq.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			csvEq.setIsCentrallyMaintained(false);
			csvEq.setPrintName("CSVEQ_TAG");
			csvEq.setDisplayLogic("@DocStatus@=CO,CL");
			csvEq.setMaxWidth(100);
			csvEq.saveEx();

			MPrintFormatItem csvNe = newItem(pf, "CsvNeLogic", 60);
			csvNe.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			csvNe.setIsCentrallyMaintained(false);
			csvNe.setPrintName("CSVNE_TAG");
			csvNe.setDisplayLogic("@DocStatus@!CO,CL");
			csvNe.setMaxWidth(100);
			csvNe.saveEx();

			// 4. Regular expression match (~)
			MPrintFormatItem regex = newItem(pf, "RegexLogic", 70);
			regex.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			regex.setIsCentrallyMaintained(false);
			regex.setPrintName("REGEX_TAG");
			regex.setDisplayLogic("@DocumentNo@~'SO.*'");
			regex.setMaxWidth(100);
			regex.saveEx();

			// 5. Context variables resolved as report parameters
			MPrintFormatItem ctxVar = newItem(pf, "CtxVarLogic", 80);
			ctxVar.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			ctxVar.setIsCentrallyMaintained(false);
			ctxVar.setPrintName("CTXVAR_TAG");
			ctxVar.setDisplayLogic("@#AD_Client_ID@=0 & @#AD_User_ID@>0");
			ctxVar.setMaxWidth(100);
			ctxVar.saveEx();

			// 6. Ordering against non-numeric strings
			MPrintFormatItem strOrder = newItem(pf, "StrOrderLogic", 90);
			strOrder.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			strOrder.setIsCentrallyMaintained(false);
			strOrder.setPrintName("STRORDER_TAG");
			strOrder.setDisplayLogic("@DocumentNo@>'A'");
			strOrder.setMaxWidth(100);
			strOrder.saveEx();

			// 7. Unsupported / unresolvable DisplayLogic must suppress (Boolean.FALSE), never print unconditionally
			MPrintFormatItem unsupported = newItem(pf, "UnsupportedLogic", 100);
			unsupported.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			unsupported.setIsCentrallyMaintained(false);
			unsupported.setPrintName("UNSUPPORTED_TAG");
			unsupported.setDisplayLogic("@UnknownColumn_XYZ@='Y'");
			unsupported.setMaxWidth(100);
			unsupported.saveEx();

			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			String parensBlock = extractTextFieldBlock(jrxml, "PARENS_TAG");
			assertTrue(parensBlock.contains("|| ((($F{GrandTotal} != null ? $F{GrandTotal}.doubleValue() : 0d) == 0) && \"X\".equals(($F{PaymentRule} != null ? String.valueOf($F{PaymentRule}) : \"\")))"),
					"Parenthesized DisplayLogic must preserve grouping:\n" + parensBlock);

			String negBangBlock = extractTextFieldBlock(jrxml, "NEGBANG_TAG");
			assertTrue(negBangBlock.contains("Boolean.valueOf(!(\"Y\".equals(($F{IsSOTrx} != null ? String.valueOf($F{IsSOTrx}) : \"\"))))"),
					"Unary ! negation must translate:\n" + negBangBlock);

			String negDollarBlock = extractTextFieldBlock(jrxml, "NEGDOLLAR_TAG");
			assertTrue(negDollarBlock.contains("Boolean.valueOf(!(\"Y\".equals(($F{Processed} != null ? String.valueOf($F{Processed}) : \"\"))))"),
					"Unary $! negation must translate:\n" + negDollarBlock);

			String negNotBlock = extractTextFieldBlock(jrxml, "NEGNOT_TAG");
			assertTrue(negNotBlock.contains("Boolean.valueOf(!(\"Y\".equals(($F{IsSOTrx} != null ? String.valueOf($F{IsSOTrx}) : \"\"))))"),
					"Unary NOT negation must translate:\n" + negNotBlock);

			String csvEqBlock = extractTextFieldBlock(jrxml, "CSVEQ_TAG");
			assertTrue(csvEqBlock.contains("(\"CO\".equals(($F{DocStatus} != null ? String.valueOf($F{DocStatus}) : \"\")) || \"CL\".equals(($F{DocStatus} != null ? String.valueOf($F{DocStatus}) : \"\")))"),
					"CSV = list must expand to OR equality:\n" + csvEqBlock);

			String csvNeBlock = extractTextFieldBlock(jrxml, "CSVNE_TAG");
			assertTrue(csvNeBlock.contains("!(\"CO\".equals(($F{DocStatus} != null ? String.valueOf($F{DocStatus}) : \"\")) || \"CL\".equals(($F{DocStatus} != null ? String.valueOf($F{DocStatus}) : \"\")))"),
					"CSV ! list must expand to negated OR equality:\n" + csvNeBlock);

			String regexBlock = extractTextFieldBlock(jrxml, "REGEX_TAG");
			assertTrue(regexBlock.contains("java.util.regex.Pattern.matches(\"SO.*\", ($F{DocumentNo} != null ? String.valueOf($F{DocumentNo}) : \"\"))"),
					"Regex ~ operator must use Pattern.matches:\n" + regexBlock);

			String ctxVarBlock = extractTextFieldBlock(jrxml, "CTXVAR_TAG");
			assertTrue(ctxVarBlock.contains("$P{AD_CLIENT_ID}") && ctxVarBlock.contains("$P{AD_USER_ID}"),
					"Context variables must resolve to declared report parameters:\n" + ctxVarBlock);

			String strOrderBlock = extractTextFieldBlock(jrxml, "STRORDER_TAG");
			assertTrue(strOrderBlock.contains("(($F{DocumentNo} != null ? String.valueOf($F{DocumentNo}) : \"\").compareTo(\"A\") > 0)"),
					"Non-numeric string ordering must use compareTo:\n" + strOrderBlock);

			String unsupportedBlock = extractTextFieldBlock(jrxml, "UNSUPPORTED_TAG");
			assertTrue(unsupportedBlock.contains("<printWhenExpression><![CDATA[Boolean.FALSE]]></printWhenExpression>"),
					"Unsupported DisplayLogic must fail closed with Boolean.FALSE:\n" + unsupportedBlock);
		} finally {
			rollback();
			deletePrintFormat(pf);
		}
	}

	@Test
	public void testFormPrintFormatOnUuidKeyTable() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		MProcess process = null;
		try {
			MTable testUuTable = MTable.get(ctx, MTestUU.Table_Name, trxName);
			assertNotNull(testUuTable, "TestUU table must exist");
			assertTrue(testUuTable.isUUIDKeyTable(), "TestUU must be a UUID-key table");

			MTestUU record = new MTestUU(ctx, PO.UUID_NEW_RECORD, trxName);
			record.setName("UUID Form Print Test " + System.nanoTime());
			record.saveEx();

			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test UUID Key Form " + System.nanoTime());
			pf.setAD_Table_ID(testUuTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(true);
			pf.setIsTableBased(false);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			MPrintFormatItem nameItem = newItem(pf, "Name", 10);
			nameItem.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			nameItem.setAD_Column_ID(testUuTable.getColumn(MTestUU.COLUMNNAME_Name).getAD_Column_ID());
			nameItem.setIsCentrallyMaintained(false);
			nameItem.setPrintName("Name: ");
			nameItem.setMaxWidth(200);
			nameItem.saveEx();

			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			assertTrue(jrxml.contains("<parameter name=\"RECORD_UU\" class=\"java.lang.String\""),
					"UUID-key form must declare String RECORD_UU parameter:\n" + jrxml);
			assertFalse(jrxml.contains("<parameter name=\"RECORD_ID\" class=\"java.lang.Integer\""),
					"UUID-key form must not declare Integer RECORD_ID parameter:\n" + jrxml);
			assertTrue(jrxml.contains("TestUU.TestUU_UU = $P{RECORD_UU}"),
					"UUID-key form SQL must filter by TestUU_UU = $P{RECORD_UU}:\n" + jrxml);

			// Compile and run end-to-end via ReportStarter with Record_UU
			File runDir = writeToTempDir(result, "pf_uuid_form_run_");
			File mainFile = new File(runDir, result.getMainFileName());
			process = setupJasperProcess(ctx, trxName, toFileUrl(mainFile));

			ProcessInfo pi = new ProcessInfo(process.getName(), process.getAD_Process_ID());
			pi.setClassName(ProcessUtil.JASPER_STARTER_CLASS);
			pi.setAD_User_ID(getAD_User_ID());
			pi.setAD_Client_ID(getAD_Client_ID());
			pi.setPrintPreview(false);
			pi.setIsBatch(true);
			pi.setRecord_UU(record.getTestUU_UU());

			ProcessUtil.startJavaProcess(ctx, pi, Trx.get(trxName, false), false);
			assertFalse(pi.isError(), "ReportStarter failed on UUID-key form: " + pi.getSummary());
			assertNotNull(pi.getPDFReport(), "Expected PDF output from ReportStarter for UUID-key form");
			assertTrue(pi.getPDFReport().length() > 0, "Generated PDF for UUID-key form is empty");
		} finally {
			rollback();
			deleteJasperProcess(ctx, process);
			deletePrintFormat(pf);
		}
	}

	@Test
	public void testContextVariablesInReportViewWhereAndUnresolvedTokenFailure() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		try {
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			MReportView rv = new MReportView(ctx, 0, trxName);
			rv.setName("Test RV Context Vars " + System.nanoTime());
			rv.setAD_Table_ID(orderTable.getAD_Table_ID());
			rv.setWhereClause("C_Order.AD_Org_ID=@#AD_Org_ID@ AND C_Order.Description='@#AD_Language@'");
			rv.saveEx();

			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test RV Context Vars PF " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_ReportView_ID(rv.getAD_ReportView_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(false);
			pf.setIsTableBased(true);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			MPrintFormatItem docNo = newItem(pf, "DocumentNo", 10);
			docNo.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
			docNo.setAD_Column_ID(orderTable.getColumn("DocumentNo").getAD_Column_ID());
			docNo.setIsCentrallyMaintained(false);
			docNo.setPrintName("DocumentNo");
			docNo.saveEx();
			pf.reloadItems();

			// 1. Standard context variables (@#AD_Org_ID@, '@#AD_Language@') map to declared Jasper parameters
			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();
			assertTrue(jrxml.contains("<parameter name=\"AD_ORG_ID\" class=\"java.lang.Integer\""),
					"Missing AD_ORG_ID Integer parameter declaration:\n" + jrxml);
			assertTrue(jrxml.contains("C_Order.AD_Org_ID=$P{AD_ORG_ID}"),
					"Expected @#AD_Org_ID@ to map to $P{AD_ORG_ID}:\n" + jrxml);
			assertTrue(jrxml.contains("C_Order.Description=$P{CURRENT_LANG}"),
					"Expected '@#AD_Language@' to map to $P{CURRENT_LANG}:\n" + jrxml);

			// 2. Unresolved context variable (e.g. @IsSOTrx@) must fail conversion with a clear error
			rv.setWhereClause("C_Order.IsSOTrx='@IsSOTrx@'");
			rv.saveEx();
			final MPrintFormat targetPf = pf;
			IllegalStateException ex = assertThrows(IllegalStateException.class,
					() -> converter.convert(ctx, targetPf, trxName),
					"Unresolved context variable in ReportView WHERE clause must fail conversion");
			assertTrue(ex.getMessage().contains("@IsSOTrx@"), ex.getMessage());
		} finally {
			rollback();
			deletePrintFormat(pf);
		}
	}

	@Test
	public void testStaleTempDirCleanup() throws Exception {
		File sandboxRoot = createTrackedTempDir("pf_cleanup_test_");
		Path staleDir = Files.createDirectory(sandboxRoot.toPath().resolve(PrintFormatJasperProcess.TEMP_DIR_PREFIX + "stale_1"));
		Files.write(staleDir.resolve("old.jrxml"), "<jasperReport/>".getBytes(StandardCharsets.UTF_8));
		Files.setLastModifiedTime(staleDir, FileTime.fromMillis(System.currentTimeMillis() - (2L * 60L * 60L * 1000L)));

		Path freshDir = Files.createDirectory(sandboxRoot.toPath().resolve(PrintFormatJasperProcess.TEMP_DIR_PREFIX + "fresh_2"));
		Files.write(freshDir.resolve("new.jrxml"), "<jasperReport/>".getBytes(StandardCharsets.UTF_8));

		Path unrelatedDir = Files.createDirectory(sandboxRoot.toPath().resolve("other_dir"));
		Files.setLastModifiedTime(unrelatedDir, FileTime.fromMillis(System.currentTimeMillis() - (2L * 60L * 60L * 1000L)));

		PrintFormatJasperProcess.cleanupStaleTempDirs(sandboxRoot.toPath(), PrintFormatJasperProcess.TEMP_RETENTION_MILLIS);

		assertFalse(Files.exists(staleDir), "Stale pf_jasper_* directory must be deleted");
		assertTrue(Files.exists(freshDir), "Fresh pf_jasper_* directory must be retained for active downloads");
		assertTrue(Files.exists(unrelatedDir), "Unrelated directories must never be touched");
	}

	@Test
	public void testSpecialLabelTokensAndSubreportContextForwarding() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		MPrintFormat pf = null;
		try {
			// 1. Verify subreport context parameter forwarding on Order_Header -> Order_LineTax
			MPrintFormat orderHeader = new MPrintFormat(ctx, PF_ORDER_HEADER_TEMPLATE, trxName);
			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult orderResult = converter.convert(ctx, orderHeader, trxName);
			String orderJrxml = orderResult.getMainJrxml();
			assertTrue(orderJrxml.contains("<parameter name=\"HEADER_INFO\" class=\"java.lang.String\""),
					"Main report must declare HEADER_INFO parameter");
			assertTrue(orderJrxml.contains("<subreportParameter name=\"AD_CLIENT_NAME\">"),
					"Parent must forward AD_CLIENT_NAME to subreport");
			assertTrue(orderJrxml.contains("<subreportParameter name=\"AD_ORG_NAME\">"),
					"Parent must forward AD_ORG_NAME to subreport");
			assertTrue(orderJrxml.contains("<subreportParameter name=\"AD_USER_NAME\">"),
					"Parent must forward AD_USER_NAME to subreport");
			assertTrue(orderJrxml.contains("<subreportParameter name=\"HEADER_INFO\">"),
					"Parent must forward HEADER_INFO to subreport");

			// 2. Verify @*MultiPageInfo@, @*Header@, and @*CopyInfo@ expressions
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test Special Tokens " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(true);
			pf.setIsTableBased(false);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			MPrintFormatItem multiPage = newItem(pf, "MultiPage", 10);
			multiPage.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			multiPage.setIsCentrallyMaintained(false);
			multiPage.setPrintName("@*MultiPageInfo@");
			multiPage.setMaxWidth(150);
			multiPage.setIsNextLine(true);
			multiPage.saveEx();

			MPrintFormatItem header = newItem(pf, "Header", 20);
			header.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			header.setIsCentrallyMaintained(false);
			header.setPrintName("@*Header@");
			header.setMaxWidth(250);
			header.setIsNextLine(true);
			header.saveEx();

			MPrintFormatItem copy = newItem(pf, "Copy", 30);
			copy.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			copy.setIsCentrallyMaintained(false);
			copy.setPrintName("@*CopyInfo@");
			copy.setMaxWidth(120);
			copy.setIsNextLine(true);
			copy.saveEx();

			pf.reloadItems();

			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			// @*MultiPageInfo@ must evaluate at Master time using MASTER_TOTAL_PAGES > 1 so single-page reports stay blank
			int pageKeyIdx = jrxml.indexOf("str(\"Page\")");
			assertTrue(pageKeyIdx > 0, "@*MultiPageInfo@ must expand to localized Page/of page counter:\n" + jrxml);
			String mpBlock = extractTextFieldBlock(jrxml, pageKeyIdx);
			assertTrue(mpBlock.contains("evaluationTime=\"Master\""),
					"@*MultiPageInfo@ must evaluate at Master time:\n" + mpBlock);
			assertTrue(mpBlock.contains("$V{MASTER_TOTAL_PAGES}") && mpBlock.contains(".intValue() > 1")
					&& mpBlock.contains("$V{MASTER_CURRENT_PAGE}") && mpBlock.contains("str(\"of\")"),
					"@*MultiPageInfo@ must check MASTER_TOTAL_PAGES > 1 and format MASTER_CURRENT_PAGE of MASTER_TOTAL_PAGES:\n" + mpBlock);

			// @*Header@ must reference HEADER_INFO with fallback to AD_USER_NAME@AD_CLIENT_NAME.AD_ORG_NAME
			assertTrue(jrxml.contains("$P{HEADER_INFO}") && jrxml.contains("$P{AD_USER_NAME}")
					&& jrxml.contains("$P{AD_CLIENT_NAME}") && jrxml.contains("$P{AD_ORG_NAME}"),
					"@*Header@ must use HEADER_INFO and include user/client/org fallback:\n" + jrxml);

			// @*CopyInfo@ must reference COPY_INFO
			assertTrue(jrxml.contains("$P{COPY_INFO}"),
					"@*CopyInfo@ must reference COPY_INFO parameter:\n" + jrxml);
		} finally {
			rollback();
			deletePrintFormat(pf);
		}
	}

	@Test
	public void testReviewFixesAccessControlImageFieldsMixedPageTokensAndOrgParam() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		Trx trx = Trx.get(trxName, false);
		MPrintFormat pf = null;
		MProcess process = null;
		try {
			// 1. Role table access check in PrintFormatJasperProcess must deny unauthorized roles
			MRole deniedRole = Mockito.mock(MRole.class);
			Mockito.when(deniedRole.isTableAccess(Mockito.anyInt(), Mockito.anyBoolean())).thenReturn(false);
			try (MockedStatic<MRole> mockedRole = Mockito.mockStatic(MRole.class, Mockito.CALLS_REAL_METHODS)) {
				mockedRole.when(() -> MRole.getDefault(ctx, false)).thenReturn(deniedRole);
				ProcessInfo piDenied = new ProcessInfo("Create Jasper", 0);
				piDenied.setClassName(PrintFormatJasperProcess.class.getName());
				piDenied.setRecord_ID(PF_ORDER_HEADER_TEMPLATE);
				ProcessUtil.startJavaProcess(ctx, piDenied, trx, false);
				assertTrue(piDenied.isError(), "Expected PrintFormatJasperProcess to fail when role lacks table access");
			}

			// 2. String IsImageField (non-DisplayType.Image), ImageURL @ColumnName@ SQL collection,
			//    and mixed @*PageCount@ + @*MultiPageInfo@ evaluation times
			MTable orderTable = MTable.get(ctx, MOrder.Table_Name, trxName);
			pf = new MPrintFormat(ctx, 0, trxName);
			pf.setName("Test Review Fixes " + System.nanoTime());
			pf.setAD_Table_ID(orderTable.getAD_Table_ID());
			pf.setAD_PrintPaper_ID(100);
			pf.setAD_PrintColor_ID(getDefaultPrintColorId(ctx, trxName));
			pf.setAD_PrintFont_ID(getDefaultPrintFontId(ctx, trxName));
			pf.setIsForm(true);
			pf.setIsTableBased(false);
			pf.setIsStandardHeaderFooter(false);
			pf.saveEx();

			// String URL column with IsImageField=Y must NOT cast to java.awt.Image
			MPrintFormatItem strImgField = newItem(pf, "DescAsImageUrl", 10);
			strImgField.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Image);
			strImgField.setIsImageField(true);
			strImgField.setAD_Column_ID(orderTable.getColumn(MOrder.COLUMNNAME_Description).getAD_Column_ID());
			strImgField.setMaxWidth(60);
			strImgField.setMaxHeight(30);
			strImgField.saveEx();

			// ImageURL referencing unprinted @POReference@ column must select POReference in SQL
			MPrintFormatItem urlTokenImg = newItem(pf, "UrlTokenImg", 20);
			urlTokenImg.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Image);
			urlTokenImg.setImageURL("https://example.invalid/@POReference@.png");
			urlTokenImg.setMaxWidth(60);
			urlTokenImg.setMaxHeight(30);
			urlTokenImg.saveEx();

			// Mixed @*PageCount@ (REPORT) and @*MultiPageInfo@ (MASTER) in one text item
			MPrintFormatItem mixedPage = newItem(pf, "MixedPageTokens", 30);
			mixedPage.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Text);
			mixedPage.setIsCentrallyMaintained(false);
			mixedPage.setPrintName("Total=@*PageCount@ | @*MultiPageInfo@");
			mixedPage.setMaxWidth(200);
			mixedPage.saveEx();

			pf.reloadItems();

			PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
			ConversionResult result = converter.convert(ctx, pf, trxName);
			String jrxml = result.getMainJrxml();

			assertFalse(jrxml.contains("(java.awt.Image) $P{COLUMN_LOOKUP}.apply(\"C_Order.Description\""),
					"Non-Image DisplayType with IsImageField=Y must not cast COLUMN_LOOKUP to java.awt.Image:\n" + jrxml);
			assertTrue(jrxml.contains("$F{Description}.trim()"),
					"String IsImageField=Y should pass trimmed string URL expression:\n" + jrxml);
			assertTrue(jrxml.contains("C_Order.POReference") && jrxml.contains("<field name=\"POReference\""),
					"Column referenced only in ImageURL @POReference@ must be selected in SQL query:\n" + jrxml);
			assertTrue(jrxml.contains("evaluationTime=\"Report\"") && jrxml.contains("evaluationTime=\"Master\""),
					"Mixed @*PageCount@ and @*MultiPageInfo@ must emit separate Report and Master textFields:\n" + jrxml);

			// 3. ReportStarter must preserve caller-supplied AD_ORG_ID parameter rather than overwriting it
			String echoJrxml = """
					<?xml version="1.0" encoding="UTF-8"?>
					<jasperReport xmlns="http://jasperreports.sourceforge.net/jasperreports"
					              xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
					              xsi:schemaLocation="http://jasperreports.sourceforge.net/jasperreports http://jasperreports.sourceforge.net/xsd/jasperreport.xsd"
					              name="OrgParamEcho" pageWidth="595" pageHeight="842" columnWidth="555"
					              leftMargin="20" rightMargin="20" topMargin="20" bottomMargin="20"
					              whenNoDataType="AllSectionsNoDetail">
					    <parameter name="AD_ORG_ID" class="java.lang.Integer"/>
					    <title>
					        <band height="30">
					            <textField>
					                <reportElement x="0" y="0" width="200" height="20"/>
					                <textFieldExpression><![CDATA["ORG=" + $P{AD_ORG_ID}]]></textFieldExpression>
					            </textField>
					        </band>
					    </title>
					</jasperReport>
					""";
			File runDir = createTrackedTempDir("pf_org_param_");
			File mainFile = new File(runDir, "OrgParamEcho.jrxml");
			Files.write(mainFile.toPath(), echoJrxml.getBytes(StandardCharsets.UTF_8));
			process = setupJasperProcess(ctx, trxName, toFileUrl(mainFile));

			ProcessInfo pi = new ProcessInfo(process.getName(), process.getAD_Process_ID());
			pi.setClassName(ProcessUtil.JASPER_STARTER_CLASS);
			pi.setAD_User_ID(getAD_User_ID());
			pi.setAD_Client_ID(getAD_Client_ID());
			pi.setPrintPreview(false);
			pi.setExport(true);
			pi.setExportFileExtension("JasperPrint");
			pi.setParameter(new ProcessInfoParameter[] {
					new ProcessInfoParameter("AD_ORG_ID", Integer.valueOf(999999), null, null, null)
			});

			ProcessUtil.startJavaProcess(ctx, pi, trx, false);
			assertFalse(pi.isError(), "ReportStarter failed for OrgParamEcho: " + pi.getSummary());
			JasperPrint jp = (JasperPrint) pi.getInternalReportObject();
			assertNotNull(jp);
			boolean foundCallerOrg = false;
			for (JRPrintElement el : jp.getPages().get(0).getElements()) {
				if (el instanceof JRPrintText && "ORG=999999".equals(((JRPrintText) el).getFullText())) {
					foundCallerOrg = true;
				}
			}
			assertTrue(foundCallerOrg, "ReportStarter must preserve caller-supplied AD_ORG_ID parameter");
		} finally {
			rollback();
			deletePrintFormat(pf);
			deleteJasperProcess(ctx, process);
		}
	}

	private void deletePrintFormat(MPrintFormat pf) {
		if (pf == null || pf.get_ID() <= 0)
			return;
		try {
			MPrintFormat reload = new MPrintFormat(Env.getCtx(), pf.get_ID(), null);
			if (reload.get_ID() > 0) {
				reload.deleteEx(true);
			}
		} catch (Exception e) {
			// ignore if already rolled back
		}
	}

	private int getDefaultPrintColorId(Properties ctx, String trxName) {
		MPrintFormat template = new MPrintFormat(ctx, PF_ORDER_HEADER_TEMPLATE, trxName);
		return template.getAD_PrintColor_ID();
	}

	private int getDefaultPrintFontId(Properties ctx, String trxName) {
		MPrintFormat template = new MPrintFormat(ctx, PF_ORDER_HEADER_TEMPLATE, trxName);
		return template.getAD_PrintFont_ID();
	}

	private MPrintFormatItem newItem(MPrintFormat pf, String name, int seqNo) {
		MPrintFormatItem item = new MPrintFormatItem(pf.getCtx(), 0, pf.get_TrxName());
		item.setAD_PrintFormat_ID(pf.getAD_PrintFormat_ID());
		item.setName(name);
		item.setSeqNo(seqNo);
		item.setIsPrinted(true);
		item.setIsNextLine(true);
		item.setIsRelativePosition(true);
		item.setPrintAreaType(MPrintFormatItem.PRINTAREATYPE_Content);
		return item;
	}

	private MPrintFormatItem addColumnItem(MPrintFormat pf, MTable table, String columnName, int seqNo,
			boolean groupBy, boolean pageBreak, boolean summarized, boolean counted, boolean averaged,
			boolean minCalc, boolean maxCalc, boolean runningTotal, String formatPattern) {
		MColumn col = table.getColumn(columnName);
		assertNotNull(col, "Column not found: " + columnName);
		MPrintFormatItem item = new MPrintFormatItem(pf.getCtx(), 0, pf.get_TrxName());
		item.setAD_PrintFormat_ID(pf.getAD_PrintFormat_ID());
		item.setAD_Column_ID(col.getAD_Column_ID());
		item.setName(col.getName());
		item.setPrintName(col.getName());
		item.setPrintFormatType(MPrintFormatItem.PRINTFORMATTYPE_Field);
		item.setPrintAreaType(MPrintFormatItem.PRINTAREATYPE_Content);
		item.setIsCentrallyMaintained(true);
		item.setIsPrinted(true);
		item.setSeqNo(seqNo);
		item.setIsOrderBy(groupBy);
		item.setIsGroupBy(groupBy);
		item.setIsPageBreak(pageBreak);
		item.setIsSummarized(summarized);
		item.setIsCounted(counted);
		item.setIsAveraged(averaged);
		item.setIsMinCalc(minCalc);
		item.setIsMaxCalc(maxCalc);
		item.setIsRunningTotal(runningTotal);
		if (formatPattern != null) {
			item.setFormatPattern(formatPattern);
		}
		item.saveEx();
		return item;
	}
}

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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.report.jasper.CompileJasperProcess;
import org.adempiere.report.jasper.JasperCommand;
import org.adempiere.report.jasper.JasperCompilerUtil;
import org.adempiere.util.IProcessUI;
import org.adempiere.util.ProcessUtil;
import org.compiere.process.ProcessInfo;
import org.compiere.process.ProcessInfoParameter;
import org.compiere.util.Env;
import org.compiere.util.Trx;
import org.idempiere.test.AbstractTestCase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.framework.FrameworkUtil;
import org.osgi.framework.ServiceReference;

import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.JasperReportsContext;
import net.sf.jasperreports.engine.util.JRLoader;

/**
 * Unit and integration tests for {@link JasperCompilerUtil}, {@link CompileJasperProcess},
 * and the OSGi Gogo {@link JasperCommand} console command.
 */
@Isolated
public class JasperCompilerTest extends AbstractTestCase {

	private static final String VALID_JRXML = """
			<?xml version="1.0" encoding="UTF-8"?>
			<jasperReport xmlns="http://jasperreports.sourceforge.net/jasperreports"
			              xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
			              xsi:schemaLocation="http://jasperreports.sourceforge.net/jasperreports http://jasperreports.sourceforge.net/xsd/jasperreport.xsd"
			              name="CompileTestReport" pageWidth="595" pageHeight="842" columnWidth="555"
			              leftMargin="20" rightMargin="20" topMargin="20" bottomMargin="20">
			    <title>
			        <band height="40">
			            <textField>
			                <reportElement x="0" y="0" width="200" height="30"/>
			                <textFieldExpression><![CDATA["Hello " + Integer.valueOf(1 + 2)]]></textFieldExpression>
			            </textField>
			        </band>
			    </title>
			</jasperReport>
			""";

	private static final String INVALID_EXPRESSION_JRXML = """
			<?xml version="1.0" encoding="UTF-8"?>
			<jasperReport xmlns="http://jasperreports.sourceforge.net/jasperreports"
			              xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
			              xsi:schemaLocation="http://jasperreports.sourceforge.net/jasperreports http://jasperreports.sourceforge.net/xsd/jasperreport.xsd"
			              name="BrokenReport" pageWidth="595" pageHeight="842" columnWidth="555"
			              leftMargin="20" rightMargin="20" topMargin="20" bottomMargin="20">
			    <title>
			        <band height="40">
			            <textField>
			                <reportElement x="0" y="0" width="200" height="30"/>
			                <textFieldExpression><![CDATA[$F{MissingFieldName}]]></textFieldExpression>
			            </textField>
			        </band>
			    </title>
			</jasperReport>
			""";

	private static final String MALFORMED_XML_JRXML = "<jasperReport><unclosed>";

	private final List<Path> cleanupPaths = new ArrayList<>();

	@AfterEach
	void cleanupTempFiles() {
		for (Path path : cleanupPaths) {
			deleteRecursively(path);
		}
		cleanupPaths.clear();
	}

	@Test
	public void testJasperCompilerUtilValidCompilation() throws Exception {
		JasperReportsContext ctx = JasperCompilerUtil.getJasperReportsContext();
		assertNotNull(ctx);
		assertEquals("1.5", ctx.getProperty("org.eclipse.jdt.core.compiler.source"));
		assertEquals("true", ctx.getProperty("net.sf.jasperreports.awt.ignore.missing.font"));

		Path workDir = Files.createTempDirectory("jr_util_test_");
		cleanupPaths.add(workDir);

		File jrxmlFile = workDir.resolve("SampleReport.jrxml").toFile();
		Files.writeString(jrxmlFile.toPath(), VALID_JRXML, StandardCharsets.UTF_8);

		// Explicit output path
		File customJasper = workDir.resolve("nested/out/CustomOutput.jasper").toFile();
		JasperReport compiled = JasperCompilerUtil.compileReport(jrxmlFile, customJasper);
		assertNotNull(compiled);
		assertEquals("CompileTestReport", compiled.getName());
		assertTrue(customJasper.isFile() && customJasper.length() > 0);
		assertEquals(jrxmlFile.lastModified() / 1000L, customJasper.lastModified() / 1000L);

		JasperReport reloaded = (JasperReport) JRLoader.loadObject(customJasper);
		assertEquals("CompileTestReport", reloaded.getName());

		// Default sibling output path
		JasperReport defaultCompiled = JasperCompilerUtil.compileReport(jrxmlFile);
		assertNotNull(defaultCompiled);
		File siblingJasper = workDir.resolve("SampleReport.jasper").toFile();
		assertTrue(siblingJasper.isFile() && siblingJasper.length() > 0);
	}

	@Test
	public void testJasperCompilerUtilErrorReporting() throws Exception {
		Path workDir = Files.createTempDirectory("jr_err_test_");
		cleanupPaths.add(workDir);

		File badExprFile = workDir.resolve("BadExpr.jrxml").toFile();
		Files.writeString(badExprFile.toPath(), INVALID_EXPRESSION_JRXML, StandardCharsets.UTF_8);
		JRException exprEx = assertThrows(JRException.class, () -> JasperCompilerUtil.compileReport(badExprFile));
		String exprMsg = JasperCompilerUtil.formatCompileError(exprEx);
		assertNotNull(exprMsg);
		assertFalse(exprMsg.isBlank());
		assertTrue(exprMsg.contains("MissingFieldName"), "Expected field name in compile error: " + exprMsg);

		File malformedFile = workDir.resolve("Malformed.jrxml").toFile();
		Files.writeString(malformedFile.toPath(), MALFORMED_XML_JRXML, StandardCharsets.UTF_8);
		JRException xmlEx = assertThrows(JRException.class, () -> JasperCompilerUtil.compileReport(malformedFile));
		String xmlMsg = JasperCompilerUtil.formatCompileError(xmlEx);
		assertNotNull(xmlMsg);
		assertFalse(xmlMsg.isBlank());
	}

	@Test
	public void testCompileJasperProcessSuccessAndDownload() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		Trx trx = Trx.get(trxName, false);

		Path stageDir = Files.createTempDirectory("jr_stage_");
		cleanupPaths.add(stageDir);

		// Simulate WFilenameEditor temp upload naming (<prefix><digits>_<originalName>.jrxml)
		File stagedJrxml = stageDir.resolve("idempiere_123456_MyReport.jrxml").toFile();
		Files.writeString(stagedJrxml.toPath(), VALID_JRXML, StandardCharsets.UTF_8);

		IProcessUI mockUI = mock(IProcessUI.class);
		ProcessInfo pi = new ProcessInfo("Compile Jasper Report", 0);
		pi.setClassName(CompileJasperProcess.class.getName());
		pi.setParameter(new ProcessInfoParameter[] {
				new ProcessInfoParameter(CompileJasperProcess.PARAM_FILE_NAME,
						stagedJrxml.getAbsolutePath(), null, null, null)
		});

		boolean ok = ProcessUtil.startJavaProcess(ctx, pi, trx, false, mockUI);
		assertTrue(ok, pi.getSummary());
		assertFalse(pi.isError(), pi.getSummary());
		assertNotNull(pi.getExportFile());
		cleanupPaths.add(pi.getExportFile().getParentFile().toPath());

		File exportFile = pi.getExportFile();
		assertTrue(exportFile.isFile() && exportFile.length() > 0);
		assertEquals("MyReport.jasper", exportFile.getName());
		assertTrue(exportFile.getParentFile().getName().startsWith(CompileJasperProcess.TEMP_DIR_PREFIX));

		JasperReport loaded = (JasperReport) JRLoader.loadObject(exportFile);
		assertEquals("CompileTestReport", loaded.getName());
		verify(mockUI).download(exportFile);
	}

	@Test
	public void testCompileJasperProcessErrorReporting() throws Exception {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		Trx trx = Trx.get(trxName, false);

		Path stageDir = Files.createTempDirectory("jr_stage_err_");
		cleanupPaths.add(stageDir);

		File brokenJrxml = stageDir.resolve("Broken.jrxml").toFile();
		Files.writeString(brokenJrxml.toPath(), INVALID_EXPRESSION_JRXML, StandardCharsets.UTF_8);

		ProcessInfo pi = new ProcessInfo("Compile Jasper Report", 0);
		pi.setClassName(CompileJasperProcess.class.getName());
		pi.setParameter(new ProcessInfoParameter[] {
				new ProcessInfoParameter(CompileJasperProcess.PARAM_FILE_NAME,
						brokenJrxml.getAbsolutePath(), null, null, null)
		});

		ProcessUtil.startJavaProcess(ctx, pi, trx, false);
		assertTrue(pi.isError(), "Expected process failure for invalid JRXML");
		assertNull(pi.getExportFile());
		assertNotNull(pi.getSummary());
		assertTrue(pi.getSummary().contains("MissingFieldName"),
				"Expected JRException details in process summary: " + pi.getSummary());
	}

	@Test
	public void testCompileJasperProcessValidationRejectsArbitraryPaths() throws Exception {
		// Missing / blank
		assertThrows(AdempiereException.class, () -> CompileJasperProcess.validateStagedJrxmlFile(null));
		assertThrows(AdempiereException.class, () -> CompileJasperProcess.validateStagedJrxmlFile("   "));

		// Wrong extension inside tmpdir
		Path stageDir = Files.createTempDirectory("jr_val_");
		cleanupPaths.add(stageDir);
		File txtFile = stageDir.resolve("not_a_report.txt").toFile();
		Files.writeString(txtFile.toPath(), "hello", StandardCharsets.UTF_8);
		assertThrows(AdempiereException.class,
				() -> CompileJasperProcess.validateStagedJrxmlFile(txtFile.getAbsolutePath()));

		// Directory named .jrxml
		Path dirNamedJrxml = Files.createDirectory(stageDir.resolve("folder.jrxml"));
		assertThrows(AdempiereException.class,
				() -> CompileJasperProcess.validateStagedJrxmlFile(dirNamedJrxml.toString()));

		// File outside java.io.tmpdir
		Path tmpRoot = Paths.get(System.getProperty("java.io.tmpdir")).toRealPath();
		Path outsideBase = Paths.get(System.getProperty("user.dir")).toRealPath();
		if (!outsideBase.startsWith(tmpRoot)) {
			Path outsideFile = Files.createTempFile(outsideBase, "outside_test_", ".jrxml");
			cleanupPaths.add(outsideFile);
			Files.writeString(outsideFile, VALID_JRXML, StandardCharsets.UTF_8);
			assertThrows(AdempiereException.class,
					() -> CompileJasperProcess.validateStagedJrxmlFile(outsideFile.toString()));
		}
	}

	@Test
	public void testCompileJasperProcessStaleTempDirCleanup() throws Exception {
		Path fakeTmpRoot = Files.createTempDirectory("jr_cleanup_root_");
		cleanupPaths.add(fakeTmpRoot);

		Path staleDir = Files.createDirectory(fakeTmpRoot.resolve(CompileJasperProcess.TEMP_DIR_PREFIX + "old"));
		Path staleFile = Files.writeString(staleDir.resolve("Old.jasper"), "dummy", StandardCharsets.UTF_8);
		FileTime twoHoursAgo = FileTime.fromMillis(System.currentTimeMillis() - (2L * 60L * 60L * 1000L));
		Files.setLastModifiedTime(staleFile, twoHoursAgo);
		Files.setLastModifiedTime(staleDir, twoHoursAgo);

		Path freshDir = Files.createDirectory(fakeTmpRoot.resolve(CompileJasperProcess.TEMP_DIR_PREFIX + "fresh"));
		Files.writeString(freshDir.resolve("Fresh.jasper"), "dummy", StandardCharsets.UTF_8);

		CompileJasperProcess.cleanupStaleTempDirs(fakeTmpRoot, CompileJasperProcess.TEMP_RETENTION_MILLIS);

		assertFalse(Files.exists(staleDir), "Stale compile_jasper_ directory should be pruned");
		assertTrue(Files.exists(freshDir), "Fresh compile_jasper_ directory should be retained");
	}

	@Test
	public void testJasperCommandDirectAndOsgiRegistration() throws Exception {
		Path workDir = Files.createTempDirectory("jr_cmd_test_");
		cleanupPaths.add(workDir);

		File jrxmlFile = workDir.resolve("ConsoleReport.jrxml").toFile();
		Files.writeString(jrxmlFile.toPath(), VALID_JRXML, StandardCharsets.UTF_8);

		// Verify OSGi DS registration with Gogo command properties
		Bundle bundle = FrameworkUtil.getBundle(JasperCommand.class);
		assertNotNull(bundle, "JasperCommand bundle should be resolved in OSGi runtime");
		BundleContext bundleContext = bundle.getBundleContext();
		assertNotNull(bundleContext, "BundleContext should be active");

		Collection<ServiceReference<JasperCommand>> refs = bundleContext.getServiceReferences(
				JasperCommand.class, "(&(osgi.command.scope=jasper)(osgi.command.function=compile))");
		assertFalse(refs.isEmpty(), "JasperCommand should be registered with osgi.command.scope=jasper and osgi.command.function=compile");

		ServiceReference<JasperCommand> ref = refs.iterator().next();
		JasperCommand command = bundleContext.getService(ref);
		try {
			assertNotNull(command);

			// No-arg usage
			String usage = command.compile();
			assertTrue(usage.contains("jasper:compile"));

			// 1-arg default output
			String out1 = command.compile(jrxmlFile.getAbsolutePath());
			assertTrue(out1.contains("CompileTestReport"), out1);
			File defaultJasper = workDir.resolve("ConsoleReport.jasper").toFile();
			assertTrue(defaultJasper.isFile() && defaultJasper.length() > 0);

			// 2-arg explicit file output
			File explicitJasper = workDir.resolve("ExplicitName.jasper").toFile();
			String out2 = command.compile(jrxmlFile.getAbsolutePath(), explicitJasper.getAbsolutePath());
			assertTrue(out2.contains(explicitJasper.getAbsolutePath()), out2);
			assertTrue(explicitJasper.isFile() && explicitJasper.length() > 0);
			JasperReport loaded = (JasperReport) JRLoader.loadObject(explicitJasper);
			assertEquals("CompileTestReport", loaded.getName());

			// 2-arg directory output
			Path outDir = Files.createDirectory(workDir.resolve("out_dir"));
			command.compile(jrxmlFile.getAbsolutePath(), outDir.toString());
			assertTrue(Files.isRegularFile(outDir.resolve("ConsoleReport.jasper")));

			// Error cases
			assertThrows(IllegalArgumentException.class,
					() -> command.compile(workDir.resolve("DoesNotExist.jrxml").toString()));

			File invalidJrxml = workDir.resolve("InvalidCmd.jrxml").toFile();
			Files.writeString(invalidJrxml.toPath(), INVALID_EXPRESSION_JRXML, StandardCharsets.UTF_8);
			JRException jre = assertThrows(JRException.class, () -> command.compile(invalidJrxml.getAbsolutePath()));
			assertTrue(JasperCompilerUtil.formatCompileError(jre).contains("MissingFieldName"));
		} finally {
			bundleContext.ungetService(ref);
		}
	}

	private static void deleteRecursively(Path path) {
		if (path == null || !Files.exists(path)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(path)) {
			walk.sorted(Comparator.reverseOrder()).forEach(p -> {
				try {
					Files.deleteIfExists(p);
				} catch (IOException ignored) {
				}
			});
		} catch (IOException ignored) {
		}
	}
}

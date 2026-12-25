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

import java.io.File;
import java.util.Locale;

import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRPropertiesUtil;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.JasperReportsContext;
import net.sf.jasperreports.engine.SimpleJasperReportsContext;
import net.sf.jasperreports.engine.util.JRLoader;

/**
 * Shared utility for compiling JasperReports JRXML files into {@code .jasper} binaries
 * using the standard iDempiere {@link JasperReportsContext} configuration and verifying
 * that the compiled output loads cleanly via {@link JRLoader}.
 */
public final class JasperCompilerUtil {

	private static final JasperReportsContext JASPER_REPORTS_CONTEXT = createJasperReportsContext();

	private JasperCompilerUtil() {
	}

	/**
	 * Returns the shared {@link JasperReportsContext} configured for iDempiere JasperReports
	 * compilation and execution.
	 */
	public static JasperReportsContext getJasperReportsContext() {
		return JASPER_REPORTS_CONTEXT;
	}

	/**
	 * Creates a new {@link SimpleJasperReportsContext} with the standard iDempiere compiler
	 * and font properties, avoiding mutation of the global {@code DefaultJasperReportsContext}.
	 */
	public static JasperReportsContext createJasperReportsContext() {
		// SimpleJasperReportsContext is like DefaultJasperReportsContext without mutating the global singleton.
		SimpleJasperReportsContext context = new SimpleJasperReportsContext();

		// http://jasperreports.sourceforge.net/sample.reference/groovy/index.html#javaCompilers
		// http://jasperreports.sourceforge.net/api/net/sf/jasperreports/engine/JasperCompileManager.html
		// default is 1.8 but jasper will don't understand and break autobox feature
		// other value (org.eclipse.jdt.core.compiler.compliance, org.eclipse.jdt.core.compiler.codegen.targetPlatform) still keep 1.8
		context.setProperty("org.eclipse.jdt.core.compiler.source", "1.5");

		JRPropertiesUtil.getInstance(context).setProperty("net.sf.jasperreports.awt.ignore.missing.font", "true");
		return context;
	}

	/**
	 * Compiles {@code jrxmlFile} to the default sibling {@code .jasper} file and verifies it
	 * loads via {@link JRLoader}.
	 *
	 * @param jrxmlFile source {@code .jrxml} file
	 * @return verified compiled {@link JasperReport}
	 * @throws JRException if compilation or loading fails
	 */
	public static JasperReport compileReport(File jrxmlFile) throws JRException {
		return compileReport(jrxmlFile, resolveDefaultOutputFile(jrxmlFile), JASPER_REPORTS_CONTEXT);
	}

	/**
	 * Compiles {@code jrxmlFile} to {@code jasperFile} using the shared iDempiere
	 * {@link JasperReportsContext} and verifies the output loads via {@link JRLoader}.
	 *
	 * @param jrxmlFile source {@code .jrxml} file
	 * @param jasperFile destination {@code .jasper} file
	 * @return verified compiled {@link JasperReport}
	 * @throws JRException if compilation or loading fails
	 */
	public static JasperReport compileReport(File jrxmlFile, File jasperFile) throws JRException {
		return compileReport(jrxmlFile, jasperFile, JASPER_REPORTS_CONTEXT);
	}

	/**
	 * Compiles {@code jrxmlFile} to {@code jasperFile} using the given {@link JasperReportsContext}
	 * (falling back to {@link #getJasperReportsContext()} when {@code null}), synchronizes the
	 * last-modified timestamp, and verifies the compiled output loads via {@link JRLoader}.
	 *
	 * @param jrxmlFile source {@code .jrxml} file
	 * @param jasperFile destination {@code .jasper} file
	 * @param context optional {@link JasperReportsContext}
	 * @return verified compiled {@link JasperReport}
	 * @throws JRException if compilation or loading fails
	 */
	public static JasperReport compileReport(File jrxmlFile, File jasperFile, JasperReportsContext context)
			throws JRException {
		if (jrxmlFile == null || !jrxmlFile.isFile()) {
			throw new IllegalArgumentException("JRXML file does not exist: " + jrxmlFile);
		}
		if (jasperFile == null) {
			throw new IllegalArgumentException("Target .jasper file is required");
		}
		File parentDir = jasperFile.getParentFile();
		if (parentDir != null && !parentDir.exists() && !parentDir.mkdirs() && !parentDir.isDirectory()) {
			throw new JRException("Unable to create output directory: " + parentDir.getAbsolutePath());
		}

		ClassLoader cl1 = Thread.currentThread().getContextClassLoader();
		ClassLoader cl2 = JasperReport.class.getClassLoader();
		try {
			if (cl2 != null && !cl2.equals(cl1)) {
				Thread.currentThread().setContextClassLoader(cl2);
			}
			JasperReportsContext effectiveContext = context != null ? context : JASPER_REPORTS_CONTEXT;
			JasperCompileManager manager = JasperCompileManager.getInstance(effectiveContext);
			manager.compileToFile(jrxmlFile.getAbsolutePath(), jasperFile.getAbsolutePath());
			jasperFile.setLastModified(jrxmlFile.lastModified()); // Synchronize Dates
			return (JasperReport) JRLoader.loadObject(jasperFile);
		} finally {
			if (cl2 != null && !cl2.equals(cl1)) {
				Thread.currentThread().setContextClassLoader(cl1);
			}
		}
	}

	/**
	 * Resolves the default {@code .jasper} output file alongside {@code jrxmlFile}.
	 *
	 * @param jrxmlFile source {@code .jrxml} file
	 * @return sibling {@code .jasper} file
	 */
	public static File resolveDefaultOutputFile(File jrxmlFile) {
		if (jrxmlFile == null) {
			throw new IllegalArgumentException("JRXML file is required");
		}
		String name = jrxmlFile.getName();
		String baseName;
		if (name.toLowerCase(Locale.ROOT).endsWith(".jrxml")) {
			baseName = name.substring(0, name.length() - ".jrxml".length());
		} else {
			int dot = name.lastIndexOf('.');
			baseName = dot > 0 ? name.substring(0, dot) : name;
		}
		return new File(jrxmlFile.getParentFile(), baseName + ".jasper");
	}

	/**
	 * Formats a {@link JRException} (including nested cause messages when distinct) into a
	 * concise, readable compile error string.
	 */
	public static String formatCompileError(JRException e) {
		if (e == null) {
			return "";
		}
		StringBuilder sb = new StringBuilder();
		String primary = e.getMessage();
		if (primary != null && !primary.isBlank()) {
			sb.append(primary.trim());
		} else {
			sb.append(e.getClass().getSimpleName());
		}
		Throwable cause = e.getCause();
		while (cause != null) {
			String causeMsg = cause.getMessage();
			if (causeMsg != null && !causeMsg.isBlank() && sb.indexOf(causeMsg.trim()) < 0) {
				sb.append(" | Caused by: ").append(causeMsg.trim());
			}
			cause = cause.getCause();
		}
		return sb.toString();
	}
}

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

import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperReport;

/**
 * OSGi Gogo console command registered under scope {@code jasper} with function {@code compile}.
 * <p>
 * Usage: {@code jasper:compile <jrxmlPath> [outputPath]}
 */
public class JasperCommand {

	/**
	 * Displays usage instructions when invoked with no arguments.
	 */
	public String compile() {
		return "Usage: jasper:compile <jrxmlPath> [outputPath]";
	}

	/**
	 * Compiles a {@code .jrxml} file to a sibling {@code .jasper} file.
	 *
	 * @param jrxmlPath path to the source {@code .jrxml} file
	 * @return compilation summary message
	 * @throws JRException if JasperReports compilation or verification fails
	 */
	public String compile(String jrxmlPath) throws JRException {
		return compile(jrxmlPath, null);
	}

	/**
	 * Compiles a {@code .jrxml} file to {@code outputPath} (either a target {@code .jasper} file path
	 * or an existing output directory; defaults to a sibling {@code .jasper} file when omitted).
	 *
	 * @param jrxmlPath path to the source {@code .jrxml} file
	 * @param outputPath optional destination {@code .jasper} file path or directory
	 * @return compilation summary message
	 * @throws JRException if JasperReports compilation or verification fails
	 */
	public String compile(String jrxmlPath, String outputPath) throws JRException {
		if (jrxmlPath == null || jrxmlPath.isBlank()) {
			throw new IllegalArgumentException(compile());
		}

		File jrxmlFile = new File(jrxmlPath.trim());
		if (!jrxmlFile.isFile()) {
			throw new IllegalArgumentException("JRXML file not found: " + jrxmlFile.getAbsolutePath());
		}

		File targetFile;
		if (outputPath == null || outputPath.isBlank()) {
			targetFile = JasperCompilerUtil.resolveDefaultOutputFile(jrxmlFile);
		} else {
			File candidate = new File(outputPath.trim());
			if (candidate.isDirectory()) {
				targetFile = new File(candidate, JasperCompilerUtil.resolveDefaultOutputFile(jrxmlFile).getName());
			} else {
				targetFile = candidate;
			}
		}

		JasperReport compiled = JasperCompilerUtil.compileReport(jrxmlFile, targetFile);
		return "Compiled " + jrxmlFile.getAbsolutePath() + " -> " + targetFile.getAbsolutePath()
				+ " (report: " + compiled.getName() + ")";
	}
}

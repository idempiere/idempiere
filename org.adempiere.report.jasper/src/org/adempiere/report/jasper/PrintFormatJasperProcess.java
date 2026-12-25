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
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.FileTime;
import java.util.Comparator;
import java.util.logging.Level;
import java.util.stream.Stream;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.report.jasper.PrintFormatToJasperConverter.ConversionResult;
import org.compiere.model.MProcessPara;
import org.compiere.model.MRole;
import org.compiere.print.MPrintFormat;
import org.compiere.process.ProcessInfoParameter;
import org.compiere.process.SvrProcess;
import org.compiere.util.CLogger;
import org.compiere.util.Env;
import org.compiere.util.Msg;

import net.sf.jasperreports.engine.JRException;

/**
 * Process to generate JasperReports JRXML design file(s) and compiled {@code .jasper}
 * binary file(s) from an {@link MPrintFormat}.
 * Can be invoked from the Print Format window toolbar (using {@code Record_ID})
 * or as a standalone menu process (using {@code AD_PrintFormat_ID} parameter).
 * <p>
 * Generated files are written under a {@code pf_jasper_*} directory in {@code java.io.tmpdir}
 * so async downloads and {@link org.compiere.process.ProcessInfo#getExportFile()} consumers
 * can read them after {@link #doIt()} returns. Stale {@code pf_jasper_*} directories older
 * than {@link #TEMP_RETENTION_MILLIS} are pruned automatically on each execution, and newly
 * created files/directories are also marked {@link File#deleteOnExit()}.
 */
public class PrintFormatJasperProcess extends SvrProcess {

	/** Prefix for temporary export directories created under {@code java.io.tmpdir}. */
	public static final String TEMP_DIR_PREFIX = "pf_jasper_";

	/** Retention period (1 hour) before stale {@code pf_jasper_*} temp directories are pruned. */
	public static final long TEMP_RETENTION_MILLIS = 60L * 60L * 1000L;

	private static final CLogger s_log = CLogger.getCLogger(PrintFormatJasperProcess.class);

	private int p_AD_PrintFormat_ID = 0;

	@Override
	protected void prepare() {
		ProcessInfoParameter[] params = getParameter();
		for (ProcessInfoParameter para : params) {
			String name = para.getParameterName();
			if (para.getParameter() == null) {
				continue;
			}
			if (MPrintFormat.COLUMNNAME_AD_PrintFormat_ID.equals(name)) {
				p_AD_PrintFormat_ID = para.getParameterAsInt();
			} else {
				MProcessPara.validateUnknownParameter(getProcessInfo().getAD_Process_ID(), para);
			}
		}
	}

	@Override
	protected String doIt() throws Exception {
		int printFormatId = p_AD_PrintFormat_ID > 0 ? p_AD_PrintFormat_ID : getRecord_ID();
		if (printFormatId <= 0) {
			throw new AdempiereException(getMessageOrDefault("PrintFormatRequired", "Print Format is required"));
		}

		MPrintFormat printFormat = new MPrintFormat(getCtx(), printFormatId, get_TrxName());
		if (printFormat.get_ID() <= 0) {
			throw new AdempiereException(getMessageOrDefault("PrintFormatRequired", "Print Format is required")
					+ " (AD_PrintFormat_ID=" + printFormatId + ")");
		}
		int clientId = Env.getAD_Client_ID(getCtx());
		if (printFormat.getAD_Client_ID() != 0 && printFormat.getAD_Client_ID() != clientId) {
			throw new AdempiereException(getMessageOrDefault("AccessTableNoView", "Access denied to Print Format"));
		}
		MRole role = MRole.getDefault(getCtx(), false);
		if (role == null || !role.isTableAccess(MPrintFormat.Table_ID, true)
				|| (printFormat.getAD_Table_ID() > 0 && !role.isTableAccess(printFormat.getAD_Table_ID(), true))) {
			throw new AdempiereException(getMessageOrDefault("AccessTableNoView", "Access denied to Print Format"));
		}

		if (log.isLoggable(Level.INFO)) {
			log.info("Generating JasperReports design for Print Format: " + printFormat.getName());
		}

		String tmpRoot = System.getProperty("java.io.tmpdir");
		if (tmpRoot != null && !tmpRoot.isEmpty()) {
			cleanupStaleTempDirs(Paths.get(tmpRoot), TEMP_RETENTION_MILLIS);
		}

		PrintFormatToJasperConverter converter = new PrintFormatToJasperConverter();
		ConversionResult result = converter.convert(getCtx(), printFormat, get_TrxName());

		File tempDir = Files.createTempDirectory(TEMP_DIR_PREFIX + printFormat.get_ID() + "_").toFile();
		File outputFile;
		try {
			outputFile = result.writeCompiledOutputFile(tempDir);
		} catch (JRException e) {
			deleteRecursively(tempDir.toPath());
			String detail = JasperCompilerUtil.formatCompileError(e);
			log.log(Level.WARNING, "Failed to compile generated JRXML for " + printFormat.getName() + ": " + detail, e);
			throw new AdempiereException(getMessageOrDefault("JasperCompileFailed", "Failed to compile generated JRXML")
					+ ": " + detail, e);
		} catch (Exception e) {
			deleteRecursively(tempDir.toPath());
			throw e;
		}
		tempDir.deleteOnExit();
		outputFile.deleteOnExit();

		getProcessInfo().setExportFile(outputFile);
		if (processUI != null) {
			processUI.download(outputFile);
		}

		String msg = Msg.getMsg(getCtx(), "JasperDesignCreated", new Object[] { outputFile.getName() });
		if (msg == null || msg.equals("JasperDesignCreated")) {
			return "Jasper report design created: " + outputFile.getName();
		}
		return msg;
	}

	/**
	 * Best-effort cleanup of stale {@code pf_jasper_*} directories under {@code rootDir}
	 * whose last-modified timestamp is older than {@code retentionMillis}.
	 */
	public static void cleanupStaleTempDirs(Path rootDir, long retentionMillis) {
		if (rootDir == null || !Files.isDirectory(rootDir)) {
			return;
		}
		long cutoffMillis = System.currentTimeMillis() - Math.max(0L, retentionMillis);
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(rootDir, TEMP_DIR_PREFIX + "*")) {
			for (Path entry : stream) {
				if (!Files.isDirectory(entry)) {
					continue;
				}
				try {
					FileTime lastModified = Files.getLastModifiedTime(entry);
					if (lastModified.toMillis() < cutoffMillis) {
						deleteRecursively(entry);
					}
				} catch (IOException e) {
					s_log.log(Level.FINE, "Failed to clean up stale temp directory: " + entry, e);
				}
			}
		} catch (IOException e) {
			s_log.log(Level.FINE, "Failed to scan temp directory for stale pf_jasper_ folders: " + rootDir, e);
		}
	}

	private static void deleteRecursively(Path dir) {
		if (dir == null || !Files.exists(dir)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(dir)) {
			walk.sorted(Comparator.reverseOrder()).forEach(path -> {
				try {
					Files.deleteIfExists(path);
				} catch (IOException e) {
					s_log.log(Level.FINE, "Failed to delete temp path: " + path, e);
				}
			});
		} catch (IOException e) {
			s_log.log(Level.FINE, "Failed to walk temp directory for deletion: " + dir, e);
		}
	}

	private String getMessageOrDefault(String key, String fallback) {
		String msg = Msg.getMsg(getCtx(), key);
		return (msg == null || msg.equals(key)) ? fallback : msg;
	}
}

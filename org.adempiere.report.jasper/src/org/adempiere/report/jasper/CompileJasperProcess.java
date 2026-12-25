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
import java.util.Locale;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.adempiere.exceptions.AdempiereException;
import org.compiere.model.MProcessPara;
import org.compiere.model.MSysConfig;
import org.compiere.process.ProcessInfoParameter;
import org.compiere.process.SvrProcess;
import org.compiere.util.CLogger;
import org.compiere.util.Env;
import org.compiere.util.Msg;

import net.sf.jasperreports.engine.JRException;

/**
 * Process to compile an uploaded JasperReports {@code .jrxml} file into a verified {@code .jasper} binary.
 * <p>
 * Accepts a {@link org.compiere.util.DisplayType#FileName} upload parameter ({@code FileName}) and validates
 * that the staged file resides inside {@code java.io.tmpdir} (preventing arbitrary server-side filesystem
 * reads) and has a {@code .jrxml} extension.
 * <p>
 * Compiled {@code .jasper} files are written under a {@code compile_jasper_*} directory in
 * {@code java.io.tmpdir} so async downloads and {@link org.compiere.process.ProcessInfo#getExportFile()}
 * consumers can read them after {@link #doIt()} returns. Stale {@code compile_jasper_*} directories older
 * than {@link #TEMP_RETENTION_MILLIS} are pruned automatically on each execution, and newly created
 * files/directories are also marked {@link File#deleteOnExit()}.
 */
public class CompileJasperProcess extends SvrProcess {

	/** Process parameter name for the uploaded JRXML file ({@code DisplayType.FileName}). */
	public static final String PARAM_FILE_NAME = "FileName";

	/** Prefix for temporary export directories created under {@code java.io.tmpdir}. */
	public static final String TEMP_DIR_PREFIX = "compile_jasper_";

	/** Retention period (1 hour) before stale {@code compile_jasper_*} temp directories are pruned. */
	public static final long TEMP_RETENTION_MILLIS = 60L * 60L * 1000L;

	private static final CLogger s_log = CLogger.getCLogger(CompileJasperProcess.class);

	private String p_FileName;

	@Override
	protected void prepare() {
		ProcessInfoParameter[] params = getParameter();
		for (ProcessInfoParameter para : params) {
			String name = para.getParameterName();
			if (para.getParameter() == null) {
				continue;
			}
			if (PARAM_FILE_NAME.equals(name)) {
				p_FileName = para.getParameterAsString();
			} else {
				MProcessPara.validateUnknownParameter(getProcessInfo().getAD_Process_ID(), para);
			}
		}
	}

	@Override
	protected String doIt() throws Exception {
		File inputFile = validateStagedJrxmlFile(p_FileName);

		if (log.isLoggable(Level.INFO)) {
			log.info("Compiling JasperReports JRXML file: " + inputFile.getName());
		}

		String tmpRoot = System.getProperty("java.io.tmpdir");
		if (tmpRoot != null && !tmpRoot.isEmpty()) {
			cleanupStaleTempDirs(Paths.get(tmpRoot), TEMP_RETENTION_MILLIS);
		}

		String uploadPrefix = MSysConfig.getValue(MSysConfig.UPLOAD_TEMP_FILENAME_PREFIX, "idempiere",
				Env.getAD_Client_ID(getCtx()));
		String outputFileName = deriveOutputFileName(inputFile.getName(), uploadPrefix);

		File tempDir = Files.createTempDirectory(TEMP_DIR_PREFIX).toFile();
		File outputFile = new File(tempDir, outputFileName);
		try {
			JasperCompilerUtil.compileReport(inputFile, outputFile);
		} catch (JRException e) {
			deleteRecursively(tempDir.toPath());
			String detail = JasperCompilerUtil.formatCompileError(e);
			log.log(Level.WARNING, "Failed to compile JRXML " + inputFile.getName() + ": " + detail, e);
			throw new AdempiereException(getMessageOrDefault("JasperCompileFailed", "Failed to compile JRXML")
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

		String msg = Msg.getMsg(getCtx(), "JasperReportCompiled", new Object[] { outputFile.getName() });
		if (msg == null || msg.equals("JasperReportCompiled")) {
			return "Jasper report compiled: " + outputFile.getName();
		}
		return msg;
	}

	/**
	 * Validates that {@code fileName} points to an existing regular {@code .jrxml} file located
	 * inside {@code java.io.tmpdir} (resolving symlinks and relative segments via {@link Path#toRealPath}).
	 *
	 * @param fileName staged upload file path from {@code DisplayType.FileName}
	 * @return validated canonical {@link File}
	 */
	public static File validateStagedJrxmlFile(String fileName) {
		if (fileName == null || fileName.isBlank()) {
			throw new AdempiereException("JRXML file is required");
		}
		String tmpRootProp = System.getProperty("java.io.tmpdir");
		if (tmpRootProp == null || tmpRootProp.isBlank()) {
			throw new AdempiereException("Temporary upload directory is not configured");
		}

		Path tmpRoot;
		try {
			tmpRoot = Paths.get(tmpRootProp).toRealPath();
		} catch (IOException e) {
			tmpRoot = Paths.get(tmpRootProp).toAbsolutePath().normalize();
		}

		Path candidate;
		try {
			candidate = Paths.get(fileName.trim());
		} catch (Exception e) {
			throw new AdempiereException("Invalid JRXML file path: " + fileName, e);
		}

		if (!Files.exists(candidate)) {
			throw new AdempiereException("Uploaded JRXML file does not exist: " + candidate.getFileName());
		}

		Path realPath;
		try {
			realPath = candidate.toRealPath();
		} catch (IOException e) {
			throw new AdempiereException("Unable to resolve uploaded JRXML file: " + candidate.getFileName(), e);
		}

		if (!realPath.startsWith(tmpRoot)) {
			throw new AdempiereException("File must be an uploaded .jrxml file within the temporary upload directory");
		}
		if (!Files.isRegularFile(realPath)) {
			throw new AdempiereException("Uploaded JRXML path is not a regular file: " + realPath.getFileName());
		}

		String resolvedName = realPath.getFileName().toString();
		if (!resolvedName.toLowerCase(Locale.ROOT).endsWith(".jrxml")) {
			throw new AdempiereException("Uploaded file must have a .jrxml extension: " + resolvedName);
		}
		return realPath.toFile();
	}

	/**
	 * Derives a clean {@code .jasper} output filename from the staged upload filename,
	 * stripping the {@link MSysConfig#UPLOAD_TEMP_FILENAME_PREFIX} + random digits prefix
	 * added by {@code WFilenameEditor} when present.
	 */
	public static String deriveOutputFileName(String stagedFileName, String uploadPrefix) {
		String name = stagedFileName != null ? stagedFileName : "";
		if (uploadPrefix != null && !uploadPrefix.isEmpty()) {
			Matcher matcher = Pattern.compile("^" + Pattern.quote(uploadPrefix) + "_?\\d+_(.+)$").matcher(name);
			if (matcher.matches()) {
				name = matcher.group(1);
			}
		}
		if (name.toLowerCase(Locale.ROOT).endsWith(".jrxml")) {
			name = name.substring(0, name.length() - ".jrxml".length());
		}
		name = name.replace('/', '_').replace('\\', '_').trim();
		if (name.isEmpty()) {
			name = "report";
		}
		return name + ".jasper";
	}

	/**
	 * Best-effort cleanup of stale {@code compile_jasper_*} directories under {@code rootDir}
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
			s_log.log(Level.FINE, "Failed to scan temp directory for stale compile_jasper_ folders: " + rootDir, e);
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

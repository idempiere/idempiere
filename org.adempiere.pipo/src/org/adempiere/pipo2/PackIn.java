/******************************************************************************
 * Product: Adempiere ERP & CRM Smart Business Solution                       *
 * Copyright (C) 1999-2006 Adempiere, Inc. All Rights Reserved.                *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 *
 * Copyright (C) 2005 Robert KLEIN.  robeklein@hotmail.com
 *
 *****************************************************************************/

package org.adempiere.pipo2;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

import org.adempiere.exceptions.AdempiereException;
import org.compiere.model.BatchInsert;
import org.compiere.model.MSysConfig;
import org.compiere.model.PO;
import org.compiere.model.X_AD_Package_Imp_Backup;
import org.compiere.model.X_AD_Package_Imp_Detail;
import org.compiere.model.X_AD_Package_Imp_Proc;
import org.compiere.util.CLogger;
import org.compiere.util.Trx;
import org.compiere.util.TrxEventListener;

/**
 * IntPackIn Tool.
 *
 * @author: Robert KLEIN. robeklein@hotmail.com
 */
public class PackIn {

	/** Logger */
	private static final CLogger log = CLogger.getCLogger(PackIn.class);
	//update system maintain dictionary, default to false
	private boolean m_UpdateDictionary = false;
	private String m_packageDirectory = null;

	private Map<String,Integer> tableCache = new HashMap<String,Integer>();
	private Map<String,Integer> columnCache = new HashMap<String,Integer>();
	private String packageName = null;
	private String packageVersion = null;
	private PackInNotifier notifier = new PackInNotifier(this);
	private X_AD_Package_Imp_Proc packinProc;
	private PackInHandler handler;
	private int adPackageImpId = 0;

	private List<X_AD_Package_Imp_Detail> importDetails;
	private List<X_AD_Package_Imp_Backup> importBackups;
	private boolean success = false;

	public PackIn() {
		super();
	}

	/**
	 * add to table id cache
	 * @param tableName
	 * @param tableId
	 */
	public void addTable(String tableName, int tableId) {
		tableCache.put(tableName, tableId);
	}

	/**
	 * Find table id from cache
	 * @param tableName
	 * @return tableId
	 */
	public int getTableId(String tableName) {
		if (tableCache.containsKey(tableName))
			return tableCache.get(tableName).intValue();
		else
			return 0;
	}

	/**
	 * add to column id cache
	 * @param tableName
	 * @param columnName
	 * @param columnId
	 */
	public void addColumn(String tableName, String columnName, int columnId) {
		columnCache.put(tableName+"."+columnName, columnId);
	}

	/**
	 * find column id from cache
	 * @param tableName
	 * @param columnName
	 * @return column id
	 */
	public int getColumnId(String tableName, String columnName) {
		String key = tableName+"."+columnName;
		if (columnCache.containsKey(key))
			return columnCache.get(key).intValue();
		else
			return 0;
	}

	/**
	 * Uses PackInHandler to update AD.
	 *
	 * @param fileName xml file to read
	 * @return status message
	 */
	public String importXML(String fileName, Properties ctx, String trxName) throws Exception {
		if (log.isLoggable(Level.INFO)) log.info("importXML:" + fileName);
		File in = new File(fileName);
		if (!in.exists()) {
			String msg = "File does not exist: " + fileName;
			if (log.isLoggable(Level.SEVERE)) log.info("importXML:" + msg);
			throw new AdempiereException(msg);
		}
		try (FileInputStream input = new FileInputStream(in)) {
			if (fileName.endsWith(".json"))
				return importDataPack(input, ctx, trxName, "json");
			if (fileName.endsWith(".yaml") || fileName.endsWith(".yml"))
				return importDataPack(input, ctx, trxName, "yaml");
			return importXML(input, ctx, trxName);
		} catch (Exception e) {
			log.log(Level.SEVERE, "importXML:", e);
			throw e;
		}
	}

	public void addImportDetail(X_AD_Package_Imp_Detail importDetail) {
		importDetails.add(importDetail);
	}

	public void addImportBackup(X_AD_Package_Imp_Backup importBackup) {
		importBackups.add(importBackup);
	}

	private void saveImportDetails(String trxName) {
		if (importDetails != null && !importDetails.isEmpty()) {
			BatchInsert<X_AD_Package_Imp_Detail> detailBatch = new BatchInsert<>(X_AD_Package_Imp_Detail.class);
			for (X_AD_Package_Imp_Detail importDetail : importDetails) {
				if (importDetail.is_new()) {
					detailBatch.add(importDetail);
				} else if (importDetail.is_Changed()) {
					importDetail.saveEx();
				}
			}
			if (!detailBatch.isEmpty()) {
				detailBatch.executeBatch(trxName);
			}
			importDetails.clear();
		}
		if (importBackups != null && !importBackups.isEmpty()) {
			BatchInsert<X_AD_Package_Imp_Backup> backupBatch = new BatchInsert<>(X_AD_Package_Imp_Backup.class);
			for (X_AD_Package_Imp_Backup importBackup : importBackups) {
				if (importBackup.is_new()) {
					backupBatch.add(importBackup);
				} else if (importBackup.is_Changed()) {
					importBackup.saveEx();
				}
			}
			if (!backupBatch.isEmpty()) {
				backupBatch.executeBatch(trxName);
			}
			importBackups.clear();
		}
	}

	/**
	 * Flush any buffered import details, backups and deferred change logs into the given transaction.
	 * Safe to call multiple times (e.g. before intermediate DDL commits).
	 * @param trxName transaction name
	 */
	public void flushDeferredWrites(String trxName) {
		saveImportDetails(trxName);
		PO.flushDeferredChangeLogBatch();
	}

	private TrxEventListener createBeforeCommitFlushListener() {
		return new TrxEventListener() {
			@Override
			public void beforeCommit(Trx trx) {
				flushDeferredWrites(trx.getTrxName());
			}

			@Override
			public void afterCommit(Trx trx, boolean success) {
			}

			@Override
			public void afterRollback(Trx trx, boolean success) {
			}

			@Override
			public void afterClose(Trx trx) {
			}
		};
	}
	
	/**
	 *
	 * @param input
	 * @param ctx
	 * @param trxName
	 * @return status message
	 */
	public String importXML(InputStream input, Properties ctx, String trxName) {
		PackInHandler handler = new PackInHandler();
		this.handler = handler;
		Trx trx = null;
		TrxEventListener flushListener = null;
		try {
			log.info("starting");
			// initialize per-import caches
			IDFinder.initIDCache();
			POFinder.initUUIDCache(ctx, trxName);
			PO.beginDeferredChangeLogBatch(trxName);
			importDetails = new ArrayList<X_AD_Package_Imp_Detail>();
			importBackups = new ArrayList<X_AD_Package_Imp_Backup>();

			PIPOContext context = new PIPOContext();
			context.trx = Trx.get(trxName, true);
			trx = context.trx;
			if (trx != null) {
				flushListener = createBeforeCommitFlushListener();
				trx.addTrxEventListener(flushListener);
			}
			context.packIn = this;
			context.ctx = ctx;
			context.ctx.setProperty("isHandleTranslations", MSysConfig.getValue(MSysConfig.TWOPACK_HANDLE_TRANSLATIONS));
			handler.setCtx(context);
			handler.setProcess(this);
			SAXParserFactory factory = SAXParserFactory.newInstance();
			SAXParser parser = factory.newSAXParser();
			String msg = "Start Parser";
			log.info(msg);
			parser.parse(input, handler);
			flushDeferredWrites(trxName);
			msg = "End Parser";
			log.info(msg);
			msg = "Processed="+handler.getElementsProcessed()+" Un-Resolved="+handler.getUnresolvedCount();
			getNotifier().addStatusLine(msg);
			if (handler.getUnresolvedCount() > 0)
				throw new AdempiereException("Unresolved elements");
			return msg;
		} catch (Exception e) {
			log.log(Level.SEVERE, "importXML:", e);
			getNotifier().addException(e);
			handler.markImportFailed();
			throw new RuntimeException(e.getLocalizedMessage(), e);
		} finally {
			if (trx != null && flushListener != null) {
				trx.removeTrxEventListener(flushListener);
			}
			PO.endDeferredChangeLogBatch(false);
			IDFinder.clearIDCache();
			POFinder.clearUUIDCache();
		}
	}

	/**
	 * Import a 2Pack from a JSON or YAML input stream by replaying synthetic SAX
	 * events into the existing PackInHandler.
	 * @param input stream of the JSON or YAML file
	 * @param format "json" or "yaml"
	 */
	public String importDataPack(InputStream input, Properties ctx, String trxName, String format) {
		PackInHandler handler = new PackInHandler();
		this.handler = handler;
		Trx trx = null;
		TrxEventListener flushListener = null;
		try {
			log.info("starting data pack import, format=" + format);
			IDFinder.initIDCache();
			POFinder.initUUIDCache(ctx, trxName);
			PO.beginDeferredChangeLogBatch(trxName);
			importDetails = new ArrayList<X_AD_Package_Imp_Detail>();
			importBackups = new ArrayList<X_AD_Package_Imp_Backup>();

			PIPOContext context = new PIPOContext();
			context.trx = Trx.get(trxName, true);
			trx = context.trx;
			if (trx != null) {
				flushListener = createBeforeCommitFlushListener();
				trx.addTrxEventListener(flushListener);
			}
			context.packIn = this;
			context.ctx = ctx;
			context.ctx.setProperty("isHandleTranslations", MSysConfig.getValue(MSysConfig.TWOPACK_HANDLE_TRANSLATIONS));
			handler.setCtx(context);
			handler.setProcess(this);

			DataPackInReader reader = new DataPackInReader(handler, format);
			reader.read(input);

			flushDeferredWrites(trxName);
			String msg = "Processed=" + handler.getElementsProcessed()
					+ " Un-Resolved=" + handler.getUnresolvedCount();
			getNotifier().addStatusLine(msg);
			if (handler.getUnresolvedCount() > 0)
				throw new AdempiereException("Unresolved elements");
			return msg;
		} catch (Exception e) {
			log.log(Level.SEVERE, "importDataPack:", e);
			getNotifier().addException(e);
			handler.markImportFailed();
			throw new RuntimeException(e.getLocalizedMessage(), e);
		} finally {
			if (trx != null && flushListener != null) {
				trx.removeTrxEventListener(flushListener);
			}
			PO.endDeferredChangeLogBatch(false);
			IDFinder.clearIDCache();
			POFinder.clearUUIDCache();
		}
	}

	public String getPackageDirectory() {
		return m_packageDirectory;
	}

	public void setPackageDirectory(String packageDirectory) {
		m_packageDirectory = packageDirectory;
	}

	public boolean isUpdateDictionary() {
		return m_UpdateDictionary;
	}

	public void setUpdateDictionary(boolean updateDictionary) {
		m_UpdateDictionary = updateDictionary;
	}

	public byte[] readBlob(String fileName) throws IOException {
		File file = new File(m_packageDirectory+File.separator+"blobs"+File.separator, fileName);
		try (FileInputStream fis = new FileInputStream(file)) {
			return fis.readAllBytes();
		}
	}

	public File[] readFilesFromBlob(String fileName) throws IOException {
		ZipFile zf = new ZipFile(m_packageDirectory+File.separator+"blobs"+File.separator+fileName);
		Enumeration<?> e = zf.entries();
		ArrayList<File> files = new ArrayList<File>();
		File[] retValue = null;
		try (zf) {
			while (e.hasMoreElements()) {
				ZipEntry ze = (ZipEntry) e.nextElement();
				File file = new File(m_packageDirectory, ze.getName());
				if (!file.toPath().normalize().startsWith(m_packageDirectory)) {
					throw new AdempiereException("Bad zip entry: " + ze.getName());
				}
				try (
				FileOutputStream fout = new FileOutputStream(file);
				InputStream in = zf.getInputStream(ze);
				) {
					in.transferTo(fout);
				}
				files.add(file);
			}
			retValue = new File[files.size()];	
			files.toArray(retValue);
		}
		return retValue;
	}

	/**
	 * @return package name
	 */
	public String getPackageName() {
		return packageName;
	}

	/**
	 *
	 * @param packageName
	 */
	public void setPackageName(String packageName) {
		this.packageName = packageName;
	}

	/**
	 * @return package Version
	 */
	public String getPackageVersion() {
		return packageVersion;
	}

	/**
	 *
	 * @param packageVersion
	 */
	public void setPackageVersion(String packageVersion) {
		this.packageVersion = packageVersion;
	}

	public PackInNotifier getNotifier() {
		return notifier;
	}

	public X_AD_Package_Imp_Proc getAD_Package_Imp_Proc() {
		if (packinProc.getAD_Package_Imp_Proc_ID() == 0)
			packinProc.saveEx(); // we need the ID to set
		return packinProc;
	}

	public void setAD_Package_Imp_Proc(X_AD_Package_Imp_Proc packinProc) {
		this.packinProc = packinProc;
	}

	/**
	 * @return AD_Package_Imp_ID of the record created for the current import
	 */
	public int getAD_Package_Imp_ID() {
		return adPackageImpId;
	}

	/**
	 * @param adPackageImpId AD_Package_Imp_ID of the record created for the current import
	 */
	public void setAD_Package_Imp_ID(int adPackageImpId) {
		this.adPackageImpId = adPackageImpId;
	}

	/**
	 * Mark the import as failed, the PK_Status of the AD_Package_Imp and AD_Package_Imp_Inst
	 * records is set to Import Failed. To be called by the import entry points when the
	 * import or the commit of the import transaction fails.
	 */
	public void markImportFailed() {
		if (handler != null)
			handler.markImportFailed();
	}

	public void setSuccess(boolean success) {
		this.success = success;
	}

	public boolean isSuccess() {
		return success;
	}

} // PackIn

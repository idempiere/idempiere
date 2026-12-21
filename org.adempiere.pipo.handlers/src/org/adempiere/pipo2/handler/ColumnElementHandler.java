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
 * Copyright (C) 2005 Robert Klein. robeklein@hotmail.com
 * Contributor(s): Low Heng Sin hengsin@avantz.com
 *****************************************************************************/
package org.adempiere.pipo2.handler;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

import javax.xml.transform.sax.TransformerHandler;
import org.adempiere.pipo2.IPackSerializer;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.pipo2.AbstractElementHandler;
import org.adempiere.pipo2.Element;
import org.adempiere.pipo2.ElementHandler;
import org.adempiere.pipo2.PIPOContext;
import org.adempiere.pipo2.PackInMetaDataCache;
import org.adempiere.pipo2.PackOut;
import org.adempiere.pipo2.PoExporter;
import org.adempiere.pipo2.PoFiller;
import org.adempiere.pipo2.exception.DatabaseAccessException;
import org.adempiere.pipo2.exception.POSaveFailedException;
import org.compiere.model.I_AD_Column;
import org.compiere.model.I_AD_Table;
import org.compiere.model.I_AD_TableAttribute;
import org.compiere.model.MColumn;
import org.compiere.model.MPackageImpDetail;
import org.compiere.model.MSysConfig;
import org.compiere.model.MTable;
import org.compiere.model.X_AD_Column;
import org.compiere.model.X_AD_Element;
import org.compiere.model.X_AD_Package_Imp_Detail;
import org.compiere.util.DB;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.Trx;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.AttributesImpl;

public class ColumnElementHandler extends AbstractElementHandler {

	public void startElement(PIPOContext ctx, Element element)
			throws SAXException {
		String entitytype = getStringValue(element, "EntityType");
		if (isProcessElement(ctx.ctx, entitytype)) {
			if (isParentDefer(element, I_AD_Table.Table_Name)) {
				element.defer = true;
				return;
			}

			List<String> excludes = defaultExcludeList(X_AD_Column.Table_Name);
			String columnName = getStringValue(element, "ColumnName", excludes);

			MColumn mColumn = findPO(ctx, element);
			if (mColumn == null) {
				mColumn = new MColumn(ctx.ctx, 0, getTrxName(ctx));
			}

			// column name is not part of an incremental 2pack when it has not been changed
			if (columnName != null || mColumn.is_new())
				mColumn.setColumnName(columnName);
			mColumn.setIsSyncDatabase(getStringValue(element, "IsSyncDatabase", excludes));

			PoFiller filler = new PoFiller(ctx, mColumn, element, this);
			List<String> notfounds = filler.autoFill(excludes);
			if (notfounds.size() > 0) {
				element.defer = true;
				element.unresolved = notfounds.toString();
				return;
			}

			if (   !mColumn.is_new()
				&& mColumn.is_ValueChanged(MColumn.COLUMNNAME_FieldLength)
				&& mColumn.getFieldLength() < mColumn.get_ValueOldAsInt(MColumn.COLUMNNAME_FieldLength)
				) {
				// IDEMPIERE-1518 2Pack should not try to reduce column size
				mColumn.setFieldLength(mColumn.get_ValueOldAsInt(MColumn.COLUMNNAME_FieldLength));
			}

			if (!mColumn.is_new() && !mColumn.is_Changed()) {
				boolean syncDatabase = "Y".equalsIgnoreCase(getStringValue(element, "IsSyncDatabase"));
				if (syncDatabase) {
					deferFK(element, mColumn);
					if (ctx.deferredCreateTables.contains(mColumn.getAD_Table_ID())) {
						queuePendingColumnSync(ctx, mColumn, "Sync", false);
					} else {
						syncColumn(ctx, mColumn, "Sync", false);
					}
				}
				element.recordId = mColumn.getAD_Column_ID();
				return;
			}
			
			X_AD_Package_Imp_Detail impDetail = createImportDetail(ctx, element.qName, X_AD_Column.Table_Name, X_AD_Column.Table_ID);
			String action = null;
			if (!mColumn.is_new()) {
				backupRecord(ctx, impDetail.getAD_Package_Imp_Detail_ID(), "AD_Column", mColumn);
				action = MPackageImpDetail.ACTION_UPDATE;
			} else {
				action = MPackageImpDetail.ACTION_INSERT;
			}

			// Setup Element.
			if (mColumn.getAD_Element_ID() == 0) {
				X_AD_Element adElement = new X_AD_Element(ctx.ctx, 0, getTrxName(ctx));
				adElement.setColumnName(mColumn.getColumnName());
				adElement.setEntityType(mColumn.getEntityType());
				adElement.setPrintName(mColumn.getColumnName());
				adElement.setName(mColumn.getColumnName());
				adElement.saveEx();
				X_AD_Package_Imp_Detail eleDetail = createImportDetail(ctx, "Element", X_AD_Element.Table_Name,
						X_AD_Element.Table_ID);
				logImportDetail(ctx, eleDetail, 1, mColumn.getColumnName(), adElement
						.getAD_Element_ID(), adElement.get_UUID(), MPackageImpDetail.ACTION_INSERT);
				mColumn.setAD_Element_ID(adElement.getAD_Element_ID());
			}

			boolean recreateColumn = (mColumn.is_new()
					|| mColumn.is_ValueChanged(X_AD_Column.COLUMNNAME_AD_Reference_ID)
					|| mColumn.is_ValueChanged(X_AD_Column.COLUMNNAME_FieldLength)
					|| mColumn.is_ValueChanged(X_AD_Column.COLUMNNAME_ColumnName)
					|| mColumn.is_ValueChanged(X_AD_Column.COLUMNNAME_FKConstraintName)
					|| mColumn.is_ValueChanged(X_AD_Column.COLUMNNAME_FKConstraintType)
					|| mColumn.is_ValueChanged(X_AD_Column.COLUMNNAME_IsMandatory));

			//ignore fieldlength change for clob and lob
			if (!mColumn.is_ValueChanged("AD_Reference_ID") && mColumn.is_ValueChanged("FieldLength")) {
				if (DisplayType.isLOB(mColumn.getAD_Reference_ID())) {
					recreateColumn = false;
				}
			}

			// changed default ??
			// m_Column.is_ValueChanged("DefaultValue") doesn't work well with
			// nulls
			if (!recreateColumn) {
				String oldDefault = (String) mColumn
						.get_ValueOld("DefaultValue");
				String newDefault = mColumn.getDefaultValue();
				if (oldDefault != null && oldDefault.length() == 0)
					oldDefault = null;
				if (newDefault != null && newDefault.length() == 0)
					newDefault = null;
				if ((oldDefault == null && newDefault != null)
						|| (oldDefault != null && newDefault == null)) {
					recreateColumn = true;
				} else if (oldDefault != null && newDefault != null) {
					if (!oldDefault.equals(newDefault))
						recreateColumn = true;
				}
			}

			// Don't create database column for virtual columns
			boolean syncDatabase = "Y".equalsIgnoreCase(getStringValue(element, "IsSyncDatabase"));
			if (recreateColumn) {
				if (mColumn.isVirtualColumn() || !syncDatabase)
					recreateColumn = false;
			}

			if (mColumn.save(getTrxName(ctx)) == true) {
				logImportDetail(ctx, impDetail, 1, mColumn.getName(), mColumn
						.get_ID(), mColumn.get_UUID(), action);
				element.recordId = mColumn.getAD_Column_ID();
			} else {
				logImportDetail(ctx, impDetail, 0, mColumn.getName(), mColumn
						.get_ID(), mColumn.get_UUID(), action);
				throw new POSaveFailedException("Failed to save column " + mColumn.getName());
			}

			if (mColumn.isActive() && (recreateColumn || syncDatabase)) {
				deferFK(element, mColumn);
				if (ctx.deferredCreateTables.contains(mColumn.getAD_Table_ID())) {
					queuePendingColumnSync(ctx, mColumn, action, recreateColumn);
				} else {
					syncColumn(ctx, mColumn, action, recreateColumn);
				}
			}
		} else {
			element.skip = true;
		}
	}

	private void deferFK(Element element, MColumn mColumn) {
		try {
			String foreignTable = mColumn.getReferenceTableName();
			if (foreignTable != null && ! "AD_Ref_List".equals(foreignTable))
				element.deferFKColumnID = mColumn.getAD_Column_ID();
		} catch (AdempiereException e) {
			// AdempiereException thrown in mColumn.getReferenceTableName() when the table is not created yet
			element.deferFKColumnID = mColumn.getAD_Column_ID();
		}
	}

	private void queuePendingColumnSync(PIPOContext ctx, MColumn mColumn, String action, boolean recreateColumn) {
		ctx.pendingSyncColumns
				.computeIfAbsent(mColumn.getAD_Table_ID(), k -> new ArrayList<>())
				.add(new PIPOContext.PendingColumnSync(mColumn, action, recreateColumn));
	}

	void syncColumn(PIPOContext ctx, MColumn mColumn, String action,
			boolean recreateColumn) throws SAXException {
		int success = 0;
		MTable table = ctx.getTable(mColumn.getAD_Table_ID());
		if (table != null && !table.isView() && !mColumn.isVirtualColumn()) {
			success = createColumn(ctx, table, mColumn, recreateColumn);

			if (success != 0) {
				X_AD_Package_Imp_Detail  dbDetail = createImportDetail(ctx, "dbColumn", X_AD_Column.Table_Name, X_AD_Column.Table_ID);
				if (success == 1) {
					logImportDetail(ctx, dbDetail, 1, mColumn.getColumnName(),
							mColumn.get_ID(), mColumn.get_UUID(), action);
				} else {
					logImportDetail(ctx, dbDetail, 0, mColumn.getColumnName(),
							mColumn.get_ID(), mColumn.get_UUID(), action);
					throw new DatabaseAccessException("Failed to create column or related constraint for " + mColumn.getColumnName());
				}
			}
		}
	}

	/**
	 * Check if column exists in database and modify. If not create column.
	 *
	 * @param tablename
	 * @param columnname
	 * @param v_AD_Reference_ID
	 * @param v_FieldLength
	 * @param v_DefaultValue
	 * @param v_IsMandatory
	 *
	 */
	private int createColumn(PIPOContext ctx, MTable table, MColumn column, boolean doAlter) {

		String sql = null;
		Connection conn = null;
		Trx trx = Trx.get(getTrxName(ctx), true);

		try {
			// Find Column in Database (using per-import metadata cache)
			conn = trx.getConnection();
			String tableName = table.getTableName();
			String columnName = column.getColumnName();
			PackInMetaDataCache metaCache = ctx.metaDataCache;

			if (!metaCache.tableExists(conn, tableName)) {
				// table doesn't exist
				sql = table.getSQLCreate();
			} else {
				PackInMetaDataCache.ColumnMeta colMeta = metaCache.getColumn(conn, tableName, columnName);
				if (colMeta != null) {
					if (doAlter) {
						// update existing column
						sql = column.getSQLModify(table, column.isMandatory() != colMeta.notNull);
						if (DB.isOracle()) {
							// IDEMPIERE-3842 problem with oracle alter CLOB or BLOB
							int actualType = colMeta.dataType;
							if (actualType == Types.CLOB) {
								if (sql.contains(" MODIFY " + column.getColumnName() + " CLOB")) {
									// trying to make CLOB a column that is already a CLOB
									sql = sql.replaceFirst(" MODIFY " + column.getColumnName() + " CLOB", " MODIFY " + column.getColumnName());
								}
							} else if (actualType == Types.BLOB) {
								if (sql.contains(" MODIFY " + column.getColumnName() + " BLOB")) {
									// trying to make BLOB a column that is already a BLOB
									sql = sql.replaceFirst(" MODIFY " + column.getColumnName() + " BLOB", " MODIFY " + column.getColumnName());
								}
							}
						}
					}
				} else {
					// No existing column
					sql = column.getSQLAdd(table);
				}
			}

			//execute modify or add if needed
			if (sql != null && sql.trim().length() > 0) {
				log.info(sql);

				//make it consistent for oracle and postgresql
				if (MSysConfig.getBooleanValue(MSysConfig.TWOPACK_COMMIT_DDL, false)) {
					if (!trx.commit())
						return -1;
				} else if (DB.isOracle() && ctx.packIn != null) {
					ctx.packIn.flushDeferredWrites(trx.getTrxName());
				}
				
				if (sql.indexOf(DB.SQLSTATEMENT_SEPARATOR) == -1) {
					int ret = DB.executeUpdate(sql, false, trx.getTrxName());
					if (ret == -1)
						return -1;
				} else {
					String statements[] = sql.split(DB.SQLSTATEMENT_SEPARATOR);
					for (int i = 0; i < statements.length; i++) {
						if ("null".equals(statements[i]))
							continue;
						int ret = DB.executeUpdate(statements[i], false,
								trx.getTrxName());
						if (ret == -1) {
							return -1;
						}
					}
				}
				metaCache.invalidateTable(tableName);
				if (MSysConfig.getBooleanValue(MSysConfig.TWOPACK_COMMIT_DDL, false)) {
					trx.commit(true);
				}
			} else {
				return 0;
			}
		} catch (SQLException e) {
			log.log(Level.SEVERE, e.getLocalizedMessage(), e);
			trx.rollback();
			return -1;
		}

		return 1;
	}

	public void endElement(PIPOContext ctx, Element element) throws SAXException {
	}

	public void create(PIPOContext ctx, IPackSerializer document)
			throws Exception {
		int AD_Column_ID = Env.getContextAsInt(ctx.ctx,
				X_AD_Column.COLUMNNAME_AD_Column_ID);
		if (ctx.packOut.isExported(X_AD_Column.COLUMNNAME_AD_Column_ID+"|"+AD_Column_ID))
			return;

		AttributesImpl atts = new AttributesImpl();
		X_AD_Column m_Column = new X_AD_Column(ctx.ctx, AD_Column_ID,
				getTrxName(ctx));

		boolean createElement = isPackOutElement(ctx, m_Column);
		PackOut packOut = ctx.packOut;
		if (createElement)
		{
			verifyPackOutRequirement(m_Column);

			addTypeName(atts, "table");
			document.startElement(I_AD_Column.Table_Name, atts);
			createColumnBinding(ctx, document, m_Column);
		}
		packOut.getCtx().ctx.put("Table_Name", I_AD_Column.Table_Name);
		try
		{
			ElementHandler handler = packOut.getHandler(I_AD_TableAttribute.Table_Name);
			handler.packOut(packOut, document, null, m_Column.get_ID());
		}
		catch (Exception e)
		{
			if (log.isLoggable(Level.INFO))
				log.info(e.toString());
		}

		if (createElement)
			document.endElement(I_AD_Column.Table_Name);
	}

	private void createColumnBinding(PIPOContext ctx, IPackSerializer document,
			X_AD_Column m_Column) {

		PoExporter filler = new PoExporter(ctx, document, m_Column);
		List<String>excludes = defaultExcludeList(X_AD_Column.Table_Name);

		if (m_Column.getAD_Column_ID() <= PackOut.MAX_OFFICIAL_ID)
			filler.add("AD_Column_ID", new AttributesImpl());

		filler.addString("IsSyncDatabase", "Y", new AttributesImpl());
		filler.addTableReference("AD_Table_ID", "AD_Table", new AttributesImpl());
		if (filler.isExportColumn("AD_Reference_Value_ID"))
			filler.addTableReference("AD_Reference_Value_ID", "AD_Reference", new AttributesImpl());

		excludes.add("IsSyncDatabase");
		excludes.add("AD_Table_ID");
		excludes.add("AD_Reference_Value_ID");

		filler.export(excludes);
	}

	@Override
	public void packOut(PackOut packout, IPackSerializer packoutSerializer,
			TransformerHandler docHandler,
			int recordId) throws Exception {
		Env.setContext(packout.getCtx().ctx, I_AD_Column.COLUMNNAME_AD_Column_ID, recordId);
		create(packout.getCtx(), packoutSerializer);
		packout.getCtx().ctx.remove(I_AD_Column.COLUMNNAME_AD_Column_ID);
	}
}

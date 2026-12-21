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

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;

import javax.xml.transform.sax.TransformerHandler;
import org.adempiere.pipo2.IPackSerializer;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.pipo2.AbstractElementHandler;
import org.adempiere.pipo2.Element;
import org.adempiere.pipo2.ElementHandler;
import org.adempiere.pipo2.PIPOContext;
import org.adempiere.pipo2.PackIn;
import org.adempiere.pipo2.PackOut;
import org.adempiere.pipo2.PoExporter;
import org.adempiere.pipo2.PoFiller;
import org.adempiere.pipo2.exception.DatabaseAccessException;
import org.adempiere.pipo2.exception.POSaveFailedException;
import org.compiere.model.I_AD_Table;
import org.compiere.model.I_AD_TableAttribute;
import org.compiere.model.MColumn;
import org.compiere.model.MPackageImpDetail;
import org.compiere.model.MSysConfig;
import org.compiere.model.MTable;
import org.compiere.model.MTableAttributeSet;
import org.compiere.model.MTableIndex;
import org.compiere.model.MViewComponent;
import org.compiere.model.Query;
import org.compiere.model.X_AD_Column;
import org.compiere.model.X_AD_Package_Exp_Detail;
import org.compiere.model.X_AD_Package_Imp_Detail;
import org.compiere.model.X_AD_Table;
import org.compiere.process.DatabaseViewValidate;
import org.compiere.util.CacheMgt;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.Trx;
import org.compiere.util.TrxEventListener;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.AttributesImpl;

public class TableElementHandler extends AbstractElementHandler {
	private ColumnElementHandler columnHandler = new ColumnElementHandler();
	private TableIndexElementHandler tableIndexHandler = new TableIndexElementHandler();
	private ViewComponentElementHandler viewComponentHandler = new ViewComponentElementHandler();
	private TableAttributeSetElementHandler tableAttributeSetElementHandler = new TableAttributeSetElementHandler();


	private List<Integer>tables = new ArrayList<Integer>();

	public void startElement(PIPOContext ctx, Element element) throws SAXException {
		PackIn packIn = ctx.packIn;
		List<String> excludes = defaultExcludeList(X_AD_Table.Table_Name);

		String entitytype = getStringValue(element, "EntityType");
		if (isProcessElement(ctx.ctx, entitytype)) {

			MTable mTable = findPO(ctx, element);
			if (mTable == null) {
				mTable = new MTable(ctx.ctx, 0, getTrxName(ctx));
			}
						
			PoFiller filler = new PoFiller(ctx, mTable, element, this);
			List<String> notfounds = filler.autoFill(excludes);
			if (notfounds.size() > 0) {
				element.defer = true;
				element.unresolved = notfounds.toString();
				return;
			}
			
			element.recordId = mTable.getAD_Table_ID();
			if (mTable.is_new() || mTable.is_Changed()) {
				X_AD_Package_Imp_Detail impDetail = createImportDetail(ctx, element.qName, X_AD_Table.Table_Name,
						X_AD_Table.Table_ID);
				String action = null;
				if (!mTable.is_new()){
					backupRecord(ctx, impDetail.getAD_Package_Imp_Detail_ID(),X_AD_Table.Table_Name,mTable);
					action = MPackageImpDetail.ACTION_UPDATE;
				}
				else{
					action = MPackageImpDetail.ACTION_INSERT;				
				}
				boolean isNewTable = mTable.is_new();
				if (mTable.save(getTrxName(ctx)) == true){
					logImportDetail (ctx, impDetail, 1, mTable.getName(),mTable.get_ID(), mTable.get_UUID(), action);
					tables.add(mTable.getAD_Table_ID());
					packIn.addTable(mTable.getTableName(), mTable.getAD_Table_ID());
					element.recordId = mTable.getAD_Table_ID();
					ctx.tableCache.put(mTable.getAD_Table_ID(), mTable);
					if (isNewTable && !mTable.isView()) {
						Trx trx = Trx.get(getTrxName(ctx), true);
						try {
							if (!ctx.metaDataCache.tableExists(trx.getConnection(), mTable.getTableName())) {
								ctx.deferredCreateTables.add(mTable.getAD_Table_ID());
							}
						} catch (SQLException e) {
							log.log(Level.WARNING, e.getLocalizedMessage(), e);
						}
					}
				}
				else{
					logImportDetail (ctx, impDetail, 0, mTable.getName(), mTable.get_ID(), mTable.get_UUID(), action);
					throw new POSaveFailedException("Failed to save Table " + mTable.getName());
				}
			} else if (mTable.getAD_Table_ID() > 0) {
				ctx.tableCache.put(mTable.getAD_Table_ID(), mTable);
			}
		} else {
			element.skip = true;
		}
	}

	public void endElement(PIPOContext ctx, Element element) throws SAXException {
		MTable mTable = null;
		if (element.recordId instanceof Integer && ((Integer) element.recordId).intValue() > 0) {
			mTable = ctx.getTable(((Integer) element.recordId).intValue());
		}
		if (mTable == null) {
			mTable = findPO(ctx, element);
		}
		if (mTable == null)
			return;

		int tableId = mTable.getAD_Table_ID();
		ctx.deferredCreateTables.remove(tableId);
		List<PIPOContext.PendingColumnSync> pendingColumns = ctx.pendingSyncColumns.remove(tableId);
		if (pendingColumns != null && !pendingColumns.isEmpty() && !mTable.isView()) {
			createPhysicalTable(ctx, mTable, pendingColumns);
		}

		if (mTable.isView()) {
			MViewComponent[] m_vcs = mTable.getViewComponent(true);
			if (m_vcs != null && m_vcs.length > 0) {
				int success = validateDatabaseView(ctx, mTable);
				X_AD_Package_Imp_Detail dbDetail = createImportDetail(ctx, "dbView", MTable.Table_Name, MTable.Table_ID);
				if (success == 1) {
					logImportDetail(ctx, dbDetail, 1, mTable.getName(), mTable.get_ID(), mTable.get_UUID(), MPackageImpDetail.ACTION_VALIDATE);
				} else {
					logImportDetail(ctx, dbDetail, 0, mTable.getName(), mTable.get_ID(), mTable.get_UUID(), MPackageImpDetail.ACTION_VALIDATE);
					throw new DatabaseAccessException("Failed to validate view for " + mTable.getName());
				}
			}
		}
		
		Trx trx = Trx.get(getTrxName(ctx), false);
		if (trx != null && !mTable.isView()) {
			trx.addTrxEventListener(new TrxEventListener() {
				
				@Override
				public void afterRollback(Trx trx, boolean success) {
				}
				
				@Override
				public void afterCommit(Trx trx, boolean success) {
					if (success) {
						CacheMgt.get().reset(MTable.Table_Name, tableId);
					}
				}
				
				@Override
				public void afterClose(Trx trx) {
				}
			});
		}
	}
	
	static void flushPendingTables(PIPOContext ctx) throws SAXException {
		if (ctx == null || ctx.pendingSyncColumns.isEmpty())
			return;
		List<Integer> tableIds = new ArrayList<>(ctx.pendingSyncColumns.keySet());
		TableElementHandler tableHandler = new TableElementHandler();
		for (int tableId : tableIds) {
			List<PIPOContext.PendingColumnSync> pendingColumns = ctx.pendingSyncColumns.remove(tableId);
			ctx.deferredCreateTables.remove(tableId);
			if (pendingColumns != null && !pendingColumns.isEmpty()) {
				MTable table = ctx.getTable(tableId);
				if (table != null && !table.isView()) {
					tableHandler.createPhysicalTable(ctx, table, pendingColumns);
				}
			}
		}
	}

	private String getSQLCreate(MTable table, List<PIPOContext.PendingColumnSync> pendingColumns) {
		if (pendingColumns == null || pendingColumns.isEmpty())
			return table.getSQLCreate();
		Set<Integer> pendingColumnIds = new HashSet<>(pendingColumns.size());
		for (PIPOContext.PendingColumnSync pending : pendingColumns) {
			if (pending.column() != null)
				pendingColumnIds.add(pending.column().getAD_Column_ID());
		}
		MColumn[] allColumns = table.getColumns(true);
		boolean allIncluded = true;
		for (MColumn column : allColumns) {
			if (!column.isVirtualColumn() && !pendingColumnIds.contains(column.getAD_Column_ID())) {
				allIncluded = false;
				break;
			}
		}
		if (allIncluded)
			return table.getSQLCreate();

		StringBuilder sb = new StringBuilder("CREATE TABLE ")
				.append(table.getTableName()).append(" (");
		StringBuilder constraints = new StringBuilder();
		boolean columnAdded = false;
		for (MColumn column : allColumns) {
			if (!pendingColumnIds.contains(column.getAD_Column_ID()))
				continue;
			String colSQL = column.getSQLDDL();
			if (colSQL != null) {
				if (columnAdded)
					sb.append(", ");
				else
					columnAdded = true;
				sb.append(colSQL);
			} else {
				continue;
			}
			String constraint = column.getConstraint(table.getTableName());
			if (constraint != null && constraint.length() > 0)
				constraints.append(", ").append(constraint);
		}
		if (!columnAdded)
			return null;
		sb.append(constraints).append(")");
		return sb.toString();
	}

	void createPhysicalTable(PIPOContext ctx, MTable table, List<PIPOContext.PendingColumnSync> pendingColumns) throws SAXException {
		Trx trx = Trx.get(getTrxName(ctx), true);
		boolean tableExists;
		try {
			tableExists = ctx.metaDataCache.tableExists(trx.getConnection(), table.getTableName());
		} catch (Exception e) {
			log.log(Level.SEVERE, e.getLocalizedMessage(), e);
			trx.rollback();
			throw new DatabaseAccessException("Failed to create table " + table.getTableName(), e);
		}
		if (tableExists) {
			if (pendingColumns != null) {
				for (PIPOContext.PendingColumnSync pending : pendingColumns) {
					columnHandler.syncColumn(ctx, pending.column(), pending.action(), pending.recreateColumn());
				}
			}
			return;
		}
		try {
			String sql = getSQLCreate(table, pendingColumns);
			if (sql == null || sql.trim().length() == 0) {
				return;
			}
			log.info(sql);
			if (MSysConfig.getBooleanValue(MSysConfig.TWOPACK_COMMIT_DDL, false)) {
				if (!trx.commit())
					throw new DatabaseAccessException("Failed to commit before creating table " + table.getTableName());
			} else if (DB.isOracle() && ctx.packIn != null) {
				ctx.packIn.flushDeferredWrites(trx.getTrxName());
			}
			if (sql.indexOf(DB.SQLSTATEMENT_SEPARATOR) == -1) {
				int ret = DB.executeUpdate(sql, false, trx.getTrxName());
				if (ret == -1)
					throw new DatabaseAccessException("Failed to create table " + table.getTableName());
			} else {
				String[] statements = sql.split(DB.SQLSTATEMENT_SEPARATOR);
				for (String stmt : statements) {
					if ("null".equals(stmt))
						continue;
					int ret = DB.executeUpdate(stmt, false, trx.getTrxName());
					if (ret == -1)
						throw new DatabaseAccessException("Failed to create table " + table.getTableName());
				}
			}
			ctx.metaDataCache.invalidateTable(table.getTableName());
			if (MSysConfig.getBooleanValue(MSysConfig.TWOPACK_COMMIT_DDL, false)) {
				trx.commit(true);
			}
			X_AD_Package_Imp_Detail dbDetail = createImportDetail(ctx, "dbTable", MTable.Table_Name, MTable.Table_ID);
			logImportDetail(ctx, dbDetail, 1, table.getTableName(), table.get_ID(), table.get_UUID(), MPackageImpDetail.ACTION_INSERT);
		} catch (DatabaseAccessException e) {
			throw e;
		} catch (Exception e) {
			log.log(Level.SEVERE, e.getLocalizedMessage(), e);
			trx.rollback();
			throw new DatabaseAccessException("Failed to create table " + table.getTableName(), e);
		}
	}

	private int validateDatabaseView(PIPOContext ctx, MTable table) 
	{
		Trx trx = Trx.get(getTrxName(ctx), true);
		if (MSysConfig.getBooleanValue(MSysConfig.TWOPACK_COMMIT_DDL, false)) {
			if (!trx.commit())
				return 0;
		}

		try {
			if (DB.isOracle() && ctx.packIn != null) {
				ctx.packIn.flushDeferredWrites(trx.getTrxName());
			}
			DatabaseViewValidate.validateDatabaseView(ctx.ctx, table, trx.getTrxName(), null);
			if (MSysConfig.getBooleanValue(MSysConfig.TWOPACK_COMMIT_DDL, false)) {
				trx.commit(true);
			}
		} catch (Exception e) {
			log.log(Level.SEVERE, e.getLocalizedMessage(), e);
			trx.rollback();
			return 0;
		}

		return 1;
	}

	public void create(PIPOContext ctx, IPackSerializer document)
			throws Exception {

		int AD_Table_ID = Env.getContextAsInt(ctx.ctx, X_AD_Package_Exp_Detail.COLUMNNAME_AD_Table_ID);
		if (ctx.packOut.isExported(X_AD_Package_Exp_Detail.COLUMNNAME_AD_Table_ID+"|"+AD_Table_ID))
			return;
		PackOut packOut = ctx.packOut;
		AttributesImpl atts = new AttributesImpl();
		X_AD_Table m_Table = new X_AD_Table (ctx.ctx, AD_Table_ID, null);
		boolean createElement = isPackOutElement(ctx, m_Table);
		if (createElement) {
			verifyPackOutRequirement(m_Table);
			addTypeName(atts, "table");
			document.startElement(I_AD_Table.Table_Name,atts);
			createTableBinding(ctx,document,m_Table);
		}
		
		packOut.getCtx().ctx.put("Table_Name", I_AD_Table.Table_Name);
		try
		{
			ElementHandler handler = packOut.getHandler(I_AD_TableAttribute.Table_Name);
			handler.packOut(packOut, document, null, m_Table.get_ID());
		}
		catch (Exception e)
		{
			if (log.isLoggable(Level.INFO))
				log.info(e.toString());
		}

		try {
			List<MColumn> cols = new Query(ctx.ctx, MColumn.Table_Name, "AD_Table_ID=?", getTrxName(ctx))
					.setParameters(AD_Table_ID)
					.setOrderBy("IsKey DESC, AD_Column_ID")  // Export key column as the first one
					.list();
			for (MColumn col : cols) {
				ElementHandler handler = packOut.getHandler("AD_Element");
				handler.packOut(packOut,document,null,col.getAD_Element_ID());

				if (col.getAD_Reference_ID()>0)
				{
					handler = packOut.getHandler("AD_Reference");
					handler.packOut(packOut,document,null,col.getAD_Reference_ID());
				}

				if (col.getAD_Reference_Value_ID()>0)
				{
					handler = packOut.getHandler("AD_Reference");
					handler.packOut(packOut,document,null,col.getAD_Reference_Value_ID());
				}

				if (col.getAD_Process_ID()>0)
				{
					handler = packOut.getHandler("AD_Process");
					handler.packOut(packOut,document,null,col.getAD_Process_ID());
				}
				
				if (col.getAD_InfoWindow_ID()>0)
				{
					handler = packOut.getHandler("AD_InfoWindow");
					handler.packOut(packOut,document,null,col.getAD_InfoWindow_ID());
				}

				if (col.getAD_Val_Rule_ID()>0)
				{
					handler = packOut.getHandler("AD_Val_Rule");
					handler.packOut(packOut,document,null,col.getAD_Val_Rule_ID());
				}

				createColumn(ctx, document, col.getAD_Column_ID());
			}
		} catch (Exception e)	{
			throw new AdempiereException(e);
		}

		try {
			List<MTableIndex> tis = new Query(ctx.ctx, MTableIndex.Table_Name, "AD_Table_ID=?", getTrxName(ctx))
					.setParameters(AD_Table_ID)
					.setOrderBy("AD_TableIndex_ID")
					.list();
			for (MTableIndex ti : tis) {
				createTableIndex(ctx, document, ti.getAD_TableIndex_ID());
			}
		} catch (Exception e)	{
			throw new AdempiereException(e);
		}

		try {
			List<MViewComponent> vcs = new Query(ctx.ctx, MViewComponent.Table_Name, "AD_Table_ID=?", getTrxName(ctx))
					.setParameters(AD_Table_ID)
					.setOrderBy("SeqNo, AD_ViewComponent_ID")
					.list();
			for (MViewComponent vc : vcs) {
				createViewComponent(ctx, document, vc.getAD_ViewComponent_ID());
			}
		} catch (Exception e)	{
			throw new AdempiereException(e);
		}
		
		List<MTableAttributeSet> mTableAttributeSets = new Query(ctx.ctx, MTableAttributeSet.Table_Name, "AD_Table_ID=?", getTrxName(ctx))
						.setParameters(AD_Table_ID)
						.list();
		try
		{
			for (MTableAttributeSet attributeSet : mTableAttributeSets)
			{
				Env.setContext(ctx.ctx, MTableAttributeSet.COLUMNNAME_AD_TableAttributeSet_UU, attributeSet.getAD_TableAttributeSet_UU());
				tableAttributeSetElementHandler.packOut(ctx.packOut, document, null, 0, attributeSet.getAD_TableAttributeSet_UU());
				ctx.ctx.remove(MTableAttributeSet.COLUMNNAME_AD_TableAttributeSet_UU);
			}
		}
		catch (Exception e)
		{
			throw new AdempiereException(e);
		}
		
		if (createElement) {
			document.endElement(X_AD_Table.Table_Name);
		}
	}

	private void createColumn(PIPOContext ctx, IPackSerializer document, int AD_Column_ID) throws Exception {
		Env.setContext(ctx.ctx, X_AD_Column.COLUMNNAME_AD_Column_ID, AD_Column_ID);
		columnHandler.create(ctx, document);
		ctx.ctx.remove(X_AD_Column.COLUMNNAME_AD_Column_ID);
	}
	
	private void createTableIndex(PIPOContext ctx, IPackSerializer document, int AD_TableIndex_ID) throws Exception {
		Env.setContext(ctx.ctx, MTableIndex.COLUMNNAME_AD_TableIndex_ID, AD_TableIndex_ID);
		tableIndexHandler.create(ctx, document);
		ctx.ctx.remove(MTableIndex.COLUMNNAME_AD_TableIndex_ID);
	}
	
	private void createViewComponent(PIPOContext ctx, IPackSerializer document, int AD_ViewComponent_ID) throws Exception {
		Env.setContext(ctx.ctx, MViewComponent.COLUMNNAME_AD_ViewComponent_ID, AD_ViewComponent_ID);
		viewComponentHandler.create(ctx, document);
		ctx.ctx.remove(MViewComponent.COLUMNNAME_AD_ViewComponent_ID);
	}

	private void createTableBinding(PIPOContext ctx, IPackSerializer document, X_AD_Table m_Table)
	{
		PoExporter filler = new PoExporter(ctx, document, m_Table);
		if (m_Table.getAD_Table_ID() <= PackOut.MAX_OFFICIAL_ID)
		{
			filler.add("AD_Table_ID", new AttributesImpl());
		}

		List<String> excludes = defaultExcludeList(X_AD_Table.Table_Name);		
		filler.export(excludes);
	}

	public void packOut(PackOut packout, IPackSerializer packoutSerializer, TransformerHandler docHandler,int recordId) throws Exception
	{
		Env.setContext(packout.getCtx().ctx, X_AD_Package_Exp_Detail.COLUMNNAME_AD_Table_ID, recordId);
		this.create(packout.getCtx(), packoutSerializer);
		packout.getCtx().ctx.remove(X_AD_Package_Exp_Detail.COLUMNNAME_AD_Table_ID);
	}
}

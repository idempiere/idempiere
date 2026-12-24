/******************************************************************************
 * Product: Adempiere ERP & CRM Smart Business Solution                       *
 * Copyright (C) 2010 Heng Sin Low                							  *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 *****************************************************************************/
package org.adempiere.webui.factory;

import java.util.Properties;

import org.adempiere.webui.info.InfoAssetWindow;
import org.adempiere.webui.info.InfoAssignmentWindow;
import org.adempiere.webui.info.InfoBPartnerWindow;
import org.adempiere.webui.info.InfoInOutWindow;
import org.adempiere.webui.info.InfoInvoiceWindow;
import org.adempiere.webui.info.InfoOrderWindow;
import org.adempiere.webui.info.InfoPaymentWindow;
import org.adempiere.webui.info.InfoProductWindow;
import org.adempiere.webui.info.InfoWindow;
import org.adempiere.webui.panel.InfoAssetPanel;
import org.adempiere.webui.panel.InfoAssignmentPanel;
import org.adempiere.webui.panel.InfoBPartnerPanel;
import org.adempiere.webui.panel.InfoCashLinePanel;
import org.adempiere.webui.panel.InfoGeneralPanel;
import org.adempiere.webui.panel.InfoInOutPanel;
import org.adempiere.webui.panel.InfoInvoicePanel;
import org.adempiere.webui.panel.InfoOrderPanel;
import org.adempiere.webui.panel.InfoPanel;
import org.adempiere.webui.panel.InfoPaymentPanel;
import org.adempiere.webui.panel.InfoProductPanel;
import org.compiere.model.GridField;
import org.compiere.model.I_C_Order;
import org.compiere.model.I_M_InOut;
import org.compiere.model.Lookup;
import org.compiere.model.MDocType;
import org.compiere.model.MInfoWindow;
import org.compiere.model.MTable;
import org.compiere.util.Env;
import org.compiere.util.Util;
import org.idempiere.db.util.SQLFragment;

/**
 * Default implementation of {@link IInfoFactory}
 * @author hengsin
 *
 */
public class DefaultInfoFactory implements IInfoFactory {

	@Override
	public InfoPanel create(int WindowNo, String tableName, String keyColumn, String value, boolean multiSelection,
			String whereClause, int AD_InfoWindow_ID, boolean lookup) {
		return create(WindowNo, tableName, keyColumn,
				value, multiSelection, whereClause, AD_InfoWindow_ID, lookup, null, null);
	}
	
	@Override
	public InfoPanel create(int WindowNo, String tableName, String keyColumn,
			String value, boolean multiSelection, String whereClause, int AD_InfoWindow_ID, boolean lookup, GridField field) {
	
		return create(WindowNo, tableName, keyColumn,
				value, multiSelection, whereClause, AD_InfoWindow_ID, lookup, null, field);
	}

	@Override
	public InfoPanel create(int WindowNo, String tableName, String keyColumn,
			String value, boolean multiSelection, int AD_InfoWindow_ID, boolean lookup, GridField field, SQLFragment sqlFilter) {
	
		return create(WindowNo, tableName, keyColumn,
				value, multiSelection, AD_InfoWindow_ID, lookup, null, field, sqlFilter);
	}
	
	public InfoPanel create(int WindowNo, String tableName, String keyColumn,
			String value, boolean multiSelection, String whereClause, int AD_InfoWindow_ID, boolean lookup, String predefinedContextVariables, GridField field) {
		return create(WindowNo, tableName, keyColumn,
				value, multiSelection, AD_InfoWindow_ID, lookup, predefinedContextVariables, field, (!Util.isEmpty(whereClause, true) ? new SQLFragment(whereClause) : null));
	}
	
	/**
	 * @param WindowNo
	 * @param tableName
	 * @param keyColumn
	 * @param value
	 * @param multiSelection
	 * @param whereClause
	 * @param AD_InfoWindow_ID
	 * @param lookup
	 * @param predefinedContextVariables
	 * @param field
	 * @return InfoPanel
	 */
	@SuppressWarnings("removal")
	public InfoPanel create(int WindowNo, String tableName, String keyColumn,
				String value, boolean multiSelection, int AD_InfoWindow_ID, boolean lookup, String predefinedContextVariables, GridField field, SQLFragment sqlFilter) {
		InfoPanel info = null;
		setSOTrxBasedOnDocType(WindowNo);

        if (tableName.equals("C_BPartner")) {
        	info = new InfoBPartnerWindow(WindowNo, tableName, keyColumn, value, multiSelection, AD_InfoWindow_ID, lookup, field, predefinedContextVariables, sqlFilter);
        	if (!info.loadedOK()) {
        		info = new InfoBPartnerPanel (value,WindowNo, !Env.getContext(Env.getCtx(), WindowNo, "IsSOTrx").equals("N"),
        				multiSelection, lookup, sqlFilter);
        	}
        } else if (tableName.equals("M_Product")) {
        	info = new InfoProductWindow(WindowNo, tableName, keyColumn, value, multiSelection, AD_InfoWindow_ID, lookup, field, predefinedContextVariables, sqlFilter);
    		if (!info.loadedOK()) {
	            info = new InfoProductPanel ( WindowNo,
	            		Env.getContextAsInt(Env.getCtx(), WindowNo, "M_Warehouse_ID"),
	    				Env.getContextAsInt(Env.getCtx(), WindowNo, "M_PriceList_ID"),
	                    multiSelection, value, lookup, sqlFilter);
    		}
        } else if (tableName.equals("C_Invoice")) {
        	info = new InfoInvoiceWindow(WindowNo, tableName, keyColumn, value, multiSelection, AD_InfoWindow_ID, lookup, field, predefinedContextVariables, sqlFilter);
    		if (!info.loadedOK()) {
    			info = new InfoInvoicePanel ( WindowNo, value,
                    multiSelection, lookup, sqlFilter);
    		}
        } else if (tableName.equals("A_Asset")) {
        	info = new InfoAssetWindow(WindowNo, tableName, keyColumn, value, multiSelection, AD_InfoWindow_ID, lookup, field, predefinedContextVariables, sqlFilter);
    		if (!info.loadedOK()) {
    			info = new InfoAssetPanel (WindowNo, 0, value,
    					multiSelection, lookup, sqlFilter);
    		}
        } else if (tableName.equals("C_Order")) {
        	info = new InfoOrderWindow(WindowNo, tableName, keyColumn, value, multiSelection, AD_InfoWindow_ID, lookup, field, predefinedContextVariables, sqlFilter);
    		if (!info.loadedOK()) {
	            info = new InfoOrderPanel ( WindowNo, value,
	                    multiSelection, lookup, sqlFilter);
    		}
        } else if (tableName.equals("M_InOut")) {
        	info = new InfoInOutWindow(WindowNo, tableName, keyColumn, value, multiSelection, AD_InfoWindow_ID, lookup, field, predefinedContextVariables, sqlFilter);
	    	if (!info.loadedOK()) {
	            info = new InfoInOutPanel (WindowNo, value,
	                    multiSelection, lookup, sqlFilter);
	    	}
        } else if (tableName.equals("C_Payment")) {
        	info = new InfoPaymentWindow(WindowNo, tableName, keyColumn, value, multiSelection, AD_InfoWindow_ID, lookup, field, predefinedContextVariables, sqlFilter);
	    	if (!info.loadedOK()) {
	            info = new InfoPaymentPanel (WindowNo, value, multiSelection, lookup, sqlFilter);
	    	}
        } else if (tableName.equals("C_CashLine")) {
        	info = new InfoCashLinePanel (WindowNo, value,
                    multiSelection, lookup, sqlFilter);
        } else if (tableName.equals("S_ResourceAssignment")) {
        	info = new InfoAssignmentWindow(WindowNo, tableName, keyColumn, value, multiSelection, AD_InfoWindow_ID, lookup, field, predefinedContextVariables, sqlFilter);
	    	if (!info.loadedOK()) {
	            info = new InfoAssignmentPanel (WindowNo, value,
	                    multiSelection, lookup, sqlFilter);
	    	}
        } else {
        	info = new InfoWindow(WindowNo, tableName, keyColumn, value, multiSelection, AD_InfoWindow_ID, lookup, field, predefinedContextVariables, sqlFilter);
        	if (!info.loadedOK()) {
	            info = new InfoGeneralPanel (value, WindowNo,
	                tableName, keyColumn,
	                multiSelection, lookup, field, sqlFilter);
	        	if (!info.loadedOK()) {
	        		info.dispose(false);
	        		info = null;
	        	}
        	}
        }
        //
        return info;
	}

	@Override
	public InfoPanel create(Lookup lookup, GridField field, String tableName,
			String keyColumn, String queryValue, boolean multiSelection,
			String whereClause, int AD_InfoWindow_ID) {
		return create(lookup, field, tableName, keyColumn,
				queryValue, multiSelection, AD_InfoWindow_ID, (!Util.isEmpty(whereClause, true) ? new SQLFragment(whereClause) : null));
	}
	
	@SuppressWarnings("removal")
	@Override
	public InfoPanel create(Lookup lookup, GridField field, String tableName,
			String keyColumn, String queryValue, boolean multiSelection,
			int AD_InfoWindow_ID, SQLFragment sqlFilter) {
		InfoPanel info = null;
		setSOTrxBasedOnDocType(lookup.getWindowNo());

		String col = lookup.getColumnName();		//	fully qualified name

		if (col.indexOf('.') != -1)
			col = col.substring(col.indexOf('.')+1);
						
		if (col.equals("M_Product_ID"))
		{
			InfoWindow infoWindow = new InfoProductWindow(lookup.getWindowNo(), tableName, keyColumn, queryValue, multiSelection, AD_InfoWindow_ID, true, field, sqlFilter);
			if (infoWindow.loadedOK())
				return infoWindow;
			
			//	Reset
			Env.setContext(Env.getCtx(), lookup.getWindowNo(), Env.TAB_INFO, "M_Product_ID", "0");
			Env.setContext(Env.getCtx(), lookup.getWindowNo(), Env.TAB_INFO, "M_AttributeSetInstance_ID", "0");
			Env.setContext(Env.getCtx(), lookup.getWindowNo(), Env.TAB_INFO, "M_Lookup_ID", "0");

			int M_Warehouse_ID = Env.getContextAsInt(Env.getCtx(), lookup.getWindowNo(), "M_Warehouse_ID");
			int M_PriceList_ID = Env.getContextAsInt(Env.getCtx(), lookup.getWindowNo(), "M_PriceList_ID");

			//	Show Info
			info = new InfoProductPanel (lookup.getWindowNo(),
					M_Warehouse_ID, M_PriceList_ID, true, queryValue, sqlFilter);

			info.setTitle("Product Info");
		}
		else if (col.equals("C_BPartner_ID"))
		{
			Properties contextProperties = null;
			String tempIsSOTrx = null;
			if (   field != null
				&& I_C_Order.COLUMNNAME_DropShip_BPartner_ID.equals(field.getColumnName())
				&& field.getGridTab() != null
				&& (   field.getGridTab().getTableName().equals(I_C_Order.Table_Name)
				    || field.getGridTab().getTableName().equals(I_M_InOut.Table_Name))) {
				String originalIsSOTrx = Env.getContext(Env.getCtx(), lookup.getWindowNo(), "IsSOTrx");
				tempIsSOTrx = ("Y".equals(originalIsSOTrx) ? "N" : "Y");
				contextProperties = new Properties();
				contextProperties.setProperty("IsSOTrx", tempIsSOTrx);
			}
			InfoWindow infoWindow = new InfoBPartnerWindow(lookup.getWindowNo(), tableName, keyColumn, queryValue, multiSelection, AD_InfoWindow_ID, true, field, null, sqlFilter, contextProperties);
			if (infoWindow.loadedOK())
				return infoWindow;

			boolean isSOTrx = true;     //  default

			if (tempIsSOTrx != null)
				isSOTrx = "Y".equals(tempIsSOTrx);
			else if (Env.getContext(Env.getCtx(), lookup.getWindowNo(), "IsSOTrx").equals("N"))
				isSOTrx = false;

			info = new InfoBPartnerPanel(queryValue, lookup.getWindowNo(), isSOTrx,false, sqlFilter);
			info.setTitle("Business Partner Info");
		}
		else	//	General Info
		{
			info = create(lookup.getWindowNo(), tableName, keyColumn, queryValue, multiSelection, AD_InfoWindow_ID, true, field, sqlFilter);
		}
		return info;
	}

	@Override
	public InfoWindow create(int AD_InfoWindow_ID) {

		return create(AD_InfoWindow_ID, null);
	}

	@Override
	public InfoWindow create(int AD_InfoWindow_ID, String predefinedContextVariables) {
		return create(-1, AD_InfoWindow_ID, predefinedContextVariables);
	}
	
	@Override
	public InfoWindow create(int windowNo, int AD_InfoWindow_ID, String predefinedContextVariables) {
		MInfoWindow infoWindow = MInfoWindow.getInfoWindow(AD_InfoWindow_ID);
		String tableName = infoWindow.getAD_Table().getTableName();
		MTable table = (MTable)infoWindow.getAD_Table();
		String keyColumn = tableName + "_ID";
		if(table.isUUIDKeyTable())
			keyColumn = tableName + "_UU";
		InfoPanel info = create(windowNo, tableName, keyColumn, null, false, null, AD_InfoWindow_ID, false, predefinedContextVariables, null);
		if (info instanceof InfoWindow)
			return (InfoWindow) info;
		else
			return null;
	}

	/**
	 * Set IsSOTrx context variable base on C_DocType_ID context value.<br/>
	 * C_DocType_ID can be a single ID or a comma separated list of IDs (multiple selection parameters).
	 * IsSOTrx is only set when all document types are on the same side (sales or purchase).
	 * @param WindowNo
	 */
	private void setSOTrxBasedOnDocType(int WindowNo) {
		String docTypeIds = Env.getContext(Env.getCtx(), WindowNo, "C_DocType_ID");
		if (Util.isEmpty(docTypeIds, true))
			return;

		Boolean isSOTrx = null;
		for (String token : docTypeIds.split(",")) {
			token = token.trim();
			if (token.isEmpty())
				continue;
			int C_DocType_ID;
			try {
				C_DocType_ID = Integer.parseInt(token);
			} catch (NumberFormatException e) {
				return;
			}
			if (C_DocType_ID <= 0)
				continue;
			MDocType dt = MDocType.get(Env.getCtx(), C_DocType_ID);
			if (dt == null || dt.get_ID() != C_DocType_ID)
				continue;
			if (isSOTrx == null)
				isSOTrx = dt.isSOTrx();
			else if (isSOTrx.booleanValue() != dt.isSOTrx())
				return; // mixed sales and purchase document types, keep IsSOTrx unchanged
	}
		
		if (isSOTrx != null)
			Env.setContext(Env.getCtx(), WindowNo, "IsSOTrx", isSOTrx.booleanValue() ? "Y" : "N");
		
	}
}

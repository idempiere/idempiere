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
package org.adempiere.model;

import java.util.Properties;

import org.adempiere.base.IColumnCallout;
import org.adempiere.base.annotation.Callout;
import org.compiere.model.GridField;
import org.compiere.model.GridTab;
import org.compiere.model.I_AD_PrintFormat;
import org.compiere.model.I_AD_PrintFormatItem;
import org.compiere.model.MInfoColumn;
import org.compiere.model.MInfoWindow;
import org.compiere.model.M_Element;
import org.compiere.model.X_AD_InfoRelated;
import org.compiere.util.DB;

/**
 * Callout for AD_PrintFormat and AD_PrintFormatItem (Info Window datasource support)
 */
@Callout(tableName = I_AD_PrintFormat.Table_Name, columnName = {
	I_AD_PrintFormat.COLUMNNAME_IsUseInfoWindow,
	I_AD_PrintFormat.COLUMNNAME_AD_InfoWindow_ID,
	I_AD_PrintFormat.COLUMNNAME_AD_ReportView_ID
})
@Callout(tableName = I_AD_PrintFormatItem.Table_Name, columnName = {
	I_AD_PrintFormatItem.COLUMNNAME_AD_InfoColumn_ID,
	I_AD_PrintFormatItem.COLUMNNAME_AD_InfoRelated_ID
})
public class CalloutPrintFormat implements IColumnCallout {

	public CalloutPrintFormat() {
	}

	@Override
	public String start(Properties ctx, int WindowNo, GridTab mTab,
			GridField mField, Object value, Object oldValue) {
		if (value == null)
			return "";
		String tableName = mTab.getTableName();
		String columnName = mField.getColumnName();
		if (I_AD_PrintFormat.Table_Name.equals(tableName)) {
			if (I_AD_PrintFormat.COLUMNNAME_IsUseInfoWindow.equals(columnName))
				return useInfoWindow(mTab, value);
			else if (I_AD_PrintFormat.COLUMNNAME_AD_InfoWindow_ID.equals(columnName))
				return infoWindow(mTab, value);
			else if (I_AD_PrintFormat.COLUMNNAME_AD_ReportView_ID.equals(columnName))
				return reportView(mTab, value);
		} else if (I_AD_PrintFormatItem.Table_Name.equals(tableName)) {
			if (I_AD_PrintFormatItem.COLUMNNAME_AD_InfoColumn_ID.equals(columnName))
				return infoColumn(ctx, mTab, value);
			else if (I_AD_PrintFormatItem.COLUMNNAME_AD_InfoRelated_ID.equals(columnName))
				return infoRelated(ctx, mTab, value);
		}
		return "";
	}

	private String useInfoWindow(GridTab mTab, Object value) {
		boolean useIW = value instanceof Boolean b ? b.booleanValue() : "Y".equals(value);
		if (useIW) {
			mTab.setValue(I_AD_PrintFormat.COLUMNNAME_AD_ReportView_ID, null);
		} else {
			mTab.setValue(I_AD_PrintFormat.COLUMNNAME_AD_InfoWindow_ID, null);
		}
		return "";
	}

	private String infoWindow(GridTab mTab, Object value) {
		int id = ((Number) value).intValue();
		if (id > 0) {
			mTab.setValue(I_AD_PrintFormat.COLUMNNAME_IsUseInfoWindow, Boolean.TRUE);
			mTab.setValue(I_AD_PrintFormat.COLUMNNAME_AD_ReportView_ID, null);
			MInfoWindow iw = MInfoWindow.getInfoWindow(id);
			if (iw != null && iw.getAD_Table_ID() > 0)
				mTab.setValue(I_AD_PrintFormat.COLUMNNAME_AD_Table_ID, Integer.valueOf(iw.getAD_Table_ID()));
		}
		return "";
	}

	private String reportView(GridTab mTab, Object value) {
		int id = ((Number) value).intValue();
		if (id > 0) {
			mTab.setValue(I_AD_PrintFormat.COLUMNNAME_AD_InfoWindow_ID, null);
		}
		return "";
	}

	private String infoRelated(Properties ctx, GridTab mTab, Object value) {
		int id = ((Number) value).intValue();
		if (id > 0) {
			X_AD_InfoRelated infoRel = new X_AD_InfoRelated(ctx, id, null);
			if (infoRel.get_ID() == id) {
				int parentColId = infoRel.getParentRelatedColumn_ID();
				if (parentColId <= 0) {
					parentColId = DB.getSQLValueEx(null,
						"SELECT AD_InfoColumn_ID FROM AD_InfoColumn WHERE AD_InfoWindow_ID=? AND IsKey='Y' AND IsActive='Y' ORDER BY SeqNo",
						infoRel.getAD_InfoWindow_ID());
				}
				if (parentColId > 0)
					mTab.setValue(I_AD_PrintFormatItem.COLUMNNAME_AD_InfoColumn_ID, Integer.valueOf(parentColId));
				if (infoRel.getName() != null && !infoRel.getName().isEmpty()) {
					mTab.setValue(I_AD_PrintFormatItem.COLUMNNAME_Name, infoRel.getName());
					mTab.setValue(I_AD_PrintFormatItem.COLUMNNAME_PrintName, infoRel.getName());
				}
			}
		}
		return "";
	}

	private String infoColumn(Properties ctx, GridTab mTab, Object value) {
		int id = ((Number) value).intValue();
		if (id > 0) {
			MInfoColumn ic = new MInfoColumn(ctx, id, null);
			if (ic.get_ID() == id) {
				String name = ic.getName();
				String printName = ic.getName();
				if (ic.isCentrallyMaintained() && ic.getAD_Element_ID() > 0) {
					M_Element element = new M_Element(ctx, ic.getAD_Element_ID(), null);
					if (element.get_ID() == ic.getAD_Element_ID()) {
						name = element.getName();
						printName = element.getPrintName();
					}
				}
				mTab.setValue(I_AD_PrintFormatItem.COLUMNNAME_Name, name);
				mTab.setValue(I_AD_PrintFormatItem.COLUMNNAME_PrintName, printName);
			}
		}
		return "";
	}
}

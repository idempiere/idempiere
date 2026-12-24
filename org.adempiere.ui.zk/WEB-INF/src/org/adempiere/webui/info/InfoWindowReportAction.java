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
package org.adempiere.webui.info;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.webui.LayoutUtils;
import org.adempiere.webui.component.Button;
import org.adempiere.webui.component.Checkbox;
import org.adempiere.webui.component.Column;
import org.adempiere.webui.component.Columns;
import org.adempiere.webui.component.ConfirmPanel;
import org.adempiere.webui.component.Grid;
import org.adempiere.webui.component.GridFactory;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.ListItem;
import org.adempiere.webui.component.Listbox;
import org.adempiere.webui.component.Panel;
import org.adempiere.webui.component.Row;
import org.adempiere.webui.component.Rows;
import org.adempiere.webui.component.Window;
import org.adempiere.webui.component.ZkCssHelper;
import org.adempiere.webui.util.ZKUpdateUtil;
import org.adempiere.webui.window.Dialog;
import org.compiere.model.MInfoWindow;
import org.compiere.model.MQuery;
import org.compiere.model.MRole;
import org.compiere.model.MTable;
import org.compiere.model.PrintInfo;
import org.compiere.model.X_AD_InfoRelated;
import org.compiere.print.MPrintFormat;
import org.compiere.print.ReportCtl;
import org.compiere.print.ReportEngine;
import org.compiere.util.CLogger;
import org.compiere.util.Env;
import org.compiere.util.KeyNamePair;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.idempiere.db.util.SQLFragment;
import org.zkoss.util.media.AMedia;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.util.Clients;
import org.zkoss.zul.Div;
import org.zkoss.zul.Filedownload;
import org.zkoss.zul.Popup;
import org.zkoss.zul.Space;
import org.zkoss.zul.Tabpanel;

/**
 * Report selection popup action launched from {@link InfoWindow}.
 */
public class InfoWindowReportAction implements EventListener<Event> {

	private static final CLogger log = CLogger.getCLogger(InfoWindowReportAction.class);
	private static final int ORACLE_IN_LIMIT = 1000;

	private final InfoWindow infoWindowUI;
	private final Button anchorButton;
	private Window winReport = null;
	private final ConfirmPanel confirmPanel = new ConfirmPanel(true);
	private final Listbox cboPrintFormat = new Listbox();
	private final Listbox cboExportType = new Listbox();
	private final Checkbox chkSelectedRowsOnly = new Checkbox();
	private final Checkbox chkExport = new Checkbox();
	private final Checkbox chkAllColumns = new Checkbox();
	private final List<KeyNamePair> printFormatList = new ArrayList<>();
	private final List<X_AD_InfoRelated> relatedInfoList = new ArrayList<>();
	private final List<Checkbox> relatedInfoChecks = new ArrayList<>();
	private Row rowRelatedInfo = null;

	/**
	 * @param infoWindowUI owner InfoWindow UI
	 * @param anchorButton report button used to anchor popup
	 */
	public InfoWindowReportAction(InfoWindow infoWindowUI, Button anchorButton) {
		this.infoWindowUI = infoWindowUI;
		this.anchorButton = anchorButton;
		loadPrintFormats();
	}

	private void loadPrintFormats() {
		printFormatList.clear();
		relatedInfoList.clear();
		MInfoWindow iw = infoWindowUI.getInfoWindow();
		if (iw == null)
			return;
		printFormatList.addAll(MPrintFormat.getAccessiblePrintFormatsForInfoWindow(iw.getAD_InfoWindow_ID(), null, false));
		int pfAD_Window_ID = MPrintFormat.getZoomWindowID(-1);
		if (MRole.getDefault().isTableAccess(MPrintFormat.Table_ID, false)
			&& Boolean.TRUE.equals(MRole.getDefault().getWindowAccess(pfAD_Window_ID))) {
			printFormatList.add(new KeyNamePair(-1, "** " + Msg.getMsg(Env.getCtx(), "NewReport") + " **"));
			relatedInfoList.addAll(MPrintFormat.getAccessibleInfoRelated(Env.getCtx(), iw.getAD_InfoWindow_ID(), null));
		}
	}

	/**
	 * Show report format selection popup anchored to the report button.
	 */
	public void show() {
		MInfoWindow iw = infoWindowUI.getInfoWindow();
		if (iw == null)
			return;
		final boolean isCanExport = MRole.getDefault().isCanExport(iw.getAD_Table_ID());
		if (winReport == null) {
			winReport = new Window();
			ZKUpdateUtil.setWindowWidthX(winReport, 450);
			winReport.setClosable(true);
			winReport.setBorder("normal");
			winReport.setStyle("position:absolute");
			winReport.addEventListener("onValidate", this);

			cboPrintFormat.setMold("select");
			cboPrintFormat.getItems().clear();
			for (KeyNamePair pf : printFormatList)
				cboPrintFormat.appendItem(pf.getName(), pf.getKey());
			if (cboPrintFormat.getItemCount() > 0)
				cboPrintFormat.setSelectedIndex(0);

			cboExportType.setMold("select");
			cboExportType.getItems().clear();
			cboExportType.appendItem("ps - " + Msg.getMsg(Env.getCtx(), "FilePS"), "ps");
			cboExportType.appendItem("xml - " + Msg.getMsg(Env.getCtx(), "FileXML"), "xml");
			cboExportType.appendItem("pdf - " + Msg.getMsg(Env.getCtx(), "FilePDF"), "pdf");
			cboExportType.appendItem("html - " + Msg.getMsg(Env.getCtx(), "FileHTML"), "html");
			cboExportType.appendItem("txt - " + Msg.getMsg(Env.getCtx(), "FileTXT"), "txt");
			cboExportType.appendItem("ssv - " + Msg.getMsg(Env.getCtx(), "FileSSV"), "ssv");
			cboExportType.appendItem("csv - " + Msg.getMsg(Env.getCtx(), "FileCSV"), "csv");
			cboExportType.appendItem("xlsx - " + Msg.getMsg(Env.getCtx(), "FileXLSX"), "xlsx");
			ListItem li = cboExportType.appendItem("xls - " + Msg.getMsg(Env.getCtx(), "FileXLS"), "xls");
			cboExportType.setSelectedItem(li);
			cboExportType.setVisible(false);

			chkSelectedRowsOnly.setLabel(Msg.getMsg(Env.getCtx(), "SelectedRowsOnly"));
			chkSelectedRowsOnly.setSelected(false);

			if (isCanExport) {
				chkExport.setLabel(Msg.getMsg(Env.getCtx(), "Export"));
				chkExport.setSelected(false);
			}

			chkAllColumns.setLabel(Msg.getMsg(Env.getCtx(), "AllColumns"));
			chkAllColumns.setSelected(false);
			updateAllColumnsVisibility();

			Div vb = new Div();
			ZkCssHelper.appendStyle(vb, "display: flex; flex-direction: column; min-height: 200px;");
			ZKUpdateUtil.setWidth(vb, "100%");
			winReport.appendChild(vb);
			winReport.setSclass("toolbar-popup-window");
			vb.setSclass("toolbar-popup-window-cnt");

			Grid grid = GridFactory.newGridLayout();
			ZkCssHelper.appendStyle(grid, "flex-grow: 1;");
			vb.appendChild(grid);

			Columns columns = new Columns();
			Column col1 = new Column();
			col1.setWidth("25%");
			columns.appendChild(col1);
			Column col2 = new Column();
			col2.setWidth("75%");
			columns.appendChild(col2);
			grid.appendChild(columns);

			Rows rows = new Rows();
			grid.appendChild(rows);

			Row row = new Row();
			rows.appendChild(row);
			row.appendChild(new Label(Msg.translate(Env.getCtx(), "AD_PrintFormat_ID")));
			cboPrintFormat.setWidth("100%");
			cboPrintFormat.addEventListener(Events.ON_SELECT, this);
			row.appendChild(cboPrintFormat);

			row = new Row();
			rows.appendChild(row);
			row.appendChild(new Space());
			row.appendChild(chkSelectedRowsOnly);

			if (isCanExport) {
				Panel exportPanel = new Panel();
				exportPanel.appendChild(chkExport);
				ZKUpdateUtil.setHflex(chkExport, "min");
				exportPanel.appendChild(new Space());
				chkExport.addEventListener(Events.ON_CHECK, this);
				exportPanel.appendChild(cboExportType);
				ZKUpdateUtil.setHflex(cboExportType, "1");
				ZKUpdateUtil.setHflex(exportPanel, "1");

				row = new Row();
				rows.appendChild(row);
				row.appendChild(new Space());
				row.appendChild(exportPanel);
			}

			row = new Row();
			rows.appendChild(row);
			row.appendChild(new Space());
			row.appendChild(chkAllColumns);

			relatedInfoChecks.clear();
			if (!relatedInfoList.isEmpty()) {
				rowRelatedInfo = new Row();
				rows.appendChild(rowRelatedInfo);
				Label lblRelated = new Label(Msg.translate(Env.getCtx(), "AD_InfoRelated_ID")
					+ " (" + Msg.translate(Env.getCtx(), "IsForm") + ")");
				rowRelatedInfo.appendChild(lblRelated);
				Div relDiv = new Div();
				ZkCssHelper.appendStyle(relDiv, "display: flex; flex-direction: column; gap: 4px; max-height: 140px; overflow-y: auto;");
				for (X_AD_InfoRelated rel : relatedInfoList) {
					String relName = rel.get_Translation(X_AD_InfoRelated.COLUMNNAME_Name);
					if (Util.isEmpty(relName, true))
						relName = rel.getName();
					Checkbox chk = new Checkbox();
					chk.setLabel(relName);
					chk.setSelected(false);
					chk.setAttribute("AD_InfoRelated_ID", Integer.valueOf(rel.getAD_InfoRelated_ID()));
					relDiv.appendChild(chk);
					relatedInfoChecks.add(chk);
				}
				rowRelatedInfo.appendChild(relDiv);
			}
			updateAllColumnsVisibility();

			vb.appendChild(confirmPanel);
			LayoutUtils.addSclass("dialog-footer", confirmPanel);
			confirmPanel.addActionListener(this);
			ZkCssHelper.appendStyle(confirmPanel, "flex-grow: 0;");
		}

		List<Object> selectedKeys = infoWindowUI.getReportSelectedKeys();
		chkSelectedRowsOnly.setDisabled(selectedKeys.isEmpty());
		if (selectedKeys.isEmpty())
			chkSelectedRowsOnly.setSelected(false);

		Popup popup = LayoutUtils.findPopup(anchorButton);
		if (popup != null)
			popup.appendChild(winReport);
		LayoutUtils.openPopupWindow(anchorButton, winReport, "before_end");
		winReport.setFocus(true);
	}

	private void updateAllColumnsVisibility() {
		ListItem li = cboPrintFormat.getSelectedItem();
		boolean isNewReport = li != null && li.getValue() != null
			&& Integer.parseInt(li.getValue().toString()) == -1;
		chkAllColumns.setVisible(isNewReport);
		if (rowRelatedInfo != null)
			rowRelatedInfo.setVisible(isNewReport);
	}

	@Override
	public void onEvent(Event event) throws Exception {
		if (ConfirmPanel.A_CANCEL.equals(event.getTarget().getId())) {
			winReport.onClose();
		} else if (ConfirmPanel.A_OK.equals(event.getTarget().getId())) {
			winReport.setVisible(false);
			Clients.showBusy(Msg.getMsg(Env.getCtx(), "Processing"));
			Events.echoEvent("onValidate", winReport, null);
		} else if (event.getTarget() == cboPrintFormat) {
			updateAllColumnsVisibility();
		} else if (event.getTarget() == chkExport) {
			cboExportType.setVisible(chkExport.isChecked());
		} else if ("onValidate".equals(event.getName())) {
			try {
				execute();
			} finally {
				Clients.clearBusy();
				infoWindowUI.invalidate();
			}
		}
	}

	private void execute() {
		ListItem li = cboPrintFormat.getSelectedItem();
		if (li == null || li.getValue() == null) {
			Dialog.error(0, "PrintFormatMandatory");
			return;
		}
		int pfId = Integer.parseInt(li.getValue().toString());
		boolean export = chkExport.isChecked();
		if (export) {
			ListItem expItem = cboExportType.getSelectedItem();
			if (expItem == null || expItem.getValue() == null) {
				Dialog.error(0, "ExportFileTypeMandatory");
				return;
			}
		}

		MInfoWindow iw = infoWindowUI.getInfoWindow();
		boolean allColumns = chkAllColumns.isChecked();
		int[] selectedRelatedIds = getSelectedRelatedInfoIds();
		MPrintFormat pf;
		try {
			pf = pfId == -1
				? MPrintFormat.createFromInfoWindow(Env.getCtx(), iw.getAD_InfoWindow_ID(), 0, null, allColumns, selectedRelatedIds, null)
				: MPrintFormat.get(Env.getCtx(), pfId, true);
		} catch (AdempiereException ex) {
			Dialog.error(0, "Error", ex.getMessage());
			return;
		}
		if (pf == null) {
			Dialog.error(0, "PrintFormatMandatory");
			return;
		}

		SQLFragment innerFilter = infoWindowUI.getReportInnerFilter();
		List<Object> selectedKeys = null;
		if (chkSelectedRowsOnly.isChecked()) {
			selectedKeys = infoWindowUI.getReportSelectedKeys();
			if (!selectedKeys.isEmpty()) {
				SQLFragment selectedFilter = buildInFilter(infoWindowUI.getKeySelectClause(), selectedKeys);
				if (selectedFilter != null)
					innerFilter = combineFilters(innerFilter, selectedFilter);
			}
		}

		String tableName = MTable.getTableName(Env.getCtx(), iw.getAD_Table_ID());
		MQuery query = new MQuery(tableName);
		MQuery displayQuery = infoWindowUI.getReportParameterQuery(tableName);
		if (selectedKeys != null && !selectedKeys.isEmpty()) {
			if (displayQuery == null)
				displayQuery = new MQuery(tableName);
			displayQuery.addRestriction("SelectedRows", MQuery.EQUAL, selectedKeys.size(),
				Msg.getMsg(Env.getCtx(), "Selected"), String.valueOf(selectedKeys.size()));
		}
		if (displayQuery != null)
			query.setReportProcessQuery(displayQuery);
		PrintInfo info = new PrintInfo(pf.getName(), pf.getAD_Table_ID(), 0, null);
		info.setDescription(query.getInfo());

		ReportEngine re = new ReportEngine(infoWindowUI.getInfoContext(), pf, query, info, false, null, infoWindowUI.getWindowNo(), innerFilter);
		if (export)
			export(re);
		else
			preview(re);
	}

	private int[] getSelectedRelatedInfoIds() {
		List<Integer> ids = new ArrayList<>();
		for (Checkbox chk : relatedInfoChecks) {
			if (chk.isChecked()) {
				Object attr = chk.getAttribute("AD_InfoRelated_ID");
				if (attr instanceof Integer id && id.intValue() > 0)
					ids.add(id);
			}
		}
		if (ids.isEmpty())
			return null;
		int[] arr = new int[ids.size()];
		for (int i = 0; i < ids.size(); i++)
			arr[i] = ids.get(i).intValue();
		return arr;
	}

	private static SQLFragment buildInFilter(String keySelectClause, List<Object> keys) {
		if (Util.isEmpty(keySelectClause, true) || keys == null || keys.isEmpty())
			return null;
		StringBuilder sb = new StringBuilder();
		List<Object> params = new ArrayList<>(keys.size());
		int idx = 0;
		while (idx < keys.size()) {
			int end = Math.min(idx + ORACLE_IN_LIMIT, keys.size());
			if (sb.length() > 0)
				sb.append(" OR ");
			sb.append(keySelectClause).append(" IN (");
			for (int i = idx; i < end; i++) {
				if (i > idx)
					sb.append(",");
				sb.append("?");
				params.add(keys.get(i));
			}
			sb.append(")");
			idx = end;
		}
		return new SQLFragment(sb.toString(), params);
	}

	private static SQLFragment combineFilters(SQLFragment first, SQLFragment second) {
		if (first == null || Util.isEmpty(first.sqlClause(), true))
			return second;
		if (second == null || Util.isEmpty(second.sqlClause(), true))
			return first;
		String sql = "(" + first.sqlClause() + ") AND (" + second.sqlClause() + ")";
		List<Object> params = new ArrayList<>();
		if (first.parameters() != null)
			params.addAll(first.parameters());
		if (second.parameters() != null)
			params.addAll(second.parameters());
		return new SQLFragment(sql, params);
	}

	private void preview(ReportEngine re) {
		winReport.onClose();
		ReportCtl.preview(re);
		if (infoWindowUI.getParent() instanceof Tabpanel tabPanel && tabPanel.getLinkedTab() != null)
			tabPanel.getLinkedTab().setSelected(true);
	}

	private void restorePopup() {
		if (winReport != null && anchorButton.getPage() != null) {
			winReport.setVisible(true);
			Popup popup = LayoutUtils.findPopup(anchorButton);
			if (popup != null && winReport.getParent() != popup)
				popup.appendChild(winReport);
			LayoutUtils.openPopupWindow(anchorButton, winReport, "before_end");
			winReport.setFocus(true);
		}
	}

	private void export(ReportEngine re) {
		File inputFile = null;
		try {
			ListItem li = cboExportType.getSelectedItem();
			if (li == null || li.getValue() == null) {
				Dialog.error(0, "FileInvalidExtension", null, result -> restorePopup());
				return;
			}
			String ext = li.getValue().toString();
			byte[] data = null;

			if ("pdf".equals(ext)) {
				data = re.createPDFData();
			} else if ("ps".equals(ext)) {
				ByteArrayOutputStream baos = new ByteArrayOutputStream();
				re.createPS(baos);
				data = baos.toByteArray();
			} else if ("xml".equals(ext)) {
				StringWriter sw = new StringWriter();
				re.createXML(sw);
				data = sw.getBuffer().toString().getBytes();
			} else if ("csv".equals(ext)) {
				StringWriter sw = new StringWriter();
				re.createCSV(sw, ',', re.getPrintFormat().getLanguage());
				data = sw.getBuffer().toString().getBytes();
			} else if ("ssv".equals(ext)) {
				StringWriter sw = new StringWriter();
				re.createCSV(sw, ';', re.getPrintFormat().getLanguage());
				data = sw.getBuffer().toString().getBytes();
			} else if ("txt".equals(ext)) {
				StringWriter sw = new StringWriter();
				re.createCSV(sw, '\t', re.getPrintFormat().getLanguage());
				data = sw.getBuffer().toString().getBytes();
			} else if ("html".equals(ext) || "htm".equals(ext)) {
				StringWriter sw = new StringWriter();
				re.createHTML(sw, false, re.getPrintFormat().getLanguage());
				data = sw.getBuffer().toString().getBytes();
			} else if ("xls".equals(ext)) {
				inputFile = File.createTempFile("Export", ".xls");
				re.createXLS(inputFile, re.getPrintFormat().getLanguage());
			} else if ("xlsx".equals(ext)) {
				inputFile = File.createTempFile("Export", ".xlsx");
				re.createXLSX(inputFile, re.getPrintFormat().getLanguage());
			} else {
				Dialog.error(0, "FileInvalidExtension", null, result -> restorePopup());
				return;
			}

			String fileName = re.getPrintFormat().getName() + "." + ext;
			AMedia media = data != null
				? new AMedia(fileName, null, "application/octet-stream", data)
				: new AMedia(fileName, null, "application/octet-stream", inputFile, true);
			Filedownload.save(media, fileName);
			winReport.onClose();
		} catch (Exception e) {
			if (inputFile != null && inputFile.exists())
				inputFile.delete();
			log.log(Level.SEVERE, "Failed to export InfoWindow report.", e);
			String msg = e.getLocalizedMessage();
			if (Util.isEmpty(msg, true))
				msg = e.getClass().getSimpleName();
			Dialog.error(0, "Error", msg, result -> restorePopup());
		}
	}
}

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

import org.adempiere.webui.component.Button;
import org.adempiere.webui.component.ConfirmPanel;
import org.adempiere.webui.component.Window;
import org.adempiere.webui.window.Dialog;
import org.compiere.model.MTable;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.idempiere.ad.infowindow.TransientInfoWindow;
import org.idempiere.db.util.SQLFragment;
import org.zkoss.zk.ui.event.Event;

/**
 * Embedded, non-destructive {@link InfoWindow} subclass used by the Info Window
 * Builder to render a live preview from an unsaved {@link TransientInfoWindow}
 * without writing any Application Dictionary records to the database.
 */
public class PreviewInfoWindow extends InfoWindow {

	private static final long serialVersionUID = 1L;

	private static final ThreadLocal<TransientInfoWindow> PENDING_TRANSIENT = new ThreadLocal<>();

	private TransientInfoWindow transientInfoWindow;
	private String lastExecutedSql = "";

	/**
	 * Create an embedded live-preview {@link InfoWindow} for the given unsaved
	 * {@link TransientInfoWindow}.
	 *
	 * @param windowNo parent window number
	 * @param transientIW unsaved in-memory info window definition
	 * @return initialized embedded preview window
	 */
	public static PreviewInfoWindow create(int windowNo, TransientInfoWindow transientIW) {
		String tableName = MTable.getTableName(Env.getCtx(), transientIW.getAD_Table_ID());
		String keyColumn = tableName + "_ID";
		PENDING_TRANSIENT.set(transientIW);
		try {
			return new PreviewInfoWindow(windowNo, tableName, keyColumn);
		} finally {
			PENDING_TRANSIENT.remove();
		}
	}

	private PreviewInfoWindow(int windowNo, String tableName, String keyColumn) {
		super(windowNo, tableName, keyColumn, "", false, 0, false, (SQLFragment) null);
		setAttribute(Window.MODE_KEY, Mode.EMBEDDED);
		setMode(Mode.EMBEDDED);
		setBorder("none");
		setClosable(false);
		setSizable(false);
		setTitle(null);
		setWidth("100%");
		setHeight("100%");
		setSclass("info-panel info-window-preview");

		// Hide OK/Cancel buttons so preview interactions never close or detach the builder
		if (confirmPanel != null) {
			Button okBtn = confirmPanel.getButton(ConfirmPanel.A_OK);
			if (okBtn != null) {
				okBtn.setVisible(false);
			}
			Button cancelBtn = confirmPanel.getButton(ConfirmPanel.A_CANCEL);
			if (cancelBtn != null) {
				cancelBtn.setVisible(false);
			}
		}
	}

	@Override
	protected void loadInfoWindowData() {
		this.transientInfoWindow = PENDING_TRANSIENT.get();
		this.infoWindow = this.transientInfoWindow;
		if (this.infoWindow != null) {
			this.infoWindow.setIsValid(true);
		}
	}

	@Override
	protected SQLFragment buildDataSQLFragment(int start, int end) {
		SQLFragment fragment = super.buildDataSQLFragment(start, end);
		lastExecutedSql = fragment != null ? fragment.sqlClause() : "";
		return fragment;
	}

	@Override
	protected boolean hasNew() {
		return false;
	}

	@Override
	protected boolean hasZoom() {
		return false;
	}

	@Override
	protected void runProcess(Object processIdObj) {
		String msg = Msg.getMsg(Env.getCtx(), "InfoWindowBuilder_PreviewProcessDisabled");
		if ("InfoWindowBuilder_PreviewProcessDisabled".equals(msg)) {
			msg = "Preview mode: process execution is disabled.";
		}
		Dialog.info(p_WindowNo, msg);
	}

	/**
	 * Execute the preview query immediately (used when entering Step 4 or clicking Refresh Preview).
	 */
	public void executePreviewQuery() {
		if (loadedOK()) {
			onQueryCallback(new Event("onQueryCallback", this));
		}
	}

	/**
	 * @return the most recent SQL fragment executed by this preview window
	 */
	public String getLastExecutedSql() {
		return lastExecutedSql;
	}
}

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
package org.idempiere.ad.infowindow;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

import org.adempiere.model.MInfoProcess;
import org.adempiere.model.MInfoRelated;
import org.compiere.model.AccessSqlParser.TableInfo;
import org.compiere.model.MInfoColumn;
import org.compiere.model.MInfoWindow;

/**
 * In-memory {@link MInfoWindow} wrapper holding unsaved columns, processes,
 * and related info definitions so SQL validation and live ZK preview can run
 * without writing anything to the database or migration script log.
 */
public class TransientInfoWindow extends MInfoWindow {

	private static final long serialVersionUID = 1L;

	private final MInfoColumn[] transientColumns;
	private final MInfoProcess[] transientProcesses;
	private final MInfoRelated[] transientRelated;

	/**
	 * @param ctx context
	 * @param columns in-memory info columns
	 * @param processes in-memory info processes
	 * @param related in-memory related info windows
	 */
	public TransientInfoWindow(Properties ctx, MInfoColumn[] columns, MInfoProcess[] processes, MInfoRelated[] related) {
		super(ctx, 0, (String) null);
		this.transientColumns = columns != null ? columns : new MInfoColumn[0];
		this.transientProcesses = processes != null ? processes : new MInfoProcess[0];
		this.transientRelated = related != null ? related : new MInfoRelated[0];
	}

	@Override
	public String get_Translation(String columnName, String AD_Language, boolean reload, boolean fallback) {
		return get_ValueAsString(columnName);
	}

	@Override
	public synchronized MInfoColumn[] getInfoColumns() {
		return transientColumns;
	}

	@Override
	public synchronized MInfoColumn[] getInfoColumns(TableInfo[] tableInfos) {
		List<MInfoColumn> list = new ArrayList<>();
		for (MInfoColumn ic : transientColumns) {
			if (ic.isActive() && ic.isColumnAccess(tableInfos)) {
				list.add(ic);
			}
		}
		return list.toArray(new MInfoColumn[0]);
	}

	@Override
	public synchronized MInfoColumn[] getInfoColumns(boolean requery, boolean checkDisplay) {
		if (checkDisplay) {
			List<MInfoColumn> list = new ArrayList<>();
			for (MInfoColumn ic : transientColumns) {
				if (ic.isActive() && ic.isDisplayed()) {
					list.add(ic);
				}
			}
			return list.toArray(new MInfoColumn[0]);
		}
		return transientColumns;
	}

	@Override
	public MInfoProcess[] getInfoProcess(boolean requery) {
		List<MInfoProcess> list = new ArrayList<>(Arrays.asList(transientProcesses));
		list.removeIf(p -> !p.isActive());
		checkProcessRight(list);
		return list.toArray(new MInfoProcess[0]);
	}

	@Override
	public MInfoRelated[] getInfoRelated(boolean requery) {
		List<MInfoRelated> list = new ArrayList<>();
		for (MInfoRelated ir : transientRelated) {
			if (ir.isActive()) {
				list.add(ir);
			}
		}
		return list.toArray(new MInfoRelated[0]);
	}
}

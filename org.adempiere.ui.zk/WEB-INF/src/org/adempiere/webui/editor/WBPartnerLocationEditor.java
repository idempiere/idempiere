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
package org.adempiere.webui.editor;

import java.util.Objects;

import javax.swing.event.ListDataEvent;

import org.adempiere.webui.component.BPartnerLocationbox;
import org.adempiere.webui.component.Combobox;
import org.adempiere.webui.theme.ThemeManager;
import org.adempiere.webui.util.Icon;
import org.compiere.model.GridField;
import org.compiere.model.MBPartnerLocation;
import org.compiere.model.MLocation;
import org.compiere.util.Env;
import org.compiere.util.Util;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.Events;

/**
 * Specialized Table/TableDir editor for Business Partner Location fields ({@code C_BPartner_Location}).<br/>
 * Displays an inline location button when a location is selected and shows the formatted multi-line
 * address as a hover tooltip on both the combobox and the location button.
 */
public class WBPartnerLocationEditor extends AbstractTableDirEditor {

	private boolean tooltipInitialized = false;
	private Object lastTooltipValue = null;

	/**
	 * @param gridField
	 */
	public WBPartnerLocationEditor(GridField gridField) {
		this(gridField, false, null);
	}

	/**
	 * @param gridField
	 * @param tableEditor
	 * @param editorConfiguration
	 */
	public WBPartnerLocationEditor(GridField gridField, boolean tableEditor, IEditorConfiguration editorConfiguration) {
		super(new BPartnerLocationbox(createCombobox(gridField.isAutocomplete())), gridField, tableEditor, editorConfiguration);
		initLocationButton();
	}

	/**
	 * Initialize inline location button icon, click listener, and initial tooltip state.
	 */
	private void initLocationButton() {
		if (ThemeManager.isUseFontIconForImage())
			getComponent().getButton().setIconSclass(Icon.getIconSclass(Icon.LOCATION));
		else
			getComponent().setButtonImage(ThemeManager.getThemeResource("images/Location16.png"));

		getComponent().addEventListener(Events.ON_CLICK, this);
		updateLocationButtonAndTooltip(true);
	}

	@Override
	public BPartnerLocationbox getComponent() {
		return (BPartnerLocationbox) component;
	}

	@Override
	protected Combobox getCombobox() {
		return getComponent().getCombobox();
	}

	@Override
	public boolean isReadWrite() {
		return getComponent().isEnabled();
	}

	@Override
	public void setReadWrite(boolean readWrite) {
		getComponent().setEnabled(readWrite);
	}

	@Override
	public void setValue(Object value) {
		super.setValue(value);
		updateLocationButtonAndTooltip(false);
	}

	@Override
	public void actionRefresh() {
		super.actionRefresh();
		updateLocationButtonAndTooltip(true);
	}

	@Override
	public void contentsChanged(ListDataEvent e) {
		super.contentsChanged(e);
		updateLocationButtonAndTooltip(true);
	}

	@Override
	public void onEvent(Event event) {
		if (Events.ON_CLICK.equals(event.getName()) && event.getTarget() == getComponent().getButton()) {
			actionLocation();
			return;
		}
		super.onEvent(event);
		if (Events.ON_SELECT.equalsIgnoreCase(event.getName()) || Events.ON_BLUR.equalsIgnoreCase(event.getName())) {
			updateLocationButtonAndTooltip(false);
		}
	}

	/**
	 * Update visibility of the inline location button and the hover tooltip for the selected location.
	 * @param forceRefresh true to bypass the last resolved value cache and re-query the address
	 */
	protected void updateLocationButtonAndTooltip(boolean forceRefresh) {
		Object currentValue = getValue();
		if (!forceRefresh && tooltipInitialized && Objects.equals(lastTooltipValue, currentValue)) {
			return;
		}
		tooltipInitialized = true;
		lastTooltipValue = currentValue;

		MBPartnerLocation bpl = resolveBPartnerLocation(currentValue);
		if (bpl != null && bpl.getC_Location_ID() > 0) {
			getComponent().setButtonVisible(true);
			MLocation location = MLocation.get(Env.getCtx(), bpl.getC_Location_ID(), null);
			getComponent().setToolTipText(formatAddressTooltip(location));
		} else {
			getComponent().setButtonVisible(false);
			getComponent().setToolTipText(getDescription());
		}
	}

	/**
	 * Format a multi-line address tooltip (including translated country) respecting reverse address order.
	 * Falls back to the field's AD Description when location data is empty.
	 * @param location
	 * @return formatted tooltip text
	 */
	protected String formatAddressTooltip(MLocation location) {
		if (location == null || location.getC_Location_ID() <= 0)
			return getDescription();

		String addressLines = location.toStringCR();
		if (addressLines != null) {
			addressLines = addressLines.replaceAll("(?m)^\\s*\\n", "").trim();
		} else {
			addressLines = "";
		}

		String country = location.getCountry(false, Env.getAD_Language(Env.getCtx()));
		StringBuilder sb = new StringBuilder();
		if (location.isAddressLinesReverse()) {
			if (!Util.isEmpty(country, true))
				sb.append(country.trim());
			if (!Util.isEmpty(addressLines, true)) {
				if (sb.length() > 0)
					sb.append("\n");
				sb.append(addressLines);
			}
		} else {
			if (!Util.isEmpty(addressLines, true))
				sb.append(addressLines);
			if (!Util.isEmpty(country, true)) {
				if (sb.length() > 0)
					sb.append("\n");
				sb.append(country.trim());
			}
		}
		return sb.length() > 0 ? sb.toString() : getDescription();
	}
}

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
package org.adempiere.webui.component;

import org.adempiere.webui.LayoutUtils;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zul.Div;

/**
 * Composite component of {@link Combobox} and inline location action {@link Button}.<br/>
 * For Business Partner Location editors.
 */
public class BPartnerLocationbox extends Div {
	/**
	 * generated serial id
	 */
	private static final long serialVersionUID = -4928173645102938475L;

	/** Combobox for selecting C_BPartner_Location record */
	protected Combobox combo;
	/** Button to open location dialog */
	protected Button btn;

	/**
	 * @param combobox Combobox component (e.g. EditorCombobox or EditorAutoComplete)
	 */
	public BPartnerLocationbox(Combobox combobox) {
		if (combobox == null) {
			throw new IllegalArgumentException("Combobox cannot be null");
		}
		this.combo = combobox;
		initComponents();
	}

	/**
	 * Layout component
	 */
	private void initComponents() {
		appendChild(combo);

		btn = new Button();
		btn.setTabindex(-1);
		btn.setSclass("editor-button");
		setButtonVisible(false);

		LayoutUtils.addSclass("bpartner-location-editor", this);
	}

	/**
	 * Set image URL of location button
	 * @param imageSrc
	 */
	public void setButtonImage(String imageSrc) {
		btn.setImage(imageSrc);
	}

	/**
	 * @return Combobox component
	 */
	public Combobox getCombobox() {
		return combo;
	}

	/**
	 * @return Location action Button component
	 */
	public Button getButton() {
		return btn;
	}

	/**
	 * Enable or disable the combobox without hiding the location action button.
	 * @param enabled
	 */
	public void setEnabled(boolean enabled) {
		combo.setEnabled(enabled);
		combo.setButtonVisible(enabled);
		if (enabled) {
			LayoutUtils.removeSclass("editor-input-disd", combo);
		} else {
			LayoutUtils.addSclass("editor-input-disd", combo);
		}
	}

	/**
	 * @return true if combobox is enabled, false otherwise
	 */
	public boolean isEnabled() {
		return combo.isEnabled();
	}

	/**
	 * Show or hide (attach/detach) the inline location button independently of combobox enablement.
	 * @param visible
	 */
	public void setButtonVisible(boolean visible) {
		btn.setVisible(visible);
		btn.setEnabled(visible);
		if (visible) {
			if (btn.getParent() != this)
				appendChild(btn);
		} else {
			if (btn.getParent() != null)
				btn.detach();
		}
	}

	/**
	 * @return true if the inline location button is visible and attached
	 */
	public boolean isButtonVisible() {
		return btn.isVisible() && btn.getParent() == this;
	}

	@Override
	public boolean addEventListener(String evtnm, EventListener<?> listener) {
		if (Events.ON_CLICK.equals(evtnm)) {
			return btn.addEventListener(evtnm, listener);
		} else {
			return combo.addEventListener(evtnm, listener);
		}
	}

	@Override
	public void setTooltiptext(String tooltiptext) {
		super.setTooltiptext(tooltiptext);
		combo.setTooltiptext(tooltiptext);
		btn.setTooltiptext(tooltiptext);
	}

	/**
	 * Set tooltip text on container, combobox, and button
	 * @param tooltiptext
	 */
	public void setToolTipText(String tooltiptext) {
		setTooltiptext(tooltiptext);
	}

	@Override
	public void focus() {
		combo.focus();
	}
}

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
package org.adempiere.webui.panel;

import org.adempiere.webui.apps.form.WInfoWindowBuilder;

/**
 * {@link ADForm} wrapper for {@link WInfoWindowBuilder}.
 * Opens in {@link Mode#HIGHLIGHTED} modal mode when launched from a window toolbar
 * (with {@code ProcessInfo}), and in {@link Mode#EMBEDDED} tab mode when launched
 * from the Application Menu.
 */
@org.idempiere.ui.zk.annotation.Form
public class WInfoWindowBuilderForm extends ADForm {

	private static final long serialVersionUID = 1L;

	private final WInfoWindowBuilder controller;
	private boolean initialized;

	public WInfoWindowBuilderForm(WInfoWindowBuilder controller) {
		this.controller = controller;
	}

	@Override
	public Mode getWindowMode() {
		return getProcessInfo() != null ? Mode.HIGHLIGHTED : Mode.EMBEDDED;
	}

	@Override
	public boolean setVisible(boolean visible) {
		boolean ok = super.setVisible(visible);
		if (visible && !initialized && getProcessInfo() != null) {
			initialized = true;
			setWidth("92%");
			setHeight("90%");
			setClosable(true);
			setSizable(true);
			setMaximizable(true);
			setBorder("normal");
			controller.initForm();
		}
		return ok;
	}

	@Override
	protected void initForm() {
		if (!initialized && getProcessInfo() == null) {
			initialized = true;
			controller.initForm();
		}
	}
}

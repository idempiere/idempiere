/******************************************************************************
 * Copyright (C) 2026 iDempiere Contributors                                  *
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
package org.idempiere.ui.zk.json.layout;

import org.adempiere.base.event.AbstractEventHandler;
import org.adempiere.base.event.IEventTopics;
import org.compiere.model.MTab;
import org.compiere.model.MUserDefTab;
import org.compiere.model.PO;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.osgi.service.event.Event;

/**
 * OSGi event handler that validates {@code LayoutConfig} JSON before saving
 * {@link MTab} and {@link MUserDefTab} records.
 */
public class LayoutConfigEventHandler extends AbstractEventHandler {

	@Override
	protected void doHandleEvent(Event event) {
		String topic = event.getTopic();
		if (!IEventTopics.PO_BEFORE_NEW.equals(topic) && !IEventTopics.PO_BEFORE_CHANGE.equals(topic)) {
			return;
		}
		PO po = getPO(event);
		if (po == null) {
			return;
		}
		String layoutConfig = null;
		boolean changed = IEventTopics.PO_BEFORE_NEW.equals(topic);
		if (po instanceof MTab tab) {
			layoutConfig = tab.getLayoutConfig();
			changed = changed || tab.is_ValueChanged(MTab.COLUMNNAME_LayoutConfig);
		} else if (po instanceof MUserDefTab userDefTab) {
			layoutConfig = userDefTab.getLayoutConfig();
			changed = changed || userDefTab.is_ValueChanged(MUserDefTab.COLUMNNAME_LayoutConfig);
		} else {
			return;
		}

		if (changed && !Util.isEmpty(layoutConfig, true)) {
			LayoutValidator.ValidationResult result = LayoutValidator.validate(layoutConfig);
			if (!result.isValid()) {
				addErrorMessage(event, Msg.getMsg(po.getCtx(), "InvalidLayoutConfig", new Object[] { result.getErrorMessage() }));
			}
		}
	}

	@Override
	protected void initialize() {
		registerTableEvent(IEventTopics.PO_BEFORE_NEW, MTab.Table_Name);
		registerTableEvent(IEventTopics.PO_BEFORE_CHANGE, MTab.Table_Name);
		registerTableEvent(IEventTopics.PO_BEFORE_NEW, MUserDefTab.Table_Name);
		registerTableEvent(IEventTopics.PO_BEFORE_CHANGE, MUserDefTab.Table_Name);
	}
}

/**********************************************************************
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
*                                                                     *
* Contributors:                                                       *
* - Diego Ruiz, BX Service GmbH                                       *
**********************************************************************/
package org.adempiere.webui.editor;

import org.adempiere.base.Core;
import org.adempiere.webui.LayoutUtils;
import org.adempiere.webui.adwindow.AbstractADWindowContent;
import org.adempiere.webui.event.DialogEvents;
import org.adempiere.webui.session.SessionManager;
import org.adempiere.webui.window.WJsonEditorDialog;
import org.compiere.model.GridField;
import org.compiere.util.Util;


public class WJsonEditor extends WStringEditor {
	
	/**
	 * 
	 * @param gridField
	 */
	public WJsonEditor(GridField gridField) {
		super(gridField);
		getComponent().setMultiline(true);
		setChangeEventWhenEditing(false);
	}
	
	/**
	 * 
	 * @param gridField
	 * @param tableEditor
	 * @param editorConfiguration
	 */
    public WJsonEditor(GridField gridField, boolean tableEditor, IEditorConfiguration editorConfiguration) {
        super(gridField, tableEditor, editorConfiguration);
        getComponent().setMultiline(true);
        setChangeEventWhenEditing(false);
    }
    
    @Override
    public void setValue(Object value) {
    	super.setValue(value);

    	String prettyValue = null;
    	if (value != null && !Util.isEmpty(value.toString())) {
    		try {
    			prettyValue = Util.prettifyJSONString(value.toString());
    			if (! prettyValue.equals(value)) {
        			getComponent().setText(prettyValue);
    			}
    		} catch (RuntimeException ignored) {
    			// keep raw text if value is not yet valid JSON
    		}
    	}
    }

    @Override
    protected void openEditorDialog() {
    	AbstractADWindowContent adwindowContent = findADWindowContent();
    	String jsonSchema = resolveJsonSchema(adwindowContent);
    	final WJsonEditorDialog dialog = new WJsonEditorDialog(gridField.getVO().Header, getDisplay(),
    			isReadWrite(), gridField.getFieldLength(), jsonSchema);
    	dialog.addEventListener(DialogEvents.ON_WINDOW_CLOSE, event -> {
    		if (adwindowContent != null) {
    			adwindowContent.hideBusyMask();
    		}
    		if (!dialog.isCancelled()) {
    			applyEditorDialogResult(dialog.getText());
    		}
    	});
    	if (adwindowContent != null) {
    		adwindowContent.getComponent().getParent().appendChild(dialog);
    		adwindowContent.showBusyMask(dialog);
    		LayoutUtils.openOverlappedWindow(adwindowContent.getComponent().getParent(), dialog, "middle_center");
    	} else {
    		SessionManager.getAppDesktop().showWindow(dialog);
    	}
    	dialog.focus();
    }

    /**
     * Resolve an optional JSON Schema for the current field using {@link Core#getJsonSchema(String)}
     * with the fully qualified {@code TableName.ColumnName} identifier.
     * @param adwindowContent active window content (may be null)
     * @return JSON Schema string or null
     */
    protected String resolveJsonSchema(AbstractADWindowContent adwindowContent) {
    	if (gridField == null || Util.isEmpty(gridField.getColumnName(), true)) {
    		return null;
    	}
    	String tableName = null;
    	if (gridField.getGridTab() != null) {
    		tableName = gridField.getGridTab().getTableName();
    	} else if (adwindowContent != null && adwindowContent.getActiveGridTab() != null) {
    		tableName = adwindowContent.getActiveGridTab().getTableName();
    	}
    	String identifier = !Util.isEmpty(tableName, true)
    			? tableName + "." + gridField.getColumnName()
    			: gridField.getColumnName();
    	return Core.getJsonSchema(identifier);
    }
}

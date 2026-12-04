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
 *                                                                     *
 * Contributors:                                                       *
 * - devCoffee                                                         *
 **********************************************************************/
package org.adempiere.webui.editor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.StringJoiner;
import java.util.logging.Level;

import org.adempiere.webui.ValuePreference;
import org.adempiere.webui.apps.AEnv;
import org.adempiere.webui.component.ChosenSearchBox;
import org.adempiere.webui.event.ContextMenuEvent;
import org.adempiere.webui.event.ContextMenuListener;
import org.adempiere.webui.event.DialogEvents;
import org.adempiere.webui.event.ValueChangeEvent;
import org.adempiere.webui.factory.InfoManager;
import org.adempiere.webui.info.InfoWindow;
import org.adempiere.webui.panel.IHelpContext;
import org.adempiere.webui.panel.InfoPanel;
import org.adempiere.webui.part.WindowContainer;
import org.adempiere.webui.session.SessionManager;
import org.adempiere.webui.theme.ThemeManager;
import org.adempiere.webui.util.Icon;
import org.adempiere.webui.window.WFieldRecordInfo;
import org.compiere.model.GridField;
import org.compiere.model.Lookup;
import org.compiere.model.MLookup;
import org.compiere.model.MSysConfig;
import org.compiere.model.X_AD_CtxHelp;
import org.compiere.util.CLogger;
import org.compiere.util.DisplayType;
import org.compiere.util.EditableMultiSelection;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.ValueNamePair;
import org.idempiere.db.util.SQLFragment;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zul.ListModel;
import org.zkoss.zul.ListModelList;
import org.zkoss.zul.ListSubModel;

/**
 * Default editor for {@link DisplayType#ChosenMultipleSelectionSearchEditable}.<br/>
 * Works like {@link WChosenboxSearchEditor}, but the info window is opened with its editable info columns
 * (IsReadOnly=N) enabled for the selected rows, and the value keeps the record IDs together with the typed
 * values, in the format of {@link EditableMultiSelection}.
 */
public class WEditableChosenboxSearchEditor extends WEditor implements ContextMenuListener
{
	private static final String[] LISTENER_EVENTS = {Events.ON_CLICK, Events.ON_SELECT};
	/** Default maximum number of rows of the auto complete list */
	private static final int DEFAULT_AUTO_COMPLETE_MAX_ROWS = 25;
	private static final CLogger log = CLogger.getCLogger(WEditableChosenboxSearchEditor.class);

	private Lookup lookup;
	private String m_tableName;
	private String m_keyColumnName;
	/** Current value */
	private EditableMultiSelection selection = new EditableMultiSelection();
	/** Info panel opened by this editor */
	private InfoPanel infoPanel;
	private AutoCompleteListModel model = new AutoCompleteListModel();
	private InfoListSubModel subModel;
	/** true while this editor is firing a value change */
	private boolean settingValue;

	/**
	 * @param gridField
	 */
	public WEditableChosenboxSearchEditor(GridField gridField)
	{
		this(gridField, false, null);
	}

	/**
	 * @param gridField
	 * @param tableEditor
	 * @param editorConfiguration
	 */
	public WEditableChosenboxSearchEditor(GridField gridField, boolean tableEditor, IEditorConfiguration editorConfiguration)
	{
		super(new ChosenSearchBox(), gridField, tableEditor, editorConfiguration);
		lookup = gridField.getLookup();
		init();
	}

	@Override
	public ChosenSearchBox getComponent()
	{
		return (ChosenSearchBox) super.getComponent();
	}

	@Override
	public boolean isReadWrite()
	{
		return getComponent().isEnabled();
	}

	@Override
	public void setReadWrite(boolean readWrite)
	{
		getComponent().setEnabled(readWrite);
	}

	/**
	 * Initialise editor
	 */
	private void init()
	{
		if (ThemeManager.isUseFontIconForImage())
			getComponent().getButton().setIconSclass(Icon.getIconSclass(Icon.MORE));
		else
			getComponent().getButton().setImage(ThemeManager.getThemeResource("images/PickOpen16.png"));

		popupMenu = new WEditorPopupMenu(false, true, isShowPreference(), false, false, false, lookup);
		popupMenu.removeNewUpdateMenu();
		addChangeLogMenu(popupMenu);

		setTableAndKeyColumn();
		subModel = new InfoListSubModel(lookup, gridField, m_tableName, m_keyColumnName);
		getComponent().getChosenbox().setModel(model);
	}

	@Override
	public void setValue(Object value)
	{
		if (settingValue)
			return;
		selection = parseSelection(value);
		refreshChosenbox();
	}

	@Override
	public Object getValue()
	{
		return selection.format();
	}

	@Override
	public String getDisplay()
	{
		StringBuilder display = new StringBuilder();
		LinkedHashSet<ValueNamePair> selectedItems = getComponent().getChosenbox().getSelectedObjects();
		if (selectedItems != null)
		{
			for (ValueNamePair selectedItem : selectedItems)
			{
				if (display.length() > 0)
					display.append(", ");
				display.append(selectedItem.getName());
			}
		}
		return display.toString();
	}

	@Override
	public String[] getEvents()
	{
		return LISTENER_EVENTS;
	}

	@Override
	public void setTableEditor(boolean b)
	{
		super.setTableEditor(b);
		getComponent().setTableEditorMode(b);
	}

	@Override
	public void dynamicDisplay(Properties ctx)
	{
		if (lookup instanceof MLookup)
			((MLookup) lookup).getLookupInfo().ctx = ctx;
		super.dynamicDisplay(ctx);
	}

	/**
	 * @return Lookup
	 */
	public Lookup getLookup()
	{
		return lookup;
	}

	@Override
	public void onEvent(Event event)
	{
		if (Events.ON_CLICK.equals(event.getName()))
		{
			if (infoPanel != null)
			{
				infoPanel.detach();
				infoPanel = null;
			}
			actionButton();
		}
		else if (Events.ON_SELECT.equalsIgnoreCase(event.getName()))
		{
			applyChosenboxItems();
		}
	}

	@Override
	public void onMenu(ContextMenuEvent evt)
	{
		if (WEditorPopupMenu.PREFERENCE_EVENT.equals(evt.getContextEvent()))
		{
			if (isShowPreference())
				ValuePreference.start(getComponent(), getGridField(), getValue());
		}
		else if (WEditorPopupMenu.CHANGE_LOG_EVENT.equals(evt.getContextEvent()))
		{
			WFieldRecordInfo.start(gridField);
		}
	}

	/**
	 * Items added or removed directly in the chosenbox (auto complete or item removal):
	 * keep the typed values of the IDs that are still selected.
	 */
	private void applyChosenboxItems()
	{
		EditableMultiSelection newSelection = new EditableMultiSelection();
		LinkedHashSet<ValueNamePair> selectedItems = getComponent().getChosenbox().getSelectedObjects();
		if (selectedItems != null)
		{
			for (ValueNamePair selectedItem : selectedItems)
			{
				int id = toID(selectedItem.getValue());
				if (id > 0)
					newSelection.add(id, selection.getValues(id));
			}
		}
		updateValue(newSelection);
	}

	/**
	 * Open the info window with the editable columns enabled for the selected rows
	 */
	private void actionButton()
	{
		if (lookup == null)
			return;
		if (m_tableName == null)
			setTableAndKeyColumn();

		InfoPanel ip = InfoManager.create(lookup, gridField, m_tableName, m_keyColumnName, null, true, getSQLFilter());
		if (ip == null)
			return;
		if (ip instanceof InfoWindow)
			((InfoWindow) ip).enableEditOnSelection();
		showInfoPanel(ip);
	}

	/**
	 * Open {@link InfoPanel}
	 * @param ip InfoPanel
	 */
	protected void showInfoPanel(final InfoPanel ip)
	{
		ip.setVisible(true);
		ip.setStyle("border: 2px");
		ip.setClosable(true);
		infoPanel = ip;
		ip.addEventListener(DialogEvents.ON_WINDOW_CLOSE, event -> {
			Component component = SessionManager.getAppDesktop().getActiveWindow();
			if (component instanceof IHelpContext)
				Events.sendEvent(new Event(WindowContainer.ON_WINDOW_CONTAINER_SELECTION_CHANGED_EVENT, component));
			else
				SessionManager.getAppDesktop().updateHelpContext(X_AD_CtxHelp.CTXTYPE_Home, 0);

			infoPanel = null;
			Object[] selectedKeys = ip.getSelectedKeys();
			if (!ip.isCancelled() && selectedKeys != null && selectedKeys.length > 0)
				addInfoSelection(ip, selectedKeys);
			getComponent().getChosenbox().focus();
		});
		ip.setId(ip.getTitle() + "_" + ip.getWindowNo());
		AEnv.showWindow(ip);
	}

	/**
	 * IDs already selected are kept; the ones chosen in the info window are appended
	 * and, if already selected, keep their values merged with the values edited in the info window
	 * (a column changed back to the original value in the info window is no longer an edited column).
	 * @param ip info panel
	 * @param selectedKeys keys selected in the info panel
	 */
	private void addInfoSelection(InfoPanel ip, Object[] selectedKeys)
	{
		Map<Integer, Map<String, Object>> valuesByRecord = ip instanceof InfoWindow
				? ((InfoWindow) ip).getEditableValuesOfSelection()
				: Collections.emptyMap();
		Map<Integer, Set<String>> editedColumnsByRecord = ip instanceof InfoWindow
				? ((InfoWindow) ip).getEditedColumnsOfSelection()
				: Collections.emptyMap();

		EditableMultiSelection newSelection = EditableMultiSelection.parse(selection.format());
		for (Object key : selectedKeys)
		{
			int id = toID(key);
			if (id <= 0)
				continue;
			// the info window returns only the columns edited there: keep the values edited before,
			// except the columns changed back to the original value in the info window
			Map<String, Object> values = new LinkedHashMap<>(newSelection.getValues(id));
			Set<String> editedColumns = editedColumnsByRecord.get(id);
			if (editedColumns != null)
				values.keySet().removeAll(editedColumns);
			Map<String, Object> editedValues = valuesByRecord.get(id);
			if (editedValues != null)
				values.putAll(editedValues);
			newSelection.add(id, values);
		}
		updateValue(newSelection);
		refreshChosenbox();
	}

	/**
	 * Set new value and fire value change event
	 * @param newSelection
	 */
	private void updateValue(EditableMultiSelection newSelection)
	{
		String oldValue = selection.format();
		String newValue = newSelection.format();
		if (Objects.equals(oldValue, newValue))
			return;
		try
		{
			settingValue = true;
			if (gridField != null)
				gridField.setLookupEditorSettingValue(true);
			selection = newSelection;
			fireValueChange(new ValueChangeEvent(this, getColumnName(), oldValue, newValue));
		}
		finally
		{
			if (gridField != null)
				gridField.setLookupEditorSettingValue(false);
			settingValue = false;
		}
	}

	/**
	 * Refresh chosenbox items from {@link #selection}
	 */
	private void refreshChosenbox()
	{
		LinkedHashSet<ValueNamePair> selectedItems = new LinkedHashSet<>();
		for (Integer id : selection.getIDs())
			selectedItems.add(new ValueNamePair(id.toString(), getItemLabel(id)));
		model.clear();
		model.addAll(selectedItems);
		getComponent().getChosenbox().setSelectedObjects(selectedItems);
	}

	/**
	 * Label of a chosenbox item: record name followed by the edited columns,
	 * for example "Name (Column: value, Column: value)".
	 * @param id record ID
	 * @return item label
	 */
	private String getItemLabel(int id)
	{
		StringBuilder label = new StringBuilder(lookup != null ? lookup.getDisplay(id) : String.valueOf(id));
		Map<String, String> values = selection.getValues(id);
		if (values == null || values.isEmpty())
			return label.toString();

		StringJoiner columns = new StringJoiner(", ", " (", ")");
		for (Map.Entry<String, String> column : values.entrySet())
			columns.add(Msg.translate(Env.getCtx(), column.getKey()) + ": " + column.getValue());

		return label.append(columns).toString();
	}

	/**
	 * @param value
	 * @return parsed selection, empty if value is null or invalid
	 */
	private EditableMultiSelection parseSelection(Object value)
	{
		if (value == null)
			return new EditableMultiSelection();
		try
		{
			return EditableMultiSelection.parse(value.toString());
		}
		catch (IllegalArgumentException e)
		{
			log.log(Level.WARNING, getColumnName() + ": " + e.getMessage());
			return new EditableMultiSelection();
		}
	}

	/**
	 * @param key
	 * @return key as integer ID, 0 if it is not a valid ID
	 */
	private int toID(Object key)
	{
		if (key instanceof Number)
			return ((Number) key).intValue();
		try
		{
			return key != null ? Integer.parseInt(key.toString().trim()) : 0;
		}
		catch (NumberFormatException e)
		{
			return 0;
		}
	}

	/**
	 * Set {@link #m_tableName} and {@link #m_keyColumnName}
	 */
	private void setTableAndKeyColumn()
	{
		if (lookup instanceof MLookup)
		{
			m_keyColumnName = ((MLookup) lookup).getColumnName();
			if (m_keyColumnName.contains("."))
			{
				m_tableName = m_keyColumnName.substring(0, m_keyColumnName.indexOf("."));
				m_keyColumnName = m_keyColumnName.substring(m_keyColumnName.indexOf(".") + 1);
			}
			else
				m_tableName = m_keyColumnName.substring(0, m_keyColumnName.length() - 3);
		}
		else
		{
			m_keyColumnName = getColumnName();
			m_tableName = m_keyColumnName.substring(0, m_keyColumnName.length() - 3);
		}
		if ("M_Product_ID".equals(m_keyColumnName) && lookup != null)
		{
			//	Reset
			Env.setContext(Env.getCtx(), lookup.getWindowNo(), Env.TAB_INFO, "M_Product_ID", "0");
			Env.setContext(Env.getCtx(), lookup.getWindowNo(), Env.TAB_INFO, "M_AttributeSetInstance_ID", "0");
			Env.setContext(Env.getCtx(), lookup.getWindowNo(), Env.TAB_INFO, "M_Locator_ID", "0");
		}
	}

	/**
	 * @return SQL filter from {@link #lookup} validation code
	 */
	private SQLFragment getSQLFilter()
	{
		if (lookup == null)
			return null;
		String validation = lookup.getValidation();
		if (validation == null)
			validation = "";
		List<Object> params = new ArrayList<>();
		if (validation.indexOf('@') != -1)
		{
			Properties ctx = lookup instanceof MLookup ? ((MLookup) lookup).getLookupInfo().ctx : Env.getCtx();
			String validated = Env.parseContextForSql(ctx, lookup.getWindowNo(), validation, false, params);
			if (validated.length() == 0)
				log.severe(getColumnName() + " - Cannot Parse=" + validation);
			else
				validation = validated;
		}
		return new SQLFragment(validation, params);
	}

	/**
	 * Chosenbox model with auto complete from the info window
	 */
	private class AutoCompleteListModel extends ListModelList<ValueNamePair> implements ListSubModel<ValueNamePair>
	{
		private static final long serialVersionUID = -2416624520466135263L;

		@Override
		public ListModel<ValueNamePair> getSubModel(Object value, int nRows)
		{
			subModel.setSQLFilter(getSQLFilter());
			int maxRows = MSysConfig.getIntValue(MSysConfig.ZK_SEARCH_AUTO_COMPLETE_MAX_ROWS, DEFAULT_AUTO_COMPLETE_MAX_ROWS, Env.getAD_Client_ID(Env.getCtx()));
			ListModel<ValueNamePair> subList = subModel.getSubModel(value, maxRows);
			getComponent().getChosenbox().setSubListModel(subList);
			return subList;
		}
	}
}

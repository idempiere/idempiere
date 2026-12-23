/******************************************************************************
 * Product: Posterita Ajax UI 												  *
 * Copyright (C) 2007 Posterita Ltd.  All Rights Reserved.                    *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 * For the text or an alternative of this public license, you may reach us    *
 * Posterita Ltd., 3, Draper Avenue, Quatre Bornes, Mauritius                 *
 * or via info@posterita.org or http://www.posterita.org/                     *
 *                                                                            *
 * Contributor:                                                               *
 *   Andreas Sumerauer                                                        *
 *****************************************************************************/

package org.adempiere.webui.editor;

import org.adempiere.webui.component.Combobox;
import org.compiere.model.GridField;
import org.compiere.model.Lookup;

/**
 * Default editor for display type TableDir, TableDirUU, Table, TableUU and List.
 * Implemented with {@link Combobox} or auto-complete combobox (AD_Field.IsAutoComplete=Y) component.
 * @author  <a href="mailto:agramdass@gmail.com">Ashley G Ramdass</a>
 * @date    Mar 12, 2007
 */
public class WTableDirEditor extends AbstractTableDirEditor
{
	/**
	 * @param gridField
	 */
	public WTableDirEditor(GridField gridField)
	{
		this(gridField, false, null);
	}

	/**
	 * @param gridField
	 * @param tableEditor
	 * @param editorConfiguration
	 */
	public WTableDirEditor(GridField gridField, boolean tableEditor, IEditorConfiguration editorConfiguration)
	{
		super(createCombobox(gridField.isAutocomplete()), gridField, tableEditor, editorConfiguration);
	}

	/**
	 * Constructor for use if a grid field is unavailable
	 *
	 * @param lookup		Store of selectable data
	 * @param label			field label
	 * @param description	description of component
	 * @param mandatory		whether field is mandatory
	 * @param readonly		whether or not the editor is read only
	 * @param updateable	whether the editor contents can be changed
	 */
	public WTableDirEditor(Lookup lookup, String label, String description, boolean mandatory, boolean readonly, boolean updateable)
	{
		this(lookup, label, description, mandatory, readonly, updateable, false);
	}

	/**
	 * @param lookup
	 * @param label
	 * @param description
	 * @param mandatory
	 * @param readonly
	 * @param updateable
	 * @param autocomplete
	 */
	public WTableDirEditor(Lookup lookup, String label, String description, boolean mandatory, boolean readonly, boolean updateable, boolean autocomplete)
	{
		super(createCombobox(autocomplete), lookup, label, description, mandatory, readonly, updateable);
	}

	/**
	 * @param columnName
	 * @param mandatory
	 * @param isReadOnly
	 * @param isUpdateable
	 * @param lookup
	 */
	public WTableDirEditor(String columnName, boolean mandatory, boolean isReadOnly, boolean isUpdateable, Lookup lookup)
	{
		this(columnName, mandatory, isReadOnly, isUpdateable, lookup, false);
	}

	/**
	 * @param columnName
	 * @param mandatory
	 * @param isReadOnly
	 * @param isUpdateable
	 * @param lookup
	 * @param autocomplete
	 */
	public WTableDirEditor(String columnName, boolean mandatory, boolean isReadOnly, boolean isUpdateable, Lookup lookup, boolean autocomplete)
	{
		super(createCombobox(autocomplete), columnName, mandatory, isReadOnly, isUpdateable, lookup);
	}

	@Override
	public Combobox getComponent() {
		return (Combobox) component;
	}

	@Override
	protected Combobox getCombobox() {
		return getComponent();
	}
}

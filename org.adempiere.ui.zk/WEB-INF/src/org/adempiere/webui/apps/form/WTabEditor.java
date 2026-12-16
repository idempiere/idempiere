/******************************************************************************
 * Copyright (C) 2012 Trek Global                                             *
 * Product: iDempiere ERP & CRM Smart Business Solution                       *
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

package org.adempiere.webui.apps.form;

import static org.compiere.model.SystemIDs.COLUMN_AD_FIELD_AD_FIELDGROUP_ID;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.logging.Level;

import org.adempiere.webui.LayoutUtils;
import org.adempiere.webui.component.Button;
import org.adempiere.webui.component.Column;
import org.adempiere.webui.component.Combobox;
import org.adempiere.webui.component.ConfirmPanel;
import org.adempiere.webui.component.EditorBox;
import org.adempiere.webui.component.Grid;
import org.adempiere.webui.component.GridFactory;
import org.adempiere.webui.component.Group;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.ListHead;
import org.adempiere.webui.component.ListHeader;
import org.adempiere.webui.component.ListItem;
import org.adempiere.webui.component.Listbox;
import org.adempiere.webui.component.Row;
import org.adempiere.webui.component.Rows;
import org.adempiere.webui.component.Tab;
import org.adempiere.webui.component.Tabbox;
import org.adempiere.webui.component.Tabpanel;
import org.adempiere.webui.component.Textbox;
import org.adempiere.webui.editor.WEditor;
import org.adempiere.webui.editor.WImageEditor;
import org.adempiere.webui.editor.WNumberEditor;
import org.adempiere.webui.editor.WStringEditor;
import org.adempiere.webui.editor.WTableDirEditor;
import org.adempiere.webui.editor.WYesNoEditor;
import org.adempiere.webui.editor.WebEditorFactory;
import org.adempiere.webui.event.ValueChangeEvent;
import org.adempiere.webui.event.ValueChangeListener;
import org.adempiere.webui.panel.ADForm;
import org.adempiere.webui.panel.IFormController;
import org.adempiere.webui.panel.WTabEditorForm;
import org.adempiere.webui.session.SessionManager;
import org.adempiere.webui.util.ZKUpdateUtil;
import org.adempiere.webui.window.Dialog;
import org.compiere.apps.form.TabEditor;
import org.compiere.model.GridField;
import org.compiere.model.MColumn;
import org.compiere.model.MField;
import org.compiere.model.MLookup;
import org.compiere.model.MLookupFactory;
import org.compiere.model.MRefList;
import org.compiere.model.MUserDefTab;
import org.compiere.model.MUserDefWin;
import org.idempiere.ui.zk.json.layout.LayoutConfig;
import org.idempiere.ui.zk.json.layout.LayoutValidator;
import org.compiere.model.X_AD_Field;
import org.compiere.model.X_AD_FieldGroup;
import org.compiere.model.X_AD_Tab;
import org.compiere.util.CLogger;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.KeyNamePair;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.compiere.util.ValueNamePair;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.event.DropEvent;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.event.MouseEvent;
import org.zkoss.zul.Borderlayout;
import org.zkoss.zul.Cell;
import org.zkoss.zul.Center;
import org.zkoss.zul.Columns;
import org.zkoss.zul.Comboitem;
import org.zkoss.zul.Div;
import org.zkoss.zul.East;
import org.zkoss.zul.Hlayout;
import org.zkoss.zul.Listitem;
import org.zkoss.zul.Separator;
import org.zkoss.zul.Space;
import org.zkoss.zul.Tabpanels;
import org.zkoss.zul.Tabs;
import org.zkoss.zul.Vlayout;
import org.zkoss.zul.West;

/**
 * Form to visually layout an AD_Tab.
 * @author Juan David Arboleda
 * @author Carlos Ruiz
 *
 */
@org.idempiere.ui.zk.annotation.Form
public class WTabEditor extends TabEditor implements IFormController, EventListener<Event>, ValueChangeListener
{
	// TODO: create messages Property, VisibleFields, NonVisibleField
	/** Form/window UI instance */
	private WTabEditorForm tabform = null;

	/** Main layout of {@link #tabform} */
	private Borderlayout mainLayout = new Borderlayout();
	/** Right-side relational AD_Field properties panel */
	private East eastPanel = null;

	/** Window No */
	public int m_WindowNo = 0;

	private Label displayedLabel = new Label();
	private Label nodisplayedLabel = new Label();

	private ConfirmPanel confirmPanel = new ConfirmPanel(true);

	/** Properties editor for field (AD_Field). East of {@link #mainLayout} */
	
	protected WEditor editorName = null;
	protected WEditor editorDescription = null;
	protected WEditor editorHelp = null;
	protected WEditor editorPlaceholder = null;
	protected WEditor editorAD_FieldGroup_ID = null;
	protected WEditor editorIsDisplayed = null;
	protected WEditor editorSeqNo = null;
	protected WEditor editorXPosition = null;
	protected WEditor editorColumnSpan = null;
	protected WEditor editorNumLines = null;
	protected WEditor editorRowSpan = null;
	protected Combobox editorLabelPlacement = null;
	protected WEditor editorDisplayLogic = null;
	protected WEditor editorMandatoryLogic = null;
	protected WEditor editorReadOnlyLogic = null;
	protected WEditor editorColumn = null;
	protected WYesNoEditor editorIsReadOnly = null;

	/** Tab-level layout toolbar and JSON designer */
	private Combobox formLayoutTypeCombo;
	private Button btnToggleVisualMode;
	private boolean preferRelationalEditor = false;
	private Tabbox centerTabbox;
	private TabLayoutJsonDesigner jsonDesigner;
	private Div visualCanvasHost;

	//Child of westVLayout
	/** List of visible display fields */
	private Listbox visible = new Listbox();
	/** List of invisible fields */
	private Listbox invisible = new Listbox();

	// The grid components
	/** Current group. Temporary variable for form rendering in {@link #createUI()} */
	protected Group currentGroup;
	/** List of all form row */
	protected ArrayList<Row> rowList;

	protected Map<Cell, GridField> mapCellField = new HashMap<Cell, GridField>();
	/** Cell:Integer to decode SeqNo and XPosition. Use to support DropEvent  */
	protected Map<Cell, Integer> mapEmptyCellField = new HashMap<Cell, Integer>();

	/** Grid layout for fields. Child of {@link #centerVLayout} */
	protected Grid form;
	/** Center of {@link #mainLayout} */
	protected Vlayout centerVLayout;
	/** West of {@link #mainLayout} */
	protected Vlayout westVLayout;

	private static final int POSSEQMULTIPLIER = 10000000;

	/**
	 * Default constructor
	 */
	public WTabEditor()
	{
		tabform = new WTabEditorForm(this);
		LayoutUtils.addSclass("tab-editor-form", tabform);
	}

	/**
	 * Initialize form
	 */
	public void initForm() {
		try
		{
			int Table_ID = tabform.getProcessInfo().getTable_ID();
			int Record_ID = tabform.getProcessInfo().getRecord_ID();
			// check if the editor is running from system or client (tab customization)
			if (Table_ID == MUserDefTab.Table_ID)
			{
				MUserDefTab udt = new MUserDefTab(Env.getCtx(), Record_ID, null);
				MUserDefWin udw = new MUserDefWin(Env.getCtx(), udt.getAD_UserDef_Win_ID(), null);
				if (udw.getAD_Language() != null && !udw.getAD_Language().equals(Env.getAD_Language(Env.getCtx())))
				{
					Dialog.error(m_WindowNo, "TabEditorWrongLanguage");
					tabform.detach();
					return;
				}
						
				Record_ID = udt.getAD_Tab_ID();
				isSystem = false;
				AD_UserDef_Tab_ID = tabform.getProcessInfo().getRecord_ID();
			}
			initMFields(tabform.getWindowNo(), Record_ID);
			dynList();
			jbInit();
		}
		catch (Exception ex)
		{
			log.log(Level.SEVERE, "WTabEditor.preInit", ex);
		}
	}

	/**
	 * Initialize List of visible and not visible fields
	 */
	private void dynList()
	{
		visible.addEventListener(Events.ON_SELECT, this);
		ZKUpdateUtil.setVflex(visible, "70");
		visible.setItemDraggable(true);
		visible.setDroppable("true");
		visible.addOnDropListener(this);

		invisible.addEventListener(Events.ON_SELECT, this);
		ZKUpdateUtil.setVflex(invisible, "30");
		invisible.setItemDraggable(true);
		invisible.setDroppable("true");
		invisible.addOnDropListener(this);

		updateLists(null);
	} // dynList

	/**
	 *  Initialize Tab panel editor.
	 *  Base on createUI algorithm from ADTabPanel.
	 */
	private void createUI() {
		mapCellField.clear();
		mapEmptyCellField.clear();

		currentGroup = null;
		rowList = null;

		form = new Grid();
		form.makeNoStrip();
		ZKUpdateUtil.setHflex(form, "1");
		ZKUpdateUtil.setHeight(form, null);
		form.setVflex(false);

		int numCols = getNumColumns();
		if (numCols <= 0) {
			numCols = 4;
		}

		// set size in percentage per column leaving a MARGIN on right
		Columns columns = new Columns();
		form.appendChild(columns);
		int equalWidth = 98 / numCols;

		for (int h = 0; h < numCols; h++) {
			Column col = new Column();
			ZKUpdateUtil.setWidth(col, equalWidth + "%");
			columns.appendChild(col);
		}

		Rows rows = form.newRows();
		Row row = new Row();
		int actualxpos = 0;
		int lastseq = 0;
		String currentFieldGroup = null;
        for (GridField gridField : getGridFields())
        {
			MField field = getMField(gridField.getAD_Field_ID());

			if (!gridField.isDisplayed() || gridField.isToolbarOnlyButton())
				continue;

			// when the field is at client level reload with customization
			if (!isSystem && !isFieldModified(field))
				field = loadUserDefField(field);

			// field group
			String fieldGroup = gridField.getFieldGroup();
			if (!Util.isEmpty(fieldGroup) && !fieldGroup.equals(currentFieldGroup)
				&& !X_AD_FieldGroup.FIELDGROUPTYPE_DoNothing.equals(gridField.getFieldGroupType())) // group changed
			{
				currentFieldGroup = fieldGroup;

				while (numCols - actualxpos + 1 > 0) {
					row.appendCellChild(createSpacer(), 1);
					setEmptyCellProps(row.getLastCell(), actualxpos, field.getSeqNo());
					actualxpos++;
				}
				row.setGroup(currentGroup);
				rows.appendChild(row);
				if (rowList != null)
					rowList.add(row);

				rowList = new ArrayList<Row>();

        		if (X_AD_FieldGroup.FIELDGROUPTYPE_Label.equals(gridField.getFieldGroupType()))
        		{
					row = new Row();
					Label groupLabel = new Label(fieldGroup);
					row.appendCellChild(groupLabel, numCols);
					rows.appendChild(row);

					row = new Row();
					Separator separator = new Separator();
					separator.setBar(true);
					row.appendCellChild(separator, numCols);
					rows.appendChild(row);
					currentGroup = null;
        		}
        		else
        		{
					Group rowg = new Group(fieldGroup);
					Cell cell = (Cell) rowg.getFirstChild();
					cell.setSclass("z-group-inner");
					cell.setColspan(numCols + 1);
        			if (X_AD_FieldGroup.FIELDGROUPTYPE_Tab.equals(gridField.getFieldGroupType()) || gridField.getIsCollapsedByDefault())
        			{
						rowg.setOpen(false);
					}
					currentGroup = rowg;
					rows.appendChild(rowg);
				}

				row = new Row();
				actualxpos = 0;
			}

			// normal field
			if (gridField.getXPosition() <= actualxpos) {
				// Fill right part of the row with spacers until number of columns
				while (numCols - actualxpos + 1 > 0) {
					row.appendCellChild(createSpacer(), 1);
					setEmptyCellProps(row.getLastCell(), actualxpos, field.getSeqNo());
					actualxpos++;
				}
				row.setGroup(currentGroup);
				rows.appendChild(row);
				if (rowList != null)
					rowList.add(row);
				row = new Row();
				actualxpos = 0;
			}
			// Fill left part of the field
			if (gridField.getXPosition() - 1 - actualxpos > 0) {
				row.appendCellChild(createSpacer(), gridField.getXPosition() - 1 - actualxpos);
				setEmptyCellProps(row.getLastCell(), actualxpos, field.getSeqNo());
			}
        	boolean paintLabel = ! (gridField.getDisplayType() == DisplayType.Button || gridField.getDisplayType() == DisplayType.YesNo || gridField.isFieldOnly()); 
			if (gridField.isHeading())
				actualxpos = gridField.getXPosition();
			else
				actualxpos = gridField.getXPosition() + gridField.getColumnSpan() - 1 + (paintLabel ? 1 : 0);

			if (!gridField.isHeading()) {

				WEditor editor = WebEditorFactory.getEditor(null, gridField, false);

				if (editor != null) // Not heading
				{
					editor.setReadWrite(true);

					if (editor.getComponent() instanceof EditorBox) {
						// disable button on URL editor
						EditorBox editorbox = (EditorBox) editor.getComponent();
						editorbox.getButton().setDisabled(true);
					} else if (editor instanceof WImageEditor) {
						// disable button on Image editor
						editor.setReadWrite(false);
					}
					if (paintLabel) {
						Div div = new Div();
						div.setStyle("text-align: right;");
						Label label = editor.getLabel();
						div.appendChild(label);
						if (label.getDecorator() != null)
							div.appendChild(label.getDecorator());
						row.appendCellChild(div, 1);
						setLastCellProps(row.getLastCell(), gridField);
					}
					row.appendCellChild(editor.getComponent(), gridField.getColumnSpan());
					setLastCellProps(row.getLastCell(), gridField);

					// stretch component to fill grid cell
					editor.fillHorizontal();

				}
        	}
        	else // just heading
			{
				// display just a label if we are "heading only"
				Label label = new Label(gridField.getHeader());
				Div div = new Div();
				div.setStyle("text-align: center;");
				row.appendCellChild(createSpacer());
				div.appendChild(label);
				row.appendCellChild(div);
				setLastCellProps(row.getLastCell(), gridField);
			}
			lastseq = field.getSeqNo();
		}

		while (numCols - actualxpos + 1 > 0) {
			row.appendCellChild(createSpacer(), 1);
			lastseq = lastseq + 10;
			// make every empty space droppable at the end
			setEmptyCellProps(row.getLastCell(), actualxpos, lastseq);
			actualxpos++;
		}
		row.setGroup(currentGroup);
		rows.appendChild(row);
		if (rowList != null)
			rowList.add(row);
	}

	/**
	 * Setup cell properties and listeners
	 * @param lastCell
	 * @param field
	 */
	private void setLastCellProps(Cell lastCell, GridField field) {
		lastCell.setDraggable("true");
		lastCell.setDroppable("true");
		lastCell.addEventListener(Events.ON_DROP, this);
		lastCell.addEventListener(Events.ON_CLICK, this);
		lastCell.addEventListener(Events.ON_DOUBLE_CLICK, this);
		mapCellField.put(lastCell, field);
	}

	/**
	 * Setup empty cell properties and listeners
	 * @param lastCell
	 * @param actualxpos
	 * @param seqNo
	 */
	private void setEmptyCellProps(Cell lastCell, int actualxpos, int seqNo) {
		lastCell.setDroppable("true");
		lastCell.addEventListener(Events.ON_DROP, this);
		int value = (actualxpos + 1) * POSSEQMULTIPLIER + seqNo;
		mapEmptyCellField.put(lastCell, value);
	}

	/**
	 * @return {@link Space}
	 */
	private Component createSpacer() {
		return new Space();
	}

	/**
	 * @return Number of column for grid form
	 */
	private int getNumColumns() {
		int maxcol = 0;
        for (GridField gridField : getGridFields())
        {
			if (!gridField.isDisplayed() || gridField.isToolbarOnlyButton())
				continue;
			int col = gridField.getXPosition() + gridField.getColumnSpan();
			if (gridField.isFieldOnly()
					|| (gridField.getDisplayType() == DisplayType.Button && !gridField.isToolbarOnlyButton())
					|| gridField.getDisplayType() == DisplayType.YesNo) {
				col--;
			}
			if (col > maxcol) {
				maxcol = col;
			}
		}
		return maxcol;
	}

	/**
	 *  Create Grid of field properties editor.
	 *  return {@link Grid}
	 */
	private Grid createPropertiesGrid()
	{
		Grid gridView = GridFactory.newGridLayout();
		//
		Columns columns = new Columns();
		gridView.appendChild(columns);
		gridView.setVflex(true);
		gridView.setStyle("overflow-h: hidden");
		//
		Column column = new Column();
		columns.appendChild(column);

		ZKUpdateUtil.setHflex(column, "min");
		column.setAlign("right");

		column = new Column();
		columns.appendChild(column);
		ZKUpdateUtil.setHflex(column, "1");
		Rows rows = new Rows();
		gridView.appendChild(rows);

		Row row = null;

		row = new Row();
		Group group = new Group(Msg.getMsg(Env.getCtx(), "Property"));
		//group.setStyle("padding-right: 15px");
		Cell cell = (Cell) group.getFirstChild();
		cell.setSclass("z-group-inner");
		cell.setColspan(2);
		group.setOpen(true);

		rows.appendChild(group);

		row = new Row();
		Label labelName = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_Name));
		editorName = new WStringEditor(MField.COLUMNNAME_Name, false, false, true, 1000, 1000, null, null);
		ZKUpdateUtil.setHflex(((WStringEditor) editorName).getComponent(), "1");
		row.appendChild(labelName.rightAlign());
		row.appendChild(editorName.getComponent());
		editorName.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelDescription = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_Description));
		editorDescription = new WStringEditor(MField.COLUMNNAME_Description, false, false, false, 1000, 1000, null,
				null);
		((Textbox) editorDescription.getComponent()).setMultiline(true);
		row.appendChild(labelDescription.rightAlign());
		row.appendChild(editorDescription.getComponent());
		//ZKUpdateUtil.setWidth((HtmlBasedComponent) row.getLastChild(), "100%");
		//ZKUpdateUtil.setHeight((HtmlBasedComponent) row.getLastChild(), "80px");
		editorDescription.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelHelp = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_Help));
		editorHelp = new WStringEditor(MField.COLUMNNAME_Help, false, false, false, 0, 0, null, null);
		((Textbox) editorHelp.getComponent()).setMultiline(true);
		row.appendChild(labelHelp.rightAlign());
		row.appendChild(editorHelp.getComponent());
		//ZKUpdateUtil.setWidth((HtmlBasedComponent) row.getLastChild(), "100%");
		//ZKUpdateUtil.setHeight((HtmlBasedComponent) row.getLastChild(), "80px");
		editorHelp.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelPlaceholder = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_Placeholder));
		editorPlaceholder = new WStringEditor(MField.COLUMNNAME_Placeholder, false, false, true, 1000, 1000, null,
				null);
		ZKUpdateUtil.setHflex(((WStringEditor) editorPlaceholder).getComponent(), "1");
		row.appendChild(labelPlaceholder.rightAlign());
		row.appendChild(editorPlaceholder.getComponent());
		editorPlaceholder.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelColumn = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_AD_Column_ID));
		editorColumn = new WStringEditor(MField.COLUMNNAME_AD_Column_ID, false, true, false, 0, 0, null, null);
		row.appendChild(labelColumn.rightAlign());
		row.appendChild(editorColumn.getComponent());
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelIsDisplayed = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_IsDisplayed));
		editorIsDisplayed = new WYesNoEditor(MField.COLUMNNAME_IsDisplayed, "", labelIsDisplayed.getValue(), false, false, false);
		row.appendChild(labelIsDisplayed.rightAlign());
		row.appendChild(editorIsDisplayed.getComponent());
		editorIsDisplayed.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelSeqNo = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_SeqNo));
		editorSeqNo = new WNumberEditor(MField.COLUMNNAME_SeqNo, false, true, false, DisplayType.Integer, labelSeqNo.getValue());
		row.appendChild(labelSeqNo.rightAlign());
		row.appendChild(editorSeqNo.getComponent());
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelAD_FieldGroup_ID = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_AD_FieldGroup_ID));
		MLookup lookup = MLookupFactory.get(Env.getCtx(), tabform.getWindowNo(), 0, COLUMN_AD_FIELD_AD_FIELDGROUP_ID, DisplayType.TableDir);
		editorAD_FieldGroup_ID = new WTableDirEditor(MField.COLUMNNAME_AD_FieldGroup_ID, false, false, true, lookup);
		ZKUpdateUtil.setHflex(((WTableDirEditor) editorAD_FieldGroup_ID).getComponent(), "1");
		row.appendChild(labelAD_FieldGroup_ID.rightAlign());
		row.appendChild(editorAD_FieldGroup_ID.getComponent());
		editorAD_FieldGroup_ID.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelXPosition = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_XPosition));
		editorXPosition = new WNumberEditor(MField.COLUMNNAME_XPosition, true, false, true, DisplayType.Integer, labelXPosition.getValue());
		row.appendChild(labelXPosition.rightAlign());
		row.appendChild(editorXPosition.getComponent());
		editorXPosition.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelColumnSpan = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_ColumnSpan));
		editorColumnSpan = new WNumberEditor(MField.COLUMNNAME_ColumnSpan, true, false, true, DisplayType.Integer, labelColumnSpan.getValue());
		row.appendChild(labelColumnSpan.rightAlign());
		row.appendChild(editorColumnSpan.getComponent());
		editorColumnSpan.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelNumLines = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_NumLines));
		editorNumLines = new WNumberEditor(MField.COLUMNNAME_NumLines, true, false, true, DisplayType.Integer, labelNumLines.getValue());
		row.appendChild(labelNumLines.rightAlign());
		row.appendChild(editorNumLines.getComponent());
		editorNumLines.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelRowSpan = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_RowSpan));
		editorRowSpan = new WNumberEditor(MField.COLUMNNAME_RowSpan, false, false, true, DisplayType.Integer, labelRowSpan.getValue());
		row.appendChild(labelRowSpan.rightAlign());
		row.appendChild(editorRowSpan.getComponent());
		editorRowSpan.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelLabelPlacement = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_LabelPlacement));
		editorLabelPlacement = new Combobox();
		editorLabelPlacement.setReadonly(true);
		ZKUpdateUtil.setHflex(editorLabelPlacement, "1");
		Comboitem emptyLp = new Comboitem("");
		emptyLp.setValue("");
		editorLabelPlacement.appendChild(emptyLp);
		for (ValueNamePair vnp : MRefList.getList(Env.getCtx(), X_AD_Field.LABELPLACEMENT_AD_Reference_ID, false)) {
			Comboitem ci = new Comboitem(vnp.getName());
			ci.setValue(vnp.getValue());
			editorLabelPlacement.appendChild(ci);
		}
		editorLabelPlacement.addEventListener(Events.ON_CHANGE, evt -> onLabelPlacementChanged());
		row.appendChild(labelLabelPlacement.rightAlign());
		row.appendChild(editorLabelPlacement);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelDisplayLogic = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_DisplayLogic));
		editorDisplayLogic = new WStringEditor(MField.COLUMNNAME_DisplayLogic, false, false, true, 1000, 1000, null,
				null);
		((Textbox) editorDisplayLogic.getComponent()).setMultiline(true);
		row.appendChild(labelDisplayLogic.rightAlign());
		row.appendChild(editorDisplayLogic.getComponent());
		editorDisplayLogic.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelMandatoryLogic = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_MandatoryLogic));
		editorMandatoryLogic = new WStringEditor(MField.COLUMNNAME_MandatoryLogic, false, false, true, 1000, 1000, null,
				null);
		((Textbox) editorMandatoryLogic.getComponent()).setMultiline(true);
		row.appendChild(labelMandatoryLogic.rightAlign());
		row.appendChild(editorMandatoryLogic.getComponent());
		editorMandatoryLogic.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelReadOnlyLogic = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_ReadOnlyLogic));
		editorReadOnlyLogic = new WStringEditor(MField.COLUMNNAME_ReadOnlyLogic, false, false, true, 1000, 1000, null,
				null);
		((Textbox) editorReadOnlyLogic.getComponent()).setMultiline(true);
		row.appendChild(labelReadOnlyLogic.rightAlign());
		row.appendChild(editorReadOnlyLogic.getComponent());
		editorReadOnlyLogic.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Label labelIsReadOnly = new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_IsReadOnly));
		editorIsReadOnly = new WYesNoEditor(MField.COLUMNNAME_IsReadOnly, "", "", true, false, true);
		row.appendChild(labelIsReadOnly.rightAlign());
		row.appendChild(editorIsReadOnly.getComponent());
		editorIsReadOnly.addValueChangeListener(this);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		Separator esep = new Separator("horizontal");
		esep.setSpacing("10px");
		row.appendCellChild(esep, 2);
		row.setGroup(group);
		rows.appendChild(row);

		row = new Row();
		row.appendCellChild(confirmPanel, 2);
		row.setGroup(group);
		rows.appendChild(row);

		return gridView;
	}

	/**
	 * Layout {@link #tabform}
	 * @throws Exception
	 */
	private void jbInit() throws Exception
	{
		tabform.setSizable(true);
		tabform.setClosable(true);
		tabform.setMaximizable(true);
		ZKUpdateUtil.setWidth(tabform, "95%");
		ZKUpdateUtil.setHeight(tabform, "95%");
		tabform.appendChild(mainLayout);
		LayoutUtils.addSclass("tab-editor-form-content", mainLayout);
		tabform.setBorder("normal");

		confirmPanel.addActionListener(Events.ON_CLICK, this);

		Grid propGrid = createPropertiesGrid();

		eastPanel = new East();
		LayoutUtils.addSclass("tab-editor-form-east-panel", eastPanel);
		mainLayout.appendChild(eastPanel);
		eastPanel.appendChild(propGrid);
		ZKUpdateUtil.setWidth(eastPanel, "320px");
		eastPanel.setCollapsible(true);
		eastPanel.setSplittable(true);

		ListHead visibleHead = new ListHead();
		visibleHead.setParent(visible);
		ListHeader visibleHeader = new ListHeader();
		displayedLabel.setText(Msg.getMsg(Env.getCtx(), "VisibleFields"));
		visibleHeader.appendChild(displayedLabel);
		visibleHeader.setParent(visibleHead);

		ListHead invisibleHead = new ListHead();
		invisibleHead.setParent(invisible);
		ListHeader invisibleHeader = new ListHeader();
		nodisplayedLabel.setText(Msg.getMsg(Env.getCtx(), "NonVisibleFields"));
		invisibleHeader.appendChild(nodisplayedLabel);
		invisibleHeader.setParent(invisibleHead);

		westVLayout = new Vlayout();
		ZKUpdateUtil.setHeight(westVLayout, "100%");
		westVLayout.appendChild(visible);
		westVLayout.appendChild(invisible);

		createUI();

		centerVLayout = new Vlayout();
		ZKUpdateUtil.setHeight(centerVLayout, "100%");
		ZKUpdateUtil.setWidth(centerVLayout, "100%");
		centerVLayout.setSpacing("0px");

		centerVLayout.appendChild(createLayoutToolbar());

		jsonDesigner = new TabLayoutJsonDesigner(getGridFields(), this::getMField, json -> {
			setLayoutConfig(json);
			refreshVisualMode();
		}, this::isOriginalFieldMandatory, this::isOriginalFieldReadOnly);
		jsonDesigner.setOnDraftReset(this::refreshVisualMode);

		centerTabbox = new Tabbox();
		ZKUpdateUtil.setVflex(centerTabbox, "1");
		ZKUpdateUtil.setHflex(centerTabbox, "1");
		Tabs centerTabs = new Tabs();
		centerTabs.appendChild(new Tab(Msg.getMsg(Env.getCtx(), "TabEditorVisualLayout")));
		centerTabs.appendChild(new Tab(Msg.getMsg(Env.getCtx(), "TabEditorJsonSource")));
		centerTabbox.appendChild(centerTabs);

		Tabpanels centerPanels = new Tabpanels();
		Tabpanel visualTabPanel = new Tabpanel();
		visualTabPanel.setStyle("overflow:auto; height:100%;");
		visualCanvasHost = new Div();
		visualCanvasHost.setStyle("height:100%; overflow:auto;");
		visualTabPanel.appendChild(visualCanvasHost);
		centerPanels.appendChild(visualTabPanel);

		Tabpanel jsonTabPanel = new Tabpanel();
		jsonTabPanel.setStyle("overflow:auto; height:100%;");
		jsonTabPanel.appendChild(jsonDesigner.getJsonPreviewPane());
		centerPanels.appendChild(jsonTabPanel);
		centerTabbox.appendChild(centerPanels);

		centerTabbox.addEventListener(Events.ON_SELECT, evt -> {
			if (centerTabbox.getSelectedIndex() == 1 && jsonDesigner != null) {
				jsonDesigner.refreshPreview();
			}
		});

		preferRelationalEditor = X_AD_Tab.FORMLAYOUTTYPE_GridLegacy.equals(getFormLayoutType());
		jsonDesigner.setJson(getLayoutConfig());
		refreshVisualMode();

		centerVLayout.appendChild(centerTabbox);

		Center center = new Center();
		LayoutUtils.addSclass("tab-editor-form-center-panel", center);
		mainLayout.appendChild(center);
		center.appendChild(centerVLayout);

		West west = new West();
		LayoutUtils.addSclass("tab-editor-form-west-panel", west);
		mainLayout.appendChild(west);
		west.appendChild(westVLayout);
		west.setCollapsible(true);
		west.setSplittable(true);
		ZKUpdateUtil.setWidth(west, "200px");
	} // jbInit

	/**
	 * Close form
	 */
	public void dispose()
	{
		SessionManager.getAppDesktop().closeActiveWindow();
	} // dispose

	/**
	 * Event Listener
	 * @param e event
	 */
	@Override
	public void onEvent (Event e) throws Exception 
	{
		// select an item within the list -- set it active and show the properties
		if (Events.ON_SELECT.equals(e.getName()) && e.getTarget() instanceof Listbox) {
			Listbox list = (Listbox) e.getTarget();
			if (list.getSelectedItem() != null) {
				int fieldid = list.getSelectedItem().getValue();
				MField field = getMField(fieldid);
				if (field != null) {
					setActiveMField(field);
					setProperties(field);
					setBackgroundField(field);
				}
			}
		}

		// Check event ONCLICK on a cell -- set it active and show the properties
		else if (Events.ON_CLICK.equals(e.getName()) && (e.getTarget() instanceof Cell)) {
			GridField gridField = mapCellField.get(e.getTarget());
			if (gridField != null) {
				MField field = getMField(gridField.getAD_Field_ID());
				if (field != null) {
					setActiveMField(field);
					setProperties(field);
					setBackgroundField(field);
					// select the field on the visible list and set focus
					for (Listitem item : visible.getItems()) {
						if (field.getAD_Field_ID() == (Integer) item.getValue()) {
							visible.setSelectedItem(item);
							break;
						}
					}
				}
			}
		}

		else if (Events.ON_DOUBLE_CLICK.equals(e.getName()) && (e.getTarget() instanceof Cell)) {
			MouseEvent me = (MouseEvent) e;
			// by default expand column span by 1 on double click
			int mult = 1;
			if ((me.getKeys() & MouseEvent.CTRL_KEY) > 0) {
				// control key pressed - shrink
				mult = -1;
			}
			GridField gridField = mapCellField.get(e.getTarget());
			if (gridField != null) {
				MField field = getMField(gridField.getAD_Field_ID());
				if (mult == -1 && field.getColumnSpan() <= 1) {
					// shrinking when colspan = 1 is not valid
				} else {
					field.setColumnSpan(field.getColumnSpan() + mult);
				}
				// select the field on the visible list and set focus
				for (Listitem item : visible.getItems()) {
					if (field.getAD_Field_ID() == (Integer) item.getValue()) {
						visible.setSelectedItem(item);
						break;
					}
				}
				setActiveMField(field);
				setProperties(field);
				repaintGrid();
				setBackgroundField(field);
			}
		}

		else if (e instanceof DropEvent) {
			DropEvent me = (DropEvent) e;
			ListItem startItem = null;
			if (me.getDragged() instanceof ListItem) {
				startItem = (ListItem) me.getDragged();
			} else if (me.getDragged() instanceof Cell) {
				startItem = getItemFromCell((Cell) me.getDragged());
			}
			ListItem endItem = null;
			if (me.getTarget() instanceof ListItem) {
				endItem = (ListItem) me.getTarget();
			} else if (me.getTarget() instanceof Cell) {
				endItem = getItemFromCell((Cell) me.getTarget());
				if (endItem == null) {
					// check empty cells
					Integer posseq = mapEmptyCellField.get(me.getTarget());
					if (posseq != null) {
						int actualxpos = posseq / POSSEQMULTIPLIER;
						int seqno = posseq - (actualxpos * POSSEQMULTIPLIER);
						MField field = getMField((Integer) startItem.getValue());
						field.setSeqNo(seqno - 5);
						field.setIsDisplayed(true);
						field.setXPosition(actualxpos);
						resortArrays();
						setProperties(field); // seqno could change
						updateLists(field);
						repaintGrid();
						setActiveMField(field);
						setBackgroundField(field);
						return;
					}
				}
			}
			if (startItem.getListbox() == visible && endItem.getListbox() == invisible)
			{
				// item moved from visible to invisible
				MField field = getMField((Integer) startItem.getValue());
				setActiveMField(field);
				field.setSeqNo(0);
				field.setIsDisplayed(false);
				field.setXPosition(1);
				resortArrays();
				setProperties(field); // seqno could change
				updateLists(field);
				repaintGrid();
				setBackgroundField(field);
			}
			else if (startItem.getListbox() == invisible && endItem.getListbox() == visible && (Integer) startItem.getValue() != 0)
			{
				// item moved from invisible to visible
				MField field = getMField((Integer) startItem.getValue());
				MField fieldTo = getMField((Integer) endItem.getValue());
				field.setSeqNo(fieldTo.getSeqNo() - 5);
				field.setIsDisplayed(true);
				field.setXPosition(fieldTo.getXPosition());
				resortArrays();
				setProperties(field); // seqno could change
				updateLists(field);
				repaintGrid();
				setActiveMField(field);
				setBackgroundField(field);
			}
			else if (startItem.getListbox() == visible && endItem.getListbox() == visible)
			{
				// item moved from visible to visible - reorder
				MField field = getMField((Integer) startItem.getValue());
				MField fieldTo = getMField((Integer) endItem.getValue());
				field.setSeqNo(fieldTo.getSeqNo() - 5);
				field.setIsDisplayed(true);
				field.setXPosition(fieldTo.getXPosition());
				resortArrays();
				setProperties(field); // seqno could change
				updateLists(field);
				repaintGrid();
				setActiveMField(field);
				setBackgroundField(field);
			}
		}

		else if (e.getTarget().getId().equals("Cancel"))
		{
			tabform.detach();
		}

		// OK - Save
		else if (e.getTarget().getId().equals("Ok"))
		{
			if (jsonDesigner != null) {
				String editedJson = jsonDesigner.getJson();
				String normalizedEdited = Util.isEmpty(editedJson, true) ? null : editedJson;
				String normalizedCurrent = Util.isEmpty(getLayoutConfig(), true) ? null : getLayoutConfig();
				if (normalizedEdited != null) {
					LayoutValidator.ValidationResult result = LayoutValidator.validate(normalizedEdited);
					if (!result.isValid()) {
						String escapedError = Util.maskHTML(result.getErrorMessage());
						String formattedMsg = Msg.getMsg(Env.getCtx(), "InvalidLayoutConfig", new Object[] { escapedError });
						Dialog.error(tabform.getWindowNo(), "", formattedMsg);
						return;
					}
				}
				String normalizedCurrentPretty = normalizedCurrent;
				if (normalizedCurrent != null) {
					try {
						normalizedCurrentPretty = Util.prettifyJSONString(normalizedCurrent);
					} catch (RuntimeException ignored) {
						normalizedCurrentPretty = normalizedCurrent;
					}
				}
				if (!Objects.equals(normalizedEdited, normalizedCurrent)
						&& !Objects.equals(normalizedEdited, normalizedCurrentPretty)) {
					setLayoutConfig(normalizedEdited);
				}
			}
			if (cmd_save()) {
				tabform.detach();
			} else {
				ValueNamePair err = CLogger.retrieveError();
				if (err != null) {
					String errMsg = !Util.isEmpty(err.getName(), true) ? err.getName() : err.getValue();
					Dialog.error(tabform.getWindowNo(), "", Util.maskHTML(errMsg));
				}
			}
		}
	}

	/**
	 * Find ListItem from {@link #visible} with GridField from {@link #mapCellField}.
	 * @param cell
	 * @return {@link ListItem} or null
	 */
	private ListItem getItemFromCell(Cell cell) {
		GridField field = mapCellField.get(cell);
		if (field != null) {
			for (int idx = 0; idx < visible.getItemCount(); idx++) {
				ListItem item = visible.getItemAtIndex(idx);
				if (item != null && field.getAD_Field_ID() == (Integer) item.getValue()) {
					return item;
				}
			}
		}
		return null;
	}

	/**
	 * Going through entries in {@link #mapCellField} and set background color for cell with editor for field.
	 * Clear the background color of other cells. 
	 * @param field
	 */
	private void setBackgroundField(MField field) {
		Iterator<Entry<Cell, GridField>> it = mapCellField.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Cell, GridField> pairs = (Map.Entry<Cell, GridField>) it.next();
			Cell cell = pairs.getKey();
			GridField gridField = pairs.getValue();
			if (gridField.getAD_Field_ID() == field.getAD_Field_ID()) {
				cell.setStyle("background-color: #BBC2DB;");
			} else {
				cell.setStyle("");
			}
		}
	}

	/**
	 * Populate properties editor for field (editorName, editorDescription, etc).
	 * @param field
	 */
	private void setProperties(MField field) {
		String displayLogic = field.getDisplayLogic() == null ? "" : field.getDisplayLogic();
		String mandatoryLogic = field.getMandatoryLogic() == null ? "" : field.getMandatoryLogic();
		String readOnlyLogic = field.getReadOnlyLogic() == null ? "" : field.getReadOnlyLogic();

		editorName.setValue(field.getName());
		editorDescription.setValue(field.getDescription());
		editorHelp.setValue(field.getHelp());
		editorPlaceholder.setValue(field.getPlaceholder());
		editorSeqNo.setValue(field.getSeqNo());
		editorIsDisplayed.setValue(field.isDisplayed());
		if (field.getAD_FieldGroup_ID() > 0)
			editorAD_FieldGroup_ID.setValue(field.getAD_FieldGroup_ID());
		else
			editorAD_FieldGroup_ID.setValue(null);
		editorXPosition.setValue(field.getXPosition());
		editorColumnSpan.setValue(field.getColumnSpan());
		editorNumLines.setValue(field.getNumLines());
		editorRowSpan.setValue(field.getRowSpan() > 0 ? field.getRowSpan() : 1);
		selectLabelPlacementCombo(field.getLabelPlacement());
		editorDisplayLogic.setValue(displayLogic);
		editorMandatoryLogic.setValue(mandatoryLogic);
		editorReadOnlyLogic.setValue(readOnlyLogic);
		editorIsReadOnly.setValue(field.isReadOnly());
		editorColumn.setValue(MColumn.getColumnName(Env.getCtx(), field.getAD_Column_ID()));

		GridField gridField = getGridField(field);
    	gridField.getVO().Header = field.getName();
		gridField.getVO().Description = field.getDescription();
		gridField.getVO().Help = field.getHelp();
		gridField.getVO().Placeholder = field.getPlaceholder();
		gridField.getVO().IsDisplayed = field.isDisplayed();
		applyFieldGroupMetadata(gridField, field);
		gridField.getVO().XPosition = field.getXPosition();
		gridField.getVO().ColumnSpan = field.getColumnSpan();
		gridField.getVO().NumLines = field.getNumLines();
		gridField.getVO().RowSpan = field.getRowSpan() > 0 ? field.getRowSpan() : 1;
		gridField.getVO().LabelPlacement = field.getLabelPlacement();
		gridField.getVO().DisplayLogic = displayLogic;
		gridField.getVO().MandatoryLogic = mandatoryLogic;
		gridField.getVO().ReadOnlyLogic = readOnlyLogic;
		gridField.getVO().IsReadOnly = field.isReadOnly();

	}

	@Override
	public ADForm getForm()
	{
		return tabform;
	}

	/**
	 * Update {@link #visible} and {@link #invisible}.
	 * @param focusField
	 */
	private void updateLists(MField focusField) {
		visible.removeAllItems();
		invisible.removeAllItems();

		for (MField field : getMFields())
		{
			GridField gridField = getGridField(field);
			if (!field.isActive() || gridField.isToolbarOnlyButton())
				continue;
			
			// when the field is at client level reload with customization
			if (!isSystem && !isFieldModified(field))
				field = loadUserDefField(field);

			KeyNamePair pair = new KeyNamePair(field.getAD_Field_ID(), field.getName());
			if (field.isDisplayed()) {
				visible.addItem(pair);
				if (field == focusField)
					visible.setSelectedKeyNamePair(pair);
			} else {
				invisible.addItem(pair);
				if (field == focusField)
					invisible.setSelectedKeyNamePair(pair);
			}
		} 
		if  (invisible.getItems().isEmpty()){
			 invisible.addItem(new KeyNamePair(0, "..."));
		}
	}

	/**
	 * Handle value change event from field properties editor (editorName editorDescription, etc).
	 */
	@Override
	public void valueChange(ValueChangeEvent e) {
		// changed a value on the properties editors
		MField field = getActiveMField();
		// when the field is at client level reload with customization
		if (!isSystem && !isFieldModified(field))
			field = loadUserDefField(field);

		if (field != null) {
			String propertyName = e.getPropertyName();
			int intValue = 0;
			String stringValue = "";
			Boolean booleanValue = false;
			if (e.getNewValue() != null)
			{
				if (String.class.isInstance(e.getNewValue()))
					stringValue = (String) e.getNewValue();
				else if (e.getNewValue() instanceof Boolean)
					booleanValue = (boolean) e.getNewValue();
				else
					intValue = (Integer) e.getNewValue();
			}

			if (MField.COLUMNNAME_AD_FieldGroup_ID.equals(propertyName)) {
				field.setAD_FieldGroup_ID(intValue);
			} else if (MField.COLUMNNAME_XPosition.equals(propertyName)) {
				field.setXPosition(intValue);
			} else if (MField.COLUMNNAME_ColumnSpan.equals(propertyName)) {
				int prevcolspan = field.getColumnSpan();
				if (!field.set_ValueOfColumnReturningBoolean(MField.COLUMNNAME_ColumnSpan, intValue))
					field.setColumnSpan(prevcolspan);
			} else if (MField.COLUMNNAME_NumLines.equals(propertyName)) {
				field.setNumLines(intValue);
			} else if (MField.COLUMNNAME_RowSpan.equals(propertyName)) {
				field.setRowSpan(intValue > 0 ? intValue : 1);
			} else if (MField.COLUMNNAME_DisplayLogic.equals(propertyName)) {
				field.setDisplayLogic(stringValue);
			} else if (MField.COLUMNNAME_MandatoryLogic.equals(propertyName)) {
				field.setMandatoryLogic(stringValue);
			} else if (MField.COLUMNNAME_ReadOnlyLogic.equals(propertyName)) {
				field.setReadOnlyLogic(stringValue);
			} else if (MField.COLUMNNAME_IsReadOnly.equals(propertyName)) {
				field.setIsReadOnly(booleanValue);
			} else if (MField.COLUMNNAME_Name.equals(propertyName)) {
				field.setName(stringValue);
			} else if (MField.COLUMNNAME_IsDisplayed.equals(propertyName)) {
				field.setIsDisplayed(booleanValue);
			} else if (MField.COLUMNNAME_Description.equals(propertyName)) {
				field.setDescription(stringValue);
			} else if (MField.COLUMNNAME_Help.equals(propertyName)) {
				field.setHelp(stringValue);
			} else if (MField.COLUMNNAME_Placeholder.equals(propertyName)) {
				field.setPlaceholder(stringValue);
			}
			setProperties(field);
			repaintGrid();
		}
	}

	/**
	 * Re-create {@link #form}
	 */
	private void repaintGrid() {
		if (form != null && form.getParent() != null)
			form.detach();
		if (form != null && form.getRows() != null)
			form.removeChild(form.getRows());

		createUI();
		refreshVisualMode();
		if (jsonDesigner != null && centerTabbox != null && centerTabbox.getSelectedIndex() == 1) {
			jsonDesigner.refreshPreview();
		}
	}

	private Hlayout createLayoutToolbar() {
		Hlayout bar = new Hlayout();
		bar.setSclass("tab-editor-layout-toolbar");

		Label lblType = new Label(Msg.getElement(Env.getCtx(), X_AD_Tab.COLUMNNAME_FormLayoutType) + ":");
		bar.appendChild(lblType);

		formLayoutTypeCombo = new Combobox();
		formLayoutTypeCombo.setReadonly(true);
		formLayoutTypeCombo.setWidth("150px");
		Comboitem inheritItem = new Comboitem("(" + Msg.getMsg(Env.getCtx(), "default") + ")");
		inheritItem.setValue("");
		formLayoutTypeCombo.appendChild(inheritItem);
		for (ValueNamePair vnp : MRefList.getList(Env.getCtx(), X_AD_Tab.FORMLAYOUTTYPE_AD_Reference_ID, false)) {
			Comboitem ci = new Comboitem(vnp.getName());
			ci.setValue(vnp.getValue());
			formLayoutTypeCombo.appendChild(ci);
		}
		selectFormLayoutTypeCombo(getFormLayoutType());
		formLayoutTypeCombo.addEventListener(Events.ON_CHANGE, evt -> {
			String val = formLayoutTypeCombo.getSelectedItem() != null
					? (String) formLayoutTypeCombo.getSelectedItem().getValue() : null;
			setFormLayoutType(val);
			preferRelationalEditor = X_AD_Tab.FORMLAYOUTTYPE_GridLegacy.equals(val);
			refreshVisualMode();
		});
		bar.appendChild(formLayoutTypeCombo);

		Button btnGenerateJson = new Button(Msg.getMsg(Env.getCtx(), "TabEditorGenerateJson"));
		btnGenerateJson.addEventListener(Events.ON_CLICK, evt -> confirmDiscardDraftIfNeeded(() -> {
			LayoutConfig generated = LayoutConfig.generateFromGridFields(getGridFields(), getNumColumns());
			String json = generated.toJson();
			setLayoutConfig(json);
			if (Util.isEmpty(getFormLayoutType())) {
				setFormLayoutType(X_AD_Tab.FORMLAYOUTTYPE_CSSGrid);
				selectFormLayoutTypeCombo(X_AD_Tab.FORMLAYOUTTYPE_CSSGrid);
			}
			preferRelationalEditor = false;
			jsonDesigner.setJson(json);
			refreshVisualMode();
		}));
		bar.appendChild(btnGenerateJson);

		if (!isSystem) {
			Button btnCopyFromTab = new Button(Msg.getMsg(Env.getCtx(), "TabEditorCopyFromTab"));
			btnCopyFromTab.addEventListener(Events.ON_CLICK, evt -> confirmDiscardDraftIfNeeded(() -> {
				copyLayoutFromTab();
				selectFormLayoutTypeCombo(getFormLayoutType());
				preferRelationalEditor = X_AD_Tab.FORMLAYOUTTYPE_GridLegacy.equals(getFormLayoutType());
				jsonDesigner.setJson(getLayoutConfig());
				refreshVisualMode();
			}));
			bar.appendChild(btnCopyFromTab);
		}

		btnToggleVisualMode = new Button(TabLayoutJsonDesigner.getMsgOrFallback("TabEditorRelationalGrid", "Relational Grid"));
		btnToggleVisualMode.setVisible(false);
		btnToggleVisualMode.addEventListener(Events.ON_CLICK, evt -> {
			preferRelationalEditor = !preferRelationalEditor;
			refreshVisualMode();
		});
		bar.appendChild(btnToggleVisualMode);

		Button btnClearJson = new Button(TabLayoutJsonDesigner.getMsgOrFallback("TabEditorResetJson", "Reset JSON"));
		btnClearJson.setTooltiptext(TabLayoutJsonDesigner.getMsgOrFallback("TabEditorResetJsonTooltip",
				"Clear LayoutConfig JSON and revert to relational field layout"));
		btnClearJson.addEventListener(Events.ON_CLICK, evt -> confirmDiscardDraftIfNeeded(() -> {
			setLayoutConfig(null);
			preferRelationalEditor = false;
			jsonDesigner.setJson(null);
			refreshVisualMode();
		}));
		bar.appendChild(btnClearJson);

		return bar;
	}

	private void confirmDiscardDraftIfNeeded(Runnable action) {
		if (jsonDesigner == null || !jsonDesigner.hasUnappliedDraft()) {
			action.run();
			return;
		}
		Dialog.ask(tabform.getWindowNo(), "",
				Msg.getMsg(Env.getCtx(), "TextEditorDialogResetConfirmation"),
				ok -> {
					if (Boolean.TRUE.equals(ok)) {
						action.run();
					}
				});
	}

	private void refreshVisualMode() {
		if (visualCanvasHost == null)
			return;
		visualCanvasHost.getChildren().clear();
		if (jsonDesigner != null) {
			jsonDesigner.setLegacyGridPreviewNotice(X_AD_Tab.FORMLAYOUTTYPE_GridLegacy.equals(getFormLayoutType()));
		}
		boolean hasJson = jsonDesigner != null && jsonDesigner.hasActiveJsonConfig();
		if (!hasJson) {
			preferRelationalEditor = false;
		}
		if (btnToggleVisualMode != null) {
			btnToggleVisualMode.setVisible(hasJson);
			if (hasJson) {
				btnToggleVisualMode.setLabel(preferRelationalEditor
						? TabLayoutJsonDesigner.getMsgOrFallback("TabEditorJsonDesigner", "JSON Designer")
						: TabLayoutJsonDesigner.getMsgOrFallback("TabEditorRelationalGrid", "Relational Grid"));
				btnToggleVisualMode.setTooltiptext(preferRelationalEditor
						? TabLayoutJsonDesigner.getMsgOrFallback("TabEditorSwitchToJsonDesigner",
								"Switch visual canvas to JSON layout designer")
						: TabLayoutJsonDesigner.getMsgOrFallback("TabEditorSwitchToRelationalGrid",
								"Switch visual canvas to relational field grid (keeps JSON)"));
			}
		}
		boolean showJsonVisual = hasJson && !preferRelationalEditor;
		if (showJsonVisual) {
			visualCanvasHost.appendChild(jsonDesigner.getVisualPane());
		} else if (form != null) {
			visualCanvasHost.appendChild(form);
		}
		if (eastPanel != null) {
			boolean isLegacyGrid = X_AD_Tab.FORMLAYOUTTYPE_GridLegacy.equals(getFormLayoutType());
			eastPanel.setVisible(!(showJsonVisual && !isLegacyGrid));
		}
	}

	private void selectFormLayoutTypeCombo(String value) {
		if (formLayoutTypeCombo == null)
			return;
		String target = value == null ? "" : value;
		for (Comboitem item : formLayoutTypeCombo.getItems()) {
			if (target.equals(item.getValue())) {
				formLayoutTypeCombo.setSelectedItem(item);
				return;
			}
		}
		if (!formLayoutTypeCombo.getItems().isEmpty()) {
			formLayoutTypeCombo.setSelectedIndex(0);
		}
	}

	private void selectLabelPlacementCombo(String value) {
		if (editorLabelPlacement == null)
			return;
		String target = value == null ? "" : value;
		for (Comboitem item : editorLabelPlacement.getItems()) {
			if (target.equals(item.getValue())) {
				editorLabelPlacement.setSelectedItem(item);
				return;
			}
		}
		if (!editorLabelPlacement.getItems().isEmpty()) {
			editorLabelPlacement.setSelectedIndex(0);
		}
	}

	private void onLabelPlacementChanged() {
		MField field = getActiveMField();
		if (field == null)
			return;
		if (!isSystem && !isFieldModified(field))
			field = loadUserDefField(field);
		String val = editorLabelPlacement.getSelectedItem() != null
				? (String) editorLabelPlacement.getSelectedItem().getValue() : null;
		field.setLabelPlacement(Util.isEmpty(val) ? null : val);
		setProperties(field);
		repaintGrid();
	}

} // WTabEditor

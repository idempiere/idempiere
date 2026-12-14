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
package org.adempiere.webui.adwindow;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import org.adempiere.webui.AdempiereWebUI;
import org.adempiere.webui.ClientInfo;
import org.adempiere.webui.LayoutUtils;
import org.adempiere.webui.component.Column;
import org.adempiere.webui.component.Columns;
import org.adempiere.webui.component.Grid;
import org.adempiere.webui.component.Group;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.Row;
import org.adempiere.webui.component.Rows;
import org.adempiere.webui.component.Tab;
import org.adempiere.webui.component.Tabbox;
import org.adempiere.webui.component.Tabpanel;
import org.adempiere.webui.editor.WEditor;
import org.adempiere.webui.util.ZKUpdateUtil;
import org.compiere.model.GridField;
import org.compiere.model.GridTab;
import org.compiere.model.X_AD_FieldGroup;
import org.compiere.util.DisplayType;
import org.compiere.util.Util;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.HtmlBasedComponent;
import org.zkoss.zul.Cell;
import org.zkoss.zul.Div;
import org.zkoss.zul.Separator;
import org.zkoss.zul.Space;
import org.zkoss.zul.Tabpanels;
import org.zkoss.zul.Tabs;

/**
 * Legacy ZK {@link Grid}-based form layout implementation for {@link ADTabpanel}.
 * Preserves the exact table-based rendering and bottom {@link Tabbox} behavior
 * for backward compatibility.
 */
public class GridTabpanelLayout implements IADTabpanelLayout {

	private static final String ATTR_GROUP_FIRST_FIELD_ID = "adtab.groupFirstFieldId";

	private Grid form;
	private Tabbox tabbox;
	private Map<String, List<Row>> fieldGroupContents;
	private Map<String, List<org.zkoss.zul.Row>> fieldGroupHeaders;
	private Map<String, List<Tab>> fieldGroupTabHeaders;
	private ArrayList<Row> rowList;
	private List<Group> allCollapsibleGroups = new ArrayList<>();
	private Group currentGroup;
	private List<Grid> tabGroupForms;
	private Rows currentTabGroupRows;
	private int numberOfFormColumns;
	private boolean lastLabelAbove;
	private boolean layoutDirty;

	@Override
	public void init(ADTabpanelLayoutContext context) {
		form = new Grid();
		ZKUpdateUtil.setHflex(form, "1");
		ZKUpdateUtil.setHeight(form, null);
		form.setVflex(false);
		form.setSclass("grid-layout adwindow-form");
		form.setClientAttribute(AdempiereWebUI.WIDGET_INSTANCE_NAME, "form");

		tabbox = new Tabbox();
		ZKUpdateUtil.setWidth(tabbox, "100%");
		tabbox.setStyle("margin: 20px 0px 20px 0px; padding: 0px 20px 0px 20px; ");
		if (ClientInfo.isMobile()) {
			tabbox.setStyle("");
			tabbox.setMold("accordion");
		}
		setGroupTabboxVisibility();
	}

	@Override
	public void attachTo(Component container) {
		container.appendChild(form);
		container.appendChild(tabbox);
		setGroupTabboxVisibility();
	}

	@Override
	public HtmlBasedComponent getRootComponent() {
		return form;
	}

	@Override
	public Grid getLegacyGrid() {
		return form;
	}

	@Override
	public List<Group> getCollapsibleGroups() {
		return allCollapsibleGroups;
	}

	@Override
	public void setVisible(boolean visible) {
		form.setVisible(visible);
		setGroupTabboxVisibility();
	}

	@Override
	public boolean isVisible() {
		return form.isVisible();
	}

	@Override
	public void clearLayout() {
		layoutDirty = true;
		if (form != null) {
			form.getChildren().clear();
		}
		if (tabbox != null) {
			tabbox.getChildren().clear();
			setGroupTabboxVisibility();
		}
		fieldGroupContents = new HashMap<>();
		fieldGroupHeaders = new HashMap<>();
		allCollapsibleGroups = new ArrayList<>();
		tabGroupForms = new ArrayList<>();
		fieldGroupTabHeaders = new HashMap<>();
		currentGroup = null;
		currentTabGroupRows = null;
		rowList = null;
	}

	@Override
	public void revealEditor(WEditor editor) {
		if (editor == null || editor.getComponent() == null || !editor.isVisible()) {
			return;
		}
		Component stopAt = form != null ? form.getParent() : null;
		// Pass 1: verify editor and its ancestor chain are eligible to become visible
		Component cur = editor.getComponent().getParent();
		while (cur != null && cur != stopAt) {
			if (cur instanceof org.zkoss.zul.Tabpanel tp) {
				// ZK Tabpanel.isVisible() returns super.isVisible() && isSelected(), so check
				// the linked tab's visibility instead of rejecting unselected tabs here.
				org.zkoss.zul.Tab linkedTab = tp.getLinkedTab();
				if (linkedTab == null || !linkedTab.isVisible()) {
					return;
				}
			} else if (cur instanceof Row row) {
				Group group = row.getGroup();
				if (group != null) {
					if (!group.isVisible()) {
						return;
					}
					if (group.isOpen()) {
						if (!row.isVisible()) {
							return;
						}
					} else {
						// Group.setOpen(false) hides member rows while preserving display-logic
						// visibility in GROUP_ROW_VISIBLE_KEY (absent means visible).
						String groupRowVisible = (String) row.getAttribute(Group.GROUP_ROW_VISIBLE_KEY);
						if (groupRowVisible != null && !"true".equals(groupRowVisible)) {
							return;
						}
					}
				} else if (!row.isVisible()) {
					return;
				}
			} else if (!cur.isVisible()) {
				return;
			}
			cur = cur.getParent();
		}
		if (cur != stopAt) {
			return;
		}
		// Pass 2: open collapsed groups and select unselected tabs
		cur = editor.getComponent().getParent();
		while (cur != null && cur != stopAt) {
			if (cur instanceof Row row) {
				Group group = row.getGroup();
				if (group != null && !group.isOpen()) {
					group.setOpen(true);
				}
			} else if (cur instanceof org.zkoss.zul.Tabpanel tp) {
				org.zkoss.zul.Tab linkedTab = tp.getLinkedTab();
				if (linkedTab != null && !linkedTab.isSelected()) {
					linkedTab.setSelected(true);
				}
			}
			cur = cur.getParent();
		}
	}

	@Override
	public void buildLayout(ADTabpanelLayoutContext context, boolean update) {
		GridTab gridTab = context.getGridTab();
		boolean labelAbove = context.isLabelAboveInput();

		Map<Integer, Boolean> previousGroupOpenState = null;
		Integer previousSelectedTabFieldId = null;
		if (update) {
			previousGroupOpenState = new HashMap<>();
			for (Group g : allCollapsibleGroups) {
				Object fid = g.getAttribute(ATTR_GROUP_FIRST_FIELD_ID);
				if (fid instanceof Integer fieldId) {
					previousGroupOpenState.put(fieldId, g.isOpen());
				}
			}
			if (tabbox != null && tabbox.getSelectedTab() != null) {
				Object fid = tabbox.getSelectedTab().getAttribute(ATTR_GROUP_FIRST_FIELD_ID);
				if (fid instanceof Integer fieldId) {
					previousSelectedTabFieldId = fieldId;
				}
			}
		}

		fieldGroupContents = new HashMap<>();
		fieldGroupHeaders = new HashMap<>();
		allCollapsibleGroups = new ArrayList<>();
		tabGroupForms = new ArrayList<>();
		fieldGroupTabHeaders = new HashMap<>();
		currentTabGroupRows = null;
		Tab restoredSelectedTab = null;

		layoutDirty = true;

		if (tabbox.getChildren() != null && !tabbox.getChildren().isEmpty()) {
			tabbox.getChildren().clear();
			setGroupTabboxVisibility();
		}

		// number of form columns (adapted for phone and tablet)
		int configuredCols = gridTab.getNumColumns();
		if (configuredCols <= 0) {
			configuredCols = 6;
		}
		int numCols = resolveEffectiveColumns(gridTab, context.isMobile(), labelAbove);
		int diffWithConfigureColumns = Math.max(0, configuredCols - numCols);

		if (form.getColumns() != null)
			form.getColumns().detach();

		// set size in percentage per column leaving a MARGIN on right
		Columns columns = new Columns();
		form.appendChild(columns);
		double equalWidth = (labelAbove ? 100.00d : 95.00d) / numCols;
		DecimalFormat decimalFormat = new DecimalFormat("0.00");
		decimalFormat.setRoundingMode(RoundingMode.DOWN);
		String columnWidth = decimalFormat.format(equalWidth);

		for (int h = 0; h < (labelAbove ? numCols : numCols + 1); h++) {
			Column col = new Column();
			if (h == numCols && !labelAbove) {
				ZKUpdateUtil.setWidth(col, "5%");
			} else {
				ZKUpdateUtil.setWidth(col, columnWidth + "%");
			}
			columns.appendChild(col);
		}

		if (form.getRows() != null)
			form.getRows().detach();
		rowList = null;
		currentGroup = null;

		if (labelAbove) {
			LayoutUtils.addSclass("form-label-above-input", form);
		} else {
			LayoutUtils.removeSclass("form-label-above-input", form);
		}

		Rows rows = form.newRows();
		GridField[] fields = gridTab.getFields();
		Row row = new Row();
		int actualxpos = 0;

		String currentFieldGroup = null;
		for (int i = 0; i < fields.length; i++) {
			GridField field = fields[i];
			if (!field.isDisplayed())
				continue;

			if (field.isToolbarButton()) {
				if (context.handleToolbarButton(field, update))
					continue;
			}

			// field group
			String fieldGroup = field.getFieldGroup();
			if (!Util.isEmpty(fieldGroup) && !fieldGroup.equals(currentFieldGroup)
					&& !X_AD_FieldGroup.FIELDGROUPTYPE_DoNothing.equals(field.getFieldGroupType())) {
				currentFieldGroup = fieldGroup;

				// fill remaining columns before moving to next row
				if (!labelAbove && numCols - actualxpos + 1 > 0)
					row.appendCellChild(createSpacer(), numCols - actualxpos + 1);
				else if (labelAbove && (numCols - (actualxpos + 1) > 0))
					row.appendCellChild(createSpacer(), numCols - (actualxpos + 1));

				if (currentTabGroupRows != null) {
					currentTabGroupRows.appendChild(row);
				} else {
					row.setGroup(currentGroup);
					rows.appendChild(row);
				}

				if (rowList != null)
					rowList.add(row);

				List<org.zkoss.zul.Row> headerRows = new ArrayList<>();
				fieldGroupHeaders.put(fieldGroup, headerRows);

				rowList = new ArrayList<>();
				fieldGroupContents.put(fieldGroup, rowList);

				if (X_AD_FieldGroup.FIELDGROUPTYPE_Label.equals(field.getFieldGroupType())) {
					row = new Row();
					Label groupLabel = new Label(fieldGroup);
					row.appendCellChild(groupLabel, numCols);
					rows.appendChild(row);
					headerRows.add(row);

					row = new Row();
					Separator separator = new Separator();
					separator.setBar(true);
					row.appendCellChild(separator, numCols);
					rows.appendChild(row);
					headerRows.add(row);
					currentGroup = null;
					currentTabGroupRows = null;
				} else if (X_AD_FieldGroup.FIELDGROUPTYPE_Tab.equals(field.getFieldGroupType())) {
					List<Tab> headerTabs = new ArrayList<>();
					fieldGroupTabHeaders.put(fieldGroup, headerTabs);

					Tabs tabs = tabbox.getTabs();
					if (tabs == null) {
						tabs = new Tabs();
						tabbox.appendChild(tabs);
						setGroupTabboxVisibility();
					}
					Tab tab = new Tab(fieldGroup);
					tab.setAttribute(ATTR_GROUP_FIRST_FIELD_ID, field.getAD_Field_ID());
					tabs.appendChild(tab);
					headerTabs.add(tab);
					if (previousSelectedTabFieldId != null && previousSelectedTabFieldId.intValue() == field.getAD_Field_ID()) {
						restoredSelectedTab = tab;
					}

					Grid tabForm = new Grid();
					tabGroupForms.add(tabForm);
					ZKUpdateUtil.setHflex(tabForm, "1");
					ZKUpdateUtil.setHeight(tabForm, null);
					tabForm.setVflex(false);
					tabForm.setSclass("grid-layout adwindow-form");

					Columns tabColumns = new Columns();
					tabForm.appendChild(tabColumns);
					double tabEqualWidth = 95.5d / numCols;
					DecimalFormat tabDecimalFormat = new DecimalFormat("0.00");
					tabDecimalFormat.setRoundingMode(RoundingMode.DOWN);
					String tabColumnWidth = tabDecimalFormat.format(tabEqualWidth);
					for (int h = 0; h < numCols + 1; h++) {
						Column col = new Column();
						if (h == numCols) {
							ZKUpdateUtil.setWidth(col, "4.5%");
						} else {
							ZKUpdateUtil.setWidth(col, tabColumnWidth + "%");
						}
						tabColumns.appendChild(col);
					}

					Rows tabRows = tabForm.newRows();

					Tabpanels tabpanels = tabbox.getTabpanels();
					if (tabpanels == null) {
						tabpanels = new Tabpanels();
						ZKUpdateUtil.setWidth(tabpanels, "100%");
						tabbox.appendChild(tabpanels);
					}
					Tabpanel tp = new Tabpanel();
					tabpanels.appendChild(tp);
					tp.setStyle(" padding: 20px 0px 20px 0px; ");
					tp.appendChild(tabForm);

					currentGroup = null;
					currentTabGroupRows = tabRows;
				} else {
					// collapsible group (also graceful fallback for Card / Accordion in legacy Grid mode)
					Group rowg = new Group(fieldGroup);
					rowg.setAttribute(ATTR_GROUP_FIRST_FIELD_ID, field.getAD_Field_ID());
					Cell cell = (Cell) rowg.getFirstChild();
					cell.setSclass("z-group-inner");
					cell.setColspan(numCols + 1);

					allCollapsibleGroups.add(rowg);
					Boolean previousOpen = previousGroupOpenState != null ? previousGroupOpenState.get(field.getAD_Field_ID()) : null;
					if (previousOpen != null) {
						rowg.setOpen(previousOpen);
					} else if (field.getIsCollapsedByDefault()) {
						rowg.setOpen(false);
					}
					currentTabGroupRows = null;
					currentGroup = rowg;
					rows.appendChild(rowg);
					headerRows.add(rowg);
				}

				row = new Row();
				actualxpos = 0;
			}

			boolean paintLabel = !(field.getDisplayType() == DisplayType.Button
					|| field.getDisplayType() == DisplayType.YesNo
					|| field.isFieldOnly());
			int columnSpan = field.getColumnSpan();
			int xpos = field.getXPosition();
			if (xpos + columnSpan > numCols && diffWithConfigureColumns > 0) {
				xpos = xpos - diffWithConfigureColumns;
				if (xpos <= 0)
					xpos = 1;
				if (xpos > 1 && numCols == 3 && labelAbove)
					xpos = 1;
				else if (xpos == 1 && !paintLabel && !labelAbove)
					xpos = 2;
			}

			// condition to start new row
			if (xpos <= actualxpos) {
				if (!labelAbove && (numCols - actualxpos + 1 > 0))
					row.appendCellChild(createSpacer(), numCols - actualxpos + 1);
				else if (labelAbove && (numCols - (actualxpos + 1) > 0))
					row.appendCellChild(createSpacer(), numCols - (actualxpos + 1));

				if (currentTabGroupRows != null) {
					currentTabGroupRows.appendChild(row);
				} else {
					row.setGroup(currentGroup);
					rows.appendChild(row);
				}
				if (rowList != null)
					rowList.add(row);
				row = new Row();
				actualxpos = 0;
			}
			// Fill left side of field with space (if needed)
			if (!labelAbove && (xpos - 1 - actualxpos > 0))
				row.appendCellChild(createSpacer(), xpos - 1 - actualxpos);

			// Ensure column span doesn't exceed remaining number of columns
			int remainCols = numCols - actualxpos;
			if (columnSpan > remainCols)
				columnSpan = remainCols - 1 > 0 ? remainCols - 1 : 1;

			if (field.isHeading())
				actualxpos = xpos;
			else
				actualxpos = xpos + columnSpan - 1 + (paintLabel && !labelAbove ? 1 : 0);

			if (!field.isHeading()) {
				WEditor editor = context.getOrCreateEditor(field, update);
				if (editor != null) {
					if (paintLabel) {
						Div div = new Div();
						div.setSclass("form-label");
						Label label = editor.getLabel();
						div.appendChild(label);
						if (label.getDecorator() != null)
							div.appendChild(label.getDecorator());
						if (labelAbove) {
							Div editorDiv = new Div();
							editorDiv.appendChild(div);
							editorDiv.appendChild(editor.getComponent());
							row.appendCellChild(editorDiv, columnSpan);
							row.getLastCell().setSclass("form-label-above-input");
							if (numCols > 1)
								row.appendCellChild(createSpacer(), 1);
						} else {
							row.appendCellChild(div, 1);
						}
					}

					if (!paintLabel) {
						row.appendCellChild(editor.getComponent(), columnSpan);
						if (labelAbove) {
							row.appendCellChild(createSpacer(), 1);
							row.setValign("bottom");
						}
					} else if (!labelAbove) {
						row.appendCellChild(editor.getComponent(), columnSpan);
					}
					row.getLastCell().setStyle("position: relative; overflow: visible;");
				}
			} else {
				row.appendCellChild(createSpacer());
				row.appendCellChild(context.createHeadingComponent(field));
			}
		}

		// fill remaining columns
		if (!labelAbove && numCols - actualxpos + 1 > 0)
			row.appendCellChild(createSpacer(), numCols - actualxpos + 1);
		else if (labelAbove && (numCols - (actualxpos + 1) > 0))
			row.appendCellChild(createSpacer(), numCols - (actualxpos + 1));

		if (currentTabGroupRows != null) {
			currentTabGroupRows.appendChild(row);
		} else {
			row.setGroup(currentGroup);
			rows.appendChild(row);
		}
		if (rowList != null)
			rowList.add(row);

		if (restoredSelectedTab != null && tabbox != null) {
			tabbox.setSelectedTab(restoredSelectedTab);
		}

		this.numberOfFormColumns = numCols;
		this.lastLabelAbove = labelAbove;
		this.layoutDirty = false;
	}

	@Override
	public void dynamicDisplay(ADTabpanelLayoutContext context, int col) {
		if (form == null || form.getRows() == null)
			return;

		boolean labelAbove = context.isLabelAboveInput();
		List<Component> editorComps = context.getEditorComponents();

		List<Group> collapsedGroups = new ArrayList<>();
		for (Group group : allCollapsibleGroups) {
			if (!group.isOpen())
				collapsedGroups.add(group);
		}

		// hide row if all editors within the row are invisible
		List<Component> rows = form.getRows().getChildren();
		for (Component comp : rows) {
			if (comp instanceof Row) {
				Row row = (Row) comp;
				boolean visible = false;
				boolean editorRow = false;
				for (Component cellComponent : row.getChildren()) {
					Component component = findEditorComponentInCell(cellComponent, labelAbove, editorComps);
					if (component != null) {
						editorRow = true;
						WEditor editor = context.findEditorByComponent(component);
						if (editor != null
								&& row.getGroup() != null
								&& !row.getGroup().isOpen()
								&& editor.isMandatoryStyle()) {
							row.getGroup().setOpen(true);
							collapsedGroups.remove(row.getGroup());
						}
						if (component.isVisible()) {
							visible = true;
							break;
						}
					}
				}
				if (editorRow && (row.isVisible() != visible)) {
					row.setAttribute(Group.GROUP_ROW_VISIBLE_KEY, visible ? "true" : "false");
					row.setVisible(visible);
				}
			}
		}

		// hide row if all editors within the row are invisible in Tabbox grid
		for (Grid tabForm : tabGroupForms) {
			List<Component> tabrows = tabForm.getRows().getChildren();
			for (Component comp : tabrows) {
				if (comp instanceof Row) {
					Row row = (Row) comp;
					boolean visible = false;
					boolean editorRow = false;
					for (Component cellComponent : row.getChildren()) {
						Component component = findEditorComponentInCell(cellComponent, labelAbove, editorComps);
						if (component != null) {
							editorRow = true;
							if (component.isVisible()) {
								visible = true;
								break;
							}
						}
					}
					if (editorRow && (row.isVisible() != visible)) {
						row.setVisible(visible);
					}
				}
			}
		}

		// hide fieldgroup if all editor rows within the fieldgroup are invisible
		for (Iterator<Entry<String, List<org.zkoss.zul.Row>>> i = fieldGroupHeaders.entrySet().iterator(); i.hasNext();) {
			Map.Entry<String, List<org.zkoss.zul.Row>> entry = i.next();
			List<Row> contents = fieldGroupContents.get(entry.getKey());
			boolean visible = false;
			for (Row row : contents) {
				if (row.isVisible()) {
					visible = true;
					break;
				}
			}
			List<org.zkoss.zul.Row> headers = entry.getValue();
			for (org.zkoss.zul.Row row : headers) {
				if (row.isVisible() != visible)
					row.setVisible(visible);
			}
		}

		// check Field Group Tabs and hide if all rows are invisible
		Tab visibleTab = null;
		boolean isSelectedTabInvisible = false;
		for (Iterator<Entry<String, List<Tab>>> i = fieldGroupTabHeaders.entrySet().iterator(); i.hasNext();) {
			Map.Entry<String, List<Tab>> entry = i.next();
			List<Row> contents = fieldGroupContents.get(entry.getKey());
			boolean visible = false;
			for (Row row : contents) {
				if (row.isVisible()) {
					visible = true;
					break;
				}
			}
			List<Tab> tabs = entry.getValue();
			for (Tab tab : tabs) {
				if (tab.isVisible() != visible) {
					if (tab.isSelected() && !visible)
						isSelectedTabInvisible = true;
					tab.setVisible(visible);
				}
				if (tab.isVisible())
					visibleTab = tab;
			}
		}

		if (isSelectedTabInvisible && visibleTab != null) {
			tabbox.setSelectedTab(visibleTab);
		}
		for (Group group : collapsedGroups) {
			group.setOpen(false);
		}
	}

	@Override
	public void onClientInfo(ADTabpanelLayoutContext context) {
		GridTab gridTab = context.getGridTab();
		if (gridTab == null)
			return;
		boolean labelAbove = context.isLabelAboveInput();
		int numCols = resolveEffectiveColumns(gridTab, context.isMobile(), labelAbove);
		if (layoutDirty || (numCols > 0 && numCols != numberOfFormColumns) || labelAbove != lastLabelAbove) {
			if (context.getTabpanel() != null) {
				context.getTabpanel().createUI(true);
			} else {
				buildLayout(context, true);
			}
			context.refreshDynamicDisplay(0);
		}
	}

	private int resolveEffectiveColumns(GridTab gridTab, boolean mobile, boolean labelAbove) {
		int numCols = gridTab.getNumColumns();
		if (numCols <= 0) {
			numCols = 6;
		}
		if (mobile) {
			if (ClientInfo.maxWidth(ClientInfo.EXTRA_SMALL_WIDTH - 1)) {
				int limit = labelAbove ? 1 : 3;
				if (numCols > limit) {
					numCols = limit;
				}
			} else if (ClientInfo.maxWidth(ClientInfo.MEDIUM_WIDTH - 1)) {
				if (numCols > 6) {
					numCols = 6;
				}
			}
		}
		return numCols;
	}

	private Component findEditorComponentInCell(Component cellComponent, boolean labelAbove, List<Component> editorComps) {
		Component component = cellComponent.getFirstChild();
		if (component == null)
			return null;
		if (editorComps.contains(component))
			return component;
		if (labelAbove && component instanceof Div div && div.getFirstChild() != null) {
			Component sibling = div.getFirstChild().getNextSibling();
			if (sibling != null && editorComps.contains(sibling))
				return sibling;
		}
		return null;
	}

	private Component createSpacer() {
		return new Space();
	}

	private void setGroupTabboxVisibility() {
		boolean isGroupTabVisible = false;
		if (tabbox != null && tabbox.getChildren() != null && !tabbox.getChildren().isEmpty()) {
			isGroupTabVisible = form.isVisible();
		}
		if (tabbox != null) {
			tabbox.setVisible(isGroupTabVisible);
		}
	}
}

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
package org.compiere.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Node in a {@link TabLayoutConfig} JSON tree (container or leaf item).
 */
public class TabLayoutNode implements Serializable {

	private static final long serialVersionUID = 2026121301L;

	public static final String TYPE_GRID = "grid";
	public static final String TYPE_SECTION = "section";
	public static final String TYPE_TABS = "tabs";
	public static final String TYPE_TAB = "tab";
	public static final String TYPE_FIELD = "field";
	public static final String TYPE_FIELD_GROUP = "fieldGroup";
	public static final String TYPE_REMAINING = "remaining";
	public static final String TYPE_SPACER = "spacer";
	public static final String TYPE_DIVIDER = "divider";

	public static final String VARIANT_PLAIN = "plain";
	public static final String VARIANT_LABEL = "label";
	public static final String VARIANT_COLLAPSIBLE = "collapsible";
	public static final String VARIANT_CARD = "card";
	public static final String VARIANT_ACCORDION = "accordion";

	private String type;
	private String id;
	private String variant;
	private Boolean exclusive;
	private Boolean collapsed;
	private String title;
	private String columnName;
	private String fieldGroupUU;
	private String fieldGroup;
	private Integer columns;
	private String columnTemplate;
	private String gap;
	private String labelPlacement;
	private String labelWidth;
	private Integer colStart;
	private Integer colSpan;
	private Integer rowSpan;
	private String sclass;
	private String displayLogic;
	private List<TabLayoutNode> items;

	/**
	 * Default constructor
	 */
	public TabLayoutNode() {
	}

	/**
	 * Constructor with node type
	 * @param type node type
	 */
	public TabLayoutNode(String type) {
		this.type = type;
	}

	/**
	 * Create a field node
	 * @param columnName AD_Column.ColumnName
	 * @param colSpan optional column span
	 * @return field node
	 */
	public static TabLayoutNode field(String columnName, Integer colSpan) {
		TabLayoutNode node = new TabLayoutNode(TYPE_FIELD);
		node.setColumnName(columnName);
		node.setColSpan(colSpan);
		return node;
	}

	/**
	 * @return node type
	 */
	public String getType() {
		return type;
	}

	/**
	 * @param type node type
	 */
	public void setType(String type) {
		this.type = type;
	}

	/**
	 * @return optional node identifier
	 */
	public String getId() {
		return id;
	}

	/**
	 * @param id optional node identifier
	 */
	public void setId(String id) {
		this.id = id;
	}

	/**
	 * @return section variant (plain, label, collapsible, card, accordion)
	 */
	public String getVariant() {
		return variant;
	}

	/**
	 * @param variant section variant
	 */
	public void setVariant(String variant) {
		this.variant = variant;
	}

	/**
	 * @return true if accordion allows only one open item at a time
	 */
	public Boolean getExclusive() {
		return exclusive;
	}

	/**
	 * @param exclusive true for exclusive accordion
	 */
	public void setExclusive(Boolean exclusive) {
		this.exclusive = exclusive;
	}

	/**
	 * @return true if collapsible/accordion section starts collapsed
	 */
	public Boolean getCollapsed() {
		return collapsed;
	}

	/**
	 * @param collapsed initial collapsed state
	 */
	public void setCollapsed(Boolean collapsed) {
		this.collapsed = collapsed;
	}

	/**
	 * @return title text (supports @Message@ translation syntax)
	 */
	public String getTitle() {
		return title;
	}

	/**
	 * @param title title text
	 */
	public void setTitle(String title) {
		this.title = title;
	}

	/**
	 * @return column name for field node
	 */
	public String getColumnName() {
		return columnName;
	}

	/**
	 * @param columnName column name for field node
	 */
	public void setColumnName(String columnName) {
		this.columnName = columnName;
	}

	/**
	 * @return AD_FieldGroup_UU for fieldGroup node
	 */
	public String getFieldGroupUU() {
		return fieldGroupUU;
	}

	/**
	 * @param fieldGroupUU AD_FieldGroup_UU
	 */
	public void setFieldGroupUU(String fieldGroupUU) {
		this.fieldGroupUU = fieldGroupUU;
	}

	/**
	 * @return fallback field group name
	 */
	public String getFieldGroup() {
		return fieldGroup;
	}

	/**
	 * @param fieldGroup fallback field group name
	 */
	public void setFieldGroup(String fieldGroup) {
		this.fieldGroup = fieldGroup;
	}

	/**
	 * @return grid column count override
	 */
	public Integer getColumns() {
		return columns;
	}

	/**
	 * @param columns grid column count override
	 */
	public void setColumns(Integer columns) {
		this.columns = columns;
	}

	/**
	 * @return CSS grid-template-columns override
	 */
	public String getColumnTemplate() {
		return columnTemplate;
	}

	/**
	 * @param columnTemplate CSS grid-template-columns override
	 */
	public void setColumnTemplate(String columnTemplate) {
		this.columnTemplate = columnTemplate;
	}

	/**
	 * @return CSS gap override
	 */
	public String getGap() {
		return gap;
	}

	/**
	 * @param gap CSS gap override
	 */
	public void setGap(String gap) {
		this.gap = gap;
	}

	/**
	 * @return label placement override (left, above, none)
	 */
	public String getLabelPlacement() {
		return labelPlacement;
	}

	/**
	 * @param labelPlacement label placement override
	 */
	public void setLabelPlacement(String labelPlacement) {
		this.labelPlacement = labelPlacement;
	}

	/**
	 * @return CSS label width override
	 */
	public String getLabelWidth() {
		return labelWidth;
	}

	/**
	 * @param labelWidth CSS label width override
	 */
	public void setLabelWidth(String labelWidth) {
		this.labelWidth = labelWidth;
	}

	/**
	 * @return 1-based CSS grid column start
	 */
	public Integer getColStart() {
		return colStart;
	}

	/**
	 * @param colStart 1-based CSS grid column start
	 */
	public void setColStart(Integer colStart) {
		this.colStart = colStart;
	}

	/**
	 * @return CSS grid column span
	 */
	public Integer getColSpan() {
		return colSpan;
	}

	/**
	 * @param colSpan CSS grid column span
	 */
	public void setColSpan(Integer colSpan) {
		this.colSpan = colSpan;
	}

	/**
	 * @return CSS grid row span
	 */
	public Integer getRowSpan() {
		return rowSpan;
	}

	/**
	 * @param rowSpan CSS grid row span
	 */
	public void setRowSpan(Integer rowSpan) {
		this.rowSpan = rowSpan;
	}

	/**
	 * @return extra CSS class name(s)
	 */
	public String getSclass() {
		return sclass;
	}

	/**
	 * @param sclass extra CSS class name(s)
	 */
	public void setSclass(String sclass) {
		this.sclass = sclass;
	}

	/**
	 * @return optional display logic expression
	 */
	public String getDisplayLogic() {
		return displayLogic;
	}

	/**
	 * @param displayLogic optional display logic expression
	 */
	public void setDisplayLogic(String displayLogic) {
		this.displayLogic = displayLogic;
	}

	/**
	 * @return child nodes
	 */
	public List<TabLayoutNode> getItems() {
		return items;
	}

	/**
	 * @param items child nodes
	 */
	public void setItems(List<TabLayoutNode> items) {
		this.items = items != null ? new ArrayList<>(items) : null;
	}

	/**
	 * Ensure items list is initialized and append a child node
	 * @param child child node
	 * @return this node
	 */
	public TabLayoutNode addItem(TabLayoutNode child) {
		if (items == null) {
			items = new ArrayList<>();
		}
		items.add(child);
		return this;
	}
}

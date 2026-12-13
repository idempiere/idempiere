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
package org.adempiere.webui.apps.form;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntFunction;

import org.adempiere.webui.adwindow.ADTabpanel;
import org.adempiere.webui.adwindow.ADTabpanelLayoutContext;
import org.adempiere.webui.adwindow.AbstractADWindowContent;
import org.adempiere.webui.adwindow.CssGridTabpanelLayout;
import org.adempiere.webui.component.Button;
import org.adempiere.webui.component.Checkbox;
import org.adempiere.webui.component.Combobox;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.ListItem;
import org.adempiere.webui.component.Textbox;
import org.adempiere.webui.editor.WEditor;
import org.adempiere.webui.editor.WebEditorFactory;
import org.adempiere.webui.util.ZKUpdateUtil;
import org.compiere.model.GridField;
import org.compiere.model.GridTab;
import org.compiere.model.MColumn;
import org.compiere.model.MField;
import org.compiere.model.TabLayoutConfig;
import org.compiere.model.TabLayoutNode;
import org.compiere.model.TabLayoutValidator;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.event.DropEvent;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zul.Comboitem;
import org.zkoss.zul.Div;
import org.zkoss.zul.Hlayout;
import org.zkoss.zul.Intbox;
import org.zkoss.zul.Vlayout;

/**
 * Interactive visual container designer, JSON source editor, and responsive live preview
 * component embedded in {@link WTabEditor} for authoring {@link TabLayoutConfig} JSON layouts.
 */
public class TabLayoutJsonDesigner {

	private final List<GridField> gridFields;
	private final IntFunction<MField> fieldLookup;
	private final Consumer<String> onConfigChanged;

	private TabLayoutConfig config;
	private TabLayoutNode selectedNode;
	private List<TabLayoutNode> selectedParentList;

	// Visual designer pane
	private Vlayout visualPane;
	private Div treeCanvas;
	private Div nodePropsBar;
	private Combobox addTypeCombo;

	// JSON & Live Preview pane
	private Vlayout jsonPreviewPane;
	private Textbox jsonTextbox;
	private Label validationLabel;
	private Div previewFrame;
	private String previewWidth = "1200px";

	/**
	 * @param gridFields live tab fields from WTabEditor
	 * @param fieldLookup lookup MField by AD_Field_ID for drag-drop from West visible listbox
	 * @param onConfigChanged callback invoked whenever JSON changes
	 */
	public TabLayoutJsonDesigner(List<GridField> gridFields, IntFunction<MField> fieldLookup,
			Consumer<String> onConfigChanged) {
		this.gridFields = gridFields;
		this.fieldLookup = fieldLookup;
		this.onConfigChanged = onConfigChanged;
		buildVisualPane();
		buildJsonPreviewPane();
	}

	/**
	 * @return visual container designer pane
	 */
	public Vlayout getVisualPane() {
		return visualPane;
	}

	/**
	 * @return JSON source + responsive live preview pane
	 */
	public Vlayout getJsonPreviewPane() {
		return jsonPreviewPane;
	}

	/**
	 * Load a JSON string into both the visual designer and JSON editor.
	 * @param json LayoutConfig JSON (may be null/empty)
	 */
	public void setJson(String json) {
		selectedNode = null;
		selectedParentList = null;
		if (Util.isEmpty(json, true)) {
			config = null;
			jsonTextbox.setValue("");
			updateValidationStatus(null);
		} else {
			jsonTextbox.setValue(json);
			TabLayoutValidator.ValidationResult result = TabLayoutValidator.validate(json);
			updateValidationStatus(result);
			if (result.isValid()) {
				config = result.getConfig();
			} else {
				config = null;
			}
		}
		rebuildVisualCanvas();
		refreshPreview();
	}

	/**
	 * @return current JSON text from the JSON editor
	 */
	public String getJson() {
		return jsonTextbox.getValue();
	}

	/**
	 * @return true if a parsed JSON layout is currently active
	 */
	public boolean hasActiveJsonConfig() {
		return config != null && config.getItems() != null;
	}

	/**
	 * Refresh the live CSS Grid preview (e.g. after relational field edits).
	 */
	public void refreshPreview() {
		previewFrame.getChildren().clear();
		previewFrame.setWidth(previewWidth);

		TabLayoutConfig previewConfig = config;
		if (previewConfig == null && !Util.isEmpty(jsonTextbox.getValue(), true)) {
			TabLayoutValidator.ValidationResult r = TabLayoutValidator.validate(jsonTextbox.getValue());
			if (r.isValid()) {
				previewConfig = r.getConfig();
			}
		}

		CssGridTabpanelLayout previewLayout = new CssGridTabpanelLayout(previewConfig);
		PreviewLayoutContext ctx = new PreviewLayoutContext(gridFields);
		previewLayout.init(ctx);
		previewLayout.attachTo(previewFrame);
		previewLayout.buildLayout(ctx, false);
		previewLayout.dynamicDisplay(ctx, 0);
	}

	// =========================================================================
	// Visual Container Designer
	// =========================================================================

	private void buildVisualPane() {
		visualPane = new Vlayout();
		ZKUpdateUtil.setHflex(visualPane, "1");
		ZKUpdateUtil.setVflex(visualPane, "1");
		visualPane.setStyle("overflow: auto; padding: 0.5rem;");

		Hlayout toolbar = new Hlayout();
		toolbar.setSclass("tab-editor-layout-toolbar");

		addTypeCombo = new Combobox();
		addTypeCombo.setReadonly(true);
		addTypeCombo.setWidth("150px");
		addComboOption(addTypeCombo, "Grid", "grid");
		addComboOption(addTypeCombo, "Card Section", "section:card");
		addComboOption(addTypeCombo, "Collapsible Section", "section:collapsible");
		addComboOption(addTypeCombo, "Label Section", "section:label");
		addComboOption(addTypeCombo, "Accordion", "section:accordion");
		addComboOption(addTypeCombo, "Tabs Container", "tabs");
		addComboOption(addTypeCombo, "Tab Page", "tab");
		addComboOption(addTypeCombo, "Field Group", "fieldGroup");
		addComboOption(addTypeCombo, "Remaining Fields", "remaining");
		addComboOption(addTypeCombo, "Divider", "divider");
		addComboOption(addTypeCombo, "Spacer", "spacer");
		addTypeCombo.setSelectedIndex(1);

		Button btnAdd = new Button(Msg.getMsg(Env.getCtx(), "TabEditorAddContainer"));
		btnAdd.addEventListener(Events.ON_CLICK, e -> onAddContainer());

		Button btnUp = new Button("▲");
		btnUp.setTooltiptext("Move Up");
		btnUp.addEventListener(Events.ON_CLICK, e -> moveSelected(-1));

		Button btnDown = new Button("▼");
		btnDown.setTooltiptext("Move Down");
		btnDown.addEventListener(Events.ON_CLICK, e -> moveSelected(1));

		Button btnDelete = new Button("✕");
		btnDelete.setTooltiptext(Msg.getMsg(Env.getCtx(), "Delete"));
		btnDelete.addEventListener(Events.ON_CLICK, e -> deleteSelected());

		toolbar.appendChild(addTypeCombo);
		toolbar.appendChild(btnAdd);
		toolbar.appendChild(btnUp);
		toolbar.appendChild(btnDown);
		toolbar.appendChild(btnDelete);
		visualPane.appendChild(toolbar);

		nodePropsBar = new Div();
		nodePropsBar.setStyle("padding: 0.4rem; border-bottom: 1px solid #d9e2ec; background: #fafcff;");
		visualPane.appendChild(nodePropsBar);

		treeCanvas = new Div();
		treeCanvas.setStyle("padding: 0.5rem;");
		treeCanvas.setDroppable("true");
		treeCanvas.addEventListener(Events.ON_DROP, e -> handleDropOnContainer((DropEvent) e, null));
		visualPane.appendChild(treeCanvas);
	}

	private void rebuildVisualCanvas() {
		treeCanvas.getChildren().clear();
		rebuildNodePropertiesBar();

		if (config == null) {
			Label hint = new Label("Click '" + Msg.getMsg(Env.getCtx(), "TabEditorGenerateJson")
					+ "' or add a container to start authoring a JSON layout.");
			hint.setStyle("color: #666; font-style: italic;");
			treeCanvas.appendChild(hint);
			return;
		}

		if (config.getItems() == null) {
			config.setItems(new ArrayList<>());
		}

		for (TabLayoutNode node : config.getItems()) {
			treeCanvas.appendChild(renderDesignerNode(node, config.getItems(), 0));
		}
	}

	private Div renderDesignerNode(TabLayoutNode node, List<TabLayoutNode> parentList, int depth) {
		Div box = new Div();
		box.setSclass(node == selectedNode ? "tab-editor-json-node selected" : "tab-editor-json-node");
		box.setStyle("margin-left: " + (depth * 16) + "px;");
		box.addEventListener(Events.ON_CLICK, e -> {
			e.stopPropagation();
			selectedNode = node;
			selectedParentList = parentList;
			rebuildVisualCanvas();
		});

		boolean isContainer = isContainerNode(node);
		if (isContainer) {
			box.setDroppable("true");
			box.addEventListener(Events.ON_DROP, e -> {
				e.stopPropagation();
				handleDropOnContainer((DropEvent) e, node);
			});
		}

		StringBuilder summary = new StringBuilder("[").append(node.getType());
		if (!Util.isEmpty(node.getVariant())) {
			summary.append(":").append(node.getVariant());
		}
		summary.append("]");
		if (!Util.isEmpty(node.getTitle())) {
			summary.append(" ").append(node.getTitle());
		}
		if (!Util.isEmpty(node.getColumnName())) {
			summary.append(" ").append(node.getColumnName());
		}
		if (!Util.isEmpty(node.getFieldGroup())) {
			summary.append(" ").append(node.getFieldGroup());
		}
		if (node.getColSpan() != null) {
			summary.append(" (colSpan=").append(node.getColSpan());
			if (node.getRowSpan() != null && node.getRowSpan() > 1) {
				summary.append(", rowSpan=").append(node.getRowSpan());
			}
			summary.append(")");
		}

		Label header = new Label(summary.toString());
		header.setStyle(isContainer ? "font-weight: 600;" : "");
		box.appendChild(header);

		if (node.getItems() != null && !node.getItems().isEmpty()) {
			Div childrenWrap = new Div();
			childrenWrap.setStyle("margin-top: 0.35rem;");
			for (TabLayoutNode child : node.getItems()) {
				childrenWrap.appendChild(renderDesignerNode(child, node.getItems(), depth + 1));
			}
			box.appendChild(childrenWrap);
		}
		return box;
	}

	private void rebuildNodePropertiesBar() {
		nodePropsBar.getChildren().clear();
		if (selectedNode == null) {
			Label info = new Label("Select a node below to edit its properties, or drag a field from the left list onto any container.");
			info.setStyle("color: #666; font-size: smaller;");
			nodePropsBar.appendChild(info);
			return;
		}

		Hlayout row1 = new Hlayout();
		row1.setStyle("display: flex; flex-wrap: wrap; gap: 0.4rem; align-items: center;");

		// Title
		row1.appendChild(new Label("Title:"));
		Textbox txtTitle = new Textbox(selectedNode.getTitle() != null ? selectedNode.getTitle() : "");
		txtTitle.setWidth("130px");
		txtTitle.addEventListener(Events.ON_CHANGE, e -> {
			selectedNode.setTitle(Util.isEmpty(txtTitle.getValue()) ? null : txtTitle.getValue());
			syncFromModel();
		});
		row1.appendChild(txtTitle);

		// Columns
		if (isContainerNode(selectedNode)) {
			row1.appendChild(new Label("Cols:"));
			Intbox intCols = new Intbox();
			intCols.setWidth("50px");
			intCols.setValue(selectedNode.getColumns());
			intCols.addEventListener(Events.ON_CHANGE, e -> {
				selectedNode.setColumns(intCols.getValue());
				syncFromModel();
			});
			row1.appendChild(intCols);
		}

		// ColSpan
		row1.appendChild(new Label("ColSpan:"));
		Intbox intSpan = new Intbox();
		intSpan.setWidth("50px");
		intSpan.setValue(selectedNode.getColSpan());
		intSpan.addEventListener(Events.ON_CHANGE, e -> {
			selectedNode.setColSpan(intSpan.getValue());
			syncFromModel();
		});
		row1.appendChild(intSpan);

		// RowSpan
		row1.appendChild(new Label("RowSpan:"));
		Intbox intRowSpan = new Intbox();
		intRowSpan.setWidth("50px");
		intRowSpan.setValue(selectedNode.getRowSpan());
		intRowSpan.addEventListener(Events.ON_CHANGE, e -> {
			selectedNode.setRowSpan(intRowSpan.getValue());
			syncFromModel();
		});
		row1.appendChild(intRowSpan);

		// LabelPlacement
		row1.appendChild(new Label("Label:"));
		Combobox lpCombo = new Combobox();
		lpCombo.setReadonly(true);
		lpCombo.setWidth("85px");
		addComboOption(lpCombo, "(Inherit)", "");
		addComboOption(lpCombo, "Left", TabLayoutConfig.LABEL_LEFT);
		addComboOption(lpCombo, "Above", TabLayoutConfig.LABEL_ABOVE);
		addComboOption(lpCombo, "None", TabLayoutConfig.LABEL_NONE);
		selectComboByValue(lpCombo, selectedNode.getLabelPlacement());
		lpCombo.addEventListener(Events.ON_CHANGE, e -> {
			String val = lpCombo.getSelectedItem() != null ? (String) lpCombo.getSelectedItem().getValue() : null;
			selectedNode.setLabelPlacement(Util.isEmpty(val) ? null : val);
			syncFromModel();
		});
		row1.appendChild(lpCombo);

		// FieldGroup name (for fieldGroup node)
		if (TabLayoutNode.TYPE_FIELD_GROUP.equals(selectedNode.getType())) {
			row1.appendChild(new Label("Group:"));
			Textbox txtFg = new Textbox(selectedNode.getFieldGroup() != null ? selectedNode.getFieldGroup() : "");
			txtFg.setWidth("120px");
			txtFg.addEventListener(Events.ON_CHANGE, e -> {
				selectedNode.setFieldGroup(Util.isEmpty(txtFg.getValue()) ? null : txtFg.getValue());
				syncFromModel();
			});
			row1.appendChild(txtFg);
		}

		// Collapsed checkbox
		if (TabLayoutNode.TYPE_SECTION.equals(selectedNode.getType())
				&& TabLayoutNode.VARIANT_COLLAPSIBLE.equals(selectedNode.getVariant())) {
			Checkbox chkCollapsed = new Checkbox();
			chkCollapsed.setLabel("Collapsed");
			chkCollapsed.setChecked(Boolean.TRUE.equals(selectedNode.getCollapsed()));
			chkCollapsed.addEventListener(Events.ON_CHECK, e -> {
				selectedNode.setCollapsed(chkCollapsed.isChecked());
				syncFromModel();
			});
			row1.appendChild(chkCollapsed);
		}

		nodePropsBar.appendChild(row1);
	}

	private void onAddContainer() {
		if (config == null) {
			config = new TabLayoutConfig();
			config.setItems(new ArrayList<>());
		}
		if (config.getItems() == null) {
			config.setItems(new ArrayList<>());
		}
		String spec = addTypeCombo.getSelectedItem() != null
				? (String) addTypeCombo.getSelectedItem().getValue() : "section:card";

		TabLayoutNode newNode = new TabLayoutNode();
		if (spec.startsWith("section:")) {
			newNode.setType(TabLayoutNode.TYPE_SECTION);
			newNode.setVariant(spec.substring("section:".length()));
			newNode.setTitle("New " + newNode.getVariant());
			newNode.setColSpan(config.getColumns() != null ? config.getColumns() : 12);
			newNode.setColumns(config.getColumns() != null ? config.getColumns() : 12);
			newNode.setItems(new ArrayList<>());
		} else {
			newNode.setType(spec);
			if (TabLayoutNode.TYPE_GRID.equals(spec)) {
				newNode.setColSpan(12);
				newNode.setColumns(12);
				newNode.setItems(new ArrayList<>());
			} else if (TabLayoutNode.TYPE_TABS.equals(spec)) {
				newNode.setColSpan(12);
				TabLayoutNode tab1 = new TabLayoutNode(TabLayoutNode.TYPE_TAB);
				tab1.setTitle("Tab 1");
				tab1.setItems(new ArrayList<>());
				newNode.addItem(tab1);
			} else if (TabLayoutNode.TYPE_TAB.equals(spec)) {
				newNode.setTitle("New Tab");
				newNode.setItems(new ArrayList<>());
			} else if (TabLayoutNode.TYPE_FIELD_GROUP.equals(spec)) {
				newNode.setFieldGroup("GroupName");
			} else if (TabLayoutNode.TYPE_REMAINING.equals(spec)) {
				newNode.setTitle("@AdditionalFields@");
				newNode.setColSpan(12);
			}
		}

		if (selectedNode != null && isContainerNode(selectedNode)) {
			selectedNode.addItem(newNode);
			selectedParentList = selectedNode.getItems();
		} else {
			config.addItem(newNode);
			selectedParentList = config.getItems();
		}
		selectedNode = newNode;
		syncFromModel();
	}

	private void handleDropOnContainer(DropEvent event, TabLayoutNode targetContainer) {
		if (!(event.getDragged() instanceof ListItem item))
			return;
		Object val = item.getValue();
		if (!(val instanceof Integer fieldId) || fieldId <= 0)
			return;
		MField field = fieldLookup.apply(fieldId);
		if (field == null)
			return;

		if (config == null) {
			config = new TabLayoutConfig();
			config.setItems(new ArrayList<>());
		}

		String colName = MColumn.getColumnName(Env.getCtx(), field.getAD_Column_ID());
		TabLayoutNode fieldNode = TabLayoutNode.field(colName, field.getColumnSpan() > 0 ? field.getColumnSpan() : 3);
		if (field.getRowSpan() > 1) {
			fieldNode.setRowSpan(field.getRowSpan());
		}

		if (targetContainer != null && isContainerNode(targetContainer)) {
			targetContainer.addItem(fieldNode);
			selectedParentList = targetContainer.getItems();
		} else {
			config.addItem(fieldNode);
			selectedParentList = config.getItems();
		}
		selectedNode = fieldNode;
		syncFromModel();
	}

	private void moveSelected(int delta) {
		if (selectedNode == null || selectedParentList == null)
			return;
		int idx = selectedParentList.indexOf(selectedNode);
		int target = idx + delta;
		if (idx < 0 || target < 0 || target >= selectedParentList.size())
			return;
		Collections.swap(selectedParentList, idx, target);
		syncFromModel();
	}

	private void deleteSelected() {
		if (selectedNode == null || selectedParentList == null)
			return;
		selectedParentList.remove(selectedNode);
		selectedNode = null;
		selectedParentList = null;
		syncFromModel();
	}

	private boolean isContainerNode(TabLayoutNode node) {
		if (node == null || node.getType() == null)
			return false;
		return TabLayoutNode.TYPE_GRID.equals(node.getType())
				|| TabLayoutNode.TYPE_SECTION.equals(node.getType())
				|| TabLayoutNode.TYPE_TABS.equals(node.getType())
				|| TabLayoutNode.TYPE_TAB.equals(node.getType());
	}

	private void syncFromModel() {
		String json = config != null ? config.toJson() : "";
		jsonTextbox.setValue(json);
		TabLayoutValidator.ValidationResult result = TabLayoutValidator.validate(json);
		updateValidationStatus(result);
		rebuildVisualCanvas();
		refreshPreview();
		if (onConfigChanged != null) {
			onConfigChanged.accept(json);
		}
	}

	// =========================================================================
	// JSON Source & Live Responsive Preview
	// =========================================================================

	private void buildJsonPreviewPane() {
		jsonPreviewPane = new Vlayout();
		ZKUpdateUtil.setHflex(jsonPreviewPane, "1");
		ZKUpdateUtil.setVflex(jsonPreviewPane, "1");
		jsonPreviewPane.setStyle("overflow: auto; padding: 0.5rem;");

		Hlayout jsonActions = new Hlayout();
		jsonActions.setSclass("tab-editor-layout-toolbar");

		Button btnApply = new Button("Apply & Validate");
		btnApply.addEventListener(Events.ON_CLICK, e -> applyJsonFromEditor(false));

		Button btnFormat = new Button("Format JSON");
		btnFormat.addEventListener(Events.ON_CLICK, e -> applyJsonFromEditor(true));

		Button btnDesktop = new Button(Msg.getMsg(Env.getCtx(), "TabEditorPreviewDesktop") + " (1200px)");
		btnDesktop.addEventListener(Events.ON_CLICK, e -> setPreviewWidth("1200px"));

		Button btnTablet = new Button(Msg.getMsg(Env.getCtx(), "TabEditorPreviewTablet") + " (768px)");
		btnTablet.addEventListener(Events.ON_CLICK, e -> setPreviewWidth("768px"));

		Button btnMobile = new Button(Msg.getMsg(Env.getCtx(), "TabEditorPreviewMobile") + " (390px)");
		btnMobile.addEventListener(Events.ON_CLICK, e -> setPreviewWidth("390px"));

		validationLabel = new Label("");
		validationLabel.setStyle("margin-left: 0.5rem; font-weight: 600;");

		jsonActions.appendChild(btnApply);
		jsonActions.appendChild(btnFormat);
		jsonActions.appendChild(btnDesktop);
		jsonActions.appendChild(btnTablet);
		jsonActions.appendChild(btnMobile);
		jsonActions.appendChild(validationLabel);
		jsonPreviewPane.appendChild(jsonActions);

		jsonTextbox = new Textbox();
		jsonTextbox.setMultiline(true);
		jsonTextbox.setRows(10);
		ZKUpdateUtil.setWidth(jsonTextbox, "100%");
		jsonTextbox.setStyle("font-family: monospace; font-size: 12px;");
		jsonTextbox.addEventListener(Events.ON_CHANGE, e -> applyJsonFromEditor(false));
		jsonPreviewPane.appendChild(jsonTextbox);

		previewFrame = new Div();
		previewFrame.setSclass("tab-editor-preview-frame");
		previewFrame.setWidth(previewWidth);
		previewFrame.setStyle("min-height: 260px; margin-top: 0.5rem;");
		jsonPreviewPane.appendChild(previewFrame);
	}

	private void setPreviewWidth(String width) {
		this.previewWidth = width;
		previewFrame.setWidth(width);
	}

	private void applyJsonFromEditor(boolean reformat) {
		String raw = jsonTextbox.getValue();
		TabLayoutValidator.ValidationResult result = TabLayoutValidator.validate(raw);
		updateValidationStatus(result);
		if (result.isValid()) {
			config = result.getConfig();
			String out = (reformat && config != null) ? config.toJson() : raw;
			if (reformat && config != null) {
				jsonTextbox.setValue(out);
			}
			rebuildVisualCanvas();
			refreshPreview();
			if (onConfigChanged != null) {
				onConfigChanged.accept(out);
			}
		}
	}

	private void updateValidationStatus(TabLayoutValidator.ValidationResult result) {
		if (result == null || Util.isEmpty(jsonTextbox.getValue(), true)) {
			validationLabel.setValue("Relational CSS Grid (no JSON)");
			validationLabel.setStyle("margin-left: 0.5rem; color: #4a5568;");
		} else if (result.isValid()) {
			validationLabel.setValue("Valid JSON");
			validationLabel.setStyle("margin-left: 0.5rem; color: #2f855a; font-weight: 600;");
		} else {
			validationLabel.setValue(result.getErrorMessage());
			validationLabel.setStyle("margin-left: 0.5rem; color: #c53030; font-weight: 600;");
		}
	}

	private void addComboOption(Combobox combo, String label, String value) {
		Comboitem item = new Comboitem(label);
		item.setValue(value);
		combo.appendChild(item);
	}

	private void selectComboByValue(Combobox combo, String value) {
		String target = value == null ? "" : value;
		for (Comboitem item : combo.getItems()) {
			if (target.equals(item.getValue())) {
				combo.setSelectedItem(item);
				return;
			}
		}
		if (!combo.getItems().isEmpty()) {
			combo.setSelectedIndex(0);
		}
	}

	/**
	 * Lightweight {@link ADTabpanelLayoutContext} used for live preview inside WTabEditor.
	 */
	private static class PreviewLayoutContext implements ADTabpanelLayoutContext {
		private final List<GridField> fields;
		private final List<WEditor> editors = new ArrayList<>();
		private final List<Component> editorComps = new ArrayList<>();

		PreviewLayoutContext(List<GridField> fields) {
			this.fields = fields;
		}

		@Override
		public ADTabpanel getTabpanel() {
			return null;
		}

		@Override
		public GridTab getGridTab() {
			return null;
		}

		@Override
		public GridField[] getFields() {
			return fields != null ? fields.toArray(new GridField[0]) : new GridField[0];
		}

		@Override
		public int getNumColumns() {
			int maxCol = 0;
			if (fields != null) {
				for (GridField f : fields) {
					if (!f.isDisplayed() || f.isToolbarOnlyButton())
						continue;
					int col = f.getXPosition() + f.getColumnSpan();
					if (col > maxCol)
						maxCol = col;
				}
			}
			return maxCol > 0 ? maxCol : 6;
		}

		@Override
		public AbstractADWindowContent getWindowPanel() {
			return null;
		}

		@Override
		public int getWindowNo() {
			return 0;
		}

		@Override
		public WEditor getOrCreateEditor(GridField field, boolean update) {
			WEditor editor = WebEditorFactory.getEditor(field, false);
			if (editor != null) {
				editor.setReadWrite(false);
				editor.fillHorizontal();
				editors.add(editor);
				editorComps.add(editor.getComponent());
			}
			return editor;
		}

		@Override
		public boolean handleToolbarButton(GridField field, boolean update) {
			return field.isToolbarOnlyButton();
		}

		@Override
		public Component createHeadingComponent(GridField field) {
			Div div = new Div();
			div.setSclass("form-label-heading");
			div.appendChild(new Label(field.getHeader()));
			return div;
		}

		@Override
		public boolean isLabelAboveInput() {
			return false;
		}

		@Override
		public boolean isMobile() {
			return false;
		}

		@Override
		public List<WEditor> getEditors() {
			return editors;
		}

		@Override
		public List<Component> getEditorComponents() {
			return editorComps;
		}

		@Override
		public WEditor findEditor(GridField field) {
			for (WEditor e : editors) {
				if (e.getGridField() == field)
					return e;
			}
			return null;
		}

		@Override
		public WEditor findEditorByComponent(Component component) {
			int idx = editorComps.indexOf(component);
			return idx >= 0 ? editors.get(idx) : null;
		}

		@Override
		public void refreshDynamicDisplay(int col) {
		}
	}
}

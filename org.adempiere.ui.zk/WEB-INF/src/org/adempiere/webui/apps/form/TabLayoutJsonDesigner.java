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

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.adempiere.webui.ClientInfo;
import org.adempiere.webui.adwindow.ADTabpanel;
import org.adempiere.webui.adwindow.ADTabpanelLayoutContext;
import org.adempiere.webui.adwindow.AbstractADWindowContent;
import org.adempiere.webui.adwindow.CssGridTabpanelLayout;
import org.adempiere.webui.component.Button;
import org.adempiere.webui.component.Checkbox;
import org.adempiere.webui.component.Combobox;
import org.adempiere.webui.component.JsonCodeEditor;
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
import org.idempiere.ui.zk.json.layout.LayoutConfig;
import org.idempiere.ui.zk.json.layout.LayoutNode;
import org.idempiere.ui.zk.json.layout.LayoutValidator;
import org.compiere.util.DisplayType;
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
 * component embedded in {@link WTabEditor} for authoring {@link LayoutConfig} JSON layouts.
 */
public class TabLayoutJsonDesigner {

	private final List<GridField> gridFields;
	private final IntFunction<MField> fieldLookup;
	private final Consumer<String> onConfigChanged;
	private Runnable onDraftReset;
	private final IntPredicate originalMandatoryLookup;
	private final IntPredicate originalReadOnlyLookup;

	private LayoutConfig config;
	private LayoutConfig lastValidConfig;
	private LayoutNode selectedNode;
	private LayoutNode selectedParentNode;
	private List<LayoutNode> selectedParentList;
	private boolean hasUnappliedJsonDraft = false;
	private String lastSyncedJson = "";
	private String lastAcceptedJson = "";

	// Visual designer pane
	private Vlayout visualPane;
	private Div treeCanvas;
	private Div nodePropsBar;
	private Combobox addTypeCombo;
	private Label visualLegacyGridNotice;
	private Label visualNoticeLabel;

	// JSON & Live Preview pane
	private Vlayout jsonPreviewPane;
	private JsonCodeEditor jsonEditor;
	private Label validationLabel;
	private Label previewLegacyGridNotice;
	private Div previewFrame;
	private String previewWidth = "1200px";

	/**
	 * @param gridFields live tab fields from WTabEditor
	 * @param fieldLookup lookup MField by AD_Field_ID for drag-drop from West visible listbox
	 * @param onConfigChanged callback invoked whenever JSON changes
	 */
	public TabLayoutJsonDesigner(List<GridField> gridFields, IntFunction<MField> fieldLookup,
			Consumer<String> onConfigChanged) {
		this(gridFields, fieldLookup, onConfigChanged, null, null);
	}

	/**
	 * @param gridFields live tab fields from WTabEditor
	 * @param fieldLookup lookup MField by AD_Field_ID for drag-drop from West visible listbox
	 * @param onConfigChanged callback invoked whenever JSON changes
	 * @param originalMandatoryLookup optional lookup for original {@code IsMandatory} flag by AD_Field_ID
	 * @param originalReadOnlyLookup optional lookup for original {@code IsReadOnly} flag by AD_Field_ID
	 */
	public TabLayoutJsonDesigner(List<GridField> gridFields, IntFunction<MField> fieldLookup,
			Consumer<String> onConfigChanged, IntPredicate originalMandatoryLookup,
			IntPredicate originalReadOnlyLookup) {
		this.gridFields = gridFields;
		this.fieldLookup = fieldLookup;
		this.onConfigChanged = onConfigChanged;
		this.originalMandatoryLookup = originalMandatoryLookup;
		this.originalReadOnlyLookup = originalReadOnlyLookup;
		buildVisualPane();
		buildJsonPreviewPane();
	}

	/**
	 * Register a callback invoked after {@link #resetJsonDraft()} restores the last accepted layout,
	 * so the host editor can synchronize its visual canvas mode.
	 * @param onDraftReset callback runnable
	 */
	public void setOnDraftReset(Runnable onDraftReset) {
		this.onDraftReset = onDraftReset;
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
		selectedParentNode = null;
		selectedParentList = null;
		hasUnappliedJsonDraft = false;
		clearVisualNotice();
		if (Util.isEmpty(json, true)) {
			config = null;
			lastValidConfig = null;
			lastSyncedJson = "";
			lastAcceptedJson = "";
			jsonEditor.setValue("");
			updateValidationStatus(null);
		} else {
			LayoutValidator.ValidationResult result = LayoutValidator.validate(json);
			String displayJson = json;
			if (result.isValid()) {
				try {
					displayJson = Util.prettifyJSONString(json);
				} catch (RuntimeException ignored) {
					displayJson = json;
				}
			}
			lastSyncedJson = displayJson;
			jsonEditor.setValue(displayJson);
			updateValidationStatus(result);
			if (result.isValid()) {
				config = result.getConfig();
				lastValidConfig = LayoutConfig.fromJson(displayJson);
				lastAcceptedJson = displayJson;
			} else {
				config = null;
				lastValidConfig = null;
				lastAcceptedJson = "";
				hasUnappliedJsonDraft = true;
			}
		}
		rebuildVisualCanvas();
		refreshPreview();
	}

	/**
	 * @return current JSON text from the JSON editor
	 */
	public String getJson() {
		return jsonEditor.getValue();
	}

	/**
	 * @return true if a parsed JSON layout is currently active
	 */
	public boolean hasActiveJsonConfig() {
		return config != null && config.getItems() != null;
	}

	/**
	 * @return true if the JSON source editor has unapplied edits
	 */
	public boolean hasUnappliedDraft() {
		String currentRaw = jsonEditor != null && jsonEditor.getValue() != null ? jsonEditor.getValue() : "";
		return hasUnappliedJsonDraft || !Objects.equals(currentRaw, lastSyncedJson);
	}

	/**
	 * Show or hide a notice indicating that the tab's Form Layout Type is explicitly set to
	 * Grid (Legacy), so CSS Grid preview and LayoutConfig JSON will not be used at runtime.
	 * @param legacyGridSelected true when FormLayoutType is explicitly Grid (Legacy)
	 */
	public void setLegacyGridPreviewNotice(boolean legacyGridSelected) {
		String text = legacyGridSelected
				? getMsgOrFallback("TabEditorLegacyGridPreviewNotice",
						"Preview shows CSS Grid only. Form Layout Type is Grid (Legacy), so LayoutConfig JSON is ignored at runtime until Form Layout Type is changed.")
				: "";
		if (visualLegacyGridNotice != null) {
			visualLegacyGridNotice.setValue(text);
			visualLegacyGridNotice.setVisible(legacyGridSelected);
		}
		if (previewLegacyGridNotice != null) {
			previewLegacyGridNotice.setValue(text);
			previewLegacyGridNotice.setVisible(legacyGridSelected);
		}
	}

	/**
	 * Refresh the live CSS Grid preview (e.g. after relational field edits).
	 */
	public void refreshPreview() {
		previewFrame.getChildren().clear();
		previewFrame.setWidth(previewWidth);

		LayoutConfig previewConfig = null;
		if (config != null) {
			LayoutValidator.ValidationResult r = LayoutValidator.validate(config);
			if (r.isValid()) {
				previewConfig = config;
			} else {
				previewConfig = lastValidConfig;
			}
		}

		CssGridTabpanelLayout previewLayout = new CssGridTabpanelLayout(previewConfig);
		PreviewLayoutContext ctx = new PreviewLayoutContext(gridFields, parsePreviewWidthPx(previewWidth));
		previewLayout.init(ctx);
		previewLayout.attachTo(previewFrame);
		previewLayout.buildLayout(ctx, false);
		previewLayout.dynamicDisplay(ctx, 0);
		attachPreviewClickHandlers(ctx);
	}

	private void attachPreviewClickHandlers(PreviewLayoutContext ctx) {
		if (ctx == null || jsonEditor == null) {
			return;
		}
		for (WEditor editor : ctx.getEditors()) {
			if (editor == null || editor.getGridField() == null || editor.getComponent() == null) {
				continue;
			}
			GridField field = editor.getGridField();
			Component cur = editor.getComponent().getParent();
			while (cur != null && cur != previewFrame) {
				if (cur instanceof Div div) {
					String sc = div.getSclass();
					if (sc != null && sc.contains("adtab-field-editor")) {
						String existing = div.getStyle();
						div.setStyle((existing != null ? existing : "") + "; pointer-events: none;");
					} else if (sc != null && sc.contains("adtab-field") && !sc.contains("adtab-field-label")) {
						String existing = div.getStyle();
						div.setStyle((existing != null ? existing : "") + "; cursor: pointer;");
						div.addEventListener(Events.ON_CLICK, evt -> focusJsonForField(field));
						break;
					}
				}
				cur = cur.getParent();
			}
		}
	}

	private void focusJsonForField(GridField field) {
		if (field == null || jsonEditor == null) {
			return;
		}
		String json = jsonEditor.getValue();
		if (Util.isEmpty(json, true)) {
			return;
		}
		// 1. Direct explicit field node: "columnName": "<ColumnName>"
		if (!Util.isEmpty(field.getColumnName(), true)) {
			int[] range = findJsonPropertyRange(json, "columnName", field.getColumnName().trim());
			if (range != null) {
				jsonEditor.selectRange(range[0], range[1]);
				return;
			}
		}
		// 2. Sticky fieldGroup node: "fieldGroupUU" or "fieldGroup"
		String stickyGroupUU = null;
		String stickyGroupName = null;
		if (gridFields != null) {
			for (GridField f : gridFields) {
				if (f == null) {
					continue;
				}
				if (!Util.isEmpty(f.getFieldGroup(), true)) {
					stickyGroupName = f.getFieldGroup().trim();
					stickyGroupUU = !Util.isEmpty(f.getFieldGroupUU(), true) ? f.getFieldGroupUU().trim() : null;
				}
				if (f == field || (field.getColumnName() != null && field.getColumnName().equalsIgnoreCase(f.getColumnName()))) {
					break;
				}
			}
		}
		if (!Util.isEmpty(stickyGroupUU, true)) {
			int[] range = findJsonPropertyRange(json, "fieldGroupUU", stickyGroupUU);
			if (range != null) {
				jsonEditor.selectRange(range[0], range[1]);
				return;
			}
		}
		if (!Util.isEmpty(stickyGroupName, true)) {
			int[] range = findJsonPropertyRange(json, "fieldGroup", stickyGroupName);
			if (range != null) {
				jsonEditor.selectRange(range[0], range[1]);
				return;
			}
		}
		// 3. Fallback to "type": "remaining"
		int[] remRange = findJsonPropertyRange(json, "type", LayoutNode.TYPE_REMAINING);
		if (remRange != null) {
			jsonEditor.selectRange(remRange[0], remRange[1]);
		}
	}

	private static int[] findJsonPropertyRange(String json, String propName, String expectedValue) {
		Pattern pattern = Pattern.compile(
				"\"" + Pattern.quote(propName) + "\"\\s*:\\s*\"" + Pattern.quote(expectedValue) + "\"",
				Pattern.CASE_INSENSITIVE);
		Matcher matcher = pattern.matcher(json);
		if (matcher.find()) {
			return new int[] { matcher.start(), matcher.end() };
		}
		return null;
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
		addComboOption(addTypeCombo, getMsgOrFallback("TabEditorNodeGrid", "Grid"), "grid");
		addComboOption(addTypeCombo, getMsgOrFallback("TabEditorNodeCardSection", "Card Section"), "section:card");
		addComboOption(addTypeCombo, getMsgOrFallback("TabEditorNodeCollapsibleSection", "Collapsible Section"), "section:collapsible");
		addComboOption(addTypeCombo, getMsgOrFallback("TabEditorNodeLabelSection", "Label Section"), "section:label");
		addComboOption(addTypeCombo, getMsgOrFallback("TabEditorNodeAccordion", "Accordion"), "section:accordion");
		addComboOption(addTypeCombo, getMsgOrFallback("TabEditorNodeTabsContainer", "Tabs Container"), "tabs");
		addComboOption(addTypeCombo, Msg.getMsg(Env.getCtx(), "Tab"), "tab");
		addComboOption(addTypeCombo, Msg.getElement(Env.getCtx(), MField.COLUMNNAME_AD_FieldGroup_ID), "fieldGroup");
		addComboOption(addTypeCombo, getMsgOrFallback("TabEditorNodeRemainingFields", "Remaining Fields"), "remaining");
		addComboOption(addTypeCombo, getMsgOrFallback("TabEditorNodeDivider", "Divider"), "divider");
		addComboOption(addTypeCombo, getMsgOrFallback("TabEditorNodeSpacer", "Spacer"), "spacer");
		addTypeCombo.setSelectedIndex(1);

		Button btnAdd = new Button(Msg.getMsg(Env.getCtx(), "TabEditorAddContainer"));
		btnAdd.addEventListener(Events.ON_CLICK, e -> onAddContainer());

		Button btnUp = new Button("▲");
		btnUp.setTooltiptext(getMsgOrFallback("TabEditorMoveUp", "Move Up"));
		btnUp.addEventListener(Events.ON_CLICK, e -> moveSelected(-1));

		Button btnDown = new Button("▼");
		btnDown.setTooltiptext(getMsgOrFallback("TabEditorMoveDown", "Move Down"));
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

		visualLegacyGridNotice = new Label("");
		visualLegacyGridNotice.setVisible(false);
		visualLegacyGridNotice.setStyle("display: block; padding: 0.35rem 0.5rem; margin: 0.25rem 0; background: #fffbeb; border: 1px solid #f6e05e; color: #975a16; font-weight: 600;");
		visualPane.appendChild(visualLegacyGridNotice);

		visualNoticeLabel = new Label("");
		visualNoticeLabel.setVisible(false);
		visualNoticeLabel.setStyle("display: block; padding: 0.25rem 0.4rem; color: #c53030; font-weight: 600;");
		visualPane.appendChild(visualNoticeLabel);

		nodePropsBar = new Div();
		nodePropsBar.setStyle("padding: 0.4rem; border-bottom: 1px solid #d9e2ec; background: #fafcff;");
		visualPane.appendChild(nodePropsBar);

		treeCanvas = new Div();
		treeCanvas.setStyle("padding: 0.5rem;");
		treeCanvas.setDroppable("true");
		treeCanvas.addEventListener(Events.ON_DROP, e -> handleDropOnContainer((DropEvent) e, null));
		treeCanvas.addEventListener(Events.ON_CLICK, e -> {
			if (selectedNode != null) {
				selectedNode = null;
				selectedParentNode = null;
				selectedParentList = null;
				rebuildVisualCanvas();
			}
		});
		visualPane.appendChild(treeCanvas);
	}

	private void rebuildVisualCanvas() {
		treeCanvas.getChildren().clear();
		rebuildNodePropertiesBar();

		if (config == null) {
			Label hint = new Label(getMsgOrFallback("TabEditorStartAuthoringHint",
					"Click {0} or add a container to start authoring a JSON layout.",
					Msg.getMsg(Env.getCtx(), "TabEditorGenerateJson")));
			hint.setStyle("color: #666; font-style: italic;");
			treeCanvas.appendChild(hint);
			return;
		}

		if (config.getItems() == null) {
			config.setItems(new ArrayList<>());
		}

		for (LayoutNode node : config.getItems()) {
			treeCanvas.appendChild(renderDesignerNode(node, null, config.getItems(), 0));
		}
	}

	private Div renderDesignerNode(LayoutNode node, LayoutNode parentNode, List<LayoutNode> parentList, int depth) {
		Div box = new Div();
		box.setSclass(node == selectedNode ? "tab-editor-json-node selected" : "tab-editor-json-node");
		box.setStyle("margin-left: " + (depth * 16) + "px;");
		box.addEventListener(Events.ON_CLICK, e -> {
			e.stopPropagation();
			selectedNode = node;
			selectedParentNode = parentNode;
			selectedParentList = parentList;
			rebuildVisualCanvas();
		});

		boolean isContainer = isContainerNode(node);
		if (isFieldDropTarget(node)) {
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
			for (LayoutNode child : node.getItems()) {
				childrenWrap.appendChild(renderDesignerNode(child, node, node.getItems(), depth + 1));
			}
			box.appendChild(childrenWrap);
		}
		return box;
	}

	private void rebuildNodePropertiesBar() {
		nodePropsBar.getChildren().clear();
		if (selectedNode == null) {
			Label info = new Label(getMsgOrFallback("TabEditorSelectNodeHint",
					"Select a node below to edit its properties, or drag a field from the left list onto any container."));
			info.setStyle("color: #666; font-size: smaller;");
			nodePropsBar.appendChild(info);
			return;
		}

		Hlayout row1 = new Hlayout();
		row1.setStyle("display: flex; flex-wrap: wrap; gap: 0.4rem; align-items: center;");

		String type = selectedNode.getType();
		String variant = selectedNode.getVariant();
		boolean isAccordion = isAccordionSection(selectedNode);
		boolean isAccordionPane = isAccordionSection(selectedParentNode);

		// Title (only for titled sections, tab pages, and remaining placeholder)
		boolean supportsTitle = LayoutNode.TYPE_TAB.equals(type)
				|| LayoutNode.TYPE_REMAINING.equals(type)
				|| (LayoutNode.TYPE_SECTION.equals(type)
						&& !LayoutNode.VARIANT_PLAIN.equals(variant)
						&& !LayoutNode.VARIANT_ACCORDION.equals(variant));
		if (supportsTitle) {
			row1.appendChild(new Label(Msg.getElement(Env.getCtx(), "Title") + ":"));
			Textbox txtTitle = new Textbox(selectedNode.getTitle() != null ? selectedNode.getTitle() : "");
			txtTitle.setWidth("130px");
			txtTitle.addEventListener(Events.ON_CHANGE, e -> {
				if (!checkDraftUnlocked()) {
					rebuildNodePropertiesBar();
					return;
				}
				selectedNode.setTitle(Util.isEmpty(txtTitle.getValue()) ? null : txtTitle.getValue());
				syncFromModel();
			});
			row1.appendChild(txtTitle);
		}

		// Columns (only for grid-rendering containers, not tabs or accordion wrappers)
		boolean supportsCols = LayoutNode.TYPE_GRID.equals(type)
				|| LayoutNode.TYPE_TAB.equals(type)
				|| LayoutNode.TYPE_REMAINING.equals(type)
				|| (LayoutNode.TYPE_SECTION.equals(type) && !isAccordion);
		if (supportsCols) {
			row1.appendChild(new Label(Msg.getElement(Env.getCtx(), "Columns") + ":"));
			Intbox intCols = new Intbox();
			intCols.setWidth("50px");
			intCols.setValue(selectedNode.getColumns());
			intCols.addEventListener(Events.ON_CHANGE, e -> {
				if (!checkDraftUnlocked()) {
					rebuildNodePropertiesBar();
					return;
				}
				Integer val = intCols.getValue();
				if (val != null && (val < 1 || val > LayoutValidator.MAX_COLUMNS)) {
					showDesignerNotice(getMsgOrFallback("TabEditorInvalidRange",
							"{0} must be between 1 and {1}.",
							Msg.getElement(Env.getCtx(), "Columns"), LayoutValidator.MAX_COLUMNS));
					intCols.setValue(selectedNode.getColumns());
					return;
				}
				selectedNode.setColumns(val);
				syncFromModel();
			});
			row1.appendChild(intCols);
		}

		// ColSpan & RowSpan (not used by fieldGroup, tab, divider, or accordion child panes)
		boolean supportsSpan = !LayoutNode.TYPE_FIELD_GROUP.equals(type)
				&& !LayoutNode.TYPE_TAB.equals(type)
				&& !LayoutNode.TYPE_DIVIDER.equals(type)
				&& !isAccordionPane;
		if (supportsSpan) {
			row1.appendChild(new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_ColumnSpan) + ":"));
			Intbox intSpan = new Intbox();
			intSpan.setWidth("50px");
			intSpan.setValue(selectedNode.getColSpan());
			intSpan.addEventListener(Events.ON_CHANGE, e -> {
				if (!checkDraftUnlocked()) {
					rebuildNodePropertiesBar();
					return;
				}
				Integer val = intSpan.getValue();
				if (val != null && (val < 1 || val > LayoutValidator.MAX_COLUMNS)) {
					showDesignerNotice(getMsgOrFallback("TabEditorInvalidRange",
							"{0} must be between 1 and {1}.",
							Msg.getElement(Env.getCtx(), MField.COLUMNNAME_ColumnSpan), LayoutValidator.MAX_COLUMNS));
					intSpan.setValue(selectedNode.getColSpan());
					return;
				}
				selectedNode.setColSpan(val);
				syncFromModel();
			});
			row1.appendChild(intSpan);

			row1.appendChild(new Label(Msg.getElement(Env.getCtx(), MField.COLUMNNAME_RowSpan) + ":"));
			Intbox intRowSpan = new Intbox();
			intRowSpan.setWidth("50px");
			intRowSpan.setValue(selectedNode.getRowSpan());
			intRowSpan.addEventListener(Events.ON_CHANGE, e -> {
				if (!checkDraftUnlocked()) {
					rebuildNodePropertiesBar();
					return;
				}
				Integer val = intRowSpan.getValue();
				if (val != null && (val < 1 || val > LayoutValidator.MAX_COLUMNS)) {
					showDesignerNotice(getMsgOrFallback("TabEditorInvalidRange",
							"{0} must be between 1 and {1}.",
							Msg.getElement(Env.getCtx(), MField.COLUMNNAME_RowSpan), LayoutValidator.MAX_COLUMNS));
					intRowSpan.setValue(selectedNode.getRowSpan());
					return;
				}
				selectedNode.setRowSpan(val);
				syncFromModel();
			});
			row1.appendChild(intRowSpan);
		}

		// LabelPlacement (not used by spacer or divider)
		boolean supportsLabelPlacement = !LayoutNode.TYPE_SPACER.equals(type)
				&& !LayoutNode.TYPE_DIVIDER.equals(type);
		if (supportsLabelPlacement) {
			row1.appendChild(new Label(Msg.getElement(Env.getCtx(), "AD_Label_ID") + ":"));
			Combobox lpCombo = new Combobox();
			lpCombo.setReadonly(true);
			lpCombo.setWidth("85px");
			addComboOption(lpCombo, "(" + Msg.getMsg(Env.getCtx(), "default") + ")", "");
			addComboOption(lpCombo, Msg.getMsg(Env.getCtx(), "Left"), LayoutConfig.LABEL_LEFT);
			addComboOption(lpCombo, getMsgOrFallback("TabEditorPropLabelAbove", "Above"), LayoutConfig.LABEL_ABOVE);
			addComboOption(lpCombo, getMsgOrFallback("TabEditorPropLabelNone", "None"), LayoutConfig.LABEL_NONE);
			selectComboByValue(lpCombo, selectedNode.getLabelPlacement());
			lpCombo.addEventListener(Events.ON_CHANGE, e -> {
				if (!checkDraftUnlocked()) {
					rebuildNodePropertiesBar();
					return;
				}
				String val = lpCombo.getSelectedItem() != null ? (String) lpCombo.getSelectedItem().getValue() : null;
				selectedNode.setLabelPlacement(Util.isEmpty(val) ? null : val);
				syncFromModel();
			});
			row1.appendChild(lpCombo);
		}

		// FieldGroup name (for fieldGroup node)
		if (LayoutNode.TYPE_FIELD_GROUP.equals(type)) {
			row1.appendChild(new Label(Msg.getElement(Env.getCtx(), "R_Group_ID") + ":"));
			Textbox txtFg = new Textbox(selectedNode.getFieldGroup() != null ? selectedNode.getFieldGroup() : "");
			txtFg.setWidth("120px");
			txtFg.addEventListener(Events.ON_CHANGE, e -> {
				if (!checkDraftUnlocked()) {
					rebuildNodePropertiesBar();
					return;
				}
				String newGroup = Util.isEmpty(txtFg.getValue(), true) ? null : txtFg.getValue().trim();
				if (newGroup == null) {
					showDesignerNotice(getMsgOrFallback("TabEditorGroupRequired",
							"Group name is required for fieldGroup nodes."));
					txtFg.setValue(selectedNode.getFieldGroup() != null ? selectedNode.getFieldGroup() : "");
					return;
				}
				selectedNode.setFieldGroup(newGroup);
				selectedNode.setFieldGroupUU(resolveUniqueFieldGroupUU(newGroup));
				syncFromModel();
			});
			row1.appendChild(txtFg);
		}

		// Collapsed checkbox
		if (LayoutNode.TYPE_SECTION.equals(type)
				&& LayoutNode.VARIANT_COLLAPSIBLE.equals(variant)) {
			Checkbox chkCollapsed = new Checkbox();
			chkCollapsed.setLabel(Msg.getMsg(Env.getCtx(), "DefaultCollapsed"));
			chkCollapsed.setChecked(Boolean.TRUE.equals(selectedNode.getCollapsed()));
			chkCollapsed.addEventListener(Events.ON_CHECK, e -> {
				if (!checkDraftUnlocked()) {
					rebuildNodePropertiesBar();
					return;
				}
				selectedNode.setCollapsed(chkCollapsed.isChecked());
				syncFromModel();
			});
			row1.appendChild(chkCollapsed);
		}

		if (row1.getChildren().isEmpty()) {
			Label info = new Label(type != null ? type : "");
			info.setStyle("color: #666; font-size: smaller;");
			row1.appendChild(info);
		}

		nodePropsBar.appendChild(row1);
	}

	private void onAddContainer() {
		if (!checkDraftUnlocked())
			return;
		if (config == null) {
			config = new LayoutConfig();
			config.setItems(new ArrayList<>());
		}
		if (config.getItems() == null) {
			config.setItems(new ArrayList<>());
		}
		String spec = addTypeCombo.getSelectedItem() != null
				? (String) addTypeCombo.getSelectedItem().getValue() : "section:card";

		int defaultCols = config.getColumns() != null && config.getColumns() > 0 ? config.getColumns() : 12;
		int parentCols = (selectedNode != null && isContainerNode(selectedNode)
				&& selectedNode.getColumns() != null && selectedNode.getColumns() > 0)
				? selectedNode.getColumns() : defaultCols;

		LayoutNode newNode = new LayoutNode();
		if (spec.startsWith("section:")) {
			String variant = spec.substring("section:".length());
			newNode.setType(LayoutNode.TYPE_SECTION);
			newNode.setVariant(variant);
			if (!LayoutNode.VARIANT_PLAIN.equals(variant) && !LayoutNode.VARIANT_ACCORDION.equals(variant)) {
				newNode.setTitle("New " + variant);
			}
			newNode.setColSpan(parentCols);
			if (!LayoutNode.VARIANT_ACCORDION.equals(variant)) {
				newNode.setColumns(parentCols);
			}
			newNode.setItems(new ArrayList<>());
		} else {
			newNode.setType(spec);
			if (LayoutNode.TYPE_GRID.equals(spec)) {
				newNode.setColSpan(parentCols);
				newNode.setColumns(parentCols);
				newNode.setItems(new ArrayList<>());
			} else if (LayoutNode.TYPE_TABS.equals(spec)) {
				newNode.setColSpan(parentCols);
				LayoutNode tab1 = new LayoutNode(LayoutNode.TYPE_TAB);
				tab1.setTitle("Tab 1");
				tab1.setItems(new ArrayList<>());
				newNode.addItem(tab1);
			} else if (LayoutNode.TYPE_TAB.equals(spec)) {
				newNode.setTitle("New Tab");
				newNode.setItems(new ArrayList<>());
			} else if (LayoutNode.TYPE_FIELD_GROUP.equals(spec)) {
				newNode.setFieldGroup("GroupName");
			} else if (LayoutNode.TYPE_REMAINING.equals(spec)) {
				newNode.setTitle("@AdditionalFields@");
				newNode.setColSpan(parentCols);
			}
		}

		if (LayoutNode.TYPE_TAB.equals(newNode.getType())
				&& selectedNode != null && LayoutNode.TYPE_TAB.equals(selectedNode.getType())
				&& selectedParentList != null) {
			selectedParentList.add(newNode);
		} else if (selectedNode != null && isContainerNode(selectedNode)) {
			if (!canAcceptChild(selectedNode, newNode)) {
				showDesignerNotice(LayoutNode.TYPE_TABS.equals(selectedNode.getType())
						? getMsgOrFallback("TabEditorTabsOnlyTabPage", "Tabs Container only accepts Tab Page children.")
						: getMsgOrFallback("TabEditorContainerCannotAccept",
								"Selected container cannot accept {0} children.", newNode.getType()));
				return;
			}
			if (isAccordionSection(selectedNode)) {
				newNode.setColSpan(null);
				newNode.setRowSpan(null);
			}
			selectedNode.addItem(newNode);
			selectedParentNode = selectedNode;
			selectedParentList = selectedNode.getItems();
		} else {
			if (!canAcceptChild(null, newNode)) {
				showDesignerNotice(getMsgOrFallback("TabEditorSelectTabsForTabPage",
						"Select a Tabs Container to add a Tab Page."));
				return;
			}
			config.addItem(newNode);
			selectedParentNode = null;
			selectedParentList = config.getItems();
		}
		selectedNode = newNode;
		syncFromModel();
	}

	private void handleDropOnContainer(DropEvent event, LayoutNode targetContainer) {
		if (!checkDraftUnlocked())
			return;
		if (!(event.getDragged() instanceof ListItem item))
			return;
		Object val = item.getValue();
		if (!(val instanceof Integer fieldId) || fieldId <= 0)
			return;
		if (targetContainer != null && !isFieldDropTarget(targetContainer))
			return;
		MField field = fieldLookup.apply(fieldId);
		if (field == null)
			return;
		if (!field.isDisplayed()) {
			showDesignerNotice(getMsgOrFallback("TabEditorFieldNotDisplayed",
					"Field {0} is not displayed. Enable Displayed in Field Properties first.", field.getName()));
			return;
		}

		if (config == null) {
			config = new LayoutConfig();
			config.setItems(new ArrayList<>());
		}

		String colName = MColumn.getColumnName(Env.getCtx(), field.getAD_Column_ID());
		if (containsFieldColumn(config.getItems(), colName)) {
			showDesignerNotice(getMsgOrFallback("TabEditorFieldAlreadyPlaced",
					"Field {0} is already placed in this layout.", colName));
			return;
		}
		int colSpan = field.getColumnSpan() > 0 ? Math.min(field.getColumnSpan(), LayoutValidator.MAX_COLUMNS) : 3;
		LayoutNode fieldNode = LayoutNode.field(colName, colSpan);
		if (field.getRowSpan() > 1) {
			fieldNode.setRowSpan(Math.min(field.getRowSpan(), LayoutValidator.MAX_COLUMNS));
		}

		if (targetContainer != null) {
			targetContainer.addItem(fieldNode);
			selectedParentNode = targetContainer;
			selectedParentList = targetContainer.getItems();
		} else {
			config.addItem(fieldNode);
			selectedParentNode = null;
			selectedParentList = config.getItems();
		}
		selectedNode = fieldNode;
		syncFromModel();
	}

	private boolean checkDraftUnlocked() {
		if (hasUnappliedDraft()) {
			hasUnappliedJsonDraft = true;
			showDesignerNotice(getMsgOrFallback("TabEditorApplyOrResetDraft",
					"Apply or reset edited JSON in JSON & Preview before making visual edits."));
			return false;
		}
		return true;
	}

	private void showDesignerNotice(String message) {
		if (visualNoticeLabel != null) {
			visualNoticeLabel.setStyle("display: block; padding: 0.25rem 0.4rem; color: #c53030; font-weight: 600;");
			visualNoticeLabel.setValue(message);
			visualNoticeLabel.setVisible(true);
		}
		if (validationLabel != null) {
			validationLabel.setValue(message);
			validationLabel.setStyle("margin-left: 0.5rem; color: #c53030; font-weight: 600;");
		}
	}

	private void showDesignerWarning(String message) {
		if (visualNoticeLabel != null) {
			visualNoticeLabel.setStyle("display: block; padding: 0.25rem 0.4rem; color: #b7791f; font-weight: 600;");
			visualNoticeLabel.setValue(message);
			visualNoticeLabel.setVisible(true);
		}
	}

	private void clearVisualNotice() {
		if (visualNoticeLabel != null) {
			visualNoticeLabel.setValue("");
			visualNoticeLabel.setVisible(false);
		}
	}

	private void moveSelected(int delta) {
		if (!checkDraftUnlocked())
			return;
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
		if (!checkDraftUnlocked())
			return;
		if (selectedNode == null || selectedParentList == null)
			return;
		selectedParentList.remove(selectedNode);
		selectedNode = null;
		selectedParentNode = null;
		selectedParentList = null;
		syncFromModel();
	}

	private boolean isAccordionSection(LayoutNode node) {
		return node != null
				&& LayoutNode.TYPE_SECTION.equals(node.getType())
				&& LayoutNode.VARIANT_ACCORDION.equals(node.getVariant());
	}

	private boolean isContainerNode(LayoutNode node) {
		if (node == null || node.getType() == null)
			return false;
		return LayoutNode.TYPE_GRID.equals(node.getType())
				|| LayoutNode.TYPE_SECTION.equals(node.getType())
				|| LayoutNode.TYPE_TABS.equals(node.getType())
				|| LayoutNode.TYPE_TAB.equals(node.getType());
	}

	private boolean isFieldDropTarget(LayoutNode node) {
		if (node == null || node.getType() == null)
			return false;
		if (LayoutNode.TYPE_GRID.equals(node.getType()) || LayoutNode.TYPE_TAB.equals(node.getType()))
			return true;
		return LayoutNode.TYPE_SECTION.equals(node.getType())
				&& !LayoutNode.VARIANT_ACCORDION.equals(node.getVariant());
	}

	private boolean canAcceptChild(LayoutNode parent, LayoutNode child) {
		if (child == null || Util.isEmpty(child.getType()))
			return false;
		String childType = child.getType();
		if (parent == null) {
			return !LayoutNode.TYPE_TAB.equals(childType);
		}
		if (LayoutNode.TYPE_TABS.equals(parent.getType())) {
			return LayoutNode.TYPE_TAB.equals(childType);
		}
		if (LayoutNode.TYPE_SECTION.equals(parent.getType())
				&& LayoutNode.VARIANT_ACCORDION.equals(parent.getVariant())) {
			return LayoutNode.TYPE_SECTION.equals(childType)
					&& !LayoutNode.VARIANT_ACCORDION.equals(child.getVariant());
		}
		return isFieldDropTarget(parent) && !LayoutNode.TYPE_TAB.equals(childType);
	}

	private void syncFromModel() {
		String json = config != null ? config.toJson() : "";
		jsonEditor.setValue(json);
		LayoutValidator.ValidationResult result = LayoutValidator.validate(json);
		updateValidationStatus(result);
		rebuildVisualCanvas();
		if (result.isValid()) {
			lastSyncedJson = json;
			lastAcceptedJson = json;
			hasUnappliedJsonDraft = false;
			lastValidConfig = result.getConfig();
			refreshPreview();
			if (onConfigChanged != null) {
				onConfigChanged.accept(json);
			}
		} else {
			hasUnappliedJsonDraft = true;
			showDesignerNotice(result.getErrorMessage());
		}
	}

	private String resolveUniqueFieldGroupUU(String groupName) {
		if (Util.isEmpty(groupName, true) || gridFields == null)
			return null;
		Set<String> matchedUUs = new HashSet<>();
		for (GridField f : gridFields) {
			if (f != null && groupName.equalsIgnoreCase(f.getFieldGroup()) && !Util.isEmpty(f.getFieldGroupUU())) {
				matchedUUs.add(f.getFieldGroupUU());
			}
		}
		return matchedUUs.size() == 1 ? matchedUUs.iterator().next() : null;
	}

	private boolean containsFieldColumn(List<LayoutNode> nodes, String columnName) {
		if (nodes == null || Util.isEmpty(columnName, true))
			return false;
		String target = columnName.trim();
		for (LayoutNode node : nodes) {
			if (node == null)
				continue;
			if (LayoutNode.TYPE_FIELD.equals(node.getType())
					&& node.getColumnName() != null
					&& target.equalsIgnoreCase(node.getColumnName().trim())) {
				return true;
			}
			if (containsFieldColumn(node.getItems(), target)) {
				return true;
			}
		}
		return false;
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

		Button btnApply = new Button(getMsgOrFallback("TabEditorApplyValidate", "Apply & Validate"));
		btnApply.addEventListener(Events.ON_CLICK, e -> applyJsonFromEditor(false));

		Button btnFormat = new Button(getMsgOrFallback("TabEditorFormatJson", "Format JSON"));
		btnFormat.addEventListener(Events.ON_CLICK, e -> applyJsonFromEditor(true));

		Button btnResetDraft = new Button(Msg.getMsg(Env.getCtx(), "Reset"));
		btnResetDraft.addEventListener(Events.ON_CLICK, e -> resetJsonDraft());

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
		jsonActions.appendChild(btnResetDraft);
		jsonActions.appendChild(btnDesktop);
		jsonActions.appendChild(btnTablet);
		jsonActions.appendChild(btnMobile);
		jsonActions.appendChild(validationLabel);
		jsonPreviewPane.appendChild(jsonActions);

		jsonEditor = new JsonCodeEditor();
		ZKUpdateUtil.setWidth(jsonEditor, "100%");
		ZKUpdateUtil.setHeight(jsonEditor, "260px");
		jsonEditor.setJsonSchema(LayoutConfig.getJsonSchema(gridFields));
		jsonEditor.addEventListener(Events.ON_CHANGE, e -> onJsonDraftChanged());
		jsonPreviewPane.appendChild(jsonEditor);

		previewLegacyGridNotice = new Label("");
		previewLegacyGridNotice.setVisible(false);
		previewLegacyGridNotice.setStyle("display: block; padding: 0.35rem 0.5rem; margin-top: 0.4rem; background: #fffbeb; border: 1px solid #f6e05e; color: #975a16; font-weight: 600;");
		jsonPreviewPane.appendChild(previewLegacyGridNotice);

		previewFrame = new Div();
		previewFrame.setSclass("tab-editor-preview-frame");
		previewFrame.setWidth(previewWidth);
		previewFrame.setStyle("min-height: 260px; margin-top: 0.5rem;");
		jsonPreviewPane.appendChild(previewFrame);
	}

	private void setPreviewWidth(String width) {
		this.previewWidth = width;
		previewFrame.setWidth(width);
		refreshPreview();
	}

	private static int parsePreviewWidthPx(String width) {
		if (Util.isEmpty(width, true))
			return ClientInfo.LARGE_WIDTH;
		String digits = width.trim().replaceAll("[^0-9]", "");
		if (digits.isEmpty())
			return ClientInfo.LARGE_WIDTH;
		try {
			return Integer.parseInt(digits);
		} catch (NumberFormatException e) {
			return ClientInfo.LARGE_WIDTH;
		}
	}

	private void applyJsonFromEditor(boolean reformat) {
		String raw = jsonEditor.getValue();
		LayoutValidator.ValidationResult result = LayoutValidator.validate(raw);
		updateValidationStatus(result);
		if (result.isValid()) {
			selectedNode = null;
			selectedParentNode = null;
			selectedParentList = null;
			config = result.getConfig();
			String out = (reformat && config != null) ? config.toJson() : (raw != null ? raw : "");
			lastValidConfig = Util.isEmpty(out, true) ? null : LayoutConfig.fromJson(out);
			if (reformat && config != null) {
				jsonEditor.setValue(out);
			}
			lastSyncedJson = out;
			lastAcceptedJson = out;
			hasUnappliedJsonDraft = false;
			rebuildVisualCanvas();
			refreshPreview();
			if (onConfigChanged != null) {
				onConfigChanged.accept(out);
			}
		} else {
			hasUnappliedJsonDraft = true;
		}
	}

	private void onJsonDraftChanged() {
		String raw = jsonEditor.getValue() != null ? jsonEditor.getValue() : "";
		LayoutValidator.ValidationResult result = LayoutValidator.validate(raw);
		hasUnappliedJsonDraft = !result.isValid() || !Objects.equals(raw, lastSyncedJson);
		updateValidationStatus(result);
	}

	private void resetJsonDraft() {
		String restored = lastAcceptedJson != null ? lastAcceptedJson : "";
		jsonEditor.setValue(restored);
		lastSyncedJson = restored;
		hasUnappliedJsonDraft = false;
		selectedNode = null;
		selectedParentNode = null;
		selectedParentList = null;
		LayoutValidator.ValidationResult result = LayoutValidator.validate(restored);
		if (result.isValid()) {
			config = result.getConfig();
			lastValidConfig = Util.isEmpty(restored, true) ? null : LayoutConfig.fromJson(restored);
		}
		updateValidationStatus(result);
		rebuildVisualCanvas();
		refreshPreview();
		if (onDraftReset != null) {
			onDraftReset.run();
		}
	}

	private void updateValidationStatus(LayoutValidator.ValidationResult result) {
		if (result == null || Util.isEmpty(jsonEditor.getValue(), true)) {
			validationLabel.setValue(getMsgOrFallback("TabEditorRelationalCssGridStatus", "Relational CSS Grid (no JSON)"));
			validationLabel.setStyle("margin-left: 0.5rem; color: #4a5568;");
			clearVisualNotice();
		} else if (result.isValid()) {
			String validText = getMsgOrFallback("TabEditorValidJson", "Valid JSON");
			String warning = buildLayoutWarnings(result.getConfig());
			if (warning != null) {
				validationLabel.setValue(validText + " — " + warning);
				validationLabel.setStyle("margin-left: 0.5rem; color: #b7791f; font-weight: 600;");
				showDesignerWarning(warning);
			} else {
				validationLabel.setValue(validText);
				validationLabel.setStyle("margin-left: 0.5rem; color: #2f855a; font-weight: 600;");
				clearVisualNotice();
			}
		} else {
			validationLabel.setValue(result.getErrorMessage());
			validationLabel.setStyle("margin-left: 0.5rem; color: #c53030; font-weight: 600;");
		}
	}

	private String buildLayoutWarnings(LayoutConfig layoutConfig) {
		if (layoutConfig == null || gridFields == null
				|| layoutConfig.getItems() == null || layoutConfig.getItems().isEmpty()) {
			return null;
		}
		List<String> warnings = new ArrayList<>();
		String hiddenWarning = buildHiddenMandatoryWarning(layoutConfig);
		if (hiddenWarning != null) {
			warnings.add(hiddenWarning);
		}
		String conditionalWarning = buildConditionalSectionMandatoryWarning(layoutConfig);
		if (conditionalWarning != null) {
			warnings.add(conditionalWarning);
		}
		return warnings.isEmpty() ? null : String.join(" | ", warnings);
	}

	private String buildHiddenMandatoryWarning(LayoutConfig layoutConfig) {
		if (!LayoutConfig.UNREFERENCED_HIDE.equalsIgnoreCase(layoutConfig.getUnreferencedFields())) {
			return null;
		}
		if (hasRemainingNode(layoutConfig.getItems())) {
			return null;
		}
		Set<String> placed = new HashSet<>();
		collectPlacedColumns(layoutConfig.getItems(), placed);

		List<String> omitted = new ArrayList<>();
		for (GridField field : gridFields) {
			if (!isMandatoryWithoutDefault(field)) {
				continue;
			}
			String colName = field.getColumnName();
			if (Util.isEmpty(colName, true) || placed.contains(colName.toLowerCase(Locale.ROOT))) {
				continue;
			}
			omitted.add(colName);
		}
		if (omitted.isEmpty()) {
			return null;
		}
		return getMsgOrFallback("TabEditorHideOmitsMandatoryWarning",
				"Warning: unreferencedFields=\"hide\" omits mandatory field(s) without default: {0}",
				formatColumnSummary(omitted));
	}

	private String buildConditionalSectionMandatoryWarning(LayoutConfig layoutConfig) {
		Set<String> explicitCols = new HashSet<>();
		CssGridTabpanelLayout.collectExplicitFieldColumns(layoutConfig.getItems(), explicitCols);
		Set<String> claimedByGroup = new HashSet<>();
		Map<String, List<String>> conditionalColLogics = new HashMap<>();
		boolean[] seenFirstRemaining = new boolean[] { false };
		List<String> firstRemainingLogics = new ArrayList<>();
		collectConditionalColumns(layoutConfig.getItems(), Collections.emptyList(), explicitCols, claimedByGroup,
				conditionalColLogics, seenFirstRemaining, firstRemainingLogics);

		if (!firstRemainingLogics.isEmpty()) {
			Set<String> allPlaced = new HashSet<>();
			collectPlacedColumns(layoutConfig.getItems(), allPlaced);
			for (GridField field : gridFields) {
				if (field != null && field.isDisplayed() && !Util.isEmpty(field.getColumnName(), true)) {
					String key = field.getColumnName().trim().toLowerCase(Locale.ROOT);
					if (!allPlaced.contains(key)) {
						conditionalColLogics.put(key, firstRemainingLogics);
					}
				}
			}
		}
		if (conditionalColLogics.isEmpty()) {
			return null;
		}

		List<String> risky = new ArrayList<>();
		for (GridField field : gridFields) {
			if (!isMandatoryWithoutDefault(field)) {
				continue;
			}
			String colName = field.getColumnName();
			if (Util.isEmpty(colName, true)) {
				continue;
			}
			List<String> sectionLogics = conditionalColLogics.get(colName.trim().toLowerCase(Locale.ROOT));
			if (sectionLogics == null || sectionLogics.isEmpty()) {
				continue;
			}
			if (isFieldLogicGuaranteedBySection(field.getVO().DisplayLogic, sectionLogics)) {
				continue;
			}
			risky.add(colName);
		}
		if (risky.isEmpty()) {
			return null;
		}
		return getMsgOrFallback("TabEditorDisplayLogicMandatoryWarning",
				"Warning: section displayLogic may hide mandatory field(s) without default: {0}",
				formatColumnSummary(risky));
	}

	private boolean isFieldLogicGuaranteedBySection(String fieldDisplayLogic, List<String> sectionLogics) {
		if (Util.isEmpty(fieldDisplayLogic, true) || sectionLogics == null || sectionLogics.size() != 1) {
			return false;
		}
		return fieldDisplayLogic.trim().equals(sectionLogics.get(0).trim());
	}

	private boolean isMandatoryWithoutDefault(GridField field) {
		if (field == null || !field.isDisplayed() || field.isHeading()
				|| field.getDisplayType() == DisplayType.Button || field.getVO() == null) {
			return false;
		}
		boolean isMandatory = originalMandatoryLookup != null
				? originalMandatoryLookup.test(field.getAD_Field_ID())
				: field.getVO().IsMandatory;
		boolean isReadOnly = originalReadOnlyLookup != null
				? originalReadOnlyLookup.test(field.getAD_Field_ID())
				: field.getVO().IsReadOnly;
		return isMandatory
				&& Util.isEmpty(field.getVO().DefaultValue, true)
				&& !field.isKey() && !field.isParentColumn() && !isReadOnly;
	}

	private String formatColumnSummary(List<String> columns) {
		int maxShown = 5;
		StringBuilder fieldsSummary = new StringBuilder();
		for (int i = 0; i < Math.min(columns.size(), maxShown); i++) {
			if (i > 0) {
				fieldsSummary.append(", ");
			}
			fieldsSummary.append(columns.get(i));
		}
		if (columns.size() > maxShown) {
			fieldsSummary.append(" (+").append(columns.size() - maxShown).append(" ")
					.append(Msg.getMsg(Env.getCtx(), "more")).append(")");
		}
		return fieldsSummary.toString();
	}

	private void collectConditionalColumns(List<LayoutNode> nodes, List<String> activeLogics,
			Set<String> explicitCols, Set<String> claimedByGroup,
			Map<String, List<String>> conditionalColLogics,
			boolean[] seenFirstRemaining, List<String> firstRemainingLogics) {
		if (nodes == null) {
			return;
		}
		for (LayoutNode node : nodes) {
			if (node == null) {
				continue;
			}
			List<String> nodeLogics = activeLogics;
			if (!Util.isEmpty(node.getDisplayLogic(), true)) {
				String expr = node.getDisplayLogic().trim();
				if (!activeLogics.contains(expr)) {
					nodeLogics = new ArrayList<>(activeLogics.size() + 1);
					nodeLogics.addAll(activeLogics);
					nodeLogics.add(expr);
				}
			}
			boolean conditional = !nodeLogics.isEmpty();
			if (LayoutNode.TYPE_REMAINING.equals(node.getType())) {
				if (!seenFirstRemaining[0]) {
					seenFirstRemaining[0] = true;
					firstRemainingLogics.addAll(nodeLogics);
				}
			} else if (LayoutNode.TYPE_FIELD_GROUP.equals(node.getType())) {
				for (GridField f : CssGridTabpanelLayout.findFieldsForGroup(
						gridFields, node.getFieldGroupUU(), node.getFieldGroup(), claimedByGroup, explicitCols)) {
					String colKey = f.getColumnName().trim().toLowerCase(Locale.ROOT);
					if (claimedByGroup.add(colKey) && conditional) {
						conditionalColLogics.put(colKey, nodeLogics);
					}
				}
			} else if (conditional && LayoutNode.TYPE_FIELD.equals(node.getType()) && !Util.isEmpty(node.getColumnName(), true)) {
				conditionalColLogics.put(node.getColumnName().trim().toLowerCase(Locale.ROOT), nodeLogics);
			}
			collectConditionalColumns(node.getItems(), nodeLogics, explicitCols, claimedByGroup,
					conditionalColLogics, seenFirstRemaining, firstRemainingLogics);
		}
	}

	static String getMsgOrFallback(String key, String fallback) {
		return Msg.hasMsg(Env.getCtx(), key) ? Msg.getMsg(Env.getCtx(), key) : fallback;
	}

	static String getMsgOrFallback(String key, String fallbackPattern, Object... args) {
		return Msg.hasMsg(Env.getCtx(), key)
				? Msg.getMsg(Env.getCtx(), key, args)
				: MessageFormat.format(fallbackPattern, args);
	}

	private boolean hasRemainingNode(List<LayoutNode> nodes) {
		if (nodes == null) {
			return false;
		}
		for (LayoutNode node : nodes) {
			if (node == null) {
				continue;
			}
			if (LayoutNode.TYPE_REMAINING.equals(node.getType())) {
				return true;
			}
			if (hasRemainingNode(node.getItems())) {
				return true;
			}
		}
		return false;
	}

	private void collectPlacedColumns(List<LayoutNode> nodes, Set<String> placed) {
		if (nodes == null) {
			return;
		}
		for (LayoutNode node : nodes) {
			if (node == null) {
				continue;
			}
			if (LayoutNode.TYPE_FIELD.equals(node.getType()) && !Util.isEmpty(node.getColumnName(), true)) {
				placed.add(node.getColumnName().trim().toLowerCase(Locale.ROOT));
			} else if (LayoutNode.TYPE_FIELD_GROUP.equals(node.getType())) {
				for (GridField f : CssGridTabpanelLayout.findFieldsForGroup(
						gridFields, node.getFieldGroupUU(), node.getFieldGroup(), placed, null)) {
					placed.add(f.getColumnName().trim().toLowerCase(Locale.ROOT));
				}
			}
			collectPlacedColumns(node.getItems(), placed);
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
		private final int previewWidthPx;
		private final List<WEditor> editors = new ArrayList<>();
		private final List<Component> editorComps = new ArrayList<>();

		PreviewLayoutContext(List<GridField> fields, int previewWidthPx) {
			this.fields = fields;
			this.previewWidthPx = previewWidthPx;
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
			int maxCol = GridTab.computeNumColumns(fields);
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
			return ADTabpanel.isLabelAboveInput(isMobile(), previewWidthPx < ClientInfo.EXTRA_SMALL_WIDTH);
		}

		@Override
		public boolean isMobile() {
			return previewWidthPx < ClientInfo.MEDIUM_WIDTH;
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

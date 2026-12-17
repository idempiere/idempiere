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

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;

import org.adempiere.webui.AdempiereWebUI;
import org.adempiere.webui.LayoutUtils;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.Tab;
import org.adempiere.webui.component.Tabbox;
import org.adempiere.webui.component.Tabpanel;
import org.adempiere.webui.editor.WEditor;
import org.adempiere.webui.editor.WImageEditor;
import org.compiere.model.GridField;
import org.compiere.model.GridTab;
import org.idempiere.ui.zk.json.layout.LayoutBreakpoint;
import org.idempiere.ui.zk.json.layout.LayoutConfig;
import org.idempiere.ui.zk.json.layout.LayoutNode;
import org.idempiere.ui.zk.json.layout.LayoutValidator;
import org.compiere.model.X_AD_FieldGroup;
import org.compiere.util.CLogger;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.Evaluatee;
import org.compiere.util.Evaluator;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.HtmlBasedComponent;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.event.OpenEvent;
import org.zkoss.zul.Caption;
import org.zkoss.zul.Div;
import org.zkoss.zul.Groupbox;
import org.zkoss.zul.Separator;
import org.zkoss.zul.Style;
import org.zkoss.zul.Tabpanels;
import org.zkoss.zul.Tabs;

/**
 * Responsive CSS Grid / Subgrid + Container Query form layout engine for {@link ADTabpanel}.
 * Supports two modes:
 * <ul>
 *   <li><b>Relational Hybrid Mode</b> (when {@code LayoutConfig} JSON is empty): honors AD_Field
 *   {@code XPosition}, {@code ColumnSpan}, {@code RowSpan}, {@code LabelPlacement}, and
 *   {@code AD_FieldGroup} types ({@code Label}, {@code Collapse}, {@code Card}, {@code Accordion},
 *   and in-flow {@code Tab} groups) while adapting smoothly via CSS {@code @container} queries.</li>
 *   <li><b>Structured JSON Mode</b> (when {@code LayoutConfig} JSON is defined): renders nested
 *   containers ({@code grid}, {@code section}, {@code tabs}/{@code tab}, {@code field},
 *   {@code fieldGroup}, {@code remaining}, {@code spacer}, {@code divider}) with safe fallback
 *   for unreferenced fields.</li>
 * </ul>
 */
public class CssGridTabpanelLayout implements IADTabpanelLayout {

	private static final CLogger log = CLogger.getCLogger(CssGridTabpanelLayout.class);
	private static final AtomicLong BREAKPOINT_SCOPE_SEQ = new AtomicLong();
	private static final String ATTR_LAYOUT_STATE_KEY = "adtab.layoutStateKey";

	private Div root;
	private LayoutConfig overrideConfig;
	private List<FieldBinding> fieldBindings = new ArrayList<>();
	private List<HeadingBinding> headingBindings = new ArrayList<>();
	private List<RowTracker> rowTrackers = new ArrayList<>();
	private List<Object> visibilityTargets = new ArrayList<>();
	private List<Groupbox> collapsibleGroupboxes = new ArrayList<>();
	private Map<Groupbox, List<Groupbox>> exclusiveAccordionSiblings = new HashMap<>();
	private Set<String> displayLogicDependencies = new HashSet<>();
	private List<WEditor> focusOrderEditors = Collections.emptyList();
	private boolean lastLabelAbove;
	private boolean rootLabelPlacementExplicit;
	private boolean layoutDirty;

	/**
	 * Default constructor
	 */
	public CssGridTabpanelLayout() {
	}

	/**
	 * Constructor with an explicit {@link LayoutConfig} override (used for live previews in WTabEditor).
	 * @param overrideConfig optional config override
	 */
	public CssGridTabpanelLayout(LayoutConfig overrideConfig) {
		this.overrideConfig = overrideConfig;
	}

	/**
	 * Set an explicit {@link LayoutConfig} override (used for live previews).
	 * @param overrideConfig layout config override
	 */
	public void setOverrideConfig(LayoutConfig overrideConfig) {
		this.overrideConfig = overrideConfig;
	}

	@Override
	public void init(ADTabpanelLayoutContext context) {
		root = new Div();
		root.setSclass("adwindow-form adwindow-form-cssgrid");
		root.setClientAttribute(AdempiereWebUI.WIDGET_INSTANCE_NAME, "form");
	}

	@Override
	public void attachTo(Component container) {
		container.appendChild(root);
	}

	@Override
	public HtmlBasedComponent getRootComponent() {
		return root;
	}

	@Override
	public void setVisible(boolean visible) {
		if (root != null) {
			root.setVisible(visible);
		}
	}

	@Override
	public boolean isVisible() {
		return root != null && root.isVisible();
	}

	@Override
	public void clearLayout() {
		layoutDirty = true;
		if (root != null) {
			root.getChildren().clear();
			root.setSclass("adwindow-form adwindow-form-cssgrid");
			root.setStyle("");
		}
		fieldBindings.clear();
		headingBindings.clear();
		rowTrackers.clear();
		visibilityTargets.clear();
		collapsibleGroupboxes.clear();
		exclusiveAccordionSiblings.clear();
		displayLogicDependencies.clear();
		focusOrderEditors = Collections.emptyList();
	}

	@Override
	public void buildLayout(ADTabpanelLayoutContext context, boolean update) {
		if (root == null) {
			init(context);
		}
		RebuildUiState previousUiState = update ? captureUiState() : null;
		clearLayout();

		GridTab gridTab = context.getGridTab();
		GridField[] fields = context.getFields();

		// First handle toolbar-only buttons and collect displayed form fields
		List<GridField> displayedFields = new ArrayList<>();
		for (GridField field : fields) {
			if (!field.isDisplayed())
				continue;
			if (field.isToolbarButton()) {
				if (context.handleToolbarButton(field, update))
					continue;
			}
			displayedFields.add(field);
		}

		// Resolve JSON config (override or from GridTab)
		LayoutConfig jsonConfig = overrideConfig;
		if (jsonConfig == null && gridTab != null && !Util.isEmpty(gridTab.getLayoutConfig(), true)) {
			LayoutValidator.ValidationResult result = LayoutValidator.validate(gridTab.getLayoutConfig());
			if (result.isValid()) {
				jsonConfig = result.getConfig();
			} else {
				log.log(Level.WARNING, "Invalid LayoutConfig on AD_Tab_ID=" + gridTab.getAD_Tab_ID()
						+ " (" + result.getErrorMessage() + "); falling back to relational CSS Grid mode");
			}
		}

		boolean useRelationalOnMobile = context.isMobile()
				&& jsonConfig != null
				&& LayoutConfig.MOBILE_MODE_RELATIONAL.equals(jsonConfig.getMobileMode());
		if (!useRelationalOnMobile && jsonConfig != null && jsonConfig.getItems() != null && !jsonConfig.getItems().isEmpty()) {
			buildJsonLayout(context, displayedFields, jsonConfig, update, previousUiState);
		} else {
			buildRelationalLayout(context, displayedFields, useRelationalOnMobile ? null : jsonConfig, update, previousUiState);
		}
		this.focusOrderEditors = collectFocusOrderEditors();
		this.lastLabelAbove = context.isLabelAboveInput();
		this.rootLabelPlacementExplicit = jsonConfig != null && !Util.isEmpty(jsonConfig.getLabelPlacement());
		this.layoutDirty = false;
	}

	@Override
	public List<WEditor> getFocusOrderEditors(List<WEditor> defaultEditors) {
		return !focusOrderEditors.isEmpty() ? focusOrderEditors : defaultEditors;
	}

	private List<WEditor> collectFocusOrderEditors() {
		if (root == null || fieldBindings.isEmpty()) {
			return Collections.emptyList();
		}
		Map<Component, WEditor> editorByWrapper = new IdentityHashMap<>(fieldBindings.size() * 2);
		for (FieldBinding fb : fieldBindings) {
			if (fb.wrapper != null && fb.editor != null) {
				editorByWrapper.put(fb.wrapper, fb.editor);
			}
		}
		List<WEditor> ordered = new ArrayList<>(fieldBindings.size());
		collectEditorsInDomOrder(root, editorByWrapper, ordered);
		return ordered;
	}

	private void collectEditorsInDomOrder(Component node, Map<Component, WEditor> editorByWrapper, List<WEditor> out) {
		if (node == null) {
			return;
		}
		WEditor editor = editorByWrapper.get(node);
		if (editor != null) {
			out.add(editor);
			return;
		}
		for (Component child : node.getChildren()) {
			collectEditorsInDomOrder(child, editorByWrapper, out);
		}
	}

	private RebuildUiState captureUiState() {
		RebuildUiState state = new RebuildUiState();
		for (Groupbox gb : collapsibleGroupboxes) {
			Object key = gb.getAttribute(ATTR_LAYOUT_STATE_KEY);
			if (key instanceof String stateKey) {
				state.groupboxOpenStates.put(stateKey, gb.isOpen());
			}
		}
		for (Object target : visibilityTargets) {
			if (target instanceof TabboxTracker tt && tt.tabbox != null) {
				Object tbKey = tt.tabbox.getAttribute(ATTR_LAYOUT_STATE_KEY);
				org.zkoss.zul.Tab selected = tt.tabbox.getSelectedTab();
				if (tbKey instanceof String tabboxKey && selected != null) {
					Object tabKey = selected.getAttribute(ATTR_LAYOUT_STATE_KEY);
					if (tabKey instanceof String selectedKey) {
						state.selectedTabs.put(tabboxKey, selectedKey);
					}
				}
			}
		}
		return state;
	}

	@Override
	public void onClientInfo(ADTabpanelLayoutContext context) {
		if (root == null || context == null || !context.isMobile() || context.getTabpanel() == null) {
			return;
		}
		if (layoutDirty || (!rootLabelPlacementExplicit && context.isLabelAboveInput() != lastLabelAbove)) {
			context.getTabpanel().createUI(true);
			context.refreshDynamicDisplay(0);
		}
	}

	// =========================================================================
	// Relational Hybrid CSS Grid Mode
	// =========================================================================

	private void buildRelationalLayout(ADTabpanelLayoutContext context, List<GridField> displayedFields,
			LayoutConfig baseSettings, boolean update, RebuildUiState previousUiState) {
		int numCols = context.getNumColumns();
		if (numCols <= 0) {
			numCols = 6;
		}
		if (baseSettings != null && baseSettings.getColumns() != null && baseSettings.getColumns() > 0) {
			numCols = baseSettings.getColumns();
		}
		numCols = Math.min(numCols, LayoutValidator.MAX_COLUMNS);

		String defaultLabelPlacement = resolveDefaultLabelPlacement(context, baseSettings);
		String rootColumnTemplate = baseSettings != null ? baseSettings.getColumnTemplate() : null;
		applyRootSettings(numCols, baseSettings);
		LayoutUtils.addSclass("adtab-mode-relational", root);

		// Partition displayed fields into sequential section buckets by AD_FieldGroup
		List<RelationalBucket> buckets = partitionIntoBuckets(displayedFields);

		Tabbox activeTabbox = null;
		TabboxTracker activeTabboxTracker = null;
		String activeTabboxKey = null;
		Tab restoredActiveTab = null;
		Div activeAccordion = null;
		SectionTracker activeAccordionTracker = null;

		for (int bucketIndex = 0; bucketIndex < buckets.size(); bucketIndex++) {
			RelationalBucket bucket = buckets.get(bucketIndex);
			if (X_AD_FieldGroup.FIELDGROUPTYPE_Tab.equals(bucket.groupType)) {
				activeAccordion = null;
				activeAccordionTracker = null;
				if (activeTabbox == null) {
					activeTabboxKey = "rel:tabbox:" + bucketIndex;
					activeTabbox = createInFlowTabbox(context, activeTabboxKey);
					root.appendChild(activeTabbox);
					activeTabboxTracker = new TabboxTracker(activeTabbox);
					visibilityTargets.add(activeTabboxTracker);
					restoredActiveTab = null;
				}
				Tab tab = new Tab(bucket.groupName);
				String tabKey = "rel:tab:" + bucketIndex;
				tab.setAttribute(ATTR_LAYOUT_STATE_KEY, tabKey);
				activeTabbox.getTabs().appendChild(tab);
				Tabpanel tp = new Tabpanel();
				tp.setSclass("adtab-fieldgroup-tabpanel");
				activeTabbox.getTabpanels().appendChild(tp);

				if (previousUiState != null && tabKey.equals(previousUiState.selectedTabs.get(activeTabboxKey))) {
					restoredActiveTab = tab;
				}

				Div grid = createGridContainer(numCols, rootColumnTemplate, null, null, false);
				tp.appendChild(grid);

				SectionTracker tabSection = new SectionTracker(grid, null, null, null);
				populateRelationalGrid(context, grid, bucket.fields, numCols, defaultLabelPlacement, update, tabSection);
				visibilityTargets.add(tabSection);
				activeTabboxTracker.tabs.add(new TabTracker(tab, tabSection));
				continue;
			}

			// Leaving tab group sequence
			if (activeTabbox != null && restoredActiveTab != null) {
				activeTabbox.setSelectedTab(restoredActiveTab);
			}
			activeTabbox = null;
			activeTabboxTracker = null;
			activeTabboxKey = null;
			restoredActiveTab = null;

			if (X_AD_FieldGroup.FIELDGROUPTYPE_Accordion.equals(bucket.groupType)) {
				if (activeAccordion == null) {
					activeAccordion = new Div();
					activeAccordion.setSclass("adtab-accordion");
					root.appendChild(activeAccordion);
					activeAccordionTracker = new SectionTracker(activeAccordion, null, null, null);
					visibilityTargets.add(activeAccordionTracker);
				}
				Groupbox gb = createCollapsibleGroupbox(bucket.groupName, bucket.collapsedByDefault,
						"adtab-section-accordion-item", "rel:acc:" + bucketIndex, previousUiState);
				activeAccordion.appendChild(gb);
				Div grid = createGridContainer(numCols, rootColumnTemplate, null, null, false);
				gb.appendChild(grid);

				SectionTracker itemTracker = new SectionTracker(gb, gb, null, activeAccordionTracker);
				populateRelationalGrid(context, grid, bucket.fields, numCols, defaultLabelPlacement, update, itemTracker);
				visibilityTargets.add(itemTracker);
				activeAccordionTracker.childSections.add(itemTracker);
				continue;
			}

			// Leaving accordion sequence
			activeAccordion = null;
			activeAccordionTracker = null;

			if (Util.isEmpty(bucket.groupName) || X_AD_FieldGroup.FIELDGROUPTYPE_DoNothing.equals(bucket.groupType)) {
				Div grid = createGridContainer(numCols, rootColumnTemplate, null, null, false);
				root.appendChild(grid);
				SectionTracker tracker = new SectionTracker(grid, null, null, null);
				populateRelationalGrid(context, grid, bucket.fields, numCols, defaultLabelPlacement, update, tracker);
				visibilityTargets.add(tracker);
			} else if (X_AD_FieldGroup.FIELDGROUPTYPE_Label.equals(bucket.groupType)) {
				Div section = new Div();
				section.setSclass("adtab-section adtab-section-label");
				Div header = new Div();
				header.setSclass("adtab-section-label-header");
				header.appendChild(new Label(bucket.groupName));
				section.appendChild(header);
				Separator sep = new Separator();
				sep.setBar(true);
				sep.setSclass("adtab-section-separator");
				section.appendChild(sep);

				Div grid = createGridContainer(numCols, rootColumnTemplate, null, null, false);
				section.appendChild(grid);
				root.appendChild(section);

				SectionTracker tracker = new SectionTracker(section, null, null, null);
				populateRelationalGrid(context, grid, bucket.fields, numCols, defaultLabelPlacement, update, tracker);
				visibilityTargets.add(tracker);
			} else if (X_AD_FieldGroup.FIELDGROUPTYPE_Card.equals(bucket.groupType)) {
				Div card = new Div();
				card.setSclass("adtab-section adtab-section-card");
				Div header = new Div();
				header.setSclass("adtab-section-card-header");
				header.appendChild(new Label(bucket.groupName));
				card.appendChild(header);

				Div body = new Div();
				body.setSclass("adtab-section-card-body");
				Div grid = createGridContainer(numCols, rootColumnTemplate, null, null, false);
				body.appendChild(grid);
				card.appendChild(body);
				root.appendChild(card);

				SectionTracker tracker = new SectionTracker(card, null, null, null);
				populateRelationalGrid(context, grid, bucket.fields, numCols, defaultLabelPlacement, update, tracker);
				visibilityTargets.add(tracker);
			} else {
				// Collapse (default)
				Groupbox gb = createCollapsibleGroupbox(bucket.groupName, bucket.collapsedByDefault,
						"adtab-section-collapsible", "rel:gb:" + bucketIndex, previousUiState);
				Div grid = createGridContainer(numCols, rootColumnTemplate, null, null, false);
				gb.appendChild(grid);
				root.appendChild(gb);

				SectionTracker tracker = new SectionTracker(gb, gb, null, null);
				populateRelationalGrid(context, grid, bucket.fields, numCols, defaultLabelPlacement, update, tracker);
				visibilityTargets.add(tracker);
			}
		}

		if (activeTabbox != null && restoredActiveTab != null) {
			activeTabbox.setSelectedTab(restoredActiveTab);
		}
	}

	private List<RelationalBucket> partitionIntoBuckets(List<GridField> fields) {
		List<RelationalBucket> buckets = new ArrayList<>();
		RelationalBucket current = null;
		String currentGroupKey = null;

		for (GridField field : fields) {
			String fg = field.getFieldGroup();
			String fgType = field.getFieldGroupType();
			String fgUU = field.getFieldGroupUU();
			String groupKey = !Util.isEmpty(fgUU, true) ? fgUU.trim().toLowerCase(Locale.ROOT) : fg;

			if (!Util.isEmpty(fg) && !groupKey.equals(currentGroupKey)
					&& !X_AD_FieldGroup.FIELDGROUPTYPE_DoNothing.equals(fgType)) {
				currentGroupKey = groupKey;
				current = new RelationalBucket(fg, fgType, field.getIsCollapsedByDefault());
				buckets.add(current);
			} else if (current == null) {
				current = new RelationalBucket(null, X_AD_FieldGroup.FIELDGROUPTYPE_DoNothing, false);
				buckets.add(current);
			}
			current.fields.add(field);
		}
		return buckets;
	}

	private void populateRelationalGrid(ADTabpanelLayoutContext context, Div grid, List<GridField> fields,
			int numCols, String defaultLabelPlacement, boolean update, SectionTracker sectionTracker) {
		boolean hasRowSpan = false;
		for (GridField f : fields) {
			if (f.getRowSpan() > 1) {
				hasRowSpan = true;
				break;
			}
		}

		if (hasRowSpan) {
			// Direct CSS Grid placement with explicit grid-row + grid-column so tall fields span rows cleanly
			LayoutUtils.addSclass("adtab-cssgrid-rowspan", grid);
			int currentRow = 1;
			int actualxpos = 0;
			int[] occupiedUntilRow = new int[numCols + 1];
			for (GridField field : fields) {
				boolean paintLabel = shouldPaintLabel(field);
				String placement = resolveFieldLabelPlacement(field, null, defaultLabelPlacement, paintLabel);
				int xpos = field.getXPosition() > 0 ? field.getXPosition() : 1;
				int rawSpan = field.getColumnSpan() > 0 ? field.getColumnSpan() : 2;
				int totalSpan = computeRelationalSpan(rawSpan, paintLabel, placement, numCols);
				int rowSpan = Math.max(1, field.getRowSpan());

				if (xpos <= actualxpos && actualxpos > 0) {
					currentRow++;
					actualxpos = 0;
				}
				int colStart = Math.min(xpos, numCols);
				int clampedSpan = Math.min(totalSpan, Math.max(1, numCols - colStart + 1));
				int colEnd = colStart + clampedSpan - 1;

				int maxOccupied = 0;
				for (int c = colStart; c <= colEnd; c++) {
					if (occupiedUntilRow[c] > maxOccupied) {
						maxOccupied = occupiedUntilRow[c];
					}
				}
				if (maxOccupied >= currentRow) {
					currentRow = maxOccupied + 1;
				}

				int rowEnd = currentRow + rowSpan - 1;
				for (int c = colStart; c <= colEnd; c++) {
					if (rowEnd > occupiedUntilRow[c]) {
						occupiedUntilRow[c] = rowEnd;
					}
				}
				actualxpos = colEnd;

				Div fieldWrapper = buildFieldItem(context, field, placement, colStart, clampedSpan, currentRow, rowSpan,
						numCols, null, update, sectionTracker, null);
				if (fieldWrapper != null) {
					grid.appendChild(fieldWrapper);
				}
			}
			return;
		}

		// Standard coordinate rows using subgrid row wrappers so sibling fields preserve columns
		// while fully empty rows collapse cleanly during dynamicDisplay
		Div currentRowDiv = null;
		RowTracker currentRowTracker = null;
		int actualxpos = 0;

		for (GridField field : fields) {
			boolean paintLabel = shouldPaintLabel(field);
			String placement = resolveFieldLabelPlacement(field, null, defaultLabelPlacement, paintLabel);
			int xpos = field.getXPosition() > 0 ? field.getXPosition() : 1;
			int colStart = Math.min(xpos, numCols);
			int rawSpan = field.getColumnSpan() > 0 ? field.getColumnSpan() : 2;
			int totalSpan = computeRelationalSpan(rawSpan, paintLabel, placement, numCols);

			if (currentRowDiv == null || colStart <= actualxpos) {
				currentRowDiv = new Div();
				currentRowDiv.setSclass("adtab-row");
				grid.appendChild(currentRowDiv);
				currentRowTracker = new RowTracker(currentRowDiv);
				rowTrackers.add(currentRowTracker);
				sectionTracker.rows.add(currentRowTracker);
				actualxpos = 0;
			}

			int clampedSpan = Math.min(totalSpan, Math.max(1, numCols - colStart + 1));
			actualxpos = colStart + clampedSpan - 1;

			Div fieldWrapper = buildFieldItem(context, field, placement, colStart, clampedSpan, null, 1,
					numCols, null, update, sectionTracker, currentRowTracker);
			if (fieldWrapper != null) {
				currentRowDiv.appendChild(fieldWrapper);
			}
		}
	}

	private int computeRelationalSpan(int rawSpan, boolean paintLabel, String placement, int numCols) {
		// In AD_Field, a field with label occupies 1 label col + columnSpan input cols
		int total = (paintLabel && LayoutConfig.LABEL_LEFT.equals(placement))
				? rawSpan + 1
				: rawSpan;
		return Math.max(1, Math.min(total, numCols));
	}

	private int computeAutoFlowSpan(GridField field, int rawSpan, String containerLabelPlacement, int numCols) {
		// In auto-flow JSON containers (no XPosition), non-heading fields without a separate label
		// (e.g. YesNo checkboxes, Buttons) still need the same slot width as labeled siblings when
		// the container uses labelPlacement="left" so subsequent fields stay column-aligned.
		int total = (!field.isHeading() && LayoutConfig.LABEL_LEFT.equals(containerLabelPlacement))
				? rawSpan + 1
				: rawSpan;
		return Math.max(1, Math.min(total, numCols));
	}

	private String autoFlowExtraSclass(GridField field, boolean paintLabel, String containerLabelPlacement) {
		if (!paintLabel && !field.isHeading() && LayoutConfig.LABEL_LEFT.equals(containerLabelPlacement)) {
			return "adtab-field-offset-label";
		}
		return null;
	}

	// =========================================================================
	// Structured JSON LayoutConfig Mode
	// =========================================================================

	private void buildJsonLayout(ADTabpanelLayoutContext context, List<GridField> displayedFields,
			LayoutConfig config, boolean update, RebuildUiState previousUiState) {
		int rootCols = config.getColumns() != null && config.getColumns() > 0 ? config.getColumns() : 12;
		String defaultLabelPlacement = resolveDefaultLabelPlacement(context, config);

		applyRootSettings(rootCols, config);
		LayoutUtils.addSclass("adtab-mode-json", root);
		if (Boolean.TRUE.equals(config.getReflowHidden())) {
			LayoutUtils.addSclass("adtab-reflow-hidden", root);
		}

		// Index displayed fields by case-insensitive ColumnName
		Map<String, GridField> fieldsByColumn = new LinkedHashMap<>();
		for (GridField field : displayedFields) {
			fieldsByColumn.put(field.getColumnName().toLowerCase(Locale.ROOT), field);
		}
		// Pre-collect explicit field placements so fieldGroup expansion yields to explicit positions regardless of order
		Set<String> explicitColumns = new HashSet<>();
		collectExplicitFieldColumns(config.getItems(), explicitColumns);
		Set<String> placedColumns = new HashSet<>();
		List<RemainingPlaceholder> remainingPlaceholders = new ArrayList<>();

		Div rootGrid = createGridContainer(rootCols, config.getColumnTemplate(), config.getGap(), config.getLabelWidth(), true);
		root.appendChild(rootGrid);

		SectionTracker rootTracker = new SectionTracker(rootGrid, null, null, null);
		visibilityTargets.add(rootTracker);

		List<LayoutNode> rootItems = config.getItems();
		for (int i = 0; i < rootItems.size(); i++) {
			renderJsonNode(context, rootGrid, rootItems.get(i), String.valueOf(i), rootCols, defaultLabelPlacement, config.getLabelWidth(),
					displayedFields, fieldsByColumn, explicitColumns, placedColumns, remainingPlaceholders, update, rootTracker, previousUiState);
		}

		// Collect all displayed fields not explicitly placed in the JSON tree
		List<GridField> unplacedFields = new ArrayList<>();
		for (GridField field : displayedFields) {
			if (!placedColumns.contains(field.getColumnName().toLowerCase(Locale.ROOT))) {
				unplacedFields.add(field);
			}
		}

		if (!unplacedFields.isEmpty()) {
			if (!remainingPlaceholders.isEmpty()) {
				// Populate the first declared "remaining" placeholder
				RemainingPlaceholder ph = remainingPlaceholders.get(0);
				for (GridField field : unplacedFields) {
					boolean paintLabel = shouldPaintLabel(field);
					String placement = resolveFieldLabelPlacement(field, null, ph.labelPlacement, paintLabel);
					int rawSpan = field.getColumnSpan() > 0 ? field.getColumnSpan() : 2;
					int span = computeAutoFlowSpan(field, rawSpan, ph.labelPlacement, ph.columns);
					Div fw = buildFieldItem(context, field, placement, null, span, null, field.getRowSpan(),
							ph.columns, autoFlowExtraSclass(field, paintLabel, ph.labelPlacement), update, ph.sectionTracker, null);
					if (fw != null) {
						ph.grid.appendChild(fw);
					}
				}
			} else if (!LayoutConfig.UNREFERENCED_HIDE.equalsIgnoreCase(config.getUnreferencedFields())) {
				// Safe default ("append"): append unreferenced fields in a responsive grid at the bottom
				Div fallbackGrid = createGridContainer(rootCols, null, config.getGap(), config.getLabelWidth(), true);
				LayoutUtils.addSclass("adtab-unreferenced-grid", fallbackGrid);
				setGridSpanStyle(fallbackGrid, null, rootCols, null);
				rootGrid.appendChild(fallbackGrid);
				SectionTracker fallbackTracker = new SectionTracker(fallbackGrid, null, null, rootTracker);
				visibilityTargets.add(fallbackTracker);
				rootTracker.childSections.add(fallbackTracker);

				for (GridField field : unplacedFields) {
					boolean paintLabel = shouldPaintLabel(field);
					String placement = resolveFieldLabelPlacement(field, null, defaultLabelPlacement, paintLabel);
					int rawSpan = field.getColumnSpan() > 0 ? field.getColumnSpan() : 2;
					int span = computeAutoFlowSpan(field, rawSpan, defaultLabelPlacement, rootCols);
					Div fw = buildFieldItem(context, field, placement, null, span, null, field.getRowSpan(),
							rootCols, autoFlowExtraSclass(field, paintLabel, defaultLabelPlacement), update, fallbackTracker, null);
					if (fw != null) {
						fallbackGrid.appendChild(fw);
					}
				}
			}
		}
	}

	/**
	 * Recursively collect normalized (trimmed, lowercase) column names explicitly placed by
	 * {@code field} nodes so {@code fieldGroup} expansion and designer warning scans share the
	 * exact same reservation rules.
	 * @param nodes layout nodes to inspect
	 * @param out destination set of normalized column names
	 */
	public static void collectExplicitFieldColumns(List<LayoutNode> nodes, Set<String> out) {
		if (nodes == null) {
			return;
		}
		for (LayoutNode node : nodes) {
			if (node == null) {
				continue;
			}
			if (LayoutNode.TYPE_FIELD.equals(node.getType()) && !Util.isEmpty(node.getColumnName(), true)) {
				out.add(node.getColumnName().trim().toLowerCase(Locale.ROOT));
			}
			if (node.getItems() != null) {
				collectExplicitFieldColumns(node.getItems(), out);
			}
		}
	}

	private void renderJsonNode(ADTabpanelLayoutContext context, Component parent, LayoutNode node,
			String nodePath, int parentCols, String inheritedLabelPlacement, String inheritedLabelWidth,
			List<GridField> allDisplayedFields, Map<String, GridField> fieldsByColumn,
			Set<String> explicitColumns, Set<String> placedColumns,
			List<RemainingPlaceholder> remainingPlaceholders,
			boolean update, SectionTracker parentSection, RebuildUiState previousUiState) {
		if (node == null || Util.isEmpty(node.getType())) {
			return;
		}

		String effectiveLabelPlacement = !Util.isEmpty(node.getLabelPlacement())
				? node.getLabelPlacement() : inheritedLabelPlacement;
		String effectiveLabelWidth = !Util.isEmpty(node.getLabelWidth())
				? node.getLabelWidth() : inheritedLabelWidth;
		int nodeCols = node.getColumns() != null && node.getColumns() > 0 ? node.getColumns() : parentCols;
		String translatedTitle = translateTitle(node.getTitle());

		switch (node.getType()) {
			case LayoutNode.TYPE_GRID: {
				Div grid = createGridContainer(nodeCols, node.getColumnTemplate(), node.getGap(), effectiveLabelWidth, true);
				applyNodeClassesAndSpan(grid, node, parentCols, true);
				parent.appendChild(grid);

				SectionTracker tracker = new SectionTracker(grid, null, node.getDisplayLogic(), parentSection);
				registerDisplayLogicDependencies(node.getDisplayLogic());
				visibilityTargets.add(tracker);
				parentSection.childSections.add(tracker);

				if (node.getItems() != null) {
					for (int i = 0; i < node.getItems().size(); i++) {
						renderJsonNode(context, grid, node.getItems().get(i), nodePath + "." + i, nodeCols, effectiveLabelPlacement, effectiveLabelWidth,
								allDisplayedFields, fieldsByColumn, explicitColumns, placedColumns, remainingPlaceholders, update, tracker, previousUiState);
					}
				}
				break;
			}
			case LayoutNode.TYPE_SECTION: {
				String variant = Util.isEmpty(node.getVariant()) ? LayoutNode.VARIANT_PLAIN : node.getVariant();
				renderJsonSection(context, parent, node, nodePath, variant, translatedTitle, parentCols, nodeCols,
						effectiveLabelPlacement, effectiveLabelWidth, allDisplayedFields, fieldsByColumn,
						explicitColumns, placedColumns, remainingPlaceholders, update, parentSection, previousUiState);
				break;
			}
			case LayoutNode.TYPE_TABS: {
				String tbKey = "json:tabbox:" + nodePath;
				Tabbox tb = createInFlowTabbox(context, tbKey);
				applyNodeClassesAndSpan(tb, node, parentCols, true);
				parent.appendChild(tb);

				TabboxTracker tbTracker = new TabboxTracker(tb);
				tbTracker.displayLogic = node.getDisplayLogic();
				registerDisplayLogicDependencies(node.getDisplayLogic());
				visibilityTargets.add(tbTracker);
				parentSection.childTabboxes.add(tbTracker);

				Tab restoredTab = null;
				if (node.getItems() != null) {
					for (int i = 0; i < node.getItems().size(); i++) {
						LayoutNode child = node.getItems().get(i);
						if (child == null || !LayoutNode.TYPE_TAB.equals(child.getType()))
							continue;
						String childPath = nodePath + "." + i;
						String tabTitle = translateTitle(child.getTitle());
						Tab tab = new Tab(tabTitle != null ? tabTitle : "");
						String tabKey = "json:tab:" + childPath;
						tab.setAttribute(ATTR_LAYOUT_STATE_KEY, tabKey);
						tb.getTabs().appendChild(tab);
						Tabpanel tp = new Tabpanel();
						tp.setSclass("adtab-fieldgroup-tabpanel");
						tb.getTabpanels().appendChild(tp);

						if (previousUiState != null && tabKey.equals(previousUiState.selectedTabs.get(tbKey))) {
							restoredTab = tab;
						}

						int tabCols = child.getColumns() != null && child.getColumns() > 0 ? child.getColumns() : nodeCols;
						String tabLabelPlacement = !Util.isEmpty(child.getLabelPlacement())
								? child.getLabelPlacement() : effectiveLabelPlacement;
						String tabLabelWidth = !Util.isEmpty(child.getLabelWidth())
								? child.getLabelWidth() : effectiveLabelWidth;

						Div tabGrid = createGridContainer(tabCols, child.getColumnTemplate(), child.getGap(), tabLabelWidth, true);
						tp.appendChild(tabGrid);

						SectionTracker tabSection = new SectionTracker(tabGrid, null, child.getDisplayLogic(), parentSection);
						registerDisplayLogicDependencies(child.getDisplayLogic());
						visibilityTargets.add(tabSection);
						tbTracker.tabs.add(new TabTracker(tab, tabSection));

						if (child.getItems() != null) {
							for (int j = 0; j < child.getItems().size(); j++) {
								renderJsonNode(context, tabGrid, child.getItems().get(j), childPath + "." + j, tabCols, tabLabelPlacement, tabLabelWidth,
										allDisplayedFields, fieldsByColumn, explicitColumns, placedColumns, remainingPlaceholders, update, tabSection, previousUiState);
							}
						}
					}
				}
				if (restoredTab != null) {
					tb.setSelectedTab(restoredTab);
				}
				break;
			}
			case LayoutNode.TYPE_FIELD: {
				if (Util.isEmpty(node.getColumnName(), true))
					return;
				String key = node.getColumnName().trim().toLowerCase(Locale.ROOT);
				GridField field = fieldsByColumn.get(key);
				if (field == null || !placedColumns.add(key))
					return;

				boolean paintLabel = shouldPaintLabel(field);
				String placement = resolveFieldLabelPlacement(field, node.getLabelPlacement(), effectiveLabelPlacement, paintLabel);
				Integer rawColStart = node.getColStart();
				Integer colStart = (rawColStart != null && rawColStart > 0) ? Math.min(rawColStart, parentCols) : null;
				int maxSpan = colStart != null ? Math.max(1, parentCols - colStart + 1) : parentCols;
				int span = node.getColSpan() != null && node.getColSpan() > 0
						? Math.min(node.getColSpan(), maxSpan)
						: Math.min(Math.max(1, field.getColumnSpan() > 0 ? field.getColumnSpan() : 2), maxSpan);
				int rowSpan = node.getRowSpan() != null && node.getRowSpan() > 0
						? node.getRowSpan()
						: field.getRowSpan();

				Div fw = buildFieldItem(context, field, placement, colStart, span, null, rowSpan,
						parentCols, node.getSclass(), update, parentSection, null);
				if (fw != null) {
					if (!Util.isEmpty(node.getLabelWidth()) && LayoutValidator.isSafeSingleCssLength(node.getLabelWidth())) {
						appendInlineStyle(fw, "--adtab-label-width: " + node.getLabelWidth().trim() + ";");
					}
					parent.appendChild(fw);
				}
				break;
			}
			case LayoutNode.TYPE_FIELD_GROUP: {
				List<GridField> matched = findFieldsForGroup(allDisplayedFields, node.getFieldGroupUU(),
						node.getFieldGroup(), placedColumns, explicitColumns);
				if (matched.isEmpty())
					return;

				for (GridField field : matched) {
					if (!placedColumns.add(field.getColumnName().toLowerCase(Locale.ROOT)))
						continue;
					boolean paintLabel = shouldPaintLabel(field);
					String containerLP = !Util.isEmpty(node.getLabelPlacement()) ? node.getLabelPlacement() : effectiveLabelPlacement;
					String placement = resolveFieldLabelPlacement(field, node.getLabelPlacement(), effectiveLabelPlacement, paintLabel);
					int rawSpan = field.getColumnSpan() > 0 ? field.getColumnSpan() : 2;
					int span = computeAutoFlowSpan(field, rawSpan, containerLP, parentCols);
					Div fw = buildFieldItem(context, field, placement, null, span, null, field.getRowSpan(),
							parentCols, autoFlowExtraSclass(field, paintLabel, containerLP), update, parentSection, null);
					if (fw != null) {
						if (!Util.isEmpty(node.getLabelWidth()) && LayoutValidator.isSafeSingleCssLength(node.getLabelWidth())) {
							appendInlineStyle(fw, "--adtab-label-width: " + node.getLabelWidth().trim() + ";");
						}
						parent.appendChild(fw);
					}
				}
				break;
			}
			case LayoutNode.TYPE_REMAINING: {
				Div container;
				Div remGrid;
				if (!Util.isEmpty(translatedTitle)) {
					Div section = new Div();
					section.setSclass("adtab-section adtab-section-label");
					Div header = new Div();
					header.setSclass("adtab-section-label-header");
					header.appendChild(new Label(translatedTitle));
					section.appendChild(header);
					Separator sep = new Separator();
					sep.setBar(true);
					sep.setSclass("adtab-section-separator");
					section.appendChild(sep);
					remGrid = createGridContainer(nodeCols, node.getColumnTemplate(), node.getGap(), effectiveLabelWidth, true);
					section.appendChild(remGrid);
					container = section;
				} else {
					remGrid = createGridContainer(nodeCols, node.getColumnTemplate(), node.getGap(), effectiveLabelWidth, true);
					container = remGrid;
				}
				applyNodeClassesAndSpan(container, node, parentCols, true);
				parent.appendChild(container);

				SectionTracker remTracker = new SectionTracker(container, null, node.getDisplayLogic(), parentSection);
				registerDisplayLogicDependencies(node.getDisplayLogic());
				visibilityTargets.add(remTracker);
				parentSection.childSections.add(remTracker);
				remainingPlaceholders.add(new RemainingPlaceholder(remGrid, nodeCols, effectiveLabelPlacement, remTracker));
				break;
			}
			case LayoutNode.TYPE_SPACER: {
				Div spacer = new Div();
				spacer.setSclass("adtab-spacer");
				applyNodeClassesAndSpan(spacer, node, parentCols);
				parent.appendChild(spacer);
				if (parentSection != null) {
					parentSection.hasStaticContent = true;
				}
				break;
			}
			case LayoutNode.TYPE_DIVIDER: {
				Separator sep = new Separator();
				sep.setBar(true);
				sep.setSclass("adtab-divider");
				applyNodeClassesAndSpan(sep, node, parentCols);
				parent.appendChild(sep);
				if (parentSection != null) {
					parentSection.hasStaticContent = true;
				}
				break;
			}
			default:
				break;
		}
	}

	private void renderJsonSection(ADTabpanelLayoutContext context, Component parent, LayoutNode node,
			String nodePath, String variant, String translatedTitle, int parentCols, int nodeCols,
			String effectiveLabelPlacement, String effectiveLabelWidth,
			List<GridField> allDisplayedFields, Map<String, GridField> fieldsByColumn,
			Set<String> explicitColumns, Set<String> placedColumns,
			List<RemainingPlaceholder> remainingPlaceholders,
			boolean update, SectionTracker parentSection, RebuildUiState previousUiState) {

		if (LayoutNode.VARIANT_ACCORDION.equals(variant)) {
			Div accordion = new Div();
			accordion.setSclass("adtab-section adtab-accordion");
			applyNodeClassesAndSpan(accordion, node, parentCols, true);
			parent.appendChild(accordion);

			if (!Util.isEmpty(translatedTitle)) {
				Div header = new Div();
				header.setSclass("adtab-section-label-header");
				header.appendChild(new Label(translatedTitle));
				accordion.appendChild(header);
			}

			SectionTracker accTracker = new SectionTracker(accordion, null, node.getDisplayLogic(), parentSection);
			registerDisplayLogicDependencies(node.getDisplayLogic());
			visibilityTargets.add(accTracker);
			parentSection.childSections.add(accTracker);

			List<Groupbox> siblingPanels = new ArrayList<>();
			boolean exclusive = Boolean.TRUE.equals(node.getExclusive());
			boolean hasOpenPanel = false;

			if (node.getItems() != null) {
				for (int i = 0; i < node.getItems().size(); i++) {
					LayoutNode child = node.getItems().get(i);
					if (child == null)
						continue;
					String childPath = nodePath + "." + i;
					String childKey = "json:acc:" + childPath;
					String childTitle = translateTitle(child.getTitle());
					Boolean savedOpen = previousUiState != null ? previousUiState.groupboxOpenStates.get(childKey) : null;
					boolean collapsed = savedOpen != null ? !savedOpen.booleanValue() : Boolean.TRUE.equals(child.getCollapsed());
					if (exclusive && !collapsed) {
						if (hasOpenPanel) {
							collapsed = true;
						} else {
							hasOpenPanel = true;
						}
					}
					Groupbox gb = createCollapsibleGroupbox(childTitle, collapsed, "adtab-section-accordion-item", childKey, null);
					accordion.appendChild(gb);
					siblingPanels.add(gb);

					int childCols = child.getColumns() != null && child.getColumns() > 0 ? child.getColumns() : nodeCols;
					String childLP = !Util.isEmpty(child.getLabelPlacement()) ? child.getLabelPlacement() : effectiveLabelPlacement;
					String childLW = !Util.isEmpty(child.getLabelWidth()) ? child.getLabelWidth() : effectiveLabelWidth;

					Div grid = createGridContainer(childCols, child.getColumnTemplate(), child.getGap(), childLW, true);
					gb.appendChild(grid);

					SectionTracker childTracker = new SectionTracker(gb, gb, child.getDisplayLogic(), accTracker);
					registerDisplayLogicDependencies(child.getDisplayLogic());
					visibilityTargets.add(childTracker);
					accTracker.childSections.add(childTracker);

					if (child.getItems() != null) {
						for (int j = 0; j < child.getItems().size(); j++) {
							renderJsonNode(context, grid, child.getItems().get(j), childPath + "." + j, childCols, childLP, childLW,
									allDisplayedFields, fieldsByColumn, explicitColumns, placedColumns, remainingPlaceholders, update, childTracker, previousUiState);
						}
					}
				}
			}

			if (exclusive && siblingPanels.size() > 1) {
				for (Groupbox gb : siblingPanels) {
					exclusiveAccordionSiblings.put(gb, siblingPanels);
					gb.addEventListener(Events.ON_OPEN, evt -> {
						if (evt instanceof OpenEvent oe && oe.isOpen()) {
							enforceAccordionExclusivity(gb, siblingPanels);
						}
					});
				}
			}
			return;
		}

		if (LayoutNode.VARIANT_COLLAPSIBLE.equals(variant)) {
			boolean collapsed = Boolean.TRUE.equals(node.getCollapsed());
			Groupbox gb = createCollapsibleGroupbox(translatedTitle, collapsed,
					"adtab-section-collapsible", "json:gb:" + nodePath, previousUiState);
			applyNodeClassesAndSpan(gb, node, parentCols, true);
			parent.appendChild(gb);

			Div grid = createGridContainer(nodeCols, node.getColumnTemplate(), node.getGap(), effectiveLabelWidth, true);
			gb.appendChild(grid);

			SectionTracker tracker = new SectionTracker(gb, gb, node.getDisplayLogic(), parentSection);
			registerDisplayLogicDependencies(node.getDisplayLogic());
			visibilityTargets.add(tracker);
			parentSection.childSections.add(tracker);

			if (node.getItems() != null) {
				for (int i = 0; i < node.getItems().size(); i++) {
					renderJsonNode(context, grid, node.getItems().get(i), nodePath + "." + i, nodeCols, effectiveLabelPlacement, effectiveLabelWidth,
							allDisplayedFields, fieldsByColumn, explicitColumns, placedColumns, remainingPlaceholders, update, tracker, previousUiState);
				}
			}
			return;
		}

		if (LayoutNode.VARIANT_CARD.equals(variant)) {
			Div card = new Div();
			card.setSclass("adtab-section adtab-section-card");
			applyNodeClassesAndSpan(card, node, parentCols, true);
			if (!Util.isEmpty(translatedTitle)) {
				Div header = new Div();
				header.setSclass("adtab-section-card-header");
				header.appendChild(new Label(translatedTitle));
				card.appendChild(header);
			}
			Div body = new Div();
			body.setSclass("adtab-section-card-body");
			Div grid = createGridContainer(nodeCols, node.getColumnTemplate(), node.getGap(), effectiveLabelWidth, true);
			body.appendChild(grid);
			card.appendChild(body);
			parent.appendChild(card);

			SectionTracker tracker = new SectionTracker(card, null, node.getDisplayLogic(), parentSection);
			registerDisplayLogicDependencies(node.getDisplayLogic());
			visibilityTargets.add(tracker);
			parentSection.childSections.add(tracker);

			if (node.getItems() != null) {
				for (int i = 0; i < node.getItems().size(); i++) {
					renderJsonNode(context, grid, node.getItems().get(i), nodePath + "." + i, nodeCols, effectiveLabelPlacement, effectiveLabelWidth,
							allDisplayedFields, fieldsByColumn, explicitColumns, placedColumns, remainingPlaceholders, update, tracker, previousUiState);
				}
			}
			return;
		}

		// Plain or Label section
		Div section = new Div();
		section.setSclass(LayoutNode.VARIANT_LABEL.equals(variant)
				? "adtab-section adtab-section-label"
				: "adtab-section adtab-section-plain");
		applyNodeClassesAndSpan(section, node, parentCols, true);

		if (LayoutNode.VARIANT_LABEL.equals(variant) && !Util.isEmpty(translatedTitle)) {
			Div header = new Div();
			header.setSclass("adtab-section-label-header");
			header.appendChild(new Label(translatedTitle));
			section.appendChild(header);
			Separator sep = new Separator();
			sep.setBar(true);
			sep.setSclass("adtab-section-separator");
			section.appendChild(sep);
		}

		Div grid = createGridContainer(nodeCols, node.getColumnTemplate(), node.getGap(), effectiveLabelWidth, true);
		section.appendChild(grid);
		parent.appendChild(section);

		SectionTracker tracker = new SectionTracker(section, null, node.getDisplayLogic(), parentSection);
		registerDisplayLogicDependencies(node.getDisplayLogic());
		visibilityTargets.add(tracker);
		parentSection.childSections.add(tracker);

		if (node.getItems() != null) {
			for (int i = 0; i < node.getItems().size(); i++) {
				renderJsonNode(context, grid, node.getItems().get(i), nodePath + "." + i, nodeCols, effectiveLabelPlacement, effectiveLabelWidth,
						allDisplayedFields, fieldsByColumn, explicitColumns, placedColumns, remainingPlaceholders, update, tracker, previousUiState);
			}
		}
	}

	/**
	 * Match a {@link GridField} against a JSON {@code fieldGroup} node's UUID or name selector.
	 * When {@code fieldGroupUU} is provided, UUID matching takes precedence over caption matching.
	 * @param fieldGroupUU optional AD_FieldGroup_UU selector
	 * @param fieldGroupName optional AD_FieldGroup display name selector
	 * @param field candidate GridField
	 * @return true if the field belongs to the targeted group
	 */
	public static boolean matchesFieldGroup(String fieldGroupUU, String fieldGroupName, GridField field) {
		if (field == null) {
			return false;
		}
		return matchesFieldGroupValues(fieldGroupUU, fieldGroupName, field.getFieldGroupUU(), field.getFieldGroup());
	}

	private static boolean matchesFieldGroupValues(String targetUU, String targetName,
			String effectiveUU, String effectiveName) {
		if (!Util.isEmpty(targetUU, true)) {
			return !Util.isEmpty(effectiveUU, true) && targetUU.trim().equalsIgnoreCase(effectiveUU.trim());
		}
		if (!Util.isEmpty(targetName, true)) {
			return !Util.isEmpty(effectiveName, true) && targetName.trim().equalsIgnoreCase(effectiveName.trim());
		}
		return false;
	}

	/**
	 * Find all displayed fields belonging to the specified field group, respecting iDempiere's
	 * sequential sticky {@code AD_FieldGroup_ID} semantics (only the first field of a group carries
	 * {@code AD_FieldGroup_ID}, while subsequent fields without a new group inherit it).
	 * <p>
	 * Sticky group membership is computed across {@code allFields} in order before excluding
	 * {@code placedColumns} or {@code explicitColumns}, so explicitly placing the first field of
	 * a group elsewhere does not orphan subsequent members of that group.
	 *
	 * @param allFields displayed fields in tab order
	 * @param fieldGroupUU optional AD_FieldGroup_UU selector (takes precedence over {@code fieldGroupName})
	 * @param fieldGroupName optional AD_FieldGroup display name selector
	 * @param placedColumns optional lowercase column names already placed (excluded from result)
	 * @param explicitColumns optional lowercase column names reserved by explicit {@code field} nodes (excluded from result)
	 * @return matching fields in tab order
	 */
	public static List<GridField> findFieldsForGroup(List<GridField> allFields, String fieldGroupUU,
			String fieldGroupName, Set<String> placedColumns, Set<String> explicitColumns) {
		List<GridField> matched = new ArrayList<>();
		if (allFields == null || allFields.isEmpty()) {
			return matched;
		}
		if (Util.isEmpty(fieldGroupUU, true) && Util.isEmpty(fieldGroupName, true)) {
			return matched;
		}

		boolean hasUU = !Util.isEmpty(fieldGroupUU, true);
		boolean hasName = !Util.isEmpty(fieldGroupName, true);
		String trimmedUU = hasUU ? fieldGroupUU.trim() : null;
		String trimmedName = hasName ? fieldGroupName.trim() : null;

		// Check whether any displayed field carries the requested UUID; if so, match by UUID only
		// so two groups sharing a translated caption never collide. Otherwise fall back to name.
		boolean useUU = false;
		if (hasUU) {
			for (GridField field : allFields) {
				if (field == null || !field.isDisplayed() || field.isToolbarOnlyButton()
						|| Util.isEmpty(field.getColumnName(), true)) {
					continue;
				}
				String fgUU = field.getFieldGroupUU();
				if (!Util.isEmpty(fgUU, true) && !X_AD_FieldGroup.FIELDGROUPTYPE_DoNothing.equals(field.getFieldGroupType())
						&& trimmedUU.equalsIgnoreCase(fgUU.trim())) {
					useUU = true;
					break;
				}
			}
		}
		if (!useUU && !hasName) {
			return matched;
		}

		String currentGroupUU = null;
		String currentGroupName = null;
		for (GridField field : allFields) {
			if (field == null || !field.isDisplayed() || field.isToolbarOnlyButton()
					|| Util.isEmpty(field.getColumnName(), true)) {
				continue;
			}
			String fg = field.getFieldGroup();
			String fgUU = field.getFieldGroupUU();
			String fgType = field.getFieldGroupType();
			if ((!Util.isEmpty(fg, true) || !Util.isEmpty(fgUU, true))
					&& !X_AD_FieldGroup.FIELDGROUPTYPE_DoNothing.equals(fgType)) {
				currentGroupUU = fgUU;
				currentGroupName = fg;
			}

			String key = field.getColumnName().trim().toLowerCase(Locale.ROOT);
			if ((placedColumns != null && placedColumns.contains(key))
					|| (explicitColumns != null && explicitColumns.contains(key))) {
				continue;
			}
			boolean isMatch = useUU
					? (!Util.isEmpty(currentGroupUU, true) && trimmedUU.equalsIgnoreCase(currentGroupUU.trim()))
					: (!Util.isEmpty(currentGroupName, true) && trimmedName.equalsIgnoreCase(currentGroupName.trim()));
			if (isMatch) {
				matched.add(field);
			}
		}
		return matched;
	}

	// =========================================================================
	// Shared Field & Container Builders
	// =========================================================================

	private Div buildFieldItem(ADTabpanelLayoutContext context, GridField field, String labelPlacement,
			Integer colStart, int colSpan, Integer rowStart, int rowSpan, int containerCols,
			String extraSclass, boolean update, SectionTracker sectionTracker, RowTracker rowTracker) {

		Div wrapper = new Div();
		boolean hasLabel = shouldPaintLabel(field);
		StringBuilder sclass = new StringBuilder("adtab-field");
		if (hasLabel) {
			sclass.append(" adtab-has-label");
		}
		if (LayoutConfig.LABEL_ABOVE.equals(labelPlacement)) {
			sclass.append(" label-above");
		} else if (LayoutConfig.LABEL_NONE.equals(labelPlacement)) {
			sclass.append(" label-none");
		} else {
			sclass.append(" label-left");
		}
		int safeColSpan = Math.max(1, colSpan);
		sclass.append(" adtab-span-").append(safeColSpan);
		sclass.append(" adtab-in-cols-").append(Math.max(1, containerCols));
		int fullThreshold = containerCols >= 4 ? containerCols - 1 : Math.max(1, containerCols);
		if (safeColSpan >= fullThreshold) {
			sclass.append(" adtab-field-full");
		}
		if (field.getNumLines() > 1 || rowSpan > 1) {
			sclass.append(" adtab-field-multiline");
		}
		if (!Util.isEmpty(extraSclass) && LayoutValidator.isSafeSclass(extraSclass)) {
			sclass.append(" ").append(extraSclass.trim());
		}
		wrapper.setSclass(sclass.toString());

		StringBuilder style = new StringBuilder();
		style.append("--adtab-col-start: ").append(colStart != null && colStart > 0 ? colStart : "auto").append(";");
		style.append("--adtab-col-span: ").append(Math.max(1, colSpan)).append(";");
		style.append("--adtab-row-start: ").append(rowStart != null && rowStart > 0 ? rowStart : "auto").append(";");
		style.append("--adtab-row-span: ").append(rowSpan > 1 ? rowSpan : 1).append(";");
		wrapper.setStyle(style.toString());

		if (field.isHeading()) {
			LayoutUtils.addSclass("adtab-field-heading", wrapper);
			wrapper.appendChild(context.createHeadingComponent(field));
			HeadingBinding hb = new HeadingBinding(wrapper, field);
			headingBindings.add(hb);
			registerDisplayLogicDependencies(field.getDisplayLogic());
			if (rowTracker != null) {
				rowTracker.headings.add(hb);
			}
			if (sectionTracker != null) {
				sectionTracker.headings.add(hb);
			}
			return wrapper;
		}

		WEditor editor = context.getOrCreateEditor(field, update);
		if (editor == null) {
			return null;
		}

		if (editor instanceof WImageEditor) {
			LayoutUtils.addSclass("adtab-field-multiline", wrapper);
		}

		if (hasLabel) {
			Div labelDiv = new Div();
			labelDiv.setSclass("form-label adtab-field-label");
			Label label = editor.getLabel();
			labelDiv.appendChild(label);
			if (label.getDecorator() != null) {
				labelDiv.appendChild(label.getDecorator());
			}
			wrapper.appendChild(labelDiv);
		}

		Div editorDiv = new Div();
		editorDiv.setSclass("adtab-field-editor");
		editorDiv.appendChild(editor.getComponent());
		wrapper.appendChild(editorDiv);

		List<Groupbox> ownerGroupboxes = collectEnclosingGroupboxes(sectionTracker);
		FieldBinding binding = new FieldBinding(wrapper, editor, sectionTracker, ownerGroupboxes);
		fieldBindings.add(binding);
		if (rowTracker != null) {
			rowTracker.fields.add(binding);
		}
		if (sectionTracker != null) {
			sectionTracker.fields.add(binding);
		}
		return wrapper;
	}

	private List<Groupbox> collectEnclosingGroupboxes(SectionTracker sectionTracker) {
		if (sectionTracker == null) {
			return Collections.emptyList();
		}
		List<Groupbox> result = null;
		for (SectionTracker cur = sectionTracker; cur != null; cur = cur.parent) {
			if (cur.groupbox != null) {
				if (result == null) {
					result = new ArrayList<>(2);
				}
				result.add(cur.groupbox);
			}
		}
		return result != null ? result : Collections.emptyList();
	}

	private Div createGridContainer(int cols, String columnTemplate, String gap, String labelWidth, boolean flowMode) {
		Div grid = new Div();
		int safeCols = Math.max(1, Math.min(cols, LayoutValidator.MAX_COLUMNS));
		grid.setSclass((flowMode ? "adtab-cssgrid adtab-cssgrid-flow" : "adtab-cssgrid") + " adtab-cols-" + safeCols);
		StringBuilder style = new StringBuilder();
		style.append("--adtab-cols: ").append(safeCols).append(";");
		if (!Util.isEmpty(columnTemplate) && LayoutValidator.isSafeColumnTemplate(columnTemplate)) {
			style.append("--adtab-col-template: ").append(columnTemplate.trim()).append(";");
		} else {
			style.append("--adtab-col-template: initial;");
		}
		if (!Util.isEmpty(gap) && LayoutValidator.isSafeCssLength(gap)) {
			appendGapCssVars(style, gap);
		}
		if (!Util.isEmpty(labelWidth) && LayoutValidator.isSafeSingleCssLength(labelWidth)) {
			style.append("--adtab-label-width: ").append(labelWidth.trim()).append(";");
		}
		grid.setStyle(style.toString());
		return grid;
	}

	private void appendGapCssVars(StringBuilder style, String gap) {
		String trimmed = gap.trim();
		if (trimmed.indexOf('(') < 0) {
			String[] parts = trimmed.split("\\s+");
			if (parts.length == 2) {
				style.append("--adtab-row-gap: ").append(parts[0]).append(";--adtab-col-gap: ").append(parts[1]).append(";");
				return;
			}
		}
		style.append("--adtab-row-gap: ").append(trimmed).append(";--adtab-col-gap: ").append(trimmed).append(";");
	}

	private Groupbox createCollapsibleGroupbox(String title, boolean collapsed, String extraSclass,
			String stateKey, RebuildUiState previousUiState) {
		Groupbox gb = new Groupbox();
		gb.setMold("default");
		gb.setClosable(true);
		boolean open = !collapsed;
		if (stateKey != null) {
			gb.setAttribute(ATTR_LAYOUT_STATE_KEY, stateKey);
			if (previousUiState != null && previousUiState.groupboxOpenStates.containsKey(stateKey)) {
				open = previousUiState.groupboxOpenStates.get(stateKey);
			}
		}
		gb.setOpen(open);
		gb.setSclass("adtab-section " + extraSclass);
		Caption caption = new Caption(title != null ? title : "");
		caption.setSclass("adtab-collapsible-caption");
		gb.appendChild(caption);
		collapsibleGroupboxes.add(gb);
		return gb;
	}

	private Tabbox createInFlowTabbox(ADTabpanelLayoutContext context, String stateKey) {
		Tabbox tb = new Tabbox();
		tb.setSclass("adtab-fieldgroup-tabbox");
		if (stateKey != null) {
			tb.setAttribute(ATTR_LAYOUT_STATE_KEY, stateKey);
		}
		if (context.isMobile()) {
			tb.setMold("accordion");
		}
		Tabs tabs = new Tabs();
		Tabpanels tabpanels = new Tabpanels();
		tb.appendChild(tabs);
		tb.appendChild(tabpanels);
		return tb;
	}

	private void applyRootSettings(int numCols, LayoutConfig config) {
		String density = (config != null && !Util.isEmpty(config.getDensity()))
				? config.getDensity() : LayoutConfig.DENSITY_COMFORTABLE;
		LayoutUtils.addSclass("adtab-density-" + density, root);

		StringBuilder style = new StringBuilder();
		style.append("--adtab-cols: ").append(Math.max(1, numCols)).append(";");
		if (config != null) {
			if (!Util.isEmpty(config.getGap()) && LayoutValidator.isSafeCssLength(config.getGap())) {
				appendGapCssVars(style, config.getGap());
			}
			if (!Util.isEmpty(config.getLabelWidth()) && LayoutValidator.isSafeSingleCssLength(config.getLabelWidth())) {
				style.append("--adtab-label-width: ").append(config.getLabelWidth().trim()).append(";");
			}
		}
		root.setStyle(style.toString());

		if (config != null && config.getBreakpoints() != null && !config.getBreakpoints().isEmpty()) {
			int maxGridCols = Math.max(numCols, findMaxNestedGridColumns(config.getItems()));
			applyCustomBreakpoints(maxGridCols, config.getBreakpoints());
		}
	}

	private int findMaxNestedGridColumns(List<LayoutNode> nodes) {
		int max = 0;
		if (nodes == null) {
			return max;
		}
		for (LayoutNode node : nodes) {
			if (node == null) {
				continue;
			}
			if (node.getColumns() != null && node.getColumns() > max) {
				max = Math.min(node.getColumns(), LayoutValidator.MAX_COLUMNS);
			}
			int childMax = findMaxNestedGridColumns(node.getItems());
			if (childMax > max) {
				max = childMax;
			}
		}
		return max;
	}

	private void applyCustomBreakpoints(int maxGridCols, Map<String, LayoutBreakpoint> breakpoints) {
		List<Map.Entry<String, LayoutBreakpoint>> valid = new ArrayList<>();
		for (Map.Entry<String, LayoutBreakpoint> entry : breakpoints.entrySet()) {
			LayoutBreakpoint bp = entry.getValue();
			if (bp == null || bp.getMaxWidth() == null)
				continue;
			int mw = bp.getMaxWidth();
			if (mw < 100 || mw > 10000)
				continue;
			valid.add(entry);
		}
		if (valid.isEmpty()) {
			return;
		}
		// Sort largest maxWidth first so narrower breakpoints override wider ones in cascade order,
		// with key tie-breaker so equal-width breakpoints are deterministic regardless of map/JSONB order.
		valid.sort(Comparator.<Map.Entry<String, LayoutBreakpoint>>comparingInt(e -> e.getValue().getMaxWidth()).reversed()
				.thenComparing(Map.Entry::getKey, Comparator.nullsLast(Comparator.naturalOrder())));

		String scopeClass = "adtab-bp-" + BREAKPOINT_SCOPE_SEQ.incrementAndGet();
		LayoutUtils.addSclass("adtab-custom-breakpoints " + scopeClass, root);
		String prefix = ".adwindow-form-cssgrid." + scopeClass;

		StringBuilder css = new StringBuilder();
		for (Map.Entry<String, LayoutBreakpoint> entry : valid) {
			LayoutBreakpoint bp = entry.getValue();
			int mw = bp.getMaxWidth();
			// Use (max-width: Npx) and avoid '<' / '>' combinators because ZK 10's Style widget
			// passes content through DOMPurify.sanitize(), which HTML-escapes '<' and '>'.
			css.append("@container adtab-cssgrid-form (max-width: ").append(mw).append("px) {\n");
			Integer cols = bp.getColumns();
			if (cols != null && cols >= LayoutValidator.MIN_COLUMNS && cols <= LayoutValidator.MAX_COLUMNS) {
				if (cols == 1) {
					css.append(prefix).append(" .adtab-cssgrid, ")
					   .append(prefix).append(" .adtab-section { --adtab-card-padding: 0.6rem; --adtab-row-gap: 0.4rem; --adtab-col-gap: 0.5rem; }\n");
					css.append(prefix).append(" .adtab-row { display: contents; }\n");
					css.append(prefix).append(" .adtab-cssgrid { grid-template-columns: 1fr !important; }\n");
					css.append(prefix).append(" .adtab-field { grid-column: 1 / -1 !important; grid-row: auto !important; }\n");
					css.append(prefix).append(" .adtab-spacer { display: none !important; }\n");
					css.append(prefix).append(" .adtab-divider { grid-column: 1 / -1 !important; grid-row: auto !important; }\n");
					css.append(prefix).append(" .adtab-cssgrid .adtab-cssgrid, ")
					   .append(prefix).append(" .adtab-cssgrid .adtab-section, ")
					   .append(prefix).append(" .adtab-cssgrid .adtab-fieldgroup-tabbox { grid-column: 1 / -1 !important; grid-row: auto !important; }\n");
				} else if (cols < maxGridCols) {
					String widerGrids = buildWiderGridWhereSelector(cols);
					String widerInCols = buildWiderInColsWhereSelector(cols);
					css.append(prefix).append(" ").append(widerGrids).append(" .adtab-row { display: contents; }\n");
					css.append(prefix).append(" .adtab-cssgrid").append(widerGrids)
					   .append(" { grid-template-columns: repeat(").append(cols).append(", minmax(0, 1fr)) !important; }\n");
					css.append(prefix).append(" :where(.adtab-spacer, .adtab-divider, .adtab-cssgrid, .adtab-section, .adtab-fieldgroup-tabbox)")
					   .append(widerInCols).append(" { grid-column: 1 / -1 !important; grid-row: auto !important; }\n");
					if (cols <= 3) {
						css.append(prefix).append(" .adtab-field").append(widerInCols)
						   .append(" { grid-column: auto / span 1 !important; grid-row: auto !important; }\n");
						css.append(prefix).append(" .adtab-field.adtab-field-full").append(widerInCols)
						   .append(" { grid-column: 1 / -1 !important; }\n");
					} else {
						css.append(prefix).append(" .adtab-field").append(widerInCols)
						   .append(" { grid-column: auto / span var(--adtab-col-span, 1) !important; grid-row: auto !important; }\n");
						StringBuilder clampWhere = new StringBuilder(":where(.adtab-field-full");
						for (int s = cols + 1; s <= LayoutValidator.MAX_COLUMNS; s++) {
							clampWhere.append(", .adtab-span-").append(s);
						}
						clampWhere.append(")");
						css.append(prefix).append(" .adtab-field").append(widerInCols).append(clampWhere)
						   .append(" { grid-column: 1 / -1 !important; }\n");
					}
				}
			}
			String lp = bp.getLabelPlacement();
			if (LayoutConfig.LABEL_ABOVE.equals(lp)) {
				css.append(prefix).append(" .adtab-field.adtab-has-label:where(:not(.label-none)) { display: flex; flex-direction: column; align-items: stretch; gap: 0.2rem; }\n");
				css.append(prefix).append(" .adtab-field.adtab-has-label:where(:not(.label-none)) .adtab-field-label { display: block; text-align: start; padding-inline-end: 0; }\n");
				css.append(prefix).append(" .adtab-field.adtab-has-label:where(:not(.label-none)) .adtab-field-label span.z-label { font-weight: 400; font-size: smaller !important; }\n");
				css.append(prefix).append(" .adtab-field.adtab-field-offset-label { padding-inline-start: 0; }\n");
			} else if (LayoutConfig.LABEL_NONE.equals(lp)) {
				css.append(prefix).append(" .adtab-field.adtab-has-label { display: flex; flex-direction: row; align-items: center; gap: 0; }\n");
				css.append(prefix).append(" .adtab-field.adtab-has-label.adtab-field-multiline { align-items: start; }\n");
				css.append(prefix).append(" .adtab-field.adtab-has-label .adtab-field-label { display: none; }\n");
				css.append(prefix).append(" .adtab-field.adtab-field-offset-label { padding-inline-start: 0; }\n");
			} else if (LayoutConfig.LABEL_LEFT.equals(lp)) {
				css.append(prefix).append(" .adtab-field.adtab-has-label:where(:not(.label-none)) { display: grid; grid-template-columns: var(--adtab-label-width, 150px) minmax(0, 1fr); gap: 0.25rem 0.5rem; align-items: center; }\n");
				css.append(prefix).append(" .adtab-field.adtab-has-label:where(:not(.label-none)).adtab-field-multiline { align-items: start; }\n");
				css.append(prefix).append(" .adtab-field.adtab-has-label:where(:not(.label-none)) .adtab-field-label { display: block; text-align: end; padding-inline-end: 0.25rem; }\n");
				css.append(prefix).append(" .adtab-field.adtab-has-label:where(:not(.label-none)) .adtab-field-label span.z-label { font-weight: inherit; font-size: inherit !important; }\n");
				css.append(prefix).append(" .adtab-field.adtab-field-offset-label { padding-inline-start: calc(var(--adtab-label-width, 150px) + 0.5rem); }\n");
			}
			css.append("}\n");
		}

		Style styleComp = new Style();
		styleComp.setContent(css.toString());
		root.appendChild(styleComp);
	}

	private String buildWiderGridWhereSelector(int cols) {
		StringBuilder sb = new StringBuilder(":where(");
		for (int c = cols + 1; c <= LayoutValidator.MAX_COLUMNS; c++) {
			if (c > cols + 1) {
				sb.append(", ");
			}
			sb.append(".adtab-cols-").append(c);
		}
		sb.append(")");
		return sb.toString();
	}

	private String buildWiderInColsWhereSelector(int cols) {
		StringBuilder sb = new StringBuilder(":where(");
		for (int c = cols + 1; c <= LayoutValidator.MAX_COLUMNS; c++) {
			if (c > cols + 1) {
				sb.append(", ");
			}
			sb.append(".adtab-in-cols-").append(c);
		}
		sb.append(")");
		return sb.toString();
	}

	private void applyNodeClassesAndSpan(HtmlBasedComponent comp, LayoutNode node, int parentCols) {
		applyNodeClassesAndSpan(comp, node, parentCols, false);
	}

	private void applyNodeClassesAndSpan(HtmlBasedComponent comp, LayoutNode node, int parentCols, boolean defaultFullWidth) {
		LayoutUtils.addSclass("adtab-in-cols-" + Math.max(1, parentCols), comp);
		if (!Util.isEmpty(node.getSclass()) && LayoutValidator.isSafeSclass(node.getSclass())) {
			LayoutUtils.addSclass(node.getSclass().trim(), comp);
		}
		Integer rawColStart = node.getColStart();
		Integer colStart = (rawColStart != null && rawColStart > 0) ? Math.min(rawColStart, parentCols) : null;
		int maxSpan = colStart != null ? Math.max(1, parentCols - colStart + 1) : parentCols;
		Integer colSpan = node.getColSpan() != null ? Math.min(Math.max(1, node.getColSpan()), maxSpan) : null;
		Integer rowSpan = node.getRowSpan();
		if (defaultFullWidth && colStart == null && colSpan == null) {
			appendInlineStyle(comp, "grid-column: 1 / -1;");
			if (rowSpan != null && rowSpan > 1) {
				appendInlineStyle(comp, "grid-row: span " + rowSpan + ";");
			}
		} else if (colStart != null || colSpan != null || rowSpan != null) {
			setGridSpanStyle(comp, colStart, colSpan, rowSpan);
		}
	}

	private void setGridSpanStyle(HtmlBasedComponent comp, Integer colStart, Integer colSpan, Integer rowSpan) {
		StringBuilder sb = new StringBuilder();
		if (colStart != null || colSpan != null) {
			String start = (colStart != null && colStart > 0) ? String.valueOf(colStart) : "auto";
			int span = (colSpan != null && colSpan > 0) ? colSpan : 1;
			sb.append("grid-column: ").append(start).append(" / span ").append(span).append(";");
		}
		if (rowSpan != null && rowSpan > 1) {
			sb.append("grid-row: span ").append(rowSpan).append(";");
		}
		appendInlineStyle(comp, sb.toString());
	}

	private void appendInlineStyle(HtmlBasedComponent comp, String extra) {
		if (Util.isEmpty(extra))
			return;
		String current = comp.getStyle();
		if (Util.isEmpty(current)) {
			comp.setStyle(extra);
		} else {
			comp.setStyle(current.endsWith(";") ? current + extra : current + ";" + extra);
		}
	}

	private boolean shouldPaintLabel(GridField field) {
		return !(field.isHeading()
				|| field.getDisplayType() == DisplayType.Button
				|| field.getDisplayType() == DisplayType.YesNo
				|| field.isFieldOnly());
	}

	private String resolveDefaultLabelPlacement(ADTabpanelLayoutContext context, LayoutConfig config) {
		if (config != null && !Util.isEmpty(config.getLabelPlacement())) {
			return config.getLabelPlacement();
		}
		return context.isLabelAboveInput() ? LayoutConfig.LABEL_ABOVE : LayoutConfig.LABEL_LEFT;
	}

	private String resolveFieldLabelPlacement(GridField field, String nodeOverride,
			String containerDefault, boolean paintLabel) {
		if (!paintLabel) {
			return LayoutConfig.LABEL_NONE;
		}
		if (!Util.isEmpty(nodeOverride)) {
			return nodeOverride;
		}
		String fieldOverride = LayoutConfig.mapLabelPlacementCode(field.getLabelPlacement());
		if (!Util.isEmpty(fieldOverride)) {
			return fieldOverride;
		}
		return !Util.isEmpty(containerDefault) ? containerDefault : LayoutConfig.LABEL_LEFT;
	}

	private String translateTitle(String title) {
		if (Util.isEmpty(title))
			return title;
		if (title.indexOf('@') >= 0) {
			return Msg.parseTranslation(Env.getCtx(), title);
		}
		return title;
	}

	private void enforceAccordionExclusivity(Groupbox opened, List<Groupbox> siblings) {
		for (Groupbox other : siblings) {
			if (other != opened && other.isOpen()) {
				other.setOpen(false);
			}
		}
	}

	private void registerDisplayLogicDependencies(String displayLogic) {
		if (Util.isEmpty(displayLogic, true))
			return;
		ArrayList<String> deps = new ArrayList<>();
		Evaluator.parseDepends(deps, displayLogic);
		for (String dep : deps) {
			if (!Util.isEmpty(dep, true)) {
				displayLogicDependencies.add(dep.trim().toLowerCase(Locale.ROOT));
			}
		}
	}

	@Override
	public boolean hasDynamicDisplayDependency(String columnName) {
		if (Util.isEmpty(columnName) || displayLogicDependencies.isEmpty())
			return false;
		return displayLogicDependencies.contains(columnName.trim().toLowerCase(Locale.ROOT));
	}

	// =========================================================================
	// Dynamic Display (visibility & mandatory auto-expand)
	// =========================================================================

	@Override
	public void dynamicDisplay(ADTabpanelLayoutContext context, int col) {
		if (root == null)
			return;

		// Track groupboxes that were closed before dynamicDisplay
		List<Groupbox> collapsed = new ArrayList<>();
		for (Groupbox gb : collapsibleGroupboxes) {
			if (!gb.isOpen()) {
				collapsed.add(gb);
			}
		}

		// 1. Sync each .adtab-field wrapper to its WEditor visibility
		for (FieldBinding fb : fieldBindings) {
			boolean visible = fb.editor.isVisible();
			if (fb.wrapper.isVisible() != visible) {
				fb.wrapper.setVisible(visible);
			}
		}

		// 1b. Sync heading fields (no WEditor) against GridField display logic
		for (HeadingBinding hb : headingBindings) {
			boolean visible = hb.field.isDisplayed(true);
			if (hb.wrapper.isVisible() != visible) {
				hb.wrapper.setVisible(visible);
			}
		}

		// 2. Hide relational rows whose fields and headings are all hidden
		for (RowTracker rt : rowTrackers) {
			if (rt.fields.isEmpty() && rt.headings.isEmpty())
				continue;
			boolean anyVisible = false;
			for (FieldBinding fb : rt.fields) {
				if (fb.wrapper.isVisible()) {
					anyVisible = true;
					break;
				}
			}
			if (!anyVisible) {
				for (HeadingBinding hb : rt.headings) {
					if (hb.wrapper.isVisible()) {
						anyVisible = true;
						break;
					}
				}
			}
			if (rt.rowDiv.isVisible() != anyVisible) {
				rt.rowDiv.setVisible(anyVisible);
			}
		}

		// 3. Evaluate sections and tabboxes bottom-up (reverse creation order so nested tabboxes & sections update before parents)
		Evaluatee evaluatee = context.getTabpanel();
		for (int i = visibilityTargets.size() - 1; i >= 0; i--) {
			Object target = visibilityTargets.get(i);
			if (target instanceof SectionTracker st) {
				boolean visible = evaluateSectionVisibility(st, evaluatee);
				st.evaluatedVisible = visible;
				if (st.container.isVisible() != visible) {
					st.container.setVisible(visible);
				}
			} else if (target instanceof TabboxTracker tbt) {
				evaluateTabboxVisibility(tbt, evaluatee);
			}
		}

		// 4. Expand enclosing groupboxes for visible unfilled mandatory fields in eligible (visible) sections
		Set<Groupbox> mandatoryGroupboxes = Collections.newSetFromMap(new IdentityHashMap<>());
		for (FieldBinding fb : fieldBindings) {
			if (!fb.wrapper.isVisible() || fb.ownerGroupboxes.isEmpty() || !fb.editor.isMandatoryStyle()) {
				continue;
			}
			if (!isSectionChainVisible(fb.ownerSection)) {
				continue;
			}
			mandatoryGroupboxes.addAll(fb.ownerGroupboxes);
		}

		Set<List<Groupbox>> exclusiveAccordionsOpened = Collections.newSetFromMap(new IdentityHashMap<>());
		for (FieldBinding fb : fieldBindings) {
			if (!fb.wrapper.isVisible() || fb.ownerGroupboxes.isEmpty() || !fb.editor.isMandatoryStyle()) {
				continue;
			}
			if (!isSectionChainVisible(fb.ownerSection)) {
				continue;
			}
			for (Groupbox gb : fb.ownerGroupboxes) {
				List<Groupbox> siblings = exclusiveAccordionSiblings.get(gb);
				if (siblings != null) {
					if (exclusiveAccordionsOpened.contains(siblings)) {
						continue;
					}
					Groupbox openMandatorySibling = findOpenVisibleMandatorySibling(siblings, mandatoryGroupboxes);
					if (openMandatorySibling != null) {
						exclusiveAccordionsOpened.add(siblings);
						collapsed.remove(openMandatorySibling);
						continue;
					}
					if (!gb.isOpen()) {
						gb.setOpen(true);
					}
					enforceAccordionExclusivity(gb, siblings);
					exclusiveAccordionsOpened.add(siblings);
					collapsed.remove(gb);
				} else {
					if (!gb.isOpen()) {
						gb.setOpen(true);
					}
					collapsed.remove(gb);
				}
			}
		}

		// Restore user-collapsed groupboxes that did not require mandatory expansion
		for (Groupbox gb : collapsed) {
			gb.setOpen(false);
		}
	}

	@Override
	public void revealEditor(WEditor editor) {
		if (editor == null || editor.getComponent() == null || root == null || !editor.isVisible()) {
			return;
		}
		// Pass 1: verify editor and its ancestor chain are eligible to become visible
		Component parent = editor.getComponent().getParent();
		while (parent != null && parent != root) {
			if (parent instanceof Tabpanel tp) {
				// ZK Tabpanel.isVisible() returns super.isVisible() && isSelected(), so check
				// the linked tab's visibility instead of rejecting unselected tabs here.
				org.zkoss.zul.Tab tab = tp.getLinkedTab();
				if (tab == null || !tab.isVisible()) {
					return;
				}
			} else if (!parent.isVisible()) {
				return;
			}
			parent = parent.getParent();
		}
		if (parent != root || !root.isVisible()) {
			return;
		}
		// Pass 2: open collapsed collapsible/accordion groupboxes and select unselected tabs
		parent = editor.getComponent().getParent();
		while (parent != null && parent != root) {
			if (parent instanceof Groupbox gb) {
				if (!gb.isOpen()) {
					gb.setOpen(true);
				}
				List<Groupbox> siblings = exclusiveAccordionSiblings.get(gb);
				if (siblings != null) {
					enforceAccordionExclusivity(gb, siblings);
				}
			} else if (parent instanceof Tabpanel tp) {
				org.zkoss.zul.Tab tab = tp.getLinkedTab();
				if (tab != null && !tab.isSelected()) {
					tab.setSelected(true);
				}
			}
			parent = parent.getParent();
		}
	}

	private Groupbox findOpenVisibleMandatorySibling(List<Groupbox> siblings, Set<Groupbox> mandatoryGroupboxes) {
		for (Groupbox sibling : siblings) {
			if (sibling.isVisible() && sibling.isOpen() && mandatoryGroupboxes.contains(sibling)) {
				return sibling;
			}
		}
		return null;
	}

	private boolean isSectionChainVisible(SectionTracker section) {
		for (SectionTracker cur = section; cur != null; cur = cur.parent) {
			if (!cur.evaluatedVisible) {
				return false;
			}
		}
		return true;
	}

	private void evaluateTabboxVisibility(TabboxTracker tbt, Evaluatee evaluatee) {
		boolean logicOk = Util.isEmpty(tbt.displayLogic) || evaluatee == null
				|| Evaluator.evaluateLogic(evaluatee, tbt.displayLogic);
		Tab firstVisibleTab = null;
		boolean selectedTabEligible = false;
		boolean anyTabVisible = false;

		for (TabTracker tt : tbt.tabs) {
			boolean tabVisible = logicOk && tt.section.evaluatedVisible;
			if (!logicOk) {
				tt.section.evaluatedVisible = false;
			}
			if (tt.tab.isVisible() != tabVisible) {
				tt.tab.setVisible(tabVisible);
			}
			if (tabVisible) {
				anyTabVisible = true;
				if (firstVisibleTab == null) {
					firstVisibleTab = tt.tab;
				}
				if (tt.tab.isSelected()) {
					selectedTabEligible = true;
				}
			}
		}

		if (!selectedTabEligible && firstVisibleTab != null) {
			tbt.tabbox.setSelectedTab(firstVisibleTab);
		}
		boolean tbVisible = logicOk && anyTabVisible;
		if (tbt.tabbox.isVisible() != tbVisible) {
			tbt.tabbox.setVisible(tbVisible);
		}
	}

	private boolean evaluateSectionVisibility(SectionTracker st, Evaluatee evaluatee) {
		if (!Util.isEmpty(st.displayLogic) && evaluatee != null
				&& !Evaluator.evaluateLogic(evaluatee, st.displayLogic)) {
			return false;
		}
		if (st.fields.isEmpty() && st.headings.isEmpty() && st.childSections.isEmpty()
				&& st.rows.isEmpty() && st.childTabboxes.isEmpty()) {
			return st.hasStaticContent;
		}
		for (FieldBinding fb : st.fields) {
			if (fb.wrapper.isVisible())
				return true;
		}
		for (HeadingBinding hb : st.headings) {
			if (hb.wrapper.isVisible())
				return true;
		}
		for (RowTracker rt : st.rows) {
			if (rt.rowDiv.isVisible())
				return true;
		}
		for (SectionTracker child : st.childSections) {
			if (child.evaluatedVisible)
				return true;
		}
		for (TabboxTracker tbt : st.childTabboxes) {
			if (tbt.tabbox.isVisible())
				return true;
		}
		return false;
	}

	// =========================================================================
	// Internal tracking structures
	// =========================================================================

	private static class RelationalBucket {
		final String groupName;
		final String groupType;
		final boolean collapsedByDefault;
		final List<GridField> fields = new ArrayList<>();

		RelationalBucket(String groupName, String groupType, boolean collapsedByDefault) {
			this.groupName = groupName;
			this.groupType = groupType;
			this.collapsedByDefault = collapsedByDefault;
		}
	}

	private static class FieldBinding {
		final Div wrapper;
		final WEditor editor;
		final SectionTracker ownerSection;
		final List<Groupbox> ownerGroupboxes;

		FieldBinding(Div wrapper, WEditor editor, SectionTracker ownerSection, List<Groupbox> ownerGroupboxes) {
			this.wrapper = wrapper;
			this.editor = editor;
			this.ownerSection = ownerSection;
			this.ownerGroupboxes = ownerGroupboxes;
		}
	}

	private static class HeadingBinding {
		final Div wrapper;
		final GridField field;

		HeadingBinding(Div wrapper, GridField field) {
			this.wrapper = wrapper;
			this.field = field;
		}
	}

	private static class RowTracker {
		final Div rowDiv;
		final List<FieldBinding> fields = new ArrayList<>();
		final List<HeadingBinding> headings = new ArrayList<>();

		RowTracker(Div rowDiv) {
			this.rowDiv = rowDiv;
		}
	}

	private static class SectionTracker {
		final Component container;
		final Groupbox groupbox;
		final String displayLogic;
		final SectionTracker parent;
		final List<FieldBinding> fields = new ArrayList<>();
		final List<HeadingBinding> headings = new ArrayList<>();
		final List<RowTracker> rows = new ArrayList<>();
		final List<SectionTracker> childSections = new ArrayList<>();
		final List<TabboxTracker> childTabboxes = new ArrayList<>();
		boolean evaluatedVisible = true;
		boolean hasStaticContent = false;

		SectionTracker(Component container, Groupbox groupbox, String displayLogic, SectionTracker parent) {
			this.container = container;
			this.groupbox = groupbox;
			this.displayLogic = displayLogic;
			this.parent = parent;
		}
	}

	private static class TabTracker {
		final Tab tab;
		final SectionTracker section;

		TabTracker(Tab tab, SectionTracker section) {
			this.tab = tab;
			this.section = section;
		}
	}

	private static class TabboxTracker {
		final Tabbox tabbox;
		final List<TabTracker> tabs = new ArrayList<>();
		String displayLogic;

		TabboxTracker(Tabbox tabbox) {
			this.tabbox = tabbox;
		}
	}

	private static class RebuildUiState {
		final Map<String, Boolean> groupboxOpenStates = new HashMap<>();
		final Map<String, String> selectedTabs = new HashMap<>();
	}

	private static class RemainingPlaceholder {
		final Div grid;
		final int columns;
		final String labelPlacement;
		final SectionTracker sectionTracker;

		RemainingPlaceholder(Div grid, int columns, String labelPlacement, SectionTracker sectionTracker) {
			this.grid = grid;
			this.columns = columns;
			this.labelPlacement = labelPlacement;
			this.sectionTracker = sectionTracker;
		}
	}
}

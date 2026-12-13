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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
import org.compiere.model.TabLayoutConfig;
import org.compiere.model.TabLayoutNode;
import org.compiere.model.TabLayoutValidator;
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

	private Div root;
	private TabLayoutConfig overrideConfig;
	private List<FieldBinding> fieldBindings = new ArrayList<>();
	private List<RowTracker> rowTrackers = new ArrayList<>();
	private List<SectionTracker> sectionTrackers = new ArrayList<>();
	private List<TabboxTracker> tabboxTrackers = new ArrayList<>();
	private List<Groupbox> collapsibleGroupboxes = new ArrayList<>();

	/**
	 * Default constructor
	 */
	public CssGridTabpanelLayout() {
	}

	/**
	 * Constructor with an explicit {@link TabLayoutConfig} override (used for live previews in WTabEditor).
	 * @param overrideConfig optional config override
	 */
	public CssGridTabpanelLayout(TabLayoutConfig overrideConfig) {
		this.overrideConfig = overrideConfig;
	}

	/**
	 * Set an explicit {@link TabLayoutConfig} override (used for live previews).
	 * @param overrideConfig layout config override
	 */
	public void setOverrideConfig(TabLayoutConfig overrideConfig) {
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
	public void buildLayout(ADTabpanelLayoutContext context, boolean update) {
		if (root == null) {
			init(context);
		}
		root.getChildren().clear();
		root.setSclass("adwindow-form adwindow-form-cssgrid");
		root.setStyle("");
		fieldBindings.clear();
		rowTrackers.clear();
		sectionTrackers.clear();
		tabboxTrackers.clear();
		collapsibleGroupboxes.clear();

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
		TabLayoutConfig jsonConfig = overrideConfig;
		if (jsonConfig == null && gridTab != null && !Util.isEmpty(gridTab.getLayoutConfig(), true)) {
			TabLayoutValidator.ValidationResult result = TabLayoutValidator.validate(gridTab.getLayoutConfig());
			if (result.isValid()) {
				jsonConfig = result.getConfig();
			} else {
				log.log(Level.WARNING, "Invalid LayoutConfig on AD_Tab_ID=" + gridTab.getAD_Tab_ID()
						+ " (" + result.getErrorMessage() + "); falling back to relational CSS Grid mode");
			}
		}

		if (jsonConfig != null && jsonConfig.getItems() != null && !jsonConfig.getItems().isEmpty()) {
			buildJsonLayout(context, displayedFields, jsonConfig, update);
		} else {
			buildRelationalLayout(context, displayedFields, jsonConfig, update);
		}
	}

	// =========================================================================
	// Relational Hybrid CSS Grid Mode
	// =========================================================================

	private void buildRelationalLayout(ADTabpanelLayoutContext context, List<GridField> displayedFields,
			TabLayoutConfig baseSettings, boolean update) {
		int numCols = context.getNumColumns();
		if (numCols <= 0) {
			numCols = 6;
		}
		if (baseSettings != null && baseSettings.getColumns() != null && baseSettings.getColumns() > 0) {
			numCols = baseSettings.getColumns();
		}

		String defaultLabelPlacement = resolveDefaultLabelPlacement(context, baseSettings);
		applyRootSettings(numCols, baseSettings);
		LayoutUtils.addSclass("adtab-mode-relational", root);

		// Partition displayed fields into sequential section buckets by AD_FieldGroup
		List<RelationalBucket> buckets = partitionIntoBuckets(displayedFields);

		Tabbox activeTabbox = null;
		TabboxTracker activeTabboxTracker = null;
		Div activeAccordion = null;
		SectionTracker activeAccordionTracker = null;

		for (RelationalBucket bucket : buckets) {
			if (X_AD_FieldGroup.FIELDGROUPTYPE_Tab.equals(bucket.groupType)) {
				activeAccordion = null;
				activeAccordionTracker = null;
				if (activeTabbox == null) {
					activeTabbox = createInFlowTabbox(context);
					root.appendChild(activeTabbox);
					activeTabboxTracker = new TabboxTracker(activeTabbox);
					tabboxTrackers.add(activeTabboxTracker);
				}
				Tab tab = new Tab(bucket.groupName);
				activeTabbox.getTabs().appendChild(tab);
				Tabpanel tp = new Tabpanel();
				tp.setSclass("adtab-fieldgroup-tabpanel");
				activeTabbox.getTabpanels().appendChild(tp);

				Div grid = createGridContainer(numCols, null, null, null, false);
				tp.appendChild(grid);

				SectionTracker tabSection = new SectionTracker(tp, null, null);
				populateRelationalGrid(context, grid, bucket.fields, numCols, defaultLabelPlacement, update, tabSection);
				sectionTrackers.add(tabSection);
				activeTabboxTracker.tabs.add(new TabTracker(tab, tabSection));
				continue;
			}

			// Leaving tab group sequence
			activeTabbox = null;
			activeTabboxTracker = null;

			if (X_AD_FieldGroup.FIELDGROUPTYPE_Accordion.equals(bucket.groupType)) {
				if (activeAccordion == null) {
					activeAccordion = new Div();
					activeAccordion.setSclass("adtab-accordion");
					root.appendChild(activeAccordion);
					activeAccordionTracker = new SectionTracker(activeAccordion, null, null);
					sectionTrackers.add(activeAccordionTracker);
				}
				Groupbox gb = createCollapsibleGroupbox(bucket.groupName, bucket.collapsedByDefault, "adtab-section-accordion-item");
				activeAccordion.appendChild(gb);
				Div grid = createGridContainer(numCols, null, null, null, false);
				gb.appendChild(grid);

				SectionTracker itemTracker = new SectionTracker(gb, gb, null);
				populateRelationalGrid(context, grid, bucket.fields, numCols, defaultLabelPlacement, update, itemTracker);
				sectionTrackers.add(itemTracker);
				activeAccordionTracker.childSections.add(itemTracker);
				continue;
			}

			// Leaving accordion sequence
			activeAccordion = null;
			activeAccordionTracker = null;

			if (Util.isEmpty(bucket.groupName) || X_AD_FieldGroup.FIELDGROUPTYPE_DoNothing.equals(bucket.groupType)) {
				Div grid = createGridContainer(numCols, null, null, null, false);
				root.appendChild(grid);
				SectionTracker tracker = new SectionTracker(grid, null, null);
				populateRelationalGrid(context, grid, bucket.fields, numCols, defaultLabelPlacement, update, tracker);
				sectionTrackers.add(tracker);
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

				Div grid = createGridContainer(numCols, null, null, null, false);
				section.appendChild(grid);
				root.appendChild(section);

				SectionTracker tracker = new SectionTracker(section, null, null);
				populateRelationalGrid(context, grid, bucket.fields, numCols, defaultLabelPlacement, update, tracker);
				sectionTrackers.add(tracker);
			} else if (X_AD_FieldGroup.FIELDGROUPTYPE_Card.equals(bucket.groupType)) {
				Div card = new Div();
				card.setSclass("adtab-section adtab-section-card");
				Div header = new Div();
				header.setSclass("adtab-section-card-header");
				header.appendChild(new Label(bucket.groupName));
				card.appendChild(header);

				Div body = new Div();
				body.setSclass("adtab-section-card-body");
				Div grid = createGridContainer(numCols, null, null, null, false);
				body.appendChild(grid);
				card.appendChild(body);
				root.appendChild(card);

				SectionTracker tracker = new SectionTracker(card, null, null);
				populateRelationalGrid(context, grid, bucket.fields, numCols, defaultLabelPlacement, update, tracker);
				sectionTrackers.add(tracker);
			} else {
				// Collapse (default)
				Groupbox gb = createCollapsibleGroupbox(bucket.groupName, bucket.collapsedByDefault, "adtab-section-collapsible");
				Div grid = createGridContainer(numCols, null, null, null, false);
				gb.appendChild(grid);
				root.appendChild(gb);

				SectionTracker tracker = new SectionTracker(gb, gb, null);
				populateRelationalGrid(context, grid, bucket.fields, numCols, defaultLabelPlacement, update, tracker);
				sectionTrackers.add(tracker);
			}
		}
	}

	private List<RelationalBucket> partitionIntoBuckets(List<GridField> fields) {
		List<RelationalBucket> buckets = new ArrayList<>();
		RelationalBucket current = null;
		String currentGroupName = null;

		for (GridField field : fields) {
			String fg = field.getFieldGroup();
			String fgType = field.getFieldGroupType();

			if (!Util.isEmpty(fg) && !fg.equals(currentGroupName)
					&& !X_AD_FieldGroup.FIELDGROUPTYPE_DoNothing.equals(fgType)) {
				currentGroupName = fg;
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
				actualxpos = colStart + clampedSpan - 1;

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
			int rawSpan = field.getColumnSpan() > 0 ? field.getColumnSpan() : 2;
			int totalSpan = computeRelationalSpan(rawSpan, paintLabel, placement, numCols);

			if (currentRowDiv == null || xpos <= actualxpos) {
				currentRowDiv = new Div();
				currentRowDiv.setSclass("adtab-row");
				grid.appendChild(currentRowDiv);
				currentRowTracker = new RowTracker(currentRowDiv);
				rowTrackers.add(currentRowTracker);
				sectionTracker.rows.add(currentRowTracker);
				actualxpos = 0;
			}

			int colStart = Math.min(xpos, numCols);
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
		int total = (paintLabel && TabLayoutConfig.LABEL_LEFT.equals(placement))
				? rawSpan + 1
				: rawSpan;
		return Math.max(1, Math.min(total, numCols));
	}

	// =========================================================================
	// Structured JSON LayoutConfig Mode
	// =========================================================================

	private void buildJsonLayout(ADTabpanelLayoutContext context, List<GridField> displayedFields,
			TabLayoutConfig config, boolean update) {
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
		Set<String> placedColumns = new HashSet<>();
		List<RemainingPlaceholder> remainingPlaceholders = new ArrayList<>();

		Div rootGrid = createGridContainer(rootCols, config.getColumnTemplate(), config.getGap(), config.getLabelWidth(), true);
		root.appendChild(rootGrid);

		SectionTracker rootTracker = new SectionTracker(rootGrid, null, null);
		sectionTrackers.add(rootTracker);

		for (TabLayoutNode item : config.getItems()) {
			renderJsonNode(context, rootGrid, item, rootCols, defaultLabelPlacement, config.getLabelWidth(),
					displayedFields, fieldsByColumn, placedColumns, remainingPlaceholders, update, rootTracker);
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
					int span = Math.min(Math.max(1, field.getColumnSpan() > 0 ? field.getColumnSpan() : 2), ph.columns);
					Div fw = buildFieldItem(context, field, placement, null, span, null, field.getRowSpan(),
							ph.columns, null, update, ph.sectionTracker, null);
					if (fw != null) {
						ph.grid.appendChild(fw);
					}
				}
			} else if (!TabLayoutConfig.UNREFERENCED_HIDE.equalsIgnoreCase(config.getUnreferencedFields())) {
				// Safe default ("append"): append unreferenced fields in a responsive grid at the bottom
				Div fallbackGrid = createGridContainer(rootCols, null, config.getGap(), config.getLabelWidth(), true);
				LayoutUtils.addSclass("adtab-unreferenced-grid", fallbackGrid);
				setGridSpanStyle(fallbackGrid, null, rootCols, null);
				rootGrid.appendChild(fallbackGrid);
				SectionTracker fallbackTracker = new SectionTracker(fallbackGrid, null, null);
				sectionTrackers.add(fallbackTracker);
				rootTracker.childSections.add(fallbackTracker);

				for (GridField field : unplacedFields) {
					boolean paintLabel = shouldPaintLabel(field);
					String placement = resolveFieldLabelPlacement(field, null, defaultLabelPlacement, paintLabel);
					int span = Math.min(Math.max(1, field.getColumnSpan() > 0 ? field.getColumnSpan() : 2), rootCols);
					Div fw = buildFieldItem(context, field, placement, null, span, null, field.getRowSpan(),
							rootCols, null, update, fallbackTracker, null);
					if (fw != null) {
						fallbackGrid.appendChild(fw);
					}
				}
			}
		}
	}

	private void renderJsonNode(ADTabpanelLayoutContext context, Component parent, TabLayoutNode node,
			int parentCols, String inheritedLabelPlacement, String inheritedLabelWidth,
			List<GridField> allDisplayedFields, Map<String, GridField> fieldsByColumn,
			Set<String> placedColumns, List<RemainingPlaceholder> remainingPlaceholders,
			boolean update, SectionTracker parentSection) {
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
			case TabLayoutNode.TYPE_GRID: {
				Div grid = createGridContainer(nodeCols, node.getColumnTemplate(), node.getGap(), effectiveLabelWidth, true);
				applyNodeClassesAndSpan(grid, node, parentCols);
				parent.appendChild(grid);

				SectionTracker tracker = new SectionTracker(grid, null, node.getDisplayLogic());
				sectionTrackers.add(tracker);
				parentSection.childSections.add(tracker);

				if (node.getItems() != null) {
					for (TabLayoutNode child : node.getItems()) {
						renderJsonNode(context, grid, child, nodeCols, effectiveLabelPlacement, effectiveLabelWidth,
								allDisplayedFields, fieldsByColumn, placedColumns, remainingPlaceholders, update, tracker);
					}
				}
				break;
			}
			case TabLayoutNode.TYPE_SECTION: {
				String variant = Util.isEmpty(node.getVariant()) ? TabLayoutNode.VARIANT_PLAIN : node.getVariant();
				renderJsonSection(context, parent, node, variant, translatedTitle, parentCols, nodeCols,
						effectiveLabelPlacement, effectiveLabelWidth, allDisplayedFields, fieldsByColumn,
						placedColumns, remainingPlaceholders, update, parentSection);
				break;
			}
			case TabLayoutNode.TYPE_TABS: {
				Tabbox tb = createInFlowTabbox(context);
				applyNodeClassesAndSpan(tb, node, parentCols);
				parent.appendChild(tb);

				TabboxTracker tbTracker = new TabboxTracker(tb);
				tbTracker.displayLogic = node.getDisplayLogic();
				tabboxTrackers.add(tbTracker);

				if (node.getItems() != null) {
					for (TabLayoutNode child : node.getItems()) {
						if (child == null || !TabLayoutNode.TYPE_TAB.equals(child.getType()))
							continue;
						String tabTitle = translateTitle(child.getTitle());
						Tab tab = new Tab(tabTitle != null ? tabTitle : "");
						tb.getTabs().appendChild(tab);
						Tabpanel tp = new Tabpanel();
						tp.setSclass("adtab-fieldgroup-tabpanel");
						tb.getTabpanels().appendChild(tp);

						int tabCols = child.getColumns() != null && child.getColumns() > 0 ? child.getColumns() : nodeCols;
						String tabLabelPlacement = !Util.isEmpty(child.getLabelPlacement())
								? child.getLabelPlacement() : effectiveLabelPlacement;
						String tabLabelWidth = !Util.isEmpty(child.getLabelWidth())
								? child.getLabelWidth() : effectiveLabelWidth;

						Div tabGrid = createGridContainer(tabCols, child.getColumnTemplate(), child.getGap(), tabLabelWidth, true);
						tp.appendChild(tabGrid);

						SectionTracker tabSection = new SectionTracker(tp, null, child.getDisplayLogic());
						sectionTrackers.add(tabSection);
						tbTracker.tabs.add(new TabTracker(tab, tabSection));

						if (child.getItems() != null) {
							for (TabLayoutNode tabChild : child.getItems()) {
								renderJsonNode(context, tabGrid, tabChild, tabCols, tabLabelPlacement, tabLabelWidth,
										allDisplayedFields, fieldsByColumn, placedColumns, remainingPlaceholders, update, tabSection);
							}
						}
					}
				}
				break;
			}
			case TabLayoutNode.TYPE_FIELD: {
				if (Util.isEmpty(node.getColumnName()))
					return;
				String key = node.getColumnName().toLowerCase(Locale.ROOT);
				GridField field = fieldsByColumn.get(key);
				if (field == null)
					return;
				placedColumns.add(key);

				boolean paintLabel = shouldPaintLabel(field);
				String placement = resolveFieldLabelPlacement(field, node.getLabelPlacement(), effectiveLabelPlacement, paintLabel);
				int span = node.getColSpan() != null && node.getColSpan() > 0
						? Math.min(node.getColSpan(), parentCols)
						: Math.min(Math.max(1, field.getColumnSpan() > 0 ? field.getColumnSpan() : 2), parentCols);
				int rowSpan = node.getRowSpan() != null && node.getRowSpan() > 0
						? node.getRowSpan()
						: field.getRowSpan();

				Div fw = buildFieldItem(context, field, placement, node.getColStart(), span, null, rowSpan,
						parentCols, node.getSclass(), update, parentSection, null);
				if (fw != null) {
					if (!Util.isEmpty(node.getLabelWidth()) && TabLayoutValidator.isSafeCssLength(node.getLabelWidth())) {
						appendInlineStyle(fw, "--adtab-label-width: " + node.getLabelWidth().trim() + ";");
					}
					parent.appendChild(fw);
				}
				break;
			}
			case TabLayoutNode.TYPE_FIELD_GROUP: {
				List<GridField> matched = findFieldsForGroup(allDisplayedFields, node.getFieldGroupUU(),
						node.getFieldGroup(), placedColumns);
				if (matched.isEmpty())
					return;

				for (GridField field : matched) {
					placedColumns.add(field.getColumnName().toLowerCase(Locale.ROOT));
					boolean paintLabel = shouldPaintLabel(field);
					String placement = resolveFieldLabelPlacement(field, node.getLabelPlacement(), effectiveLabelPlacement, paintLabel);
					int rawSpan = field.getColumnSpan() > 0 ? field.getColumnSpan() : 2;
					int span = Math.min(computeRelationalSpan(rawSpan, paintLabel, placement, parentCols), parentCols);
					Div fw = buildFieldItem(context, field, placement, null, span, null, field.getRowSpan(),
							parentCols, null, update, parentSection, null);
					if (fw != null) {
						parent.appendChild(fw);
					}
				}
				break;
			}
			case TabLayoutNode.TYPE_REMAINING: {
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
				applyNodeClassesAndSpan(container, node, parentCols);
				parent.appendChild(container);

				SectionTracker remTracker = new SectionTracker(container, null, node.getDisplayLogic());
				sectionTrackers.add(remTracker);
				parentSection.childSections.add(remTracker);
				remainingPlaceholders.add(new RemainingPlaceholder(remGrid, nodeCols, effectiveLabelPlacement, remTracker));
				break;
			}
			case TabLayoutNode.TYPE_SPACER: {
				Div spacer = new Div();
				spacer.setSclass("adtab-spacer");
				applyNodeClassesAndSpan(spacer, node, parentCols);
				parent.appendChild(spacer);
				break;
			}
			case TabLayoutNode.TYPE_DIVIDER: {
				Separator sep = new Separator();
				sep.setBar(true);
				sep.setSclass("adtab-divider");
				applyNodeClassesAndSpan(sep, node, parentCols);
				parent.appendChild(sep);
				break;
			}
			default:
				break;
		}
	}

	private void renderJsonSection(ADTabpanelLayoutContext context, Component parent, TabLayoutNode node,
			String variant, String translatedTitle, int parentCols, int nodeCols,
			String effectiveLabelPlacement, String effectiveLabelWidth,
			List<GridField> allDisplayedFields, Map<String, GridField> fieldsByColumn,
			Set<String> placedColumns, List<RemainingPlaceholder> remainingPlaceholders,
			boolean update, SectionTracker parentSection) {

		if (TabLayoutNode.VARIANT_ACCORDION.equals(variant)) {
			Div accordion = new Div();
			accordion.setSclass("adtab-section adtab-accordion");
			applyNodeClassesAndSpan(accordion, node, parentCols);
			parent.appendChild(accordion);

			SectionTracker accTracker = new SectionTracker(accordion, null, node.getDisplayLogic());
			sectionTrackers.add(accTracker);
			parentSection.childSections.add(accTracker);

			List<Groupbox> siblingPanels = new ArrayList<>();
			boolean exclusive = Boolean.TRUE.equals(node.getExclusive());

			if (node.getItems() != null) {
				for (TabLayoutNode child : node.getItems()) {
					if (child == null)
						continue;
					String childTitle = translateTitle(child.getTitle());
					boolean collapsed = Boolean.TRUE.equals(child.getCollapsed());
					Groupbox gb = createCollapsibleGroupbox(childTitle, collapsed, "adtab-section-accordion-item");
					accordion.appendChild(gb);
					siblingPanels.add(gb);

					int childCols = child.getColumns() != null && child.getColumns() > 0 ? child.getColumns() : nodeCols;
					String childLP = !Util.isEmpty(child.getLabelPlacement()) ? child.getLabelPlacement() : effectiveLabelPlacement;
					String childLW = !Util.isEmpty(child.getLabelWidth()) ? child.getLabelWidth() : effectiveLabelWidth;

					Div grid = createGridContainer(childCols, child.getColumnTemplate(), child.getGap(), childLW, true);
					gb.appendChild(grid);

					SectionTracker childTracker = new SectionTracker(gb, gb, child.getDisplayLogic());
					sectionTrackers.add(childTracker);
					accTracker.childSections.add(childTracker);

					if (child.getItems() != null) {
						for (TabLayoutNode grandChild : child.getItems()) {
							renderJsonNode(context, grid, grandChild, childCols, childLP, childLW,
									allDisplayedFields, fieldsByColumn, placedColumns, remainingPlaceholders, update, childTracker);
						}
					}
				}
			}

			if (exclusive && siblingPanels.size() > 1) {
				for (Groupbox gb : siblingPanels) {
					gb.addEventListener(Events.ON_OPEN, evt -> {
						if (evt instanceof OpenEvent oe && oe.isOpen()) {
							for (Groupbox other : siblingPanels) {
								if (other != gb && other.isOpen()) {
									other.setOpen(false);
								}
							}
						}
					});
				}
			}
			return;
		}

		if (TabLayoutNode.VARIANT_COLLAPSIBLE.equals(variant)) {
			boolean collapsed = Boolean.TRUE.equals(node.getCollapsed());
			Groupbox gb = createCollapsibleGroupbox(translatedTitle, collapsed, "adtab-section-collapsible");
			applyNodeClassesAndSpan(gb, node, parentCols);
			parent.appendChild(gb);

			Div grid = createGridContainer(nodeCols, node.getColumnTemplate(), node.getGap(), effectiveLabelWidth, true);
			gb.appendChild(grid);

			SectionTracker tracker = new SectionTracker(gb, gb, node.getDisplayLogic());
			sectionTrackers.add(tracker);
			parentSection.childSections.add(tracker);

			if (node.getItems() != null) {
				for (TabLayoutNode child : node.getItems()) {
					renderJsonNode(context, grid, child, nodeCols, effectiveLabelPlacement, effectiveLabelWidth,
							allDisplayedFields, fieldsByColumn, placedColumns, remainingPlaceholders, update, tracker);
				}
			}
			return;
		}

		if (TabLayoutNode.VARIANT_CARD.equals(variant)) {
			Div card = new Div();
			card.setSclass("adtab-section adtab-section-card");
			applyNodeClassesAndSpan(card, node, parentCols);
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

			SectionTracker tracker = new SectionTracker(card, null, node.getDisplayLogic());
			sectionTrackers.add(tracker);
			parentSection.childSections.add(tracker);

			if (node.getItems() != null) {
				for (TabLayoutNode child : node.getItems()) {
					renderJsonNode(context, grid, child, nodeCols, effectiveLabelPlacement, effectiveLabelWidth,
							allDisplayedFields, fieldsByColumn, placedColumns, remainingPlaceholders, update, tracker);
				}
			}
			return;
		}

		// Plain or Label section
		Div section = new Div();
		section.setSclass(TabLayoutNode.VARIANT_LABEL.equals(variant)
				? "adtab-section adtab-section-label"
				: "adtab-section adtab-section-plain");
		applyNodeClassesAndSpan(section, node, parentCols);

		if (TabLayoutNode.VARIANT_LABEL.equals(variant) && !Util.isEmpty(translatedTitle)) {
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

		SectionTracker tracker = new SectionTracker(section, null, node.getDisplayLogic());
		sectionTrackers.add(tracker);
		parentSection.childSections.add(tracker);

		if (node.getItems() != null) {
			for (TabLayoutNode child : node.getItems()) {
				renderJsonNode(context, grid, child, nodeCols, effectiveLabelPlacement, effectiveLabelWidth,
						allDisplayedFields, fieldsByColumn, placedColumns, remainingPlaceholders, update, tracker);
			}
		}
	}

	private List<GridField> findFieldsForGroup(List<GridField> allFields, String fieldGroupUU,
			String fieldGroupName, Set<String> placedColumns) {
		List<GridField> matched = new ArrayList<>();
		for (GridField field : allFields) {
			if (placedColumns.contains(field.getColumnName().toLowerCase(Locale.ROOT)))
				continue;
			boolean match = false;
			if (!Util.isEmpty(fieldGroupUU) && fieldGroupUU.equals(field.getFieldGroupUU())) {
				match = true;
			} else if (!Util.isEmpty(fieldGroupName) && fieldGroupName.equalsIgnoreCase(field.getFieldGroup())) {
				match = true;
			}
			if (match) {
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
		StringBuilder sclass = new StringBuilder("adtab-field");
		if (TabLayoutConfig.LABEL_ABOVE.equals(labelPlacement)) {
			sclass.append(" label-above");
		} else if (TabLayoutConfig.LABEL_NONE.equals(labelPlacement)) {
			sclass.append(" label-none");
		} else {
			sclass.append(" label-left");
		}
		if (colSpan >= Math.max(1, containerCols - 1)) {
			sclass.append(" adtab-field-full");
		}
		if (field.getNumLines() > 1 || rowSpan > 1) {
			sclass.append(" adtab-field-multiline");
		}
		if (!Util.isEmpty(extraSclass) && TabLayoutValidator.isSafeSclass(extraSclass)) {
			sclass.append(" ").append(extraSclass.trim());
		}
		wrapper.setSclass(sclass.toString());

		StringBuilder style = new StringBuilder();
		if (colStart != null && colStart > 0) {
			style.append("--adtab-col-start: ").append(colStart).append(";");
		}
		style.append("--adtab-col-span: ").append(Math.max(1, colSpan)).append(";");
		if (rowStart != null && rowStart > 0) {
			style.append("--adtab-row-start: ").append(rowStart).append(";");
		}
		if (rowSpan > 1) {
			style.append("--adtab-row-span: ").append(rowSpan).append(";");
		}
		wrapper.setStyle(style.toString());

		if (field.isHeading()) {
			LayoutUtils.addSclass("adtab-field-heading", wrapper);
			wrapper.appendChild(context.createHeadingComponent(field));
			return wrapper;
		}

		WEditor editor = context.getOrCreateEditor(field, update);
		if (editor == null) {
			return null;
		}

		if (editor instanceof WImageEditor) {
			LayoutUtils.addSclass("adtab-field-multiline", wrapper);
		}

		if (!TabLayoutConfig.LABEL_NONE.equals(labelPlacement)) {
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

		FieldBinding binding = new FieldBinding(wrapper, editor, sectionTracker != null ? sectionTracker.groupbox : null);
		fieldBindings.add(binding);
		if (rowTracker != null) {
			rowTracker.fields.add(binding);
		}
		if (sectionTracker != null) {
			sectionTracker.fields.add(binding);
		}
		return wrapper;
	}

	private Div createGridContainer(int cols, String columnTemplate, String gap, String labelWidth, boolean flowMode) {
		Div grid = new Div();
		grid.setSclass(flowMode ? "adtab-cssgrid adtab-cssgrid-flow" : "adtab-cssgrid");
		StringBuilder style = new StringBuilder();
		style.append("--adtab-cols: ").append(Math.max(1, cols)).append(";");
		if (!Util.isEmpty(columnTemplate) && TabLayoutValidator.isSafeColumnTemplate(columnTemplate)) {
			style.append("--adtab-col-template: ").append(columnTemplate.trim()).append(";");
		}
		if (!Util.isEmpty(gap) && TabLayoutValidator.isSafeCssLength(gap)) {
			appendGapCssVars(style, gap);
		}
		if (!Util.isEmpty(labelWidth) && TabLayoutValidator.isSafeCssLength(labelWidth)) {
			style.append("--adtab-label-width: ").append(labelWidth.trim()).append(";");
		}
		grid.setStyle(style.toString());
		return grid;
	}

	private void appendGapCssVars(StringBuilder style, String gap) {
		String trimmed = gap.trim();
		String[] parts = trimmed.split("\\s+");
		if (parts.length == 2) {
			style.append("--adtab-row-gap: ").append(parts[0]).append(";--adtab-col-gap: ").append(parts[1]).append(";");
		} else {
			style.append("--adtab-row-gap: ").append(trimmed).append(";--adtab-col-gap: ").append(trimmed).append(";");
		}
	}

	private Groupbox createCollapsibleGroupbox(String title, boolean collapsed, String extraSclass) {
		Groupbox gb = new Groupbox();
		gb.setMold("default");
		gb.setClosable(true);
		gb.setOpen(!collapsed);
		gb.setSclass("adtab-section " + extraSclass);
		Caption caption = new Caption(title != null ? title : "");
		caption.setSclass("adtab-collapsible-caption");
		gb.appendChild(caption);
		collapsibleGroupboxes.add(gb);
		return gb;
	}

	private Tabbox createInFlowTabbox(ADTabpanelLayoutContext context) {
		Tabbox tb = new Tabbox();
		tb.setSclass("adtab-fieldgroup-tabbox");
		if (context.isMobile()) {
			tb.setMold("accordion");
		}
		Tabs tabs = new Tabs();
		Tabpanels tabpanels = new Tabpanels();
		tb.appendChild(tabs);
		tb.appendChild(tabpanels);
		return tb;
	}

	private void applyRootSettings(int numCols, TabLayoutConfig config) {
		String density = (config != null && !Util.isEmpty(config.getDensity()))
				? config.getDensity() : TabLayoutConfig.DENSITY_COMFORTABLE;
		LayoutUtils.addSclass("adtab-density-" + density, root);

		StringBuilder style = new StringBuilder();
		style.append("--adtab-cols: ").append(Math.max(1, numCols)).append(";");
		if (config != null) {
			if (!Util.isEmpty(config.getGap()) && TabLayoutValidator.isSafeCssLength(config.getGap())) {
				appendGapCssVars(style, config.getGap());
			}
			if (!Util.isEmpty(config.getLabelWidth()) && TabLayoutValidator.isSafeCssLength(config.getLabelWidth())) {
				style.append("--adtab-label-width: ").append(config.getLabelWidth().trim()).append(";");
			}
		}
		root.setStyle(style.toString());
	}

	private void applyNodeClassesAndSpan(HtmlBasedComponent comp, TabLayoutNode node, int parentCols) {
		if (!Util.isEmpty(node.getSclass()) && TabLayoutValidator.isSafeSclass(node.getSclass())) {
			LayoutUtils.addSclass(node.getSclass().trim(), comp);
		}
		Integer colStart = node.getColStart();
		Integer colSpan = node.getColSpan() != null ? Math.min(node.getColSpan(), parentCols) : null;
		Integer rowSpan = node.getRowSpan();
		if (colStart != null || colSpan != null || rowSpan != null) {
			setGridSpanStyle(comp, colStart, colSpan, rowSpan);
		}
	}

	private void setGridSpanStyle(HtmlBasedComponent comp, Integer colStart, Integer colSpan, Integer rowSpan) {
		StringBuilder sb = new StringBuilder();
		if (colStart != null && colStart > 0) {
			sb.append("--adtab-col-start: ").append(colStart).append(";");
		}
		if (colSpan != null && colSpan > 0) {
			sb.append("--adtab-col-span: ").append(colSpan).append(";");
		}
		if (rowSpan != null && rowSpan > 1) {
			sb.append("--adtab-row-span: ").append(rowSpan).append(";");
		}
		if (colStart != null || colSpan != null) {
			sb.append("grid-column: var(--adtab-col-start, auto) / span var(--adtab-col-span, 1);");
		}
		if (rowSpan != null && rowSpan > 1) {
			sb.append("grid-row: span var(--adtab-row-span, 1);");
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
		return !(field.getDisplayType() == DisplayType.Button
				|| field.getDisplayType() == DisplayType.YesNo
				|| field.isFieldOnly());
	}

	private String resolveDefaultLabelPlacement(ADTabpanelLayoutContext context, TabLayoutConfig config) {
		if (config != null && !Util.isEmpty(config.getLabelPlacement())) {
			return config.getLabelPlacement();
		}
		return context.isLabelAboveInput() ? TabLayoutConfig.LABEL_ABOVE : TabLayoutConfig.LABEL_LEFT;
	}

	private String resolveFieldLabelPlacement(GridField field, String nodeOverride,
			String containerDefault, boolean paintLabel) {
		if (!paintLabel) {
			return TabLayoutConfig.LABEL_NONE;
		}
		if (!Util.isEmpty(nodeOverride)) {
			return nodeOverride;
		}
		String fieldOverride = TabLayoutConfig.mapLabelPlacementCode(field.getLabelPlacement());
		if (!Util.isEmpty(fieldOverride)) {
			return fieldOverride;
		}
		return !Util.isEmpty(containerDefault) ? containerDefault : TabLayoutConfig.LABEL_LEFT;
	}

	private String translateTitle(String title) {
		if (Util.isEmpty(title))
			return title;
		if (title.indexOf('@') >= 0) {
			return Msg.parseTranslation(Env.getCtx(), title);
		}
		return title;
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

		// 1. Sync each .adtab-field wrapper to its WEditor visibility & expand groupbox if mandatory unfilled
		for (FieldBinding fb : fieldBindings) {
			boolean visible = fb.editor.isVisible();
			if (fb.wrapper.isVisible() != visible) {
				fb.wrapper.setVisible(visible);
			}
			if (visible && fb.ownerGroupbox != null && !fb.ownerGroupbox.isOpen() && fb.editor.isMandatoryStyle()) {
				fb.ownerGroupbox.setOpen(true);
				collapsed.remove(fb.ownerGroupbox);
			}
		}

		// 2. Hide relational rows whose fields are all hidden
		for (RowTracker rt : rowTrackers) {
			if (rt.fields.isEmpty())
				continue;
			boolean anyVisible = false;
			for (FieldBinding fb : rt.fields) {
				if (fb.wrapper.isVisible()) {
					anyVisible = true;
					break;
				}
			}
			if (rt.rowDiv.isVisible() != anyVisible) {
				rt.rowDiv.setVisible(anyVisible);
			}
		}

		// 3. Evaluate sections bottom-up (reverse creation order so children update before parents)
		Evaluatee evaluatee = context.getTabpanel();
		for (int i = sectionTrackers.size() - 1; i >= 0; i--) {
			SectionTracker st = sectionTrackers.get(i);
			boolean visible = evaluateSectionVisibility(st, evaluatee);
			if (st.container.isVisible() != visible) {
				st.container.setVisible(visible);
			}
		}

		// 4. Evaluate in-flow tabboxes: hide empty tabs, re-select visible tab if active tab hides
		for (TabboxTracker tbt : tabboxTrackers) {
			boolean logicOk = Util.isEmpty(tbt.displayLogic) || evaluatee == null
					|| Evaluator.evaluateLogic(evaluatee, tbt.displayLogic);
			Tab firstVisibleTab = null;
			boolean selectedBecameInvisible = false;
			boolean anyTabVisible = false;

			for (TabTracker tt : tbt.tabs) {
				boolean tabVisible = logicOk && evaluateSectionVisibility(tt.section, evaluatee);
				if (tt.tab.isVisible() != tabVisible) {
					if (tt.tab.isSelected() && !tabVisible) {
						selectedBecameInvisible = true;
					}
					tt.tab.setVisible(tabVisible);
				}
				if (tabVisible) {
					anyTabVisible = true;
					if (firstVisibleTab == null) {
						firstVisibleTab = tt.tab;
					}
				}
			}

			if (selectedBecameInvisible && firstVisibleTab != null) {
				tbt.tabbox.setSelectedTab(firstVisibleTab);
			}
			boolean tbVisible = logicOk && anyTabVisible;
			if (tbt.tabbox.isVisible() != tbVisible) {
				tbt.tabbox.setVisible(tbVisible);
			}
		}

		// Restore user-collapsed groupboxes that did not require mandatory expansion
		for (Groupbox gb : collapsed) {
			gb.setOpen(false);
		}
	}

	private boolean evaluateSectionVisibility(SectionTracker st, Evaluatee evaluatee) {
		if (!Util.isEmpty(st.displayLogic) && evaluatee != null
				&& !Evaluator.evaluateLogic(evaluatee, st.displayLogic)) {
			return false;
		}
		if (st.fields.isEmpty() && st.childSections.isEmpty() && st.rows.isEmpty()) {
			return true;
		}
		for (FieldBinding fb : st.fields) {
			if (fb.wrapper.isVisible())
				return true;
		}
		for (RowTracker rt : st.rows) {
			if (rt.rowDiv.isVisible())
				return true;
		}
		for (SectionTracker child : st.childSections) {
			if (child.container.isVisible())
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
		final Groupbox ownerGroupbox;

		FieldBinding(Div wrapper, WEditor editor, Groupbox ownerGroupbox) {
			this.wrapper = wrapper;
			this.editor = editor;
			this.ownerGroupbox = ownerGroupbox;
		}
	}

	private static class RowTracker {
		final Div rowDiv;
		final List<FieldBinding> fields = new ArrayList<>();

		RowTracker(Div rowDiv) {
			this.rowDiv = rowDiv;
		}
	}

	private static class SectionTracker {
		final Component container;
		final Groupbox groupbox;
		final String displayLogic;
		final List<FieldBinding> fields = new ArrayList<>();
		final List<RowTracker> rows = new ArrayList<>();
		final List<SectionTracker> childSections = new ArrayList<>();

		SectionTracker(Component container, Groupbox groupbox, String displayLogic) {
			this.container = container;
			this.groupbox = groupbox;
			this.displayLogic = displayLogic;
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

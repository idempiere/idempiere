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

import java.io.IOException;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.compiere.util.DisplayType;
import org.compiere.util.Util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;

/**
 * Structured JSON layout definition for ADTabpanel (stored in AD_Tab.LayoutConfig / AD_UserDef_Tab.LayoutConfig).
 */
public class TabLayoutConfig implements Serializable {

	private static final long serialVersionUID = 2026121301L;

	public static final int CURRENT_VERSION = 1;

	public static final String DENSITY_COMPACT = "compact";
	public static final String DENSITY_COMFORTABLE = "comfortable";
	public static final String DENSITY_SPACIOUS = "spacious";

	public static final String LABEL_LEFT = "left";
	public static final String LABEL_ABOVE = "above";
	public static final String LABEL_NONE = "none";

	public static final String UNREFERENCED_APPEND = "append";
	public static final String UNREFERENCED_HIDE = "hide";

	private static final BigDecimal MIN_INT_BD = BigDecimal.valueOf(Integer.MIN_VALUE);
	private static final BigDecimal MAX_INT_BD = BigDecimal.valueOf(Integer.MAX_VALUE);

	/**
	 * Strict integer adapter that rejects fractional numbers (e.g. {@code 24.00000000000000001}),
	 * quoted strings, and out-of-range values without Gson's lossy double fallback.
	 */
	private static final TypeAdapter<Integer> STRICT_INTEGER_ADAPTER = new TypeAdapter<>() {
		@Override
		public void write(JsonWriter out, Integer value) throws IOException {
			out.value(value);
		}

		@Override
		public Integer read(JsonReader in) throws IOException {
			JsonToken token = in.peek();
			if (token == JsonToken.NULL) {
				in.nextNull();
				return null;
			}
			if (token != JsonToken.NUMBER) {
				throw new JsonSyntaxException("Expected an integer number but was " + token + " at " + in.getPath());
			}
			String raw = in.nextString();
			return parseExactInt(raw, in.getPath());
		}
	};

	/**
	 * Strict boolean adapter that accepts only JSON booleans ({@code true}/{@code false}) and {@code null},
	 * rejecting strings such as {@code "treu"} or numbers.
	 */
	private static final TypeAdapter<Boolean> STRICT_BOOLEAN_ADAPTER = new TypeAdapter<>() {
		@Override
		public void write(JsonWriter out, Boolean value) throws IOException {
			out.value(value);
		}

		@Override
		public Boolean read(JsonReader in) throws IOException {
			JsonToken token = in.peek();
			if (token == JsonToken.NULL) {
				in.nextNull();
				return null;
			}
			if (token != JsonToken.BOOLEAN) {
				throw new JsonSyntaxException("Expected a boolean value but was " + token + " at " + in.getPath());
			}
			return in.nextBoolean();
		}
	};

	/**
	 * Strict string adapter that accepts only JSON strings and {@code null},
	 * rejecting numbers and booleans that Gson would otherwise coerce to strings.
	 */
	private static final TypeAdapter<String> STRICT_STRING_ADAPTER = new TypeAdapter<>() {
		@Override
		public void write(JsonWriter out, String value) throws IOException {
			out.value(value);
		}

		@Override
		public String read(JsonReader in) throws IOException {
			JsonToken token = in.peek();
			if (token == JsonToken.NULL) {
				in.nextNull();
				return null;
			}
			if (token != JsonToken.STRING) {
				throw new JsonSyntaxException("Expected a string value but was " + token + " at " + in.getPath());
			}
			return in.nextString();
		}
	};

	private static final Gson GSON = new GsonBuilder()
			.registerTypeAdapter(Integer.class, STRICT_INTEGER_ADAPTER)
			.registerTypeAdapter(int.class, STRICT_INTEGER_ADAPTER)
			.registerTypeAdapter(Boolean.class, STRICT_BOOLEAN_ADAPTER)
			.registerTypeAdapter(boolean.class, STRICT_BOOLEAN_ADAPTER)
			.registerTypeAdapter(String.class, STRICT_STRING_ADAPTER)
			.setPrettyPrinting()
			.create();

	private static Integer parseExactInt(String raw, String path) {
		try {
			BigDecimal bd = new BigDecimal(raw);
			if (bd.signum() == 0) {
				return 0;
			}
			BigDecimal normalized = bd.stripTrailingZeros();
			if (normalized.scale() > 0) {
				throw new JsonSyntaxException("Expected an exact integer but was " + raw + " at " + path);
			}
			if (normalized.compareTo(MIN_INT_BD) < 0 || normalized.compareTo(MAX_INT_BD) > 0) {
				throw new JsonSyntaxException("Integer value out of range: " + raw + " at " + path);
			}
			return normalized.intValueExact();
		} catch (NumberFormatException | ArithmeticException e) {
			throw new JsonSyntaxException("Invalid integer value: " + raw + " at " + path, e);
		}
	}

	private Integer version = CURRENT_VERSION;
	private Integer columns = 12;
	private String columnTemplate;
	private String gap;
	private String density = DENSITY_COMFORTABLE;
	private String labelPlacement;
	private String labelWidth;
	private Boolean reflowHidden = Boolean.FALSE;
	private String unreferencedFields = UNREFERENCED_APPEND;
	private Map<String, TabLayoutBreakpoint> breakpoints;
	private List<TabLayoutNode> items;

	/**
	 * Default constructor
	 */
	public TabLayoutConfig() {
	}

	/**
	 * Parse JSON string into {@link TabLayoutConfig}
	 * @param json JSON layout configuration string
	 * @return parsed config or null if blank
	 * @throws JsonSyntaxException if JSON is malformed
	 */
	public static TabLayoutConfig fromJson(String json) {
		if (Util.isEmpty(json, true)) {
			return null;
		}
		return GSON.fromJson(json, TabLayoutConfig.class);
	}

	/**
	 * Serialize this layout configuration to formatted JSON
	 * @return pretty-printed JSON string
	 */
	public String toJson() {
		return GSON.toJson(this);
	}

	/**
	 * Generate a starter {@link TabLayoutConfig} from a tab's existing {@link GridField} definitions.
	 * Preserves field grouping (Label, Collapse, Card, Accordion, in-flow Tab) and relative column spans.
	 * @param fields ordered grid fields
	 * @param numCols form column count (defaults to 6 if <= 0)
	 * @return generated layout config
	 */
	public static TabLayoutConfig generateFromGridFields(List<GridField> fields, int numCols) {
		int cols = numCols > 0 ? Math.min(numCols, TabLayoutValidator.MAX_COLUMNS) : 6;
		TabLayoutConfig config = new TabLayoutConfig();
		config.setVersion(CURRENT_VERSION);
		config.setColumns(cols);
		config.setDensity(DENSITY_COMFORTABLE);
		config.setUnreferencedFields(UNREFERENCED_APPEND);

		Map<String, TabLayoutBreakpoint> bps = new LinkedHashMap<>();
		bps.put("md", new TabLayoutBreakpoint(900, Math.min(cols, 6), null));
		bps.put("sm", new TabLayoutBreakpoint(600, 1, LABEL_ABOVE));
		config.setBreakpoints(bps);

		List<TabLayoutNode> rootItems = new ArrayList<>();

		if (fields == null || fields.isEmpty()) {
			config.setItems(rootItems);
			return config;
		}

		TabLayoutNode currentContainer = null;
		TabLayoutNode currentTabs = null;
		TabLayoutNode currentAccordion = null;
		String currentFieldGroup = null;
		Set<String> seenColumns = new HashSet<>();

		for (GridField field : fields) {
			if (field == null || !field.isDisplayed() || field.isToolbarOnlyButton()) {
				continue;
			}
			String columnName = field.getColumnName();
			if (Util.isEmpty(columnName, true)) {
				continue;
			}
			String trimmedColName = columnName.trim();
			if (!seenColumns.add(trimmedColName.toLowerCase(Locale.ROOT))) {
				continue;
			}

			String fieldGroup = field.getFieldGroup();
			String groupType = field.getFieldGroupType();

			if (!Util.isEmpty(fieldGroup) && !fieldGroup.equals(currentFieldGroup)
					&& !X_AD_FieldGroup.FIELDGROUPTYPE_DoNothing.equals(groupType)) {
				currentFieldGroup = fieldGroup;

				if (X_AD_FieldGroup.FIELDGROUPTYPE_Tab.equals(groupType)) {
					currentAccordion = null;
					if (currentTabs == null) {
						currentTabs = new TabLayoutNode(TabLayoutNode.TYPE_TABS);
						currentTabs.setColSpan(cols);
						rootItems.add(currentTabs);
					}
					TabLayoutNode tabNode = new TabLayoutNode(TabLayoutNode.TYPE_TAB);
					tabNode.setTitle(fieldGroup);
					tabNode.setColumns(cols);
					currentTabs.addItem(tabNode);
					currentContainer = tabNode;
				} else if (X_AD_FieldGroup.FIELDGROUPTYPE_Accordion.equals(groupType)) {
					currentTabs = null;
					if (currentAccordion == null) {
						currentAccordion = new TabLayoutNode(TabLayoutNode.TYPE_SECTION);
						currentAccordion.setVariant(TabLayoutNode.VARIANT_ACCORDION);
						currentAccordion.setExclusive(Boolean.FALSE);
						currentAccordion.setColSpan(cols);
						rootItems.add(currentAccordion);
					}
					TabLayoutNode item = new TabLayoutNode(TabLayoutNode.TYPE_SECTION);
					item.setVariant(TabLayoutNode.VARIANT_COLLAPSIBLE);
					item.setTitle(fieldGroup);
					item.setColumns(cols);
					if (field.getIsCollapsedByDefault()) {
						item.setCollapsed(Boolean.TRUE);
					}
					currentAccordion.addItem(item);
					currentContainer = item;
				} else {
					currentTabs = null;
					currentAccordion = null;
					TabLayoutNode section = new TabLayoutNode(TabLayoutNode.TYPE_SECTION);
					section.setTitle(fieldGroup);
					section.setColSpan(cols);
					section.setColumns(cols);
					if (X_AD_FieldGroup.FIELDGROUPTYPE_Label.equals(groupType)) {
						section.setVariant(TabLayoutNode.VARIANT_LABEL);
					} else if (X_AD_FieldGroup.FIELDGROUPTYPE_Card.equals(groupType)) {
						section.setVariant(TabLayoutNode.VARIANT_CARD);
					} else {
						section.setVariant(TabLayoutNode.VARIANT_COLLAPSIBLE);
						if (field.getIsCollapsedByDefault()) {
							section.setCollapsed(Boolean.TRUE);
						}
					}
					rootItems.add(section);
					currentContainer = section;
				}
			}

			String labelPlacementCode = field.getLabelPlacement();
			boolean paintSideLabel = !(field.isHeading()
					|| field.getDisplayType() == DisplayType.Button
					|| field.getDisplayType() == DisplayType.YesNo
					|| field.isFieldOnly()
					|| X_AD_Field.LABELPLACEMENT_Above.equals(labelPlacementCode)
					|| X_AD_Field.LABELPLACEMENT_None.equals(labelPlacementCode));
			int span = field.getColumnSpan() > 0 ? field.getColumnSpan() : 2;
			int totalSpan = paintSideLabel ? Math.min(span + 1, cols) : Math.min(span, cols);

			TabLayoutNode fieldNode = new TabLayoutNode(TabLayoutNode.TYPE_FIELD);
			fieldNode.setColumnName(trimmedColName);
			fieldNode.setColSpan(totalSpan);
			if (field.getRowSpan() > 1) {
				fieldNode.setRowSpan(Math.min(field.getRowSpan(), TabLayoutValidator.MAX_COLUMNS));
			}
			if (!Util.isEmpty(labelPlacementCode)) {
				fieldNode.setLabelPlacement(mapLabelPlacementCode(labelPlacementCode));
			}

			if (currentContainer == null) {
				TabLayoutNode topGrid = new TabLayoutNode(TabLayoutNode.TYPE_GRID);
				topGrid.setColSpan(cols);
				topGrid.setColumns(cols);
				rootItems.add(topGrid);
				currentContainer = topGrid;
			}
			currentContainer.addItem(fieldNode);
		}

		config.setItems(rootItems);
		return config;
	}

	/**
	 * Map AD_Field.LabelPlacement list code (L, A, N) to JSON labelPlacement token
	 * @param code AD_Field.LabelPlacement code
	 * @return left, above, none, or null
	 */
	public static String mapLabelPlacementCode(String code) {
		if (X_AD_Field.LABELPLACEMENT_Left.equals(code))
			return LABEL_LEFT;
		if (X_AD_Field.LABELPLACEMENT_Above.equals(code))
			return LABEL_ABOVE;
		if (X_AD_Field.LABELPLACEMENT_None.equals(code))
			return LABEL_NONE;
		return null;
	}

	/**
	 * @return schema version
	 */
	public Integer getVersion() {
		return version;
	}

	/**
	 * @param version schema version
	 */
	public void setVersion(Integer version) {
		this.version = version;
	}

	/**
	 * @return default grid columns
	 */
	public Integer getColumns() {
		return columns;
	}

	/**
	 * @param columns default grid columns
	 */
	public void setColumns(Integer columns) {
		this.columns = columns;
	}

	/**
	 * @return optional CSS grid-template-columns
	 */
	public String getColumnTemplate() {
		return columnTemplate;
	}

	/**
	 * @param columnTemplate optional CSS grid-template-columns
	 */
	public void setColumnTemplate(String columnTemplate) {
		this.columnTemplate = columnTemplate;
	}

	/**
	 * @return optional CSS gap
	 */
	public String getGap() {
		return gap;
	}

	/**
	 * @param gap optional CSS gap
	 */
	public void setGap(String gap) {
		this.gap = gap;
	}

	/**
	 * @return layout density (compact, comfortable, spacious)
	 */
	public String getDensity() {
		return density;
	}

	/**
	 * @param density layout density
	 */
	public void setDensity(String density) {
		this.density = density;
	}

	/**
	 * @return default label placement (left, above, none)
	 */
	public String getLabelPlacement() {
		return labelPlacement;
	}

	/**
	 * @param labelPlacement default label placement
	 */
	public void setLabelPlacement(String labelPlacement) {
		this.labelPlacement = labelPlacement;
	}

	/**
	 * @return CSS label width for label-left mode
	 */
	public String getLabelWidth() {
		return labelWidth;
	}

	/**
	 * @param labelWidth CSS label width
	 */
	public void setLabelWidth(String labelWidth) {
		this.labelWidth = labelWidth;
	}

	/**
	 * @return true if hidden fields should compact horizontally in flow mode
	 */
	public Boolean getReflowHidden() {
		return reflowHidden;
	}

	/**
	 * @param reflowHidden true to compact hidden fields
	 */
	public void setReflowHidden(Boolean reflowHidden) {
		this.reflowHidden = reflowHidden;
	}

	/**
	 * @return handling of unreferenced displayed fields (append or hide)
	 */
	public String getUnreferencedFields() {
		return unreferencedFields;
	}

	/**
	 * @param unreferencedFields append or hide
	 */
	public void setUnreferencedFields(String unreferencedFields) {
		this.unreferencedFields = unreferencedFields;
	}

	/**
	 * @return responsive breakpoints map
	 */
	public Map<String, TabLayoutBreakpoint> getBreakpoints() {
		return breakpoints;
	}

	/**
	 * @param breakpoints responsive breakpoints map
	 */
	public void setBreakpoints(Map<String, TabLayoutBreakpoint> breakpoints) {
		this.breakpoints = breakpoints;
	}

	/**
	 * @return top-level layout items
	 */
	public List<TabLayoutNode> getItems() {
		return items;
	}

	/**
	 * @param items top-level layout items
	 */
	public void setItems(List<TabLayoutNode> items) {
		this.items = items != null ? new ArrayList<>(items) : null;
	}

	/**
	 * Ensure items list is initialized and append a root node
	 * @param child root node
	 * @return this config
	 */
	public TabLayoutConfig addItem(TabLayoutNode child) {
		if (items == null) {
			items = new ArrayList<>();
		}
		items.add(child);
		return this;
	}
}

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
 **********************************************************************/
package org.idempiere.test.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

import java.util.Arrays;

import org.adempiere.exceptions.AdempiereException;
import org.compiere.model.GridField;
import org.compiere.model.GridFieldVO;
import org.compiere.model.GridTab;
import org.compiere.model.GridTabVO;
import org.compiere.model.GridWindow;
import org.compiere.model.GridWindowVO;
import org.compiere.model.MSysConfig;
import org.compiere.model.MTab;
import org.compiere.model.MUserDefField;
import org.compiere.model.MUserDefTab;
import org.compiere.model.MUserDefWin;
import org.compiere.model.PO;
import org.compiere.model.TabLayoutConfig;
import org.compiere.model.TabLayoutNode;
import org.compiere.model.TabLayoutValidator;
import org.compiere.model.X_AD_Field;
import org.compiere.model.X_AD_Tab;
import org.compiere.util.Env;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * Unit tests for {@link TabLayoutConfig}, {@link TabLayoutValidator}, {@link MTab}/{@link MUserDefTab}
 * layout validation, and {@link GridTabVO}/{@link GridFieldVO} layout metadata loading.
 */
public class TabLayoutConfigTest extends AbstractTestCase {

	private static final String SAMPLE_VALID_JSON = """
			{
			  "version": 1,
			  "columns": 12,
			  "gap": "8px 12px",
			  "density": "comfortable",
			  "labelPlacement": "left",
			  "labelWidth": "clamp(110px, 28%, 170px)",
			  "unreferencedFields": "append",
			  "breakpoints": {
			    "md": { "maxWidth": 900, "columns": 6 },
			    "sm": { "maxWidth": 600, "columns": 1, "labelPlacement": "above" }
			  },
			  "items": [
			    {
			      "type": "grid",
			      "columns": 12,
			      "colSpan": 12,
			      "items": [
			        {
			          "type": "section",
			          "variant": "card",
			          "title": "@Header@",
			          "colSpan": 8,
			          "columns": 8,
			          "sclass": "order-header-card summary_box",
			          "items": [
			            { "type": "field", "columnName": "DocumentNo", "colSpan": 4 },
			            { "type": "field", "columnName": "Description", "colSpan": 8, "rowSpan": 2, "labelPlacement": "above" },
			            { "type": "spacer", "colSpan": 4 },
			            { "type": "divider", "colSpan": 8 }
			          ]
			        },
			        {
			          "type": "section",
			          "variant": "collapsible",
			          "title": "@Totals@",
			          "collapsed": false,
			          "colSpan": 4,
			          "columns": 4,
			          "items": [
			            { "type": "field", "columnName": "GrandTotal", "colSpan": 4 }
			          ]
			        }
			      ]
			    },
			    {
			      "type": "tabs",
			      "colSpan": 12,
			      "items": [
			        {
			          "type": "tab",
			          "title": "@Delivery@",
			          "columns": 12,
			          "items": [
			            { "type": "fieldGroup", "fieldGroup": "Delivery", "colSpan": 12 }
			          ]
			        },
			        {
			          "type": "tab",
			          "title": "@Other@",
			          "columns": 12,
			          "items": [
			            { "type": "remaining", "colSpan": 12 }
			          ]
			        }
			      ]
			    }
			  ]
			}
			""";

	@Test
	void testValidJsonParsingAndRoundTrip() {
		TabLayoutValidator.ValidationResult result = TabLayoutValidator.validate(SAMPLE_VALID_JSON);
		assertTrue(result.isValid(), () -> "Expected valid JSON, errors: " + result.getErrorMessage());
		TabLayoutConfig config = result.getConfig();
		assertNotNull(config);
		assertEquals(1, config.getVersion());
		assertEquals(12, config.getColumns());
		assertEquals(TabLayoutConfig.DENSITY_COMFORTABLE, config.getDensity());
		assertEquals(TabLayoutConfig.UNREFERENCED_APPEND, config.getUnreferencedFields());
		assertEquals(2, config.getBreakpoints().size());
		assertEquals(2, config.getItems().size());

		String serialized = config.toJson();
		TabLayoutValidator.ValidationResult reparsed = TabLayoutValidator.validate(serialized);
		assertTrue(reparsed.isValid(), () -> "Round-trip JSON invalid: " + reparsed.getErrorMessage());
		assertEquals(2, reparsed.getConfig().getItems().size());
	}

	@Test
	void testBlankAndNullJsonAreValid() {
		TabLayoutValidator.ValidationResult rNull = TabLayoutValidator.validate((String) null);
		assertTrue(rNull.isValid());
		assertNull(rNull.getConfig());

		TabLayoutValidator.ValidationResult rEmpty = TabLayoutValidator.validate("");
		assertTrue(rEmpty.isValid());
		assertNull(rEmpty.getConfig());

		TabLayoutValidator.ValidationResult rSpaces = TabLayoutValidator.validate("   \n\t  ");
		assertTrue(rSpaces.isValid());
		assertNull(rSpaces.getConfig());
	}

	@Test
	void testValidationRejectsInvalidStructures() {
		assertFalse(TabLayoutValidator.validate("{not valid json").isValid());
		assertFalse(TabLayoutValidator.validate("[1, 2, 3]").isValid());
		assertFalse(TabLayoutValidator.validate("{\"version\": 99}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"columns\": 0}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"columns\": 25}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"density\": \"huge\"}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"labelPlacement\": \"bottom\"}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"unreferencedFields\": \"collapsed\"}").isValid());

		// Unknown node type
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"unknown\"}]}").isValid());
		// Invalid section variant
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"section\", \"variant\": \"wizard\"}]}").isValid());
		// field missing columnName
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"field\", \"colSpan\": 4}]}").isValid());
		// fieldGroup missing both fieldGroup and fieldGroupUU
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"fieldGroup\"}]}").isValid());
		// fieldGroup with fieldGroupUU is valid
		assertTrue(TabLayoutValidator.validate("{\"items\": [{\"type\": \"fieldGroup\", \"fieldGroupUU\": \"00000000-0000-0000-0000-000000000001\"}]}").isValid());
		// Out-of-range colSpan / rowSpan
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"field\", \"columnName\": \"Name\", \"colSpan\": 30}]}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"field\", \"columnName\": \"Name\", \"rowSpan\": 0}]}").isValid());
		// Non-tab child inside tabs
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"tabs\", \"items\": [{\"type\": \"section\"}]}]}").isValid());
		// Invalid breakpoint maxWidth
		assertFalse(TabLayoutValidator.validate("{\"breakpoints\": {\"sm\": {\"maxWidth\": 50, \"columns\": 1}}}").isValid());

		// Exceeding max nesting depth (> 12)
		TabLayoutNode root = new TabLayoutNode(TabLayoutNode.TYPE_GRID);
		TabLayoutNode current = root;
		for (int i = 0; i < TabLayoutValidator.MAX_NESTING_DEPTH + 1; i++) {
			TabLayoutNode child = new TabLayoutNode(TabLayoutNode.TYPE_GRID);
			current.addItem(child);
			current = child;
		}
		TabLayoutConfig deepConfig = new TabLayoutConfig();
		deepConfig.setItems(Arrays.asList(root));
		TabLayoutValidator.ValidationResult deepResult = TabLayoutValidator.validate(deepConfig);
		assertFalse(deepResult.isValid());
		assertTrue(deepResult.getErrorMessage().contains("nesting depth"));
	}

	@Test
	void testValidationRejectsCssInjection() {
		assertFalse(TabLayoutValidator.isSafeSclass("ok-class; background:red"));
		assertFalse(TabLayoutValidator.isSafeSclass("foo<script>"));
		assertTrue(TabLayoutValidator.isSafeSclass("card-highlight summary_2"));

		assertFalse(TabLayoutValidator.isSafeCssLength("8px; background: url(http://evil)"));
		assertFalse(TabLayoutValidator.isSafeCssLength("expression(alert(1))"));
		assertTrue(TabLayoutValidator.isSafeCssLength("8px 12px"));
		assertTrue(TabLayoutValidator.isSafeCssLength("clamp(110px, 28%, 170px)"));

		assertFalse(TabLayoutValidator.isSafeColumnTemplate("1fr; } body { display: none"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("url(evil.png) 1fr"));
		assertTrue(TabLayoutValidator.isSafeColumnTemplate("repeat(12, minmax(0, 1fr))"));

		assertFalse(TabLayoutValidator.validate("{\"gap\": \"8px; color: red\"}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"labelWidth\": \"url(http://evil)\"}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"columnTemplate\": \"1fr; } body {}\"}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"section\", \"sclass\": \"bad;class\"}]}").isValid());
	}

	@Test
	void testMTabAndMUserDefTabBeforeSaveValidation() {
		// MTab (System tenant) rejects invalid LayoutConfig JSON and accepts valid JSON
		PO.setCrossTenantSafe();
		try {
			MTab tab = new MTab(Env.getCtx(), DictionaryIDs.AD_Tab.TEST_TEST.id, getTrxName());
			tab.setFormLayoutType(X_AD_Tab.FORMLAYOUTTYPE_CSSGrid);
			tab.setLayoutConfig("{invalid json");
			assertThrows(AdempiereException.class, () -> tab.saveEx());

			tab.setLayoutConfig(SAMPLE_VALID_JSON);
			tab.saveEx();
			assertEquals(X_AD_Tab.FORMLAYOUTTYPE_CSSGrid, tab.getFormLayoutType());
			assertEquals(SAMPLE_VALID_JSON, tab.getLayoutConfig());
		} finally {
			PO.clearCrossTenantSafe();
		}

		// MUserDefTab validation
		MUserDefWin udWin = new MUserDefWin(Env.getCtx(), 0, getTrxName());
		udWin.setAD_Window_ID(DictionaryIDs.AD_Window.TEST.id);
		udWin.setName("Test Layout UserDefWin");
		udWin.saveEx();

		MUserDefTab udTab = new MUserDefTab(Env.getCtx(), 0, getTrxName());
		udTab.setAD_UserDef_Win_ID(udWin.getAD_UserDef_Win_ID());
		udTab.setAD_Tab_ID(DictionaryIDs.AD_Tab.TEST_TEST.id);
		udTab.setFormLayoutType(X_AD_Tab.FORMLAYOUTTYPE_CSSGrid);
		udTab.setLayoutConfig("{\"columns\": 999}");
		assertThrows(AdempiereException.class, () -> udTab.saveEx());

		udTab.setLayoutConfig("{\"version\": 1, \"columns\": 6, \"items\": []}");
		udTab.saveEx();
		assertEquals(X_AD_Tab.FORMLAYOUTTYPE_CSSGrid, udTab.getFormLayoutType());
	}

	@Test
	void testGridWindowVOLoadsNewViewColumnsAndGenerateStarterJson() {
		GridWindowVO windowVO = GridWindowVO.create(Env.getCtx(), 1, DictionaryIDs.AD_Window.SALES_INVOICE.id);
		assertNotNull(windowVO, "Sales Invoice GridWindowVO should load");
		assertFalse(windowVO.Tabs.isEmpty(), "Sales Invoice should have tabs");

		GridTabVO tabVO = windowVO.Tabs.get(0);
		assertFalse(tabVO.getFields().isEmpty(), "Header tab should have fields");

		// Verify AD_FieldGroup_UU is populated for grouped fields
		boolean foundFieldGroupUU = tabVO.getFields().stream()
				.anyMatch(f -> f.FieldGroup != null && !f.FieldGroup.isEmpty()
						&& f.FieldGroupUU != null && !f.FieldGroupUU.isEmpty());
		assertTrue(foundFieldGroupUU, "Expected at least one grouped field to have AD_FieldGroup_UU populated");

		// Verify GridWindowVO.clone -> GridTabVO.clone preserves FormLayoutType & LayoutConfig
		tabVO.FormLayoutType = X_AD_Tab.FORMLAYOUTTYPE_CSSGrid;
		tabVO.LayoutConfig = SAMPLE_VALID_JSON;
		GridWindowVO clonedWinVO = windowVO.clone(Env.getCtx(), 2);
		GridTabVO clonedTabVO = clonedWinVO.Tabs.get(0);
		assertEquals(X_AD_Tab.FORMLAYOUTTYPE_CSSGrid, clonedTabVO.FormLayoutType);
		assertEquals(SAMPLE_VALID_JSON, clonedTabVO.LayoutConfig);

		// Verify GridFieldVO.clone preserves RowSpan, LabelPlacement, FieldGroupUU
		GridFieldVO fieldVO = tabVO.getFields().get(0);
		fieldVO.RowSpan = 3;
		fieldVO.LabelPlacement = X_AD_Field.LABELPLACEMENT_Above;
		fieldVO.FieldGroupUU = "11111111-1111-1111-1111-111111111111";
		GridFieldVO clonedFieldVO = fieldVO.clone(Env.getCtx(), 2, 0, tabVO.AD_Window_ID, tabVO.AD_Tab_ID, false);
		assertEquals(3, clonedFieldVO.RowSpan);
		assertEquals(X_AD_Field.LABELPLACEMENT_Above, clonedFieldVO.LabelPlacement);
		assertEquals("11111111-1111-1111-1111-111111111111", clonedFieldVO.FieldGroupUU);

		// Verify GridWindow / GridTab / GridField accessors and starter JSON generation
		GridWindow gridWindow = new GridWindow(windowVO, true);
		gridWindow.initTab(0);
		GridTab gridTab = gridWindow.getTab(0);
		assertEquals(X_AD_Tab.FORMLAYOUTTYPE_CSSGrid, gridTab.getFormLayoutType());
		assertEquals(SAMPLE_VALID_JSON, gridTab.getLayoutConfig());
		GridField firstField = gridTab.getField(0);
		assertEquals(3, firstField.getRowSpan());
		assertEquals(X_AD_Field.LABELPLACEMENT_Above, firstField.getLabelPlacement());
		assertEquals("11111111-1111-1111-1111-111111111111", firstField.getFieldGroupUU());

		TabLayoutConfig generated = TabLayoutConfig.generateFromGridFields(Arrays.asList(gridTab.getFields()), 6);
		assertNotNull(generated);
		assertFalse(generated.getItems().isEmpty());
		TabLayoutValidator.ValidationResult genValidation = TabLayoutValidator.validate(generated.toJson());
		assertTrue(genValidation.isValid(), () -> "Generated JSON invalid: " + genValidation.getErrorMessage());
	}

	@Test
	void testUserDefTabAndFieldOverrides() {
		GridWindowVO windowVO = GridWindowVO.create(Env.getCtx(), 1, DictionaryIDs.AD_Window.USER.id);
		assertNotNull(windowVO);
		GridTabVO tabVO = windowVO.clone(Env.getCtx(), 3).Tabs.get(0);
		tabVO.FormLayoutType = X_AD_Tab.FORMLAYOUTTYPE_GridLegacy;
		tabVO.LayoutConfig = "{\"version\": 1, \"columns\": 6, \"items\": []}";

		String overrideJson = "{\"version\": 1, \"columns\": 12, \"unreferencedFields\": \"hide\", \"items\": []}";
		MUserDefTab mockUdTab = Mockito.mock(MUserDefTab.class);
		Mockito.when(mockUdTab.getFormLayoutType()).thenReturn(X_AD_Tab.FORMLAYOUTTYPE_CSSGrid);
		Mockito.when(mockUdTab.getLayoutConfig()).thenReturn(overrideJson);

		try (MockedStatic<MUserDefTab> mockedTab = Mockito.mockStatic(MUserDefTab.class)) {
			mockedTab.when(() -> MUserDefTab.get(any(), eq(tabVO.AD_Tab_ID), eq(tabVO.AD_Window_ID)))
					.thenReturn(mockUdTab);

			GridTabVO.loadUserDefTab(tabVO);
			assertEquals(X_AD_Tab.FORMLAYOUTTYPE_CSSGrid, tabVO.FormLayoutType);
			assertEquals(overrideJson, tabVO.LayoutConfig);

			// Blank UserDef LayoutConfig keeps existing LayoutConfig
			Mockito.when(mockUdTab.getLayoutConfig()).thenReturn("   ");
			GridTabVO.loadUserDefTab(tabVO);
			assertEquals(overrideJson, tabVO.LayoutConfig);
		}

		// MUserDefField overrides RowSpan and LabelPlacement
		GridFieldVO fieldVO = tabVO.getFields().get(0).clone(Env.getCtx(), 3, 0, tabVO.AD_Window_ID, tabVO.AD_Tab_ID, false);
		MUserDefField mockUdField = Mockito.mock(MUserDefField.class);
		Mockito.when(mockUdField.getRowSpan()).thenReturn(2);
		Mockito.when(mockUdField.getLabelPlacement()).thenReturn(X_AD_Field.LABELPLACEMENT_None);

		try (MockedStatic<MUserDefField> mockedField = Mockito.mockStatic(MUserDefField.class)) {
			mockedField.when(() -> MUserDefField.get(any(), eq(fieldVO.AD_Field_ID), eq(fieldVO.AD_Tab_ID), eq(fieldVO.AD_Window_ID)))
					.thenReturn(mockUdField);

			fieldVO.afterCreate();
			assertEquals(2, fieldVO.RowSpan);
			assertEquals(X_AD_Field.LABELPLACEMENT_None, fieldVO.LabelPlacement);
		}
	}

	@Test
	void testSysConfigDefaultLayoutIsLegacyGrid() {
		String defaultLayout = MSysConfig.getValue(MSysConfig.ZK_TABPANEL_LAYOUT, X_AD_Tab.FORMLAYOUTTYPE_GridLegacy);
		assertEquals(X_AD_Tab.FORMLAYOUTTYPE_GridLegacy, defaultLayout);
	}
}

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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.webui.adwindow.CssGridTabpanelLayout;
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
import org.compiere.model.Query;
import org.compiere.model.TabLayoutBreakpoint;
import org.compiere.model.TabLayoutConfig;
import org.compiere.model.TabLayoutNode;
import org.compiere.model.TabLayoutValidator;
import org.compiere.model.X_AD_Field;
import org.compiere.model.X_AD_FieldGroup;
import org.compiere.model.X_AD_Tab;
import org.compiere.util.CacheMgt;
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
		TabLayoutConfig rt = reparsed.getConfig();
		assertEquals(2, rt.getItems().size());
		TabLayoutNode rtGrid = rt.getItems().get(0);
		assertEquals(TabLayoutNode.TYPE_GRID, rtGrid.getType());
		assertEquals(2, rtGrid.getItems().size());
		TabLayoutNode rtHeaderCard = rtGrid.getItems().get(0);
		assertEquals(TabLayoutNode.VARIANT_CARD, rtHeaderCard.getVariant());
		assertEquals(4, rtHeaderCard.getItems().size());
		TabLayoutNode rtDocNo = rtHeaderCard.getItems().get(0);
		assertEquals(TabLayoutNode.TYPE_FIELD, rtDocNo.getType());
		assertEquals("DocumentNo", rtDocNo.getColumnName());
		assertEquals(4, rtDocNo.getColSpan());
		TabLayoutNode rtDesc = rtHeaderCard.getItems().get(1);
		assertEquals("Description", rtDesc.getColumnName());
		assertEquals(8, rtDesc.getColSpan());
		assertEquals(2, rtDesc.getRowSpan());
		assertEquals(TabLayoutConfig.LABEL_ABOVE, rtDesc.getLabelPlacement());
		TabLayoutNode rtTabs = rt.getItems().get(1);
		assertEquals(TabLayoutNode.TYPE_TABS, rtTabs.getType());
		assertEquals(2, rtTabs.getItems().size());
		assertNotNull(rt.getBreakpoints());
		assertEquals(900, rt.getBreakpoints().get("md").getMaxWidth());
		assertEquals(6, rt.getBreakpoints().get("md").getColumns());
		assertEquals(600, rt.getBreakpoints().get("sm").getMaxWidth());
		assertEquals(1, rt.getBreakpoints().get("sm").getColumns());
		assertEquals(TabLayoutConfig.LABEL_ABOVE, rt.getBreakpoints().get("sm").getLabelPlacement());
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
		// Strict JSON syntax required (matches PostgreSQL JSONB: rejects unquoted keys, single quotes, trailing commas/tokens, uppercase keywords, NUL, lone surrogates, raw control chars)
		assertFalse(TabLayoutValidator.validate("{columns:6}").isValid());
		assertFalse(TabLayoutValidator.validate("{'columns':6}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"columns\":6,}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"reflowHidden\":TRUE}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"reflowHidden\":FALSE}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"columns\":NULL}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"items\":[{\"type\":\"section\",\"title\":\"\\u0000\"}]}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"items\":[{\"type\":\"section\",\"title\":\"\\uD800\"}]}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"items\":[{\"type\":\"section\",\"title\":\"\\uDC00\"}]}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"items\":[{\"type\":\"section\",\"title\":\"line1\nline2\"}]}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"items\":[{\"type\":\"section\",\"title\":\"bad\\'escape\"}]}").isValid());
		assertFalse(TabLayoutValidator.validate("\uFEFF{}").isValid());
		assertTrue(TabLayoutValidator.validate("{\"items\":[{\"type\":\"section\",\"title\":\"\uFEFFTitle\"}]}").isValid());
		assertTrue(TabLayoutValidator.validate("{\"reflowHidden\":true,\"items\":[{\"type\":\"section\",\"title\":\"TRUE \\\\u0000 line1\\nline2 \\uD83D\\uDE00\"}]}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"columns\":6} trailing").isValid());
		assertTrue(TabLayoutValidator.validate("{\"columns\":6}").isValid());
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
		// Nested accordion or non-section child inside accordion
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"section\", \"variant\": \"accordion\", \"items\": [{\"type\": \"section\", \"variant\": \"accordion\", \"exclusive\": true}]}]}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"section\", \"variant\": \"accordion\", \"items\": [{\"type\": \"field\", \"columnName\": \"Name\"}]}]}").isValid());
		assertTrue(TabLayoutValidator.validate("{\"items\": [{\"type\": \"section\", \"variant\": \"accordion\", \"exclusive\": true, \"items\": [{\"type\": \"section\", \"variant\": \"collapsible\", \"title\": \"P1\"}]}]}").isValid());
		// Standalone tab outside tabs (at root or inside non-tabs parent)
		assertFalse(TabLayoutValidator.validate("{\"unreferencedFields\": \"hide\", \"items\": [{\"type\": \"tab\", \"items\": [{\"type\": \"field\", \"columnName\": \"DocumentNo\"}]}]}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"grid\", \"items\": [{\"type\": \"tab\", \"title\": \"Orphan\"}]}]}").isValid());
		// Duplicate field columnName (case-insensitive) across containers
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"section\", \"variant\": \"card\", \"items\": [{\"type\": \"field\", \"columnName\": \"Name\"}]}, {\"type\": \"section\", \"variant\": \"card\", \"items\": [{\"type\": \"field\", \"columnName\": \"name\"}]}]}").isValid());
		// Non-empty items rejected on leaf node types (field, fieldGroup, remaining, spacer, divider)
		TabLayoutValidator.ValidationResult fieldWithItems = TabLayoutValidator.validate(
				"{\"unreferencedFields\":\"hide\",\"items\":[{\"type\":\"field\",\"columnName\":\"Name\",\"items\":[{\"type\":\"field\",\"columnName\":\"IsActive\"}]}]}");
		assertFalse(fieldWithItems.isValid());
		assertTrue(fieldWithItems.getErrorMessage().contains("items is not supported"));
		assertFalse(TabLayoutValidator.validate(
				"{\"items\":[{\"type\":\"fieldGroup\",\"fieldGroup\":\"Delivery\",\"items\":[{\"type\":\"field\",\"columnName\":\"Name\"}]}]}").isValid());
		assertFalse(TabLayoutValidator.validate(
				"{\"items\":[{\"type\":\"remaining\",\"items\":[{\"type\":\"field\",\"columnName\":\"Name\"}]}]}").isValid());
		assertFalse(TabLayoutValidator.validate(
				"{\"items\":[{\"type\":\"spacer\",\"items\":[{\"type\":\"field\",\"columnName\":\"Name\"}]}]}").isValid());
		assertFalse(TabLayoutValidator.validate(
				"{\"items\":[{\"type\":\"divider\",\"items\":[{\"type\":\"field\",\"columnName\":\"Name\"}]}]}").isValid());
		assertTrue(TabLayoutValidator.validate(
				"{\"items\":[{\"type\":\"field\",\"columnName\":\"Name\",\"items\":[]}]}").isValid());
		// Invalid breakpoint maxWidth
		assertFalse(TabLayoutValidator.validate("{\"breakpoints\": {\"sm\": {\"maxWidth\": 50, \"columns\": 1}}}").isValid());
		// Non-monotonic breakpoint columns (narrower breakpoint must not have more columns than wider one)
		TabLayoutValidator.ValidationResult nonMonotonic = TabLayoutValidator.validate(
				"{\"breakpoints\": {\"md\": {\"maxWidth\": 900, \"columns\": 3}, \"sm\": {\"maxWidth\": 500, \"columns\": 8}}}");
		assertFalse(nonMonotonic.isValid());
		assertTrue(nonMonotonic.getErrorMessage().contains("must not exceed wider breakpoint"));
		// Duplicate breakpoint maxWidth with conflicting columns
		assertFalse(TabLayoutValidator.validate(
				"{\"breakpoints\": {\"a\": {\"maxWidth\": 600, \"columns\": 2}, \"b\": {\"maxWidth\": 600, \"columns\": 4}}}").isValid());
		// Duplicate breakpoint maxWidth with conflicting labelPlacement
		TabLayoutValidator.ValidationResult conflictLp = TabLayoutValidator.validate(
				"{\"breakpoints\": {\"a\": {\"maxWidth\": 600, \"labelPlacement\": \"above\"}, \"b\": {\"maxWidth\": 600, \"labelPlacement\": \"left\"}}}");
		assertFalse(conflictLp.isValid());
		assertTrue(conflictLp.getErrorMessage().contains("conflicting labelPlacement"));
		// Duplicate breakpoint maxWidth with identical labelPlacement is valid
		assertTrue(TabLayoutValidator.validate(
				"{\"breakpoints\": {\"a\": {\"maxWidth\": 600, \"labelPlacement\": \"above\"}, \"b\": {\"maxWidth\": 600, \"labelPlacement\": \"above\"}}}").isValid());
		// Monotonic (non-increasing) breakpoints are valid
		assertTrue(TabLayoutValidator.validate(
				"{\"breakpoints\": {\"md\": {\"maxWidth\": 900, \"columns\": 4}, \"sm\": {\"maxWidth\": 600, \"columns\": 2}, \"xs\": {\"maxWidth\": 420, \"columns\": 1}}}").isValid());

		// Null or blank breakpoint names must return validation errors instead of throwing NPE during sort
		TabLayoutConfig nullKeyBpConfig = new TabLayoutConfig();
		Map<String, TabLayoutBreakpoint> bpsWithNull = new LinkedHashMap<>();
		bpsWithNull.put(null, new TabLayoutBreakpoint(600, 1, null));
		bpsWithNull.put("sm", new TabLayoutBreakpoint(600, 1, null));
		nullKeyBpConfig.setBreakpoints(bpsWithNull);
		TabLayoutValidator.ValidationResult nullKeyBpResult = TabLayoutValidator.validate(nullKeyBpConfig);
		assertFalse(nullKeyBpResult.isValid());
		assertTrue(nullKeyBpResult.getErrorMessage().contains("breakpoints key"));
		assertFalse(TabLayoutValidator.validate("{\"breakpoints\": {\"\": {\"maxWidth\": 600, \"columns\": 1}}}").isValid());

		// Fractional schema integers (e.g. 24.00000000000000001 that rounds to 24 in double) must be rejected
		assertFalse(TabLayoutValidator.validate("{\"columns\": 24.00000000000000001}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"columns\": 12.5}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"columns\": \"12\"}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"columns\": 1e1000000}").isValid());
		// Zero with exponent exceeding PostgreSQL numeric parser bound (|exp| >= INT_MAX/2) must be rejected
		assertFalse(TabLayoutValidator.validate("{\"extension\": 0e2147483647}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"extension\": 0e1073741823}").isValid());
		assertTrue(TabLayoutValidator.validate("{\"extension\": 0e3}").isValid());
		// Overlong numeric literal (> MAX_JSON_NUMBER_LENGTH) must report explicit length limit error
		String overlongTwelve = "{\"columns\": 12." + "0".repeat(1100) + "}";
		TabLayoutValidator.ValidationResult overlongRes = TabLayoutValidator.validate(overlongTwelve);
		assertFalse(overlongRes.isValid());
		assertTrue(overlongRes.getErrorMessage().contains("maximum supported length"), overlongRes.getErrorMessage());
		assertTrue(TabLayoutValidator.validate("{\"columns\": 24}").isValid());
		assertTrue(TabLayoutValidator.validate("{\"columns\": 12}").isValid());

		// String/number values in Boolean flags (reflowHidden, collapsed, exclusive) must be rejected
		assertFalse(TabLayoutValidator.validate("{\"reflowHidden\": \"treu\"}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"reflowHidden\": \"true\"}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"reflowHidden\": 1}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"section\", \"variant\": \"collapsible\", \"collapsed\": \"yes\"}]}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"section\", \"variant\": \"accordion\", \"exclusive\": \"true\"}]}").isValid());
		assertTrue(TabLayoutValidator.validate("{\"reflowHidden\": true, \"items\": [{\"type\": \"section\", \"variant\": \"accordion\", \"exclusive\": true, \"items\": [{\"type\": \"section\", \"variant\": \"collapsible\", \"collapsed\": false}]}]}").isValid());
		assertTrue(TabLayoutValidator.validate("{\"reflowHidden\": null}").isValid());

		// JSONB numeric preflight: accept 1e400 (valid PG JSONB numeric), reject 1e-20000 (scale > 16383) and 1e200000 (digits > 131072)
		assertTrue(TabLayoutValidator.validate("{\"metadata\": 1e400}").isValid());
		assertTrue(TabLayoutValidator.validate("{\"metadata\": 1e-16383}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"metadata\": 1e-20000}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"metadata\": 1e-16384}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"metadata\": 1e200000}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"metadata\": 1e999999999999999999}").isValid());

		// setItems with immutable List.of(...) remains appendable via addItem, while null stays null until addItem
		TabLayoutNode fieldA = new TabLayoutNode(TabLayoutNode.TYPE_FIELD);
		fieldA.setColumnName("Name");
		TabLayoutNode fieldB = new TabLayoutNode(TabLayoutNode.TYPE_FIELD);
		fieldB.setColumnName("Description");
		TabLayoutNode gridNode = new TabLayoutNode(TabLayoutNode.TYPE_GRID);
		gridNode.setItems(List.of(fieldA));
		gridNode.addItem(fieldB);
		assertEquals(2, gridNode.getItems().size());
		gridNode.setItems(null);
		assertNull(gridNode.getItems());
		gridNode.addItem(fieldA);
		assertEquals(1, gridNode.getItems().size());

		TabLayoutConfig mutableItemsConfig = new TabLayoutConfig();
		mutableItemsConfig.setItems(List.of(gridNode));
		mutableItemsConfig.addItem(new TabLayoutNode(TabLayoutNode.TYPE_DIVIDER));
		assertEquals(2, mutableItemsConfig.getItems().size());
		mutableItemsConfig.setItems(null);
		assertNull(mutableItemsConfig.getItems());
		mutableItemsConfig.addItem(gridNode);
		assertEquals(1, mutableItemsConfig.getItems().size());

		// Strict string parsing: reject numbers/booleans coerced to strings
		assertFalse(TabLayoutValidator.validate("{\"gap\": 0}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"columnTemplate\": true}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"field\", \"columnName\": 123}]}").isValid());

		// displayLogic rejected on unsupported node types (field, fieldGroup, spacer, divider)
		TabLayoutValidator.ValidationResult fieldDl = TabLayoutValidator.validate(
				"{\"items\": [{\"type\": \"field\", \"columnName\": \"Name\", \"displayLogic\": \"@IsActive@='Y'\"}]}");
		assertFalse(fieldDl.isValid());
		assertTrue(fieldDl.getErrorMessage().contains("displayLogic"));
		assertFalse(TabLayoutValidator.validate(
				"{\"items\": [{\"type\": \"fieldGroup\", \"fieldGroup\": \"Delivery\", \"displayLogic\": \"@IsActive@='Y'\"}]}").isValid());
		assertFalse(TabLayoutValidator.validate(
				"{\"items\": [{\"type\": \"spacer\", \"displayLogic\": \"@IsActive@='Y'\"}]}").isValid());
		assertFalse(TabLayoutValidator.validate(
				"{\"items\": [{\"type\": \"divider\", \"displayLogic\": \"@IsActive@='Y'\"}]}").isValid());
		// displayLogic accepted on section, grid, tabs, tab, remaining
		assertTrue(TabLayoutValidator.validate(
				"{\"items\": [{\"type\": \"grid\", \"displayLogic\": \"@IsActive@='Y'\", \"items\": ["
				+ "{\"type\": \"section\", \"variant\": \"card\", \"displayLogic\": \"@IsActive@='Y'\", \"items\": ["
				+ "{\"type\": \"tabs\", \"displayLogic\": \"@IsActive@='Y'\", \"items\": ["
				+ "{\"type\": \"tab\", \"title\": \"T1\", \"displayLogic\": \"@IsActive@='Y'\", \"items\": ["
				+ "{\"type\": \"remaining\", \"displayLogic\": \"@IsActive@='Y'\"}"
				+ "]}]}]}]}]}").isValid());

		// Exceeding max nesting depth (> 12) via object model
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

		// Deeply nested JSON string (20,000 nested grid nodes) must return invalid ValidationResult without stack overflow
		StringBuilder hugeNested = new StringBuilder(20000 * 30);
		hugeNested.append("{\"items\":[");
		for (int i = 0; i < 20000; i++) {
			hugeNested.append("{\"type\":\"grid\",\"items\":[");
		}
		for (int i = 0; i < 20000; i++) {
			hugeNested.append("]}");
		}
		hugeNested.append("]}");
		TabLayoutValidator.ValidationResult hugeResult = TabLayoutValidator.validate(hugeNested.toString());
		assertFalse(hugeResult.isValid());
		assertTrue(hugeResult.getErrorMessage().contains("nesting depth"));
	}

	@Test
	void testValidationRejectsCssInjection() {
		assertFalse(TabLayoutValidator.isSafeSclass("ok-class; background:red"));
		assertFalse(TabLayoutValidator.isSafeSclass("foo<script>"));
		assertFalse(TabLayoutValidator.isSafeSclass("card\u000bhighlight"));
		assertTrue(TabLayoutValidator.isSafeSclass("card-highlight summary_2"));

		assertFalse(TabLayoutValidator.isSafeCssLength("8px; background: url(http://evil)"));
		assertFalse(TabLayoutValidator.isSafeCssLength("expression(alert(1))"));
		assertFalse(TabLayoutValidator.isSafeCssLength("8px\u000b12px"));
		assertTrue(TabLayoutValidator.isSafeCssLength("8px 12px"));
		assertTrue(TabLayoutValidator.isSafeCssLength("clamp(110px, 28%, 170px)"));

		assertTrue(TabLayoutValidator.isSafeSingleCssLength("8rem"));
		assertTrue(TabLayoutValidator.isSafeSingleCssLength("150px"));
		assertTrue(TabLayoutValidator.isSafeSingleCssLength("clamp(110px, 28%, 170px)"));
		assertFalse(TabLayoutValidator.isSafeSingleCssLength("clamp(110px,\u000b28%, 170px)"));
		assertFalse(TabLayoutValidator.isSafeSingleCssLength("8rem 2rem"));
		assertFalse(TabLayoutValidator.isSafeSingleCssLength("8px 12px"));

		assertFalse(TabLayoutValidator.isSafeColumnTemplate("1fr; } body { display: none"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("url(evil.png) 1fr"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("1fr\u000b1fr"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("minmax(0, 1fr"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("minmax(0, 1fr))"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("var(--x) 1fr"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("repeat(99999999, 1fr)"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("repeat(25, 1fr)"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("repeat(0, 1fr)"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("repeat(2, repeat(2, 1fr))"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("repeat(2)"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("minmax()"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("(1fr)"));
		assertFalse(TabLayoutValidator.isSafeColumnTemplate("1fr ".repeat(70)));
		assertTrue(TabLayoutValidator.isSafeColumnTemplate("repeat(12, minmax(0, 1fr))"));
		assertTrue(TabLayoutValidator.isSafeColumnTemplate("repeat(auto-fit, minmax(240px, 1fr))"));
		assertTrue(TabLayoutValidator.isSafeColumnTemplate("repeat(auto-fill, fit-content(300px))"));
		assertTrue(TabLayoutValidator.isSafeColumnTemplate("calc((100% - 16px) / 2) 1fr"));
		assertTrue(TabLayoutValidator.isSafeColumnTemplate("2fr 1fr clamp(200px, 30%, 360px)"));

		assertFalse(TabLayoutValidator.validate("{\"gap\": \"8px; color: red\"}").isValid());
		assertTrue(TabLayoutValidator.validate("{\"gap\": \"8px 12px\"}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"labelWidth\": \"url(http://evil)\"}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"labelWidth\": \"8rem 2rem\"}").isValid());
		assertTrue(TabLayoutValidator.validate("{\"labelWidth\": \"8rem\"}").isValid());
		assertFalse(TabLayoutValidator.validate("{\"items\": [{\"type\": \"fieldGroup\", \"fieldGroup\": \"Delivery\", \"labelWidth\": \"8rem 2rem\"}]}").isValid());
		assertTrue(TabLayoutValidator.validate("{\"items\": [{\"type\": \"fieldGroup\", \"fieldGroup\": \"Delivery\", \"labelWidth\": \"12rem\"}]}").isValid());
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

			// HTML/XSS payloads must neither echo raw HTML tags nor emit HTML entities in plain-text model errors
			tab.setLayoutConfig("{\"density\":\"<img src=x onerror=alert(1)>\"}");
			AdempiereException xssEx = assertThrows(AdempiereException.class, () -> tab.saveEx());
			assertFalse(xssEx.getMessage().contains("<"), xssEx.getMessage());
			assertFalse(xssEx.getMessage().contains("&lt;"), xssEx.getMessage());

			tab.setLayoutConfig("{\"breakpoints\":{\"<img src=x onerror=alert(1)>\":{\"maxWidth\":50}}}");
			AdempiereException bpXssEx = assertThrows(AdempiereException.class, () -> tab.saveEx());
			assertFalse(bpXssEx.getMessage().contains("<"), bpXssEx.getMessage());
			assertFalse(bpXssEx.getMessage().contains("&lt;"), bpXssEx.getMessage());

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

		// Verify GridTab.computeNumColumns matches GridTab.getNumColumns() and handles YesNo/fieldOnly
		assertEquals(gridTab.getNumColumns(), GridTab.computeNumColumns(Arrays.asList(gridTab.getFields())));
		GridField labeledField = Mockito.mock(GridField.class);
		Mockito.when(labeledField.isDisplayed()).thenReturn(true);
		Mockito.when(labeledField.isToolbarOnlyButton()).thenReturn(false);
		Mockito.when(labeledField.getXPosition()).thenReturn(1);
		Mockito.when(labeledField.getColumnSpan()).thenReturn(1);
		Mockito.when(labeledField.isFieldOnly()).thenReturn(false);
		Mockito.when(labeledField.getDisplayType()).thenReturn(org.compiere.util.DisplayType.String);
		Mockito.when(labeledField.getColumnName()).thenReturn("Name");
		Mockito.when(labeledField.getRowSpan()).thenReturn(2);

		GridField yesNoField = Mockito.mock(GridField.class);
		Mockito.when(yesNoField.isDisplayed()).thenReturn(true);
		Mockito.when(yesNoField.isToolbarOnlyButton()).thenReturn(false);
		Mockito.when(yesNoField.getXPosition()).thenReturn(2);
		Mockito.when(yesNoField.getColumnSpan()).thenReturn(2);
		Mockito.when(yesNoField.isFieldOnly()).thenReturn(false);
		Mockito.when(yesNoField.getDisplayType()).thenReturn(org.compiere.util.DisplayType.YesNo);
		Mockito.when(yesNoField.getColumnName()).thenReturn("IsActive");
		Mockito.when(yesNoField.getRowSpan()).thenReturn(25);

		assertEquals(3, GridTab.computeNumColumns(Arrays.asList(labeledField, yesNoField)));

		// Verify generateFromGridFields clamps rowSpan > 24 to MAX_COLUMNS while preserving valid values like 2
		TabLayoutConfig clampedGen = TabLayoutConfig.generateFromGridFields(Arrays.asList(labeledField, yesNoField), 6);
		TabLayoutValidator.ValidationResult clampedValidation = TabLayoutValidator.validate(clampedGen.toJson());
		assertTrue(clampedValidation.isValid(), () -> "Clamped generated JSON invalid: " + clampedValidation.getErrorMessage());
		TabLayoutNode topGrid = clampedGen.getItems().get(0);
		assertEquals(2, topGrid.getItems().get(0).getRowSpan());
		assertEquals(TabLayoutValidator.MAX_COLUMNS, topGrid.getItems().get(1).getRowSpan());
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
		// Verify seeded System-level AD_SysConfig default is Grid (Legacy)
		MSysConfig systemDefault = new Query(Env.getCtx(), MSysConfig.Table_Name,
				"Name=? AND AD_Client_ID=0 AND AD_Org_ID=0", null)
				.setOnlyActiveRecords(true)
				.setParameters(MSysConfig.ZK_TABPANEL_LAYOUT)
				.first();
		assertNotNull(systemDefault, "Seeded System AD_SysConfig for ZK_TABPANEL_LAYOUT should exist");
		assertEquals(X_AD_Tab.FORMLAYOUTTYPE_GridLegacy, systemDefault.getValue());
		assertEquals(X_AD_Tab.FORMLAYOUTTYPE_GridLegacy,
				MSysConfig.getValue(MSysConfig.ZK_TABPANEL_LAYOUT, null, 0, 0));

		// Verify client-level override read/update with deterministic fixture & cleanup
		MSysConfig existing = new Query(Env.getCtx(), MSysConfig.Table_Name,
				"Name=? AND AD_Client_ID=? AND AD_Org_ID=0", null)
				.setParameters(MSysConfig.ZK_TABPANEL_LAYOUT, getAD_Client_ID())
				.first();
		String originalValue = existing != null ? existing.getValue() : null;
		boolean originalActive = existing != null && existing.isActive();
		MSysConfig config = existing;
		boolean created = false;
		try {
			if (config == null) {
				config = new MSysConfig(Env.getCtx(), 0, null);
				config.setName(MSysConfig.ZK_TABPANEL_LAYOUT);
				config.setAD_Org_ID(0);
				created = true;
			}
			config.setIsActive(true);
			config.setValue(X_AD_Tab.FORMLAYOUTTYPE_GridLegacy);
			config.saveEx(null);
			CacheMgt.get().reset(MSysConfig.Table_Name);

			assertEquals(X_AD_Tab.FORMLAYOUTTYPE_GridLegacy,
					MSysConfig.getValue(MSysConfig.ZK_TABPANEL_LAYOUT, X_AD_Tab.FORMLAYOUTTYPE_GridLegacy,
							getAD_Client_ID(), 0));

			config.setValue(X_AD_Tab.FORMLAYOUTTYPE_CSSGrid);
			config.saveEx(null);
			CacheMgt.get().reset(MSysConfig.Table_Name);

			assertEquals(X_AD_Tab.FORMLAYOUTTYPE_CSSGrid,
					MSysConfig.getValue(MSysConfig.ZK_TABPANEL_LAYOUT, X_AD_Tab.FORMLAYOUTTYPE_GridLegacy,
							getAD_Client_ID(), 0));
		} finally {
			if (created && config != null && config.get_ID() > 0) {
				config.deleteEx(true, null);
			} else if (!created && existing != null) {
				existing.setValue(originalValue);
				existing.setIsActive(originalActive);
				existing.saveEx(null);
			}
			CacheMgt.get().reset(MSysConfig.Table_Name);
		}
	}

	@Test
	public void testFindFieldsForGroupStickySemantics() {
		GridField fDocNo = mockDisplayedField("DocumentNo", null, null, null);
		GridField fTotalLines = mockDisplayedField("TotalLines", "Totals", "uu-totals-1", X_AD_FieldGroup.FIELDGROUPTYPE_Collapse);
		GridField fGrandTotal = mockDisplayedField("GrandTotal", null, null, null);
		GridField fTaxAmt = mockDisplayedField("TaxAmt", "Ignored", "uu-ignored", X_AD_FieldGroup.FIELDGROUPTYPE_DoNothing);
		GridField fDocStatus = mockDisplayedField("DocStatus", "Status", "uu-status-1", X_AD_FieldGroup.FIELDGROUPTYPE_Label);
		GridField fDocAction = mockDisplayedField("DocAction", null, null, null);

		List<GridField> allFields = List.of(fDocNo, fTotalLines, fGrandTotal, fTaxAmt, fDocStatus, fDocAction);

		// All sticky members of "Totals" (including DoNothing field that does not start a new group)
		List<GridField> byName = CssGridTabpanelLayout.findFieldsForGroup(
				allFields, null, "Totals", Collections.emptySet(), Collections.emptySet());
		assertEquals(List.of(fTotalLines, fGrandTotal, fTaxAmt), byName);

		// Matching by UUID (case-insensitive)
		List<GridField> byUU = CssGridTabpanelLayout.findFieldsForGroup(
				allFields, "UU-TOTALS-1", null, Collections.emptySet(), Collections.emptySet());
		assertEquals(List.of(fTotalLines, fGrandTotal, fTaxAmt), byUU);

		// When UUID does not match any group in the tab (e.g. placeholder or cross-instance UUID),
		// fall back to fieldGroup name
		List<GridField> fallbackToName = CssGridTabpanelLayout.findFieldsForGroup(
				allFields, "<AD_FieldGroup_UU for Totals>", "Totals", Collections.emptySet(), Collections.emptySet());
		assertEquals(List.of(fTotalLines, fGrandTotal, fTaxAmt), fallbackToName);

		// When UUID matches a group in the tab, UUID takes precedence over fieldGroup name
		List<GridField> uuPrecedence = CssGridTabpanelLayout.findFieldsForGroup(
				allFields, "uu-totals-1", "Status", Collections.emptySet(), Collections.emptySet());
		assertEquals(List.of(fTotalLines, fGrandTotal, fTaxAmt), uuPrecedence);

		// Explicitly placing the first field ("totallines") elsewhere must not orphan subsequent sticky members
		List<GridField> afterExplicitFirst = CssGridTabpanelLayout.findFieldsForGroup(
				allFields, null, "Totals", Collections.emptySet(), Set.of("totallines"));
		assertEquals(List.of(fGrandTotal, fTaxAmt), afterExplicitFirst);

		// Next sticky group starts cleanly and includes its subsequent null-group member
		List<GridField> statusGroup = CssGridTabpanelLayout.findFieldsForGroup(
				allFields, null, "Status", Collections.emptySet(), Collections.emptySet());
		assertEquals(List.of(fDocStatus, fDocAction), statusGroup);
	}

	@Test
	public void testBreakpointNullAndMissingMaxWidthRejected() {
		TabLayoutValidator.ValidationResult nullEntry = TabLayoutValidator.validate("{\"breakpoints\":{\"sm\":null}}");
		assertFalse(nullEntry.isValid());
		assertTrue(nullEntry.getErrorMessage().contains("must not be null"));

		TabLayoutValidator.ValidationResult missingWidth = TabLayoutValidator.validate("{\"breakpoints\":{\"sm\":{\"columns\":1}}}");
		assertFalse(missingWidth.isValid());
		assertTrue(missingWidth.getErrorMessage().contains("maxWidth is required"));
	}

	@Test
	public void testGenerateFromGridFieldsDeduplicationAndLabelPlacementSpan() {
		GridField fBlank = mockDisplayedField("   ", null, null, null);
		GridField fLeft = mockDisplayedField("DocumentNo", null, null, null);
		Mockito.when(fLeft.getColumnSpan()).thenReturn(2);
		Mockito.when(fLeft.getLabelPlacement()).thenReturn(X_AD_Field.LABELPLACEMENT_Left);

		GridField fDup = mockDisplayedField("documentno", null, null, null);
		Mockito.when(fDup.getColumnSpan()).thenReturn(2);

		GridField fAbove = mockDisplayedField("Description", null, null, null);
		Mockito.when(fAbove.getColumnSpan()).thenReturn(2);
		Mockito.when(fAbove.getLabelPlacement()).thenReturn(X_AD_Field.LABELPLACEMENT_Above);

		GridField fNone = mockDisplayedField("Note", null, null, null);
		Mockito.when(fNone.getColumnSpan()).thenReturn(2);
		Mockito.when(fNone.getLabelPlacement()).thenReturn(X_AD_Field.LABELPLACEMENT_None);

		TabLayoutConfig generated = TabLayoutConfig.generateFromGridFields(
				List.of(fBlank, fLeft, fDup, fAbove, fNone), 6);
		TabLayoutValidator.ValidationResult res = TabLayoutValidator.validate(generated.toJson());
		assertTrue(res.isValid(), res.getErrorMessage());

		assertEquals(1, generated.getItems().size());
		List<TabLayoutNode> gridItems = generated.getItems().get(0).getItems();
		assertEquals(3, gridItems.size());

		assertEquals("DocumentNo", gridItems.get(0).getColumnName());
		assertEquals(3, gridItems.get(0).getColSpan()); // side label adds +1

		assertEquals("Description", gridItems.get(1).getColumnName());
		assertEquals(2, gridItems.get(1).getColSpan()); // label above does not add +1
		assertEquals(TabLayoutConfig.LABEL_ABOVE, gridItems.get(1).getLabelPlacement());

		assertEquals("Note", gridItems.get(2).getColumnName());
		assertEquals(2, gridItems.get(2).getColSpan()); // label none does not add +1
		assertEquals(TabLayoutConfig.LABEL_NONE, gridItems.get(2).getLabelPlacement());
	}

	private GridField mockDisplayedField(String columnName, String fieldGroup, String fieldGroupUU, String fieldGroupType) {
		GridField field = Mockito.mock(GridField.class);
		Mockito.when(field.isDisplayed()).thenReturn(true);
		Mockito.when(field.getColumnName()).thenReturn(columnName);
		Mockito.when(field.getFieldGroup()).thenReturn(fieldGroup);
		Mockito.when(field.getFieldGroupUU()).thenReturn(fieldGroupUU);
		Mockito.when(field.getFieldGroupType()).thenReturn(fieldGroupType);
		return field;
	}
}

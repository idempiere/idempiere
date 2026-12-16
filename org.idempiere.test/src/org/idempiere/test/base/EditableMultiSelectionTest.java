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
 *                                                                     *
 * Contributors:                                                       *
 * - devCoffee                                                         *
 **********************************************************************/
package org.idempiere.test.base;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.adempiere.base.annotation.Parameter;
import org.adempiere.base.annotation.ParameterEditable;
import org.compiere.process.ProcessInfoParameter;
import org.compiere.process.SvrProcess;
import org.compiere.util.EditableMultiSelection;
import org.compiere.util.KeyNamePair;
import org.compiere.util.ValueNamePair;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link EditableMultiSelection} and the {@link ParameterEditable} process field injection.
 */
public class EditableMultiSelectionTest
{
	@Test
	public void testParseWithEditedValues()
	{
		EditableMultiSelection selection = EditableMultiSelection.parse("10[QtyEntered:2.5,DatePromised:2026-12-02];20;30[IsActive:Y]");

		assertEquals(List.of(10, 20, 30), selection.getIDs());

		Map<String, Map<String, String>> records = selection.toParameterMap();
		assertEquals(List.of("10", "20", "30"), List.copyOf(records.keySet()));
		assertEquals(Map.of("QtyEntered", "2.5", "DatePromised", "2026-12-02"), records.get("10"));
		assertTrue(records.get("20").isEmpty());
		assertEquals("Y", records.get("30").get("IsActive"));
	}

	@Test
	public void testFormatAndParseWithReservedCharacters()
	{
		Map<String, Object> values = new LinkedHashMap<>();
		values.put("Description", "a;b,c[d]e:f\\g");
		values.put("QtyEntered", new BigDecimal("1000.500"));
		values.put("DatePromised", Timestamp.valueOf("2026-01-31 00:00:00"));
		values.put("MovementDate", Timestamp.valueOf("2026-01-31 13:45:10"));
		values.put("IsSOTrx", Boolean.FALSE);
		values.put("C_UOM_ID", new KeyNamePair(100, "Each"));
		values.put("DeliveryRule", new ValueNamePair("A", "Availability"));
		values.put("Note", null);

		EditableMultiSelection selection = new EditableMultiSelection();
		selection.add(5, values);
		selection.add(7, null);
		String text = selection.format();

		assertEquals("5[Description:a\\;b\\,c\\[d\\]e\\:f\\\\g,QtyEntered:1000.5,DatePromised:2026-01-31,"
				+ "MovementDate:2026-01-31 13\\:45\\:10,IsSOTrx:N,C_UOM_ID:100,DeliveryRule:A];7", text);

		EditableMultiSelection parsed = EditableMultiSelection.parse(text);
		assertEquals("a;b,c[d]e:f\\g", parsed.getValues(5).get("Description"));
		assertEquals("2026-01-31 13:45:10", parsed.getValues(5).get("MovementDate"));
		assertEquals("100", parsed.getValues(5).get("C_UOM_ID"));
		assertFalse(parsed.getValues(5).containsKey("Note"));
		assertEquals(text, parsed.format());
	}

	@Test
	public void testParsePlainIDListAndEmptyValue()
	{
		assertEquals(List.of(1, 2, 3), EditableMultiSelection.parse("1,2,3").getIDs());
		assertTrue(EditableMultiSelection.parse(null).toParameterMap().isEmpty());
		assertTrue(EditableMultiSelection.parse("  ").toParameterMap().isEmpty());
		assertNull(new EditableMultiSelection().format());
		assertEquals("", EditableMultiSelection.parse("1[Description:]").getValues(1).get("Description"));
	}

	@Test
	public void testParseMalformedText()
	{
		assertThrows(IllegalArgumentException.class, () -> EditableMultiSelection.parse("1[Qty:2"));
		assertThrows(IllegalArgumentException.class, () -> EditableMultiSelection.parse("abc"));
		assertThrows(IllegalArgumentException.class, () -> EditableMultiSelection.parse("1[Qty]"));
		assertThrows(IllegalArgumentException.class, () -> EditableMultiSelection.parse("1[Qty:2]x"));
		assertThrows(IllegalArgumentException.class, () -> EditableMultiSelection.parse("[Qty:2]"));
	}

	@Test
	public void testParameterEditableInjection() throws Exception
	{
		ProcessInfoParameter[] parameters = new ProcessInfoParameter[] {
			new ProcessInfoParameter("M_Product_ID", "10[QtyEntered:2.5];20", null, null, null),
			new ProcessInfoParameter("C_BPartner_ID", "30[Description:x\\:y]", null, null, null),
			new ProcessInfoParameter("M_Warehouse_ID", null, null, null, null),
			new ProcessInfoParameter("Description", "Test", null, null, null)
		};
		TestProcess process = new TestProcess(parameters);
		Method autoFillParameters = SvrProcess.class.getDeclaredMethod("autoFillParameters");
		autoFillParameters.setAccessible(true);
		autoFillParameters.invoke(process);

		// matched by the "p_" prefix
		assertEquals(List.of("10", "20"), List.copyOf(process.p_M_Product_ID.keySet()));
		assertEquals(Map.of("QtyEntered", "2.5"), process.p_M_Product_ID.get("10"));
		assertTrue(process.p_M_Product_ID.get("20").isEmpty());
		// matched by the annotation name
		assertEquals("x:y", process.partners.get("30").get("Description"));
		// empty parameter gives an empty map
		assertNotNull(process.p_M_Warehouse_ID);
		assertTrue(process.p_M_Warehouse_ID.isEmpty());
		// @Parameter still works
		assertEquals("Test", process.p_Description);
	}

	/**
	 * Process with {@link ParameterEditable} fields, the parameters are given without database
	 */
	private static class TestProcess extends SvrProcess
	{
		@ParameterEditable
		private Map<String, Map<String, String>> p_M_Product_ID;
		@ParameterEditable(name = "C_BPartner_ID")
		private Map<String, Map<String, String>> partners;
		@ParameterEditable
		private Map<String, Map<String, String>> p_M_Warehouse_ID;
		@Parameter
		private String p_Description;

		private final ProcessInfoParameter[] parameters;

		private TestProcess(ProcessInfoParameter[] parameters)
		{
			this.parameters = parameters;
		}

		@Override
		protected ProcessInfoParameter[] getParameter()
		{
			return parameters;
		}

		@Override
		protected void prepare()
		{
		}

		@Override
		protected String doIt() throws Exception
		{
			return null;
		}
	}
}

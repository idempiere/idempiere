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
 * - hengsin                                                           *
 **********************************************************************/
package org.idempiere.test.base;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.compiere.impexp.ImpFormat;
import org.compiere.impexp.ImpFormatRow;
import org.compiere.model.I_I_Product;
import org.compiere.model.Query;
import org.compiere.model.X_AD_ImpFormat;
import org.compiere.model.X_AD_ImpFormat_Row;
import org.compiere.model.X_I_Product;
import org.compiere.util.Env;
import org.idempiere.test.AbstractTestCase;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link ImpFormat}.
 */
public class ImpFormatTest extends AbstractTestCase
{
	private ImpFormat createProductImpFormat()
	{
		ImpFormat format = new ImpFormat("TestProductImport", I_I_Product.Table_ID, X_AD_ImpFormat.FORMATTYPE_CommaSeparated);
		format.addRow(new ImpFormatRow(10, I_I_Product.COLUMNNAME_Value, 1, 0, X_AD_ImpFormat_Row.DATATYPE_String, 40, I_I_Product.COLUMNNAME_Value));
		format.addRow(new ImpFormatRow(20, I_I_Product.COLUMNNAME_Name, 2, 0, X_AD_ImpFormat_Row.DATATYPE_String, 60, I_I_Product.COLUMNNAME_Name));
		format.addRow(new ImpFormatRow(30, I_I_Product.COLUMNNAME_UPC, 3, 0, X_AD_ImpFormat_Row.DATATYPE_String, 30, I_I_Product.COLUMNNAME_UPC));
		return format;
	}

	@Test
	public void testUpdateDBWithErrorSuccessAndDuplicateDetection()
	{
		ImpFormat format = createProductImpFormat();
		String value1 = "IMPFORMAT_TEST_VAL_1";
		String name1 = "ImpFormat Test Product 1";
		String upc1 = "IMPFORMAT_TEST_UPC_1";
		String value2 = "IMPFORMAT_TEST_VAL_2";
		String name3 = "ImpFormat Test Product 3";

		// 1. Insert first product via updateDBWithError
		String error = format.updateDBWithError(Env.getCtx(), value1 + "," + name1 + "," + upc1, getTrxName());
		assertNull(error, "Expected null error on valid insert, got: " + error);

		X_I_Product inserted = new Query(Env.getCtx(), I_I_Product.Table_Name, "Value=?", getTrxName())
				.setParameters(value1)
				.setClient_ID()
				.firstOnly();
		assertNotNull(inserted, "Inserted I_Product record should exist in transaction");
		assertEquals(name1, inserted.getName(), "Inserted I_Product Name should match");

		// 2. Duplicate by Value (m_tableUnique2) should fail with descriptive message
		String dupValueError = format.updateDBWithError(Env.getCtx(), value1 + ",ImpFormat Different Name 1,", getTrxName());
		assertNotNull(dupValueError, "Expected error for duplicate Value");
		assertTrue(dupValueError.startsWith("Not Inserted, Old ID="), "Unexpected duplicate Value message: " + dupValueError);

		// 3. Distinct Value sharing an existing Name should succeed (Name fallback applies only when UPC and Value are absent)
		assertNull(format.updateDBWithError(Env.getCtx(), value2 + "," + name1 + ",", getTrxName()),
				"Expected null error for distinct Value even if Name matches another row");

		// 4. Duplicate by Name (m_tableUnique3) when both UPC and Value are absent should fail
		assertNull(format.updateDBWithError(Env.getCtx(), "," + name3 + ",", getTrxName()),
				"Expected null error when inserting product with Name only");
		String dupNameError = format.updateDBWithError(Env.getCtx(), "," + name3 + ",", getTrxName());
		assertNotNull(dupNameError, "Expected error for duplicate Name when UPC and Value are absent");
		assertTrue(dupNameError.startsWith("Not Inserted, Old ID="), "Unexpected duplicate Name message: " + dupNameError);

		// 5. Cross-row match (upc1 matches row 1, value2 matches row 2 -> count == 2) should be rejected
		String multiMatchError = format.updateDBWithError(Env.getCtx(), value2 + ",ImpFormat Different Name 2," + upc1, getTrxName());
		assertNotNull(multiMatchError, "Expected error when input matches multiple existing rows");
		assertTrue(multiMatchError.startsWith("Not Inserted, Multiple matches (2)"),
				"Unexpected multiple-match message: " + multiMatchError);

		int totalCount = new Query(Env.getCtx(), I_I_Product.Table_Name, "Value IN (?, ?)", getTrxName())
				.setParameters(value1, value2)
				.setClient_ID()
				.count();
		assertEquals(2, totalCount, "Multiple-match input must not insert a duplicate row");
	}

	@Test
	public void testUpdateDBDelegatesToUpdateDBWithError()
	{
		ImpFormat format = createProductImpFormat();
		assertTrue(format.updateDB(Env.getCtx(), "IMPFORMAT_WRAP_VAL_1,ImpFormat Wrapper Product 1,", getTrxName()),
				"updateDB should return true on valid insert");
		assertFalse(format.updateDB(Env.getCtx(), "IMPFORMAT_WRAP_VAL_1,ImpFormat Wrapper Product Duplicate,", getTrxName()),
				"updateDB should return false on duplicate Value");
		assertFalse(format.updateDB(Env.getCtx(), "", getTrxName()),
				"updateDB should return false on empty line");
	}

	@Test
	public void testUpdateDBWithErrorInvalidLines()
	{
		ImpFormat format = createProductImpFormat();

		assertEquals("No Line", format.updateDBWithError(Env.getCtx(), null, getTrxName()));
		assertEquals("No Line", format.updateDBWithError(Env.getCtx(), "   ", getTrxName()));

		String nothingParsed = format.updateDBWithError(Env.getCtx(), ",,", getTrxName());
		assertNotNull(nothingParsed, "Expected error when nothing is parsed");
		assertTrue(nothingParsed.startsWith("Nothing parsed from:"), "Unexpected message: " + nothingParsed);
	}

	@Test
	public void testUpdateDBWithErrorDatabaseFailure()
	{
		ImpFormat format = new ImpFormat("TestProductImportError", I_I_Product.Table_ID, X_AD_ImpFormat.FORMATTYPE_CommaSeparated);
		format.addRow(new ImpFormatRow(10, I_I_Product.COLUMNNAME_Value, 1, 0, X_AD_ImpFormat_Row.DATATYPE_String, 40, I_I_Product.COLUMNNAME_Value));
		format.addRow(new ImpFormatRow(20, I_I_Product.COLUMNNAME_ProductType, 2, 0, X_AD_ImpFormat_Row.DATATYPE_String, 20, I_I_Product.COLUMNNAME_ProductType));

		String error = format.updateDBWithError(Env.getCtx(), "IMPFORMAT_TEST_ERR_VAL,INVALID_TOO_LONG", getTrxName());
		assertNotNull(error, "Expected database error message for value exceeding ProductType column length");
		assertTrue(error.startsWith("Update failed"), "Expected 'Update failed' prefix, got: " + error);
	}

	@Test
	public void testParseStringPreservesBackslashAndApostrophe()
	{
		ImpFormat format = createProductImpFormat();
		String value = "IMPFORMAT_TEST_BS_1";
		String name = "O'Brien\\Part\\1";

		String error = format.updateDBWithError(Env.getCtx(), value + "," + name + ",", getTrxName());
		assertNull(error, "Expected null error on insert with backslash and apostrophe, got: " + error);

		X_I_Product inserted = new Query(Env.getCtx(), I_I_Product.Table_Name, "Value=?", getTrxName())
				.setParameters(value)
				.setClient_ID()
				.firstOnly();
		assertNotNull(inserted, "Inserted I_Product record should exist in transaction");
		assertEquals(name, inserted.getName(), "Backslash and apostrophe should be stored verbatim");
	}
}

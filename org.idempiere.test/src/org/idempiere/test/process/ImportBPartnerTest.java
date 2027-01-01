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
package org.idempiere.test.process;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Properties;

import org.compiere.model.MBPartner;
import org.compiere.model.MProcess;
import org.compiere.model.Query;
import org.compiere.model.X_I_BPartner;
import org.compiere.process.ImportBPartner;
import org.compiere.process.ProcessInfo;
import org.compiere.process.ProcessInfoParameter;
import org.compiere.util.Env;
import org.compiere.util.Util;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link MBPartner#MBPartner(X_I_BPartner)} and {@link ImportBPartner}.
 */
public class ImportBPartnerTest extends AbstractTestCase
{
	@Test
	public void testConstructorWithoutValueDoesNotUseEmailOrContactName()
	{
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();

		X_I_BPartner impBP = new X_I_BPartner(ctx, 0, trxName);
		impBP.setName("Test Import BP No Value");
		impBP.setEMail("test.import.bp@example.com");
		impBP.setContactName("Test Import Contact");
		impBP.setC_BP_Group_ID(DictionaryIDs.C_BP_Group.STANDARD_CUSTOMERS.id);

		MBPartner bp = new MBPartner(impBP);
		assertTrue(Util.isEmpty(bp.getValue()), "Value should remain empty before save when I_BPartner.Value is null");
		assertNotEquals(impBP.getEMail(), bp.getValue(), "Value must not fall back to EMail");
		assertNotEquals(impBP.getContactName(), bp.getValue(), "Value must not fall back to ContactName");

		bp.saveEx();
		assertFalse(Util.isEmpty(bp.getValue()), "Value should be auto-generated on save");
		assertNotEquals(impBP.getEMail(), bp.getValue(), "Auto-generated Value must not be EMail");
		assertNotEquals(impBP.getContactName(), bp.getValue(), "Auto-generated Value must not be ContactName");

		// Explicit Value should still be preserved
		String explicitValue = "IMP_BP_" + System.currentTimeMillis();
		X_I_BPartner impBPWithValue = new X_I_BPartner(ctx, 0, trxName);
		impBPWithValue.setValue(explicitValue);
		impBPWithValue.setName("Test Import BP With Value");
		impBPWithValue.setEMail("explicit.bp@example.com");
		impBPWithValue.setContactName("Explicit Contact");
		impBPWithValue.setC_BP_Group_ID(DictionaryIDs.C_BP_Group.STANDARD_CUSTOMERS.id);

		MBPartner bpWithValue = new MBPartner(impBPWithValue);
		assertEquals(explicitValue, bpWithValue.getValue(), "Explicit I_BPartner.Value should be copied");
		bpWithValue.saveEx();
		assertEquals(explicitValue, bpWithValue.getValue(), "Explicit Value should be preserved after save");
	}

	@Test
	public void testImportBPartnerWithoutValue()
	{
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();
		String suffix = String.valueOf(System.currentTimeMillis());

		X_I_BPartner impBP1 = new X_I_BPartner(ctx, 0, trxName);
		impBP1.setName("Test Import BP One " + suffix);
		impBP1.setEMail("imp.bp1." + suffix + "@example.com");
		impBP1.setContactName("Contact One " + suffix);
		impBP1.setC_BP_Group_ID(DictionaryIDs.C_BP_Group.STANDARD_CUSTOMERS.id);
		impBP1.setIsCustomer(true);
		impBP1.saveEx();
		// PO.saveNew() auto-populates Value via DB.getDocumentNo(); clear it via update to test the empty-Value path
		impBP1.setValue(null);
		impBP1.saveEx();

		X_I_BPartner impBP2 = new X_I_BPartner(ctx, 0, trxName);
		impBP2.setName("Test Import BP Two " + suffix);
		impBP2.setEMail("imp.bp2." + suffix + "@example.com");
		impBP2.setContactName("Contact Two " + suffix);
		impBP2.setC_BP_Group_ID(DictionaryIDs.C_BP_Group.STANDARD_CUSTOMERS.id);
		impBP2.setIsCustomer(true);
		impBP2.saveEx();
		impBP2.setValue(null);
		impBP2.saveEx();

		impBP1.load(trxName);
		impBP2.load(trxName);
		assertNull(impBP1.getValue(), "First I_BPartner.Value should be null before import");
		assertNull(impBP2.getValue(), "Second I_BPartner.Value should be null before import");

		MProcess process = new Query(ctx, MProcess.Table_Name, "Classname=?", trxName)
				.setParameters(ImportBPartner.class.getName())
				.first();
		assertNotNull(process, "ImportBPartner AD_Process not found");

		ProcessInfo pi = new ProcessInfo(process.getName(), process.getAD_Process_ID());
		pi.setAD_Client_ID(getAD_Client_ID());
		pi.setAD_User_ID(getAD_User_ID());
		pi.setTransactionName(trxName);
		pi.setParameter(new ProcessInfoParameter[] {
				new ProcessInfoParameter("AD_Client_ID", BigDecimal.valueOf(getAD_Client_ID()), null, null, null),
				new ProcessInfoParameter("DeleteOldImported", "N", null, null, null),
				new ProcessInfoParameter("IsValidateOnly", Boolean.FALSE, null, null, null)
		});

		// Isolate to fixture rows and suppress internal commits so AbstractTestCase rolls back everything cleanly
		ImportBPartner importProcess = new ImportBPartner()
		{
			@Override
			public String getWhereClause()
			{
				return super.getWhereClause() + " AND I_BPartner_ID IN ("
						+ impBP1.getI_BPartner_ID() + "," + impBP2.getI_BPartner_ID() + ")";
			}

			@Override
			protected void commitEx() throws SQLException
			{
				// no-op: keep changes within test transaction for automatic rollback
			}
		};

		boolean started = importProcess.startProcess(ctx, pi, getTrx());
		assertTrue(started, "ImportBPartner process failed to start: " + pi.getSummary());
		assertFalse(pi.isError(), pi.getSummary());

		impBP1.load(trxName);
		impBP2.load(trxName);

		assertTrue(impBP1.isI_IsImported(), "First I_BPartner should be imported: " + impBP1.getI_ErrorMsg());
		assertTrue(impBP2.isI_IsImported(), "Second I_BPartner should be imported: " + impBP2.getI_ErrorMsg());
		assertTrue(Util.isEmpty(impBP1.getI_ErrorMsg(), true), "First I_BPartner should have no error message: " + impBP1.getI_ErrorMsg());
		assertTrue(Util.isEmpty(impBP2.getI_ErrorMsg(), true), "Second I_BPartner should have no error message: " + impBP2.getI_ErrorMsg());

		assertTrue(impBP1.getC_BPartner_ID() > 0, "First C_BPartner_ID should be set");
		assertTrue(impBP2.getC_BPartner_ID() > 0, "Second C_BPartner_ID should be set");
		assertNotEquals(impBP1.getC_BPartner_ID(), impBP2.getC_BPartner_ID(),
				"Two I_BPartner rows with null Value should create two distinct BPartners");

		MBPartner bp1 = new MBPartner(ctx, impBP1.getC_BPartner_ID(), trxName);
		MBPartner bp2 = new MBPartner(ctx, impBP2.getC_BPartner_ID(), trxName);

		assertFalse(Util.isEmpty(bp1.getValue()), "First BP should have auto-generated Value");
		assertFalse(Util.isEmpty(bp2.getValue()), "Second BP should have auto-generated Value");
		assertNotEquals(bp1.getValue(), bp2.getValue(), "Auto-generated BP Values should be distinct");
		assertEquals(bp1.getValue(), impBP1.getValue(), "I_BPartner.Value should be updated with generated BP Value");
		assertEquals(bp2.getValue(), impBP2.getValue(), "I_BPartner.Value should be updated with generated BP Value");
		assertNotEquals(impBP1.getEMail(), bp1.getValue(), "BP Value must not be EMail");
		assertNotEquals(impBP1.getContactName(), bp1.getValue(), "BP Value must not be ContactName");
		assertNotEquals(impBP2.getEMail(), bp2.getValue(), "BP Value must not be EMail");
		assertNotEquals(impBP2.getContactName(), bp2.getValue(), "BP Value must not be ContactName");
	}
}

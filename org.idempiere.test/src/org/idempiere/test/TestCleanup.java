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
package org.idempiere.test;

import java.util.Arrays;

import org.adempiere.exceptions.AdempiereException;
import org.compiere.util.DB;
import org.compiere.util.Trx;

/**
 * Deletes records that tests or the code they run commit outside the test transaction,
 * so they are not removed by the rollback at the end of the test.
 * The methods are meant for isolated test classes: they delete by name pattern or by ID snapshot.
 */
public final class TestCleanup {

	private TestCleanup() {
	}

	/**
	 * Delete what a test committed for its test tables and that is not removed with the tables and columns:
	 * the table ID sequence of each table, and the elements created for its columns.
	 * Elements still used by a column are kept.
	 * @param tableNames names of the test tables
	 * @throws AdempiereException if anything could not be deleted, after trying all tables
	 */
	public static void deleteTableLeftovers(String... tableNames) {
		AdempiereException failure = null;
		for (String tableName : tableNames) {
			String pattern = tableName.replace("!", "!!").replace("_", "!_").replace("%", "!%") + "!_%";
			String elements = "SELECT e.AD_Element_ID FROM AD_Element e"
					+ " WHERE (e.ColumnName LIKE ? ESCAPE '!' OR e.ColumnName LIKE 'MAX!_OBJECT!_NAME!_LENGTH!_012345!_TestColumnName!_T!_%' ESCAPE '!')"
					+ " AND NOT EXISTS (SELECT 1 FROM AD_Column c WHERE c.AD_Element_ID=e.AD_Element_ID)";
			failure = execute(failure, "leftovers of test table " + tableName,
					new String[] {
						"DELETE FROM AD_Sequence WHERE Name=? AND IsTableID='Y'",
						"DELETE FROM AD_Element_Trl WHERE AD_Element_ID IN (" + elements + ")",
						"DELETE FROM AD_Element WHERE AD_Element_ID IN (" + elements + ")"
					},
					new Object[][] { {tableName}, {pattern}, {pattern} });
		}
		if (failure != null)
			throw failure;
	}

	/**
	 * @param AD_Client_ID tenant
	 * @return IDs of the print formats of the tenant
	 */
	public static int[] getPrintFormatIds(int AD_Client_ID) {
		return DB.getIDsEx(null, "SELECT AD_PrintFormat_ID FROM AD_PrintFormat WHERE AD_Client_ID=?", AD_Client_ID);
	}

	/**
	 * Delete the print formats of the tenant that are not in keepIds, with their items and translations.
	 * Report processes create (and commit) print formats when they copy a system format to the tenant
	 * or when the report has none. References from process instances are cleared first.
	 * @param AD_Client_ID tenant
	 * @param keepIds IDs from {@link #getPrintFormatIds(int)} taken before the test
	 * @throws AdempiereException if a print format could not be deleted, after trying all of them
	 */
	public static void deletePrintFormatsExcept(int AD_Client_ID, int[] keepIds) {
		AdempiereException failure = null;
		for (int id : getPrintFormatIds(AD_Client_ID)) {
			if (Arrays.stream(keepIds).anyMatch(keep -> keep == id))
				continue;
			failure = execute(failure, "print format " + id,
					new String[] {
						"UPDATE AD_PInstance SET AD_PrintFormat_ID=NULL WHERE AD_PrintFormat_ID=?",
						"DELETE FROM AD_PrintFormatItem_Trl WHERE AD_PrintFormatItem_ID IN (SELECT AD_PrintFormatItem_ID FROM AD_PrintFormatItem WHERE AD_PrintFormat_ID=?)",
						"DELETE FROM AD_PrintFormatItem WHERE AD_PrintFormat_ID=?",
						"DELETE FROM AD_PrintFormat_Trl WHERE AD_PrintFormat_ID=?",
						"DELETE FROM AD_PrintFormat WHERE AD_PrintFormat_ID=?"
					},
					new Object[][] { {id}, {id}, {id}, {id}, {id} });
		}
		if (failure != null)
			throw failure;
	}

	/**
	 * Run the statements in one transaction, commit when all succeed, roll back otherwise
	 * @param failure failure of an earlier call, or null
	 * @return failure, with this failure added (as the failure or as a suppressed exception), or null when all succeeded
	 */
	private static AdempiereException execute(AdempiereException failure, String what, String[] sqls, Object[][] params) {
		Trx trx = Trx.get(Trx.createTrxName("TestCleanup"), true);
		try {
			for (int i = 0; i < sqls.length; i++)
				DB.executeUpdateEx(sqls[i], params[i], trx.getTrxName());
			trx.commit(true);
		} catch (Exception e) {
			trx.rollback();
			AdempiereException error = new AdempiereException("TestCleanup: could not delete " + what, e);
			if (failure == null)
				failure = error;
			else
				failure.addSuppressed(error);
		} finally {
			trx.close();
		}
		return failure;
	}
}

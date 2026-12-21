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
 * - hengsin                         								   *
 **********************************************************************/
package org.idempiere.test;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.util.ServerContext;
import org.compiere.model.MBPartner;
import org.compiere.model.MBPartnerLocation;
import org.compiere.model.PO;
import org.compiere.model.Query;
import org.compiere.util.CLogger;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.Trx;

/**
 * Per worker thread copies of shared demo business partners.<br/>
 * Completing an invoice or shipment locks the business partner row (credit status and open balance
 * update) until the test transaction rolls back. When tests running in parallel share one partner,
 * such as Patio or Joe Block, they wait for each other and fail with a lock timeout.<br/>
 * Each worker thread gets its own committed copy of the partner, created on first use (looked up by
 * Value first, in case an earlier run was stopped before its cleanup). Tests on the same thread never
 * run at the same time, so they can share the copy. Balances only change inside the test transactions,
 * which are rolled back. The copies are deleted by {@link #deleteCopiesWithSQL()} when the test JVM ends.
 */
public final class TestBPartners {

	private static final AtomicInteger threadCounter = new AtomicInteger();
	private static final ThreadLocal<Integer> threadIndex = ThreadLocal.withInitial(threadCounter::incrementAndGet);
	/** Value of the copy -> C_BPartner_ID */
	private static final Map<String, Integer> copies = new ConcurrentHashMap<>();

	private TestBPartners() {
	}

	/**
	 * @return copy of vendor Patio for the current thread
	 */
	public static MBPartner getPatio() {
		return getCopy(DictionaryIDs.C_BPartner.PATIO.id, "Patio");
	}

	/**
	 * @return copy of customer Joe Block for the current thread
	 */
	public static MBPartner getJoeBlock() {
		return getCopy(DictionaryIDs.C_BPartner.JOE_BLOCK.id, "JoeBlock");
	}

	private static MBPartner getCopy(int C_BPartner_ID, String prefix) {
		String value = "UnitTest_" + prefix + "_" + threadIndex.get();
		int id = copies.computeIfAbsent(value, v -> findOrCreate(C_BPartner_ID, v));
		return MBPartner.get(Env.getCtx(), id);
	}

	private static synchronized int findOrCreate(int C_BPartner_ID, String value) {
		int id = new Query(Env.getCtx(), MBPartner.Table_Name, "Value=?", null)
				.setClient_ID()
				.setParameters(value)
				.firstId();
		if (id > 0)
			return id;

		// save the partner and all its locations in one transaction, so a failure leaves no partner without locations
		Trx trx = Trx.get(Trx.createTrxName("TestBPartners"), true);
		try {
			MBPartner from = new MBPartner(Env.getCtx(), C_BPartner_ID, trx.getTrxName());
			// Query.list throws on a database error, getLocations would return an empty array
			List<MBPartnerLocation> fromLocations = new Query(Env.getCtx(), MBPartnerLocation.Table_Name, "C_BPartner_ID=? AND IsActive='Y'", trx.getTrxName())
					.setParameters(C_BPartner_ID)
					.setOrderBy(MBPartnerLocation.COLUMNNAME_C_BPartner_Location_ID)
					.list();
			MBPartner to = new MBPartner(Env.getCtx(), 0, trx.getTrxName());
			PO.copyValues(from, to);
			to.setAD_Org_ID(from.getAD_Org_ID());
			to.setValue(value);
			to.setName(from.getName() + " (" + value + ")");
			to.saveEx();
			for (MBPartnerLocation fromLocation : fromLocations) {
				MBPartnerLocation toLocation = new MBPartnerLocation(to);
				PO.copyValues(fromLocation, toLocation);
				toLocation.setAD_Org_ID(fromLocation.getAD_Org_ID());
				toLocation.setC_BPartner_ID(to.getC_BPartner_ID());
				toLocation.saveEx();
			}
			trx.commit(true);
			return to.getC_BPartner_ID();
		} catch (Exception e) {
			trx.rollback();
			throw e instanceof RuntimeException ? (RuntimeException) e : new AdempiereException(e);
		} finally {
			trx.close();
		}
	}

	/**
	 * Delete the business partner copies and their locations, including copies left behind by an
	 * earlier run that was stopped before its cleanup. Called before the first test class.
	 */
	public static synchronized void deleteCopies() {
		copies.clear();
		// the test context of the thread may already be disposed when this runs
		Properties ctx = new Properties();
		Env.setContext(ctx, Env.AD_CLIENT_ID, DictionaryIDs.AD_Client.GARDEN_WORLD.id);
		Env.setContext(ctx, Env.AD_ORG_ID, DictionaryIDs.AD_Org.HQ.id);
		Env.setContext(ctx, Env.AD_USER_ID, DictionaryIDs.AD_User.GARDEN_ADMIN.id);
		Env.setContext(ctx, Env.AD_ROLE_ID, DictionaryIDs.AD_Role.GARDEN_WORLD_ADMIN.id);
		ServerContext.setCurrentInstance(ctx);
		try {
			List<MBPartner> list = new Query(ctx, MBPartner.Table_Name,
					"AD_Client_ID=? AND (Value LIKE 'UnitTest!_Patio!_%' ESCAPE '!' OR Value LIKE 'UnitTest!_JoeBlock!_%' ESCAPE '!')", null)
					.setParameters(DictionaryIDs.AD_Client.GARDEN_WORLD.id)
					.list();
			for (MBPartner bp : list) {
				// delete each partner and its locations in one transaction, so a failure leaves nothing half deleted
				Trx trx = Trx.get(Trx.createTrxName("TestBPartners"), true);
				try {
					bp.set_TrxName(trx.getTrxName());
					for (MBPartnerLocation location : bp.getLocations(true))
						location.deleteEx(true);
					bp.deleteEx(true);
					trx.commit(true);
				} catch (Exception e) {
					trx.rollback();
					CLogger.getCLogger(TestBPartners.class).warning("Could not delete " + bp + ": " + e.getMessage());
				} finally {
					trx.close();
				}
			}
		} finally {
			ServerContext.dispose();
		}
	}

	/**
	 * Delete the business partner copies with plain SQL, in one transaction. Used when the test JVM ends,
	 * when OSGi has already stopped and PO.delete can no longer be used.<br/>
	 * Deletes the accounting rows, BP tree nodes and locations created when the copies were saved. The
	 * C_Location rows are shared with the original business partner (copied by copyValues), so they are kept.
	 * If anything fails, nothing is deleted and {@link #deleteCopies()} removes the copies before the next run.
	 * @return number of business partners deleted
	 * @throws SQLException
	 */
	public static synchronized int deleteCopiesWithSQL() throws SQLException {
		copies.clear();
		final String bpIds = "SELECT C_BPartner_ID FROM C_BPartner WHERE AD_Client_ID=" + DictionaryIDs.AD_Client.GARDEN_WORLD.id
				+ " AND (Value LIKE 'UnitTest!_Patio!_%' ESCAPE '!' OR Value LIKE 'UnitTest!_JoeBlock!_%' ESCAPE '!')";
		final String[] deletes = new String[] {
				"DELETE FROM C_BP_Customer_Acct WHERE C_BPartner_ID IN (" + bpIds + ")",
				"DELETE FROM C_BP_Vendor_Acct WHERE C_BPartner_ID IN (" + bpIds + ")",
				"DELETE FROM C_BP_Employee_Acct WHERE C_BPartner_ID IN (" + bpIds + ")",
				"DELETE FROM AD_TreeNodeBP WHERE Node_ID IN (" + bpIds + ") AND AD_Tree_ID IN (SELECT AD_Tree_ID FROM AD_Tree WHERE TreeType='BP')",
				"DELETE FROM C_BPartner_Location WHERE C_BPartner_ID IN (" + bpIds + ")",
				"DELETE FROM C_BPartner WHERE C_BPartner_ID IN (" + bpIds + ")"
		};
		try (Connection conn = DB.createConnection(false, Connection.TRANSACTION_READ_COMMITTED);
				Statement stmt = conn.createStatement()) {
			try {
				int count = 0;
				for (String sql : deletes)
					count = stmt.executeUpdate(sql);
				conn.commit();
				return count;
			} catch (SQLException e) {
				conn.rollback();
				throw e;
			}
		}
	}
}

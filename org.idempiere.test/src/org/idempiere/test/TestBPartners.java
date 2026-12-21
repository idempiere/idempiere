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

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.compiere.model.MBPartner;
import org.compiere.model.MBPartnerLocation;
import org.compiere.model.PO;
import org.compiere.model.Query;
import org.compiere.util.Env;

/**
 * Per worker thread copies of shared demo business partners.<br/>
 * Completing an invoice or shipment locks the business partner row (credit status and open balance
 * update) until the test transaction rolls back. When tests running in parallel share one partner,
 * such as Patio or Joe Block, they wait for each other and fail with a lock timeout.<br/>
 * Each worker thread gets its own committed copy of the partner, created on first use and reused
 * by later runs (looked up by Value). Tests on the same thread never run at the same time, so they
 * can share the copy. Balances only change inside the test transactions, which are rolled back.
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

		MBPartner from = new MBPartner(Env.getCtx(), C_BPartner_ID, null);
		MBPartner to = new MBPartner(Env.getCtx(), 0, null);
		PO.copyValues(from, to);
		to.setAD_Org_ID(from.getAD_Org_ID());
		to.setValue(value);
		to.setName(from.getName() + " (" + value + ")");
		to.saveEx();
		for (MBPartnerLocation fromLocation : from.getLocations(false)) {
			MBPartnerLocation toLocation = new MBPartnerLocation(to);
			PO.copyValues(fromLocation, toLocation);
			toLocation.setAD_Org_ID(fromLocation.getAD_Org_ID());
			toLocation.setC_BPartner_ID(to.getC_BPartner_ID());
			toLocation.saveEx();
		}
		return to.getC_BPartner_ID();
	}
}

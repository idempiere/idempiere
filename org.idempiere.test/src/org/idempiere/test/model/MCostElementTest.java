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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.math.BigDecimal;
import java.util.Properties;

import org.adempiere.exceptions.AverageCostingNegativeQtyException;
import org.compiere.model.MAcctSchema;
import org.compiere.model.MCost;
import org.compiere.model.MCostElement;
import org.compiere.model.MProduct;
import org.compiere.util.CacheMgt;
import org.compiere.util.Env;
import org.compiere.util.Trx;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * Tests for the per-client cache of {@link MCostElement#getCostingMethods(org.compiere.model.PO)}.<br/>
 * Isolated: one test commits a change to a GardenWorld cost element and restores it.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
public class MCostElementTest extends AbstractTestCase {

	private static final int FIFO = DictionaryIDs.M_CostElement.FIFO.id;
	private static final int AVERAGE_PO = DictionaryIDs.M_CostElement.AVERAGE_PO.id;

	private static boolean contains(MCostElement[] elements, int M_CostElement_ID) {
		return Arrays.stream(elements).anyMatch(e -> e.getM_CostElement_ID() == M_CostElement_ID);
	}

	@Test
	public void testCostingMethodsAreCached() {
		// start empty, so this thread fills the cache with its own context
		CacheMgt.get().reset(MCostElement.Table_Name);
		MProduct product = new MProduct(Env.getCtx(), DictionaryIDs.M_Product.STANDARD.id, null);
		MCostElement[] first = MCostElement.getCostingMethods(product);
		MCostElement[] second = MCostElement.getCostingMethods(product);

		assertTrue(first.length > 0, "GardenWorld has material costing methods");
		assertTrue(contains(first, FIFO));
		assertEquals(first.length, second.length);
		for (int i = 0; i < first.length; i++) {
			assertSame(first[i], second[i], "Second call must return the cached element");
			assertTrue(first[i].is_Immutable(), "Cached elements must be immutable");
		}
		assertNotSame(first, second, "Callers must get their own array");

		// another context gets copies with its own context
		Properties ctx = new Properties();
		ctx.putAll(Env.getCtx());
		MProduct otherCtxProduct = new MProduct(ctx, DictionaryIDs.M_Product.STANDARD.id, null);
		MCostElement[] copies = MCostElement.getCostingMethods(otherCtxProduct);
		assertEquals(first.length, copies.length);
		for (MCostElement copy : copies) {
			assertSame(ctx, copy.getCtx());
			assertTrue(copy.is_Immutable());
		}
	}

	@Test
	public void testResetByCostElementIdClearsClientEntry() {
		MProduct product = new MProduct(Env.getCtx(), DictionaryIDs.M_Product.STANDARD.id, null);
		MCostElement[] before = MCostElement.getCostingMethods(product);
		// the cache key is AD_Client_ID; a reset for a cost element ID must still clear it
		CacheMgt.get().reset(MCostElement.Table_Name, FIFO);
		MCostElement[] after = MCostElement.getCostingMethods(product);
		assertEquals(before.length, after.length);
		assertNotSame(before[0], after[0], "Cache must be reloaded after a cost element reset");
	}

	@Test
	public void testUncommittedChangeVisibleOnlyInItsTransaction() {
		MCostElement element = new MCostElement(Env.getCtx(), FIFO, getTrxName());
		element.setIsActive(false);
		element.saveEx();

		MProduct inTrx = new MProduct(Env.getCtx(), DictionaryIDs.M_Product.STANDARD.id, getTrxName());
		assertFalse(contains(MCostElement.getCostingMethods(inTrx), FIFO),
				"The changing transaction must see its own change");

		MProduct noTrx = new MProduct(Env.getCtx(), DictionaryIDs.M_Product.STANDARD.id, null);
		assertTrue(contains(MCostElement.getCostingMethods(noTrx), FIFO),
				"Others must not see an uncommitted change");

		rollback();
		assertTrue(contains(MCostElement.getCostingMethods(noTrx), FIFO),
				"A rolled back change must not reach the cache");
	}

	@Test
	public void testCommittedChangeResetsCache() {
		MProduct product = new MProduct(Env.getCtx(), DictionaryIDs.M_Product.STANDARD.id, null);
		assertTrue(contains(MCostElement.getCostingMethods(product), FIFO));
		assertTrue(MCostElement.get(Env.getCtx(), FIFO).isActive());

		Trx trx = Trx.get(Trx.createTrxName("MCostElementTest"), true);
		try {
			MCostElement element = new MCostElement(Env.getCtx(), FIFO, trx.getTrxName());
			element.setIsActive(false);
			element.saveEx();
			trx.commit(true);
			assertFalse(contains(MCostElement.getCostingMethods(product), FIFO),
					"A committed change must be seen right after commit");
			// the PO cache reset of the cost element cache runs later on a thread pool
			assertFalse(MCostElement.get(Env.getCtx(), FIFO).isActive(),
					"The cost element cache must be reset right after commit");
		} catch (Exception e) {
			throw new RuntimeException(e);
		} finally {
			trx.close();
			MCostElement restore = new MCostElement(Env.getCtx(), FIFO, null);
			if (!restore.isActive()) {
				restore.setIsActive(true);
				restore.saveEx();
			}
		}
		assertTrue(contains(MCostElement.getCostingMethods(product), FIFO),
				"Restoring the element must reset the cache again");
	}

	/**
	 * MCost reads its cost element from the cache; in a transaction that changed the cost element and is not
	 * committed yet, it sees the change.
	 */
	@Test
	public void testCostSeesCostElementChangedInItsTransaction() {
		MAcctSchema as = MAcctSchema.getClientAcctSchema(Env.getCtx(), Env.getAD_Client_ID(Env.getCtx()))[0];
		MProduct noTrx = new MProduct(Env.getCtx(), DictionaryIDs.M_Product.STANDARD.id, null);
		MCost cost = new MCost(noTrx, 0, as, 0, AVERAGE_PO);
		assertThrows(AverageCostingNegativeQtyException.class, () -> cost.setCurrentQty(BigDecimal.ONE.negate()),
				"Average PO refuses a negative quantity");

		// uncommitted: Average PO becomes LIFO in the test transaction only
		MCostElement element = new MCostElement(Env.getCtx(), AVERAGE_PO, getTrxName());
		element.setCostingMethod(MCostElement.COSTINGMETHOD_Lifo);
		element.saveEx();
		MProduct inTrx = new MProduct(Env.getCtx(), DictionaryIDs.M_Product.STANDARD.id, getTrxName());
		MCost costInTrx = new MCost(inTrx, 0, as, 0, AVERAGE_PO);
		costInTrx.setCurrentQty(BigDecimal.ONE.negate());
		assertEquals(-1, costInTrx.getCurrentQty().signum(), "The changing transaction must see its own change");
		MCost other = new MCost(noTrx, 0, as, 0, AVERAGE_PO);
		assertThrows(AverageCostingNegativeQtyException.class, () -> other.setCurrentQty(BigDecimal.ONE.negate()),
				"Others must not see an uncommitted change");

		rollback();
		MCost afterRollback = new MCost(inTrx, 0, as, 0, AVERAGE_PO);
		assertThrows(AverageCostingNegativeQtyException.class, () -> afterRollback.setCurrentQty(BigDecimal.ONE.negate()),
				"A rolled back change must not be seen");
	}
}

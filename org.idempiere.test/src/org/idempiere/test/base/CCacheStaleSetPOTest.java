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
 * - Norbert Bede                                                      *
 **********************************************************************/
package org.idempiere.test.base;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Properties;

import org.compiere.model.MTax;
import org.compiere.util.CacheMgt;
import org.compiere.util.Env;
import org.idempiere.cache.ImmutableIntPOCache;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;

/**
 * IDEMPIERE-7240: the stale set guard on PO caches and in {@link MTax#get(Properties, int)}.
 */
public class CCacheStaleSetPOTest extends AbstractTestCase {

	private static final int TAX_ID = DictionaryIDs.C_Tax.STANDARD.id;

	/**
	 * The pattern of MTax.get: get, load, putIfNotReset on an immutable PO cache.
	 */
	@Test
	public void testPutIfNotResetOnPOCache() {
		ImmutableIntPOCache<Integer, MTax> cache = new ImmutableIntPOCache<>(MTax.Table_Name, "CCacheStaleSetPOTest", 10, 60, false);
		try {
			long resetGeneration = cache.getResetGeneration();
			MTax tax = new MTax(Env.getCtx(), TAX_ID, null);
			CacheMgt.get().resetLocalCache(MTax.Table_Name, TAX_ID);

			assertFalse(cache.putIfNotReset(TAX_ID, tax, e -> new MTax(Env.getCtx(), e), resetGeneration),
					"a PO loaded before the reset is not put");
			assertNull(cache.get(TAX_ID), "a PO loaded before the reset must not stay in the cache");
			assertTrue(tax.is_Immutable(), "the PO returned to the caller is immutable, as when it is cached");

			resetGeneration = cache.getResetGeneration();
			tax = new MTax(Env.getCtx(), TAX_ID, null);
			assertTrue(cache.putIfNotReset(TAX_ID, tax, e -> new MTax(Env.getCtx(), e), resetGeneration),
					"a PO loaded without a reset is put");
			assertEquals(TAX_ID, cache.get(TAX_ID).get_ID());
			assertTrue(cache.get(TAX_ID).is_Immutable());
		} finally {
			CacheMgt.get().unregister(cache);
		}
	}

	/**
	 * As put does: a PO loaded in a transaction and another context is cached as a copy in the server context.
	 */
	@Test
	public void testPutIfNotResetStoresCopyOfPOInOtherContext() {
		ImmutableIntPOCache<Integer, MTax> cache = new ImmutableIntPOCache<>(MTax.Table_Name, "CCacheStaleSetPOTest_Ctx", 10, 60, false);
		try {
			Properties ctx = new Properties();
			ctx.putAll(Env.getCtx());
			long resetGeneration = cache.getResetGeneration();
			MTax tax = new MTax(ctx, TAX_ID, getTrxName());
			assertTrue(cache.putIfNotReset(TAX_ID, tax, e -> new MTax(Env.getCtx(), e), resetGeneration));
			MTax cached = cache.get(TAX_ID);
			assertNotSame(tax, cached, "a PO of another context is cached as a copy");
			assertSame(Env.getCtx(), cached.getCtx());
			assertNull(cached.get_TrxName());
		} finally {
			CacheMgt.get().unregister(cache);
		}
	}

	/**
	 * computeIfAbsent on a PO cache: a PO loaded while the cache is reset is not cached and is returned immutable.
	 */
	@Test
	public void testComputeIfAbsentOnPOCacheWithResetDuringLoad() {
		ImmutableIntPOCache<Integer, MTax> cache = new ImmutableIntPOCache<>(MTax.Table_Name, "CCacheStaleSetPOTest_Compute", 10, 60, false);
		try {
			MTax tax = cache.computeIfAbsent(TAX_ID, id -> {
				MTax loaded = new MTax(Env.getCtx(), id, null);
				CacheMgt.get().resetLocalCache(MTax.Table_Name, id);
				return loaded;
			});
			assertEquals(TAX_ID, tax.get_ID());
			assertTrue(tax.is_Immutable(), "the PO returned to the caller is immutable, as when it is cached");
			assertNull(cache.get(TAX_ID), "a PO loaded before the reset must not stay in the cache");

			tax = cache.computeIfAbsent(TAX_ID, id -> new MTax(Env.getCtx(), id, null));
			assertTrue(tax.is_Immutable());
			assertEquals(TAX_ID, cache.get(TAX_ID).get_ID(), "a PO loaded without a reset is cached");
		} finally {
			CacheMgt.get().unregister(cache);
		}
	}

	/**
	 * MTax.get still reads, caches and returns an immutable tax; a reset reloads it.
	 */
	@Test
	public void testMTaxGet() {
		CacheMgt.get().resetLocalCache(MTax.Table_Name, TAX_ID);
		MTax tax = MTax.get(Env.getCtx(), TAX_ID);
		assertEquals(TAX_ID, tax.get_ID());
		assertTrue(tax.is_Immutable());
		assertEquals(tax.getRate(), MTax.get(Env.getCtx(), TAX_ID).getRate());

		CacheMgt.get().resetLocalCache(MTax.Table_Name, TAX_ID);
		MTax reloaded = MTax.get(Env.getCtx(), TAX_ID);
		assertEquals(TAX_ID, reloaded.get_ID());
		assertTrue(reloaded.is_Immutable());
	}
}

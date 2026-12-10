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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.compiere.util.CCache;
import org.compiere.util.CacheMgt;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * IDEMPIERE-7241: {@link CCache#reset(int)} and {@link CCache#resetByStringKey(String)} must not throw when
 * another thread removes the last entry while they look for the key type.
 * <p>
 * No database. The race is made deterministic with a map (or set) that reports one entry while its iterator is
 * empty: the state right after another thread removed the last entry between the check and the read.
 */
public class CCacheResetTest {

	private static final String TABLE = "T_CCacheResetTest";

	private final List<CCache<?, ?>> caches = new ArrayList<>();

	@AfterEach
	public void tearDown() {
		for (CCache<?, ?> cache : caches)
			CacheMgt.get().unregister(cache);
		caches.clear();
	}

	/** A cache whose entry map, or null-value key set, was emptied by another thread right after isEmpty() */
	private static class EmptiedCache<K, V> extends CCache<K, V> {
		private static final long serialVersionUID = 1L;

		EmptiedCache(String name, boolean nullValues) {
			super(TABLE, name, 10, 60, false);
			if (nullValues) {
				cache = new ConcurrentHashMap<>();
				nullList = new EmptiedSet<>();
			} else {
				cache = new EmptiedMap<>();
			}
		}
	}

	private static class EmptiedMap<K, V> extends ConcurrentHashMap<K, V> {
		private static final long serialVersionUID = 1L;

		@Override
		public boolean isEmpty() {
			return false;
		}

		@Override
		public int size() {
			return 1;
		}
	}

	private static class EmptiedSet<K> extends AbstractSet<K> {
		private final Set<K> set = ConcurrentHashMap.newKeySet();

		@Override
		public Iterator<K> iterator() {
			return set.iterator();
		}

		@Override
		public int size() {
			return 1;
		}

		@Override
		public boolean isEmpty() {
			return false;
		}
	}

	private <K, V> CCache<K, V> emptied(String name, boolean nullValues) {
		CCache<K, V> cache = new EmptiedCache<>(name, nullValues);
		caches.add(cache);
		return cache;
	}

	private <K, V> CCache<K, V> newCache(String name) {
		CCache<K, V> cache = new CCache<>(TABLE, name, 10, 60, false);
		caches.add(cache);
		return cache;
	}

	// ---- entry removed during the reset -------------------------------------------------------------------------

	@Test
	public void testResetIntWhenLastEntryRemovedConcurrently() {
		CCache<Integer, String> cache = emptied("CCacheResetTest_Int", false);
		assertDoesNotThrow(() -> cache.reset(104));
	}

	@Test
	public void testResetByStringKeyWhenLastEntryRemovedConcurrently() {
		CCache<String, String> cache = emptied("CCacheResetTest_String", false);
		assertDoesNotThrow(() -> cache.resetByStringKey("A-UU"));
	}

	@Test
	public void testResetIntWhenLastNullValueKeyRemovedConcurrently() {
		CCache<Integer, String> cache = emptied("CCacheResetTest_NullInt", true);
		assertDoesNotThrow(() -> cache.reset(104));
	}

	@Test
	public void testResetByStringKeyWhenLastNullValueKeyRemovedConcurrently() {
		CCache<String, String> cache = emptied("CCacheResetTest_NullString", true);
		assertDoesNotThrow(() -> cache.resetByStringKey("A-UU"));
	}

	@Test
	public void testCacheMgtResetsEveryCacheOfTheTable() {
		emptied("CCacheResetTest_First", false);
		CCache<Integer, String> second = newCache("CCacheResetTest_Second");
		second.put(104, "Rate=10");

		CacheMgt.get().resetLocalCache(TABLE, 104);

		assertNull(second.get(104), "a reset that meets an emptied cache still reaches the table's other caches");
	}

	// ---- unchanged behaviour --------------------------------------------------------------------------------------

	@Test
	public void testResetIntRemovesOnlyThatKey() {
		CCache<Integer, String> cache = newCache("CCacheResetTest_IntKeys");
		cache.put(104, "Rate=10");
		cache.put(105, "Rate=5");
		cache.put(106, null);

		assertEquals(1, cache.reset(104));
		assertNull(cache.get(104));
		assertEquals("Rate=5", cache.get(105));
		assertEquals(1, cache.reset(106), "a key with a null value");
		assertEquals(1, cache.size());
	}

	@Test
	public void testResetByStringKeyRemovesOnlyThatKey() {
		CCache<String, String> cache = newCache("CCacheResetTest_StringKeys");
		cache.put("A-UU", "a");
		cache.put("B-UU", "b");

		assertEquals(1, cache.resetByStringKey("A-UU"));
		assertNull(cache.get("A-UU"));
		assertEquals("b", cache.get("B-UU"));
	}

	@Test
	public void testResetWithOtherKeyTypeClearsAll() {
		CCache<String, String> cache = newCache("CCacheResetTest_OtherType");
		cache.put("A-UU", "a");
		cache.put("B-UU", "b");

		assertEquals(2, cache.reset(104), "keys are not record ids: clear all");
		assertEquals(0, cache.size());
	}

	@Test
	public void testResetOfEmptyCache() {
		CCache<Integer, String> cache = newCache("CCacheResetTest_Empty");
		assertEquals(0, cache.reset(104));
		assertEquals(0, cache.resetByStringKey("A-UU"));
	}
}

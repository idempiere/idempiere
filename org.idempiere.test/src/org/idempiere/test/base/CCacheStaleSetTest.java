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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.compiere.model.MTax;
import org.compiere.util.CCache;
import org.compiere.util.CacheMgt;
import org.idempiere.cache.ImmutableIntPOCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * IDEMPIERE-7240: a value loaded before a save must not stay in a {@link CCache} after the save's reset (stale set).
 * <p>
 * No database: a save is simulated by the reset {@link CacheMgt} runs after the commit
 * ({@link CacheMgt#resetLocalCache(String, Integer)}). Most tests fire it from inside the load, so they are
 * deterministic; the thread tests use latches, not timing.
 * <p>
 * Isolated: some tests run Cache Reset ({@link CacheMgt#resetLocalCache()}), which empties every cache.
 */
@Isolated
public class CCacheStaleSetTest {

	private static final AtomicInteger TEST_NO = new AtomicInteger();
	private static final int KEY = 104;

	/** Table of this test's caches: its own, so that no other test resets them */
	private String table;
	private String otherTable;

	private final List<CCache<?, ?>> caches = new ArrayList<>();
	private ExecutorService executor;

	@BeforeEach
	public void setUp() {
		table = "T_CCacheStaleSetTest_" + TEST_NO.incrementAndGet();
		otherTable = table + "_Other";
		executor = Executors.newCachedThreadPool();
	}

	@AfterEach
	public void tearDown() {
		executor.shutdownNow();
		for (CCache<?, ?> cache : caches)
			CacheMgt.get().unregister(cache);
		caches.clear();
	}

	private <K, V> CCache<K, V> newCache(String tableName, String name) {
		CCache<K, V> cache = new CCache<>(tableName, name, 10, 60, false);
		caches.add(cache);
		return cache;
	}

	/** A save of the cache's table, committed: CacheMgt resets the record on this server */
	private static void save(String tableName, int recordId) {
		CacheMgt.get().resetLocalCache(tableName, recordId);
	}

	// ---- the race, deterministic --------------------------------------------------------------------------------

	@Test
	public void testResetDuringLoadOnEmptyCache() {
		CCache<Integer, String> cache = newCache(table, "StaleSet_Empty");
		String value = cache.computeIfAbsent(KEY, id -> {
			String readBeforeSave = "Rate=10";
			save(table, KEY);
			return readBeforeSave;
		});

		assertEquals("Rate=10", value, "the caller gets the value it read");
		assertNull(cache.get(KEY), "an empty cache must get the reset; the value read before the save must not stay");
	}

	@Test
	public void testResetDuringLoadOnNonEmptyCache() {
		CCache<Integer, String> cache = newCache(table, "StaleSet_NonEmpty");
		cache.put(KEY + 1, "Rate=5");
		String value = cache.computeIfAbsent(KEY, id -> {
			String readBeforeSave = "Rate=10";
			save(table, KEY);
			return readBeforeSave;
		});

		assertEquals("Rate=10", value, "the caller gets the value it read");
		assertNull(cache.get(KEY), "the value read before the save must not stay");
		assertEquals("Rate=5", cache.get(KEY + 1), "a targeted reset keeps the other entries");
	}

	@Test
	public void testResetOfAnotherKeyDuringLoad() {
		CCache<Integer, String> cache = newCache(table, "StaleSet_OtherKey");
		cache.computeIfAbsent(KEY, id -> {
			save(table, KEY + 1);
			return "Rate=10";
		});

		assertNull(cache.get(KEY), "one generation per cache: any reset of the table drops a load in progress");
	}

	@Test
	public void testResetByStringKeyDuringLoad() {
		CCache<String, String> cache = newCache(table, "StaleSet_StringKey");
		cache.computeIfAbsent("A-UU", id -> {
			CacheMgt.get().resetLocalCache(table, "A-UU");
			return "Rate=10";
		});

		assertNull(cache.get("A-UU"), "a reset by UUID during the load must also prevent the put");
	}

	@Test
	public void testCacheResetDuringLoad() {
		CCache<Integer, String> cache = newCache(table, "StaleSet_All");
		cache.computeIfAbsent(KEY, id -> {
			CacheMgt.get().resetLocalCache();
			return "Rate=10";
		});

		assertNull(cache.get(KEY), "a value read before Cache Reset must not stay");
	}

	@Test
	public void testDirectResetDuringLoad() {
		CCache<Integer, String> cache = newCache(table, "StaleSet_Direct");
		cache.computeIfAbsent(KEY, id -> {
			cache.reset();
			return "Rate=10";
		});
		assertNull(cache.get(KEY), "reset() during the load");

		cache.computeIfAbsent(KEY, id -> {
			cache.reset(KEY);
			return "Rate=10";
		});
		assertNull(cache.get(KEY), "reset(int) during the load, cache empty");

		cache.computeIfAbsent(KEY, id -> {
			cache.clear();
			return "Rate=10";
		});
		assertNull(cache.get(KEY), "clear() during the load");
	}

	// ---- no change when there is no reset -----------------------------------------------------------------------

	@Test
	public void testLoadWithoutResetIsCached() {
		CCache<Integer, String> cache = newCache(table, "StaleSet_NoReset");
		AtomicInteger loads = new AtomicInteger();

		assertEquals("Rate=10", cache.computeIfAbsent(KEY, id -> {
			loads.incrementAndGet();
			return "Rate=10";
		}));
		assertEquals("Rate=10", cache.get(KEY), "a load without a reset is cached");
		assertEquals("Rate=10", cache.computeIfAbsent(KEY, id -> {
			loads.incrementAndGet();
			return "loaded again";
		}), "a hit returns the cached value");
		assertEquals(1, loads.get(), "a hit does not load");
	}

	@Test
	public void testResetOfAnotherTableDuringLoad() {
		CCache<Integer, String> cache = newCache(table, "StaleSet_OtherTable");
		CCache<Integer, String> other = newCache(otherTable, "StaleSet_OtherTable2");
		long otherGeneration = other.getResetGeneration();

		cache.computeIfAbsent(KEY, id -> {
			save(otherTable, KEY);
			return "Rate=10";
		});

		assertEquals("Rate=10", cache.get(KEY), "a save of another table does not drop the load");
		assertTrue(other.getResetGeneration() > otherGeneration, "the other table's cache is reset, also when empty");
	}

	@Test
	public void testNullIsReturnedAndNotStored() {
		CCache<Integer, String> cache = newCache(table, "StaleSet_Null");
		assertNull(cache.computeIfAbsent(KEY, id -> null));
		assertFalse(cache.containsKey(KEY), "a null result is not stored (as Map.computeIfAbsent)");
		assertEquals(0, cache.size());
	}

	@Test
	public void testLoaderExceptionLeavesCacheUsable() {
		CCache<Integer, String> cache = newCache(table, "StaleSet_Exception");
		assertThrows(IllegalStateException.class, () -> cache.computeIfAbsent(KEY, id -> {
			throw new IllegalStateException("db down");
		}));
		assertFalse(cache.containsKey(KEY));
		assertEquals("Rate=10", cache.computeIfAbsent(KEY, id -> "Rate=10"), "the next load works");
		assertEquals("Rate=10", cache.get(KEY));
	}

	@Test
	public void testNullMappingFunction() {
		CCache<Integer, String> cache = newCache(table, "StaleSet_NullFunction");
		assertThrows(NullPointerException.class, () -> cache.computeIfAbsent(KEY, null));
	}

	// ---- generation and putIfNotReset ---------------------------------------------------------------------------

	@Test
	public void testEveryResetRaisesTheGeneration() {
		CCache<Integer, String> cache = newCache(table, "StaleSet_Generation");
		long g = cache.getResetGeneration();

		cache.reset();
		assertTrue(cache.getResetGeneration() > g, "reset()");
		g = cache.getResetGeneration();
		cache.reset(KEY);
		assertTrue(cache.getResetGeneration() > g, "reset(int) on an empty cache");
		g = cache.getResetGeneration();
		cache.resetByStringKey("A-UU");
		assertTrue(cache.getResetGeneration() > g, "resetByStringKey on an empty cache");
		g = cache.getResetGeneration();
		cache.clear();
		assertTrue(cache.getResetGeneration() > g, "clear()");
		g = cache.getResetGeneration();
		save(table, KEY);
		assertTrue(cache.getResetGeneration() > g, "CacheMgt table reset of an empty cache");
		g = cache.getResetGeneration();
		CacheMgt.get().resetLocalCache();
		assertTrue(cache.getResetGeneration() > g, "Cache Reset of an empty cache");
		g = cache.getResetGeneration();
		cache.put(KEY, "Rate=10");
		cache.get(KEY);
		assertEquals(g, cache.getResetGeneration(), "put and get do not change the generation");
	}

	@Test
	public void testImmutableIntPOCacheTargetedResetRaisesTheGeneration() {
		ImmutableIntPOCache<Integer, MTax> cache = new ImmutableIntPOCache<>(table, "StaleSet_IntPO", 10);
		caches.add(cache);
		long g = cache.getResetGeneration();
		cache.reset(KEY);
		assertTrue(cache.getResetGeneration() > g, "its own reset(int), on an empty cache");
	}

	@Test
	public void testPutIfNotReset() {
		CCache<Integer, String> cache = newCache(table, "StaleSet_PutIfNotReset");

		long g = cache.getResetGeneration();
		save(table, KEY);
		assertFalse(cache.putIfNotReset(KEY, "Rate=10", g), "loaded before a reset: not put");
		assertNull(cache.get(KEY));

		g = cache.getResetGeneration();
		assertTrue(cache.putIfNotReset(KEY, "Rate=20", g), "loaded without a reset: put");
		assertEquals("Rate=20", cache.get(KEY));
	}

	// ---- threads ------------------------------------------------------------------------------------------------

	/**
	 * The ticket's case with two real threads: request A loads, another thread saves and resets during the load.
	 */
	@Test
	public void testResetFromAnotherThreadDuringLoad() throws Exception {
		CCache<Integer, String> cache = newCache(table, "StaleSet_TwoThreads");
		CountDownLatch loading = new CountDownLatch(1);
		CountDownLatch saved = new CountDownLatch(1);

		Future<String> requestA = executor.submit(() -> cache.computeIfAbsent(KEY, id -> {
			String readBeforeSave = "Rate=10";
			loading.countDown();
			await(saved);
			return readBeforeSave;
		}));
		assertTrue(loading.await(5, TimeUnit.SECONDS));
		save(table, KEY);
		saved.countDown();

		assertEquals("Rate=10", requestA.get(5, TimeUnit.SECONDS));
		assertNull(cache.get(KEY), "the value read before the save must not stay");
		assertEquals("Rate=20", cache.computeIfAbsent(KEY, id -> "Rate=20"), "the next request reads the saved value");
		assertEquals("Rate=20", cache.get(KEY));
	}

	/**
	 * No lock is held while a load runs: a slow load does not block hits, other keys or resets.
	 */
	@Test
	public void testNoLockHeldDuringLoad() throws Exception {
		CCache<Integer, String> cache = newCache(table, "StaleSet_NoLock");
		cache.put(KEY + 1, "cached");
		CountDownLatch loading = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);

		Future<String> slow = executor.submit(() -> cache.computeIfAbsent(KEY, id -> {
			loading.countDown();
			await(release);
			return "slow";
		}));
		assertTrue(loading.await(5, TimeUnit.SECONDS));
		try {
			assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
				assertEquals("cached", cache.get(KEY + 1), "a hit");
				assertEquals("other", cache.computeIfAbsent(KEY + 2, id -> "other"), "a load of another key");
				save(table, KEY + 3);
				cache.reset();
			});
		} finally {
			release.countDown();
		}
		assertEquals("slow", slow.get(5, TimeUnit.SECONDS));
	}

	/**
	 * A subclass whose put clears the cache (e.g. a size or time bound) must not deadlock.
	 */
	@Test
	public void testSubclassPutThatClearsDoesNotDeadlock() {
		CCache<Integer, String> cache = new CCache<Integer, String>(table, "StaleSet_PutClears", 10, 60, false) {
			private static final long serialVersionUID = 1L;

			@Override
			public String put(Integer key, String value) {
				String previous = super.put(key, value);
				if (size() > 1)
					clear();
				return previous;
			}
		};
		caches.add(cache);
		assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
			cache.computeIfAbsent(1, id -> "one");
			cache.computeIfAbsent(2, id -> "two");
		});
		assertEquals(0, cache.size(), "the subclass's clear ran");
	}

	private static void await(CountDownLatch latch) {
		try {
			if (!latch.await(10, TimeUnit.SECONDS))
				throw new IllegalStateException("latch timeout");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(e);
		}
	}
}

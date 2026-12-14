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
package org.idempiere.test.performance;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.compiere.util.CCache;
import org.compiere.util.CacheMgt;
import org.junit.jupiter.api.Test;

/**
 * IDEMPIERE-7241: cache resets under concurrent reads and saves must not throw.
 * <p>
 * Readers fill a cache keyed by record id and one keyed by UUID; writers reset single records of the table, as
 * committed saves do. Every reset must complete. No database.
 */
public class CCacheConcurrentResetTest {

	private static final String TABLE = "T_CCacheConcurrentResetTest";
	private static final int KEYS = 4;
	private static final int SAVES_PER_WRITER = 20_000;

	@Test
	public void testResetsUnderConcurrentReadsDoNotThrow() throws Exception {
		CCache<Integer, Integer> byId = new CCache<>(TABLE, "CCacheConcurrentResetTest_Id", 10, 60, false);
		CCache<String, Integer> byUU = new CCache<>(TABLE, "CCacheConcurrentResetTest_UU", 10, 60, false);
		ExecutorService executor = Executors.newCachedThreadPool();
		AtomicBoolean stop = new AtomicBoolean();
		List<Future<?>> readers = new ArrayList<>();
		List<Future<?>> writers = new ArrayList<>();
		try {
			for (int r = 0; r < 6; r++) {
				readers.add(executor.submit(() -> {
					while (!stop.get()) {
						int key = 1 + ThreadLocalRandom.current().nextInt(KEYS);
						if (byId.get(key) == null)
							byId.put(key, key);
						if (byUU.get("UU-" + key) == null)
							byUU.put("UU-" + key, key);
						Thread.yield();
					}
				}));
			}
			for (int w = 0; w < 2; w++) {
				writers.add(executor.submit(() -> {
					for (int i = 0; i < SAVES_PER_WRITER; i++) {
						int key = 1 + ThreadLocalRandom.current().nextInt(KEYS);
						CacheMgt.get().resetLocalCache(TABLE, key);
						CacheMgt.get().resetLocalCache(TABLE, "UU-" + key);
					}
				}));
			}
			try {
				for (Future<?> writer : writers)
					writer.get(60, TimeUnit.SECONDS); // throws ExecutionException if a reset threw
			} finally {
				stop.set(true);
			}
			for (Future<?> reader : readers)
				reader.get(60, TimeUnit.SECONDS);
		} finally {
			stop.set(true);
			executor.shutdownNow();
			CacheMgt.get().unregister(byId);
			CacheMgt.get().unregister(byUU);
		}
	}
}

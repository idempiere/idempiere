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
 **********************************************************************/
package org.idempiere.test.base;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.compiere.db.AdempiereDatabase;
import org.compiere.db.CConnection;
import org.compiere.util.DB;
import org.idempiere.test.AbstractTestCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * Regression tests for the verification of the transaction isolation level and the auto commit mode
 * when a connection is taken from the pool.<br/>
 * With PostgreSQL every Connection.getTransactionIsolation() is a round trip to the database
 * (SHOW TRANSACTION ISOLATION LEVEL), so the verification must be done once per checkout, in
 * {@link CConnection#getConnection(boolean, int)}, and not again by the database provider.
 * <ul>
 * <li>CConnection tests: the provider is a mock, they define what CConnection does with the connection it gets.</li>
 * <li>Provider test: the pool is a mock, it fails if the provider verifies the connection itself again.</li>
 * <li>Checkout tests: real pool, they check the level and auto commit mode the caller receives and that a
 * non default level does not leak into the next checkout.</li>
 * </ul>
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
class CConnectionIsolationTest extends AbstractTestCase {

	private static final int READ_COMMITTED = Connection.TRANSACTION_READ_COMMITTED;

	/**
	 * @param db provider returned by the CConnection under test
	 * @return a new CConnection (not the shared one) that uses the given provider
	 */
	private CConnection connectionUsing(AdempiereDatabase db) throws Exception {
		CConnection cc = new CConnection(null);
		// CConnection.getDatabase() drops a provider whose name differs from the connection type
		when(db.getName()).thenReturn(cc.getType());
		Field field = CConnection.class.getDeclaredField("m_db");
		field.setAccessible(true);
		field.set(cc, db);
		return cc;
	}

	private Connection pooledConnection(int isolation, boolean autoCommit) throws SQLException {
		Connection conn = mock(Connection.class);
		when(conn.getTransactionIsolation()).thenReturn(isolation);
		when(conn.getAutoCommit()).thenReturn(autoCommit);
		return conn;
	}

	private AdempiereDatabase providerReturning(Connection conn) throws Exception {
		AdempiereDatabase db = mock(AdempiereDatabase.class);
		when(db.getCachedConnection(any(CConnection.class))).thenReturn(conn);
		return db;
	}

	// ---- CConnection.getConnection with a mocked provider ----

	@Test
	void testGetConnectionNoChangeNeeded() throws Exception {
		Connection conn = pooledConnection(READ_COMMITTED, true);
		CConnection cc = connectionUsing(providerReturning(conn));

		Connection result = cc.getConnection(true, READ_COMMITTED);

		assertSame(conn, result);
		assertNull(cc.getDatabaseException());
		// asked once, not twice, and nothing to apply
		verify(conn, times(1)).getTransactionIsolation();
		verify(conn, never()).setTransactionIsolation(anyInt());
		verify(conn, never()).setAutoCommit(anyBoolean());
		verify(conn, never()).close();
	}

	@Test
	void testGetConnectionAppliesDifferentIsolation() throws Exception {
		Connection conn = pooledConnection(Connection.TRANSACTION_SERIALIZABLE, true);
		CConnection cc = connectionUsing(providerReturning(conn));

		Connection result = cc.getConnection(true, READ_COMMITTED);

		assertSame(conn, result);
		verify(conn, times(1)).setTransactionIsolation(READ_COMMITTED);
		verify(conn, never()).close();
	}

	@Test
	void testGetConnectionKeepsRequestedNonDefaultIsolation() throws Exception {
		Connection conn = pooledConnection(Connection.TRANSACTION_REPEATABLE_READ, true);
		CConnection cc = connectionUsing(providerReturning(conn));

		Connection result = cc.getConnection(true, Connection.TRANSACTION_REPEATABLE_READ);

		assertSame(conn, result);
		verify(conn, never()).setTransactionIsolation(anyInt());
	}

	@Test
	void testGetConnectionAppliesAutoCommit() throws Exception {
		Connection conn = pooledConnection(READ_COMMITTED, true);
		CConnection cc = connectionUsing(providerReturning(conn));

		Connection result = cc.getConnection(false, READ_COMMITTED);

		assertSame(conn, result);
		verify(conn, times(1)).setAutoCommit(false);
		verify(conn, never()).setTransactionIsolation(anyInt());
	}

	@Test
	void testGetConnectionSetIsolationFailureReturnsNullAndClosesConnection() throws Exception {
		Connection conn = pooledConnection(Connection.TRANSACTION_SERIALIZABLE, true);
		SQLException failure = new SQLException("cannot change isolation level");
		doThrow(failure).when(conn).setTransactionIsolation(READ_COMMITTED);
		CConnection cc = connectionUsing(providerReturning(conn));

		Connection result = cc.getConnection(true, READ_COMMITTED);

		// a connection in an unknown state must not be handed to the caller, and must go back to the pool
		assertNull(result, "connection with unknown isolation level must not be returned");
		verify(conn, times(1)).close();
		assertSame(failure, cc.getDatabaseException());
	}

	@Test
	void testGetConnectionGetIsolationFailureReturnsNullAndClosesConnection() throws Exception {
		Connection conn = mock(Connection.class);
		SQLException failure = new SQLException("connection is broken");
		when(conn.getTransactionIsolation()).thenThrow(failure);
		CConnection cc = connectionUsing(providerReturning(conn));

		Connection result = cc.getConnection(true, READ_COMMITTED);

		assertNull(result);
		verify(conn, times(1)).close();
		assertSame(failure, cc.getDatabaseException());
	}

	@Test
	void testGetConnectionSetAutoCommitFailureReturnsNullAndClosesConnection() throws Exception {
		Connection conn = pooledConnection(READ_COMMITTED, true);
		SQLException failure = new SQLException("cannot change auto commit");
		doThrow(failure).when(conn).setAutoCommit(false);
		CConnection cc = connectionUsing(providerReturning(conn));

		Connection result = cc.getConnection(false, READ_COMMITTED);

		assertNull(result);
		verify(conn, times(1)).close();
		assertSame(failure, cc.getDatabaseException());
	}

	@Test
	void testGetConnectionCloseFailureAfterErrorIsIgnored() throws Exception {
		Connection conn = pooledConnection(Connection.TRANSACTION_SERIALIZABLE, true);
		SQLException failure = new SQLException("cannot change isolation level");
		doThrow(failure).when(conn).setTransactionIsolation(READ_COMMITTED);
		doThrow(new SQLException("close failed")).when(conn).close();
		CConnection cc = connectionUsing(providerReturning(conn));

		Connection result = cc.getConnection(true, READ_COMMITTED);

		assertNull(result);
		// the exception of the first failure is kept, not the one of close()
		assertSame(failure, cc.getDatabaseException());
	}

	@Test
	void testGetConnectionProviderReturnsNoConnection() throws Exception {
		CConnection cc = connectionUsing(providerReturning(null));

		Connection result = cc.getConnection(true, READ_COMMITTED);

		assertNull(result);
	}

	@Test
	void testGetConnectionProviderThrowsException() throws Exception {
		AdempiereDatabase db = mock(AdempiereDatabase.class);
		IllegalStateException failure = new IllegalStateException("pool is closed");
		when(db.getCachedConnection(any(CConnection.class))).thenThrow(failure);
		CConnection cc = connectionUsing(db);

		Connection result = cc.getConnection(true, READ_COMMITTED);

		assertNull(result);
		assertSame(failure, cc.getDatabaseException());
	}

	@Test
	void testGetConnectionProviderThrowsSQLException() throws Exception {
		AdempiereDatabase db = mock(AdempiereDatabase.class);
		SQLException failure = new SQLException("no connection available");
		when(db.getCachedConnection(any(CConnection.class))).thenThrow(failure);
		CConnection cc = connectionUsing(db);

		// no connection exists yet, so there is nothing to close
		Connection result = cc.getConnection(true, READ_COMMITTED);

		assertNull(result);
		assertSame(failure, cc.getDatabaseException());
	}

	@Test
	void testGetConnectionUnexpectedExceptionClosesConnection() throws Exception {
		Connection conn = pooledConnection(READ_COMMITTED, true);
		IllegalStateException failure = new IllegalStateException("unexpected");
		when(conn.getAutoCommit()).thenThrow(failure);
		CConnection cc = connectionUsing(providerReturning(conn));

		Connection result = cc.getConnection(true, READ_COMMITTED);

		assertNull(result);
		verify(conn, times(1)).close();
		assertSame(failure, cc.getDatabaseException());
	}

	@Test
	void testGetConnectionCloseRuntimeFailureAfterErrorIsIgnored() throws Exception {
		Connection conn = pooledConnection(READ_COMMITTED, true);
		IllegalStateException failure = new IllegalStateException("unexpected");
		when(conn.getAutoCommit()).thenThrow(failure);
		doThrow(new IllegalStateException("close failed")).when(conn).close();
		CConnection cc = connectionUsing(providerReturning(conn));

		assertNull(cc.getConnection(true, READ_COMMITTED));
		assertSame(failure, cc.getDatabaseException());
	}

	// ---- database provider with a mocked pool ----

	/** @return a new instance of the database provider (not exported API, the shared one is not touched) whose pool returns conn */
	private AdempiereDatabase providerWithPool(Connection conn) throws Exception {
		Class<?> providerClass = DB.getDatabase().getClass();
		AdempiereDatabase provider = (AdempiereDatabase) providerClass.getDeclaredConstructor().newInstance();
		Field poolField = providerClass.getDeclaredField("m_ds");
		poolField.setAccessible(true);
		DataSource pool = assertInstanceOf(DataSource.class, mock(poolField.getType()));
		when(pool.getConnection()).thenReturn(conn);
		poolField.set(provider, pool);
		return provider;
	}

	/**
	 * The one argument method is the raw checkout used by CConnection.getConnection: it must hand out the pooled
	 * connection untouched, verifying it here as well costs a round trip to the database
	 * (getTransactionIsolation) on every checkout.
	 */
	@Test
	void testDatabaseProviderDoesNotRepeatTheCheck() throws Exception {
		Connection conn = mock(Connection.class);
		AdempiereDatabase provider = providerWithPool(conn);

		assertSame(conn, provider.getCachedConnection(new CConnection(null)));
		verifyNoInteractions(conn);
	}

	/** The three argument method keeps its contract for other callers: it delivers the requested settings. */
	@Test
	void testDatabaseProviderThreeArgumentMethodAppliesSettings() throws Exception {
		Connection conn = pooledConnection(READ_COMMITTED, true);
		AdempiereDatabase provider = providerWithPool(conn);

		assertSame(conn, provider.getCachedConnection(new CConnection(null), false, Connection.TRANSACTION_SERIALIZABLE));
		verify(conn).setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
		verify(conn).setAutoCommit(false);
	}

	@Test
	void testDatabaseProviderThreeArgumentMethodDoesNotChangeMatchingSettings() throws Exception {
		Connection conn = pooledConnection(READ_COMMITTED, true);
		AdempiereDatabase provider = providerWithPool(conn);

		assertSame(conn, provider.getCachedConnection(new CConnection(null), true, READ_COMMITTED));
		verify(conn, never()).setTransactionIsolation(anyInt());
		verify(conn, never()).setAutoCommit(anyBoolean());
	}

	@Test
	void testDatabaseProviderThreeArgumentMethodClosesConnectionOnFailure() throws Exception {
		Connection conn = pooledConnection(Connection.TRANSACTION_SERIALIZABLE, true);
		SQLException failure = new SQLException("cannot change isolation level");
		doThrow(failure).when(conn).setTransactionIsolation(READ_COMMITTED);
		AdempiereDatabase provider = providerWithPool(conn);

		SQLException thrown = assertThrows(SQLException.class,
				() -> provider.getCachedConnection(new CConnection(null), true, READ_COMMITTED));
		assertSame(failure, thrown);
		verify(conn, times(1)).close();
	}

	/** A custom provider that only implements the three argument method keeps working through the default method. */
	@Test
	void testDefaultMethodDelegatesToThreeArgumentMethod() throws Exception {
		Connection conn = mock(Connection.class);
		AdempiereDatabase db = mock(AdempiereDatabase.class);
		when(db.getCachedConnection(any(CConnection.class))).thenCallRealMethod();
		when(db.getCachedConnection(any(CConnection.class), org.mockito.ArgumentMatchers.eq(true), org.mockito.ArgumentMatchers.eq(READ_COMMITTED))).thenReturn(conn);

		assertSame(conn, db.getCachedConnection(new CConnection(null)));
	}

	// ---- real checkouts ----

	@Test
	void testCheckoutDeliversRequestedIsolationAndAutoCommit() throws Exception {
		for (boolean autoCommit : new boolean[] { true, false }) {
			Connection conn = DB.createConnection(autoCommit, READ_COMMITTED);
			try {
				assertNotNull(conn);
				assertEquals(READ_COMMITTED, conn.getTransactionIsolation(), "isolation level, autoCommit=" + autoCommit);
				assertEquals(autoCommit, conn.getAutoCommit(), "auto commit");
			} finally {
				closeQuietly(conn);
			}
		}
	}

	@Test
	void testNonDefaultIsolationDoesNotLeakIntoNextCheckout() throws Exception {
		int[] levels = DB.isOracle()
				? new int[] { Connection.TRANSACTION_SERIALIZABLE }
				: new int[] { Connection.TRANSACTION_REPEATABLE_READ, Connection.TRANSACTION_SERIALIZABLE };
		for (int level : levels) {
			Connection conn = DB.createConnection(false, level);
			try {
				assertEquals(level, conn.getTransactionIsolation(), "requested level");
			} finally {
				closeQuietly(conn);
			}
			// the pool may hand out the same physical connection again: it must be READ_COMMITTED
			for (int i = 0; i < 5; i++) {
				Connection next = DB.createConnection(true, READ_COMMITTED);
				try {
					assertEquals(READ_COMMITTED, next.getTransactionIsolation(), "level after " + level + ", checkout " + i);
					assertTrue(next.getAutoCommit());
				} finally {
					closeQuietly(next);
				}
			}
		}
	}

	@Test
	void testAutoCommitFalseDoesNotLeakIntoNextCheckout() throws Exception {
		Connection conn = DB.createConnection(false, READ_COMMITTED);
		try {
			assertFalse(conn.getAutoCommit());
		} finally {
			closeQuietly(conn);
		}
		for (int i = 0; i < 5; i++) {
			Connection next = DB.createConnection(true, READ_COMMITTED);
			try {
				assertTrue(next.getAutoCommit(), "auto commit, checkout " + i);
			} finally {
				closeQuietly(next);
			}
		}
	}

	private void closeQuietly(Connection conn) {
		if (conn == null)
			return;
		try {
			if (!conn.getAutoCommit())
				conn.rollback();
		} catch (SQLException e) {
			// ignore
		}
		try {
			conn.close();
		} catch (SQLException e) {
			// ignore
		}
	}
}

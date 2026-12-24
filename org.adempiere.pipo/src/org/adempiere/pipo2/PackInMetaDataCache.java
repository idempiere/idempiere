/******************************************************************************
 * Product: iDempiere ERP & CRM Smart Business Solution                       *
 * Copyright (C) 1999-2012 ComPiere, Inc. All Rights Reserved.                *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 *****************************************************************************/
package org.adempiere.pipo2;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.compiere.util.DB;

/**
 * Per-import cache of JDBC {@link DatabaseMetaData} table and column metadata
 * to avoid repeated catalog queries when syncing columns during PackIn.
 */
public class PackInMetaDataCache {

	public static final class ColumnMeta {
		public final boolean notNull;
		public final int dataType;

		public ColumnMeta(boolean notNull, int dataType) {
			this.notNull = notNull;
			this.dataType = dataType;
		}
	}

	private boolean initialized = false;
	private boolean storesUpperCase = false;
	private boolean storesLowerCase = false;
	private String catalog;
	private String schema;

	private final Map<String, Boolean> tableExistsCache = new HashMap<>();
	private final Map<String, Map<String, ColumnMeta>> tableColumnsCache = new HashMap<>();

	private void ensureInit(DatabaseMetaData md) throws SQLException {
		if (!initialized) {
			storesUpperCase = md.storesUpperCaseIdentifiers();
			storesLowerCase = md.storesLowerCaseIdentifiers();
			catalog = DB.getDatabase().getCatalog();
			schema = DB.getDatabase().getSchema();
			initialized = true;
		}
	}

	private String normalizeIdentifier(String name) {
		if (storesUpperCase)
			return name.toUpperCase(Locale.ROOT);
		if (storesLowerCase)
			return name.toLowerCase(Locale.ROOT);
		return name;
	}

	private String cacheKey(String name) {
		return name.toLowerCase(Locale.ROOT);
	}

	/**
	 * Check whether the physical table exists in the database (cached per import).
	 * @param conn JDBC connection
	 * @param tableName table name
	 * @return true if the table exists
	 * @throws SQLException
	 */
	public boolean tableExists(Connection conn, String tableName) throws SQLException {
		String key = cacheKey(tableName);
		Boolean exists = tableExistsCache.get(key);
		if (exists != null)
			return exists.booleanValue();

		DatabaseMetaData md = conn.getMetaData();
		ensureInit(md);
		String dbTableName = normalizeIdentifier(tableName);
		ResultSet rst = null;
		try {
			rst = md.getTables(catalog, schema, dbTableName, new String[] { "TABLE" });
			boolean found = false;
			while (rst.next()) {
				if (dbTableName.equalsIgnoreCase(rst.getString("TABLE_NAME"))) {
					found = true;
					break;
				}
			}
			tableExistsCache.put(key, found);
			return found;
		} finally {
			DB.close(rst);
		}
	}

	/**
	 * Get cached column metadata for a table, loading all columns of the table
	 * in a single {@link DatabaseMetaData#getColumns} call on first access.
	 * @param conn JDBC connection
	 * @param tableName table name
	 * @param columnName column name
	 * @return {@link ColumnMeta} or null if column does not exist
	 * @throws SQLException
	 */
	public ColumnMeta getColumn(Connection conn, String tableName, String columnName) throws SQLException {
		String key = cacheKey(tableName);
		Map<String, ColumnMeta> cols = tableColumnsCache.get(key);
		if (cols == null) {
			DatabaseMetaData md = conn.getMetaData();
			ensureInit(md);
			String dbTableName = normalizeIdentifier(tableName);
			cols = new HashMap<>();
			ResultSet rsc = null;
			try {
				rsc = md.getColumns(catalog, schema, dbTableName, null);
				while (rsc.next()) {
					if (!dbTableName.equalsIgnoreCase(rsc.getString("TABLE_NAME")))
						continue;
					String colName = rsc.getString("COLUMN_NAME");
					if (colName != null) {
						boolean notNull = DatabaseMetaData.columnNoNulls == rsc.getInt("NULLABLE");
						int dataType = rsc.getInt("DATA_TYPE");
						cols.put(cacheKey(colName), new ColumnMeta(notNull, dataType));
					}
				}
			} finally {
				DB.close(rsc);
			}
			tableColumnsCache.put(key, cols);
		}
		return cols.get(cacheKey(columnName));
	}

	/**
	 * Invalidate cached table/column metadata after DDL is executed on a table.
	 * @param tableName table name
	 */
	public void invalidateTable(String tableName) {
		if (tableName == null)
			return;
		String key = cacheKey(tableName);
		tableExistsCache.remove(key);
		tableColumnsCache.remove(key);
	}

	/**
	 * Clear all cached table/column metadata, e.g. after executing arbitrary SQL.
	 */
	public void clear() {
		tableExistsCache.clear();
		tableColumnsCache.clear();
	}
}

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
package org.compiere.model;

/**
 * Interface for batch operations
 * @param <T> PO type
 * @author iDempiere
 */
public interface IBatchOperation<T extends PO> {
	/**
	 * Add PO to batch
	 * @param po
	 */
	void add(T po);

	/**
	 * Execute batch operation.<br/>
	 * Throw RuntimeException if failed
	 */
	default void executeBatch() {
		executeBatch(null);
	}

	/**
	 * Execute batch operation.<br/>
	 * Throw RuntimeException if failed
	 * 
	 * @param trxName transaction name
	 */
	void executeBatch(String trxName);

	/**
	 * Execute batch operation.<br/>
	 * When {@code useSavepoint} is {@code false} and {@code trxName} is non-null, no savepoint is
	 * created, released, or rolled back; the caller is responsible for rolling back the transaction
	 * or an outer savepoint on failure (partial writes are not undone, and on PostgreSQL a SQL
	 * error aborts the transaction until rolled back). When {@code trxName} is {@code null}, an
	 * internal transaction is still created, committed, and rolled back normally.<br/>
	 * Throw RuntimeException if failed
	 *
	 * @param trxName transaction name
	 * @param useSavepoint true to wrap execution in a savepoint when using an external transaction
	 */
	default void executeBatch(String trxName, boolean useSavepoint) {
		executeBatch(trxName);
	}

	/**
	 * Get is batch empty
	 * @return true if batch is empty
	 */
	boolean isEmpty();

	/**
	 * Get count of PO in batch
	 * @return count of PO in batch
	 */
	int getCount();

}

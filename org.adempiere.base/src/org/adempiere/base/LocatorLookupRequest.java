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
package org.adempiere.base;

import java.math.BigDecimal;

import org.compiere.model.PO;

/**
 * Immutable request passed to {@link ILocatorLookup}
 */
public final class LocatorLookupRequest {

	/** Shipment lines created from an order, source record is the order line */
	public static final String PURPOSE_SHIPMENT = "Shipment";
	/** Single shipment line without a locator, source record is the shipment line or the order line */
	public static final String PURPOSE_DOCUMENT_LINE = "DocumentLine";
	/** From side of a replenishment inventory move, source record is the T_Replenish row */
	public static final String PURPOSE_REPLENISHMENT = "Replenishment";
	/** Production components, source record is the production, production plan or (auto produce) shipment */
	public static final String PURPOSE_PRODUCTION = "Production";
	/** Project issue, source record is the expense line */
	public static final String PURPOSE_PROJECT_ISSUE = "ProjectIssue";

	private final String purpose;
	private final PO source;
	private final int M_Warehouse_ID;
	private final int M_Product_ID;
	private final int M_AttributeSetInstance_ID;
	private final BigDecimal qty;
	private final String trxName;

	/**
	 * @param purpose one of the PURPOSE_ constants, or the own purpose of a plug-in
	 * @param source record the stock is issued for
	 * @param M_Warehouse_ID warehouse to issue from
	 * @param M_Product_ID product to issue
	 * @param M_AttributeSetInstance_ID attribute set instance to issue, 0 for any
	 * @param qty quantity to issue
	 * @param trxName transaction name
	 */
	public LocatorLookupRequest(String purpose, PO source, int M_Warehouse_ID, int M_Product_ID,
			int M_AttributeSetInstance_ID, BigDecimal qty, String trxName) {
		this.purpose = purpose;
		this.source = source;
		this.M_Warehouse_ID = M_Warehouse_ID;
		this.M_Product_ID = M_Product_ID;
		this.M_AttributeSetInstance_ID = M_AttributeSetInstance_ID;
		this.qty = qty;
		this.trxName = trxName;
	}

	/**
	 * @return why the stock is issued, see the PURPOSE_ constants
	 */
	public String getPurpose() {
		return purpose;
	}

	/**
	 * @return record the stock is issued for. It may not be saved yet, and must not be changed.
	 */
	public PO getSource() {
		return source;
	}

	/**
	 * @return warehouse to issue from
	 */
	public int getM_Warehouse_ID() {
		return M_Warehouse_ID;
	}

	/**
	 * @return product to issue
	 */
	public int getM_Product_ID() {
		return M_Product_ID;
	}

	/**
	 * @return attribute set instance to issue, 0 for any
	 */
	public int getM_AttributeSetInstance_ID() {
		return M_AttributeSetInstance_ID;
	}

	/**
	 * @return quantity to issue. Negative for a line with a negative quantity, which puts stock back.
	 */
	public BigDecimal getQty() {
		return qty;
	}

	/**
	 * @return transaction name to use for every query
	 */
	public String getTrxName() {
		return trxName;
	}

	@Override
	public String toString() {
		return "LocatorLookupRequest[purpose=" + purpose + ", source=" + source + ", M_Warehouse_ID=" + M_Warehouse_ID
				+ ", M_Product_ID=" + M_Product_ID + ", M_AttributeSetInstance_ID=" + M_AttributeSetInstance_ID
				+ ", qty=" + qty + "]";
	}
}

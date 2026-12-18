/******************************************************************************
 * Copyright (C) 2014 Elaine Tan                                              *
 * Copyright (C) 2014 Trek Global                                             *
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
package org.compiere.model;

import java.sql.ResultSet;
import java.util.Properties;

/**
 * Business Partner Shipping Account Model
 * @author Elaine
 */
public class MBPShippingAcct extends X_C_BP_ShippingAcct
{
	/**
	 * generated serial id
	 */
	private static final long serialVersionUID = -3948172650491827364L;

	/**
	 * UUID based Constructor
	 * @param ctx Context
	 * @param C_BP_ShippingAcct_UU UUID key
	 * @param trxName Transaction
	 */
	public MBPShippingAcct(Properties ctx, String C_BP_ShippingAcct_UU, String trxName)
	{
		super(ctx, C_BP_ShippingAcct_UU, trxName);
	}

	/**
	 * Standard Constructor
	 * @param ctx Context
	 * @param C_BP_ShippingAcct_ID ID
	 * @param trxName Transaction
	 */
	public MBPShippingAcct(Properties ctx, int C_BP_ShippingAcct_ID, String trxName)
	{
		super(ctx, C_BP_ShippingAcct_ID, trxName);
	}

	/**
	 * Load Constructor
	 * @param ctx Context
	 * @param rs ResultSet
	 * @param trxName Transaction
	 */
	public MBPShippingAcct(Properties ctx, ResultSet rs, String trxName)
	{
		super(ctx, rs, trxName);
	}
}

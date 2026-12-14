/******************************************************************************
 * Product: iDempiere ERP & CRM Smart Business Solution                       *
 * Copyright (C) 1999-2012 ComPiere, Inc. All Rights Reserved.                *
 * This program is free software, you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY, without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program, if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 * For the text or an alternative of this public license, you may reach us    *
 * ComPiere, Inc., 2620 Augustine Dr. #245, Santa Clara, CA 95054, USA        *
 * or via info@compiere.org or http://www.compiere.org/license.html           *
 *****************************************************************************/
/** Generated Model - DO NOT CHANGE */
package org.compiere.model;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.Properties;
import org.compiere.util.Env;

/** Generated Model for M_CostQueue
 *  @author iDempiere (generated)
 *  @version Release 14 - $Id$ */
@org.adempiere.base.Model(table="M_CostQueue")
public class X_M_CostQueue extends PO implements I_M_CostQueue, I_Persistent
{

	/**
	 *
	 */
	private static final long serialVersionUID = 20261214L;

    /** Standard Constructor */
    public X_M_CostQueue (Properties ctx, int M_CostQueue_ID, String trxName)
    {
      super (ctx, M_CostQueue_ID, trxName);
      /** if (M_CostQueue_ID == 0)
        {
			setC_AcctSchema_ID (0);
			setCurrentCostPrice (Env.ZERO);
			setCurrentQty (Env.ZERO);
			setDateAcct (new Timestamp( System.currentTimeMillis() ));
			setM_AttributeSetInstance_ID (0);
			setM_CostElement_ID (0);
			setM_CostQueue_ID (0);
			setM_CostType_ID (0);
			setM_Product_ID (0);
        } */
    }

    /** Standard Constructor */
    public X_M_CostQueue (Properties ctx, int M_CostQueue_ID, String trxName, String ... virtualColumns)
    {
      super (ctx, M_CostQueue_ID, trxName, virtualColumns);
      /** if (M_CostQueue_ID == 0)
        {
			setC_AcctSchema_ID (0);
			setCurrentCostPrice (Env.ZERO);
			setCurrentQty (Env.ZERO);
			setDateAcct (new Timestamp( System.currentTimeMillis() ));
			setM_AttributeSetInstance_ID (0);
			setM_CostElement_ID (0);
			setM_CostQueue_ID (0);
			setM_CostType_ID (0);
			setM_Product_ID (0);
        } */
    }

    /** Standard Constructor */
    public X_M_CostQueue (Properties ctx, String M_CostQueue_UU, String trxName)
    {
      super (ctx, M_CostQueue_UU, trxName);
      /** if (M_CostQueue_UU == null)
        {
			setC_AcctSchema_ID (0);
			setCurrentCostPrice (Env.ZERO);
			setCurrentQty (Env.ZERO);
			setDateAcct (new Timestamp( System.currentTimeMillis() ));
			setM_AttributeSetInstance_ID (0);
			setM_CostElement_ID (0);
			setM_CostQueue_ID (0);
			setM_CostType_ID (0);
			setM_Product_ID (0);
        } */
    }

    /** Standard Constructor */
    public X_M_CostQueue (Properties ctx, String M_CostQueue_UU, String trxName, String ... virtualColumns)
    {
      super (ctx, M_CostQueue_UU, trxName, virtualColumns);
      /** if (M_CostQueue_UU == null)
        {
			setC_AcctSchema_ID (0);
			setCurrentCostPrice (Env.ZERO);
			setCurrentQty (Env.ZERO);
			setDateAcct (new Timestamp( System.currentTimeMillis() ));
			setM_AttributeSetInstance_ID (0);
			setM_CostElement_ID (0);
			setM_CostQueue_ID (0);
			setM_CostType_ID (0);
			setM_Product_ID (0);
        } */
    }

    /** Load Constructor */
    public X_M_CostQueue (Properties ctx, ResultSet rs, String trxName)
    {
      super (ctx, rs, trxName);
    }

    /** AccessLevel
      * @return 3 - Client - Org
      */
    protected int get_AccessLevel()
    {
      return accessLevel.intValue();
    }

    /** Load Meta Data */
    protected POInfo initPO (Properties ctx)
    {
      POInfo poi = POInfo.getPOInfo (ctx, Table_ID, get_TrxName());
      return poi;
    }

    public String toString()
    {
      StringBuilder sb = new StringBuilder ("X_M_CostQueue[")
        .append(get_ID()).append("]");
      return sb.toString();
    }

	@Deprecated(since="13") // use better methods with cache
	public org.compiere.model.I_C_AcctSchema getC_AcctSchema() throws RuntimeException
	{
		return (org.compiere.model.I_C_AcctSchema)MTable.get(getCtx(), org.compiere.model.I_C_AcctSchema.Table_ID)
			.getPO(getC_AcctSchema_ID(), get_TrxName());
	}

	/** Set Accounting Schema.
		@param C_AcctSchema_ID Rules for accounting
	*/
	public void setC_AcctSchema_ID (int C_AcctSchema_ID)
	{
		if (C_AcctSchema_ID < 1)
			set_ValueNoCheck (COLUMNNAME_C_AcctSchema_ID, null);
		else
			set_ValueNoCheck (COLUMNNAME_C_AcctSchema_ID, Integer.valueOf(C_AcctSchema_ID));
	}

	/** Get Accounting Schema.
		@return Rules for accounting
	  */
	public int getC_AcctSchema_ID()
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_C_AcctSchema_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	/** Set Current Cost Price.
		@param CurrentCostPrice The currently used cost price
	*/
	public void setCurrentCostPrice (BigDecimal CurrentCostPrice)
	{
		set_Value (COLUMNNAME_CurrentCostPrice, CurrentCostPrice);
	}

	/** Get Current Cost Price.
		@return The currently used cost price
	  */
	public BigDecimal getCurrentCostPrice()
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_CurrentCostPrice);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set Current Quantity.
		@param CurrentQty Current Quantity
	*/
	public void setCurrentQty (BigDecimal CurrentQty)
	{
		set_Value (COLUMNNAME_CurrentQty, CurrentQty);
	}

	/** Get Current Quantity.
		@return Current Quantity
	  */
	public BigDecimal getCurrentQty()
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_CurrentQty);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set Account Date.
		@param DateAcct Accounting Date
	*/
	public void setDateAcct (Timestamp DateAcct)
	{
		set_ValueNoCheck (COLUMNNAME_DateAcct, DateAcct);
	}

	/** Get Account Date.
		@return Accounting Date
	  */
	public Timestamp getDateAcct()
	{
		return (Timestamp)get_Value(COLUMNNAME_DateAcct);
	}

	@Deprecated(since="13") // use better methods with cache
	public I_M_AttributeSetInstance getM_AttributeSetInstance() throws RuntimeException
	{
		return (I_M_AttributeSetInstance)MTable.get(getCtx(), I_M_AttributeSetInstance.Table_ID)
			.getPO(getM_AttributeSetInstance_ID(), get_TrxName());
	}

	/** Set Attribute Set Instance.
		@param M_AttributeSetInstance_ID Product Attribute Set Instance
	*/
	public void setM_AttributeSetInstance_ID (int M_AttributeSetInstance_ID)
	{
		if (M_AttributeSetInstance_ID < 0)
			set_ValueNoCheck (COLUMNNAME_M_AttributeSetInstance_ID, null);
		else
			set_ValueNoCheck (COLUMNNAME_M_AttributeSetInstance_ID, Integer.valueOf(M_AttributeSetInstance_ID));
	}

	/** Get Attribute Set Instance.
		@return Product Attribute Set Instance
	  */
	public int getM_AttributeSetInstance_ID()
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_M_AttributeSetInstance_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	@Deprecated(since="13") // use better methods with cache
	public org.compiere.model.I_M_CostDetail getM_CostDetail() throws RuntimeException
	{
		return (org.compiere.model.I_M_CostDetail)MTable.get(getCtx(), org.compiere.model.I_M_CostDetail.Table_ID)
			.getPO(getM_CostDetail_ID(), get_TrxName());
	}

	/** Set Cost Detail.
		@param M_CostDetail_ID Cost Detail Information
	*/
	public void setM_CostDetail_ID (int M_CostDetail_ID)
	{
		if (M_CostDetail_ID < 1)
			set_ValueNoCheck (COLUMNNAME_M_CostDetail_ID, null);
		else
			set_ValueNoCheck (COLUMNNAME_M_CostDetail_ID, Integer.valueOf(M_CostDetail_ID));
	}

	/** Get Cost Detail.
		@return Cost Detail Information
	  */
	public int getM_CostDetail_ID()
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_M_CostDetail_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	@Deprecated(since="13") // use better methods with cache
	public org.compiere.model.I_M_CostElement getM_CostElement() throws RuntimeException
	{
		return (org.compiere.model.I_M_CostElement)MTable.get(getCtx(), org.compiere.model.I_M_CostElement.Table_ID)
			.getPO(getM_CostElement_ID(), get_TrxName());
	}

	/** Set Cost Element.
		@param M_CostElement_ID Product Cost Element
	*/
	public void setM_CostElement_ID (int M_CostElement_ID)
	{
		if (M_CostElement_ID < 1)
			set_ValueNoCheck (COLUMNNAME_M_CostElement_ID, null);
		else
			set_ValueNoCheck (COLUMNNAME_M_CostElement_ID, Integer.valueOf(M_CostElement_ID));
	}

	/** Get Cost Element.
		@return Product Cost Element
	  */
	public int getM_CostElement_ID()
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_M_CostElement_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	/** Set Cost Queue.
		@param M_CostQueue_ID FiFo/LiFo Cost Queue
	*/
	public void setM_CostQueue_ID (int M_CostQueue_ID)
	{
		if (M_CostQueue_ID < 1)
			set_ValueNoCheck (COLUMNNAME_M_CostQueue_ID, null);
		else
			set_ValueNoCheck (COLUMNNAME_M_CostQueue_ID, Integer.valueOf(M_CostQueue_ID));
	}

	/** Get Cost Queue.
		@return FiFo/LiFo Cost Queue
	  */
	public int getM_CostQueue_ID()
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_M_CostQueue_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	/** Set M_CostQueue_UU.
		@param M_CostQueue_UU M_CostQueue_UU
	*/
	public void setM_CostQueue_UU (String M_CostQueue_UU)
	{
		set_Value (COLUMNNAME_M_CostQueue_UU, M_CostQueue_UU);
	}

	/** Get M_CostQueue_UU.
		@return M_CostQueue_UU	  */
	public String getM_CostQueue_UU()
	{
		return (String)get_Value(COLUMNNAME_M_CostQueue_UU);
	}

	@Deprecated(since="13") // use better methods with cache
	public org.compiere.model.I_M_CostType getM_CostType() throws RuntimeException
	{
		return (org.compiere.model.I_M_CostType)MTable.get(getCtx(), org.compiere.model.I_M_CostType.Table_ID)
			.getPO(getM_CostType_ID(), get_TrxName());
	}

	/** Set Cost Type.
		@param M_CostType_ID Type of Cost (e.g. Current, Plan, Future)
	*/
	public void setM_CostType_ID (int M_CostType_ID)
	{
		if (M_CostType_ID < 1)
			set_ValueNoCheck (COLUMNNAME_M_CostType_ID, null);
		else
			set_ValueNoCheck (COLUMNNAME_M_CostType_ID, Integer.valueOf(M_CostType_ID));
	}

	/** Get Cost Type.
		@return Type of Cost (e.g. Current, Plan, Future)
	  */
	public int getM_CostType_ID()
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_M_CostType_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	@Deprecated(since="13") // use better methods with cache
	public org.compiere.model.I_M_Product getM_Product() throws RuntimeException
	{
		return (org.compiere.model.I_M_Product)MTable.get(getCtx(), org.compiere.model.I_M_Product.Table_ID)
			.getPO(getM_Product_ID(), get_TrxName());
	}

	/** Set Product.
		@param M_Product_ID Product, Service, Item
	*/
	public void setM_Product_ID (int M_Product_ID)
	{
		if (M_Product_ID < 1)
			set_ValueNoCheck (COLUMNNAME_M_Product_ID, null);
		else
			set_ValueNoCheck (COLUMNNAME_M_Product_ID, Integer.valueOf(M_Product_ID));
	}

	/** Get Product.
		@return Product, Service, Item
	  */
	public int getM_Product_ID()
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_M_Product_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}
}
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
 * - hengsin                         								   *
 **********************************************************************/
package org.idempiere.test.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Properties;

import org.adempiere.base.Core;
import org.adempiere.exceptions.AdempiereException;
import org.compiere.model.MAccount;
import org.compiere.model.MAcctSchema;
import org.compiere.model.MBPartner;
import org.compiere.model.MClientInfo;
import org.compiere.model.MCost;
import org.compiere.model.MDocType;
import org.compiere.model.MFactAcct;
import org.compiere.model.MInOut;
import org.compiere.model.MInOutLine;
import org.compiere.model.MInvoice;
import org.compiere.model.MInvoiceLine;
import org.compiere.model.MLocation;
import org.compiere.model.MMatchPO;
import org.compiere.model.MOrder;
import org.compiere.model.MOrderLine;
import org.compiere.model.MPriceList;
import org.compiere.model.MPriceListVersion;
import org.compiere.model.MProduct;
import org.compiere.model.MProductPrice;
import org.compiere.model.MSysConfig;
import org.compiere.model.MTax;
import org.compiere.model.MTaxCategory;
import org.compiere.model.MWarehouse;
import org.compiere.model.ProductCost;
import org.compiere.model.Query;
import org.compiere.model.Tax;
import org.compiere.model.X_C_Order;
import org.compiere.process.DocAction;
import org.compiere.process.DocumentEngine;
import org.compiere.process.ProcessInfo;
import org.compiere.util.CacheMgt;
import org.compiere.util.Env;
import org.compiere.util.TimeUtil;
import org.compiere.wf.MWorkflow;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * 
 * @author hengsin
 *
 */
@Isolated
public class MTaxTest extends AbstractTestCase {

	public MTaxTest() {
	}

	@Test
	public void testSOPOTypeValidationForOrderAndInvoiceLines() {
		MTax salesTax = null;
		MTax purchaseTax = null;
		MTax bothTax = null;
		try {
			salesTax = createTaxForSOPOTypeTest("testSOPOTypeValidationSales", MTax.SOPOTYPE_SalesTax);
			purchaseTax = createTaxForSOPOTypeTest("testSOPOTypeValidationPurchase", MTax.SOPOTYPE_PurchaseTax);
			bothTax = createTaxForSOPOTypeTest("testSOPOTypeValidationBoth", MTax.SOPOTYPE_Both);
			CacheMgt.get().reset();

			assertTrue(saveOrderLineWithTax(true, salesTax.get_ID()), "Sales order should accept a sales tax");
			assertFalse(saveOrderLineWithTax(true, purchaseTax.get_ID()), "Sales order should reject a purchase tax");
			assertTrue(saveOrderLineWithTax(false, purchaseTax.get_ID()), "Purchase order should accept a purchase tax");
			assertFalse(saveOrderLineWithTax(false, salesTax.get_ID()), "Purchase order should reject a sales tax");
			assertTrue(saveOrderLineWithTax(true, bothTax.get_ID()), "Sales order should accept a tax for both transaction types");
			assertTrue(saveOrderLineWithTax(false, bothTax.get_ID()), "Purchase order should accept a tax for both transaction types");

			assertTrue(saveInvoiceLineWithTax(true, salesTax.get_ID()), "Sales invoice should accept a sales tax");
			assertFalse(saveInvoiceLineWithTax(true, purchaseTax.get_ID()), "Sales invoice should reject a purchase tax");
			assertTrue(saveInvoiceLineWithTax(false, purchaseTax.get_ID()), "Purchase invoice should accept a purchase tax");
			assertFalse(saveInvoiceLineWithTax(false, salesTax.get_ID()), "Purchase invoice should reject a sales tax");
			assertTrue(saveInvoiceLineWithTax(true, bothTax.get_ID()), "Sales invoice should accept a tax for both transaction types");
			assertTrue(saveInvoiceLineWithTax(false, bothTax.get_ID()), "Purchase invoice should accept a tax for both transaction types");

			MOrderLine changedOrderLine = createOrderLineWithTax(true, salesTax.get_ID());
			assertTrue(changedOrderLine.save(), "Sales order should accept a sales tax before it is changed");
			changedOrderLine.setC_Tax_ID(purchaseTax.get_ID());
			assertFalse(changedOrderLine.save(), "Sales order should reject a changed purchase tax");

			MInvoiceLine changedInvoiceLine = createInvoiceLineWithTax(true, salesTax.get_ID());
			assertTrue(changedInvoiceLine.save(), "Sales invoice should accept a sales tax before it is changed");
			changedInvoiceLine.setC_Tax_ID(purchaseTax.get_ID());
			assertFalse(changedInvoiceLine.save(), "Sales invoice should reject a changed purchase tax");
		} finally {
			rollback();
			if (salesTax != null)
				salesTax.deleteEx(true);
			if (purchaseTax != null)
				purchaseTax.deleteEx(true);
			if (bothTax != null)
				bothTax.deleteEx(true);
			CacheMgt.get().reset();
		}
	}

	@Test
	public void testHistoricalInvoiceTaxRequiresExactOrderTax() {
		MTax salesTax = null;
		MTax purchaseTax = null;
		try {
			salesTax = createTaxForSOPOTypeTest("testHistoricalInvoiceTaxSales", MTax.SOPOTYPE_SalesTax);
			purchaseTax = createTaxForSOPOTypeTest("testHistoricalInvoiceTaxPurchase", MTax.SOPOTYPE_PurchaseTax);
			CacheMgt.get().reset();

			MOrder salesOrder = createOrderForHistoricalTaxTest(true);
			MOrderLine salesOrderLine = new MOrderLine(salesOrder);
			salesOrderLine.setLine(10);
			salesOrderLine.setC_Charge_ID(DictionaryIDs.C_Charge.FREIGHT.id);
			salesOrderLine.setQty(Env.ONE);
			salesOrderLine.setPriceEntered(Env.ONE);
			salesOrderLine.setC_Tax_ID(salesTax.get_ID());
			assertTrue(salesOrderLine.save(), "Sales order line should accept sales tax");
			ProcessInfo salesOrderInfo = MWorkflow.runDocumentActionWorkflow(salesOrder, DocAction.ACTION_Complete);
			assertFalse(salesOrderInfo.isError(), salesOrderInfo.getSummary());
			salesOrderLine.load(getTrxName());

			MInvoice salesInvoice = createInvoiceForHistoricalTaxTest(true);
			MInvoiceLine salesInvoiceLine = createLinkedInvoiceLine(salesInvoice, salesOrderLine);
			salesInvoiceLine.setC_Tax_ID(salesTax.get_ID());
			assertTrue(salesInvoiceLine.save(), "Sales invoice should allow the exact processed order tax");
			salesInvoiceLine.setC_Tax_ID(purchaseTax.get_ID());
			assertFalse(salesInvoiceLine.save(), "Sales invoice should reject an unrelated purchase tax");

			MOrder purchaseOrder = createOrderForHistoricalTaxTest(false);
			MOrderLine purchaseOrderLine = new MOrderLine(purchaseOrder);
			purchaseOrderLine.setLine(10);
			purchaseOrderLine.setC_Charge_ID(DictionaryIDs.C_Charge.FREIGHT.id);
			purchaseOrderLine.setQty(Env.ONE);
			purchaseOrderLine.setPriceEntered(Env.ONE);
			purchaseOrderLine.setC_Tax_ID(purchaseTax.get_ID());
			assertTrue(purchaseOrderLine.save(), "Purchase order line should accept purchase tax");
			ProcessInfo purchaseOrderInfo = MWorkflow.runDocumentActionWorkflow(purchaseOrder, DocAction.ACTION_Complete);
			assertFalse(purchaseOrderInfo.isError(), purchaseOrderInfo.getSummary());
			purchaseOrderLine.load(getTrxName());

			MInvoice purchaseInvoice = createInvoiceForHistoricalTaxTest(false);
			MInvoiceLine purchaseInvoiceLine = createLinkedInvoiceLine(purchaseInvoice, purchaseOrderLine);
			purchaseInvoiceLine.setC_Tax_ID(purchaseTax.get_ID());
			assertTrue(purchaseInvoiceLine.save(), "Purchase invoice should allow the exact processed order tax");
			purchaseInvoiceLine.setC_Tax_ID(salesTax.get_ID());
			assertFalse(purchaseInvoiceLine.save(), "Purchase invoice should reject an unrelated sales tax");
		} finally {
			rollback();
			if (salesTax != null)
				salesTax.deleteEx(true);
			if (purchaseTax != null)
				purchaseTax.deleteEx(true);
			CacheMgt.get().reset();
		}
	}

	@Test
	public void testHistoricalTaxOnOrderFulfillmentAndInvoiceReversal() {
		MTax orderTax = null;
		MTax invoiceTax = null;
		try {
			orderTax = createTaxForSOPOTypeTest("testHistoricalOrderTax", MTax.SOPOTYPE_Both);
			CacheMgt.get().reset();
			MOrderLine orderLine = createOrderLineWithTax(true, orderTax.get_ID());
			assertTrue(orderLine.save(), "Sales order should accept a tax for both transaction types");

			MOrder order = new MOrder(Env.getCtx(), orderLine.getC_Order_ID(), getTrxName());
			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(order, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			orderLine.load(getTrxName());

			orderTax.setSOPOType(MTax.SOPOTYPE_PurchaseTax);
			orderTax.saveEx();
			CacheMgt.get().reset();
			orderLine.setQtyDelivered(Env.ONE);
			assertTrue(orderLine.save(), "Fulfillment should allow an unchanged historical tax");

			invoiceTax = createTaxForSOPOTypeTest("testHistoricalInvoiceTax", MTax.SOPOTYPE_Both);
			CacheMgt.get().reset();
			MInvoiceLine invoiceLine = createInvoiceLineWithTax(true, invoiceTax.get_ID());
			assertTrue(invoiceLine.save(), "Sales invoice should accept a tax for both transaction types");

			MInvoice invoice = new MInvoice(Env.getCtx(), invoiceLine.getC_Invoice_ID(), getTrxName());
			info = MWorkflow.runDocumentActionWorkflow(invoice, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());

			invoiceTax.setSOPOType(MTax.SOPOTYPE_PurchaseTax);
			invoiceTax.saveEx();
			CacheMgt.get().reset();
			invoice.load(getTrxName());
			info = MWorkflow.runDocumentActionWorkflow(invoice, DocAction.ACTION_Reverse_Correct);
			assertFalse(info.isError(), info.getSummary());
		} finally {
			rollback();
			if (orderTax != null)
				orderTax.deleteEx(true);
			if (invoiceTax != null)
				invoiceTax.deleteEx(true);
			CacheMgt.get().reset();
		}
	}

	@Test
	public void testTaxValidationUsesCurrentTransaction() {
		MTax tax = null;
		try {
			tax = createTaxForSOPOTypeTest("testTaxValidationUsesCurrentTransaction", MTax.SOPOTYPE_PurchaseTax);
			CacheMgt.get().reset();
			assertEquals(MTax.SOPOTYPE_PurchaseTax, MTax.get(Env.getCtx(), tax.get_ID()).getSOPOType());

			MTax taxInTrx = new MTax(Env.getCtx(), tax.get_ID(), getTrxName());
			taxInTrx.setSOPOType(MTax.SOPOTYPE_Both);
			taxInTrx.saveEx();

			assertTrue(saveOrderLineWithTax(true, tax.get_ID()), "Sales order should see the uncommitted tax type");
			assertTrue(saveInvoiceLineWithTax(true, tax.get_ID()), "Sales invoice should see the uncommitted tax type");
		} finally {
			rollback();
			if (tax != null)
				tax.deleteEx(true);
			CacheMgt.get().reset();
		}
	}

	@Test
	public void testCopyFromRollsBackWhenTaxValidationFails() {
		MTax bothTax = null;
		MTax salesTax = null;
		try {
			bothTax = createTaxForSOPOTypeTest("testCopyFromTaxBoth", MTax.SOPOTYPE_Both);
			salesTax = createTaxForSOPOTypeTest("testCopyFromTaxSales", MTax.SOPOTYPE_SalesTax);
			CacheMgt.get().reset();

			String orderDescription = "testCopyFromOrderTaxFailure";
			MOrder sourceOrder = new MOrder(Env.getCtx(), 0, getTrxName());
			sourceOrder.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.JOE_BLOCK.id));
			sourceOrder.setC_DocTypeTarget_ID();
			sourceOrder.setDateOrdered(getLoginDate());
			sourceOrder.setDatePromised(getLoginDate());
			sourceOrder.setDescription(orderDescription);
			sourceOrder.saveEx();
			saveOrderCopyTestLine(sourceOrder, 10, bothTax.get_ID());
			saveOrderCopyTestLine(sourceOrder, 20, salesTax.get_ID());

			String invoiceDescription = "testCopyFromInvoiceTaxFailure";
			MInvoice sourceInvoice = new MInvoice(Env.getCtx(), 0, getTrxName());
			sourceInvoice.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.JOE_BLOCK.id));
			sourceInvoice.setIsSOTrx(true);
			sourceInvoice.setC_DocTypeTarget_ID();
			sourceInvoice.setDateInvoiced(getLoginDate());
			sourceInvoice.setDateAcct(getLoginDate());
			sourceInvoice.setDescription(invoiceDescription);
			sourceInvoice.saveEx();
			saveInvoiceCopyTestLine(sourceInvoice, 10, bothTax.get_ID());
			saveInvoiceCopyTestLine(sourceInvoice, 20, salesTax.get_ID());

			MTax salesTaxInTrx = new MTax(Env.getCtx(), salesTax.get_ID(), getTrxName());
			salesTaxInTrx.setSOPOType(MTax.SOPOTYPE_PurchaseTax);
			salesTaxInTrx.saveEx();
			CacheMgt.get().reset();

			int orderCount = new Query(Env.getCtx(), MOrder.Table_Name, "Description=?", getTrxName())
					.setParameters(orderDescription)
					.setClient_ID()
					.count();
			AdempiereException orderCopyError = assertThrows(AdempiereException.class, () -> MOrder.copyFrom(sourceOrder, getLoginDate(),
					sourceOrder.getC_DocTypeTarget_ID(), true, false, false, getTrxName()),
					"Mixed sales/purchase taxes should reject the order copy");
			assertTrue(orderCopyError.getMessage().contains("20"), "Order copy failure should identify the rejected line");
			assertTrue(orderCopyError.getMessage().toLowerCase().contains("invalid"), "Order copy failure should preserve the tax validation reason");
			assertEquals(orderCount, new Query(Env.getCtx(), MOrder.Table_Name, "Description=?", getTrxName())
					.setParameters(orderDescription)
					.setClient_ID()
					.count(), "Failed order copy must not leave a partial document");

			int invoiceCount = new Query(Env.getCtx(), MInvoice.Table_Name, "Description=?", getTrxName())
					.setParameters(invoiceDescription)
					.setClient_ID()
					.count();
			AdempiereException invoiceCopyError = assertThrows(AdempiereException.class, () -> MInvoice.copyFrom(sourceInvoice, getLoginDate(),
					getLoginDate(), sourceInvoice.getC_DocTypeTarget_ID(), true, false, getTrxName(), true),
					"Mixed sales/purchase taxes should reject the invoice copy");
			assertTrue(invoiceCopyError.getMessage().contains("20"), "Invoice copy failure should identify the rejected line");
			assertTrue(invoiceCopyError.getMessage().toLowerCase().contains("invalid"), "Invoice copy failure should preserve the tax validation reason");
			assertEquals(invoiceCount, new Query(Env.getCtx(), MInvoice.Table_Name, "Description=?", getTrxName())
					.setParameters(invoiceDescription)
					.setClient_ID()
					.count(), "Failed invoice copy must not leave a partial document");
		} finally {
			rollback();
			if (bothTax != null)
				bothTax.deleteEx(true);
			if (salesTax != null)
				salesTax.deleteEx(true);
			CacheMgt.get().reset();
		}
	}

	private MOrder createOrderForHistoricalTaxTest(boolean isSOTrx) {
		MBPartner bpartner = MBPartner.get(Env.getCtx(), isSOTrx
				? DictionaryIDs.C_BPartner.JOE_BLOCK.id
				: DictionaryIDs.C_BPartner.PATIO.id);
		MOrder order = new MOrder(Env.getCtx(), 0, getTrxName());
		order.setBPartner(bpartner);
		order.setIsSOTrx(isSOTrx);
		order.setC_DocTypeTarget_ID();
		order.setDateOrdered(getLoginDate());
		order.setDatePromised(getLoginDate());
		order.saveEx();
		return order;
	}

	private MInvoice createInvoiceForHistoricalTaxTest(boolean isSOTrx) {
		MBPartner bpartner = MBPartner.get(Env.getCtx(), isSOTrx
				? DictionaryIDs.C_BPartner.JOE_BLOCK.id
				: DictionaryIDs.C_BPartner.PATIO.id);
		MInvoice invoice = new MInvoice(Env.getCtx(), 0, getTrxName());
		invoice.setBPartner(bpartner);
		invoice.setIsSOTrx(isSOTrx);
		invoice.setC_DocTypeTarget_ID();
		invoice.setDateInvoiced(getLoginDate());
		invoice.setDateAcct(getLoginDate());
		invoice.saveEx();
		return invoice;
	}

	private MInvoiceLine createLinkedInvoiceLine(MInvoice invoice, MOrderLine orderLine) {
		MInvoiceLine line = new MInvoiceLine(invoice);
		line.setC_OrderLine_ID(orderLine.getC_OrderLine_ID());
		line.setLine(orderLine.getLine());
		line.setC_Charge_ID(orderLine.getC_Charge_ID());
		line.setQty(Env.ONE);
		line.setQtyEntered(Env.ONE);
		line.setQtyInvoiced(Env.ONE);
		line.setPriceEntered(orderLine.getPriceEntered());
		line.setPriceActual(orderLine.getPriceActual());
		return line;
	}

	private MTax createTaxForSOPOTypeTest(String name, String soPoType) {
		MTax tax = new MTax(Env.getCtx(), 0, null);
		tax.setName(name);
		tax.setC_TaxCategory_ID(DictionaryIDs.C_TaxCategory.STANDARD.id);
		tax.setRate(new BigDecimal("5.00"));
		tax.setSOPOType(soPoType);
		tax.saveEx();
		return tax;
	}

	private void saveOrderCopyTestLine(MOrder order, int lineNo, int taxId) {
		MOrderLine line = new MOrderLine(order);
		line.setLine(lineNo);
		line.setC_Charge_ID(DictionaryIDs.C_Charge.FREIGHT.id);
		line.setQty(Env.ONE);
		line.setPriceEntered(Env.ONE);
		line.setC_Tax_ID(taxId);
		line.saveEx();
	}

	private boolean saveOrderLineWithTax(boolean isSOTrx, int taxId) {
		return createOrderLineWithTax(isSOTrx, taxId).save();
	}

	private MOrderLine createOrderLineWithTax(boolean isSOTrx, int taxId) {
		MBPartner bpartner = MBPartner.get(Env.getCtx(), isSOTrx
				? DictionaryIDs.C_BPartner.JOE_BLOCK.id
				: DictionaryIDs.C_BPartner.PATIO.id);
		MOrder order = new MOrder(Env.getCtx(), 0, getTrxName());
		order.setBPartner(bpartner);
		order.setIsSOTrx(isSOTrx);
		order.setC_DocTypeTarget_ID();
		order.setDateOrdered(getLoginDate());
		order.setDatePromised(getLoginDate());
		order.setDocStatus(DocAction.STATUS_Drafted);
		order.setDocAction(DocAction.ACTION_Complete);
		order.saveEx();

		MOrderLine line = new MOrderLine(order);
		line.setLine(10);
		line.setC_Charge_ID(DictionaryIDs.C_Charge.FREIGHT.id);
		line.setQty(Env.ONE);
		line.setPriceEntered(Env.ONE);
		line.setC_Tax_ID(taxId);
		return line;
	}

	private void saveInvoiceCopyTestLine(MInvoice invoice, int lineNo, int taxId) {
		MInvoiceLine line = new MInvoiceLine(invoice);
		line.setLine(lineNo);
		line.setC_Charge_ID(DictionaryIDs.C_Charge.FREIGHT.id);
		line.setQty(Env.ONE);
		line.setPriceEntered(Env.ONE);
		line.setC_Tax_ID(taxId);
		line.saveEx();
	}

	private boolean saveInvoiceLineWithTax(boolean isSOTrx, int taxId) {
		return createInvoiceLineWithTax(isSOTrx, taxId).save();
	}

	private MInvoiceLine createInvoiceLineWithTax(boolean isSOTrx, int taxId) {
		MBPartner bpartner = MBPartner.get(Env.getCtx(), isSOTrx
				? DictionaryIDs.C_BPartner.JOE_BLOCK.id
				: DictionaryIDs.C_BPartner.PATIO.id);
		MInvoice invoice = new MInvoice(Env.getCtx(), 0, getTrxName());
		invoice.setBPartner(bpartner);
		invoice.setIsSOTrx(isSOTrx);
		invoice.setC_DocTypeTarget_ID();
		invoice.setDateInvoiced(getLoginDate());
		invoice.setDateAcct(getLoginDate());
		invoice.saveEx();

		MInvoiceLine line = new MInvoiceLine(invoice);
		line.setLine(10);
		line.setC_Charge_ID(DictionaryIDs.C_Charge.FREIGHT.id);
		line.setQty(Env.ONE);
		line.setPriceEntered(Env.ONE);
		line.setC_Tax_ID(taxId);
		return line;
	}

	@Test
	public void testClearParentTaxId() {
		MTax tax = new MTax(Env.getCtx(), 0, getTrxName());
		tax.setName("testClearParentTaxId");
		tax.setParent_Tax_ID(DictionaryIDs.C_Tax.STANDARD.id);
		tax.setValidFrom(TimeUtil.getDay(null));
		tax.setIsSummary(false);
		tax.setC_TaxCategory_ID(DictionaryIDs.C_TaxCategory.STANDARD.id);
		tax.saveEx();		
		assertEquals(DictionaryIDs.C_Tax.STANDARD.id, tax.getParent_Tax_ID(), "Unexpected parent tax id");
		
		tax.setIsSummary(true);
		tax.saveEx();
		assertEquals(0, tax.getParent_Tax_ID(), "Unexpected parent tax id");
	}
	
	@Test
	public void testTaxLookup() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();

		int taxExemptId = Tax.getExemptTax(ctx, getAD_Org_ID(), trxName);
		assertTrue(taxExemptId>0, "Fail to get tax exempt Id");

		MBPartner bpTree = new MBPartner(ctx, DictionaryIDs.C_BPartner.TREE_FARM.id, trxName);
		MBPartner bpPatio = new MBPartner(ctx, DictionaryIDs.C_BPartner.PATIO.id, trxName);
		MBPartner bpCW = new MBPartner(ctx, DictionaryIDs.C_BPartner.C_AND_W.id, trxName);
		MBPartner bpSeed = new MBPartner(ctx, DictionaryIDs.C_BPartner.SEED_FARM.id, trxName);
		MBPartner bpJoe = new MBPartner(ctx, DictionaryIDs.C_BPartner.JOE_BLOCK.id, trxName);
		bpJoe.setIsTaxExempt(true);
		bpJoe.saveEx();

		expectedTaxLookup(DictionaryIDs.M_Product.AZALEA_BUSH.id, 0,
				getAD_Org_ID(), getM_Warehouse_ID(),
				bpJoe.getPrimaryC_BPartner_Location_ID(), bpJoe.getPrimaryC_BPartner_Location_ID(), -1,
				true, null, taxExemptId);

		bpJoe.setIsTaxExempt(false);
		bpJoe.saveEx();

		expectedTaxLookup(DictionaryIDs.M_Product.AZALEA_BUSH.id, 0,
				getAD_Org_ID(), getM_Warehouse_ID(),
				bpJoe.getPrimaryC_BPartner_Location_ID(), bpJoe.getPrimaryC_BPartner_Location_ID(), -1,
				true, null, DictionaryIDs.C_Tax.STANDARD.id);

		// Sales charge from Germany (Org Fertilizer) to USA (Joe Block) -> expected Exempt
		expectedTaxLookup(0, DictionaryIDs.C_Charge.FREIGHT.id,
				DictionaryIDs.AD_Org.FERTILIZER.id, DictionaryIDs.M_Warehouse.FERTILIZER.id,
				bpJoe.getPrimaryC_BPartner_Location_ID(), bpJoe.getPrimaryC_BPartner_Location_ID(), -1,
				true, null, taxExemptId);

		// Purchase charge from USA New York (Patio BP) to USA Oregon (HQ Warehouse) -> expected Standard
		expectedTaxLookup(0, DictionaryIDs.C_Charge.FREIGHT.id,
				DictionaryIDs.AD_Org.HQ.id, DictionaryIDs.M_Warehouse.HQ.id,
				bpPatio.getPrimaryC_BPartner_Location_ID(), bpPatio.getPrimaryC_BPartner_Location_ID(), -1,
				false, null, DictionaryIDs.C_Tax.STANDARD.id);

		// Change location of Org HQ to Connecticut CT
		MLocation location = new MLocation(ctx, DictionaryIDs.C_Location.ORG_WH_HQ.id, trxName);
		location.setC_Region_ID(DictionaryIDs.C_Region.CT.id);
		location.saveEx();
		// Sales charge from USA Connecticut (Org HQ modified) to USA Connecticut (C&W) -> expected CT Sales
		expectedTaxLookup(0, DictionaryIDs.C_Charge.FREIGHT.id,
				DictionaryIDs.AD_Org.HQ.id, DictionaryIDs.M_Warehouse.HQ.id,
				bpCW.getPrimaryC_BPartner_Location_ID(), bpCW.getPrimaryC_BPartner_Location_ID(), -1,
				true, null, DictionaryIDs.C_Tax.CT_SALES.id);

		// Sales product from USA Connecticut (Org HQ modified) to USA New Jersey (TreeFarm) -> expected Standard
		expectedTaxLookup(DictionaryIDs.M_Product.AZALEA_BUSH.id, 0,
				DictionaryIDs.AD_Org.HQ.id, DictionaryIDs.M_Warehouse.HQ.id,
				bpTree.getPrimaryC_BPartner_Location_ID(), bpTree.getPrimaryC_BPartner_Location_ID(), -1,
				true, null, DictionaryIDs.C_Tax.STANDARD.id);

		// Sales product from USA Connecticut (Org HQ modified) to USA New Jersey (TreeFarm) - pick rule -> expected CT Sales
		expectedTaxLookup(DictionaryIDs.M_Product.AZALEA_BUSH.id, 0,
				DictionaryIDs.AD_Org.HQ.id, DictionaryIDs.M_Warehouse.HQ.id,
				bpTree.getPrimaryC_BPartner_Location_ID(), bpTree.getPrimaryC_BPartner_Location_ID(), -1,
				true, X_C_Order.DELIVERYVIARULE_Pickup, DictionaryIDs.C_Tax.CT_SALES.id);

		// Purchase product from USA New York (Patio BP) to Germany (HQ Fertilizer) -> expected Exempt
		expectedTaxLookup(DictionaryIDs.M_Product.AZALEA_BUSH.id, 0,
				DictionaryIDs.AD_Org.FERTILIZER.id, DictionaryIDs.M_Warehouse.FERTILIZER.id,
				bpPatio.getPrimaryC_BPartner_Location_ID(), bpPatio.getPrimaryC_BPartner_Location_ID(), -1,
				false, null, taxExemptId);

		// Purchase product from USA Connecticut (Seed Farm BP) to Germany (HQ Fertilizer) drop ship to BP C&W -> expected Exempt (core)
		expectedTaxLookup(DictionaryIDs.M_Product.AZALEA_BUSH.id, 0,
				DictionaryIDs.AD_Org.FERTILIZER.id, DictionaryIDs.M_Warehouse.FERTILIZER.id,
				bpSeed.getPrimaryC_BPartner_Location_ID(), bpSeed.getPrimaryC_BPartner_Location_ID(), bpCW.getPrimaryC_BPartner_Location_ID(),
				false, null, taxExemptId);

		MSysConfig sysCfgTaxLookup = new MSysConfig(ctx, DictionaryIDs.AD_SysConfig.TAX_LOOKUP_SERVICE.id, null);
		String oldValue = sysCfgTaxLookup.getValue();
		try {
			sysCfgTaxLookup.setValue(MTaxTest_TaxLookup.class.getName());
			sysCfgTaxLookup.saveCrossTenantSafeEx();
			CacheMgt.get().reset(MSysConfig.Table_Name);

			// Drop Ship Case with custom tax lookup
			// Purchase product from USA Connecticut (Seed Farm BP) to Germany (HQ Fertilizer) drop ship to BP C&W -> expected CT Sales (custom tax lookup)
			expectedTaxLookup(DictionaryIDs.M_Product.AZALEA_BUSH.id, 0,
					DictionaryIDs.AD_Org.FERTILIZER.id, DictionaryIDs.M_Warehouse.FERTILIZER.id,
					bpSeed.getPrimaryC_BPartner_Location_ID(), bpSeed.getPrimaryC_BPartner_Location_ID(), bpCW.getPrimaryC_BPartner_Location_ID(),
					false, null, DictionaryIDs.C_Tax.CT_SALES.id);
		} finally {
			sysCfgTaxLookup.setValue(oldValue);
			sysCfgTaxLookup.saveCrossTenantSafeEx();
		}

	}

	private void expectedTaxLookup(int prodId, int chargeId, int orgId, int warehouseId, int billLocationId, int shipLocationId, int dropshipLocation, boolean isSOTrx, String deliveryViaRule, int expectedTaxId) {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();

		int id = Core.getTaxLookup().get(ctx, prodId, chargeId, getLoginDate(), getLoginDate(), orgId, warehouseId, 
				billLocationId, shipLocationId,
				dropshipLocation, 
				isSOTrx, deliveryViaRule, trxName);
		assertEquals(expectedTaxId, id, "Unexpected tax id");
	}

	@Test
	public void testDistributeTaxToProductCost() {		
		MTaxCategory category = null;
		MTax tax = null;
		try (MockedStatic<MProduct> productMock = mockStatic(MProduct.class, Mockito.CALLS_REAL_METHODS)) {
			category = new MTaxCategory(Env.getCtx(), 0, null);
			category.setName("testDistributeTaxToProductCost");
			category.saveEx();
			
			tax = new MTax(Env.getCtx(), 0, null);
			tax.setC_TaxCategory_ID(category.get_ID());
			tax.setIsDocumentLevel(false);
			tax.setIsSummary(false);
			tax.setRate(new BigDecimal("5.00"));
			tax.setTaxPostingIndicator(MTax.TAXPOSTINGINDICATOR_DistributeTaxWithRelevantExpense);
			tax.setSOPOType(MTax.SOPOTYPE_PurchaseTax);
			tax.setName("testDistributeTaxToProductCost");
			tax.saveEx();
			CacheMgt.get().reset();
			
			MProduct p = MProduct.get(DictionaryIDs.M_Product.AZALEA_BUSH.id);
			MProduct product = new MProduct(Env.getCtx(), 0, getTrxName());
			product.setM_Product_Category_ID(p.getM_Product_Category_ID());
			product.setC_TaxCategory_ID(category.get_ID());
			product.setIsStocked(true);
			product.setIsPurchased(true);
			product.setIsSold(true);
			product.setIsStocked(true);
			product.setProductType(MProduct.PRODUCTTYPE_Item);
			product.setName("testDistributeTaxToProductCost");
			product.setC_UOM_ID(p.getC_UOM_ID());
			product.saveEx();
			mockProductGet(productMock, product);
			
			MPriceList priceList = MPriceList.get(DictionaryIDs.M_PriceList.PURCHASE.id);
			MPriceListVersion priceListVersion = priceList.getPriceListVersion(null);
			MProductPrice productPrice = new MProductPrice(Env.getCtx(), 0, getTrxName());
			productPrice.setM_PriceList_Version_ID(priceListVersion.get_ID());
			productPrice.setM_Product_ID(product.getM_Product_ID());
			productPrice.setPrices(new BigDecimal("2.00"), new BigDecimal("2.00"), new BigDecimal("2.00"));
			productPrice.saveEx();
			
			//purchase price of 2 + 5% tax
			BigDecimal expectedCost = new BigDecimal("2.00").add(new BigDecimal("2.00").multiply(new BigDecimal("0.05"))).setScale(2, RoundingMode.HALF_EVEN);
			
			MBPartner bpartner = MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.PATIO.id);
			MOrder order = new MOrder(Env.getCtx(), 0, getTrxName());
			order.setBPartner(bpartner);
			order.setIsSOTrx(false);
			order.setC_DocTypeTarget_ID();
			order.setDocStatus(DocAction.STATUS_Drafted);
			order.setDocAction(DocAction.ACTION_Complete);
			order.saveEx();
			
			MOrderLine orderLine = new MOrderLine(order);
			orderLine.setLine(10);
			orderLine.setProduct(product);
			orderLine.setQty(new BigDecimal("1"));
			orderLine.setTax();
			orderLine.saveEx();
			
			assertEquals(tax.get_ID(), orderLine.getC_Tax_ID(), "Un-expected tax id");
			
			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(order, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			order.load(getTrxName());		
			assertEquals(DocAction.STATUS_Completed, order.getDocStatus());
			assertEquals(expectedCost, order.getGrandTotal().setScale(2, RoundingMode.HALF_EVEN), "Un-expected order grand total");
			
			MInOut receipt = new MInOut(order, DictionaryIDs.C_DocType.MM_RECEIPT.id, order.getDateOrdered()); // MM Receipt
			receipt.saveEx();
			
			MWarehouse wh = MWarehouse.get(Env.getCtx(), receipt.getM_Warehouse_ID());
			int M_Locator_ID = wh.getDefaultLocator().getM_Locator_ID();
			
			MInOutLine receiptLine = new MInOutLine(receipt);
			receiptLine.setOrderLine(orderLine, M_Locator_ID, new BigDecimal("1"));
			receiptLine.setLine(10);
			receiptLine.setQty(new BigDecimal("1"));
			receiptLine.saveEx();
			
			info = MWorkflow.runDocumentActionWorkflow(receipt, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			receipt.load(getTrxName());		
			assertEquals(DocAction.STATUS_Completed, receipt.getDocStatus());
			MInvoice invoice = new MInvoice(order, MDocType.getOfDocBaseType(Env.getCtx(), MDocType.DOCBASETYPE_APInvoice)[0].getC_DocType_ID(), order.getDateAcct());
			invoice.setDocStatus(DocAction.STATUS_Drafted);
			invoice.setDocAction(DocAction.ACTION_Complete);
			invoice.saveEx();
			
			MInvoiceLine invoiceLine = new MInvoiceLine(invoice);
			invoiceLine.setShipLine(receiptLine);
			invoiceLine.setLine(10);
			invoiceLine.setProduct(product);
			invoiceLine.setQty(new BigDecimal("1"));
			invoiceLine.saveEx();
			
			info = MWorkflow.runDocumentActionWorkflow(invoice, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			invoice.load(getTrxName());		
			assertEquals(DocAction.STATUS_Completed, invoice.getDocStatus());
			
			//ensure match po have been posted
			MMatchPO[] matchPOs = MMatchPO.getOrderLine(Env.getCtx(), orderLine.get_ID(), getTrxName());
			assertNotNull(matchPOs, "Can't retrieve match po for order line");
			assertEquals(1, matchPOs.length, "Un-expected number of match po record for order line");
			if (!matchPOs[0].isPosted())
				DocumentEngine.postImmediate(Env.getCtx(), getAD_Client_ID(), MMatchPO.Table_ID, matchPOs[0].get_ID(), true, getTrxName());
			ProductCost productCost = new ProductCost(Env.getCtx(), product.get_ID(), 0, getTrxName());
			productCost.setQty(new BigDecimal("1"));
			MAcctSchema schema = MClientInfo.get().getMAcctSchema1();
			BigDecimal averageCost = productCost.getProductCosts(schema, getAD_Org_ID(), MCost.COSTINGMETHOD_AveragePO, 0, true);	
			if (averageCost == null)
				averageCost = BigDecimal.ZERO;
			averageCost = averageCost.setScale(2, RoundingMode.HALF_EVEN);
			assertEquals(expectedCost, averageCost, "Un-expected average cost");
			
			MAccount acctAsset = productCost.getAccount(ProductCost.ACCTTYPE_P_Asset, schema);
			Query query = MFactAcct.createRecordIdQuery(MInOut.Table_ID, receipt.get_ID(), schema.getC_AcctSchema_ID(), getTrxName());
			List<MFactAcct> factAccts = query.list();
			BigDecimal totalDebit = new BigDecimal("0.00");
			for(MFactAcct fa : factAccts) {
				if (fa.getAccount_ID() == acctAsset.getAccount_ID()) {
					totalDebit = totalDebit.add(fa.getAmtAcctDr());
				}
			}
			assertEquals(expectedCost, totalDebit.setScale(2, RoundingMode.HALF_EVEN), "Un-expected product asset account posted amount");
		} finally {
			rollback();
			if (tax != null && tax.get_ID() > 0)
				tax.deleteEx(true);
			if (category != null && category.get_ID() > 0)
				category.deleteEx(true);			
		}
	}
	
	@Test
	public void testSeparateTaxPosting() {
		MTaxCategory category = null;
		MTax tax = null;
		try (MockedStatic<MProduct> productMock = mockStatic(MProduct.class, Mockito.CALLS_REAL_METHODS)) {
			category = new MTaxCategory(Env.getCtx(), 0, null);
			category.setName("testSeparateTaxPosting");
			category.saveEx();
			
			//need to create tax without trx as tax is cache
			tax = new MTax(Env.getCtx(), 0, null);
			tax.setC_TaxCategory_ID(category.get_ID());
			tax.setIsDocumentLevel(false);
			tax.setIsSummary(false);
			tax.setRate(new BigDecimal("5.00"));
			tax.setTaxPostingIndicator(MTax.TAXPOSTINGINDICATOR_SeparateTaxPosting);
			tax.setSOPOType(MTax.SOPOTYPE_PurchaseTax);
			tax.setName("testSeparateTaxPosting");
			tax.saveEx();
			CacheMgt.get().reset();
			
			MProduct p = MProduct.get(DictionaryIDs.M_Product.AZALEA_BUSH.id);
			MProduct product = new MProduct(Env.getCtx(), 0, getTrxName());
			product.setM_Product_Category_ID(p.getM_Product_Category_ID());
			product.setC_TaxCategory_ID(category.get_ID());
			product.setIsStocked(true);
			product.setIsPurchased(true);
			product.setIsSold(true);
			product.setIsStocked(true);
			product.setProductType(MProduct.PRODUCTTYPE_Item);
			product.setName("testSeparateTaxPosting");
			product.setC_UOM_ID(p.getC_UOM_ID());
			product.saveEx();
			mockProductGet(productMock, product);
			
			MPriceList priceList = MPriceList.get(DictionaryIDs.M_PriceList.PURCHASE.id);
			MPriceListVersion priceListVersion = priceList.getPriceListVersion(null);
			MProductPrice productPrice = new MProductPrice(Env.getCtx(), 0, getTrxName());
			productPrice.setM_PriceList_Version_ID(priceListVersion.get_ID());
			productPrice.setM_Product_ID(product.getM_Product_ID());
			productPrice.setPrices(new BigDecimal("2.00"), new BigDecimal("2.00"), new BigDecimal("2.00"));
			productPrice.saveEx();
			
			//purchase price of 2
			BigDecimal expectedCost = new BigDecimal("2.00").setScale(2, RoundingMode.HALF_EVEN);
			//purchase price of 2 + 5% tax
			BigDecimal expectedTotal = new BigDecimal("2.00").add(new BigDecimal("2.00").multiply(new BigDecimal("0.05"))).setScale(2, RoundingMode.HALF_EVEN);
			
			MBPartner bpartner = MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.PATIO.id);
			MOrder order = new MOrder(Env.getCtx(), 0, getTrxName());
			order.setBPartner(bpartner);
			order.setIsSOTrx(false);
			order.setC_DocTypeTarget_ID();
			order.setDocStatus(DocAction.STATUS_Drafted);
			order.setDocAction(DocAction.ACTION_Complete);
			order.saveEx();
			
			MOrderLine orderLine = new MOrderLine(order);
			orderLine.setLine(10);
			orderLine.setProduct(product);
			orderLine.setQty(new BigDecimal("1"));
			orderLine.setTax();
			orderLine.saveEx();
			
			assertEquals(tax.get_ID(), orderLine.getC_Tax_ID(), "Un-expected tax id");
			
			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(order, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			order.load(getTrxName());		
			assertEquals(DocAction.STATUS_Completed, order.getDocStatus());
			assertEquals(expectedTotal, order.getGrandTotal().setScale(2, RoundingMode.HALF_EVEN), "Un-expected order grand total");
			
			MInOut receipt = new MInOut(order, DictionaryIDs.C_DocType.MM_RECEIPT.id, order.getDateOrdered()); // MM Receipt
			receipt.saveEx();
			
			MWarehouse wh = MWarehouse.get(Env.getCtx(), receipt.getM_Warehouse_ID());
			int M_Locator_ID = wh.getDefaultLocator().getM_Locator_ID();
			
			MInOutLine receiptLine = new MInOutLine(receipt);
			receiptLine.setOrderLine(orderLine, M_Locator_ID, new BigDecimal("1"));
			receiptLine.setLine(10);
			receiptLine.setQty(new BigDecimal("1"));
			receiptLine.saveEx();
			
			info = MWorkflow.runDocumentActionWorkflow(receipt, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			receipt.load(getTrxName());		
			assertEquals(DocAction.STATUS_Completed, receipt.getDocStatus());
			MInvoice invoice = new MInvoice(order, MDocType.getOfDocBaseType(Env.getCtx(), MDocType.DOCBASETYPE_APInvoice)[0].getC_DocType_ID(), order.getDateAcct());
			invoice.setDocStatus(DocAction.STATUS_Drafted);
			invoice.setDocAction(DocAction.ACTION_Complete);
			invoice.saveEx();
			
			MInvoiceLine invoiceLine = new MInvoiceLine(invoice);
			invoiceLine.setShipLine(receiptLine);
			invoiceLine.setLine(10);
			invoiceLine.setProduct(product);
			invoiceLine.setQty(new BigDecimal("1"));
			invoiceLine.saveEx();
			
			info = MWorkflow.runDocumentActionWorkflow(invoice, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			invoice.load(getTrxName());		
			assertEquals(DocAction.STATUS_Completed, invoice.getDocStatus());
			
			//ensure match po have been posted
			MMatchPO[] matchPOs = MMatchPO.getOrderLine(Env.getCtx(), orderLine.get_ID(), getTrxName());
			assertNotNull(matchPOs, "Can't retrieve match po for order line");
			assertEquals(1, matchPOs.length, "Un-expected number of match po record for order line");
			if (!matchPOs[0].isPosted())
				DocumentEngine.postImmediate(Env.getCtx(), getAD_Client_ID(), MMatchPO.Table_ID, matchPOs[0].get_ID(), true, getTrxName());
			ProductCost productCost = new ProductCost(Env.getCtx(), product.get_ID(), 0, getTrxName());
			productCost.setQty(new BigDecimal("1"));
			MAcctSchema schema = MClientInfo.get().getMAcctSchema1();
			BigDecimal averageCost = productCost.getProductCosts(schema, getAD_Org_ID(), MCost.COSTINGMETHOD_AveragePO, 0, true);	
			if (averageCost == null)
				averageCost = BigDecimal.ZERO;
			averageCost = averageCost.setScale(2, RoundingMode.HALF_EVEN);
			assertEquals(expectedCost, averageCost, "Un-expected average cost");
			
			MAccount acctAsset = productCost.getAccount(ProductCost.ACCTTYPE_P_Asset, schema);
			Query query = MFactAcct.createRecordIdQuery(MInOut.Table_ID, receipt.get_ID(), schema.getC_AcctSchema_ID(), getTrxName());
			List<MFactAcct> factAccts = query.list();
			BigDecimal totalDebit = new BigDecimal("0.00");
			for(MFactAcct fa : factAccts) {
				if (fa.getAccount_ID() == acctAsset.getAccount_ID()) {
					totalDebit = totalDebit.add(fa.getAmtAcctDr());
				}
			}
			assertEquals(expectedCost, totalDebit.setScale(2, RoundingMode.HALF_EVEN), "Un-expected product asset account posted amount");
		} finally {
			rollback();
			if (tax != null && tax.get_ID() > 0)
				tax.deleteEx(true);
			if (category != null && category.get_ID() > 0)
				category.deleteEx(true);			
		}
	}

	private void mockProductGet(MockedStatic<MProduct> productMock, MProduct product) {
		productMock.when(() -> MProduct.getCopy(any(Properties.class), eq(product.get_ID()), any())).thenReturn(product);
		productMock.when(() -> MProduct.get(any(Properties.class), eq(product.get_ID()), any())).thenReturn(product);
		productMock.when(() -> MProduct.get(any(Properties.class), eq(product.get_ID()))).thenReturn(product);
	}
}

/******************************************************************************
 * Copyright (C) 2016 Logilite Technologies LLP								  *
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
package org.idempiere.test.costing;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.compiere.model.CalloutProduct;
import org.compiere.model.GridTab;
import org.compiere.model.MAccount;
import org.compiere.model.MAcctSchema;
import org.compiere.model.MBPartner;
import org.compiere.model.MClient;
import org.compiere.model.MCost;
import org.compiere.model.MCostDetail;
import org.compiere.model.MExpenseType;
import org.compiere.model.MFactAcct;
import org.compiere.model.MInOut;
import org.compiere.model.MInOutConfirm;
import org.compiere.model.MInOutLine;
import org.compiere.model.MInventory;
import org.compiere.model.MInventoryLine;
import org.compiere.model.MInvoice;
import org.compiere.model.MInvoiceLine;
import org.compiere.model.MMatchInv;
import org.compiere.model.MMovement;
import org.compiere.model.MMovementLine;
import org.compiere.model.MOrder;
import org.compiere.model.MOrderLine;
import org.compiere.model.MPriceList;
import org.compiere.model.MProduct;
import org.compiere.model.MProductPrice;
import org.compiere.model.MProduction;
import org.compiere.model.MProductionLine;
import org.compiere.model.MRMA;
import org.compiere.model.MRMALine;
import org.compiere.model.MStorageOnHand;
import org.compiere.model.MStorageReservation;
import org.compiere.model.MTransaction;
import org.compiere.model.PO;
import org.compiere.model.ProductCost;
import org.compiere.model.Query;
import org.compiere.model.X_I_Product;
import org.compiere.process.DocAction;
import org.compiere.process.DocumentEngine;
import org.compiere.process.ProcessInfo;
import org.compiere.util.CLogger;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.ValueNamePair;
import org.compiere.wf.MWorkflow;
import org.eevolution.model.MPPProductBOM;
import org.eevolution.model.MPPProductBOMLine;
import org.idempiere.acct.doc.Doc;
import org.idempiere.acct.doc.DocManager;
import org.idempiere.acct.doc.Fact;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.idempiere.test.DictionaryIDs.C_DocType;
import org.idempiere.test.DictionaryIDs.M_Locator;
import org.idempiere.test.DictionaryIDs.M_Warehouse;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * IDEMPIERE-5836 tracks physical quantities for stocked expense products.
 * <ul>
 * <li>Control cases compare normal stock and Average PO costing with Stocked cleared on an expense.</li>
 * <li>Product setup covers stock eligibility and the product type callout.</li>
 * <li>Purchasing and sales cover receipts, shipments, both returns, invoice matching and PO commitments.</li>
 * <li>Warehouse operations cover counts, internal use, transfers, reversals and mixed inventory.</li>
 * <li>Validation covers stock and material policy changes, BOM components and production lines.</li>
 * </ul>
 * For inventory documents and invoice matches, {@code assertUnvalued} checks that posting succeeds
 * without actual accounting entries for the stocked expense or changes to its cost balances.
 * Stock checks cover warehouse balances and signed material transactions for each document line.
 * The vendor invoice check covers the expense debit and payable credit. Payments and the rendered
 * product window are outside this suite.
 * 
 * @author Logilite Technologies
 */
public class StockedExpenseProductTest extends AbstractTestCase
{
	/**
	 * Create a product of the requested type and stock setting.
	 * @param type product type
	 * @param stocked whether the product is stocked
	 * @return the saved product
	 */
	private MProduct product(String type, boolean stocked)
	{
		MProduct product = new MProduct(Env.getCtx(), 0, getTrxName());
		product.setValue("Expense-" + UUID.randomUUID());
		product.setName(product.getValue());
		product.setProductType(type);
		product.setIsStocked(stocked);
		product.setC_UOM_ID(DictionaryIDs.C_UOM.EACH.id);
		product.setM_Product_Category_ID(DictionaryIDs.M_Product_Category.STANDARD.id);
		product.setC_TaxCategory_ID(DictionaryIDs.C_TaxCategory.STANDARD.id);
		product.saveEx();
		product.load(getTrxName());
		// Populate the product cache from this transaction for accounting lookups.
		assertNotNull(MProduct.get(Env.getCtx(), product.get_ID(), getTrxName()));
		return product;
	}

	/**
	 * Save stocked and non-stocked expenses, an item and a service. Only the service must clear a
	 * requested stocked flag. Allow unstocking an expense with no inventory.
	 */
	@Test
	public void testStockEligibility()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, true);
		assertTrue(expense.isExpenseTypeStockedProduct());
		assertTrue(expense.get_ValueAsBoolean(MProduct.COLUMNNAME_IsStocked));
		assertFalse(product(MProduct.PRODUCTTYPE_ExpenseType, false).isStocked());
		assertTrue(product(MProduct.PRODUCTTYPE_Item, true).isStocked());
		assertFalse(product(MProduct.PRODUCTTYPE_Service, true).get_ValueAsBoolean(MProduct.COLUMNNAME_IsStocked));
		expense.setIsStocked(false);
		expense.saveEx();
		expense.load(getTrxName());
		assertFalse(expense.isStocked());
	}

	/**
	 * Select Item and then Expense Type on a mocked product tab. Only Expense Type should reset
	 * Stocked to No.
	 */
	@Test
	public void testExpenseCallout()
	{
		GridTab tab = Mockito.mock(GridTab.class);
		CalloutProduct callout = new CalloutProduct();
		callout.productType(Env.getCtx(), 0, tab, null, MProduct.PRODUCTTYPE_Item);
		Mockito.verifyNoInteractions(tab);
		callout.productType(Env.getCtx(), 0, tab, null, MProduct.PRODUCTTYPE_ExpenseType);
		Mockito.verify(tab).setValue(MProduct.COLUMNNAME_IsStocked, "N");
	}

	/**
	 * Complete a document and any required receipt or shipment confirmation.
	 * @param doc document to complete or post
	 */
	private void complete(PO doc)
	{
		ProcessInfo info = MWorkflow.runDocumentActionWorkflow(doc, DocAction.ACTION_Complete);
		assertFalse(info.isError(), info.getSummary());
		doc.load(getTrxName());
		if (doc instanceof MInOut inOut && DocAction.STATUS_InProgress.equals(inOut.getDocStatus()))
		{
			for (MInOutConfirm confirmation : inOut.getConfirmations(true))
				complete(confirmation);
			info = MWorkflow.runDocumentActionWorkflow(inOut, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			inOut.load(getTrxName());
		}
		assertEquals(DocAction.STATUS_Completed, doc.get_ValueAsString("DocStatus"), doc.get_TableName());
	}

	/**
	 * Post a completed document and check that posting succeeds.
	 * @param doc document to complete or post
	 */
	private void post(PO doc)
	{
		if (!doc.get_ValueAsBoolean("Posted"))
		{
			String error = DocumentEngine.postImmediate(Env.getCtx(), getAD_Client_ID(),
					doc.get_Table_ID(), doc.get_ID(), false, getTrxName());
			assertNull(error, error);
			doc.load(getTrxName());
		}
		assertTrue(doc.get_ValueAsBoolean("Posted"), doc.get_TableName());
	}

	/**
	 * Check that posting creates no product accounting or nonzero cost balances.
	 * @param doc document to complete or post
	 * @param product product being tested
	 */
	private void assertUnvalued(PO doc, MProduct product)
	{
		post(doc);
		assertEquals(0, new Query(Env.getCtx(), MFactAcct.Table_Name,
				"AD_Table_ID=? AND Record_ID=? AND M_Product_ID=? AND PostingType=?", getTrxName())
				.setParameters(doc.get_Table_ID(), doc.get_ID(), product.get_ID(), MFactAcct.POSTINGTYPE_Actual).count(), "Unexpected product posting");
		assertEquals(0, new Query(Env.getCtx(), MCostDetail.Table_Name, "M_Product_ID=?", getTrxName())
				.setParameters(product.get_ID()).count(), "Unexpected cost detail");
		// Product creation can initialize zero-valued cost rows.
		List<MCost> costs = new Query(Env.getCtx(), MCost.Table_Name, "M_Product_ID=?", getTrxName())
				.setParameters(product.get_ID()).list();
		for (MCost cost : costs)
		{
			assertEquals(0, cost.getCurrentCostPrice().signum(), "Unexpected cost price");
			assertEquals(0, cost.getCurrentQty().signum(), "Unexpected costing quantity");
			assertEquals(0, cost.getCumulatedAmt().signum(), "Unexpected cumulative cost");
			assertEquals(0, cost.getCumulatedQty().signum(), "Unexpected cumulative quantity");
		}
	}

	/**
	 * Check the signed material transaction for a document line and locator.
	 * @param line document line being checked
	 * @param locator expected locator ID
	 * @param expected expected quantity
	 */
	private void assertMovement(PO line, int locator, int expected)
	{
		MTransaction movement = new Query(Env.getCtx(), MTransaction.Table_Name,
				line.get_TableName() + "_ID=? AND M_Locator_ID=? AND M_Product_ID=?", getTrxName())
				.setParameters(line.get_ID(), locator, line.get_ValueAsInt("M_Product_ID")).firstOnly();
		assertNotNull(movement, "Missing material transaction for " + line);
		assertEquals(0, BigDecimal.valueOf(expected).compareTo(movement.getMovementQty()),
				"Unexpected movement " + movement.getMovementQty());
	}

	/**
	 * Check the product quantity on hand in the warehouse.
	 * @param product product being tested
	 * @param warehouse warehouse ID
	 * @param expected expected quantity
	 */
	private void assertStock(MProduct product, int warehouse, int expected)
	{
		BigDecimal qty = MStorageOnHand.getQtyOnHandWithASIZero(product.get_ID(), warehouse, getTrxName());
		assertEquals(0, BigDecimal.valueOf(expected).compareTo(qty), "Actual stock " + qty);
	}

	/**
	 * Create and complete a physical count or internal use inventory document.
	 * @param product product being tested
	 * @param book book quantity before the count
	 * @param count counted quantity after the inventory
	 * @param internal true for internal use, false for a physical count
	 * @return the completed inventory document
	 */
	private MInventory inventory(MProduct product, int book, int count, boolean internal)
	{
		MInventory inventory = new MInventory(Env.getCtx(), 0, getTrxName());
		inventory.setC_DocType_ID(internal ? C_DocType.INTERNAL_USE_INVENTORY.id : C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		inventory.setMovementDate(getLoginDate());
		inventory.saveEx();
		MInventoryLine line = new MInventoryLine(Env.getCtx(), 0, getTrxName());
		line.setM_Inventory_ID(inventory.get_ID());
		line.setM_Product_ID(product.get_ID());
		line.setM_Locator_ID(M_Locator.HQ.id);
		if (internal)
		{
			line.setQtyInternalUse(BigDecimal.valueOf(book - count));
			line.setC_Charge_ID(DictionaryIDs.C_Charge.COMMISSIONS.id);
		}
		else
		{
			line.setQtyBook(BigDecimal.valueOf(book));
			line.setQtyCount(BigDecimal.valueOf(count));
		}
		line.saveEx();
		complete(inventory);
		assertUnvalued(inventory, product);
		assertMovement(line, M_Locator.HQ.id, count - book);
		assertStock(product, M_Warehouse.HQ.id, count);
		return inventory;
	}

	/**
	 * Count 10 units, correct the count to 8, then consume 3 internally. Verify 5 remain at HQ.
	 */
	@Test
	public void testPhysicalInventoryAndInternalUse()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, true);
		inventory(expense, 0, 10, false);
		inventory(expense, 10, 8, false);
		inventory(expense, 8, 5, true);
		// Product Info reads the database functions rather than the Java storage balance.
		assertEquals(5, DB.getSQLValueEx(getTrxName(), "SELECT BOMQtyOnHand(?,?,NULL) FROM dual",
				expense.get_ID(), M_Warehouse.HQ.id));
		assertEquals(5, DB.getSQLValueEx(getTrxName(), "SELECT BOMQtyAvailable(?,?,NULL) FROM dual",
				expense.get_ID(), M_Warehouse.HQ.id));
	}

	/**
	 * Move 1 of 10 units from HQ to Store Central. Verify 9 at HQ and 1 at the destination.
	 */
	@Test
	public void testMovement()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, true);
		inventory(expense, 0, 10, false);
		MMovement movement = new MMovement(Env.getCtx(), 0, getTrxName());
		movement.setM_Warehouse_ID(M_Warehouse.HQ.id);
		movement.setM_WarehouseTo_ID(M_Warehouse.STORE_CENTRAL.id);
		movement.saveEx();
		MMovementLine line = new MMovementLine(movement);
		line.setM_Product_ID(expense.get_ID());
		line.setM_Locator_ID(M_Locator.HQ.id);
		line.setM_LocatorTo_ID(M_Locator.STORE.id);
		line.setMovementQty(BigDecimal.ONE);
		line.saveEx();
		complete(movement);
		assertUnvalued(movement, expense);
		assertMovement(line, M_Locator.HQ.id, -1);
		assertMovement(line, M_Locator.STORE.id, 1);
		assertStock(expense, M_Warehouse.HQ.id, 9);
		assertStock(expense, M_Warehouse.STORE_CENTRAL.id, 1);
	}

	/**
	 * Create an order and complete its receipt or shipment for ten units.
	 * @param product product being tested
	 * @param sales true for a sales transaction or customer return, false for a purchase or vendor return
	 * @return the completed receipt or shipment line
	 */
	private MInOutLine transact(MProduct product, boolean sales)
	{
		int listId = sales ? DictionaryIDs.M_PriceList.STANDARD.id : DictionaryIDs.M_PriceList.PURCHASE.id;
		MProductPrice price = new MProductPrice(Env.getCtx(), 0, getTrxName());
		price.setM_PriceList_Version_ID(MPriceList.get(listId).getPriceListVersion(getLoginDate()).get_ID());
		price.setM_Product_ID(product.get_ID());
		price.setPriceList(BigDecimal.valueOf(2));
		price.setPriceStd(BigDecimal.valueOf(2));
		price.saveEx();
		MOrder order = new MOrder(Env.getCtx(), 0, getTrxName());
		order.setIsSOTrx(sales);
		order.setC_DocTypeTarget_ID(sales ? C_DocType.STANDARD_ORDER.id : C_DocType.PURCHASE_ORDER.id);
		order.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.PATIO.id));
		order.setSalesRep_ID(getAD_User_ID());
		order.setDateOrdered(getLoginDate());
		order.setDatePromised(getLoginDate());
		order.saveEx();
		MOrderLine orderLine = new MOrderLine(order);
		orderLine.setProduct(product);
		orderLine.setQty(BigDecimal.TEN);
		orderLine.setPrice(BigDecimal.valueOf(2));
		orderLine.saveEx();
		complete(order);
		if (product.isExpenseTypeStockedProduct())
		{
			String sql = sales ? "SELECT BOMQtyReserved(?,?,NULL) FROM dual"
					: "SELECT BOMQtyOrdered(?,?,NULL) FROM dual";
			assertEquals(10, DB.getSQLValueEx(getTrxName(), sql, product.get_ID(), orderLine.getM_Warehouse_ID()));
		}
		BigDecimal reserved = MStorageReservation.getQty(product.get_ID(), orderLine.getM_Warehouse_ID(), 0, sales, getTrxName());
		assertEquals(0, (product.isStocked() ? BigDecimal.TEN : BigDecimal.ZERO).compareTo(reserved),
				"Unexpected ordered or reserved quantity " + reserved);
		MInOut doc = new MInOut(order, sales ? C_DocType.MM_SHIPMENT.id : C_DocType.MM_RECEIPT.id, getLoginDate());
		doc.saveEx();
		MInOutLine line = new MInOutLine(doc);
		line.setOrderLine(orderLine, M_Locator.HQ.id, BigDecimal.TEN);
		line.setQty(BigDecimal.TEN);
		line.saveEx();
		complete(doc);
		assertEquals(0, MStorageReservation.getQty(product.get_ID(), orderLine.getM_Warehouse_ID(), 0, sales, getTrxName())
				.signum(), "Ordered or reserved quantity remains after fulfillment");
		if (product.isStocked())
			assertMovement(line, M_Locator.HQ.id, sales ? -10 : 10);
		if (product.isExpenseTypeStockedProduct())
			assertUnvalued(doc, product);
		else
			post(doc);
		return line;
	}

	/**
	 * Check the product average purchase cost and costing quantity.
	 * @param product product being tested
	 * @param quantity expected costing quantity
	 */
	private void assertAveragePOCost(MProduct product, int quantity)
	{
		MAcctSchema schema = MClient.get(Env.getCtx()).getAcctSchema();
		// Non-stocked expenses use the material cost element in GardenWorld, even under Average PO.
		MCost cost = product.isStocked()
				? product.getCostingRecord(schema, getAD_Org_ID(), 0, MAcctSchema.COSTINGMETHOD_AveragePO)
				: MCost.get(product, 0, schema, 0, DictionaryIDs.M_CostElement.MATERIAL.id, getTrxName());
		assertNotNull(cost, "Missing costing record");
		assertFalse(cost.is_new(), "Expected a persisted cost record");
		assertEquals(0, BigDecimal.valueOf(2).compareTo(cost.getCurrentCostPrice()),
				"Expected unit cost 2, got " + cost.getCurrentCostPrice());
		assertEquals(0, BigDecimal.valueOf(quantity).compareTo(cost.getCurrentQty()),
				"Unexpected costing quantity " + cost.getCurrentQty());
	}

	/**
	 * Check that a document line has cost detail and accounting entries.
	 * @param line document line being checked
	 */
	private void assertValuedLine(MInOutLine line)
	{
		// Average PO receipts use the purchase order line. Shipments use the shipment line.
		boolean sales = line.getParent().isSOTrx();
		String source = sales ? MCostDetail.COLUMNNAME_M_InOutLine_ID : MCostDetail.COLUMNNAME_C_OrderLine_ID;
		int sourceId = sales ? line.get_ID() : line.getC_OrderLine_ID();
		assertAll(
				() -> assertTrue(new Query(Env.getCtx(), MCostDetail.Table_Name,
						source + "=? AND M_Product_ID=? AND Qty<>0 AND Amt<>0", getTrxName())
						.setParameters(sourceId, line.getM_Product_ID()).match(), "Missing cost detail for " + source),
				() -> assertTrue(new Query(Env.getCtx(), MFactAcct.Table_Name,
						"AD_Table_ID=? AND Record_ID=? AND M_Product_ID=? AND PostingType=? AND (AmtAcctDr<>0 OR AmtAcctCr<>0)",
						getTrxName()).setParameters(MInOut.Table_ID, line.getM_InOut_ID(),
								line.getM_Product_ID(), MFactAcct.POSTINGTYPE_Actual).match(), "Missing actual product posting"));
	}

	/**
	 * Receive and ship ten regular items at unit cost two. Check both signed transactions,
	 * stock balances, cost details, actual journal entries and the Average PO cost balance.
	 */
	@Test
	public void testRegularItemReceiptAndShipment()
	{
		MProduct item = product(MProduct.PRODUCTTYPE_Item, true);
		MInOutLine receipt = transact(item, false);
		assertStock(item, M_Warehouse.HQ.id, 10);
		assertValuedLine(receipt);
		assertAveragePOCost(item, 10);
		MInOutLine shipment = transact(item, true);
		assertStock(item, M_Warehouse.HQ.id, 0);
		assertValuedLine(shipment);
		assertAveragePOCost(item, 0);
	}

	/**
	 * Leave Stocked unchecked on an expense. Receipt and shipment must create no physical
	 * transactions or storage rows, even when both documents are completed and posted.
	 */
	@Test
	public void testUncheckedExpenseHasNoPhysicalStock()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, false);
		assertFalse(expense.get_ValueAsBoolean(MProduct.COLUMNNAME_IsStocked));
		for (boolean sales : new boolean[] {false, true})
		{
			transact(expense, sales);
			assertEquals(0, new Query(Env.getCtx(), MTransaction.Table_Name, "M_Product_ID=?", getTrxName())
					.setParameters(expense.get_ID()).count(), "Unexpected material transaction");
			assertEquals(0, new Query(Env.getCtx(), MStorageOnHand.Table_Name, "M_Product_ID=?", getTrxName())
					.setParameters(expense.get_ID()).count(), "Unexpected storage row");
		}
	}

	/**
	 * An unchecked expense must retain the existing GardenWorld Average PO receipt costing
	 * and expense posting. This is independent of the physical stock checks.
	 */
	@Test
	public void testUncheckedExpensePreservesReceiptCosting()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, false);
		MInOutLine receipt = transact(expense, false);
		assertAll(() -> assertAveragePOCost(expense, 10), () -> assertValuedLine(receipt));
	}

	/**
	 * Create and complete a vendor or customer return for one unit.
	 * @param product product being tested
	 * @param original original receipt or shipment line
	 * @param sales true for a sales transaction or customer return, false for a purchase or vendor return
	 */
	private void returnGoods(MProduct product, MInOutLine original, boolean sales)
	{
		MRMA rma = new MRMA(Env.getCtx(), 0, getTrxName());
		rma.setName(product.getName());
		rma.setC_DocType_ID(sales ? C_DocType.CUSTOMER_RETURN_MATERIAL.id : C_DocType.VENDOR_RETURN_MATERIAL.id);
		rma.setM_RMAType_ID(DictionaryIDs.M_RMAType.DAMAGE_ON_ARRIVAL.id);
		rma.setM_InOut_ID(original.getM_InOut_ID());
		rma.setIsSOTrx(sales);
		rma.setSalesRep_ID(getAD_User_ID());
		rma.saveEx();
		MRMALine rmaLine = new MRMALine(Env.getCtx(), 0, getTrxName());
		rmaLine.setM_RMA_ID(rma.get_ID());
		rmaLine.setM_InOutLine_ID(original.get_ID());
		rmaLine.setQty(BigDecimal.ONE);
		rmaLine.saveEx();
		complete(rma);

		MInOut doc = new MInOut(Env.getCtx(), 0, getTrxName());
		doc.setM_RMA_ID(rma.get_ID());
		doc.setIsSOTrx(sales);
		doc.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.PATIO.id));
		doc.setC_DocType_ID(sales ? C_DocType.MM_CUSTOMER_RETURN.id : C_DocType.MM_VENDOR_RETURN.id);
		doc.setMovementType(sales ? MInOut.MOVEMENTTYPE_CustomerReturns : MInOut.MOVEMENTTYPE_VendorReturns);
		doc.setM_Warehouse_ID(M_Warehouse.HQ.id);
		doc.saveEx();
		MInOutLine line = new MInOutLine(doc);
		line.setM_RMALine_ID(rmaLine.get_ID());
		line.setProduct(product);
		line.setM_Locator_ID(M_Locator.HQ.id);
		line.setQty(BigDecimal.ONE);
		line.saveEx();
		complete(doc);
		assertUnvalued(doc, product);
		assertMovement(line, M_Locator.HQ.id, sales ? 1 : -1);
	}

	/**
	 * Receive 10 units against a purchase order and return 1 to the vendor. Verify HQ stock falls to
	 * 9.
	 */
	@Test
	public void testReceiptAndVendorReturn()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, true);
		MInOutLine receipt = transact(expense, false);
		assertStock(expense, M_Warehouse.HQ.id, 10);
		returnGoods(expense, receipt, false);
		assertStock(expense, M_Warehouse.HQ.id, 9);
	}

	/**
	 * Ship all 10 units against a sales order and accept 1 customer return. Verify stock goes from 10
	 * to 0 to 1.
	 */
	@Test
	public void testShipmentAndCustomerReturn()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, true);
		inventory(expense, 0, 10, false);
		MInOutLine shipment = transact(expense, true);
		assertStock(expense, M_Warehouse.HQ.id, 0);
		returnGoods(expense, shipment, true);
		assertStock(expense, M_Warehouse.HQ.id, 1);
	}

	/**
	 * Create and post a purchase receipt and invoice, then check invoice matching.
	 * @param expense stocked expense product
	 * @return the invoice match created for the receipt
	 */
	private MMatchInv matchInvoice(MProduct expense)
	{
		MInOutLine receipt = transact(expense, false);
		MInvoice invoice = new MInvoice(receipt.getParent(), getLoginDate());
		invoice.saveEx();
		MInvoiceLine line = new MInvoiceLine(invoice);
		line.setShipLine(receipt);
		line.setQty(BigDecimal.TEN);
		line.saveEx();
		complete(invoice);
		post(invoice);
		MAcctSchema schema = MClient.get(Env.getCtx()).getAcctSchema();
		ProductCost cost = new ProductCost(Env.getCtx(), expense.get_ID(), 0, getTrxName());
		MAccount expenseAccount = cost.getAccount(ProductCost.ACCTTYPE_P_Expense, schema);
		MAccount payable = new MAccount(Env.getCtx(), schema.getAcctSchemaDefault().getV_Liability_Acct(), getTrxName());
		List<MFactAcct> entries = MFactAcct.createRecordIdQuery(MInvoice.Table_ID, invoice.get_ID(),
				schema.get_ID(), getTrxName()).list();
		BigDecimal debit = entries.stream().filter(e -> e.getAccount_ID() == expenseAccount.getAccount_ID())
				.map(MFactAcct::getAmtSourceDr).reduce(BigDecimal.ZERO, BigDecimal::add);
		BigDecimal credit = entries.stream().filter(e -> e.getAccount_ID() == payable.getAccount_ID())
				.map(MFactAcct::getAmtSourceCr).reduce(BigDecimal.ZERO, BigDecimal::add);
		assertEquals(0, BigDecimal.valueOf(20).compareTo(debit), "Expected expense debit for ten units at two each");
		assertEquals(0, invoice.getGrandTotal().compareTo(credit), "Incorrect vendor payable");
		MMatchInv[] matches = MMatchInv.getInOut(Env.getCtx(), receipt.getM_InOut_ID(), getTrxName());
		assertEquals(1, matches.length);
		assertEquals(line.get_ID(), matches[0].getC_InvoiceLine_ID());
		assertUnvalued(matches[0], expense);
		assertStock(expense, M_Warehouse.HQ.id, 10);
		return matches[0];
	}

	/**
	 * Post a vendor invoice against a receipt. Verify one match for the invoice line, 10 matched units
	 * and 10 still on hand. Verify the expense debit and vendor payable credit.
	 */
	@Test
	public void testMatchInvoice()
	{
		MMatchInv match = matchInvoice(product(MProduct.PRODUCTTYPE_ExpenseType, true));
		assertEquals(0, BigDecimal.TEN.compareTo(match.getQty()));
	}

	/**
	 * Repost the match with accrual accounting and PO commitments enabled. Check the single commitment
	 * posting type and absence of cost details. This test does not assert release amounts.
	 */
	@Test
	public void testMatchInvoiceSelectsOnlyCommitmentPosting()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, true);
		MMatchInv match = matchInvoice(expense);
		// Repost with a private schema copy so other tests keep the original settings.
		MAcctSchema schema = new MAcctSchema(Env.getCtx(), MClient.get(Env.getCtx()).getAcctSchema(), getTrxName());
		schema.setIsAccrual(true);
		schema.setCommitmentType(MAcctSchema.COMMITMENTTYPE_POCommitmentOnly);
		Doc doc = DocManager.getDocument(schema, MMatchInv.Table_ID, match.get_ID(), getTrxName());
		assertNotNull(doc);
		assertNull(doc.post(false, true));
		// Doc_Order reads commitment amounts outside this rollback-only transaction.
		// Verify the posting type here, independently of the uncommitted order lines.
		assertEquals(1, doc.getFacts().size());
		assertTrue(doc.getFacts().get(0).isPostingType(Fact.POST_Commitment));
		assertEquals(0, new Query(Env.getCtx(), MCostDetail.Table_Name, "M_Product_ID=?", getTrxName())
				.setParameters(expense.get_ID()).count());
	}

	/**
	 * With 10 units on hand, reject clearing Stocked and verify the saved flag remains enabled.
	 */
	@Test
	public void testCannotUnstockWithInventory()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, true);
		inventory(expense, 0, 10, false);
		expense.setIsStocked(false);
		assertFalse(expense.save());
		expense.load(getTrxName());
		assertTrue(expense.isStocked());
	}

	/**
	 * Reject changing a stocked expense to Item while 10 units remain. Verify the type and quantity
	 * are unchanged.
	 */
	@Test
	public void testCannotChangeStockedExpenseTypeWithInventory()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, true);
		inventory(expense, 0, 10, false);
		expense.setProductType(MProduct.PRODUCTTYPE_Item);
		assertFalse(expense.save());
		expense.load(getTrxName());
		assertTrue(expense.isExpenseTypeStockedProduct());
		assertStock(expense, M_Warehouse.HQ.id, 10);
	}

	/**
	 * Reject toggling the date material policy with 10 units on hand and verify the original setting
	 * survives reload.
	 */
	@Test
	public void testMaterialPolicyGuardWithInventory()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, true);
		inventory(expense, 0, 10, false);
		boolean original = expense.isUseDateMaterialPolicy();
		expense.setIsUseDateMaterialPolicy(!original);
		assertFalse(expense.save());
		expense.load(getTrxName());
		assertEquals(original, expense.isUseDateMaterialPolicy());
	}

	/**
	 * Reverse a physical inventory increase of 10 units. Verify the reversal posts and stock returns
	 * to zero.
	 */
	@Test
	public void testInventoryReversal()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, true);
		MInventory original = inventory(expense, 0, 10, false);
		ProcessInfo info = MWorkflow.runDocumentActionWorkflow(original, DocAction.ACTION_Reverse_Correct);
		assertFalse(info.isError(), info.getSummary());
		original.load(getTrxName());
		assertEquals(DocAction.STATUS_Reversed, original.getDocStatus());
		assertTrue(original.getReversal_ID() > 0);
		MInventory reversal = new MInventory(Env.getCtx(), original.getReversal_ID(), getTrxName());
		assertUnvalued(reversal, expense);
		assertMovement(reversal.getLines(false)[0], M_Locator.HQ.id, -10);
		assertStock(expense, M_Warehouse.HQ.id, 0);
	}

	/**
	 * Count one expense unit and one additional Oak item on the same document. Verify only the regular
	 * item generates actual product postings.
	 */
	@Test
	public void testMixedInventoryStillPostsItem()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, true);
		int itemId = DictionaryIDs.M_Product.OAK.id;
		BigDecimal book = MStorageOnHand.getQtyOnHandWithASIZero(itemId, M_Warehouse.HQ.id, getTrxName());
		MInventory doc = new MInventory(Env.getCtx(), 0, getTrxName());
		doc.setC_DocType_ID(C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		doc.setMovementDate(getLoginDate());
		doc.saveEx();
		new MInventoryLine(doc, M_Locator.HQ.id, expense.get_ID(), 0, BigDecimal.ZERO, BigDecimal.ONE).saveEx();
		new MInventoryLine(doc, M_Locator.HQ.id, itemId, 0, book, book.add(BigDecimal.ONE)).saveEx();
		complete(doc);
		assertUnvalued(doc, expense);
		assertStock(expense, M_Warehouse.HQ.id, 1);
		assertTrue(new Query(Env.getCtx(), MFactAcct.Table_Name,
				"AD_Table_ID=? AND Record_ID=? AND M_Product_ID=? AND PostingType=?", getTrxName())
				.setParameters(doc.get_Table_ID(), doc.get_ID(), itemId, MFactAcct.POSTINGTYPE_Actual).match(),
				"The regular item must still be posted");
	}

	/** Automatic expense creation defaults to non-stocked, with explicit opt-in supported. */
	@Test
	public void testExpenseTypeDefault()
	{
		X_I_Product imported = new X_I_Product(Env.getCtx(), 0, getTrxName());
		imported.setProductType(MProduct.PRODUCTTYPE_ExpenseType);
		assertFalse(new MProduct(imported).isStocked());
		MExpenseType type = new MExpenseType(Env.getCtx(), 0, getTrxName());
		type.setValue("Expense-" + UUID.randomUUID());
		type.setName(type.getValue());
		MProduct expense = new MProduct(type);
		assertFalse(expense.isStocked());
		expense.setIsStocked(true);
		assertTrue(expense.isStocked());
	}

	/**
	 * Check that saving a stocked expense line fails with the expected message.
	 * @param line document line being checked
	 */
	private void assertStockedExpenseRejected(PO line)
	{
		CLogger.retrieveError();
		assertFalse(line.save());
		ValueNamePair error = CLogger.retrieveError();
		assertNotNull(error);
		assertEquals("BOMExpenseTypeComponentNotAllowed", error.getValue());
	}

	/** Reject a stocked expense when saving a BOM component. */
	@Test
	public void testStockedExpenseBOMComponentRejected()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, true);
		MProduct parent = product(MProduct.PRODUCTTYPE_Item, true);
		parent.setIsBOM(true);
		parent.saveEx();
		MPPProductBOM bom = new MPPProductBOM(Env.getCtx(), 0, getTrxName());
		bom.setM_Product_ID(parent.get_ID());
		bom.setBOMType(MPPProductBOM.BOMTYPE_CurrentActive);
		bom.setBOMUse(MPPProductBOM.BOMUSE_Master);
		bom.setName(parent.getName());
		bom.saveEx();
		MPPProductBOMLine line = new MPPProductBOMLine(bom);
		line.setM_Product_ID(expense.get_ID());
		line.setQtyBOM(BigDecimal.ONE);
		assertStockedExpenseRejected(line);
	}

	/** Reject a stocked expense when saving a draft production line. */
	@Test
	public void testStockedExpenseProductionLineRejected()
	{
		MProduct expense = product(MProduct.PRODUCTTYPE_ExpenseType, true);
		MProduct parent = product(MProduct.PRODUCTTYPE_Item, true);
		MProduction production = new MProduction(Env.getCtx(), 0, getTrxName());
		production.setM_Product_ID(parent.get_ID());
		production.setM_Locator_ID(M_Locator.HQ.id);
		production.setIsUseProductionPlan(false);
		production.setMovementDate(getLoginDate());
		production.setProductionQty(BigDecimal.ONE);
		production.saveEx();
		MProductionLine line = new MProductionLine(Env.getCtx(), 0, getTrxName());
		line.setM_Production_ID(production.get_ID());
		line.setM_Locator_ID(M_Locator.HQ.id);
		line.setM_Product_ID(expense.get_ID());
		line.setMovementQty(BigDecimal.ONE.negate());
		assertStockedExpenseRejected(line);
	}
}

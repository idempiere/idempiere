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
 **********************************************************************/
package org.idempiere.test.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

import org.compiere.model.MAttributeSetInstance;
import org.compiere.model.MInventory;
import org.compiere.model.MInventoryLine;
import org.compiere.model.MInventoryLineMA;
import org.compiere.model.MProduct;
import org.compiere.model.MStorageOnHand;
import org.compiere.model.MUOMConversion;
import org.compiere.process.DocAction;
import org.compiere.util.Env;
import org.compiere.wf.MWorkflow;
import org.compiere.process.ProcessInfo;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * Tests for MInventoryLine C_UOM_ID and QtyEntered support.
 *
 * Scenarios covered:
 * 1. Physical Inventory - product UOM (no conversion): QtyEntered → QtyCount
 * 2. Physical Inventory - alternate UOM (SIX_PACK): QtyEntered → QtyCount converted
 * 3. Internal Use Inventory - product UOM: QtyEntered → QtyInternalUse
 * 4. Backward compat (Physical): QtyCount set directly, QtyEntered back-filled
 * 5. Backward compat (Internal Use): QtyInternalUse set directly, QtyEntered back-filled
 * 6. Detail constructor: C_UOM_ID and QtyEntered set from product UOM
 * 7. End-to-end: Physical Inventory with QtyEntered completes successfully
 * 8. Reversal (correct, accrual, void): on hand is restored and QtyEntered follows the reversed stock quantity
 * 9. Reversal of products with lots: on hand of each attribute set instance is restored
 */
@Isolated
public class InventoryLineUOMTest extends AbstractTestCase {

	public InventoryLineUOMTest() {
	}

	@Test
	public void testPhysicalInventory_QtyEntered_ProductUOM() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();

		MProduct product = MProduct.get(ctx, DictionaryIDs.M_Product.ELM.id);
		int productUOM = product.getC_UOM_ID();

		MInventory inventory = new MInventory(ctx, 0, trxName);
		inventory.setM_Warehouse_ID(DictionaryIDs.M_Warehouse.HQ.id);
		inventory.setC_DocType_ID(DictionaryIDs.C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		inventory.saveEx();

		MInventoryLine line = new MInventoryLine(ctx, 0, trxName);
		line.setM_Inventory_ID(inventory.get_ID());
		line.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
		line.setM_Product_ID(DictionaryIDs.M_Product.ELM.id);
		line.setC_UOM_ID(productUOM);
		line.setQtyBook(Env.ZERO);
		line.setQtyEntered(new BigDecimal("10"));
		line.saveEx();

		assertEquals(productUOM, line.getC_UOM_ID(), "C_UOM_ID should be product UOM");
		assertEquals(0, new BigDecimal("10").compareTo(line.getQtyEntered()), "QtyEntered should be 10");
		// No conversion: QtyCount == QtyEntered
		assertEquals(0, new BigDecimal("10").compareTo(line.getQtyCount()),
				"QtyCount should equal QtyEntered when UOM = product UOM");
	}

	@Test
	public void testPhysicalInventory_QtyEntered_AlternateUOM() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();

		MInventory inventory = new MInventory(ctx, 0, trxName);
		inventory.setM_Warehouse_ID(DictionaryIDs.M_Warehouse.HQ.id);
		inventory.setC_DocType_ID(DictionaryIDs.C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		inventory.saveEx();

		//Product with Different UOMs
		MProduct product = MProduct.get(ctx, DictionaryIDs.M_Product.ELM.id);
		
		// Enter 2 six-packs → expect QtyCount = 12 each
		MInventoryLine line = new MInventoryLine(ctx, 0, trxName);
		line.setM_Inventory_ID(inventory.get_ID());
		line.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
		line.setM_Product_ID(product.get_ID());
		line.setC_UOM_ID(DictionaryIDs.C_UOM.SIX_PACK.id);
		line.setQtyBook(Env.ZERO);
		line.setQtyEntered(new BigDecimal("2"));
		line.saveEx();

		assertEquals(DictionaryIDs.C_UOM.SIX_PACK.id, line.getC_UOM_ID(), "C_UOM_ID should be SIX_PACK");
		assertEquals(0, new BigDecimal("2").compareTo(line.getQtyEntered()), "QtyEntered should be 2");

		BigDecimal expectedQtyCount = MUOMConversion.convertProductFrom(ctx, product.get_ID(),
				DictionaryIDs.C_UOM.SIX_PACK.id, new BigDecimal("2"));
		assertNotNull(expectedQtyCount, "UOM conversion should exist");
		assertEquals(0, expectedQtyCount.compareTo(line.getQtyCount()),
				"QtyCount should be the converted quantity (2 six-packs = 12 each)");
	}

	@Test
	public void testInternalUseInventory_QtyEntered_ProductUOM() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();

		MProduct product = MProduct.get(ctx, DictionaryIDs.M_Product.MULCH.id);
		int productUOM = product.getC_UOM_ID();

		MInventory inventory = new MInventory(ctx, 0, trxName);
		inventory.setM_Warehouse_ID(DictionaryIDs.M_Warehouse.HQ.id);
		inventory.setC_DocType_ID(DictionaryIDs.C_DocType.INTERNAL_USE_INVENTORY.id);
		inventory.saveEx();

		MInventoryLine line = new MInventoryLine(ctx, 0, trxName);
		line.setM_Inventory_ID(inventory.get_ID());
		line.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
		line.setM_Product_ID(DictionaryIDs.M_Product.MULCH.id);
		line.setC_UOM_ID(productUOM);
		line.setC_Charge_ID(DictionaryIDs.C_Charge.BANK.id);
		line.setQtyEntered(new BigDecimal("5"));
		line.saveEx();

		assertEquals(productUOM, line.getC_UOM_ID(), "C_UOM_ID should be product UOM");
		assertEquals(0, new BigDecimal("5").compareTo(line.getQtyEntered()), "QtyEntered should be 5");
		assertEquals(0, new BigDecimal("5").compareTo(line.getQtyInternalUse()),
				"QtyInternalUse should equal QtyEntered when UOM = product UOM");
	}

	@Test
	public void testBackwardCompatibility_Physical_QtyCountDirectlySet() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();

		MProduct product = MProduct.get(ctx, DictionaryIDs.M_Product.MULCH.id);

		MInventory inventory = new MInventory(ctx, 0, trxName);
		inventory.setM_Warehouse_ID(DictionaryIDs.M_Warehouse.HQ.id);
		inventory.setC_DocType_ID(DictionaryIDs.C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		inventory.saveEx();

		// Legacy / REST API style: only QtyCount set, QtyEntered and C_UOM_ID not touched
		MInventoryLine line = new MInventoryLine(ctx, 0, trxName);
		line.setM_Inventory_ID(inventory.get_ID());
		line.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
		line.setM_Product_ID(DictionaryIDs.M_Product.MULCH.id);
		line.setQtyBook(Env.ZERO);
		line.setQtyCount(new BigDecimal("20"));
		// QtyEntered intentionally NOT set
		line.saveEx();

		// C_UOM_ID must default to product UOM
		assertEquals(product.getC_UOM_ID(), line.getC_UOM_ID(),
				"C_UOM_ID should be defaulted to product UOM for legacy callers");
		// QtyEntered must be back-filled
		System.out.println("QtyEntered: " + line.getQtyEntered());
		System.out.println("QtyCount: " + line.getQtyCount());
		assertEquals(0, new BigDecimal("20").compareTo(line.getQtyEntered()),
				"QtyEntered should be back-filled from QtyCount for legacy callers");
		// QtyCount unchanged
		assertEquals(0, new BigDecimal("20").compareTo(line.getQtyCount()),
				"QtyCount should remain as set");
	}

	@Test
	public void testBackwardCompatibility_InternalUse_QtyInternalUseDirectlySet() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();

		MProduct product = MProduct.get(ctx, DictionaryIDs.M_Product.MULCH.id);

		MInventory inventory = new MInventory(ctx, 0, trxName);
		inventory.setM_Warehouse_ID(DictionaryIDs.M_Warehouse.HQ.id);
		inventory.setC_DocType_ID(DictionaryIDs.C_DocType.INTERNAL_USE_INVENTORY.id);
		inventory.saveEx();

		// Legacy / REST API style
		MInventoryLine line = new MInventoryLine(ctx, 0, trxName);
		line.setM_Inventory_ID(inventory.get_ID());
		line.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
		line.setM_Product_ID(DictionaryIDs.M_Product.MULCH.id);
		line.setC_Charge_ID(DictionaryIDs.C_Charge.BANK.id);
		line.setQtyInternalUse(new BigDecimal("7"));
		// QtyEntered intentionally NOT set
		line.saveEx();

		assertEquals(product.getC_UOM_ID(), line.getC_UOM_ID(),
				"C_UOM_ID should be defaulted to product UOM for legacy callers");
		assertEquals(0, new BigDecimal("7").compareTo(line.getQtyEntered()),
				"QtyEntered should be back-filled from QtyInternalUse");
		assertEquals(0, new BigDecimal("7").compareTo(line.getQtyInternalUse()),
				"QtyInternalUse should remain as set");
	}

	@Test
	public void testDetailConstructor_SetsUOMAndQtyEntered() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();

		MProduct product = MProduct.get(ctx, DictionaryIDs.M_Product.MULCH.id);

		MInventory inventory = new MInventory(ctx, 0, trxName);
		inventory.setM_Warehouse_ID(DictionaryIDs.M_Warehouse.HQ.id);
		inventory.setC_DocType_ID(DictionaryIDs.C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		inventory.saveEx();

		MInventoryLine line = new MInventoryLine(inventory,
				DictionaryIDs.M_Locator.HQ.id,
				DictionaryIDs.M_Product.MULCH.id,
				0,
				Env.ZERO,              // QtyBook
				new BigDecimal("15")); // QtyCount
		line.saveEx();

		assertEquals(product.getC_UOM_ID(), line.getC_UOM_ID(),
				"Detail constructor should set C_UOM_ID from product");
		assertEquals(0, new BigDecimal("15").compareTo(line.getQtyEntered()),
				"Detail constructor should set QtyEntered = QtyCount");
	}

	@Test
	public void testPhysicalInventory_WithQtyEntered_CompletesSuccessfully() {
		Properties ctx = Env.getCtx();
		String trxName = getTrxName();

		MInventory inventory = new MInventory(ctx, 0, trxName);
		inventory.setM_Warehouse_ID(DictionaryIDs.M_Warehouse.HQ.id);
		inventory.setC_DocType_ID(DictionaryIDs.C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		inventory.saveEx();

		MProduct product = MProduct.get(ctx, DictionaryIDs.M_Product.ELM.id);

		MInventoryLine line = new MInventoryLine(ctx, 0, trxName);
		line.setM_Inventory_ID(inventory.get_ID());
		line.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
		line.setM_Product_ID(product.get_ID());
		line.setC_UOM_ID(DictionaryIDs.C_UOM.EACH.id);
		line.setQtyBook(Env.ZERO);
		line.setQtyEntered(new BigDecimal("50"));
		line.saveEx();

		assertNotEquals(0, line.getLine(), "Line no should be set after save");
		assertEquals(0, new BigDecimal("50").compareTo(line.getQtyCount()),
				"QtyCount should be derived from QtyEntered");

		ProcessInfo info = MWorkflow.runDocumentActionWorkflow(inventory, DocAction.ACTION_Complete);
		assertFalse(info.isError(), info.getSummary());
		inventory.load(trxName);
		assertEquals(DocAction.STATUS_Completed, inventory.getDocStatus());
	}

	/**
	 * https://idempiere.atlassian.net/browse/IDEMPIERE-7211
	 */
	@Test
	public void testReverseCorrect_Physical_QtyBookZero() {
		reversePhysicalInventoryWithQtyBookZero(DocAction.ACTION_Reverse_Correct);
	}

	/**
	 * https://idempiere.atlassian.net/browse/IDEMPIERE-7211
	 */
	@Test
	public void testReverseAccrual_Physical_QtyBookZero() {
		reversePhysicalInventoryWithQtyBookZero(DocAction.ACTION_Reverse_Accrual);
	}

	/**
	 * https://idempiere.atlassian.net/browse/IDEMPIERE-7211
	 */
	@Test
	public void testVoid_Physical_QtyBookZero() {
		reversePhysicalInventoryWithQtyBookZero(DocAction.ACTION_Void);
	}

	/**
	 * https://idempiere.atlassian.net/browse/IDEMPIERE-7211
	 */
	@Test
	public void testReverseCorrect_Physical_QtyBookZero_AlternateUOM() {
		MProduct product = MProduct.get(Env.getCtx(), DictionaryIDs.M_Product.ELM.id);
		BigDecimal onHandBefore = getQtyOnHand(product.get_ID());

		MInventory inventory = createInventory(DictionaryIDs.C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		MInventoryLine line = createLine(inventory, product.get_ID());
		line.setC_UOM_ID(DictionaryIDs.C_UOM.SIX_PACK.id);
		line.setQtyBook(Env.ZERO);
		line.setQtyEntered(new BigDecimal("2"));
		line.saveEx();
		BigDecimal qtyCount = line.getQtyCount();

		runDocAction(inventory, DocAction.ACTION_Complete, DocAction.STATUS_Completed);
		assertQty(onHandBefore.add(qtyCount), getQtyOnHand(product.get_ID()), "On hand after complete");

		runDocAction(inventory, DocAction.ACTION_Reverse_Correct, DocAction.STATUS_Reversed);
		MInventoryLine reversalLine = getReversalLine(inventory);
		assertQty(qtyCount, reversalLine.getQtyBook(), "QtyBook of reversal line");
		assertQty(Env.ZERO, reversalLine.getQtyCount(), "QtyCount of reversal line");
		assertQty(Env.ZERO, reversalLine.getQtyEntered(), "QtyEntered of reversal line");
		assertEquals(product.getC_UOM_ID(), reversalLine.getC_UOM_ID(), "UOM of reversal line");
		assertQty(onHandBefore, getQtyOnHand(product.get_ID()), "On hand after reversal");
	}

	/**
	 * https://idempiere.atlassian.net/browse/IDEMPIERE-7211
	 */
	@Test
	public void testReverseCorrect_Physical_QtyBookNotZero_AlternateUOM() {
		MProduct product = MProduct.get(Env.getCtx(), DictionaryIDs.M_Product.ELM.id);
		BigDecimal onHandBefore = getQtyOnHand(product.get_ID());
		BigDecimal qtyBook = new BigDecimal("5");

		MInventory inventory = createInventory(DictionaryIDs.C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		MInventoryLine line = createLine(inventory, product.get_ID());
		line.setC_UOM_ID(DictionaryIDs.C_UOM.SIX_PACK.id);
		line.setQtyBook(qtyBook);
		line.setQtyEntered(new BigDecimal("2"));
		line.saveEx();
		BigDecimal qtyCount = line.getQtyCount();

		runDocAction(inventory, DocAction.ACTION_Complete, DocAction.STATUS_Completed);
		assertQty(onHandBefore.add(qtyCount).subtract(qtyBook), getQtyOnHand(product.get_ID()), "On hand after complete");

		runDocAction(inventory, DocAction.ACTION_Reverse_Correct, DocAction.STATUS_Reversed);
		MInventoryLine reversalLine = getReversalLine(inventory);
		assertQty(qtyCount, reversalLine.getQtyBook(), "QtyBook of reversal line");
		assertQty(qtyBook, reversalLine.getQtyCount(), "QtyCount of reversal line");
		assertQty(qtyBook, reversalLine.getQtyEntered(), "QtyEntered of reversal line");
		assertEquals(product.getC_UOM_ID(), reversalLine.getC_UOM_ID(), "UOM of reversal line");
		assertQty(onHandBefore, getQtyOnHand(product.get_ID()), "On hand after reversal");
	}

	/**
	 * https://idempiere.atlassian.net/browse/IDEMPIERE-7211
	 */
	@Test
	public void testReverseCorrect_Physical_QtyCountZero() {
		int M_Product_ID = DictionaryIDs.M_Product.ELM.id;
		BigDecimal onHandBefore = getQtyOnHand(M_Product_ID);
		BigDecimal qtyBook = new BigDecimal("5");

		MInventory inventory = createInventory(DictionaryIDs.C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		MInventoryLine line = createLine(inventory, M_Product_ID);
		line.setQtyBook(qtyBook);
		line.setQtyCount(Env.ZERO);
		line.saveEx();

		runDocAction(inventory, DocAction.ACTION_Complete, DocAction.STATUS_Completed);
		assertQty(onHandBefore.subtract(qtyBook), getQtyOnHand(M_Product_ID), "On hand after complete");

		runDocAction(inventory, DocAction.ACTION_Reverse_Correct, DocAction.STATUS_Reversed);
		MInventoryLine reversalLine = getReversalLine(inventory);
		assertQty(Env.ZERO, reversalLine.getQtyBook(), "QtyBook of reversal line");
		assertQty(qtyBook, reversalLine.getQtyCount(), "QtyCount of reversal line");
		assertQty(qtyBook, reversalLine.getQtyEntered(), "QtyEntered of reversal line");
		assertQty(onHandBefore, getQtyOnHand(M_Product_ID), "On hand after reversal");
	}

	/**
	 * https://idempiere.atlassian.net/browse/IDEMPIERE-7211
	 */
	@Test
	public void testReverseCorrect_InternalUse_AlternateUOM() {
		MProduct product = MProduct.get(Env.getCtx(), DictionaryIDs.M_Product.ELM.id);
		BigDecimal onHandBefore = getQtyOnHand(product.get_ID());

		MInventory inventory = createInventory(DictionaryIDs.C_DocType.INTERNAL_USE_INVENTORY.id);
		MInventoryLine line = createLine(inventory, product.get_ID());
		line.setC_Charge_ID(DictionaryIDs.C_Charge.BANK.id);
		line.setC_UOM_ID(DictionaryIDs.C_UOM.SIX_PACK.id);
		line.setQtyEntered(new BigDecimal("2"));
		line.saveEx();
		BigDecimal qtyInternalUse = line.getQtyInternalUse();

		runDocAction(inventory, DocAction.ACTION_Complete, DocAction.STATUS_Completed);
		assertQty(onHandBefore.subtract(qtyInternalUse), getQtyOnHand(product.get_ID()), "On hand after complete");

		runDocAction(inventory, DocAction.ACTION_Reverse_Correct, DocAction.STATUS_Reversed);
		MInventoryLine reversalLine = getReversalLine(inventory);
		assertQty(qtyInternalUse.negate(), reversalLine.getQtyInternalUse(), "QtyInternalUse of reversal line");
		assertQty(qtyInternalUse.negate(), reversalLine.getQtyEntered(), "QtyEntered of reversal line");
		assertEquals(product.getC_UOM_ID(), reversalLine.getC_UOM_ID(), "UOM of reversal line");
		assertQty(onHandBefore, getQtyOnHand(product.get_ID()), "On hand after reversal");
	}

	/**
	 * https://idempiere.atlassian.net/browse/IDEMPIERE-7211
	 */
	@Test
	public void testReverseCorrect_Physical_QtyBookZero_LineASI() {
		reversePhysicalInventoryWithLineASI(DocAction.ACTION_Reverse_Correct);
	}

	/**
	 * https://idempiere.atlassian.net/browse/IDEMPIERE-7211
	 */
	@Test
	public void testReverseAccrual_Physical_QtyBookZero_LineASI() {
		reversePhysicalInventoryWithLineASI(DocAction.ACTION_Reverse_Accrual);
	}

	/**
	 * https://idempiere.atlassian.net/browse/IDEMPIERE-7211<br/>
	 * The quantity goes in through M_InventoryLineMA, the line has no attribute set instance
	 */
	@Test
	public void testReverseCorrect_Physical_QtyBookZero_LineMA() {
		MProduct product = createProduct(DictionaryIDs.M_AttributeSet.FERTILIZER_LOT.id);
		MAttributeSetInstance lot1 = createLot(product, "7211-1");
		addStock(product, lot1, BigDecimal.TEN);
		Map<Integer, BigDecimal> onHandBefore = getQtyOnHandByASI(product.get_ID());

		MInventory inventory = createInventory(DictionaryIDs.C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		MInventoryLine line = createLine(inventory, product.get_ID());
		line.setQtyBook(Env.ZERO);
		line.setQtyEntered(new BigDecimal("3"));
		line.saveEx();

		runDocAction(inventory, DocAction.ACTION_Complete, DocAction.STATUS_Completed);
		assertQty(new BigDecimal("13"), getQtyOnHand(product.get_ID()), "On hand after complete");
		assertNotEquals(0, MInventoryLineMA.get(Env.getCtx(), line.get_ID(), getTrxName()).length, "Number of MA lines");

		runDocAction(inventory, DocAction.ACTION_Reverse_Correct, DocAction.STATUS_Reversed);
		MInventoryLine reversalLine = getReversalLine(inventory);
		assertQty(new BigDecimal("3"), reversalLine.getQtyBook(), "QtyBook of reversal line");
		assertQty(Env.ZERO, reversalLine.getQtyCount(), "QtyCount of reversal line");
		assertEquals(onHandBefore, getQtyOnHandByASI(product.get_ID()), "On hand by ASI after reversal");
	}

	/**
	 * https://idempiere.atlassian.net/browse/IDEMPIERE-7211<br/>
	 * The quantity goes out from two lots through M_InventoryLineMA, the line has no attribute set instance
	 */
	@Test
	public void testReverseCorrect_Physical_QtyCountZero_LineMA() {
		MProduct product = createProduct(DictionaryIDs.M_AttributeSet.FERTILIZER_LOT.id);
		addStock(product, createLot(product, "7211-1"), BigDecimal.TEN);
		addStock(product, createLot(product, "7211-2"), BigDecimal.TEN);
		Map<Integer, BigDecimal> onHandBefore = getQtyOnHandByASI(product.get_ID());
		assertEquals(2, onHandBefore.size(), "Number of lots on hand");
		BigDecimal qtyBook = new BigDecimal("15");

		MInventory inventory = createInventory(DictionaryIDs.C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		MInventoryLine line = createLine(inventory, product.get_ID());
		line.setQtyBook(qtyBook);
		line.setQtyCount(Env.ZERO);
		line.saveEx();

		runDocAction(inventory, DocAction.ACTION_Complete, DocAction.STATUS_Completed);
		assertQty(new BigDecimal("5"), getQtyOnHand(product.get_ID()), "On hand after complete");
		assertEquals(2, MInventoryLineMA.get(Env.getCtx(), line.get_ID(), getTrxName()).length, "Number of MA lines");

		runDocAction(inventory, DocAction.ACTION_Reverse_Correct, DocAction.STATUS_Reversed);
		MInventoryLine reversalLine = getReversalLine(inventory);
		assertQty(Env.ZERO, reversalLine.getQtyBook(), "QtyBook of reversal line");
		assertQty(qtyBook, reversalLine.getQtyCount(), "QtyCount of reversal line");
		assertEquals(onHandBefore, getQtyOnHandByASI(product.get_ID()), "On hand by ASI after reversal");
	}

	/**
	 * https://idempiere.atlassian.net/browse/IDEMPIERE-7211<br/>
	 * The quantity goes out from two lots through M_InventoryLineMA, the line has no attribute set instance
	 */
	@Test
	public void testReverseCorrect_InternalUse_LineMA() {
		MProduct product = createProduct(DictionaryIDs.M_AttributeSet.FERTILIZER_LOT.id);
		addStock(product, createLot(product, "7211-1"), BigDecimal.TEN);
		addStock(product, createLot(product, "7211-2"), BigDecimal.TEN);
		Map<Integer, BigDecimal> onHandBefore = getQtyOnHandByASI(product.get_ID());
		BigDecimal qtyInternalUse = new BigDecimal("15");

		MInventory inventory = createInventory(DictionaryIDs.C_DocType.INTERNAL_USE_INVENTORY.id);
		MInventoryLine line = createLine(inventory, product.get_ID());
		line.setC_Charge_ID(DictionaryIDs.C_Charge.BANK.id);
		line.setQtyEntered(qtyInternalUse);
		line.saveEx();

		runDocAction(inventory, DocAction.ACTION_Complete, DocAction.STATUS_Completed);
		assertQty(new BigDecimal("5"), getQtyOnHand(product.get_ID()), "On hand after complete");
		assertEquals(2, MInventoryLineMA.get(Env.getCtx(), line.get_ID(), getTrxName()).length, "Number of MA lines");

		runDocAction(inventory, DocAction.ACTION_Reverse_Correct, DocAction.STATUS_Reversed);
		MInventoryLine reversalLine = getReversalLine(inventory);
		assertQty(qtyInternalUse.negate(), reversalLine.getQtyInternalUse(), "QtyInternalUse of reversal line");
		assertEquals(onHandBefore, getQtyOnHandByASI(product.get_ID()), "On hand by ASI after reversal");
	}

	/**
	 * Complete a physical inventory for a lot without stock, reverse it and check that on hand of each lot is restored.
	 * @param docAction document action that reverses the completed inventory
	 */
	private void reversePhysicalInventoryWithLineASI(String docAction) {
		MProduct product = createProduct(DictionaryIDs.M_AttributeSet.FERTILIZER_LOT.id);
		addStock(product, createLot(product, "7211-1"), BigDecimal.TEN);
		MAttributeSetInstance lot2 = createLot(product, "7211-2");
		Map<Integer, BigDecimal> onHandBefore = getQtyOnHandByASI(product.get_ID());

		MInventory inventory = createInventory(DictionaryIDs.C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		MInventoryLine line = createLine(inventory, product.get_ID());
		line.setM_AttributeSetInstance_ID(lot2.get_ID());
		line.setQtyBook(Env.ZERO);
		line.setQtyEntered(new BigDecimal("3"));
		line.saveEx();

		runDocAction(inventory, DocAction.ACTION_Complete, DocAction.STATUS_Completed);
		assertQty(new BigDecimal("3"), getQtyOnHandByASI(product.get_ID()).get(lot2.get_ID()), "On hand of lot after complete");

		runDocAction(inventory, docAction, DocAction.STATUS_Reversed);
		MInventoryLine reversalLine = getReversalLine(inventory);
		assertEquals(lot2.get_ID(), reversalLine.getM_AttributeSetInstance_ID(), "ASI of reversal line");
		assertQty(new BigDecimal("3"), reversalLine.getQtyBook(), "QtyBook of reversal line");
		assertQty(Env.ZERO, reversalLine.getQtyCount(), "QtyCount of reversal line");
		assertEquals(onHandBefore, getQtyOnHandByASI(product.get_ID()), "On hand by ASI after reversal");
	}

	/**
	 * Complete a physical inventory for a product without stock, reverse it and check that on hand goes back to zero.
	 * @param docAction document action that reverses the completed inventory
	 */
	private void reversePhysicalInventoryWithQtyBookZero(String docAction) {
		MProduct product = createProduct(0);

		MInventory inventory = createInventory(DictionaryIDs.C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		MInventoryLine line = createLine(inventory, product.get_ID());
		line.setQtyBook(Env.ZERO);
		line.setQtyEntered(Env.ONE);
		line.saveEx();

		runDocAction(inventory, DocAction.ACTION_Complete, DocAction.STATUS_Completed);
		assertQty(Env.ONE, getQtyOnHand(product.get_ID()), "On hand after complete");

		runDocAction(inventory, docAction, DocAction.STATUS_Reversed);
		MInventoryLine reversalLine = getReversalLine(inventory);
		assertQty(Env.ONE, reversalLine.getQtyBook(), "QtyBook of reversal line");
		assertQty(Env.ZERO, reversalLine.getQtyCount(), "QtyCount of reversal line");
		assertQty(Env.ZERO, reversalLine.getQtyEntered(), "QtyEntered of reversal line");
		assertQty(Env.ZERO, getQtyOnHand(product.get_ID()), "On hand after reversal");
	}

	private MProduct createProduct(int M_AttributeSet_ID) {
		MProduct product = new MProduct(Env.getCtx(), 0, getTrxName());
		product.setM_Product_Category_ID(DictionaryIDs.M_Product_Category.BUSH.id);
		product.setName("Test 7211");
		product.setValue("T7211");
		product.setProductType(MProduct.PRODUCTTYPE_Item);
		product.setIsStocked(true);
		product.setIsSold(true);
		product.setIsPurchased(true);
		product.setC_UOM_ID(DictionaryIDs.C_UOM.EACH.id);
		product.setC_TaxCategory_ID(DictionaryIDs.C_TaxCategory.STANDARD.id);
		if (M_AttributeSet_ID > 0)
			product.setM_AttributeSet_ID(M_AttributeSet_ID);
		product.saveEx();
		return product;
	}

	private MAttributeSetInstance createLot(MProduct product, String lot) {
		MAttributeSetInstance asi = new MAttributeSetInstance(Env.getCtx(), 0, getTrxName());
		asi.setM_AttributeSet_ID(product.getM_AttributeSet_ID());
		asi.setLot(lot);
		asi.setDescription();
		asi.saveEx();
		return asi;
	}

	private void addStock(MProduct product, MAttributeSetInstance asi, BigDecimal qty) {
		MInventory inventory = createInventory(DictionaryIDs.C_DocType.MATERIAL_PHYSICAL_INVENTORY.id);
		MInventoryLine line = createLine(inventory, product.get_ID());
		line.setM_AttributeSetInstance_ID(asi.get_ID());
		line.setQtyBook(Env.ZERO);
		line.setQtyEntered(qty);
		line.saveEx();
		runDocAction(inventory, DocAction.ACTION_Complete, DocAction.STATUS_Completed);
	}

	private Map<Integer, BigDecimal> getQtyOnHandByASI(int M_Product_ID) {
		Map<Integer, BigDecimal> qtyByASI = new TreeMap<>();
		for (MStorageOnHand storage : MStorageOnHand.getAll(Env.getCtx(), M_Product_ID, DictionaryIDs.M_Locator.HQ.id, getTrxName()))
			qtyByASI.merge(storage.getM_AttributeSetInstance_ID(), storage.getQtyOnHand(), BigDecimal::add);
		qtyByASI.values().removeIf(qty -> qty.signum() == 0);
		qtyByASI.replaceAll((asi, qty) -> qty.stripTrailingZeros());
		return qtyByASI;
	}

	private MInventory createInventory(int C_DocType_ID) {
		MInventory inventory = new MInventory(Env.getCtx(), 0, getTrxName());
		inventory.setM_Warehouse_ID(DictionaryIDs.M_Warehouse.HQ.id);
		inventory.setC_DocType_ID(C_DocType_ID);
		inventory.setMovementDate(getLoginDate());
		inventory.saveEx();
		return inventory;
	}

	private MInventoryLine createLine(MInventory inventory, int M_Product_ID) {
		MInventoryLine line = new MInventoryLine(Env.getCtx(), 0, getTrxName());
		line.setM_Inventory_ID(inventory.get_ID());
		line.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
		line.setM_Product_ID(M_Product_ID);
		return line;
	}

	private void runDocAction(MInventory inventory, String docAction, String expectedDocStatus) {
		ProcessInfo info = MWorkflow.runDocumentActionWorkflow(inventory, docAction);
		assertFalse(info.isError(), info.getSummary());
		inventory.load(getTrxName());
		assertEquals(expectedDocStatus, inventory.getDocStatus());
	}

	private MInventoryLine getReversalLine(MInventory inventory) {
		MInventory reversal = new MInventory(Env.getCtx(), inventory.getReversal_ID(), getTrxName());
		MInventoryLine[] lines = reversal.getLines(true);
		assertEquals(1, lines.length, "Number of reversal lines");
		return lines[0];
	}

	private BigDecimal getQtyOnHand(int M_Product_ID) {
		return MStorageOnHand.getQtyOnHandForLocator(M_Product_ID, DictionaryIDs.M_Locator.HQ.id, 0, getTrxName());
	}

	private void assertQty(BigDecimal expected, BigDecimal actual, String message) {
		assertEquals(0, expected.compareTo(actual), message + ": expected " + expected + " but was " + actual);
	}
}

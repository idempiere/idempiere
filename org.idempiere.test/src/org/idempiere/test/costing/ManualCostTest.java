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
package org.idempiere.test.costing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.adempiere.exceptions.DBException;
import org.compiere.model.MAccount;
import org.compiere.model.MAcctSchema;
import org.compiere.model.MActivity;
import org.compiere.model.MAttributeSetInstance;
import org.compiere.model.MBPartner;
import org.compiere.model.MCharge;
import org.compiere.model.MClient;
import org.compiere.model.MCost;
import org.compiere.model.MCost.ManualCost;
import org.compiere.model.MCostDetail;
import org.compiere.model.MCostElement;
import org.compiere.model.MFactAcct;
import org.compiere.model.MInOut;
import org.compiere.model.MInOutLine;
import org.compiere.model.MManualCostDetail;
import org.compiere.model.MOrder;
import org.compiere.model.MOrderLine;
import org.compiere.model.MPeriod;
import org.compiere.model.MPeriodControl;
import org.compiere.model.MPriceList;
import org.compiere.model.MPriceListVersion;
import org.compiere.model.MProcess;
import org.compiere.model.MProduct;
import org.compiere.model.MProductCategory;
import org.compiere.model.MProductCategoryAcct;
import org.compiere.model.MProductPrice;
import org.compiere.model.MProduction;
import org.compiere.model.MProductionLine;
import org.compiere.model.MProject;
import org.compiere.model.MProjectIssue;
import org.compiere.model.MSalesRegion;
import org.compiere.model.ProductCost;
import org.compiere.model.Query;
import org.compiere.process.DocAction;
import org.compiere.process.DocumentEngine;
import org.compiere.process.ProcessInfo;
import org.compiere.process.ProcessInfoParameter;
import org.compiere.process.ServerProcessCtl;
import org.compiere.util.CacheMgt;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.TimeUtil;
import org.compiere.wf.MWorkflow;
import org.eevolution.model.MPPProductBOM;
import org.eevolution.model.MPPProductBOMLine;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * Tests for IDEMPIERE-7231: ManualCost calculation, charge-based posting,
 * M_ManualCostDetail persistence, and exact reversal across Shipment, Production,
 * and Project Issue.
 */
public class ManualCostTest extends AbstractTestCase
{
	private void mockProductGet(MockedStatic<MProduct> productMock, MProduct product)
	{
		productMock.when(() -> MProduct.getCopy(any(Properties.class), eq(product.get_ID()), any())).thenReturn(product);
		productMock.when(() -> MProduct.get(any(Properties.class), eq(product.get_ID()), any())).thenReturn(product);
		productMock.when(() -> MProduct.get(any(Properties.class), eq(product.get_ID()))).thenReturn(product);
		productMock.when(() -> MProduct.get(eq(product.get_ID()))).thenReturn(product);
	}

	private MProduct createTestProduct(String name, Timestamp priceDate)
	{
		MProduct product = new MProduct(Env.getCtx(), 0, getTrxName());
		product.setM_Product_Category_ID(DictionaryIDs.M_Product_Category.CHEMICALS.id);
		product.setName(name);
		product.setValue(name);
		product.setProductType(MProduct.PRODUCTTYPE_Item);
		product.setIsStocked(true);
		product.setIsSold(true);
		product.setIsPurchased(true);
		product.setC_UOM_ID(DictionaryIDs.C_UOM.EACH.id);
		product.setC_TaxCategory_ID(DictionaryIDs.C_TaxCategory.STANDARD.id);
		product.saveEx();

		MPriceListVersion purchasePlv = MPriceList.get(DictionaryIDs.M_PriceList.PURCHASE.id).getPriceListVersion(priceDate);
		MProductPrice purchasePp = new MProductPrice(Env.getCtx(), 0, getTrxName());
		purchasePp.setM_PriceList_Version_ID(purchasePlv.getM_PriceList_Version_ID());
		purchasePp.setM_Product_ID(product.get_ID());
		purchasePp.setPriceStd(new BigDecimal("10.00"));
		purchasePp.setPriceList(new BigDecimal("10.00"));
		purchasePp.saveEx();

		MPriceListVersion salesPlv = MPriceList.get(DictionaryIDs.M_PriceList.STANDARD.id).getPriceListVersion(priceDate);
		MProductPrice salesPp = new MProductPrice(Env.getCtx(), 0, getTrxName());
		salesPp.setM_PriceList_Version_ID(salesPlv.getM_PriceList_Version_ID());
		salesPp.setM_Product_ID(product.get_ID());
		salesPp.setPriceStd(new BigDecimal("50.00"));
		salesPp.setPriceList(new BigDecimal("50.00"));
		salesPp.saveEx();

		return product;
	}

	private MCostElement createManualCostElement(String name, String type, int C_Charge_ID, boolean active)
	{
		MCostElement ce = new MCostElement(Env.getCtx(), 0, getTrxName());
		ce.setName(name);
		ce.setCostElementType(type);
		ce.setCostingMethod(null);
		if (C_Charge_ID > 0)
			ce.setC_Charge_ID(C_Charge_ID);
		ce.setIsActive(active);
		ce.saveEx();
		return ce;
	}

	private MCost createOrUpdateCost(MProduct product, MAcctSchema as, MCostElement ce, BigDecimal currentCostPrice, int percent)
	{
		MCost cost = MCost.get(product, 0, as, 0, ce.getM_CostElement_ID(), getTrxName());
		cost.setCurrentCostPrice(currentCostPrice);
		cost.setPercent(percent);
		cost.saveEx();
		return cost;
	}

	private void receiveProductViaPO(MProduct product, BigDecimal qty, BigDecimal unitPrice, Timestamp date)
	{
		MOrder po = new MOrder(Env.getCtx(), 0, getTrxName());
		po.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.PATIO.id));
		po.setIsSOTrx(false);
		po.setC_DocTypeTarget_ID(DictionaryIDs.C_DocType.PURCHASE_ORDER.id);
		po.setSalesRep_ID(DictionaryIDs.AD_User.GARDEN_ADMIN.id);
		po.setDateOrdered(date);
		po.setDatePromised(date);
		po.saveEx();

		MOrderLine poLine = new MOrderLine(po);
		poLine.setLine(10);
		poLine.setProduct(product);
		poLine.setQty(qty);
		poLine.setDatePromised(date);
		poLine.setPrice(unitPrice);
		poLine.saveEx();

		ProcessInfo info = MWorkflow.runDocumentActionWorkflow(po, DocAction.ACTION_Complete);
		assertFalse(info.isError(), info.getSummary());
		po.load(getTrxName());
		assertEquals(DocAction.STATUS_Completed, po.getDocStatus());

		MInOut receipt = new MInOut(po, DictionaryIDs.C_DocType.MM_RECEIPT.id, date);
		receipt.saveEx();

		MInOutLine receiptLine = new MInOutLine(receipt);
		receiptLine.setOrderLine(poLine, DictionaryIDs.M_Locator.HQ.id, qty);
		receiptLine.setQty(qty);
		receiptLine.saveEx();

		info = MWorkflow.runDocumentActionWorkflow(receipt, DocAction.ACTION_Complete);
		assertFalse(info.isError(), info.getSummary());
		receipt.load(getTrxName());
		assertEquals(DocAction.STATUS_Completed, receipt.getDocStatus());

		if (!receipt.isPosted())
		{
			String err = DocumentEngine.postImmediate(Env.getCtx(), receipt.getAD_Client_ID(), MInOut.Table_ID, receipt.get_ID(), false, getTrxName());
			assertNull(err, "Receipt posting failed: " + err);
		}
	}

	private void assertFactBalanced(List<MFactAcct> factAccts)
	{
		assertFalse(factAccts.isEmpty(), "Expected Fact_Acct entries");
		BigDecimal totalDr = BigDecimal.ZERO;
		BigDecimal totalCr = BigDecimal.ZERO;
		for (MFactAcct fa : factAccts)
		{
			totalDr = totalDr.add(fa.getAmtAcctDr());
			totalCr = totalCr.add(fa.getAmtAcctCr());
		}
		assertEquals(0, totalDr.compareTo(totalCr), "Fact_Acct out of balance: DR=" + totalDr + ", CR=" + totalCr);
	}

	@Test
	public void testGetManualCostsFixedAndPercent()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod(), "Default costing method not Average PO");

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			Timestamp today = TimeUtil.getDay(getLoginDate());
			MProduct product = createTestProduct("testGetManualCostsFixedAndPercent", today);
			mockProductGet(mockedProduct, product);

			// Seed material cost (10.00)
			MCostElement avgPO = MCostElement.get(Env.getCtx(), DictionaryIDs.M_CostElement.AVERAGE_PO.id);
			createOrUpdateCost(product, as, avgPO, new BigDecimal("10.00"), 0);

			// Charge-mapped manual cost elements
			MCostElement ceFixed = createManualCostElement("MC_Fixed", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, DictionaryIDs.C_Charge.BANK.id, true);
			createOrUpdateCost(product, as, ceFixed, new BigDecimal("3.00"), 0);

			MCostElement cePercent = createManualCostElement("MC_Percent", MCostElement.COSTELEMENTTYPE_Overhead, DictionaryIDs.C_Charge.COMMISSIONS.id, true);
			createOrUpdateCost(product, as, cePercent, BigDecimal.ZERO, 10);

			MCostElement cePercent2 = createManualCostElement("MC_Percent2", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, DictionaryIDs.C_Charge.FREIGHT.id, true);
			createOrUpdateCost(product, as, cePercent2, BigDecimal.ZERO, 5);

			// Legacy non-material cost element WITHOUT C_Charge_ID (must stay in MCost.getCost and be excluded from getManualCosts)
			MCostElement ceLegacy = createManualCostElement("MC_Legacy", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, 0, true);
			createOrUpdateCost(product, as, ceLegacy, new BigDecimal("1.50"), 0);

			// Inactive charge-mapped cost element (must be excluded)
			MCostElement ceInactive = createManualCostElement("MC_Inactive", MCostElement.COSTELEMENTTYPE_Overhead, DictionaryIDs.C_Charge.BANK.id, false);
			createOrUpdateCost(product, as, ceInactive, new BigDecimal("9.00"), 0);

			// MCostElement.beforeSave must clear C_Charge_ID on material cost elements
			MCostElement ceMat = new MCostElement(Env.getCtx(), 0, getTrxName());
			ceMat.setName("MC_MatCheck");
			ceMat.setCostElementType(MCostElement.COSTELEMENTTYPE_Material);
			ceMat.setCostingMethod(null);
			ceMat.setC_Charge_ID(DictionaryIDs.C_Charge.BANK.id);
			ceMat.saveEx();
			assertEquals(0, ceMat.getC_Charge_ID(), "C_Charge_ID must be cleared on Material cost element");

			// MCost.getCost should include material (10) + legacy non-charge (1.50) = 11.50 * 2 = 23.00
			BigDecimal matPlusLegacy = MCost.getCurrentCost(product, 0, as, getAD_Org_ID(), as.getCostingMethod(),
					new BigDecimal("2"), 0, false, getTrxName());
			assertEquals(0, new BigDecimal("23.00").compareTo(matPlusLegacy),
					"MCost.getCost should include legacy non-charge element and exclude charge-mapped elements, got " + matPlusLegacy);

			// MCost.getManualCosts for materialCost = 20.00, qty = 2
			ManualCost[] manualCosts = MCost.getManualCosts(product, 0, as, getAD_Org_ID(),
					new BigDecimal("20.00"), new BigDecimal("2"), getTrxName());
			assertEquals(3, manualCosts.length, "Expected 3 active charge-mapped manual costs");

			Map<Integer, BigDecimal> amtByCE = new HashMap<>();
			for (ManualCost mc : manualCosts)
				amtByCE.put(mc.getCostElement().getM_CostElement_ID(), mc.getAmount());

			assertEquals(0, new BigDecimal("6.00").compareTo(amtByCE.get(ceFixed.getM_CostElement_ID())), "Fixed manual cost mismatch");
			assertEquals(0, new BigDecimal("2.00").compareTo(amtByCE.get(cePercent.getM_CostElement_ID())), "Percent manual cost mismatch");
			assertEquals(0, new BigDecimal("1.00").compareTo(amtByCE.get(cePercent2.getM_CostElement_ID())), "Second percent manual cost mismatch");
			assertFalse(amtByCE.containsKey(ceLegacy.getM_CostElement_ID()), "Legacy non-charge CE must not be in getManualCosts");
			assertFalse(amtByCE.containsKey(ceInactive.getM_CostElement_ID()), "Inactive CE must not be in getManualCosts");
		}
	}

	@Test
	public void testShipmentAndReversalWithChargeChange()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod());
		Timestamp today = TimeUtil.getDay(getLoginDate());

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProduct product = createTestProduct("testShipmentManualCost", today);
			mockProductGet(mockedProduct, product);

			receiveProductViaPO(product, BigDecimal.TEN, new BigDecimal("10.00"), today);

			// Charge A (BANK): fixed 3.75/unit (for qty 2 -> 7.50)
			MCostElement ce1 = createManualCostElement("Ship_Burden", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, DictionaryIDs.C_Charge.BANK.id, true);
			MCost ce1Cost = createOrUpdateCost(product, as, ce1, new BigDecimal("3.75"), 0);

			// Zero-amount manual cost row (must not fail posting)
			MCostElement ceZero = createManualCostElement("Ship_ZeroOverhead", MCostElement.COSTELEMENTTYPE_Overhead, DictionaryIDs.C_Charge.COMMISSIONS.id, true);
			createOrUpdateCost(product, as, ceZero, BigDecimal.ZERO, 0);

			// Create Sales Order & Shipment for qty 2
			MOrder so = new MOrder(Env.getCtx(), 0, getTrxName());
			so.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.JOE_BLOCK.id));
			so.setIsSOTrx(true);
			so.setC_DocTypeTarget_ID(MOrder.DocSubTypeSO_Standard);
			so.setSalesRep_ID(DictionaryIDs.AD_User.GARDEN_ADMIN.id);
			so.setDateOrdered(today);
			so.setDatePromised(today);
			so.saveEx();

			MOrderLine soLine = new MOrderLine(so);
			soLine.setLine(10);
			soLine.setProduct(product);
			soLine.setQty(new BigDecimal("2"));
			soLine.setPrice(new BigDecimal("50.00"));
			soLine.saveEx();

			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(so, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			so.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, so.getDocStatus());

			MInOut shipment = new MInOut(so, DictionaryIDs.C_DocType.MM_SHIPMENT.id, today);
			shipment.saveEx();

			MInOutLine shipLine = new MInOutLine(shipment);
			shipLine.setOrderLine(soLine, DictionaryIDs.M_Locator.HQ.id, new BigDecimal("2"));
			shipLine.setQty(new BigDecimal("2"));
			shipLine.saveEx();

			info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			shipment.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, shipment.getDocStatus());

			String err = DocumentEngine.postImmediate(Env.getCtx(), shipment.getAD_Client_ID(), MInOut.Table_ID, shipment.get_ID(), false, getTrxName());
			assertNull(err, "Shipment posting failed: " + err);

			// Expected: material = 20.00, manual = 2.50*2 + (20.00+5.00)*10% = 7.50, CoGS = 27.50
			MAccount chargeAcctA = MCharge.getAccount(DictionaryIDs.C_Charge.BANK.id, as);
			MAccount chargeAcctB = MCharge.getAccount(DictionaryIDs.C_Charge.FREIGHT.id, as);
			ProductCost pc = new ProductCost(Env.getCtx(), product.get_ID(), 0, getTrxName());
			MAccount cogsAcct = pc.getAccount(ProductCost.ACCTTYPE_P_Cogs, as);
			MAccount assetAcct = pc.getAccount(ProductCost.ACCTTYPE_P_Asset, as);

			List<MFactAcct> shipFacts = MFactAcct.createRecordIdQuery(MInOut.Table_ID, shipment.get_ID(), as.get_ID(), getTrxName()).list();
			assertFactBalanced(shipFacts);
			assertEquals(3, shipFacts.size(), "Expected CoGS DR, Asset CR, Charge A CR");

			boolean foundCogs = false, foundAsset = false, foundChargeA = false;
			for (MFactAcct fa : shipFacts)
			{
				if (fa.getAccount_ID() == cogsAcct.getAccount_ID())
				{
					foundCogs = true;
					assertEquals(0, new BigDecimal("27.50").compareTo(fa.getAmtAcctDr()), "CoGS DR mismatch");
				}
				else if (fa.getAccount_ID() == assetAcct.getAccount_ID())
				{
					foundAsset = true;
					assertEquals(0, new BigDecimal("20.00").compareTo(fa.getAmtAcctCr()), "Asset CR mismatch");
				}
				else if (fa.getAccount_ID() == chargeAcctA.getAccount_ID())
				{
					foundChargeA = true;
					assertEquals(0, new BigDecimal("7.50").compareTo(fa.getAmtAcctCr()), "Charge A CR mismatch");
				}
			}
			assertTrue(foundCogs && foundAsset && foundChargeA, "Missing expected Fact_Acct entries on shipment");

			// MCostDetail should contain material cost only (-20.00)
			MCostDetail cd = MCostDetail.getShipment(as, product.get_ID(), 0, shipLine.get_ID(), 0, getTrxName());
			assertNotNull(cd);
			assertEquals(0, new BigDecimal("-20.00").compareTo(cd.getAmt().setScale(2, RoundingMode.HALF_UP)), "Shipment MCostDetail should be material only");

			// MManualCostDetail persisted
			List<MManualCostDetail> mcds = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(), MInOut.Table_ID, shipment.get_ID(), shipLine.get_ID(), getTrxName());
			assertEquals(1, mcds.size(), "Expected 1 MManualCostDetail row");
			assertEquals(DictionaryIDs.C_Charge.BANK.id, mcds.get(0).getC_Charge_ID());
			assertEquals(0, new BigDecimal("7.50").compareTo(mcds.get(0).getAmt()));

			// Repost shipment -> MManualCostDetail must be deleted & recreated (no duplicates)
			err = DocumentEngine.postImmediate(Env.getCtx(), shipment.getAD_Client_ID(), MInOut.Table_ID, shipment.get_ID(), true, getTrxName());
			assertNull(err, "Shipment repost failed: " + err);
			mcds = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(), MInOut.Table_ID, shipment.get_ID(), shipLine.get_ID(), getTrxName());
			assertEquals(1, mcds.size(), "Repost must not duplicate MManualCostDetail");

			// Mutate M_CostElement.C_Charge_ID to FREIGHT and change CurrentCostPrice to 99.00 before reversal
			ce1.setC_Charge_ID(DictionaryIDs.C_Charge.FREIGHT.id);
			ce1.saveEx();
			ce1Cost.setCurrentCostPrice(new BigDecimal("99.00"));
			ce1Cost.saveEx();

			// Reverse Shipment
			info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Reverse_Correct);
			assertFalse(info.isError(), info.getSummary());
			shipment.load(getTrxName());
			assertTrue(shipment.getReversal_ID() > 0, "Expected reversal shipment");

			MInOut revShipment = new MInOut(Env.getCtx(), shipment.getReversal_ID(), getTrxName());
			err = DocumentEngine.postImmediate(Env.getCtx(), revShipment.getAD_Client_ID(), MInOut.Table_ID, revShipment.get_ID(), false, getTrxName());
			assertNull(err, "Reversal shipment posting failed: " + err);

			List<MFactAcct> revFacts = MFactAcct.createRecordIdQuery(MInOut.Table_ID, revShipment.get_ID(), as.get_ID(), getTrxName()).list();
			assertFactBalanced(revFacts);
			assertEquals(3, revFacts.size(), "Expected 3 reversed Fact_Acct lines");

			boolean revCogs = false, revAsset = false, revChargeA = false, revChargeB = false;
			for (MFactAcct fa : revFacts)
			{
				if (fa.getAccount_ID() == cogsAcct.getAccount_ID())
				{
					revCogs = true;
					assertEquals(0, new BigDecimal("27.50").compareTo(fa.getAmtAcctCr()), "Reversal must credit CoGS for 27.50");
					assertEquals(0, fa.getAmtAcctDr().signum(), "Reversal CoGS DR must be zero");
				}
				else if (fa.getAccount_ID() == assetAcct.getAccount_ID())
				{
					revAsset = true;
					assertEquals(0, new BigDecimal("20.00").compareTo(fa.getAmtAcctDr()), "Reversal must debit Inventory Asset for 20.00");
					assertEquals(0, fa.getAmtAcctCr().signum(), "Reversal Inventory Asset CR must be zero");
				}
				else if (fa.getAccount_ID() == chargeAcctA.getAccount_ID())
				{
					revChargeA = true;
					assertEquals(0, new BigDecimal("7.50").compareTo(fa.getAmtAcctDr()), "Reversal must debit original Charge A for 7.50");
					assertEquals(0, fa.getAmtAcctCr().signum(), "Reversal Charge A CR must be zero");
				}
				if (chargeAcctB.getAccount_ID() != chargeAcctA.getAccount_ID() && fa.getAccount_ID() == chargeAcctB.getAccount_ID())
					revChargeB = true;
			}
			assertTrue(revCogs, "Reversal must post to CoGS account");
			assertTrue(revAsset, "Reversal must post to Inventory Asset account");
			assertTrue(revChargeA, "Reversal must post to original Charge A account");
			assertFalse(revChargeB, "Reversal must NOT post to newly configured Charge B account");

			List<MManualCostDetail> revMcds = MManualCostDetail.getByRecord(Env.getCtx(), as.get_ID(), MInOut.Table_ID, revShipment.get_ID(), getTrxName());
			assertEquals(1, revMcds.size());
			assertEquals(DictionaryIDs.C_Charge.BANK.id, revMcds.get(0).getC_Charge_ID());
			assertEquals(0, new BigDecimal("-7.50").compareTo(revMcds.get(0).getAmt()));
		}
	}

	@Test
	public void testProductionAndReversalWithChargeChange()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod());
		Timestamp today = TimeUtil.getDay(getLoginDate());

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProduct comp = createTestProduct("testProdCompMC", today);
			MProduct fg = createTestProduct("testProdFGMC", today);
			fg.setIsBOM(true);
			fg.setIsVerified(true);
			fg.saveEx();
			mockProductGet(mockedProduct, comp);
			mockProductGet(mockedProduct, fg);

			MPPProductBOM bom = new MPPProductBOM(Env.getCtx(), 0, getTrxName());
			bom.setM_Product_ID(fg.get_ID());
			bom.setValue(fg.getValue());
			bom.setName(fg.getName());
			bom.setBOMType(MPPProductBOM.BOMTYPE_CurrentActive);
			bom.setBOMUse(MPPProductBOM.BOMUSE_Master);
			bom.setC_UOM_ID(DictionaryIDs.C_UOM.EACH.id);
			bom.saveEx();

			MPPProductBOMLine bomLine = new MPPProductBOMLine(bom);
			bomLine.setM_Product_ID(comp.get_ID());
			bomLine.setQtyBOM(new BigDecimal("2"));
			bomLine.setC_UOM_ID(DictionaryIDs.C_UOM.EACH.id);
			bomLine.saveEx();

			// Receive component at 10.00
			receiveProductViaPO(comp, BigDecimal.TEN, new BigDecimal("10.00"), today);

			// Add Burden on component: 3.00 per unit mapped to Charge A (BANK)
			MCostElement ce1 = createManualCostElement("Prod_Burden", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, DictionaryIDs.C_Charge.BANK.id, true);
			MCost ce1Cost = createOrUpdateCost(comp, as, ce1, new BigDecimal("3.00"), 0);

			// Create & Complete Production of 1 FG (uses 2 comp -> material 20.00 + burden 6.00 = FG 26.00)
			MProduction prod = new MProduction(Env.getCtx(), 0, getTrxName());
			prod.setM_Product_ID(fg.get_ID());
			prod.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
			prod.setMovementDate(today);
			prod.setProductionQty(BigDecimal.ONE);
			prod.setIsUseProductionPlan(false);
			prod.saveEx();

			MProductionLine fgLine = new MProductionLine(prod);
			fgLine.setLine(10);
			fgLine.setM_Product_ID(fg.get_ID());
			fgLine.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
			fgLine.setMovementQty(BigDecimal.ONE);
			fgLine.setPlannedQty(BigDecimal.ONE);
			fgLine.setIsEndProduct(true);
			fgLine.saveEx();

			MProductionLine compLine = new MProductionLine(prod);
			compLine.setLine(20);
			compLine.setM_Product_ID(comp.get_ID());
			compLine.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
			compLine.setMovementQty(new BigDecimal("-2"));
			compLine.setPlannedQty(new BigDecimal("-2"));
			compLine.setQtyUsed(new BigDecimal("2"));
			compLine.setIsEndProduct(false);
			compLine.saveEx();

			prod.setIsCreated("Y");
			prod.saveEx();

			//Ensure BOM IsVerified
			fg.load(getTrxName());
			fg.setIsVerified(true);
			fg.saveEx();
			
			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(prod, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			prod.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, prod.getDocStatus());

			String err = DocumentEngine.postImmediate(Env.getCtx(), prod.getAD_Client_ID(), MProduction.Table_ID, prod.get_ID(), false, getTrxName());
			assertNull(err, "Production posting failed: " + err);

			MAccount chargeAcctA = MCharge.getAccount(DictionaryIDs.C_Charge.BANK.id, as);
			MAccount chargeAcctB = MCharge.getAccount(DictionaryIDs.C_Charge.FREIGHT.id, as);
			MAccount fgAssetAcct = new ProductCost(Env.getCtx(), fg.get_ID(), 0, getTrxName()).getAccount(ProductCost.ACCTTYPE_P_Asset, as);
			MAccount compAssetAcct = new ProductCost(Env.getCtx(), comp.get_ID(), 0, getTrxName()).getAccount(ProductCost.ACCTTYPE_P_Asset, as);

			List<MFactAcct> prodFacts = MFactAcct.createRecordIdQuery(MProduction.Table_ID, prod.get_ID(), as.get_ID(), getTrxName()).list();
			assertFactBalanced(prodFacts);
			assertEquals(3, prodFacts.size(), "Expected FG Asset DR 26, Comp Asset CR 20, Charge A CR 6");

			boolean foundFg = false, foundComp = false, foundChargeA = false;
			for (MFactAcct fa : prodFacts)
			{
				if (fa.getLine_ID() == fgLine.get_ID() && fa.getAccount_ID() == fgAssetAcct.getAccount_ID())
				{
					foundFg = true;
					assertEquals(0, new BigDecimal("26.00").compareTo(fa.getAmtAcctDr()), "Production FG Asset DR mismatch");
					assertEquals(0, BigDecimal.ZERO.compareTo(fa.getAmtAcctCr()), "Production FG Asset CR should be zero");
				}
				else if (fa.getLine_ID() == compLine.get_ID() && fa.getAccount_ID() == compAssetAcct.getAccount_ID())
				{
					foundComp = true;
					assertEquals(0, new BigDecimal("20.00").compareTo(fa.getAmtAcctCr()), "Production Comp Asset CR mismatch");
					assertEquals(0, BigDecimal.ZERO.compareTo(fa.getAmtAcctDr()), "Production Comp Asset DR should be zero");
				}
				else if (fa.getLine_ID() == compLine.get_ID() && fa.getAccount_ID() == chargeAcctA.getAccount_ID())
				{
					foundChargeA = true;
					assertEquals(0, new BigDecimal("6.00").compareTo(fa.getAmtAcctCr()), "Production Charge A CR mismatch");
					assertEquals(0, BigDecimal.ZERO.compareTo(fa.getAmtAcctDr()), "Production Charge A DR should be zero");
				}
			}
			assertTrue(foundFg && foundComp && foundChargeA, "Missing expected Fact_Acct entries on Production");

			// MManualCostDetail for component line
			List<MManualCostDetail> mcds = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(), MProduction.Table_ID, prod.get_ID(), compLine.get_ID(), getTrxName());
			assertEquals(1, mcds.size());
			assertEquals(DictionaryIDs.C_Charge.BANK.id, mcds.get(0).getC_Charge_ID());
			assertEquals(0, new BigDecimal("6.00").compareTo(mcds.get(0).getAmt()));

			// Mutate M_CostElement.C_Charge_ID and cost price before reversing
			ce1.setC_Charge_ID(DictionaryIDs.C_Charge.FREIGHT.id);
			ce1.saveEx();
			ce1Cost.setCurrentCostPrice(new BigDecimal("50.00"));
			ce1Cost.saveEx();

			// Reverse Production
			info = MWorkflow.runDocumentActionWorkflow(prod, DocAction.ACTION_Reverse_Correct);
			assertFalse(info.isError(), info.getSummary());
			prod.load(getTrxName());
			assertTrue(prod.getReversal_ID() > 0, "Expected reversal production");

			MProduction revProd = new MProduction(Env.getCtx(), prod.getReversal_ID(), getTrxName());
			MProductionLine[] revLines = revProd.getLines();
			assertEquals(2, revLines.length);
			MProductionLine revFgLine = null, revCompLine = null;
			for (MProductionLine rl : revLines)
			{
				assertTrue(rl.getReversalLine_ID() > 0, "Reversal production line must reference original line");
				if (rl.getReversalLine_ID() == fgLine.get_ID())
					revFgLine = rl;
				else if (rl.getReversalLine_ID() == compLine.get_ID())
					revCompLine = rl;
			}
			assertNotNull(revFgLine, "Expected reversal FG line");
			assertNotNull(revCompLine, "Expected reversal component line");

			err = DocumentEngine.postImmediate(Env.getCtx(), revProd.getAD_Client_ID(), MProduction.Table_ID, revProd.get_ID(), false, getTrxName());
			assertNull(err, "Reversal production posting failed: " + err);

			List<MFactAcct> revFacts = MFactAcct.createRecordIdQuery(MProduction.Table_ID, revProd.get_ID(), as.get_ID(), getTrxName()).list();
			assertFactBalanced(revFacts);
			assertEquals(3, revFacts.size());

			boolean revFg = false, revComp = false, revChargeA = false, revChargeB = false;
			for (MFactAcct fa : revFacts)
			{
				if (fa.getLine_ID() == revFgLine.get_ID() && fa.getAccount_ID() == fgAssetAcct.getAccount_ID())
				{
					revFg = true;
					assertEquals(0, new BigDecimal("26.00").compareTo(fa.getAmtAcctCr()), "Production reversal FG Asset CR mismatch");
				}
				else if (fa.getLine_ID() == revCompLine.get_ID() && fa.getAccount_ID() == compAssetAcct.getAccount_ID())
				{
					revComp = true;
					assertEquals(0, new BigDecimal("20.00").compareTo(fa.getAmtAcctDr()), "Production reversal Comp Asset DR mismatch");
				}
				else if (fa.getLine_ID() == revCompLine.get_ID() && fa.getAccount_ID() == chargeAcctA.getAccount_ID())
				{
					revChargeA = true;
					assertEquals(0, new BigDecimal("6.00").compareTo(fa.getAmtAcctDr()), "Production reversal must debit original Charge A for 6.00");
				}
				if (chargeAcctB.getAccount_ID() != chargeAcctA.getAccount_ID() && fa.getAccount_ID() == chargeAcctB.getAccount_ID())
					revChargeB = true;
			}
			assertTrue(revFg && revComp && revChargeA, "Production reversal missing expected FG/Comp/Charge A Fact_Acct entries");
			assertFalse(revChargeB, "Production reversal must NOT post to newly configured Charge B");

			List<MManualCostDetail> revMcds = MManualCostDetail.getByRecord(Env.getCtx(), as.get_ID(), MProduction.Table_ID, revProd.get_ID(), getTrxName());
			assertEquals(1, revMcds.size());
			assertEquals(DictionaryIDs.C_Charge.BANK.id, revMcds.get(0).getC_Charge_ID());
			assertEquals(0, new BigDecimal("-6.00").compareTo(revMcds.get(0).getAmt()));
		}
	}

	@Test
	public void testProjectIssueAndReversalWithChargeChange()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod());
		Timestamp today = TimeUtil.getDay(getLoginDate());

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProduct product = createTestProduct("testProjIssueMC", today);
			mockProductGet(mockedProduct, product);

			receiveProductViaPO(product, BigDecimal.TEN, new BigDecimal("10.00"), today);

			// Burden on product: 3.20/unit -> for qty 2, material=20.00, manual=6.40, total = 26.40
			MCostElement ce1 = createManualCostElement("PI_Burden", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, DictionaryIDs.C_Charge.BANK.id, true);
			MCost ce1Cost = createOrUpdateCost(product, as, ce1, new BigDecimal("3.20"), 0);

			MProject proj = new MProject(Env.getCtx(), 0, getTrxName());
			proj.setName("Test Project ManualCost");
			proj.setC_ProjectType_ID(DictionaryIDs.C_ProjectType.WORK_ORDER.id);
			proj.setC_Currency_ID(DictionaryIDs.C_Currency.USD.id);
			proj.setPlannedAmt(Env.ONE);
			proj.setCommittedQty(Env.ONE);
			proj.saveEx();
			assertEquals(0, BigDecimal.ZERO.compareTo(proj.getProjectBalanceAmt()));

			MProjectIssue projIssue = new MProjectIssue(Env.getCtx(), 0, getTrxName());
			projIssue.setLine(10);
			projIssue.setMovementDate(today);
			projIssue.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
			projIssue.setMovementQty(new BigDecimal("2"));
			projIssue.setC_Project_ID(proj.get_ID());
			projIssue.setM_Product_ID(product.get_ID());
			projIssue.saveEx();

			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(projIssue, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			projIssue.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, projIssue.getDocStatus());
			proj.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, projIssue.getDocStatus());
			assertEquals(0, new BigDecimal("26.40").compareTo(projIssue.getCostAmt()), "C_ProjectIssue.CostAmt should equal material + manual (26.40)");
			assertEquals(0, new BigDecimal("26.40").compareTo(proj.getProjectBalanceAmt()), "C_Project.ProjectBalanceAmt should equal 26.40");

			// Post original Project Issue
			String err = DocumentEngine.postImmediate(Env.getCtx(), projIssue.getAD_Client_ID(), MProjectIssue.Table_ID, projIssue.get_ID(), false, getTrxName());
			assertNull(err, "ProjectIssue posting failed: " + err);

			MAccount chargeAcctA = MCharge.getAccount(DictionaryIDs.C_Charge.BANK.id, as);
			MAccount chargeAcctB = MCharge.getAccount(DictionaryIDs.C_Charge.FREIGHT.id, as);
			MAccount assetAcct = new ProductCost(Env.getCtx(), product.get_ID(), 0, getTrxName()).getAccount(ProductCost.ACCTTYPE_P_Asset, as);
			int pjWipVcId = DB.getSQLValueEx(getTrxName(),
					"SELECT PJ_WIP_Acct FROM C_Project_Acct WHERE C_Project_ID=? AND C_AcctSchema_ID=?",
					proj.get_ID(), as.get_ID());
			MAccount pjWipAcct = MAccount.get(Env.getCtx(), pjWipVcId);

			List<MFactAcct> piFacts = MFactAcct.createRecordIdQuery(MProjectIssue.Table_ID, projIssue.get_ID(), as.get_ID(), getTrxName()).list();
			assertFactBalanced(piFacts);
			assertEquals(3, piFacts.size(), "Expected Project WIP DR 26.40, Asset CR 20.00, Charge A CR 6.40");

			boolean foundWip = false, foundAsset = false, foundChargeA = false;
			for (MFactAcct fa : piFacts)
			{
				if (fa.getAccount_ID() == pjWipAcct.getAccount_ID())
				{
					foundWip = true;
					assertEquals(0, new BigDecimal("26.40").compareTo(fa.getAmtAcctDr()), "ProjectIssue WIP DR mismatch");
					assertEquals(0, BigDecimal.ZERO.compareTo(fa.getAmtAcctCr()), "ProjectIssue WIP CR should be zero");
				}
				else if (fa.getAccount_ID() == assetAcct.getAccount_ID())
				{
					foundAsset = true;
					assertEquals(0, new BigDecimal("20.00").compareTo(fa.getAmtAcctCr()), "ProjectIssue Asset CR mismatch");
					assertEquals(0, BigDecimal.ZERO.compareTo(fa.getAmtAcctDr()), "ProjectIssue Asset DR should be zero");
				}
				else if (fa.getAccount_ID() == chargeAcctA.getAccount_ID())
				{
					foundChargeA = true;
					assertEquals(0, new BigDecimal("6.40").compareTo(fa.getAmtAcctCr()), "ProjectIssue Charge A CR mismatch");
					assertEquals(0, BigDecimal.ZERO.compareTo(fa.getAmtAcctDr()), "ProjectIssue Charge A DR should be zero");
				}
			}
			assertTrue(foundWip && foundAsset && foundChargeA, "Missing expected Fact_Acct entries on ProjectIssue");

			List<MManualCostDetail> mcds = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(), MProjectIssue.Table_ID, projIssue.get_ID(), projIssue.get_ID(), getTrxName());
			assertEquals(1, mcds.size());
			assertEquals(DictionaryIDs.C_Charge.BANK.id, mcds.get(0).getC_Charge_ID());
			assertEquals(0, new BigDecimal("6.40").compareTo(mcds.get(0).getAmt()));

			// Change BOTH material cost (via higher-priced PO receipt) AND manual cost charge & rate before reversing
			receiveProductViaPO(product, BigDecimal.TEN, new BigDecimal("50.00"), today);
			ce1.setC_Charge_ID(DictionaryIDs.C_Charge.FREIGHT.id);
			ce1.saveEx();
			ce1Cost.setCurrentCostPrice(new BigDecimal("80.00"));
			ce1Cost.saveEx();

			// Reverse Project Issue
			info = MWorkflow.runDocumentActionWorkflow(projIssue, DocAction.ACTION_Reverse_Correct);
			assertFalse(info.isError(), info.getSummary());
			projIssue.load(getTrxName());
			proj.load(getTrxName());
			assertTrue(projIssue.getReversal_ID() > 0);

			MProjectIssue revIssue = new MProjectIssue(Env.getCtx(), projIssue.getReversal_ID(), getTrxName());
			assertEquals(0, new BigDecimal("-26.40").compareTo(revIssue.getCostAmt()), "Reversal CostAmt should negate original CostAmt");
			assertEquals(0, BigDecimal.ZERO.compareTo(proj.getProjectBalanceAmt()), "ProjectBalanceAmt must return to exact 0 after reversal");

			// Post Reversal Project Issue
			err = DocumentEngine.postImmediate(Env.getCtx(), revIssue.getAD_Client_ID(), MProjectIssue.Table_ID, revIssue.get_ID(), false, getTrxName());
			assertNull(err, "Reversal ProjectIssue posting failed: " + err);

			List<MFactAcct> revFacts = MFactAcct.createRecordIdQuery(MProjectIssue.Table_ID, revIssue.get_ID(), as.get_ID(), getTrxName()).list();
			assertFactBalanced(revFacts);
			assertEquals(3, revFacts.size());

			boolean revWip = false, revAsset = false, revChargeA = false, revChargeB = false;
			for (MFactAcct fa : revFacts)
			{
				if (fa.getAccount_ID() == pjWipAcct.getAccount_ID())
				{
					revWip = true;
					assertEquals(0, new BigDecimal("26.40").compareTo(fa.getAmtAcctCr()), "ProjectIssue reversal WIP CR mismatch");
				}
				else if (fa.getAccount_ID() == assetAcct.getAccount_ID())
				{
					revAsset = true;
					assertEquals(0, new BigDecimal("20.00").compareTo(fa.getAmtAcctDr()), "ProjectIssue reversal Asset DR mismatch");
				}
				else if (fa.getAccount_ID() == chargeAcctA.getAccount_ID())
				{
					revChargeA = true;
					assertEquals(0, new BigDecimal("6.40").compareTo(fa.getAmtAcctDr()), "Reversal must debit original Charge A for 6.40");
				}
				if (chargeAcctB.getAccount_ID() != chargeAcctA.getAccount_ID() && fa.getAccount_ID() == chargeAcctB.getAccount_ID())
					revChargeB = true;
			}
			assertTrue(revWip && revAsset && revChargeA, "ProjectIssue reversal missing expected WIP/Asset/Charge A Fact_Acct entries");
			assertFalse(revChargeB, "ProjectIssue reversal must NOT post to newly configured Charge B");

			List<MManualCostDetail> revMcds = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(), MProjectIssue.Table_ID, revIssue.get_ID(), revIssue.get_ID(), getTrxName());
			assertEquals(1, revMcds.size());
			assertEquals(DictionaryIDs.C_Charge.BANK.id, revMcds.get(0).getC_Charge_ID());
			assertEquals(0, new BigDecimal("-6.40").compareTo(revMcds.get(0).getAmt()));

			// Verify Ref_CostDetail_ID and negated stock cost-detail amount
			MCostDetail origCd = MCostDetail.getProjectIssue(as, product.get_ID(), 0, projIssue.get_ID(), 0, getTrxName());
			MCostDetail revCd = MCostDetail.getProjectIssue(as, product.get_ID(), 0, revIssue.get_ID(), 0, getTrxName());
			assertNotNull(origCd);
			assertNotNull(revCd);
			assertEquals(0, new BigDecimal("-20.00").compareTo(origCd.getAmt().setScale(2, RoundingMode.HALF_UP)), "Original ProjectIssue MCostDetail should be material only (-20.00)");
			assertEquals(0, origCd.getAmt().negate().compareTo(revCd.getAmt()), "Reversal ProjectIssue MCostDetail Amt should negate original");
			assertEquals(origCd.getM_CostDetail_ID(), revCd.getRef_CostDetail_ID(), "Reversal MCostDetail should link Ref_CostDetail_ID to original ProjectIssue cost detail");
		}
	}

	@Test
	public void testReversalFailsWhenOriginalNotPosted()
	{
		Timestamp today = TimeUtil.getDay(getLoginDate());

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProduct product = createTestProduct("testRevUnpostedPI", today);
			mockProductGet(mockedProduct, product);
			receiveProductViaPO(product, BigDecimal.TEN, new BigDecimal("10.00"), today);

			MProject proj = new MProject(Env.getCtx(), 0, getTrxName());
			proj.setName("Test Unposted Reversal Project");
			proj.setC_ProjectType_ID(DictionaryIDs.C_ProjectType.WORK_ORDER.id);
			proj.setC_Currency_ID(DictionaryIDs.C_Currency.USD.id);
			proj.saveEx();

			MProjectIssue projIssue = new MProjectIssue(Env.getCtx(), 0, getTrxName());
			projIssue.setLine(10);
			projIssue.setMovementDate(today);
			projIssue.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
			projIssue.setMovementQty(Env.ONE);
			projIssue.setC_Project_ID(proj.get_ID());
			projIssue.setM_Product_ID(product.get_ID());
			projIssue.saveEx();

			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(projIssue, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			projIssue.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, projIssue.getDocStatus());

			// Simulate unposted original (GardenWorld may have immediate accounting enabled)
			DB.executeUpdateEx("DELETE FROM Fact_Acct WHERE AD_Table_ID=? AND Record_ID=?",
					new Object[] { MProjectIssue.Table_ID, projIssue.get_ID() }, getTrxName());
			MManualCostDetail.delete(MProjectIssue.Table_ID, projIssue.get_ID(), getTrxName());
			DB.executeUpdateEx("UPDATE C_ProjectIssue SET Posted='N' WHERE C_ProjectIssue_ID=?",
					new Object[] { projIssue.get_ID() }, getTrxName());
			projIssue.load(getTrxName());
			assertFalse(projIssue.isPosted(), "Original should not be posted yet");

			info = MWorkflow.runDocumentActionWorkflow(projIssue, DocAction.ACTION_Reverse_Correct);
			assertFalse(info.isError(), info.getSummary());
			projIssue.load(getTrxName());

			MProjectIssue revIssue = new MProjectIssue(Env.getCtx(), projIssue.getReversal_ID(), getTrxName());
			String err = DocumentEngine.postImmediate(Env.getCtx(), revIssue.getAD_Client_ID(), MProjectIssue.Table_ID, revIssue.get_ID(), false, getTrxName());
			assertNotNull(err, "Reversal posting must fail when original ProjectIssue is not posted yet");
			assertTrue(err.contains("Original Project Issue not posted yet"), "Unexpected error: " + err);
		}
	}

	@Test
	public void testShipmentReversalSameAccountDifferentActivities()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod());
		Timestamp today = TimeUtil.getDay(getLoginDate());

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS);
			 MockedStatic<MCharge> mockedCharge = mockStatic(MCharge.class, org.mockito.Mockito.CALLS_REAL_METHODS);
			 MockedStatic<MAccount> mockedAccount = mockStatic(MAccount.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProduct product = createTestProduct("testShipSameAcctDiffAct", today);
			mockProductGet(mockedProduct, product);
			receiveProductViaPO(product, BigDecimal.TEN, new BigDecimal("10.00"), today);

			MActivity actA = new MActivity(Env.getCtx(), 0, getTrxName());
			actA.setValue("MC_ActA");
			actA.setName("Manual Cost Activity A");
			actA.saveEx();

			MActivity actB = new MActivity(Env.getCtx(), 0, getTrxName());
			actB.setValue("MC_ActB");
			actB.setName("Manual Cost Activity B");
			actB.saveEx();

			MAccount baseBankAcct = MCharge.getAccount(DictionaryIDs.C_Charge.BANK.id, as);
			int sharedAccountId = baseBankAcct.getAccount_ID();

			MAccount vcActA = MAccount.get(Env.getCtx(), getAD_Client_ID(), getAD_Org_ID(), as.get_ID(),
					sharedAccountId, 0, 0, 0, 0, 0, 0, 0, 0, 0, actA.get_ID(), 0, 0, 0, 0, getTrxName());
			vcActA.saveEx();
			MAccount vcActB = MAccount.get(Env.getCtx(), getAD_Client_ID(), getAD_Org_ID(), as.get_ID(),
					sharedAccountId, 0, 0, 0, 0, 0, 0, 0, 0, 0, actB.get_ID(), 0, 0, 0, 0, getTrxName());
			vcActB.saveEx();

			MCharge chgA = new MCharge(Env.getCtx(), 0, getTrxName());
			chgA.setName("MC_Charge_ActA");
			chgA.saveEx();

			MCharge chgB = new MCharge(Env.getCtx(), 0, getTrxName());
			chgB.setName("MC_Charge_ActB");
			chgB.saveEx();

			mockedCharge.when(() -> MCharge.getAccount(eq(chgA.get_ID()), any(MAcctSchema.class))).thenReturn(vcActA);
			mockedCharge.when(() -> MCharge.getAccount(eq(chgB.get_ID()), any(MAcctSchema.class))).thenReturn(vcActB);
			mockedAccount.when(() -> MAccount.get(any(Properties.class), eq(vcActA.get_ID()))).thenReturn(vcActA);
			mockedAccount.when(() -> MAccount.get(any(Properties.class), eq(vcActB.get_ID()))).thenReturn(vcActB);

			// Two cost elements on Activity A (2.00 + 1.00 = 3.00 grouped) and one on Activity B (7.00)
			MCostElement ceA1 = createManualCostElement("MC_SharedAcct_A1", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, chgA.get_ID(), true);
			createOrUpdateCost(product, as, ceA1, new BigDecimal("2.00"), 0);
			MCostElement ceA2 = createManualCostElement("MC_SharedAcct_A2", MCostElement.COSTELEMENTTYPE_OutsideProcessing, chgA.get_ID(), true);
			createOrUpdateCost(product, as, ceA2, new BigDecimal("1.00"), 0);
			MCostElement ceB = createManualCostElement("MC_SharedAcct_B", MCostElement.COSTELEMENTTYPE_Overhead, chgB.get_ID(), true);
			createOrUpdateCost(product, as, ceB, new BigDecimal("7.00"), 0);

			MOrder so = new MOrder(Env.getCtx(), 0, getTrxName());
			so.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.JOE_BLOCK.id));
			so.setIsSOTrx(true);
			so.setC_DocTypeTarget_ID(MOrder.DocSubTypeSO_Standard);
			so.setSalesRep_ID(DictionaryIDs.AD_User.GARDEN_ADMIN.id);
			so.setDateOrdered(today);
			so.setDatePromised(today);
			so.saveEx();

			MOrderLine soLine = new MOrderLine(so);
			soLine.setLine(10);
			soLine.setProduct(product);
			soLine.setQty(Env.ONE);
			soLine.setPrice(new BigDecimal("50.00"));
			soLine.saveEx();

			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(so, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			so.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, so.getDocStatus());

			MInOut shipment = new MInOut(so, DictionaryIDs.C_DocType.MM_SHIPMENT.id, today);
			shipment.saveEx();
			MInOutLine shipLine = new MInOutLine(shipment);
			shipLine.setOrderLine(soLine, DictionaryIDs.M_Locator.HQ.id, Env.ONE);
			shipLine.setQty(Env.ONE);
			shipLine.saveEx();

			info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			shipment.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, shipment.getDocStatus());

			String err = DocumentEngine.postImmediate(Env.getCtx(), shipment.getAD_Client_ID(), MInOut.Table_ID, shipment.get_ID(), false, getTrxName());
			assertNull(err, "Shipment posting failed: " + err);

			info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Reverse_Correct);
			assertFalse(info.isError(), info.getSummary());
			shipment.load(getTrxName());

			MInOut revShipment = new MInOut(Env.getCtx(), shipment.getReversal_ID(), getTrxName());
			err = DocumentEngine.postImmediate(Env.getCtx(), revShipment.getAD_Client_ID(), MInOut.Table_ID, revShipment.get_ID(), false, getTrxName());
			assertNull(err, "Reversal shipment posting failed: " + err);

			List<MFactAcct> revFacts = MFactAcct.createRecordIdQuery(MInOut.Table_ID, revShipment.get_ID(), as.get_ID(), getTrxName()).list();
			assertFactBalanced(revFacts);
			assertEquals(4, revFacts.size(), "Expected CoGS CR, Asset DR, grouped Charge A DR, Charge B DR");

			ProductCost pc = new ProductCost(Env.getCtx(), product.get_ID(), 0, getTrxName());
			MAccount cogsAcct = pc.getAccount(ProductCost.ACCTTYPE_P_Cogs, as);
			MAccount assetAcct = pc.getAccount(ProductCost.ACCTTYPE_P_Asset, as);

			boolean foundCogs = false, foundAsset = false, foundActA = false, foundActB = false;
			for (MFactAcct fa : revFacts)
			{
				if (fa.getAccount_ID() == cogsAcct.getAccount_ID())
				{
					foundCogs = true;
					assertEquals(0, new BigDecimal("20.00").compareTo(fa.getAmtAcctCr()), "Reversal CoGS CR mismatch");
					assertEquals(0, fa.getAmtAcctDr().signum(), "Reversal CoGS DR must be zero");
				}
				else if (fa.getAccount_ID() == assetAcct.getAccount_ID())
				{
					foundAsset = true;
					assertEquals(0, new BigDecimal("10.00").compareTo(fa.getAmtAcctDr()), "Reversal Inventory Asset DR mismatch");
					assertEquals(0, fa.getAmtAcctCr().signum(), "Reversal Inventory Asset CR must be zero");
				}
				else if (fa.getAccount_ID() == sharedAccountId && fa.getC_Activity_ID() == actA.get_ID())
				{
					foundActA = true;
					assertEquals(0, new BigDecimal("3.00").compareTo(fa.getAmtAcctDr()), "Activity A reversal DR mismatch");
					assertEquals(0, fa.getAmtAcctCr().signum(), "Activity A reversal CR must be zero");
				}
				else if (fa.getAccount_ID() == sharedAccountId && fa.getC_Activity_ID() == actB.get_ID())
				{
					foundActB = true;
					assertEquals(0, new BigDecimal("7.00").compareTo(fa.getAmtAcctDr()), "Activity B reversal DR mismatch");
					assertEquals(0, fa.getAmtAcctCr().signum(), "Activity B reversal CR must be zero");
				}
			}
			assertTrue(foundCogs, "Reversal must credit CoGS (20.00)");
			assertTrue(foundAsset, "Reversal must debit Inventory Asset (10.00)");
			assertTrue(foundActA, "Reversal must preserve Activity A (grouped 3.00)");
			assertTrue(foundActB, "Reversal must preserve Activity B (7.00)");

			List<MManualCostDetail> revMcds = MManualCostDetail.getByRecord(Env.getCtx(), as.get_ID(), MInOut.Table_ID, revShipment.get_ID(), getTrxName());
			assertEquals(3, revMcds.size(), "Expected 3 reversed MManualCostDetail rows (one per cost element)");
		}
	}

	@Test
	public void testProductionReversalChargeSameAccountAsInventory()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod());
		Timestamp today = TimeUtil.getDay(getLoginDate());

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS);
			 MockedStatic<MCharge> mockedCharge = mockStatic(MCharge.class, org.mockito.Mockito.CALLS_REAL_METHODS);
			 MockedStatic<MAccount> mockedAccount = mockStatic(MAccount.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProduct comp = createTestProduct("testProdSameAcctComp", today);
			MProduct fg = createTestProduct("testProdSameAcctFG", today);
			fg.setIsBOM(true);
			fg.setIsVerified(true);
			fg.saveEx();
			mockProductGet(mockedProduct, comp);
			mockProductGet(mockedProduct, fg);

			MPPProductBOM bom = new MPPProductBOM(Env.getCtx(), 0, getTrxName());
			bom.setM_Product_ID(fg.get_ID());
			bom.setValue(fg.getValue());
			bom.setName(fg.getName());
			bom.setBOMType(MPPProductBOM.BOMTYPE_CurrentActive);
			bom.setBOMUse(MPPProductBOM.BOMUSE_Master);
			bom.setC_UOM_ID(DictionaryIDs.C_UOM.EACH.id);
			bom.saveEx();

			MPPProductBOMLine bomLine = new MPPProductBOMLine(bom);
			bomLine.setM_Product_ID(comp.get_ID());
			bomLine.setQtyBOM(new BigDecimal("2"));
			bomLine.setC_UOM_ID(DictionaryIDs.C_UOM.EACH.id);
			bomLine.saveEx();

			receiveProductViaPO(comp, BigDecimal.TEN, new BigDecimal("10.00"), today);

			// Map manual cost Charge to the exact same account & dimensions as component P_Asset
			MAccount fgAssetAcct = new ProductCost(Env.getCtx(), fg.get_ID(), 0, getTrxName()).getAccount(ProductCost.ACCTTYPE_P_Asset, as);
			MAccount compAssetAcct = new ProductCost(Env.getCtx(), comp.get_ID(), 0, getTrxName()).getAccount(ProductCost.ACCTTYPE_P_Asset, as);

			MCharge chgSameAcct = new MCharge(Env.getCtx(), 0, getTrxName());
			chgSameAcct.setName("MC_Charge_SameAsAsset");
			chgSameAcct.saveEx();

			mockedCharge.when(() -> MCharge.getAccount(eq(chgSameAcct.get_ID()), any(MAcctSchema.class))).thenReturn(compAssetAcct);
			mockedAccount.when(() -> MAccount.get(any(Properties.class), eq(compAssetAcct.get_ID()))).thenReturn(compAssetAcct);

			MCostElement ce = createManualCostElement("Prod_SameAcct_Burden", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, chgSameAcct.get_ID(), true);
			createOrUpdateCost(comp, as, ce, new BigDecimal("3.00"), 0);

			MProduction prod = new MProduction(Env.getCtx(), 0, getTrxName());
			prod.setM_Product_ID(fg.get_ID());
			prod.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
			prod.setMovementDate(today);
			prod.setProductionQty(BigDecimal.ONE);
			prod.setIsUseProductionPlan(false);
			prod.saveEx();

			MProductionLine fgLine = new MProductionLine(prod);
			fgLine.setLine(10);
			fgLine.setM_Product_ID(fg.get_ID());
			fgLine.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
			fgLine.setMovementQty(BigDecimal.ONE);
			fgLine.setPlannedQty(BigDecimal.ONE);
			fgLine.setIsEndProduct(true);
			fgLine.saveEx();

			MProductionLine compLine = new MProductionLine(prod);
			compLine.setLine(20);
			compLine.setM_Product_ID(comp.get_ID());
			compLine.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
			compLine.setMovementQty(new BigDecimal("-2"));
			compLine.setPlannedQty(new BigDecimal("-2"));
			compLine.setQtyUsed(new BigDecimal("2"));
			compLine.setIsEndProduct(false);
			compLine.saveEx();

			prod.setIsCreated("Y");
			prod.saveEx();

			//Ensure BOM IsVerified
			fg.load(getTrxName());
			fg.setIsVerified(true);
			fg.saveEx();
			
			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(prod, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			prod.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, prod.getDocStatus());

			String err = DocumentEngine.postImmediate(Env.getCtx(), prod.getAD_Client_ID(), MProduction.Table_ID, prod.get_ID(), false, getTrxName());
			assertNull(err, "Production posting failed: " + err);

			info = MWorkflow.runDocumentActionWorkflow(prod, DocAction.ACTION_Reverse_Correct);
			assertFalse(info.isError(), info.getSummary());
			prod.load(getTrxName());

			MProduction revProd = new MProduction(Env.getCtx(), prod.getReversal_ID(), getTrxName());
			MProductionLine revFgLine = null, revCompLine = null;
			for (MProductionLine rl : revProd.getLines())
			{
				if (rl.getReversalLine_ID() == fgLine.get_ID())
					revFgLine = rl;
				else if (rl.getReversalLine_ID() == compLine.get_ID())
					revCompLine = rl;
			}
			assertNotNull(revFgLine);
			assertNotNull(revCompLine);

			err = DocumentEngine.postImmediate(Env.getCtx(), revProd.getAD_Client_ID(), MProduction.Table_ID, revProd.get_ID(), false, getTrxName());
			assertNull(err, "Production reversal posting failed: " + err);

			List<MFactAcct> revFacts = MFactAcct.createRecordIdQuery(MProduction.Table_ID, revProd.get_ID(), as.get_ID(), getTrxName()).list();
			assertFactBalanced(revFacts);
			assertEquals(3, revFacts.size(), "Expected FG CR 26.00, Comp Asset DR 20.00, Manual DR 6.00");

			boolean foundFg = false, foundComp20 = false, foundManual6 = false;
			for (MFactAcct fa : revFacts)
			{
				if (fa.getLine_ID() == revFgLine.get_ID() && fa.getAccount_ID() == fgAssetAcct.getAccount_ID())
				{
					foundFg = true;
					assertEquals(0, new BigDecimal("26.00").compareTo(fa.getAmtAcctCr()), "Reversal FG CR mismatch");
					assertEquals(0, fa.getAmtAcctDr().signum(), "Reversal FG DR must be zero");
				}
				else if (fa.getLine_ID() == revCompLine.get_ID() && fa.getAccount_ID() == compAssetAcct.getAccount_ID())
				{
					assertEquals(0, fa.getAmtAcctCr().signum(), "Reversal comp CR must be zero");
					if (new BigDecimal("20.00").compareTo(fa.getAmtAcctDr()) == 0)
						foundComp20 = true;
					else if (new BigDecimal("6.00").compareTo(fa.getAmtAcctDr()) == 0)
						foundManual6 = true;
				}
			}
			assertTrue(foundFg, "Missing FG CR 26.00 on production reversal");
			assertTrue(foundComp20, "Missing Component Inventory DR 20.00 on production reversal");
			assertTrue(foundManual6, "Missing Manual Cost DR 6.00 (must not double-count inventory) on production reversal");
		}
	}

	@Test
	public void testShipmentReversalSameAccountDifferentFromLocations()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod());
		Timestamp today = TimeUtil.getDay(getLoginDate());

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS);
			 MockedStatic<MCharge> mockedCharge = mockStatic(MCharge.class, org.mockito.Mockito.CALLS_REAL_METHODS);
			 MockedStatic<MAccount> mockedAccount = mockStatic(MAccount.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProduct product = createTestProduct("testShipSameAcctDiffLoc", today);
			mockProductGet(mockedProduct, product);
			receiveProductViaPO(product, BigDecimal.TEN, new BigDecimal("10.00"), today);

			MAccount baseBankAcct = MCharge.getAccount(DictionaryIDs.C_Charge.BANK.id, as);
			int sharedAccountId = baseBankAcct.getAccount_ID();
			int locFromId = DictionaryIDs.C_Location.ORG_WH_HQ.id;

			// VC without C_LocFrom_ID vs VC with C_LocFrom_ID on the same Account_ID
			MAccount vcNoLoc = MAccount.get(Env.getCtx(), getAD_Client_ID(), getAD_Org_ID(), as.get_ID(),
					sharedAccountId, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, getTrxName());
			vcNoLoc.saveEx();
			MAccount vcWithLoc = MAccount.get(Env.getCtx(), getAD_Client_ID(), getAD_Org_ID(), as.get_ID(),
					sharedAccountId, 0, 0, 0, 0, locFromId, 0, 0, 0, 0, 0, 0, 0, 0, 0, getTrxName());
			vcWithLoc.saveEx();

			MCharge chgNoLoc = new MCharge(Env.getCtx(), 0, getTrxName());
			chgNoLoc.setName("MC_Charge_NoLocFrom");
			chgNoLoc.saveEx();
			MCharge chgWithLoc = new MCharge(Env.getCtx(), 0, getTrxName());
			chgWithLoc.setName("MC_Charge_WithLocFrom");
			chgWithLoc.saveEx();

			mockedCharge.when(() -> MCharge.getAccount(eq(chgNoLoc.get_ID()), any(MAcctSchema.class))).thenReturn(vcNoLoc);
			mockedCharge.when(() -> MCharge.getAccount(eq(chgWithLoc.get_ID()), any(MAcctSchema.class))).thenReturn(vcWithLoc);
			mockedAccount.when(() -> MAccount.get(any(Properties.class), eq(vcNoLoc.get_ID()))).thenReturn(vcNoLoc);
			mockedAccount.when(() -> MAccount.get(any(Properties.class), eq(vcWithLoc.get_ID()))).thenReturn(vcWithLoc);

			MCostElement ceNoLoc = createManualCostElement("MC_NoLoc", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, chgNoLoc.get_ID(), true);
			createOrUpdateCost(product, as, ceNoLoc, new BigDecimal("3.00"), 0);
			MCostElement ceWithLoc = createManualCostElement("MC_WithLoc", MCostElement.COSTELEMENTTYPE_Overhead, chgWithLoc.get_ID(), true);
			createOrUpdateCost(product, as, ceWithLoc, new BigDecimal("7.00"), 0);

			MOrder so = new MOrder(Env.getCtx(), 0, getTrxName());
			so.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.JOE_BLOCK.id));
			so.setIsSOTrx(true);
			so.setC_DocTypeTarget_ID(MOrder.DocSubTypeSO_Standard);
			so.setSalesRep_ID(DictionaryIDs.AD_User.GARDEN_ADMIN.id);
			so.setDateOrdered(today);
			so.setDatePromised(today);
			so.saveEx();

			MOrderLine soLine = new MOrderLine(so);
			soLine.setLine(10);
			soLine.setProduct(product);
			soLine.setQty(Env.ONE);
			soLine.setPrice(new BigDecimal("50.00"));
			soLine.saveEx();

			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(so, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			so.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, so.getDocStatus());

			MInOut shipment = new MInOut(so, DictionaryIDs.C_DocType.MM_SHIPMENT.id, today);
			shipment.saveEx();
			MInOutLine shipLine = new MInOutLine(shipment);
			shipLine.setOrderLine(soLine, DictionaryIDs.M_Locator.HQ.id, Env.ONE);
			shipLine.setQty(Env.ONE);
			shipLine.saveEx();

			info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			shipment.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, shipment.getDocStatus());

			String err = DocumentEngine.postImmediate(Env.getCtx(), shipment.getAD_Client_ID(), MInOut.Table_ID, shipment.get_ID(), false, getTrxName());
			assertNull(err, "Shipment posting failed: " + err);

			info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Reverse_Correct);
			assertFalse(info.isError(), info.getSummary());
			shipment.load(getTrxName());

			MInOut revShipment = new MInOut(Env.getCtx(), shipment.getReversal_ID(), getTrxName());
			err = DocumentEngine.postImmediate(Env.getCtx(), revShipment.getAD_Client_ID(), MInOut.Table_ID, revShipment.get_ID(), false, getTrxName());
			assertNull(err, "Reversal shipment posting failed: " + err);

			List<MFactAcct> revFacts = MFactAcct.createRecordIdQuery(MInOut.Table_ID, revShipment.get_ID(), as.get_ID(), getTrxName()).list();
			assertFactBalanced(revFacts);
			assertEquals(4, revFacts.size(), "Expected CoGS CR 20.00, Asset DR 10.00, NoLoc DR 3.00, WithLoc DR 7.00");

			ProductCost pc = new ProductCost(Env.getCtx(), product.get_ID(), 0, getTrxName());
			MAccount cogsAcct = pc.getAccount(ProductCost.ACCTTYPE_P_Cogs, as);
			MAccount assetAcct = pc.getAccount(ProductCost.ACCTTYPE_P_Asset, as);

			boolean foundCogs = false, foundAsset = false, foundNoLoc = false, foundWithLoc = false;
			for (MFactAcct fa : revFacts)
			{
				if (fa.getAccount_ID() == cogsAcct.getAccount_ID())
				{
					foundCogs = true;
					assertEquals(0, new BigDecimal("20.00").compareTo(fa.getAmtAcctCr()), "Reversal CoGS CR mismatch");
					assertEquals(0, fa.getAmtAcctDr().signum(), "Reversal CoGS DR must be zero");
				}
				else if (fa.getAccount_ID() == assetAcct.getAccount_ID())
				{
					foundAsset = true;
					assertEquals(0, new BigDecimal("10.00").compareTo(fa.getAmtAcctDr()), "Reversal Inventory Asset DR mismatch");
					assertEquals(0, fa.getAmtAcctCr().signum(), "Reversal Inventory Asset CR must be zero");
				}
				else if (fa.getAccount_ID() == sharedAccountId && fa.getC_LocFrom_ID() == 0)
				{
					foundNoLoc = true;
					assertEquals(0, new BigDecimal("3.00").compareTo(fa.getAmtAcctDr()), "No-location manual reversal DR mismatch");
					assertEquals(0, fa.getAmtAcctCr().signum(), "No-location manual reversal CR must be zero");
				}
				else if (fa.getAccount_ID() == sharedAccountId && fa.getC_LocFrom_ID() == locFromId)
				{
					foundWithLoc = true;
					assertEquals(0, new BigDecimal("7.00").compareTo(fa.getAmtAcctDr()), "With-location manual reversal DR mismatch");
					assertEquals(0, fa.getAmtAcctCr().signum(), "With-location manual reversal CR must be zero");
				}
			}
			assertTrue(foundCogs, "Reversal must credit CoGS (20.00)");
			assertTrue(foundAsset, "Reversal must debit Inventory Asset (10.00)");
			assertTrue(foundNoLoc, "Reversal must debit no-location manual group (3.00)");
			assertTrue(foundWithLoc, "Reversal must debit with-location manual group (7.00)");
		}
	}

	@Test
	public void testShipmentReversalAfterBPartnerSalesRegionChange()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod());
		Timestamp today = TimeUtil.getDay(getLoginDate());

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS);
			 MockedStatic<DB> mockedDB = mockStatic(DB.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProduct product = createTestProduct("testShipSalesRegionChange", today);
			mockProductGet(mockedProduct, product);
			receiveProductViaPO(product, BigDecimal.TEN, new BigDecimal("10.00"), today);

			MSalesRegion sr1 = new MSalesRegion(Env.getCtx(), 0, getTrxName());
			sr1.setValue("MC_SR1");
			sr1.setName("Manual Cost Sales Region 1");
			sr1.saveEx();

			MSalesRegion sr2 = new MSalesRegion(Env.getCtx(), 0, getTrxName());
			sr2.setValue("MC_SR2");
			sr2.setName("Manual Cost Sales Region 2");
			sr2.saveEx();

			MCostElement ce = createManualCostElement("Ship_SR_Burden", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, DictionaryIDs.C_Charge.BANK.id, true);
			createOrUpdateCost(product, as, ce, new BigDecimal("3.00"), 0);

			MOrder so = new MOrder(Env.getCtx(), 0, getTrxName());
			so.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.JOE_BLOCK.id));
			so.setIsSOTrx(true);
			so.setC_DocTypeTarget_ID(MOrder.DocSubTypeSO_Standard);
			so.setSalesRep_ID(DictionaryIDs.AD_User.GARDEN_ADMIN.id);
			so.setDateOrdered(today);
			so.setDatePromised(today);
			so.saveEx();

			MOrderLine soLine = new MOrderLine(so);
			soLine.setLine(10);
			soLine.setProduct(product);
			soLine.setQty(Env.ONE);
			soLine.setPrice(new BigDecimal("50.00"));
			soLine.saveEx();

			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(so, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			so.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, so.getDocStatus());

			MInOut shipment = new MInOut(so, DictionaryIDs.C_DocType.MM_SHIPMENT.id, today);
			shipment.saveEx();
			MInOutLine shipLine = new MInOutLine(shipment);
			shipLine.setOrderLine(soLine, DictionaryIDs.M_Locator.HQ.id, Env.ONE);
			shipLine.setQty(Env.ONE);
			shipLine.saveEx();

			info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			shipment.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, shipment.getDocStatus());

			int bpLocId = shipment.getC_BPartner_Location_ID();
			String bpSalesRegionSql = "SELECT COALESCE(C_SalesRegion_ID,0) FROM C_BPartner_Location WHERE C_BPartner_Location_ID=?";

			// Post original shipment with BPartner Location Sales Region = sr1
			mockedDB.when(() -> DB.getSQLValue((String) isNull(), eq(bpSalesRegionSql), eq(bpLocId))).thenReturn(sr1.get_ID());
			String err = DocumentEngine.postImmediate(Env.getCtx(), shipment.getAD_Client_ID(), MInOut.Table_ID, shipment.get_ID(), false, getTrxName());
			assertNull(err, "Shipment posting failed: " + err);

			// Change BPartner Location Sales Region to sr2 before reversing
			mockedDB.when(() -> DB.getSQLValue((String) isNull(), eq(bpSalesRegionSql), eq(bpLocId))).thenReturn(sr2.get_ID());

			info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Reverse_Correct);
			assertFalse(info.isError(), info.getSummary());
			shipment.load(getTrxName());

			MInOut revShipment = new MInOut(Env.getCtx(), shipment.getReversal_ID(), getTrxName());
			err = DocumentEngine.postImmediate(Env.getCtx(), revShipment.getAD_Client_ID(), MInOut.Table_ID, revShipment.get_ID(), false, getTrxName());
			assertNull(err, "Reversal shipment posting must succeed after BPartner Sales Region change: " + err);

			List<MFactAcct> revFacts = MFactAcct.createRecordIdQuery(MInOut.Table_ID, revShipment.get_ID(), as.get_ID(), getTrxName()).list();
			assertFactBalanced(revFacts);
			assertEquals(3, revFacts.size(), "Expected CoGS CR 13.00, Asset DR 10.00, Charge DR 3.00");

			MAccount chargeAcct = MCharge.getAccount(DictionaryIDs.C_Charge.BANK.id, as);
			ProductCost pc = new ProductCost(Env.getCtx(), product.get_ID(), 0, getTrxName());
			MAccount cogsAcct = pc.getAccount(ProductCost.ACCTTYPE_P_Cogs, as);
			MAccount assetAcct = pc.getAccount(ProductCost.ACCTTYPE_P_Asset, as);

			boolean foundCogs = false, foundAsset = false, foundCharge = false;
			for (MFactAcct fa : revFacts)
			{
				assertEquals(sr1.get_ID(), fa.getC_SalesRegion_ID(), "Reversal Fact_Acct must preserve original Sales Region sr1");
				if (fa.getAccount_ID() == cogsAcct.getAccount_ID())
				{
					foundCogs = true;
					assertEquals(0, new BigDecimal("13.00").compareTo(fa.getAmtAcctCr()), "Reversal CoGS CR mismatch");
					assertEquals(0, fa.getAmtAcctDr().signum(), "Reversal CoGS DR must be zero");
				}
				else if (fa.getAccount_ID() == assetAcct.getAccount_ID())
				{
					foundAsset = true;
					assertEquals(0, new BigDecimal("10.00").compareTo(fa.getAmtAcctDr()), "Reversal Asset DR mismatch");
					assertEquals(0, fa.getAmtAcctCr().signum(), "Reversal Asset CR must be zero");
				}
				else if (fa.getAccount_ID() == chargeAcct.getAccount_ID())
				{
					foundCharge = true;
					assertEquals(0, new BigDecimal("3.00").compareTo(fa.getAmtAcctDr()), "Reversal Charge DR mismatch");
					assertEquals(0, fa.getAmtAcctCr().signum(), "Reversal Charge CR must be zero");
				}
			}
			assertTrue(foundCogs && foundAsset && foundCharge, "Missing expected CoGS/Asset/Charge reversal entries");
		}
	}

	@Test
	public void testBatchLotExplicitAsiConsolidatesManualCost()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod());
		Timestamp today = TimeUtil.getDay(getLoginDate());

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS);
			 MockedStatic<MProductCategory> mockedCategory = mockStatic(MProductCategory.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProductCategory lotCategory = new MProductCategory(Env.getCtx(), 0, getTrxName());
			lotCategory.setName("testBatchLotManualCost");
			lotCategory.saveEx();
			mockedCategory.when(() -> MProductCategory.get(any(Properties.class), eq(lotCategory.get_ID()))).thenReturn(lotCategory);
			mockedCategory.when(() -> MProductCategory.get(eq(lotCategory.get_ID()))).thenReturn(lotCategory);

			MProductCategoryAcct lotLevelAcct = MProductCategoryAcct.get(lotCategory.get_ID(), as.get_ID(), getTrxName());
			lotLevelAcct = new MProductCategoryAcct(Env.getCtx(), lotLevelAcct, getTrxName());
			lotLevelAcct.setCostingLevel(MAcctSchema.COSTINGLEVEL_BatchLot);
			lotLevelAcct.saveEx();
			CacheMgt.get().reset(MProductCategoryAcct.Table_Name);

			MProduct product = createTestProduct("testBatchLotManualCost", today);
			product.setM_Product_Category_ID(lotCategory.get_ID());
			product.setM_AttributeSet_ID(DictionaryIDs.M_AttributeSet.FERTILIZER_LOT.id);
			product.saveEx();
			mockProductGet(mockedProduct, product);
			assertEquals(MAcctSchema.COSTINGLEVEL_BatchLot, product.getCostingLevel(as));

			MAttributeSetInstance asi = new MAttributeSetInstance(Env.getCtx(), 0, getTrxName());
			asi.setM_AttributeSet_ID(DictionaryIDs.M_AttributeSet.FERTILIZER_LOT.id);
			asi.setLot("Lot-MC-1");
			asi.saveEx();

			// Receive qty 5 @ 10.00 with explicit ASI
			MOrder po = new MOrder(Env.getCtx(), 0, getTrxName());
			po.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.PATIO.id));
			po.setIsSOTrx(false);
			po.setC_DocTypeTarget_ID(DictionaryIDs.C_DocType.PURCHASE_ORDER.id);
			po.setSalesRep_ID(DictionaryIDs.AD_User.GARDEN_ADMIN.id);
			po.setDateOrdered(today);
			po.setDatePromised(today);
			po.saveEx();

			MOrderLine poLine = new MOrderLine(po);
			poLine.setLine(10);
			poLine.setProduct(product);
			poLine.setM_AttributeSetInstance_ID(asi.get_ID());
			poLine.setQty(new BigDecimal("5"));
			poLine.setDatePromised(today);
			poLine.setPrice(new BigDecimal("10.00"));
			poLine.saveEx();

			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(po, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			po.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, po.getDocStatus());

			MInOut receipt = new MInOut(po, DictionaryIDs.C_DocType.MM_RECEIPT.id, today);
			receipt.saveEx();
			MInOutLine receiptLine = new MInOutLine(receipt);
			receiptLine.setOrderLine(poLine, DictionaryIDs.M_Locator.HQ.id, new BigDecimal("5"));
			receiptLine.setM_AttributeSetInstance_ID(asi.get_ID());
			receiptLine.setQty(new BigDecimal("5"));
			receiptLine.saveEx();

			info = MWorkflow.runDocumentActionWorkflow(receipt, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			receipt.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, receipt.getDocStatus());
			if (!receipt.isPosted())
			{
				String err = DocumentEngine.postImmediate(Env.getCtx(), receipt.getAD_Client_ID(), MInOut.Table_ID, receipt.get_ID(), false, getTrxName());
				assertNull(err, "Receipt posting failed: " + err);
			}

			// Configure both ASI-specific (3.00) and ASI=0 (5.00) rows for the same manual cost element
			MCostElement ce = createManualCostElement("BatchLot_Burden", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, DictionaryIDs.C_Charge.BANK.id, true);
			MCost costAsi = MCost.get(product, asi.get_ID(), as, 0, ce.getM_CostElement_ID(), getTrxName());
			costAsi.setCurrentCostPrice(new BigDecimal("3.00"));
			costAsi.saveEx();
			MCost costZero = MCost.get(product, 0, as, 0, ce.getM_CostElement_ID(), getTrxName());
			costZero.setCurrentCostPrice(new BigDecimal("5.00"));
			costZero.saveEx();

			// Verify MCost.getManualCosts consolidates both rows into a single ManualCost entry: (3 + 5) * 2 = 16.00
			BigDecimal shipQty = new BigDecimal("2");
			ManualCost[] manualCosts = MCost.getManualCosts(product, asi.get_ID(), as, getAD_Org_ID(), new BigDecimal("20.00"), shipQty, getTrxName());
			assertEquals(1, manualCosts.length, "Expected ASI-specific and ASI=0 rows for the same cost element to consolidate into one ManualCost");
			assertEquals(ce.getM_CostElement_ID(), manualCosts[0].getCostElement().getM_CostElement_ID());
			assertEquals(0, new BigDecimal("16.00").compareTo(manualCosts[0].getAmount()),
					"Expected consolidated manual cost 16.00, got " + manualCosts[0].getAmount());

			// Ship qty 2 with explicit ASI
			MOrder so = new MOrder(Env.getCtx(), 0, getTrxName());
			so.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.JOE_BLOCK.id));
			so.setIsSOTrx(true);
			so.setC_DocTypeTarget_ID(MOrder.DocSubTypeSO_Standard);
			so.setSalesRep_ID(DictionaryIDs.AD_User.GARDEN_ADMIN.id);
			so.setDateOrdered(today);
			so.setDatePromised(today);
			so.saveEx();

			MOrderLine soLine = new MOrderLine(so);
			soLine.setLine(10);
			soLine.setProduct(product);
			soLine.setM_AttributeSetInstance_ID(asi.get_ID());
			soLine.setQty(shipQty);
			soLine.setPrice(new BigDecimal("50.00"));
			soLine.saveEx();

			info = MWorkflow.runDocumentActionWorkflow(so, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			so.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, so.getDocStatus());

			MInOut shipment = new MInOut(so, DictionaryIDs.C_DocType.MM_SHIPMENT.id, today);
			shipment.saveEx();
			MInOutLine shipLine = new MInOutLine(shipment);
			shipLine.setOrderLine(soLine, DictionaryIDs.M_Locator.HQ.id, shipQty);
			shipLine.setM_AttributeSetInstance_ID(asi.get_ID());
			shipLine.setQty(shipQty);
			shipLine.saveEx();

			info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			shipment.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, shipment.getDocStatus());

			String err = DocumentEngine.postImmediate(Env.getCtx(), shipment.getAD_Client_ID(), MInOut.Table_ID, shipment.get_ID(), false, getTrxName());
			assertNull(err, "Shipment posting failed: " + err);

			// Verify Fact_Acct: CoGS DR 36.00, Asset CR 20.00, Charge CR 16.00 (single line)
			List<MFactAcct> facts = MFactAcct.createRecordIdQuery(MInOut.Table_ID, shipment.get_ID(), as.get_ID(), getTrxName()).list();
			assertFactBalanced(facts);
			assertEquals(3, facts.size(), "Expected 3 Fact_Acct lines (CoGS DR 36.00, Asset CR 20.00, Charge CR 16.00)");

			MAccount chargeAcct = MCharge.getAccount(DictionaryIDs.C_Charge.BANK.id, as);
			ProductCost pc = new ProductCost(Env.getCtx(), product.get_ID(), asi.get_ID(), getTrxName());
			MAccount cogsAcct = pc.getAccount(ProductCost.ACCTTYPE_P_Cogs, as);
			MAccount assetAcct = pc.getAccount(ProductCost.ACCTTYPE_P_Asset, as);

			boolean foundCogs = false, foundAsset = false, foundCharge = false;
			for (MFactAcct fa : facts)
			{
				if (fa.getAccount_ID() == cogsAcct.getAccount_ID())
				{
					foundCogs = true;
					assertEquals(0, new BigDecimal("36.00").compareTo(fa.getAmtAcctDr()), "CoGS DR mismatch");
				}
				else if (fa.getAccount_ID() == assetAcct.getAccount_ID())
				{
					foundAsset = true;
					assertEquals(0, new BigDecimal("20.00").compareTo(fa.getAmtAcctCr()), "Asset CR mismatch");
				}
				else if (fa.getAccount_ID() == chargeAcct.getAccount_ID())
				{
					foundCharge = true;
					assertEquals(0, new BigDecimal("16.00").compareTo(fa.getAmtAcctCr()), "Charge CR mismatch");
				}
			}
			assertTrue(foundCogs && foundAsset && foundCharge, "Missing expected CoGS/Asset/Charge entries");

			// Verify M_ManualCostDetail stores full consolidated amount 16.00
			List<MManualCostDetail> details = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(),
					MInOut.Table_ID, shipment.get_ID(), shipLine.get_ID(), getTrxName());
			assertEquals(1, details.size(), "Expected 1 M_ManualCostDetail record");
			assertEquals(ce.getM_CostElement_ID(), details.get(0).getM_CostElement_ID());
			assertEquals(0, new BigDecimal("16.00").compareTo(details.get(0).getAmt()),
					"M_ManualCostDetail must preserve consolidated amount 16.00, got " + details.get(0).getAmt());

			// Reverse shipment and verify both Fact_Acct and M_ManualCostDetail preserve -16.00
			info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Reverse_Correct);
			assertFalse(info.isError(), info.getSummary());
			shipment.load(getTrxName());

			MInOut revShipment = new MInOut(Env.getCtx(), shipment.getReversal_ID(), getTrxName());
			err = DocumentEngine.postImmediate(Env.getCtx(), revShipment.getAD_Client_ID(), MInOut.Table_ID, revShipment.get_ID(), false, getTrxName());
			assertNull(err, "Reversal shipment posting failed: " + err);

			List<MFactAcct> revFacts = MFactAcct.createRecordIdQuery(MInOut.Table_ID, revShipment.get_ID(), as.get_ID(), getTrxName()).list();
			assertFactBalanced(revFacts);
			assertEquals(3, revFacts.size(), "Expected 3 reversal Fact_Acct lines");

			boolean revCogs = false, revAsset = false, revCharge = false;
			for (MFactAcct fa : revFacts)
			{
				if (fa.getAccount_ID() == cogsAcct.getAccount_ID())
				{
					revCogs = true;
					assertEquals(0, new BigDecimal("36.00").compareTo(fa.getAmtAcctCr()), "Reversal CoGS CR mismatch");
					assertEquals(0, fa.getAmtAcctDr().signum(), "Reversal CoGS DR must be zero");
				}
				else if (fa.getAccount_ID() == assetAcct.getAccount_ID())
				{
					revAsset = true;
					assertEquals(0, new BigDecimal("20.00").compareTo(fa.getAmtAcctDr()), "Reversal Asset DR mismatch");
					assertEquals(0, fa.getAmtAcctCr().signum(), "Reversal Asset CR must be zero");
				}
				else if (fa.getAccount_ID() == chargeAcct.getAccount_ID())
				{
					revCharge = true;
					assertEquals(0, new BigDecimal("16.00").compareTo(fa.getAmtAcctDr()), "Reversal Charge DR mismatch");
					assertEquals(0, fa.getAmtAcctCr().signum(), "Reversal Charge CR must be zero");
				}
			}
			assertTrue(revCogs && revAsset && revCharge, "Missing expected reversal CoGS/Asset/Charge entries");

			MInOutLine[] revLines = revShipment.getLines(true);
			assertEquals(1, revLines.length);
			List<MManualCostDetail> revDetails = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(),
					MInOut.Table_ID, revShipment.get_ID(), revLines[0].get_ID(), getTrxName());
			assertEquals(1, revDetails.size(), "Expected 1 reversal M_ManualCostDetail record");
			assertEquals(0, new BigDecimal("-16.00").compareTo(revDetails.get(0).getAmt()),
					"Reversal M_ManualCostDetail must be -16.00, got " + revDetails.get(0).getAmt());
		}
		finally
		{
			CacheMgt.get().reset(MProductCategoryAcct.Table_Name);
		}
	}

	@Test
	public void testBatchLotMixedFixedAndPercentManualCost()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod());
		Timestamp today = TimeUtil.getDay(getLoginDate());

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS);
			 MockedStatic<MProductCategory> mockedCategory = mockStatic(MProductCategory.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProductCategory lotCategory = new MProductCategory(Env.getCtx(), 0, getTrxName());
			lotCategory.setName("testBatchLotMixedManualCost");
			lotCategory.saveEx();
			mockedCategory.when(() -> MProductCategory.get(any(Properties.class), eq(lotCategory.get_ID()))).thenReturn(lotCategory);
			mockedCategory.when(() -> MProductCategory.get(eq(lotCategory.get_ID()))).thenReturn(lotCategory);

			MProductCategoryAcct lotLevelAcct = MProductCategoryAcct.get(lotCategory.get_ID(), as.get_ID(), getTrxName());
			lotLevelAcct = new MProductCategoryAcct(Env.getCtx(), lotLevelAcct, getTrxName());
			lotLevelAcct.setCostingLevel(MAcctSchema.COSTINGLEVEL_BatchLot);
			lotLevelAcct.saveEx();
			CacheMgt.get().reset(MProductCategoryAcct.Table_Name);

			MProduct product = createTestProduct("testBatchLotMixedManualCost", today);
			product.setM_Product_Category_ID(lotCategory.get_ID());
			product.setM_AttributeSet_ID(DictionaryIDs.M_AttributeSet.FERTILIZER_LOT.id);
			product.saveEx();
			mockProductGet(mockedProduct, product);
			assertEquals(MAcctSchema.COSTINGLEVEL_BatchLot, product.getCostingLevel(as));

			MAttributeSetInstance asi = new MAttributeSetInstance(Env.getCtx(), 0, getTrxName());
			asi.setM_AttributeSet_ID(DictionaryIDs.M_AttributeSet.FERTILIZER_LOT.id);
			asi.setLot("Lot-MC-Mix-1");
			asi.saveEx();

			// Cost Element 1: fixed 3.00 on ASI-specific row + 10% on ASI=0 row
			MCostElement ce1 = createManualCostElement("BatchLot_Mix1", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, DictionaryIDs.C_Charge.BANK.id, true);
			MCost cost1Asi = MCost.get(product, asi.get_ID(), as, 0, ce1.getM_CostElement_ID(), getTrxName());
			cost1Asi.setCurrentCostPrice(new BigDecimal("3.00"));
			cost1Asi.saveEx();
			MCost cost1Zero = MCost.get(product, 0, as, 0, ce1.getM_CostElement_ID(), getTrxName());
			cost1Zero.setPercent(10);
			cost1Zero.saveEx();

			// Cost Element 2: 10% on ASI-specific row + fixed 3.00 on ASI=0 row
			MCostElement ce2 = createManualCostElement("BatchLot_Mix2", MCostElement.COSTELEMENTTYPE_Overhead, DictionaryIDs.C_Charge.COMMISSIONS.id, true);
			MCost cost2Asi = MCost.get(product, asi.get_ID(), as, 0, ce2.getM_CostElement_ID(), getTrxName());
			cost2Asi.setPercent(10);
			cost2Asi.saveEx();
			MCost cost2Zero = MCost.get(product, 0, as, 0, ce2.getM_CostElement_ID(), getTrxName());
			cost2Zero.setCurrentCostPrice(new BigDecimal("3.00"));
			cost2Zero.saveEx();

			// At qty = 2 and material cost = 20.00:
			// fixed = 3.00 * 2 = 6.00, percent = 20.00 * 10% = 2.00 -> consolidated = 8.00 (not 8.60)
			ManualCost[] manualCosts = MCost.getManualCosts(product, asi.get_ID(), as, getAD_Org_ID(),
					new BigDecimal("20.00"), new BigDecimal("2"), getTrxName());
			assertEquals(2, manualCosts.length, "Expected 2 consolidated ManualCost entries");

			Map<Integer, BigDecimal> amtByCE = new HashMap<>();
			for (ManualCost mc : manualCosts)
				amtByCE.put(mc.getCostElement().getM_CostElement_ID(), mc.getAmount());

			assertEquals(0, new BigDecimal("8.00").compareTo(amtByCE.get(ce1.getM_CostElement_ID())),
					"Expected 8.00 for lot-fixed + ASI0-percent, got " + amtByCE.get(ce1.getM_CostElement_ID()));
			assertEquals(0, new BigDecimal("8.00").compareTo(amtByCE.get(ce2.getM_CostElement_ID())),
					"Expected 8.00 for lot-percent + ASI0-fixed, got " + amtByCE.get(ce2.getM_CostElement_ID()));
		}
		finally
		{
			CacheMgt.get().reset(MProductCategoryAcct.Table_Name);
		}
	}

	@Test
	public void testShipmentRepostRemovesStaleManualCostDetail()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod());
		Timestamp today = TimeUtil.getDay(getLoginDate());

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProduct product = createTestProduct("testShipRepostStaleManualCost", today);
			mockProductGet(mockedProduct, product);
			receiveProductViaPO(product, BigDecimal.TEN, new BigDecimal("10.00"), today);

			MCostElement ce = createManualCostElement("Repost_Burden", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, DictionaryIDs.C_Charge.BANK.id, true);
			MCost ceCost = createOrUpdateCost(product, as, ce, new BigDecimal("3.75"), 0);

			MOrder so = new MOrder(Env.getCtx(), 0, getTrxName());
			so.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.JOE_BLOCK.id));
			so.setIsSOTrx(true);
			so.setC_DocTypeTarget_ID(MOrder.DocSubTypeSO_Standard);
			so.setSalesRep_ID(DictionaryIDs.AD_User.GARDEN_ADMIN.id);
			so.setDateOrdered(today);
			so.setDatePromised(today);
			so.saveEx();

			MOrderLine soLine = new MOrderLine(so);
			soLine.setLine(10);
			soLine.setProduct(product);
			soLine.setQty(new BigDecimal("2"));
			soLine.setPrice(new BigDecimal("50.00"));
			soLine.saveEx();

			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(so, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			so.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, so.getDocStatus());

			MInOut shipment = new MInOut(so, DictionaryIDs.C_DocType.MM_SHIPMENT.id, today);
			shipment.saveEx();
			MInOutLine shipLine = new MInOutLine(shipment);
			shipLine.setOrderLine(soLine, DictionaryIDs.M_Locator.HQ.id, new BigDecimal("2"));
			shipLine.setQty(new BigDecimal("2"));
			shipLine.saveEx();

			info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			shipment.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, shipment.getDocStatus());

			String err = DocumentEngine.postImmediate(Env.getCtx(), shipment.getAD_Client_ID(), MInOut.Table_ID, shipment.get_ID(), false, getTrxName());
			assertNull(err, "Initial shipment posting failed: " + err);

			List<MManualCostDetail> mcds = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(),
					MInOut.Table_ID, shipment.get_ID(), shipLine.get_ID(), getTrxName());
			assertEquals(1, mcds.size(), "Expected 1 MManualCostDetail row after initial posting");
			assertEquals(0, new BigDecimal("7.50").compareTo(mcds.get(0).getAmt()));

			// Zero the manual cost rate and repost: stale MManualCostDetail must be deleted
			ceCost.setCurrentCostPrice(BigDecimal.ZERO);
			ceCost.saveEx();

			err = DocumentEngine.postImmediate(Env.getCtx(), shipment.getAD_Client_ID(), MInOut.Table_ID, shipment.get_ID(), true, getTrxName());
			assertNull(err, "Shipment repost after zeroing manual cost failed: " + err);

			mcds = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(),
					MInOut.Table_ID, shipment.get_ID(), shipLine.get_ID(), getTrxName());
			assertTrue(mcds.isEmpty(), "Repost with zero manual cost must remove stale MManualCostDetail rows");

			List<MFactAcct> facts = MFactAcct.createRecordIdQuery(MInOut.Table_ID, shipment.get_ID(), as.get_ID(), getTrxName()).list();
			assertFactBalanced(facts);
			assertEquals(2, facts.size(), "Expected only CoGS DR 20.00 and Asset CR 20.00 after zeroing manual cost");

			ProductCost pc = new ProductCost(Env.getCtx(), product.get_ID(), 0, getTrxName());
			MAccount cogsAcct = pc.getAccount(ProductCost.ACCTTYPE_P_Cogs, as);
			MAccount assetAcct = pc.getAccount(ProductCost.ACCTTYPE_P_Asset, as);
			boolean foundCogs = false, foundAsset = false;
			for (MFactAcct fa : facts)
			{
				if (fa.getAccount_ID() == cogsAcct.getAccount_ID())
				{
					foundCogs = true;
					assertEquals(0, new BigDecimal("20.00").compareTo(fa.getAmtAcctDr()), "Reposted CoGS DR mismatch");
					assertEquals(0, fa.getAmtAcctCr().signum(), "Reposted CoGS CR must be zero");
				}
				else if (fa.getAccount_ID() == assetAcct.getAccount_ID())
				{
					foundAsset = true;
					assertEquals(0, new BigDecimal("20.00").compareTo(fa.getAmtAcctCr()), "Reposted Asset CR mismatch");
					assertEquals(0, fa.getAmtAcctDr().signum(), "Reposted Asset DR must be zero");
				}
			}
			assertTrue(foundCogs && foundAsset, "Missing expected CoGS/Asset entries after repost");
		}
	}

	private ProcessInfo runFactAcctReset(int tableId, Timestamp dateFrom, Timestamp dateTo)
	{
		return runFactAcctReset(tableId, dateFrom, dateTo, false);
	}

	private ProcessInfo runFactAcctReset(int tableId, Timestamp dateFrom, Timestamp dateTo, boolean alsoWithoutPostings)
	{
		MProcess process = MProcess.get(Env.getCtx(), DictionaryIDs.AD_Process.FACT_ACCT_RESET.id);
		ProcessInfo pi = new ProcessInfo(process.getName(), process.get_ID());
		pi.setAD_Client_ID(getAD_Client_ID());
		pi.setAD_User_ID(getAD_User_ID());
		pi.setTransactionName(getTrxName());
		pi.setParameter(new ProcessInfoParameter[] {
			new ProcessInfoParameter("AD_Client_ID", BigDecimal.valueOf(getAD_Client_ID()), null, null, null),
			new ProcessInfoParameter("AD_Table_ID", BigDecimal.valueOf(tableId), null, null, null),
			new ProcessInfoParameter("DeletePosting", "Y", null, null, null),
			new ProcessInfoParameter("DateAcct", dateFrom, dateTo, null, null),
			new ProcessInfoParameter("AlsoWithoutPostings", alsoWithoutPostings ? "Y" : "N", null, null, null)
		});
		ServerProcessCtl.process(pi, getTrx(), false);
		return pi;
	}

	private MInOut createAndPostTestShipment(MProduct product, Timestamp date, BigDecimal qty)
	{
		MOrder so = new MOrder(Env.getCtx(), 0, getTrxName());
		so.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.JOE_BLOCK.id));
		so.setIsSOTrx(true);
		so.setC_DocTypeTarget_ID(MOrder.DocSubTypeSO_Standard);
		so.setSalesRep_ID(DictionaryIDs.AD_User.GARDEN_ADMIN.id);
		so.setDateOrdered(date);
		so.setDatePromised(date);
		so.saveEx();

		MOrderLine soLine = new MOrderLine(so);
		soLine.setLine(10);
		soLine.setProduct(product);
		soLine.setQty(qty);
		soLine.setPrice(new BigDecimal("50.00"));
		soLine.saveEx();

		ProcessInfo info = MWorkflow.runDocumentActionWorkflow(so, DocAction.ACTION_Complete);
		assertFalse(info.isError(), info.getSummary());
		so.load(getTrxName());
		assertEquals(DocAction.STATUS_Completed, so.getDocStatus());

		MInOut shipment = new MInOut(so, DictionaryIDs.C_DocType.MM_SHIPMENT.id, date);
		shipment.saveEx();
		MInOutLine shipLine = new MInOutLine(shipment);
		shipLine.setOrderLine(soLine, DictionaryIDs.M_Locator.HQ.id, qty);
		shipLine.setQty(qty);
		shipLine.saveEx();

		info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Complete);
		assertFalse(info.isError(), info.getSummary());
		shipment.load(getTrxName());
		assertEquals(DocAction.STATUS_Completed, shipment.getDocStatus());

		String err = DocumentEngine.postImmediate(Env.getCtx(), shipment.getAD_Client_ID(), MInOut.Table_ID, shipment.get_ID(), false, getTrxName());
		assertNull(err, "Shipment posting failed: " + err);
		shipment.load(getTrxName());
		assertTrue(shipment.isPosted(), "Shipment should be posted");
		return shipment;
	}

	@Test
	public void testFactAcctResetDeletesManualCostDetail()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod());
		Timestamp today = TimeUtil.getDay(getLoginDate());
		Timestamp yesterday = TimeUtil.addDays(today, -1);

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProduct product = createTestProduct("testFactAcctResetMC", today);
			mockProductGet(mockedProduct, product);
			receiveProductViaPO(product, BigDecimal.TEN, new BigDecimal("10.00"), today);

			MCostElement ce = createManualCostElement("Reset_Burden", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, DictionaryIDs.C_Charge.BANK.id, true);
			createOrUpdateCost(product, as, ce, new BigDecimal("3.75"), 0);

			MOrder so = new MOrder(Env.getCtx(), 0, getTrxName());
			so.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.JOE_BLOCK.id));
			so.setIsSOTrx(true);
			so.setC_DocTypeTarget_ID(MOrder.DocSubTypeSO_Standard);
			so.setSalesRep_ID(DictionaryIDs.AD_User.GARDEN_ADMIN.id);
			so.setDateOrdered(today);
			so.setDatePromised(today);
			so.saveEx();

			MOrderLine soLine = new MOrderLine(so);
			soLine.setLine(10);
			soLine.setProduct(product);
			soLine.setQty(new BigDecimal("2"));
			soLine.setPrice(new BigDecimal("50.00"));
			soLine.saveEx();

			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(so, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			so.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, so.getDocStatus());

			MInOut shipment = new MInOut(so, DictionaryIDs.C_DocType.MM_SHIPMENT.id, today);
			shipment.saveEx();
			MInOutLine shipLine = new MInOutLine(shipment);
			shipLine.setOrderLine(soLine, DictionaryIDs.M_Locator.HQ.id, new BigDecimal("2"));
			shipLine.setQty(new BigDecimal("2"));
			shipLine.saveEx();

			info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			shipment.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, shipment.getDocStatus());

			String err = DocumentEngine.postImmediate(Env.getCtx(), shipment.getAD_Client_ID(), MInOut.Table_ID, shipment.get_ID(), false, getTrxName());
			assertNull(err, "Shipment posting failed: " + err);

			assertEquals(3, MFactAcct.createRecordIdQuery(MInOut.Table_ID, shipment.get_ID(), as.get_ID(), getTrxName()).list().size());
			List<MManualCostDetail> mcds = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(),
					MInOut.Table_ID, shipment.get_ID(), shipLine.get_ID(), getTrxName());
			assertEquals(1, mcds.size());
			assertEquals(0, new BigDecimal("7.50").compareTo(mcds.get(0).getAmt()));

			// Resetting an unrelated date range must leave both Fact_Acct and MManualCostDetail intact
			ProcessInfo piOther = runFactAcctReset(MInOut.Table_ID, yesterday, yesterday);
			assertFalse(piOther.isError(), piOther.getSummary());
			assertEquals(3, MFactAcct.createRecordIdQuery(MInOut.Table_ID, shipment.get_ID(), as.get_ID(), getTrxName()).list().size(),
					"Fact_Acct outside reset date range must remain intact");
			mcds = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(),
					MInOut.Table_ID, shipment.get_ID(), shipLine.get_ID(), getTrxName());
			assertEquals(1, mcds.size(), "MManualCostDetail must remain when its Fact_Acct remains");
			assertEquals(0, new BigDecimal("7.50").compareTo(mcds.get(0).getAmt()));

			// Resetting today's date range must delete both Fact_Acct and MManualCostDetail
			ProcessInfo pi = runFactAcctReset(MInOut.Table_ID, today, today);
			assertFalse(pi.isError(), pi.getSummary());

			shipment.load(getTrxName());
			assertFalse(shipment.isPosted(), "Shipment Posted flag should be reset to N");
			assertTrue(MFactAcct.createRecordIdQuery(MInOut.Table_ID, shipment.get_ID(), as.get_ID(), getTrxName()).list().isEmpty(),
					"Fact_Acct rows must be deleted by FactAcctReset");
			mcds = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(),
					MInOut.Table_ID, shipment.get_ID(), shipLine.get_ID(), getTrxName());
			assertTrue(mcds.isEmpty(), "MManualCostDetail rows must be deleted when their Fact_Acct rows are deleted");
		}
	}

	@Test
	public void testFactAcctResetPropagatesFailure()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod());
		Timestamp today = TimeUtil.getDay(getLoginDate());

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProduct product = createTestProduct("testFactAcctResetFail", today);
			mockProductGet(mockedProduct, product);
			receiveProductViaPO(product, BigDecimal.TEN, new BigDecimal("10.00"), today);

			MCostElement ce = createManualCostElement("ResetFail_Burden", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, DictionaryIDs.C_Charge.BANK.id, true);
			createOrUpdateCost(product, as, ce, new BigDecimal("3.75"), 0);

			MOrder so = new MOrder(Env.getCtx(), 0, getTrxName());
			so.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.JOE_BLOCK.id));
			so.setIsSOTrx(true);
			so.setC_DocTypeTarget_ID(MOrder.DocSubTypeSO_Standard);
			so.setSalesRep_ID(DictionaryIDs.AD_User.GARDEN_ADMIN.id);
			so.setDateOrdered(today);
			so.setDatePromised(today);
			so.saveEx();

			MOrderLine soLine = new MOrderLine(so);
			soLine.setLine(10);
			soLine.setProduct(product);
			soLine.setQty(new BigDecimal("2"));
			soLine.setPrice(new BigDecimal("50.00"));
			soLine.saveEx();

			ProcessInfo info = MWorkflow.runDocumentActionWorkflow(so, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			so.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, so.getDocStatus());

			MInOut shipment = new MInOut(so, DictionaryIDs.C_DocType.MM_SHIPMENT.id, today);
			shipment.saveEx();
			MInOutLine shipLine = new MInOutLine(shipment);
			shipLine.setOrderLine(soLine, DictionaryIDs.M_Locator.HQ.id, new BigDecimal("2"));
			shipLine.setQty(new BigDecimal("2"));
			shipLine.saveEx();

			info = MWorkflow.runDocumentActionWorkflow(shipment, DocAction.ACTION_Complete);
			assertFalse(info.isError(), info.getSummary());
			shipment.load(getTrxName());
			assertEquals(DocAction.STATUS_Completed, shipment.getDocStatus());

			String err = DocumentEngine.postImmediate(Env.getCtx(), shipment.getAD_Client_ID(), MInOut.Table_ID, shipment.get_ID(), false, getTrxName());
			assertNull(err, "Shipment posting failed: " + err);

			assertEquals(3, MFactAcct.createRecordIdQuery(MInOut.Table_ID, shipment.get_ID(), as.get_ID(), getTrxName()).list().size());
			List<MManualCostDetail> mcds = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(),
					MInOut.Table_ID, shipment.get_ID(), shipLine.get_ID(), getTrxName());
			assertEquals(1, mcds.size());
			assertEquals(0, new BigDecimal("7.50").compareTo(mcds.get(0).getAmt()));

			ProcessInfo pi;
			try (MockedStatic<DB> mockedDB = mockStatic(DB.class, org.mockito.Mockito.CALLS_REAL_METHODS))
			{
				mockedDB.when(() -> DB.executeUpdateEx(argThat(s -> s != null && s.startsWith("DELETE FROM Fact_Acct")), eq(getTrxName())))
						.thenThrow(new DBException("Simulated Fact_Acct delete failure"));
				pi = runFactAcctReset(MInOut.Table_ID, today, today);
			}

			assertTrue(pi.isError(), "FactAcctReset must report error when Fact_Acct delete fails");
			assertTrue(pi.getSummary() != null && pi.getSummary().contains("Simulated Fact_Acct delete failure"),
					"Unexpected error summary: " + pi.getSummary());
			assertEquals(3, MFactAcct.createRecordIdQuery(MInOut.Table_ID, shipment.get_ID(), as.get_ID(), getTrxName()).list().size(),
					"Fact_Acct rows must remain after failed delete");
			mcds = MManualCostDetail.getByLine(Env.getCtx(), as.get_ID(),
					MInOut.Table_ID, shipment.get_ID(), shipLine.get_ID(), getTrxName());
			assertEquals(1, mcds.size(), "MManualCostDetail must not be deleted before Fact_Acct delete succeeds");
			assertEquals(0, new BigDecimal("7.50").compareTo(mcds.get(0).getAmt()));
		}
	}

	@Test
	public void testFactAcctResetPreservesManualCostDetailOutsideScope()
	{
		MClient client = MClient.get(Env.getCtx());
		MAcctSchema as = client.getAcctSchema();
		assertEquals(MCostElement.COSTINGMETHOD_AveragePO, as.getCostingMethod());
		Timestamp today = TimeUtil.getDay(getLoginDate());

		MPeriod openPeriod = MPeriod.get(Env.getCtx(), today, getAD_Org_ID(), getTrxName());
		assertNotNull(openPeriod, "Expected an accounting period for today");
		MPeriod closedPeriod = new Query(Env.getCtx(), MPeriod.Table_Name, "C_Year_ID=? AND C_Period_ID<>?", getTrxName())
				.setParameters(openPeriod.getC_Year_ID(), openPeriod.getC_Period_ID())
				.setOrderBy("StartDate DESC")
				.first();
		assertNotNull(closedPeriod, "Expected another accounting period in the same fiscal year");
		Timestamp closedDate = TimeUtil.getDay(closedPeriod.getStartDate());

		try (MockedStatic<MProduct> mockedProduct = mockStatic(MProduct.class, org.mockito.Mockito.CALLS_REAL_METHODS))
		{
			MProduct product = createTestProduct("testFactAcctResetScopeMC", today);
			mockProductGet(mockedProduct, product);
			receiveProductViaPO(product, new BigDecimal("20"), new BigDecimal("10.00"), today);

			MCostElement ce = createManualCostElement("ResetScope_Burden", MCostElement.COSTELEMENTTYPE_BurdenMOverhead, DictionaryIDs.C_Charge.BANK.id, true);
			createOrUpdateCost(product, as, ce, new BigDecimal("3.75"), 0);

			// 1. Closed-period shipment with no Fact_Acct rows (Posted='Y', M_ManualCostDetail present)
			MInOut closedNoFactShip = createAndPostTestShipment(product, today, new BigDecimal("2"));
			DB.executeUpdateEx("DELETE FROM Fact_Acct WHERE AD_Table_ID=? AND Record_ID=?",
					new Object[] { MInOut.Table_ID, closedNoFactShip.get_ID() }, getTrxName());
			DB.executeUpdateEx("UPDATE M_InOut SET DateAcct=?, MovementDate=? WHERE M_InOut_ID=?",
					new Object[] { closedDate, closedDate, closedNoFactShip.get_ID() }, getTrxName());
			DB.executeUpdateEx("UPDATE M_ManualCostDetail SET DateAcct=? WHERE AD_Table_ID=? AND Record_ID=?",
					new Object[] { closedDate, MInOut.Table_ID, closedNoFactShip.get_ID() }, getTrxName());

			// 2. Open-period shipment with Fact_Acct rows (contributes deleted > 0)
			MInOut openWithFactShip = createAndPostTestShipment(product, today, new BigDecimal("2"));

			// 3. Open-period shipment with no Fact_Acct rows (Posted='Y', M_ManualCostDetail present)
			MInOut openNoFactShip = createAndPostTestShipment(product, today, new BigDecimal("2"));
			DB.executeUpdateEx("DELETE FROM Fact_Acct WHERE AD_Table_ID=? AND Record_ID=?",
					new Object[] { MInOut.Table_ID, openNoFactShip.get_ID() }, getTrxName());

			// Set openPeriod open and closedPeriod closed for Material Delivery / Receipt within this transaction
			DB.executeUpdateEx("UPDATE C_PeriodControl SET PeriodStatus=? WHERE C_Period_ID=? AND DocBaseType IN (?,?)",
					new Object[] { MPeriodControl.PERIODSTATUS_Open, openPeriod.getC_Period_ID(),
							MPeriodControl.DOCBASETYPE_MaterialDelivery, MPeriodControl.DOCBASETYPE_MaterialReceipt },
					getTrxName());
			DB.executeUpdateEx("UPDATE C_PeriodControl SET PeriodStatus=? WHERE C_Period_ID=? AND DocBaseType IN (?,?)",
					new Object[] { MPeriodControl.PERIODSTATUS_Closed, closedPeriod.getC_Period_ID(),
							MPeriodControl.DOCBASETYPE_MaterialDelivery, MPeriodControl.DOCBASETYPE_MaterialReceipt },
					getTrxName());

			MAcctSchema manualPeriodAs = MAcctSchema.getCopy(Env.getCtx(), as.get_ID(), getTrxName());
			manualPeriodAs.setAutoPeriodControl(false);

			Timestamp dateFrom = closedDate.before(today) ? closedDate : today;
			Timestamp dateTo = closedDate.after(today) ? closedDate : today;

			try (MockedStatic<MAcctSchema> mockedAcctSchema = mockStatic(MAcctSchema.class, org.mockito.Mockito.CALLS_REAL_METHODS))
			{
				mockedAcctSchema.when(() -> MAcctSchema.getCopy(any(Properties.class), eq(as.get_ID()), any()))
						.thenReturn(manualPeriodAs);

				// First reset with AlsoWithoutPostings=false:
				// openWithFactShip is reset (deleted > 0), while closedNoFactShip and openNoFactShip must keep their manual details.
				ProcessInfo pi1 = runFactAcctReset(MInOut.Table_ID, dateFrom, dateTo, false);
				assertFalse(pi1.isError(), pi1.getSummary());

				openWithFactShip.load(getTrxName());
				assertFalse(openWithFactShip.isPosted(), "Open-period shipment with Fact_Acct must be reset");
				assertTrue(MFactAcct.createRecordIdQuery(MInOut.Table_ID, openWithFactShip.get_ID(), as.get_ID(), getTrxName()).list().isEmpty(),
						"Open-period shipment Fact_Acct rows must be deleted");
				assertTrue(MManualCostDetail.getByRecord(Env.getCtx(), as.get_ID(), MInOut.Table_ID, openWithFactShip.get_ID(), getTrxName()).isEmpty(),
						"Open-period shipment M_ManualCostDetail must be deleted");

				closedNoFactShip.load(getTrxName());
				assertTrue(closedNoFactShip.isPosted(), "Closed-period shipment without facts must stay posted");
				List<MManualCostDetail> closedMcds = MManualCostDetail.getByRecord(Env.getCtx(), as.get_ID(),
						MInOut.Table_ID, closedNoFactShip.get_ID(), getTrxName());
				assertEquals(1, closedMcds.size(), "Closed-period shipment M_ManualCostDetail must be preserved when another doc is deleted");
				assertEquals(DictionaryIDs.C_Charge.BANK.id, closedMcds.get(0).getC_Charge_ID());
				assertEquals(0, new BigDecimal("7.50").compareTo(closedMcds.get(0).getAmt()));

				openNoFactShip.load(getTrxName());
				assertTrue(openNoFactShip.isPosted(), "Open-period shipment without facts must stay posted when AlsoWithoutPostings=false");
				List<MManualCostDetail> openNoFactMcds = MManualCostDetail.getByRecord(Env.getCtx(), as.get_ID(),
						MInOut.Table_ID, openNoFactShip.get_ID(), getTrxName());
				assertEquals(1, openNoFactMcds.size(), "Open-period shipment M_ManualCostDetail must be preserved when AlsoWithoutPostings=false");
				assertEquals(0, new BigDecimal("7.50").compareTo(openNoFactMcds.get(0).getAmt()));

				// Second reset with AlsoWithoutPostings=true:
				// openNoFactShip is reset and its manual details deleted; closedNoFactShip stays posted and keeps its manual details.
				ProcessInfo pi2 = runFactAcctReset(MInOut.Table_ID, dateFrom, dateTo, true);
				assertFalse(pi2.isError(), pi2.getSummary());

				closedNoFactShip.load(getTrxName());
				assertTrue(closedNoFactShip.isPosted(), "Closed-period shipment without facts must remain posted even with AlsoWithoutPostings=true");
				closedMcds = MManualCostDetail.getByRecord(Env.getCtx(), as.get_ID(),
						MInOut.Table_ID, closedNoFactShip.get_ID(), getTrxName());
				assertEquals(1, closedMcds.size(), "Closed-period shipment M_ManualCostDetail must be preserved with AlsoWithoutPostings=true");
				assertEquals(DictionaryIDs.C_Charge.BANK.id, closedMcds.get(0).getC_Charge_ID());
				assertEquals(0, new BigDecimal("7.50").compareTo(closedMcds.get(0).getAmt()));

				openNoFactShip.load(getTrxName());
				assertFalse(openNoFactShip.isPosted(), "Open-period shipment without facts must be reset when AlsoWithoutPostings=true");
				openNoFactMcds = MManualCostDetail.getByRecord(Env.getCtx(), as.get_ID(),
						MInOut.Table_ID, openNoFactShip.get_ID(), getTrxName());
				assertTrue(openNoFactMcds.isEmpty(), "Open-period shipment M_ManualCostDetail must be deleted when reset by AlsoWithoutPostings=true");
			}
		}
	}
}

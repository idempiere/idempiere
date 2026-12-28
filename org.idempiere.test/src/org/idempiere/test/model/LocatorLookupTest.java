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
package org.idempiere.test.model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Dictionary;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.function.IntUnaryOperator;
import java.util.function.UnaryOperator;

import org.adempiere.base.Core;
import org.adempiere.base.ILocatorLookup;
import org.adempiere.base.LocatorLookupRequest;
import org.compiere.model.MBPartner;
import org.compiere.model.MInOut;
import org.compiere.model.MInOutLine;
import org.compiere.model.MLocator;
import org.compiere.model.MMovementLine;
import org.compiere.model.MOrder;
import org.compiere.model.MOrderLine;
import org.compiere.model.MPInstance;
import org.compiere.model.MPriceList;
import org.compiere.model.MProduct;
import org.compiere.model.MProductPO;
import org.compiere.model.MProductPrice;
import org.compiere.model.MProduction;
import org.compiere.model.MProductionLine;
import org.compiere.model.MProductionPlan;
import org.compiere.model.MProject;
import org.compiere.model.MProjectIssue;
import org.compiere.model.MReplenish;
import org.compiere.model.MStorageOnHand;
import org.compiere.model.MTimeExpense;
import org.compiere.model.MTimeExpenseLine;
import org.compiere.model.MWarehouse;
import org.compiere.model.PO;
import org.compiere.model.Query;
import org.compiere.process.DocAction;
import org.compiere.process.ProcessCall;
import org.compiere.process.ProcessInfo;
import org.compiere.process.ProcessInfoParameter;
import org.compiere.process.ServerProcessCtl;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.TimeUtil;
import org.compiere.wf.MWorkflow;
import org.eevolution.model.MPPProductBOM;
import org.eevolution.model.MPPProductBOMLine;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.idempiere.test.TestActivator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.osgi.framework.Constants;
import org.osgi.framework.ServiceRegistration;

/**
 * Tests for {@link ILocatorLookup} (IDEMPIERE-7272).<br/>
 * Product with a quantity of 5 on each of 3 locators of the HQ warehouse: L1, L2, L3 in the order of the material policy.
 */
public class LocatorLookupTest extends AbstractTestCase {

	private static final int PROCESS_M_INOUT_GENERATE_MANUAL = 199;
	private static final int PROCESS_REPLENISH_REPORT_PRODUCTION = 53267;
	private static final int PROCESS_PROJECT_ISSUE = 224;

	private static final int FILTER_RANKING = 200;
	private static final int SORT_RANKING = 100;

	private final List<ServiceRegistration<?>> registrations = new ArrayList<>();
	private final List<LocatorLookupRequest> requests = Collections.synchronizedList(new ArrayList<>());
	private final List<MPInstance> instances = new ArrayList<>();
	private MockedStatic<MProduct> productMock;
	private MockedStatic<MLocator> locatorMock;
	private MProduct product;
	private int L1;
	private int L2;
	private int L3;

	@BeforeEach
	public void setup() {
		// records of the test transaction are not visible to the cached getters
		productMock = mockStatic(MProduct.class, Mockito.CALLS_REAL_METHODS);
		locatorMock = mockStatic(MLocator.class, Mockito.CALLS_REAL_METHODS);
		L1 = createLocator("L1", 30);
		L2 = createLocator("L2", 20);
		L3 = createLocator("L3", 10);
		product = createProduct("LocatorLookupTest", false);
		addStock(product, L1, L2, L3);
	}

	@AfterEach
	public void cleanup() {
		registrations.forEach(ServiceRegistration::unregister);
		registrations.clear();
		if (locatorMock != null)
			locatorMock.close();
		if (productMock != null)
			productMock.close();
		// process instances are saved outside of the test transaction, which must release its locks first
		rollback();
		instances.forEach(instance -> instance.deleteEx(true));
		instances.clear();
	}

	@Test
	public void testNoLookupReturnsInput() {
		MStorageOnHand[] storages = getStorages();
		LocatorLookupRequest request = newRequest(product.get_ID());
		assertSame(storages, Core.getLocatorLookup().getStorages(storages, request));
		assertEquals(L2, Core.getLocatorLookup().getLocator(L2, request));
	}

	@Test
	public void testChain() {
		LocatorLookupRequest request = newRequest(product.get_ID());
		// registered in reverse order of the ranking
		register(SORT_RANKING, this::reverseInPlace, id -> id * 10);
		register(FILTER_RANKING, s -> without(s, L3), id -> id + 1);
		register(FILTER_RANKING + 100, s -> null, id -> id);

		MStorageOnHand[] storages = getStorages();
		MStorageOnHand[] input = storages.clone();
		MStorageOnHand[] result = Core.getLocatorLookup().getStorages(storages, request);
		assertArrayEquals(new MStorageOnHand[] {input[1], input[0]}, result, "Filter and order not both applied");
		assertSame(input[1], result[0], "Not the same instance");
		assertArrayEquals(input, storages, "Array of the caller changed");
		assertEquals(20, Core.getLocatorLookup().getLocator(1, request), "Not called in ranking order");

		assertEquals(1, Core.getLocatorLookup().getLocator(1, newRequest(0)), "Called without a product");

		registrations.remove(0).unregister();
		assertEquals(2, Core.getLocatorLookup().getLocator(1, request), "Unregistered lookup still called");
	}

	@ParameterizedTest
	@ValueSource(strings = {MOrder.DELIVERYRULE_Availability, MOrder.DELIVERYRULE_CompleteLine, MOrder.DELIVERYRULE_CompleteOrder})
	public void testGenerateShipments(String deliveryRule) {
		assertEquals(List.of(pick(L1, 5), pick(L2, 3)), generateShipment(createOrder(deliveryRule, 8)));

		register(SORT_RANKING, this::reverseInPlace, null);
		MOrder order = createOrder(deliveryRule, 8);
		assertEquals(List.of(pick(L3, 5), pick(L2, 3)), generateShipment(order));
		LocatorLookupRequest request = requests.get(0);
		assertEquals(LocatorLookupRequest.PURPOSE_SHIPMENT, request.getPurpose());
		assertEquals(order.getLines()[0].get_ID(), request.getSource().get_ID());
		assertEquals(DictionaryIDs.M_Warehouse.HQ.id, request.getM_Warehouse_ID());
		assertEquals(8, request.getQty().intValue());
		assertEquals(getTrxName(), request.getTrxName());

		register(FILTER_RANKING, s -> without(s, L3), null);
		assertEquals(List.of(pick(L2, 5), pick(L1, 3)), generateShipment(createOrder(deliveryRule, 8)));
	}

	@Test
	public void testGenerateShipmentsTakesNothingTwice() {
		register(SORT_RANKING, this::reverseInPlace, null);
		assertEquals(List.of(pick(L3, 5), pick(L2, 3), pick(L2, 2), pick(L1, 2)),
				generateShipment(createOrder(MOrder.DELIVERYRULE_Availability, 8, 4)));
	}

	@Test
	public void testGenerateShipmentsAsksForEachOrderLine() {
		// lines of the same product share the cached storages, but not the result of the lookup
		MOrder order = createOrder(MOrder.DELIVERYRULE_Availability, 2, 2);
		int firstLine = order.getLines()[0].get_ID();
		register(new ILocatorLookup() {
			@Override
			public MStorageOnHand[] getStorages(MStorageOnHand[] storages, LocatorLookupRequest request) {
				if (request.getM_Product_ID() != product.get_ID())
					return storages;
				return request.getSource().get_ID() == firstLine ? without(storages, L1) : reverseInPlace(storages);
			}
		}, SORT_RANKING);
		assertEquals(List.of(pick(L2, 2), pick(L3, 2)), generateShipment(order));
	}

	@Test
	public void testGenerateShipmentsHeldStockIsNotAvailable() {
		register(FILTER_RANKING, s -> without(s, L3), null);
		assertEquals(List.of(pick(L1, 5), pick(L2, 5)), generateShipment(createOrder(MOrder.DELIVERYRULE_Availability, 12)));
		assertEquals(List.of(), generateShipment(createOrder(MOrder.DELIVERYRULE_CompleteOrder, 12)));
	}

	@Test
	public void testCompleteOrderWithDifferentStoragesForEachLine() {
		MOrder order = createOrder(MOrder.DELIVERYRULE_CompleteOrder, 8, 5);
		int firstLine = order.getLines()[0].get_ID();
		register(new ILocatorLookup() {
			@Override
			public MStorageOnHand[] getStorages(MStorageOnHand[] storages, LocatorLookupRequest request) {
				if (request.getM_Product_ID() != product.get_ID())
					return storages;
				return without(storages, request.getSource().get_ID() == firstLine ? L3 : L2);
			}
		}, SORT_RANKING);
		assertEquals(List.of(pick(L1, 5), pick(L2, 3), pick(L3, 5)), generateShipment(order));
	}

	@Test
	public void testFailedCompleteOrderReleasesStock() {
		register(SORT_RANKING, this::reverseInPlace, null);
		// 8 of the first line are available, 12 of the second line are not
		MOrder failed = createOrder(MOrder.DELIVERYRULE_CompleteOrder, 8, 12);
		MOrder next = createOrder(MOrder.DELIVERYRULE_CompleteOrder, 10);
		assertEquals(List.of(pick(L3, 5), pick(L2, 5)), generateShipment(failed, next));
		assertEquals(0, new Query(Env.getCtx(), MInOut.Table_Name, "C_Order_ID=?", getTrxName()).setParameters(failed.get_ID()).count());
	}

	@Test
	public void testCompleteOrderWithNegativeQuantity() {
		assertTrue(MStorageOnHand.add(Env.getCtx(), L1, product.get_ID(), 0, new BigDecimal("-10"), TimeUtil.getDay(null), getTrxName()));
		MOrder order = createOrder(MOrder.DELIVERYRULE_CompleteOrder, -6, 6);
		int firstLine = order.getLines()[0].get_ID();
		register(new ILocatorLookup() {
			@Override
			public MStorageOnHand[] getStorages(MStorageOnHand[] storages, LocatorLookupRequest request) {
				if (request.getM_Product_ID() != product.get_ID())
					return storages;
				MStorageOnHand[] result = without(storages, L3);
				return request.getSource().get_ID() == firstLine ? result : without(result, L1);
			}
		}, SORT_RANKING);
		// L1 is negative, so the returned quantity goes to L2
		assertEquals(List.of(pick(L2, -6), pick(L2, 6)), generateShipment(order));
	}

	@Test
	public void testShipmentCreateFromWithoutStorages() {
		MOrder order = createOrder(MOrder.DELIVERYRULE_Availability, 8);
		register(FILTER_RANKING, s -> new MStorageOnHand[0], null);
		assertNull(MInOut.createFrom(order, order.getDateOrdered(), false, true, null, false, getTrxName()), "Shipment without lines");
	}

	@Test
	public void testShipmentCreateFrom() {
		MOrder order = createOrder(MOrder.DELIVERYRULE_Availability, 8);
		register(SORT_RANKING, this::reverseInPlace, null);
		MInOut shipment = MInOut.createFrom(order, order.getDateOrdered(), false, true, null, false, getTrxName());
		assertNotNull(shipment);
		assertEquals(List.of(pick(L3, 5), pick(L2, 3)), getPicks(shipment.get_ID()));
	}

	@ParameterizedTest
	@ValueSource(strings = {"org.compiere.process.ReplenishReport", "org.compiere.process.ReplenishReportProduction"})
	public void testReplenishReport(String className) {
		MProductPO po = new MProductPO(Env.getCtx(), 0, getTrxName());
		po.setM_Product_ID(product.get_ID());
		po.setC_BPartner_ID(DictionaryIDs.C_BPartner.PATIO.id);
		po.setVendorProductNo("LocatorLookupTest");
		po.setIsCurrentVendor(true);
		po.saveEx();

		MReplenish replenish = new MReplenish(Env.getCtx(), 0, getTrxName());
		replenish.setM_Product_ID(product.get_ID());
		replenish.setM_Warehouse_ID(DictionaryIDs.M_Warehouse.STORE_CENTRAL.id);
		replenish.setReplenishType(MReplenish.REPLENISHTYPE_MaintainMaximumLevel);
		replenish.setLevel_Min(BigDecimal.ONE);
		replenish.setLevel_Max(new BigDecimal("8"));
		replenish.saveEx();

		MWarehouse store = new MWarehouse(Env.getCtx(), DictionaryIDs.M_Warehouse.STORE_CENTRAL.id, getTrxName());
		store.setM_WarehouseSource_ID(DictionaryIDs.M_Warehouse.HQ.id);
		try (MockedStatic<MWarehouse> warehouseMock = mockStatic(MWarehouse.class, Mockito.CALLS_REAL_METHODS)) {
			warehouseMock.when(() -> MWarehouse.get(any(Properties.class), eq(store.get_ID()))).thenReturn(store);

			assertEquals(List.of(pick(L1, 5), pick(L2, 3)), createReplenishMove(className));

			register(SORT_RANKING, this::reverseInPlace, null);
			assertEquals(List.of(pick(L3, 5), pick(L2, 3)), createReplenishMove(className));
			assertEquals(LocatorLookupRequest.PURPOSE_REPLENISHMENT, requests.get(0).getPurpose());
			assertEquals(DictionaryIDs.M_Warehouse.HQ.id, requests.get(0).getM_Warehouse_ID());
		}
	}

	@Test
	public void testShipmentLineWithoutLocator() {
		MOrder order = createOrder(MOrder.DELIVERYRULE_Availability, 2);
		MInOut shipment = new MInOut(order, DictionaryIDs.C_DocType.MM_SHIPMENT.id, order.getDateOrdered());
		shipment.saveEx();

		assertEquals(DictionaryIDs.M_Locator.HQ.id, saveLineWithoutLocator(shipment, order.getLines()[0]).getM_Locator_ID());
		assertEquals(L1, saveOrderLine(shipment, order.getLines()[0]).getM_Locator_ID());

		register(SORT_RANKING, null, id -> L3);
		MInOutLine line = saveLineWithoutLocator(shipment, order.getLines()[0]);
		assertEquals(L3, line.getM_Locator_ID());
		assertEquals(1, requests.size());
		assertEquals(LocatorLookupRequest.PURPOSE_DOCUMENT_LINE, requests.get(0).getPurpose());
		assertSame(line, requests.get(0).getSource());

		assertEquals(L3, saveOrderLine(shipment, order.getLines()[0]).getM_Locator_ID());
		assertEquals(2, requests.size(), "Line with a locator must not ask again");

		// a locator that is already set is kept
		line = newLine(shipment, order.getLines()[0]);
		line.setM_Locator_ID(L2);
		line.saveEx();
		assertEquals(L2, line.getM_Locator_ID());
		assertEquals(2, requests.size());

		// no answer: warehouse default
		register(SORT_RANKING - 1, null, id -> 0);
		assertEquals(DictionaryIDs.M_Locator.HQ.id, saveLineWithoutLocator(shipment, order.getLines()[0]).getM_Locator_ID());
		assertEquals(DictionaryIDs.M_Locator.HQ.id, saveOrderLine(shipment, order.getLines()[0]).getM_Locator_ID());
	}

	@Test
	public void testReceiptIsNotRouted() {
		MOrder order = new MOrder(Env.getCtx(), 0, getTrxName());
		order.setIsSOTrx(false);
		order.setC_DocTypeTarget_ID(DictionaryIDs.C_DocType.PURCHASE_ORDER.id);
		order.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.PATIO.id));
		order.saveEx();
		MOrderLine orderLine = new MOrderLine(order);
		orderLine.setProduct(product);
		orderLine.setQty(BigDecimal.ONE);
		orderLine.setPrice(BigDecimal.ONE);
		orderLine.saveEx();
		MInOut receipt = new MInOut(order, DictionaryIDs.C_DocType.MM_RECEIPT.id, order.getDateOrdered());
		receipt.saveEx();

		register(SORT_RANKING, this::reverseInPlace, id -> L3);
		assertEquals(DictionaryIDs.M_Locator.HQ.id, saveLineWithoutLocator(receipt, orderLine).getM_Locator_ID());
		saveOrderLine(receipt, orderLine);
		assertTrue(requests.isEmpty(), "Lookup called for a receipt: " + requests);
	}

	@Test
	public void testOrderThatShipsOnCompletion() {
		register(SORT_RANKING, null, id -> L3);
		MOrder order = createOrder(DictionaryIDs.C_DocType.WAREHOUSE_ORDER.id, MOrder.DELIVERYRULE_Force, product, 2);
		int M_InOut_ID = DB.getSQLValueEx(getTrxName(), "SELECT M_InOut_ID FROM M_InOut WHERE C_Order_ID=?", order.get_ID());
		assertTrue(M_InOut_ID > 0, "No shipment");
		assertEquals(List.of(pick(L3, 2)), getPicks(M_InOut_ID));
		assertEquals(LocatorLookupRequest.PURPOSE_DOCUMENT_LINE, requests.get(0).getPurpose());
	}

	@Test
	public void testProduction() {
		MProduct parent = createProduct("LocatorLookupTest Parent", true);
		int PP_Product_BOM_ID = createBOM(parent);

		assertEquals(List.of(pick(L1, 5), pick(L2, 3)), createProductionLines(parent, PP_Product_BOM_ID));
		assertEquals(List.of(pick(L1, 5), pick(L2, 3)), createProductionPlanLines(parent));

		register(SORT_RANKING, this::reverseInPlace, null);
		assertEquals(List.of(pick(L3, 5), pick(L2, 3)), createProductionLines(parent, PP_Product_BOM_ID));
		assertEquals(MProduction.Table_Name, requests.get(0).getSource().get_TableName());
		requests.clear();
		assertEquals(List.of(pick(L3, 5), pick(L2, 3)), createProductionPlanLines(parent));
		assertEquals(MProductionPlan.Table_Name, requests.get(0).getSource().get_TableName());
		assertEquals(LocatorLookupRequest.PURPOSE_PRODUCTION, requests.get(0).getPurpose());
	}

	@Test
	public void testAutoProduce() {
		MProduct parent = createProduct("LocatorLookupTest Auto", true);
		parent.setIsAutoProduce(true);
		parent.saveEx();
		createBOM(parent);
		parent.load(getTrxName());
		parent.setIsVerified(true);
		parent.saveEx();

		MOrder order = createOrder(DictionaryIDs.C_DocType.STANDARD_ORDER.id, MOrder.DELIVERYRULE_Force, parent, 1);
		MInOut shipment = new MInOut(order, DictionaryIDs.C_DocType.MM_SHIPMENT.id, order.getDateOrdered());
		shipment.saveEx();
		MInOutLine line = new MInOutLine(shipment);
		line.setC_OrderLine_ID(order.getLines()[0].get_ID());
		line.setProduct(parent);
		line.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
		line.setQty(BigDecimal.ONE);
		line.saveEx();

		register(SORT_RANKING, null, id -> L2);
		complete(shipment);
		MProduction production = new Query(Env.getCtx(), MProduction.Table_Name, "M_InOutLine_ID=?", getTrxName())
				.setParameters(line.get_ID()).first();
		assertNotNull(production, "No production");
		assertEquals(List.of(pick(L2, 1)), getComponentPicks(production.getLines()));
		assertEquals(LocatorLookupRequest.PURPOSE_PRODUCTION, requests.get(0).getPurpose());
	}

	@Test
	public void testProjectIssueFromExpense() {
		MProject project = new MProject(Env.getCtx(), 0, getTrxName());
		project.setName("LocatorLookupTest");
		project.setC_ProjectType_ID(DictionaryIDs.C_ProjectType.WORK_ORDER.id);
		project.setProjectCategory(MProject.PROJECTCATEGORY_WorkOrderJob);
		project.setC_Currency_ID(DictionaryIDs.C_Currency.USD.id);
		project.saveEx();

		MTimeExpense expense = new MTimeExpense(Env.getCtx(), 0, getTrxName());
		expense.setC_BPartner_ID(DictionaryIDs.C_BPartner.GARDEN_USER.id);
		expense.setM_PriceList_ID(DictionaryIDs.M_PriceList.STANDARD.id);
		expense.setM_Warehouse_ID(DictionaryIDs.M_Warehouse.HQ.id);
		expense.setDocStatus(DocAction.STATUS_Drafted);
		expense.setDocAction(DocAction.ACTION_Complete);
		expense.saveEx();
		MTimeExpenseLine line = new MTimeExpenseLine(Env.getCtx(), 0, getTrxName());
		line.setS_TimeExpense_ID(expense.get_ID());
		line.setDateExpense(getLoginDate());
		line.setM_Product_ID(product.get_ID());
		line.setC_UOM_ID(product.getC_UOM_ID());
		line.setC_Currency_ID(DictionaryIDs.C_Currency.USD.id);
		line.setQty(BigDecimal.ONE);
		line.setC_Project_ID(project.get_ID());
		line.saveEx();
		expense.load(getTrxName());
		expense.setProcessed(true);
		expense.saveEx();

		register(SORT_RANKING, null, id -> L3);
		runProcess(PROCESS_PROJECT_ISSUE, new PO[0],
				new ProcessInfoParameter("C_Project_ID", BigDecimal.valueOf(project.get_ID()), null, null, null),
				new ProcessInfoParameter("S_TimeExpense_ID", BigDecimal.valueOf(expense.get_ID()), null, null, null));
		MProjectIssue issue = new Query(Env.getCtx(), MProjectIssue.Table_Name, "C_Project_ID=?", getTrxName())
				.setParameters(project.get_ID()).firstOnly();
		assertEquals(L3, issue.getM_Locator_ID());
		assertEquals(LocatorLookupRequest.PURPOSE_PROJECT_ISSUE, requests.get(0).getPurpose());
		assertEquals(line.get_ID(), requests.get(0).getSource().get_ID());
	}

	// lookups

	private void register(int ranking, UnaryOperator<MStorageOnHand[]> storagesLookup, IntUnaryOperator locatorLookup) {
		register(new ILocatorLookup() {
			@Override
			public MStorageOnHand[] getStorages(MStorageOnHand[] storages, LocatorLookupRequest request) {
				if (storagesLookup == null || !isMine(request))
					return storages;
				requests.add(request);
				return storagesLookup.apply(storages);
			}

			@Override
			public int getLocator(int M_Locator_ID, LocatorLookupRequest request) {
				if (locatorLookup == null || !isMine(request))
					return M_Locator_ID;
				requests.add(request);
				return locatorLookup.applyAsInt(M_Locator_ID);
			}
		}, ranking);
	}

	private void register(ILocatorLookup lookup, int ranking) {
		Dictionary<String, Object> properties = new Hashtable<>();
		properties.put(Constants.SERVICE_RANKING, ranking);
		registrations.add(TestActivator.context.registerService(ILocatorLookup.class, lookup, properties));
	}

	/** Tests can run in parallel: only handle the product of this test. Product 0 to detect a call without a product. */
	private boolean isMine(LocatorLookupRequest request) {
		return request.getM_Warehouse_ID() == DictionaryIDs.M_Warehouse.HQ.id
				&& (request.getM_Product_ID() == product.get_ID() || request.getM_Product_ID() == 0);
	}

	private MStorageOnHand[] reverseInPlace(MStorageOnHand[] storages) {
		Collections.reverse(Arrays.asList(storages));
		return storages;
	}

	private MStorageOnHand[] without(MStorageOnHand[] storages, int M_Locator_ID) {
		return Arrays.stream(storages).filter(s -> s.getM_Locator_ID() != M_Locator_ID).toArray(MStorageOnHand[]::new);
	}

	private LocatorLookupRequest newRequest(int M_Product_ID) {
		return new LocatorLookupRequest(LocatorLookupRequest.PURPOSE_SHIPMENT, null, DictionaryIDs.M_Warehouse.HQ.id,
				M_Product_ID, 0, BigDecimal.ONE, getTrxName());
	}

	// master data

	private int createLocator(String value, int priority) {
		MLocator locator = new MLocator(Env.getCtx(), 0, getTrxName());
		locator.setM_Warehouse_ID(DictionaryIDs.M_Warehouse.HQ.id);
		locator.setValue("LocatorLookupTest " + value);
		locator.setXYZ("LocatorLookupTest", value, "0");
		locator.setPriorityNo(priority);
		locator.saveEx();
		int id = locator.get_ID();
		locatorMock.when(() -> MLocator.get(any(Properties.class), eq(id))).thenReturn(locator);
		locatorMock.when(() -> MLocator.get(any(Properties.class), eq(id), any())).thenReturn(locator);
		return id;
	}

	private MProduct createProduct(String name, boolean isBOM) {
		MProduct newProduct = new MProduct(Env.getCtx(), 0, getTrxName());
		newProduct.setName(name);
		newProduct.setIsStocked(true);
		newProduct.setIsBOM(isBOM);
		newProduct.setProductType(MProduct.PRODUCTTYPE_Item);
		newProduct.setC_UOM_ID(DictionaryIDs.C_UOM.EACH.id);
		newProduct.setM_Product_Category_ID(DictionaryIDs.M_Product_Category.STANDARD.id);
		newProduct.setC_TaxCategory_ID(DictionaryIDs.C_TaxCategory.STANDARD.id);
		newProduct.saveEx();
		int id = newProduct.get_ID();
		productMock.when(() -> MProduct.getCopy(any(Properties.class), eq(id), any())).thenReturn(newProduct);
		productMock.when(() -> MProduct.get(any(Properties.class), eq(id), any())).thenReturn(newProduct);
		productMock.when(() -> MProduct.get(any(Properties.class), eq(id))).thenReturn(newProduct);

		for (int M_PriceList_ID : new int[] {DictionaryIDs.M_PriceList.STANDARD.id, DictionaryIDs.M_PriceList.PURCHASE.id}) {
			MProductPrice price = new MProductPrice(Env.getCtx(), 0, getTrxName());
			price.setM_PriceList_Version_ID(MPriceList.get(M_PriceList_ID).getPriceListVersion(null).get_ID());
			price.setM_Product_ID(id);
			price.setPrices(BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE);
			price.saveEx();
		}
		return newProduct;
	}

	private int createBOM(MProduct parent) {
		MPPProductBOM bom = new MPPProductBOM(Env.getCtx(), 0, getTrxName());
		bom.setM_Product_ID(parent.get_ID());
		bom.setBOMType(MPPProductBOM.BOMTYPE_CurrentActive);
		bom.setBOMUse(MPPProductBOM.BOMUSE_Master);
		bom.setName(parent.getName());
		bom.saveEx();
		MPPProductBOMLine line = new MPPProductBOMLine(bom);
		line.setM_Product_ID(product.get_ID());
		line.setQtyBOM(BigDecimal.ONE);
		line.saveEx();
		return bom.get_ID();
	}

	private void addStock(MProduct stocked, int... locators) {
		Timestamp today = TimeUtil.getDay(null);
		for (int M_Locator_ID : locators)
			assertTrue(MStorageOnHand.add(Env.getCtx(), M_Locator_ID, stocked.get_ID(), 0, new BigDecimal("5"), today, getTrxName()));
	}

	private MStorageOnHand[] getStorages() {
		MStorageOnHand[] storages = MStorageOnHand.getWarehouse(Env.getCtx(), DictionaryIDs.M_Warehouse.HQ.id,
				product.get_ID(), 0, null, true, true, 0, getTrxName());
		assertArrayEquals(new int[] {L1, L2, L3}, Arrays.stream(storages).mapToInt(MStorageOnHand::getM_Locator_ID).toArray());
		return storages;
	}

	// documents

	private MOrder createOrder(String deliveryRule, int... quantities) {
		return createOrder(DictionaryIDs.C_DocType.STANDARD_ORDER.id, deliveryRule, product, quantities);
	}

	private MOrder createOrder(int C_DocType_ID, String deliveryRule, MProduct ordered, int... quantities) {
		MOrder order = new MOrder(Env.getCtx(), 0, getTrxName());
		order.setBPartner(MBPartner.get(Env.getCtx(), DictionaryIDs.C_BPartner.JOE_BLOCK.id));
		order.setC_DocTypeTarget_ID(C_DocType_ID);
		order.setM_PriceList_ID(DictionaryIDs.M_PriceList.STANDARD.id);
		order.setM_Warehouse_ID(DictionaryIDs.M_Warehouse.HQ.id);
		order.setDeliveryRule(deliveryRule);
		order.setDocStatus(DocAction.STATUS_Drafted);
		order.setDocAction(DocAction.ACTION_Complete);
		Timestamp today = TimeUtil.getDay(System.currentTimeMillis());
		order.setDateOrdered(today);
		order.setDatePromised(today);
		order.saveEx();
		for (int quantity : quantities) {
			MOrderLine line = new MOrderLine(order);
			line.setProduct(ordered);
			line.setQty(BigDecimal.valueOf(quantity));
			line.setPrice(BigDecimal.ONE);
			line.setDatePromised(today);
			line.saveEx();
		}
		complete(order);
		return order;
	}

	private void complete(PO document) {
		ProcessInfo info = MWorkflow.runDocumentActionWorkflow(document, DocAction.ACTION_Complete);
		assertFalse(info.isError(), info.getSummary());
		document.load(getTrxName());
		assertEquals(DocAction.STATUS_Completed, document.get_ValueAsString("DocStatus"));
	}

	private MInOutLine newLine(MInOut inout, MOrderLine orderLine) {
		MInOutLine line = new MInOutLine(inout);
		line.setC_OrderLine_ID(orderLine.get_ID());
		line.setProduct(product);
		line.setQty(BigDecimal.ONE);
		return line;
	}

	private MInOutLine saveLineWithoutLocator(MInOut inout, MOrderLine orderLine) {
		MInOutLine line = newLine(inout, orderLine);
		assertEquals(0, line.getM_Locator_ID());
		line.saveEx();
		return line;
	}

	private MInOutLine saveOrderLine(MInOut inout, MOrderLine orderLine) {
		MInOutLine line = new MInOutLine(inout);
		line.setOrderLine(orderLine, 0, BigDecimal.ONE);
		line.setQty(BigDecimal.ONE);
		line.saveEx();
		return line;
	}

	private int runProcess(int AD_Process_ID, PO[] selection, ProcessInfoParameter... parameters) {
		MPInstance instance = new MPInstance(Env.getCtx(), AD_Process_ID, 0, 0, null);
		instance.saveEx();
		instances.add(instance);
		for (PO selected : selection)
			DB.executeUpdateEx("INSERT INTO T_Selection (AD_PInstance_ID, T_Selection_ID) VALUES (?, ?)",
					new Object[] {instance.get_ID(), selected.get_ID()}, getTrxName());
		ProcessInfo pi = new ProcessInfo("LocatorLookupTest", AD_Process_ID);
		pi.setAD_PInstance_ID(instance.get_ID());
		pi.setAD_Client_ID(getAD_Client_ID());
		pi.setAD_User_ID(getAD_User_ID());
		pi.setParameter(parameters);
		ServerProcessCtl.process(pi, getTrx(), false);
		assertFalse(pi.isError(), pi.getSummary());
		return instance.get_ID();
	}

	/**
	 * Run Generate Shipments without completing the shipment, so that the stock stays the same
	 * @return picks of the last order
	 */
	private List<String> generateShipment(MOrder... orders) {
		runProcess(PROCESS_M_INOUT_GENERATE_MANUAL, orders,
				new ProcessInfoParameter("Selection", "Y", null, null, null),
				new ProcessInfoParameter("M_Warehouse_ID", BigDecimal.valueOf(DictionaryIDs.M_Warehouse.HQ.id), null, null, null));
		int M_InOut_ID = DB.getSQLValueEx(getTrxName(), "SELECT M_InOut_ID FROM M_InOut WHERE C_Order_ID=?", orders[orders.length - 1].get_ID());
		return getPicks(M_InOut_ID);
	}

	private List<String> createReplenishMove(String className) {
		int lastLine = DB.getSQLValueEx(getTrxName(), "SELECT COALESCE(MAX(M_MovementLine_ID),0) FROM M_MovementLine WHERE M_Product_ID=?", product.get_ID());
		// started by class, as the process of the deprecated ReplenishReport is not active
		MPInstance instance = new MPInstance(Env.getCtx(), PROCESS_REPLENISH_REPORT_PRODUCTION, 0, 0, null);
		instance.saveEx();
		instances.add(instance);
		ProcessInfo pi = new ProcessInfo("LocatorLookupTest", PROCESS_REPLENISH_REPORT_PRODUCTION);
		pi.setAD_PInstance_ID(instance.get_ID());
		pi.setAD_Client_ID(getAD_Client_ID());
		pi.setAD_User_ID(getAD_User_ID());
		pi.setParameter(new ProcessInfoParameter[] {
				new ProcessInfoParameter("M_Warehouse_ID", BigDecimal.valueOf(DictionaryIDs.M_Warehouse.STORE_CENTRAL.id), null, null, null),
				new ProcessInfoParameter("C_BPartner_ID", BigDecimal.valueOf(DictionaryIDs.C_BPartner.PATIO.id), null, null, null),
				new ProcessInfoParameter("ReplenishmentCreate", "MMM", null, null, null),
				new ProcessInfoParameter("C_DocType_ID", BigDecimal.valueOf(DictionaryIDs.C_DocType.MATERIAL_MOVEMENT.id), null, null, null)});
		ProcessCall process = Core.getProcess(className);
		assertNotNull(process, className);
		assertTrue(process.startProcess(Env.getCtx(), pi, getTrx()), pi.getSummary());
		assertFalse(pi.isError(), pi.getSummary());
		List<MMovementLine> lines = new Query(Env.getCtx(), MMovementLine.Table_Name, "M_Product_ID=? AND M_MovementLine_ID>?", getTrxName())
				.setParameters(product.get_ID(), lastLine).setOrderBy("M_MovementLine_ID").list();
		return lines.stream().map(l -> pick(l.getM_Locator_ID(), l.getMovementQty().intValue())).toList();
	}

	private List<String> createProductionLines(MProduct parent, int PP_Product_BOM_ID) {
		MProduction production = newProduction(false);
		production.setM_Product_ID(parent.get_ID());
		production.setProductionQty(new BigDecimal("8"));
		production.saveEx();
		production.createLines(true, PP_Product_BOM_ID);
		return getComponentPicks(production.getLines());
	}

	private List<String> createProductionPlanLines(MProduct parent) {
		MProduction production = newProduction(true);
		production.saveEx();
		MProductionPlan plan = new MProductionPlan(Env.getCtx(), 0, getTrxName());
		plan.setM_Production_ID(production.get_ID());
		plan.setLine(10);
		plan.setM_Product_ID(parent.get_ID());
		plan.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
		plan.setProductionQty(new BigDecimal("8"));
		plan.saveEx();
		plan.createLines(true);
		return getComponentPicks(plan.getLines());
	}

	private MProduction newProduction(boolean isUseProductionPlan) {
		MProduction production = new MProduction(Env.getCtx(), 0, getTrxName());
		production.setName("LocatorLookupTest");
		production.setM_Locator_ID(DictionaryIDs.M_Locator.HQ.id);
		production.setIsUseProductionPlan(isUseProductionPlan);
		production.setMovementDate(getLoginDate());
		return production;
	}

	// results

	private static String pick(int M_Locator_ID, int qty) {
		return M_Locator_ID + ":" + qty;
	}

	private List<String> getPicks(int M_InOut_ID) {
		List<MInOutLine> lines = new Query(Env.getCtx(), MInOutLine.Table_Name, "M_InOut_ID=?", getTrxName())
				.setParameters(M_InOut_ID).setOrderBy("M_InOutLine_ID").list();
		return lines.stream().map(l -> pick(l.getM_Locator_ID(), l.getMovementQty().intValue())).toList();
	}

	private List<String> getComponentPicks(MProductionLine[] lines) {
		return Arrays.stream(lines).filter(l -> l.getM_Product_ID() == product.get_ID())
				.sorted((a, b) -> Integer.compare(a.get_ID(), b.get_ID()))
				.map(l -> pick(l.getM_Locator_ID(), l.getMovementQty().negate().intValue())).toList();
	}
}

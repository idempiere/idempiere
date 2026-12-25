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
package org.idempiere.test.ui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.adempiere.webui.apps.wf.WFNodeContainer;
import org.compiere.apps.wf.WFGraphLayout;
import org.compiere.apps.wf.WFNodeWidget;
import org.compiere.model.MColumn;
import org.compiere.model.MOrder;
import org.compiere.model.X_AD_Workflow;
import org.compiere.util.Env;
import org.compiere.wf.MWFNextCondition;
import org.compiere.wf.MWFNode;
import org.compiere.wf.MWFNodeNext;
import org.compiere.wf.MWorkflow;
import org.idempiere.test.AbstractTestCase;
import org.idempiere.test.DictionaryIDs;
import org.junit.jupiter.api.Test;
import org.zkoss.json.JSONArray;
import org.zkoss.json.JSONObject;

/**
 * Unit tests for {@link WFGraphLayout} and {@link WFNodeContainer}.
 */
public class WFNodeContainerTest extends AbstractTestCase {

	@Test
	public void testWFGraphLayoutGeometry() {
		Point p = WFGraphLayout.nodeLocation(1, 1);
		assertEquals((WFGraphLayout.COLUMN_WIDTH - WFGraphLayout.NODE_WIDTH) / 2, p.x, "Column 1 x offset");
		assertEquals((WFGraphLayout.ROW_HEIGHT - WFGraphLayout.NODE_HEIGHT) / 2, p.y, "Row 1 y offset");

		Rectangle bounds = WFGraphLayout.nodeBounds(2, 3);
		assertEquals(2 * WFGraphLayout.COLUMN_WIDTH + p.x, bounds.x, "Column 3 x");
		assertEquals(1 * WFGraphLayout.ROW_HEIGHT + p.y, bounds.y, "Row 2 y");
		assertEquals(WFGraphLayout.NODE_WIDTH, bounds.width, "Node width");
		assertEquals(WFGraphLayout.NODE_HEIGHT, bounds.height, "Node height");

		Dimension size = WFGraphLayout.canvasSize(4, 3);
		assertEquals(4 * WFGraphLayout.COLUMN_WIDTH, size.width, "Canvas width");
		assertEquals(3 * WFGraphLayout.ROW_HEIGHT, size.height, "Canvas height");

		assertEquals(1, WFGraphLayout.columnAt(-10, 4), "Negative x clamps to column 1");
		assertEquals(4, WFGraphLayout.columnAt(10000, 4), "Large x clamps to columnCount");
		assertEquals(1, WFGraphLayout.rowAt(-10, 3), "Negative y clamps to row 1");
		assertEquals(3, WFGraphLayout.rowAt(10000, 3), "Large y clamps to rowCount");
	}

	@Test
	public void testContainerLayoutPinnedAndCollisions() {
		MWorkflow wf = createTestWorkflow("WFContainerLayoutTest");
		MWFNode pinned = createTestNode(wf, "PinnedNode", 2, 1);
		MWFNode colliding = createTestNode(wf, "CollidingNode", 2, 1);
		MWFNode outOfRange = createTestNode(wf, "OutOfRangeNode", WFNodeContainer.MAX_COLUMN_COUNT + 5, 1);

		WFNodeContainer container = new WFNodeContainer();
		container.setWorkflow(wf);
		container.setColumnCount(new MWFNode[] { pinned, colliding, outOfRange }, true);
		container.addNode(pinned);
		container.addNode(colliding);
		container.addNode(outOfRange);

		WFNodeWidget pinnedWidget = container.findNode(pinned.getAD_WF_Node_ID());
		WFNodeWidget collidingWidget = container.findNode(colliding.getAD_WF_Node_ID());
		WFNodeWidget outOfRangeWidget = container.findNode(outOfRange.getAD_WF_Node_ID());
		assertNotNull(pinnedWidget);
		assertNotNull(collidingWidget);
		assertNotNull(outOfRangeWidget);
		assertEquals(2, pinnedWidget.getColumn());
		assertEquals(1, pinnedWidget.getRow());
		assertFalse(collidingWidget.getColumn() == 2 && collidingWidget.getRow() == 1,
				"Colliding node must be moved out of occupied cell (2,1)");

		JSONObject json = container.toJson();
		JSONObject pinnedJson = findNodeJson(json, pinned.getAD_WF_Node_ID());
		JSONObject collidingJson = findNodeJson(json, colliding.getAD_WF_Node_ID());
		JSONObject outOfRangeJson = findNodeJson(json, outOfRange.getAD_WF_Node_ID());
		assertNotNull(pinnedJson);
		assertNotNull(collidingJson);
		assertNotNull(outOfRangeJson);
		assertEquals(Boolean.TRUE, pinnedJson.get("pinned"), "Node at stored cell must report pinned=true");
		assertEquals(Boolean.FALSE, collidingJson.get("pinned"), "Relocated colliding node must report pinned=false");
		assertEquals(Boolean.FALSE, outOfRangeJson.get("pinned"), "Out-of-range node must report pinned=false");
	}

	@Test
	public void testRoleBasedEditableInJson() {
		// System workflow nodes must not be editable under GardenWorld Admin
		MWorkflow sysWf = MWorkflow.getCopy(Env.getCtx(), DictionaryIDs.AD_Workflow.PROCESS_ALLOCATION.id, getTrxName());
		WFNodeContainer sysContainer = new WFNodeContainer();
		sysContainer.load(sysWf, true);
		JSONObject sysJson = sysContainer.toJson();
		JSONArray sysNodes = (JSONArray) sysJson.get("nodes");
		assertTrue(sysNodes.size() > 0, "System workflow should have nodes");
		for (Object obj : sysNodes) {
			JSONObject nodeJson = (JSONObject) obj;
			assertEquals(Boolean.FALSE, nodeJson.get("editable"),
					"System node must not be editable by GardenWorld Admin");
		}

		// Tenant node must be editable by GardenWorld Admin (Client+Org) but not by GardenWorld User (Org only)
		MWorkflow tenantWf = createTestWorkflow("WFRoleEditableTest");
		MWFNode tenantNode = createTestNode(tenantWf, "TenantNode", 1, 1);
		MWFNode tenantNode2 = createTestNode(tenantWf, "TenantNode2", 2, 1);
		MWFNodeNext edge = new MWFNodeNext(tenantNode, tenantNode2.getAD_WF_Node_ID());
		edge.setClientOrg(getAD_Client_ID(), 0);
		edge.setSeqNo(10);
		edge.saveEx();

		WFNodeContainer tenantContainer = new WFNodeContainer();
		tenantContainer.setWorkflow(tenantWf);
		tenantContainer.setColumnCount(new MWFNode[] { tenantNode, tenantNode2 }, true);
		tenantContainer.addNode(tenantNode);
		tenantContainer.addNode(tenantNode2);
		tenantContainer.addEdge(edge);

		JSONObject adminJson = tenantContainer.toJson();
		assertEquals(Boolean.TRUE, findNodeJson(adminJson, tenantNode.getAD_WF_Node_ID()).get("editable"),
				"Tenant node should be editable by GardenWorld Admin");
		assertEquals(Boolean.TRUE, findEdgeJson(adminJson, edge.getAD_WF_NodeNext_ID()).get("editable"),
				"Tenant transition should be editable by GardenWorld Admin");

		int prevRoleId = Env.getAD_Role_ID(Env.getCtx());
		try {
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, DictionaryIDs.AD_Role.GARDEN_WORLD_USER.id);
			JSONObject userJson = tenantContainer.toJson();
			assertEquals(Boolean.FALSE, findNodeJson(userJson, tenantNode.getAD_WF_Node_ID()).get("editable"),
					"Tenant node must not be editable by Org-only role");
			assertEquals(Boolean.FALSE, findEdgeJson(userJson, edge.getAD_WF_NodeNext_ID()).get("editable"),
					"Tenant transition must not be editable by Org-only role");
		} finally {
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, prevRoleId);
		}
	}

	@Test
	public void testConditionTooltip() {
		MWorkflow wf = createTestWorkflow("WFConditionTipTest");
		MWFNode n1 = createTestNode(wf, "Start", 1, 1);
		MWFNode n2 = createTestNode(wf, "End", 2, 1);
		MWFNodeNext edge = new MWFNodeNext(n1, n2.getAD_WF_Node_ID());
		edge.setClientOrg(getAD_Client_ID(), 0);
		edge.setSeqNo(10);
		edge.saveEx();

		int colId = MColumn.getColumn_ID(MOrder.Table_Name, MOrder.COLUMNNAME_GrandTotal);
		MWFNextCondition cond1 = new MWFNextCondition(Env.getCtx(), 0, getTrxName());
		cond1.setAD_Org_ID(0);
		cond1.setAD_WF_NodeNext_ID(edge.getAD_WF_NodeNext_ID());
		cond1.setSeqNo(10);
		cond1.setAndOr(MWFNextCondition.ANDOR_And);
		cond1.setAD_Column_ID(colId);
		cond1.setOperation(MWFNextCondition.OPERATION_X);
		cond1.setValue("100");
		cond1.setValue2("500");
		cond1.saveEx();

		MWFNextCondition cond2 = new MWFNextCondition(Env.getCtx(), 0, getTrxName());
		cond2.setAD_Org_ID(0);
		cond2.setAD_WF_NodeNext_ID(edge.getAD_WF_NodeNext_ID());
		cond2.setSeqNo(20);
		cond2.setAndOr(MWFNextCondition.ANDOR_Or);
		cond2.setAD_Column_ID(colId);
		cond2.setOperation(MWFNextCondition.OPERATION_Gt);
		cond2.setValue("1000");
		cond2.saveEx();

		WFNodeContainer container = new WFNodeContainer();
		container.setWorkflow(wf);
		container.setColumnCount(new MWFNode[] { n1, n2 }, true);
		container.addNode(n1);
		container.addNode(n2);
		container.addEdge(edge);

		JSONObject edgeJson = findEdgeJson(container.toJson(), edge.getAD_WF_NodeNext_ID());
		assertNotNull(edgeJson);
		assertEquals(2, ((Number) edgeJson.get("condCount")).intValue(), "Should report 2 conditions");
		String condTip = (String) edgeJson.get("condTip");
		assertNotNull(condTip, "Condition tooltip must be populated");
		assertTrue(condTip.contains("100 ... 500"), "Range condition should show both values: " + condTip);
		assertTrue(condTip.contains("> 1000"), "Second condition should show > 1000: " + condTip);
	}

	@Test
	public void testAutoLayoutDiamondCycleLockedAndOrphans() {
		MWorkflow wf = createTestWorkflow("WFAutoLayoutTest");
		MWFNode start = createTestNode(wf, "Start", 5, 5);
		MWFNode primary = createTestNode(wf, "PrimaryBranch", 1, 4);
		MWFNode secondary = createTestNode(wf, "SecondaryBranch", 4, 2);
		MWFNode end = createTestNode(wf, "End", 1, 1);
		MWFNode orphan = createTestNode(wf, "Orphan", 6, 6);
		wf.setAD_WF_Node_ID(start.getAD_WF_Node_ID());
		wf.saveEx();

		MWFNodeNext e1 = createTestEdge(start, primary, 10);
		MWFNodeNext e2 = createTestEdge(start, secondary, 20);
		MWFNodeNext e3 = createTestEdge(primary, end, 10);
		MWFNodeNext e4 = createTestEdge(secondary, end, 10);
		// Cycle back to start and self-loop on primary must not break layering
		MWFNodeNext backEdge = createTestEdge(end, start, 30);
		MWFNodeNext selfLoop = createTestEdge(primary, primary, 40);

		WFNodeContainer container = new WFNodeContainer();
		container.setWorkflow(wf);
		MWFNode[] all = new MWFNode[] { start, primary, secondary, end, orphan };
		container.setColumnCount(all, true);
		for (MWFNode n : all)
			container.addNode(n);
		for (MWFNodeNext e : new MWFNodeNext[] { e1, e2, e3, e4, backEdge, selfLoop })
			container.addEdge(e);

		Map<Integer, int[]> layout = container.computeAutoLayout(Collections.emptySet());
		assertEquals(5, layout.size(), "All 5 nodes must be placed");
		assertArrayEquals(new int[] { 1, 1 }, layout.get(start.getAD_WF_Node_ID()), "Start node at (1,1)");
		assertArrayEquals(new int[] { 2, 1 }, layout.get(primary.getAD_WF_Node_ID()), "Lowest SeqNo branch stays on row 1");
		assertArrayEquals(new int[] { 2, 2 }, layout.get(secondary.getAD_WF_Node_ID()), "Secondary branch goes to row 2");
		assertArrayEquals(new int[] { 3, 1 }, layout.get(end.getAD_WF_Node_ID()), "Merge node in col 3");
		assertTrue(layout.get(orphan.getAD_WF_Node_ID())[1] >= 3, "Orphan node placed below main component");

		// Verify all positions are unique and within grid bounds
		Set<String> cells = new HashSet<>();
		for (int[] pos : layout.values()) {
			assertTrue(pos[0] >= 1 && pos[0] <= WFNodeContainer.MAX_COLUMN_COUNT);
			assertTrue(pos[1] >= 1 && pos[1] <= WFNodeContainer.MAX_ROW_COUNT);
			assertTrue(cells.add(pos[0] + ":" + pos[1]), "Cells must not collide");
		}

		// Locked node keeps its current cell (4,2) and editable nodes avoid it
		Set<Integer> locked = Collections.singleton(secondary.getAD_WF_Node_ID());
		Map<Integer, int[]> lockedLayout = container.computeAutoLayout(locked);
		assertArrayEquals(new int[] { 4, 2 }, lockedLayout.get(secondary.getAD_WF_Node_ID()),
				"Locked node must keep its displayed cell");
		Set<String> lockedCells = new HashSet<>();
		for (int[] pos : lockedLayout.values()) {
			assertTrue(lockedCells.add(pos[0] + ":" + pos[1]), "No node may overlap locked cell");
		}
	}

	@Test
	public void testAutoLayoutWrapsLinearChainAtFiveColumns() {
		MWorkflow wf = createTestWorkflow("WFAutoLayoutWrapTest");
		MWFNode[] chain = new MWFNode[7];
		for (int i = 0; i < chain.length; i++)
			chain[i] = createTestNode(wf, "Step" + (i + 1), 0, 0);
		wf.setAD_WF_Node_ID(chain[0].getAD_WF_Node_ID());
		wf.saveEx();

		WFNodeContainer container = new WFNodeContainer();
		container.setWorkflow(wf);
		container.setColumnCount(chain, true);
		for (MWFNode n : chain)
			container.addNode(n);
		for (int i = 0; i < chain.length - 1; i++)
			container.addEdge(createTestEdge(chain[i], chain[i + 1], 10));

		Map<Integer, int[]> layout = container.computeAutoLayout(Collections.emptySet());
		assertArrayEquals(new int[] { 1, 1 }, layout.get(chain[0].getAD_WF_Node_ID()));
		assertArrayEquals(new int[] { 2, 1 }, layout.get(chain[1].getAD_WF_Node_ID()));
		assertArrayEquals(new int[] { 3, 1 }, layout.get(chain[2].getAD_WF_Node_ID()));
		assertArrayEquals(new int[] { 4, 1 }, layout.get(chain[3].getAD_WF_Node_ID()));
		assertArrayEquals(new int[] { 5, 1 }, layout.get(chain[4].getAD_WF_Node_ID()));
		assertArrayEquals(new int[] { 1, 2 }, layout.get(chain[5].getAD_WF_Node_ID()));
		assertArrayEquals(new int[] { 2, 2 }, layout.get(chain[6].getAD_WF_Node_ID()));
	}

	@Test
	public void testAutoLayoutDocumentWorkflowUsesWideSpacing() {
		MWorkflow wf = new MWorkflow(Env.getCtx(), 0, getTrxName());
		wf.setAD_Org_ID(0);
		wf.setValue("WFDocAutoLayout_" + System.nanoTime());
		wf.setName("WFDocAutoLayout");
		wf.setWorkflowType(X_AD_Workflow.WORKFLOWTYPE_DocumentProcess);
		wf.setAccessLevel(X_AD_Workflow.ACCESSLEVEL_ClientPlusOrganization);
		wf.setAuthor("Test");
		wf.saveEx();

		MWFNode start = createTestNode(wf, "Start", 1, 1);
		MWFNode docPrepare = createTestNode(wf, "DocPrepare", 1, 3);
		MWFNode docComplete = createTestNode(wf, "DocComplete", 1, 5);
		MWFNode docAuto = createTestNode(wf, "DocAuto", 3, 1);
		wf.setAD_WF_Node_ID(start.getAD_WF_Node_ID());
		wf.saveEx();

		WFNodeContainer container = new WFNodeContainer();
		container.setWorkflow(wf);
		MWFNode[] all = new MWFNode[] { start, docPrepare, docComplete, docAuto };
		container.setColumnCount(all, true);
		for (MWFNode n : all)
			container.addNode(n);
		container.addEdge(createTestEdge(start, docPrepare, 10));
		container.addEdge(createTestEdge(start, docAuto, 100));
		container.addEdge(createTestEdge(docPrepare, docComplete, 10));

		Map<Integer, int[]> layout = container.computeAutoLayout(Collections.emptySet());
		assertArrayEquals(new int[] { 1, 1 }, layout.get(start.getAD_WF_Node_ID()), "Start at (1,1)");
		assertArrayEquals(new int[] { 3, 1 }, layout.get(docPrepare.getAD_WF_Node_ID()), "DocPrepare spaced at (3,1)");
		assertArrayEquals(new int[] { 5, 1 }, layout.get(docComplete.getAD_WF_Node_ID()), "DocComplete spaced at (5,1)");
		assertArrayEquals(new int[] { 3, 3 }, layout.get(docAuto.getAD_WF_Node_ID()), "DocAuto spaced below at (3,3)");
	}

	private MWFNodeNext createTestEdge(MWFNode from, MWFNode to, int seqNo) {
		MWFNodeNext edge = new MWFNodeNext(from, to.getAD_WF_Node_ID());
		edge.setClientOrg(getAD_Client_ID(), 0);
		edge.setSeqNo(seqNo);
		edge.saveEx();
		return edge;
	}

	private MWorkflow createTestWorkflow(String name) {
		MWorkflow wf = new MWorkflow(Env.getCtx(), 0, getTrxName());
		wf.setAD_Org_ID(0);
		wf.setValue(name + "_" + System.nanoTime());
		wf.setName(name);
		wf.setWorkflowType(X_AD_Workflow.WORKFLOWTYPE_General);
		wf.setAccessLevel(X_AD_Workflow.ACCESSLEVEL_ClientPlusOrganization);
		wf.setAuthor("Test");
		wf.saveEx();
		return wf;
	}

	private MWFNode createTestNode(MWorkflow wf, String name, int x, int y) {
		MWFNode node = new MWFNode(wf, name + "_" + System.nanoTime(), name);
		node.setClientOrg(getAD_Client_ID(), 0);
		node.setXPosition(x);
		node.setYPosition(y);
		node.saveEx();
		return node;
	}

	private static JSONObject findNodeJson(JSONObject model, int nodeId) {
		JSONArray nodes = (JSONArray) model.get("nodes");
		for (Object obj : nodes) {
			JSONObject o = (JSONObject) obj;
			if (((Number) o.get("id")).intValue() == nodeId)
				return o;
		}
		return null;
	}

	private static JSONObject findEdgeJson(JSONObject model, int edgeId) {
		JSONArray edges = (JSONArray) model.get("edges");
		for (Object obj : edges) {
			JSONObject o = (JSONObject) obj;
			if (((Number) o.get("id")).intValue() == edgeId)
				return o;
		}
		return null;
	}
}

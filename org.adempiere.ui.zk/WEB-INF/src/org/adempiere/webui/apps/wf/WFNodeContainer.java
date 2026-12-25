/******************************************************************************
 * Copyright (C) 2008 Low Heng Sin                                            *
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
package org.adempiere.webui.apps.wf;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import org.adempiere.exceptions.AdempiereException;
import org.compiere.apps.wf.WFGraphLayout;
import org.compiere.apps.wf.WFNodeWidget;
import org.compiere.model.MColumn;
import org.compiere.model.MImage;
import org.compiere.model.MRefList;
import org.compiere.model.MRole;
import org.compiere.model.X_AD_Workflow;
import org.compiere.util.CLogger;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.compiere.wf.MWFNode;
import org.compiere.wf.MWFNodeNext;
import org.compiere.wf.MWFNextCondition;
import org.compiere.wf.MWorkflow;
import org.zkoss.json.JSONArray;
import org.zkoss.json.JSONObject;

/**
 * Container for one or more workflow node.
 *
 * <p>Pure Java layout model, no NetBeans Visual Library and no server side
 * image rendering. Row/column placement is computed here and exposed as JSON
 * ({@link #toJson()}) for the client side SVG renderer
 * ({@code idempiere.wfgraph}).</p>
 *
 * @author Low Heng Sin
 */
public class WFNodeContainer
{
	private static final int DEFAULT_COLUMN_COUNT = 4;
	private static final int AUTO_LAYOUT_MAX_COLUMNS = 5;
	public static final int MAX_COLUMN_COUNT = 20;
	public static final int MAX_ROW_COUNT = 50;

	/**	Logger			*/
	private static final CLogger	log = CLogger.getCLogger(WFNodeContainer.class);

	/** The Workflow		*/
	private MWorkflow	m_wf = null;

	private int currentRow = 1;
	private int currentColumn = 0;
	private int noOfColumns = DEFAULT_COLUMN_COUNT;
	private int maxColumn = 0;
	private int rowCount = 0;

	/** Node id -&gt; widget, insertion ordered */
	private Map<Integer, WFNodeWidget> widgets = new LinkedHashMap<Integer, WFNodeWidget>();

	/** Edges in insertion order */
	private List<MWFNodeNext> edges = new ArrayList<MWFNodeNext>();

	private Map<Integer, Integer[]> matrix = null;

	/**
	 * 	WFContentPanel
	 */
	public WFNodeContainer ()
	{
		matrix = new HashMap<Integer, Integer[]>();
	}	//	WFContentPanel

	/**
	 * 	Set Workflow
	 *	@param wf workflow
	 */
	public void setWorkflow (MWorkflow wf)
	{
		m_wf = wf;
	}	//	setWorkflow


	/**
	 * 	Remove All and their listeners
	 */
	public void removeAll ()
	{
		widgets = new LinkedHashMap<Integer, WFNodeWidget>();
		edges = new ArrayList<MWFNodeNext>();
		currentColumn = 0;
		currentRow = 1;
		noOfColumns = DEFAULT_COLUMN_COUNT;
		maxColumn = 0;
		rowCount = 0;
		matrix = new HashMap<Integer, Integer[]>();
	}	//	removeAll

	/**
	 * Set number of columns from valid workflow node positions
	 * @param nodes workflow nodes
	 * @param addEmptyColumn whether to add an empty column for editing
	 */
	public void setColumnCount(MWFNode[] nodes, boolean addEmptyColumn) {
		int columnCount = 0;
		for (MWFNode node : nodes) {
			int xPosition = node.getXPosition();
			if (xPosition > 0 && xPosition <= MAX_COLUMN_COUNT) {
				columnCount = Math.max(columnCount, xPosition);
			}
		}
		if (addEmptyColumn && columnCount < MAX_COLUMN_COUNT) {
			columnCount++;
		}
		noOfColumns = Math.max(DEFAULT_COLUMN_COUNT, columnCount);
	}

	/**
	 * Add workflow node
	 * @param node
	 */
	public void addNode(MWFNode node) {
		int oldRow = currentRow;
		int oldColumn = currentColumn;
		if (node.getXPosition() > MAX_COLUMN_COUNT || node.getYPosition() > MAX_ROW_COUNT) {
			log.warning("Ignoring out-of-range workflow node position for " + node
					+ ": x=" + node.getXPosition() + ", y=" + node.getYPosition());
		}
		if (node.getXPosition() > 0 && node.getXPosition() <= noOfColumns
				&& node.getYPosition() > 0 && node.getYPosition() <= MAX_ROW_COUNT) {
			currentColumn = node.getXPosition();
			currentRow = node.getYPosition();
		} else if (currentColumn == noOfColumns) {
			currentColumn = 1;
			if (m_wf.getWorkflowType().equals(X_AD_Workflow.WORKFLOWTYPE_General)) {
				currentRow++;
			} else {
				currentRow = currentRow + 2;
			}
		} else {
			if (m_wf.getWorkflowType().equals(X_AD_Workflow.WORKFLOWTYPE_General) || currentColumn == 0) {
				currentColumn++;
			} else {
				currentColumn = currentColumn + 2;
				if (currentColumn > noOfColumns) {
					currentColumn = 1;
					currentRow = currentRow + 2;
				}
			}
		}

		Integer[] nodes = getOrCreateRow(currentRow);
		if (nodes[currentColumn - 1] != null) {
			//detect collision
			while (nodes[currentColumn - 1] != null) {
				if (nodes[currentColumn - 1] == node.getAD_WF_Node_ID()) {
					break;
				} else if (currentColumn == noOfColumns) {
					currentColumn = 1;
					currentRow ++;
					nodes = getOrCreateRow(currentRow);
				} else {
					currentColumn ++;
				}
			}
		}

		WFNodeWidget w = widgets.get(node.getAD_WF_Node_ID());
		if (w == null) {
			w = new WFNodeWidget(node);
			widgets.put(node.getAD_WF_Node_ID(), w);
		}
		w.setColumn(currentColumn);
		w.setRow(currentRow);

		nodes[currentColumn - 1] = node.getAD_WF_Node_ID();
		if (currentRow > rowCount) {
			rowCount = currentRow;
		}
		if (currentColumn > maxColumn) {
			maxColumn = currentColumn;
		}

		if (currentRow < oldRow) {
			currentRow = oldRow;
			currentColumn = oldColumn;
		} else if ( currentRow == oldRow && currentColumn < oldColumn) {
			currentColumn = oldColumn;
		}
	}

	/**
	 * Get or create row in node matrix
	 * @param row row number
	 * @return node row
	 */
	private Integer[] getOrCreateRow(int row) {
		if (row > MAX_ROW_COUNT) {
			throw new AdempiereException("Workflow layout exceeds the maximum of " + MAX_ROW_COUNT + " rows");
		}
		Integer[] nodes = matrix.get(row);
		if (nodes == null) {
			nodes = new Integer[noOfColumns];
			matrix.put(row, nodes);
		}
		return nodes;
	}

	/**
	 * Add edge between node
	 * @param edge
	 */
	public void addEdge(MWFNodeNext edge) {
		if (edge != null)
			edges.add(edge);
	}

	/**
	 * Find workflow node widget via row and column
	 * @param row row #, starting from 1
	 * @param column column #, starting from 1
	 * @return WFNodeWidget or null
	 */
	public WFNodeWidget findWidget(int row, int column) {
		WFNodeWidget widget = null;
		Integer[] nodeRow = matrix.get(row);
		if (nodeRow != null && column >= 1 && column <= nodeRow.length && nodeRow[column - 1] != null) {
			widget = widgets.get(nodeRow[column - 1]);
		}
		return widget;
	}

	/**
	 * Find workflow node widget via node id
	 * @param AD_WF_Node_ID node id
	 * @return WFNodeWidget or null
	 */
	public WFNodeWidget findNode(int AD_WF_Node_ID) {
		return widgets.get(AD_WF_Node_ID);
	}

	/**
	 * 	Get Bounds of WF Node Icon
	 * 	@param AD_WF_Node_ID node id
	 * 	@return bounds of node with ID or null
	 */
	public Rectangle findBounds (int AD_WF_Node_ID)
	{
		WFNodeWidget widget = widgets.get(AD_WF_Node_ID);
		if (widget == null)
			return null;

		return WFGraphLayout.nodeBounds(widget.getRow(), widget.getColumn());
	}	//	findBounds

	/**
	 * Get dimension of container
	 * @return dimension
	 */
	public Dimension getDimension()
	{
		return new Dimension(noOfColumns * WFGraphLayout.COLUMN_WIDTH, Math.max(currentRow, rowCount) * WFGraphLayout.ROW_HEIGHT);
	}

	/**
	 * Get all node widgets in insertion order
	 * @return node widgets
	 */
	public Collection<WFNodeWidget> getWidgets() {
		return widgets.values();
	}

	/**
	 * Get all edges in insertion order
	 * @return edges
	 */
	public List<MWFNodeNext> getEdges() {
		return edges;
	}

	/**
	 * Build the client side SVG model.
	 * @return graph model as {@link JSONObject}
	 */
	public JSONObject toJson() {
		JSONObject model = new JSONObject();
		model.put("colW", WFGraphLayout.COLUMN_WIDTH);
		model.put("rowH", WFGraphLayout.ROW_HEIGHT);
		model.put("nodeW", WFGraphLayout.NODE_WIDTH);
		model.put("nodeH", WFGraphLayout.NODE_HEIGHT);
		model.put("cols", noOfColumns);
		model.put("rows", Math.max(currentRow, rowCount));
		model.put("maxCols", MAX_COLUMN_COUNT);
		model.put("maxRows", MAX_ROW_COUNT);

		MRole role = MRole.getDefault();
		JSONArray nodes = new JSONArray();
		for (WFNodeWidget widget : widgets.values()) {
			MWFNode node = widget.getModel();
			JSONObject o = new JSONObject();
			o.put("id", node.getAD_WF_Node_ID());
			o.put("row", widget.getRow());
			o.put("col", widget.getColumn());
			Rectangle bounds = WFGraphLayout.nodeBounds(widget.getRow(), widget.getColumn());
			o.put("x", bounds.x);
			o.put("y", bounds.y);
			o.put("name", node.getName(true));
			String description = node.getDescription(true);
			o.put("description", description != null ? description : "");
			String help = node.getHelp(true);
			o.put("help", help != null ? help : "");
			o.put("action", node.getAction());
			o.put("actionLabel", widget.getActionType(node));
			o.put("actionKey", widget.getActionKey());
			// a node is only editable when the current role can update it;
			// others are shown grayed out
			o.put("editable", role != null && role.canUpdate(node.getAD_Client_ID(), node.getAD_Org_ID(),
					MWFNode.Table_ID, node.getAD_WF_Node_ID(), false));
			// pinned means the stored grid cell matches the assigned one;
			// an out-of-range or colliding stored position is replaced by
			// automatic layout and must not report pinned
			o.put("pinned", widget.getColumn() == node.getXPosition()
					&& widget.getRow() == node.getYPosition());
			if (node.getAD_Image_ID() > 0) {
				MImage image = MImage.get(Env.getCtx(), node.getAD_Image_ID());
				byte[] data = image != null ? image.getData() : null;
				if (data != null && data.length > 0)
					o.put("imageId", node.getAD_Image_ID());
			}
			nodes.add(o);
		}
		model.put("nodes", nodes);

		JSONArray lines = new JSONArray();
		for (MWFNodeNext edge : edges) {
			JSONObject o = new JSONObject();
			o.put("id", edge.getAD_WF_NodeNext_ID());
			o.put("from", edge.getAD_WF_Node_ID());
			o.put("to", edge.getAD_WF_Next_ID());
			// a transition is editable when the current role can update it
			o.put("editable", role != null && role.canUpdate(edge.getAD_Client_ID(), edge.getAD_Org_ID(),
					MWFNodeNext.Table_ID, edge.getAD_WF_NodeNext_ID(), false));
			// standard user workflow transitions only run when Complete is selected
			o.put("stdUserWorkflow", edge.isStdUserWorkflow());
			o.put("seq", edge.getSeqNo());
			String description = edge.getDescription();
			o.put("description", description != null ? description : "");
			MWFNextCondition[] conditions = edge.getConditions(false);
			o.put("condCount", conditions.length);
			if (conditions.length > 0)
				o.put("condTip", buildConditionTip(conditions));
			lines.add(o);
		}
		model.put("edges", lines);

		return model;
	}

	/**
	 * Build the tooltip text for the conditions of a transition, one line
	 * per condition: sequence, AND/OR link, column (or SQL) with operation
	 * and comparison values.
	 * @param conditions transition conditions ordered by sequence
	 * @return multiline tooltip text
	 */
	private static String buildConditionTip(MWFNextCondition[] conditions) {
		StringBuilder tip = new StringBuilder();
		for (int i = 0; i < conditions.length; i++) {
			MWFNextCondition cond = conditions[i];
			if (i > 0)
				tip.append("\n");
			tip.append(cond.getSeqNo()).append(": ");
			if (i > 0) {
				String andOr = MRefList.getListName(Env.getCtx(), MWFNextCondition.ANDOR_AD_Reference_ID, cond.getAndOr());
				tip.append(!Util.isEmpty(andOr) ? andOr : (cond.isOr() ? "OR" : "AND")).append(" ");
			}
			String op = cond.getOperation();
			if (cond.getAD_Column_ID() > 0) {
				MColumn col = MColumn.get(Env.getCtx(), cond.getAD_Column_ID());
				String colName = col != null ? Msg.translate(Env.getCtx(), col.getColumnName()) : null;
				if (Util.isEmpty(colName))
					colName = col != null ? col.get_Translation(MColumn.COLUMNNAME_Name) : null;
				if (Util.isEmpty(colName))
					colName = col != null ? col.getColumnName() : ("Column#" + cond.getAD_Column_ID());
				tip.append(colName).append(" ").append(displayOperation(op));
				tip.append(" ").append(cond.getValue() != null ? cond.getValue() : "");
				if (MWFNextCondition.OPERATION_X.equals(op))
					tip.append(" ... ").append(cond.getValue2() != null ? cond.getValue2() : "");
			} else if (MWFNextCondition.OPERATION_Sql.equals(op)) {
				tip.append("SQL: ").append(cond.getSQLStatement() != null ? cond.getSQLStatement() : "");
			} else {
				tip.append("(").append(cond.getSQLStatement() != null ? cond.getSQLStatement() : "").append(")");
				tip.append(" ").append(displayOperation(op));
				tip.append(" ").append(cond.getValue() != null ? cond.getValue() : "");
				if (MWFNextCondition.OPERATION_X.equals(op))
					tip.append(" ... ").append(cond.getValue2() != null ? cond.getValue2() : "");
			}
		}
		return tip.toString();
	}

	/**
	 * Map a stored condition operation code to a familiar symbol for display.
	 * @param op stored operation code
	 * @return display symbol
	 */
	private static String displayOperation(String op) {
		if (MWFNextCondition.OPERATION_Eq.equals(op))
			return "=";
		if (MWFNextCondition.OPERATION_Gt.equals(op))
			return ">";
		if (MWFNextCondition.OPERATION_Le.equals(op))
			return "<";
		if (MWFNextCondition.OPERATION_X.equals(op)) {
			String label = MRefList.getListName(Env.getCtx(), MWFNextCondition.OPERATION_AD_Reference_ID, op);
			return !Util.isEmpty(label) ? label : op;
		}
		if (MWFNextCondition.OPERATION_Sql.equals(op))
			return "SQL";
		return op != null ? op : "";
	}

	/**
	 * Get row count
	 * @return row count
	 */
	public int getRowCount() {
		return rowCount;
	}

	/**
	 * Check whether another row can be added
	 * @return true if another row can be added
	 */
	public boolean canAddRow() {
		return rowCount < MAX_ROW_COUNT;
	}

	/**
	 * Get current row index
	 * @return current row index
	 */
	public int getCurrentRow() {
		return currentRow;
	}

	/**
	 * Get current column index
	 * @return current column index
	 */
	public int getCurrentColumn() {
		return currentColumn;
	}

	/**
	 * Get column count
	 * @return column count
	 */
	public int getColumnCount() {
		return noOfColumns;
	}

	/**
	 * Get last column with node
	 * @return last column with node
	 */
	public int getMaxColumnWithNode() {
		return maxColumn;
	}

	/**
	 * Load nodes and transitions of a workflow into this container.
	 * @param wf workflow
	 * @param addEmptyColumn whether to add an empty column for editing
	 */
	public void load(MWorkflow wf, boolean addEmptyColumn) {
		removeAll();
		setWorkflow(wf);
		MWFNode[] nodes = wf.getNodes(true, Env.getAD_Client_ID(Env.getCtx()));
		setColumnCount(nodes, addEmptyColumn);
		for (MWFNode node : nodes) {
			addNode(node);
		}
		for (MWFNode node : nodes) {
			MWFNodeNext[] nexts = node.getTransitions(Env.getAD_Client_ID(Env.getCtx()));
			for (MWFNodeNext next : nexts) {
				addEdge(next);
			}
		}
	}

	/**
	 * Compute a layered left-to-right grid layout ({@code [col, row]}, 1-based)
	 * for all loaded nodes based on workflow transitions.
	 *
	 * <p>Nodes in {@code lockedNodeIds} keep their currently assigned grid cell
	 * and editable nodes are placed around them without overlap. Cycles and
	 * self-loops are broken via DFS starting from the workflow's start node so
	 * the start node stays in column 1 and transitions flow left-to-right.</p>
	 *
	 * @param lockedNodeIds node IDs whose positions must not be changed (may be null)
	 * @return map of {@code AD_WF_Node_ID -> int[] { col, row }} (1-based)
	 */
	public Map<Integer, int[]> computeAutoLayout(Set<Integer> lockedNodeIds) {
		Map<Integer, int[]> result = new LinkedHashMap<>();
		if (widgets.isEmpty())
			return result;

		Set<Integer> locked = lockedNodeIds != null ? lockedNodeIds : Collections.emptySet();
		Map<Integer, Integer> orderIndex = new HashMap<>();
		int idx = 0;
		for (Integer id : widgets.keySet()) {
			orderIndex.put(id, idx++);
		}

		Set<Long> occupied = new HashSet<>();
		for (Integer id : locked) {
			WFNodeWidget w = widgets.get(id);
			if (w != null && w.getColumn() >= 1 && w.getRow() >= 1) {
				int[] pos = new int[] { w.getColumn(), w.getRow() };
				result.put(id, pos);
				occupied.add(cellKey(pos[0], pos[1]));
			}
		}

		// Build deduplicated outgoing adjacency ordered by transition SeqNo,
		// plus undirected neighbors for connected-component grouping.
		Map<Integer, List<MWFNodeNext>> rawOut = new HashMap<>();
		Map<Integer, Set<Integer>> undirected = new HashMap<>();
		for (Integer id : widgets.keySet()) {
			rawOut.put(id, new ArrayList<>());
			undirected.put(id, new HashSet<>());
		}
		for (MWFNodeNext edge : edges) {
			int from = edge.getAD_WF_Node_ID();
			int to = edge.getAD_WF_Next_ID();
			if (from == to || !widgets.containsKey(from) || !widgets.containsKey(to))
				continue;
			rawOut.get(from).add(edge);
			undirected.get(from).add(to);
			undirected.get(to).add(from);
		}
		Map<Integer, List<Integer>> adj = new HashMap<>();
		for (Integer id : widgets.keySet()) {
			List<MWFNodeNext> list = rawOut.get(id);
			list.sort(Comparator.comparingInt(MWFNodeNext::getSeqNo)
					.thenComparingInt(e -> orderIndex.getOrDefault(e.getAD_WF_Next_ID(), Integer.MAX_VALUE)));
			List<Integer> targets = new ArrayList<>();
			Set<Integer> seen = new HashSet<>();
			for (MWFNodeNext e : list) {
				if (seen.add(e.getAD_WF_Next_ID()))
					targets.add(e.getAD_WF_Next_ID());
			}
			adj.put(id, targets);
		}

		int startNodeId = (m_wf != null && widgets.containsKey(m_wf.getAD_WF_Node_ID()))
				? m_wf.getAD_WF_Node_ID() : 0;

		// Split into connected components: start-node component first, then
		// multi-node components, with isolated singletons collected last.
		List<List<Integer>> components = new ArrayList<>();
		List<Integer> isolatedEditable = new ArrayList<>();
		Set<Integer> compVisited = new HashSet<>();
		List<Integer> seedOrder = new ArrayList<>();
		if (startNodeId > 0)
			seedOrder.add(startNodeId);
		for (Integer id : widgets.keySet()) {
			if (id != startNodeId)
				seedOrder.add(id);
		}
		for (Integer seed : seedOrder) {
			if (compVisited.contains(seed))
				continue;
			List<Integer> comp = new ArrayList<>();
			List<Integer> queue = new ArrayList<>();
			queue.add(seed);
			compVisited.add(seed);
			for (int qi = 0; qi < queue.size(); qi++) {
				int cur = queue.get(qi);
				comp.add(cur);
				List<Integer> neighbors = new ArrayList<>(undirected.get(cur));
				neighbors.sort(Comparator.comparingInt(orderIndex::get));
				for (Integer nb : neighbors) {
					if (compVisited.add(nb))
						queue.add(nb);
				}
			}
			comp.sort(Comparator.comparingInt(orderIndex::get));
			if (comp.size() == 1 && seed != startNodeId) {
				if (!result.containsKey(seed))
					isolatedEditable.add(seed);
			} else {
				components.add(comp);
			}
		}

		int step = useWideSpacing() ? 2 : 1;
		int nextBaseRow = 1;
		for (List<Integer> comp : components) {
			int[] bounds = layoutComponent(comp, startNodeId, adj, orderIndex, occupied, result, nextBaseRow, step);
			nextBaseRow = Math.max(nextBaseRow, bounds[1] + step);
		}

		// Place disconnected singleton editable nodes neatly in rows below.
		if (!isolatedEditable.isEmpty()) {
			int col = 1;
			int row = nextBaseRow;
			for (Integer id : isolatedEditable) {
				while (row <= MAX_ROW_COUNT && occupied.contains(cellKey(col, row))) {
					col += step;
					if (col > AUTO_LAYOUT_MAX_COLUMNS) {
						col = 1;
						row += step;
					}
				}
				int[] pos = row <= MAX_ROW_COUNT
						? new int[] { col, row }
						: findFirstFreeCell(occupied);
				result.put(id, pos);
				occupied.add(cellKey(pos[0], pos[1]));
				col += step;
				if (col > AUTO_LAYOUT_MAX_COLUMNS) {
					col = 1;
					row += step;
				}
			}
		}

		return result;
	}

	/**
	 * Use 2-cell spacing for non-General workflows (such as Document Process
	 * workflows) or any workflow whose transitions carry labels, badges, or
	 * conditions, so transition chips have room between cards.
	 * @return true when auto-layout should leave an empty cell between layers/rows
	 */
	private boolean useWideSpacing() {
		if (m_wf != null && !X_AD_Workflow.WORKFLOWTYPE_General.equals(m_wf.getWorkflowType()))
			return true;
		for (MWFNodeNext edge : edges) {
			int from = edge.getAD_WF_Node_ID();
			int to = edge.getAD_WF_Next_ID();
			if (!widgets.containsKey(from) || !widgets.containsKey(to))
				continue;
			if (!Util.isEmpty(edge.getDescription(), true)
					|| edge.isStdUserWorkflow()
					|| edge.getConditions(false).length > 0)
				return true;
		}
		return false;
	}

	/**
	 * Lay out one connected component starting at {@code baseRow}.
	 * @return {@code int[] { maxColUsed, maxRowUsed }}
	 */
	private int[] layoutComponent(List<Integer> comp, int startNodeId,
			Map<Integer, List<Integer>> adj, Map<Integer, Integer> orderIndex,
			Set<Long> occupied, Map<Integer, int[]> result, int baseRow, int step) {
		Set<Integer> compSet = new HashSet<>(comp);
		Map<Integer, Integer> rawInDeg = new HashMap<>();
		for (Integer id : comp)
			rawInDeg.put(id, 0);
		for (Integer u : comp) {
			for (Integer v : adj.get(u)) {
				if (compSet.contains(v))
					rawInDeg.put(v, rawInDeg.get(v) + 1);
			}
		}

		// Step 1: Break cycles via 3-color DFS starting from startNodeId,
		// then zero-in-degree roots, then remaining nodes.
		Map<Integer, Integer> color = new HashMap<>();
		Map<Integer, List<Integer>> dagOut = new HashMap<>();
		Map<Integer, List<Integer>> dagIn = new HashMap<>();
		for (Integer id : comp) {
			color.put(id, 0);
			dagOut.put(id, new ArrayList<>());
			dagIn.put(id, new ArrayList<>());
		}
		List<Integer> dfsRoots = new ArrayList<>();
		if (startNodeId > 0 && compSet.contains(startNodeId))
			dfsRoots.add(startNodeId);
		for (Integer id : comp) {
			if (id != startNodeId && rawInDeg.get(id) == 0)
				dfsRoots.add(id);
		}
		for (Integer id : comp) {
			if (!dfsRoots.contains(id))
				dfsRoots.add(id);
		}
		for (Integer root : dfsRoots) {
			if (color.get(root) == 0)
				dfsBreakCycles(root, startNodeId, compSet, adj, color, dagOut, dagIn);
		}

		// Step 2: Topological sort (Kahn) + longest-path column depth.
		Map<Integer, Integer> inDeg = new HashMap<>();
		PriorityQueue<Integer> pq = new PriorityQueue<>(
				Comparator.comparingInt((Integer id) -> id == startNodeId ? 0 : 1)
						.thenComparingInt(orderIndex::get));
		for (Integer id : comp) {
			int d = dagIn.get(id).size();
			inDeg.put(id, d);
			if (d == 0)
				pq.add(id);
		}
		List<Integer> topo = new ArrayList<>(comp.size());
		while (!pq.isEmpty()) {
			int u = pq.poll();
			topo.add(u);
			for (Integer v : dagOut.get(u)) {
				int nd = inDeg.get(v) - 1;
				inDeg.put(v, nd);
				if (nd == 0)
					pq.add(v);
			}
		}

		Map<Integer, Integer> depth = new HashMap<>();
		for (Integer id : comp)
			depth.put(id, 1);
		int maxDepth = 1;
		for (Integer u : topo) {
			int uLayer = result.containsKey(u)
					? ((result.get(u)[0] - 1) / step) + 1
					: depth.get(u);
			for (Integer v : dagOut.get(u)) {
				int nd = Math.max(depth.get(v), uLayer + 1);
				depth.put(v, nd);
				if (nd > maxDepth)
					maxDepth = nd;
			}
		}

		// Step 3: Assign rows left-to-right per band (wrapping within AUTO_LAYOUT_MAX_COLUMNS
		// so long linear chains stay within a standard viewport width).
		int layersPerBand = step == 2 ? (AUTO_LAYOUT_MAX_COLUMNS + 1) / 2 : AUTO_LAYOUT_MAX_COLUMNS;
		int maxBand = (maxDepth - 1) / layersPerBand;
		int bandBaseRow = baseRow;
		int compMaxCol = 1;
		int compMaxRow = baseRow - 1;

		for (int band = 0; band <= maxBand; band++) {
			int bandMaxRow = bandBaseRow - 1;
			int colStart = band * layersPerBand + 1;
			int colEnd = Math.min(maxDepth, (band + 1) * layersPerBand);
			for (int d = colStart; d <= colEnd; d++) {
				int col = 1 + ((d - 1) % layersPerBand) * step;
				List<Integer> layerNodes = new ArrayList<>();
				for (Integer id : comp) {
					if (!result.containsKey(id) && depth.get(id) == d)
						layerNodes.add(id);
				}
				if (layerNodes.isEmpty())
					continue;

				Map<Integer, Double> prefRows = new HashMap<>();
				Map<Integer, Integer> edgeRanks = new HashMap<>();
				for (Integer v : layerNodes) {
					double sum = 0;
					int count = 0;
					int bestRank = Integer.MAX_VALUE;
					for (Integer p : dagIn.get(v)) {
						int[] pPos = result.get(p);
						if (pPos != null) {
							sum += pPos[1];
							count++;
						}
						int rank = dagOut.get(p).indexOf(v);
						if (rank >= 0 && rank < bestRank)
							bestRank = rank;
					}
					prefRows.put(v, count > 0 ? sum / count : Double.MAX_VALUE);
					edgeRanks.put(v, bestRank);
				}

				layerNodes.sort(Comparator
						.comparingDouble((Integer id) -> prefRows.get(id))
						.thenComparingInt(id -> edgeRanks.get(id))
						.thenComparingInt(orderIndex::get));

				int minRow = bandBaseRow;
				for (Integer v : layerNodes) {
					double pref = prefRows.get(v);
					int desired = pref < Double.MAX_VALUE ? (int) Math.floor(pref) : bandBaseRow;
					int row = Math.max(minRow, Math.max(bandBaseRow, desired));
					while (row <= MAX_ROW_COUNT && occupied.contains(cellKey(col, row)))
						row++;
					int[] pos = row <= MAX_ROW_COUNT
							? new int[] { col, row }
							: findFirstFreeCell(occupied);
					result.put(v, pos);
					occupied.add(cellKey(pos[0], pos[1]));
					minRow = pos[1] + step;
					compMaxCol = Math.max(compMaxCol, pos[0]);
					bandMaxRow = Math.max(bandMaxRow, pos[1]);
				}
			}
			// Account for any locked nodes inside this component so subsequent
			// bands/components stay cleanly below them.
			for (Integer id : comp) {
				int[] pos = result.get(id);
				if (pos != null) {
					compMaxCol = Math.max(compMaxCol, pos[0]);
					bandMaxRow = Math.max(bandMaxRow, pos[1]);
				}
			}
			compMaxRow = Math.max(compMaxRow, bandMaxRow);
			bandBaseRow = compMaxRow + step;
		}

		return new int[] { compMaxCol, Math.max(baseRow, compMaxRow) };
	}

	private void dfsBreakCycles(int u, int startNodeId, Set<Integer> compSet,
			Map<Integer, List<Integer>> adj, Map<Integer, Integer> color,
			Map<Integer, List<Integer>> dagOut, Map<Integer, List<Integer>> dagIn) {
		color.put(u, 1);
		for (Integer v : adj.get(u)) {
			if (!compSet.contains(v))
				continue;
			// Treat edges to active stack nodes or back into the workflow start
			// node as back-edges so the start node always stays in column 1.
			if (color.get(v) == 1 || (startNodeId > 0 && v == startNodeId))
				continue;
			dagOut.get(u).add(v);
			dagIn.get(v).add(u);
			if (color.get(v) == 0)
				dfsBreakCycles(v, startNodeId, compSet, adj, color, dagOut, dagIn);
		}
		color.put(u, 2);
	}

	private static long cellKey(int col, int row) {
		return (((long) col) << 32) | (row & 0xffffffffL);
	}

	private static int[] findFirstFreeCell(Set<Long> occupied) {
		for (int row = 1; row <= MAX_ROW_COUNT; row++) {
			for (int col = 1; col <= MAX_COLUMN_COUNT; col++) {
				if (!occupied.contains(cellKey(col, row)))
					return new int[] { col, row };
			}
		}
		return new int[] { MAX_COLUMN_COUNT, MAX_ROW_COUNT };
	}
}	//	WFContentPanel

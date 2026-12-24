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
package org.adempiere.webui.window;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;

import org.adempiere.webui.LayoutUtils;
import org.adempiere.webui.apps.AEnv;
import org.adempiere.webui.component.Checkbox;
import org.adempiere.webui.component.Column;
import org.adempiere.webui.component.Columns;
import org.adempiere.webui.component.ConfirmPanel;
import org.adempiere.webui.component.Grid;
import org.adempiere.webui.component.GridFactory;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.NumberBox;
import org.adempiere.webui.component.Row;
import org.adempiere.webui.component.Rows;
import org.adempiere.webui.component.Window;
import org.adempiere.webui.info.IWhereClauseEditor;
import org.adempiere.webui.editor.WEditor;
import org.adempiere.webui.editor.WebEditorFactory;
import org.adempiere.webui.event.ValueChangeEvent;
import org.adempiere.webui.event.ValueChangeListener;
import org.adempiere.webui.util.ZKUpdateUtil;
import org.compiere.model.AccessSqlParser.TableInfo;
import org.compiere.model.GridField;
import org.compiere.model.GridFieldVO;
import org.compiere.model.InfoColumnVO;
import org.compiere.model.MInfoWindow;
import org.compiere.model.MQuery;
import org.compiere.model.X_AD_InfoColumn;
import org.compiere.print.MPrintFormat;
import org.compiere.util.CLogger;
import org.compiere.util.DB;
import org.compiere.util.DefaultEvaluatee;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.Evaluatee;
import org.compiere.util.Evaluator;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.idempiere.db.util.SQLFragment;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.HtmlBasedComponent;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zul.Borderlayout;
import org.zkoss.zul.Center;
import org.zkoss.zul.Div;
import org.zkoss.zul.South;
import org.zkoss.zul.Space;
import org.zkoss.zul.impl.InputElement;

/**
 * Query criteria dialog for Info Window backed Print Formats opened from {@link ZkReportViewer}.
 */
public class InfoQueryCriteriaDialog extends Window implements EventListener<Event>, ValueChangeListener {

	private static final long serialVersionUID = 1L;
	@SuppressWarnings("unused")
	private static final CLogger log = CLogger.getCLogger(InfoQueryCriteriaDialog.class);

	private final Properties ctx;
	private final int windowNo;
	private final MInfoWindow infoWindow;
	private final List<InfoColumnVO> criteriaCols = new ArrayList<>();
	private final List<WEditor> editors = new ArrayList<>();
	private final List<WEditor> editors2 = new ArrayList<>();
	private final List<Row> fieldRows = new ArrayList<>();
	private final Checkbox chkAND = new Checkbox();
	private final ConfirmPanel confirmPanel = new ConfirmPanel(true, true, true, false, false, false);

	private boolean isCancel = true;
	private SQLFragment infoWindowFilter = null;
	private MQuery displayQuery = null;

	/**
	 * @param ctx context
	 * @param windowNo window no
	 * @param infoWindow info window definition
	 */
	public InfoQueryCriteriaDialog(Properties ctx, int windowNo, MInfoWindow infoWindow) {
		super();
		this.ctx = ctx;
		this.windowNo = windowNo;
		this.infoWindow = infoWindow;
		initCriteriaColumns();
		initUI();
	}

	private static InfoColumnVO[] getAccessibleInfoColumns(Properties ctx, MInfoWindow infoWindow) {
		TableInfo[] tableInfos = MPrintFormat.getInfoWindowTableInfos(ctx, infoWindow);
		return InfoColumnVO.create(ctx, infoWindow.getInfoColumns(tableInfos));
	}

	/**
	 * Check whether the given Info Window has at least one accessible, active query criteria column.
	 * @param ctx context
	 * @param infoWindow info window
	 * @return true if query criteria columns exist
	 */
	public static boolean hasQueryCriteria(Properties ctx, MInfoWindow infoWindow) {
		if (infoWindow == null)
			return false;
		InfoColumnVO[] cols = getAccessibleInfoColumns(ctx, infoWindow);
		for (InfoColumnVO vo : cols) {
			if (vo.isQueryCriteria())
				return true;
		}
		return false;
	}

	private void initCriteriaColumns() {
		InfoColumnVO[] allCols = getAccessibleInfoColumns(ctx, infoWindow);
		for (InfoColumnVO vo : allCols) {
			if (vo.isQueryCriteria())
				criteriaCols.add(vo);
		}
		criteriaCols.sort(Comparator.comparingInt(InfoColumnVO::getSeqNoSelection)
			.thenComparingInt(InfoColumnVO::getAD_InfoColumn_ID));
	}

	private void initUI() {
		setTitle(Msg.getMsg(ctx, "Find") + ": " + infoWindow.get_Translation("Name"));
		setClosable(true);
		setBorder("normal");
		setSizable(true);
		setMaximizable(true);
		ZKUpdateUtil.setWindowWidthX(this, 650);
		ZKUpdateUtil.setWindowHeightX(this, 420);

		Borderlayout layout = new Borderlayout();
		ZKUpdateUtil.setWidth(layout, "100%");
		ZKUpdateUtil.setHeight(layout, "100%");
		appendChild(layout);

		Center center = new Center();
		center.setAutoscroll(true);
		layout.appendChild(center);

		Grid grid = GridFactory.newGridLayout();
		ZKUpdateUtil.setWidth(grid, "100%");
		center.appendChild(grid);

		Columns columns = new Columns();
		Column colLabel = new Column();
		colLabel.setWidth("35%");
		columns.appendChild(colLabel);
		Column colField = new Column();
		colField.setWidth("65%");
		columns.appendChild(colField);
		grid.appendChild(columns);

		Rows rows = new Rows();
		grid.appendChild(rows);

		chkAND.setLabel(Msg.getMsg(ctx, "AND"));
		chkAND.setChecked(true);
		Row modeRow = new Row();
		modeRow.appendChild(new Space());
		modeRow.appendChild(chkAND);
		rows.appendChild(modeRow);

		int adWindowId = AEnv.getADWindowID(windowNo);
		for (InfoColumnVO ic : criteriaCols) {
			GridFieldVO vo = GridFieldVO.createParameter(ctx, windowNo, adWindowId,
				infoWindow.getAD_InfoWindow_ID(), 0, ic.getColumnName(), ic.getNameTrl(),
				ic.getAD_Reference_ID(), ic.getAD_Reference_Value_ID(),
				ic.isMandatory(), false, ic.getPlaceHolderTrl(), ic.getEntityType());
			applyCriteriaMetadata(vo, ic, false);

			GridField field = new GridField(vo);
			WEditor editor = WebEditorFactory.getEditor(field, false);
			editor.setMandatory(ic.isMandatory());
			editor.addValueChangeListener(this);
			editor.fillHorizontal();
			field.addPropertyChangeListener(editor);
			field.setValue(field.getDefaultForPanel(), true);

			WEditor editor2 = null;
			if (ic.isRange()) {
				GridFieldVO vo2 = GridFieldVO.createParameter(ctx, windowNo, adWindowId,
					infoWindow.getAD_InfoWindow_ID(), 0, ic.getColumnName() + "_2", ic.getNameTrl(),
					ic.getAD_Reference_ID(), ic.getAD_Reference_Value_ID(),
					false, false, ic.getPlaceholder2(), ic.getEntityType());
				applyCriteriaMetadata(vo2, ic, true);
				GridField field2 = new GridField(vo2);
				editor2 = WebEditorFactory.getEditor(field2, false);
				editor2.addValueChangeListener(this);
				editor2.fillHorizontal();
				field2.addPropertyChangeListener(editor2);
				field2.setValue(field2.getDefaultForPanel(), true);
			}

			editors.add(editor);
			editors2.add(editor2);

			Row row = new Row();
			Component comp = editor.getComponent();
			if (comp instanceof org.adempiere.webui.component.Checkbox) {
				row.appendChild(new Space());
			} else {
				Label label = editor.getLabel();
				String op = ic.getQueryOperator();
				if (X_AD_InfoColumn.QUERYOPERATOR_Gt.equals(op)
					|| X_AD_InfoColumn.QUERYOPERATOR_GtEq.equals(op)
					|| X_AD_InfoColumn.QUERYOPERATOR_Le.equals(op)
					|| X_AD_InfoColumn.QUERYOPERATOR_LeEq.equals(op)
					|| X_AD_InfoColumn.QUERYOPERATOR_NotEq.equals(op)) {
					label.setValue(label.getValue() + " " + op);
				}
				Div labelDiv = new Div();
				labelDiv.setStyle("text-align: right;");
				labelDiv.appendChild(label);
				row.appendChild(labelDiv);
			}

			Div valueDiv = new Div();
			valueDiv.setStyle("display: flex; gap: 4px; width: 100%;");
			if (!(comp instanceof Checkbox) && comp instanceof HtmlBasedComponent hbc) {
				ZKUpdateUtil.setWidth(hbc, editor2 != null ? "50%" : "100%");
			}
			valueDiv.appendChild(comp);
			if (editor2 != null) {
				Component comp2 = editor2.getComponent();
				if (!(comp2 instanceof Checkbox) && comp2 instanceof HtmlBasedComponent hbc2) {
					ZKUpdateUtil.setWidth(hbc2, "50%");
				}
				valueDiv.appendChild(comp2);
				if (comp instanceof InputElement && comp2 instanceof InputElement) {
					((InputElement) comp).setPlaceholder(Msg.getMsg(ctx, "From"));
					((InputElement) comp2).setPlaceholder(Msg.getMsg(ctx, "To"));
				} else if (comp instanceof NumberBox && comp2 instanceof NumberBox) {
					((NumberBox) comp).getDecimalbox().setPlaceholder(Msg.getMsg(ctx, "From"));
					((NumberBox) comp2).getDecimalbox().setPlaceholder(Msg.getMsg(ctx, "To"));
				}
			}
			row.appendChild(valueDiv);
			rows.appendChild(row);
			fieldRows.add(row);

			comp.addEventListener(Events.ON_OK, this);
			if (editor2 != null)
				editor2.getComponent().addEventListener(Events.ON_OK, this);
		}

		updateDisplayLogic();

		South south = new South();
		layout.appendChild(south);
		LayoutUtils.addSclass("dialog-footer", confirmPanel);
		confirmPanel.addActionListener(this);
		south.appendChild(confirmPanel);

		addEventListener(Events.ON_CANCEL, this);
	}

	private static void applyCriteriaMetadata(GridFieldVO vo, InfoColumnVO ic, boolean isSecondary) {
		if (ic.getAD_Val_Rule_ID() > 0) {
			vo.ValidationCode = ic.getValidationCode();
			if (vo.lookupInfo != null) {
				vo.lookupInfo.ValidationCode = vo.ValidationCode;
				vo.lookupInfo.IsValidated = false;
			}
		}
		if (ic.getDisplayLogic() != null)
			vo.DisplayLogic = ic.getDisplayLogic();
		if (isSecondary) {
			if (ic.getDefaultValue2() != null)
				vo.DefaultValue = ic.getDefaultValue2();
			if (ic.getPlaceholder2() != null)
				vo.Placeholder = ic.getPlaceholder2();
		} else {
			if (ic.getDefaultValue() != null)
				vo.DefaultValue = ic.getDefaultValue();
			if (ic.getDefaultValue2() != null)
				vo.DefaultValue2 = ic.getDefaultValue2();
			if (ic.getPlaceholder() != null)
				vo.Placeholder = ic.getPlaceholder();
			if (ic.getPlaceholder2() != null)
				vo.Placeholder2 = ic.getPlaceholder2();
		}
		vo.Description = ic.getDescriptionTrl() != null ? ic.getDescriptionTrl() : "";
		vo.Help = ic.getHelpTrl() != null ? ic.getHelpTrl() : "";
	}

	private void updateDisplayLogic() {
		Evaluatee evaluatee = variableName -> {
			for (int i = 0; i < criteriaCols.size(); i++) {
				if (criteriaCols.get(i).getColumnName().equalsIgnoreCase(variableName)) {
					Object val = editors.get(i).getValue();
					if (val instanceof Boolean b)
						return b ? "Y" : "N";
					return val != null ? val.toString() : "";
				}
			}
			return new DefaultEvaluatee(null, windowNo, -1, true).get_ValueAsString(ctx, variableName);
		};

		for (int i = 0; i < criteriaCols.size(); i++) {
			String logic = criteriaCols.get(i).getDisplayLogic();
			boolean visible = Util.isEmpty(logic, true) || Evaluator.evaluateLogic(evaluatee, logic);
			fieldRows.get(i).setVisible(visible);
			editors.get(i).setVisible(visible);
			if (editors2.get(i) != null)
				editors2.get(i).setVisible(visible);
		}
	}

	@Override
	public void valueChange(ValueChangeEvent evt) {
		updateDisplayLogic();
	}

	@Override
	public void onEvent(Event event) throws Exception {
		if (Events.ON_CANCEL.equals(event.getName())
			|| ConfirmPanel.A_CANCEL.equals(event.getTarget().getId())) {
			isCancel = true;
			onClose();
		} else if (ConfirmPanel.A_RESET.equals(event.getTarget().getId())) {
			for (int i = 0; i < editors.size(); i++) {
				editors.get(i).setValue(null);
				if (editors2.get(i) != null)
					editors2.get(i).setValue(null);
			}
			updateDisplayLogic();
		} else if (ConfirmPanel.A_OK.equals(event.getTarget().getId())
			|| ConfirmPanel.A_REFRESH.equals(event.getTarget().getId())
			|| Events.ON_OK.equals(event.getName())) {
			if (!validateMandatory())
				return;
			infoWindowFilter = buildSQLFilter();
			displayQuery = buildDisplayQuery();
			isCancel = false;
			onClose();
		}
	}

	private boolean validateMandatory() {
		for (int i = 0; i < criteriaCols.size(); i++) {
			InfoColumnVO ic = criteriaCols.get(i);
			if (ic.isMandatory() && editors.get(i).isVisible()) {
				Object val = editors.get(i).getValue();
				if (val == null || val.toString().trim().isEmpty()) {
					Dialog.error(windowNo, "FillMandatory", ic.getNameTrl());
					return false;
				}
			}
		}
		return true;
	}

	private SQLFragment buildSQLFilter() {
		StringBuilder sb = new StringBuilder();
		List<Object> params = new ArrayList<>();
		String conjunction = chkAND.isChecked() ? " AND " : " OR ";
		int count = 0;

		for (int i = 0; i < criteriaCols.size(); i++) {
			WEditor editor = editors.get(i);
			if (!editor.isVisible())
				continue;
			InfoColumnVO ic = criteriaCols.get(i);
			WEditor editor2 = editors2.get(i);
			boolean isRange = editor2 != null;

			if (editor instanceof IWhereClauseEditor wce) {
				String whereClause = wce.getWhereClause();
				if (!Util.isEmpty(whereClause, true)) {
					if (count++ > 0)
						sb.append(conjunction);
					sb.append("(").append(whereClause).append(")");
				}
				continue;
			}

			Object v1 = editor.getValue();
			Object v2 = isRange ? editor2.getValue() : null;
			boolean hasV1 = v1 != null && !v1.toString().trim().isEmpty();
			boolean hasV2 = v2 != null && !v2.toString().trim().isEmpty();
			if (!hasV1 && !hasV2)
				continue;

			String selectClause = ic.getSelectClause();
			if (Util.isEmpty(selectClause, true) || "0".equals(selectClause.trim()))
				continue;
			int asIndex = selectClause.toUpperCase().lastIndexOf(" AS ");
			if (asIndex > 0)
				selectClause = selectClause.substring(0, asIndex).trim();

			if (count++ > 0)
				sb.append(conjunction);

			int refId = ic.getAD_Reference_ID();
			if (refId == DisplayType.ChosenMultipleSelectionList && hasV1) {
				String pString = v1.toString();
				String col = selectClause.contains(".") ? selectClause.substring(selectClause.indexOf('.') + 1) : selectClause;
				int cnt = DB.getSQLValueEx(null,
					"SELECT COUNT(*) FROM AD_Column WHERE IsActive='Y' AND AD_Client_ID=0 AND UPPER(ColumnName)=? AND AD_Reference_ID=?",
					col.toUpperCase(), DisplayType.ChosenMultipleSelectionList);
				SQLFragment f = cnt > 0 ? DB.intersectFilterForCSV(selectClause, pString) : DB.inFilterForCSV(selectClause, pString);
				sb.append(f.sqlClause());
				params.addAll(f.parameters());
			} else if ((refId == DisplayType.ChosenMultipleSelectionTable || refId == DisplayType.ChosenMultipleSelectionSearch) && hasV1) {
				String pString = v1.toString();
				SQLFragment f = selectClause.endsWith("_ID") ? DB.inFilterForCSV(selectClause, pString) : DB.intersectFilterForCSV(selectClause, pString);
				sb.append(f.sqlClause());
				params.addAll(f.parameters());
			} else {
				String colClause = selectClause;
				if (!Util.isEmpty(ic.getQueryFunction(), true)) {
					String fn = ic.getQueryFunction();
					if (fn.indexOf('@') >= 0) {
						String parsed = Env.parseContext(ctx, windowNo, fn, true, false);
						if (!Util.isEmpty(parsed))
							fn = parsed;
					}
					colClause = fn.indexOf('?') >= 0 ? fn.replaceFirst("[?]", selectClause) : fn + "(" + selectClause + ")";
				}
				boolean isUpper = colClause.toUpperCase().startsWith("UPPER(");
				String op = !Util.isEmpty(ic.getQueryOperator(), true) ? ic.getQueryOperator() : X_AD_InfoColumn.QUERYOPERATOR_Eq;
				if (!isRange) {
					sb.append(colClause).append(" ").append(op).append(isUpper ? " UPPER(?)" : " ?");
					addParam(v1, op, params);
				} else {
					sb.append("(");
					if (hasV1) {
						sb.append(colClause).append(" ").append(X_AD_InfoColumn.QUERYOPERATOR_GtEq).append(isUpper ? " UPPER(?)" : " ?");
						addParam(v1, X_AD_InfoColumn.QUERYOPERATOR_GtEq, params);
					}
					if (hasV2) {
						if (hasV1)
							sb.append(" AND ");
						sb.append(colClause).append(" ").append(X_AD_InfoColumn.QUERYOPERATOR_LeEq).append(isUpper ? " UPPER(?)" : " ?");
						addParam(v2, X_AD_InfoColumn.QUERYOPERATOR_LeEq, params);
					}
					sb.append(")");
				}
			}
		}

		if (sb.length() == 0)
			return null;
		return new SQLFragment(sb.toString(), params);
	}

	private void addParam(Object value, String op, List<Object> params) {
		if (value instanceof Boolean b) {
			params.add(b ? "Y" : "N");
		} else if (value instanceof String s) {
			StringBuilder val = new StringBuilder(s);
			if (X_AD_InfoColumn.QUERYOPERATOR_Like.equals(op)) {
				if (!s.endsWith("%"))
					val.append("%");
			} else if (X_AD_InfoColumn.QUERYOPERATOR_FullLike.equals(op)) {
				if (!s.startsWith("%"))
					val.insert(0, "%");
				if (!s.endsWith("%"))
					val.append("%");
			}
			params.add(val.toString());
		} else {
			params.add(value);
		}
	}

	private MQuery buildDisplayQuery() {
		MQuery query = new MQuery(infoWindow.getAD_Table_ID());
		for (int i = 0; i < criteriaCols.size(); i++) {
			addDisplayRestriction(ctx, query, criteriaCols.get(i), editors.get(i), editors2.get(i));
		}
		return query.isActive() ? query : null;
	}

	/**
	 * Append a display-only restriction to {@code query} for a single Info Window search criterion.
	 * @param ctx context
	 * @param query display-only query (used for {@link MQuery#setReportProcessQuery(MQuery)})
	 * @param ic info column definition
	 * @param editor primary editor
	 * @param editor2 optional range "to" editor
	 */
	public static void addDisplayRestriction(Properties ctx, MQuery query, InfoColumnVO ic, WEditor editor, WEditor editor2) {
		if (query == null || ic == null || editor == null || !editor.isVisible() || editor instanceof IWhereClauseEditor)
			return;
		boolean isRange = editor2 != null;
		Object v1 = editor.getValue();
		Object v2 = isRange ? editor2.getValue() : null;
		boolean hasV1 = v1 != null && !v1.toString().trim().isEmpty();
		boolean hasV2 = v2 != null && !v2.toString().trim().isEmpty();
		if (!hasV1 && !hasV2)
			return;

		String colName = ic.getColumnName();
		String infoName = !Util.isEmpty(ic.getNameTrl(), true) ? ic.getNameTrl() : colName;
		if (!isRange) {
			String op = !Util.isEmpty(ic.getQueryOperator(), true) ? ic.getQueryOperator() : MQuery.EQUAL;
			query.addRestriction(colName, op, v1, infoName, getEditorDisplay(ctx, editor, v1));
		} else if (hasV1 && hasV2) {
			query.addRangeRestriction(colName, v1, v2, infoName,
				getEditorDisplay(ctx, editor, v1), getEditorDisplay(ctx, editor2, v2));
		} else if (hasV1) {
			query.addRestriction(colName, MQuery.GREATER_EQUAL, v1, infoName, getEditorDisplay(ctx, editor, v1));
		} else {
			query.addRestriction(colName, MQuery.LESS_EQUAL, v2, infoName, getEditorDisplay(ctx, editor2, v2));
		}
	}

	private static String getEditorDisplay(Properties ctx, WEditor editor, Object value) {
		if (value instanceof Boolean b)
			return Msg.getMsg(ctx, b ? "Yes" : "No");
		String display = editor.getDisplay();
		return !Util.isEmpty(display, true) ? display : value.toString();
	}

	/**
	 * @return true if dialog was cancelled
	 */
	public boolean isCancel() {
		return isCancel;
	}

	/**
	 * @return built SQLFragment filter or null if no criteria entered
	 */
	public SQLFragment getInfoWindowFilter() {
		return infoWindowFilter;
	}

	/**
	 * Copy current criteria values into {@code targetCtx} under {@code targetWindowNo}
	 * (and {@link Env#TAB_INFO}) so {@code DataEngine} can resolve context variables
	 * such as {@code @M_Warehouse_ID@} in Info Window column expressions.
	 * @param targetCtx context passed to {@code DataEngine}
	 * @param targetWindowNo window no passed to {@code DataEngine}
	 */
	public void applyContextValues(Properties targetCtx, int targetWindowNo) {
		for (int i = 0; i < criteriaCols.size(); i++) {
			InfoColumnVO ic = criteriaCols.get(i);
			WEditor editor = editors.get(i);
			String colName = ic.getColumnName();
			if (Util.isEmpty(colName, true) || editor == null || editor instanceof IWhereClauseEditor)
				continue;
			Object val = editor.isVisible() ? editor.getValue() : null;
			if (val == null || val.toString().trim().isEmpty()) {
				Env.setContext(targetCtx, targetWindowNo, colName, "");
				Env.setContext(targetCtx, targetWindowNo, Env.TAB_INFO, colName, "");
			} else if (val instanceof Boolean b) {
				Env.setContext(targetCtx, targetWindowNo, colName, b);
				Env.setContext(targetCtx, targetWindowNo, Env.TAB_INFO, colName, b);
			} else if (val instanceof Timestamp ts) {
				Env.setContext(targetCtx, targetWindowNo, colName, ts);
				Env.setContext(targetCtx, targetWindowNo, Env.TAB_INFO + "|" + colName, ts);
			} else {
				Env.setContext(targetCtx, targetWindowNo, colName, val.toString());
				Env.setContext(targetCtx, targetWindowNo, Env.TAB_INFO, colName, val.toString());
			}
		}
	}

	/**
	 * @return display-only MQuery for {@link MQuery#setReportProcessQuery(MQuery)}, or null if no criteria entered
	 */
	public MQuery getDisplayQuery() {
		return displayQuery;
	}
}

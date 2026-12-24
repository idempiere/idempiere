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
package org.idempiere.ad.infowindow;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.model.MInfoProcess;
import org.adempiere.model.MInfoRelated;
import org.compiere.db.Database;
import org.compiere.model.AccessSqlParser;
import org.compiere.model.AccessSqlParser.TableInfo;
import org.compiere.model.MColumn;
import org.compiere.model.MEntityType;
import org.compiere.model.MInfoColumn;
import org.compiere.model.MInfoWindow;
import org.compiere.model.MMenu;
import org.compiere.model.MRole;
import org.compiere.model.MTable;
import org.compiere.model.MTree;
import org.compiere.model.MTree_Base;
import org.compiere.model.MTree_NodeMM;
import org.compiere.model.MUser;
import org.compiere.model.MUserDefInfo;
import org.compiere.model.MUserDefInfoColumn;
import org.compiere.model.MUserDefInfoRelated;
import org.compiere.model.PO;
import org.compiere.model.Query;
import org.compiere.util.CLogger;
import org.compiere.util.CacheMgt;
import org.compiere.util.DB;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Trx;
import org.compiere.util.Util;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.InfoColumnSpec;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.InfoProcessSpec;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.InfoRelatedSpec;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.JoinSpec;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.JoinSuggestion;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.ValidationResult;

/**
 * Stateless service implementing creation, loading, FK join discovery, smart
 * default column seeding, in-memory SQL validation, and atomic transactional
 * persistence for {@code AD_InfoWindow}.
 */
public class InfoWindowBuilderService {

	private static final CLogger log = CLogger.getCLogger(InfoWindowBuilderService.class);

	private static final int MAX_SMART_DEFAULT_DISPLAYED = 12;

	private static final Set<String> AUDIT_EXCLUDED_COLUMNS = Set.of(
			"AD_CLIENT_ID", "CREATED", "CREATEDBY", "UPDATED", "UPDATEDBY");

	private static final Set<String> SYSTEM_FK_COLUMNS = Set.of(
			"AD_CLIENT_ID", "AD_ORG_ID", "CREATEDBY", "UPDATEDBY");

	private static final List<String> PRIORITY_BUSINESS_COLUMNS = List.of(
			"Value", "DocumentNo", "Name", "Description",
			"AD_Org_ID", "DocStatus", "DateOrdered", "DateInvoiced",
			"MovementDate", "DateTrx", "DateAcct", "C_BPartner_ID",
			"M_Product_ID", "GrandTotal", "TotalLines", "IsActive");

	private static final Set<String> RESERVED_SQL_ALIASES = Set.of(
			"select", "from", "where", "join", "inner", "left", "right",
			"outer", "full", "cross", "on", "as", "and", "or", "not",
			"in", "is", "null", "order", "group", "by", "having", "union",
			"all", "distinct", "case", "when", "then", "else", "end",
			"table", "user", "set", "values", "into");

	private static final Pattern NEXT_JOIN_AT_POS = Pattern.compile(
			"^(?:(INNER\\s+JOIN|LEFT\\s+(?:OUTER\\s+)?JOIN|JOIN)|(RIGHT\\s+(?:OUTER\\s+)?JOIN|FULL\\s+(?:OUTER\\s+)?JOIN|CROSS\\s+JOIN))(?![A-Za-z0-9_])",
			Pattern.CASE_INSENSITIVE);

	private static final Pattern IDENTIFIER_AT_POS = Pattern.compile(
			"^([A-Za-z_][A-Za-z0-9_]*)");

	private static final Pattern SIMPLE_EQ_ON_PATTERN = Pattern.compile(
			"^([A-Za-z_][A-Za-z0-9_]*)\\.([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*([A-Za-z_][A-Za-z0-9_]*)\\.([A-Za-z_][A-Za-z0-9_]*)$");

	/**
	 * Grouping of active {@link MColumn}s for a table/alias present in a FROM clause.
	 */
	public static class TableColumnsGroup {

		private final String alias;
		private final MTable table;
		private final List<MColumn> columns;

		public TableColumnsGroup(String alias, MTable table, List<MColumn> columns) {
			this.alias = alias;
			this.table = table;
			this.columns = columns;
		}

		public String getAlias() {
			return alias;
		}

		public MTable getTable() {
			return table;
		}

		public List<MColumn> getColumns() {
			return columns;
		}
	}

	/**
	 * Create a new {@link InfoWindowBuilderModel} pre-seeded with smart defaults
	 * for the given {@code AD_Table_ID}.
	 *
	 * @param ctx context
	 * @param adTableId table ID
	 * @param trxName transaction name (optional)
	 * @return initialized builder model
	 */
	public InfoWindowBuilderModel createForTable(Properties ctx, int adTableId, String trxName) {
		MTable table = MTable.get(ctx, adTableId, trxName);
		if (table == null || table.getAD_Table_ID() <= 0) {
			throw new AdempiereException("Table not found: AD_Table_ID=" + adTableId);
		}

		InfoWindowBuilderModel model = new InfoWindowBuilderModel();
		model.setAdTableId(table.getAD_Table_ID());
		model.setName(table.getName());
		model.setDescription(table.getDescription());
		model.setHelp(table.getHelp());
		model.setPrimaryAlias("a");
		model.setFromClause(table.getTableName() + " a");
		model.setAdWindowId(table.getAD_Window_ID());
		model.setPoWindowId(table.getPO_Window_ID());
		model.setEntityType(defaultEntityType(ctx, table));
		model.setActive(true);
		model.setLoadPageNum(true);
		model.setMenuName(table.getName());

		// Pick sensible default ORDER BY column if present
		if (table.getColumn("Value") != null) {
			model.setOrderByClause("a.Value");
		} else if (table.getColumn("Name") != null) {
			model.setOrderByClause("a.Name");
		} else if (table.getColumn("DocumentNo") != null) {
			model.setOrderByClause("a.DocumentNo");
		}

		model.getColumns().addAll(buildSmartDefaultColumns(ctx, table, "a"));
		return model;
	}

	/**
	 * Load an existing {@code AD_InfoWindow} and all of its children and menu entry
	 * into an {@link InfoWindowBuilderModel}.
	 *
	 * @param ctx context
	 * @param adInfoWindowId info window ID
	 * @param trxName transaction name (optional)
	 * @return populated builder model
	 */
	public InfoWindowBuilderModel loadFromExisting(Properties ctx, int adInfoWindowId, String trxName) {
		return loadFromExisting(ctx, adInfoWindowId, true, trxName);
	}

	private InfoWindowBuilderModel loadFromExisting(Properties ctx, int adInfoWindowId, boolean includeMenu, String trxName) {
		MInfoWindow iw = new MInfoWindow(ctx, adInfoWindowId, trxName);
		if (iw.getAD_InfoWindow_ID() <= 0) {
			throw new AdempiereException("Info Window not found: AD_InfoWindow_ID=" + adInfoWindowId);
		}
		int clientId = Env.getAD_Client_ID(ctx);

		InfoWindowBuilderModel model = new InfoWindowBuilderModel();
		model.setAdInfoWindowId(iw.getAD_InfoWindow_ID());
		model.setAdTableId(iw.getAD_Table_ID());
		model.setName(iw.getName());
		model.setDescription(iw.getDescription());
		model.setHelp(iw.getHelp());
		model.setFromClause(iw.getFromClause());
		model.setWhereClause(iw.getWhereClause());
		model.setOrderByClause(iw.getOrderByClause());
		model.setOtherClause(iw.getOtherClause());
		model.setDistinct(iw.isDistinct());
		model.setAdWindowId(iw.getAD_Window_ID());
		model.setPoWindowId(iw.getPO_Window_ID());
		model.setDefault(iw.isDefault());
		model.setShowInDashboard(iw.isShowInDashboard());
		model.setPagingSize(iw.getPagingSize());
		model.setMaxQueryRecords(iw.getMaxQueryRecords());
		model.setLoadPageNum(iw.isLoadPageNum());
		model.setSeqNo(iw.getSeqNo());
		model.setImageUrl(iw.getImageURL());
		model.setAdCtxHelpId(iw.getAD_CtxHelp_ID());
		model.setEntityType(iw.getEntityType());
		model.setActive(iw.isActive());

		parseFromClauseIntoModel(ctx, model);

		// Load all info columns (including inactive so edit mode preserves them)
		List<MInfoColumn> cols = new Query(ctx, MInfoColumn.Table_Name, "AD_InfoWindow_ID=? AND AD_Client_ID IN (0, ?)", trxName)
				.setParameters(iw.getAD_InfoWindow_ID(), clientId)
				.setOrderBy("SeqNo, AD_InfoColumn_ID")
				.list();

		Map<Integer, String> colIdToName = new HashMap<>();
		for (MInfoColumn ic : cols) {
			InfoColumnSpec spec = new InfoColumnSpec();
			spec.setAdInfoColumnId(ic.getAD_InfoColumn_ID());
			spec.setAdElementId(ic.getAD_Element_ID());
			spec.setColumnName(ic.getColumnName());
			spec.setName(ic.getName());
			spec.setDescription(ic.getDescription());
			spec.setHelp(ic.getHelp());
			spec.setSelectClause(ic.getSelectClause());
			spec.setAdReferenceId(ic.getAD_Reference_ID());
			spec.setAdReferenceValueId(ic.getAD_Reference_Value_ID());
			spec.setAdValRuleId(ic.getAD_Val_Rule_ID());
			spec.setDisplayed(ic.isDisplayed());
			spec.setSeqNo(ic.getSeqNo());
			spec.setQueryCriteria(ic.isQueryCriteria());
			spec.setSeqNoSelection(ic.getSeqNoSelection());
			spec.setIdentifier(ic.isIdentifier());
			spec.setKey(ic.isKey());
			spec.setRange(ic.isRange());
			spec.setMandatory(ic.isMandatory());
			spec.setReadOnly(ic.isReadOnly());
			spec.setQueryAfterChange(ic.isQueryAfterChange());
			spec.setAutocomplete(ic.isAutocomplete());
			spec.setCentrallyMaintained(ic.isCentrallyMaintained());
			spec.setQueryOperator(ic.getQueryOperator());
			spec.setQueryFunction(ic.getQueryFunction());
			spec.setDefaultValue(ic.getDefaultValue());
			spec.setDefaultValue2(ic.getDefaultValue2());
			spec.setPlaceholder(ic.getPlaceholder());
			spec.setPlaceholder2(ic.getPlaceholder2());
			spec.setDisplayLogic(ic.getDisplayLogic());
			spec.setInputFieldValidation(ic.getInputFieldValidation());
			spec.setAdFieldStyleId(ic.getAD_FieldStyle_ID());
			spec.setEntityType(ic.getEntityType());
			spec.setActive(ic.isActive());

			String selectClause = ic.getSelectClause() != null ? ic.getSelectClause().trim() : "";
			if (selectClause.matches("^[A-Za-z_][A-Za-z0-9_]*\\.[A-Za-z_][A-Za-z0-9_]*$")) {
				spec.setSourceTableAlias(selectClause.substring(0, selectClause.indexOf('.')));
				spec.setCustomExpression(false);
			} else {
				spec.setCustomExpression(true);
			}

			model.getColumns().add(spec);
			colIdToName.put(ic.getAD_InfoColumn_ID(), ic.getColumnName());
		}

		// Load info processes
		List<MInfoProcess> procs = new Query(ctx, MInfoProcess.Table_Name, "AD_InfoWindow_ID=? AND AD_Client_ID IN (0, ?)", trxName)
				.setParameters(iw.getAD_InfoWindow_ID(), clientId)
				.setOrderBy("SeqNo, AD_InfoProcess_ID")
				.list();
		for (MInfoProcess ip : procs) {
			InfoProcessSpec ps = new InfoProcessSpec();
			ps.setAdInfoProcessId(ip.getAD_InfoProcess_ID());
			ps.setAdProcessId(ip.getAD_Process_ID());
			ps.setLayoutType(ip.getLayoutType());
			ps.setSeqNo(ip.getSeqNo());
			ps.setDisplayLogic(ip.getDisplayLogic());
			ps.setImageUrl(ip.getImageURL());
			ps.setAdInfoColumnId(ip.getAD_InfoColumn_ID());
			if (ip.getAD_InfoColumn_ID() > 0 && colIdToName.containsKey(ip.getAD_InfoColumn_ID())) {
				ps.setColumnNameRef(colIdToName.get(ip.getAD_InfoColumn_ID()));
			}
			ps.setEntityType(ip.getEntityType());
			ps.setActive(ip.isActive());
			model.getProcesses().add(ps);
		}

		// Load related info windows
		List<MInfoRelated> rels = new Query(ctx, MInfoRelated.Table_Name, "AD_InfoWindow_ID=? AND AD_Client_ID IN (0, ?)", trxName)
				.setParameters(iw.getAD_InfoWindow_ID(), clientId)
				.setOrderBy("SeqNo, AD_InfoRelated_ID")
				.list();
		for (MInfoRelated ir : rels) {
			InfoRelatedSpec rs = new InfoRelatedSpec();
			rs.setAdInfoRelatedId(ir.getAD_InfoRelated_ID());
			rs.setName(ir.getName());
			rs.setRelatedInfoId(ir.getRelatedInfo_ID());
			rs.setRelatedColumnId(ir.getRelatedColumn_ID());
			rs.setParentRelatedColumnId(ir.getParentRelatedColumn_ID());
			if (ir.getParentRelatedColumn_ID() > 0 && colIdToName.containsKey(ir.getParentRelatedColumn_ID())) {
				rs.setParentColumnNameRef(colIdToName.get(ir.getParentRelatedColumn_ID()));
			}
			rs.setSeqNo(ir.getSeqNo());
			rs.setDisplayLogic(ir.getDisplayLogic());
			rs.setEntityType(ir.getEntityType());
			rs.setActive(ir.isActive());
			model.getRelatedInfos().add(rs);
		}

		// Load linked Menu (first active Info menu for this Info Window)
		if (includeMenu) {
			MMenu menu = new Query(ctx, MMenu.Table_Name, "Action=? AND AD_InfoWindow_ID=? AND AD_Client_ID IN (0, ?)", trxName)
					.setParameters(MMenu.ACTION_Info, iw.getAD_InfoWindow_ID(), clientId)
					.setOnlyActiveRecords(true)
					.setOrderBy("AD_Menu_ID")
					.first();
			if (menu != null) {
				model.setCreateMenu(true);
				model.setExistingMenuId(menu.getAD_Menu_ID());
				model.setMenuName(menu.getName());
				int treeId = getMenuTreeId(trxName);
				if (treeId > 0) {
					MTree_NodeMM node = new Query(ctx, MTree_NodeMM.Table_Name, "AD_Tree_ID=? AND Node_ID=? AND AD_Client_ID IN (0, ?)", trxName)
							.setParameters(treeId, menu.getAD_Menu_ID(), clientId)
							.first();
					if (node != null) {
						model.setParentMenuId(node.getParent_ID());
					}
				}
			} else {
				model.setMenuName(iw.getName());
			}
		} else {
			model.setMenuName(iw.getName());
		}

		return model;
	}

	/**
	 * Load an existing {@code AD_UserDef_Info} customization record merged on top of its
	 * base {@code AD_InfoWindow} into an {@link InfoWindowBuilderModel} in customization mode.
	 *
	 * @param ctx context
	 * @param adUserDefInfoId {@code AD_UserDef_Info_ID}
	 * @param trxName transaction name (optional)
	 * @return populated builder model in customization mode
	 */
	public InfoWindowBuilderModel loadFromUserDefInfo(Properties ctx, int adUserDefInfoId, String trxName) {
		MUserDefInfo udi = new MUserDefInfo(ctx, adUserDefInfoId, trxName);
		if (udi.getAD_UserDef_Info_ID() <= 0) {
			throw new AdempiereException("Info Window Customization not found: AD_UserDef_Info_ID=" + adUserDefInfoId);
		}
		if (udi.getAD_InfoWindow_ID() <= 0) {
			throw new AdempiereException("Info Window Customization has no base AD_InfoWindow_ID");
		}

		InfoWindowBuilderModel baseModel = loadFromExisting(ctx, udi.getAD_InfoWindow_ID(), false, trxName);
		InfoWindowBuilderModel model = loadFromExisting(ctx, udi.getAD_InfoWindow_ID(), false, trxName);

		model.setCustomizationMode(true);
		model.setAdUserDefInfoId(udi.getAD_UserDef_Info_ID());
		model.setUserDefRoleId(udi.getAD_Role_ID());
		model.setUserDefUserId(udi.getAD_User_ID());
		model.setUserDefLanguage(udi.getAD_Language());
		model.setActive(udi.isActive());
		model.setBaseModel(baseModel);

		// Apply header overrides
		if (!Util.isEmpty(udi.getName(), true)) {
			model.setName(udi.getName());
		}
		if (!Util.isEmpty(udi.getDescription(), true)) {
			model.setDescription(udi.getDescription());
		}
		if (!Util.isEmpty(udi.getHelp(), true)) {
			model.setHelp(udi.getHelp());
		}
		if (!Util.isEmpty(udi.getFromClause(), true)) {
			model.setFromClause(udi.getFromClause());
			model.getJoins().clear();
			parseFromClauseIntoModel(ctx, model);
		}
		if (udi.getAD_Window_ID() > 0) {
			model.setAdWindowId(udi.getAD_Window_ID());
		}
		if (udi.getPO_Window_ID() > 0) {
			model.setPoWindowId(udi.getPO_Window_ID());
		}
		if (!Util.isEmpty(udi.getIsShowInDashboard(), true)) {
			model.setShowInDashboard("Y".equalsIgnoreCase(udi.getIsShowInDashboard()));
		}
		if (udi.getSeqNo() > 0) {
			model.setSeqNo(udi.getSeqNo());
		}
		if (!Util.isEmpty(udi.getImageURL(), true)) {
			model.setImageUrl(udi.getImageURL());
		}

		// Apply column overrides
		List<MUserDefInfoColumn> udCols = new Query(ctx, MUserDefInfoColumn.Table_Name, "AD_UserDef_Info_ID=? AND AD_Client_ID=?", trxName)
				.setParameters(udi.getAD_UserDef_Info_ID(), udi.getAD_Client_ID())
				.setOnlyActiveRecords(true)
				.list();
		Map<Integer, MUserDefInfoColumn> udColByInfoColId = new HashMap<>();
		for (MUserDefInfoColumn udc : udCols) {
			udColByInfoColId.put(udc.getAD_InfoColumn_ID(), udc);
		}
		for (InfoColumnSpec spec : model.getColumns()) {
			MUserDefInfoColumn udc = udColByInfoColId.get(spec.getAdInfoColumnId());
			if (udc == null) {
				continue;
			}
			spec.setAdUserDefInfoColumnId(udc.getAD_UserDef_Info_Column_ID());
			if (!Util.isEmpty(udc.getName(), true)) {
				spec.setName(udc.getName());
			}
			if (!Util.isEmpty(udc.getDescription(), true)) {
				spec.setDescription(udc.getDescription());
			}
			if (!Util.isEmpty(udc.getHelp(), true)) {
				spec.setHelp(udc.getHelp());
			}
			if (!Util.isEmpty(udc.getIsDisplayed(), true)) {
				spec.setDisplayed("Y".equalsIgnoreCase(udc.getIsDisplayed()));
			}
			if (udc.getSeqNo() > 0) {
				spec.setSeqNo(udc.getSeqNo());
			}
			if (!Util.isEmpty(udc.getIsQueryCriteria(), true)) {
				spec.setQueryCriteria("Y".equalsIgnoreCase(udc.getIsQueryCriteria()));
			}
			if (udc.getSeqNoSelection() > 0) {
				spec.setSeqNoSelection(udc.getSeqNoSelection());
			}
			if (!Util.isEmpty(udc.getQueryOperator(), true)) {
				spec.setQueryOperator(udc.getQueryOperator());
			}
			if (!Util.isEmpty(udc.getQueryFunction(), true)) {
				spec.setQueryFunction(udc.getQueryFunction());
			}
			if (!Util.isEmpty(udc.getDefaultValue(), true)) {
				spec.setDefaultValue(udc.getDefaultValue());
			}
			if (!Util.isEmpty(udc.getPlaceholder(), true)) {
				spec.setPlaceholder(udc.getPlaceholder());
			}
			if (!Util.isEmpty(udc.getDisplayLogic(), true)) {
				spec.setDisplayLogic(udc.getDisplayLogic());
			}
			if (!Util.isEmpty(udc.getInputFieldValidation(), true)) {
				spec.setInputFieldValidation(udc.getInputFieldValidation());
			}
			if (!Util.isEmpty(udc.getIsMandatory(), true)) {
				spec.setMandatory("Y".equalsIgnoreCase(udc.getIsMandatory()));
			}
			if (!Util.isEmpty(udc.getIsReadOnly(), true)) {
				spec.setReadOnly("Y".equalsIgnoreCase(udc.getIsReadOnly()));
			}
			if (!Util.isEmpty(udc.getIsQueryAfterChange(), true)) {
				spec.setQueryAfterChange("Y".equalsIgnoreCase(udc.getIsQueryAfterChange()));
			}
			if (!Util.isEmpty(udc.getIsAutocomplete(), true)) {
				spec.setAutocomplete("Y".equalsIgnoreCase(udc.getIsAutocomplete()));
			}
			if (udc.getAD_Reference_ID() > 0) {
				spec.setAdReferenceId(udc.getAD_Reference_ID());
			}
			if (udc.getAD_Reference_Value_ID() > 0) {
				spec.setAdReferenceValueId(udc.getAD_Reference_Value_ID());
			}
			if (udc.getAD_Val_Rule_ID() > 0) {
				spec.setAdValRuleId(udc.getAD_Val_Rule_ID());
			}
			if (udc.getAD_FieldStyle_ID() > 0) {
				spec.setAdFieldStyleId(udc.getAD_FieldStyle_ID());
			}
		}
		model.getColumns().sort(Comparator.comparingInt(InfoColumnSpec::getSeqNo)
				.thenComparingInt(InfoColumnSpec::getAdInfoColumnId));

		// Apply related info overrides
		List<MUserDefInfoRelated> udRels = new Query(ctx, MUserDefInfoRelated.Table_Name, "AD_UserDef_Info_ID=? AND AD_Client_ID=?", trxName)
				.setParameters(udi.getAD_UserDef_Info_ID(), udi.getAD_Client_ID())
				.setOnlyActiveRecords(true)
				.list();
		Map<Integer, MUserDefInfoRelated> udRelByInfoRelId = new HashMap<>();
		for (MUserDefInfoRelated udr : udRels) {
			udRelByInfoRelId.put(udr.getAD_InfoRelated_ID(), udr);
		}
		for (InfoRelatedSpec rs : model.getRelatedInfos()) {
			MUserDefInfoRelated udr = udRelByInfoRelId.get(rs.getAdInfoRelatedId());
			if (udr == null) {
				continue;
			}
			rs.setAdUserDefInfoRelatedId(udr.getAD_UserDef_Info_Related_ID());
			if (!Util.isEmpty(udr.getName(), true)) {
				rs.setName(udr.getName());
			}
			if (!Util.isEmpty(udr.getDescription(), true)) {
				rs.setDescription(udr.getDescription());
			}
			if (!Util.isEmpty(udr.getHelp(), true)) {
				rs.setHelp(udr.getHelp());
			}
			if (udr.getSeqNo() > 0) {
				rs.setSeqNo(udr.getSeqNo());
			}
			if (!Util.isEmpty(udr.getDisplayLogic(), true)) {
				rs.setDisplayLogic(udr.getDisplayLogic());
			}
		}
		model.getRelatedInfos().sort(Comparator.comparingInt(InfoRelatedSpec::getSeqNo)
				.thenComparingInt(InfoRelatedSpec::getAdInfoRelatedId));

		return model;
	}

	/**
	 * Persist a customization-mode {@link InfoWindowBuilderModel} into {@code AD_UserDef_Info},
	 * {@code AD_UserDef_Info_Column}, and {@code AD_UserDef_Info_Related} using diff-only persistence
	 * against {@link InfoWindowBuilderModel#getBaseModel()}.
	 *
	 * @param ctx context
	 * @param model builder model in customization mode
	 * @param trxName optional transaction name
	 * @return saved {@link MUserDefInfo}
	 */
	public MUserDefInfo saveUserDefInfo(Properties ctx, InfoWindowBuilderModel model, String trxName) {
		if (model == null || !model.isCustomizationMode()) {
			throw new AdempiereException("Model is not in Info Window Customization mode");
		}
		if (model.getAdInfoWindowId() <= 0) {
			throw new AdempiereException("Base AD_InfoWindow_ID is required");
		}

		ValidationResult vr = validate(ctx, model);
		if (!vr.isValid()) {
			throw new AdempiereException(vr.getErrorMessage());
		}

		InfoWindowBuilderModel base = model.getBaseModel() != null
				? model.getBaseModel()
				: loadFromExisting(ctx, model.getAdInfoWindowId(), false, trxName);

		Trx localTrx = null;
		String trx = trxName;
		if (Util.isEmpty(trx, true)) {
			localTrx = Trx.get(Trx.createTrxName("IWBUD_"), true);
			trx = localTrx.getTrxName();
		}

		try {
			MUserDefInfo udi = model.getAdUserDefInfoId() > 0
					? new MUserDefInfo(ctx, model.getAdUserDefInfoId(), trx)
					: new MUserDefInfo(ctx, 0, trx);
			udi.setAD_InfoWindow_ID(model.getAdInfoWindowId());
			if (udi.is_new()) {
				if (model.getUserDefRoleId() > 0) {
					MRole role = new MRole(ctx, model.getUserDefRoleId(), trx);
					if (role.getAD_Role_ID() <= 0 || role.getAD_Client_ID() != udi.getAD_Client_ID()) {
						throw new AdempiereException("Invalid AD_Role_ID for Info Window Customization");
					}
					udi.setAD_Role_ID(role.getAD_Role_ID());
				}
				if (model.getUserDefUserId() > 0) {
					MUser user = new MUser(ctx, model.getUserDefUserId(), trx);
					if (user.getAD_User_ID() <= 0
							|| (user.getAD_Client_ID() != 0 && user.getAD_Client_ID() != udi.getAD_Client_ID())) {
						throw new AdempiereException("Invalid AD_User_ID for Info Window Customization");
					}
					udi.setAD_User_ID(user.getAD_User_ID());
				}
				if (!Util.isEmpty(model.getUserDefLanguage(), true)) {
					udi.setAD_Language(model.getUserDefLanguage().trim());
				}
			}
			udi.setIsActive(model.isActive());

			udi.setName(diffString(model.getName(), base.getName()));
			udi.setDescription(diffString(model.getDescription(), base.getDescription()));
			udi.setHelp(diffString(model.getHelp(), base.getHelp()));
			udi.setFromClause(diffString(model.getFromClause(), base.getFromClause()));
			udi.setAD_Window_ID(model.getAdWindowId() != base.getAdWindowId() ? model.getAdWindowId() : 0);
			udi.setPO_Window_ID(model.getPoWindowId() != base.getPoWindowId() ? model.getPoWindowId() : 0);
			udi.setIsShowInDashboard(model.isShowInDashboard() != base.isShowInDashboard()
					? (model.isShowInDashboard() ? "Y" : "N")
					: null);
			udi.setSeqNo(model.getSeqNo() != base.getSeqNo() && model.getSeqNo() > 0 ? model.getSeqNo() : 0);
			udi.setImageURL(diffString(model.getImageUrl(), base.getImageUrl()));
			udi.saveEx();

			// Reconcile AD_UserDef_Info_Column (diff-only)
			Map<Integer, InfoColumnSpec> baseColsById = new HashMap<>();
			for (InfoColumnSpec bc : base.getColumns()) {
				baseColsById.put(bc.getAdInfoColumnId(), bc);
			}
			List<MUserDefInfoColumn> existingUdCols = new Query(ctx, MUserDefInfoColumn.Table_Name, "AD_UserDef_Info_ID=? AND AD_Client_ID=?", trx)
					.setParameters(udi.getAD_UserDef_Info_ID(), udi.getAD_Client_ID())
					.list();
			Map<Integer, MUserDefInfoColumn> existingByInfoColId = new HashMap<>();
			for (MUserDefInfoColumn udc : existingUdCols) {
				existingByInfoColId.put(udc.getAD_InfoColumn_ID(), udc);
			}

			for (InfoColumnSpec spec : model.getColumns()) {
				InfoColumnSpec baseCol = baseColsById.get(spec.getAdInfoColumnId());
				if (baseCol == null || spec.getAdInfoColumnId() <= 0) {
					continue;
				}
				MUserDefInfoColumn existing = existingByInfoColId.get(spec.getAdInfoColumnId());
				if (!isColumnDiff(spec, baseCol)) {
					if (existing != null) {
						existing.deleteEx(true);
					}
					spec.setAdUserDefInfoColumnId(0);
					continue;
				}

				MUserDefInfoColumn udc = existing != null ? existing : new MUserDefInfoColumn(ctx, 0, trx);
				udc.setAD_UserDef_Info_ID(udi.getAD_UserDef_Info_ID());
				udc.setAD_InfoColumn_ID(spec.getAdInfoColumnId());
				udc.setIsActive(true);
				udc.setName(diffString(spec.getName(), baseCol.getName()));
				udc.setDescription(diffString(spec.getDescription(), baseCol.getDescription()));
				udc.setHelp(diffString(spec.getHelp(), baseCol.getHelp()));
				udc.setIsDisplayed(spec.isDisplayed() != baseCol.isDisplayed() ? (spec.isDisplayed() ? "Y" : "N") : null);
				udc.setSeqNo(spec.getSeqNo() != baseCol.getSeqNo() && spec.getSeqNo() > 0 ? spec.getSeqNo() : 0);
				udc.setIsQueryCriteria(spec.isQueryCriteria() != baseCol.isQueryCriteria() ? (spec.isQueryCriteria() ? "Y" : "N") : null);
				udc.setSeqNoSelection(spec.getSeqNoSelection() != baseCol.getSeqNoSelection() && spec.getSeqNoSelection() > 0 ? spec.getSeqNoSelection() : 0);
				udc.setQueryOperator(diffString(spec.getQueryOperator(), baseCol.getQueryOperator()));
				udc.setQueryFunction(diffString(spec.getQueryFunction(), baseCol.getQueryFunction()));
				udc.setDefaultValue(diffString(spec.getDefaultValue(), baseCol.getDefaultValue()));
				udc.setPlaceholder(diffString(spec.getPlaceholder(), baseCol.getPlaceholder()));
				udc.setDisplayLogic(diffString(spec.getDisplayLogic(), baseCol.getDisplayLogic()));
				udc.setInputFieldValidation(diffString(spec.getInputFieldValidation(), baseCol.getInputFieldValidation()));
				udc.setIsMandatory(spec.isMandatory() != baseCol.isMandatory() ? (spec.isMandatory() ? "Y" : "N") : null);
				udc.setIsReadOnly(spec.isReadOnly() != baseCol.isReadOnly() ? (spec.isReadOnly() ? "Y" : "N") : null);
				udc.setIsQueryAfterChange(spec.isQueryAfterChange() != baseCol.isQueryAfterChange() ? (spec.isQueryAfterChange() ? "Y" : "N") : null);
				udc.setIsAutocomplete(spec.isAutocomplete() != baseCol.isAutocomplete() ? (spec.isAutocomplete() ? "Y" : "N") : null);
				udc.setAD_Reference_ID(spec.getAdReferenceId() != baseCol.getAdReferenceId() ? spec.getAdReferenceId() : 0);
				udc.setAD_Reference_Value_ID(spec.getAdReferenceValueId() != baseCol.getAdReferenceValueId() ? spec.getAdReferenceValueId() : 0);
				udc.setAD_Val_Rule_ID(spec.getAdValRuleId() != baseCol.getAdValRuleId() ? spec.getAdValRuleId() : 0);
				udc.setAD_FieldStyle_ID(spec.getAdFieldStyleId() != baseCol.getAdFieldStyleId() ? spec.getAdFieldStyleId() : 0);
				udc.saveEx();
				spec.setAdUserDefInfoColumnId(udc.getAD_UserDef_Info_Column_ID());
			}

			// Reconcile AD_UserDef_Info_Related (diff-only)
			Map<Integer, InfoRelatedSpec> baseRelsById = new HashMap<>();
			for (InfoRelatedSpec br : base.getRelatedInfos()) {
				baseRelsById.put(br.getAdInfoRelatedId(), br);
			}
			List<MUserDefInfoRelated> existingUdRels = new Query(ctx, MUserDefInfoRelated.Table_Name, "AD_UserDef_Info_ID=? AND AD_Client_ID=?", trx)
					.setParameters(udi.getAD_UserDef_Info_ID(), udi.getAD_Client_ID())
					.list();
			Map<Integer, MUserDefInfoRelated> existingByInfoRelId = new HashMap<>();
			for (MUserDefInfoRelated udr : existingUdRels) {
				existingByInfoRelId.put(udr.getAD_InfoRelated_ID(), udr);
			}

			for (InfoRelatedSpec rs : model.getRelatedInfos()) {
				InfoRelatedSpec baseRel = baseRelsById.get(rs.getAdInfoRelatedId());
				if (baseRel == null || rs.getAdInfoRelatedId() <= 0) {
					continue;
				}
				MUserDefInfoRelated existing = existingByInfoRelId.get(rs.getAdInfoRelatedId());
				if (!isRelatedDiff(rs, baseRel)) {
					if (existing != null) {
						existing.deleteEx(true);
					}
					rs.setAdUserDefInfoRelatedId(0);
					continue;
				}

				MUserDefInfoRelated udr = existing != null ? existing : new MUserDefInfoRelated(ctx, 0, trx);
				udr.setAD_UserDef_Info_ID(udi.getAD_UserDef_Info_ID());
				udr.setAD_InfoRelated_ID(rs.getAdInfoRelatedId());
				udr.setIsActive(true);
				udr.setName(diffString(rs.getName(), baseRel.getName()));
				udr.setDescription(diffString(rs.getDescription(), baseRel.getDescription()));
				udr.setHelp(diffString(rs.getHelp(), baseRel.getHelp()));
				udr.setSeqNo(rs.getSeqNo() != baseRel.getSeqNo() && rs.getSeqNo() > 0 ? rs.getSeqNo() : 0);
				udr.setDisplayLogic(diffString(rs.getDisplayLogic(), baseRel.getDisplayLogic()));
				udr.saveEx();
				rs.setAdUserDefInfoRelatedId(udr.getAD_UserDef_Info_Related_ID());
			}

			if (localTrx != null) {
				localTrx.commit(true);
			}

			model.setAdUserDefInfoId(udi.getAD_UserDef_Info_ID());
			CacheMgt.get().reset(MUserDefInfo.Table_Name);
			CacheMgt.get().reset(MUserDefInfoColumn.Table_Name);
			CacheMgt.get().reset(MUserDefInfoRelated.Table_Name);
			return udi;
		} catch (Exception e) {
			if (localTrx != null) {
				localTrx.rollback();
			}
			if (e instanceof AdempiereException) {
				throw (AdempiereException) e;
			}
			throw new AdempiereException(e.getMessage(), e);
		} finally {
			if (localTrx != null) {
				localTrx.close();
			}
		}
	}

	/**
	 * @return true if the given column differs from its base {@code AD_InfoColumn} in customization mode
	 */
	public boolean isColumnCustomized(InfoWindowBuilderModel model, InfoColumnSpec spec) {
		if (model == null || !model.isCustomizationMode() || model.getBaseModel() == null || spec == null) {
			return false;
		}
		for (InfoColumnSpec bc : model.getBaseModel().getColumns()) {
			if (bc.getAdInfoColumnId() == spec.getAdInfoColumnId()) {
				return isColumnDiff(spec, bc);
			}
		}
		return false;
	}

	/**
	 * Reset a customized column back to its base {@code AD_InfoColumn} values.
	 */
	public void resetColumnToBase(InfoWindowBuilderModel model, InfoColumnSpec spec) {
		if (model == null || !model.isCustomizationMode() || model.getBaseModel() == null || spec == null) {
			return;
		}
		for (InfoColumnSpec bc : model.getBaseModel().getColumns()) {
			if (bc.getAdInfoColumnId() == spec.getAdInfoColumnId()) {
				spec.setName(bc.getName());
				spec.setDescription(bc.getDescription());
				spec.setHelp(bc.getHelp());
				spec.setDisplayed(bc.isDisplayed());
				spec.setSeqNo(bc.getSeqNo());
				spec.setQueryCriteria(bc.isQueryCriteria());
				spec.setSeqNoSelection(bc.getSeqNoSelection());
				spec.setQueryOperator(bc.getQueryOperator());
				spec.setQueryFunction(bc.getQueryFunction());
				spec.setDefaultValue(bc.getDefaultValue());
				spec.setPlaceholder(bc.getPlaceholder());
				spec.setDisplayLogic(bc.getDisplayLogic());
				spec.setInputFieldValidation(bc.getInputFieldValidation());
				spec.setMandatory(bc.isMandatory());
				spec.setReadOnly(bc.isReadOnly());
				spec.setQueryAfterChange(bc.isQueryAfterChange());
				spec.setAutocomplete(bc.isAutocomplete());
				spec.setAdReferenceId(bc.getAdReferenceId());
				spec.setAdReferenceValueId(bc.getAdReferenceValueId());
				spec.setAdValRuleId(bc.getAdValRuleId());
				spec.setAdFieldStyleId(bc.getAdFieldStyleId());
				return;
			}
		}
	}

	/**
	 * Hide (set {@code IsDisplayed=false} and {@code IsQueryCriteria=false}) all columns
	 * whose {@code SelectClause} references the given table alias. Used in customization mode
	 * when a join is removed, since {@code AD_UserDef_Info_Column} hides columns rather than deleting them.
	 *
	 * @param model builder model
	 * @param alias removed table alias or name
	 * @return number of columns hidden
	 */
	private static final Pattern SQL_SIMPLE_IDENTIFIER = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");

	/**
	 * Safely rewrite alias-qualified SQL references (e.g. {@code oldAlias.Column}) to
	 * {@code newAlias.Column} across the model's columns, joins, WHERE, ORDER BY, and
	 * other clauses. Single-quoted string literals, double-quoted identifiers, comments,
	 * context variables ({@code @...@}), and subqueries that re-declare {@code oldAlias}
	 * are left untouched.
	 *
	 * @param model builder model
	 * @param oldAlias previous alias (or table name when unaliased)
	 * @param newAlias new alias (or table name when unaliased)
	 * @return number of fields/expressions updated
	 */
	public int renameAliasReferences(InfoWindowBuilderModel model, String oldAlias, String newAlias) {
		if (model == null || Util.isEmpty(oldAlias, true) || Util.isEmpty(newAlias, true)) {
			return 0;
		}
		String oldName = oldAlias.trim();
		String newName = newAlias.trim();
		if (oldName.equals(newName)
				|| !SQL_SIMPLE_IDENTIFIER.matcher(oldName).matches()
				|| !SQL_SIMPLE_IDENTIFIER.matcher(newName).matches()) {
			return 0;
		}

		int updated = 0;
		String rewritten = rewriteAliasQualifier(model.getWhereClause(), oldName, newName);
		if (!Objects.equals(model.getWhereClause(), rewritten)) {
			model.setWhereClause(rewritten);
			updated++;
		}
		rewritten = rewriteAliasQualifier(model.getOrderByClause(), oldName, newName);
		if (!Objects.equals(model.getOrderByClause(), rewritten)) {
			model.setOrderByClause(rewritten);
			updated++;
		}
		rewritten = rewriteAliasQualifier(model.getOtherClause(), oldName, newName);
		if (!Objects.equals(model.getOtherClause(), rewritten)) {
			model.setOtherClause(rewritten);
			updated++;
		}

		for (JoinSpec join : model.getJoins()) {
			if (!Util.isEmpty(join.getLeftAlias(), true)
					&& oldName.equalsIgnoreCase(join.getLeftAlias().trim())
					&& !newName.equals(join.getLeftAlias().trim())) {
				join.setLeftAlias(newName);
				updated++;
			}
			String customOn = join.getCustomOnClause();
			if (!Util.isEmpty(customOn, true)) {
				rewritten = rewriteAliasQualifier(customOn, oldName, newName);
				if (!Objects.equals(customOn, rewritten)) {
					join.setCustomOnClause(rewritten);
					updated++;
				}
			}
		}

		for (InfoColumnSpec spec : model.getColumns()) {
			if (!Util.isEmpty(spec.getSourceTableAlias(), true)
					&& oldName.equalsIgnoreCase(spec.getSourceTableAlias().trim())
					&& !newName.equals(spec.getSourceTableAlias().trim())) {
				spec.setSourceTableAlias(newName);
				updated++;
			}
			String sel = spec.getSelectClause();
			if (!Util.isEmpty(sel, true)) {
				rewritten = rewriteAliasQualifier(sel, oldName, newName);
				if (!Objects.equals(sel, rewritten)) {
					spec.setSelectClause(rewritten);
					updated++;
				}
			}
		}
		return updated;
	}

	private String rewriteAliasQualifier(String sql, String oldAlias, String newAlias) {
		if (Util.isEmpty(sql, true)) {
			return sql;
		}
		Pattern shadowPattern = Pattern.compile(
				"(?i)(?<![A-Za-z0-9_])(?:FROM|JOIN)\\s+[A-Za-z_][A-Za-z0-9_]*\\s+(?:AS\\s+)?"
						+ Pattern.quote(oldAlias) + "(?![A-Za-z0-9_])");
		if (isSelectQueryShadowingAlias(sql, shadowPattern)) {
			return sql;
		}
		StringBuilder sb = new StringBuilder(sql.length() + 16);
		int len = sql.length();
		int i = 0;
		while (i < len) {
			char ch = sql.charAt(i);
			if (ch == '\'' || ch == '"') {
				int end = findClosingQuote(sql, i, ch);
				sb.append(sql, i, end);
				i = end;
			} else if (ch == '-' && i + 1 < len && sql.charAt(i + 1) == '-') {
				int end = sql.indexOf('\n', i + 2);
				if (end < 0) {
					end = len;
				}
				sb.append(sql, i, end);
				i = end;
			} else if (ch == '/' && i + 1 < len && sql.charAt(i + 1) == '*') {
				int end = sql.indexOf("*/", i + 2);
				end = end < 0 ? len : end + 2;
				sb.append(sql, i, end);
				i = end;
			} else if (ch == '@') {
				int end = findContextVariableEnd(sql, i);
				if (end > i) {
					sb.append(sql, i, end);
					i = end;
				} else {
					sb.append(ch);
					i++;
				}
			} else if (ch == '(') {
				int closeIdx = findMatchingCloseParen(sql, i);
				if (closeIdx > i) {
					String inner = sql.substring(i + 1, closeIdx);
					if (isSelectQueryShadowingAlias(inner, shadowPattern)) {
						sb.append(sql, i, closeIdx + 1);
						i = closeIdx + 1;
						continue;
					}
				}
				sb.append(ch);
				i++;
			} else if (isIdentifierStart(ch)) {
				boolean precededByIdentOrDot = i > 0 && (isIdentifierPart(sql.charAt(i - 1)) || sql.charAt(i - 1) == '.');
				int end = i + 1;
				while (end < len && isIdentifierPart(sql.charAt(end))) {
					end++;
				}
				String ident = sql.substring(i, end);
				if (!precededByIdentOrDot
						&& ident.equalsIgnoreCase(oldAlias)
						&& end < len && sql.charAt(end) == '.'
						&& end + 1 < len) {
					char afterDot = sql.charAt(end + 1);
					if (isIdentifierStart(afterDot) || afterDot == '"' || afterDot == '*') {
						sb.append(newAlias);
						i = end;
						continue;
					}
				}
				sb.append(ident);
				i = end;
			} else {
				sb.append(ch);
				i++;
			}
		}
		return sb.toString();
	}

	private boolean isSelectQueryShadowingAlias(String expr, Pattern shadowPattern) {
		String trimmed = expr.trim();
		if (trimmed.length() < 7
				|| !trimmed.substring(0, 6).equalsIgnoreCase("SELECT")
				|| !Character.isWhitespace(trimmed.charAt(6))) {
			return false;
		}
		return shadowPattern.matcher(maskQuotesAndComments(trimmed)).find();
	}

	private String maskQuotesAndComments(String sql) {
		StringBuilder sb = new StringBuilder(sql.length());
		int len = sql.length();
		int i = 0;
		while (i < len) {
			char ch = sql.charAt(i);
			if (ch == '\'' || ch == '"') {
				int end = findClosingQuote(sql, i, ch);
				for (int j = i; j < end; j++) {
					sb.append(' ');
				}
				i = end;
			} else if (ch == '-' && i + 1 < len && sql.charAt(i + 1) == '-') {
				int end = sql.indexOf('\n', i + 2);
				if (end < 0) {
					end = len;
				}
				for (int j = i; j < end; j++) {
					sb.append(' ');
				}
				i = end;
			} else if (ch == '/' && i + 1 < len && sql.charAt(i + 1) == '*') {
				int end = sql.indexOf("*/", i + 2);
				end = end < 0 ? len : end + 2;
				for (int j = i; j < end; j++) {
					sb.append(' ');
				}
				i = end;
			} else {
				sb.append(ch);
				i++;
			}
		}
		return sb.toString();
	}

	private int findClosingQuote(String sql, int start, char quote) {
		int len = sql.length();
		int i = start + 1;
		while (i < len) {
			if (sql.charAt(i) == quote) {
				if (i + 1 < len && sql.charAt(i + 1) == quote) {
					i += 2;
				} else {
					return i + 1;
				}
			} else {
				i++;
			}
		}
		return len;
	}

	private int findContextVariableEnd(String sql, int start) {
		int len = sql.length();
		for (int i = start + 1; i < len; i++) {
			char c = sql.charAt(i);
			if (c == '@') {
				return i > start + 1 ? i + 1 : -1;
			}
			if (Character.isWhitespace(c)) {
				return -1;
			}
		}
		return -1;
	}

	private int findMatchingCloseParen(String sql, int openIdx) {
		int len = sql.length();
		int depth = 0;
		int i = openIdx;
		while (i < len) {
			char ch = sql.charAt(i);
			if (ch == '\'' || ch == '"') {
				i = findClosingQuote(sql, i, ch);
			} else if (ch == '-' && i + 1 < len && sql.charAt(i + 1) == '-') {
				int end = sql.indexOf('\n', i + 2);
				i = end < 0 ? len : end;
			} else if (ch == '/' && i + 1 < len && sql.charAt(i + 1) == '*') {
				int end = sql.indexOf("*/", i + 2);
				i = end < 0 ? len : end + 2;
			} else if (ch == '(') {
				depth++;
				i++;
			} else if (ch == ')') {
				depth--;
				if (depth == 0) {
					return i;
				}
				i++;
			} else {
				i++;
			}
		}
		return -1;
	}

	private boolean isIdentifierStart(char ch) {
		return (ch >= 'A' && ch <= 'Z') || (ch >= 'a' && ch <= 'z') || ch == '_';
	}

	private boolean isIdentifierPart(char ch) {
		return isIdentifierStart(ch) || (ch >= '0' && ch <= '9');
	}

	public int hideColumnsForAlias(InfoWindowBuilderModel model, String alias) {
		if (model == null || Util.isEmpty(alias, true)) {
			return 0;
		}
		Pattern aliasPattern = Pattern.compile("(?i)(?<![A-Za-z0-9_])" + Pattern.quote(alias.trim()) + "\\.");
		int hidden = 0;
		for (InfoColumnSpec spec : model.getColumns()) {
			String sel = spec.getSelectClause();
			if (!Util.isEmpty(sel, true) && aliasPattern.matcher(sel).find()) {
				if (spec.isDisplayed() || spec.isQueryCriteria()) {
					spec.setDisplayed(false);
					spec.setQueryCriteria(false);
					hidden++;
				}
			}
		}
		return hidden;
	}

	private boolean isColumnDiff(InfoColumnSpec spec, InfoColumnSpec base) {
		return isStringOverride(spec.getName(), base.getName())
				|| isStringOverride(spec.getDescription(), base.getDescription())
				|| isStringOverride(spec.getHelp(), base.getHelp())
				|| spec.isDisplayed() != base.isDisplayed()
				|| spec.getSeqNo() != base.getSeqNo()
				|| spec.isQueryCriteria() != base.isQueryCriteria()
				|| spec.getSeqNoSelection() != base.getSeqNoSelection()
				|| isStringOverride(spec.getQueryOperator(), base.getQueryOperator())
				|| isStringOverride(spec.getQueryFunction(), base.getQueryFunction())
				|| isStringOverride(spec.getDefaultValue(), base.getDefaultValue())
				|| isStringOverride(spec.getPlaceholder(), base.getPlaceholder())
				|| isStringOverride(spec.getDisplayLogic(), base.getDisplayLogic())
				|| isStringOverride(spec.getInputFieldValidation(), base.getInputFieldValidation())
				|| spec.isMandatory() != base.isMandatory()
				|| spec.isReadOnly() != base.isReadOnly()
				|| spec.isQueryAfterChange() != base.isQueryAfterChange()
				|| spec.isAutocomplete() != base.isAutocomplete()
				|| spec.getAdReferenceId() != base.getAdReferenceId()
				|| spec.getAdReferenceValueId() != base.getAdReferenceValueId()
				|| spec.getAdValRuleId() != base.getAdValRuleId()
				|| spec.getAdFieldStyleId() != base.getAdFieldStyleId();
	}

	private boolean isRelatedDiff(InfoRelatedSpec spec, InfoRelatedSpec base) {
		return isStringOverride(spec.getName(), base.getName())
				|| isStringOverride(spec.getDescription(), base.getDescription())
				|| isStringOverride(spec.getHelp(), base.getHelp())
				|| spec.getSeqNo() != base.getSeqNo()
				|| isStringOverride(spec.getDisplayLogic(), base.getDisplayLogic());
	}

	private boolean isStringOverride(String current, String base) {
		return diffString(current, base) != null;
	}

	private String diffString(String current, String base) {
		String c = norm(current);
		String b = norm(base);
		return (c.isEmpty() || Objects.equals(c, b)) ? null : c;
	}

	private String norm(String s) {
		return Util.isEmpty(s, true) ? "" : s.trim();
	}

	/**
	 * Suggest foreign-key joins from all tables currently present in {@code model.getFromClause()}.
	 *
	 * @param ctx context
	 * @param model builder model
	 * @return prioritized list of FK join suggestions
	 */
	public List<JoinSuggestion> suggestForeignKeyJoins(Properties ctx, InfoWindowBuilderModel model) {
		List<JoinSuggestion> suggestions = new ArrayList<>();
		TableInfo[] tableInfos = parseTableInfos(model.getFromClause());
		if (tableInfos == null || tableInfos.length == 0) {
			return suggestions;
		}

		Set<String> usedAliases = new HashSet<>();
		for (TableInfo ti : tableInfos) {
			String alias = !Util.isEmpty(ti.getSynonym(), true) ? ti.getSynonym() : ti.getTableName();
			usedAliases.add(alias.toLowerCase(Locale.ROOT));
		}

		Set<String> existingJoinKeys = new HashSet<>();
		for (JoinSpec js : model.getJoins()) {
			if (!Util.isEmpty(js.getLeftAlias(), true) && !Util.isEmpty(js.getLeftColumnName(), true)) {
				existingJoinKeys.add((js.getLeftAlias() + "." + js.getLeftColumnName()).toLowerCase(Locale.ROOT));
			}
		}

		for (TableInfo ti : tableInfos) {
			MTable sourceTable = MTable.get(ctx, ti.getTableName());
			if (sourceTable == null || sourceTable.getAD_Table_ID() <= 0) {
				continue;
			}
			String fromAlias = !Util.isEmpty(ti.getSynonym(), true) ? ti.getSynonym() : ti.getTableName();
			MColumn[] columns = sourceTable.getColumns(false);
			for (MColumn col : columns) {
				if (!col.isActive() || col.isKey() || col.isVirtualColumn()) {
					continue;
				}
				int refId = col.getAD_Reference_ID();
				if (DisplayType.isList(refId) || refId == DisplayType.ID) {
					continue;
				}
				if (refId == DisplayType.TableDir && (col.getColumnName() == null || col.getColumnName().length() <= 3)) {
					continue;
				}
				if (!DisplayType.isLookup(refId)
						&& refId != DisplayType.Location
						&& refId != DisplayType.Account
						&& refId != DisplayType.Locator
						&& refId != DisplayType.PAttribute
						&& refId != DisplayType.Assignment) {
					continue;
				}

				String fkKey = (fromAlias + "." + col.getColumnName()).toLowerCase(Locale.ROOT);
				if (existingJoinKeys.contains(fkKey)) {
					continue;
				}

				String targetTableName;
				try {
					targetTableName = col.getReferenceTableName();
				} catch (Exception e) {
					continue;
				}
				if (Util.isEmpty(targetTableName, true) || "AD_Ref_List".equalsIgnoreCase(targetTableName)) {
					continue;
				}

				MTable targetTable = MTable.get(ctx, targetTableName);
				if (targetTable == null || targetTable.getAD_Table_ID() <= 0) {
					continue;
				}

				String[] keyCols = targetTable.getKeyColumns();
				String targetKeyCol = (keyCols != null && keyCols.length > 0)
						? keyCols[0]
						: targetTableName + "_ID";

				String suggestedAlias = generateUniqueAlias(targetTableName, usedAliases);

				JoinSuggestion suggestion = new JoinSuggestion();
				suggestion.setFromAlias(fromAlias);
				suggestion.setFromColumnName(col.getColumnName());
				suggestion.setFromColumnLabel(col.getName());
				suggestion.setTargetTableId(targetTable.getAD_Table_ID());
				suggestion.setTargetTableName(targetTable.getTableName());
				suggestion.setTargetTableLabel(targetTable.getName());
				suggestion.setTargetKeyColumnName(targetKeyCol);
				suggestion.setSuggestedAlias(suggestedAlias);
				suggestion.setRecommendedJoinType(col.isMandatory()
						? InfoWindowBuilderModel.JOIN_INNER
						: InfoWindowBuilderModel.JOIN_LEFT_OUTER);
				boolean isSystemFk = SYSTEM_FK_COLUMNS.contains(col.getColumnName().toUpperCase(Locale.ROOT));
				suggestion.setPriority(isSystemFk ? 100 : 10);
				suggestions.add(suggestion);
			}
		}

		suggestions.sort(Comparator.comparingInt(JoinSuggestion::getPriority)
				.thenComparing(JoinSuggestion::getFromAlias, String.CASE_INSENSITIVE_ORDER)
				.thenComparing(JoinSuggestion::getFromColumnName, String.CASE_INSENSITIVE_ORDER));
		return suggestions;
	}

	/**
	 * Rebuild {@code FromClause} from the primary table, primary alias, and {@link JoinSpec}s.
	 *
	 * @param ctx context
	 * @param model builder model
	 * @return rebuilt SQL FROM clause
	 */
	public String buildFromClause(Properties ctx, InfoWindowBuilderModel model) {
		MTable primaryTable = MTable.get(ctx, model.getAdTableId());
		if (primaryTable == null || primaryTable.getAD_Table_ID() <= 0) {
			return model.getFromClause();
		}

		StringBuilder sb = new StringBuilder();
		sb.append(primaryTable.getTableName());
		if (!Util.isEmpty(model.getPrimaryAlias(), true)) {
			sb.append(" ").append(model.getPrimaryAlias().trim());
		}

		for (JoinSpec join : model.getJoins()) {
			if (Util.isEmpty(join.getRightTableName(), true)) {
				continue;
			}
			sb.append("\n").append(join.toSql());
		}
		String built = sb.toString();
		model.setFromClause(built);
		return built;
	}

	/**
	 * Rebuild {@code FromClause} using {@link Env#getCtx()}.
	 *
	 * @param model builder model
	 * @return rebuilt SQL FROM clause
	 */
	public String buildFromClause(InfoWindowBuilderModel model) {
		return buildFromClause(Env.getCtx(), model);
	}

	/**
	 * Return all active {@link MColumn}s for every table/alias parsed from {@code model.getFromClause()}.
	 *
	 * @param ctx context
	 * @param model builder model
	 * @return list of table column groups in FROM-clause order
	 */
	public List<TableColumnsGroup> getAvailableTableColumns(Properties ctx, InfoWindowBuilderModel model) {
		List<TableColumnsGroup> groups = new ArrayList<>();
		TableInfo[] tableInfos = parseTableInfos(model.getFromClause());
		if (tableInfos == null || tableInfos.length == 0) {
			if (model.getAdTableId() > 0) {
				MTable primary = MTable.get(ctx, model.getAdTableId());
				if (primary != null && primary.getAD_Table_ID() > 0) {
					String alias = !Util.isEmpty(model.getPrimaryAlias(), true)
							? model.getPrimaryAlias().trim()
							: primary.getTableName();
					groups.add(new TableColumnsGroup(alias, primary, getActiveColumns(primary)));
				}
			}
			return groups;
		}

		Set<String> seenAliases = new HashSet<>();
		for (TableInfo ti : tableInfos) {
			MTable table = MTable.get(ctx, ti.getTableName());
			if (table == null || table.getAD_Table_ID() <= 0) {
				continue;
			}
			String alias = !Util.isEmpty(ti.getSynonym(), true) ? ti.getSynonym() : ti.getTableName();
			if (!seenAliases.add(alias.toLowerCase(Locale.ROOT))) {
				continue;
			}
			groups.add(new TableColumnsGroup(alias, table, getActiveColumns(table)));
		}
		return groups;
	}

	/**
	 * Build a clean starter list of {@link InfoColumnSpec}s for the given table.
	 *
	 * @param ctx context
	 * @param table source table
	 * @param alias SQL table alias
	 * @return list of smart-default info columns
	 */
	public List<InfoColumnSpec> buildSmartDefaultColumns(Properties ctx, MTable table, String alias) {
		List<InfoColumnSpec> result = new ArrayList<>();
		if (table == null || table.getAD_Table_ID() <= 0) {
			return result;
		}

		String effectiveAlias = !Util.isEmpty(alias, true) ? alias.trim() : table.getTableName();
		MColumn[] allCols = table.getColumns(false);
		String uuidColName = PO.getUUIDColumnName(table.getTableName());
		boolean isUuidKeyTable = table.isUUIDKeyTable();

		Map<String, MColumn> colByName = new LinkedHashMap<>();
		for (MColumn col : allCols) {
			if (col.isActive()) {
				colByName.put(col.getColumnName(), col);
			}
		}

		LinkedHashSet<MColumn> selected = new LinkedHashSet<>();

		// 1. Key column(s)
		for (MColumn col : allCols) {
			if (col.isActive() && col.isKey()) {
				selected.add(col);
			}
		}
		if (selected.isEmpty() && isUuidKeyTable) {
			MColumn uuidCol = colByName.get(uuidColName);
			if (uuidCol != null) {
				selected.add(uuidCol);
			}
		}

		// 2. Identifier columns (ordered by SeqNo)
		List<MColumn> identifiers = new ArrayList<>();
		for (MColumn col : allCols) {
			if (col.isActive() && col.isIdentifier() && isSuitableDefaultColumn(col, uuidColName, isUuidKeyTable)) {
				identifiers.add(col);
			}
		}
		identifiers.sort(Comparator.comparingInt(MColumn::getSeqNo).thenComparing(c -> c.getColumnName()));
		selected.addAll(identifiers);

		// 3. Selection columns (ordered by SeqNoSelection)
		List<MColumn> selections = new ArrayList<>();
		for (MColumn col : allCols) {
			if (col.isActive() && col.isSelectionColumn() && isSuitableDefaultColumn(col, uuidColName, isUuidKeyTable)) {
				selections.add(col);
			}
		}
		selections.sort(Comparator.comparingInt(MColumn::getSeqNoSelection).thenComparing(c -> c.getColumnName()));
		selected.addAll(selections);

		// 4. Priority business columns up to MAX_SMART_DEFAULT_DISPLAYED
		int displayedCount = countDisplayed(selected);
		for (String priorityName : PRIORITY_BUSINESS_COLUMNS) {
			if (displayedCount >= MAX_SMART_DEFAULT_DISPLAYED) {
				break;
			}
			MColumn col = colByName.get(priorityName);
			if (col != null && !selected.contains(col) && isSuitableDefaultColumn(col, uuidColName, isUuidKeyTable)) {
				selected.add(col);
				displayedCount++;
			}
		}

		// 5. If still very few displayed columns (e.g. custom table/view), pick first remaining suitable columns
		if (displayedCount < 4) {
			for (MColumn col : allCols) {
				if (displayedCount >= Math.min(8, MAX_SMART_DEFAULT_DISPLAYED)) {
					break;
				}
				if (col.isActive() && !selected.contains(col) && isSuitableDefaultColumn(col, uuidColName, isUuidKeyTable)) {
					selected.add(col);
					displayedCount++;
				}
			}
		}

		int seqNo = 10;
		int seqNoSelection = 10;
		String entityType = defaultEntityType(ctx, table);

		for (MColumn col : selected) {
			InfoColumnSpec spec = createColumnFromADColumn(ctx, table, effectiveAlias, col, seqNo, seqNoSelection);
			spec.setEntityType(entityType);

			boolean isKeyCol = col.isKey() || (isUuidKeyTable && col.getColumnName().equalsIgnoreCase(uuidColName));
			if (isKeyCol) {
				spec.setKey(true);
				spec.setDisplayed(false);
				spec.setQueryCriteria(false);
				spec.setSeqNoSelection(0);
			} else {
				spec.setDisplayed(true);
				boolean criteria = col.isIdentifier() || col.isSelectionColumn()
						|| "Value".equalsIgnoreCase(col.getColumnName())
						|| "Name".equalsIgnoreCase(col.getColumnName())
						|| "DocumentNo".equalsIgnoreCase(col.getColumnName());
				spec.setQueryCriteria(criteria);
				if (criteria) {
					applyDefaultQueryOptions(spec, col.getAD_Reference_ID());
					spec.setSeqNoSelection(seqNoSelection);
					seqNoSelection += 10;
				} else {
					spec.setSeqNoSelection(0);
				}
			}

			spec.setSeqNo(seqNo);
			seqNo += 10;
			result.add(spec);
		}

		return result;
	}

	/**
	 * Convert an {@link MColumn} into an {@link InfoColumnSpec}.
	 *
	 * @param ctx context
	 * @param table source table
	 * @param alias SQL table alias
	 * @param col source AD_Column
	 * @param nextSeqNo sequence number to assign
	 * @param nextSelSeqNo selection sequence number to assign if query criteria
	 * @return new column specification
	 */
	public InfoColumnSpec createColumnFromADColumn(Properties ctx, MTable table, String alias, MColumn col,
			int nextSeqNo, int nextSelSeqNo) {
		InfoColumnSpec spec = new InfoColumnSpec();
		spec.setAdElementId(col.getAD_Element_ID());
		spec.setColumnName(col.getColumnName());
		spec.setName(col.getName());
		spec.setDescription(col.getDescription());
		spec.setHelp(col.getHelp());

		String effectiveAlias = !Util.isEmpty(alias, true) ? alias.trim() : table.getTableName();
		if (col.isVirtualColumn()) {
			spec.setSelectClause(col.getColumnSQL(true));
			spec.setCustomExpression(true);
		} else {
			spec.setSelectClause(effectiveAlias + "." + col.getColumnName());
			spec.setSourceTableAlias(effectiveAlias);
			spec.setCustomExpression(false);
		}

		spec.setAdReferenceId(col.getAD_Reference_ID());
		spec.setAdReferenceValueId(col.getAD_Reference_Value_ID());
		spec.setAdValRuleId(col.getAD_Val_Rule_ID());
		spec.setIdentifier(col.isIdentifier());
		spec.setKey(col.isKey());
		spec.setDisplayed(!col.isKey());
		spec.setReadOnly(true);
		spec.setCentrallyMaintained(false);
		spec.setSeqNo(nextSeqNo);
		spec.setQueryCriteria(false);
		spec.setSeqNoSelection(0);
		spec.setEntityType(defaultEntityType(ctx, table));
		spec.setActive(true);
		applyDefaultQueryOptions(spec, col.getAD_Reference_ID());
		return spec;
	}

	/**
	 * Build an in-memory {@link TransientInfoWindow} from the current builder model
	 * without writing anything to the database.
	 *
	 * @param ctx context
	 * @param model builder model
	 * @return transient info window ready for validation or live preview
	 */
	public TransientInfoWindow buildTransientInfoWindow(Properties ctx, InfoWindowBuilderModel model) {
		List<MInfoColumn> infoCols = new ArrayList<>();
		Map<String, Integer> tempColIds = new HashMap<>();
		// Use positive synthetic IDs so InfoWindow/InfoPanel (which skip AD_InfoColumn_ID <= 0)
		// include hidden key/link columns in the query and columnDataIndex during live preview.
		int nextTempId = Integer.MAX_VALUE;

		for (InfoColumnSpec spec : model.getColumns()) {
			if (!spec.isActive()) {
				continue;
			}
			if (model.isCustomizationMode() && !spec.isDisplayed() && !spec.isQueryCriteria()) {
				continue;
			}
			MInfoColumn ic = new MInfoColumn(ctx, 0, null) {
				private static final long serialVersionUID = 1L;
				@Override
				public String get_Translation(String columnName, String AD_Language, boolean reload, boolean fallback) {
					return get_ValueAsString(columnName);
				}
			};
			applyColumnSpec(ic, spec, model.getEntityType());
			int effectiveId = spec.getAdInfoColumnId() > 0 ? spec.getAdInfoColumnId() : nextTempId--;
			ic.setAD_InfoColumn_ID(effectiveId);
			infoCols.add(ic);
			if (!Util.isEmpty(spec.getColumnName(), true)) {
				tempColIds.put(spec.getColumnName(), effectiveId);
			}
		}

		List<MInfoProcess> infoProcs = new ArrayList<>();
		for (InfoProcessSpec ps : model.getProcesses()) {
			if (!ps.isActive() || ps.getAdProcessId() <= 0) {
				continue;
			}
			MInfoProcess ip = new MInfoProcess(ctx, 0, null);
			ip.setAD_Process_ID(ps.getAdProcessId());
			ip.setLayoutType(ps.getLayoutType());
			ip.setSeqNo(ps.getSeqNo());
			ip.setDisplayLogic(emptyToNull(ps.getDisplayLogic()));
			ip.setImageURL(emptyToNull(ps.getImageUrl()));
			int colId = resolveInfoColumnId(ps.getAdInfoColumnId(), ps.getColumnNameRef(), tempColIds);
			if (colId > 0) {
				ip.setAD_InfoColumn_ID(colId);
			}
			ip.setEntityType(!Util.isEmpty(ps.getEntityType(), true) ? ps.getEntityType() : model.getEntityType());
			ip.setIsActive(true);
			infoProcs.add(ip);
		}

		List<MInfoRelated> infoRels = new ArrayList<>();
		for (InfoRelatedSpec rs : model.getRelatedInfos()) {
			if (!rs.isActive() || rs.getRelatedInfoId() <= 0) {
				continue;
			}
			MInfoRelated ir = new MInfoRelated(ctx, 0, null) {
				private static final long serialVersionUID = 1L;
				@Override
				public String get_Translation(String columnName, String AD_Language, boolean reload, boolean fallback) {
					return get_ValueAsString(columnName);
				}
			};
			ir.setName(rs.getName());
			ir.setRelatedInfo_ID(rs.getRelatedInfoId());
			if (rs.getRelatedColumnId() > 0) {
				ir.setRelatedColumn_ID(rs.getRelatedColumnId());
			}
			int parentColId = resolveInfoColumnId(rs.getParentRelatedColumnId(), rs.getParentColumnNameRef(), tempColIds);
			if (parentColId > 0) {
				ir.setParentRelatedColumn_ID(parentColId);
			}
			ir.setSeqNo(rs.getSeqNo());
			ir.setDisplayLogic(emptyToNull(rs.getDisplayLogic()));
			ir.setEntityType(!Util.isEmpty(rs.getEntityType(), true) ? rs.getEntityType() : model.getEntityType());
			ir.setIsActive(true);
			infoRels.add(ir);
		}

		TransientInfoWindow tiw = new TransientInfoWindow(
				ctx,
				infoCols.toArray(new MInfoColumn[0]),
				infoProcs.toArray(new MInfoProcess[0]),
				infoRels.toArray(new MInfoRelated[0]));

		applyHeaderModel(tiw, model);
		if (!model.isCustomizationMode() && model.getAdInfoWindowId() > 0) {
			tiw.setAD_InfoWindow_ID(model.getAdInfoWindowId());
		}
		tiw.setIsValid(true);
		return tiw;
	}

	/**
	 * Validate the builder model strictly in memory against the database using
	 * {@link MInfoWindow#getSqlForValidation(Properties, MInfoWindow, org.compiere.model.MUserDefInfo)}.
	 * Never writes to the database.
	 *
	 * @param ctx context
	 * @param model builder model
	 * @return validation result containing generated SQL and any error message
	 */
	public ValidationResult validate(Properties ctx, InfoWindowBuilderModel model) {
		if (model == null) {
			return new ValidationResult(false, "", "Builder model is null");
		}
		if (Util.isEmpty(model.getName(), true)) {
			return new ValidationResult(false, "", Msg.getElement(ctx, "Name") + " is mandatory");
		}
		if (model.getAdTableId() <= 0) {
			return new ValidationResult(false, "", Msg.getElement(ctx, "AD_Table_ID") + " is mandatory");
		}
		if (Util.isEmpty(model.getFromClause(), true)) {
			return new ValidationResult(false, "", Msg.getElement(ctx, "FromClause") + " is mandatory");
		}

		boolean isSystem = Env.getAD_Client_ID(ctx) == 0;
		MRole role = getEffectiveRole(ctx);
		if (!isSystem && role == null) {
			return new ValidationResult(false, "", Msg.getMsg(ctx, "AccessTableNoView"));
		}

		TableInfo[] tableInfos = parseTableInfos(model.getFromClause());
		if (tableInfos == null || tableInfos.length == 0) {
			if (!isSystem) {
				String accessError = checkRoleTableAccess(ctx, role, model.getFromClause(), "");
				if (accessError != null) {
					return new ValidationResult(false, "", accessError);
				}
			}
			return new ValidationResult(false, "", Msg.getMsg(ctx, "ParseFromClauseError"));
		}

		int activeCols = 0;
		for (InfoColumnSpec col : model.getColumns()) {
			if (!col.isActive()) {
				continue;
			}
			if (model.isCustomizationMode() && !col.isDisplayed() && !col.isQueryCriteria()) {
				continue;
			}
			activeCols++;
			if (Util.isEmpty(col.getColumnName(), true)) {
				return new ValidationResult(false, "", "ColumnName is mandatory for all active columns");
			}
			String idError = Database.isValidIdentifier(col.getColumnName());
			if (!Util.isEmpty(idError)) {
				return new ValidationResult(false, "", Msg.getMsg(ctx, idError) + " [" + col.getColumnName() + "]");
			}
			if (Util.isEmpty(col.getSelectClause(), true)) {
				return new ValidationResult(false, "", "SelectClause is mandatory for column " + col.getColumnName());
			}
		}
		if (activeCols == 0) {
			return new ValidationResult(false, "", "At least one active Info Column is required");
		}

		TransientInfoWindow tiw = buildTransientInfoWindow(ctx, model);
		String savedOther = tiw.getOtherClause();
		String savedOrderBy = tiw.getOrderByClause();
		tiw.setOtherClause(null);
		tiw.setOrderByClause(null);
		String baseSql = MInfoWindow.getSqlForValidation(ctx, tiw, null);
		if (Util.isEmpty(baseSql, true)) {
			return new ValidationResult(false, "", "Failed to generate validation SQL");
		}

		if (!isSystem) {
			String accessError = checkRoleTableAccess(ctx, role, model.getFromClause(), baseSql);
			if (accessError != null) {
				return new ValidationResult(false, "", accessError);
			}
		}

		String validationSql = baseSql;
		if (role != null) {
			String primaryQualifier = !Util.isEmpty(tableInfos[0].getSynonym(), true)
					? tableInfos[0].getSynonym()
					: tableInfos[0].getTableName();
			validationSql = role.addAccessSQL(baseSql, primaryQualifier, MRole.SQL_FULLYQUALIFIED, MRole.SQL_RO);
		}
		if (!Util.isEmpty(savedOther, true)) {
			validationSql = validationSql + " " + replaceContextPlaceholders(ctx, savedOther);
		}
		if (!Util.isEmpty(savedOrderBy, true)) {
			validationSql = validationSql + " ORDER BY " + replaceContextPlaceholders(ctx, savedOrderBy);
		}

		PreparedStatement pstmt = null;
		ResultSet rs = null;
		try {
			pstmt = DB.prepareStatement(validationSql, null);
			rs = pstmt.executeQuery();
			return new ValidationResult(true, validationSql, "");
		} catch (SQLException e) {
			log.log(Level.WARNING, "InfoWindow validation SQL failed: " + validationSql, e);
			String errorMsg = isSystem ? e.getMessage() : getSanitizedInvalidSqlMessage(ctx);
			return new ValidationResult(false, validationSql, errorMsg);
		} finally {
			DB.close(rs, pstmt);
		}
	}

	private MRole getEffectiveRole(Properties ctx) {
		int roleId = Env.getAD_Role_ID(ctx);
		if (Util.isEmpty(Env.getContext(ctx, Env.AD_ROLE_ID))) {
			return null;
		}
		int userId = Env.getAD_User_ID(ctx);
		return MRole.get(ctx, roleId, userId, false);
	}

	private String checkRoleTableAccess(Properties ctx, MRole role, String fromClause, String baseSql) {
		Set<String> tableNames = new LinkedHashSet<>();
		boolean parsedFrom = collectTableNames(fromClause, tableNames, true);
		boolean parsedBase = collectTableNames(baseSql, tableNames, false);
		extractTableNamesFromSql(fromClause, tableNames, true);
		extractTableNamesFromSql(baseSql, tableNames, false);

		for (String tableName : tableNames) {
			if (Util.isEmpty(tableName, true)) {
				continue;
			}
			MTable table = MTable.get(ctx, tableName);
			if (table == null || table.getAD_Table_ID() <= 0) {
				log.warning("InfoWindow validation rejected unmapped table: " + tableName);
				return Msg.getMsg(ctx, "AccessTableNoView");
			}
			if (!role.isTableAccess(table.getAD_Table_ID(), true)) {
				log.warning("InfoWindow validation rejected inaccessible table: " + tableName
						+ " (AD_Table_ID=" + table.getAD_Table_ID() + ", AD_Role_ID=" + role.getAD_Role_ID() + ")");
				return Msg.getMsg(ctx, "AccessTableNoView");
			}
		}
		if (!parsedFrom || !parsedBase) {
			return Msg.getMsg(ctx, "ParseFromClauseError");
		}
		return null;
	}

	private boolean collectTableNames(String sqlOrFrom, Set<String> out, boolean isFromClauseOnly) {
		if (Util.isEmpty(sqlOrFrom, true)) {
			return true;
		}
		String sql = normalizeSqlForAccessParser(isFromClauseOnly ? "SELECT * FROM " + sqlOrFrom : sqlOrFrom);
		try {
			AccessSqlParser parser = new AccessSqlParser(sql);
			int count = parser.getNoSqlStatments();
			for (int i = 0; i < count; i++) {
				TableInfo[] infos = parser.getTableInfo(i);
				if (infos == null) {
					continue;
				}
				for (TableInfo info : infos) {
					if (info != null && !Util.isEmpty(info.getTableName(), true)) {
						String tbl = info.getTableName().trim();
						if (!"##".equals(tbl) && !"(##)".equals(tbl)) {
							out.add(tbl);
						}
					}
				}
			}
			return true;
		} catch (Exception e) {
			log.log(Level.FINE, "AccessSqlParser failed during table access check", e);
			return false;
		}
	}

	private void extractTableNamesFromSql(String sqlOrFrom, Set<String> out, boolean isFromClauseOnly) {
		if (Util.isEmpty(sqlOrFrom, true)) {
			return;
		}
		String raw = isFromClauseOnly ? "SELECT * FROM " + sqlOrFrom : sqlOrFrom;
		// Strip single-quoted string literals and SQL comments before scanning FROM/JOIN targets
		String stripped = raw
				.replaceAll("'(?:''|[^'])*'", "''")
				.replaceAll("/\\*[\\s\\S]*?\\*/", " ")
				.replaceAll("--[^\\r\\n]*", " ");
		Matcher m = Pattern.compile("\\b(?:FROM|JOIN)\\s+([A-Za-z_][A-Za-z0-9_]*)", Pattern.CASE_INSENSITIVE)
				.matcher(stripped);
		while (m.find()) {
			String token = m.group(1);
			if (!RESERVED_SQL_ALIASES.contains(token.toLowerCase(Locale.ROOT))) {
				out.add(token);
			}
		}
	}

	private String normalizeSqlForAccessParser(String sql) {
		return sql.replaceAll("\\s+", " ")
				.replaceAll("(?i)\\(\\s*select\\s+", "(SELECT ")
				.replaceAll("(?i)\\s+from\\s+", " FROM ")
				.replaceAll("(?i)\\s+where\\s+", " WHERE ")
				.replaceAll("(?i)\\s+on\\s+", " ON ")
				.replaceAll("(?i)\\s+inner\\s+join\\s+", " INNER JOIN ")
				.replaceAll("(?i)\\s+left\\s+outer\\s+join\\s+", " LEFT OUTER JOIN ")
				.replaceAll("(?i)\\s+right\\s+outer\\s+join\\s+", " RIGHT OUTER JOIN ")
				.replaceAll("(?i)\\s+full\\s+outer\\s+join\\s+", " FULL JOIN ")
				.replaceAll("(?i)\\s+full\\s+join\\s+", " FULL JOIN ")
				.replaceAll("(?i)\\s+cross\\s+join\\s+", " JOIN ")
				.replaceAll("(?i)\\s+left\\s+join\\s+", " LEFT JOIN ")
				.replaceAll("(?i)\\s+right\\s+join\\s+", " RIGHT JOIN ")
				.replaceAll("(?i)\\s+join\\s+", " JOIN ");
	}

	private String replaceContextPlaceholders(Properties ctx, String clause) {
		StringBuilder sb = new StringBuilder(clause);
		while (sb.indexOf("@") >= 0) {
			int start = sb.indexOf("@");
			int end = sb.indexOf("@", start + 1);
			if (start >= 0 && end > start) {
				String variable = sb.substring(start, end + 1);
				String replaced = Env.parseContext(ctx, 0, variable, false);
				if (Util.isEmpty(replaced)) {
					replaced = "0";
				}
				sb.replace(start, end + 1, replaced);
			} else {
				break;
			}
		}
		return sb.toString();
	}

	private String getSanitizedInvalidSqlMessage(Properties ctx) {
		String msg = Msg.getMsg(ctx, "InfoWindowBuilder_InvalidSql");
		if (Util.isEmpty(msg, true) || "InfoWindowBuilder_InvalidSql".equals(msg)) {
			return "Invalid SQL";
		}
		return msg;
	}

	/**
	 * Persist the entire {@link InfoWindowBuilderModel} (header, columns, processes,
	 * related info windows, optional menu + tree node, and manual role access)
	 * atomically in a single database transaction.
	 *
	 * @param ctx context
	 * @param model builder model
	 * @param trxName existing transaction name, or {@code null} to manage a dedicated transaction
	 * @return saved {@link MInfoWindow}
	 */
	public MInfoWindow save(Properties ctx, InfoWindowBuilderModel model, String trxName) {
		if (Env.getAD_Client_ID(ctx) != 0 && !PO.isCrossTenantSafe()) {
			throw new AdempiereException("System tenant access is required to create or modify Info Windows");
		}
		ValidationResult precheck = validate(ctx, model);
		if (!precheck.isValid()) {
			throw new AdempiereException(precheck.getErrorMessage());
		}

		Trx localTrx = null;
		String trx = trxName;
		if (Util.isEmpty(trx, true)) {
			trx = Trx.createTrxName("IWB");
			localTrx = Trx.get(trx, true);
			localTrx.setDisplayName(getClass().getName() + "_save");
		}

		try {
			MInfoWindow iw = model.getAdInfoWindowId() > 0
					? new MInfoWindow(ctx, model.getAdInfoWindowId(), trx)
					: new MInfoWindow(ctx, 0, trx);
			if (model.getAdInfoWindowId() > 0 && iw.getAD_InfoWindow_ID() <= 0) {
				throw new AdempiereException("Info Window not found: AD_InfoWindow_ID=" + model.getAdInfoWindowId());
			}

			iw.setIsValidateEachColumn(false);
			applyHeaderModel(iw, model);
			iw.saveEx(trx);

			// Reconcile AD_InfoColumn
			Map<String, Integer> colNameToId = reconcileColumns(ctx, iw, model, trx);

			// Reconcile AD_InfoProcess
			reconcileProcesses(ctx, iw, model, colNameToId, trx);

			// Reconcile AD_InfoRelated
			reconcileRelated(ctx, iw, model, colNameToId, trx);

			// Run single final validation on persisted columns
			iw.getInfoColumns(true, false);
			iw.validate();
			iw.saveEx(trx);

			// Reconcile optional AD_Menu + AD_TreeNodeMM
			reconcileMenu(ctx, iw, model, trx);

			if (localTrx != null) {
				localTrx.commit(true);
			}

			model.setAdInfoWindowId(iw.getAD_InfoWindow_ID());
			CacheMgt.get().reset(MInfoWindow.Table_Name);
			return iw;
		} catch (Exception e) {
			if (localTrx != null) {
				localTrx.rollback();
			}
			if (e instanceof AdempiereException) {
				throw (AdempiereException) e;
			}
			throw new AdempiereException(e.getMessage(), e);
		} finally {
			if (localTrx != null) {
				localTrx.close();
			}
		}
	}

	/**
	 * Load active summary {@code AD_Menu} folders for Step 3 parent folder selection,
	 * scoped to the current session's client (System client sees only {@code AD_Client_ID=0};
	 * tenant sessions see {@code AD_Client_ID IN (0, currentClient)}).
	 *
	 * @param ctx context
	 * @param trxName transaction name
	 * @return active summary menus ordered by Name
	 */
	public List<MMenu> getSummaryMenus(Properties ctx, String trxName) {
		int clientId = Env.getAD_Client_ID(ctx);
		if (clientId == 0) {
			return new Query(ctx, MMenu.Table_Name, "IsSummary='Y' AND AD_Client_ID=0", trxName)
					.setOnlyActiveRecords(true)
					.setOrderBy("Name")
					.list();
		}
		return new Query(ctx, MMenu.Table_Name, "IsSummary='Y' AND AD_Client_ID IN (0, ?)", trxName)
				.setParameters(clientId)
				.setOnlyActiveRecords(true)
				.setOrderBy("Name")
				.list();
	}

	// ---- Internal helpers ----

	private void applyHeaderModel(MInfoWindow iw, InfoWindowBuilderModel model) {
		iw.setAD_Table_ID(model.getAdTableId());
		iw.setName(model.getName().trim());
		iw.setDescription(emptyToNull(model.getDescription()));
		iw.setHelp(emptyToNull(model.getHelp()));
		iw.setFromClause(model.getFromClause().trim());
		iw.setWhereClause(emptyToNull(model.getWhereClause()));
		iw.setOrderByClause(emptyToNull(model.getOrderByClause()));
		iw.setOtherClause(emptyToNull(model.getOtherClause()));
		iw.setIsDistinct(model.isDistinct());
		iw.setAD_Window_ID(model.getAdWindowId());
		iw.setPO_Window_ID(model.getPoWindowId());
		iw.setIsDefault(model.isDefault());
		iw.setIsShowInDashboard(model.isShowInDashboard());
		iw.setPagingSize(model.getPagingSize());
		iw.setMaxQueryRecords(model.getMaxQueryRecords());
		iw.setisLoadPageNum(model.isLoadPageNum());
		iw.setSeqNo(model.getSeqNo());
		iw.setImageURL(emptyToNull(model.getImageUrl()));
		iw.setAD_CtxHelp_ID(model.getAdCtxHelpId());
		iw.setEntityType(model.getEntityType());
		iw.setIsActive(model.isActive());
	}

	private void applyColumnSpec(MInfoColumn ic, InfoColumnSpec spec, String fallbackEntityType) {
		ic.setAD_Element_ID(spec.getAdElementId());
		ic.setColumnName(spec.getColumnName().trim());
		ic.setName(!Util.isEmpty(spec.getName(), true) ? spec.getName().trim() : spec.getColumnName().trim());
		ic.setDescription(emptyToNull(spec.getDescription()));
		ic.setHelp(emptyToNull(spec.getHelp()));
		ic.setSelectClause(spec.getSelectClause().trim());
		ic.setAD_Reference_ID(spec.getAdReferenceId() > 0 ? spec.getAdReferenceId() : DisplayType.String);
		ic.setAD_Reference_Value_ID(spec.getAdReferenceValueId());
		ic.setAD_Val_Rule_ID(spec.getAdValRuleId());
		ic.setIsDisplayed(spec.isDisplayed());
		ic.setSeqNo(spec.getSeqNo());
		ic.setIsQueryCriteria(spec.isQueryCriteria());
		ic.setSeqNoSelection(spec.isQueryCriteria() ? spec.getSeqNoSelection() : 0);
		ic.setIsIdentifier(spec.isIdentifier());
		ic.setIsKey(spec.isKey());
		ic.setIsRange(spec.isRange() && spec.isRangeSupported());
		ic.setIsMandatory(spec.isMandatory());
		ic.setIsReadOnly(spec.isReadOnly());
		ic.setIsQueryAfterChange(spec.isQueryAfterChange());
		ic.setIsAutocomplete(spec.isAutocomplete());
		ic.setIsCentrallyMaintained(spec.isCentrallyMaintained());
		ic.setQueryOperator(!Util.isEmpty(spec.getQueryOperator(), true) ? spec.getQueryOperator() : "=");
		ic.setQueryFunction(emptyToNull(spec.getQueryFunction()));
		ic.setDefaultValue(emptyToNull(spec.getDefaultValue()));
		ic.setDefaultValue2(emptyToNull(spec.getDefaultValue2()));
		ic.setPlaceholder(emptyToNull(spec.getPlaceholder()));
		ic.setPlaceholder2(emptyToNull(spec.getPlaceholder2()));
		ic.setDisplayLogic(emptyToNull(spec.getDisplayLogic()));
		ic.setInputFieldValidation(emptyToNull(spec.getInputFieldValidation()));
		ic.setAD_FieldStyle_ID(spec.getAdFieldStyleId());
		ic.setEntityType(!Util.isEmpty(spec.getEntityType(), true) ? spec.getEntityType() : fallbackEntityType);
		ic.setIsActive(spec.isActive());
	}

	private Map<String, Integer> reconcileColumns(Properties ctx, MInfoWindow iw, InfoWindowBuilderModel model, String trx) {
		List<MInfoColumn> existingList = new Query(ctx, MInfoColumn.Table_Name, "AD_InfoWindow_ID=?", trx)
				.setParameters(iw.getAD_InfoWindow_ID())
				.list();
		Map<Integer, MInfoColumn> existingById = new HashMap<>();
		for (MInfoColumn ic : existingList) {
			existingById.put(ic.getAD_InfoColumn_ID(), ic);
		}

		Set<Integer> retainedIds = new HashSet<>();
		Map<String, Integer> colNameToId = new HashMap<>();

		int seqCounter = 10;
		for (InfoColumnSpec spec : model.getColumns()) {
			MInfoColumn ic;
			if (spec.getAdInfoColumnId() > 0 && existingById.containsKey(spec.getAdInfoColumnId())) {
				ic = existingById.get(spec.getAdInfoColumnId());
			} else {
				ic = new MInfoColumn(iw);
			}
			if (spec.getSeqNo() <= 0) {
				spec.setSeqNo(seqCounter);
			}
			seqCounter = Math.max(seqCounter + 10, spec.getSeqNo() + 10);

			applyColumnSpec(ic, spec, model.getEntityType());
			ic.setAD_InfoWindow_ID(iw.getAD_InfoWindow_ID());
			ic.saveEx(trx);

			spec.setAdInfoColumnId(ic.getAD_InfoColumn_ID());
			retainedIds.add(ic.getAD_InfoColumn_ID());
			colNameToId.put(ic.getColumnName(), ic.getAD_InfoColumn_ID());
		}

		// Delete removed columns
		for (MInfoColumn existing : existingList) {
			if (!retainedIds.contains(existing.getAD_InfoColumn_ID())) {
				existing.deleteEx(true, trx);
			}
		}

		return colNameToId;
	}

	private void reconcileProcesses(Properties ctx, MInfoWindow iw, InfoWindowBuilderModel model,
			Map<String, Integer> colNameToId, String trx) {
		List<MInfoProcess> existingList = new Query(ctx, MInfoProcess.Table_Name, "AD_InfoWindow_ID=?", trx)
				.setParameters(iw.getAD_InfoWindow_ID())
				.list();
		Map<Integer, MInfoProcess> existingById = new HashMap<>();
		for (MInfoProcess ip : existingList) {
			existingById.put(ip.getAD_InfoProcess_ID(), ip);
		}

		Set<Integer> retainedIds = new HashSet<>();
		int seqCounter = 10;
		for (InfoProcessSpec ps : model.getProcesses()) {
			if (ps.getAdProcessId() <= 0) {
				continue;
			}
			MInfoProcess ip = (ps.getAdInfoProcessId() > 0 && existingById.containsKey(ps.getAdInfoProcessId()))
					? existingById.get(ps.getAdInfoProcessId())
					: new MInfoProcess(ctx, 0, trx);

			ip.setAD_InfoWindow_ID(iw.getAD_InfoWindow_ID());
			ip.setAD_Process_ID(ps.getAdProcessId());
			ip.setLayoutType(ps.getLayoutType());
			ip.setSeqNo(ps.getSeqNo() > 0 ? ps.getSeqNo() : seqCounter);
			seqCounter += 10;
			ip.setDisplayLogic(emptyToNull(ps.getDisplayLogic()));
			ip.setImageURL(emptyToNull(ps.getImageUrl()));
			int colId = resolveInfoColumnId(ps.getAdInfoColumnId(), ps.getColumnNameRef(), colNameToId);
			ip.setAD_InfoColumn_ID(colId);
			ip.setEntityType(!Util.isEmpty(ps.getEntityType(), true) ? ps.getEntityType() : model.getEntityType());
			ip.setIsActive(ps.isActive());
			ip.saveEx(trx);

			ps.setAdInfoColumnId(colId);
			ps.setAdInfoProcessId(ip.getAD_InfoProcess_ID());
			retainedIds.add(ip.getAD_InfoProcess_ID());
		}

		for (MInfoProcess existing : existingList) {
			if (!retainedIds.contains(existing.getAD_InfoProcess_ID())) {
				existing.deleteEx(true, trx);
			}
		}
	}

	private void reconcileRelated(Properties ctx, MInfoWindow iw, InfoWindowBuilderModel model,
			Map<String, Integer> colNameToId, String trx) {
		List<MInfoRelated> existingList = new Query(ctx, MInfoRelated.Table_Name, "AD_InfoWindow_ID=?", trx)
				.setParameters(iw.getAD_InfoWindow_ID())
				.list();
		Map<Integer, MInfoRelated> existingById = new HashMap<>();
		for (MInfoRelated ir : existingList) {
			existingById.put(ir.getAD_InfoRelated_ID(), ir);
		}

		Set<Integer> retainedIds = new HashSet<>();
		int seqCounter = 10;
		for (InfoRelatedSpec rs : model.getRelatedInfos()) {
			if (rs.getRelatedInfoId() <= 0) {
				continue;
			}
			MInfoRelated ir = (rs.getAdInfoRelatedId() > 0 && existingById.containsKey(rs.getAdInfoRelatedId()))
					? existingById.get(rs.getAdInfoRelatedId())
					: new MInfoRelated(ctx, 0, trx);

			ir.setAD_InfoWindow_ID(iw.getAD_InfoWindow_ID());
			ir.setName(!Util.isEmpty(rs.getName(), true) ? rs.getName().trim() : iw.getName());
			ir.setRelatedInfo_ID(rs.getRelatedInfoId());
			ir.setRelatedColumn_ID(rs.getRelatedColumnId());
			int parentColId = resolveInfoColumnId(rs.getParentRelatedColumnId(), rs.getParentColumnNameRef(), colNameToId);
			ir.setParentRelatedColumn_ID(parentColId);
			ir.setSeqNo(rs.getSeqNo() > 0 ? rs.getSeqNo() : seqCounter);
			seqCounter += 10;
			ir.setDisplayLogic(emptyToNull(rs.getDisplayLogic()));
			ir.setEntityType(!Util.isEmpty(rs.getEntityType(), true) ? rs.getEntityType() : model.getEntityType());
			ir.setIsActive(rs.isActive());
			ir.saveEx(trx);

			rs.setParentRelatedColumnId(parentColId);
			rs.setAdInfoRelatedId(ir.getAD_InfoRelated_ID());
			retainedIds.add(ir.getAD_InfoRelated_ID());
		}

		for (MInfoRelated existing : existingList) {
			if (!retainedIds.contains(existing.getAD_InfoRelated_ID())) {
				existing.deleteEx(true, trx);
			}
		}
	}

	private void reconcileMenu(Properties ctx, MInfoWindow iw, InfoWindowBuilderModel model, String trx) {
		if (!model.isCreateMenu()) {
			return;
		}
		MMenu menu = model.getExistingMenuId() > 0
				? new MMenu(ctx, model.getExistingMenuId(), trx)
				: new MMenu(ctx, 0, trx);
		if (model.getExistingMenuId() > 0 && menu.getAD_Menu_ID() <= 0) {
			menu = new MMenu(ctx, 0, trx);
		}
		menu.setName(!Util.isEmpty(model.getMenuName(), true) ? model.getMenuName().trim() : iw.getName());
		menu.setDescription(iw.getDescription());
		menu.setAction(MMenu.ACTION_Info);
		menu.setAD_InfoWindow_ID(iw.getAD_InfoWindow_ID());
		menu.setIsSummary(false);
		menu.setEntityType(model.getEntityType());
		menu.setIsActive(iw.isActive());
		menu.saveEx(trx);
		model.setExistingMenuId(menu.getAD_Menu_ID());

		int parentMenuId = model.getParentMenuId();
		if (parentMenuId >= 0) {
			int treeId = getMenuTreeId(trx);
			if (treeId > 0) {
				MTree_NodeMM node = new Query(ctx, MTree_NodeMM.Table_Name, "AD_Tree_ID=? AND Node_ID=? AND AD_Client_ID IN (0, ?)", trx)
						.setParameters(treeId, menu.getAD_Menu_ID(), Env.getAD_Client_ID(ctx))
						.first();
				if (node == null && parentMenuId > 0) {
					MTree_Base tree = new MTree_Base(ctx, treeId, trx);
					node = new MTree_NodeMM(tree, menu.getAD_Menu_ID());
				}
				if (node != null && (node.is_new() || node.getParent_ID() != parentMenuId)) {
					node.setParent_ID(parentMenuId);
					int nextSeq = DB.getSQLValueEx(trx,
							"SELECT COALESCE(MAX(SeqNo),0)+10 FROM AD_TreeNodeMM WHERE AD_Tree_ID=? AND Parent_ID=?",
							treeId, parentMenuId);
					node.setSeqNo(nextSeq);
					node.saveEx(trx);
				}
			}
		}
	}

	/**
	 * Parse {@code model.getFromClause()} into {@code primaryAlias} and {@code model.getJoins()}
	 * when the SQL uses guided-compatible syntax (primary table plus zero or more
	 * {@code INNER} / {@code LEFT [OUTER]} / bare {@code JOIN} clauses).
	 * If the syntax cannot be represented in guided mode, {@code model.rawFromOverride} is set
	 * to {@code true} and the existing {@code model.getJoins()} list is preserved unchanged.
	 *
	 * @param ctx context
	 * @param model builder model
	 * @return {@code true} if the FROM clause was parsed into guided mode, {@code false} if raw mode is required
	 */
	public boolean parseFromClauseIntoModel(Properties ctx, InfoWindowBuilderModel model) {
		String from = model.getFromClause() != null ? model.getFromClause().trim() : "";
		if (Util.isEmpty(from, true)) {
			model.getJoins().clear();
			model.setRawFromOverride(false);
			return true;
		}

		TableInfo[] tableInfos = parseTableInfos(from);
		if (tableInfos != null && tableInfos.length > 0) {
			String syn = tableInfos[0].getSynonym();
			model.setPrimaryAlias(!Util.isEmpty(syn, true) ? syn : "");
		}

		// Parse primary table [AS] [alias] + zero or more INNER / LEFT [OUTER] / bare JOINs
		String s = from;
		int len = s.length();
		int pos = 0;

		Matcher primaryTblMatcher = IDENTIFIER_AT_POS.matcher(s);
		if (!primaryTblMatcher.find()) {
			model.setRawFromOverride(true);
			return false;
		}
		String primaryTableName = primaryTblMatcher.group(1);
		pos = skipSpaces(s, primaryTblMatcher.end());

		MTable expectedPrimary = MTable.get(ctx, model.getAdTableId());
		if (expectedPrimary != null && !expectedPrimary.getTableName().equalsIgnoreCase(primaryTableName)) {
			model.setRawFromOverride(true);
			return false;
		}

		// Optional primary alias (must not be a join keyword)
		String primaryAlias = "";
		if (pos < len && !NEXT_JOIN_AT_POS.matcher(s.substring(pos)).find()) {
			int aliasPos = consumeOptionalAs(s, pos);
			Matcher aliasMatcher = IDENTIFIER_AT_POS.matcher(s.substring(aliasPos));
			if (aliasMatcher.find() && !isJoinOrClauseKeyword(aliasMatcher.group(1))) {
				primaryAlias = aliasMatcher.group(1);
				pos = skipSpaces(s, aliasPos + aliasMatcher.end());
			}
		}

		if (pos >= len) {
			model.setPrimaryAlias(primaryAlias);
			model.getJoins().clear();
			model.setRawFromOverride(false);
			return true;
		}

		List<JoinSpec> parsedJoins = new ArrayList<>();
		while (pos < len) {
			Matcher joinMatcher = NEXT_JOIN_AT_POS.matcher(s.substring(pos));
			if (!joinMatcher.find() || joinMatcher.group(1) == null) {
				// Unsupported join type (e.g. RIGHT/FULL/CROSS), comma join, or trailing syntax
				model.setRawFromOverride(true);
				return false;
			}
			String rawJoinType = joinMatcher.group(1).toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
			String joinType = rawJoinType.startsWith("LEFT")
					? InfoWindowBuilderModel.JOIN_LEFT_OUTER
					: InfoWindowBuilderModel.JOIN_INNER;
			pos = skipSpaces(s, pos + joinMatcher.end());

			// Right table name (subqueries starting with '(' fall back to raw)
			Matcher rightTblMatcher = IDENTIFIER_AT_POS.matcher(s.substring(pos));
			if (!rightTblMatcher.find()) {
				model.setRawFromOverride(true);
				return false;
			}
			String rightTableName = rightTblMatcher.group(1);
			pos = skipSpaces(s, pos + rightTblMatcher.end());

			// Optional right alias (must not be ON)
			String rightAlias = "";
			if (pos < len) {
				int aliasPos = consumeOptionalAs(s, pos);
				Matcher aliasMatcher = IDENTIFIER_AT_POS.matcher(s.substring(aliasPos));
				if (aliasMatcher.find() && !"ON".equalsIgnoreCase(aliasMatcher.group(1))
						&& !isJoinOrClauseKeyword(aliasMatcher.group(1))) {
					rightAlias = aliasMatcher.group(1);
					pos = skipSpaces(s, aliasPos + aliasMatcher.end());
				}
			}

			// Expect ON keyword
			Matcher onKeyword = IDENTIFIER_AT_POS.matcher(s.substring(pos));
			if (!onKeyword.find() || !"ON".equalsIgnoreCase(onKeyword.group(1))) {
				model.setRawFromOverride(true);
				return false;
			}
			pos = skipSpaces(s, pos + onKeyword.end());

			// Scan ON expression with balanced parentheses & string literal awareness until next top-level JOIN or end
			int onStart = pos;
			int onEnd = findNextTopLevelJoin(s, pos);
			if (onEnd <= onStart) {
				model.setRawFromOverride(true);
				return false;
			}
			String onExpr = stripMatchingOuterParens(s.substring(onStart, onEnd).trim());
			pos = skipSpaces(s, onEnd);

			JoinSpec js = new JoinSpec();
			js.setJoinType(joinType);
			js.setRightTableName(rightTableName);
			MTable rt = MTable.get(ctx, rightTableName);
			if (rt != null && rt.getAD_Table_ID() > 0) {
				js.setRightTableId(rt.getAD_Table_ID());
			}
			js.setRightAlias(rightAlias);

			Matcher eqMatcher = SIMPLE_EQ_ON_PATTERN.matcher(onExpr);
			if (eqMatcher.matches()) {
				String a1 = eqMatcher.group(1);
				String c1 = eqMatcher.group(2);
				String a2 = eqMatcher.group(3);
				String c2 = eqMatcher.group(4);
				String effectiveRight = !Util.isEmpty(rightAlias, true) ? rightAlias : rightTableName;
				if (a2.equalsIgnoreCase(effectiveRight)) {
					js.setLeftAlias(a1);
					js.setLeftColumnName(c1);
					js.setRightColumnName(c2);
				} else if (a1.equalsIgnoreCase(effectiveRight)) {
					js.setLeftAlias(a2);
					js.setLeftColumnName(c2);
					js.setRightColumnName(c1);
				} else {
					js.setCustomOnClause(onExpr);
				}
			} else {
				js.setCustomOnClause(onExpr);
			}
			parsedJoins.add(js);
		}

		model.setPrimaryAlias(primaryAlias);
		model.getJoins().clear();
		model.getJoins().addAll(parsedJoins);
		model.setRawFromOverride(false);
		return true;
	}

	private int skipSpaces(String s, int pos) {
		int len = s.length();
		while (pos < len && Character.isWhitespace(s.charAt(pos))) {
			pos++;
		}
		return pos;
	}

	private int consumeOptionalAs(String s, int pos) {
		Matcher m = IDENTIFIER_AT_POS.matcher(s.substring(pos));
		if (m.find() && "AS".equalsIgnoreCase(m.group(1))) {
			return skipSpaces(s, pos + m.end());
		}
		return pos;
	}

	private boolean isJoinOrClauseKeyword(String token) {
		String upper = token.toUpperCase(Locale.ROOT);
		return "INNER".equals(upper) || "LEFT".equals(upper) || "RIGHT".equals(upper)
				|| "FULL".equals(upper) || "CROSS".equals(upper) || "OUTER".equals(upper)
				|| "JOIN".equals(upper) || "ON".equals(upper) || "WHERE".equals(upper);
	}

	private int findNextTopLevelJoin(String s, int startPos) {
		int len = s.length();
		int depth = 0;
		boolean inQuote = false;
		for (int i = startPos; i < len; i++) {
			char ch = s.charAt(i);
			if (inQuote) {
				if (ch == '\'') {
					if (i + 1 < len && s.charAt(i + 1) == '\'') {
						i++; // escaped quote
					} else {
						inQuote = false;
					}
				}
				continue;
			}
			if (ch == '\'') {
				inQuote = true;
			} else if (ch == '(') {
				depth++;
			} else if (ch == ')') {
				depth--;
				if (depth < 0) {
					return -1;
				}
			} else if (depth == 0 && i > startPos && Character.isWhitespace(s.charAt(i - 1))) {
				if (NEXT_JOIN_AT_POS.matcher(s.substring(i)).find()) {
					return i;
				}
			}
		}
		return depth == 0 && !inQuote ? len : -1;
	}

	private String stripMatchingOuterParens(String expr) {
		String s = expr;
		while (s.length() >= 2 && s.charAt(0) == '(' && s.charAt(s.length() - 1) == ')') {
			int depth = 0;
			boolean inQuote = false;
			boolean wrapsWhole = true;
			for (int i = 0; i < s.length(); i++) {
				char ch = s.charAt(i);
				if (inQuote) {
					if (ch == '\'') {
						if (i + 1 < s.length() && s.charAt(i + 1) == '\'') {
							i++;
						} else {
							inQuote = false;
						}
					}
					continue;
				}
				if (ch == '\'') {
					inQuote = true;
				} else if (ch == '(') {
					depth++;
				} else if (ch == ')') {
					depth--;
					if (depth == 0 && i < s.length() - 1) {
						wrapsWhole = false;
						break;
					}
				}
			}
			if (wrapsWhole && depth == 0) {
				s = s.substring(1, s.length() - 1).trim();
			} else {
				break;
			}
		}
		return s;
	}

	private TableInfo[] parseTableInfos(String fromClause) {
		if (Util.isEmpty(fromClause, true)) {
			return new TableInfo[0];
		}
		try {
			AccessSqlParser parser = new AccessSqlParser(normalizeSqlForAccessParser("SELECT * FROM " + fromClause.trim()));
			TableInfo[] infos = parser.getTableInfo(parser.getMainSqlIndex());
			return infos != null ? infos : new TableInfo[0];
		} catch (Exception e) {
			log.log(Level.FINE, "Unable to parse FROM clause: " + fromClause, e);
			return new TableInfo[0];
		}
	}

	private List<MColumn> getActiveColumns(MTable table) {
		MColumn[] cols = table.getColumns(false);
		List<MColumn> list = new ArrayList<>();
		for (MColumn col : cols) {
			if (col.isActive()) {
				list.add(col);
			}
		}
		list.sort(Comparator.comparing(c -> c.getColumnName(), String.CASE_INSENSITIVE_ORDER));
		return list;
	}

	private boolean isSuitableDefaultColumn(MColumn col, String uuidColName, boolean isUuidKeyTable) {
		if (col == null || !col.isActive()) {
			return false;
		}
		String colNameUpper = col.getColumnName().toUpperCase(Locale.ROOT);
		if (AUDIT_EXCLUDED_COLUMNS.contains(colNameUpper)) {
			return false;
		}
		if (!isUuidKeyTable && col.getColumnName().equalsIgnoreCase(uuidColName)) {
			return false;
		}
		int refId = col.getAD_Reference_ID();
		if (refId == DisplayType.Button
				|| refId == DisplayType.Binary
				|| refId == DisplayType.Image
				|| refId == DisplayType.JSON
				|| refId == DisplayType.TextLong
				|| refId == DisplayType.Memo
				|| refId == DisplayType.RowID
				|| refId == DisplayType.Chart
				|| refId == DisplayType.DashboardContent) {
			return false;
		}
		return true;
	}

	private int countDisplayed(Set<MColumn> selected) {
		int count = 0;
		for (MColumn col : selected) {
			if (!col.isKey()) {
				count++;
			}
		}
		return count;
	}

	private void applyDefaultQueryOptions(InfoColumnSpec spec, int referenceId) {
		if (DisplayType.isText(referenceId)) {
			spec.setQueryOperator("Like");
			spec.setQueryFunction("Upper");
			spec.setRange(false);
		} else if (referenceId == DisplayType.Date) {
			spec.setQueryOperator("=");
			spec.setQueryFunction("Trunc");
			spec.setRange(spec.isQueryCriteria());
		} else if (DisplayType.isDate(referenceId)) {
			spec.setQueryOperator("=");
			spec.setQueryFunction("");
			spec.setRange(spec.isQueryCriteria());
		} else {
			spec.setQueryOperator("=");
			spec.setQueryFunction("");
			spec.setRange(false);
		}
	}

	private String generateUniqueAlias(String tableName, Set<String> usedAliases) {
		String stripped = tableName;
		int underscoreIdx = stripped.indexOf('_');
		if (underscoreIdx > 0 && underscoreIdx <= 3 && underscoreIdx < stripped.length() - 1) {
			stripped = stripped.substring(underscoreIdx + 1);
		}

		// Build initials from CamelCase / underscore words
		StringBuilder initials = new StringBuilder();
		for (int i = 0; i < stripped.length(); i++) {
			char c = stripped.charAt(i);
			if (i == 0 || Character.isUpperCase(c) || (i > 0 && stripped.charAt(i - 1) == '_')) {
				if (Character.isLetter(c)) {
					initials.append(Character.toLowerCase(c));
				}
			}
		}

		String base = initials.length() > 0 ? initials.toString() : "t";
		if (base.length() > 4) {
			base = base.substring(0, 4);
		}
		if (RESERVED_SQL_ALIASES.contains(base)) {
			base = base + "1";
		}

		String candidate = base;
		int suffix = 2;
		while (usedAliases.contains(candidate.toLowerCase(Locale.ROOT)) || RESERVED_SQL_ALIASES.contains(candidate.toLowerCase(Locale.ROOT))) {
			candidate = base + suffix++;
		}
		return candidate;
	}

	private int resolveInfoColumnId(int explicitId, String columnNameRef, Map<String, Integer> colNameToId) {
		if (explicitId > 0) {
			return explicitId;
		}
		if (!Util.isEmpty(columnNameRef, true) && colNameToId.containsKey(columnNameRef)) {
			return colNameToId.get(columnNameRef);
		}
		return 0;
	}

	private int getMenuTreeId(String trxName) {
		int treeId = MTree.getDefaultAD_Tree_ID(0, MMenu.COLUMNNAME_AD_Menu_ID);
		return treeId > 0 ? treeId : 10;
	}

	private String defaultEntityType(Properties ctx, MTable table) {
		String et = Env.getContext(ctx, "#EntityType");
		if (!Util.isEmpty(et, true)) {
			return et;
		}
		if (table != null && !Util.isEmpty(table.getEntityType(), true)
				&& !MEntityType.ENTITYTYPE_Dictionary.equals(table.getEntityType())) {
			return table.getEntityType();
		}
		return MEntityType.ENTITYTYPE_UserMaintained;
	}

	private String emptyToNull(String s) {
		return Util.isEmpty(s, true) ? null : s.trim();
	}
}

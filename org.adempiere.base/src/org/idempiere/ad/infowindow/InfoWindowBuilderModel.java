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

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.adempiere.model.MInfoProcess;
import org.compiere.model.MEntityType;
import org.compiere.util.DisplayType;
import org.compiere.util.Util;

/**
 * In-memory mutable state for building or editing an {@code AD_InfoWindow}
 * along with its joins, columns, processes, related info windows, menu entry,
 * and manual role access.
 */
public class InfoWindowBuilderModel implements Serializable {

	private static final long serialVersionUID = 1L;

	public static final String JOIN_INNER = "INNER JOIN";
	public static final String JOIN_LEFT_OUTER = "LEFT OUTER JOIN";

	// Header fields
	private int adInfoWindowId;
	private int adTableId;
	private String primaryAlias = "a";
	private String name = "";
	private String description = "";
	private String help = "";
	private String fromClause = "";
	private String whereClause = "";
	private String orderByClause = "";
	private String otherClause = "";
	private boolean distinct;
	private boolean rawFromOverride;
	private int adWindowId;
	private int poWindowId;
	private boolean isDefault;
	private boolean showInDashboard;
	private int pagingSize;
	private int maxQueryRecords;
	private boolean loadPageNum = true;
	private int seqNo;
	private String imageUrl = "";
	private int adCtxHelpId;
	private String entityType = MEntityType.ENTITYTYPE_UserMaintained;
	private boolean active = true;

	// Children
	private final List<JoinSpec> joins = new ArrayList<>();
	private final List<InfoColumnSpec> columns = new ArrayList<>();
	private final List<InfoProcessSpec> processes = new ArrayList<>();
	private final List<InfoRelatedSpec> relatedInfos = new ArrayList<>();

	// Companion options
	private boolean createMenu;
	private int existingMenuId;
	private String menuName = "";
	private int parentMenuId;
	private final Set<Integer> manualRoleIds = new LinkedHashSet<>();

	// Tenant Customization mode (AD_UserDef_Info)
	private boolean customizationMode;
	private int adUserDefInfoId;
	private int userDefRoleId;
	private int userDefUserId;
	private String userDefLanguage = "";
	private InfoWindowBuilderModel baseModel;

	public boolean isCustomizationMode() {
		return customizationMode;
	}

	public void setCustomizationMode(boolean customizationMode) {
		this.customizationMode = customizationMode;
	}

	public int getAdUserDefInfoId() {
		return adUserDefInfoId;
	}

	public void setAdUserDefInfoId(int adUserDefInfoId) {
		this.adUserDefInfoId = adUserDefInfoId;
	}

	public int getUserDefRoleId() {
		return userDefRoleId;
	}

	public void setUserDefRoleId(int userDefRoleId) {
		this.userDefRoleId = userDefRoleId;
	}

	public int getUserDefUserId() {
		return userDefUserId;
	}

	public void setUserDefUserId(int userDefUserId) {
		this.userDefUserId = userDefUserId;
	}

	public String getUserDefLanguage() {
		return userDefLanguage;
	}

	public void setUserDefLanguage(String userDefLanguage) {
		this.userDefLanguage = userDefLanguage != null ? userDefLanguage : "";
	}

	public InfoWindowBuilderModel getBaseModel() {
		return baseModel;
	}

	public void setBaseModel(InfoWindowBuilderModel baseModel) {
		this.baseModel = baseModel;
	}

	public int getAdInfoWindowId() {
		return adInfoWindowId;
	}

	public void setAdInfoWindowId(int adInfoWindowId) {
		this.adInfoWindowId = adInfoWindowId;
	}

	public boolean isNew() {
		return adInfoWindowId <= 0;
	}

	public int getAdTableId() {
		return adTableId;
	}

	public void setAdTableId(int adTableId) {
		this.adTableId = adTableId;
	}

	public String getPrimaryAlias() {
		return primaryAlias;
	}

	public void setPrimaryAlias(String primaryAlias) {
		this.primaryAlias = primaryAlias;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name != null ? name : "";
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description != null ? description : "";
	}

	public String getHelp() {
		return help;
	}

	public void setHelp(String help) {
		this.help = help != null ? help : "";
	}

	public String getFromClause() {
		return fromClause;
	}

	public void setFromClause(String fromClause) {
		this.fromClause = fromClause != null ? fromClause : "";
	}

	public String getWhereClause() {
		return whereClause;
	}

	public void setWhereClause(String whereClause) {
		this.whereClause = whereClause != null ? whereClause : "";
	}

	public String getOrderByClause() {
		return orderByClause;
	}

	public void setOrderByClause(String orderByClause) {
		this.orderByClause = orderByClause != null ? orderByClause : "";
	}

	public String getOtherClause() {
		return otherClause;
	}

	public void setOtherClause(String otherClause) {
		this.otherClause = otherClause != null ? otherClause : "";
	}

	public boolean isDistinct() {
		return distinct;
	}

	public void setDistinct(boolean distinct) {
		this.distinct = distinct;
	}

	public boolean isRawFromOverride() {
		return rawFromOverride;
	}

	public void setRawFromOverride(boolean rawFromOverride) {
		this.rawFromOverride = rawFromOverride;
	}

	public int getAdWindowId() {
		return adWindowId;
	}

	public void setAdWindowId(int adWindowId) {
		this.adWindowId = adWindowId;
	}

	public int getPoWindowId() {
		return poWindowId;
	}

	public void setPoWindowId(int poWindowId) {
		this.poWindowId = poWindowId;
	}

	public boolean isDefault() {
		return isDefault;
	}

	public void setDefault(boolean isDefault) {
		this.isDefault = isDefault;
	}

	public boolean isShowInDashboard() {
		return showInDashboard;
	}

	public void setShowInDashboard(boolean showInDashboard) {
		this.showInDashboard = showInDashboard;
	}

	public int getPagingSize() {
		return pagingSize;
	}

	public void setPagingSize(int pagingSize) {
		this.pagingSize = pagingSize;
	}

	public int getMaxQueryRecords() {
		return maxQueryRecords;
	}

	public void setMaxQueryRecords(int maxQueryRecords) {
		this.maxQueryRecords = maxQueryRecords;
	}

	public boolean isLoadPageNum() {
		return loadPageNum;
	}

	public void setLoadPageNum(boolean loadPageNum) {
		this.loadPageNum = loadPageNum;
	}

	public int getSeqNo() {
		return seqNo;
	}

	public void setSeqNo(int seqNo) {
		this.seqNo = seqNo;
	}

	public String getImageUrl() {
		return imageUrl;
	}

	public void setImageUrl(String imageUrl) {
		this.imageUrl = imageUrl != null ? imageUrl : "";
	}

	public int getAdCtxHelpId() {
		return adCtxHelpId;
	}

	public void setAdCtxHelpId(int adCtxHelpId) {
		this.adCtxHelpId = adCtxHelpId;
	}

	public String getEntityType() {
		return entityType;
	}

	public void setEntityType(String entityType) {
		this.entityType = !Util.isEmpty(entityType, true) ? entityType : MEntityType.ENTITYTYPE_UserMaintained;
	}

	public boolean isActive() {
		return active;
	}

	public void setActive(boolean active) {
		this.active = active;
	}

	public List<JoinSpec> getJoins() {
		return joins;
	}

	public List<InfoColumnSpec> getColumns() {
		return columns;
	}

	public List<InfoProcessSpec> getProcesses() {
		return processes;
	}

	public List<InfoRelatedSpec> getRelatedInfos() {
		return relatedInfos;
	}

	public boolean isCreateMenu() {
		return createMenu;
	}

	public void setCreateMenu(boolean createMenu) {
		this.createMenu = createMenu;
	}

	public int getExistingMenuId() {
		return existingMenuId;
	}

	public void setExistingMenuId(int existingMenuId) {
		this.existingMenuId = existingMenuId;
	}

	public String getMenuName() {
		return menuName;
	}

	public void setMenuName(String menuName) {
		this.menuName = menuName != null ? menuName : "";
	}

	public int getParentMenuId() {
		return parentMenuId;
	}

	public void setParentMenuId(int parentMenuId) {
		this.parentMenuId = parentMenuId;
	}

	public Set<Integer> getManualRoleIds() {
		return manualRoleIds;
	}

	/**
	 * Specification for a joined table in the guided FROM clause builder.
	 */
	public static class JoinSpec implements Serializable {

		private static final long serialVersionUID = 1L;

		private String joinType = JOIN_LEFT_OUTER;
		private String leftAlias = "";
		private String leftColumnName = "";
		private int rightTableId;
		private String rightTableName = "";
		private String rightAlias = "";
		private String rightColumnName = "";
		private String customOnClause = "";

		public String getJoinType() {
			return joinType;
		}

		public void setJoinType(String joinType) {
			this.joinType = !Util.isEmpty(joinType, true) ? joinType : JOIN_LEFT_OUTER;
		}

		public String getLeftAlias() {
			return leftAlias;
		}

		public void setLeftAlias(String leftAlias) {
			this.leftAlias = leftAlias != null ? leftAlias : "";
		}

		public String getLeftColumnName() {
			return leftColumnName;
		}

		public void setLeftColumnName(String leftColumnName) {
			this.leftColumnName = leftColumnName != null ? leftColumnName : "";
		}

		public int getRightTableId() {
			return rightTableId;
		}

		public void setRightTableId(int rightTableId) {
			this.rightTableId = rightTableId;
		}

		public String getRightTableName() {
			return rightTableName;
		}

		public void setRightTableName(String rightTableName) {
			this.rightTableName = rightTableName != null ? rightTableName : "";
		}

		public String getRightAlias() {
			return rightAlias;
		}

		public void setRightAlias(String rightAlias) {
			this.rightAlias = rightAlias != null ? rightAlias : "";
		}

		public String getRightColumnName() {
			return rightColumnName;
		}

		public void setRightColumnName(String rightColumnName) {
			this.rightColumnName = rightColumnName != null ? rightColumnName : "";
		}

		public String getCustomOnClause() {
			return customOnClause;
		}

		public void setCustomOnClause(String customOnClause) {
			this.customOnClause = customOnClause != null ? customOnClause : "";
		}

		/**
		 * @return ON expression (custom override if set, otherwise {@code leftAlias.leftCol=rightAlias.rightCol})
		 */
		public String getEffectiveOnClause() {
			if (!Util.isEmpty(customOnClause, true))
				return customOnClause.trim();
			if (!Util.isEmpty(leftAlias, true) && !Util.isEmpty(leftColumnName, true)
					&& !Util.isEmpty(rightAlias, true) && !Util.isEmpty(rightColumnName, true)) {
				return leftAlias.trim() + "." + leftColumnName.trim() + "=" + rightAlias.trim() + "." + rightColumnName.trim();
			}
			return "";
		}

		/**
		 * @return ANSI SQL JOIN fragment
		 */
		public String toSql() {
			StringBuilder sb = new StringBuilder();
			sb.append(joinType).append(" ").append(rightTableName.trim());
			if (!Util.isEmpty(rightAlias, true))
				sb.append(" ").append(rightAlias.trim());
			String onExpr = getEffectiveOnClause();
			if (!Util.isEmpty(onExpr, true))
				sb.append(" ON (").append(onExpr).append(")");
			return sb.toString();
		}
	}

	/**
	 * Foreign-key join suggestion derived from {@code AD_Column} metadata.
	 */
	public static class JoinSuggestion implements Serializable {

		private static final long serialVersionUID = 1L;

		private String fromAlias;
		private String fromColumnName;
		private String fromColumnLabel;
		private int targetTableId;
		private String targetTableName;
		private String targetTableLabel;
		private String targetKeyColumnName;
		private String suggestedAlias;
		private String recommendedJoinType;
		private int priority;

		public String getFromAlias() {
			return fromAlias;
		}

		public void setFromAlias(String fromAlias) {
			this.fromAlias = fromAlias;
		}

		public String getFromColumnName() {
			return fromColumnName;
		}

		public void setFromColumnName(String fromColumnName) {
			this.fromColumnName = fromColumnName;
		}

		public String getFromColumnLabel() {
			return fromColumnLabel;
		}

		public void setFromColumnLabel(String fromColumnLabel) {
			this.fromColumnLabel = fromColumnLabel;
		}

		public int getTargetTableId() {
			return targetTableId;
		}

		public void setTargetTableId(int targetTableId) {
			this.targetTableId = targetTableId;
		}

		public String getTargetTableName() {
			return targetTableName;
		}

		public void setTargetTableName(String targetTableName) {
			this.targetTableName = targetTableName;
		}

		public String getTargetTableLabel() {
			return targetTableLabel;
		}

		public void setTargetTableLabel(String targetTableLabel) {
			this.targetTableLabel = targetTableLabel;
		}

		public String getTargetKeyColumnName() {
			return targetKeyColumnName;
		}

		public void setTargetKeyColumnName(String targetKeyColumnName) {
			this.targetKeyColumnName = targetKeyColumnName;
		}

		public String getSuggestedAlias() {
			return suggestedAlias;
		}

		public void setSuggestedAlias(String suggestedAlias) {
			this.suggestedAlias = suggestedAlias;
		}

		public String getRecommendedJoinType() {
			return recommendedJoinType;
		}

		public void setRecommendedJoinType(String recommendedJoinType) {
			this.recommendedJoinType = recommendedJoinType;
		}

		public int getPriority() {
			return priority;
		}

		public void setPriority(int priority) {
			this.priority = priority;
		}

		/**
		 * @return human-readable label for dropdown display
		 */
		public String getDisplayLabel() {
			return fromAlias + "." + fromColumnName + " -> " + targetTableName + " (" + suggestedAlias + ")";
		}
	}

	/**
	 * Specification mirroring all {@code AD_InfoColumn} fields plus transient UI metadata.
	 */
	public static class InfoColumnSpec implements Serializable {

		private static final long serialVersionUID = 1L;

		private int adInfoColumnId;
		private int adUserDefInfoColumnId;
		private int adElementId;
		private String columnName = "";
		private String name = "";
		private String description = "";
		private String help = "";
		private String selectClause = "";
		private int adReferenceId = DisplayType.String;
		private int adReferenceValueId;
		private int adValRuleId;
		private boolean displayed = true;
		private int seqNo;
		private boolean queryCriteria;
		private int seqNoSelection;
		private boolean identifier;
		private boolean key;
		private boolean range;
		private boolean mandatory;
		private boolean readOnly = true;
		private boolean queryAfterChange;
		private boolean autocomplete;
		private boolean centrallyMaintained;
		private String queryOperator = "=";
		private String queryFunction = "";
		private String defaultValue = "";
		private String defaultValue2 = "";
		private String placeholder = "";
		private String placeholder2 = "";
		private String displayLogic = "";
		private String inputFieldValidation = "";
		private int adFieldStyleId;
		private String entityType = MEntityType.ENTITYTYPE_UserMaintained;
		private boolean active = true;

		// Transient UI metadata
		private String sourceTableAlias = "";
		private boolean customExpression;

		public int getAdInfoColumnId() {
			return adInfoColumnId;
		}

		public void setAdInfoColumnId(int adInfoColumnId) {
			this.adInfoColumnId = adInfoColumnId;
		}

		public int getAdUserDefInfoColumnId() {
			return adUserDefInfoColumnId;
		}

		public void setAdUserDefInfoColumnId(int adUserDefInfoColumnId) {
			this.adUserDefInfoColumnId = adUserDefInfoColumnId;
		}

		public int getAdElementId() {
			return adElementId;
		}

		public void setAdElementId(int adElementId) {
			this.adElementId = adElementId;
		}

		public String getColumnName() {
			return columnName;
		}

		public void setColumnName(String columnName) {
			this.columnName = columnName != null ? columnName : "";
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name != null ? name : "";
		}

		public String getDescription() {
			return description;
		}

		public void setDescription(String description) {
			this.description = description != null ? description : "";
		}

		public String getHelp() {
			return help;
		}

		public void setHelp(String help) {
			this.help = help != null ? help : "";
		}

		public String getSelectClause() {
			return selectClause;
		}

		public void setSelectClause(String selectClause) {
			this.selectClause = selectClause != null ? selectClause : "";
		}

		public int getAdReferenceId() {
			return adReferenceId;
		}

		public void setAdReferenceId(int adReferenceId) {
			this.adReferenceId = adReferenceId;
		}

		public int getAdReferenceValueId() {
			return adReferenceValueId;
		}

		public void setAdReferenceValueId(int adReferenceValueId) {
			this.adReferenceValueId = adReferenceValueId;
		}

		public int getAdValRuleId() {
			return adValRuleId;
		}

		public void setAdValRuleId(int adValRuleId) {
			this.adValRuleId = adValRuleId;
		}

		public boolean isDisplayed() {
			return displayed;
		}

		public void setDisplayed(boolean displayed) {
			this.displayed = displayed;
		}

		public int getSeqNo() {
			return seqNo;
		}

		public void setSeqNo(int seqNo) {
			this.seqNo = seqNo;
		}

		public boolean isQueryCriteria() {
			return queryCriteria;
		}

		public void setQueryCriteria(boolean queryCriteria) {
			this.queryCriteria = queryCriteria;
		}

		public int getSeqNoSelection() {
			return seqNoSelection;
		}

		public void setSeqNoSelection(int seqNoSelection) {
			this.seqNoSelection = seqNoSelection;
		}

		public boolean isIdentifier() {
			return identifier;
		}

		public void setIdentifier(boolean identifier) {
			this.identifier = identifier;
		}

		public boolean isKey() {
			return key;
		}

		public void setKey(boolean key) {
			this.key = key;
		}

		public boolean isRange() {
			return range;
		}

		public void setRange(boolean range) {
			this.range = range;
		}

		public boolean isMandatory() {
			return mandatory;
		}

		public void setMandatory(boolean mandatory) {
			this.mandatory = mandatory;
		}

		public boolean isReadOnly() {
			return readOnly;
		}

		public void setReadOnly(boolean readOnly) {
			this.readOnly = readOnly;
		}

		public boolean isQueryAfterChange() {
			return queryAfterChange;
		}

		public void setQueryAfterChange(boolean queryAfterChange) {
			this.queryAfterChange = queryAfterChange;
		}

		public boolean isAutocomplete() {
			return autocomplete;
		}

		public void setAutocomplete(boolean autocomplete) {
			this.autocomplete = autocomplete;
		}

		public boolean isCentrallyMaintained() {
			return centrallyMaintained;
		}

		public void setCentrallyMaintained(boolean centrallyMaintained) {
			this.centrallyMaintained = centrallyMaintained;
		}

		public String getQueryOperator() {
			return queryOperator;
		}

		public void setQueryOperator(String queryOperator) {
			this.queryOperator = !Util.isEmpty(queryOperator, true) ? queryOperator : "=";
		}

		public String getQueryFunction() {
			return queryFunction;
		}

		public void setQueryFunction(String queryFunction) {
			this.queryFunction = queryFunction != null ? queryFunction : "";
		}

		public String getDefaultValue() {
			return defaultValue;
		}

		public void setDefaultValue(String defaultValue) {
			this.defaultValue = defaultValue != null ? defaultValue : "";
		}

		public String getDefaultValue2() {
			return defaultValue2;
		}

		public void setDefaultValue2(String defaultValue2) {
			this.defaultValue2 = defaultValue2 != null ? defaultValue2 : "";
		}

		public String getPlaceholder() {
			return placeholder;
		}

		public void setPlaceholder(String placeholder) {
			this.placeholder = placeholder != null ? placeholder : "";
		}

		public String getPlaceholder2() {
			return placeholder2;
		}

		public void setPlaceholder2(String placeholder2) {
			this.placeholder2 = placeholder2 != null ? placeholder2 : "";
		}

		public String getDisplayLogic() {
			return displayLogic;
		}

		public void setDisplayLogic(String displayLogic) {
			this.displayLogic = displayLogic != null ? displayLogic : "";
		}

		public String getInputFieldValidation() {
			return inputFieldValidation;
		}

		public void setInputFieldValidation(String inputFieldValidation) {
			this.inputFieldValidation = inputFieldValidation != null ? inputFieldValidation : "";
		}

		public int getAdFieldStyleId() {
			return adFieldStyleId;
		}

		public void setAdFieldStyleId(int adFieldStyleId) {
			this.adFieldStyleId = adFieldStyleId;
		}

		public String getEntityType() {
			return entityType;
		}

		public void setEntityType(String entityType) {
			this.entityType = !Util.isEmpty(entityType, true) ? entityType : MEntityType.ENTITYTYPE_UserMaintained;
		}

		public boolean isActive() {
			return active;
		}

		public void setActive(boolean active) {
			this.active = active;
		}

		public String getSourceTableAlias() {
			return sourceTableAlias;
		}

		public void setSourceTableAlias(String sourceTableAlias) {
			this.sourceTableAlias = sourceTableAlias != null ? sourceTableAlias : "";
		}

		public boolean isCustomExpression() {
			return customExpression;
		}

		public void setCustomExpression(boolean customExpression) {
			this.customExpression = customExpression;
		}

		/**
		 * @return true if this column's display type and operator support range search criteria
		 */
		public boolean isRangeSupported() {
			return "=".equals(queryOperator) && (DisplayType.isDate(adReferenceId) || DisplayType.isNumeric(adReferenceId));
		}
	}

	/**
	 * Specification for an {@code AD_InfoProcess} child record.
	 */
	public static class InfoProcessSpec implements Serializable {

		private static final long serialVersionUID = 1L;

		private int adInfoProcessId;
		private int adProcessId;
		private String layoutType = MInfoProcess.LAYOUTTYPE_Button;
		private int seqNo;
		private String displayLogic = "";
		private String imageUrl = "";
		private int adInfoColumnId;
		private String columnNameRef = "";
		private String entityType = MEntityType.ENTITYTYPE_UserMaintained;
		private boolean active = true;

		public int getAdInfoProcessId() {
			return adInfoProcessId;
		}

		public void setAdInfoProcessId(int adInfoProcessId) {
			this.adInfoProcessId = adInfoProcessId;
		}

		public int getAdProcessId() {
			return adProcessId;
		}

		public void setAdProcessId(int adProcessId) {
			this.adProcessId = adProcessId;
		}

		public String getLayoutType() {
			return layoutType;
		}

		public void setLayoutType(String layoutType) {
			this.layoutType = !Util.isEmpty(layoutType, true) ? layoutType : MInfoProcess.LAYOUTTYPE_Button;
		}

		public int getSeqNo() {
			return seqNo;
		}

		public void setSeqNo(int seqNo) {
			this.seqNo = seqNo;
		}

		public String getDisplayLogic() {
			return displayLogic;
		}

		public void setDisplayLogic(String displayLogic) {
			this.displayLogic = displayLogic != null ? displayLogic : "";
		}

		public String getImageUrl() {
			return imageUrl;
		}

		public void setImageUrl(String imageUrl) {
			this.imageUrl = imageUrl != null ? imageUrl : "";
		}

		public int getAdInfoColumnId() {
			return adInfoColumnId;
		}

		public void setAdInfoColumnId(int adInfoColumnId) {
			this.adInfoColumnId = adInfoColumnId;
		}

		public String getColumnNameRef() {
			return columnNameRef;
		}

		public void setColumnNameRef(String columnNameRef) {
			this.columnNameRef = columnNameRef != null ? columnNameRef : "";
		}

		public String getEntityType() {
			return entityType;
		}

		public void setEntityType(String entityType) {
			this.entityType = !Util.isEmpty(entityType, true) ? entityType : MEntityType.ENTITYTYPE_UserMaintained;
		}

		public boolean isActive() {
			return active;
		}

		public void setActive(boolean active) {
			this.active = active;
		}
	}

	/**
	 * Specification for an {@code AD_InfoRelated} child record.
	 */
	public static class InfoRelatedSpec implements Serializable {

		private static final long serialVersionUID = 1L;

		private int adInfoRelatedId;
		private int adUserDefInfoRelatedId;
		private String name = "";
		private String description = "";
		private String help = "";
		private int relatedInfoId;
		private int relatedColumnId;
		private int parentRelatedColumnId;
		private String parentColumnNameRef = "";
		private int seqNo;
		private String displayLogic = "";
		private String entityType = MEntityType.ENTITYTYPE_UserMaintained;
		private boolean active = true;

		public int getAdInfoRelatedId() {
			return adInfoRelatedId;
		}

		public void setAdInfoRelatedId(int adInfoRelatedId) {
			this.adInfoRelatedId = adInfoRelatedId;
		}

		public int getAdUserDefInfoRelatedId() {
			return adUserDefInfoRelatedId;
		}

		public void setAdUserDefInfoRelatedId(int adUserDefInfoRelatedId) {
			this.adUserDefInfoRelatedId = adUserDefInfoRelatedId;
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name != null ? name : "";
		}

		public String getDescription() {
			return description;
		}

		public void setDescription(String description) {
			this.description = description != null ? description : "";
		}

		public String getHelp() {
			return help;
		}

		public void setHelp(String help) {
			this.help = help != null ? help : "";
		}

		public int getRelatedInfoId() {
			return relatedInfoId;
		}

		public void setRelatedInfoId(int relatedInfoId) {
			this.relatedInfoId = relatedInfoId;
		}

		public int getRelatedColumnId() {
			return relatedColumnId;
		}

		public void setRelatedColumnId(int relatedColumnId) {
			this.relatedColumnId = relatedColumnId;
		}

		public int getParentRelatedColumnId() {
			return parentRelatedColumnId;
		}

		public void setParentRelatedColumnId(int parentRelatedColumnId) {
			this.parentRelatedColumnId = parentRelatedColumnId;
		}

		public String getParentColumnNameRef() {
			return parentColumnNameRef;
		}

		public void setParentColumnNameRef(String parentColumnNameRef) {
			this.parentColumnNameRef = parentColumnNameRef != null ? parentColumnNameRef : "";
		}

		public int getSeqNo() {
			return seqNo;
		}

		public void setSeqNo(int seqNo) {
			this.seqNo = seqNo;
		}

		public String getDisplayLogic() {
			return displayLogic;
		}

		public void setDisplayLogic(String displayLogic) {
			this.displayLogic = displayLogic != null ? displayLogic : "";
		}

		public String getEntityType() {
			return entityType;
		}

		public void setEntityType(String entityType) {
			this.entityType = !Util.isEmpty(entityType, true) ? entityType : MEntityType.ENTITYTYPE_UserMaintained;
		}

		public boolean isActive() {
			return active;
		}

		public void setActive(boolean active) {
			this.active = active;
		}
	}

	/**
	 * Result of validating an {@link InfoWindowBuilderModel} against the database.
	 */
	public static class ValidationResult implements Serializable {

		private static final long serialVersionUID = 1L;

		private final boolean valid;
		private final String generatedSql;
		private final String errorMessage;

		public ValidationResult(boolean valid, String generatedSql, String errorMessage) {
			this.valid = valid;
			this.generatedSql = generatedSql != null ? generatedSql : "";
			this.errorMessage = errorMessage != null ? errorMessage : "";
		}

		public boolean isValid() {
			return valid;
		}

		public String getGeneratedSql() {
			return generatedSql;
		}

		public String getErrorMessage() {
			return errorMessage;
		}
	}
}

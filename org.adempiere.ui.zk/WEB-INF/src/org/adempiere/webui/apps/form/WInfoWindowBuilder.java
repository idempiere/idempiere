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
package org.adempiere.webui.apps.form;

import java.sql.SQLException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

import org.adempiere.exceptions.DBException;
import org.adempiere.model.MInfoProcess;
import org.adempiere.webui.component.Button;
import org.adempiere.webui.component.Checkbox;
import org.adempiere.webui.component.Column;
import org.adempiere.webui.component.Combobox;
import org.adempiere.webui.component.Grid;
import org.adempiere.webui.component.GridFactory;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.ListCell;
import org.adempiere.webui.component.ListHead;
import org.adempiere.webui.component.ListHeader;
import org.adempiere.webui.component.ListItem;
import org.adempiere.webui.component.Listbox;
import org.adempiere.webui.component.Row;
import org.adempiere.webui.component.Rows;
import org.adempiere.webui.component.Tab;
import org.adempiere.webui.component.Tabbox;
import org.adempiere.webui.component.Tabpanel;
import org.adempiere.webui.component.Tabpanels;
import org.adempiere.webui.component.Tabs;
import org.adempiere.webui.component.Textbox;
import org.adempiere.webui.editor.WSearchEditor;
import org.adempiere.webui.editor.WTableDirEditor;
import org.adempiere.webui.event.ValueChangeEvent;
import org.adempiere.webui.event.ValueChangeListener;
import org.adempiere.webui.info.PreviewInfoWindow;
import org.adempiere.webui.panel.ADForm;
import org.adempiere.webui.panel.IFormController;
import org.adempiere.webui.panel.WInfoWindowBuilderForm;
import org.adempiere.webui.session.SessionManager;
import org.adempiere.webui.window.Dialog;
import org.compiere.model.MColumn;
import org.compiere.model.MEntityType;
import org.compiere.model.MInfoColumn;
import org.compiere.model.MInfoWindow;
import org.compiere.model.MLookup;
import org.compiere.model.MLookupFactory;
import org.compiere.model.MMenu;
import org.compiere.model.MProcess;
import org.compiere.model.MReference;
import org.compiere.model.MRole;
import org.compiere.model.MTable;
import org.compiere.model.MUserDefInfo;
import org.compiere.model.Query;
import org.compiere.model.X_AD_InfoColumn;
import org.compiere.process.ProcessInfo;
import org.compiere.util.CLogger;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.InfoColumnSpec;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.InfoProcessSpec;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.InfoRelatedSpec;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.JoinSpec;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.JoinSuggestion;
import org.idempiere.ad.infowindow.InfoWindowBuilderModel.ValidationResult;
import org.idempiere.ad.infowindow.InfoWindowBuilderService;
import org.idempiere.ad.infowindow.InfoWindowBuilderService.TableColumnsGroup;
import org.idempiere.ad.infowindow.TransientInfoWindow;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.event.DropEvent;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zul.Borderlayout;
import org.zkoss.zul.Center;
import org.zkoss.zul.Columns;
import org.zkoss.zul.Comboitem;
import org.zkoss.zul.Div;
import org.zkoss.zul.East;
import org.zkoss.zul.Hlayout;
import org.zkoss.zul.Intbox;
import org.zkoss.zul.Listitem;
import org.zkoss.zul.North;
import org.zkoss.zul.South;
import org.zkoss.zul.Vlayout;
import org.zkoss.zul.West;

/**
 * Interactive 4-step visual builder and editor for {@code AD_InfoWindow}.
 * Supports launching from the Application Menu (Create/Edit), from the
 * Info Window toolbar (Edit current record), or from the Table and Column
 * toolbar (Create pre-seeded from current table).
 */
@org.idempiere.ui.zk.annotation.Form(name = "org.adempiere.webui.apps.form.WInfoWindowBuilder")
public class WInfoWindowBuilder implements IFormController, EventListener<Event>, ValueChangeListener {

	private static final CLogger log = CLogger.getCLogger(WInfoWindowBuilder.class);

	private static final int STEP_BASICS = 0;
	private static final int STEP_COLUMNS = 1;
	private static final int STEP_OPTIONS = 2;
	private static final int STEP_PREVIEW = 3;

	private static final String[] QUERY_OPERATORS = {
			"=", "!=", "<", "<=", ">", ">=", "Like", "Not Like", "Full Like"
	};

	private static final String[] QUERY_FUNCTIONS = {
			"", "Upper", "Lower", "Trunc"
	};

	private final WInfoWindowBuilderForm form;
	private final InfoWindowBuilderService service = new InfoWindowBuilderService();

	private InfoWindowBuilderModel model = new InfoWindowBuilderModel();
	private int currentStep = STEP_BASICS;
	private boolean dirty;
	private boolean updatingUI;

	// Shell layout
	private Borderlayout mainLayout;
	private Div menuLauncherBar;
	private Combobox cboOpenExisting;
	private Button btnNewInfoWindow;
	private final Button[] stepButtons = new Button[4];
	private Center centerRegion;

	// Footer buttons
	private Button btnBack;
	private Button btnNext;
	private Button btnValidateFooter;
	private Button btnSave;
	private Button btnSaveAndOpen;
	private Button btnCancel;

	// Step 1 controls
	private Div step1Panel;
	private Textbox txtName;
	private WTableDirEditor edTable;
	private Textbox txtPrimaryAlias;
	private Combobox cboEntityType;
	private Checkbox chkActive;
	private Textbox txtDescription;
	private Textbox txtHelp;
	private Combobox cboSuggestedJoins;
	private Button btnAddSuggestedJoin;
	private Button btnAddCustomJoin;
	private Listbox lstJoins;
	private List<JoinSuggestion> currentSuggestions = Collections.emptyList();
	private Checkbox chkRawFrom;
	private Button btnSyncTables;
	private Textbox txtFromClause;
	private Textbox txtWhereClause;
	private Textbox txtOrderByClause;
	private Textbox txtOtherClause;
	private Checkbox chkDistinct;
	private Button btnValidateStep1;
	private Label lblStep1Validation;

	// Step 2 controls
	private Div step2Panel;
	private West availableColsWest;
	private Combobox cboAvailTableFilter;
	private Textbox txtAvailSearch;
	private Listbox lstAvailableCols;
	private Button btnAddSelectedCols;
	private Button btnSeedSmartDefaults;
	private Button btnAddAllNonAudit;
	private Button btnAddCustomSqlCol;
	private Listbox lstConfiguredCols;
	private Button btnMoveColUp;
	private Button btnMoveColDown;
	private East inspectorEast;
	private Div inspectorContent;
	private InfoColumnSpec selectedColumnSpec;
	private final Map<Integer, String> referenceNames = new LinkedHashMap<>();

	// Step 3 controls
	private Div step3Panel;
	private Tab tabMenu;
	private Tab tabProcesses;
	private WTableDirEditor edWindow;
	private WTableDirEditor edPoWindow;
	private Checkbox chkIsDefault;
	private Checkbox chkShowInDashboard;
	private Checkbox chkLoadPageNum;
	private Intbox intPagingSize;
	private Intbox intMaxQueryRecords;
	private Intbox intSeqNo;
	private Textbox txtImageUrl;
	private WTableDirEditor edCtxHelp;
	private Checkbox chkCreateMenu;
	private Textbox txtMenuName;
	private Combobox cboParentMenu;
	private Listbox lstProcesses;
	private Button btnAddProcess;
	private Listbox lstRelated;
	private Button btnAddRelated;

	// Step 4 controls
	private Div step4Panel;
	private Label lblPreviewBadge;
	private Label lblPreviewError;
	private Checkbox chkShowSql;
	private Textbox txtGeneratedSql;
	private Div previewContainer;
	private PreviewInfoWindow activePreview;

	public WInfoWindowBuilder() {
		this.form = new WInfoWindowBuilderForm(this);
	}

	@Override
	public ADForm getForm() {
		return form;
	}

	/**
	 * Initialize the form UI and load initial state based on launch entry point.
	 */
	public void initForm() {
		MRole role = MRole.getDefault();
		if (role == null || !role.isAccessAdvanced()) {
			form.setSclass("info-window-builder-form");
			Div denied = new Div();
			denied.setStyle("padding: 16px;");
			denied.appendChild(new Label(Msg.getMsg(Env.getCtx(), "AccessTableNoView")));
			form.appendChild(denied);
			return;
		}
		loadReferenceCatalog();
		buildShellUI();

		ProcessInfo pi = form.getProcessInfo();
		boolean tenant = isTenantSession();
		if (pi != null && pi.getTable_ID() == MUserDefInfo.Table_ID && pi.getRecord_ID() > 0) {
			menuLauncherBar.setVisible(false);
			loadExistingUserDefInfo(pi.getRecord_ID());
		} else if (!tenant && pi != null && pi.getTable_ID() == MInfoWindow.Table_ID && pi.getRecord_ID() > 0) {
			menuLauncherBar.setVisible(false);
			loadExistingInfoWindow(pi.getRecord_ID());
		} else if (!tenant && pi != null && pi.getTable_ID() == MTable.Table_ID && pi.getRecord_ID() > 0) {
			menuLauncherBar.setVisible(false);
			createNewForTable(pi.getRecord_ID());
		} else {
			menuLauncherBar.setVisible(true);
			btnNewInfoWindow.setVisible(!tenant);
			populateOpenExistingCombo();
			resetToNewEmpty();
		}
		switchStep(STEP_BASICS, false);
	}

	// ---- Shell & Navigation ----

	private void buildShellUI() {
		form.setSclass("info-window-builder-form");
		form.setWidth("100%");
		form.setHeight("100%");

		mainLayout = new Borderlayout();
		mainLayout.setWidth("100%");
		mainLayout.setHeight("100%");
		form.appendChild(mainLayout);

		// North: optional Menu launcher bar + Stepper bar
		North north = new North();
		north.setBorder("none");
		mainLayout.appendChild(north);

		Vlayout northBox = new Vlayout();
		northBox.setSpacing("4px");
		northBox.setSclass("iwb-north");
		north.appendChild(northBox);

		// Menu launcher bar (visible when launched from Menu)
		menuLauncherBar = new Div();
		menuLauncherBar.setSclass("iwb-launcher-bar");
		Hlayout launcherRow = new Hlayout();
		launcherRow.setValign("middle");
		launcherRow.setSpacing("8px");

		btnNewInfoWindow = new Button(tr("InfoWindowBuilder_New", "New Info Window"));
		btnNewInfoWindow.setSclass("iwb-btn-secondary");
		btnNewInfoWindow.addEventListener(Events.ON_CLICK, this);
		launcherRow.appendChild(btnNewInfoWindow);

		Label lblOpen = new Label(tr("InfoWindowBuilder_OpenExisting", "Open Existing:"));
		launcherRow.appendChild(lblOpen);

		cboOpenExisting = new Combobox();
		cboOpenExisting.setAutocomplete(true);
		cboOpenExisting.setWidth("320px");
		cboOpenExisting.setPlaceholder(tr("InfoWindowBuilder_SelectExisting", "Select an existing Info Window to edit..."));
		cboOpenExisting.addEventListener(Events.ON_SELECT, this);
		launcherRow.appendChild(cboOpenExisting);

		menuLauncherBar.appendChild(launcherRow);
		northBox.appendChild(menuLauncherBar);

		// Stepper bar
		Div stepperBar = new Div();
		stepperBar.setSclass("iwb-stepper");
		String[] stepLabels = {
				"1. " + tr("InfoWindowBuilder_Step1", "Basics & Data Source"),
				"2. " + tr("InfoWindowBuilder_Step2", "Columns & Criteria"),
				"3. " + tr("InfoWindowBuilder_Step3", "Options & Extras"),
				"4. " + tr("InfoWindowBuilder_Step4", "Live Preview & Save")
		};
		for (int i = 0; i < 4; i++) {
			final int stepIdx = i;
			Button btn = new Button(stepLabels[i]);
			btn.setSclass("iwb-step-btn");
			btn.addEventListener(Events.ON_CLICK, e -> switchStep(stepIdx));
			stepButtons[i] = btn;
			stepperBar.appendChild(btn);
		}
		northBox.appendChild(stepperBar);

		// Center: Step container
		centerRegion = new Center();
		centerRegion.setBorder("none");
		centerRegion.setAutoscroll(true);
		mainLayout.appendChild(centerRegion);

		buildStep1Panel();
		buildStep2Panel();
		buildStep3Panel();
		buildStep4Panel();

		// South: Action footer
		South south = new South();
		south.setBorder("none");
		mainLayout.appendChild(south);

		Div footer = new Div();
		footer.setSclass("iwb-footer");
		south.appendChild(footer);

		Hlayout leftActions = new Hlayout();
		leftActions.setSclass("iwb-footer-left");
		leftActions.setSpacing("8px");
		btnBack = new Button(tr("InfoWindowBuilder_Back", "Back"));
		btnBack.addEventListener(Events.ON_CLICK, this);
		btnNext = new Button(tr("InfoWindowBuilder_Next", "Next"));
		btnNext.addEventListener(Events.ON_CLICK, this);
		leftActions.appendChild(btnBack);
		leftActions.appendChild(btnNext);
		footer.appendChild(leftActions);

		Hlayout rightActions = new Hlayout();
		rightActions.setSclass("iwb-footer-right");
		rightActions.setSpacing("8px");
		btnValidateFooter = new Button(tr("InfoWindowBuilder_ValidateSql", "Validate SQL"));
		btnValidateFooter.addEventListener(Events.ON_CLICK, this);
		btnSave = new Button(Msg.getMsg(Env.getCtx(), "Save"));
		btnSave.setSclass("iwb-btn-primary");
		btnSave.addEventListener(Events.ON_CLICK, this);
		btnSaveAndOpen = new Button(tr("InfoWindowBuilder_SaveAndOpen", "Save & Open"));
		btnSaveAndOpen.setSclass("iwb-btn-primary");
		btnSaveAndOpen.addEventListener(Events.ON_CLICK, this);
		btnCancel = new Button(Msg.getMsg(Env.getCtx(), "Cancel"));
		btnCancel.addEventListener(Events.ON_CLICK, this);
		rightActions.appendChild(btnValidateFooter);
		rightActions.appendChild(btnSave);
		rightActions.appendChild(btnSaveAndOpen);
		rightActions.appendChild(btnCancel);
		footer.appendChild(rightActions);
	}

	private void switchStep(int targetStep) {
		switchStep(targetStep, true);
	}

	private void switchStep(int targetStep, boolean syncBeforeSwitch) {
		if (targetStep > STEP_BASICS && model.getAdTableId() <= 0) {
			Dialog.warn(form.getWindowNo(), "InfoWindowBuilder_SelectTableFirst");
			return;
		}
		if (syncBeforeSwitch) {
			syncCurrentStepToModel();
		}
		currentStep = targetStep;

		centerRegion.getChildren().clear();
		switch (currentStep) {
			case STEP_BASICS:
				refreshStep1UI();
				centerRegion.appendChild(step1Panel);
				break;
			case STEP_COLUMNS:
				refreshStep2UI();
				centerRegion.appendChild(step2Panel);
				break;
			case STEP_OPTIONS:
				refreshStep3UI();
				centerRegion.appendChild(step3Panel);
				break;
			case STEP_PREVIEW:
				centerRegion.appendChild(step4Panel);
				refreshStep4Preview();
				break;
			default:
				break;
		}

		updateStepperState();
	}

	private void updateStepperState() {
		boolean unlocked = model.getAdTableId() > 0 && (!isTenantSession() || model.isCustomizationMode());
		for (int i = 0; i < stepButtons.length; i++) {
			stepButtons[i].setDisabled(i > STEP_BASICS && !unlocked);
			if (i == currentStep) {
				stepButtons[i].setSclass("iwb-step-btn iwb-step-active");
			} else if (i < currentStep) {
				stepButtons[i].setSclass("iwb-step-btn iwb-step-done");
			} else {
				stepButtons[i].setSclass("iwb-step-btn");
			}
		}
		btnBack.setDisabled(currentStep == STEP_BASICS);
		btnNext.setDisabled(currentStep == STEP_PREVIEW || !unlocked);
		btnSave.setDisabled(!unlocked);
		btnSaveAndOpen.setDisabled(!unlocked);
		btnValidateFooter.setDisabled(!unlocked);
	}

	// ---- Step 1: Basics & Data Source ----

	private void buildStep1Panel() {
		step1Panel = new Div();
		step1Panel.setSclass("iwb-step-panel");

		Vlayout layout = new Vlayout();
		layout.setSpacing("12px");
		layout.setWidth("100%");
		step1Panel.appendChild(layout);

		// Section 1: Basic Info
		Div basicsCard = createSectionCard(tr("InfoWindowBuilder_BasicDetails", "Basic Details"));
		Grid basicsGrid = GridFactory.newGridLayout();
		configureFormGrid(basicsGrid, "130px", "", "130px", "");
		Rows rows = basicsGrid.newRows();

		// Row 1: Name + Primary Table
		Row r1 = rows.newRow();
		r1.appendChild(new Label(Msg.getElement(Env.getCtx(), "Name") + " *"));
		txtName = new Textbox();
		txtName.setWidth("100%");
		txtName.addEventListener(Events.ON_CHANGE, e -> {
			model.setName(txtName.getValue());
			if (Util.isEmpty(model.getMenuName(), true)) {
				model.setMenuName(txtName.getValue());
			}
			markDirty();
		});
		r1.appendChild(txtName);

		r1.appendChild(new Label(Msg.getElement(Env.getCtx(), "AD_Table_ID") + " *"));
		MLookup tableLookup = MLookupFactory.get(Env.getCtx(), form.getWindowNo(), 0,
				MColumn.getColumn_ID(MInfoWindow.Table_Name, MInfoWindow.COLUMNNAME_AD_Table_ID),
				DisplayType.TableDir);
		edTable = new WTableDirEditor(MInfoWindow.COLUMNNAME_AD_Table_ID, true, false, true, tableLookup);
		edTable.addValueChangeListener(this);
		r1.appendChild(edTable.getComponent());

		// Row 2: Primary Alias + EntityType + Active
		Row r2 = rows.newRow();
		r2.appendChild(new Label(tr("InfoWindowBuilder_PrimaryAlias", "Primary Alias")));
		txtPrimaryAlias = new Textbox();
		txtPrimaryAlias.setWidth("140px");
		txtPrimaryAlias.addEventListener(Events.ON_CHANGE, e -> {
			applyPrimaryAliasChange(txtPrimaryAlias.getValue());
			markDirty();
		});
		r2.appendChild(txtPrimaryAlias);

		r2.appendChild(new Label(Msg.getElement(Env.getCtx(), "EntityType")));
		Hlayout etBox = new Hlayout();
		etBox.setValign("middle");
		etBox.setSpacing("12px");
		cboEntityType = new Combobox();
		cboEntityType.setAutocomplete(true);
		cboEntityType.setWidth("200px");
		populateEntityTypes(cboEntityType);
		cboEntityType.addEventListener(Events.ON_SELECT, e -> {
			if (cboEntityType.getSelectedItem() != null) {
				model.setEntityType(cboEntityType.getSelectedItem().getValue());
				markDirty();
			}
		});
		etBox.appendChild(cboEntityType);
		chkActive = createCheckbox(Msg.getElement(Env.getCtx(), "IsActive"));
		chkActive.addEventListener(Events.ON_CHECK, e -> {
			model.setActive(chkActive.isChecked());
			markDirty();
		});
		etBox.appendChild(chkActive);
		r2.appendChild(etBox);

		// Row 3: Description + Help
		Row r3 = rows.newRow();
		r3.appendChild(new Label(Msg.getElement(Env.getCtx(), "Description")));
		txtDescription = new Textbox();
		txtDescription.setWidth("100%");
		txtDescription.addEventListener(Events.ON_CHANGE, e -> {
			model.setDescription(txtDescription.getValue());
			markDirty();
		});
		r3.appendChild(txtDescription);

		r3.appendChild(new Label(Msg.getElement(Env.getCtx(), "Help")));
		txtHelp = new Textbox();
		txtHelp.setWidth("100%");
		txtHelp.addEventListener(Events.ON_CHANGE, e -> {
			model.setHelp(txtHelp.getValue());
			markDirty();
		});
		r3.appendChild(txtHelp);

		basicsCard.appendChild(basicsGrid);
		layout.appendChild(basicsCard);

		// Section 2: Guided Table & FK Join Builder
		Div joinCard = createSectionCard(tr("InfoWindowBuilder_JoinBuilder", "Guided Table & Foreign-Key Join Builder"));
		Vlayout joinBox = new Vlayout();
		joinBox.setSpacing("8px");

		Hlayout joinToolbar = new Hlayout();
		joinToolbar.setValign("middle");
		joinToolbar.setSpacing("8px");
		cboSuggestedJoins = new Combobox();
		cboSuggestedJoins.setAutocomplete(true);
		cboSuggestedJoins.setWidth("420px");
		cboSuggestedJoins.setPlaceholder(tr("InfoWindowBuilder_SuggestedJoins", "Select a suggested FK join..."));
		joinToolbar.appendChild(cboSuggestedJoins);

		btnAddSuggestedJoin = new Button(tr("InfoWindowBuilder_AddFkJoin", "Add FK Join"));
		btnAddSuggestedJoin.addEventListener(Events.ON_CLICK, this);
		joinToolbar.appendChild(btnAddSuggestedJoin);

		btnAddCustomJoin = new Button(tr("InfoWindowBuilder_AddCustomJoin", "Add Custom Join"));
		btnAddCustomJoin.addEventListener(Events.ON_CLICK, this);
		joinToolbar.appendChild(btnAddCustomJoin);
		joinBox.appendChild(joinToolbar);

		lstJoins = new Listbox();
		lstJoins.setWidth("100%");
		lstJoins.setRows(4);
		ListHead jh = new ListHead();
		jh.appendChild(createListHeader(tr("InfoWindowBuilder_JoinType", "Join Type"), "150px"));
		jh.appendChild(createListHeader(Msg.getElement(Env.getCtx(), "AD_Table_ID"), "220px"));
		jh.appendChild(createListHeader(tr("InfoWindowBuilder_Alias", "Alias"), "90px"));
		jh.appendChild(new ListHeader(tr("InfoWindowBuilder_OnCondition", "ON Condition")));
		jh.appendChild(createListHeader("", "70px"));
		lstJoins.appendChild(jh);
		joinBox.appendChild(lstJoins);

		joinCard.appendChild(joinBox);
		layout.appendChild(joinCard);

		// Section 3: SQL Clauses
		Div sqlCard = createSectionCard(tr("InfoWindowBuilder_SqlClauses", "SQL Clauses"));
		Grid sqlGrid = GridFactory.newGridLayout();
		configureFormGrid(sqlGrid, "140px", "");
		Rows sqlRows = sqlGrid.newRows();

		// FROM clause
		Row sr1 = sqlRows.newRow();
		Vlayout fromLabelBox = new Vlayout();
		fromLabelBox.setSpacing("4px");
		fromLabelBox.appendChild(new Label(Msg.getElement(Env.getCtx(), "FromClause") + " *"));
		chkRawFrom = createCheckbox(tr("InfoWindowBuilder_EditRawSql", "Edit Raw SQL"));
		chkRawFrom.addEventListener(Events.ON_CHECK, e -> {
			model.setRawFromOverride(chkRawFrom.isChecked());
			txtFromClause.setReadonly(!model.isRawFromOverride());
			btnSyncTables.setVisible(model.isRawFromOverride());
			if (!model.isRawFromOverride()) {
				service.buildFromClause(Env.getCtx(), model);
				txtFromClause.setValue(model.getFromClause());
				refreshSuggestedJoins();
			}
			markDirty();
		});
		fromLabelBox.appendChild(chkRawFrom);
		btnSyncTables = new Button(tr("InfoWindowBuilder_SyncTables", "Refresh from SQL"));
		btnSyncTables.setTooltiptext(trTip("InfoWindowBuilder_SyncTables",
				"Scan the raw FROM clause to validate it and refresh suggested joins and available columns."));
		btnSyncTables.setVisible(false);
		btnSyncTables.addEventListener(Events.ON_CLICK, e -> {
			model.setFromClause(txtFromClause.getValue());
			refreshSuggestedJoins();
			runValidationAndShowStatus(true);
		});
		fromLabelBox.appendChild(btnSyncTables);
		sr1.appendChild(fromLabelBox);

		txtFromClause = new Textbox();
		txtFromClause.setRows(3);
		txtFromClause.setWidth("100%");
		txtFromClause.setSclass("iwb-sql-input");
		txtFromClause.addEventListener(Events.ON_CHANGE, e -> {
			model.setFromClause(txtFromClause.getValue());
			markDirty();
		});
		sr1.appendChild(txtFromClause);

		// WHERE clause
		Row sr2 = sqlRows.newRow();
		sr2.appendChild(new Label(Msg.getElement(Env.getCtx(), "WhereClause")));
		txtWhereClause = new Textbox();
		txtWhereClause.setRows(2);
		txtWhereClause.setWidth("100%");
		txtWhereClause.setSclass("iwb-sql-input");
		txtWhereClause.addEventListener(Events.ON_CHANGE, e -> {
			model.setWhereClause(txtWhereClause.getValue());
			markDirty();
		});
		sr2.appendChild(txtWhereClause);

		// ORDER BY + Other + Distinct
		Row sr3 = sqlRows.newRow();
		sr3.appendChild(new Label(Msg.getElement(Env.getCtx(), "OrderByClause")));
		Hlayout orderOtherBox = new Hlayout();
		orderOtherBox.setWidth("100%");
		orderOtherBox.setSpacing("8px");
		orderOtherBox.setValign("middle");
		txtOrderByClause = new Textbox();
		txtOrderByClause.setHflex("1");
		txtOrderByClause.setSclass("iwb-sql-input");
		txtOrderByClause.addEventListener(Events.ON_CHANGE, e -> {
			model.setOrderByClause(txtOrderByClause.getValue());
			markDirty();
		});
		orderOtherBox.appendChild(txtOrderByClause);
		orderOtherBox.appendChild(new Label(Msg.getElement(Env.getCtx(), "OtherClause")));
		txtOtherClause = new Textbox();
		txtOtherClause.setHflex("1");
		txtOtherClause.setSclass("iwb-sql-input");
		txtOtherClause.addEventListener(Events.ON_CHANGE, e -> {
			model.setOtherClause(txtOtherClause.getValue());
			markDirty();
		});
		orderOtherBox.appendChild(txtOtherClause);
		chkDistinct = createCheckbox(Msg.getElement(Env.getCtx(), "IsDistinct"));
		chkDistinct.addEventListener(Events.ON_CHECK, e -> {
			model.setDistinct(chkDistinct.isChecked());
			markDirty();
		});
		orderOtherBox.appendChild(chkDistinct);
		sr3.appendChild(orderOtherBox);

		// Inline validate bar
		Row sr4 = sqlRows.newRow();
		sr4.appendChild(new Label(""));
		Hlayout valBar = new Hlayout();
		valBar.setValign("middle");
		valBar.setSpacing("8px");
		btnValidateStep1 = new Button(tr("InfoWindowBuilder_ValidateSql", "Validate SQL"));
		btnValidateStep1.addEventListener(Events.ON_CLICK, this);
		valBar.appendChild(btnValidateStep1);
		lblStep1Validation = new Label("");
		valBar.appendChild(lblStep1Validation);
		sr4.appendChild(valBar);

		sqlCard.appendChild(sqlGrid);
		layout.appendChild(sqlCard);
	}

	private void refreshStep1UI() {
		updatingUI = true;
		try {
			boolean cust = model.isCustomizationMode();
			boolean tenantUnselected = isTenantSession() && !cust;
			txtName.setValue(model.getName());
			txtName.setReadonly(tenantUnselected);
			edTable.setValue(model.getAdTableId() > 0 ? model.getAdTableId() : null);
			edTable.setReadWrite(!cust && !tenantUnselected);
			txtPrimaryAlias.setValue(model.getPrimaryAlias());
			txtPrimaryAlias.setReadonly(tenantUnselected);
			selectComboByValue(cboEntityType, model.getEntityType());
			cboEntityType.setDisabled(cust || tenantUnselected);
			chkActive.setChecked(model.isActive());
			chkActive.setDisabled(tenantUnselected);
			String inheritHint = cust ? tr("InfoWindowBuilder_EmptyInheritsBase", "Empty inherits base value") : "";
			txtDescription.setValue(model.getDescription());
			txtDescription.setReadonly(tenantUnselected);
			txtDescription.setPlaceholder(inheritHint);
			txtHelp.setValue(model.getHelp());
			txtHelp.setReadonly(tenantUnselected);
			txtHelp.setPlaceholder(inheritHint);

			cboSuggestedJoins.setDisabled(tenantUnselected);
			btnAddSuggestedJoin.setDisabled(tenantUnselected);
			btnAddCustomJoin.setDisabled(tenantUnselected);

			chkRawFrom.setChecked(model.isRawFromOverride());
			chkRawFrom.setDisabled(tenantUnselected);
			txtFromClause.setReadonly(tenantUnselected || !model.isRawFromOverride());
			btnSyncTables.setVisible(!tenantUnselected && model.isRawFromOverride());
			txtFromClause.setValue(model.getFromClause());
			txtWhereClause.setValue(model.getWhereClause());
			txtWhereClause.setReadonly(cust || tenantUnselected);
			txtOrderByClause.setValue(model.getOrderByClause());
			txtOrderByClause.setReadonly(cust || tenantUnselected);
			txtOtherClause.setValue(model.getOtherClause());
			txtOtherClause.setReadonly(cust || tenantUnselected);
			chkDistinct.setChecked(model.isDistinct());
			chkDistinct.setDisabled(cust || tenantUnselected);
			btnValidateStep1.setDisabled(tenantUnselected);

			renderJoinsList();
			refreshSuggestedJoins();
		} finally {
			updatingUI = false;
		}
	}

	private void renderJoinsList() {
		lstJoins.getItems().clear();
		for (int i = 0; i < model.getJoins().size(); i++) {
			final int idx = i;
			JoinSpec join = model.getJoins().get(i);
			ListItem item = new ListItem();

			// Join type combobox
			ListCell cType = new ListCell();
			Combobox cboType = new Combobox();
			cboType.setAutocomplete(true);
			cboType.setWidth("135px");
			addComboItem(cboType, InfoWindowBuilderModel.JOIN_INNER, InfoWindowBuilderModel.JOIN_INNER);
			addComboItem(cboType, InfoWindowBuilderModel.JOIN_LEFT_OUTER, InfoWindowBuilderModel.JOIN_LEFT_OUTER);
			selectComboByValue(cboType, join.getJoinType());
			cboType.addEventListener(Events.ON_SELECT, e -> {
				if (cboType.getSelectedItem() != null) {
					join.setJoinType(cboType.getSelectedItem().getValue());
					rebuildFromIfGuided();
				}
			});
			cType.appendChild(cboType);
			item.appendChild(cType);

			// Target table
			ListCell cTable = new ListCell();
			Textbox txtTargetTable = new Textbox(join.getRightTableName());
			txtTargetTable.setWidth("95%");
			txtTargetTable.addEventListener(Events.ON_CHANGE, e -> {
				String tblName = txtTargetTable.getValue().trim();
				join.setRightTableName(tblName);
				MTable rt = MTable.get(Env.getCtx(), tblName);
				join.setRightTableId(rt != null ? rt.getAD_Table_ID() : 0);
				rebuildFromIfGuided();
			});
			cTable.appendChild(txtTargetTable);
			item.appendChild(cTable);

			// Alias
			ListCell cAlias = new ListCell();
			Textbox txtAlias = new Textbox(join.getRightAlias());
			txtAlias.setWidth("75px");
			txtAlias.addEventListener(Events.ON_CHANGE, e -> {
				applyJoinAliasChange(idx, join, join.getRightAlias(), txtAlias.getValue());
			});
			cAlias.appendChild(txtAlias);
			item.appendChild(cAlias);

			// ON condition
			ListCell cOn = new ListCell();
			Textbox txtOn = new Textbox(join.getEffectiveOnClause());
			txtOn.setWidth("98%");
			txtOn.setSclass("iwb-sql-input");
			txtOn.addEventListener(Events.ON_CHANGE, e -> {
				join.setCustomOnClause(txtOn.getValue().trim());
				rebuildFromIfGuided();
			});
			cOn.appendChild(txtOn);
			item.appendChild(cOn);

			// Remove button
			ListCell cDel = new ListCell();
			Button btnDel = new Button("X");
			btnDel.setTooltiptext(Msg.getMsg(Env.getCtx(), "Delete"));
			btnDel.addEventListener(Events.ON_CLICK, e -> {
				JoinSpec removed = model.getJoins().remove(idx);
				if (model.isCustomizationMode() && removed != null) {
					String removedAlias = !Util.isEmpty(removed.getRightAlias(), true)
							? removed.getRightAlias()
							: removed.getRightTableName();
					service.hideColumnsForAlias(model, removedAlias);
				}
				rebuildFromIfGuided();
				renderJoinsList();
			});
			cDel.appendChild(btnDel);
			item.appendChild(cDel);

			lstJoins.appendChild(item);
		}
	}

	private void refreshSuggestedJoins() {
		cboSuggestedJoins.getItems().clear();
		cboSuggestedJoins.setValue("");
		currentSuggestions = service.suggestForeignKeyJoins(Env.getCtx(), model);
		for (int i = 0; i < currentSuggestions.size(); i++) {
			JoinSuggestion s = currentSuggestions.get(i);
			Comboitem ci = new Comboitem(s.getDisplayLabel());
			ci.setValue(i);
			cboSuggestedJoins.appendChild(ci);
		}
		btnAddSuggestedJoin.setDisabled(currentSuggestions.isEmpty());
	}

	private void rebuildFromIfGuided() {
		if (!model.isRawFromOverride()) {
			service.buildFromClause(Env.getCtx(), model);
			txtFromClause.setValue(model.getFromClause());
		}
		refreshSuggestedJoins();
		markDirty();
	}

	private void applyPrimaryAliasChange(String rawNewAlias) {
		String newAlias = rawNewAlias != null ? rawNewAlias.trim() : "";
		String oldAlias = model.getPrimaryAlias() != null ? model.getPrimaryAlias().trim() : "";
		if (oldAlias.equals(newAlias)) {
			return;
		}
		String primaryTableName = model.getAdTableId() > 0 ? MTable.getTableName(Env.getCtx(), model.getAdTableId()) : "";
		String effectiveOld = !Util.isEmpty(oldAlias, true) ? oldAlias : primaryTableName;
		String effectiveNew = !Util.isEmpty(newAlias, true) ? newAlias : primaryTableName;

		model.setPrimaryAlias(newAlias);
		boolean collides = false;
		if (!Util.isEmpty(effectiveNew, true)) {
			for (JoinSpec join : model.getJoins()) {
				String jAlias = !Util.isEmpty(join.getRightAlias(), true)
						? join.getRightAlias().trim()
						: join.getRightTableName().trim();
				if (effectiveNew.equalsIgnoreCase(jAlias)) {
					collides = true;
					break;
				}
			}
		}
		if (!collides && !model.isRawFromOverride()) {
			int updated = service.renameAliasReferences(model, effectiveOld, effectiveNew);
			if (updated > 0) {
				refreshClauseFields();
				renderJoinsList();
			}
		}
		if (!model.isRawFromOverride()) {
			service.buildFromClause(Env.getCtx(), model);
			txtFromClause.setValue(model.getFromClause());
			refreshSuggestedJoins();
		}
	}

	private void applyJoinAliasChange(int joinIdx, JoinSpec join, String oldAlias, String rawNewAlias) {
		String newAlias = rawNewAlias != null ? rawNewAlias.trim() : "";
		String trimmedOld = oldAlias != null ? oldAlias.trim() : "";
		if (trimmedOld.equals(newAlias)) {
			return;
		}
		String effectiveOld = !Util.isEmpty(trimmedOld, true) ? trimmedOld : join.getRightTableName().trim();
		String effectiveNew = !Util.isEmpty(newAlias, true) ? newAlias : join.getRightTableName().trim();

		join.setRightAlias(newAlias);
		boolean collides = false;
		if (!Util.isEmpty(effectiveNew, true)) {
			String primaryTableName = model.getAdTableId() > 0 ? MTable.getTableName(Env.getCtx(), model.getAdTableId()) : "";
			String effectivePrimary = !Util.isEmpty(model.getPrimaryAlias(), true)
					? model.getPrimaryAlias().trim()
					: primaryTableName;
			if (effectiveNew.equalsIgnoreCase(effectivePrimary)) {
				collides = true;
			}
			for (int i = 0; i < model.getJoins().size() && !collides; i++) {
				if (i == joinIdx) {
					continue;
				}
				JoinSpec other = model.getJoins().get(i);
				String otherAlias = !Util.isEmpty(other.getRightAlias(), true)
						? other.getRightAlias().trim()
						: other.getRightTableName().trim();
				if (effectiveNew.equalsIgnoreCase(otherAlias)) {
					collides = true;
				}
			}
		}
		int updated = 0;
		if (!collides && !model.isRawFromOverride()) {
			updated = service.renameAliasReferences(model, effectiveOld, effectiveNew);
			if (updated > 0) {
				refreshClauseFields();
			}
		}
		rebuildFromIfGuided();
		if (updated > 0) {
			renderJoinsList();
		}
	}

	private void refreshClauseFields() {
		if (txtWhereClause != null) {
			txtWhereClause.setValue(model.getWhereClause());
		}
		if (txtOrderByClause != null) {
			txtOrderByClause.setValue(model.getOrderByClause());
		}
		if (txtOtherClause != null) {
			txtOtherClause.setValue(model.getOtherClause());
		}
	}

	// ---- Step 2: Columns & Criteria ----

	private void buildStep2Panel() {
		step2Panel = new Div();
		step2Panel.setSclass("iwb-step-panel");
		step2Panel.setWidth("100%");
		step2Panel.setHeight("100%");

		Borderlayout bl = new Borderlayout();
		bl.setWidth("100%");
		bl.setHeight("100%");
		step2Panel.appendChild(bl);

		// West: Available Columns Picker
		availableColsWest = new West();
		availableColsWest.setSize("290px");
		availableColsWest.setSplittable(true);
		availableColsWest.setCollapsible(true);
		availableColsWest.setTitle(tr("InfoWindowBuilder_AvailableColumns", "Available Columns"));
		bl.appendChild(availableColsWest);

		Vlayout westBox = new Vlayout();
		westBox.setSpacing("6px");
		westBox.setHeight("100%");
		westBox.setStyle("padding: 6px;");
		availableColsWest.appendChild(westBox);

		cboAvailTableFilter = new Combobox();
		cboAvailTableFilter.setAutocomplete(true);
		cboAvailTableFilter.setWidth("100%");
		cboAvailTableFilter.addEventListener(Events.ON_SELECT, e -> renderAvailableColumnsList());
		westBox.appendChild(cboAvailTableFilter);

		txtAvailSearch = new Textbox();
		txtAvailSearch.setWidth("100%");
		txtAvailSearch.setPlaceholder(tr("InfoWindowBuilder_FilterColumns", "Filter columns..."));
		txtAvailSearch.addEventListener(Events.ON_CHANGING, e -> {
			String val = e instanceof org.zkoss.zk.ui.event.InputEvent
					? ((org.zkoss.zk.ui.event.InputEvent) e).getValue()
					: txtAvailSearch.getValue();
			renderAvailableColumnsList(val);
		});
		westBox.appendChild(txtAvailSearch);

		lstAvailableCols = new Listbox();
		lstAvailableCols.setMultiple(true);
		lstAvailableCols.setCheckmark(true);
		lstAvailableCols.setVflex("1");
		lstAvailableCols.setWidth("100%");
		ListHead ah = new ListHead();
		ah.appendChild(new ListHeader(Msg.getElement(Env.getCtx(), "ColumnName")));
		lstAvailableCols.appendChild(ah);
		westBox.appendChild(lstAvailableCols);

		Hlayout westBtns1 = new Hlayout();
		westBtns1.setSpacing("4px");
		btnAddSelectedCols = new Button(tr("InfoWindowBuilder_AddSelected", "Add Selected"));
		btnAddSelectedCols.addEventListener(Events.ON_CLICK, this);
		btnAddCustomSqlCol = new Button(tr("InfoWindowBuilder_CustomSqlCol", "+ Custom SQL"));
		btnAddCustomSqlCol.addEventListener(Events.ON_CLICK, this);
		westBtns1.appendChild(btnAddSelectedCols);
		westBtns1.appendChild(btnAddCustomSqlCol);
		westBox.appendChild(westBtns1);

		Hlayout westBtns2 = new Hlayout();
		westBtns2.setSpacing("4px");
		btnSeedSmartDefaults = new Button(tr("InfoWindowBuilder_SmartDefaults", "Smart Defaults"));
		btnSeedSmartDefaults.addEventListener(Events.ON_CLICK, this);
		btnAddAllNonAudit = new Button(tr("InfoWindowBuilder_AddAllNonAudit", "Add All"));
		btnAddAllNonAudit.addEventListener(Events.ON_CLICK, this);
		westBtns2.appendChild(btnSeedSmartDefaults);
		westBtns2.appendChild(btnAddAllNonAudit);
		westBox.appendChild(westBtns2);

		// Center: Configured Columns Grid
		Center center = new Center();
		center.setBorder("none");
		bl.appendChild(center);

		Vlayout centerBox = new Vlayout();
		centerBox.setSpacing("6px");
		centerBox.setHeight("100%");
		centerBox.setStyle("padding: 6px;");
		center.appendChild(centerBox);

		Hlayout reorderBar = new Hlayout();
		reorderBar.setValign("middle");
		reorderBar.setSpacing("6px");
		Label lblCfgTitle = new Label(tr("InfoWindowBuilder_ConfiguredColumns", "Configured Columns (drag or use arrows to reorder)"));
		lblCfgTitle.setSclass("iwb-section-subtitle");
		reorderBar.appendChild(lblCfgTitle);
		btnMoveColUp = new Button("\u2191");
		btnMoveColUp.setTooltiptext(tr("InfoWindowBuilder_MoveUp", "Move Up"));
		btnMoveColUp.addEventListener(Events.ON_CLICK, this);
		btnMoveColDown = new Button("\u2193");
		btnMoveColDown.setTooltiptext(tr("InfoWindowBuilder_MoveDown", "Move Down"));
		btnMoveColDown.addEventListener(Events.ON_CLICK, this);
		reorderBar.appendChild(btnMoveColUp);
		reorderBar.appendChild(btnMoveColDown);
		centerBox.appendChild(reorderBar);

		lstConfiguredCols = new Listbox();
		lstConfiguredCols.setVflex("1");
		lstConfiguredCols.setWidth("100%");
		lstConfiguredCols.addEventListener(Events.ON_SELECT, e -> {
			ListItem sel = lstConfiguredCols.getSelectedItem();
			if (sel != null && sel.getValue() instanceof InfoColumnSpec) {
				selectedColumnSpec = sel.getValue();
				renderInspector();
			}
		});
		ListHead ch = new ListHead();
		ch.setSizable(true);
		ch.appendChild(createListHeader(Msg.getElement(Env.getCtx(), "Name"), "150px"));
		ch.appendChild(createListHeader(tr("InfoWindowBuilder_SelectExpr", "Select Clause"), "160px"));
		ch.appendChild(createListHeader(tr("InfoWindowBuilder_Disp", "Disp"), "48px", Msg.getElement(Env.getCtx(), "IsDisplayed")));
		ch.appendChild(createListHeader(tr("InfoWindowBuilder_Crit", "Crit"), "48px", Msg.getElement(Env.getCtx(), "IsQueryCriteria")));
		ch.appendChild(createListHeader(tr("InfoWindowBuilder_Ident", "Ident"), "48px", Msg.getElement(Env.getCtx(), "IsIdentifier")));
		ch.appendChild(createListHeader(tr("InfoWindowBuilder_Range", "Range"), "52px", Msg.getElement(Env.getCtx(), "IsRange")));
		ch.appendChild(createListHeader(Msg.getElement(Env.getCtx(), "QueryOperator"), "90px"));
		ch.appendChild(createListHeader(Msg.getElement(Env.getCtx(), "QueryFunction"), "85px"));
		ch.appendChild(createListHeader(tr("InfoWindowBuilder_SelSeq", "Sel#"), "60px", Msg.getElement(Env.getCtx(), "SeqNoSelection")));
		ch.appendChild(createListHeader(tr("InfoWindowBuilder_RO", "RO"), "44px", Msg.getElement(Env.getCtx(), "IsReadOnly")));
		ch.appendChild(createListHeader("", "46px"));
		lstConfiguredCols.appendChild(ch);
		centerBox.appendChild(lstConfiguredCols);

		// East: Collapsible Advanced Column Properties Inspector
		inspectorEast = new East();
		inspectorEast.setSize("320px");
		inspectorEast.setSplittable(true);
		inspectorEast.setCollapsible(true);
		inspectorEast.setTitle(tr("InfoWindowBuilder_ColumnProperties", "Column Properties"));
		inspectorEast.setAutoscroll(true);
		bl.appendChild(inspectorEast);

		inspectorContent = new Div();
		inspectorContent.setStyle("padding: 8px;");
		inspectorEast.appendChild(inspectorContent);
	}

	private void refreshStep2UI() {
		boolean cust = model.isCustomizationMode();
		if (availableColsWest != null) {
			availableColsWest.setVisible(!cust);
		}
		if (!cust) {
			populateAvailableTableFilter();
			renderAvailableColumnsList();
		}
		renderConfiguredColumnsList();
		if (selectedColumnSpec == null && !model.getColumns().isEmpty()) {
			selectedColumnSpec = model.getColumns().get(0);
		}
		renderInspector();
	}

	private void populateAvailableTableFilter() {
		cboAvailTableFilter.getItems().clear();
		addComboItem(cboAvailTableFilter, tr("InfoWindowBuilder_AllTables", "All Tables"), "");
		List<TableColumnsGroup> groups = service.getAvailableTableColumns(Env.getCtx(), model);
		for (TableColumnsGroup g : groups) {
			addComboItem(cboAvailTableFilter, g.getAlias() + " (" + g.getTable().getTableName() + ")", g.getAlias());
		}
		cboAvailTableFilter.setSelectedIndex(0);
	}

	private void renderAvailableColumnsList() {
		renderAvailableColumnsList(txtAvailSearch != null ? txtAvailSearch.getValue() : "");
	}

	private void renderAvailableColumnsList(String filterText) {
		lstAvailableCols.getItems().clear();
		Object selectedAliasObj = cboAvailTableFilter.getSelectedItem() != null
				? cboAvailTableFilter.getSelectedItem().getValue()
				: null;
		String selectedAlias = selectedAliasObj != null ? selectedAliasObj.toString() : "";
		String q = filterText != null ? filterText.trim().toLowerCase(Locale.ROOT) : "";

		List<TableColumnsGroup> groups = service.getAvailableTableColumns(Env.getCtx(), model);
		for (TableColumnsGroup g : groups) {
			if (!Util.isEmpty(selectedAlias, true) && !selectedAlias.equalsIgnoreCase(g.getAlias())) {
				continue;
			}
			for (MColumn col : g.getColumns()) {
				String label = g.getAlias() + "." + col.getColumnName() + " — " + col.getName();
				if (!Util.isEmpty(q, true) && !label.toLowerCase(Locale.ROOT).contains(q)) {
					continue;
				}
				ListItem item = new ListItem();
				item.setValue(new Object[] { g.getTable(), g.getAlias(), col });
				item.appendChild(new ListCell(label));
				lstAvailableCols.appendChild(item);
			}
		}
	}

	private void renderConfiguredColumnsList() {
		lstConfiguredCols.getItems().clear();
		renumberColumnSequences();

		for (int i = 0; i < model.getColumns().size(); i++) {
			final int idx = i;
			InfoColumnSpec spec = model.getColumns().get(i);
			ListItem item = new ListItem();
			item.setValue(spec);
			item.setDraggable("iwb-col");
			item.setDroppable("iwb-col");
			item.addEventListener(Events.ON_DROP, e -> handleColumnDrop((DropEvent) e, spec));

			// Name
			ListCell cName = new ListCell();
			Textbox tName = new Textbox(spec.getName());
			tName.setWidth("98%");
			tName.addEventListener(Events.ON_CHANGE, e -> {
				spec.setName(tName.getValue());
				markDirty();
			});
			cName.appendChild(tName);
			item.appendChild(cName);

			// SelectClause (read-only summary; editable in inspector)
			ListCell cSel = new ListCell(spec.getSelectClause());
			cSel.setTooltiptext(spec.getSelectClause());
			item.appendChild(cSel);

			// Displayed
			ListCell cDisp = new ListCell();
			Checkbox cbDisp = new Checkbox();
			cbDisp.setChecked(spec.isDisplayed());
			cbDisp.addEventListener(Events.ON_CHECK, e -> {
				spec.setDisplayed(cbDisp.isChecked());
				markDirty();
			});
			cDisp.appendChild(cbDisp);
			item.appendChild(cDisp);

			// Query Criteria
			ListCell cCrit = new ListCell();
			Checkbox cbCrit = new Checkbox();
			cbCrit.setChecked(spec.isQueryCriteria());
			cbCrit.addEventListener(Events.ON_CHECK, e -> {
				spec.setQueryCriteria(cbCrit.isChecked());
				if (spec.isQueryCriteria() && spec.getSeqNoSelection() <= 0) {
					spec.setSeqNoSelection(nextSelectionSeqNo());
				}
				markDirty();
				renderConfiguredColumnsList();
			});
			cCrit.appendChild(cbCrit);
			item.appendChild(cCrit);

			// Identifier
			ListCell cIdent = new ListCell();
			Checkbox cbIdent = new Checkbox();
			cbIdent.setChecked(spec.isIdentifier());
			cbIdent.setDisabled(model.isCustomizationMode());
			cbIdent.addEventListener(Events.ON_CHECK, e -> {
				spec.setIdentifier(cbIdent.isChecked());
				markDirty();
			});
			cIdent.appendChild(cbIdent);
			item.appendChild(cIdent);

			// Range
			ListCell cRange = new ListCell();
			Checkbox cbRange = new Checkbox();
			cbRange.setChecked(spec.isRange());
			cbRange.setDisabled(model.isCustomizationMode() || !spec.isQueryCriteria() || !spec.isRangeSupported());
			cbRange.addEventListener(Events.ON_CHECK, e -> {
				spec.setRange(cbRange.isChecked());
				markDirty();
			});
			cRange.appendChild(cbRange);
			item.appendChild(cRange);

			// Query Operator
			ListCell cOp = new ListCell();
			Combobox cbOp = new Combobox();
			cbOp.setAutocomplete(true);
			cbOp.setWidth("82px");
			cbOp.setDisabled(!spec.isQueryCriteria());
			for (String op : QUERY_OPERATORS) {
				addComboItem(cbOp, op, op);
			}
			selectComboByValue(cbOp, spec.getQueryOperator());
			cbOp.addEventListener(Events.ON_SELECT, e -> {
				if (cbOp.getSelectedItem() != null) {
					spec.setQueryOperator(cbOp.getSelectedItem().getValue());
					if (!spec.isRangeSupported()) {
						spec.setRange(false);
					}
					cbRange.setChecked(spec.isRange());
					cbRange.setDisabled(model.isCustomizationMode() || !spec.isQueryCriteria() || !spec.isRangeSupported());
					markDirty();
				}
			});
			cOp.appendChild(cbOp);
			item.appendChild(cOp);

			// Query Function
			ListCell cFn = new ListCell();
			Combobox cbFn = new Combobox();
			cbFn.setWidth("78px");
			cbFn.setDisabled(!spec.isQueryCriteria());
			for (String fn : QUERY_FUNCTIONS) {
				addComboItem(cbFn, fn, fn);
			}
			cbFn.setValue(spec.getQueryFunction());
			cbFn.addEventListener(Events.ON_CHANGE, e -> {
				spec.setQueryFunction(cbFn.getValue());
				markDirty();
			});
			cFn.appendChild(cbFn);
			item.appendChild(cFn);

			// Selection SeqNo
			ListCell cSelSeq = new ListCell();
			Intbox ibSelSeq = new Intbox(spec.getSeqNoSelection());
			ibSelSeq.setWidth("50px");
			ibSelSeq.setDisabled(!spec.isQueryCriteria());
			ibSelSeq.addEventListener(Events.ON_CHANGE, e -> {
				spec.setSeqNoSelection(ibSelSeq.getValue() != null ? ibSelSeq.getValue() : 0);
				markDirty();
			});
			cSelSeq.appendChild(ibSelSeq);
			item.appendChild(cSelSeq);

			// ReadOnly
			ListCell cRo = new ListCell();
			Checkbox cbRo = new Checkbox();
			cbRo.setChecked(spec.isReadOnly());
			cbRo.addEventListener(Events.ON_CHECK, e -> {
				spec.setReadOnly(cbRo.isChecked());
				markDirty();
			});
			cRo.appendChild(cbRo);
			item.appendChild(cRo);

			// Remove
			ListCell cDel = new ListCell();
			if (!model.isCustomizationMode()) {
				Button btnDel = new Button("X");
				btnDel.addEventListener(Events.ON_CLICK, e -> {
					model.getColumns().remove(idx);
					if (selectedColumnSpec == spec) {
						selectedColumnSpec = model.getColumns().isEmpty() ? null : model.getColumns().get(0);
					}
					markDirty();
					renderConfiguredColumnsList();
					renderInspector();
				});
				cDel.appendChild(btnDel);
			}
			item.appendChild(cDel);

			lstConfiguredCols.appendChild(item);
			if (spec == selectedColumnSpec) {
				lstConfiguredCols.setSelectedItem(item);
			}
		}
	}

	private void handleColumnDrop(DropEvent event, InfoColumnSpec targetSpec) {
		Component dragged = event.getDragged();
		if (!(dragged instanceof Listitem)) {
			return;
		}
		Object val = ((Listitem) dragged).getValue();
		if (!(val instanceof InfoColumnSpec) || val == targetSpec) {
			return;
		}
		InfoColumnSpec draggedSpec = (InfoColumnSpec) val;
		int fromIdx = model.getColumns().indexOf(draggedSpec);
		int toIdx = model.getColumns().indexOf(targetSpec);
		if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) {
			return;
		}
		model.getColumns().remove(fromIdx);
		model.getColumns().add(toIdx, draggedSpec);
		if (model.isCustomizationMode()) {
			updateSeqNoAfterMove(toIdx);
		}
		selectedColumnSpec = draggedSpec;
		markDirty();
		renderConfiguredColumnsList();
	}

	private void renderInspector() {
		inspectorContent.getChildren().clear();
		if (selectedColumnSpec == null) {
			inspectorContent.appendChild(new Label(tr("InfoWindowBuilder_SelectColumnHint", "Select a column to edit advanced properties.")));
			return;
		}

		InfoColumnSpec spec = selectedColumnSpec;
		boolean cust = model.isCustomizationMode();
		if (cust) {
			Hlayout custBar = new Hlayout();
			custBar.setSpacing("8px");
			custBar.setValign("middle");
			custBar.setStyle("margin-bottom: 6px;");
			Button btnResetCol = new Button(Msg.getMsg(Env.getCtx(), "Reset"));
			btnResetCol.setDisabled(!service.isColumnCustomized(model, spec));
			btnResetCol.addEventListener(Events.ON_CLICK, e -> {
				service.resetColumnToBase(model, spec);
				markDirty();
				renderConfiguredColumnsList();
				renderInspector();
			});
			custBar.appendChild(btnResetCol);
			inspectorContent.appendChild(custBar);
		}

		Grid grid = GridFactory.newGridLayout();
		configureFormGrid(grid, "120px", "");
		Rows rows = grid.newRows();

		// ColumnName
		addInspectorTextRow(rows, Msg.getElement(Env.getCtx(), "ColumnName"), spec.getColumnName(), cust, val -> {
			String oldName = spec.getColumnName();
			String newName = val != null ? val.trim() : "";
			spec.setColumnName(newName);
			updateLinkedColumnNameRefs(spec.getAdInfoColumnId(), oldName, newName);
			markDirty();
		});

		// SelectClause
		Row rSel = rows.newRow();
		rSel.appendChild(new Label(Msg.getElement(Env.getCtx(), "SelectClause")));
		Textbox tSel = new Textbox(spec.getSelectClause());
		tSel.setRows(2);
		tSel.setWidth("100%");
		tSel.setSclass("iwb-sql-input");
		tSel.setReadonly(cust);
		tSel.addEventListener(Events.ON_CHANGE, e -> {
			spec.setSelectClause(tSel.getValue());
			markDirty();
			renderConfiguredColumnsList();
		});
		rSel.appendChild(tSel);

		// AD_Reference_ID
		Row rRef = rows.newRow();
		rRef.appendChild(new Label(Msg.getElement(Env.getCtx(), "AD_Reference_ID")));
		Combobox cboRef = new Combobox();
		cboRef.setAutocomplete(true);
		cboRef.setWidth("100%");
		for (Map.Entry<Integer, String> entry : referenceNames.entrySet()) {
			addComboItem(cboRef, entry.getValue(), entry.getKey());
		}
		selectComboByValue(cboRef, spec.getAdReferenceId());
		cboRef.addEventListener(Events.ON_SELECT, e -> {
			if (cboRef.getSelectedItem() != null) {
				spec.setAdReferenceId((Integer) cboRef.getSelectedItem().getValue());
				markDirty();
				renderConfiguredColumnsList();
			}
		});
		rRef.appendChild(cboRef);

		// AD_Element_ID
		if (!cust) {
			addInspectorLookupRow(rows, Msg.getElement(Env.getCtx(), "AD_Element_ID"),
					MColumn.getColumn_ID(X_AD_InfoColumn.Table_Name, X_AD_InfoColumn.COLUMNNAME_AD_Element_ID),
					DisplayType.Search, spec.getAdElementId(), id -> {
						spec.setAdElementId(id);
						markDirty();
					});
		}

		// AD_Reference_Value_ID
		addInspectorLookupRow(rows, Msg.getElement(Env.getCtx(), "AD_Reference_Value_ID"),
				MColumn.getColumn_ID(X_AD_InfoColumn.Table_Name, X_AD_InfoColumn.COLUMNNAME_AD_Reference_Value_ID),
				DisplayType.Table, spec.getAdReferenceValueId(), id -> {
					spec.setAdReferenceValueId(id);
					markDirty();
				});

		// AD_Val_Rule_ID
		addInspectorLookupRow(rows, Msg.getElement(Env.getCtx(), "AD_Val_Rule_ID"),
				MColumn.getColumn_ID(X_AD_InfoColumn.Table_Name, X_AD_InfoColumn.COLUMNNAME_AD_Val_Rule_ID),
				DisplayType.TableDir, spec.getAdValRuleId(), id -> {
					spec.setAdValRuleId(id);
					markDirty();
				});

		// AD_FieldStyle_ID
		addInspectorLookupRow(rows, Msg.getElement(Env.getCtx(), "AD_FieldStyle_ID"),
				MColumn.getColumn_ID(X_AD_InfoColumn.Table_Name, X_AD_InfoColumn.COLUMNNAME_AD_FieldStyle_ID),
				DisplayType.Table, spec.getAdFieldStyleId(), id -> {
					spec.setAdFieldStyleId(id);
					markDirty();
				});

		// Boolean flags
		if (!cust) {
			addInspectorCheckboxRow(rows, Msg.getElement(Env.getCtx(), "IsKey"), spec.isKey(), b -> {
				spec.setKey(b);
				markDirty();
			});
		}
		addInspectorCheckboxRow(rows, Msg.getElement(Env.getCtx(), "IsMandatory"), spec.isMandatory(), b -> {
			spec.setMandatory(b);
			markDirty();
		});
		addInspectorCheckboxRow(rows, Msg.getElement(Env.getCtx(), "IsQueryAfterChange"), spec.isQueryAfterChange(), b -> {
			spec.setQueryAfterChange(b);
			markDirty();
		});
		addInspectorCheckboxRow(rows, Msg.getElement(Env.getCtx(), "IsAutocomplete"), spec.isAutocomplete(), b -> {
			spec.setAutocomplete(b);
			markDirty();
		});
		if (!cust) {
			addInspectorCheckboxRow(rows, Msg.getElement(Env.getCtx(), "IsCentrallyMaintained"), spec.isCentrallyMaintained(), b -> {
				spec.setCentrallyMaintained(b);
				markDirty();
			});
			addInspectorCheckboxRow(rows, Msg.getElement(Env.getCtx(), "IsActive"), spec.isActive(), b -> {
				spec.setActive(b);
				markDirty();
			});
		}

		// Strings: Defaults, Placeholders, DisplayLogic, InputFieldValidation, Description, Help
		addInspectorTextRow(rows, Msg.getElement(Env.getCtx(), "DefaultValue"), spec.getDefaultValue(), v -> {
			spec.setDefaultValue(v);
			markDirty();
		});
		if (!cust) {
			addInspectorTextRow(rows, Msg.getElement(Env.getCtx(), "DefaultValue2"), spec.getDefaultValue2(), v -> {
				spec.setDefaultValue2(v);
				markDirty();
			});
		}
		addInspectorTextRow(rows, Msg.getElement(Env.getCtx(), "Placeholder"), spec.getPlaceholder(), v -> {
			spec.setPlaceholder(v);
			markDirty();
		});
		if (!cust) {
			addInspectorTextRow(rows, Msg.getElement(Env.getCtx(), "Placeholder2"), spec.getPlaceholder2(), v -> {
				spec.setPlaceholder2(v);
				markDirty();
			});
		}
		addInspectorTextRow(rows, Msg.getElement(Env.getCtx(), "DisplayLogic"), spec.getDisplayLogic(), v -> {
			spec.setDisplayLogic(v);
			markDirty();
		});
		addInspectorTextRow(rows, Msg.getElement(Env.getCtx(), "InputFieldValidation"), spec.getInputFieldValidation(), v -> {
			spec.setInputFieldValidation(v);
			markDirty();
		});
		addInspectorTextRow(rows, Msg.getElement(Env.getCtx(), "Description"), spec.getDescription(), v -> {
			spec.setDescription(v);
			markDirty();
		});
		addInspectorTextRow(rows, Msg.getElement(Env.getCtx(), "Help"), spec.getHelp(), v -> {
			spec.setHelp(v);
			markDirty();
		});

		inspectorContent.appendChild(grid);
	}

	// ---- Step 3: Options & Extras ----

	private void buildStep3Panel() {
		step3Panel = new Div();
		step3Panel.setSclass("iwb-step-panel");
		step3Panel.setWidth("100%");
		step3Panel.setHeight("100%");

		Tabbox tabbox = new Tabbox();
		tabbox.setWidth("100%");
		tabbox.setHeight("100%");
		step3Panel.appendChild(tabbox);

		Tabs tabs = new Tabs();
		tabs.appendChild(new Tab(tr("InfoWindowBuilder_TabDisplayZoom", "Display & Zoom")));
		tabMenu = new Tab(Msg.getElement(Env.getCtx(), "AD_Menu_ID"));
		tabs.appendChild(tabMenu);
		tabProcesses = new Tab(tr("InfoWindowBuilder_TabProcesses", "Processes"));
		tabs.appendChild(tabProcesses);
		tabs.appendChild(new Tab(tr("InfoWindowBuilder_TabRelated", "Related Info")));
		tabbox.appendChild(tabs);

		Tabpanels panels = new Tabpanels();
		tabbox.appendChild(panels);

		// Sub-tab 1: Display & Zoom
		Tabpanel tpDisplay = new Tabpanel();
		tpDisplay.setStyle("padding: 12px;");
		Grid dg = GridFactory.newGridLayout();
		configureFormGrid(dg, "140px", "", "140px", "");
		Rows dr = dg.newRows();

		Row dr1 = dr.newRow();
		dr1.appendChild(new Label(Msg.getElement(Env.getCtx(), "AD_Window_ID")));
		MLookup winLookup = MLookupFactory.get(Env.getCtx(), form.getWindowNo(), 0,
				MColumn.getColumn_ID(MInfoWindow.Table_Name, MInfoWindow.COLUMNNAME_AD_Window_ID),
				DisplayType.TableDir);
		edWindow = new WTableDirEditor(MInfoWindow.COLUMNNAME_AD_Window_ID, false, false, true, winLookup);
		edWindow.addValueChangeListener(e -> {
			model.setAdWindowId(toInt(e.getNewValue()));
			markDirty();
		});
		dr1.appendChild(edWindow.getComponent());

		dr1.appendChild(new Label(Msg.getElement(Env.getCtx(), "PO_Window_ID")));
		MLookup poWinLookup = MLookupFactory.get(Env.getCtx(), form.getWindowNo(), 0,
				MColumn.getColumn_ID(MInfoWindow.Table_Name, MInfoWindow.COLUMNNAME_PO_Window_ID),
				DisplayType.Table);
		edPoWindow = new WTableDirEditor(MInfoWindow.COLUMNNAME_PO_Window_ID, false, false, true, poWinLookup);
		edPoWindow.addValueChangeListener(e -> {
			model.setPoWindowId(toInt(e.getNewValue()));
			markDirty();
		});
		dr1.appendChild(edPoWindow.getComponent());

		Row dr2 = dr.newRow();
		dr2.appendChild(new Label(Msg.getElement(Env.getCtx(), "PagingSize")));
		intPagingSize = new Intbox();
		intPagingSize.setWidth("120px");
		intPagingSize.addEventListener(Events.ON_CHANGE, e -> {
			model.setPagingSize(intPagingSize.getValue() != null ? intPagingSize.getValue() : 0);
			markDirty();
		});
		dr2.appendChild(intPagingSize);

		dr2.appendChild(new Label(Msg.getElement(Env.getCtx(), "MaxQueryRecords")));
		intMaxQueryRecords = new Intbox();
		intMaxQueryRecords.setWidth("120px");
		intMaxQueryRecords.addEventListener(Events.ON_CHANGE, e -> {
			model.setMaxQueryRecords(intMaxQueryRecords.getValue() != null ? intMaxQueryRecords.getValue() : 0);
			markDirty();
		});
		dr2.appendChild(intMaxQueryRecords);

		Row dr3 = dr.newRow();
		dr3.appendChild(new Label(Msg.getElement(Env.getCtx(), "SeqNo")));
		intSeqNo = new Intbox();
		intSeqNo.setWidth("120px");
		intSeqNo.addEventListener(Events.ON_CHANGE, e -> {
			model.setSeqNo(intSeqNo.getValue() != null ? intSeqNo.getValue() : 0);
			markDirty();
		});
		dr3.appendChild(intSeqNo);

		dr3.appendChild(new Label(Msg.getElement(Env.getCtx(), "ImageURL")));
		txtImageUrl = new Textbox();
		txtImageUrl.setWidth("100%");
		txtImageUrl.addEventListener(Events.ON_CHANGE, e -> {
			model.setImageUrl(txtImageUrl.getValue());
			markDirty();
		});
		dr3.appendChild(txtImageUrl);

		Row dr4 = dr.newRow();
		dr4.appendChild(new Label(Msg.getElement(Env.getCtx(), "AD_CtxHelp_ID")));
		MLookup ctxHelpLookup = MLookupFactory.get(Env.getCtx(), form.getWindowNo(), 0,
				MColumn.getColumn_ID(MInfoWindow.Table_Name, MInfoWindow.COLUMNNAME_AD_CtxHelp_ID),
				DisplayType.TableDir);
		edCtxHelp = new WTableDirEditor(MInfoWindow.COLUMNNAME_AD_CtxHelp_ID, false, false, true, ctxHelpLookup);
		edCtxHelp.addValueChangeListener(e -> {
			model.setAdCtxHelpId(toInt(e.getNewValue()));
			markDirty();
		});
		dr4.appendChild(edCtxHelp.getComponent());

		Hlayout flagsBox = new Hlayout();
		flagsBox.setSpacing("12px");
		chkIsDefault = createCheckbox(Msg.getElement(Env.getCtx(), "IsDefault"));
		chkIsDefault.addEventListener(Events.ON_CHECK, e -> {
			model.setDefault(chkIsDefault.isChecked());
			markDirty();
		});
		chkShowInDashboard = createCheckbox(Msg.getElement(Env.getCtx(), "IsShowInDashboard"));
		chkShowInDashboard.addEventListener(Events.ON_CHECK, e -> {
			model.setShowInDashboard(chkShowInDashboard.isChecked());
			markDirty();
		});
		chkLoadPageNum = createCheckbox(Msg.getElement(Env.getCtx(), "isLoadPageNum"));
		chkLoadPageNum.addEventListener(Events.ON_CHECK, e -> {
			model.setLoadPageNum(chkLoadPageNum.isChecked());
			markDirty();
		});
		flagsBox.appendChild(chkIsDefault);
		flagsBox.appendChild(chkShowInDashboard);
		flagsBox.appendChild(chkLoadPageNum);
		dr4.appendChild(new Label(""));
		dr4.appendChild(flagsBox);

		tpDisplay.appendChild(dg);
		panels.appendChild(tpDisplay);

		// Sub-tab 2: Menu
		Tabpanel tpMenu = new Tabpanel();
		tpMenu.setStyle("padding: 12px;");
		Grid mg = GridFactory.newGridLayout();
		configureFormGrid(mg, "150px", "");
		mg.setWidth("600px");
		Rows mr = mg.newRows();

		Row mr1 = mr.newRow();
		mr1.appendChild(new Label(""));
		chkCreateMenu = createCheckbox(tr("InfoWindowBuilder_CreateMenu", "Create / Maintain Application Menu Item"));
		chkCreateMenu.addEventListener(Events.ON_CHECK, e -> {
			model.setCreateMenu(chkCreateMenu.isChecked());
			txtMenuName.setDisabled(!model.isCreateMenu());
			cboParentMenu.setDisabled(!model.isCreateMenu());
			markDirty();
		});
		mr1.appendChild(chkCreateMenu);

		Row mr2 = mr.newRow();
		mr2.appendChild(new Label(tr("InfoWindowBuilder_MenuName", "Menu Name")));
		txtMenuName = new Textbox();
		txtMenuName.setWidth("100%");
		txtMenuName.addEventListener(Events.ON_CHANGE, e -> {
			model.setMenuName(txtMenuName.getValue());
			markDirty();
		});
		mr2.appendChild(txtMenuName);

		Row mr3 = mr.newRow();
		mr3.appendChild(new Label(tr("InfoWindowBuilder_ParentMenuFolder", "Parent Menu Folder")));
		cboParentMenu = new Combobox();
		cboParentMenu.setAutocomplete(true);
		cboParentMenu.setWidth("100%");
		cboParentMenu.addEventListener(Events.ON_SELECT, e -> {
			if (cboParentMenu.getSelectedItem() != null) {
				model.setParentMenuId((Integer) cboParentMenu.getSelectedItem().getValue());
				markDirty();
			}
		});
		mr3.appendChild(cboParentMenu);

		tpMenu.appendChild(mg);
		panels.appendChild(tpMenu);

		// Sub-tab 3: Processes (AD_InfoProcess)
		Tabpanel tpProc = new Tabpanel();
		tpProc.setStyle("padding: 12px;");
		Vlayout procBox = new Vlayout();
		procBox.setSpacing("8px");
		procBox.setHeight("100%");
		btnAddProcess = new Button(tr("InfoWindowBuilder_AddProcess", "+ Add Process"));
		btnAddProcess.addEventListener(Events.ON_CLICK, this);
		procBox.appendChild(btnAddProcess);

		lstProcesses = new Listbox();
		lstProcesses.setWidth("100%");
		lstProcesses.setVflex("1");
		ListHead ph = new ListHead();
		ph.appendChild(createListHeader(Msg.getElement(Env.getCtx(), "AD_Process_ID"), "240px"));
		ph.appendChild(createListHeader(Msg.getElement(Env.getCtx(), "LayoutType"), "120px"));
		ph.appendChild(createListHeader(Msg.getElement(Env.getCtx(), "SeqNo"), "70px"));
		ph.appendChild(createListHeader(Msg.getElement(Env.getCtx(), "AD_InfoColumn_ID"), "160px"));
		ph.appendChild(new ListHeader(Msg.getElement(Env.getCtx(), "DisplayLogic")));
		ph.appendChild(createListHeader("", "60px"));
		lstProcesses.appendChild(ph);
		procBox.appendChild(lstProcesses);
		tpProc.appendChild(procBox);
		panels.appendChild(tpProc);

		// Sub-tab 4: Related Info (AD_InfoRelated)
		Tabpanel tpRel = new Tabpanel();
		tpRel.setStyle("padding: 12px;");
		Vlayout relBox = new Vlayout();
		relBox.setSpacing("8px");
		relBox.setHeight("100%");
		btnAddRelated = new Button(tr("InfoWindowBuilder_AddRelated", "+ Add Related Info"));
		btnAddRelated.addEventListener(Events.ON_CLICK, this);
		relBox.appendChild(btnAddRelated);

		lstRelated = new Listbox();
		lstRelated.setWidth("100%");
		lstRelated.setVflex("1");
		ListHead rh = new ListHead();
		rh.appendChild(createListHeader(Msg.getElement(Env.getCtx(), "RelatedInfo_ID"), "180px"));
		rh.appendChild(createListHeader(Msg.getElement(Env.getCtx(), "Name"), "140px"));
		rh.appendChild(createListHeader(Msg.getElement(Env.getCtx(), "RelatedColumn_ID"), "150px"));
		rh.appendChild(createListHeader(Msg.getElement(Env.getCtx(), "ParentRelatedColumn_ID"), "150px"));
		rh.appendChild(createListHeader(Msg.getElement(Env.getCtx(), "SeqNo"), "65px"));
		rh.appendChild(new ListHeader(Msg.getElement(Env.getCtx(), "DisplayLogic")));
		rh.appendChild(createListHeader("", "50px"));
		lstRelated.appendChild(rh);
		relBox.appendChild(lstRelated);
		tpRel.appendChild(relBox);
		panels.appendChild(tpRel);
	}

	private void refreshStep3UI() {
		updatingUI = true;
		try {
			boolean cust = model.isCustomizationMode();
			tabMenu.setVisible(!cust);
			tabProcesses.setVisible(!cust);
			btnAddRelated.setVisible(!cust);

			edWindow.setValue(model.getAdWindowId() > 0 ? model.getAdWindowId() : null);
			edPoWindow.setValue(model.getPoWindowId() > 0 ? model.getPoWindowId() : null);
			chkIsDefault.setChecked(model.isDefault());
			chkIsDefault.setDisabled(cust);
			chkShowInDashboard.setChecked(model.isShowInDashboard());
			chkLoadPageNum.setChecked(model.isLoadPageNum());
			chkLoadPageNum.setDisabled(cust);
			intPagingSize.setValue(model.getPagingSize());
			intPagingSize.setDisabled(cust);
			intMaxQueryRecords.setValue(model.getMaxQueryRecords());
			intMaxQueryRecords.setDisabled(cust);
			intSeqNo.setValue(model.getSeqNo());
			txtImageUrl.setValue(model.getImageUrl());
			edCtxHelp.setValue(model.getAdCtxHelpId() > 0 ? model.getAdCtxHelpId() : null);
			edCtxHelp.setReadWrite(!cust);

			if (!cust) {
				chkCreateMenu.setChecked(model.isCreateMenu());
				txtMenuName.setValue(!Util.isEmpty(model.getMenuName(), true) ? model.getMenuName() : model.getName());
				txtMenuName.setDisabled(!model.isCreateMenu());
				populateParentMenus();
				cboParentMenu.setDisabled(!model.isCreateMenu());
				renderProcessesList();
			}
			renderRelatedList();
		} finally {
			updatingUI = false;
		}
	}

	private void populateParentMenus() {
		cboParentMenu.getItems().clear();
		addComboItem(cboParentMenu, tr("InfoWindowBuilder_RootMenu", "(Root)"), 0);
		for (MMenu m : service.getSummaryMenus(Env.getCtx(), null)) {
			addComboItem(cboParentMenu, m.getName(), m.getAD_Menu_ID());
		}
		selectComboByValue(cboParentMenu, model.getParentMenuId());
	}

	private void renderProcessesList() {
		lstProcesses.getItems().clear();
		int clientId = Env.getAD_Client_ID(Env.getCtx());
		MRole role = MRole.getDefault();
		List<MProcess> activeProcs = new Query(Env.getCtx(), MProcess.Table_Name, "AD_Client_ID IN (0, ?)", null)
				.setParameters(clientId)
				.setOnlyActiveRecords(true)
				.setOrderBy("Name")
				.list();
		if (role != null) {
			activeProcs.removeIf(p -> !Boolean.TRUE.equals(role.getProcessAccess(p.getAD_Process_ID())));
		}

		for (int i = 0; i < model.getProcesses().size(); i++) {
			final int idx = i;
			InfoProcessSpec ps = model.getProcesses().get(i);
			ListItem item = new ListItem();

			// Process selector
			ListCell cProc = new ListCell();
			Combobox cboProc = new Combobox();
			cboProc.setAutocomplete(true);
			cboProc.setWidth("98%");
			for (MProcess p : activeProcs) {
				addComboItem(cboProc, p.getName(), p.getAD_Process_ID());
			}
			selectComboByValue(cboProc, ps.getAdProcessId());
			cboProc.addEventListener(Events.ON_CHANGE, e -> {
				if (cboProc.getSelectedItem() != null) {
					ps.setAdProcessId((Integer) cboProc.getSelectedItem().getValue());
					markDirty();
				}
			});
			cProc.appendChild(cboProc);
			item.appendChild(cProc);

			// LayoutType
			ListCell cLayout = new ListCell();
			Combobox cboLayout = new Combobox();
			cboLayout.setAutocomplete(true);
			cboLayout.setWidth("110px");
			addComboItem(cboLayout, "Button", MInfoProcess.LAYOUTTYPE_Button);
			addComboItem(cboLayout, "List", MInfoProcess.LAYOUTTYPE_List);
			addComboItem(cboLayout, "Menu", MInfoProcess.LAYOUTTYPE_Menu);
			selectComboByValue(cboLayout, ps.getLayoutType());
			cboLayout.addEventListener(Events.ON_SELECT, e -> {
				if (cboLayout.getSelectedItem() != null) {
					ps.setLayoutType(cboLayout.getSelectedItem().getValue());
					markDirty();
				}
			});
			cLayout.appendChild(cboLayout);
			item.appendChild(cLayout);

			// SeqNo
			ListCell cSeq = new ListCell();
			Intbox ibSeq = new Intbox(ps.getSeqNo());
			ibSeq.setWidth("55px");
			ibSeq.addEventListener(Events.ON_CHANGE, e -> {
				ps.setSeqNo(ibSeq.getValue() != null ? ibSeq.getValue() : 0);
				markDirty();
			});
			cSeq.appendChild(ibSeq);
			item.appendChild(cSeq);

			// Linked column
			ListCell cCol = new ListCell();
			Combobox cboCol = new Combobox();
			cboCol.setAutocomplete(true);
			cboCol.setWidth("98%");
			addComboItem(cboCol, "", "");
			for (InfoColumnSpec cs : model.getColumns()) {
				addComboItem(cboCol, cs.getColumnName(), cs.getColumnName());
			}
			selectComboByValue(cboCol, ps.getColumnNameRef());
			cboCol.addEventListener(Events.ON_SELECT, e -> {
				if (cboCol.getSelectedItem() != null) {
					ps.setColumnNameRef(cboCol.getSelectedItem().getValue());
					ps.setAdInfoColumnId(0);
					markDirty();
				}
			});
			cCol.appendChild(cboCol);
			item.appendChild(cCol);

			// DisplayLogic
			ListCell cLogic = new ListCell();
			Textbox tLogic = new Textbox(ps.getDisplayLogic());
			tLogic.setWidth("98%");
			tLogic.addEventListener(Events.ON_CHANGE, e -> {
				ps.setDisplayLogic(tLogic.getValue());
				markDirty();
			});
			cLogic.appendChild(tLogic);
			item.appendChild(cLogic);

			// Remove
			ListCell cDel = new ListCell();
			Button btnDel = new Button("X");
			btnDel.addEventListener(Events.ON_CLICK, e -> {
				model.getProcesses().remove(idx);
				markDirty();
				renderProcessesList();
			});
			cDel.appendChild(btnDel);
			item.appendChild(cDel);

			lstProcesses.appendChild(item);
		}
	}

	private void renderRelatedList() {
		lstRelated.getItems().clear();
		int clientId = Env.getAD_Client_ID(Env.getCtx());
		MRole role = MRole.getDefault();
		List<MInfoWindow> allInfoWins = new Query(Env.getCtx(), MInfoWindow.Table_Name, "IsValid='Y' AND AD_Client_ID IN (0, ?)", null)
				.setParameters(clientId)
				.setOnlyActiveRecords(true)
				.setOrderBy("Name")
				.list();
		if (role != null) {
			allInfoWins.removeIf(iw -> !Boolean.TRUE.equals(role.getInfoAccess(iw.getAD_InfoWindow_ID())));
		}

		boolean cust = model.isCustomizationMode();
		for (int i = 0; i < model.getRelatedInfos().size(); i++) {
			final int idx = i;
			InfoRelatedSpec rs = model.getRelatedInfos().get(i);
			ListItem item = new ListItem();

			// Related Info Window
			ListCell cInfo = new ListCell();
			Combobox cboInfo = new Combobox();
			cboInfo.setAutocomplete(true);
			cboInfo.setWidth("98%");
			cboInfo.setDisabled(cust);
			for (MInfoWindow iw : allInfoWins) {
				addComboItem(cboInfo, iw.getName(), iw.getAD_InfoWindow_ID());
			}
			selectComboByValue(cboInfo, rs.getRelatedInfoId());
			cInfo.appendChild(cboInfo);
			item.appendChild(cInfo);

			// Name
			ListCell cName = new ListCell();
			Textbox tName = new Textbox(rs.getName());
			tName.setWidth("98%");
			tName.addEventListener(Events.ON_CHANGE, e -> {
				rs.setName(tName.getValue());
				markDirty();
			});
			cName.appendChild(tName);
			item.appendChild(cName);

			// Related Column (dynamically populated from chosen RelatedInfo_ID)
			ListCell cRelCol = new ListCell();
			Combobox cboRelCol = new Combobox();
			cboRelCol.setAutocomplete(true);
			cboRelCol.setWidth("98%");
			cboRelCol.setDisabled(cust);
			populateRelatedInfoColumns(cboRelCol, rs.getRelatedInfoId(), rs.getRelatedColumnId());
			cboRelCol.addEventListener(Events.ON_SELECT, e -> {
				if (cboRelCol.getSelectedItem() != null) {
					rs.setRelatedColumnId((Integer) cboRelCol.getSelectedItem().getValue());
					markDirty();
				}
			});
			cRelCol.appendChild(cboRelCol);
			item.appendChild(cRelCol);

			cboInfo.addEventListener(Events.ON_SELECT, e -> {
				if (cboInfo.getSelectedItem() != null) {
					int relId = (Integer) cboInfo.getSelectedItem().getValue();
					rs.setRelatedInfoId(relId);
					if (Util.isEmpty(rs.getName(), true)) {
						rs.setName(cboInfo.getSelectedItem().getLabel());
						tName.setValue(rs.getName());
					}
					rs.setRelatedColumnId(0);
					populateRelatedInfoColumns(cboRelCol, relId, 0);
					markDirty();
				}
			});

			// Parent Related Column
			ListCell cParentCol = new ListCell();
			Combobox cboParentCol = new Combobox();
			cboParentCol.setAutocomplete(true);
			cboParentCol.setWidth("98%");
			cboParentCol.setDisabled(cust);
			addComboItem(cboParentCol, "", "");
			for (InfoColumnSpec cs : model.getColumns()) {
				addComboItem(cboParentCol, cs.getColumnName(), cs.getColumnName());
			}
			selectComboByValue(cboParentCol, rs.getParentColumnNameRef());
			cboParentCol.addEventListener(Events.ON_SELECT, e -> {
				if (cboParentCol.getSelectedItem() != null) {
					rs.setParentColumnNameRef(cboParentCol.getSelectedItem().getValue());
					rs.setParentRelatedColumnId(0);
					markDirty();
				}
			});
			cParentCol.appendChild(cboParentCol);
			item.appendChild(cParentCol);

			// SeqNo
			ListCell cSeq = new ListCell();
			Intbox ibSeq = new Intbox(rs.getSeqNo());
			ibSeq.setWidth("55px");
			ibSeq.addEventListener(Events.ON_CHANGE, e -> {
				rs.setSeqNo(ibSeq.getValue() != null ? ibSeq.getValue() : 0);
				markDirty();
			});
			cSeq.appendChild(ibSeq);
			item.appendChild(cSeq);

			// DisplayLogic
			ListCell cDispLogic = new ListCell();
			Textbox tDispLogic = new Textbox(rs.getDisplayLogic());
			tDispLogic.setWidth("98%");
			tDispLogic.setSclass("iwb-sql-input");
			tDispLogic.addEventListener(Events.ON_CHANGE, e -> {
				rs.setDisplayLogic(tDispLogic.getValue());
				markDirty();
			});
			cDispLogic.appendChild(tDispLogic);
			item.appendChild(cDispLogic);

			// Remove
			ListCell cDel = new ListCell();
			if (!cust) {
				Button btnDel = new Button("X");
				btnDel.addEventListener(Events.ON_CLICK, e -> {
					model.getRelatedInfos().remove(idx);
					markDirty();
					renderRelatedList();
				});
				cDel.appendChild(btnDel);
			}
			item.appendChild(cDel);

			lstRelated.appendChild(item);
		}
	}

	private void populateRelatedInfoColumns(Combobox combo, int relatedInfoId, int selectedColId) {
		combo.getItems().clear();
		if (relatedInfoId <= 0) {
			return;
		}
		List<MInfoColumn> cols = new Query(Env.getCtx(), MInfoColumn.Table_Name, "AD_InfoWindow_ID=? AND AD_Client_ID IN (0, ?)", null)
				.setParameters(relatedInfoId, Env.getAD_Client_ID(Env.getCtx()))
				.setOnlyActiveRecords(true)
				.setOrderBy("SeqNo, ColumnName")
				.list();
		for (MInfoColumn ic : cols) {
			addComboItem(combo, ic.getColumnName() + " (" + ic.getName() + ")", ic.getAD_InfoColumn_ID());
		}
		selectComboByValue(combo, selectedColId);
	}

	// ---- Step 4: Live Preview & Save ----

	private void buildStep4Panel() {
		step4Panel = new Div();
		step4Panel.setSclass("iwb-step-panel iwb-preview-step");
		step4Panel.setWidth("100%");
		step4Panel.setHeight("100%");

		Borderlayout bl = new Borderlayout();
		bl.setWidth("100%");
		bl.setHeight("100%");
		step4Panel.appendChild(bl);

		North north = new North();
		north.setBorder("none");
		bl.appendChild(north);

		Vlayout northBox = new Vlayout();
		northBox.setSpacing("6px");
		northBox.setWidth("100%");
		north.appendChild(northBox);

		// Preview toolbar
		Hlayout toolbar = new Hlayout();
		toolbar.setValign("middle");
		toolbar.setSpacing("10px");
		toolbar.setSclass("iwb-preview-toolbar");

		lblPreviewBadge = new Label("");
		toolbar.appendChild(lblPreviewBadge);

		chkShowSql = createCheckbox(tr("InfoWindowBuilder_ShowSql", "Show Generated SQL"));
		chkShowSql.addEventListener(Events.ON_CHECK, e -> {
			txtGeneratedSql.setVisible(chkShowSql.isChecked());
			bl.resize();
		});
		toolbar.appendChild(chkShowSql);

		northBox.appendChild(toolbar);

		lblPreviewError = new Label("");
		lblPreviewError.setSclass("iwb-error-msg");
		lblPreviewError.setVisible(false);
		northBox.appendChild(lblPreviewError);

		txtGeneratedSql = new Textbox();
		txtGeneratedSql.setRows(4);
		txtGeneratedSql.setReadonly(true);
		txtGeneratedSql.setWidth("100%");
		txtGeneratedSql.setSclass("iwb-sql-preview");
		txtGeneratedSql.setVisible(false);
		northBox.appendChild(txtGeneratedSql);

		Center center = new Center();
		center.setBorder("none");
		bl.appendChild(center);

		previewContainer = new Div();
		previewContainer.setSclass("iwb-preview-container");
		previewContainer.setWidth("100%");
		previewContainer.setHeight("100%");
		center.appendChild(previewContainer);
	}

	private void refreshStep4Preview() {
		previewContainer.getChildren().clear();
		activePreview = null;

		ValidationResult vr = service.validate(Env.getCtx(), model);
		txtGeneratedSql.setValue(vr.getGeneratedSql());

		if (!vr.isValid()) {
			lblPreviewBadge.setValue(tr("InfoWindowBuilder_InvalidSql", "Invalid SQL"));
			lblPreviewBadge.setSclass("iwb-badge-invalid");
			lblPreviewError.setValue(Msg.getMsg(Env.getCtx(), "Error") + ": " + vr.getErrorMessage());
			lblPreviewError.setVisible(true);
			return;
		}

		lblPreviewBadge.setValue(tr("InfoWindowBuilder_ValidSql", "SQL Valid"));
		lblPreviewBadge.setSclass("iwb-badge-valid");
		lblPreviewError.setVisible(false);

		try {
			TransientInfoWindow tiw = service.buildTransientInfoWindow(Env.getCtx(), model);
			activePreview = PreviewInfoWindow.create(form.getWindowNo(), tiw);
			if (activePreview.loadedOK()) {
				previewContainer.appendChild(activePreview);
				activePreview.executePreviewQuery();
				if (!Util.isEmpty(activePreview.getLastExecutedSql(), true)) {
					txtGeneratedSql.setValue(activePreview.getLastExecutedSql());
				}
			} else {
				lblPreviewBadge.setValue(Msg.getMsg(Env.getCtx(), "Error"));
				lblPreviewBadge.setSclass("iwb-badge-invalid");
				lblPreviewError.setValue(Msg.getMsg(Env.getCtx(), "Error") + ": "
						+ tr("InfoWindowBuilder_PreviewLoadFailed", "Failed to initialize Info Window preview."));
				lblPreviewError.setVisible(true);
			}
		} catch (Exception ex) {
			log.log(Level.WARNING, "Failed to render live preview", ex);
			lblPreviewBadge.setValue(Msg.getMsg(Env.getCtx(), "Error"));
			lblPreviewBadge.setSclass("iwb-badge-invalid");
			String detail = isTenantSession()
					? tr("InfoWindowBuilder_PreviewLoadFailed", "Failed to initialize Info Window preview.")
					: (!Util.isEmpty(ex.getMessage(), true) ? ex.getMessage() : ex.getClass().getSimpleName());
			lblPreviewError.setValue(Msg.getMsg(Env.getCtx(), "Error") + ": " + detail);
			lblPreviewError.setVisible(true);
		}
	}

	// ---- Events & Actions ----

	@Override
	public void onEvent(Event event) throws Exception {
		Component target = event.getTarget();
		if (target == btnBack && currentStep > STEP_BASICS) {
			switchStep(currentStep - 1);
		} else if (target == btnNext && currentStep < STEP_PREVIEW) {
			switchStep(currentStep + 1);
		} else if (target == btnValidateFooter || target == btnValidateStep1) {
			syncCurrentStepToModel();
			runValidationAndShowStatus(true);
		} else if (target == btnSave) {
			handleSave(false);
		} else if (target == btnSaveAndOpen) {
			handleSave(true);
		} else if (target == btnCancel) {
			handleCancel();
		} else if (target == btnNewInfoWindow) {
			confirmDiscardThen(this::resetToNewEmpty);
		} else if (target == cboOpenExisting && cboOpenExisting.getSelectedItem() != null) {
			int id = (Integer) cboOpenExisting.getSelectedItem().getValue();
			if (isTenantSession()) {
				if (id > 0 && id != model.getAdUserDefInfoId()) {
					confirmDiscardThen(() -> loadExistingUserDefInfo(id));
				}
			} else if (id > 0 && id != model.getAdInfoWindowId()) {
				confirmDiscardThen(() -> loadExistingInfoWindow(id));
			}
		} else if (target == btnAddSuggestedJoin) {
			handleAddSuggestedJoin();
		} else if (target == btnAddCustomJoin) {
			handleAddCustomJoin();
		} else if (target == btnAddSelectedCols) {
			handleAddSelectedColumns();
		} else if (target == btnSeedSmartDefaults) {
			handleSeedSmartDefaults();
		} else if (target == btnAddAllNonAudit) {
			handleAddAllNonAudit();
		} else if (target == btnAddCustomSqlCol) {
			handleAddCustomSqlColumn();
		} else if (target == btnMoveColUp) {
			moveSelectedColumn(-1);
		} else if (target == btnMoveColDown) {
			moveSelectedColumn(1);
		} else if (target == btnAddProcess) {
			InfoProcessSpec ps = new InfoProcessSpec();
			ps.setSeqNo((model.getProcesses().size() + 1) * 10);
			ps.setEntityType(model.getEntityType());
			model.getProcesses().add(ps);
			markDirty();
			renderProcessesList();
		} else if (target == btnAddRelated) {
			InfoRelatedSpec rs = new InfoRelatedSpec();
			rs.setSeqNo((model.getRelatedInfos().size() + 1) * 10);
			rs.setEntityType(model.getEntityType());
			model.getRelatedInfos().add(rs);
			markDirty();
			renderRelatedList();
		}
	}

	@Override
	public void valueChange(ValueChangeEvent evt) {
		if (updatingUI) {
			return;
		}
		if (MInfoWindow.COLUMNNAME_AD_Table_ID.equals(evt.getPropertyName())) {
			int newTableId = toInt(evt.getNewValue());
			if (newTableId > 0 && newTableId != model.getAdTableId()) {
				if (model.isNew()) {
					createNewForTable(newTableId);
					refreshStep1UI();
					updateStepperState();
				} else {
					model.setAdTableId(newTableId);
					markDirty();
					updateStepperState();
				}
			}
		}
	}

	private void handleAddSuggestedJoin() {
		if (cboSuggestedJoins.getSelectedItem() == null) {
			return;
		}
		int idx = (Integer) cboSuggestedJoins.getSelectedItem().getValue();
		if (idx < 0 || idx >= currentSuggestions.size()) {
			return;
		}
		JoinSuggestion s = currentSuggestions.get(idx);
		JoinSpec js = new JoinSpec();
		js.setJoinType(s.getRecommendedJoinType());
		js.setLeftAlias(s.getFromAlias());
		js.setLeftColumnName(s.getFromColumnName());
		js.setRightTableId(s.getTargetTableId());
		js.setRightTableName(s.getTargetTableName());
		js.setRightAlias(s.getSuggestedAlias());
		js.setRightColumnName(s.getTargetKeyColumnName());
		if (model.isRawFromOverride()) {
			model.setFromClause(txtFromClause.getValue());
			if (!service.parseFromClauseIntoModel(Env.getCtx(), model)) {
				Dialog.warn(form.getWindowNo(),
						tr("InfoWindowBuilder_CannotAddJoinToRawFrom",
								"Current raw FROM clause cannot be represented in guided mode. Keep editing in Raw SQL mode or adjust the FROM clause first."));
				return;
			}
		}
		model.getJoins().add(js);
		model.setRawFromOverride(false);
		chkRawFrom.setChecked(false);
		txtFromClause.setReadonly(true);
		btnSyncTables.setVisible(false);
		rebuildFromIfGuided();
		renderJoinsList();
	}

	private void handleAddCustomJoin() {
		JoinSpec js = new JoinSpec();
		js.setJoinType(InfoWindowBuilderModel.JOIN_LEFT_OUTER);
		js.setLeftAlias(model.getPrimaryAlias());
		js.setRightAlias("j" + (model.getJoins().size() + 1));
		model.getJoins().add(js);
		renderJoinsList();
		markDirty();
	}

	private void handleAddSelectedColumns() {
		int nextSeq = nextColumnSeqNo();
		int nextSel = nextSelectionSeqNo();
		boolean added = false;
		for (Listitem li : lstAvailableCols.getSelectedItems()) {
			Object[] tuple = (Object[]) li.getValue();
			MTable tbl = (MTable) tuple[0];
			String alias = (String) tuple[1];
			MColumn col = (MColumn) tuple[2];
			InfoColumnSpec spec = service.createColumnFromADColumn(Env.getCtx(), tbl, alias, col, nextSeq, nextSel);
			spec.setEntityType(model.getEntityType());
			spec.setColumnName(ensureUniqueColumnName(spec.getColumnName()));
			model.getColumns().add(spec);
			selectedColumnSpec = spec;
			nextSeq += 10;
			added = true;
		}
		if (added) {
			lstAvailableCols.clearSelection();
			markDirty();
			renderConfiguredColumnsList();
			renderInspector();
		}
	}

	private void handleSeedSmartDefaults() {
		if (model.isCustomizationMode() || model.getAdTableId() <= 0) {
			return;
		}
		MTable table = MTable.get(Env.getCtx(), model.getAdTableId());
		if (table == null) {
			return;
		}
		if (!model.getColumns().isEmpty()) {
			String prompt = tr("InfoWindowBuilder_ConfirmReplaceColumns",
					"Replace all existing configured columns with Smart Defaults?");
			Dialog.ask(form.getWindowNo(), prompt, confirmed -> {
				if (Boolean.TRUE.equals(confirmed)) {
					applySmartDefaults(table);
				}
			});
			return;
		}
		applySmartDefaults(table);
	}

	private void applySmartDefaults(MTable table) {
		List<InfoColumnSpec> defaults = service.buildSmartDefaultColumns(Env.getCtx(), table, model.getPrimaryAlias());
		model.getColumns().clear();
		model.getColumns().addAll(defaults);
		selectedColumnSpec = defaults.isEmpty() ? null : defaults.get(0);
		markDirty();
		renderConfiguredColumnsList();
		renderInspector();
	}

	private void handleAddAllNonAudit() {
		int nextSeq = nextColumnSeqNo();
		int nextSel = nextSelectionSeqNo();
		boolean added = false;
		for (Listitem li : lstAvailableCols.getItems()) {
			Object[] tuple = (Object[]) li.getValue();
			MTable tbl = (MTable) tuple[0];
			String alias = (String) tuple[1];
			MColumn col = (MColumn) tuple[2];
			String upper = col.getColumnName().toUpperCase(Locale.ROOT);
			if ("AD_CLIENT_ID".equals(upper) || "CREATED".equals(upper) || "CREATEDBY".equals(upper)
					|| "UPDATED".equals(upper) || "UPDATEDBY".equals(upper)) {
				continue;
			}
			String selectExpr = alias + "." + col.getColumnName();
			if (hasSelectClause(selectExpr)) {
				continue;
			}
			InfoColumnSpec spec = service.createColumnFromADColumn(Env.getCtx(), tbl, alias, col, nextSeq, nextSel);
			spec.setEntityType(model.getEntityType());
			spec.setColumnName(ensureUniqueColumnName(spec.getColumnName()));
			model.getColumns().add(spec);
			nextSeq += 10;
			added = true;
		}
		if (added) {
			markDirty();
			renderConfiguredColumnsList();
			renderInspector();
		}
	}

	private void handleAddCustomSqlColumn() {
		InfoColumnSpec spec = new InfoColumnSpec();
		spec.setColumnName(ensureUniqueColumnName("CustomColumn"));
		spec.setName("Custom Column");
		spec.setSelectClause("''");
		spec.setAdReferenceId(DisplayType.String);
		spec.setDisplayed(true);
		spec.setReadOnly(true);
		spec.setSeqNo(nextColumnSeqNo());
		spec.setEntityType(model.getEntityType());
		spec.setCustomExpression(true);
		model.getColumns().add(spec);
		selectedColumnSpec = spec;
		markDirty();
		renderConfiguredColumnsList();
		renderInspector();
		inspectorEast.setOpen(true);
	}

	private void moveSelectedColumn(int delta) {
		if (selectedColumnSpec == null) {
			return;
		}
		int idx = model.getColumns().indexOf(selectedColumnSpec);
		int target = idx + delta;
		if (idx < 0 || target < 0 || target >= model.getColumns().size()) {
			return;
		}
		Collections.swap(model.getColumns(), idx, target);
		if (model.isCustomizationMode()) {
			InfoColumnSpec a = model.getColumns().get(idx);
			InfoColumnSpec b = model.getColumns().get(target);
			int tmpSeq = a.getSeqNo();
			a.setSeqNo(b.getSeqNo());
			b.setSeqNo(tmpSeq);
			if (a.getSeqNo() == b.getSeqNo()) {
				a.setSeqNo((idx + 1) * 10);
				b.setSeqNo((target + 1) * 10);
			}
		}
		markDirty();
		renderConfiguredColumnsList();
	}

	private void runValidationAndShowStatus(boolean showPopupOnError) {
		ValidationResult vr = service.validate(Env.getCtx(), model);
		if (vr.isValid()) {
			lblStep1Validation.setValue(tr("InfoWindowBuilder_ValidSql", "SQL Valid"));
			lblStep1Validation.setSclass("iwb-badge-valid");
		} else {
			lblStep1Validation.setValue(vr.getErrorMessage());
			lblStep1Validation.setSclass("iwb-badge-invalid");
			if (showPopupOnError) {
				Dialog.error(form.getWindowNo(), "Error", vr.getErrorMessage());
			}
		}
	}

	private void handleSave(boolean openAfterSave) {
		if (isTenantSession() && !model.isCustomizationMode()) {
			return;
		}
		syncCurrentStepToModel();
		try {
			int openInfoId;
			String savedName;
			if (model.isCustomizationMode()) {
				MUserDefInfo saved = service.saveUserDefInfo(Env.getCtx(), model, null);
				openInfoId = saved.getAD_InfoWindow_ID();
				savedName = !Util.isEmpty(saved.getName(), true) ? saved.getName() : model.getName();
				if (menuLauncherBar.isVisible() && isTenantSession()) {
					populateOpenExistingCombo();
					selectComboByValue(cboOpenExisting, saved.getAD_UserDef_Info_ID());
				}
			} else {
				MInfoWindow saved = service.save(Env.getCtx(), model, null);
				openInfoId = saved.getAD_InfoWindow_ID();
				savedName = saved.getName();
				if (menuLauncherBar.isVisible()) {
					populateOpenExistingCombo();
					selectComboByValue(cboOpenExisting, saved.getAD_InfoWindow_ID());
				}
			}
			dirty = false;
			Dialog.info(form.getWindowNo(), "Saved", savedName);
			if (openAfterSave) {
				if (form.getProcessInfo() != null) {
					form.dispose();
				}
				SessionManager.getAppDesktop().openInfo(openInfoId);
			}
		} catch (Exception ex) {
			log.log(Level.WARNING, "Failed to save Info Window", ex);
			String detail = (isTenantSession() && (ex instanceof DBException || ex.getCause() instanceof SQLException))
					? tr("InfoWindowBuilder_InvalidSql", "Invalid SQL")
					: ex.getMessage();
			Dialog.error(form.getWindowNo(), "SaveError", detail);
		}
	}

	private void handleCancel() {
		confirmDiscardThen(() -> {
			dirty = false;
			if (form.getProcessInfo() != null) {
				form.dispose();
			} else {
				SessionManager.getAppDesktop().closeActiveWindow();
			}
		});
	}

	private void confirmDiscardThen(Runnable action) {
		if (!dirty) {
			action.run();
			return;
		}
		Dialog.ask(form.getWindowNo(), "InfoWindowBuilder_UnsavedChanges",
				confirmed -> {
					if (Boolean.TRUE.equals(confirmed)) {
						dirty = false;
						action.run();
					}
				});
	}

	// ---- Model Loading Helpers ----

	private void resetToNewEmpty() {
		model = new InfoWindowBuilderModel();
		selectedColumnSpec = null;
		dirty = false;
		if (cboOpenExisting != null) {
			cboOpenExisting.setSelectedIndex(-1);
			cboOpenExisting.setValue("");
		}
		lblStep1Validation.setValue("");
		switchStep(STEP_BASICS, false);
	}

	private void createNewForTable(int adTableId) {
		model = service.createForTable(Env.getCtx(), adTableId, null);
		selectedColumnSpec = model.getColumns().isEmpty() ? null : model.getColumns().get(0);
		dirty = true;
	}

	private void loadExistingInfoWindow(int adInfoWindowId) {
		model = service.loadFromExisting(Env.getCtx(), adInfoWindowId, null);
		selectedColumnSpec = model.getColumns().isEmpty() ? null : model.getColumns().get(0);
		dirty = false;
		lblStep1Validation.setValue("");
		switchStep(STEP_BASICS, false);
	}

	private void loadExistingUserDefInfo(int adUserDefInfoId) {
		model = service.loadFromUserDefInfo(Env.getCtx(), adUserDefInfoId, null);
		selectedColumnSpec = model.getColumns().isEmpty() ? null : model.getColumns().get(0);
		dirty = false;
		lblStep1Validation.setValue("");
		switchStep(STEP_BASICS, false);
	}

	private void updateSeqNoAfterMove(int newIdx) {
		List<InfoColumnSpec> cols = model.getColumns();
		if (cols.isEmpty() || newIdx < 0 || newIdx >= cols.size()) {
			return;
		}
		int prevSeq = newIdx > 0 ? cols.get(newIdx - 1).getSeqNo() : 0;
		int nextSeq = newIdx + 1 < cols.size() ? cols.get(newIdx + 1).getSeqNo() : prevSeq + 20;
		if (nextSeq - prevSeq > 1) {
			cols.get(newIdx).setSeqNo((prevSeq + nextSeq) / 2);
		} else {
			int seq = 10;
			for (InfoColumnSpec c : cols) {
				c.setSeqNo(seq);
				seq += 10;
			}
		}
	}

	private void syncCurrentStepToModel() {
		if (currentStep == STEP_BASICS && txtName != null) {
			model.setName(txtName.getValue());
			model.setDescription(txtDescription.getValue());
			model.setHelp(txtHelp.getValue());
			model.setFromClause(txtFromClause.getValue());
			model.setWhereClause(txtWhereClause.getValue());
			model.setOrderByClause(txtOrderByClause.getValue());
			model.setOtherClause(txtOtherClause.getValue());
			model.setDistinct(chkDistinct.isChecked());
			model.setActive(chkActive.isChecked());
			applyPrimaryAliasChange(txtPrimaryAlias.getValue());
		}
		renumberColumnSequences();
	}

	private void updateLinkedColumnNameRefs(int adInfoColumnId, String oldName, String newName) {
		String trimmedOld = oldName != null ? oldName.trim() : "";
		if (trimmedOld.equals(newName)) {
			return;
		}
		for (InfoProcessSpec ps : model.getProcesses()) {
			if (adInfoColumnId > 0 && ps.getAdInfoColumnId() > 0) {
				if (ps.getAdInfoColumnId() == adInfoColumnId) {
					ps.setColumnNameRef(newName);
				}
			} else if (!Util.isEmpty(trimmedOld, true) && trimmedOld.equals(ps.getColumnNameRef())) {
				ps.setColumnNameRef(newName);
			}
		}
		for (InfoRelatedSpec rs : model.getRelatedInfos()) {
			if (adInfoColumnId > 0 && rs.getParentRelatedColumnId() > 0) {
				if (rs.getParentRelatedColumnId() == adInfoColumnId) {
					rs.setParentColumnNameRef(newName);
				}
			} else if (!Util.isEmpty(trimmedOld, true) && trimmedOld.equals(rs.getParentColumnNameRef())) {
				rs.setParentColumnNameRef(newName);
			}
		}
	}

	// ---- Utility Helpers ----

	private boolean isTenantSession() {
		return Env.getAD_Client_ID(Env.getCtx()) != 0;
	}

	private void populateOpenExistingCombo() {
		cboOpenExisting.getItems().clear();
		if (isTenantSession()) {
			List<MUserDefInfo> list = new Query(Env.getCtx(), MUserDefInfo.Table_Name, null, null)
					.setClient_ID(true)
					.setOrderBy("Name, AD_UserDef_Info_ID")
					.list();
			for (MUserDefInfo ud : list) {
				MInfoWindow baseIw = MInfoWindow.getInfoWindow(ud.getAD_InfoWindow_ID());
				String baseName = baseIw != null ? baseIw.getName() : ("#" + ud.getAD_InfoWindow_ID());
				String label = !Util.isEmpty(ud.getName(), true) && !ud.getName().equals(baseName)
						? ud.getName() + " (" + baseName + ")"
						: baseName;
				if (ud.getAD_Role_ID() > 0) {
					MRole role = MRole.get(Env.getCtx(), ud.getAD_Role_ID());
					if (role != null) {
						label += " - " + role.getName();
					}
				}
				addComboItem(cboOpenExisting, label, ud.getAD_UserDef_Info_ID());
			}
		} else {
			List<MInfoWindow> list = new Query(Env.getCtx(), MInfoWindow.Table_Name, "AD_Client_ID=0", null)
					.setOrderBy("Name")
					.list();
			for (MInfoWindow iw : list) {
				addComboItem(cboOpenExisting, iw.getName(), iw.getAD_InfoWindow_ID());
			}
		}
	}

	private void populateEntityTypes(Combobox combo) {
		combo.getItems().clear();
		List<MEntityType> types = new Query(Env.getCtx(), MEntityType.Table_Name, "AD_Client_ID IN (0, ?)", null)
				.setParameters(Env.getAD_Client_ID(Env.getCtx()))
				.setOnlyActiveRecords(true)
				.setOrderBy("Name")
				.list();
		for (MEntityType et : types) {
			addComboItem(combo, et.getName(), et.getEntityType());
		}
	}

	private void loadReferenceCatalog() {
		referenceNames.clear();
		List<MReference> refs = new Query(Env.getCtx(), MReference.Table_Name, "ValidationType='D' AND AD_Client_ID IN (0, ?)", null)
				.setParameters(Env.getAD_Client_ID(Env.getCtx()))
				.setOnlyActiveRecords(true)
				.setOrderBy("Name")
				.list();
		for (MReference r : refs) {
			referenceNames.put(r.getAD_Reference_ID(), r.getName());
		}
		if (referenceNames.isEmpty()) {
			referenceNames.put(DisplayType.String, "String");
			referenceNames.put(DisplayType.Integer, "Integer");
			referenceNames.put(DisplayType.Amount, "Amount");
			referenceNames.put(DisplayType.Number, "Number");
			referenceNames.put(DisplayType.Date, "Date");
			referenceNames.put(DisplayType.DateTime, "Date+Time");
			referenceNames.put(DisplayType.YesNo, "Yes-No");
			referenceNames.put(DisplayType.ID, "ID");
			referenceNames.put(DisplayType.TableDir, "Table Direct");
			referenceNames.put(DisplayType.Table, "Table");
			referenceNames.put(DisplayType.Search, "Search");
			referenceNames.put(DisplayType.List, "List");
		}
	}

	private Div createSectionCard(String title) {
		Div card = new Div();
		card.setSclass("iwb-card");
		Label lbl = new Label(title);
		lbl.setSclass("iwb-card-title");
		card.appendChild(lbl);
		return card;
	}

	private void addInspectorTextRow(Rows rows, String label, String value, java.util.function.Consumer<String> onChange) {
		addInspectorTextRow(rows, label, value, false, onChange);
	}

	private void addInspectorTextRow(Rows rows, String label, String value, boolean readonly, java.util.function.Consumer<String> onChange) {
		Row r = rows.newRow();
		r.appendChild(new Label(label));
		Textbox tb = new Textbox(value != null ? value : "");
		tb.setWidth("100%");
		tb.setReadonly(readonly);
		if (model.isCustomizationMode() && !readonly) {
			tb.setPlaceholder(tr("InfoWindowBuilder_EmptyInheritsBase", "Empty inherits base value"));
		}
		tb.addEventListener(Events.ON_CHANGE, e -> onChange.accept(tb.getValue()));
		r.appendChild(tb);
	}

	private void addInspectorCheckboxRow(Rows rows, String label, boolean checked, java.util.function.Consumer<Boolean> onCheck) {
		Row r = rows.newRow();
		r.appendChild(new Label(""));
		Checkbox cb = createCheckbox(label);
		cb.setChecked(checked);
		cb.addEventListener(Events.ON_CHECK, e -> onCheck.accept(cb.isChecked()));
		r.appendChild(cb);
	}

	private void addInspectorLookupRow(Rows rows, String label, int adColumnId, int displayType, int currentId,
			java.util.function.IntConsumer onChange) {
		Row r = rows.newRow();
		r.appendChild(new Label(label));
		MLookup lookup = MLookupFactory.get(Env.getCtx(), form.getWindowNo(), 0, adColumnId, displayType);
		if (displayType == DisplayType.Search) {
			WSearchEditor ed = new WSearchEditor(label, false, false, true, lookup);
			ed.setValue(currentId > 0 ? currentId : null);
			ed.addValueChangeListener(e -> onChange.accept(toInt(e.getNewValue())));
			r.appendChild(ed.getComponent());
		} else {
			WTableDirEditor ed = new WTableDirEditor(label, false, false, true, lookup);
			ed.setValue(currentId > 0 ? currentId : null);
			ed.addValueChangeListener(e -> onChange.accept(toInt(e.getNewValue())));
			r.appendChild(ed.getComponent());
		}
	}

	private void configureFormGrid(Grid grid, String... colWidths) {
		grid.setWidth("100%");
		grid.setSclass("iwb-form-grid");
		Columns cols = new Columns();
		for (int i = 0; i < colWidths.length; i++) {
			Column col = new Column();
			if (!Util.isEmpty(colWidths[i], true)) {
				col.setWidth(colWidths[i]);
			}
			if (i % 2 == 0) {
				col.setAlign("right");
			}
			cols.appendChild(col);
		}
		grid.appendChild(cols);
	}

	private Checkbox createCheckbox(String label) {
		Checkbox cb = new Checkbox();
		cb.setLabel(label);
		return cb;
	}

	private ListHeader createListHeader(String label, String width) {
		return createListHeader(label, width, null);
	}

	private ListHeader createListHeader(String label, String width, String tooltip) {
		ListHeader lh = new ListHeader(label);
		if (!Util.isEmpty(width, true)) {
			lh.setWidth(width);
		}
		if (!Util.isEmpty(tooltip, true)) {
			lh.setTooltiptext(tooltip);
		}
		return lh;
	}

	private void addComboItem(Combobox combo, String label, Object value) {
		Comboitem item = new Comboitem(label);
		item.setValue(value);
		combo.appendChild(item);
	}

	private void selectComboByValue(Combobox combo, Object targetValue) {
		if (combo == null) {
			return;
		}
		for (Comboitem item : combo.getItems()) {
			if (targetValue == null && item.getValue() == null) {
				combo.setSelectedItem(item);
				return;
			}
			if (targetValue != null && targetValue.equals(item.getValue())) {
				combo.setSelectedItem(item);
				return;
			}
		}
		combo.setSelectedIndex(-1);
	}

	private void renumberColumnSequences() {
		if (model.isCustomizationMode()) {
			return;
		}
		int seq = 10;
		for (InfoColumnSpec spec : model.getColumns()) {
			spec.setSeqNo(seq);
			seq += 10;
		}
	}

	private int nextColumnSeqNo() {
		return (model.getColumns().size() + 1) * 10;
	}

	private int nextSelectionSeqNo() {
		int max = 0;
		for (InfoColumnSpec spec : model.getColumns()) {
			if (spec.getSeqNoSelection() > max) {
				max = spec.getSeqNoSelection();
			}
		}
		return max + 10;
	}

	private boolean hasSelectClause(String selectClause) {
		for (InfoColumnSpec spec : model.getColumns()) {
			if (selectClause.equalsIgnoreCase(spec.getSelectClause())) {
				return true;
			}
		}
		return false;
	}

	private String ensureUniqueColumnName(String baseName) {
		String candidate = baseName;
		int suffix = 2;
		while (hasColumnName(candidate)) {
			candidate = baseName + "_" + suffix++;
		}
		return candidate;
	}

	private boolean hasColumnName(String colName) {
		for (InfoColumnSpec spec : model.getColumns()) {
			if (colName.equalsIgnoreCase(spec.getColumnName())) {
				return true;
			}
		}
		return false;
	}

	private int toInt(Object val) {
		if (val instanceof Number) {
			return ((Number) val).intValue();
		}
		return 0;
	}

	private void markDirty() {
		if (!updatingUI) {
			dirty = true;
		}
	}

	private String tr(String adMessage, String fallback) {
		String translated = Msg.getMsg(Env.getCtx(), adMessage, true);
		if (Util.isEmpty(translated, true) || adMessage.equals(translated)) {
			return fallback;
		}
		return translated;
	}

	private String trTip(String adMessage, String fallback) {
		String tip = Msg.getMsg(Env.getCtx(), adMessage, false);
		if (Util.isEmpty(tip, true)) {
			return fallback;
		}
		return tip;
	}
}

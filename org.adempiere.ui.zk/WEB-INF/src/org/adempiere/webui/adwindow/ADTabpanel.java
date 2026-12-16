/******************************************************************************
 * Product: Posterita Ajax UI 												  *
 * Copyright (C) 2007 Posterita Ltd.  All Rights Reserved.                    *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 * For the text or an alternative of this public license, you may reach us    *
 * Posterita Ltd., 3, Draper Avenue, Quatre Bornes, Mauritius                 *
 * or via info@posterita.org or http://www.posterita.org/                     *
 *****************************************************************************/

package org.adempiere.webui.adwindow;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

import org.adempiere.base.Core;
import org.adempiere.exceptions.AdempiereException;
import org.adempiere.util.Callback;
import org.adempiere.webui.AdempiereIdGenerator;
import org.adempiere.webui.ClientInfo;
import org.adempiere.webui.Extensions;
import org.adempiere.webui.LayoutUtils;
import org.adempiere.webui.apps.CalloutDialog;
import org.adempiere.webui.component.Borderlayout;
import org.adempiere.webui.component.EditorBox;
import org.adempiere.webui.component.Grid;
import org.adempiere.webui.component.Group;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.NumberBox;
import org.adempiere.webui.component.SimpleTreeModel;
import org.adempiere.webui.component.Urlbox;
import org.adempiere.webui.editor.IZoomableEditor;
import org.adempiere.webui.editor.WButtonEditor;
import org.adempiere.webui.editor.WEditor;
import org.adempiere.webui.editor.WEditorPopupMenu;
import org.adempiere.webui.editor.WImageEditor;
import org.adempiere.webui.editor.WPaymentEditor;
import org.adempiere.webui.editor.WebEditorFactory;
import org.adempiere.webui.event.ContextMenuListener;
import org.adempiere.webui.panel.HelpController;
import org.adempiere.webui.session.SessionManager;
import org.adempiere.webui.theme.ThemeManager;
import org.adempiere.webui.util.GridTabDataBinder;
import org.adempiere.webui.util.TreeUtils;
import org.adempiere.webui.util.ZKUpdateUtil;
import org.adempiere.webui.window.Dialog;
import org.compiere.model.DataStatusEvent;
import org.compiere.model.DataStatusListener;
import org.compiere.model.GridField;
import org.compiere.model.GridTab;
import org.compiere.model.GridTable;
import org.compiere.model.GridWindow;
import org.compiere.model.I_AD_Preference;
import org.compiere.model.MColumn;
import org.compiere.model.MPreference;
import org.compiere.model.MRole;
import org.compiere.model.MStyle;
import org.compiere.model.MSysConfig;
import org.compiere.model.MTab;
import org.compiere.model.MTable;
import org.compiere.model.MToolBarButton;
import org.compiere.model.MToolBarButtonRestrict;
import org.compiere.model.MTree;
import org.compiere.model.MTreeNode;
import org.compiere.model.MUserPreference;
import org.compiere.model.PO;
import org.compiere.model.Query;
import org.compiere.model.SystemProperties;
import org.compiere.model.X_AD_Tab;
import org.compiere.model.X_AD_ToolBarButton;
import org.compiere.util.CCache;
import org.compiere.util.CLogger;
import org.compiere.util.DefaultEvaluatee;
import org.compiere.util.Env;
import org.compiere.util.Evaluatee;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.idempiere.ui.zk.json.layout.LayoutConfig;
import org.idempiere.ui.zk.json.layout.LayoutValidator;
import org.zkoss.zk.au.out.AuFocus;
import org.zkoss.zk.au.out.AuScript;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.HtmlBasedComponent;
import org.zkoss.zk.ui.IdSpace;
import org.zkoss.zk.ui.Page;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.event.OpenEvent;
import org.zkoss.zk.ui.util.Clients;
import org.zkoss.zul.*;
import org.zkoss.zul.impl.XulElement;

/**
 * Panel for an AD_Tab content (AD_Tab + AD_Fields).
 *
 * @author <a href="mailto:agramdass@gmail.com">Ashley G Ramdass</a>
 * @date Feb 25, 2007
 *
 * @author Low Heng Sin
 */
public class ADTabpanel extends Div implements Evaluatee, EventListener<Event>,
DataStatusListener, IADTabpanel, IdSpace, IFieldEditorContainer
{
	//css for slide animation
	private static final String SLIDE_LEFT_IN_CSS = "slide-left-in";

	protected static final String SLIDE_LEFT_OUT_CSS = "slide-left-out";

	private static final String SLIDE_RIGHT_IN_CSS = "slide-right-in";

	protected static final String SLIDE_RIGHT_OUT_CSS = "slide-right-out";

	/**
	 * generated serial id
	 */
	private static final long serialVersionUID = 2026121301L;

	/** event to save open/close state of detail pane as user preference for ad window **/
	private static final String ON_SAVE_OPEN_PREFERENCE_EVENT = "onSaveOpenPreference";

	/** post init event for tab panel **/
	public static final String ON_POST_INIT_EVENT = "onPostInit";

	/** event after tab panel had switch presentation between form and list view **/
	public static final String ON_SWITCH_VIEW_EVENT = "onSwitchView";

	/** Event after execution of {@link #dynamicDisplay(int)} **/
	public static final String ON_DYNAMIC_DISPLAY_EVENT = "onDynamicDisplay";
	
	/** defer event to set selected tree node **/
	private static final String ON_DEFER_SET_SELECTED_NODE = "onDeferSetSelectedNode";
	
	/** ADTabpanel attribute to prevent ON_DEFER_SET_SELECTED_NODE event posted twice within 1 execution **/
	private static final String ON_DEFER_SET_SELECTED_NODE_ATTR = "onDeferSetSelectedNode.Event.Posted";
	
	private static final CLogger logger;
	public static final String ON_SWIPE_RIGHT = "onSwipeRight";
	public static final String ON_SWIPE_LEFT = "onSwipeLeft";

	static
    {
        logger = CLogger.getCLogger(ADTabpanel.class);
    }

    private GridTab           gridTab;

	private GridWindow        gridWindow;

	/** AD Window content part that own this ADTabpanel instance **/
    private AbstractADWindowContent      windowPanel;

    private int               windowNo;

    /** form view for center of {@link #formContainer} (populated when legacy Grid layout is active) **/
    protected Grid              form;

    /** active pluggable form layout strategy **/
    private IADTabpanelLayout   formLayout;

    /** layout context bridge **/
    private ADTabpanelLayoutContext layoutContext;

    /** field editors **/
    private ArrayList<WEditor> editors = new ArrayList<WEditor>();
    
    /** components for field editors **/
    private ArrayList<Component> editorComps = new ArrayList<Component>();
    
    /** editor toolbar buttons**/
    private ArrayList<WButtonEditor> toolbarButtonEditors = new ArrayList<WButtonEditor>();
    
    /** toolbar buttons for AD_ToolBarButton **/
    private ArrayList<ToolbarProcessButton> toolbarProcessButtons = new ArrayList<ToolbarProcessButton>();

    /** true if UI have been created for form and list **/
    private boolean			  uiCreated = false;

    /** list view for center of {@link #formContainer} **/
    private GridView		  listPanel;

	/** all collapsible groups (populated when legacy Grid layout is active) **/
	protected List<Group> allCollapsibleGroups = new ArrayList<Group>();

	/** main layout for header (center), tree (west) and detail pane (south) **/
	private Borderlayout formContainer = null;

	/** Tree panel for west of {@link #formContainer} **/
	private ADTreePanel treePanel = null;

	/** Sync field editor changes to GridField **/
	private GridTabDataBinder dataBinder;

	/** true if tab have been activated **/
	protected boolean activated = false;

	/** Panel for child tabs, south of {@link #formContainer} **/
	private DetailPane detailPane;

	/** true if this ADTabpanel instance is own by detail pane **/
	private boolean detailPaneMode;

	/** tab no within an AD Window (sequence start from 0) **/
	private int tabNo;
	
	/** Default focus field		*/
	private WEditor	defaultFocusField = null;

	/** event to toggle between form and list view **/
	public static final String ON_TOGGLE_EVENT = "onToggle";

	/** default width for west tree panel **/
	private static final String DEFAULT_PANEL_WIDTH = "300px";

	private static CCache<Integer, Boolean> quickFormCache = new CCache<Integer, Boolean>(null, "QuickForm", 20, false);

	/** Event for south of {@link #formContainer} **/
	private static enum SouthEvent {
    	SLIDE(),
    	OPEN(),
    	CLOSE();
    	
		private SouthEvent() {}
    }
	
	/**
	 * default constructor
	 */
	public ADTabpanel()
	{
        init();
    }

	/**
	 * Initialize components and event listeners
	 */
    private void init()
    {
        initComponents();
        addEventListener(ON_DEFER_SET_SELECTED_NODE, this);
        addEventListener(WPaymentEditor.ON_SAVE_PAYMENT, this);
        
        addEventListener(ON_ACTIVATE_EVENT, new EventListener<Event>() {
			@Override
			public void onEvent(Event event) throws Exception {
				removeAttribute(ATTR_ON_ACTIVATE_POSTED);
			}
		});
        addEventListener(ON_POST_INIT_EVENT, this);
        addEventListener(ON_SAVE_OPEN_PREFERENCE_EVENT, this);
        if (ClientInfo.isMobile())
        	ClientInfo.onClientInfo(this, this::onClientInfo);
    }

    /**
     * Create new {@link #form} and {@link #listPanel} instance.
     */
    private void initComponents()
    {
    	LayoutUtils.addSclass("adtab-content", this);

    	ZKUpdateUtil.setWidth(this, "100%");

    	layoutContext = createLayoutContext();
    	formLayout = new GridTabpanelLayout();
    	formLayout.init(layoutContext);
    	form = formLayout.getLegacyGrid();

        listPanel = new GridView();
        if( "Y".equals(Env.getContext(Env.getCtx(), "P|ToggleOnDoubleClick")) )
        	listPanel.getListbox().addEventListener(Events.ON_DOUBLE_CLICK, this);
    }

    /**
     * Attach mobile swipe listeners to the active layout root component.
     * @param formRoot root component of active layout
     */
    private void attachSwipeListeners(HtmlBasedComponent formRoot) {
        if (ClientInfo.isMobile() && formRoot != null)
        {
	        formRoot.addEventListener(ON_SWIPE_RIGHT, e -> {
	        	if (windowPanel != null && windowPanel.getBreadCrumb() != null && windowPanel.getBreadCrumb().isPreviousEnabled())
	        	{
	        		windowPanel.saveAndNavigate(b -> {
	        			if (b) {
	        				LayoutUtils.addSclass(SLIDE_RIGHT_OUT_CSS, formRoot);
	    					windowPanel.onPrevious();
	        			}
	        		});	        		
	        	}
	        });
	        formRoot.addEventListener(ON_SWIPE_LEFT, e -> {
	        	if (windowPanel != null && windowPanel.getBreadCrumb() != null && windowPanel.getBreadCrumb().isNextEnabled())
	        	{
	        		windowPanel.saveAndNavigate(b -> {
	        			if (b) {
	        				LayoutUtils.addSclass(SLIDE_LEFT_OUT_CSS, formRoot);	        	
	    					windowPanel.onNext();
	        			}
	        		});	        		
	        	}
	        });
        }
    }

    /**
     * Resolve form layout type for this tab using precedence:
     * AD_UserDef_Tab.FormLayoutType -&gt; AD_Tab.FormLayoutType -&gt; auto-detect C when LayoutConfig JSON is set
     * -&gt; AD_SysConfig ZK_TABPANEL_LAYOUT (default G).
     * @return resolved layout type key
     */
    protected String resolveLayoutType() {
    	String resolved;
    	if (gridTab != null && !Util.isEmpty(gridTab.getFormLayoutType(), true)) {
    		resolved = gridTab.getFormLayoutType().trim();
    	} else if (gridTab != null && !Util.isEmpty(gridTab.getLayoutConfig(), true)) {
    		resolved = X_AD_Tab.FORMLAYOUTTYPE_CSSGrid;
    	} else {
    		String sysLayout = MSysConfig.getValue(MSysConfig.ZK_TABPANEL_LAYOUT, X_AD_Tab.FORMLAYOUTTYPE_GridLegacy,
    				Env.getAD_Client_ID(Env.getCtx()), Env.getAD_Org_ID(Env.getCtx()));
    		resolved = Util.isEmpty(sysLayout, true) ? X_AD_Tab.FORMLAYOUTTYPE_GridLegacy : sysLayout.trim();
    	}

    	if (X_AD_Tab.FORMLAYOUTTYPE_CSSGrid.equals(resolved)
    			&& ClientInfo.isMobile()
    			&& gridTab != null
    			&& !Util.isEmpty(gridTab.getLayoutConfig(), true)) {
    		LayoutValidator.ValidationResult result = LayoutValidator.validate(gridTab.getLayoutConfig());
    		if (result.isValid()
    				&& result.getConfig() != null
    				&& LayoutConfig.MOBILE_MODE_LEGACY.equals(result.getConfig().getMobileMode())) {
    			return X_AD_Tab.FORMLAYOUTTYPE_GridLegacy;
    		}
    	}
    	return resolved;
    }

    /**
     * @return active {@link IADTabpanelLayout} instance
     */
    public IADTabpanelLayout getFormLayout() {
    	return formLayout;
    }

    /**
     * Get the root form component for the active layout strategy.
     * @return root {@link HtmlBasedComponent} of the active layout, or legacy {@link #form}
     */
    public HtmlBasedComponent getFormComponent() {
    	return formLayout != null ? formLayout.getRootComponent() : form;
    }

    /**
     * Setup client side form swipe listener for mobile.<br/>
     * Send onSwipeRight and onSwipeLeft event to target component.
	 * @param form Target component for onSwipeRight and onSwipeLeft event
     */
	public void setupFormSwipeListener(HtmlBasedComponent form) {
		String uuid = form.getUuid();
		StringBuilder script = new StringBuilder("(function(){let w=zk.Widget.$('")
				.append(uuid)
				.append("');if (!w) return;");
		script.append("jq(w).off('.adtabSwipe')");
		script.append(".on('touchstart.adtabSwipe', function(e) {let w=zk.Widget.$(this);w._touchstart=e;})");
		script.append(".on('touchmove.adtabSwipe', function(e) {let w=zk.Widget.$(this);w._touchmove=e;})");
		script.append(".on('touchend.adtabSwipe', function(e) {let w=zk.Widget.$(this);let ts = w._touchstart; let tl = w._touchmove;"
				+ "w._touchstart=null;w._touchmove=null;"
				+ "if (ts && tl) {"
				+ "if (ts.originalEvent) ts = ts.originalEvent;"
				+ "if (tl.originalEvent) tl = tl.originalEvent;"
				+ "if (ts.changedTouches && ts.changedTouches.length==1 && tl.changedTouches && tl.changedTouches.length==1) {"
				+ "let diff=(tl.timeStamp-ts.timeStamp)/1000;if (diff > 1) return;"
				+ "let diffx=tl.changedTouches[0].pageX-ts.changedTouches[0].pageX;"
				+ "let diffy=tl.changedTouches[0].pageY-ts.changedTouches[0].pageY;"
				+ "if (Math.abs(diffx) >= 100 && Math.abs(diffy) < 80) {"
				+ "if (diffx > 0) {let event = new zk.Event(w, 'onSwipeRight', null, {toServer: true});zAu.send(event);} "
				+ "else {let event = new zk.Event(w, 'onSwipeLeft', null, {toServer: true});zAu.send(event);}"
				+ "}"
				+ "}"
				+ "}"
				+ "});");
		script.append("})()");
		Clients.response(new AuScript(script.toString()));
	}
    
    @Override
    public void setDetailPane(DetailPane component) {
		detailPane = component;

		Borderlayout borderLayout = formContainer;
		South south = borderLayout.getSouth();
		if (south == null) {			
			south = new South();
			LayoutUtils.addSlideSclass(south);
			borderLayout.appendChild(south);
			south.addEventListener(Events.ON_OPEN, this);
			south.addEventListener(Events.ON_SLIDE, this);			
		} 
		south.appendChild(component);
		
		south.setVisible(true);
		south.setCollapsible(true);
		south.setSplittable(true);
		south.setOpen(isOpenDetailPane());		
		south.setSclass("adwindow-gridview-detail");
		if (!south.isOpen())
			LayoutUtils.addSclass("slide", south);
		String height = heigthDetailPane();
		if (! Util.isEmpty(height)) {
			try {
				ClientInfo browserInfo = SessionManager.getAppDesktop().getClientInfo();
				int browserHeight = browserInfo.desktopHeight;
				int prefHeight = Integer.valueOf(height.replace("px", ""));
				int topmarginpx = MSysConfig.getIntValue(MSysConfig.TOP_MARGIN_PIXELS_FOR_HEADER, 222);
				int maxHeight = browserHeight - topmarginpx;
				if (prefHeight <= maxHeight) {
					height = Integer.toString(prefHeight) + "px";
					ZKUpdateUtil.setHeight(formContainer.getSouth(), height);	
				}
			} catch (Exception e) {
				// just ignore, exception is harmless here, consequence is just not setting height so it will assume the default of theme
			}
		}
    }
    
    @Override
    public DetailPane getDetailPane() {
    	return detailPane;
    }
    
    /**
     * Initialize tab panel layout ({@link #formContainer} and listeners
     * @param winPanel
     * @param gridTab
     */
    public void init(AbstractADWindowContent winPanel, GridTab gridTab)
    {
        this.gridWindow = gridTab.getGridWindow();
        this.windowNo = gridWindow.getWindowNo();
        this.gridTab = gridTab;
        // callout dialog ask for input - devCoffee #3390
        gridTab.setCalloutUI(new CalloutDialog(Executions.getCurrent().getDesktop(), windowNo));
        this.windowPanel = winPanel;
        gridTab.addDataStatusListener(this);
        this.dataBinder = new GridTabDataBinder(gridTab);

        this.getChildren().clear();

        String layoutType = resolveLayoutType();
        formLayout = Extensions.getADTabpanelLayout(layoutType, gridTab);
        formLayout.init(layoutContext);
        form = formLayout.getLegacyGrid();
        attachSwipeListeners(formLayout.getRootComponent());

		if (SystemProperties.isZkUnitTest())
			setId(AdempiereIdGenerator.escapeId(gridTab.getName()));

        int AD_Tree_ID = 0;
		if (gridTab.isTreeTab())
			AD_Tree_ID = MTree.getDefaultAD_Tree_ID (
				Env.getAD_Client_ID(Env.getCtx()), gridTab.getKeyColumnName());

		Vlayout div = new Vlayout();
		div.setSclass("adtab-form");
		formLayout.attachTo(div);
		div.setStyle("overflow-y: visible;");
		div.setSpacing("0px");

		if (gridTab.isTreeTab() && AD_Tree_ID != 0)
		{
			Borderlayout layout = new Borderlayout();
			layout.setParent(this);
			layout.setSclass("adtab-form-borderlayout");
			if (ClientInfo.isMobile())
				LayoutUtils.addSclass("mobile", layout);
			
			treePanel = new ADTreePanel(windowNo, gridTab.getTabNo());
			West west = new West();
			west.appendChild(treePanel);
			ZKUpdateUtil.setWidth(west, widthTreePanel());
			west.setCollapsible(true);
			west.setSplittable(true);
			west.setAutoscroll(true);
			layout.appendChild(west);
			LayoutUtils.addSlideSclass(west);
			if (isMobile()) {
				west.setOpen(false);
				LayoutUtils.addSclass("slide", west);
			}

			Center center = new Center();
			center.appendChild(div);
			ZKUpdateUtil.setVflex(div, "1");
			ZKUpdateUtil.setHflex(div, "1");
			layout.appendChild(center);

			formContainer = layout;
			treePanel.getTree().addEventListener(Events.ON_SELECT, this);
			
		}
		else
		{
			ZKUpdateUtil.setVflex(div, "1");
			ZKUpdateUtil.setWidth(div, "100%");
						
			Borderlayout layout = new Borderlayout();
			layout.setParent(this);
			layout.setSclass("adtab-form-borderlayout");
			if (ClientInfo.isMobile())
				LayoutUtils.addSclass("mobile", layout);
						
			Center center = new Center();
			layout.appendChild(center);
			center.appendChild(div);
			formContainer = layout;			
		}

		div.appendChild(listPanel);
        listPanel.setVisible(false);
        listPanel.setWindowNo(windowNo);
        listPanel.setADWindowPanel(winPanel);

        if (getParent() != null && ClientInfo.isMobile() && formLayout.getRootComponent() != null)
        	setupFormSwipeListener(formLayout.getRootComponent());

    }

    @Override
    public void createUI()
    {
    	createUI(false);
    }

	private boolean isLabelAboveInput() {
		return isLabelAboveInput(isMobile(), ClientInfo.maxWidth(ClientInfo.EXTRA_SMALL_WIDTH - 1));
	}

	/**
	 * Resolve default label-above-input policy from SysConfig for a given device/width classification.
	 * @param mobile true when rendering for a mobile/tablet viewport
	 * @param smallMobileWidth true when viewport width is below {@link ClientInfo#EXTRA_SMALL_WIDTH}
	 * @return true if labels should render above inputs by default
	 */
	public static boolean isLabelAboveInput(boolean mobile, boolean smallMobileWidth) {
		int clientId = Env.getAD_Client_ID(Env.getCtx());
		if (mobile) {
			if (smallMobileWidth)
				return MSysConfig.getBooleanValue(MSysConfig.ZK_FIELD_MOBILE_SMALL_WIDTH_LABEL_ABOVE_INPUT, true, clientId);
			return MSysConfig.getBooleanValue(MSysConfig.ZK_FIELD_MOBILE_LABEL_ABOVE_INPUT, false, clientId);
		}
		return MSysConfig.getBooleanValue(MSysConfig.ZK_FIELD_LABEL_ABOVE_INPUT, false, clientId);
	}

    /**
     * Create UI for AD_Fields
     * @param update true if it is update instead of create new
     */
    protected void createUI(boolean update)
    {
    	if (update) 
    	{
    		if (!uiCreated) return;
    	}
    	else
    	{
    		if (uiCreated) return;
    	}

    	if (!update) {
    		try {
    			formLayout.buildLayout(layoutContext, false);
    		} catch (RuntimeException | Error ex) {
    			cleanupPartialInitialBuild();
    			throw ex;
    		}
    		uiCreated = true;
    	} else {
    		formLayout.buildLayout(layoutContext, true);
    	}
    	allCollapsibleGroups = formLayout.getCollapsibleGroups();

        if (!update)
        	loadToolbarButtons();
        		
        //create tree
        if (!update && gridTab.isTreeTab() && treePanel != null) {
        	int AD_Tree_ID = Env.getContextAsInt (Env.getCtx(), getWindowNo(), "AD_Tree_ID", true);
        	int AD_Tree_ID_Default = MTree.getDefaultAD_Tree_ID (Env.getAD_Client_ID(Env.getCtx()), gridTab.getKeyColumnName());
        	
    		if (AD_Tree_ID != 0) {
    			treePanel.initTree(AD_Tree_ID, windowNo);
    			Events.echoEvent(ON_DEFER_SET_SELECTED_NODE, this, null);
    		} else if (AD_Tree_ID_Default != 0) {
    			int linkColId = MTree.get(Env.getCtx(), AD_Tree_ID_Default, null).getParent_Column_ID();
    			String linkColName = null;
    			int linkID = 0;
    			if (linkColId > 0) {
    				linkColName = MColumn.getColumnName(Env.getCtx(), linkColId);
    				linkID = Env.getContextAsInt(Env.getCtx(), windowNo, linkColName, true);
    			}
    			treePanel.initTree(AD_Tree_ID_Default, windowNo, linkColName, linkID);
    			Events.echoEvent(ON_DEFER_SET_SELECTED_NODE, this, null);
    		}        	
        }
        
        if (!update && !gridTab.isSingleRow() && !isGridView())
        	switchRowPresentation(); 
        
    }

    /**
     * Create context bridge for {@link IADTabpanelLayout}.
     * @return layout context
     */
    protected ADTabpanelLayoutContext createLayoutContext() {
    	return new ADTabpanelLayoutContext() {
			@Override
			public ADTabpanel getTabpanel() {
				return ADTabpanel.this;
			}
			@Override
			public GridTab getGridTab() {
				return gridTab;
			}
			@Override
			public AbstractADWindowContent getWindowPanel() {
				return windowPanel;
			}
			@Override
			public int getWindowNo() {
				return windowNo;
			}
			@Override
			public WEditor getOrCreateEditor(GridField field, boolean update) {
				return ADTabpanel.this.getOrCreateEditor(field, update);
			}
			@Override
			public boolean handleToolbarButton(GridField field, boolean update) {
				return ADTabpanel.this.handleToolbarButton(field, update);
			}
			@Override
			public Component createHeadingComponent(GridField field) {
				return ADTabpanel.this.createHeadingComponent(field);
			}
			@Override
			public boolean isLabelAboveInput() {
				return ADTabpanel.this.isLabelAboveInput();
			}
			@Override
			public boolean isMobile() {
				return ADTabpanel.this.isMobile();
			}
			@Override
			public List<WEditor> getEditors() {
				return editors;
			}
			@Override
			public List<Component> getEditorComponents() {
				return editorComps;
			}
			@Override
			public WEditor findEditor(GridField field) {
				return ADTabpanel.this.findEditor(field);
			}
			@Override
			public WEditor findEditorByComponent(Component component) {
				if (component == null)
					return null;
				for (WEditor editor : editors) {
					if (editor.getComponent() == component) {
						return editor;
					}
				}
				return null;
			}
			@Override
			public void refreshDynamicDisplay(int col) {
				dynamicDisplay(col);
			}
		};
    }

    /**
     * Register toolbar button editor for a field.
     * @param field button GridField
     * @param update true when rebuilding UI
     * @return true if field is toolbar-only
     */
    protected boolean handleToolbarButton(GridField field, boolean update) {
    	WButtonEditor editor = update ? findToolbarButtonEditor(field)
    			: (WButtonEditor) WebEditorFactory.getEditor(gridTab, field, false);
    	if (editor != null) {
    		if (!update) {
    			if (windowPanel != null)
    				editor.addActionListener(windowPanel);
    			editor.setGridTab(this.getGridTab());
    			editor.setADTabpanel(this);
    			field.addPropertyChangeListener(editor);
    			editors.add(editor);
    			editor.getComponent().setId(field.getColumnName());
    			toolbarButtonEditors.add(editor);
    		}
    		if (field.isToolbarOnlyButton())
    			return true;
    	}
    	return false;
    }

    /**
     * Find or create and wire a {@link WEditor} for a form field.
     * @param field GridField
     * @param update true when rebuilding UI
     * @return WEditor or null
     */
    protected WEditor getOrCreateEditor(GridField field, boolean update) {
    	WEditor editor = update ? findFormEditor(field) : WebEditorFactory.getEditor(gridTab, field, false);
    	if (editor == null)
    		return null;

    	if (!update) {
    		String entityTypeInf = Env.IsShowTechnicalInfOnHelp(Env.getCtx()) ? "this.fieldEntityType());" : "'');";
    		editor.getComponent().setWidgetOverride("fieldHeader", HelpController.escapeJavascriptContent(field.getHeader()));
    		editor.getComponent().setWidgetOverride("fieldDescription", HelpController.escapeJavascriptContent(field.getDescription()));
    		editor.getComponent().setWidgetOverride("fieldHelp", HelpController.escapeJavascriptContent(field.getHelp()));
    		editor.getComponent().setWidgetOverride("fieldEntityType", HelpController.escapeJavascriptContent(field.getEntityType()));
    		editor.getComponent().setWidgetListener("onFocus", "zWatch.fire('onFieldTooltip', this, null, this.fieldHeader(), this.fieldDescription(), this.fieldHelp()," + entityTypeInf);

    		editor.setGridTab(this.getGridTab());
    		field.addPropertyChangeListener(editor);
    		editors.add(editor);
    		editorComps.add(editor.getComponent());

    		if (editor instanceof WButtonEditor) {
    			if (windowPanel != null)
    				((WButtonEditor) editor).addActionListener(windowPanel);
    		} else {
    			editor.addValueChangeListener(dataBinder);
    		}

    		// Default Focus
    		if (defaultFocusField == null && field.isDefaultFocus())
    			defaultFocusField = editor;

    		// stretch component to fill grid cell
    		editor.fillHorizontal();

    		Component fellow = editor.getComponent().getFellowIfAny(field.getColumnName());
    		if (fellow == null) {
    			editor.getComponent().setId(field.getColumnName());
    		}

    		// setup editor context menu
    		WEditorPopupMenu popupMenu = editor.getPopupMenu();
    		if (popupMenu == null) {
    			popupMenu = new WEditorPopupMenu(false, false, false, false, false, false, null);
    		}
    		if (popupMenu != null) {
    			if (editor instanceof ContextMenuListener)
    				popupMenu.addMenuListener((ContextMenuListener) editor);
    			popupMenu.setId(field.getColumnName() + "-popup");
    			this.appendChild(popupMenu);
    			if (!field.isFieldOnly()) {
    				Label label = editor.getLabel();
    				if (ClientInfo.isMobile()) {
    					WEditorPopupMenu finalPopupMenu = popupMenu;
    					label.addEventListener(Events.ON_CLICK, evt -> finalPopupMenu.open(label, "after_start"));
    				} else {
    					if (popupMenu.isZoomEnabled() && editor instanceof IZoomableEditor) {
    						label.addEventListener(Events.ON_CLICK, new ZoomListener((IZoomableEditor) editor));
    					}
    					popupMenu.addContextElement(label);
    				}
    			}
    			popupMenu.addSuggestion(field);
    			if (!ClientInfo.isMobile()) {
    				if (editor.getComponent() instanceof XulElement) {
    					popupMenu.addContextElement((XulElement) editor.getComponent());
    				}
    			}
    		}
    	} else if (defaultFocusField == null && field.isDefaultFocus()) {
    		defaultFocusField = editor;
    	}

    	return editor;
    }

    /**
     * Roll back partial editor registrations, listeners, popup menus, and layout components
     * created before an initial {@link IADTabpanelLayout#buildLayout} failure so a subsequent
     * retry starts from a clean state.
     */
    private void cleanupPartialInitialBuild() {
    	for (WEditor editor : editors) {
    		GridField field = editor.getGridField();
    		if (field != null) {
    			field.removePropertyChangeListener(editor);
    			Component popup = getFellowIfAny(field.getColumnName() + "-popup");
    			if (popup instanceof WEditorPopupMenu) {
    				popup.detach();
    			}
    		}
    		if (editor instanceof WButtonEditor buttonEditor) {
    			if (windowPanel != null) {
    				buttonEditor.removeActionListener(windowPanel);
    			}
    		} else {
    			editor.removeValuechangeListener(dataBinder);
    		}
    	}
    	editors.clear();
    	editorComps.clear();
    	toolbarButtonEditors.clear();
    	defaultFocusField = null;
    	allCollapsibleGroups = null;
    	if (formLayout != null) {
    		formLayout.clearLayout();
    	}
    }

    /**
     * Create heading component for a heading-only {@link GridField}.
     * @param field heading GridField
     * @return Div containing styled Label
     */
    protected Component createHeadingComponent(GridField field) {
    	Label label = new Label(field.getHeader());
    	Div div = new Div();
    	div.setSclass("form-label-heading");
    	if (field.getAD_LabelStyle_ID() > 0) {
    		MStyle style = MStyle.get(Env.getCtx(), field.getAD_LabelStyle_ID());
    		String cssStyle = style.buildStyle(ThemeManager.getTheme(), field);
    		if (MStyle.isSClass(cssStyle)) {
    			String sclass = cssStyle.substring(MStyle.SCLASS_PREFIX.length());
    			div.setSclass(sclass);
    		} else if (MStyle.isZClass(cssStyle)) {
    			String zclass = cssStyle.substring(MStyle.ZCLASS_PREFIX.length());
    			div.setZclass(zclass);
    		} else {
    			div.setStyle(cssStyle);
    		}
    	}
    	div.appendChild(label);
    	return div;
    }

    /**
     * Find editor for field
     * @param field
     * @return {@link WEditor} or null if not found
     */
	private WEditor findEditor(GridField field) {
		for(WEditor editor : editors) {
			if (editor.getGridField() == field)
				return editor;
		}
		return null;
	}

	private WButtonEditor findToolbarButtonEditor(GridField field) {
		for (WButtonEditor editor : toolbarButtonEditors) {
			if (editor.getGridField() == field)
				return editor;
		}
		return null;
	}

	private WEditor findFormEditor(GridField field) {
		for (WEditor editor : editors) {
			if (editor.getGridField() == field && !toolbarButtonEditors.contains(editor))
				return editor;
		}
		return null;
	}

	/**
	 * load toolbar buttons from AD_ToolBarButton
	 */
	private void loadToolbarButtons() {
		//get extra toolbar process buttons
        MToolBarButton[] mToolbarButtons = MToolBarButton.getProcessButtonOfTab(gridTab.getAD_Tab_ID(), null);
        for(MToolBarButton mToolbarButton : mToolbarButtons) {
        	Boolean access = MRole.getDefault().getProcessAccess(mToolbarButton.getAD_Process_ID());
        	if (access != null && access.booleanValue()) {
        		ToolbarProcessButton toolbarProcessButton = new ToolbarProcessButton(mToolbarButton, this, windowPanel, windowNo);
        		toolbarProcessButtons.add(toolbarProcessButton);
        	}
        }
        
        if (toolbarProcessButtons.size() > 0) {
        	int ids[] = MToolBarButtonRestrict.getProcessButtonOfTab(Env.getCtx(), Env.getAD_Role_ID(Env.getCtx()), gridTab.getAD_Tab_ID(), null);
        	if (ids != null && ids.length > 0) {
        		for(int id : ids) {
        			X_AD_ToolBarButton tbt = new X_AD_ToolBarButton(Env.getCtx(), id, null);
        			for(ToolbarProcessButton btn : toolbarProcessButtons) {
        				if (tbt.getComponentName().equals(btn.getColumnName())) {
        					toolbarProcessButtons.remove(btn);
        					break;
        				}
        			}
        		}
        	}
        }
	}

	@Override
	public void dynamicDisplay (int col)
	{
        if (!gridTab.isOpen())
        {
            return;
        }

        //css animation for slide
        HtmlBasedComponent formRoot = formLayout.getRootComponent();
        if (formRoot != null && formRoot.getSclass() != null && formRoot.getSclass().contains(SLIDE_RIGHT_OUT_CSS)) {
        	Executions.schedule(getDesktop(), e -> {
        		LayoutUtils.removeSclass(SLIDE_RIGHT_OUT_CSS, formRoot);
        		LayoutUtils.addSclass(SLIDE_RIGHT_IN_CSS, formRoot);
        		Executions.schedule(getDesktop(), e1 -> onAfterSlide(e1), new Event("onAfterSlide", formRoot));
        	}, new Event("onAfterSlideRightOut", formRoot));
        } else if (formRoot != null && formRoot.getSclass() != null && formRoot.getSclass().contains(SLIDE_LEFT_OUT_CSS)) {
        	Executions.schedule(getDesktop(), e -> {
        		LayoutUtils.removeSclass(SLIDE_LEFT_OUT_CSS, formRoot);
        		LayoutUtils.addSclass(SLIDE_LEFT_IN_CSS, formRoot);
        		Executions.schedule(getDesktop(), e1 -> onAfterSlide(e1), new Event("onAfterSlide", formRoot));
        	}, new Event("onAfterSlideLeftOut", formRoot));
        }

        //  Selective
        if (col > 0)
        {
            GridField changedField = gridTab.getField(col);
            String columnName = changedField.getColumnName();
            ArrayList<GridField> dependants = gridTab.getDependantFields(columnName);
            if (logger.isLoggable(Level.CONFIG)) logger.config("(" + gridTab.toString() + ") "
            			+ columnName + " - Dependents=" + dependants.size());
			if ( ! (   dependants.size() > 0
					|| changedField.getCallout().length() > 0
					|| Core.findCallout(gridTab.getTableName(), columnName).size() > 0)) 
			{
				for (WEditor comp : editors)
				{
					comp.updateStyle();
				}
				if (formLayout.hasDynamicDisplayDependency(columnName))
				{
					formLayout.dynamicDisplay(layoutContext, col);
				}
                return;
            }
        }

        boolean noData = gridTab.getRowCount() == 0;
        if (logger.isLoggable(Level.CONFIG)) logger.config(gridTab.toString() + " - Rows=" + gridTab.getRowCount());

        for (WEditor comp : editors)
        {
            GridField mField = comp.getGridField();
            if (mField != null)
            {
                if (mField.isDisplayed(true))       //  check context
                {
                    if (!comp.isVisible())
                    {
                        comp.setVisible(true);      //  visibility
                    }
                    if (noData)
                    {
                        comp.setReadWrite(false);
                    }
                    else
                    {
                        boolean rw = mField.isEditable(true);   //  r/w - check Context
                        if (rw && !comp.isReadWrite()) // IDEMPIERE-3421 - if it was read-only the list can contain direct values
                        	mField.refreshLookup();
                        comp.setReadWrite(rw);
                        comp.setMandatory(mField.isMandatory(true));    //  check context
                    	comp.dynamicDisplay();
                    }
                }
                else if (comp.isVisible())
                {
                    comp.setVisible(false);
                }
            }
            comp.updateStyle();
        }   //  all components

        formLayout.dynamicDisplay(layoutContext, col);

        if (listPanel.isVisible()) {
        	listPanel.dynamicDisplay(col);
        }
        
		for (ToolbarProcessButton btn : toolbarProcessButtons) {
			btn.dynamicDisplay();
			btn.readOnlyLogic();
			btn.pressedLogic();
		}

        Events.sendEvent(this, new Event(ON_DYNAMIC_DISPLAY_EVENT, this));
        echoDeferSetSelectedNodeEvent();
        if (logger.isLoggable(Level.CONFIG)) logger.config(gridTab.toString() + " - fini - " + (col<=0 ? "complete" : "seletive"));
    }   //  dynamicDisplay

	/**
	 * Handle after slide event
	 * @param e
	 */
	private void onAfterSlide(Event e) {
		//delay to let animation complete
		try {
			Thread.sleep(500);
		} catch (InterruptedException e1) {}
		HtmlBasedComponent formRoot = (e != null && e.getTarget() instanceof HtmlBasedComponent target)
				? target : formLayout.getRootComponent();
		if (formRoot != null) {
			LayoutUtils.removeSclass(SLIDE_LEFT_IN_CSS, formRoot);
			LayoutUtils.removeSclass(SLIDE_RIGHT_IN_CSS, formRoot);
		}
	}

	/**
	 * Echo set selected node event for tree
	 */
	private void echoDeferSetSelectedNodeEvent() {
		if (getAttribute(ON_DEFER_SET_SELECTED_NODE_ATTR) == null) {
        	setAttribute(ON_DEFER_SET_SELECTED_NODE_ATTR, Boolean.TRUE);
        	Events.echoEvent(ON_DEFER_SET_SELECTED_NODE, this, null);
        }
	}
	
    @Override
    public String getDisplayLogic()
    {
        return gridTab.getDisplayLogic();
    }

    @Override
    public String getTitle()
    {
        return gridTab.getName();
    } // getTitle

    @Override
    public String get_ValueAsString(String variableName)
    {
    	return new DefaultEvaluatee(getGridTab(), windowNo, tabNo).get_ValueAsString(Env.getCtx(), variableName);
    } // get_ValueAsString

    @Override
    public int getTabLevel()
    {
        return gridTab.getTabLevel();
    }

    @Override
    public String getTableName()
    {
        return gridTab.getTableName();
    }

    @Override
    public int getRecord_ID()
    {
        return gridTab.getRecord_ID();
    }

    @Override
    public boolean isCurrent()
    {
        return gridTab != null ? gridTab.isCurrent() : false;
    }

    /**
     * Get window number
     * @return windowNo
     */
    @Override
    public int getWindowNo()
    {
        return windowNo;
    }

    /**
     * Retrieve from DB.<br/>
     * Delegate to {@link GridTab#query(boolean)}
     */
    @Override
    public void query()
    {
    	boolean open = gridTab.isOpen();
        gridTab.query(false);
        if (listPanel.isVisible() && !open)
        	gridTab.getTableModel().fireTableDataChanged();
    }

    @Override
    public void query (boolean onlyCurrentRows, int onlyCurrentDays, int maxRows)
    {
    	boolean open = gridTab.isOpen();
        gridTab.query(onlyCurrentRows, onlyCurrentDays, maxRows);
        if (listPanel.isVisible() && !open)
        	gridTab.getTableModel().fireTableDataChanged();
    }

    @Override
	public void resetDetailForNewParentRecord ()
    {
    	boolean open = gridTab.isOpen();
        if (open) 
        {
        	gridTab.resetDetailForNewParentRecord();
        }
        else
        {
        	gridTab.setCurrentRow(-1, true);
        }
    }
    
    @Override
    public GridTab getGridTab()
    {
        return gridTab;
    }

    @Override
    public ADTreePanel getTreePanel()
    {
    	return treePanel;
    }

    /**
     * When tree should be visible
     * @return master, detail or both
     */
    public String getTreeDisplayedOn()
    {
    	return gridTab.getTreeDisplayedOn();
    }

    @Override
    public void refresh()
    {
        gridTab.dataRefresh();
    }

    @Override
    public void activate(boolean activate)
    {
    	if (activate) {
	    	if (getAttribute(ATTR_ON_ACTIVATE_POSTED) != null) {
	    		return;
	    	}
	    	
	    	setAttribute(ATTR_ON_ACTIVATE_POSTED, Boolean.TRUE);
    	}
    	
    	activated = activate;
        if (listPanel.isVisible()) {
        	if (activate)
        		listPanel.activate(gridTab);
        	else
        		listPanel.deactivate();
        } else {
        	if (activate) {
        		formContainer.setVisible(activate);
        		if (!isMobile() && !isDetailPaneMode())
        			focusToFirstEditor();
        	}
        }

        if (gridTab.getRecord_ID() > 0 && gridTab.isTreeTab() && treePanel != null) {
        	echoDeferSetSelectedNodeEvent();
        }
      
        Event event = new Event(ON_ACTIVATE_EVENT, this, activate);
        Events.postEvent(event);
    }

    @Override
    public void focusToFirstEditor() {
    	focusToFirstEditor(false);
    }
    
    /**
     * Delegate to {@link #focusToEditor(WEditor, boolean)}
     * @param checkCurrent
     */
    public void focusToFirstEditor(boolean checkCurrent) {
		WEditor toFocus = null;
		
		if (defaultFocusField != null 
				&& isEditorEffectivelyVisible(defaultFocusField) && defaultFocusField.isReadWrite()
				&& !(defaultFocusField instanceof WImageEditor)) {
			toFocus = defaultFocusField;
		}
		else
		{
			List<WEditor> orderedEditors = formLayout != null ? formLayout.getFocusOrderEditors(editors) : editors;
			for (WEditor editor : orderedEditors) {
				if (isEditorEffectivelyVisible(editor) && editor.isReadWrite()
					&& !(editor instanceof WImageEditor)) {
					toFocus = editor;
					break;
				}
			}
		}
		if (toFocus != null) {
			focusToEditor(toFocus, checkCurrent);
		}
	}

	private boolean isEditorEffectivelyVisible(WEditor editor) {
		if (editor == null || !editor.isVisible() || editor.getComponent() == null) {
			return false;
		}
		Component parent = editor.getComponent().getParent();
		if (parent == null) {
			return false;
		}
		while (parent != null && parent != this) {
			if (!parent.isVisible()) {
				return false;
			}
			if (parent instanceof Groupbox gb && !gb.isOpen()) {
				return false;
			}
			if (parent instanceof org.zkoss.zul.Tabpanel tp) {
				org.zkoss.zul.Tab linkedTab = tp.getLinkedTab();
				if (linkedTab == null || !linkedTab.isVisible() || !linkedTab.isSelected()) {
					return false;
				}
			}
			if (parent instanceof org.adempiere.webui.component.Row row
					&& row.getGroup() != null && !row.getGroup().isOpen()) {
				return false;
			}
			parent = parent.getParent();
		}
		return parent == this;
	}

    @SuppressWarnings("unchecked")
    @Override
	public void onEvent(Event event)
    {
    	if (event.getTarget() == listPanel.getListbox())
    	{    		
    		Events.sendEvent(this, new Event(ON_TOGGLE_EVENT, this));
    	}
    	else if (treePanel != null && event.getTarget() == treePanel.getTree()) {
    		Treeitem item =  treePanel.getTree().getSelectedItem();
    		if (item != null && item.getValue() != null)
    			navigateTo((DefaultTreeNode<MTreeNode>)item.getValue());
    	}
    	else if (ON_DEFER_SET_SELECTED_NODE.equals(event.getName())) {
    		removeAttribute(ON_DEFER_SET_SELECTED_NODE_ATTR);
    		setSelectedNode();
    	}
    	else if (WPaymentEditor.ON_SAVE_PAYMENT.equals(event.getName())) {
    		windowPanel.onSavePayment();
    	}
    	else if (ON_POST_INIT_EVENT.equals(event.getName())) {
    		if (isDetailVisible() && detailPane.getSelectedADTabpanel() != null) {
    			detailPane.getSelectedADTabpanel().activate(true);
    		}
    	}
    	else if (event.getTarget() instanceof South) {
    		if (detailPane != null) {
    			boolean openEvent = event instanceof OpenEvent; 
    			if (openEvent) {
    				OpenEvent oe = (OpenEvent)event;
    				onSouthEvent(oe.isOpen() ? SouthEvent.OPEN : SouthEvent.CLOSE);
    			} else {
    				onSouthEvent(SouthEvent.SLIDE);
    			}
    		}
    	}
    	else if (event.getName().equals(ON_SAVE_OPEN_PREFERENCE_EVENT)) {
    		Boolean value = (Boolean) event.getData();
    		int windowId = getGridTab().getAD_Window_ID();
    		int adTabId = getGridTab().getAD_Tab_ID();
    		if (windowId > 0 && adTabId > 0) {
    			Query query = new Query(Env.getCtx(), MTable.get(Env.getCtx(), I_AD_Preference.Table_ID), "AD_Window_ID=? AND Attribute=? AND AD_User_ID=? AND AD_Process_ID IS NULL AND PreferenceFor = 'W'", null);
    			int userId = Env.getAD_User_ID(Env.getCtx());
    			MPreference preference = query.setOnlyActiveRecords(true)
    										  .setApplyAccessFilter(true)
    										  .setClient_ID()
    										  .setParameters(windowId, adTabId+"|DetailPane.IsOpen", userId)
    										  .first();
    			if (preference == null || preference.getAD_Preference_ID() <= 0) {
    				preference = new MPreference(Env.getCtx(), 0, null);
    				preference.setAD_Window_ID(windowId);
    				preference.setAD_User_ID(userId);
    				preference.setAttribute(adTabId+"|DetailPane.IsOpen");
    			}
				preference.setValue(value ? "Y" : "N");
    			preference.saveEx();
    			//update current context
    			Env.getCtx().setProperty("P"+windowId+"|"+adTabId+"|DetailPane.IsOpen", value ? "Y" : "N");
    		}
    	}
    }

    /**
     * Set selected tree node for current row (if there's tree)
     */
	public void setSelectedNode() {
		if (gridTab.getRecord_ID() >= 0 && gridTab.isTreeTab() && treePanel != null) {
			setSelectedNode(gridTab.getRecord_ID());
		}
	}

	/**
	 * Handle open/close event of south panel (detail pane)
	 * @param event
	 */
    private void onSouthEvent(SouthEvent event) {
    	if (event == SouthEvent.OPEN || event == SouthEvent.CLOSE) {
    		boolean open = event == SouthEvent.OPEN ? true : false; 
    		Events.echoEvent(ON_SAVE_OPEN_PREFERENCE_EVENT, this, open);
    		if (!open)
    			return;
    	}
		
		if (detailPane.getParent() == null) {
			formContainer.appendSouth(detailPane);
		}
		
		IADTabpanel tabPanel = detailPane.getSelectedADTabpanel();	    
    	if (tabPanel != null) {
    		if (!tabPanel.isActivated() || !detailPane.isVisible()) {
    			if (!detailPane.isVisible())
    				detailPane.setVisible(true);
    			tabPanel.activate(true);
    		} else if (tabPanel.getGridView() != null){
    			tabPanel.getGridView().invalidateGridView();
    		}

	    	if (!tabPanel.isGridView()) {
	    		if (detailPane.getSelectedPanel().isToggleToFormView()) {
	    			detailPane.getSelectedPanel().afterToggle();
	    		} else {
	    			tabPanel.switchRowPresentation();
	    		}
	    	}	    		    	
    	}
    }
    
    /**
     * Is detail pane open/visible
     * @return true if detail pane is open/visible
     */
    private boolean isOpenDetailPane() {
    	if (isMobile())
    		return false;
    	boolean open = true;
    	int windowId = getGridTab().getAD_Window_ID();
		int adTabId = getGridTab().getAD_Tab_ID();
		if (windowId > 0 && adTabId > 0) {
			String preference = Env.getPreference(Env.getCtx(), windowId, adTabId+"|DetailPane.IsOpen", false);
			if (preference != null && preference.trim().length() > 0) {
				open = "Y".equals(preference);
			}
		}
    	return open;
    }

    /**
     * Get height of detail pane from user preference
     * @return height of detail pane from user preference
     */
    private String heigthDetailPane() {
    	String height = null;
    	int windowId = getGridTab().getAD_Window_ID();
		int adTabId = getGridTab().getAD_Tab_ID();
		if (windowId > 0 && adTabId > 0) {
			height = Env.getPreference(Env.getCtx(), windowId, adTabId+"|DetailPane.Height", false);
		}
    	return height;
    }

    /**
     * Get width of tree panel from user preference
     * @return width of tree panel from user preference (or default if no user preference)
     */
    private String widthTreePanel() {
    	String width = null;
    	int windowId = getGridTab().getAD_Window_ID();
    	int adTabId = getGridTab().getAD_Tab_ID();
    	if (windowId > 0 && adTabId > 0)
    		width = Env.getPreference(Env.getCtx(), windowId, adTabId+"|TreePanel.Width", false);
    	return Util.isEmpty(width) ? DEFAULT_PANEL_WIDTH : width;
    }

    /**
     * Navigate to a tree node
     * @param value
     */
    private void navigateTo(DefaultTreeNode<MTreeNode> value) {
    	MTreeNode treeNode = value.getData();
    	//  We Have a TreeNode
		int nodeID = treeNode.getNode_ID();

		//  Search all rows for mode id
		int size = gridTab.getRowCount();
		int row = -1;
		for (int i = 0; i < size; i++)
		{
			if (gridTab.getKeyID(i) == nodeID)
			{
				row = i;
				break;
			}
		}
		if (row == -1)
		{
			if (nodeID > 0 && logger.isLoggable(Level.WARNING))
				logger.log(Level.WARNING, "Tab does not have ID with Node_ID=" + nodeID);
			if (gridTab.getCurrentRow() >= 0) 
			{
				gridTab.setCurrentRow(gridTab.getCurrentRow(), true);
			}
			throw new AdempiereException(Msg.getMsg(Env.getCtx(),"RecordIsNotInCurrentSearch"));
		}

		windowPanel.onTreeNavigate(gridTab, row);				
	}

    @Override
	public void dataStatusChanged(DataStatusEvent e)
    {
    	//ignore background event
    	if (Executions.getCurrent() == null || e.isInitEdit()) return;

        int col = e.getChangedColumn();
        if (logger.isLoggable(Level.CONFIG)) logger.config("(" + gridTab + ") Col=" + col + ": " + e.toString());

        //  Process Callout
        GridField mField = gridTab.getField(col);
        if (mField != null
            && (mField.getCallout().length() > 0
            		|| (Core.findCallout(gridTab.getTableName(), mField.getColumnName())).size()>0
            		|| gridTab.hasDependants(mField.getColumnName())))
        {
	        // IDEMPIERE-4106 Refresh the list (lookup) on dependant fields was moved inside processFieldChange->processDependencies
            String msg = gridTab.processFieldChange(mField);     //  Dependencies & Callout
            if (msg.length() > 0)
            {
                Dialog.error(windowNo, msg);
            }
        }
        
        //update UI state
        if (!uiCreated)
        	createUI();
        dynamicDisplay(col);

        //sync tree 
        if (treePanel != null) 
        {
        	if (getTreeDisplayedOn().equals(MTab.TREEDISPLAYEDON_MasterTab))
        		treePanel.getParent().setVisible(!isDetailPaneMode());
        	else if (getTreeDisplayedOn().equals(MTab.TREEDISPLAYEDON_DetailTab))
        		treePanel.getParent().setVisible(isDetailPaneMode());

        	if ("Deleted".equalsIgnoreCase(e.getAD_Message()))
        	{
        		if (e.Record_ID != null && e.Record_ID instanceof Integer && ((Integer)e.Record_ID != gridTab.getRecord_ID()))
        			deleteNode((Integer)e.Record_ID);
        		else
        			setSelectedNode(gridTab.getRecord_ID());
        	}        		
        	else if (!e.isInserting())
        	{
        		boolean refresh=true;      		
        		Treeitem item = treePanel.getTree().getSelectedItem();
        		SimpleTreeModel model = (SimpleTreeModel)(TreeModel<?>) treePanel.getTree().getModel();
        		if (item != null && item.getValue() != null)
        		{
        			@SuppressWarnings("unchecked")
					MTreeNode treeNode = ((DefaultTreeNode<MTreeNode>) item.getValue()).getData();        		
            		if (treeNode.getNode_ID() == gridTab.getRecord_ID()){
            			setSelectedNode(gridTab.getRecord_ID());
            			refresh = false;
            		}
				}
        		// Remove the node if driven by value; will be re-added right after
           		if ("Saved".equals(e.getAD_Message()) && model.find(null, gridTab.getRecord_ID())!=null && isTreeDrivenByValue())
        			model.removeNode(model.find(null, gridTab.getRecord_ID()));
        		if ("Saved".equals(e.getAD_Message()) && model.find(null, gridTab.getRecord_ID())==null) 
        		{
					addNewNode();
        			if (isTreeDrivenByValue())
        				treePanel.prepareForRefresh();
				}
        		
        		if ("Saved".equals(e.getAD_Message()) && model.find(null, gridTab.getRecord_ID()) != null && !isTreeDrivenByValue())
        		{
        			DefaultTreeNode<Object> treeNode = model.find(null, gridTab.getRecord_ID());
        			if (treeNode != null) { // 
        				MTreeNode data = (MTreeNode) treeNode.getData();

        				String label = (isValueDisplayed() ? (gridTab.getValue("Value").toString() + " - ") : "") + gridTab.get_ValueAsString("Name");
        				if (!data.getName().equals(label)) {
        					data.setName(label);
        					treeNode.setData(data);
        				}
        			}
				}

        		if (refresh)
        		{
        			int AD_Tree_ID = Env.getContextAsInt (Env.getCtx(), getWindowNo(), "AD_Tree_ID", true);
        		
    				if (AD_Tree_ID != 0)
    				{
            			if (treePanel.initTree(AD_Tree_ID, windowNo))
            				echoDeferSetSelectedNodeEvent();
            			else
            				setSelectedNode(gridTab.getRecord_ID());
            			
            		}   
    				else
    				{
    					AD_Tree_ID = MTree.getDefaultAD_Tree_ID (Env.getAD_Client_ID(Env.getCtx()), gridTab.getKeyColumnName());
        				treePanel.prepareForRefresh();
            			int linkColId = MTree.get(Env.getCtx(), AD_Tree_ID, null).getParent_Column_ID();
            			String linkColName = null;
            			int linkID = 0;
            			if (linkColId > 0) {
            				linkColName = MColumn.getColumnName(Env.getCtx(), linkColId);
            				linkID = Env.getContextAsInt(Env.getCtx(), windowNo, linkColName, true);
            			}
            			if (treePanel.initTree(AD_Tree_ID, windowNo, linkColName, linkID))
            				echoDeferSetSelectedNodeEvent();
            			else
            				setSelectedNode(gridTab.getRecord_ID());
    				}
					
				}    

        	} else if (e.isInserting() && gridTab.getRecord_ID() < 0 && gridTab.getTabLevel() > 0
        			&& gridTab.getParentTab() != null && gridTab.getParentTab().getValue("AD_Tree_ID") != null)
        	{
    			int AD_Tree_ID = Integer.parseInt(gridTab.getParentTab().getValue("AD_Tree_ID").toString());
    			treePanel.initTree(AD_Tree_ID, windowNo);
    		}
        }
        
        //update list view
        if (listPanel.isVisible()) {
        	listPanel.updateListIndex();
        	listPanel.dynamicDisplay(col);
        	if (GridTable.DATA_REFRESH_MESSAGE.equals(e.getAD_Message()) || 
        		"Sorted".equals(e.getAD_Message())) {
        		listPanel.invalidateGridView();
        	}
        }
    }

    /**
     * Delete tree node by recordId
     * @param recordId
     */
    private void deleteNode(int recordId) {
		if (recordId <= 0) return;

		SimpleTreeModel model = (SimpleTreeModel)(TreeModel<?>) treePanel.getTree().getModel();

		if (treePanel.getTree().getSelectedItem() != null) {
			DefaultTreeNode<Object> treeNode =  treePanel.getTree().getSelectedItem().getValue();
			MTreeNode data = (MTreeNode) treeNode.getData();
			if (data.getNode_ID() == recordId) {
				model.removeNode(treeNode);
				return;
			}
		}

		DefaultTreeNode<Object> treeNode = model.find(null, recordId);
		if (treeNode != null) {
			model.removeNode(treeNode);
		}
	}

    /**
     * Add new tree node for current row
     */
	private void addNewNode() {
    	if (gridTab.getRecord_ID() > 0) {
	    	String name = (String)gridTab.getValue("Name");
			String description = (String)gridTab.getValue("Description");
			boolean summary = gridTab.getValueAsBoolean("IsSummary");
			String imageIndicator = (String)gridTab.getValue("Action");  //  Menu - Action
			//
			SimpleTreeModel model = (SimpleTreeModel)(TreeModel<?>) treePanel.getTree().getModel();
			DefaultTreeNode<Object> treeNode = model.getRoot();
			MTreeNode root = (MTreeNode) treeNode.getData();

			int parentID = root.getNode_ID();
			DefaultTreeNode<Object> parentNode = null;
			if (isTreeDrivenByValue()) {
				String value = gridTab.getValue("Value").toString();
				parentID = PO.retrieveIdOfParentValue(value, getTableName(), Env.getAD_Client_ID(Env.getCtx()), null);
				parentNode = model.find(treeNode, parentID);
				if (isValueDisplayed()) {
					name = value + " - " + name;
				}
			}
			MTreeNode node = new MTreeNode (gridTab.getRecord_ID(), 0, name, description,
					parentID, summary, imageIndicator, false, null);
			DefaultTreeNode<Object> newNode = new DefaultTreeNode<Object>(node);

			if (isTreeDrivenByValue() && parentNode != null) {
				model.addNode(parentNode, newNode, 0);
			} else {
				model.addNode(newNode);
			}

			int[] path = model.getPath(newNode);
			Treeitem ti = treePanel.getTree().renderItemByPath(path);
			treePanel.getTree().setSelectedItem(ti);			
    	}
	}

	/**
	 * Set selected tree node by recordId
	 * @param recordId
	 */
	private void setSelectedNode(int recordId) {
		if (recordId <= 0) return;
		
		//force on init render
		if (TreeUtils.isOnInitRenderPosted(treePanel.getTree()) || treePanel.getTree().getTreechildren() == null
			|| treePanel.getTree().getTreechildren().getItemCount() == 0) {
			treePanel.getTree().onInitRender();
		}

		SimpleTreeModel model = (SimpleTreeModel)(TreeModel<?>) treePanel.getTree().getModel();
		if (treePanel.getTree().getSelectedItem() != null) {
			Treeitem treeItem = treePanel.getTree().getSelectedItem();
			if (!treeItem.isLoaded()){
				return;
			}
			
			DefaultTreeNode<Object> treeNode = treeItem.getValue();
			 
			MTreeNode data = (MTreeNode) treeNode.getData();
			if (data.getNode_ID() == recordId) {
				int[] path = model.getPath(treeNode);
				Treeitem ti = treePanel.getTree().renderItemByPath(path);
				if (ti.getPage() == null) {
					echoDeferSetSelectedNodeEvent();
				}

				boolean changed = false;
				if (isValueDisplayed()) {
					String value = (String) gridTab.getValue("Value");
					String name = (String) gridTab.getValue("Name");
					String full = value + " - " + name;

					if (full != null && !full.equals(data.getName())) {
						data.setName(full);
						changed = true;
					}
				} else if (Env.isBaseLanguage(Env.getCtx(), "AD_Menu")) {
					String name = (String) gridTab.getValue("Name");
					if (name != null && !name.equals(data.getName())) {
						data.setName(name);
						changed = true;
					}				
				}

				Object summaryobj = gridTab.getValue("IsSummary");
				boolean summary = false;
				if (summaryobj != null) {
					if (summaryobj instanceof Boolean) {
						summary = ((Boolean)summaryobj).booleanValue();
					} else {
						summary = "Y".equals(summaryobj.toString());
					}
				}
				if (summary != data.isSummary()) {
					data.setSummary(summary);
					changed = true;
				}

				if (changed) {
					treeNode.setData(data);
				}
				
				return;
			}
		}
		
		DefaultTreeNode<Object> treeNode = model.find(null, recordId);
		if (treeNode != null) {
			int[] path = model.getPath(treeNode);
			Treeitem ti = treePanel.getTree().renderItemByPath(path);
			treePanel.getTree().selectItem(ti);
		} else {
			addNewNode();
		}
	}

	@Override
	public void switchRowPresentation() {
		HtmlBasedComponent formRoot = formLayout.getRootComponent();
		if (formLayout.isVisible()) {
			formLayout.setVisible(false);
			if (formRoot != null && formRoot.getParent() instanceof HtmlBasedComponent parent)
				parent.setStyle("");
		} else {
			formLayout.setVisible(true);
			if (formRoot != null && formRoot.getParent() instanceof HtmlBasedComponent parent)
				parent.setStyle("overflow-y: visible;");
		}
		
		listPanel.setVisible(!formLayout.isVisible());
		if (listPanel.isVisible()) {
			listPanel.refresh(gridTab);
			listPanel.scrollToCurrentRow();
			listPanel.invalidate();
		} else {
			listPanel.deactivate();
		}
		
		Events.sendEvent(this, new Event(ON_SWITCH_VIEW_EVENT, this));
	}
	

    
    /**
     * After Find window closes switch to grid view if configured
     * @return void
     */
    public void onAfterFind() {

 		if(!isGridView()) {
 			
 			String userPreference = Env.getContext(Env.getCtx(), MUserPreference.COLUMNNAME_ViewFindResult);
 			
 			// User preference "View find result" has priority, if "Always In Grid" is set
 			if( userPreference.equals(MUserPreference.VIEWFINDRESULT_AlwaysInGridView) ) {
 				switchRowPresentation();
 			}
 			
 			// If User preference "View find result" is set to "According To Threshold"
 			else if( 
 				userPreference.equals(MUserPreference.VIEWFINDRESULT_AccordingToThreshold) &&
 				this.getGridTab().getRowCount() >= Env.getContextAsInt(Env.getCtx(), MUserPreference.COLUMNNAME_GridAfterFindThreshold)
 			) {
 				switchRowPresentation();
 			}
 			
 			// If user preference for View is set to "Default" we will check ZK_GRID_AFTER_FIND system configuration
 			else if( MSysConfig.getBooleanValue(MSysConfig.ZK_GRID_AFTER_FIND, false, Env.getAD_Client_ID(Env.getCtx())) ) {
 				switchRowPresentation();
 			}
 			
 			// Last, fallback to default behavior - "Is single row" option for specific tab
 			else if( !gridTab.isSingleRow() ) {
 				switchRowPresentation();
 			}
 			
		}
    	
    }

	/**
	 * Listener for zoom event
	 */
	static class ZoomListener implements EventListener<Event> {

		private IZoomableEditor zoomableEditor;

		ZoomListener(IZoomableEditor editor) {
			zoomableEditor = editor;
		}

		public void onEvent(Event event) throws Exception {
			if (Events.ON_CLICK.equals(event.getName())) {
				zoomableEditor.actionZoom();
			}

		}

	}

	/**
	 * @see IADTabpanel#afterSave(boolean)
	 */
	@Override
	public void afterSave(boolean onSaveEvent) {
	}

	@Override
	public void focus() {
		if (formLayout.isVisible() && !isMobile())
			this.focusToFirstEditor(true);
		else
			listPanel.focus();
	}

	/**
	 * Set field focus by column name 
	 * @param columnName
	 */
	public void setFocusToField(String columnName) {
		if (!listPanel.isVisible()) {
			for (WEditor editor : editors) {
				if (toolbarButtonEditors.contains(editor)) {
					continue;
				}
				if (columnName.equals(editor.getColumnName())) {
					if (editor.isVisible()) {
						if (formLayout != null) {
							formLayout.revealEditor(editor);
						}
						if (isEditorEffectivelyVisible(editor)) {
							Clients.response(new AuFocus(editor.getComponent()));
						}
					}
					break;
				}
			}
		} else {
			listPanel.setFocusToField(columnName);
		}
	}

	/**
	 * @see IADTabpanel#onEnterKey()
	 */
	@Override
	public boolean onEnterKey() {
		if (listPanel.isVisible()) {
			return listPanel.onEnterKey();
		}
		return false;
	}

	@Override
	public boolean isGridView() {
		return listPanel.isVisible();
	}

	@Override
	public GridView getGridView() {
		return listPanel;
	}
	
	@Override
	public boolean isActivated() {
		return activated;
	}
	
	@Override
	public void setDetailPaneMode(boolean detailPaneMode) {
		if (this.detailPaneMode != detailPaneMode) {
			this.detailPaneMode = detailPaneMode;
			if (detailPaneMode) {
				detachDetailPane();
			} else {
				attachDetailPane();
			}
			ZKUpdateUtil.setVflex(this, "true");
			listPanel.setDetailPaneMode(detailPaneMode, gridTab);
		}		
	}

	/**
	 * Show detail pane
	 */
	private void attachDetailPane() {
		if (formContainer.getSouth() != null) {
			formContainer.getSouth().setVisible(true);
			if (formContainer.getSouth().isOpen()) {
				if (detailPane != null) {
					if (detailPane.getParent() != formContainer.getSouth())
						formContainer.appendSouth(detailPane);
					else
						detailPane.setVisible(true);
				}
			}
		}
	}

	/**
	 * Hide detail pane
	 */
	private void detachDetailPane() {
		if (formContainer.getSouth() != null) {
			formContainer.getSouth().setVisible(false);
			if (detailPane != null && detailPane.getParent() != null) {
				detailPane.setVisible(false);
			}
		}
	}
	
	@Override
	public List<Button> getToolbarButtons() {
		List<Button> buttonList = new ArrayList<Button>();
		for(WButtonEditor editor : toolbarButtonEditors) {
			if (editor.getComponent() != null 
					&& editor.getComponent().isVisible()) {
				buttonList.add(editor.getComponent());
			}
		}
		
		for(ToolbarProcessButton processButton : toolbarProcessButtons) {
			if (processButton.getButton().isVisible()) {
				buttonList.add(processButton.getButton());
			}
		}
		return buttonList;
	}

	@Override
	public boolean needSave(boolean rowChange, boolean onlyRealChange) {
		return getGridTab().needSave(rowChange, onlyRealChange);
	}

	@Override
	public boolean dataSave(boolean onSaveEvent) {
		return getGridTab().dataSave(onSaveEvent);
	}

	@Override
	public boolean isDetailPaneMode() {
		return this.detailPaneMode;
	}

	@Override
	public void setTabNo(int tabNo) {
		this.tabNo = tabNo;
	}

	@Override
	public int getTabNo() {
		return tabNo;
	}

	/**
	 * Activate selected detail tab if it is visible
	 */
	public void activateDetailIfVisible() {
		if (isDetailVisible()) {
			IADTabpanel tabPanel = detailPane.getSelectedADTabpanel();	    
	    	if (tabPanel != null && !tabPanel.isActivated()) {
		    	tabPanel.activate(true);
		    	if (!tabPanel.isGridView()) {
		    		tabPanel.switchRowPresentation();	
		    	}	    		    	
	    	} else if (tabPanel != null && !tabPanel.getGridTab().isCurrent()) {
	    		tabPanel.activate(true);
	    	} else if (tabPanel != null && tabPanel.isGridView()) {
	    		//ensure row indicator is not lost
    			RowRenderer<Object[]> renderer = tabPanel.getGridView().getListbox().getRowRenderer();
    			GridTabRowRenderer gtr = (GridTabRowRenderer)renderer;
    			org.zkoss.zul.Row row = gtr.getCurrentRow();
    			if (row != null)	
    				gtr.setCurrentRow(row);
	    	}
		}		
	}
	
	@Override
	public boolean isDetailVisible() {
		if (formContainer.getSouth() == null || !formContainer.getSouth().isVisible()
			|| !formContainer.getSouth().isOpen()) {
			return false;
		}
		
		return detailPane != null;
	}
	
	/**
	 * Is selected header tab has one or more detail tab
	 * @return true if selected tab has one or more detail/child tab
	 */
	public boolean hasDetailTabs() {
		if (formContainer.getSouth() == null || !formContainer.getSouth().isVisible()) {
			return false;
		}
		
		return detailPane != null && detailPane.getTabcount() > 0;
	}
	
	/**
	 * Set focus to next readwrite editor from ref
	 * @param ref
	 */
	@Override
	public void focusToNextEditor(WEditor ref) {
		boolean found = false;
		List<WEditor> orderedEditors = formLayout != null ? formLayout.getFocusOrderEditors(editors) : editors;
		for (WEditor editor : orderedEditors) {
			if (editor == ref) {
				found = true;
				continue;
			}
			if (found) {
				if (isEditorEffectivelyVisible(editor) && editor.isReadWrite()
					// note, no auto focus on next button - if interested in
					// focusing next button must implement to check if the button
					// is just showin in toolbar, just focus on window fields must be auto focused
					&& ! (editor instanceof WButtonEditor)) {
					focusToEditor(editor, false);
					break;
				}
			}
		}
	}
	
	/**
	 * Set focus to editor
	 * @param toFocus
	 * @param checkCurrent true to check if form currently has focus (using zk.currentFocus)
	 */
	protected void focusToEditor(WEditor toFocus, boolean checkCurrent) {
		Component c = toFocus.getComponent();
		if (c instanceof EditorBox) {
			c = ((EditorBox)c).getTextbox();
		} else if (c instanceof NumberBox) {
			c = ((NumberBox)c).getDecimalbox();
		} else if (c instanceof Urlbox) {
			c = ((Urlbox)c).getTextbox();
		}
		if (!checkCurrent) {
			((HtmlBasedComponent)c).focus();
		} else {
			StringBuilder script = new StringBuilder("(function(){let b=true;try{if (zk.currentFocus) {");
			script.append("let p=zk.Widget.$('#").append(formContainer.getCenter().getUuid()).append("');");
			script.append("if (zUtl.isAncestor(p, zk.currentFocus)) {");
			script.append("b=false;}}}catch(error){}");
			script.append("if(b){let w=zk.Widget.$('#").append(c.getUuid()).append("');w.focus(0);}");
			script.append("})()");
			Clients.response(new AuScript(script.toString()));
		}
	}

	@Override
	public void setParent(Component parent) {
		super.setParent(parent);
		if (parent != null) {
			listPanel.onADTabPanelParentChanged();
			if (ClientInfo.isMobile() && formLayout.getRootComponent() != null)
				setupFormSwipeListener(formLayout.getRootComponent());
		}
	}

	/**
	 * Is tree order by value
	 * @return true if tree is order by value
	 */
	private boolean isTreeDrivenByValue() {
		SimpleTreeModel model = (SimpleTreeModel)(TreeModel<?>) treePanel.getTree().getModel();
		boolean retValue = false;
		retValue = model.isTreeDrivenByValue();
		return retValue;
	}

	/**
	 * Is value shown in tree
	 * @return true if value is shown in tree
	 */
	private boolean isValueDisplayed() {
		SimpleTreeModel model = (SimpleTreeModel)(TreeModel<?>) treePanel.getTree().getModel();
		boolean retValue = false;
		retValue = model.isValueDisplayed();
		return retValue;
	}

	@Override
	public void onPageDetached(Page page) {
		if (formContainer.getSouth() != null) {
			if (formContainer.getSouth().isVisible() && formContainer.getSouth().isOpen()) {
				String height = formContainer.getSouth().getHeight();
				if (! Util.isEmpty(height))
					savePreference("DetailPane.Height", height);
			}
		}
		if (treePanel != null && formContainer.getWest() != null) {
			if (formContainer.getWest().isVisible() && formContainer.getWest().isOpen()) {
				String width = formContainer.getWest().getWidth();
				if (! Util.isEmpty(width))
					savePreference("TreePanel.Width", width);
			}
		}
		for(WEditor editor : editors) {
			editor.getComponent().setWidgetListener("onFocus", null);
		}
		super.onPageDetached(page);
	}

	/**
	 * Save user preference for this AD Window
	 * @param attribute
	 * @param value
	 */
	protected void savePreference(String attribute, String value)
	{
		int windowId = getGridTab().getAD_Window_ID();
		int adTabId = getGridTab().getAD_Tab_ID();
		if (windowId > 0 && adTabId > 0) {
			Query query = new Query(Env.getCtx(), MTable.get(Env.getCtx(), I_AD_Preference.Table_ID), "AD_Window_ID=? AND Attribute=? AND AD_User_ID=? AND AD_Process_ID IS NULL AND PreferenceFor = 'W'", null);
			int userId = Env.getAD_User_ID(Env.getCtx());
			MPreference preference = query.setOnlyActiveRecords(true)
					.setApplyAccessFilter(true)
					.setClient_ID()
					.setParameters(windowId, adTabId+"|"+attribute, userId)
					.first();
			if (preference == null || preference.getAD_Preference_ID() <= 0) {
				preference = new MPreference(Env.getCtx(), 0, null);
				preference.setAD_Window_ID(windowId);
				preference.setAD_User_ID(userId);
				preference.setAttribute(adTabId+"|"+attribute);
			}
			preference.setValue(value);
			preference.saveEx();
			//update current context
			Env.getCtx().setProperty("P"+windowId+"|"+adTabId+"|"+attribute, value);
		}
	}

	/**
	 * handle client info event
	 */
	protected void onClientInfo() {
		if (!uiCreated || gridTab == null) return;
		formLayout.onClientInfo(layoutContext);
		allCollapsibleGroups = formLayout.getCollapsibleGroups();
	}
	
	/**
	 * Is client using mobile browser
	 * @return true if client is mobile
	 */
	protected boolean isMobile() {
		return ClientInfo.isMobile();
	}
	
	@Override
	public void editorTraverse(Callback<WEditor> editorTaverseCallback) {
		editorTraverse(editorTaverseCallback, editors);		
	}

	@Override
	public boolean isEnableQuickFormButton()
	{
		boolean hasQuickForm = false;
		int tabID = getGridTab().getAD_Tab_ID();
		
		if (quickFormCache.containsKey(tabID))
		{
			hasQuickForm = quickFormCache.get(tabID);
		}
		else if (getGridTab() != null)
		{
			for (GridField field : getGridTab().getFields())
			{
				if (field.isQuickForm())
				{
					hasQuickForm = true;
					break;
				}
			}
			quickFormCache.put(tabID, hasQuickForm);
		}
		
		return hasQuickForm;
	}

	@Override
	public boolean isEnableCustomizeButton()
	{
		return isGridView();
	}

	@Override
	public void updateToolbar(ADWindowToolbar toolbar)
	{

	}

	@Override
	public void updateDetailToolbar(Toolbar toolbar)
	{

	}
	
	/**
	 * Get parent AD window
	 * @return {@link AbstractADWindowContent}
	 */
	public AbstractADWindowContent getADWindowContent()
	{
		return windowPanel;
	}

}

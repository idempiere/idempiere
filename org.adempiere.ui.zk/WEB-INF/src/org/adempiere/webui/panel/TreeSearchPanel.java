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

package org.adempiere.webui.panel;

import java.util.List;
import java.util.Set;
import java.util.TreeMap;

import org.adempiere.webui.adwindow.ADTreePanel;
import org.adempiere.webui.component.AutoComplete;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.Panel;
import org.adempiere.webui.component.SimpleTreeModel;
import org.adempiere.webui.component.ToolBarButton;
import org.adempiere.webui.theme.ThemeManager;
import org.adempiere.webui.util.DocumentSearch;
import org.adempiere.webui.util.Icon;
import org.adempiere.webui.util.TreeItemAction;
import org.adempiere.webui.util.TreeNodeAction;
import org.adempiere.webui.util.TreeUtils;
import org.adempiere.webui.util.ZKUpdateUtil;
import org.compiere.model.MTreeNode;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.zkoss.zk.au.out.AuScript;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.IdSpace;
import org.zkoss.zk.ui.event.DropEvent;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.event.SelectEvent;
import org.zkoss.zk.ui.util.Clients;
import org.zkoss.zul.A;
import org.zkoss.zul.Comboitem;
import org.zkoss.zul.DefaultTreeNode;
import org.zkoss.zul.Hlayout;
import org.zkoss.zul.Tree;
import org.zkoss.zul.Treechildren;
import org.zkoss.zul.Treeitem;
import org.zkoss.zul.Treerow;
import org.zkoss.zul.event.TreeDataEvent;
import org.zkoss.zul.event.TreeDataListener;
import org.zkoss.zul.impl.LabelElement;
import org.zkoss.zul.impl.LabelImageElement;

/**
 * Panel with combo search box for menu tree. <br/>
 * Use by {@link ADTreePanel}.
 * @author  <a href="mailto:agramdass@gmail.com">Ashley G Ramdass</a>
 * @date    Mar 3, 2007
 */
public class TreeSearchPanel extends Panel implements EventListener<Event>, TreeDataListener, IdSpace
{
	public static final String TREE_ROW_MOVABLE = "tree.row.movable";
	public static final String ON_POST_MOVE_EVENT = "onPostMove";
	public static final String TREE_MOVE_POPUP_PENDING = "tree.move.popup.pending";

	/**
	 * generated serial id
	 */
	private static final long serialVersionUID = -1659100374345282774L;

	private static final String ON_COMBO_SELECT_ECHO_EVENT = "onComboSelectEcho";
	private static final String ON_POST_SELECT_TREEITEM_EVENT = "onPostSelectTreeitem";
	protected static final String ON_POST_FIRE_TREE_EVENT = "onPostFireTreeEvent";
	/** <label>.<menuType> : TreeItem or Name : DefaultTreeNode */
	protected TreeMap<String, Object> treeNodeItemMap = new TreeMap<String, Object>();
	//values for combo auto complete
    protected String[] treeValues;
    protected String[] treeTypes;
    protected String[] treeDescription;
    protected String[] treeImages;

    private Label lblSearch;
    protected AutoComplete cmbSearch;

	protected Tree tree;

	protected String eventToFire;
	@SuppressWarnings("unused")
	private int m_windowno = 0;
	@SuppressWarnings("unused")
	private int m_tabno = 0;
	private Treeitem selectedItem;
	protected Hlayout layout;

	private Hlayout moveItemBox;

	private ToolBarButton moveItemBtn;

	private static final String PREFIX_DOCUMENT_SEARCH = "/";

	/**
     * @param tree
     */
    public TreeSearchPanel(Tree tree)
    {
    	this(tree, Events.ON_CLICK);
    }

    /**
     * @param tree
     * @param event
     */
    public TreeSearchPanel(Tree tree, String event)
    {
        super();
        this.tree = tree;
        this.eventToFire = event;
        init();
    }

    /**
     * @param tree
     * @param event
     */
    public TreeSearchPanel(Tree tree, String event, int windowno, int tabno)
    {
        super();
        this.tree = tree;
        this.eventToFire = event;
        m_windowno = windowno;
        m_tabno = tabno;
        init();
    }

    private static final String onComboSelectEchoScript = "(function(){let combo=zk('@combo').$();"
    		+ "let panel=zk('@this').$();"
    		+ "let comboitem=zk('@item').$();"
    		+ "let popupheight=combo.getPopupNode_().offsetHeight;"
    		+ "let evt = new zk.Event(panel, 'onComboSelectEcho', [comboitem.uuid, popupheight], {toServer: true});"
    		+ "zAu.send(evt);})()";
	
    /**
     * Layout panel
     */
    protected void init()
    {
    	layout = new Hlayout();
    	layout.setHflex("1");
    	layout.setValign("middle");
        lblSearch = new Label();
        lblSearch.setValue(Msg.getMsg(Env.getCtx(),"TreeSearch").replace("&", "") + ":");
        lblSearch.setTooltiptext(Msg.getMsg(Env.getCtx(),"TreeSearchText"));

        cmbSearch = new AutoComplete();
        cmbSearch.setAutodrop(true);
        cmbSearch.setAutocomplete(false);
       	cmbSearch.setId("treeSearchCombo");
       	cmbSearch.setSclass("tree-search-combo");
      
        cmbSearch.addEventListener(Events.ON_OK, this);
        cmbSearch.addEventListener(Events.ON_SELECT, new EventListener<SelectEvent<Comboitem,Object>>() {
			@Override
			public void onEvent(SelectEvent<Comboitem, Object> event)
					throws Exception {
				Set<Comboitem> set = event.getSelectedItems();
        		if (set.size() > 0) {
        			Comboitem item = set.iterator().next();
        			String script = onComboSelectEchoScript.replaceFirst("@combo", cmbSearch.getUuid())
        				.replaceFirst("@this", TreeSearchPanel.this.getUuid())
        				.replaceFirst("@item", item.getUuid());
        			AuScript response = new AuScript(script);
        			Clients.response(response);
        		}				
			}
		});

        ZKUpdateUtil.setHflex(cmbSearch, "1");
        ZKUpdateUtil.setHflex(lblSearch, "0");
        
        addEventListener(ON_COMBO_SELECT_ECHO_EVENT, this);
        addEventListener(ON_POST_SELECT_TREEITEM_EVENT, this);

        layout.appendChild(lblSearch);
        layout.appendChild(cmbSearch);
        //move selected treeitem, alternative to dnd
        moveItemBtn = new ToolBarButton();
        moveItemBtn.setSclass("tree-moveitem-btn");
        moveItemBtn.setIconSclass("z-icon-arrows-alt");
        moveItemBtn.setTooltiptext(Msg.getMsg(Env.getCtx(), "MoveSelectedTreeItem"));
        moveItemBtn.setVisible(false);
        layout.appendChild(moveItemBtn);
        moveItemBtn.addEventListener(Events.ON_CLICK, evt -> onMoveBtnClicked());
        tree.addEventListener(ON_POST_MOVE_EVENT, evt -> onPostMove(evt));
        tree.addEventListener(Events.ON_CANCEL, evt -> cancelMove());
        this.addEventListener(Events.ON_CANCEL, evt -> cancelMove());
        this.appendChild(layout);
        
        addEventListener(ON_POST_FIRE_TREE_EVENT, this);
        
        tree.addEventListener(Events.ON_SELECT, evt -> onSelect(evt));
    }

    /**
     * Cancel active move mode if any
     */
    public void cancelMove() {
    	boolean wasMoving = moveItemBox != null;
    	if (moveItemBox != null) {
    		clearMovingRowStyle((Component) moveItemBox.getAttribute("draggedComponent"));
    		moveItemBox.detach();
    		moveItemBox = null;
    	}
    	if (moveItemBtn != null) {
    		moveItemBtn.setSclass("tree-moveitem-btn");
    		moveItemBtn.removeAttribute("draggedComponent");
    	}
    	tree.removeAttribute(TREE_MOVE_POPUP_PENDING);
    	if (wasMoving) {
    		Treeitem ti = tree.getSelectedItem();
    		if (ti != null && ti.getPage() != null)
    			ti.focus();
    	}
    }

    /**
     * Remove moving highlight style from treerow
     * @param dragged
     */
    private void clearMovingRowStyle(Component dragged) {
    	if (dragged instanceof Treerow) {
    		Treerow row = (Treerow) dragged;
    		String sclass = row.getSclass();
    		if (sclass != null && sclass.contains("tree-row-moving")) {
    			row.setSclass(sclass.replace("tree-row-moving", "").trim());
    		}
    	}
    }

    /**
     * Handle onSelect event when move mode is active
     * @param evt
     */
    private void onSelect(Event evt) {
		if (moveItemBox != null) {
			evt.stopPropagation();
			Treeitem selected = tree.getSelectedItem();
			if (selected == null)
				return;
			Treerow selectedRow = selected.getTreerow();
			Component dragged = (Component) moveItemBox.getAttribute("draggedComponent");
			if (selectedRow == null || dragged == null || dragged.getPage() == null || selectedRow == dragged) {
				cancelMove();
				if (selectedRow != dragged) {
					Events.postEvent(Events.ON_SELECT, tree, selected);
				}
				return;
			}
			clearMovingRowStyle(dragged);
			DropEvent event = new DropEvent(Events.ON_DROP, selectedRow, dragged, 0, 0, 0, 0, 0);	
			moveItemBox.detach();
			moveItemBox = null;
			moveItemBtn.setSclass("tree-moveitem-btn");
			moveItemBtn.setAttribute("draggedComponent", dragged);
			tree.removeAttribute(TREE_MOVE_POPUP_PENDING);
			Events.postEvent(event);
			Events.postEvent(ON_POST_MOVE_EVENT, tree, selected);						
		}
	}
    
    /**
     * Handle onPostMove event
     * @param evt
     */
    private void onPostMove(Event evt) {
    	if (Boolean.TRUE.equals(tree.getAttribute(TREE_MOVE_POPUP_PENDING)))
    		return;
    	Treerow dragged = (Treerow) moveItemBtn.removeAttribute("draggedComponent");
    	if (dragged == null)
    		return;
    	Treeitem draggedItem = (Treeitem) dragged.getParent();
    	Treeitem item = evt.getData() instanceof Treeitem ? (Treeitem) evt.getData() : null;
    	Treeitem movedItem = null;
    	if (draggedItem != null && draggedItem.getValue() != null && item != null) {
    		if (item.getPage() != null && draggedItem.getValue().equals(item.getValue())) {
    			movedItem = item;
    		} else if (item.getNextSibling() instanceof Treeitem) {
    			Treeitem next = (Treeitem) item.getNextSibling();
    			if (next.getValue() != null && next.getValue().equals(draggedItem.getValue())) {
    				movedItem = next;
    			}
    		}
    	}
    	if (movedItem != null) {
    		select(movedItem);
    		movedItem.focus();
    		Events.postEvent(Events.ON_SELECT, tree, movedItem);
    	} else if (item == null || tree.getSelectedItem() == item) {
    		reconcileSelection(draggedItem);
    	}
    }

    /**
     * Restore source selection (or synchronize current selection) when a move does not complete
     * @param sourceItem original dragged tree item
     */
    private void reconcileSelection(Treeitem sourceItem) {
    	if (sourceItem != null && sourceItem.getPage() != null && sourceItem.getTree() == tree) {
    		select(sourceItem);
    		sourceItem.focus();
    		Events.postEvent(Events.ON_SELECT, tree, sourceItem);
    	} else {
    		Treeitem current = tree.getSelectedItem();
    		if (current != null && current.getPage() != null) {
    			Events.postEvent(Events.ON_SELECT, tree, current);
    		}
    	}
    }

    /**
     * Handle onClick event of {@link #moveItemBtn}
     */
	private void onMoveBtnClicked() {
		if (moveItemBox != null) {
			cancelMove();
			return;
		}
		Treeitem ti = tree.getSelectedItem();
		if (ti == null) return;
		Treerow tr = ti.getTreerow();
		if (tr == null) return;
		if (tr.getAttribute(TREE_ROW_MOVABLE) == null) return;
		moveItemBtn.setSclass("tree-moveitem-btn pressed");
		String existingSclass = tr.getSclass();
		tr.setSclass(Util.isEmpty(existingSclass) ? "tree-row-moving" : existingSclass + " tree-row-moving");
		moveItemBox = new Hlayout();
		moveItemBox.setSclass("tree-moveitem-box");
		ZKUpdateUtil.setHflex(moveItemBox, "1");
		String itemLabel = getLabel(ti);
		if (Util.isEmpty(itemLabel) && ti.getValue() != null) {
			itemLabel = ti.getValue().toString();
		}
		String msgText = Msg.getMsg(Env.getCtx(), "MoveSelectedTreeItem");
		String bannerText = Util.isEmpty(itemLabel) ? msgText : msgText + ": " + itemLabel;
		Label l = new Label(bannerText);
		l.setSclass("tree-moveitem-label");
		l.setTooltiptext(bannerText);
		ZKUpdateUtil.setHflex(l, "1");
		moveItemBox.appendChild(l);
		moveItemBox.setValign("middle");
		ToolBarButton btn = new ToolBarButton();
		btn.setIconSclass(Icon.getIconSclass(Icon.REMOVE));
		btn.setTooltiptext(Util.cleanAmp(Msg.getMsg(Env.getCtx(), "Cancel")));
		moveItemBox.appendChild(btn);
		moveItemBox.setAttribute("draggedComponent", tr);
		btn.addEventListener(Events.ON_CLICK, e -> cancelMove());
		this.insertBefore(moveItemBox, layout);
		ti.focus();
	}

	/**
	 * Add treeItem to {@link #treeNodeItemMap}
	 * @param treeItem
	 */
	protected void addTreeItem(Treeitem treeItem)
    {
        StringBuilder key = new StringBuilder(getLabel(treeItem)).append(".").append(treeItem.getAttribute(AbstractMenuPanel.MENU_TYPE_ATTRIBUTE));
        treeNodeItemMap.put(key.toString(), treeItem);
    }

	/**
	 * Add DefaultTreeNode to {@link #treeNodeItemMap}
	 * @param node
	 */
    protected void addTreeItem(DefaultTreeNode<?> node) {
    	Object data = node.getData();
    	if (data instanceof MTreeNode) {
    		MTreeNode mNode = (MTreeNode) data;
    		treeNodeItemMap.put(mNode.getName(), node);
    	}
	}

    /**
     * populate the searchable list
     */
    public void initialise()
    {
    	refreshSearchList();

        if (tree.getModel() != null)
        {
        	tree.getModel().addTreeDataListener(this);
        }
        cancelMove();
        if (moveItemBtn != null)
        {
        	Object model = tree.getModel();
        	boolean movable = model instanceof SimpleTreeModel && ((SimpleTreeModel) model).isItemDraggable();
        	moveItemBtn.setVisible(movable);
        }
    }

    /**
     * Populate list for auto complete combo ({@link #cmbSearch})
     */
	public void refreshSearchList() {
		treeNodeItemMap.clear();
		if (tree.getModel() == null) {
	    	TreeUtils.traverse(tree, new TreeItemAction() {
				public void run(Treeitem treeItem) {
					if (treeItem.isVisible())
						addTreeItem(treeItem);
				}
	    	});
		} else {
			TreeUtils.traverse(tree.getModel(), new TreeNodeAction() {
				public void run(DefaultTreeNode<?> treeNode) {
					addTreeItem(treeNode);
				}
	    	});
		}

    	treeValues = new String[treeNodeItemMap.size()];
    	treeDescription = new String[treeNodeItemMap.size()];
    	treeImages = new String[treeNodeItemMap.size()];
    	treeTypes = new String[treeNodeItemMap.size()];

    	int i = -1;
        for (Object value : treeNodeItemMap.values())
        {
        	i++;
        	if (value instanceof Treeitem)
        	{
        		Treeitem treeItem = (Treeitem) value;
        		treeValues[i] = getLabel(treeItem);
        		treeTypes[i]= String.valueOf(treeItem.getAttribute(AbstractMenuPanel.MENU_TYPE_ATTRIBUTE)); 
        		treeDescription[i] = treeItem.getTooltiptext();
        		treeImages[i] = getImage(treeItem);
        		if ((treeImages[i] == null || treeImages[i].trim().length() == 0) && isFolder(treeItem))
        		{
        			treeImages[i] = ThemeManager.getThemeResource("images/Folder16.png");
        		}
        	}
        	else if (value instanceof DefaultTreeNode)
        	{
        		DefaultTreeNode<?> sNode = (DefaultTreeNode<?>) value;
        		MTreeNode mNode = (MTreeNode) sNode.getData();
        		treeValues[i] = mNode.getName();
        		treeDescription[i] = mNode.getDescription();
        		String indicator = mNode.getImageIndiactor();
        		if (!Util.isEmpty(indicator) || mNode.isSummary())
        		{
	        		String imagePath = mNode.getImagePath(); 
	        		if (imagePath != null)
	        		{
	        			if (imagePath.startsWith("/images"))
	        			{
	        				imagePath = ThemeManager.getThemeResource(imagePath.substring(1));
	        			}
	        			else if (imagePath.startsWith("images"))
	        			{
	        				imagePath = ThemeManager.getThemeResource(imagePath);
	        			}
	        		}
	       			treeImages[i] = imagePath != null ? imagePath.intern() : null;
        		}
        	}
        }

        cmbSearch.setDescription(treeDescription);
        cmbSearch.setDict(treeValues);
        cmbSearch.setImages(treeImages);
        cmbSearch.setContents(treeTypes);
	}

	/**
	 * @param treeItem
	 * @return true if treeItem is folder
	 */
	protected boolean isFolder(Treeitem treeItem) {
		List<Component> list = treeItem.getChildren();
		for (Component c : list) {
			if (c instanceof Treechildren && ((Treechildren)c).getChildren().size() > 0) {
				return true;
			}
		}
		return false;
	}

	/**
	 * @param treeItem
	 * @return label for treeItem
	 */
	protected String getLabel(Treeitem treeItem) {
		String label = treeItem.getLabel();
        if (label == null || label.trim().length() == 0) 
        {
        	if (treeItem.getTreerow().getFirstChild().getFirstChild() != null &&
        		treeItem.getTreerow().getFirstChild().getFirstChild() instanceof LabelElement)
        	{
        		LabelElement element = (LabelElement) treeItem.getTreerow().getFirstChild().getFirstChild();
        		label = element.getLabel();
        	}
        }
        return label;
	}
	
	/**
	 * @param treeItem
	 * @return Image URL for treeItem
	 */
	protected String getImage(Treeitem treeItem) {
		String image = treeItem.getImage();
        if (image == null || image.trim().length() == 0) 
        {
        	if (treeItem.getTreerow().getFirstChild().getFirstChild() != null &&
        		treeItem.getTreerow().getFirstChild().getFirstChild() instanceof LabelImageElement)
        	{
        		LabelImageElement element = (LabelImageElement) treeItem.getTreerow().getFirstChild().getFirstChild();
        		image = element.getImage();
        	}
        }
        return image != null ? image.intern() : null;
	}

	/**
     * @param event
     * @see EventListener#onEvent(Event)
     */
	@Override
    public void onEvent(Event event)
    {
        if (cmbSearch.equals(event.getTarget()))
        {
        	if (!cmbSearch.isEnabled())
        		return;
        	
        	if (event.getName().equals(Events.ON_OK))
        	{
	        	selectedItem = null;
	            String value = cmbSearch.getValue();
	
	            if (value != null && value.trim().length() > 0
	            		&& value.substring(0, 1).equals(PREFIX_DOCUMENT_SEARCH))
	            {
	            	DocumentSearch search = new DocumentSearch();
	            	if (search.openDocumentsByDocumentNo(value.substring(1)))
	    				cmbSearch.setText(null);
	            	return;
	            }

	            for(Component comp : cmbSearch.getChildren())
        		{
	            	Comboitem item = (Comboitem) comp;
	            	if (item.getLabel().equals(value))
	            	{
	    				String type = cmbSearch.getContent(item);
	    				if (!Util.isEmpty(type))
	    					selectTreeitem(value+"."+type);
	    				else
	    					selectTreeitem(value);
	    				return;
					}
        		}
        	} 
        } 
        else if (event.getName().equals(ON_POST_FIRE_TREE_EVENT)) 
        {
        	cmbSearch.setEnabled(true);        	
        	cmbSearch.clearLastSel();
        }
        else if (event.getName().equals(ON_COMBO_SELECT_ECHO_EVENT))
        {
        	Object[] data = (Object[]) event.getData();
        	String uuid = (String) data[0];
        	int height = (Integer) data[1];
        	if (height == 0) 
        	{
        		List<Component> childs = cmbSearch.getChildren();
        		for(Component comp : childs)
        		{
        			if (comp.getUuid().equals(uuid))
        			{
        				Comboitem item = (Comboitem) comp;
        				String value = item.getLabel();
        				String type = cmbSearch.getContent(item);
        				if (!Util.isEmpty(type))
        					selectTreeitem(value+"."+type);
        				else
        					selectTreeitem(value);
        			}
        		}	        	
        	}
        	else
        	{
        		cmbSearch.clearLastSel();
        	}
        }
        else if (event.getName().equals(ON_POST_SELECT_TREEITEM_EVENT))
        {
        	onPostSelectTreeitem();
        }
    }

	/**
	 * Select tree item by value
	 * @param value
	 */
	private void selectTreeitem(String value) {
		if (Executions.getCurrent().getAttribute(getUuid()+".selectTreeitem") != null)
			return;
		
		Object node = treeNodeItemMap.get(value);
		Treeitem treeItem = null;
		if (node == null) {
			return;
		} else if (node instanceof Treeitem) {
		    treeItem = (Treeitem) node;
		} else {
			DefaultTreeNode<?> sNode = (DefaultTreeNode<?>) node;
			int[] path = tree.getModel().getPath(sNode);
			treeItem = tree.renderItemByPath(path);
			tree.setSelectedItem(treeItem);
		}
		if (treeItem != null)
		{
			selectedItem = treeItem;
			Executions.getCurrent().setAttribute(getUuid()+".selectTreeitem", Boolean.TRUE);
		    cmbSearch.setEnabled(false);
		    
		    select(treeItem);		    
		    Clients.showBusy(Msg.getMsg(Env.getCtx(), "Loading"));
		    Events.echoEvent(ON_POST_SELECT_TREEITEM_EVENT, this, null);
		}
	}

	/**
	 * Handle ON_POST_SELECT_TREEITEM_EVENT
	 */
    protected void onPostSelectTreeitem() {
    	Clients.clearBusy();
    	Event event = null;
    	if (eventToFire.equals(Events.ON_CLICK))
    	{
    		if (tree.getSelectedItem().getTreerow().getFirstChild().getFirstChild() instanceof A)
    		{
    			event = new Event(Events.ON_CLICK, tree.getSelectedItem().getTreerow().getFirstChild().getFirstChild());
    		}
    		else
    		{
    			event = new Event(Events.ON_CLICK, tree.getSelectedItem().getTreerow());
    		}
    	}
    	else
    		event = new Event(eventToFire, tree);
    	Events.postEvent(event);
    	Events.echoEvent(ON_POST_FIRE_TREE_EVENT, this, null);
    }

    /**
     * select selectedItem and make sure parent of selectedItem is open
     * @param selectedItem
     */
	public static void select(Treeitem selectedItem) {
		Treeitem parent = selectedItem.getParentItem();
		while (parent != null) {
			if (!parent.isOpen())
				parent.setOpen(true);

			parent = parent.getParentItem();
		}
		selectedItem.getTree().setSelectedItem(selectedItem);
	}

	/**
	 * @param event
	 * @see TreeDataListener#onChange(TreeDataEvent)
	 */
	public void onChange(TreeDataEvent event) {
		if (moveItemBox != null && event != null) {
			int type = event.getType();
			if (type == TreeDataEvent.INTERVAL_ADDED
					|| type == TreeDataEvent.INTERVAL_REMOVED
					|| type == TreeDataEvent.STRUCTURE_CHANGED) {
				cancelMove();
			}
		}
		refreshSearchList();
	}
	
	/**
	 * @return selected tree item
	 */
	public Treeitem getSelectedItem() {
		return selectedItem;
	}
}

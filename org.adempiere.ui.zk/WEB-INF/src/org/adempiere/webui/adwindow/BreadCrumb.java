/******************************************************************************
 * Copyright (C) 2012 Heng Sin Low                                            *
 * Copyright (C) 2012 Trek Global                 							  *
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
package org.adempiere.webui.adwindow;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.adempiere.webui.AdempiereWebUI;
import org.adempiere.webui.ClientInfo;
import org.adempiere.webui.LayoutUtils;
import org.adempiere.webui.adwindow.BreadCrumbParentContextHelper.FieldEntry;
import org.adempiere.webui.apps.AEnv;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.Menupopup;
import org.adempiere.webui.component.ToolBar;
import org.adempiere.webui.component.ToolBarButton;
import org.adempiere.webui.component.ZkCssHelper;
import org.adempiere.webui.event.ToolbarListener;
import org.adempiere.webui.session.SessionManager;
import org.adempiere.webui.theme.ITheme;
import org.adempiere.webui.theme.ThemeManager;
import org.adempiere.webui.util.Icon;
import org.adempiere.webui.window.WRecordInfo;
import org.compiere.model.DataStatusEvent;
import org.compiere.model.GridTab;
import org.adempiere.webui.shortcut.ShortcutEvent;
import org.adempiere.webui.shortcut.ShortcutManager;
import org.adempiere.webui.shortcut.ShortcutRegistry;
import org.adempiere.webui.shortcut.ShortcutScope;
import org.compiere.model.MRole;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.zkoss.zk.au.out.AuScript;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.Page;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.event.OpenEvent;
import org.zkoss.zk.ui.util.Clients;
import org.zkoss.zul.A;
import org.zkoss.zul.Div;
import org.zkoss.zul.Hlayout;
import org.zkoss.zul.Html;
import org.zkoss.zul.Menuitem;
import org.zkoss.zul.Popup;
import org.zkoss.zul.Span;
import org.zkoss.zul.Window;

/**
 * Bread crumb component for AD Window.<br/>
 * Represent the hierarchical navigation path of a tab
 * @author hengsin
 */
public class BreadCrumb extends Div implements EventListener<Event> {

	/**
	 * Event echo after ON_MOUSE_OVER event.
	 */
	private static final String ON_MOUSE_OVER_ECHO_EVENT = "onMouseOverEcho";
	
	/**
	 * This is echo after some delay after ON_MOUSE_OUT event (to close linkPopup).
	 * Also use as attribute to allow a rapid ON_MOUSE_OVER event to cancel the delay ON_MOUSE_OUT_ECHO_EVENT, thus keeping linkPopup open.
	 **/
	private static final String ON_MOUSE_OUT_ECHO_EVENT = "onMouseOutEcho";

	/** Delayed echo event after hovering over a parent breadcrumb link */
	private static final String ON_PARENT_MOUSE_OVER_ECHO_EVENT = "onParentMouseOverEcho";

	/** Delayed echo event after moving pointer off a parent breadcrumb link or popover */
	private static final String ON_PARENT_MOUSE_OUT_ECHO_EVENT = "onParentMouseOutEcho";

	/** Popup attribute marking a parent context popover opened explicitly via click/tap */
	private static final String PARENT_POPUP_PINNED_ATTR = "parentPopup.pinned";

	private static final int PARENT_HOVER_DELAY_MS = 400;
	private static final int PARENT_CLOSE_DELAY_MS = 350;

	/**
	 * generated serial id 
	 */
	private static final long serialVersionUID = -7841295036184729513L;
	
	private static final String BTNPREFIX = "Btn";
	
	/** west layout for paths to a tab (for e.g "Business Partner > Location") **/
	private Hlayout layout;

	/** record navigation buttons **/
	private ToolBarButton btnFirst, btnPrevious, btnNext, btnLast, btnRecordInfo, btnRecordSwitcher;

	/** searchable record switcher popup **/
	private RecordSwitcherPopup recordSwitcherPopup;
	
	/** Label:TabIndex. Link to other tabs at same level (i.e other child tabs of the same parent tab). **/
	private LinkedHashMap<String, String> links;

	@SuppressWarnings("unused")
	private int windowNo;
	
	/** BtnName:ToolBarButton. Map of all toolbar buttons. **/
	private HashMap<String, ToolBarButton> buttons = new HashMap<String, ToolBarButton>();

	/** Last DataStatusEvent from {@link AbstractADWindowContent#dataStatusChanged(DataStatusEvent)} **/
	private DataStatusEvent m_dse;

	/** Last data status text from {@link AbstractADWindowContent#dataStatusChanged(DataStatusEvent)} **/
	private String m_text;

	/** register ToolbarListener **/
	private ToolbarListener toolbarListener;

	/** east layout for record navigation buttons **/
	private Hlayout toolbarContainer;

	/** popup for link to other tabs at same level **/
	protected Menupopup linkPopup;

	/** popup displaying key parent record fields on hover/click **/
	protected Popup parentContextPopup;

	/** tracked parent path entries for inline summary refresh and popover lookup **/
	private final List<ParentPathEntry> parentEntries = new ArrayList<ParentPathEntry>();

	/** parent entry currently shown in {@link #parentContextPopup} **/
	private ParentPathEntry activePopupEntry;

	/** active (non-clickable) tab label in breadcrumb path **/
	private Label currentPathLabel;

	/** monotonic counters to cancel stale hover/close timers **/
	private int parentHoverSeq = 0;
	private int parentCloseSeq = 0;

	private GridTab m_gridTab;

	/** AD Window content part that own this bread crumb **/
	private AbstractADWindowContent windowContent;

	/**
	 * @param windowContent 
	 * @param windowNo
	 */
	public BreadCrumb(AbstractADWindowContent windowContent, int windowNo) {
		this.windowContent = windowContent;
		this.windowNo = windowNo;
		layout = new Hlayout();
		layout.setValign("middle");
		layout.setSpacing("0px");
		this.appendChild(layout);
		layout.setSclass("adwindow-breadcrumb-paths");

		this.setVisible(false);
		this.setSclass("adwindow-breadcrumb");
				
		toolbarContainer = new Hlayout();
		toolbarContainer.setSclass("adwindow-breadcrumb-toolbar");
		this.appendChild(toolbarContainer);
		
		ToolBar toolbar = new ToolBar();
		toolbarContainer.appendChild(toolbar);		
		btnFirst = createButton("First", "First", "First");
		toolbar.appendChild(btnFirst);
        btnPrevious = createButton("Previous", "Previous", "Previous");
        toolbar.appendChild(btnPrevious);
        btnRecordInfo = new ToolBarButton();
        btnRecordInfo.setLabel("");
        btnRecordInfo.setTooltiptext(Util.cleanAmp(Msg.getMsg(Env.getCtx(), "Who")));
        btnRecordInfo.addEventListener(Events.ON_CLICK, this);
        btnRecordInfo.setSclass("breadcrumb-record-info link");
        btnRecordInfo.setId("recordInfo");
        toolbar.appendChild(btnRecordInfo);
        btnRecordSwitcher = new ToolBarButton();
        btnRecordSwitcher.setId("BtnRecordSwitcher");
        btnRecordSwitcher.setIconSclass("z-icon-caret-down");
        btnRecordSwitcher.setSclass("breadcrumb-toolbar-button breadcrumb-switcher-btn");
        String switcherLabel = Msg.getMsg(Env.getCtx(), "JumpToRecord");
        if (Util.isEmpty(switcherLabel, true) || "JumpToRecord".equals(switcherLabel))
        	switcherLabel = "Jump to Record";
        String baseSwitcherTip = Util.cleanAmp(switcherLabel);
        btnRecordSwitcher.setTooltiptext(baseSwitcherTip);
        btnRecordSwitcher.setTabindex(0);
        btnRecordSwitcher.setDisabled(true);
        btnRecordSwitcher.addEventListener(Events.ON_CLICK, this);
        toolbar.appendChild(btnRecordSwitcher);
        btnNext = createButton("Next", "Next", "Next");
        toolbar.appendChild(btnNext);
        btnLast = createButton("Last", "Last", "Last");
        toolbar.appendChild(btnLast);
        ShortcutManager sm = ShortcutManager.getCurrent();
        if (sm != null) {
        	sm.bindTooltip(btnFirst, ShortcutRegistry.WINDOW_NAV_FIRST, btnFirst.getTooltiptext());
        	sm.bindTooltip(btnPrevious, ShortcutRegistry.WINDOW_NAV_PREVIOUS, btnPrevious.getTooltiptext());
        	sm.bindTooltip(btnRecordSwitcher, ShortcutRegistry.WINDOW_NAV_RECORD_SWITCHER, baseSwitcherTip);
        	sm.bindTooltip(btnNext, ShortcutRegistry.WINDOW_NAV_NEXT, btnNext.getTooltiptext());
        	sm.bindTooltip(btnLast, ShortcutRegistry.WINDOW_NAV_LAST, btnLast.getTooltiptext());
        }

		setClientAttribute(AdempiereWebUI.WIDGET_INSTANCE_NAME, "breadcrumb");
		
		this.addEventListener(ON_MOUSE_OUT_ECHO_EVENT, this);
		this.addEventListener(ON_PARENT_MOUSE_OVER_ECHO_EVENT, this);
		this.addEventListener(ON_PARENT_MOUSE_OUT_ECHO_EVENT, this);
	}

	/**
	 * Set toolbar listener
	 * @param listener
	 */
	public void setToolbarListener(ToolbarListener listener) {
		this.toolbarListener = listener;
	}
	
	/**
	 * Add path for tab
	 * @param label path label
	 * @param id path id
	 * @param clickable true to add clickable {@link BreadCrumbLink}, false to add text label
	 */
	public void addPath(String label, String id, boolean clickable) {
		addPath(label, id, clickable, null);
	}

	/**
	 * Add path for tab with optional parent {@link GridTab} context for inline summary and detail popover.
	 * @param label path label
	 * @param id path id
	 * @param clickable true to add clickable {@link BreadCrumbLink}, false to add text label
	 * @param gridTab ancestor {@link GridTab} (optional, used when {@code clickable} is true)
	 */
	public void addPath(String label, String id, boolean clickable, GridTab gridTab) {
		if (clickable) {
			Span segment = new Span();
			segment.setSclass("adwindow-breadcrumb-segment");
			if (layout.getChildren().size() > 0) {
				Label symbol = new Label();
				symbol.setSclass("adwindow-breadcrumb-separator");
				symbol.setValue(" > ");
				segment.appendChild(symbol);
			}

			BreadCrumbLink a = new BreadCrumbLink();
			a.setSclass("adwindow-breadcrumb-link");
			a.setLabel(label);
			a.setId("breadcrumb-"+id+"-"+label);
			a.setPathId(id);
			a.addEventListener(Events.ON_CLICK, this);
			segment.appendChild(a);

			if (gridTab != null) {
				Label summaryLabel = new Label();
				summaryLabel.setSclass("adwindow-breadcrumb-summary");
				String summary = BreadCrumbParentContextHelper.getInlineSummary(gridTab);
				if (!Util.isEmpty(summary, true)) {
					summaryLabel.setValue(" (" + summary + ")");
					summaryLabel.setVisible(true);
				} else {
					summaryLabel.setVisible(false);
				}
				a.appendChild(summaryLabel);

				A infoBtn = new A();
				infoBtn.setSclass("adwindow-breadcrumb-info-btn");
				if (ThemeManager.isUseFontIconForImage()) {
					infoBtn.setIconSclass("z-icon-info-circle");
				} else {
					infoBtn.setImage(ThemeManager.getThemeResource("images/Info16.png"));
				}
				infoBtn.setTooltiptext(Msg.getMsg(Env.getCtx(), "QuickInfo"));
				infoBtn.setVisible(BreadCrumbParentContextHelper.hasRecordContext(gridTab));
				segment.appendChild(infoBtn);

				final ParentPathEntry entry = new ParentPathEntry(label, id, a, summaryLabel, infoBtn, gridTab);
				parentEntries.add(entry);

				infoBtn.addEventListener(Events.ON_CLICK, e -> {
					parentHoverSeq++;
					parentCloseSeq++;
					if (isParentPopupOpenFor(entry) && isParentPopupPinned()) {
						closeParentContextPopup();
					} else {
						showParentContextPopup(entry, infoBtn, true);
					}
				});

				if (!ClientInfo.isMobile()) {
					a.addEventListener(Events.ON_MOUSE_OVER, e -> {
						if (isParentPopupPinned()) {
							return;
						}
						final int seq = ++parentHoverSeq;
						if (isParentPopupOpenFor(entry)) {
							parentCloseSeq++;
							return;
						}
						if (!BreadCrumbParentContextHelper.hasRecordContext(entry.gridTab)) {
							return;
						}
						String escapedPathId = entry.pathId.replace("\\", "\\\\").replace("'", "\\'");
						StringBuilder script = new StringBuilder("setTimeout(function(){let w=zk('#")
							.append(BreadCrumb.this.getUuid()).append("').$();")
							.append("if(w){let e=new zk.Event(w, '")
							.append(ON_PARENT_MOUSE_OVER_ECHO_EVENT)
							.append("', {seq:").append(seq).append(",pathId:'").append(escapedPathId).append("'}, {toServer:true});")
							.append("zAu.send(e);}},").append(PARENT_HOVER_DELAY_MS).append(")");
						Clients.response(new AuScript(script.toString()));
					});
					a.addEventListener(Events.ON_MOUSE_OUT, e -> {
						parentHoverSeq++;
						scheduleCloseParentContextPopup();
					});
				}
			}
			layout.appendChild(segment);
		} else {
			Span segment = new Span();
			segment.setSclass("adwindow-breadcrumb-segment adwindow-breadcrumb-current");
			if (layout.getChildren().size() > 0) {
				Label symbol = new Label();
				symbol.setSclass("adwindow-breadcrumb-separator");
				symbol.setValue(" > ");
				segment.appendChild(symbol);
			}
			Label pathLabel = new Label();
			pathLabel.setId("breadcrumb-"+id+"-"+label);
			pathLabel.setValue(label);
			pathLabel.setStyle("font-weight: bold");
			currentPathLabel = pathLabel;
			segment.appendChild(pathLabel);
			layout.appendChild(segment);
		}
	}
	
	/**
	 * Get parent BreadCrumbLinks
	 * @return list of parent links
	 */
	public List<BreadCrumbLink> getParentLinks() {
		List<BreadCrumbLink> parents = new ArrayList<BreadCrumbLink>();
		for (Component component : layout.getChildren()) {
			if (component instanceof BreadCrumbLink link) {
				parents.add(link);
			} else {
				for (Component child : component.getChildren()) {
					if (child instanceof BreadCrumbLink link) {
						parents.add(link);
					}
				}
			}
		}
		return parents;
	}

	private Label getCurrentPathLabel() {
		if (currentPathLabel != null && currentPathLabel.getParent() != null) {
			Component parent = currentPathLabel.getParent();
			if (parent == layout || parent.getParent() == layout) {
				return currentPathLabel;
			}
		}
		if (!layout.getChildren().isEmpty()) {
			Component last = layout.getChildren().get(layout.getChildren().size() - 1);
			if (last instanceof Label label) {
				return label;
			}
			if (!last.getChildren().isEmpty()) {
				Component innerLast = last.getChildren().get(last.getChildren().size() - 1);
				if (innerLast instanceof Label label) {
					return label;
				}
			}
		}
		return null;
	}
	
	/**
	 * Add links to other tabs at the same level
	 * @param links Label:TabIndex map
	 */
	public void addLinks(LinkedHashMap<String, String> links) {
		this.links = links;
		final Label pathLabel = getCurrentPathLabel();
		if (pathLabel == null)
			return;
		pathLabel.setStyle("cursor: pointer; font-weight: bold; padding-right: 10px;");
		EventListener<Event> listener = new EventListener<Event>() {
			@Override
			public void onEvent(Event event) throws Exception {
				if (linkPopup != null && linkPopup.getPage() != null && linkPopup.isVisible()) {
					if (event.getName().equals(Events.ON_MOUSE_OUT)) {
						linkPopup.setAttribute(ON_MOUSE_OUT_ECHO_EVENT, Boolean.TRUE);
						StringBuilder script = new StringBuilder("setTimeout(function(){let w=zk('#")
							.append(BreadCrumb.this.getUuid()).append("').$();")
							.append("let e=new zk.Event(w, '")
							.append(ON_MOUSE_OUT_ECHO_EVENT)
							.append("', null, {toServer:true});")
							.append("zAu.send(e);},500)");
						final AuScript response = new AuScript(script.toString());
						Clients.response(response);
					}
					return;
				}
				
				if (event.getName().equals(Events.ON_CLICK)) {
					if (linkPopup != null && linkPopup.getPage() != null)
						linkPopup.detach();
					linkPopup = new Menupopup();
					showLinksMenu(pathLabel);
				} else if (event.getName().equals(Events.ON_MOUSE_OVER)) {
					if (linkPopup == null || !linkPopup.isVisible()) {
						if (linkPopup != null && linkPopup.getPage() != null)
							linkPopup.detach();
						linkPopup = new Menupopup();
						StringBuilder script = new StringBuilder("setTimeout(function(){let w=zk('#")
							.append(event.getTarget().getUuid()).append("').$();")
							.append("let e=new zk.Event(w, '")
							.append(ON_MOUSE_OVER_ECHO_EVENT)
							.append("', null, {toServer:true});")
							.append("zAu.send(e);},500)");
						AuScript response = new AuScript(script.toString());
						Clients.response(response);
					}
				} else if (event.getName().equals(Events.ON_MOUSE_OUT)) {
					if (linkPopup != null && linkPopup.getPage() == null) {
						linkPopup = null;
					} 
				} else if (event.getName().equals(ON_MOUSE_OVER_ECHO_EVENT)) {
					if (linkPopup != null && linkPopup.getPage() == null) {
						showLinksMenu(pathLabel);
					}
				}
			}

			private void showLinksMenu(final Label pathLabel) {
				for(Map.Entry<String, String>entry : BreadCrumb.this.links.entrySet()) {
					final Menuitem item = new Menuitem();
					item.setLabel(entry.getValue());
					item.setValue(entry.getKey());
					item.addEventListener(Events.ON_CLICK, BreadCrumb.this);
					linkPopup.appendChild(item);
				}
				
				StringBuilder script = new StringBuilder("setTimeout(function(){let w=zk('#")
					.append(BreadCrumb.this.getUuid()).append("').$();")
					.append("let e=new zk.Event(w, '")
					.append(ON_MOUSE_OUT_ECHO_EVENT)
					.append("', null, {toServer:true});")
					.append("zAu.send(e);},500)");
				final AuScript response = new AuScript(script.toString());
				linkPopup.addEventListener(Events.ON_MOUSE_OUT, new EventListener<Event>() {
					@Override
					public void onEvent(Event event) throws Exception {
						if (linkPopup != null) {							
							linkPopup.setAttribute(ON_MOUSE_OUT_ECHO_EVENT, Boolean.TRUE);
							Clients.response(response);
						}
					}
				});
				linkPopup.addEventListener(Events.ON_MOUSE_OVER, new EventListener<Event>() {

					@Override
					public void onEvent(Event event) throws Exception {
						if (linkPopup != null && linkPopup.isVisible()) {
							linkPopup.removeAttribute(ON_MOUSE_OUT_ECHO_EVENT);
						}						
					}					
				});
				linkPopup.setPage(pathLabel.getPage());
				linkPopup.open(pathLabel, "after_start");
			}
		};
		pathLabel.addEventListener(Events.ON_CLICK, listener);
		pathLabel.addEventListener(Events.ON_MOUSE_OVER, listener);
		pathLabel.addEventListener(Events.ON_MOUSE_OUT, listener);
		pathLabel.addEventListener(ON_MOUSE_OVER_ECHO_EVENT, listener);
		if (ThemeManager.isUseFontIconForImage()) {
			pathLabel.setSclass("adwindow-breadcrumb-menu");
		} else {
			String imageUrl = Executions.getCurrent().encodeURL(ThemeManager.getThemeResource("images/downarrow.png"));		
			ZkCssHelper.appendStyle(pathLabel, "background: transparent url('" + imageUrl + "') no-repeat right center");
		}
	}

	@Override
	public void onEvent(Event event) throws Exception {
		if (event.getTarget() == btnRecordInfo) {
			if (m_dse == null
				|| m_dse.CreatedBy == null
				|| !MRole.getDefault().isShowPreference())
				return;

			String title = Msg.getMsg(Env.getCtx(), "Who") + m_text;
			WRecordInfo winfo = new WRecordInfo (title, m_dse, m_gridTab);
			winfo.addCallback(Window.AFTER_PAGE_DETACHED, t -> {
				ADWindow adwindow = ADWindow.findADWindow(BreadCrumb.this);
				if (adwindow != null)
					adwindow.getADWindowContent().focusToLastFocusEditor();
			});
		} else if (event.getTarget() == btnRecordSwitcher) {
			openRecordSwitcher();
		} else if (event.getTarget() == btnFirst) {
			if (toolbarListener != null)
				toolbarListener.onFirst();
		} else if (event.getTarget() == btnPrevious) {
			if (toolbarListener != null)
				toolbarListener.onPrevious();
		} else if (event.getTarget() == btnNext) {
			if (toolbarListener != null)
				toolbarListener.onNext();
		} else if (event.getTarget() == btnLast) {
			if (toolbarListener != null)
				toolbarListener.onLast();
		} else if (event.getName().equals(ON_MOUSE_OUT_ECHO_EVENT)) {
			if (linkPopup != null && linkPopup.getPage() != null && linkPopup.isVisible()
				&& linkPopup.getAttribute(ON_MOUSE_OUT_ECHO_EVENT) != null) {
				linkPopup.detach();
				linkPopup = null;
			}
		} else if (event.getName().equals(ON_PARENT_MOUSE_OVER_ECHO_EVENT)) {
			if (!LayoutUtils.isReallyVisible(this)) {
				return;
			}
			Object data = event.getData();
			if (data instanceof Map<?, ?> map) {
				Object seqObj = map.get("seq");
				Object pathIdObj = map.get("pathId");
				if (seqObj instanceof Number seq && seq.intValue() == parentHoverSeq && pathIdObj != null) {
					String pathId = pathIdObj.toString();
					for (ParentPathEntry entry : parentEntries) {
						if (pathId.equals(entry.pathId)) {
							showParentContextPopup(entry, entry.link, false);
							break;
						}
					}
				}
			}
		} else if (event.getName().equals(ON_PARENT_MOUSE_OUT_ECHO_EVENT)) {
			Object data = event.getData();
			if (data instanceof Number seq && seq.intValue() == parentCloseSeq) {
				if (parentContextPopup != null && !Boolean.TRUE.equals(parentContextPopup.getAttribute(PARENT_POPUP_PINNED_ATTR))) {
					closeParentContextPopup();
				}
			}
		} else {
			if (event.getTarget() instanceof BreadCrumbLink) {
				parentHoverSeq++;
				closeParentContextPopup();
			}
			Events.sendEvent(this, event);
		}
	}

	/**
	 * Remove all path and links
	 */
	public void reset() {
		parentHoverSeq++;
		parentCloseSeq++;
		closeParentContextPopup();
		parentEntries.clear();
		currentPathLabel = null;
		layout.getChildren().clear();
		this.links = null;
	}

	/**
	 * Refresh inline parent summaries and info button visibility from live ancestor {@link GridTab} data.
	 */
	public void refreshParentContext() {
		for (ParentPathEntry entry : parentEntries) {
			String summary = BreadCrumbParentContextHelper.getInlineSummary(entry.gridTab);
			if (!Util.isEmpty(summary, true)) {
				entry.summaryLabel.setValue(" (" + summary + ")");
				entry.summaryLabel.setVisible(true);
			} else {
				entry.summaryLabel.setValue("");
				entry.summaryLabel.setVisible(false);
			}
			entry.infoBtn.setVisible(BreadCrumbParentContextHelper.hasRecordContext(entry.gridTab));
		}
		if (parentContextPopup != null && parentContextPopup.getPage() != null && parentContextPopup.isVisible()) {
			closeParentContextPopup();
		}
	}

	private boolean isParentPopupOpenFor(ParentPathEntry entry) {
		return parentContextPopup != null
				&& parentContextPopup.getPage() != null
				&& parentContextPopup.isVisible()
				&& activePopupEntry == entry;
	}

	private boolean isParentPopupPinned() {
		return parentContextPopup != null
				&& parentContextPopup.getPage() != null
				&& parentContextPopup.isVisible()
				&& Boolean.TRUE.equals(parentContextPopup.getAttribute(PARENT_POPUP_PINNED_ATTR));
	}

	private void scheduleCloseParentContextPopup() {
		if (parentContextPopup == null || parentContextPopup.getPage() == null || !parentContextPopup.isVisible()) {
			return;
		}
		if (isParentPopupPinned()) {
			return;
		}
		final int seq = ++parentCloseSeq;
		StringBuilder script = new StringBuilder("setTimeout(function(){let w=zk('#")
			.append(BreadCrumb.this.getUuid()).append("').$();")
			.append("if(w){let e=new zk.Event(w, '")
			.append(ON_PARENT_MOUSE_OUT_ECHO_EVENT)
			.append("', ").append(seq).append(", {toServer:true});")
			.append("zAu.send(e);}},").append(PARENT_CLOSE_DELAY_MS).append(")");
		Clients.response(new AuScript(script.toString()));
	}

	/**
	 * Close and detach the parent context popup if open.
	 */
	public void closeParentContextPopup() {
		if (parentContextPopup != null) {
			if (parentContextPopup.getPage() != null) {
				parentContextPopup.detach();
			}
			parentContextPopup = null;
		}
		activePopupEntry = null;
	}

	private boolean isNarrowViewport() {
		ClientInfo clientInfo = SessionManager.getSessionApplication() != null
				? SessionManager.getSessionApplication().getClientInfo() : null;
		return clientInfo != null && clientInfo.desktopWidth > 0
				&& clientInfo.desktopWidth <= ClientInfo.SMALL_WIDTH;
	}

	private void showParentContextPopup(ParentPathEntry entry, Component anchor, boolean pinnedByClick) {
		if (entry == null || anchor == null || anchor.getPage() == null) {
			return;
		}
		if (!pinnedByClick && isParentPopupPinned()) {
			return;
		}
		closeParentContextPopup();
		if (linkPopup != null && linkPopup.getPage() != null) {
			linkPopup.detach();
			linkPopup = null;
		}

		List<FieldEntry> fields = BreadCrumbParentContextHelper.getPopoverFields(entry.gridTab);
		String statusLine = BreadCrumbParentContextHelper.getParentStatusLine(entry.gridTab);
		boolean emptyContent = fields.isEmpty() && Util.isEmpty(statusLine, true);
		if (emptyContent && !pinnedByClick) {
			return;
		}
		parentCloseSeq++;

		Popup popup = new Popup();
		popup.setSclass("adwindow-breadcrumb-parent-popup");
		if (pinnedByClick) {
			popup.setAttribute(PARENT_POPUP_PINNED_ATTR, Boolean.TRUE);
		}

		Div header = new Div();
		header.setSclass("adwindow-breadcrumb-parent-popup-header");
		Label title = new Label(entry.label);
		title.setSclass("adwindow-breadcrumb-parent-popup-title");
		header.appendChild(title);
		if (pinnedByClick) {
			A closeBtn = new A();
			closeBtn.setSclass("adwindow-breadcrumb-parent-popup-close");
			if (ThemeManager.isUseFontIconForImage()) {
				closeBtn.setIconSclass("z-icon-times");
			} else {
				closeBtn.setLabel("\u00D7");
			}
			closeBtn.setTooltiptext(Util.cleanAmp(Msg.getMsg(Env.getCtx(), "Close")));
			closeBtn.addEventListener(Events.ON_CLICK, e -> closeParentContextPopup());
			header.appendChild(closeBtn);
		}
		popup.appendChild(header);

		if (!fields.isEmpty()) {
			Div body = new Div();
			body.setSclass("adwindow-breadcrumb-parent-popup-body");
			Div grid = new Div();
			grid.setSclass("adwindow-breadcrumb-parent-popup-grid");
			for (FieldEntry field : fields) {
				Label lbl = new Label(field.label());
				lbl.setSclass("adwindow-breadcrumb-parent-popup-label");
				Label val = new Label(field.value());
				val.setSclass("adwindow-breadcrumb-parent-popup-value");
				grid.appendChild(lbl);
				grid.appendChild(val);
			}
			body.appendChild(grid);
			popup.appendChild(body);
		} else if (emptyContent) {
			Div body = new Div();
			body.setSclass("adwindow-breadcrumb-parent-popup-body");
			Label emptyLabel = new Label(Msg.getMsg(Env.getCtx(), "NotAvailable"));
			emptyLabel.setSclass("adwindow-breadcrumb-parent-popup-empty");
			body.appendChild(emptyLabel);
			popup.appendChild(body);
		}

		if (!Util.isEmpty(statusLine, true)) {
			Div footer = new Div();
			footer.setSclass("adwindow-breadcrumb-parent-popup-statusline");
			Html html = new Html(AEnv.sanitize(statusLine));
			footer.appendChild(html);
			popup.appendChild(footer);
		}

		if (!ClientInfo.isMobile()) {
			popup.addEventListener(Events.ON_MOUSE_OVER, e -> parentCloseSeq++);
			popup.addEventListener(Events.ON_MOUSE_OUT, e -> scheduleCloseParentContextPopup());
		}
		popup.addEventListener(Events.ON_OPEN, e -> {
			if (e instanceof OpenEvent oe && !oe.isOpen()) {
				if (parentContextPopup == popup) {
					closeParentContextPopup();
				}
			}
		});

		parentContextPopup = popup;
		activePopupEntry = entry;
		popup.setPage(anchor.getPage());
		if (isNarrowViewport()) {
			popup.open(this, "after_center");
		} else {
			popup.open(anchor, "after_start");
		}
	}

	private static final class ParentPathEntry {
		final String label;
		final String pathId;
		final BreadCrumbLink link;
		final Label summaryLabel;
		final A infoBtn;
		final GridTab gridTab;

		ParentPathEntry(String label, String pathId, BreadCrumbLink link, Label summaryLabel, A infoBtn, GridTab gridTab) {
			this.label = label;
			this.pathId = pathId;
			this.link = link;
			this.summaryLabel = summaryLabel;
			this.infoBtn = infoBtn;
			this.gridTab = gridTab;
		}
	}

	/**
	 * Enable/disable first record and previous record toolbar button 
	 * @param enabled
	 */
    public void enableFirstNavigation(boolean enabled)
    {
        this.btnFirst.setDisabled(!enabled);
        this.btnPrevious.setDisabled(!enabled);
    }

    /**
     * Enable or disable the next record and last record toolbar button
     * @param enabled
     */
    public void enableLastNavigation(boolean enabled)
    {
        this.btnLast.setDisabled(!enabled);
        this.btnNext.setDisabled(!enabled);
    }

    /**
     * Create toolbar button.
     * @param name
     * @param image
     * @param tooltip
     * @return {@link ToolBarButton}
     */
	private ToolBarButton createButton(String name, String image, String tooltip)
    {
    	ToolBarButton btn = new ToolBarButton("");
        btn.setName(BTNPREFIX+name);
        btn.setId(name);
        Executions.createComponents(ThemeManager.getPreference(), this, null);
        String size = Env.getContext(Env.getCtx(), ITheme.ZK_TOOLBAR_BUTTON_SIZE);
    	String suffix = "24.png";
    	if (!Util.isEmpty(size)) 
    	{
    		suffix = size + ".png";
    	}
    	if (ThemeManager.isUseFontIconForImage())
    		btn.setIconSclass(Icon.getIconSclass(image+"Record"));
    	else
    		btn.setImage(ThemeManager.getThemeResource("images/"+image + suffix));
        btn.setTooltiptext(Msg.getMsg(Env.getCtx(),tooltip));
        btn.setSclass("breadcrumb-toolbar-button");
        
        buttons.put(name, btn);
        this.appendChild(btn);
        //make toolbar button last to receive focus
        btn.setTabindex(0);
        btn.addEventListener(Events.ON_CLICK, this);
        btn.setDisabled(true);

        return btn;
    }
	
	/**
	 * Set record info text
     * @param text
     */
    public void setStatusDB (String text)
    {
        setStatusDB(text, null, null);
    }

    /**
     * Data status from {@link AbstractADWindowContent#dataStatusChanged(DataStatusEvent)}
     * @param text record info text (for e.g 1/1)
     * @param dse
     * @param gridTab 
     */
    public void setStatusDB (String text, DataStatusEvent dse, GridTab gridTab)
    {
        if (text == null || text.length() == 0)
        {
            btnRecordInfo.setLabel("");
        }
        else
        {
        	if (text.indexOf("-1/0") >= 0)
        		text = text.replace("-1/0", "0/0");
        	btnRecordInfo.setLabel(text);
        }

        m_text = text;
        m_dse = dse;
        if (m_dse != null) {
        	enableFirstNavigation(m_dse.getCurrentRow() > 0);
        	enableLastNavigation(m_dse.getTotalRows() > m_dse.getCurrentRow()+1);
        }
        m_gridTab = gridTab;
        if (btnRecordSwitcher != null) {
        	boolean enableSwitcher = m_gridTab != null && !m_gridTab.isSortTab() && m_gridTab.getRowCount() > 1;
        	btnRecordSwitcher.setDisabled(!enableSwitcher);
        }
    }

	/**
	 * Open searchable record switcher popup anchored to breadcrumb
	 */
	public void openRecordSwitcher() {
		if (m_gridTab == null || m_gridTab.isSortTab() || m_gridTab.getRowCount() <= 1 || windowContent == null)
			return;
		if (recordSwitcherPopup == null)
			recordSwitcherPopup = new RecordSwitcherPopup();
		recordSwitcherPopup.openFor(btnRecordSwitcher, m_gridTab,
				rowIdx -> windowContent.onRecordNavigate(m_gridTab, rowIdx,
						navigated -> {
							if (Boolean.TRUE.equals(navigated))
								windowContent.focusToActivePanel();
						}),
				() -> windowContent.focusToLastFocusEditor());
	}
        
	@Override
	public void onPageDetached(Page page) {
		super.onPageDetached(page);
		if (linkPopup != null)
			linkPopup.detach();
		if (recordSwitcherPopup != null)
			recordSwitcherPopup.detach();
		closeParentContextPopup();
		
		try {
			ShortcutManager sm = ShortcutManager.getCurrent();
			if (sm != null) {
				sm.unregisterHandler(this);
			}
		} catch (Exception e){}
	}

	/**
	 * Set visibility of record navigation toolbar
	 * @param visible
	 */
	public void setNavigationToolbarVisibility(boolean visible) {
		toolbarContainer.setVisible(visible);
	}

	/**
	 * Are there one or more parent link
	 * @return true if there are one or more parent link
	 */
	public boolean hasParentLink() {
		for (Component c : layout.getChildren()) {
			if (c instanceof BreadCrumbLink) {
				return true;
			}
			for (Component child : c.getChildren()) {
				if (child instanceof BreadCrumbLink) {
					return true;
				}
			}
		}
		return false;
	}
	
	@Override
	public void onPageAttached(Page newpage, Page oldpage) {
		super.onPageAttached(newpage, oldpage);
		if (newpage != null) {
			ShortcutManager sm = ShortcutManager.getCurrent();
			if (sm != null) {
				sm.registerHandler(ShortcutScope.WINDOW, this,
						java.util.Set.of(
								ShortcutRegistry.WINDOW_NAV_PREVIOUS,
								ShortcutRegistry.WINDOW_NAV_NEXT,
								ShortcutRegistry.WINDOW_NAV_FIRST,
								ShortcutRegistry.WINDOW_NAV_LAST,
								ShortcutRegistry.WINDOW_NAV_RECORD_SWITCHER),
						this::onShortcutEvent);
			}
		}
	}

	private boolean onShortcutEvent(ShortcutEvent event) {
		if (!LayoutUtils.isReallyVisible(this))
			return false;
		if (windowContent != null && windowContent.getOpenQuickFormTabs().size() > 0)
			return false;
		if (windowContent != null && windowContent.isBlock())
			return false;

		String actionId = event.getActionId();
		if (ShortcutRegistry.WINDOW_NAV_PREVIOUS.equals(actionId)) {
			if (toolbarListener != null) {
				toolbarListener.onPrevious();
				return true;
			}
		} else if (ShortcutRegistry.WINDOW_NAV_NEXT.equals(actionId)) {
			if (toolbarListener != null) {
				toolbarListener.onNext();
				return true;
			}
		} else if (ShortcutRegistry.WINDOW_NAV_FIRST.equals(actionId)) {
			if (toolbarListener != null) {
				toolbarListener.onFirst();
				return true;
			}
		} else if (ShortcutRegistry.WINDOW_NAV_LAST.equals(actionId)) {
			if (toolbarListener != null) {
				toolbarListener.onLast();
				return true;
			}
		} else if (ShortcutRegistry.WINDOW_NAV_RECORD_SWITCHER.equals(actionId)) {
			if (toolbarContainer.isVisible() && btnRecordSwitcher != null && !btnRecordSwitcher.isDisabled()) {
				openRecordSwitcher();
				return true;
			}
		}
		return false;
	}
	
	/**
	 * Is previous button enable
	 * @return true if previous button is enable
	 */
	public boolean isPreviousEnabled() {
		return !btnPrevious.isDisabled();
	}
	
	/**
	 * Is next button enable
	 * @return true if next button is enable
	 */
	public boolean isNextEnabled() {
		return !btnNext.isDisabled();
	}
	
	/**
	 * Get next button component
	 * @return next ToolBarButton
	 */
	public ToolBarButton getNextButton() {
		return btnNext;
	}
	
	/**
	 * Get previous button component
	 * @return previous ToolBarButton
	 */
	public ToolBarButton getPreviousButton() {
		return btnPrevious;
	}
	
	/**
	 * @return true if path/link is empty
	 */
	public boolean isEmpty() {
		return layout == null || layout.getChildren().isEmpty();
	}
}

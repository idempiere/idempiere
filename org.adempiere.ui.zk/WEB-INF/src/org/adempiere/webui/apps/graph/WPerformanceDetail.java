package org.adempiere.webui.apps.graph;

import java.util.Set;

import org.adempiere.webui.LayoutUtils;
import org.adempiere.webui.component.Window;
import org.adempiere.webui.desktop.IDesktop;
import org.adempiere.webui.session.SessionManager;
import org.adempiere.webui.shortcut.ShortcutEvent;
import org.adempiere.webui.shortcut.ShortcutManager;
import org.adempiere.webui.shortcut.ShortcutRegistry;
import org.adempiere.webui.shortcut.ShortcutScope;
import org.compiere.model.MGoal;
import org.compiere.model.MSysConfig;
import org.compiere.util.Env;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;

/**
 * 	Window with Chart and Details for {@link MGoal}
 *	
 *  @author Jorg Janke
 */
public class WPerformanceDetail extends Window implements EventListener<Event>
{
	/**
	 * generated serial id
	 */
	private static final long serialVersionUID = 3460594735973451874L;
	
	/* Window No. */
	private int m_windowNo;
	/* SysConfig USE_ESC_FOR_TAB_CLOSING */
	private boolean isUseEscForTabClosing = MSysConfig.getBooleanValue(MSysConfig.USE_ESC_FOR_TAB_CLOSING, false, Env.getAD_Client_ID(Env.getCtx()));

	/**
	 * 	Constructor.
	 * 	Called from {@link WPAPanel} and {@link WPAWidget}
	 *	@param goal goal
	 */
	public WPerformanceDetail (MGoal goal)
	{
		super();
		setTitle(goal.getName());

		WGraph graph = new WGraph(goal, 0, true, false, true, true);
		appendChild(graph);
				
		this.setAttribute(Window.MODE_KEY, Window.MODE_EMBEDDED);
		this.setStyle("height: 100%; width: 100%; position: absolute; overflow: auto");
		graph.setStyle("height: 100%; width: 100%; position: absolute; overflow: visible");
		m_windowNo = SessionManager.getAppDesktop().registerWindow(this);
		setAttribute(IDesktop.WINDOWNO_ATTRIBUTE, m_windowNo);	// for closing the window with shortcut
		ShortcutManager sm = ShortcutManager.getCurrent();
		if (sm != null) {
			sm.registerHandler(ShortcutScope.WINDOW, this,
					Set.of(ShortcutRegistry.WINDOW_CLOSE, ShortcutRegistry.SYSTEM_ESCAPE),
					this::onShortcutEvent);
		}
		SessionManager.getAppDesktop().showWindow(this);
	}	//	PerformanceDetail

	@Override
	public void onEvent(Event event) throws Exception {
	}
	
	/**
	 * Handle semantic shortcut event
	 * @param event
	 * @return true if handled
	 */
	private boolean onShortcutEvent(ShortcutEvent event) {
		if (!LayoutUtils.isReallyVisible(this))
			return false;
		String actionId = event.getActionId();
		if (ShortcutRegistry.WINDOW_CLOSE.equals(actionId)
				|| (ShortcutRegistry.SYSTEM_ESCAPE.equals(actionId) && isUseEscForTabClosing)) {
			if (m_windowNo > 0) {
				SessionManager.getAppDesktop().closeWindow(m_windowNo);
				return true;
			}
		}
		return false;
	}
}

/******************************************************************************
 * Copyright (C) 2026 iDempiere Contributors                                  *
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
package org.adempiere.webui.window;

import org.adempiere.webui.component.Button;
import org.adempiere.webui.component.ConfirmPanel;
import org.adempiere.webui.component.JsonCodeEditor;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.component.Window;
import org.adempiere.webui.theme.ThemeManager;
import org.adempiere.webui.util.ZKUpdateUtil;
import org.compiere.model.MSysConfig;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zul.Div;
import org.zkoss.zul.Hlayout;
import org.zkoss.zul.Separator;
import org.zkoss.zul.Vlayout;

/**
 * Popup JSON editor dialog backed by {@link JsonCodeEditor} (CodeMirror 6 + JSON Language Service).
 */
public class WJsonEditorDialog extends Window implements EventListener<Event> {

	private static final long serialVersionUID = 1L;

	private final boolean editable;
	private final int maxSize;
	private final String jsonSchema;
	private String text;
	private boolean cancelled;

	private JsonCodeEditor editor;
	private Label statusLabel;
	private final boolean isUseEscForTabClosing = MSysConfig.getBooleanValue(
			MSysConfig.USE_ESC_FOR_TAB_CLOSING, false, Env.getAD_Client_ID(Env.getCtx()));

	/**
	 * @param title dialog title
	 * @param text initial JSON text
	 * @param editable true to allow editing
	 * @param maxSize max character length (0 or negative for unlimited)
	 */
	public WJsonEditorDialog(String title, String text, boolean editable, int maxSize) {
		this(title, text, editable, maxSize, null);
	}

	/**
	 * @param title dialog title
	 * @param text initial JSON text
	 * @param editable true to allow editing
	 * @param maxSize max character length (0 or negative for unlimited)
	 * @param jsonSchema optional JSON Schema string for autocomplete, hover docs, and validation
	 */
	public WJsonEditorDialog(String title, String text, boolean editable, int maxSize, String jsonSchema) {
		super();
		setTitle(title);
		this.editable = editable;
		this.maxSize = maxSize;
		this.jsonSchema = jsonSchema;
		this.text = prettifyIfValid(text);
		init();
	}

	private static String prettifyIfValid(String raw) {
		if (Util.isEmpty(raw, true)) {
			return raw != null ? raw : "";
		}
		try {
			return Util.prettifyJSONString(raw);
		} catch (RuntimeException e) {
			return raw;
		}
	}

	private void init() {
		setBorder("normal");
		if (!ThemeManager.isUseCSSForWindowSize()) {
			ZKUpdateUtil.setWindowHeightX(this, 520);
			ZKUpdateUtil.setWindowWidthX(this, 820);
		} else {
			addCallback(AFTER_PAGE_ATTACHED, t -> {
				ZKUpdateUtil.setCSSHeight(this);
				ZKUpdateUtil.setCSSWidth(this);
			});
		}
		setStyle("position: absolute;");
		setSizable(true);
		setMaximizable(true);
		setClosable(true);
		setSclass("popup-dialog text-editor-dialog");

		Vlayout vbox = new Vlayout();
		appendChild(vbox);
		ZKUpdateUtil.setWidth(vbox, "100%");
		ZKUpdateUtil.setVflex(vbox, "true");
		vbox.setSclass("dialog-content");

		if (editable) {
			Hlayout toolbar = new Hlayout();
			toolbar.setValign("middle");
			String formatLabel = Msg.getMsg(Env.getCtx(), "TabEditorFormatJson");
			if (Util.isEmpty(formatLabel, true) || "TabEditorFormatJson".equals(formatLabel)) {
				formatLabel = "Format JSON";
			}
			Button btnFormat = new Button(formatLabel);
			btnFormat.addEventListener(Events.ON_CLICK, e -> formatJson());
			toolbar.appendChild(btnFormat);
			vbox.appendChild(toolbar);
		}

		editor = new JsonCodeEditor();
		ZKUpdateUtil.setWidth(editor, "100%");
		ZKUpdateUtil.setVflex(editor, "1");
		editor.setReadonly(!editable);
		if (!Util.isEmpty(jsonSchema, true)) {
			editor.setJsonSchema(jsonSchema);
		}
		editor.setValue(text);
		editor.addEventListener(Events.ON_CHANGE, e -> updateStatus(editor.getValue().length()));
		vbox.appendChild(editor);

		if (maxSize > 0) {
			statusLabel = new Label();
			appendChild(statusLabel);
			updateStatus(text != null ? text.length() : 0);
		}

		vbox.appendChild(new Separator());

		Div footer = new Div();
		footer.setSclass("dialog-footer");
		ConfirmPanel confirmPanel = new ConfirmPanel(true);
		confirmPanel.addActionListener(this);
		footer.appendChild(confirmPanel);
		appendChild(footer);

		addEventListener(Events.ON_CANCEL, e -> onCancel());
	}

	private void formatJson() {
		String raw = editor.getValue();
		if (Util.isEmpty(raw, true)) {
			return;
		}
		try {
			String formatted = Util.prettifyJSONString(raw);
			editor.setValue(formatted);
			updateStatus(formatted.length());
		} catch (RuntimeException ex) {
			Dialog.error(0, "InvalidJSON", ex.getMessage());
		}
	}

	private void updateStatus(int length) {
		if (statusLabel == null) {
			return;
		}
		StringBuilder sb = new StringBuilder();
		sb.append(length);
		if (maxSize > 0) {
			sb.append(" / ").append(maxSize);
		}
		statusLabel.setValue(sb.toString());
	}

	private void onCancel() {
		if (isUseEscForTabClosing) {
			cancelled = true;
			detach();
		}
	}

	@Override
	public void onEvent(Event event) throws Exception {
		if (event.getTarget().getId().equals(ConfirmPanel.A_CANCEL)) {
			cancelled = true;
			detach();
		} else if (event.getTarget().getId().equals(ConfirmPanel.A_OK)) {
			if (editable) {
				String current = editor.getValue();
				if (maxSize > 0 && current.length() > maxSize) {
					Dialog.error(0, "TextTooLong", current.length() + " > " + maxSize);
					return;
				}
				text = current;
			}
			cancelled = false;
			detach();
		}
	}

	/**
	 * @return true if user cancelled the dialog
	 */
	public boolean isCancelled() {
		return cancelled;
	}

	/**
	 * @return edited JSON text
	 */
	public String getText() {
		return text;
	}

	@Override
	public void focus() {
		if (editor != null) {
			editor.focus();
		} else {
			super.focus();
		}
	}
}

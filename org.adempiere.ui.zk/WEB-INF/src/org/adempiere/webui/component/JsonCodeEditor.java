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
package org.adempiere.webui.component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.Page;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.event.InputEvent;
import org.zkoss.zk.ui.util.Clients;
import org.zkoss.zul.Div;

import com.google.gson.Gson;

/**
 * Reusable ZK JSON code editor backed by CodeMirror 6 and {@code vscode-json-languageservice}.
 * <p>
 * Supports JSON syntax highlighting, folding, bracket matching, and optional JSON Schema-driven
 * autocompletion, hover documentation, and inline diagnostics. The underlying JS bundle
 * ({@code org.idempiere.jsoneditor}) is lazy-loaded on demand via {@code zk.load(...)}.
 * <p>
 * Fires standard {@link Events#ON_CHANGE} ({@link InputEvent}) when the user edits the content.
 */
public class JsonCodeEditor extends Div {

	private static final long serialVersionUID = 1L;
	private static final String JS_MODULE = "org.idempiere.jsoneditor";
	private static final String ON_JSON_CHANGE_EVENT = "onJsonChange";
	private static final Gson GSON = new Gson();

	private String value = "";
	private String jsonSchema;
	private boolean readonly = false;
	private String placeholder;

	public JsonCodeEditor() {
		setSclass("idempiere-json-code-editor");
		addEventListener(ON_JSON_CHANGE_EVENT, event -> {
			if (event.getData() instanceof Map<?, ?> data) {
				Object raw = data.get("value");
				String newValue = raw != null ? raw.toString() : "";
				String oldValue = this.value;
				this.value = newValue;
				if (!Objects.equals(oldValue, newValue)) {
					Events.sendEvent(new InputEvent(Events.ON_CHANGE, this, newValue, oldValue));
				}
			}
		});
	}

	/**
	 * @return current JSON text (never null)
	 */
	public String getValue() {
		return value != null ? value : "";
	}

	/**
	 * Set the JSON text programmatically without firing {@link Events#ON_CHANGE}.
	 * @param value JSON text (null treated as empty string)
	 */
	public void setValue(String value) {
		String normalized = value != null ? value : "";
		this.value = normalized;
		if (isClientMounted()) {
			evalOnModule("window.idempiere.jsonEditor.setValue("
					+ GSON.toJson(getUuid()) + "," + GSON.toJson(normalized) + ");");
		}
	}

	/**
	 * @return current JSON Schema string, or null if none is configured
	 */
	public String getJsonSchema() {
		return jsonSchema;
	}

	/**
	 * Set or clear the JSON Schema used for autocompletion, hover tooltips, and inline validation.
	 * @param jsonSchema JSON Schema document as a JSON string, or null/empty to disable schema validation
	 */
	public void setJsonSchema(String jsonSchema) {
		this.jsonSchema = jsonSchema;
		if (isClientMounted()) {
			evalOnModule("window.idempiere.jsonEditor.setSchema("
					+ GSON.toJson(getUuid()) + "," + GSON.toJson(jsonSchema) + ");");
		}
	}

	/**
	 * @return true if the editor is read-only
	 */
	public boolean isReadonly() {
		return readonly;
	}

	/**
	 * Toggle read-only mode.
	 * @param readonly true to prevent editing
	 */
	public void setReadonly(boolean readonly) {
		this.readonly = readonly;
		if (isClientMounted()) {
			evalOnModule("window.idempiere.jsonEditor.setReadonly("
					+ GSON.toJson(getUuid()) + "," + readonly + ");");
		}
	}

	/**
	 * @return placeholder text shown when the editor is empty
	 */
	public String getPlaceholder() {
		return placeholder;
	}

	/**
	 * Set placeholder text shown when the editor is empty.
	 * @param placeholder placeholder text (may be null)
	 */
	public void setPlaceholder(String placeholder) {
		this.placeholder = placeholder;
		if (isClientMounted()) {
			evalOnModule("window.idempiere.jsonEditor.setPlaceholder("
					+ GSON.toJson(getUuid()) + "," + GSON.toJson(placeholder) + ");");
		}
	}

	@Override
	public void focus() {
		if (isClientMounted()) {
			evalOnModule("window.idempiere.jsonEditor.focus(" + GSON.toJson(getUuid()) + ");");
		} else {
			super.focus();
		}
	}

	/**
	 * Select a character range in the editor, scroll it into view, and focus the editor.
	 * @param from start offset (0-based, inclusive)
	 * @param to end offset (0-based, exclusive)
	 */
	public void selectRange(int from, int to) {
		if (isClientMounted()) {
			evalOnModule("window.idempiere.jsonEditor.selectRange("
					+ GSON.toJson(getUuid()) + "," + from + "," + to + ");");
		}
	}

	@Override
	public void onPageAttached(Page newpage, Page oldpage) {
		super.onPageAttached(newpage, oldpage);
		if (newpage != null && Executions.getCurrent() != null) {
			Map<String, Object> opts = new LinkedHashMap<>();
			opts.put("value", getValue());
			if (jsonSchema != null) {
				opts.put("schema", jsonSchema);
			}
			opts.put("readonly", readonly);
			if (placeholder != null) {
				opts.put("placeholder", placeholder);
			}
			evalOnModule("window.idempiere.jsonEditor.mount("
					+ GSON.toJson(getUuid()) + "," + GSON.toJson(opts) + ");");
		}
	}

	@Override
	public void onPageDetached(Page page) {
		if (Executions.getCurrent() != null) {
			Clients.evalJavaScript("if (window.idempiere && window.idempiere.jsonEditor) {"
					+ " window.idempiere.jsonEditor.destroy(" + GSON.toJson(getUuid()) + "); }");
		}
		super.onPageDetached(page);
	}

	private boolean isClientMounted() {
		return getPage() != null && Executions.getCurrent() != null;
	}

	private void evalOnModule(String body) {
		Clients.evalJavaScript("zk.load(" + GSON.toJson(JS_MODULE) + ", function() {"
				+ " if (window.idempiere && window.idempiere.jsonEditor) { " + body + " }"
				+ "});");
	}
}

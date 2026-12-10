/******************************************************************************
 * This file is part of iDempiere ERP Open Source                               *
 * http://www.idempiere.org                                                     *
 *                                                                            *
 * Copyright (C) Contributors                                                   *
 *                                                                            *
 * This program is free software; you can redistribute it and/or modify it     *
 * under the terms of the GNU General Public License as published by the       *
 * Free Software Foundation; either version 2 of the License, or (at your       *
 * option) any later version.                                                  *
 *                                                                            *
 * This program is distributed in the hope that it will be useful, but         *
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY *
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License     *
 * for more details.                                                           *
 *                                                                            *
 * You should have received a copy of the GNU General Public License along     *
 * with this program; if not, write to the Free Software Foundation, Inc.,      *
 * 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301 USA.                   *
 *****************************************************************************/
package org.adempiere.webui.adwindow;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import org.adempiere.webui.LayoutUtils;
import org.adempiere.webui.adwindow.RecordSummaryBuilder.FilterResult;
import org.adempiere.webui.adwindow.RecordSummaryBuilder.RecordSummary;
import org.adempiere.webui.component.Label;
import org.adempiere.webui.util.ZKUpdateUtil;
import org.compiere.model.GridTab;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.event.InputEvent;
import org.zkoss.zk.ui.event.KeyEvent;
import org.zkoss.zk.ui.event.OpenEvent;
import org.zkoss.zk.ui.util.Clients;
import org.zkoss.zul.Div;
import org.zkoss.zul.Popup;
import org.zkoss.zul.Textbox;

/**
 * Searchable record switcher popup anchored to {@link BreadCrumb}.
 * Supports instant text filtering, direct {@code #row} jump, and keyboard navigation.
 */
public class RecordSwitcherPopup extends Popup {

	private static final long serialVersionUID = 4195720183629184723L;
	private static final int MAX_RESULTS = 50;

	private Textbox filterBox;
	private Div body;
	private Label footerLabel;

	private GridTab gridTab;
	private RecordSummaryBuilder summaryBuilder;
	private IntConsumer onSelectRow;
	private Runnable onClose;

	private List<RecordSummary> renderedItems = new ArrayList<RecordSummary>();
	private List<Div> renderedDivs = new ArrayList<Div>();
	private int focusedIndex = -1;
	private String lastRenderedQuery = "";

	public RecordSwitcherPopup() {
		setSclass("record-switcher-popup");
		ZKUpdateUtil.setWidth(this, "340px");
		initComponents();
		addEventListener(Events.ON_OPEN, e -> {
			if (e instanceof OpenEvent oe && !oe.isOpen()) {
				clearAriaState();
			}
		});
	}

	private void initComponents() {
		Div header = new Div();
		header.setSclass("record-switcher-header");
		filterBox = new Textbox();
		filterBox.setSclass("record-switcher-input");
		ZKUpdateUtil.setHflex(filterBox, "1");
		filterBox.setCtrlKeys("#up#down");
		filterBox.setPlaceholder(getLabel("JumpToRecordPlaceholder", "Jump to record or #row..."));
		filterBox.setClientAttribute("aria-label", getLabel("JumpToRecord", "Jump to record"));
		filterBox.setClientAttribute("role", "combobox");
		filterBox.setClientAttribute("aria-autocomplete", "list");
		filterBox.setClientAttribute("aria-expanded", "false");

		filterBox.addEventListener(Events.ON_CHANGING, e -> {
			String val = e instanceof InputEvent ? ((InputEvent) e).getValue() : filterBox.getValue();
			String normalized = val != null ? val : "";
			if (!normalized.equals(lastRenderedQuery))
				renderFiltered(normalized);
		});
		filterBox.addEventListener(Events.ON_CTRL_KEY, e -> {
			if (e instanceof KeyEvent ke) {
				ke.stopPropagation();
				if (ke.getKeyCode() == KeyEvent.DOWN)
					moveFocus(1);
				else if (ke.getKeyCode() == KeyEvent.UP)
					moveFocus(-1);
			}
		});
		filterBox.addEventListener(Events.ON_OK, e -> selectFocusedOrJump());
		filterBox.addEventListener(Events.ON_CANCEL, e -> {
			close();
			if (onClose != null)
				onClose.run();
		});
		header.appendChild(filterBox);
		appendChild(header);

		body = new Div();
		body.setSclass("record-switcher-body");
		body.setClientAttribute("role", "listbox");
		appendChild(body);
		filterBox.setClientAttribute("aria-controls", body.getUuid());

		Div footer = new Div();
		footer.setSclass("record-switcher-footer");
		footerLabel = new Label();
		footer.appendChild(footerLabel);
		appendChild(footer);
	}

	private String getLabel(String key, String fallback) {
		String msg = Msg.getMsg(Env.getCtx(), key);
		if (Util.isEmpty(msg, true) || key.equals(msg))
			return fallback;
		return Util.cleanAmp(msg);
	}

	private String formatMessage(String key, String fallbackPattern, Object... args) {
		String msg = Msg.getMsg(Env.getCtx(), key, args);
		if (Util.isEmpty(msg, true) || key.equals(msg))
			return MessageFormat.format(fallbackPattern, args);
		return Util.cleanAmp(msg);
	}

	public void openFor(Component anchor, GridTab gridTab, IntConsumer onSelectRow, Runnable onClose) {
		if (anchor == null || gridTab == null)
			return;
		this.gridTab = gridTab;
		this.summaryBuilder = new RecordSummaryBuilder(gridTab);
		this.onSelectRow = onSelectRow;
		this.onClose = onClose;

		if (getPage() == null && anchor.getPage() != null)
			setPage(anchor.getPage());

		setLiveAriaAttribute(filterBox, "aria-controls", body.getUuid());
		setLiveAriaAttribute(filterBox, "aria-expanded", "true");
		filterBox.setValue("");
		renderFiltered("");
		open(anchor, "after_end");
		filterBox.focus();
	}

	private void clearAriaState() {
		if (filterBox != null) {
			setLiveAriaAttribute(filterBox, "aria-expanded", "false");
			setLiveAriaAttribute(filterBox, "aria-activedescendant", null);
		}
	}

	private void setLiveAriaAttribute(Component comp, String name, String value) {
		if (comp == null)
			return;
		comp.setClientAttribute(name, value);
		if (getPage() != null && comp.getUuid() != null) {
			String jsAction = value != null
					? "el.setAttribute('" + name + "','" + value + "');"
					: "el.removeAttribute('" + name + "');";
			Clients.evalJavaScript("(function(){var el=jq('#" + comp.getUuid() + "')[0];if(el){" + jsAction + "}})();");
		}
	}

	@Override
	public void close() {
		clearAriaState();
		super.close();
	}

	private void renderFiltered(String query) {
		String normalizedQuery = query != null ? query : "";
		lastRenderedQuery = normalizedQuery;
		body.getChildren().clear();
		renderedItems.clear();
		renderedDivs.clear();
		focusedIndex = -1;

		if (summaryBuilder == null || gridTab == null)
			return;

		FilterResult result = summaryBuilder.filter(normalizedQuery, MAX_RESULTS);
		renderedItems.addAll(result.items);

		if (renderedItems.isEmpty()) {
			setLiveAriaAttribute(filterBox, "aria-activedescendant", null);
			Label empty = new Label(getLabel("FindZeroRecords", "No records found"));
			empty.setSclass("record-card-empty");
			body.appendChild(empty);
			updateFooter(query, result);
			return;
		}

		int currentRow = gridTab.getCurrentRow();
		int initialFocus = 0;
		for (int i = 0; i < renderedItems.size(); i++) {
			RecordSummary summary = renderedItems.get(i);
			boolean active = summary.rowIndex == currentRow;
			if (active && Util.isEmpty(query, true))
				initialFocus = i;
			Div itemDiv = buildItem(summary, active);
			renderedDivs.add(itemDiv);
			body.appendChild(itemDiv);
		}

		setFocusedIndex(initialFocus, true);
		updateFooter(query, result);
	}

	private void updateFooter(String query, FilterResult result) {
		boolean isTextQuery = !Util.isEmpty(query, true);
		String totalDisplay;
		if (result.totalMatches >= 0) {
			totalDisplay = String.valueOf(result.totalMatches);
		} else {
			totalDisplay = renderedItems.size() + "+";
		}

		if (result.partialScan) {
			String loadedDisplay = isTextQuery
					? (result.loadedCount + "/" + result.totalRows)
					: String.valueOf(result.loadedCount);
			footerLabel.setValue(formatMessage("RecordSwitcherShowingLoaded",
					"Showing {0} of {1} ({2} loaded)", renderedItems.size(), totalDisplay, loadedDisplay));
		} else {
			footerLabel.setValue(formatMessage("RecordSwitcherShowing",
					"Showing {0} of {1}", renderedItems.size(), totalDisplay));
		}
	}

	private Div buildItem(RecordSummary summary, boolean active) {
		Div item = new Div();
		String sclass = "record-switcher-item";
		if (active)
			sclass += " record-switcher-item-active";
		if (summary.inactive)
			sclass += " record-card-inactive";
		item.setSclass(sclass);
		item.setClientAttribute("role", "option");
		item.setClientAttribute("aria-selected", "false");
		item.addEventListener(Events.ON_CLICK, e -> selectRow(summary.rowIndex));

		Div topRow = new Div();
		topRow.setSclass("record-card-top");

		org.zkoss.zul.Label rowNo = new org.zkoss.zul.Label("#" + (summary.rowIndex + 1));
		rowNo.setSclass("record-switcher-rowno");
		topRow.appendChild(rowNo);

		org.zkoss.zul.Label title = new org.zkoss.zul.Label(summary.title);
		title.setSclass("record-card-title");
		topRow.appendChild(title);

		if (!Util.isEmpty(summary.statusLabel, true)) {
			org.zkoss.zul.Label badge = new org.zkoss.zul.Label(summary.statusLabel);
			badge.setSclass("record-card-badge");
			topRow.appendChild(badge);
		}
		item.appendChild(topRow);

		if (!Util.isEmpty(summary.subtitle, true)) {
			org.zkoss.zul.Label subtitle = new org.zkoss.zul.Label(summary.subtitle);
			subtitle.setSclass("record-card-subtitle");
			item.appendChild(subtitle);
		}
		return item;
	}

	private void moveFocus(int delta) {
		String currentQuery = filterBox.getValue() != null ? filterBox.getValue() : "";
		if (!currentQuery.equals(lastRenderedQuery))
			renderFiltered(currentQuery);
		if (renderedDivs.isEmpty())
			return;
		int next = focusedIndex + delta;
		if (next < 0)
			next = renderedDivs.size() - 1;
		else if (next >= renderedDivs.size())
			next = 0;
		setFocusedIndex(next, true);
	}

	private void setFocusedIndex(int index, boolean scrollIntoView) {
		if (focusedIndex >= 0 && focusedIndex < renderedDivs.size()) {
			Div prev = renderedDivs.get(focusedIndex);
			LayoutUtils.removeSclass("record-switcher-item-focused", prev);
			setLiveAriaAttribute(prev, "aria-selected", "false");
		}
		focusedIndex = index;
		if (focusedIndex >= 0 && focusedIndex < renderedDivs.size()) {
			Div focused = renderedDivs.get(focusedIndex);
			LayoutUtils.addSclass("record-switcher-item-focused", focused);
			setLiveAriaAttribute(focused, "aria-selected", "true");
			setLiveAriaAttribute(filterBox, "aria-activedescendant", focused.getUuid());
			if (scrollIntoView && getPage() != null) {
				Clients.evalJavaScript("(function(){var el=jq('#" + focused.getUuid() + "')[0];if(el){el.scrollIntoView({block:'nearest'});}})();");
			}
		} else {
			setLiveAriaAttribute(filterBox, "aria-activedescendant", null);
		}
	}

	private void selectFocusedOrJump() {
		String currentQuery = filterBox.getValue() != null ? filterBox.getValue() : "";
		if (summaryBuilder != null) {
			int directRow = summaryBuilder.parseDirectRowJump(currentQuery);
			if (directRow >= 0) {
				selectRow(directRow);
				return;
			}
		}
		if (!currentQuery.equals(lastRenderedQuery)) {
			renderFiltered(currentQuery);
		}
		if (focusedIndex >= 0 && focusedIndex < renderedItems.size()) {
			selectRow(renderedItems.get(focusedIndex).rowIndex);
		}
	}

	private void selectRow(int rowIndex) {
		close();
		if (onSelectRow != null)
			onSelectRow.accept(rowIndex);
	}
}

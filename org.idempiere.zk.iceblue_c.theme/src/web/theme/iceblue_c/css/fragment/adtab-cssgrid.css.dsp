<%-- Responsive CSS Grid layout engine for ADTabpanel (IDEMPIERE-7258) --%>
.adwindow-form-cssgrid {
	container: adtab-cssgrid-form / inline-size;
	display: flex;
	flex-direction: column;
	gap: var(--adtab-section-gap, 1rem);
	inline-size: 100%;
	padding-inline: var(--adtab-padding-inline, 1rem);
	padding-block: var(--adtab-padding-block, 0.75rem);
	box-sizing: border-box;
	background-color: var(--zk-adwindow-status-background-color, transparent);
}

<%-- Density modifiers --%>
.adwindow-form-cssgrid.adtab-density-compact {
	--adtab-row-gap: 0.35rem;
	--adtab-col-gap: 0.6rem;
	--adtab-section-gap: 0.75rem;
	--adtab-card-padding: 0.7rem;
}
.adwindow-form-cssgrid.adtab-density-comfortable {
	--adtab-row-gap: 0.55rem;
	--adtab-col-gap: 0.75rem;
	--adtab-section-gap: 1.1rem;
	--adtab-card-padding: 0.95rem;
}
.adwindow-form-cssgrid.adtab-density-spacious {
	--adtab-row-gap: 0.85rem;
	--adtab-col-gap: 1.1rem;
	--adtab-section-gap: 1.4rem;
	--adtab-card-padding: 1.2rem;
}

<%-- Core CSS Grid container (never use grid-auto-flow: dense on interactive controls) --%>
.adwindow-form-cssgrid .adtab-cssgrid {
	--adtab-col-start: auto;
	--adtab-col-span: 1;
	--adtab-row-start: auto;
	--adtab-row-span: 1;
	display: grid;
	grid-template-columns: var(--adtab-col-template, repeat(var(--adtab-cols, 6), minmax(0, 1fr)));
	row-gap: var(--adtab-row-gap, 0.55rem);
	column-gap: var(--adtab-col-gap, 0.75rem);
	grid-auto-flow: row;
	align-items: start;
	inline-size: 100%;
	box-sizing: border-box;
}

<%-- Subgrid row wrapper for relational coordinate preservation with same-cascade fallback --%>
.adtab-row {
	grid-column: 1 / -1;
	display: grid;
	grid-template-columns: repeat(var(--adtab-cols, 6), minmax(0, 1fr));
	grid-template-columns: subgrid;
	row-gap: var(--adtab-row-gap, 0.55rem);
	column-gap: var(--adtab-col-gap, 0.75rem);
	align-items: start;
}

<%-- Individual field wrapper (label + editor) --%>
.adtab-field {
	grid-column: var(--adtab-col-start, auto) / span var(--adtab-col-span, 1);
	grid-row: var(--adtab-row-start, auto) / span var(--adtab-row-span, 1);
	min-inline-size: 0;
	position: relative;
	overflow: visible;
	box-sizing: border-box;
}

<%-- Reflow hidden fields: drop explicit colStart/rowStart so visible fields pack cleanly without gaps --%>
.adwindow-form-cssgrid.adtab-reflow-hidden .adtab-field {
	grid-column: auto / span var(--adtab-col-span, 1);
	grid-row: auto / span var(--adtab-row-span, 1);
}

.adtab-field.label-left {
	display: grid;
	grid-template-columns: var(--adtab-label-width, 150px) minmax(0, 1fr);
	gap: 0.25rem 0.5rem;
	align-items: center;
}

.adtab-field.label-left.adtab-field-multiline {
	align-items: start;
}

.adtab-field.label-left .adtab-field-label {
	text-align: end;
	overflow-wrap: break-word;
	padding-inline-end: 0.25rem;
}

.adtab-field.label-left.adtab-field-multiline .adtab-field-label {
	padding-block-start: 0.25rem;
}

.adtab-field.label-above {
	display: flex;
	flex-direction: column;
	gap: 0.2rem;
}

.adtab-field.label-above .adtab-field-label {
	text-align: start;
}

.adtab-field.label-above .adtab-field-label > span.z-label {
	font-weight: 400;
	font-size: smaller !important;
}

.adtab-field.label-none {
	display: flex;
	align-items: center;
	min-block-size: 28px;
}

.adtab-field.label-none .adtab-field-label {
	display: none;
}

.adtab-field.label-none.adtab-field-offset-label {
	padding-inline-start: calc(var(--adtab-label-width, 150px) + 0.5rem);
}

.adtab-field-editor {
	min-inline-size: 0;
	inline-size: 100%;
	position: relative;
	overflow: visible;
}

.adtab-field-editor > * {
	max-inline-size: 100%;
}

<%-- Sections: Plain, Label, Card, Collapsible, Accordion --%>
.adtab-section {
	margin-block: 0;
	min-inline-size: 0;
	box-sizing: border-box;
}

.adwindow-form-cssgrid .adtab-cssgrid > .adtab-section {
	margin-block: 0;
}

.adtab-section-label-header {
	display: block;
	font-size: 13px;
	font-weight: 600;
	color: var(--zk-group-header-text-color, #334155);
	letter-spacing: 0.01em;
	padding-block: 0.35rem;
	border-bottom: 1px solid var(--zk-desktop-header-border-color, #e2e8f0);
	margin-block-end: 0.75rem;
}

.adtab-section-separator {
	display: none;
}

.adtab-section-card {
	container: adtab-cssgrid-section / inline-size;
	background-color: var(--zk-gadget-panel-body-background-color, #ffffff);
	border: 1px solid var(--zk-gadget-dashboard-widget-border-color, #e2e8f0);
	border-radius: var(--zk-gadget-border-radius, 8px);
	box-shadow: var(--zk-gadget-box-shadow, 0 1px 3px 0 rgba(0, 0, 0, 0.05), 0 1px 2px -1px rgba(0, 0, 0, 0.05));
	overflow: visible;
}

.adtab-section-card-header {
	display: block;
	padding-inline: var(--adtab-card-padding, 0.95rem);
	padding-block: 0.6rem;
	font-size: 13px;
	font-weight: 600;
	color: var(--zk-gadget-panel-header-text-color, #1e293b);
	letter-spacing: 0.01em;
	border-bottom: 1px solid var(--zk-gadget-panel-header-border-color, #f1f5f9);
	background-color: var(--zk-gadget-panel-header-background-color, #ffffff);
	border-start-start-radius: var(--zk-gadget-border-radius, 8px);
	border-start-end-radius: var(--zk-gadget-border-radius, 8px);
}

.adtab-section-card-body {
	padding: var(--adtab-card-padding, 0.95rem);
}

<%-- Collapsible Sections: sleek borderless flat header matching modern iceblue_c UI --%>
.adtab-section-collapsible.z-groupbox {
	container: adtab-cssgrid-section / inline-size;
	border: none !important;
	background: transparent !important;
	box-shadow: none !important;
	padding: 0 !important;
	overflow: visible;
}

.adtab-section-collapsible > .z-groupbox-header {
	background: transparent !important;
	border: none !important;
	border-bottom: 1px solid var(--zk-desktop-header-border-color, #e2e8f0) !important;
	border-radius: 4px 4px 0 0;
	padding: 0.4rem 0.35rem !important;
	min-height: 0 !important;
	height: auto !important;
	cursor: pointer;
	transition: background-color 0.15s ease;
}

.adtab-section-collapsible > .z-groupbox-header:hover {
	background-color: var(--zk-desktop-header-hover-background-color, #f1f5f9) !important;
}

.adtab-section-collapsible > .z-groupbox-content {
	padding: 0.75rem 0 0.15rem 0 !important;
	border: none !important;
	background: transparent !important;
	overflow: visible;
}

<%-- Accordion Items: modern flat bordered panels --%>
.adtab-section-accordion-item.z-groupbox {
	container: adtab-cssgrid-section / inline-size;
	border: 1px solid var(--zk-gadget-dashboard-widget-border-color, #e2e8f0) !important;
	border-radius: var(--zk-gadget-border-radius, 8px);
	background-color: var(--zk-gadget-panel-body-background-color, #ffffff) !important;
	box-shadow: var(--zk-gadget-box-shadow, 0 1px 3px 0 rgba(0, 0, 0, 0.05), 0 1px 2px -1px rgba(0, 0, 0, 0.05));
	padding: 0 !important;
	overflow: visible;
}

.adtab-section-accordion-item > .z-groupbox-header {
	background-color: var(--zk-gadget-panel-header-background-color, #ffffff) !important;
	border: none !important;
	border-bottom: 1px solid var(--zk-gadget-panel-header-border-color, #f1f5f9) !important;
	border-radius: var(--zk-gadget-border-radius, 8px) var(--zk-gadget-border-radius, 8px) 0 0;
	padding: 0.6rem 0.9rem !important;
	min-height: 0 !important;
	height: auto !important;
	cursor: pointer;
	transition: background-color 0.15s ease;
}

.adtab-section-accordion-item > .z-groupbox-header:hover {
	background-color: var(--zk-desktop-header-hover-background-color, #f8fafc) !important;
}

.adtab-section-accordion-item.z-groupbox-collapsed > .z-groupbox-header {
	border-bottom: none !important;
	border-radius: var(--zk-gadget-border-radius, 8px);
}

.adtab-section-accordion-item > .z-groupbox-content {
	padding: var(--adtab-card-padding, 0.95rem) !important;
	border: none !important;
	background: transparent !important;
	overflow: visible;
}

<%-- Unified caption & crisp FontAwesome chevron for Collapsible and Accordion --%>
.adtab-collapsible-caption.z-caption {
	display: flex !important;
	align-items: center;
	gap: 0.5rem;
	width: 100%;
	min-height: 0 !important;
	padding: 0 !important;
	margin: 0 !important;
	background: transparent !important;
	border: none !important;
	cursor: pointer !important;
}

.adtab-collapsible-caption.z-caption .z-caption-content {
	cursor: pointer !important;
	padding: 0 !important;
	font-size: 13px;
	font-weight: 600;
	line-height: 1.4;
	letter-spacing: 0.01em;
	color: var(--zk-group-header-text-color, #334155);
}

.adtab-section-accordion-item .adtab-collapsible-caption.z-caption .z-caption-content {
	color: var(--zk-gadget-panel-header-text-color, #1e293b);
}

.adtab-collapsible-caption.z-caption::before {
	content: "\f107";
	font-family: var(--zk-icon-font-family, FontAwesome);
	font-style: normal;
	font-weight: 900;
	display: inline-flex;
	align-items: center;
	justify-content: center;
	width: 1rem;
	height: 1rem;
	font-size: 15px;
	line-height: 1;
	color: var(--zk-group-header-text-color, #64748b);
	flex-shrink: 0;
	transform: rotate(0deg);
	-webkit-font-smoothing: antialiased;
	-moz-osx-font-smoothing: grayscale;
}

.z-groupbox-collapsed .adtab-collapsible-caption.z-caption::before {
	transform: rotate(-90deg);
}

[dir="rtl"] .z-groupbox-collapsed .adtab-collapsible-caption.z-caption::before {
	transform: rotate(90deg);
}

@media (prefers-reduced-motion: no-preference) {
	.adtab-collapsible-caption.z-caption::before {
		transition: transform 0.2s ease;
	}
}

.adtab-accordion {
	display: flex;
	flex-direction: column;
	gap: 0.55rem;
}

<%-- In-flow Tabbox for Tab field groups --%>
.adtab-fieldgroup-tabbox {
	inline-size: 100%;
	margin-block: 0.65rem;
	min-inline-size: 0;
}

.adwindow-form-cssgrid .adtab-cssgrid > .adtab-fieldgroup-tabbox {
	margin-block: 0;
}

.adtab-fieldgroup-tabpanel.z-tabpanel {
	padding: var(--adtab-card-padding, 0.75rem);
	overflow: visible;
}

.adtab-divider {
	grid-column: 1 / -1;
	margin-block: 0.35rem;
}

.adtab-spacer {
	min-block-size: 0.5rem;
}

.adtab-unreferenced-grid {
	margin-block-start: var(--adtab-section-gap, 0.9rem);
	padding-block-start: 0.5rem;
	border-top: 1px dashed var(--zk-adwindow-activity-card-border-color, #d9e2ec);
}

<%-- Container Query Responsive Breakpoints (applied when no custom JSON breakpoints are declared) --%>
@container adtab-cssgrid-form (inline-size < 900px) {
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints).adtab-mode-relational .adtab-row {
		display: contents;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints).adtab-mode-relational .adtab-cssgrid {
		grid-template-columns: repeat(2, minmax(0, 1fr));
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints).adtab-mode-relational .adtab-field {
		grid-column: auto / span 1;
		grid-row: auto;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints).adtab-mode-relational .adtab-field.adtab-field-full {
		grid-column: 1 / -1;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints).adtab-mode-json .adtab-cssgrid > .adtab-cssgrid,
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints).adtab-mode-json .adtab-cssgrid > .adtab-section,
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints).adtab-mode-json .adtab-cssgrid > .adtab-fieldgroup-tabbox {
		grid-column: 1 / -1 !important;
		grid-row: auto !important;
	}
}

@container adtab-cssgrid-form (inline-size < 600px) {
	.adwindow-form-cssgrid .adtab-cssgrid,
	.adwindow-form-cssgrid .adtab-section {
		--adtab-card-padding: 0.6rem;
		--adtab-row-gap: 0.4rem;
		--adtab-col-gap: 0.5rem;
	}
	.adwindow-form-cssgrid .adtab-section-card-header,
	.adwindow-form-cssgrid .adtab-section-accordion-item > .z-groupbox-header {
		padding: 0.45rem 0.65rem !important;
	}
	.adwindow-form-cssgrid .adtab-fieldgroup-tabbox .z-tabpanel {
		padding: 0.55rem !important;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-row {
		display: contents;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-cssgrid {
		grid-template-columns: 1fr !important;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-spacer {
		display: none !important;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-field,
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-divider,
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-cssgrid > .adtab-cssgrid,
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-cssgrid > .adtab-section,
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-cssgrid > .adtab-fieldgroup-tabbox {
		grid-column: 1 / -1 !important;
		grid-row: auto !important;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-field.label-left {
		display: flex;
		flex-direction: column;
		align-items: stretch;
		gap: 0.2rem;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-field.label-left .adtab-field-label {
		text-align: start;
		padding-inline-end: 0;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-field.label-left .adtab-field-label > span.z-label {
		font-weight: 400;
		font-size: smaller !important;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-field.adtab-field-offset-label {
		padding-inline-start: 0;
	}
}

@container adtab-cssgrid-section (inline-size < 420px) {
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-cssgrid {
		grid-template-columns: 1fr !important;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-spacer {
		display: none !important;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-field,
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-divider,
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-cssgrid > .adtab-cssgrid,
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-cssgrid > .adtab-section,
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-cssgrid > .adtab-fieldgroup-tabbox {
		grid-column: 1 / -1 !important;
		grid-row: auto !important;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-field.label-left {
		display: flex;
		flex-direction: column;
		align-items: stretch;
		gap: 0.2rem;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-field.label-left .adtab-field-label {
		text-align: start;
		padding-inline-end: 0;
	}
	.adwindow-form-cssgrid:not(.adtab-custom-breakpoints) .adtab-field.adtab-field-offset-label {
		padding-inline-start: 0;
	}
}

<%-- WTabEditor JSON Designer & Live Preview --%>
.tab-editor-layout-toolbar {
	display: flex;
	flex-wrap: wrap;
	align-items: center;
	gap: 0.5rem;
	padding: 0.4rem 0.6rem;
	border-bottom: 1px solid var(--zk-adwindow-activity-card-border-color, #d9e2ec);
	background-color: var(--zk-adwindow-breadcrumb-background-color, #f7f9fc);
}

.tab-editor-json-node {
	border: 1px dashed var(--zk-adwindow-activity-card-border-color, #b8c7d9);
	border-radius: 4px;
	padding: 0.4rem 0.5rem;
	margin-block-end: 0.35rem;
	background-color: var(--zk-panel-background-color, #ffffff);
	cursor: pointer;
}

.tab-editor-json-node.selected {
	border: 2px solid #2b6cb0;
	background-color: #ebf8ff;
}

.tab-editor-preview-frame {
	margin-inline: auto;
	border: 1px solid var(--zk-adwindow-activity-card-border-color, #cbd5e0);
	border-radius: 6px;
	overflow: auto;
	background-color: var(--zk-adwindow-status-background-color, #ffffff);
	transition: width 0.2s ease;
}

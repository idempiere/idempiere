.info-window-builder-form {
	background-color: var(--zk-body-background-color, #f4f6f9);
}

.info-window-builder-form .iwb-north {
	padding: 8px 12px 4px 12px;
	background-color: var(--zk-desktop-header-background-color, #ffffff);
	border-bottom: 1px solid var(--zk-desktop-header-border-color, #e2e8f0);
}

.info-window-builder-form .iwb-launcher-bar {
	padding-bottom: 6px;
	border-bottom: 1px solid var(--zk-desktop-header-border-color, #e2e8f0);
}

.info-window-builder-form .iwb-stepper {
	display: flex;
	flex-wrap: wrap;
	gap: 6px;
	padding: 4px 0;
}

.info-window-builder-form .iwb-step-btn {
	border-radius: 4px;
	padding: 5px 12px;
	font-weight: 500;
	background-color: #f8fafc;
	color: var(--zk-body-text-color, #1e293b);
	border: 1px solid #cbd5e1;
}

.info-window-builder-form .iwb-step-btn:hover:not([disabled]) {
	background-color: #e2e8f0;
	color: var(--zk-body-text-color, #1e293b);
}

.info-window-builder-form .iwb-step-btn.iwb-step-active,
.info-window-builder-form .iwb-step-btn.iwb-step-active:hover {
	background-color: var(--zk-color-primary, #0093F9);
	color: #ffffff;
	border-color: var(--zk-color-primary, #0093F9);
}

.info-window-builder-form .iwb-step-btn.iwb-step-done {
	background-color: #e0f2fe;
	color: #0369a1;
	border-color: #7dd3fc;
}

.info-window-builder-form .iwb-step-btn.iwb-step-done:hover {
	background-color: #bae6fd;
	color: #0c4a6e;
}

.info-window-builder-form .iwb-step-btn[disabled] {
	opacity: 0.55;
}

.info-window-builder-form .iwb-step-panel {
	padding: 10px 12px;
	box-sizing: border-box;
}

.info-window-builder-form .iwb-card {
	background-color: var(--zk-gadget-panel-body-background-color, #ffffff);
	border: 1px solid var(--zk-gadget-dashboard-widget-border-color, #e2e8f0);
	border-radius: 6px;
	padding: 10px 12px;
}

.info-window-builder-form .iwb-card-title {
	display: block;
	font-weight: 600;
	margin-bottom: 8px;
	color: var(--zk-gadget-panel-header-text-color, #1e293b);
}

.info-window-builder-form .iwb-section-subtitle {
	font-weight: 600;
}

.info-window-builder-form .iwb-sql-input,
.info-window-builder-form .iwb-sql-preview {
	font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, "Liberation Mono", monospace;
}

.info-window-builder-form .iwb-badge-valid {
	display: inline-block;
	padding: 2px 8px;
	border-radius: 10px;
	background-color: #dcfce7;
	color: #166534;
	font-weight: 600;
}

.info-window-builder-form .iwb-badge-invalid {
	display: inline-block;
	padding: 2px 8px;
	border-radius: 10px;
	background-color: #fee2e2;
	color: #991b1b;
	font-weight: 600;
}

.info-window-builder-form .iwb-error-msg {
	display: block;
	padding: 8px 12px;
	border: 1px solid #fca5a5;
	border-left: 4px solid #dc2626;
	border-radius: 4px;
	background-color: #fef2f2;
	color: #991b1b;
	font-weight: 500;
	white-space: pre-wrap;
}

.info-window-builder-form .iwb-preview-toolbar {
	padding: 4px 0;
}

.info-window-builder-form .iwb-preview-container {
	border: 1px solid var(--zk-gadget-dashboard-widget-border-color, #e2e8f0);
	border-radius: 4px;
	background-color: #ffffff;
	min-height: 280px;
}

.info-window-builder-form .iwb-roles-grid {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
	gap: 8px;
	padding: 8px;
	border: 1px solid var(--zk-gadget-dashboard-widget-border-color, #e2e8f0);
	border-radius: 4px;
	background-color: #ffffff;
}

.info-window-builder-form .iwb-footer {
	display: flex;
	justify-content: space-between;
	align-items: center;
	padding: 8px 12px;
	background-color: var(--zk-window-dialog-footer-background-color, #f7faff);
	border-top: 1px solid var(--zk-desktop-header-border-color, #e2e8f0);
}

.info-window-builder-form .iwb-btn-primary {
	background-color: var(--zk-color-primary, #0093F9);
	color: #ffffff;
	border-color: var(--zk-color-primary, #0093F9);
}

.info-window-builder-form .iwb-form-grid td.z-row-inner {
	padding: 3px 6px;
	vertical-align: middle;
}

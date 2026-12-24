<%-- Unified UI Settings & Customization Center --%>
.ui-settings-window {
	padding: 0 !important;
	border: none !important;
	background: #f4f6f9;
}

.ui-settings-root {
	display: flex;
	width: 100%;
	height: 100%;
	overflow: hidden;
	background: #f4f6f9;
	color: #1e293b;
}

.ui-settings-root.mobile {
	flex-direction: column;
}

/* Sidebar */
.ui-settings-sidebar {
	width: 264px;
	min-width: 240px;
	background: #ffffff;
	border-right: 1px solid #e2e8f0;
	display: flex;
	flex-direction: column;
	padding: 16px 12px;
	overflow-y: auto;
	flex-shrink: 0;
}

.ui-settings-root.mobile .ui-settings-sidebar {
	width: 100%;
	min-width: 0;
	border-right: none;
	border-bottom: 1px solid #e2e8f0;
	padding: 12px;
}

.ui-settings-sidebar-header {
	display: flex;
	align-items: center;
	gap: 8px;
	padding: 4px 8px 12px 8px;
}

.ui-settings-title-icon {
	font-size: 16px;
	color: #0284c7;
}

.ui-settings-title {
	font-size: 15px;
	font-weight: 700;
	color: #0f172a;
}

.ui-settings-search-wrap {
	position: relative;
	display: flex;
	align-items: center;
	margin-bottom: 12px;
}

.ui-settings-search-icon {
	position: absolute;
	left: 10px;
	color: #94a3b8;
	font-size: 12px;
	pointer-events: none;
}

.ui-settings-search-input.z-textbox {
	width: 100%;
	padding: 7px 28px 7px 28px;
	border: 1px solid #cbd5e1;
	border-radius: 6px;
	background: #f8fafc;
	font-size: 12px;
	color: #0f172a;
}

.ui-settings-search-input.z-textbox:focus {
	background: #ffffff;
	border-color: #0284c7;
	outline: none;
}

.ui-settings-search-clear.z-toolbarbutton {
	position: absolute;
	right: 4px;
	padding: 2px 5px !important;
	border: none !important;
	background: transparent !important;
	color: #64748b !important;
}

.ui-settings-mobile-nav {
	width: 100%;
}

.ui-settings-nav {
	display: flex;
	flex-direction: column;
	gap: 2px;
}

.ui-settings-nav-group-title {
	display: block;
	font-size: 10px;
	font-weight: 700;
	text-transform: uppercase;
	letter-spacing: 0.06em;
	color: #64748b;
	padding: 12px 10px 4px 10px;
}

.ui-settings-nav-item.z-toolbarbutton {
	display: flex !important;
	align-items: center !important;
	justify-content: flex-start !important;
	width: 100% !important;
	box-sizing: border-box;
	padding: 8px 10px !important;
	border-radius: 6px !important;
	border: none !important;
	background: transparent !important;
	color: #334155 !important;
	text-align: left !important;
	font-size: 12.5px !important;
	font-weight: 500;
	transition: background-color 0.15s ease, color 0.15s ease;
}

.ui-settings-nav-item.z-toolbarbutton .z-toolbarbutton-content {
	display: flex !important;
	align-items: center !important;
	justify-content: flex-start !important;
	gap: 8px;
	width: 100%;
	text-align: left !important;
}

.ui-settings-nav-item.z-toolbarbutton [class^="z-icon-"] {
	width: 16px;
	text-align: center;
	flex-shrink: 0;
}

.ui-settings-nav-item.z-toolbarbutton:hover {
	background: #f1f5f9 !important;
	color: #0f172a !important;
}

.ui-settings-nav-item.active.z-toolbarbutton {
	background: #e0f2fe !important;
	color: #0369a1 !important;
	font-weight: 600;
}

/* Main Content Area */
.ui-settings-main {
	flex: 1;
	display: flex;
	flex-direction: column;
	min-width: 0;
	height: 100%;
	overflow: hidden;
}

.ui-settings-reload-banner {
	display: flex;
	align-items: center;
	gap: 10px;
	padding: 10px 20px;
	background: #eff6ff;
	border-bottom: 1px solid #bfdbfe;
	color: #1e40af;
	flex-shrink: 0;
}

.ui-settings-reload-icon {
	font-size: 15px;
	color: #2563eb;
}

.ui-settings-reload-text {
	flex: 1;
	font-size: 12.5px;
	font-weight: 500;
	color: #1e3a8a;
}

.ui-settings-reload-actions {
	display: flex;
	align-items: center;
	gap: 6px;
}

.ui-settings-reload-dismiss.z-toolbarbutton {
	border: none !important;
	background: transparent !important;
	color: #1e40af !important;
	padding: 4px 6px !important;
}

.ui-settings-content {
	flex: 1;
	overflow-y: auto;
	padding: 20px 28px 36px 28px;
}

.ui-settings-root.mobile .ui-settings-content {
	padding: 14px;
}

.ui-settings-section-header {
	margin-bottom: 16px;
}

.ui-settings-section-title {
	display: block;
	font-size: 18px;
	font-weight: 700;
	color: #0f172a;
}

.ui-settings-section-subtitle {
	display: block;
	margin-top: 4px;
	font-size: 12.5px;
	color: #64748b;
}

/* Scope Bar */
.ui-settings-scope-bar {
	display: flex;
	align-items: center;
	gap: 10px;
	padding: 10px 14px;
	margin-bottom: 16px;
	background: #ffffff;
	border: 1px solid #e2e8f0;
	border-radius: 8px;
}

.ui-settings-scope-icon {
	color: #0284c7;
}

.ui-settings-scope-label {
	font-weight: 600;
	font-size: 12.5px;
	color: #334155;
}

.ui-settings-scope-combo {
	min-width: 220px;
}

/* Cards & Rows */
.ui-settings-card {
	background: #ffffff;
	border: 1px solid #e2e8f0;
	border-radius: 8px;
	margin-bottom: 16px;
	box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
	overflow: hidden;
}

.ui-settings-card-header {
	padding: 12px 16px;
	background: #f8fafc;
	border-bottom: 1px solid #e2e8f0;
}

.ui-settings-card-header-flex {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 12px;
}

.ui-settings-card-title {
	font-size: 13px;
	font-weight: 700;
	color: #0f172a;
}

.ui-settings-row {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 16px;
	padding: 12px 16px;
	border-bottom: 1px solid #f1f5f9;
}

.ui-settings-row:last-child {
	border-bottom: none;
}

.ui-settings-root.mobile .ui-settings-row {
	flex-direction: column;
	align-items: flex-start;
}

.ui-settings-row-info {
	flex: 1;
	min-width: 0;
	display: flex;
	flex-direction: column;
	gap: 3px;
}

.ui-settings-row-title-line {
	display: flex;
	align-items: center;
	flex-wrap: wrap;
	gap: 6px;
}

.ui-settings-row-label {
	font-size: 13px;
	font-weight: 600;
	color: #0f172a;
}

.ui-settings-row-desc {
	font-size: 12px;
	color: #64748b;
	line-height: 1.4;
}

.ui-settings-mono {
	font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
	font-size: 11px;
}

.ui-settings-key-badge {
	display: inline-block;
	align-self: flex-start;
	margin-top: 2px;
	padding: 1px 6px;
	border-radius: 4px;
	background: #f1f5f9;
	color: #475569;
	font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
	font-size: 10.5px;
}

.ui-settings-source-badge {
	display: inline-block;
	padding: 1px 7px;
	border-radius: 999px;
	font-size: 10.5px;
	font-weight: 600;
}

.ui-settings-source-badge.source-org {
	background: #ede9fe;
	color: #6d28d9;
}

.ui-settings-source-badge.source-tenant {
	background: #e0f2fe;
	color: #0369a1;
}

.ui-settings-source-badge.source-system {
	background: #fef3c7;
	color: #b45309;
}

.ui-settings-source-badge.source-default {
	background: #f1f5f9;
	color: #64748b;
}

.ui-settings-lock-badge {
	display: inline-block;
	padding: 1px 7px;
	border-radius: 999px;
	font-size: 10.5px;
	font-weight: 600;
	background: #fee2e2;
	color: #b91c1c;
}

/* Controls */
.ui-settings-row-control,
.ui-settings-row-actions {
	display: flex;
	align-items: center;
	gap: 8px;
	flex-shrink: 0;
}

.ui-settings-saved-pill {
	padding: 2px 8px;
	border-radius: 999px;
	background: #dcfce7;
	color: #15803d;
	font-size: 11px;
	font-weight: 600;
}

.ui-settings-intbox.z-intbox {
	width: 110px;
	text-align: right;
}

.ui-settings-textbox.z-textbox {
	width: 240px;
}

.ui-settings-combo {
	width: 220px;
}

.ui-settings-multichoice {
	display: flex;
	flex-wrap: wrap;
	align-items: center;
	gap: 8px 14px;
}

.ui-settings-multichoice-item {
	font-size: 12.5px;
	color: #334155;
	white-space: nowrap;
}

.ui-settings-color-wrap {
	display: flex;
	align-items: center;
	gap: 6px;
}

.ui-settings-color-swatch {
	width: 24px;
	height: 24px;
	border-radius: 5px;
	border: 1px solid #cbd5e1;
	background: #ffffff;
	flex-shrink: 0;
}

.ui-settings-color-text.z-textbox {
	width: 110px;
	font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
}

.ui-settings-reset-icon-btn.z-toolbarbutton {
	padding: 4px 7px !important;
	border-radius: 5px !important;
	border: 1px solid #e2e8f0 !important;
	background: #ffffff !important;
	color: #64748b !important;
}

.ui-settings-reset-icon-btn.z-toolbarbutton:hover {
	background: #fee2e2 !important;
	border-color: #fecaca !important;
	color: #b91c1c !important;
}

/* Buttons */
.ui-settings-btn-primary.z-button {
	background: #0284c7;
	color: #ffffff;
	border: 1px solid #0284c7;
	border-radius: 6px;
	padding: 5px 12px;
	font-size: 12px;
	font-weight: 600;
}

.ui-settings-btn-primary.z-button:hover {
	background: #0369a1;
	border-color: #0369a1;
}

.ui-settings-btn-secondary.z-button {
	background: #ffffff;
	color: #334155;
	border: 1px solid #cbd5e1;
	border-radius: 6px;
	padding: 5px 12px;
	font-size: 12px;
	font-weight: 500;
}

.ui-settings-btn-secondary.z-button:hover {
	background: #f8fafc;
	color: #0f172a;
	border-color: #94a3b8;
}

.ui-settings-btn-danger.z-button {
	background: #ffffff;
	color: #dc2626;
	border: 1px solid #fecaca;
	border-radius: 6px;
	padding: 5px 12px;
	font-size: 12px;
	font-weight: 500;
}

.ui-settings-btn-danger.z-button:hover {
	background: #fef2f2;
	border-color: #f87171;
}

/* Contextual Active Window Card */
.ui-settings-context-card {
	display: flex;
	align-items: center;
	justify-content: space-between;
	flex-wrap: wrap;
	gap: 12px;
	padding: 14px 18px;
	margin-bottom: 18px;
	background: #f0f9ff;
	border: 1px solid #bae6fd;
	border-radius: 8px;
}

.ui-settings-context-info {
	display: flex;
	flex-direction: column;
	gap: 3px;
}

.ui-settings-context-badge {
	font-size: 10px;
	font-weight: 700;
	letter-spacing: 0.06em;
	color: #0369a1;
}

.ui-settings-context-title {
	font-size: 14px;
	font-weight: 700;
	color: #0c4a6e;
}

.ui-settings-context-actions {
	display: flex;
	align-items: center;
	flex-wrap: wrap;
	gap: 8px;
}

/* Admin Hub Grid */
.ui-settings-hub-grid {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
	gap: 14px;
}

.ui-settings-hub-card {
	display: flex;
	flex-direction: column;
	padding: 16px;
	background: #ffffff;
	border: 1px solid #e2e8f0;
	border-radius: 8px;
	box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
	transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.ui-settings-hub-card:hover {
	border-color: #93c5fd;
	box-shadow: 0 4px 10px rgba(15, 23, 42, 0.06);
}

.ui-settings-hub-card-top {
	display: flex;
	align-items: center;
	justify-content: space-between;
	margin-bottom: 10px;
}

.ui-settings-hub-icon {
	font-size: 18px;
	color: #0284c7;
}

.ui-settings-hub-count {
	padding: 2px 8px;
	border-radius: 999px;
	background: #f1f5f9;
	color: #334155;
	font-size: 11px;
	font-weight: 700;
}

.ui-settings-hub-title {
	font-size: 13.5px;
	font-weight: 700;
	color: #0f172a;
	margin-bottom: 6px;
}

.ui-settings-hub-desc {
	flex: 1;
	font-size: 12px;
	color: #64748b;
	line-height: 1.45;
	margin-bottom: 12px;
}

.ui-settings-hub-footer {
	display: flex;
	justify-content: flex-end;
}

/* Empty states */
.ui-settings-empty,
.ui-settings-empty-inline {
	padding: 20px 16px;
	text-align: center;
	color: #64748b;
	font-size: 12.5px;
}

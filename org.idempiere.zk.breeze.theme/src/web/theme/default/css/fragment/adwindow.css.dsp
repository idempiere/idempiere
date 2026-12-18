<%@ taglib uri="http://www.zkoss.org/dsp/web/core" prefix="c" %>
<%@ taglib uri="http://www.idempiere.org/dsp/web/util" prefix="u" %>
<%-- breadcrumb --%>
.breadcrumb-toolbar-button {
	background-color: transparent; 
}
.breadcrumb-toolbar-button img {
	width: 22px;
	height: 22px;
}
.breadcrumb-record-info {
	font-size: 12px;
}
.breadcrumb-toolbar-button [class^="z-icon-"] {
	padding-left: 4px;
	padding-right: 4px;
}

.adwindow-form > .z-grid-body {
	background-color: #F9F9F9;
}
.adwindow-form.z-grid > .z-grid-body {
	overflow: visible !important;
}

.adwindow-layout {
	position:absolute; 
	border: none;
	width: 100%;
	height: 100%;
	background-color: #F9F9F9;
}

.adwindow-layout .z-center {
	border: none;
}

.adwindow-north {
	min-height: 56px;
	width: 100%;
	padding: 0px;
	margin: 0px;
	border: none;
}

.adwindow-south {
	height: 20px;
	width: 100%;
	padding: 0px;
	margin: 0px;
	border-top: 1px solid #C5C5C5 !important;
}

.adwindow-status {
	min-height: 22px;
}

.adwindow-status-docinfo {
	display: inline-block;
	position: absolute;
	right: 4px;
	max-width: 90%;
}

.docstatus-normal .z-label {
	color: #6a6a6a;
}

.docstatus-error .z-label {
	color: red;
}

.adwindow-status-docstatus {
	display: inline-block;
	float: left;
	padding-left: 4px;
}

.adwindow-toolbar {
	border: 0px;
	padding: 2px 4px;
	height: 36px;
	background-image: none;
	background-color: #fff;
}
.adwindow-toolbar.mobile {
	position: relative;
	overflow: hidden;
}

.adwindow-breadcrumb {
	min-height: 30px;
	background-color: #FFF;
	padding: 0px 5px;
	border-bottom: 1px solid #C5C5C5 !important;
	display: flex;
	align-items: center;
	flex-wrap: wrap;
	justify-content: space-between;
}
.adwindow-breadcrumb-paths {
	display: flex;
	flex-wrap: wrap;
	align-items: center;
	row-gap: 2px;
	max-width: 100%;
	min-width: 0;
	padding: 4px 0px;
	white-space: normal;
}
.adwindow-breadcrumb-paths > .z-hlayout-inner {
	display: inline-flex;
	align-items: center;
	max-width: 100%;
	min-width: 0;
}
.adwindow-breadcrumb-segment {
	display: inline-flex;
	align-items: center;
	max-width: 100%;
	min-width: 0;
}
.adwindow-breadcrumb-separator {
	margin: 0 4px;
	flex-shrink: 0;
}
.adwindow-breadcrumb-link {
	display: inline-flex;
	align-items: center;
	max-width: 100%;
	min-width: 0;
}
.adwindow-breadcrumb-toolbar {
	display: inline-block; 
	text-align: right;
}
.adwindow-breadcrumb-toolbar .z-toolbar {
	background-image: none; 
	background-color: transparent; 
	border: none;
}
.adwindow-breadcrumb .breadcrumb-record-info.link {
	padding-top: 4px;
	padding-bottom: 0px;
}
.adwindow-breadcrumb .z-toolbarbutton-content {
	line-height: inherit;
}
.adwindow-breadcrumb-menu::after {
	font-family: FontAwesome;
	font-weight: normal;
    font-style: normal;
	font-size: 12px;
    content: "\f0d7";
    margin-left: 3px;
}

.adwindow-breadcrumb-summary {
	color: #666666;
	font-weight: normal;
	margin-left: 4px;
	max-width: 240px;
	display: inline-block;
	flex-shrink: 1;
	min-width: 0;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}

.adwindow-breadcrumb-info-btn {
	display: inline-flex;
	align-items: center;
	justify-content: center;
	margin-left: 2px;
	margin-right: 2px;
	padding: 2px 4px;
	flex-shrink: 0;
	border-radius: 4px;
	cursor: pointer;
	color: #666666;
	opacity: 0.7;
	text-decoration: none;
}
.adwindow-breadcrumb-info-btn:hover {
	opacity: 1;
	color: #0066cc;
	text-decoration: none;
}

.adwindow-breadcrumb-parent-popup.z-popup {
	padding: 0 !important;
	border-radius: 6px !important;
	box-shadow: 0 6px 14px rgba(0, 0, 0, 0.14) !important;
	border: 1px solid #c5c5c5 !important;
	background: #ffffff !important;
	min-width: 220px;
	max-width: min(380px, 92vw);
}
.adwindow-breadcrumb-parent-popup .z-popup-content {
	padding: 0 !important;
}
.adwindow-breadcrumb-parent-popup-header {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 8px;
	padding: 8px 12px;
	background-color: #f5f5f5;
	border-bottom: 1px solid #d9d9d9;
	border-top-left-radius: 6px;
	border-top-right-radius: 6px;
}
.adwindow-breadcrumb-parent-popup-title {
	font-weight: 600;
	color: #333333;
}
.adwindow-breadcrumb-parent-popup-close {
	color: #666666;
	cursor: pointer;
	opacity: 0.7;
	text-decoration: none;
	padding: 2px 4px;
	line-height: 1;
	flex-shrink: 0;
}
.adwindow-breadcrumb-parent-popup-close:hover {
	opacity: 1;
	color: #222222;
	text-decoration: none;
}
.adwindow-breadcrumb-parent-popup-body {
	padding: 8px 12px;
	max-height: 300px;
	overflow-y: auto;
}
.adwindow-breadcrumb-parent-popup-grid {
	display: grid;
	grid-template-columns: fit-content(45%) minmax(0, 1fr);
	gap: 4px 12px;
	align-items: baseline;
}
.adwindow-breadcrumb-parent-popup-label {
	color: #666666;
	font-weight: 600;
	min-width: 0;
	overflow-wrap: break-word;
}
.adwindow-breadcrumb-parent-popup-value {
	color: #222222;
	min-width: 0;
	word-break: break-word;
}
.adwindow-breadcrumb-parent-popup-empty {
	color: #666666;
	font-style: italic;
}
.adwindow-breadcrumb-parent-popup-statusline {
	padding: 6px 12px;
	border-top: 1px solid #d9d9d9;
	background-color: #f9f9f9;
	border-bottom-left-radius: 6px;
	border-bottom-right-radius: 6px;
	font-size: 11px;
}

@media only screen and (max-width: 1000px) {
	.adwindow-breadcrumb-summary {
		max-width: 140px;
	}
}

@media only screen and (max-width: 700px) {
	.adwindow-breadcrumb-summary {
		display: none;
	}
	.adwindow-breadcrumb-info-btn {
		margin-left: 4px;
		padding: 4px 6px;
		min-width: 26px;
		min-height: 26px;
	}
	.adwindow-breadcrumb-parent-popup.z-popup {
		width: 92vw;
		max-width: 92vw;
	}
	.adwindow-breadcrumb-parent-popup-body {
		max-height: 55vh;
	}
}

.adwindow-detailpane {
	width: 100%; 
	overflow-y: visible;
}

.adwindow-detailpane-tabbox .z-tab-selected span.z-tab-text {
	cursor: pointer;
}

.adwindow-detailpane-tabbox .z-tab-selected span.z-tab-text:hover {
	text-decoration: underline;
}

.adwindow-detailpane-tabpanel {
	background-color: #fff
}

.adwindow-detailpane-toolbar {
	border: none;
	height: 2em;
	background: none;
}

.adwindow-detailpane-toolbar .z-toolbar-body {
	width: 100%;
}

.adwindow-detailpane-toolbar .z-toolbarbutton {
	float: left;
	display: inline-block;
	padding: 0px;
	padding-left: 1px;
	width: 20px;
}

.adwindow-detailpane-toolbar .z-toolbarbutton img {
	width: 16px;
	height: 16px;
}

.adwindow-detailpane-toolbar .z-toolbar-body .docstatus-normal,  
.adwindow-detailpane-toolbar .z-toolbar-body .docstatus-error {
	padding-left: 4px;
	margin-top: 2px;
}

.adwindow-detailpane-toolbar .z-toolbar-body .docstatus-normal .z-label,
.adwindow-detailpane-toolbar .z-toolbar-body .docstatus-error .z-label {
	${fontSizeM};
}

.adwindow-detailpane-message {
	float: right;
}

.adwindow-detailpane-tabbox {
	width: 99%; 
	margin: auto;
	background-color: #D3D3D3;
}

.adwindow-detailpane-adtab-grid-south {
	background-color: transparent; 
	position: absolute; 
	right: 0px; 
	top: 0px; 
	height: 24px;
}

.adwindow-detailpane-adtab-grid-south .z-paging {
	padding: 0px !important;
	height: 2em;
	border: none;
}

.adwindow-detailpane-adtab-grid-south .z-paging .z-paging-inp {
	height: 16px;
	line-height: 16px;
}

.adwindow-gridview-detail {
	min-height: 200px;
	height: 35%;
}

.adwindow-gridview-detail + .z-south-splitter {
	border-top: 1px solid #C5C5C5;
	border-bottom: 1px solid #C5C5C5;
}

.adwindow-gridview-detail .z-south-body {
	padding-top: 1px;
	background-color: #D3D3D3;
}

.adwindow-gridview-borderlayout {
	position: absolute; height: 100%; width: 100%;
}

.adwindow-detailpane-sub-tab::before {
	content: '';
	position: absolute;
	width: 0px;
	height: 0px;
	top: 6px;
	left: 4px;
	border-top: 5px dashed transparent;
	border-left: 5px dashed #696969;
	border-right: 5px dashed transparent;
	border-bottom: 5px solid transparent;
}

<%-- ad tab --%>
.adtab-content {
	margin: 0;
	padding: 0;
	border: none;
	position: relative;
}

.adtab-form {
	border:none !important;
	margin:0;
	padding:0;
}

.adtab-grid {
	margin-top: -1px;
	border: none !important;
}

.adtab-grid-south {
	border: none;
	height: 30px;
}

.adtab-grid-south .z-paging {
	border: none;
	padding: 0;
}

.adtab-form-borderlayout {
	width: 100%; 
	height: 100%; 
	position: absolute;
}

.adtab-form-borderlayout .z-center {
	background-color: #F9F9F9;
}

.adtab-form-borderlayout .z-south-collapsed:before { 
	content: '${u:cleanAmp(u:getMsg(u:getCtx(), "Detail"))}';
	position: absolute; 
	font-size: 12px; 
	font-weight: bold;
	text-align: center;
	line-height: 12px;
	left: 4px;
	height: 12px;
}

@media screen and (max-height: 767px) {
	.adtab-form-borderlayout.mobile.z-borderlayout > div > .z-south-collapsed > .z-borderlayout-icon.z-icon-chevron-up {
		display: none;
	}
	.adtab-form-borderlayout.mobile.z-borderlayout > div > .adwindow-gridview-detail.z-south {
		height: 50% !important;
	}
}
@media screen and (max-height: 600px) {
	.adtab-form-borderlayout.mobile.z-borderlayout > div > .adwindow-gridview-detail.z-south {
		height: 60% !important;
	}
}
@media screen and (max-height: 500px) {
	.adtab-form-borderlayout.mobile.z-borderlayout > div > .adwindow-gridview-detail.z-south {
		height: 70% !important;
	}
}
@media screen and (max-height: 400px) {
	.adtab-form-borderlayout.mobile.z-borderlayout > div > .adwindow-gridview-detail.z-south {
		height: 80% !important;
	}
}

@media screen and (min-width: 600px) {
    /* Tablets and bigger */
	.adwindow-detailpane-adtab-grid-south .z-paging ul>li {
  		display: inline!important;
	}
}

.activity-card {
	border: 1px solid #d0cdc8;
	border-top-left-radius: 2px;
	border-top-right-radius: 2px;
	border-bottom: 2px solid #d0cdc8;
	border-bottom-left-radius: 4px;
	border-bottom-right-radius: 4px;
	margin-left: 3px;
	margin-right: 3px;
}
.activity-card-spacing {
	margin-top: 8px;
}
.activity-card .help-content {
	font-size: 13px;
}
.mobile .activity-card .help-content {
	font-size: 16px;
}
.record-info-dialog .record-info-radiogroup {
	padding: 4px 4px 8px 4px;
}
.record-info-dialog .record-info-changelog-table {
	margin-left: 3px;
	margin-right: 3px;
}

@media only screen 
  and (max-device-width: 700px) {
	.mobile .adtab-grid > .z-cell > .z-label {
		white-space: pre-line;
	}	
}
.adtab-grid > .z-grid-header > table > tbody > tr.z-columns > th.z-column > .z-column-content {
	text-overflow: ellipsis;	
}
@media only screen 
  and (max-device-width: 700px) {
	.mobile .adtab-grid > .z-grid-header > table > tbody > tr.z-columns > th.z-column > .z-column-content {
		white-space: pre-line;
	}
}

.mobile-overflow-link {
	font-weight: 700; 
	text-decoration: none;
	transition: background 0.8s;
	background-position: center;
}
.mobile-overflow-link:active {
	background-color: #ddd;
  	background-size: 80%;
	transition: background 0s;
}
.adwindow-status-docstatus .z-label.mobile-overflow-link {
	width: 18px;
	cursor: pointer;
	display: inline-block;
}

.slide-right-out {
    animation: slide-right-out 0.3s forwards;
    animation-timing-function: ease-in;
}
@keyframes slide-right-out {
    0% { transform: translateX(0%); }
    100% { transform: translateX(100%); }
}
.slide-right-in {
    animation: slide-right-in 0.3s forwards;
    animation-timing-function: ease-out;
}
@keyframes slide-right-in {
    0% { transform: translateX(-100%); }
    100% { transform: translateX(0%); }
}

.slide-left-out {
    animation: slide-left-out 0.3s forwards;
    animation-timing-function: ease-in;
}
@keyframes slide-left-out {
    0% { transform: translateX(0%); }
    100% { transform: translateX(-100%); }
}
.slide-left-in {
    animation: slide-left-in 0.3s forwards;
    animation-timing-function: ease-out;
}
@keyframes slide-left-in {
    0% { transform: translateX(100%); }
    100% { transform: translateX(0%); }
}

@media only screen 
  and (max-device-width: 700px) {
	.adwindow-detailpane-toolbar .z-paging-button {
		margin-right: 2px;
	}
	.adwindow-detailpane-toolbar .z-paging-input {
		margin-left: 3px;
	}
	.adwindow-detailpane-toolbar .z-paging-text {
		margin-right: 3px;
	}
	.adwindow-detailpane-toolbar {
		padding-left: 0px;
		padding-right: 0px;
	}
}
@media only screen 
  and (max-device-width: 350px) {
 	.adwindow-detailpane-toolbar .z-paging-input {
		width: 30px;
	}
}

<%-- breadcrumb record switcher --%>
.breadcrumb-switcher-btn {
	padding: 0 3px;
}
.record-card-inactive {
	opacity: 0.6;
}
.record-card-top {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 6px;
}
.record-card-title {
	font-weight: 600;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
	flex: 1;
}
.record-card-subtitle {
	display: block;
	font-size: 11px;
	opacity: 0.75;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
	margin-top: 2px;
}
.record-card-badge {
	font-size: 10px;
	padding: 1px 6px;
	border-radius: 10px;
	background-color: rgba(0, 0, 0, 0.08);
	white-space: nowrap;
	flex-shrink: 0;
}
.record-card-empty {
	display: block;
	padding: 16px 8px;
	text-align: center;
	opacity: 0.6;
}
.record-switcher-popup .z-popup-content {
	padding: 0;
}
.record-switcher-header {
	padding: 8px;
	border-bottom: 1px solid #e0e0e0;
	display: flex;
}
.record-switcher-body {
	max-height: 320px;
	overflow-y: auto;
	padding: 4px;
}
.record-switcher-item {
	padding: 6px 8px;
	border-radius: 4px;
	cursor: pointer;
}
.record-switcher-item:hover,
.record-switcher-item-focused {
	background-color: rgba(25, 118, 210, 0.12);
}
.record-switcher-item-active {
	border-left: 3px solid #1976d2;
	padding-left: 6px;
}
.record-switcher-rowno {
	font-size: 11px;
	opacity: 0.6;
	margin-right: 4px;
	flex-shrink: 0;
}
.record-switcher-footer {
	padding: 4px 8px;
	font-size: 11px;
	opacity: 0.7;
	border-top: 1px solid #e0e0e0;
}
  

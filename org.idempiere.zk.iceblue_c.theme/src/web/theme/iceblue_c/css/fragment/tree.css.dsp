<%@ taglib uri="http://www.zkoss.org/dsp/web/core" prefix="c" %>
<%-- z-tree customization --%>
.z-treecell-content {
	${fontFamilyC};
	${fontSizeM};
}
@media screen and (min-width: 768px) {
	.z-treecell-content {
		padding: 0px 1px;
	}
}

@media screen and (max-width: 767px) {
	.z-treecell-content {
		padding: 2px 1px;
	}
}
.z-treecell-content > .menu-href.z-a {
	margin-left: 8px;
}
.z-treecell-text {
	margin-left: 0px;
}

div.z-treefooter-content, div.z-treecell-content, div.z-treecol-content, 
tr.z-treerow, tr.z-treerow a, tr.z-treerow a:visited {
	color: var(--zk-tree-cell-text-color);
}

<%-- move tree item button & banner --%>
.tree-moveitem-btn {
	padding: 2px 4px; 
	border-radius: 3px;
}
.tree-moveitem-btn.pressed {
	box-shadow: inset 0 0 0 1px var(--zk-tree-moveitem-inset-border-shadow-color),inset 0 3px 15px var(--zk-tree-moveitem-inset-shadow-color);
}
.tree-moveitem-box {
	display: flex;
	align-items: center;
	width: 100%;
	padding: 2px 4px;
	margin-bottom: 2px;
	background-color: #fff8dc;
	border: 1px solid #e6d59c;
	border-radius: 3px;
	box-sizing: border-box;
}
.tree-moveitem-label {
	font-weight: 600;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
	display: block;
}
tr.z-treerow.tree-row-moving > td.z-treecell {
	outline: 1px dashed #666;
	opacity: 0.65;
}

<%@ taglib uri="http://www.zkoss.org/dsp/web/core" prefix="c" %>
.z-treecell-content {
	${fontFamilyC};
	${fontSizeM};
}

.z-treecell-content {
	padding: 2px 1px;
}

.tree-moveitem-btn {
	padding: 2px 4px; 
	border-radius: 3px;
}
.tree-moveitem-btn.pressed {
	box-shadow: inset 0 0 0 1px #efefef,inset 0 3px 15px #9f9f9f;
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
.z-treecell-content > .menu-href.z-a {
	margin-left: 1px;
}
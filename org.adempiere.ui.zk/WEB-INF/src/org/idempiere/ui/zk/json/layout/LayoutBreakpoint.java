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
package org.idempiere.ui.zk.json.layout;

import java.io.Serializable;

/**
 * Responsive breakpoint configuration for {@link LayoutConfig}.
 */
public class LayoutBreakpoint implements Serializable {

	private static final long serialVersionUID = 2026121301L;

	private Integer maxWidth;
	private Integer columns;
	private String labelPlacement;

	/**
	 * Default constructor
	 */
	public LayoutBreakpoint() {
	}

	/**
	 * Constructor with values
	 * @param maxWidth maximum container width in pixels
	 * @param columns number of grid columns at this breakpoint
	 * @param labelPlacement optional label placement override (left, above, none)
	 */
	public LayoutBreakpoint(Integer maxWidth, Integer columns, String labelPlacement) {
		this.maxWidth = maxWidth;
		this.columns = columns;
		this.labelPlacement = labelPlacement;
	}

	/**
	 * @return maximum container width in pixels
	 */
	public Integer getMaxWidth() {
		return maxWidth;
	}

	/**
	 * @param maxWidth maximum container width in pixels
	 */
	public void setMaxWidth(Integer maxWidth) {
		this.maxWidth = maxWidth;
	}

	/**
	 * @return column count at this breakpoint
	 */
	public Integer getColumns() {
		return columns;
	}

	/**
	 * @param columns column count at this breakpoint
	 */
	public void setColumns(Integer columns) {
		this.columns = columns;
	}

	/**
	 * @return label placement override (left, above, none)
	 */
	public String getLabelPlacement() {
		return labelPlacement;
	}

	/**
	 * @param labelPlacement label placement override (left, above, none)
	 */
	public void setLabelPlacement(String labelPlacement) {
		this.labelPlacement = labelPlacement;
	}
}

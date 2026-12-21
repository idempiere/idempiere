/***********************************************************************
 * This file is part of iDempiere ERP Open Source                      *
 * http://www.idempiere.org                                            *
 *                                                                     *
 * Copyright (C) Contributors                                          *
 *                                                                     *
 * This program is free software; you can redistribute it and/or       *
 * modify it under the terms of the GNU General Public License         *
 * as published by the Free Software Foundation; either version 2      *
 * of the License, or (at your option) any later version.              *
 *                                                                     *
 * This program is distributed in the hope that it will be useful,     *
 * but WITHOUT ANY WARRANTY; without even the implied warranty of      *
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the        *
 * GNU General Public License for more details.                        *
 *                                                                     *
 * You should have received a copy of the GNU General Public License   *
 * along with this program; if not, write to the Free Software         *
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston,          *
 * MA 02110-1301, USA.                                                 *
 *                                                                     *
 * Contributors:                                                       *
 * - hengsin                         								   *
 **********************************************************************/
package org.idempiere.test;

/**
 * Names for JUnit {@link org.junit.jupiter.api.parallel.ResourceLock} that guard shared demo data.<br/>
 * Use them on a test class or method that changes shared data, instead of making the whole class
 * {@link org.junit.jupiter.api.parallel.Isolated}. Only tests that hold the same lock wait for each other.
 */
public final class TestResourceLocks {

	/** Garden World attribute set Fertilizer Lot (M_AttributeSet_ID=101) */
	public static final String ATTRIBUTE_SET_FERTILIZER_LOT = "M_AttributeSet.FERTILIZER_LOT";

	private TestResourceLocks() {
	}
}

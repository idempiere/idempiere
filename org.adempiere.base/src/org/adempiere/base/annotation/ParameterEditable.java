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
 * - devCoffee                                                         *
 **********************************************************************/
package org.adempiere.base.annotation;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import org.compiere.process.SvrProcess;
import org.compiere.util.DisplayType;
import org.compiere.util.EditableMultiSelection;

/**
 * Same as {@link Parameter}, for process parameters of type
 * {@link DisplayType#ChosenMultipleSelectionSearchEditable}.<br/>
 * The parameter value (<code>ID[ColumnName:Value,...];ID</code>) is parsed by {@link EditableMultiSelection}
 * before being set, so the field must be declared as <code>Map&lt;String, Map&lt;String, String&gt;&gt;</code>:
 * record ID -&gt; (info column name -&gt; value), in selection order.<br/>
 * Class fields are matched against process parameters with the same rules of {@link Parameter}.
 * When the parameter is absent the field is not set (it keeps its initial value, null if not initialized).
 * When the parameter value is null or empty the field is set to an empty map.
 * <pre>
 * &#64;ParameterEditable
 * private Map&lt;String, Map&lt;String, String&gt;&gt; p_M_Product_ID;
 * </pre>
 * @see SvrProcess
 */
@Target(FIELD)
@Retention(RUNTIME)
public @interface ParameterEditable {

	/**
	 * Optional parameter name matching its metadata definition (AD_Process_Para.ColumnName).
	 * @return parameter name
	 */
	String name() default "";
}

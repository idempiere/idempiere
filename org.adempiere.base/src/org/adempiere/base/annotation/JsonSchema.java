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
package org.adempiere.base.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares the classpath JSON Schema resource for a JSON column getter on a model class
 * (for example, {@code @JsonSchema("tab-layout-config.v1.schema.json")} on {@code MTab.getLayoutConfig()}).
 * <p>
 * The resource path is resolved via {@link Class#getResourceAsStream(String)} on the model class
 * declaring the annotation (relative to its package, or absolute when prefixed with {@code /}).
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface JsonSchema {

	/**
	 * @return classpath resource name/path of the JSON Schema document
	 */
	String value();
}

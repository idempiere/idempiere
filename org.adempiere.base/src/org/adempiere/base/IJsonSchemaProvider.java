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
package org.adempiere.base;

/**
 * OSGi service interface for resolving a JSON Schema document by string identifier.
 * <p>
 * For database table fields, the identifier convention is the fully qualified column name
 * {@code TableName.ColumnName} (for example, {@code AD_Tab.LayoutConfig}).
 * Other callers (such as process parameters or custom forms) may pass their own identifier.
 */
public interface IJsonSchemaProvider {

	/**
	 * Resolve a JSON Schema document for the given identifier.
	 * @param identifier schema identifier (e.g. {@code TableName.ColumnName})
	 * @return JSON Schema document as a JSON string, or {@code null} if not handled by this provider
	 */
	String getJsonSchema(String identifier);
}

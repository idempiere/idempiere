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
 **********************************************************************/
package org.adempiere.base;

import org.compiere.model.MStorageOnHand;

/**
 * Service to route the locator a document issues stock from.<br/>
 * Core calls every registered service, highest service.ranking first. Each one gets the result of the one before.
 * The order of services with the same ranking is not defined.
 * With no service registered, the material policy applies unchanged.<br/>
 * Implementations must be read only, and must return the input for a request they do not handle.
 */
public interface ILocatorLookup {

	/**
	 * Get the storages a document may issue from, in the order they are taken.<br/>
	 * This selects locators, not lots: shipment and production lines keep only the locator of a storage. On completion,
	 * the material policy can take any attribute set instance on that locator, if the line does not have one.
	 * @param storages candidates loaded by the caller, ordered by the material policy
	 * @param request what is being filled, and why
	 * @return a subset of storages (the same instances, never newly loaded ones) in the order to take them.
	 * Return storages for a request that is not handled.
	 */
	default MStorageOnHand[] getStorages(MStorageOnHand[] storages, LocatorLookupRequest request) {
		return storages;
	}

	/**
	 * Get the locator of a single line that has none.
	 * @param M_Locator_ID locator proposed by core, 0 if none
	 * @param request what is being filled, and why
	 * @return locator of the requested warehouse to use, 0 for none (the caller then uses its own fallback, for e.g the warehouse default).
	 * Return M_Locator_ID for a request that is not handled.
	 */
	default int getLocator(int M_Locator_ID, LocatorLookupRequest request) {
		return M_Locator_ID;
	}
}

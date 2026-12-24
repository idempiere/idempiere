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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.compiere.model.MStorageOnHand;
import org.compiere.util.CLogger;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.osgi.service.component.annotations.ReferenceCardinality;
import org.osgi.service.component.annotations.ReferencePolicy;

/**
 * OSGi component provider for ILocatorLookup services.
 * Used to expose dynamic service references to non-component classes, see {@link Core#getLocatorLookup()}.
 */
@Component(immediate = true, service = {LocatorLookupProvider.class})
public class LocatorLookupProvider {

	private static final CLogger s_log = CLogger.getCLogger(LocatorLookupProvider.class);

	private static final List<LookupHolder> s_lookups = new ArrayList<>();
	private static volatile ILocatorLookup[] s_lookupsArray = new ILocatorLookup[0];
	private static final ILocatorLookup s_chain = new LookupChain();

	/**
	 * Bind locator lookup
	 * @param lookup
	 * @param properties
	 */
	@Reference(
		service = ILocatorLookup.class,
		cardinality = ReferenceCardinality.MULTIPLE,
		policy = ReferencePolicy.DYNAMIC,
		unbind = "unbindLocatorLookup",
		name = "ILocatorLookup"
	)
	public void bindLocatorLookup(ILocatorLookup lookup, Map<String, Object> properties) {
		int ranking = 0;
		if (properties != null && properties.get("service.ranking") instanceof Number value)
			ranking = value.intValue();
		synchronized (s_lookups) {
			if (s_lookups.stream().anyMatch(h -> h.lookup == lookup))
				return;
			s_lookups.add(new LookupHolder(lookup, ranking));
			Collections.sort(s_lookups);
			updateCache();
		}
	}

	/**
	 * Unbind locator lookup
	 * @param lookup
	 */
	public void unbindLocatorLookup(ILocatorLookup lookup) {
		synchronized (s_lookups) {
			if (s_lookups.removeIf(h -> h.lookup == lookup))
				updateCache();
		}
	}

	/**
	 * Update the volatile cache array
	 */
	private static void updateCache() {
		s_lookupsArray = s_lookups.stream().map(h -> h.lookup).toArray(ILocatorLookup[]::new);
	}

	/**
	 * Get the chain of all bound lookups
	 * @return lookup that calls every bound lookup, highest ranking first. Never null.
	 */
	static ILocatorLookup getLocatorLookup() {
		return s_chain;
	}

	/**
	 * Calls every bound lookup, each one with the result of the one before
	 */
	private static class LookupChain implements ILocatorLookup {
		@Override
		public MStorageOnHand[] getStorages(MStorageOnHand[] storages, LocatorLookupRequest request) {
			if (storages == null || storages.length == 0)
				return storages;
			MStorageOnHand[] result = storages;
			for (ILocatorLookup lookup : s_lookupsArray) {
				// copy of the array (not of the storages), so that a lookup that sorts in place does not change the caller's array
				MStorageOnHand[] found = lookup.getStorages(result.clone(), request);
				if (found == null)
					s_log.warning("Ignored null returned by " + lookup.getClass().getName() + " for " + request);
				else
					result = found;
			}
			return result;
		}

		@Override
		public int getLocator(int M_Locator_ID, LocatorLookupRequest request) {
			if (request.getM_Product_ID() <= 0)
				return M_Locator_ID;
			int result = M_Locator_ID;
			for (ILocatorLookup lookup : s_lookupsArray)
				result = lookup.getLocator(result, request);
			return result;
		}
	}

	/**
	 * Holder for lookup and its ranking
	 */
	private static class LookupHolder implements Comparable<LookupHolder> {
		private final ILocatorLookup lookup;
		private final int ranking;

		private LookupHolder(ILocatorLookup lookup, int ranking) {
			this.lookup = lookup;
			this.ranking = ranking;
		}

		@Override
		public int compareTo(LookupHolder o) {
			// Descending order (highest ranking first)
			return Integer.compare(o.ranking, this.ranking);
		}
	}
}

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
package org.adempiere.webui.settings;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.adempiere.base.Service;
import org.compiere.util.Util;

/**
 * Registry discovering all {@link IUISettingProvider} OSGi services and merging
 * their categories and curated {@code AD_SysConfig} descriptors.
 */
public final class UISettingRegistry {

	private static final CoreUISettingProvider FALLBACK_PROVIDER = new CoreUISettingProvider();

	private UISettingRegistry() {
	}

	/**
	 * Locate all active {@link IUISettingProvider} services (falling back to
	 * {@link CoreUISettingProvider} if OSGi service locator returns none).
	 * @return non-empty list of providers
	 */
	public static List<IUISettingProvider> getProviders() {
		List<IUISettingProvider> providers = null;
		try {
			providers = Service.locator().list(IUISettingProvider.class).getServices();
		} catch (Exception ignored) {
			// Fallback when running outside OSGi
		}
		if (providers == null || providers.isEmpty()) {
			return List.of(FALLBACK_PROVIDER);
		}
		return providers;
	}

	/**
	 * @return merged, deduplicated categories sorted by sequence
	 */
	public static List<UISettingCategory> getCategories() {
		Map<String, UISettingCategory> byId = new LinkedHashMap<>();
		for (IUISettingProvider provider : getProviders()) {
			List<UISettingCategory> cats = provider.getCategories();
			if (cats == null)
				continue;
			for (UISettingCategory cat : cats) {
				if (cat != null && !byId.containsKey(cat.getId())) {
					byId.put(cat.getId(), cat);
				}
			}
		}
		List<UISettingCategory> result = new ArrayList<>(byId.values());
		result.sort(Comparator.comparingInt(UISettingCategory::getSequence));
		return result;
	}

	/**
	 * @return merged, deduplicated SysConfig setting descriptors sorted by sequence
	 */
	public static List<UISettingDescriptor> getAllSysConfigSettings() {
		Map<String, UISettingDescriptor> byKey = new LinkedHashMap<>();
		for (IUISettingProvider provider : getProviders()) {
			List<UISettingDescriptor> settings = provider.getSysConfigSettings();
			if (settings == null)
				continue;
			for (UISettingDescriptor desc : settings) {
				if (desc != null && !byKey.containsKey(desc.getKey())) {
					byKey.put(desc.getKey(), desc);
				}
			}
		}
		List<UISettingDescriptor> result = new ArrayList<>(byKey.values());
		result.sort(Comparator.comparingInt(UISettingDescriptor::getSequence));
		return result;
	}

	/**
	 * @param categoryId category identifier
	 * @return descriptors belonging to the given category, sorted by sequence
	 */
	public static List<UISettingDescriptor> getSysConfigSettingsByCategory(String categoryId) {
		if (Util.isEmpty(categoryId, true))
			return List.of();
		List<UISettingDescriptor> result = new ArrayList<>();
		for (UISettingDescriptor desc : getAllSysConfigSettings()) {
			if (categoryId.equals(desc.getCategoryId())) {
				result.add(desc);
			}
		}
		return result;
	}

	/**
	 * Search all registered SysConfig descriptors by label, description, group name, or raw key.
	 * @param query search text
	 * @return matching descriptors sorted by sequence
	 */
	public static List<UISettingDescriptor> search(String query) {
		if (Util.isEmpty(query, true))
			return getAllSysConfigSettings();
		String needle = query.trim().toLowerCase(Locale.ROOT);
		List<UISettingDescriptor> matches = new ArrayList<>();
		for (UISettingDescriptor desc : getAllSysConfigSettings()) {
			if (matchesText(desc.getKey(), needle)
					|| matchesText(desc.getDefaultLabel(), needle)
					|| matchesText(desc.getDefaultDescription(), needle)
					|| matchesText(desc.getGroupName(), needle)) {
				matches.add(desc);
			}
		}
		return matches;
	}

	private static boolean matchesText(String text, String needleLower) {
		return text != null && text.toLowerCase(Locale.ROOT).contains(needleLower);
	}
}

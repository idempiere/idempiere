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
package org.idempiere.extension.manager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.util.Callback;
import org.compiere.model.MExtension;
import org.compiere.model.MExtensionEntity;
import org.compiere.model.Query;
import org.compiere.model.SystemProperties;
import org.compiere.util.CLogger;
import org.compiere.util.Env;
import org.compiere.util.Util;
import org.idempiere.extension.manager.form.ExtensionBrowserService;
import org.idempiere.extension.manager.form.ExtensionMetadata;
import org.osgi.framework.Version;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Installs or updates extensions declared via {@code IDEMPIERE_INSTALL_EXTENSIONS}
 * (on server startup) or invoked interactively via {@link ExtensionConsoleProvider}.
 */
public class ExtensionStartupInstaller {

	private static final CLogger log = CLogger.getCLogger(ExtensionStartupInstaller.class);

	private final ExtensionBrowserService service;

	/**
	 * Parsed entry from {@code IDEMPIERE_INSTALL_EXTENSIONS} or the {@code extinstall} command.
	 */
	public record ExtensionSpec(String idOrUrl, String version, boolean isUrl) {
	}

	public ExtensionStartupInstaller() {
		this(new ExtensionBrowserService());
	}

	public ExtensionStartupInstaller(ExtensionBrowserService service) {
		this.service = service;
	}

	/**
	 * Parse a comma-separated list of extension specs.
	 * Each entry may be {@code <id>}, {@code <id>:<version>}, or a direct {@code http(s)://} or {@code file:} metadata URL.
	 *
	 * @param rawSpec raw property/env value
	 * @return deduplicated list of parsed specs preserving insertion order
	 */
	public static List<ExtensionSpec> parseExtensionSpecs(String rawSpec) {
		Map<String, ExtensionSpec> specs = new LinkedHashMap<>();
		if (Util.isEmpty(rawSpec, true)) {
			return new ArrayList<>();
		}
		for (String part : rawSpec.split(",")) {
			String token = part.trim();
			if (token.isEmpty()) {
				continue;
			}
			String lower = token.toLowerCase(Locale.ROOT);
			if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("file:")) {
				specs.put(token, new ExtensionSpec(token, null, true));
			} else {
				int colon = token.indexOf(':');
				if (colon >= 0) {
					String id = token.substring(0, colon).trim();
					String version = token.substring(colon + 1).trim();
					if (!id.isEmpty()) {
						specs.put(id, new ExtensionSpec(id, version.isEmpty() ? null : version, false));
					}
				} else {
					specs.put(token, new ExtensionSpec(token, null, false));
				}
			}
		}
		return new ArrayList<>(specs.values());
	}

	/**
	 * Topologically sort extensions by declared {@code dependencies[].id} edges using Kahn's algorithm.
	 * Ties are broken deterministically by extension ID. Extensions participating in (or blocked by)
	 * a dependency cycle are logged as {@code SEVERE} and omitted from the returned list so non-cyclic
	 * extensions can still be installed.
	 *
	 * @param extensions resolved extension metadata list
	 * @return dependency-ordered list of non-cyclic extensions
	 */
	public static List<ExtensionMetadata> sortByDependencies(List<ExtensionMetadata> extensions) {
		return sortByDependencies(extensions, false);
	}

	/**
	 * Topologically sort extensions by declared {@code dependencies[].id} edges using Kahn's algorithm.
	 *
	 * @param extensions resolved extension metadata list
	 * @param failFast when true, throws {@link AdempiereException} if a dependency cycle is detected
	 * @return dependency-ordered list of non-cyclic extensions
	 */
	public static List<ExtensionMetadata> sortByDependencies(List<ExtensionMetadata> extensions, boolean failFast) {
		Map<String, ExtensionMetadata> byId = new LinkedHashMap<>();
		for (ExtensionMetadata ext : extensions) {
			if (ext != null && !Util.isEmpty(ext.getId(), true)) {
				byId.put(ext.getId(), ext);
			}
		}

		Map<String, Integer> inDegree = new HashMap<>();
		Map<String, Set<String>> dependents = new HashMap<>();
		for (String id : byId.keySet()) {
			inDegree.put(id, 0);
			dependents.put(id, new TreeSet<>());
		}

		for (ExtensionMetadata ext : byId.values()) {
			String id = ext.getId();
			if (!ext.hasDependencies()) {
				continue;
			}
			JsonArray deps = ext.getDependencies();
			for (JsonElement depEl : deps) {
				if (!depEl.isJsonObject()) {
					continue;
				}
				JsonObject depObj = depEl.getAsJsonObject();
				if (!depObj.has("id") || depObj.get("id").isJsonNull()) {
					continue;
				}
				String depId = depObj.get("id").getAsString();
				if (!byId.containsKey(depId)) {
					continue;
				}
				if (dependents.get(depId).add(id)) {
					inDegree.put(id, inDegree.get(id) + 1);
				}
			}
		}

		PriorityQueue<String> ready = new PriorityQueue<>();
		for (Map.Entry<String, Integer> entry : inDegree.entrySet()) {
			if (entry.getValue() == 0) {
				ready.add(entry.getKey());
			}
		}

		List<ExtensionMetadata> ordered = new ArrayList<>(byId.size());
		while (!ready.isEmpty()) {
			String current = ready.poll();
			ordered.add(byId.get(current));
			for (String dependent : dependents.get(current)) {
				int nextDegree = inDegree.get(dependent) - 1;
				inDegree.put(dependent, nextDegree);
				if (nextDegree == 0) {
					ready.add(dependent);
				}
			}
		}

		if (ordered.size() < byId.size()) {
			List<String> cyclicIds = new ArrayList<>();
			for (String id : byId.keySet()) {
				if (inDegree.get(id) > 0) {
					cyclicIds.add(id);
				}
			}
			String message = "Dependency cycle detected among extensions: " + String.join(", ", cyclicIds);
			log.log(Level.SEVERE, message);
			if (failFast) {
				throw new AdempiereException(message);
			}
		}

		return ordered;
	}

	/**
	 * Resolve and install/update all extensions listed in {@code IDEMPIERE_INSTALL_EXTENSIONS}.
	 * Respects {@code IDEMPIERE_INSTALL_EXTENSIONS_FAIL_FAST}: when false (default), errors on individual
	 * extensions are logged without aborting remaining extensions; when true, throws on the first failure.
	 */
	public void installConfiguredExtensions() {
		String rawSpec = SystemProperties.getIDempiereInstallExtensions();
		boolean failFast = SystemProperties.isIDempiereInstallExtensionsFailFast();
		installFromSpecs(parseExtensionSpecs(rawSpec), failFast);
	}

	/**
	 * Resolve, dependency-sort, and install/update the given extension specs in best-effort mode.
	 *
	 * @param specs parsed extension specs
	 */
	public void installFromSpecs(List<ExtensionSpec> specs) {
		installFromSpecs(specs, false);
	}

	/**
	 * Resolve, dependency-sort, and install/update the given extension specs.
	 *
	 * @param specs parsed extension specs
	 * @param failFast when true, rethrows the first resolution, cycle, or installation error
	 */
	public void installFromSpecs(List<ExtensionSpec> specs, boolean failFast) {
		if (specs == null || specs.isEmpty()) {
			return;
		}
		if (ExtensionManagerActivator.context == null) {
			String message = "BundleContext is not available; skipping startup extension installation";
			log.log(Level.SEVERE, message);
			if (failFast) {
				throw new AdempiereException(message);
			}
			return;
		}

		List<ExtensionMetadata> resolved = new ArrayList<>();
		for (ExtensionSpec spec : specs) {
			try {
				ExtensionMetadata metadata = spec.isUrl()
						? service.fetchExtensionMetadata(spec.idOrUrl())
						: service.resolveRepositoryExtensionMetadata(spec.idOrUrl(), spec.version());
				if (metadata != null) {
					resolved.add(metadata);
				}
			} catch (Exception e) {
				String message = "Failed to resolve extension " + spec.idOrUrl()
						+ (spec.version() != null ? ":" + spec.version() : "") + ": " + e.getMessage();
				log.log(Level.SEVERE, message, e);
				if (failFast) {
					throw (e instanceof RuntimeException re) ? re : new AdempiereException(message, e);
				}
			}
		}

		for (ExtensionMetadata ext : sortByDependencies(resolved, failFast)) {
			Callback<String> logCallback = msg -> log.info("[ExtensionInstall " + ext.getId() + "] " + msg);
			try {
				installOrUpdate(ext, logCallback, true);
			} catch (Exception e) {
				String message = "Failed to install extension " + ext.getId() + ": " + e.getMessage();
				log.log(Level.SEVERE, message, e);
				if (failFast) {
					throw (e instanceof RuntimeException re) ? re : new AdempiereException(message, e);
				}
			}
		}
	}

	/**
	 * Install, update, or repair a single extension using the shared validation and SHA-256 pipeline.
	 *
	 * @param ext full extension metadata
	 * @param statusCallback optional progress callback
	 * @param respectAdminState when true (startup), {@code Disabled} and {@code Uninstalled} extensions are skipped
	 * @return short status message describing the action taken
	 * @throws Exception if validation or installation fails
	 */
	public String installOrUpdate(ExtensionMetadata ext, Callback<String> statusCallback, boolean respectAdminState) throws Exception {
		String extId = ext.getId();
		boolean prepared = false;
		try {
			MExtension mExt = new Query(Env.getCtx(), MExtension.Table_Name, "ExtensionId=?", null)
					.setParameters(extId)
					.setOnlyActiveRecords(true)
					.first();

			if (mExt != null) {
				String state = mExt.getExtensionState();
				if (MExtension.EXTENSIONSTATE_Installing.equals(state)) {
					String msg = "Skipping extension " + extId + " because installation is already in progress";
					if (respectAdminState) {
						log.warning(msg);
						return msg;
					}
					throw new AdempiereException(msg);
				}
				if (respectAdminState && (MExtension.EXTENSIONSTATE_Disabled.equals(state)
						|| MExtension.EXTENSIONSTATE_Uninstalled.equals(state))) {
					String msg = "Skipping extension " + extId + " (state=" + state + ")";
					log.info(msg);
					return msg;
				}
				if (MExtension.EXTENSIONSTATE_Installed.equals(state)) {
					Version installedVersion = Version.parseVersion(
							!Util.isEmpty(mExt.getExtensionVersion(), true) ? mExt.getExtensionVersion() : "0.0.0");
					Version targetVersion = Version.parseVersion(ext.getVersion());
					int cmp = targetVersion.compareTo(installedVersion);
					if (cmp > 0) {
						log.info("Updating extension " + extId + " from " + installedVersion + " to " + targetVersion);
						service.validateExtensionForInstall(ext);
						uninstallOldExtensionBundles(mExt);
						service.uninstallBundles(ext);
						service.prepareInstall(ext);
						prepared = true;
						service.installExtension(ext, statusCallback);
						return "Updated " + extId + " from " + installedVersion + " to " + targetVersion;
					} else if (cmp == 0) {
						if (service.checkAllBundlesInstalled(ext)) {
							return "Extension " + extId + " (" + targetVersion + ") is already installed";
						}
						log.info("Repairing missing OSGi bundles for extension " + extId + " (" + targetVersion + ")");
						service.validateExtensionForInstall(ext);
						service.installExtension(ext, statusCallback);
						return "Repaired missing bundles for " + extId + " (" + targetVersion + ")";
					} else {
						return "Skipping older version for " + extId + " (" + targetVersion + " < installed " + installedVersion + ")";
					}
				}
			}

			log.info("Installing extension " + extId + " (" + ext.getVersion() + ")");
			service.validateExtensionForInstall(ext);
			if (mExt != null && MExtension.EXTENSIONSTATE_Disabled.equals(mExt.getExtensionState())) {
				uninstallOldExtensionBundles(mExt);
				service.uninstallBundles(ext);
			}
			MExtension preparedExt = service.prepareInstall(ext);
			prepared = true;
			service.installExtension(ext, statusCallback);
			enablePreviouslyDeactivatedEntities(preparedExt);
			return "Installed " + extId + " (" + ext.getVersion() + ")";
		} catch (Exception e) {
			if (prepared) {
				service.handleInstallationFailure(ext);
			}
			throw e;
		}
	}

	private void enablePreviouslyDeactivatedEntities(MExtension mExt) {
		if (mExt == null || mExt.getAD_Extension_ID() <= 0) {
			return;
		}
		int count = new Query(Env.getCtx(), MExtensionEntity.Table_Name, "AD_Extension_ID=?", null)
				.setParameters(mExt.getAD_Extension_ID())
				.setOnlyActiveRecords(true)
				.count();
		if (count > 0) {
			service.enableExtensionEntities(mExt);
		}
	}

	private void uninstallOldExtensionBundles(MExtension mExt) {
		String metadataStr = mExt.getExtensionMetadata();
		if (Util.isEmpty(metadataStr, true)) {
			return;
		}
		try {
			JsonObject oldJson = JsonParser.parseString(metadataStr).getAsJsonObject();
			ExtensionMetadata oldMetadata = new ExtensionMetadata(oldJson);
			service.uninstallBundles(oldMetadata);
		} catch (Exception e) {
			log.log(Level.WARNING, "Failed to uninstall previous bundles for " + mExt.getExtensionId(), e);
		}
	}
}

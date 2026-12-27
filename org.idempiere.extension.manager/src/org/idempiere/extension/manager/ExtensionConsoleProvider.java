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

import java.util.List;
import java.util.Locale;
import java.util.Properties;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.util.ServerContext;
import org.compiere.model.MExtension;
import org.compiere.model.Query;
import org.compiere.model.SystemProperties;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.eclipse.osgi.framework.console.CommandInterpreter;
import org.eclipse.osgi.framework.console.CommandProvider;
import org.idempiere.extension.manager.form.ExtensionBrowserService;
import org.idempiere.extension.manager.form.ExtensionMetadata;
import org.osgi.framework.Version;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Equinox OSGi console commands for managing iDempiere extensions.
 */
public class ExtensionConsoleProvider implements CommandProvider {

	public ExtensionConsoleProvider() {
	}

	@Override
	public String getHelp() {
		return "\n--- iDempiere Extension Manager commands ---\n"
				+ "\textlist [repo|installed] - list repository and/or installed extensions\n"
				+ "\textinfo <id> - show metadata, state, dependencies, and bundles for an extension\n"
				+ "\textinstall <id|url> [version] - install an extension from repository or metadata URL\n"
				+ "\textupdate <id> [version] - update an installed extension\n"
				+ "\textenable <id> - enable and start a disabled extension\n"
				+ "\textdisable <id> - disable and stop an installed extension\n"
				+ "\textuninstall <id> - uninstall an extension\n";
	}

	public void _extlist(CommandInterpreter ci) {
		String scope = ci.nextArgument();
		boolean showRepo = scope == null || "repo".equalsIgnoreCase(scope);
		boolean showInstalled = scope == null || "installed".equalsIgnoreCase(scope);
		if (!showRepo && !showInstalled) {
			ci.println("Usage: extlist [repo|installed]");
			return;
		}
		runWithSystemContext(ci, () -> {
			ExtensionBrowserService service = new ExtensionBrowserService();
			if (showInstalled) {
				ci.println("Installed extensions:");
				List<MExtension> installed = service.getInstalledExtensions();
				if (installed.isEmpty()) {
					ci.println("  (none)");
				} else {
					for (MExtension ext : installed) {
						ci.println("  " + ext.getExtensionId() + "  " + ext.getExtensionVersion()
								+ "  [" + ext.getExtensionState() + "]  " + ext.getName());
					}
				}
			}
			if (showRepo) {
				ci.println("Repository extensions:");
				if (Util.isEmpty(SystemProperties.getIDempiereRepositoryUrl(), true)) {
					ci.println("  " + Msg.getMsg(Env.getCtx(), "ExtensionRepositoryNotSet"));
				} else {
					JsonArray extensions = service.fetchRepositoryExtensions();
					if (extensions == null || extensions.size() == 0) {
						ci.println("  (none)");
					} else {
						for (JsonElement el : extensions) {
							if (!el.isJsonObject()) {
								continue;
							}
							ExtensionMetadata meta = new ExtensionMetadata(el.getAsJsonObject());
							String version = meta.hasVersion() ? meta.getVersion() : "";
							if (version.isEmpty() && meta.getVersions().size() > 0) {
								Version bestVersion = null;
								for (JsonElement vel : meta.getVersions()) {
									if (!vel.isJsonObject()) {
										continue;
									}
									JsonObject vObj = vel.getAsJsonObject();
									if (vObj.has("version") && !vObj.get("version").isJsonNull()
											&& vObj.get("version").isJsonPrimitive()) {
										String vStr = vObj.get("version").getAsString();
										Version parsed = Version.parseVersion(vStr);
										if (bestVersion == null || parsed.compareTo(bestVersion) > 0) {
											bestVersion = parsed;
											version = vStr;
										}
									}
								}
							}
							ci.println("  " + meta.getId() + "  " + version + "  " + (meta.hasName() ? meta.getName() : ""));
						}
					}
				}
			}
		});
	}

	public void _extinfo(CommandInterpreter ci) {
		String id = ci.nextArgument();
		if (Util.isEmpty(id, true)) {
			ci.println("Usage: extinfo <id>");
			return;
		}
		runWithSystemContext(ci, () -> {
			ExtensionBrowserService service = new ExtensionBrowserService();
			MExtension mExt = findExtension(id);
			ExtensionMetadata meta = null;
			if (mExt != null) {
				ci.println("ID:      " + mExt.getExtensionId());
				ci.println("Name:    " + mExt.getName());
				ci.println("Version: " + mExt.getExtensionVersion());
				ci.println("State:   " + mExt.getExtensionState());
				ci.println("Bundled: " + mExt.isBundled());
				if (!Util.isEmpty(mExt.getExtensionMetadata(), true)) {
					meta = new ExtensionMetadata(JsonParser.parseString(mExt.getExtensionMetadata()).getAsJsonObject());
				}
			} else {
				meta = service.resolveRepositoryExtensionMetadata(id, null);
				ci.println("ID:      " + meta.getId());
				ci.println("Name:    " + (meta.hasName() ? meta.getName() : ""));
				ci.println("Version: " + (meta.hasVersion() ? meta.getVersion() : ""));
				ci.println("State:   (not installed)");
			}
			if (meta != null) {
				if (meta.hasIDempiereVersion()) {
					ci.println("iDempiere Version: " + meta.getIDempiereVersion());
				}
				if (meta.hasBundles()) {
					ci.println("Bundles:");
					for (JsonElement el : meta.getBundles()) {
						if (!el.isJsonObject()) {
							continue;
						}
						JsonObject b = el.getAsJsonObject();
						if (b.has("symbolicName") && !b.get("symbolicName").isJsonNull() && b.get("symbolicName").isJsonPrimitive()) {
							ci.println("  - " + b.get("symbolicName").getAsString());
						}
					}
				}
				if (meta.hasDependencies()) {
					ci.println("Dependencies:");
					for (JsonElement el : meta.getDependencies()) {
						if (!el.isJsonObject()) {
							continue;
						}
						JsonObject d = el.getAsJsonObject();
						String depId = d.has("id") && !d.get("id").isJsonNull() && d.get("id").isJsonPrimitive()
								? d.get("id").getAsString() : "";
						String depVersion = d.has("version") && !d.get("version").isJsonNull() && d.get("version").isJsonPrimitive()
								? d.get("version").getAsString() : "";
						ci.println("  - " + depId + " (" + depVersion + ")");
					}
				}
			}
		});
	}

	public void _extinstall(CommandInterpreter ci) {
		String idOrUrl = ci.nextArgument();
		String version = ci.nextArgument();
		if (Util.isEmpty(idOrUrl, true)) {
			ci.println("Usage: extinstall <id|url> [version]");
			return;
		}
		runWithSystemContext(ci, () -> {
			ExtensionBrowserService service = new ExtensionBrowserService();
			String lower = idOrUrl.toLowerCase(Locale.ROOT);
			ExtensionMetadata meta = (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("file:"))
					? service.fetchExtensionMetadata(idOrUrl)
					: service.resolveRepositoryExtensionMetadata(idOrUrl, version);
			if (meta == null) {
				throw new AdempiereException("Unable to load metadata for " + idOrUrl);
			}
			ExtensionStartupInstaller installer = new ExtensionStartupInstaller(service);
			String result = installer.installOrUpdate(meta, ci::println, false);
			ci.println(result);
		});
	}

	public void _extupdate(CommandInterpreter ci) {
		String id = ci.nextArgument();
		String version = ci.nextArgument();
		if (Util.isEmpty(id, true)) {
			ci.println("Usage: extupdate <id> [version]");
			return;
		}
		runWithSystemContext(ci, () -> {
			MExtension existing = findExtension(id);
			if (existing == null || !MExtension.EXTENSIONSTATE_Installed.equals(existing.getExtensionState())) {
				throw new AdempiereException("Extension is not installed: " + id);
			}
			ExtensionBrowserService service = new ExtensionBrowserService();
			ExtensionMetadata meta = service.resolveRepositoryExtensionMetadata(id, version);
			ExtensionStartupInstaller installer = new ExtensionStartupInstaller(service);
			String result = installer.installOrUpdate(meta, ci::println, false);
			ci.println(result);
		});
	}

	public void _extenable(CommandInterpreter ci) {
		String id = ci.nextArgument();
		if (Util.isEmpty(id, true)) {
			ci.println("Usage: extenable <id>");
			return;
		}
		runWithSystemContext(ci, () -> {
			MExtension mExt = findExtensionOrThrow(id);
			if (!MExtension.EXTENSIONSTATE_Disabled.equals(mExt.getExtensionState())) {
				throw new AdempiereException("Extension is not disabled: " + id + " (state=" + mExt.getExtensionState() + ")");
			}
			ExtensionMetadata meta = new ExtensionMetadata(JsonParser.parseString(mExt.getExtensionMetadata()).getAsJsonObject());
			ExtensionBrowserService service = new ExtensionBrowserService();
			service.enableExtension(meta);
			ci.println("Enabled extension " + id);
		});
	}

	public void _extdisable(CommandInterpreter ci) {
		String id = ci.nextArgument();
		if (Util.isEmpty(id, true)) {
			ci.println("Usage: extdisable <id>");
			return;
		}
		runWithSystemContext(ci, () -> {
			MExtension mExt = findExtensionOrThrow(id);
			if (!MExtension.EXTENSIONSTATE_Installed.equals(mExt.getExtensionState())) {
				throw new AdempiereException("Extension is not installed: " + id + " (state=" + mExt.getExtensionState() + ")");
			}
			ExtensionMetadata meta = new ExtensionMetadata(JsonParser.parseString(mExt.getExtensionMetadata()).getAsJsonObject());
			ExtensionBrowserService service = new ExtensionBrowserService();
			service.validateNoDependentExtensions(meta);
			service.disableExtension(meta);
			ci.println("Disabled extension " + id);
		});
	}

	public void _extuninstall(CommandInterpreter ci) {
		String id = ci.nextArgument();
		if (Util.isEmpty(id, true)) {
			ci.println("Usage: extuninstall <id>");
			return;
		}
		runWithSystemContext(ci, () -> {
			MExtension mExt = findExtensionOrThrow(id);
			if (mExt.isBundled()) {
				throw new AdempiereException(Msg.getMsg(Env.getCtx(), "CannotUninstallBundledExtension"));
			}
			String state = mExt.getExtensionState();
			if (!MExtension.EXTENSIONSTATE_Installed.equals(state) && !MExtension.EXTENSIONSTATE_Disabled.equals(state)) {
				throw new AdempiereException("Extension is not installed or disabled: " + id + " (state=" + state + ")");
			}
			ExtensionMetadata meta = new ExtensionMetadata(JsonParser.parseString(mExt.getExtensionMetadata()).getAsJsonObject());
			ExtensionBrowserService service = new ExtensionBrowserService();
			service.validateNoDependentExtensions(meta);
			service.uninstallExtension(meta);
			ci.println("Uninstalled extension " + id);
		});
	}

	private MExtension findExtension(String id) {
		return new Query(Env.getCtx(), MExtension.Table_Name, "ExtensionId=?", null)
				.setParameters(id)
				.setOnlyActiveRecords(true)
				.first();
	}

	private MExtension findExtensionOrThrow(String id) {
		MExtension mExt = findExtension(id);
		if (mExt == null) {
			throw new AdempiereException("Extension not found: " + id);
		}
		if (Util.isEmpty(mExt.getExtensionMetadata(), true)) {
			throw new AdempiereException("Extension metadata is empty: " + id);
		}
		return mExt;
	}

	@FunctionalInterface
	private interface ConsoleTask {
		void run() throws Exception;
	}

	private void runWithSystemContext(CommandInterpreter ci, ConsoleTask task) {
		ClassLoader cl = Thread.currentThread().getContextClassLoader();
		Properties prevCtx = ServerContext.getCurrentInstance();
		boolean hadPrevCtx = prevCtx != null && !prevCtx.isEmpty();
		try {
			Thread.currentThread().setContextClassLoader(ExtensionConsoleProvider.class.getClassLoader());
			Properties serverContext = new Properties();
			serverContext.setProperty(Env.AD_CLIENT_ID, "0");
			ServerContext.setCurrentInstance(serverContext);
			task.run();
		} catch (Exception e) {
			String msg = e.getMessage();
			if (e instanceof IllegalStateException && msg != null
					&& msg.equals(Msg.getMsg(Env.getCtx(), "ExtensionRepositoryNotSet"))) {
				ci.println(msg);
			} else {
				ci.println("Error: " + msg);
			}
		} finally {
			if (hadPrevCtx) {
				ServerContext.setCurrentInstance(prevCtx);
			} else {
				ServerContext.dispose();
			}
			Thread.currentThread().setContextClassLoader(cl);
		}
	}
}

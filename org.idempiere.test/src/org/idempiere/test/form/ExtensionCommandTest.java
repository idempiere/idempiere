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
package org.idempiere.test.form;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.Dictionary;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import org.adempiere.exceptions.AdempiereException;
import org.compiere.Adempiere;
import org.compiere.model.MExtension;
import org.compiere.model.Query;
import org.compiere.model.SystemProperties;
import org.compiere.util.Env;
import org.eclipse.osgi.framework.console.CommandInterpreter;
import org.idempiere.extension.manager.ExtensionConsoleProvider;
import org.idempiere.extension.manager.ExtensionManagerActivator;
import org.idempiere.extension.manager.ExtensionStartupInstaller;
import org.idempiere.extension.manager.ExtensionStartupInstaller.ExtensionSpec;
import org.idempiere.extension.manager.form.ExtensionBrowserService;
import org.idempiere.extension.manager.form.ExtensionMetadata;
import org.idempiere.extension.manager.form.ExtensionMetadataValidator;
import org.idempiere.test.AbstractTestCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.osgi.framework.Bundle;
import org.osgi.framework.Version;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Integration tests for {@link ExtensionConsoleProvider}, {@link ExtensionStartupInstaller},
 * repository resolution, and mandatory SHA-256 verification.
 */
public class ExtensionCommandTest extends AbstractTestCase {

	@TempDir
	Path tempDir;

	@Test
	public void testParseExtensionSpecs() {
		assertTrue(ExtensionStartupInstaller.parseExtensionSpecs(null).isEmpty());
		assertTrue(ExtensionStartupInstaller.parseExtensionSpecs("  , , ").isEmpty());

		List<ExtensionSpec> specs = ExtensionStartupInstaller.parseExtensionSpecs(
				"com.example.a, com.example.b:1.2.3, https://example.com/ext/metadata.json, file:///tmp/ext/metadata.json, com.example.a:2.0.0");
		assertEquals(4, specs.size());
		assertEquals(new ExtensionSpec("com.example.a", "2.0.0", false), specs.get(0));
		assertEquals(new ExtensionSpec("com.example.b", "1.2.3", false), specs.get(1));
		assertEquals(new ExtensionSpec("https://example.com/ext/metadata.json", null, true), specs.get(2));
		assertEquals(new ExtensionSpec("file:///tmp/ext/metadata.json", null, true), specs.get(3));
	}

	@Test
	public void testSha256MandatoryValidation() {
		ExtensionBrowserService service = new ExtensionBrowserService();

		// Bundled metadata (no downloadUrl) may omit sha256 in schema validation,
		// while downloadable metadata requires sha256 and install always requires sha256
		String bundledJson = buildMetadataJson("com.test.bundled.nosha", "Bundled Ext", "1.0.0",
				"com.test.bundled.bundle", null, null, null);
		assertTrue(ExtensionMetadataValidator.validate(bundledJson).isEmpty());
		String bundledBadShaJson = buildMetadataJson("com.test.bundled.badsha", "Bundled Bad SHA", "1.0.0",
				"com.test.bundled.bundle", "invalid-sha", null, null);
		assertFalse(ExtensionMetadataValidator.validate(bundledBadShaJson).isEmpty());

		String noShaJson = buildMetadataJson("com.test.online.nosha", "Online No SHA", "1.0.0",
				"com.test.online.bundle", null, "https://unreachable.invalid/bundle.jar", null);
		assertFalse(ExtensionMetadataValidator.validate(noShaJson).isEmpty());

		ExtensionMetadata noShaMeta = new ExtensionMetadata(JsonParser.parseString(noShaJson).getAsJsonObject());
		assertThrows(AdempiereException.class, () -> service.validateExtensionForInstall(noShaMeta));
		assertThrows(AdempiereException.class, () -> service.installExtension(noShaMeta, null));

		String badShaJson = buildMetadataJson("com.test.online.badsha", "Online Bad SHA", "1.0.0",
				"com.test.online.bundle", "not-a-valid-sha", "https://unreachable.invalid/bundle.jar", null);
		assertFalse(ExtensionMetadataValidator.validate(badShaJson).isEmpty());

		ExtensionMetadata badShaMeta = new ExtensionMetadata(JsonParser.parseString(badShaJson).getAsJsonObject());
		assertThrows(AdempiereException.class, () -> service.validateExtensionForInstall(badShaMeta));
		assertThrows(AdempiereException.class, () -> service.installExtension(badShaMeta, null));

		// file: URL must be rejected when repository URL is remote or unset
		String fileMetaJson = buildMetadataJson("com.test.online.fileurl", "File URL", "1.0.0",
				"com.test.online.bundle", "a".repeat(64), "file:///tmp/evil.jar", null);
		ExtensionMetadata fileMeta = new ExtensionMetadata(JsonParser.parseString(fileMetaJson).getAsJsonObject());
		try (MockedStatic<SystemProperties> mocked = Mockito.mockStatic(SystemProperties.class, Mockito.CALLS_REAL_METHODS)) {
			mocked.when(SystemProperties::getIDempiereRepositoryUrl).thenReturn("https://example.com/repo");
			assertThrows(AdempiereException.class, () -> service.installExtension(fileMeta, null));

			mocked.when(SystemProperties::getIDempiereRepositoryUrl).thenReturn(null);
			assertThrows(AdempiereException.class, () -> service.installExtension(fileMeta, null));
		}
	}

	@Test
	public void testSortByDependenciesAndCycleDetection() {
		ExtensionMetadata extA = new ExtensionMetadata(JsonParser.parseString(
				buildMetadataJson("com.test.sort.a", "A", "1.0.0", "b.a", "a".repeat(64), null, null))
				.getAsJsonObject());
		ExtensionMetadata extB = new ExtensionMetadata(JsonParser.parseString(
				buildMetadataJson("com.test.sort.b", "B", "1.0.0", "b.b", "b".repeat(64), null,
						new String[][] { { "com.test.sort.a", "1.0.0" } }))
				.getAsJsonObject());
		ExtensionMetadata cyc1 = new ExtensionMetadata(JsonParser.parseString(
				buildMetadataJson("com.test.cyc.1", "C1", "1.0.0", "b.c1", "c".repeat(64), null,
						new String[][] { { "com.test.cyc.2", "1.0.0" } }))
				.getAsJsonObject());
		ExtensionMetadata cyc2 = new ExtensionMetadata(JsonParser.parseString(
				buildMetadataJson("com.test.cyc.2", "C2", "1.0.0", "b.c2", "d".repeat(64), null,
						new String[][] { { "com.test.cyc.1", "1.0.0" } }))
				.getAsJsonObject());

		List<ExtensionMetadata> sorted = ExtensionStartupInstaller.sortByDependencies(List.of(extB, cyc1, extA, cyc2));
		assertEquals(2, sorted.size());
		assertEquals("com.test.sort.a", sorted.get(0).getId());
		assertEquals("com.test.sort.b", sorted.get(1).getId());

		assertThrows(AdempiereException.class,
				() -> ExtensionStartupInstaller.sortByDependencies(List.of(extB, cyc1, extA, cyc2), true));
	}

	@Test
	public void testResolveRepositoryAndStartupInstallLifecycle() throws Exception {
		String idBase = "com.test.repo.base";
		String symBase = "com.test.repo.base.bundle";
		String idChild = "com.test.repo.child";
		String symChild = "com.test.repo.child.bundle";
		String idDisabled = "com.test.repo.disabled";
		String symDisabled = "com.test.repo.disabled.bundle";
		String idBadHash = "com.test.repo.badhash";
		String symBadHash = "com.test.repo.badhash.bundle";

		byte[] jarBase1 = createMinimalBundleJar(symBase, "1.0.0");
		byte[] jarBase2 = createMinimalBundleJar(symBase, "1.1.0");
		byte[] jarChild = createMinimalBundleJar(symChild, "1.0.0");
		byte[] jarDisabled = createMinimalBundleJar(symDisabled, "1.0.0");
		byte[] jarBad = createMinimalBundleJar(symBadHash, "1.0.0");

		Path base1Jar = writeFile(tempDir.resolve("base-1.0.0.jar"), jarBase1);
		Path base2Jar = writeFile(tempDir.resolve("base-1.1.0.jar"), jarBase2);
		Path childJar = writeFile(tempDir.resolve("child-1.0.0.jar"), jarChild);
		Path disabledJar = writeFile(tempDir.resolve("disabled-1.0.0.jar"), jarDisabled);
		Path badJar = writeFile(tempDir.resolve("bad-1.0.0.jar"), jarBad);

		Path base1Meta = writeText(tempDir.resolve("base-1.0.0.json"),
				buildMetadataJson(idBase, "Repo Base", "1.0.0", symBase, sha256Hex(jarBase1), base1Jar.toUri().toString(), null));
		Path base2Meta = writeText(tempDir.resolve("base-1.1.0.json"),
				buildMetadataJson(idBase, "Repo Base", "1.1.0", symBase, sha256Hex(jarBase2), base2Jar.toUri().toString(), null));
		Path childMeta = writeText(tempDir.resolve("child-1.0.0.json"),
				buildMetadataJson(idChild, "Repo Child", "1.0.0", symChild, sha256Hex(jarChild), childJar.toUri().toString(),
						new String[][] { { idBase, "1.0.0" } }));
		Path disabledMeta = writeText(tempDir.resolve("disabled-1.0.0.json"),
				buildMetadataJson(idDisabled, "Repo Disabled", "1.0.0", symDisabled, sha256Hex(jarDisabled), disabledJar.toUri().toString(), null));
		Path badMeta = writeText(tempDir.resolve("bad-1.0.0.json"),
				buildMetadataJson(idBadHash, "Repo Bad Hash", "1.0.0", symBadHash, "0".repeat(64), badJar.toUri().toString(), null));

		writeIndex(tempDir.resolve("index.json"),
				indexEntry(idBase, "Repo Base", new String[][] { { "1.0.0", base1Meta.toUri().toString() }, { "1.1.0", base2Meta.toUri().toString() } }),
				indexEntry(idChild, "Repo Child", new String[][] { { "1.0.0", childMeta.toUri().toString() } }),
				indexEntry(idDisabled, "Repo Disabled", new String[][] { { "1.0.0", disabledMeta.toUri().toString() } }),
				indexEntry(idBadHash, "Repo Bad Hash", new String[][] { { "1.0.0", badMeta.toUri().toString() } }));

		int origClientId = Env.getAD_Client_ID(Env.getCtx());
		int origOrgId = Env.getAD_Org_ID(Env.getCtx());
		int origRoleId = Env.getAD_Role_ID(Env.getCtx());
		String repoUrl = tempDir.toUri().toString();
		try (MockedStatic<SystemProperties> mocked = Mockito.mockStatic(SystemProperties.class, Mockito.CALLS_REAL_METHODS)) {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, 0);
			mocked.when(SystemProperties::getIDempiereRepositoryUrl).thenReturn(repoUrl);

			// Clean up any stale records from prior interrupted runs
			cleanupExtensionRecord(idChild);
			cleanupExtensionRecord(idBase);
			cleanupExtensionRecord(idDisabled);
			cleanupExtensionRecord(idBadHash);

			ExtensionBrowserService service = new ExtensionBrowserService();

			// Verify latest vs pinned version resolution
			assertEquals("1.1.0", service.resolveRepositoryExtensionMetadata(idBase, null).getVersion());
			assertEquals("1.0.0", service.resolveRepositoryExtensionMetadata(idBase, "1.0.0").getVersion());

			// Pre-create Disabled record
			MExtension disabledRec = new MExtension(Env.getCtx(), 0, null);
			disabledRec.setExtensionId(idDisabled);
			disabledRec.setName("Repo Disabled");
			disabledRec.setExtensionVersion("1.0.0");
			disabledRec.setExtensionMetadata(Files.readString(disabledMeta, StandardCharsets.UTF_8));
			disabledRec.setExtensionState(MExtension.EXTENSIONSTATE_Disabled);
			disabledRec.saveEx();

			// Default fail-fast is true when unset
			assertTrue(SystemProperties.isIDempiereInstallExtensionsFailFast());

			// Best-effort mode (fail-fast=false): installs pinned base 1.0.0 before child, skips disabled, logs badHash cleanly
			mocked.when(SystemProperties::isIDempiereInstallExtensionsFailFast).thenReturn(false);
			mocked.when(SystemProperties::getIDempiereInstallExtensions)
					.thenReturn(idChild + "," + idBase + ":1.0.0," + idDisabled + "," + idBadHash);
			new ExtensionStartupInstaller(service).installConfiguredExtensions();

			assertEquals("1.0.0", findExtension(idBase).getExtensionVersion());
			assertEquals(MExtension.EXTENSIONSTATE_Installed, findExtension(idBase).getExtensionState());
			assertEquals(MExtension.EXTENSIONSTATE_Installed, findExtension(idChild).getExtensionState());
			assertEquals(MExtension.EXTENSIONSTATE_Disabled, findExtension(idDisabled).getExtensionState());
			assertNull(findBundle(symDisabled));
			assertEquals(MExtension.EXTENSIONSTATE_Error, findExtension(idBadHash).getExtensionState());
			assertNull(findBundle(symBadHash));

			// Second startup without version pin auto-updates base to 1.1.0 (fail-fast=true)
			mocked.when(SystemProperties::isIDempiereInstallExtensionsFailFast).thenReturn(true);
			mocked.when(SystemProperties::getIDempiereInstallExtensions).thenReturn(idBase);
			new ExtensionStartupInstaller(service).installConfiguredExtensions();

			assertEquals("1.1.0", findExtension(idBase).getExtensionVersion());
			assertEquals(Version.parseVersion("1.1.0"), findBundle(symBase).getVersion());

			// Fail-fast mode throws on bad hash / missing extension
			mocked.when(SystemProperties::getIDempiereInstallExtensions).thenReturn(idBadHash);
			assertThrows(AdempiereException.class,
					() -> new ExtensionStartupInstaller(service).installConfiguredExtensions());
			mocked.when(SystemProperties::getIDempiereInstallExtensions).thenReturn("com.test.repo.doesnotexist");
			assertThrows(AdempiereException.class,
					() -> new ExtensionStartupInstaller(service).installConfiguredExtensions());
		} finally {
			cleanupBundle(symChild);
			cleanupBundle(symBase);
			cleanupBundle(symDisabled);
			cleanupBundle(symBadHash);
			cleanupExtensionRecord(idChild);
			cleanupExtensionRecord(idBase);
			cleanupExtensionRecord(idDisabled);
			cleanupExtensionRecord(idBadHash);
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, origClientId);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, origOrgId);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, origRoleId);
		}
	}

	@Test
	public void testConsoleCommandsEndToEnd() throws Exception {
		String id = "com.test.cmd.ext";
		String sym = "com.test.cmd.ext.bundle";
		byte[] jar1 = createMinimalBundleJar(sym, "1.0.0");
		byte[] jar2 = createMinimalBundleJar(sym, "1.2.0");

		Path jar1Path = writeFile(tempDir.resolve("cmd-1.0.0.jar"), jar1);
		Path jar2Path = writeFile(tempDir.resolve("cmd-1.2.0.jar"), jar2);
		Path meta1Path = writeText(tempDir.resolve("cmd-1.0.0.json"),
				buildMetadataJson(id, "Cmd Ext", "1.0.0", sym, sha256Hex(jar1), jar1Path.toUri().toString(), null));
		Path meta2Path = writeText(tempDir.resolve("cmd-1.2.0.json"),
				buildMetadataJson(id, "Cmd Ext", "1.2.0", sym, sha256Hex(jar2), jar2Path.toUri().toString(), null));

		writeIndex(tempDir.resolve("index.json"),
				indexEntry(id, "Cmd Ext", new String[][] { { "1.0.0", meta1Path.toUri().toString() }, { "1.2.0", meta2Path.toUri().toString() } }));

		int origClientId = Env.getAD_Client_ID(Env.getCtx());
		int origOrgId = Env.getAD_Org_ID(Env.getCtx());
		int origRoleId = Env.getAD_Role_ID(Env.getCtx());
		ExtensionConsoleProvider provider = new ExtensionConsoleProvider();
		try (MockedStatic<SystemProperties> mocked = Mockito.mockStatic(SystemProperties.class, Mockito.CALLS_REAL_METHODS)) {
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, 0);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, 0);
			mocked.when(SystemProperties::getIDempiereRepositoryUrl).thenReturn(tempDir.toUri().toString());
			cleanupExtensionRecord(id);

			StubCommandInterpreter listCi = new StubCommandInterpreter("repo");
			provider._extlist(listCi);
			assertTrue(listCi.output().contains(id) && listCi.output().contains("1.2.0"), listCi.output());

			StubCommandInterpreter installCi = new StubCommandInterpreter(id, "1.0.0");
			provider._extinstall(installCi);
			assertTrue(installCi.output().contains("Installed " + id), installCi.output());
			assertEquals(Bundle.ACTIVE, findBundle(sym).getState());

			StubCommandInterpreter infoCi = new StubCommandInterpreter(id);
			provider._extinfo(infoCi);
			assertTrue(infoCi.output().contains("1.0.0") && infoCi.output().contains(sym), infoCi.output());

			StubCommandInterpreter disableCi = new StubCommandInterpreter(id);
			provider._extdisable(disableCi);
			assertEquals(MExtension.EXTENSIONSTATE_Disabled, findExtension(id).getExtensionState());

			// extinstall on a Disabled extension reinstalls/upgrades cleanly (decision 2b)
			StubCommandInterpreter reinstallDisabledCi = new StubCommandInterpreter(id, "1.0.0");
			provider._extinstall(reinstallDisabledCi);
			assertTrue(reinstallDisabledCi.output().contains("Installed " + id), reinstallDisabledCi.output());
			assertEquals(MExtension.EXTENSIONSTATE_Installed, findExtension(id).getExtensionState());
			assertEquals(Bundle.ACTIVE, findBundle(sym).getState());

			StubCommandInterpreter disableAgainCi = new StubCommandInterpreter(id);
			provider._extdisable(disableAgainCi);
			assertEquals(MExtension.EXTENSIONSTATE_Disabled, findExtension(id).getExtensionState());

			StubCommandInterpreter enableCi = new StubCommandInterpreter(id);
			provider._extenable(enableCi);
			assertEquals(MExtension.EXTENSIONSTATE_Installed, findExtension(id).getExtensionState());

			StubCommandInterpreter updateCi = new StubCommandInterpreter(id);
			provider._extupdate(updateCi);
			assertTrue(updateCi.output().contains("Updated " + id), updateCi.output());
			assertEquals("1.2.0", findExtension(id).getExtensionVersion());
			assertEquals(Version.parseVersion("1.2.0"), findBundle(sym).getVersion());

			StubCommandInterpreter uninstallCi = new StubCommandInterpreter(id);
			provider._extuninstall(uninstallCi);
			assertEquals(MExtension.EXTENSIONSTATE_Uninstalled, findExtension(id).getExtensionState());
			assertNull(findBundle(sym));

			// Direct file: metadata URL works when repo is file: (decision 3b)
			StubCommandInterpreter fileInstallCi = new StubCommandInterpreter(meta1Path.toUri().toString());
			provider._extinstall(fileInstallCi);
			assertTrue(fileInstallCi.output().contains("Installed " + id), fileInstallCi.output());
			assertEquals("1.0.0", findExtension(id).getExtensionVersion());
			StubCommandInterpreter uninstallFileCi = new StubCommandInterpreter(id);
			provider._extuninstall(uninstallFileCi);
			assertEquals(MExtension.EXTENSIONSTATE_Uninstalled, findExtension(id).getExtensionState());

			// Direct file: metadata URL is rejected when repo is remote
			mocked.when(SystemProperties::getIDempiereRepositoryUrl).thenReturn("https://example.com/repo");
			StubCommandInterpreter remoteFileInstallCi = new StubCommandInterpreter(meta1Path.toUri().toString());
			provider._extinstall(remoteFileInstallCi);
			assertTrue(remoteFileInstallCi.output().contains("Error:"), remoteFileInstallCi.output());
			mocked.when(SystemProperties::getIDempiereRepositoryUrl).thenReturn(tempDir.toUri().toString());

			// State guards prevent enabling/disabling/uninstalling an uninstalled extension
			StubCommandInterpreter enableUninstalledCi = new StubCommandInterpreter(id);
			provider._extenable(enableUninstalledCi);
			assertTrue(enableUninstalledCi.output().contains("Error:"), enableUninstalledCi.output());
			assertEquals(MExtension.EXTENSIONSTATE_Uninstalled, findExtension(id).getExtensionState());

			// Bundled extensions cannot be uninstalled from console
			MExtension extRec = findExtension(id);
			extRec.setExtensionState(MExtension.EXTENSIONSTATE_Installed);
			extRec.setIsBundled(true);
			extRec.saveEx();
			StubCommandInterpreter uninstallBundledCi = new StubCommandInterpreter(id);
			provider._extuninstall(uninstallBundledCi);
			assertTrue(uninstallBundledCi.output().contains("Error:"), uninstallBundledCi.output());
			assertEquals(MExtension.EXTENSIONSTATE_Installed, findExtension(id).getExtensionState());

			mocked.when(SystemProperties::getIDempiereRepositoryUrl).thenReturn(null);
			StubCommandInterpreter noRepoListCi = new StubCommandInterpreter("repo");
			provider._extlist(noRepoListCi);
			assertFalse(noRepoListCi.output().contains("Error:"), noRepoListCi.output());
		} finally {
			cleanupBundle(sym);
			cleanupExtensionRecord(id);
			Env.setContext(Env.getCtx(), Env.AD_CLIENT_ID, origClientId);
			Env.setContext(Env.getCtx(), Env.AD_ORG_ID, origOrgId);
			Env.setContext(Env.getCtx(), Env.AD_ROLE_ID, origRoleId);
		}
	}

	private String buildMetadataJson(String id, String name, String version, String symbolicName,
			String sha256, String downloadUrl, String[][] dependencies) {
		JsonObject root = new JsonObject();
		root.addProperty("id", id);
		root.addProperty("name", name);
		root.addProperty("version", version);
		root.addProperty("idempiereVersion", Adempiere.getVersion());

		JsonObject bundle = new JsonObject();
		bundle.addProperty("symbolicName", symbolicName);
		if (sha256 != null) {
			bundle.addProperty("sha256", sha256);
		}
		if (downloadUrl != null) {
			bundle.addProperty("downloadUrl", downloadUrl);
		}
		JsonArray bundles = new JsonArray();
		bundles.add(bundle);
		root.add("bundles", bundles);

		if (dependencies != null && dependencies.length > 0) {
			JsonArray deps = new JsonArray();
			for (String[] dep : dependencies) {
				JsonObject d = new JsonObject();
				d.addProperty("id", dep[0]);
				d.addProperty("version", dep[1]);
				deps.add(d);
			}
			root.add("dependencies", deps);
		}
		return root.toString();
	}

	private JsonObject indexEntry(String id, String name, String[][] versions) {
		JsonObject entry = new JsonObject();
		entry.addProperty("id", id);
		entry.addProperty("name", name);
		JsonArray verArr = new JsonArray();
		for (String[] v : versions) {
			JsonObject vObj = new JsonObject();
			vObj.addProperty("version", v[0]);
			vObj.addProperty("metadataUrl", v[1]);
			verArr.add(vObj);
		}
		entry.add("versions", verArr);
		return entry;
	}

	private void writeIndex(Path indexPath, JsonObject... entries) throws IOException {
		JsonObject root = new JsonObject();
		JsonArray arr = new JsonArray();
		for (JsonObject entry : entries) {
			arr.add(entry);
		}
		root.add("extensions", arr);
		Files.writeString(indexPath, root.toString(), StandardCharsets.UTF_8);
	}

	private Path writeFile(Path path, byte[] data) throws IOException {
		Files.write(path, data);
		return path;
	}

	private Path writeText(Path path, String text) throws IOException {
		Files.writeString(path, text, StandardCharsets.UTF_8);
		return path;
	}

	private byte[] createMinimalBundleJar(String symbolicName, String version) throws IOException {
		Manifest manifest = new Manifest();
		Attributes attrs = manifest.getMainAttributes();
		attrs.put(Attributes.Name.MANIFEST_VERSION, "1.0");
		attrs.putValue("Bundle-ManifestVersion", "2");
		attrs.putValue("Bundle-Name", symbolicName);
		attrs.putValue("Bundle-SymbolicName", symbolicName);
		attrs.putValue("Bundle-Version", version);

		ByteArrayOutputStream baos = new ByteArrayOutputStream();
		try (JarOutputStream jos = new JarOutputStream(baos, manifest)) {
			// Empty OSGi bundle is valid and can be installed and started
		}
		return baos.toByteArray();
	}

	private String sha256Hex(byte[] data) throws Exception {
		MessageDigest digest = MessageDigest.getInstance("SHA-256");
		byte[] hash = digest.digest(data);
		StringBuilder sb = new StringBuilder();
		for (byte b : hash) {
			String hex = Integer.toHexString(0xff & b);
			if (hex.length() == 1) {
				sb.append('0');
			}
			sb.append(hex);
		}
		return sb.toString();
	}

	private MExtension findExtension(String extId) {
		return new Query(Env.getCtx(), MExtension.Table_Name, "ExtensionId=?", null)
				.setParameters(extId)
				.first();
	}

	private Bundle findBundle(String symbolicName) {
		if (ExtensionManagerActivator.context == null) {
			return null;
		}
		for (Bundle bundle : ExtensionManagerActivator.context.getBundles()) {
			if (symbolicName.equals(bundle.getSymbolicName()) && bundle.getState() != Bundle.UNINSTALLED) {
				return bundle;
			}
		}
		return null;
	}

	private void cleanupBundle(String symbolicName) {
		try {
			Bundle bundle = findBundle(symbolicName);
			if (bundle != null) {
				if (bundle.getState() == Bundle.ACTIVE) {
					bundle.stop();
				}
				bundle.uninstall();
			}
		} catch (Exception e) {
			// Best-effort cleanup
		}
	}

	private void cleanupExtensionRecord(String extId) {
		List<MExtension> exts = new Query(Env.getCtx(), MExtension.Table_Name, "ExtensionId=?", null)
				.setParameters(extId)
				.list();
		for (MExtension ext : exts) {
			ext.deleteEx(true);
		}
	}

	private static class StubCommandInterpreter implements CommandInterpreter {
		private final Deque<String> args;
		private final List<String> lines = new ArrayList<>();

		StubCommandInterpreter(String... args) {
			this.args = new ArrayDeque<>(Arrays.asList(args));
		}

		String output() {
			return String.join("\n", lines);
		}

		@Override
		public String nextArgument() {
			return args.pollFirst();
		}

		@Override
		public Object execute(String cmd) {
			return null;
		}

		@Override
		public void print(Object o) {
			lines.add(String.valueOf(o));
		}

		@Override
		public void println() {
			lines.add("");
		}

		@Override
		public void println(Object o) {
			lines.add(String.valueOf(o));
		}

		@Override
		public void printStackTrace(Throwable t) {
			lines.add(String.valueOf(t));
		}

		@Override
		public void printDictionary(Dictionary<?, ?> dic, String title) {
		}

		@Override
		public void printBundleResource(Bundle bundle, String resource) {
		}
	}
}

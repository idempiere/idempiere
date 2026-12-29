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
package org.idempiere.test.base;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import org.adempiere.base.ComponentBlackListService;
import org.adempiere.base.ComponentBlackListService.ComponentInfo;
import org.adempiere.base.ComponentBlackListService.ReloadResult;
import org.adempiere.base.UnmatchedBlackListEntry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * OSGi integration tests for {@link ComponentBlackListService}.
 */
public class ComponentBlackListServiceTest {

	private static final String TEST_COMPONENT = "org.idempiere.test.event.MyComponent";
	private static final String[] PROTECTED_COMPONENTS = {
			"org.adempiere.base.event.EventManager",
			"org.adempiere.base.ds.DynamicServiceLocator",
			"org.compiere.db.DB_PostgreSQL",
			"org.compiere.db.DB_Oracle",
			"org.idempiere.felix.webconsole.security.provider",
			"org.idempiere.model.RequiredPluginValidator"
	};

	private File blacklistFile;
	private boolean fileExistedBefore;
	private byte[] originalFileBytes;

	@BeforeEach
	void setUp() throws IOException {
		blacklistFile = ComponentBlackListService.getBlackListFile();
		fileExistedBefore = blacklistFile.exists();
		originalFileBytes = fileExistedBefore ? Files.readAllBytes(blacklistFile.toPath()) : null;
	}

	@AfterEach
	void tearDown() throws IOException {
		if (fileExistedBefore) {
			Files.write(blacklistFile.toPath(), originalFileBytes);
		} else if (blacklistFile.exists()) {
			Files.delete(blacklistFile.toPath());
		}
		ComponentBlackListService.reload();
	}

	private ComponentInfo findComponent(String name) {
		return ComponentBlackListService.getComponents(name).stream()
				.filter(c -> c.name().equals(name))
				.findFirst()
				.orElse(null);
	}

	@Test
	void testTransientDisableAndEnableWithoutDuplicates() {
		ComponentInfo initial = findComponent(TEST_COMPONENT);
		assertNotNull(initial, "Expected test DS component to be loaded: " + TEST_COMPONENT);
		assertTrue(initial.enabled(), "Test component should start enabled");
		assertFalse(initial.blacklisted(), "Test component should not start blacklisted");

		assertTrue(ComponentBlackListService.disableComponent(TEST_COMPONENT, false));
		// Disable again to confirm no duplicates in getBlackListComponentNames()
		assertTrue(ComponentBlackListService.disableComponent(TEST_COMPONENT, false));

		ComponentInfo disabled = findComponent(TEST_COMPONENT);
		assertNotNull(disabled);
		assertFalse(disabled.enabled(), "Component should be disabled in SCR");
		assertTrue(disabled.blacklisted(), "Component should be marked blacklisted");
		assertFalse(disabled.persisted(), "Transient disable should not be marked persisted");

		long occurrences = Arrays.stream(ComponentBlackListService.getBlackListComponentNames())
				.filter(TEST_COMPONENT::equals)
				.count();
		assertEquals(1, occurrences, "Disabled component name must appear exactly once");

		assertTrue(ComponentBlackListService.enableComponent(TEST_COMPONENT, false));

		ComponentInfo enabled = findComponent(TEST_COMPONENT);
		assertNotNull(enabled);
		assertTrue(enabled.enabled(), "Component should be re-enabled in SCR");
		assertFalse(enabled.blacklisted(), "Component should no longer be blacklisted");
	}

	@Test
	void testPersistPreservesCommentsAndReloadReconciles() throws IOException {
		Files.write(blacklistFile.toPath(), List.of(
				"# Custom comment line",
				"",
				"# Another comment"
		), StandardCharsets.UTF_8);
		ComponentBlackListService.reload();

		assertTrue(ComponentBlackListService.disableComponent(TEST_COMPONENT, true));

		List<String> persistedLines = Files.readAllLines(blacklistFile.toPath(), StandardCharsets.UTF_8);
		assertTrue(persistedLines.contains("# Custom comment line"), "Existing comments must be preserved");
		assertTrue(persistedLines.contains("# Another comment"), "Existing comments must be preserved");
		assertTrue(persistedLines.contains(TEST_COMPONENT), "Component must be persisted to file");

		ComponentInfo disabled = findComponent(TEST_COMPONENT);
		assertNotNull(disabled);
		assertTrue(disabled.blacklisted());
		assertTrue(disabled.persisted());

		// Temporarily re-enable without touching file, then verify reload clears transient override
		assertTrue(ComponentBlackListService.enableComponent(TEST_COMPONENT, false));
		assertTrue(findComponent(TEST_COMPONENT).enabled(), "Component should be temporarily enabled");

		ReloadResult afterReload = ComponentBlackListService.reload();
		assertTrue(afterReload.newlyDisabled().contains(TEST_COMPONENT), "Reload should re-disable persisted entry");
		assertFalse(findComponent(TEST_COMPONENT).enabled(), "Reload should restore file-blacklisted state");

		// Replace valid entry with a misspelled entry in file and reload
		String typo = "org.idempiere.test.event.MyComponet";
		Files.write(blacklistFile.toPath(), List.of(
				"# Custom comment line",
				typo
		), StandardCharsets.UTF_8);

		ReloadResult typoReload = ComponentBlackListService.reload();
		assertTrue(typoReload.newlyEnabled().contains(TEST_COMPONENT), "Removed component should be re-enabled on reload");
		assertTrue(findComponent(TEST_COMPONENT).enabled());

		UnmatchedBlackListEntry unmatched = typoReload.unmatched().stream()
				.filter(u -> u.entry().equals(typo))
				.findFirst()
				.orElse(null);
		assertNotNull(unmatched, "Misspelled component should be reported as unmatched");
		assertTrue(unmatched.suggestions().contains(TEST_COMPONENT),
				"Closest-match suggestions should include " + TEST_COMPONENT + ", got: " + unmatched.suggestions());

		// Remove unmatched entry and verify file keeps comment
		assertTrue(ComponentBlackListService.removeBlackListEntry(typo, true));
		List<String> afterRemove = Files.readAllLines(blacklistFile.toPath(), StandardCharsets.UTF_8);
		assertTrue(afterRemove.contains("# Custom comment line"));
		assertFalse(afterRemove.contains(typo));
		assertTrue(ComponentBlackListService.getUnmatchedEntries().isEmpty());
	}

	@Test
	void testGuardrailsForProtectedAndUnknownComponents() {
		for (String protectedComponent : PROTECTED_COMPONENTS) {
			assertTrue(ComponentBlackListService.isProtectedComponent(protectedComponent),
					"Expected component to be protected: " + protectedComponent);
			assertThrows(IllegalArgumentException.class,
					() -> ComponentBlackListService.disableComponent(protectedComponent, false),
					"Protected component must not be disableable: " + protectedComponent);
		}

		IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
				() -> ComponentBlackListService.disableComponent("org.idempiere.test.event.MyComponet", false));
		assertTrue(ex.getMessage().contains(TEST_COMPONENT),
				"Error message for unknown component should include closest-match suggestion: " + ex.getMessage());
	}
}

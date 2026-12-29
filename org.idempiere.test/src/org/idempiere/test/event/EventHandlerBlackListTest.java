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
package org.idempiere.test.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.adempiere.base.UnmatchedBlackListEntry;
import org.adempiere.base.event.EventHandlerInfo;
import org.adempiere.base.event.EventHandlerReloadResult;
import org.adempiere.base.event.EventManager;
import org.adempiere.base.event.IEventManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.osgi.service.event.Event;
import org.osgi.service.event.EventHandler;

/**
 * OSGi integration tests for runtime event handler blacklisting, persistence,
 * reload reconciliation, and diagnostics in {@link EventManager}.
 */
public class EventHandlerBlackListTest {

	private static final String TOPIC_A = "idempiere/test/blacklist/topicA";
	private static final String TOPIC_B = "idempiere/test/blacklist/topicB";

	private static class TestRecordingEventHandler implements EventHandler {
		final AtomicInteger countA = new AtomicInteger();
		final AtomicInteger countB = new AtomicInteger();

		@Override
		public void handleEvent(Event event) {
			if (TOPIC_A.equals(event.getTopic())) {
				countA.incrementAndGet();
			} else if (TOPIC_B.equals(event.getTopic())) {
				countB.incrementAndGet();
			}
		}
	}

	private File blacklistFile;
	private boolean fileExistedBefore;
	private byte[] originalFileBytes;
	private TestRecordingEventHandler handler;
	private String handlerClass;

	@BeforeEach
	void setUp() throws IOException {
		blacklistFile = EventManager.getBlackListFile();
		fileExistedBefore = blacklistFile.exists();
		originalFileBytes = fileExistedBefore ? Files.readAllBytes(blacklistFile.toPath()) : null;

		handler = new TestRecordingEventHandler();
		handlerClass = handler.getClass().getName();
		IEventManager em = EventManager.getInstance();
		assertTrue(em.register(new String[] { TOPIC_A, TOPIC_B }, handler));
	}

	@AfterEach
	void tearDown() throws IOException {
		IEventManager em = EventManager.getInstance();
		if (handler != null) {
			em.unregister(handler);
		}
		if (fileExistedBefore) {
			Files.write(blacklistFile.toPath(), originalFileBytes);
		} else if (blacklistFile.exists()) {
			Files.delete(blacklistFile.toPath());
		}
		em.reloadEventHandlerBlackList();
	}

	@Test
	void testLiveDisableAndEnableSingleTopicAndWildcard() {
		IEventManager em = EventManager.getInstance();

		// Both topics deliver initially
		em.sendEvent(EventManager.newEvent(TOPIC_A, "a1"));
		em.sendEvent(EventManager.newEvent(TOPIC_B, "b1"));
		assertEquals(1, handler.countA.get());
		assertEquals(1, handler.countB.get());

		// Temporarily disable topicA only
		assertTrue(em.disableEventHandler(handlerClass, TOPIC_A, false));
		em.sendEvent(EventManager.newEvent(TOPIC_A, "a2"));
		em.sendEvent(EventManager.newEvent(TOPIC_B, "b2"));
		assertEquals(1, handler.countA.get(), "Disabled topicA must not fire");
		assertEquals(2, handler.countB.get(), "Unblacklisted topicB must still fire");

		// Re-enable topicA live without restart
		assertTrue(em.enableEventHandler(handlerClass, TOPIC_A, false));
		em.sendEvent(EventManager.newEvent(TOPIC_A, "a3"));
		assertEquals(2, handler.countA.get(), "Re-enabled topicA must fire immediately");

		// Wildcard disable stops both topics
		assertTrue(em.disableEventHandler(handlerClass, "*", false));
		em.sendEvent(EventManager.newEvent(TOPIC_A, "a4"));
		em.sendEvent(EventManager.newEvent(TOPIC_B, "b3"));
		assertEquals(2, handler.countA.get());
		assertEquals(2, handler.countB.get());

		// Re-enabling a single topic under wildcard leaves the other disabled
		assertTrue(em.enableEventHandler(handlerClass, TOPIC_A, false));
		em.sendEvent(EventManager.newEvent(TOPIC_A, "a5"));
		em.sendEvent(EventManager.newEvent(TOPIC_B, "b4"));
		assertEquals(3, handler.countA.get(), "Single topic enabled from wildcard must fire");
		assertEquals(2, handler.countB.get(), "Other topic must remain disabled");

		// Re-enable all topics
		assertTrue(em.enableEventHandler(handlerClass, "*", false));
		em.sendEvent(EventManager.newEvent(TOPIC_B, "b5"));
		assertEquals(3, handler.countB.get());
	}

	@Test
	void testPersistWildcardExpansionReloadAndDiagnostics() throws IOException {
		IEventManager em = EventManager.getInstance();
		Files.write(blacklistFile.toPath(), List.of("# Keep this comment", ""), StandardCharsets.UTF_8);
		em.reloadEventHandlerBlackList();

		// Persist wildcard disable
		assertTrue(em.disableEventHandler(handlerClass, "*", true));
		List<String> linesAfterWildcard = Files.readAllLines(blacklistFile.toPath(), StandardCharsets.UTF_8);
		assertTrue(linesAfterWildcard.contains("# Keep this comment"));
		assertTrue(linesAfterWildcard.contains(handlerClass + "[*]"));

		// Persist single-topic enable expands [*] into remaining topicB
		assertTrue(em.enableEventHandler(handlerClass, TOPIC_A, true));
		List<String> linesAfterExpand = Files.readAllLines(blacklistFile.toPath(), StandardCharsets.UTF_8);
		assertTrue(linesAfterExpand.contains("# Keep this comment"));
		assertFalse(linesAfterExpand.contains(handlerClass + "[*]"));
		assertTrue(linesAfterExpand.contains(handlerClass + "[" + TOPIC_B + "]"));

		List<EventHandlerInfo> infos = em.getRegisteredEventHandlers().stream()
				.filter(i -> i.className().equals(handlerClass))
				.toList();
		assertEquals(2, infos.size());
		EventHandlerInfo infoA = infos.stream().filter(i -> i.topic().equals(TOPIC_A)).findFirst().orElseThrow();
		EventHandlerInfo infoB = infos.stream().filter(i -> i.topic().equals(TOPIC_B)).findFirst().orElseThrow();
		assertTrue(infoA.active() && !infoA.blacklisted());
		assertFalse(infoB.active());
		assertTrue(infoB.blacklisted() && infoB.persisted());

		// Write malformed line and typo topic line, reload, and verify diagnostics
		String malformed = "BadLineWithoutBrackets";
		String typoTopic = "idempiere/test/blacklist/topicZ";
		Files.write(blacklistFile.toPath(), List.of(
				"# Keep this comment",
				malformed,
				handlerClass + "[" + typoTopic + "]"
		), StandardCharsets.UTF_8);

		EventHandlerReloadResult reloadRes = em.reloadEventHandlerBlackList();
		assertTrue(reloadRes.newlyEnabled().contains(handlerClass + "[" + TOPIC_B + "]"),
				"Removed topicB should be re-enabled on reload");

		UnmatchedBlackListEntry malformedEntry = reloadRes.unmatched().stream()
				.filter(u -> u.entry().equals(malformed))
				.findFirst()
				.orElse(null);
		assertNotNull(malformedEntry, "Malformed line should be reported");

		UnmatchedBlackListEntry typoEntry = reloadRes.unmatched().stream()
				.filter(u -> u.entry().equals(handlerClass + "[" + typoTopic + "]"))
				.findFirst()
				.orElse(null);
		assertNotNull(typoEntry, "Misspelled topic should be reported");
		assertFalse(typoEntry.suggestions().isEmpty(), "Should suggest registered topics");

		assertTrue(em.removeEventHandlerBlackListEntry(malformed, true));
		assertTrue(em.removeEventHandlerBlackListEntry(handlerClass + "[" + typoTopic + "]", true));
		assertTrue(em.getUnmatchedBlackListEntries().isEmpty());
	}

	@Test
	void testRejectsUnknownHandlerAndUnknownTopic() {
		IEventManager em = EventManager.getInstance();

		IllegalArgumentException unknownCls = assertThrows(IllegalArgumentException.class,
				() -> em.disableEventHandler(handlerClass + "Typo", TOPIC_A, false));
		assertTrue(unknownCls.getMessage().contains(handlerClass),
				"Unknown handler error should include closest match: " + unknownCls.getMessage());

		IllegalArgumentException unknownTopic = assertThrows(IllegalArgumentException.class,
				() -> em.disableEventHandler(handlerClass, "idempiere/test/blacklist/topicX", false));
		assertTrue(unknownTopic.getMessage().contains(TOPIC_A) || unknownTopic.getMessage().contains(TOPIC_B),
				"Unknown topic error should suggest registered topics: " + unknownTopic.getMessage());
	}
}

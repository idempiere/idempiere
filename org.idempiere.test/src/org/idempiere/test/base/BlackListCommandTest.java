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

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Dictionary;
import java.util.Iterator;

import org.adempiere.base.ComponentBlackListService;
import org.adempiere.base.equinox.BlackListCommand;
import org.eclipse.osgi.framework.console.CommandInterpreter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.osgi.framework.Bundle;

/**
 * Tests for the Equinox OSGi {@code blacklist} console command ({@link BlackListCommand}).
 */
public class BlackListCommandTest {

	private static final String TEST_COMPONENT = "org.idempiere.test.event.MyComponent";

	private static class CapturingCommandInterpreter implements CommandInterpreter {
		private final Iterator<String> args;
		private final StringBuilder out = new StringBuilder();

		CapturingCommandInterpreter(String... arguments) {
			this.args = Arrays.asList(arguments).iterator();
		}

		String output() {
			return out.toString();
		}

		@Override
		public String nextArgument() {
			return args.hasNext() ? args.next() : null;
		}

		@Override
		public Object execute(String cmd) {
			return null;
		}

		@Override
		public void print(Object o) {
			out.append(o);
		}

		@Override
		public void println() {
			out.append('\n');
		}

		@Override
		public void println(Object o) {
			out.append(o).append('\n');
		}

		@Override
		public void printStackTrace(Throwable t) {
			out.append(t).append('\n');
		}

		@Override
		public void printDictionary(Dictionary<?, ?> dic, String title) {
		}

		@Override
		public void printBundleResource(Bundle bundle, String resource) {
		}
	}

	@AfterEach
	void tearDown() {
		ComponentBlackListService.reload();
	}

	private String run(String... args) {
		BlackListCommand cmd = new BlackListCommand();
		CapturingCommandInterpreter ci = new CapturingCommandInterpreter(args);
		cmd._blacklist(ci);
		return ci.output();
	}

	@Test
	void testConsoleSubcommands() {
		String help = run("help");
		assertTrue(help.contains("blacklist status|list"));
		assertTrue(help.contains("blacklist reload"));

		String componentsOut = run("components", "MyComponent");
		assertTrue(componentsOut.contains(TEST_COMPONENT), "Should list test component: " + componentsOut);

		String disableOut = run("disable", TEST_COMPONENT, "--temp");
		assertTrue(disableOut.contains("Disabled component: " + TEST_COMPONENT), disableOut);
		assertTrue(disableOut.contains("[temp]"), disableOut);

		String statusOut = run("status");
		assertTrue(statusOut.contains(TEST_COMPONENT), statusOut);
		assertTrue(statusOut.contains("[temp]"), statusOut);

		String protectedOut = run("disable", "org.adempiere.base.event.EventManager", "--temp");
		assertTrue(protectedOut.contains("Error:") && protectedOut.contains("protected"), protectedOut);

		String enableOut = run("enable", TEST_COMPONENT, "--temp");
		assertTrue(enableOut.contains("Enabled component: " + TEST_COMPONENT), enableOut);

		String handlersOut = run("handlers");
		assertTrue(handlersOut.contains("Total:") || handlersOut.contains("No matching"), handlersOut);

		String checkOut = run("check");
		assertTrue(checkOut.contains("All blacklist entries matched.") || checkOut.contains("Unmatched"), checkOut);

		String reloadOut = run("reload", "components");
		assertTrue(reloadOut.contains("Reloaded components.blacklist"), reloadOut);
	}
}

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
package org.adempiere.base.equinox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.adempiere.base.ComponentBlackListService;
import org.adempiere.base.ComponentBlackListService.ComponentInfo;
import org.adempiere.base.ComponentBlackListService.ReloadResult;
import org.adempiere.base.UnmatchedBlackListEntry;
import org.adempiere.base.event.EventHandlerInfo;
import org.adempiere.base.event.EventHandlerReloadResult;
import org.adempiere.base.event.EventManager;
import org.adempiere.base.event.IEventManager;
import org.compiere.util.Util;
import org.eclipse.osgi.framework.console.CommandInterpreter;
import org.eclipse.osgi.framework.console.CommandProvider;

/**
 * Unified OSGi console command for inspecting, modifying, checking, and reloading
 * {@code components.blacklist} and {@code event.handlers.blacklist} at runtime.
 */
public class BlackListCommand implements CommandProvider {

	public BlackListCommand() {
	}

	@Override
	public String getHelp() {
		StringBuilder sb = new StringBuilder();
		sb.append("---Blacklist Management---\n");
		sb.append("\tblacklist status|list - show active component and event handler blacklists\n");
		sb.append("\tblacklist components [filter] - list loaded OSGi DS components\n");
		sb.append("\tblacklist handlers [filter] - list registered OSGi event handlers\n");
		sb.append("\tblacklist disable <componentName> [--temp] - disable a loaded DS component\n");
		sb.append("\tblacklist enable <componentName> [--temp] - re-enable a blacklisted DS component (or remove unmatched entry)\n");
		sb.append("\tblacklist disable-handler <className[topics|*]> [--temp] - disable a registered event handler/topic(s)\n");
		sb.append("\tblacklist enable-handler <className[topics|*]> [--temp] - re-enable a blacklisted event handler/topic(s)\n");
		sb.append("\tblacklist reload [components|handlers] - reload blacklist file(s) from {IDEMPIERE_HOME}\n");
		sb.append("\tblacklist check - check for unmatched or malformed entries with typo suggestions\n");
		return sb.toString();
	}

	public void _blacklist(CommandInterpreter ci) {
		List<String> args = new ArrayList<>();
		String arg;
		while ((arg = ci.nextArgument()) != null) {
			args.add(arg);
		}
		if (args.isEmpty()) {
			ci.print(getHelp());
			return;
		}
		String sub = args.get(0).toLowerCase(Locale.ROOT);
		List<String> rest = args.subList(1, args.size());

		try {
			switch (sub) {
				case "help" -> ci.print(getHelp());
				case "status", "list" -> handleStatus(ci);
				case "components" -> handleComponents(ci, rest);
				case "handlers" -> handleHandlers(ci, rest);
				case "disable" -> handleDisableComponent(ci, rest);
				case "enable" -> handleEnableComponent(ci, rest);
				case "disable-handler" -> handleDisableHandler(ci, rest);
				case "enable-handler" -> handleEnableHandler(ci, rest);
				case "reload" -> handleReload(ci, rest);
				case "check" -> handleCheck(ci);
				default -> {
					ci.println("Unknown blacklist subcommand: " + sub);
					ci.print(getHelp());
				}
			}
		} catch (IllegalArgumentException | IllegalStateException e) {
			ci.println("Error: " + e.getMessage());
		}
	}

	private void handleStatus(CommandInterpreter ci) {
		ci.println("=== Component Blacklist (" + ComponentBlackListService.getBlackListFile().getAbsolutePath() + ") ===");
		List<ComponentInfo> blacklistedComps = ComponentBlackListService.getComponents().stream()
				.filter(ComponentInfo::blacklisted)
				.toList();
		List<UnmatchedBlackListEntry> unmatchedComps = ComponentBlackListService.getUnmatchedEntries();
		if (blacklistedComps.isEmpty() && unmatchedComps.isEmpty()) {
			ci.println("  (none)");
		} else {
			for (ComponentInfo info : blacklistedComps) {
				String tag = info.persisted() ? "[file]" : "[temp]";
				ci.println("  " + tag + " " + info.name() + " (" + info.bundleSymbolicName() + ") - " + info.state());
			}
			for (UnmatchedBlackListEntry u : unmatchedComps) {
				ci.println("  [unmatched] " + u.entry() + " - " + formatUnmatchedDetails(u));
			}
		}

		ci.println("=== Event Handler Blacklist (" + EventManager.getBlackListFile().getAbsolutePath() + ") ===");
		IEventManager em = EventManager.getInstance();
		List<EventHandlerInfo> blacklistedHandlers = em.getRegisteredEventHandlers().stream()
				.filter(EventHandlerInfo::blacklisted)
				.toList();
		List<UnmatchedBlackListEntry> unmatchedHandlers = em.getUnmatchedBlackListEntries();
		if (blacklistedHandlers.isEmpty() && unmatchedHandlers.isEmpty()) {
			ci.println("  (none)");
		} else {
			for (EventHandlerInfo info : blacklistedHandlers) {
				String tag = info.persisted() ? "[file]" : "[temp]";
				String wild = info.wildcardBlacklisted() ? " (via *)" : "";
				ci.println("  " + tag + " " + info.className() + "[" + info.topic() + "]" + wild);
			}
			for (UnmatchedBlackListEntry u : unmatchedHandlers) {
				ci.println("  [unmatched] " + u.entry() + " - " + formatUnmatchedDetails(u));
			}
		}
	}

	private void handleComponents(CommandInterpreter ci, List<String> rest) {
		String filter = rest.isEmpty() ? null : String.join(" ", rest);
		List<ComponentInfo> components = ComponentBlackListService.getComponents(filter);
		if (components.isEmpty()) {
			ci.println("No matching DS components found.");
			return;
		}
		for (ComponentInfo info : components) {
			String bl = info.protectedComponent()
					? "PROTECTED"
					: (info.blacklisted() ? (info.persisted() ? "BLACKLISTED(file)" : "BLACKLISTED(temp)") : "-");
			ci.println(String.format("%-24s | %-18s | %-32s | %s",
					info.state(), bl, info.bundleSymbolicName(), info.name()));
		}
		ci.println("Total: " + components.size() + " component(s)");
	}

	private void handleHandlers(CommandInterpreter ci, List<String> rest) {
		String filter = rest.isEmpty() ? "" : String.join(" ", rest).trim().toLowerCase(Locale.ROOT);
		List<EventHandlerInfo> handlers = EventManager.getInstance().getRegisteredEventHandlers();
		int count = 0;
		for (EventHandlerInfo info : handlers) {
			String state = info.active() ? "ACTIVE" : "DISABLED";
			if (!filter.isEmpty()) {
				boolean matches = info.className().toLowerCase(Locale.ROOT).contains(filter)
						|| info.topic().toLowerCase(Locale.ROOT).contains(filter)
						|| info.filter().toLowerCase(Locale.ROOT).contains(filter)
						|| state.toLowerCase(Locale.ROOT).contains(filter);
				if (!matches) {
					continue;
				}
			}
			String bl = info.blacklisted()
					? (info.persisted() ? "BLACKLISTED(file)" : "BLACKLISTED(temp)")
					: "-";
			String filterSuffix = Util.isEmpty(info.filter()) ? "" : " " + info.filter();
			ci.println(String.format("%-10s | %-18s | %s[%s]%s",
					state, bl, info.className(), info.topic(), filterSuffix));
			count++;
		}
		if (count == 0) {
			ci.println("No matching event handlers found.");
		} else {
			ci.println("Total: " + count + " subscription(s)");
		}
	}

	private void handleDisableComponent(CommandInterpreter ci, List<String> rest) {
		boolean temp = rest.contains("--temp");
		List<String> positional = rest.stream().filter(a -> !"--temp".equals(a)).toList();
		if (positional.size() != 1) {
			ci.println("Usage: blacklist disable <componentName> [--temp]");
			return;
		}
		String name = positional.get(0);
		boolean ok = ComponentBlackListService.disableComponent(name, !temp);
		if (ok) {
			ci.println("Disabled component: " + name + (temp ? " [temp]" : " [persisted]"));
		} else {
			ci.println("Failed to disable component: " + name);
		}
	}

	private void handleEnableComponent(CommandInterpreter ci, List<String> rest) {
		boolean temp = rest.contains("--temp");
		List<String> positional = rest.stream().filter(a -> !"--temp".equals(a)).toList();
		if (positional.size() != 1) {
			ci.println("Usage: blacklist enable <componentName> [--temp]");
			return;
		}
		String name = positional.get(0);
		boolean ok = ComponentBlackListService.enableComponent(name, !temp);
		if (ok) {
			ci.println("Enabled component: " + name + (temp ? " [temp]" : " [persisted]"));
		} else {
			ci.println("Failed to enable component: " + name);
		}
	}

	private void handleDisableHandler(CommandInterpreter ci, List<String> rest) {
		boolean temp = rest.contains("--temp");
		List<String> positional = rest.stream().filter(a -> !"--temp".equals(a)).toList();
		HandlerSpec spec = parseHandlerSpec(positional);
		if (spec == null) {
			ci.println("Usage: blacklist disable-handler <className[topic1,topic2|*]> [--temp]");
			return;
		}
		IEventManager em = EventManager.getInstance();
		for (String topic : spec.topics()) {
			em.disableEventHandler(spec.className(), topic, !temp);
		}
		ci.println("Disabled event handler: " + spec.className() + "[" + String.join(",", spec.topics()) + "]"
				+ (temp ? " [temp]" : " [persisted]"));
	}

	private void handleEnableHandler(CommandInterpreter ci, List<String> rest) {
		boolean temp = rest.contains("--temp");
		List<String> positional = rest.stream().filter(a -> !"--temp".equals(a)).toList();
		if (positional.isEmpty() || positional.size() > 2) {
			ci.println("Usage: blacklist enable-handler <className[topic1,topic2|*]> [--temp]");
			return;
		}
		IEventManager em = EventManager.getInstance();
		HandlerSpec spec = parseHandlerSpec(positional);
		if (spec == null) {
			// Allow removing a raw malformed entry directly
			String rawEntry = positional.get(0);
			if (em.removeEventHandlerBlackListEntry(rawEntry, !temp)) {
				ci.println("Removed unmatched/malformed entry: " + rawEntry + (temp ? " [temp]" : " [persisted]"));
			} else {
				ci.println("Usage: blacklist enable-handler <className[topic1,topic2|*]> [--temp]");
			}
			return;
		}
		for (String topic : spec.topics()) {
			em.enableEventHandler(spec.className(), topic, !temp);
		}
		ci.println("Enabled event handler: " + spec.className() + "[" + String.join(",", spec.topics()) + "]"
				+ (temp ? " [temp]" : " [persisted]"));
	}

	private void handleReload(CommandInterpreter ci, List<String> rest) {
		String target = rest.isEmpty() ? "all" : rest.get(0).toLowerCase(Locale.ROOT);
		if (!"all".equals(target) && !"components".equals(target) && !"handlers".equals(target)) {
			ci.println("Usage: blacklist reload [components|handlers]");
			return;
		}
		if ("all".equals(target) || "components".equals(target)) {
			ReloadResult res = ComponentBlackListService.reload();
			ci.println("Reloaded " + ComponentBlackListService.BLACKLIST_FILE_NAME
					+ ": disabled=" + res.newlyDisabled().size()
					+ ", enabled=" + res.newlyEnabled().size()
					+ ", unmatched=" + res.unmatched().size());
			for (String d : res.newlyDisabled()) {
				ci.println("  - disabled: " + d);
			}
			for (String e : res.newlyEnabled()) {
				ci.println("  + enabled: " + e);
			}
			for (UnmatchedBlackListEntry u : res.unmatched()) {
				ci.println("  ! unmatched: " + u.entry() + " - " + formatUnmatchedDetails(u));
			}
		}
		if ("all".equals(target) || "handlers".equals(target)) {
			EventHandlerReloadResult res = EventManager.getInstance().reloadEventHandlerBlackList();
			ci.println("Reloaded " + EventManager.BLACKLIST_FILE_NAME
					+ ": disabled=" + res.newlyDisabled().size()
					+ ", enabled=" + res.newlyEnabled().size()
					+ ", unmatched=" + res.unmatched().size());
			for (String d : res.newlyDisabled()) {
				ci.println("  - disabled: " + d);
			}
			for (String e : res.newlyEnabled()) {
				ci.println("  + enabled: " + e);
			}
			for (UnmatchedBlackListEntry u : res.unmatched()) {
				ci.println("  ! unmatched: " + u.entry() + " - " + formatUnmatchedDetails(u));
			}
		}
	}

	private void handleCheck(CommandInterpreter ci) {
		List<UnmatchedBlackListEntry> compUnmatched = ComponentBlackListService.getUnmatchedEntries();
		List<UnmatchedBlackListEntry> handlerUnmatched = EventManager.getInstance().getUnmatchedBlackListEntries();
		if (compUnmatched.isEmpty() && handlerUnmatched.isEmpty()) {
			ci.println("All blacklist entries matched.");
			return;
		}
		if (!compUnmatched.isEmpty()) {
			ci.println("Unmatched component blacklist entries (" + compUnmatched.size() + "):");
			for (UnmatchedBlackListEntry u : compUnmatched) {
				ci.println("  ! " + u.entry() + " - " + formatUnmatchedDetails(u));
			}
		}
		if (!handlerUnmatched.isEmpty()) {
			ci.println("Unmatched event handler blacklist entries (" + handlerUnmatched.size() + "):");
			for (UnmatchedBlackListEntry u : handlerUnmatched) {
				ci.println("  ! " + u.entry() + " - " + formatUnmatchedDetails(u));
			}
		}
	}

	private record HandlerSpec(String className, List<String> topics) {}

	private static HandlerSpec parseHandlerSpec(List<String> positional) {
		if (positional.size() == 2) {
			String cls = positional.get(0).trim();
			String topicArg = positional.get(1).trim();
			if (cls.isEmpty() || topicArg.isEmpty()) {
				return null;
			}
			List<String> topics = splitTopics(topicArg);
			return topics.isEmpty() ? null : new HandlerSpec(cls, topics);
		}
		if (positional.size() == 1) {
			String compact = positional.get(0).trim().replace(" ", "");
			int start = compact.indexOf('[');
			int end = start > 0 ? compact.indexOf(']', start) : -1;
			if (start <= 0 || end <= start + 1 || end != compact.length() - 1) {
				return null;
			}
			String cls = compact.substring(0, start);
			List<String> topics = splitTopics(compact.substring(start + 1, end));
			return topics.isEmpty() ? null : new HandlerSpec(cls, topics);
		}
		return null;
	}

	private static List<String> splitTopics(String topicPart) {
		if ("*".equals(topicPart)) {
			return List.of("*");
		}
		List<String> result = new ArrayList<>();
		for (String part : topicPart.split(",")) {
			String t = part.trim();
			if (!t.isEmpty()) {
				result.add(t);
			}
		}
		return result;
	}

	private static String formatUnmatchedDetails(UnmatchedBlackListEntry entry) {
		if (entry.suggestions().isEmpty()) {
			return entry.reason();
		}
		return entry.reason() + " (did you mean: " + String.join(", ", entry.suggestions()) + "?)";
	}
}

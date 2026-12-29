/******************************************************************************
 * Product: Adempiere ERP & CRM Smart Business Solution                       *
 * Copyright (C) 2010 Heng Sin Low                                            *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 *****************************************************************************/
package org.adempiere.base.event;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Dictionary;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;

import org.adempiere.base.BaseActivator;
import org.adempiere.base.BlackListUtils;
import org.adempiere.base.UnmatchedBlackListEntry;
import org.adempiere.base.event.annotations.BaseEventHandler;
import org.compiere.model.PO;
import org.compiere.util.CLogger;
import org.compiere.util.Env;
import org.compiere.util.Ini;
import org.compiere.util.Util;
import org.osgi.framework.BundleContext;
import org.osgi.framework.FrameworkEvent;
import org.osgi.framework.FrameworkListener;
import org.osgi.framework.ServiceRegistration;
import org.osgi.service.event.Event;
import org.osgi.service.event.EventAdmin;
import org.osgi.service.event.EventConstants;
import org.osgi.service.event.EventHandler;

/**
 * Simple wrapper for the osgi event admin service.<br/>
 * Usage: EventManager.getInstance().sendEvent/postEvent
 * @author hengsin
 *
 */
public class EventManager implements IEventManager {

	public static final String BLACKLIST_FILE_NAME = "event.handlers.blacklist";

	private static final List<String> DEFAULT_FILE_HEADER = List.of(
			"# Each line should be in the format of <event handler class name>[<comma separated event topic name>] (use * to match all event topics)",
			"#",
			"# Examples:",
			"# org.adempiere.base.event.RequestEventHandler[adempiere/po/afterChange]",
			"# org.adempiere.base.event.RequestEventHandler[*]",
			"# org.adempiere.base.event.delegate.AutoProduceEventDelegate[adempiere/doc/beforeComplete]",
			"#",
			"# The system will ignore any lines that start with a '#' and any blank lines.",
			"# Changes take effect on startup or after running blacklist reload."
	);

	private static final class HandlerRegistration {
		final EventHandler eventHandler;
		final String handlerClassName;
		final String[] originalTopics;
		final String filter;
		ServiceRegistration<?> activeRegistration;
		String[] activeTopics;

		HandlerRegistration(EventHandler eventHandler, String handlerClassName, String[] originalTopics, String filter) {
			this.eventHandler = eventHandler;
			this.handlerClassName = handlerClassName;
			this.originalTopics = originalTopics;
			this.filter = filter;
			this.activeTopics = new String[0];
		}
	}

	private EventAdmin eventAdmin;
	private static IEventManager instance = null;
	private final static CLogger log = CLogger.getCLogger(EventManager.class);

	private final static Object mutex = new Object();

	/** Lock serializing handler registration tracking and blacklist state updates */
	private final Object stateLock = new Object();

	private final Map<EventHandler, List<HandlerRegistration>> registrations = new LinkedHashMap<>();

	/** File-backed wildcard entries: className[*] */
	private final Set<String> fileWildcardHandlers = new LinkedHashSet<>();
	/** File-backed topic entries: className -> set of topics */
	private final Map<String, Set<String>> fileTopicMap = new LinkedHashMap<>();
	/** Raw trimmed lines from file that did not parse as className[topics] */
	private final List<String> malformedFileLines = new ArrayList<>();

	/** Transient runtime disables (persist = false) */
	private final Set<String> tempDisabledWildcard = new LinkedHashSet<>();
	private final Map<String, Set<String>> tempDisabledTopics = new LinkedHashMap<>();
	/** Transient runtime re-enables of file-blacklisted entries (persist = false) */
	private final Set<String> tempEnabledWildcard = new LinkedHashSet<>();
	private final Map<String, Set<String>> tempEnabledTopics = new LinkedHashMap<>();

	private FrameworkListener frameworkListener = null;
	private volatile boolean startupCheckDone = false;

	/**
	 * @return {@code {IDEMPIERE_HOME}/event.handlers.blacklist} file reference
	 */
	public static File getBlackListFile() {
		return new File(Ini.getAdempiereHome(), BLACKLIST_FILE_NAME);
	}

	/**
	 * @param eventAdmin
	 */
	public void bindEventAdmin(EventAdmin eventAdmin) {
		synchronized (mutex) {
			if (instance == null) {
				instance = this;
				synchronized (stateLock) {
					retrieveBlacklistHandlersLocked();
				}
				registerFrameworkListener();
				mutex.notifyAll();
			}
		}
		this.eventAdmin = eventAdmin;
	}

	private void registerFrameworkListener() {
		BundleContext ctx = BaseActivator.getBundleContext();
		if (ctx != null && frameworkListener == null) {
			frameworkListener = event -> {
				if (event.getType() == FrameworkEvent.STARTED && !startupCheckDone) {
					startupCheckDone = true;
					logUnmatchedWarnings();
				}
			};
			ctx.addFrameworkListener(frameworkListener);
		}
	}

	private void retrieveBlacklistHandlersLocked() {
		fileWildcardHandlers.clear();
		fileTopicMap.clear();
		malformedFileLines.clear();
		File file = getBlackListFile();
		if (!file.exists()) {
			return;
		}
		try {
			List<String> lines = BlackListUtils.readLines(file);
			for (String rawLine : lines) {
				String trimmed = rawLine != null ? rawLine.trim() : null;
				if (Util.isEmpty(trimmed) || trimmed.startsWith("#")) {
					continue;
				}
				String s = trimmed.replace(" ", "");
				int topicStart = s.indexOf('[');
				int topicEnd = topicStart > 0 ? s.indexOf(']', topicStart) : -1;
				if (topicStart <= 0 || topicEnd <= topicStart + 1 || topicEnd != s.length() - 1) {
					malformedFileLines.add(trimmed);
					log.warning("Malformed entry in " + BLACKLIST_FILE_NAME + ": " + trimmed
							+ " (expected <className>[<topic1,topic2|*>] format)");
					continue;
				}
				String className = s.substring(0, topicStart);
				String topicValue = s.substring(topicStart + 1, topicEnd);
				if ("*".equals(topicValue)) {
					fileWildcardHandlers.add(className);
					fileTopicMap.remove(className);
					continue;
				}
				if (fileWildcardHandlers.contains(className)) {
					continue;
				}
				String[] topics = topicValue.split(",");
				Set<String> validTopics = new LinkedHashSet<>();
				for (String topic : topics) {
					if (!Util.isEmpty(topic)) {
						validTopics.add(topic);
					}
				}
				if (validTopics.isEmpty()) {
					malformedFileLines.add(trimmed);
					log.warning("Malformed entry in " + BLACKLIST_FILE_NAME + ": " + trimmed + " (no topics specified)");
					continue;
				}
				if (validTopics.contains("*")) {
					fileWildcardHandlers.add(className);
					fileTopicMap.remove(className);
				} else {
					fileTopicMap.computeIfAbsent(className, k -> new LinkedHashSet<>()).addAll(validTopics);
				}
			}
		} catch (IOException e) {
			log.log(Level.SEVERE, "Failed to read " + file.getAbsolutePath(), e);
		}
	}

	/**
	 * @param eventAdmin
	 */
	public void unbindEventAdmin(EventAdmin eventAdmin) {
		this.eventAdmin = null;
		BundleContext ctx = BaseActivator.getBundleContext();
		if (ctx != null && frameworkListener != null) {
			try {
				ctx.removeFrameworkListener(frameworkListener);
			} catch (IllegalStateException ignored) {
				// bundle context already invalid
			}
			frameworkListener = null;
		}
	}

	/**
	 * Get the singleton instance created by the osgi service framework
	 * @return EventManager
	 */
	public static IEventManager getInstance() {
		synchronized (mutex) {
			while (instance == null) {
				try {
					mutex.wait(10000);
				} catch (InterruptedException e) {
				}
			}
		}
		return instance;
	}

	/* (non-Javadoc)
	 * @see org.adempiere.base.event.IEventManager#postEvent(org.osgi.service.event.Event)
	 */
	@Override
	public boolean postEvent(Event event) {
		if (eventAdmin != null) {
			//copy current session context for restoration in asynchronous event thread
			if (!event.containsProperty(EVENT_CONTEXT)) {
				Map<String, Object> properties = new HashMap<>();
				for (String key : event.getPropertyNames()) {
					properties.put(key, event.getProperty(key));
				}
				properties.put(EVENT_CONTEXT, getCurrentSessionContext());
				event = newEvent(event.getTopic(), properties, true);
			}

			eventAdmin.postEvent(event);
			return true;
		}
		return false;
	}

	/* (non-Javadoc)
	 * @see org.adempiere.base.event.IEventManager#sendEvent(org.osgi.service.event.Event)
	 */
	@Override
	public boolean sendEvent(Event event) {
		if (eventAdmin != null) {
			eventAdmin.sendEvent(event);
			return true;
		}
		return false;
	}

	/* (non-Javadoc)
	 * @see org.adempiere.base.event.IEventManager#register(java.lang.String, org.osgi.service.event.EventHandler)
	 */
	@Override
	public boolean register(String topic, EventHandler eventHandler) {
		return register(topic, null, eventHandler);
	}

	/* (non-Javadoc)
	 * @see org.adempiere.base.event.IEventManager#register(java.lang.String[], org.osgi.service.event.EventHandler)
	 */
	@Override
	public boolean register(String[] topics, EventHandler eventHandler) {
		return register(topics, null, eventHandler);
	}

	/* (non-Javadoc)
	 * @see org.adempiere.base.event.IEventManager#register(java.lang.String, java.lang.String, org.osgi.service.event.EventHandler)
	 */
	@Override
	public boolean register(String topic, String filter, EventHandler eventHandler) {
		String[] topics = new String[] {topic};
		return register(topics, filter, eventHandler);
	}

	private static String resolveHandlerClassName(EventHandler eventHandler) {
		String className = eventHandler.getClass().getName();
		if (eventHandler instanceof BaseEventHandler beh && beh.getDelegateClass() != null) {
			className = beh.getDelegateClass().getName();
		}
		return className;
	}

	private boolean isTopicBlackListedLocked(String className, String topic) {
		Set<String> tempEnabled = tempEnabledTopics.get(className);
		if (tempEnabled != null && tempEnabled.contains(topic)) {
			return false;
		}
		if (tempDisabledWildcard.contains(className)) {
			return true;
		}
		Set<String> tempDisabled = tempDisabledTopics.get(className);
		if (tempDisabled != null && tempDisabled.contains(topic)) {
			return true;
		}
		if (tempEnabledWildcard.contains(className)) {
			return false;
		}
		if (fileWildcardHandlers.contains(className)) {
			return true;
		}
		Set<String> fileTopics = fileTopicMap.get(className);
		return fileTopics != null && fileTopics.contains(topic);
	}

	private boolean isWildcardBlackListedLocked(String className) {
		if (tempDisabledWildcard.contains(className)) {
			return true;
		}
		if (tempEnabledWildcard.contains(className)) {
			return false;
		}
		return fileWildcardHandlers.contains(className);
	}

	private boolean isTopicPersistedBlackListedLocked(String className, String topic) {
		if (!isTopicBlackListedLocked(className, topic)) {
			return false;
		}
		if (tempDisabledWildcard.contains(className)) {
			return false;
		}
		Set<String> tempDisabled = tempDisabledTopics.get(className);
		if (tempDisabled != null && tempDisabled.contains(topic)) {
			return false;
		}
		if (tempEnabledWildcard.contains(className)) {
			return false;
		}
		if (fileWildcardHandlers.contains(className)) {
			return true;
		}
		Set<String> fileTopics = fileTopicMap.get(className);
		return fileTopics != null && fileTopics.contains(topic);
	}

	private String[] filterAllowedTopicsLocked(String className, String[] originalTopics) {
		List<String> allowed = new ArrayList<>(originalTopics.length);
		for (String topic : originalTopics) {
			if (!isTopicBlackListedLocked(className, topic)) {
				allowed.add(topic);
			}
		}
		return allowed.toArray(new String[0]);
	}

	private ServiceRegistration<?> registerOsgiService(BundleContext bundleContext, String[] topics,
			String filter, EventHandler eventHandler) {
		Dictionary<String, Object> d = new Hashtable<>();
		d.put(EventConstants.EVENT_TOPIC, topics);
		if (filter != null) {
			d.put(EventConstants.EVENT_FILTER, filter);
		}
		return bundleContext.registerService(EventHandler.class.getName(), eventHandler, d);
	}

	private void safeUnregister(ServiceRegistration<?> registration) {
		if (registration != null) {
			try {
				registration.unregister();
			} catch (IllegalStateException ignored) {
				// already unregistered
			}
		}
	}

	/* (non-Javadoc)
	 * @see org.adempiere.base.event.IEventManager#register(java.lang.String[], java.lang.String, org.osgi.service.event.EventHandler)
	 */
	@Override
	public boolean register(String[] topics, String filter, EventHandler eventHandler) {
		BundleContext bundleContext = BaseActivator.getBundleContext();
		if (bundleContext == null) {
			log.severe("No bundle context. Topic=" + Arrays.toString(topics));
			return false;
		}
		if (topics == null || topics.length == 0 || eventHandler == null) {
			return false;
		}

		String className = resolveHandlerClassName(eventHandler);
		String[] originalCopy = Arrays.copyOf(topics, topics.length);

		synchronized (stateLock) {
			HandlerRegistration reg = new HandlerRegistration(eventHandler, className, originalCopy, filter);
			registrations.computeIfAbsent(eventHandler, k -> new ArrayList<>()).add(reg);

			String[] allowedTopics = filterAllowedTopicsLocked(className, originalCopy);
			if (allowedTopics.length == 0) {
				reg.activeRegistration = null;
				reg.activeTopics = new String[0];
				return false;
			}
			reg.activeRegistration = registerOsgiService(bundleContext, allowedTopics, filter, eventHandler);
			reg.activeTopics = allowedTopics;
			return true;
		}
	}

	/* (non-Javadoc)
	 * @see org.adempiere.base.event.IEventManager#unregister(org.osgi.service.event.EventHandler)
	 */
	@Override
	public boolean unregister(EventHandler eventHandler) {
		List<HandlerRegistration> list;
		synchronized (stateLock) {
			list = registrations.remove(eventHandler);
		}
		if (list == null) {
			return false;
		}
		for (HandlerRegistration reg : list) {
			safeUnregister(reg.activeRegistration);
			reg.activeRegistration = null;
			reg.activeTopics = new String[0];
		}
		return true;
	}

	private void reconcileRegistrationsLocked(Set<String> newlyDisabledOut, Set<String> newlyEnabledOut) {
		BundleContext bundleContext = BaseActivator.getBundleContext();
		if (bundleContext == null) {
			return;
		}
		for (List<HandlerRegistration> list : registrations.values()) {
			for (HandlerRegistration reg : list) {
				String[] desiredTopics = filterAllowedTopicsLocked(reg.handlerClassName, reg.originalTopics);
				if (Arrays.equals(desiredTopics, reg.activeTopics)) {
					continue;
				}
				Set<String> prevSet = new LinkedHashSet<>(Arrays.asList(reg.activeTopics));
				Set<String> nextSet = new LinkedHashSet<>(Arrays.asList(desiredTopics));
				if (newlyDisabledOut != null) {
					for (String t : prevSet) {
						if (!nextSet.contains(t)) {
							newlyDisabledOut.add(reg.handlerClassName + "[" + t + "]");
						}
					}
				}
				if (newlyEnabledOut != null) {
					for (String t : nextSet) {
						if (!prevSet.contains(t)) {
							newlyEnabledOut.add(reg.handlerClassName + "[" + t + "]");
						}
					}
				}

				safeUnregister(reg.activeRegistration);
				if (desiredTopics.length > 0) {
					reg.activeRegistration = registerOsgiService(bundleContext, desiredTopics, reg.filter, reg.eventHandler);
					reg.activeTopics = desiredTopics;
				} else {
					reg.activeRegistration = null;
					reg.activeTopics = new String[0];
				}
			}
		}
	}

	private Map<String, Set<String>> collectKnownHandlerTopicsLocked() {
		Map<String, Set<String>> known = new LinkedHashMap<>();
		for (List<HandlerRegistration> list : registrations.values()) {
			for (HandlerRegistration reg : list) {
				Set<String> topicSet = known.computeIfAbsent(reg.handlerClassName, k -> new LinkedHashSet<>());
				Collections.addAll(topicSet, reg.originalTopics);
			}
		}
		return known;
	}

	private static boolean lineMatchesHandlerClass(String trimmedLine, String className) {
		String compact = trimmedLine.replace(" ", "");
		int bracket = compact.indexOf('[');
		if (bracket <= 0) {
			return false;
		}
		return compact.substring(0, bracket).equals(className);
	}

	private void persistClassFileRulesLocked(String className) {
		List<String> replacements;
		if (fileWildcardHandlers.contains(className)) {
			replacements = List.of(className + "[*]");
		} else {
			Set<String> topics = fileTopicMap.get(className);
			if (topics == null || topics.isEmpty()) {
				replacements = List.of();
			} else {
				replacements = List.of(className + "[" + String.join(",", topics) + "]");
			}
		}
		try {
			BlackListUtils.replaceMatchingEntriesInFile(
					getBlackListFile(),
					line -> lineMatchesHandlerClass(line, className),
					replacements,
					DEFAULT_FILE_HEADER);
		} catch (IOException e) {
			throw new IllegalStateException("Failed to update " + BLACKLIST_FILE_NAME + ": " + e.getMessage(), e);
		}
	}

	@Override
	public List<EventHandlerInfo> getRegisteredEventHandlers() {
		List<EventHandlerInfo> result = new ArrayList<>();
		synchronized (stateLock) {
			for (List<HandlerRegistration> list : registrations.values()) {
				for (HandlerRegistration reg : list) {
					Set<String> activeSet = new LinkedHashSet<>(Arrays.asList(reg.activeTopics));
					boolean wildcard = isWildcardBlackListedLocked(reg.handlerClassName);
					for (String topic : reg.originalTopics) {
						boolean blacklisted = isTopicBlackListedLocked(reg.handlerClassName, topic);
						boolean active = activeSet.contains(topic);
						boolean persisted = isTopicPersistedBlackListedLocked(reg.handlerClassName, topic);
						result.add(new EventHandlerInfo(
								reg.handlerClassName,
								topic,
								reg.filter,
								active,
								blacklisted,
								wildcard && blacklisted,
								persisted));
					}
				}
			}
		}
		result.sort(Comparator.comparing(EventHandlerInfo::className, String.CASE_INSENSITIVE_ORDER)
				.thenComparing(EventHandlerInfo::topic, String.CASE_INSENSITIVE_ORDER)
				.thenComparing(EventHandlerInfo::filter, String.CASE_INSENSITIVE_ORDER));
		return result;
	}

	@Override
	public List<UnmatchedBlackListEntry> getUnmatchedBlackListEntries() {
		List<UnmatchedBlackListEntry> unmatched = new ArrayList<>();
		synchronized (stateLock) {
			Map<String, Set<String>> known = collectKnownHandlerTopicsLocked();
			Set<String> knownClasses = known.keySet();

			for (String malformed : malformedFileLines) {
				unmatched.add(new UnmatchedBlackListEntry(malformed, "Malformed entry (expected className[topics|*])", List.of()));
			}

			Set<String> effectiveWildcards = new LinkedHashSet<>();
			for (String cls : fileWildcardHandlers) {
				if (!tempEnabledWildcard.contains(cls)) {
					effectiveWildcards.add(cls);
				}
			}
			effectiveWildcards.addAll(tempDisabledWildcard);
			for (String cls : effectiveWildcards) {
				if (!knownClasses.contains(cls)) {
					List<String> suggestions = BlackListUtils.findClosestMatches(cls, knownClasses, 3);
					unmatched.add(new UnmatchedBlackListEntry(cls + "[*]", "Handler class not found", suggestions));
				}
			}

			Map<String, Set<String>> effectiveTopics = new LinkedHashMap<>();
			for (Map.Entry<String, Set<String>> entry : fileTopicMap.entrySet()) {
				String cls = entry.getKey();
				if (tempEnabledWildcard.contains(cls) || effectiveWildcards.contains(cls)) {
					continue;
				}
				Set<String> topics = new LinkedHashSet<>(entry.getValue());
				Set<String> tempEn = tempEnabledTopics.get(cls);
				if (tempEn != null) {
					topics.removeAll(tempEn);
				}
				if (!topics.isEmpty()) {
					effectiveTopics.put(cls, topics);
				}
			}
			for (Map.Entry<String, Set<String>> entry : tempDisabledTopics.entrySet()) {
				String cls = entry.getKey();
				if (effectiveWildcards.contains(cls)) {
					continue;
				}
				effectiveTopics.computeIfAbsent(cls, k -> new LinkedHashSet<>()).addAll(entry.getValue());
			}

			for (Map.Entry<String, Set<String>> entry : effectiveTopics.entrySet()) {
				String cls = entry.getKey();
				Set<String> registeredTopics = known.get(cls);
				if (registeredTopics == null) {
					List<String> suggestions = BlackListUtils.findClosestMatches(cls, knownClasses, 3);
					unmatched.add(new UnmatchedBlackListEntry(
							cls + "[" + String.join(",", entry.getValue()) + "]",
							"Handler class not found",
							suggestions));
				} else {
					for (String topic : entry.getValue()) {
						if (!registeredTopics.contains(topic)) {
							List<String> suggestions = BlackListUtils.findClosestMatches(topic, registeredTopics, 3);
							unmatched.add(new UnmatchedBlackListEntry(
									cls + "[" + topic + "]",
									"Topic not registered on handler",
									suggestions));
						}
					}
				}
			}
		}
		return unmatched;
	}

	private void logUnmatchedWarnings() {
		List<UnmatchedBlackListEntry> unmatched = getUnmatchedBlackListEntries();
		for (UnmatchedBlackListEntry entry : unmatched) {
			StringBuilder msg = new StringBuilder();
			msg.append("Unmatched entry in ").append(BLACKLIST_FILE_NAME).append(": ")
					.append(entry.entry()).append(" (").append(entry.reason()).append(")");
			if (!entry.suggestions().isEmpty()) {
				msg.append(". Did you mean: ").append(String.join(", ", entry.suggestions())).append("?");
			}
			log.warning(msg.toString());
		}
	}

	@Override
	public boolean disableEventHandler(String className, String topicOrWildcard, boolean persist) {
		String cls = BlackListUtils.validateSingleLineEntry(className).replace(" ", "");
		String topic = BlackListUtils.validateSingleLineEntry(topicOrWildcard).replace(" ", "");
		if (topic.contains(",") || topic.contains("[") || topic.contains("]")) {
			throw new IllegalArgumentException("Specify a single topic or '*' (got: " + topic + ")");
		}

		synchronized (stateLock) {
			Map<String, Set<String>> known = collectKnownHandlerTopicsLocked();
			Set<String> registeredTopics = known.get(cls);
			if (registeredTopics == null) {
				List<String> suggestions = BlackListUtils.findClosestMatches(cls, known.keySet(), 3);
				String hint = suggestions.isEmpty() ? "" : ". Did you mean: " + String.join(", ", suggestions) + "?";
				throw new IllegalArgumentException("Event handler class not found: " + cls + hint);
			}
			boolean isWildcard = "*".equals(topic);
			if (!isWildcard && !registeredTopics.contains(topic)) {
				List<String> suggestions = BlackListUtils.findClosestMatches(topic, registeredTopics, 3);
				String hint = suggestions.isEmpty() ? "" : ". Did you mean: " + String.join(", ", suggestions) + "?";
				throw new IllegalArgumentException("Topic '" + topic + "' is not registered on " + cls + hint);
			}

			if (persist) {
				if (isWildcard) {
					fileWildcardHandlers.add(cls);
					fileTopicMap.remove(cls);
					tempDisabledWildcard.remove(cls);
					tempDisabledTopics.remove(cls);
					tempEnabledWildcard.remove(cls);
					tempEnabledTopics.remove(cls);
				} else {
					if (!fileWildcardHandlers.contains(cls)) {
						fileTopicMap.computeIfAbsent(cls, k -> new LinkedHashSet<>()).add(topic);
					}
					removeTopicFromMap(tempDisabledTopics, cls, topic);
					removeTopicFromMap(tempEnabledTopics, cls, topic);
					tempEnabledWildcard.remove(cls);
				}
				persistClassFileRulesLocked(cls);
			} else {
				if (isWildcard) {
					tempEnabledWildcard.remove(cls);
					tempEnabledTopics.remove(cls);
					tempDisabledTopics.remove(cls);
					if (!fileWildcardHandlers.contains(cls)) {
						tempDisabledWildcard.add(cls);
					}
				} else {
					removeTopicFromMap(tempEnabledTopics, cls, topic);
					boolean coveredByFile = !tempEnabledWildcard.contains(cls)
							&& (fileWildcardHandlers.contains(cls)
									|| (fileTopicMap.containsKey(cls) && fileTopicMap.get(cls).contains(topic)));
					if (!coveredByFile) {
						tempDisabledTopics.computeIfAbsent(cls, k -> new LinkedHashSet<>()).add(topic);
					}
				}
			}

			reconcileRegistrationsLocked(null, null);
			if (log.isLoggable(Level.INFO)) {
				log.info("Disabled event handler " + cls + "[" + topic + "] (persist=" + persist + ")");
			}
			return true;
		}
	}

	@Override
	public boolean enableEventHandler(String className, String topicOrWildcard, boolean persist) {
		String cls = BlackListUtils.validateSingleLineEntry(className).replace(" ", "");
		String topic = BlackListUtils.validateSingleLineEntry(topicOrWildcard).replace(" ", "");
		if (topic.contains(",") || topic.contains("[") || topic.contains("]")) {
			throw new IllegalArgumentException("Specify a single topic or '*' (got: " + topic + ")");
		}

		synchronized (stateLock) {
			Map<String, Set<String>> known = collectKnownHandlerTopicsLocked();
			Set<String> registeredTopics = known.get(cls);
			boolean hasRule = fileWildcardHandlers.contains(cls)
					|| fileTopicMap.containsKey(cls)
					|| tempDisabledWildcard.contains(cls)
					|| tempDisabledTopics.containsKey(cls);
			if (registeredTopics == null && !hasRule) {
				List<String> suggestions = BlackListUtils.findClosestMatches(cls, known.keySet(), 3);
				String hint = suggestions.isEmpty() ? "" : ". Did you mean: " + String.join(", ", suggestions) + "?";
				throw new IllegalArgumentException("Event handler class not found: " + cls + hint);
			}

			boolean isWildcard = "*".equals(topic);
			if (persist) {
				if (isWildcard) {
					fileWildcardHandlers.remove(cls);
					fileTopicMap.remove(cls);
					tempDisabledWildcard.remove(cls);
					tempDisabledTopics.remove(cls);
					tempEnabledWildcard.remove(cls);
					tempEnabledTopics.remove(cls);
				} else {
					if (fileWildcardHandlers.remove(cls)) {
						// Expand wildcard into remaining registered topics minus the re-enabled topic
						Set<String> remaining = new LinkedHashSet<>();
						if (registeredTopics != null) {
							remaining.addAll(registeredTopics);
						}
						remaining.remove(topic);
						if (!remaining.isEmpty()) {
							fileTopicMap.put(cls, remaining);
						}
					} else {
						removeTopicFromMap(fileTopicMap, cls, topic);
					}
					if (tempDisabledWildcard.remove(cls)) {
						Set<String> remaining = new LinkedHashSet<>();
						if (registeredTopics != null) {
							remaining.addAll(registeredTopics);
						}
						remaining.remove(topic);
						if (!remaining.isEmpty()) {
							tempDisabledTopics.computeIfAbsent(cls, k -> new LinkedHashSet<>()).addAll(remaining);
						}
					} else {
						removeTopicFromMap(tempDisabledTopics, cls, topic);
					}
					removeTopicFromMap(tempEnabledTopics, cls, topic);
				}
				persistClassFileRulesLocked(cls);
			} else {
				if (isWildcard) {
					tempDisabledWildcard.remove(cls);
					tempDisabledTopics.remove(cls);
					tempEnabledTopics.remove(cls);
					if (fileWildcardHandlers.contains(cls) || fileTopicMap.containsKey(cls)) {
						tempEnabledWildcard.add(cls);
					}
				} else {
					if (tempDisabledWildcard.remove(cls)) {
						Set<String> remaining = new LinkedHashSet<>();
						if (registeredTopics != null) {
							remaining.addAll(registeredTopics);
						}
						remaining.remove(topic);
						if (!remaining.isEmpty()) {
							tempDisabledTopics.computeIfAbsent(cls, k -> new LinkedHashSet<>()).addAll(remaining);
						}
					} else {
						removeTopicFromMap(tempDisabledTopics, cls, topic);
					}
					boolean blockedByFile = !tempEnabledWildcard.contains(cls)
							&& (fileWildcardHandlers.contains(cls)
									|| (fileTopicMap.containsKey(cls) && fileTopicMap.get(cls).contains(topic)));
					if (blockedByFile) {
						tempEnabledTopics.computeIfAbsent(cls, k -> new LinkedHashSet<>()).add(topic);
					}
				}
			}

			reconcileRegistrationsLocked(null, null);
			if (log.isLoggable(Level.INFO)) {
				log.info("Enabled event handler " + cls + "[" + topic + "] (persist=" + persist + ")");
			}
			return true;
		}
	}

	@Override
	public boolean removeEventHandlerBlackListEntry(String entry, boolean persist) {
		String trimmed = BlackListUtils.validateSingleLineEntry(entry);
		synchronized (stateLock) {
			// 1. Check malformed raw line
			if (malformedFileLines.remove(trimmed)) {
				if (persist) {
					try {
						BlackListUtils.removeMatchingEntriesFromFile(getBlackListFile(), line -> line.equals(trimmed));
					} catch (IOException e) {
						throw new IllegalStateException("Failed to update " + BLACKLIST_FILE_NAME + ": " + e.getMessage(), e);
					}
				}
				return true;
			}

			// 2. Parse className[topics|*]
			String compact = trimmed.replace(" ", "");
			int start = compact.indexOf('[');
			int end = start > 0 ? compact.indexOf(']', start) : -1;
			if (start <= 0 || end <= start + 1 || end != compact.length() - 1) {
				if (persist) {
					try {
						return BlackListUtils.removeMatchingEntriesFromFile(getBlackListFile(), line -> line.equals(trimmed));
					} catch (IOException e) {
						throw new IllegalStateException("Failed to update " + BLACKLIST_FILE_NAME + ": " + e.getMessage(), e);
					}
				}
				return false;
			}

			String cls = compact.substring(0, start);
			String topicPart = compact.substring(start + 1, end);
			boolean removed = false;
			if ("*".equals(topicPart)) {
				if (persist) {
					removed = fileWildcardHandlers.remove(cls) || removed;
					removed = tempDisabledWildcard.remove(cls) || removed;
					tempEnabledWildcard.remove(cls);
					persistClassFileRulesLocked(cls);
				} else {
					removed = tempDisabledWildcard.remove(cls) || removed;
					if (fileWildcardHandlers.contains(cls)) {
						tempEnabledWildcard.add(cls);
						removed = true;
					}
				}
			} else {
				String[] topics = topicPart.split(",");
				for (String t : topics) {
					if (Util.isEmpty(t)) {
						continue;
					}
					if (persist) {
						removed = removeTopicFromMap(fileTopicMap, cls, t) || removed;
						removed = removeTopicFromMap(tempDisabledTopics, cls, t) || removed;
						removeTopicFromMap(tempEnabledTopics, cls, t);
					} else {
						removed = removeTopicFromMap(tempDisabledTopics, cls, t) || removed;
						if (fileTopicMap.containsKey(cls) && fileTopicMap.get(cls).contains(t)) {
							tempEnabledTopics.computeIfAbsent(cls, k -> new LinkedHashSet<>()).add(t);
							removed = true;
						}
					}
				}
				if (persist && removed) {
					persistClassFileRulesLocked(cls);
				}
			}

			if (removed) {
				reconcileRegistrationsLocked(null, null);
			}
			return removed;
		}
	}

	@Override
	public EventHandlerReloadResult reloadEventHandlerBlackList() {
		Set<String> newlyDisabled = new LinkedHashSet<>();
		Set<String> newlyEnabled = new LinkedHashSet<>();
		synchronized (stateLock) {
			tempDisabledWildcard.clear();
			tempDisabledTopics.clear();
			tempEnabledWildcard.clear();
			tempEnabledTopics.clear();
			retrieveBlacklistHandlersLocked();
			reconcileRegistrationsLocked(newlyDisabled, newlyEnabled);
		}
		List<String> disabledList = new ArrayList<>(newlyDisabled);
		List<String> enabledList = new ArrayList<>(newlyEnabled);
		Collections.sort(disabledList);
		Collections.sort(enabledList);
		List<UnmatchedBlackListEntry> unmatched = getUnmatchedBlackListEntries();
		logUnmatchedWarnings();
		return new EventHandlerReloadResult(disabledList, enabledList, unmatched);
	}

	private static boolean removeTopicFromMap(Map<String, Set<String>> map, String cls, String topic) {
		Set<String> topics = map.get(cls);
		if (topics == null) {
			return false;
		}
		boolean removed = topics.remove(topic);
		if (topics.isEmpty()) {
			map.remove(cls);
		}
		return removed;
	}

	/**
	 * @param topic
	 * @param data
	 * @return new Event instance
	 */
	public static Event newEvent(String topic, Object data) {
		return newEvent(topic, data, false);
	}

	/**
	 * Create new event instance. If copySessionContext is true, a copy of current session context is added as EVENT_CONTEXT property to event data.
	 * @param topic
	 * @param data
	 * @param copySessionContext true to copy current session context (usually for postEvent).
	 * @return new Event instance
	 */
	@SuppressWarnings("unchecked")
	public static Event newEvent(String topic, Object data, boolean copySessionContext) {
		Event event = null;
		if (data instanceof Dictionary<?,?>) {
			Dictionary<String,Object>dict = (Dictionary<String,Object>)data;
			if (dict.get(EVENT_ERROR_MESSAGES) == null)
				dict.put(EVENT_ERROR_MESSAGES, new ArrayList<String>());
			if (copySessionContext)
				dict.put(EVENT_CONTEXT, getCurrentSessionContext());
			event = new Event(topic, dict);
		} else if (data instanceof Map<?, ?>) {
			Map<String, Object> map = (Map<String, Object>)data;
			if (!map.containsKey(EVENT_ERROR_MESSAGES))
				map.put(EVENT_ERROR_MESSAGES, new ArrayList<String>());
			if (copySessionContext)
				map.put(EVENT_CONTEXT, getCurrentSessionContext());
			event = new Event(topic, map);
		} else {
			Map<String, Object> map = new HashMap<String, Object>(3);
			map.put(EventConstants.EVENT_TOPIC, topic);
			if (data != null) {
				map.put(EVENT_DATA, data);
				if (data instanceof PO po)
					map.put(TABLE_NAME_PROPERTY, po.get_TableName());
			}
			map.put(EVENT_ERROR_MESSAGES, new ArrayList<String>());
			if (copySessionContext)
				map.put(EVENT_CONTEXT, getCurrentSessionContext());
			event = new Event(topic, map);
		}
		return event;
	}

	/**
	 * @return copy of current session context
	 */
	private static Properties getCurrentSessionContext() {
		Properties context = new Properties();
		Env.setContext(context, Env.AD_CLIENT_ID, Env.getAD_Client_ID(Env.getCtx()));
		Env.setContext(context, Env.AD_ORG_ID, Env.getAD_Org_ID(Env.getCtx()));
		Env.setContext(context, Env.AD_USER_ID, Env.getAD_User_ID(Env.getCtx()));
		Env.setContext(context, Env.AD_ROLE_ID, Env.getAD_Role_ID(Env.getCtx()));
		Env.setContext(context, Env.M_WAREHOUSE_ID, Env.getContext(Env.getCtx(), Env.M_WAREHOUSE_ID));
		Env.setContext(context, Env.LANGUAGE, Env.getContext(Env.getCtx(), Env.LANGUAGE));
		return context;
	}

	/**
	 *
	 * @param topic
	 * @param properties
	 * @return event object
	 */
	public static Event newEvent(String topic, EventProperty ...properties) {
		Event event = null;
		Map<String, Object> map = new HashMap<String, Object>(3);
		if (properties != null) {
			for(int i = 0; i < properties.length; i++) {
				map.put(properties[i].name, properties[i].value);
			}
			if (!map.containsKey(EventConstants.EVENT_TOPIC))
				map.put(EventConstants.EVENT_TOPIC, topic);
			if (!map.containsKey(EVENT_ERROR_MESSAGES))
				map.put(EVENT_ERROR_MESSAGES, new ArrayList<String>());
		}
		event = new Event(topic, map);
		return event;
	}

	@Override
	public String[] getDisabledEventHandlers() {
		List<String> disabledTopics = new ArrayList<>();
		synchronized (stateLock) {
			Set<String> effectiveWildcards = new LinkedHashSet<>();
			for (String cls : fileWildcardHandlers) {
				if (!tempEnabledWildcard.contains(cls)) {
					effectiveWildcards.add(cls);
				}
			}
			effectiveWildcards.addAll(tempDisabledWildcard);

			// Check if any wildcard handler has specific topics temp-enabled
			Map<String, Set<String>> known = null;
			for (String cls : effectiveWildcards) {
				Set<String> tempEn = tempEnabledTopics.get(cls);
				if (tempEn == null || tempEn.isEmpty()) {
					disabledTopics.add(cls + "[*]");
				} else {
					if (known == null) {
						known = collectKnownHandlerTopicsLocked();
					}
					Set<String> regTopics = known.get(cls);
					if (regTopics != null) {
						List<String> remaining = new ArrayList<>();
						for (String t : regTopics) {
							if (!tempEn.contains(t)) {
								remaining.add(t);
							}
						}
						if (!remaining.isEmpty()) {
							disabledTopics.add(cls + "[" + String.join(",", remaining) + "]");
						}
					} else {
						disabledTopics.add(cls + "[*]");
					}
				}
			}

			Map<String, Set<String>> effectiveTopics = new LinkedHashMap<>();
			for (Map.Entry<String, Set<String>> entry : fileTopicMap.entrySet()) {
				String cls = entry.getKey();
				if (tempEnabledWildcard.contains(cls) || effectiveWildcards.contains(cls)) {
					continue;
				}
				Set<String> topics = new LinkedHashSet<>(entry.getValue());
				Set<String> tempEn = tempEnabledTopics.get(cls);
				if (tempEn != null) {
					topics.removeAll(tempEn);
				}
				if (!topics.isEmpty()) {
					effectiveTopics.put(cls, topics);
				}
			}
			for (Map.Entry<String, Set<String>> entry : tempDisabledTopics.entrySet()) {
				String cls = entry.getKey();
				if (effectiveWildcards.contains(cls)) {
					continue;
				}
				effectiveTopics.computeIfAbsent(cls, k -> new LinkedHashSet<>()).addAll(entry.getValue());
			}

			for (Map.Entry<String, Set<String>> entry : effectiveTopics.entrySet()) {
				if (!entry.getValue().isEmpty()) {
					disabledTopics.add(entry.getKey() + "[" + String.join(",", entry.getValue()) + "]");
				}
			}
		}
		return disabledTopics.toArray(new String[0]);
	}
}

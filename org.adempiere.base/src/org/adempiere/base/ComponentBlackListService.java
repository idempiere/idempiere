/******************************************************************************
 * Copyright (C) 2012 Heng Sin Low                                            *
 * Copyright (C) 2012 Trek Global                                             *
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
package org.adempiere.base;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;

import org.compiere.util.CLogger;
import org.compiere.util.Ini;
import org.compiere.util.Util;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.framework.BundleEvent;
import org.osgi.framework.BundleListener;
import org.osgi.framework.FrameworkEvent;
import org.osgi.framework.FrameworkListener;
import org.osgi.framework.ServiceEvent;
import org.osgi.framework.ServiceListener;
import org.osgi.framework.ServiceReference;
import org.osgi.service.component.ComponentConstants;
import org.osgi.service.component.runtime.ServiceComponentRuntime;
import org.osgi.service.component.runtime.dto.ComponentConfigurationDTO;
import org.osgi.service.component.runtime.dto.ComponentDescriptionDTO;
import org.osgi.util.promise.Promise;
import org.osgi.util.tracker.ServiceTracker;
import org.osgi.util.tracker.ServiceTrackerCustomizer;

/**
 * Service and bundle listener to block the loading of OSGi Declarative Services components.<br/>
 * Configured via {@code {IDEMPIERE_HOME}/components.blacklist} and manageable at runtime
 * through static APIs, the OSGi {@code blacklist} console command, {@code idempiereMonitor},
 * and {@code Plugin Manager}.
 *
 * @author hengsin
 */
public class ComponentBlackListService implements ServiceListener, BundleListener, FrameworkListener {

	private static final CLogger log = CLogger.getCLogger(ComponentBlackListService.class);

	public static final String BLACKLIST_FILE_NAME = "components.blacklist";

	private static final long PROMISE_TIMEOUT_MS = 5000L;

	private static final Set<String> PROTECTED_COMPONENTS = Set.of(
			"org.adempiere.base.event.EventManager",
			"org.adempiere.base.ds.DynamicServiceLocator",
			"org.compiere.db.DB_PostgreSQL",
			"org.compiere.db.DB_Oracle",
			"org.idempiere.felix.webconsole.security.provider",
			"org.idempiere.model.RequiredPluginValidator"
	);

	private static final List<String> DEFAULT_FILE_HEADER = List.of(
			"# To disable a component, add its exact, case-sensitive name on a new line.",
			"#",
			"# Examples:",
			"# MyServiceComponent",
			"# com.example.MyOtherComponent",
			"#",
			"# The system will ignore any lines that start with a '#' and any blank lines.",
			"# Changes take effect on startup or after running blacklist reload."
	);

	/**
	 * Immutable snapshot of an OSGi DS component and its blacklist status.
	 *
	 * @param name                DS component name
	 * @param bundleSymbolicName  owning bundle symbolic name
	 * @param bundleId            owning bundle ID
	 * @param implementationClass implementation class name
	 * @param serviceInterfaces   exported OSGi service interfaces (possibly empty)
	 * @param state               human-readable SCR state
	 * @param enabled             whether the component is currently enabled in SCR
	 * @param blacklisted         whether the component is currently in the active blacklist
	 * @param persisted           whether the blacklist entry is persisted in {@code components.blacklist}
	 * @param protectedComponent  whether the component is protected from runtime disabling
	 */
	public record ComponentInfo(
			String name,
			String bundleSymbolicName,
			long bundleId,
			String implementationClass,
			List<String> serviceInterfaces,
			String state,
			boolean enabled,
			boolean blacklisted,
			boolean persisted,
			boolean protectedComponent
	) {
		public ComponentInfo {
			serviceInterfaces = serviceInterfaces == null ? List.of() : List.copyOf(serviceInterfaces);
		}
	}

	/**
	 * Result of reloading {@code components.blacklist} from disk.
	 *
	 * @param newlyDisabled component names disabled by this reload
	 * @param newlyEnabled  component names re-enabled by this reload
	 * @param unmatched     entries in {@code components.blacklist} that did not match any loaded component
	 */
	public record ReloadResult(
			List<String> newlyDisabled,
			List<String> newlyEnabled,
			List<UnmatchedBlackListEntry> unmatched
	) {
		public ReloadResult {
			newlyDisabled = newlyDisabled == null ? List.of() : List.copyOf(newlyDisabled);
			newlyEnabled = newlyEnabled == null ? List.of() : List.copyOf(newlyEnabled);
			unmatched = unmatched == null ? List.of() : List.copyOf(unmatched);
		}
	}

	private final Object lock = new Object();
	private final ServiceTracker<ServiceComponentRuntime, ServiceComponentRuntime> scrTracker;
	private volatile ServiceComponentRuntime scrService = null;

	/** Entries loaded from {IDEMPIERE_HOME}/components.blacklist */
	private final Set<String> fileBlackListNames = new LinkedHashSet<>();
	/** Runtime temporary disables (persist = false) */
	private final Set<String> tempDisabledNames = new LinkedHashSet<>();
	/** Runtime temporary re-enables of file-blacklisted components (persist = false) */
	private final Set<String> tempEnabledNames = new LinkedHashSet<>();
	/** Deduplicated map of disabled components keyed by bundleId:componentName */
	private final Map<String, ComponentDescriptionDTO> disabledComponents = new LinkedHashMap<>();

	private volatile boolean startupCheckDone = false;

	private static volatile ComponentBlackListService instance = null;

	protected ComponentBlackListService(BundleContext context) {
		synchronized (lock) {
			retrieveBlacklistCandidatesLocked();
		}
		instance = this;
		context.addServiceListener(this);
		context.addBundleListener(this);
		context.addFrameworkListener(this);

		this.scrTracker = new ServiceTracker<>(context, ServiceComponentRuntime.class,
				new ServiceTrackerCustomizer<ServiceComponentRuntime, ServiceComponentRuntime>() {
					@Override
					public ServiceComponentRuntime addingService(ServiceReference<ServiceComponentRuntime> reference) {
						ServiceComponentRuntime service = context.getService(reference);
						scrService = service;
						if (service != null) {
							disableComponents();
						}
						return service;
					}

					@Override
					public void modifiedService(ServiceReference<ServiceComponentRuntime> reference, ServiceComponentRuntime service) {
						scrService = service;
					}

					@Override
					public void removedService(ServiceReference<ServiceComponentRuntime> reference, ServiceComponentRuntime service) {
						if (scrService == service) {
							scrService = null;
						}
						context.ungetService(reference);
					}
				});
		this.scrTracker.open();
	}

	public void stop(BundleContext context) {
		context.removeServiceListener(this);
		context.removeBundleListener(this);
		context.removeFrameworkListener(this);
		scrTracker.close();
		scrService = null;
		synchronized (lock) {
			fileBlackListNames.clear();
			tempDisabledNames.clear();
			tempEnabledNames.clear();
			disabledComponents.clear();
		}
		if (instance == this) {
			instance = null;
		}
	}

	/**
	 * @return {@code {IDEMPIERE_HOME}/components.blacklist} file reference
	 */
	public static File getBlackListFile() {
		return new File(Ini.getAdempiereHome(), BLACKLIST_FILE_NAME);
	}

	/**
	 * @param componentName DS component name
	 * @return true if the component is protected from runtime disabling
	 */
	public static boolean isProtectedComponent(String componentName) {
		return componentName != null && PROTECTED_COMPONENTS.contains(componentName.trim());
	}

	private void retrieveBlacklistCandidatesLocked() {
		fileBlackListNames.clear();
		File file = getBlackListFile();
		if (!file.exists()) {
			return;
		}
		try {
			List<String> lines = BlackListUtils.readLines(file);
			for (String rawLine : lines) {
				String s = rawLine != null ? rawLine.trim() : null;
				if (!Util.isEmpty(s) && !s.startsWith("#")) {
					if (isProtectedComponent(s)) {
						log.warning("Ignoring protected component in " + BLACKLIST_FILE_NAME + ": " + s);
						continue;
					}
					fileBlackListNames.add(s);
				}
			}
		} catch (IOException e) {
			log.log(Level.SEVERE, "Failed to read " + file.getAbsolutePath(), e);
		}
	}

	private Set<String> getEffectiveBlackListLocked() {
		Set<String> effective = new LinkedHashSet<>(fileBlackListNames);
		effective.addAll(tempDisabledNames);
		effective.removeAll(tempEnabledNames);
		return effective;
	}

	private boolean isBlackListedLocked(String componentName) {
		if (Util.isEmpty(componentName)) {
			return false;
		}
		if (tempEnabledNames.contains(componentName)) {
			return false;
		}
		return fileBlackListNames.contains(componentName) || tempDisabledNames.contains(componentName);
	}

	private static String componentKey(ComponentDescriptionDTO comp) {
		long bundleId = comp.bundle != null ? comp.bundle.id : -1L;
		return bundleId + ":" + comp.name;
	}

	private void disableComponents() {
		ServiceComponentRuntime scr = scrService;
		if (scr == null) {
			return;
		}
		Set<String> effective;
		synchronized (lock) {
			effective = getEffectiveBlackListLocked();
		}
		if (effective.isEmpty()) {
			return;
		}
		Collection<ComponentDescriptionDTO> comps = scr.getComponentDescriptionDTOs();
		for (ComponentDescriptionDTO comp : comps) {
			if (effective.contains(comp.name) && !isProtectedComponent(comp.name)) {
				disableComponentAsync(scr, comp);
			}
		}
	}

	private void disableComponentsInBundle(Bundle bundle) {
		ServiceComponentRuntime scr = scrService;
		if (scr == null || bundle == null) {
			return;
		}
		Set<String> effective;
		synchronized (lock) {
			effective = getEffectiveBlackListLocked();
		}
		if (effective.isEmpty()) {
			return;
		}
		Collection<ComponentDescriptionDTO> comps = scr.getComponentDescriptionDTOs(bundle);
		for (ComponentDescriptionDTO comp : comps) {
			if (effective.contains(comp.name) && !isProtectedComponent(comp.name)) {
				disableComponentAsync(scr, comp);
			}
		}
	}

	private void disableComponentByNameAsync(String componentName) {
		ServiceComponentRuntime scr = scrService;
		if (scr == null || isProtectedComponent(componentName)) {
			return;
		}
		Collection<ComponentDescriptionDTO> comps = scr.getComponentDescriptionDTOs();
		for (ComponentDescriptionDTO comp : comps) {
			if (comp.name.equals(componentName)) {
				disableComponentAsync(scr, comp);
			}
		}
	}

	private void disableComponentAsync(ServiceComponentRuntime scr, ComponentDescriptionDTO comp) {
		Promise<Void> disablePromise = scr.disableComponent(comp);
		disablePromise.then(
				resolved -> {
					if (log.isLoggable(Level.INFO)) {
						log.info("Component " + comp.name + " has been successfully disabled.");
					}
					synchronized (lock) {
						if (isBlackListedLocked(comp.name)) {
							disabledComponents.put(componentKey(comp), comp);
						}
					}
					return null;
				},
				failed -> log.log(Level.SEVERE, "Failed to disable component " + comp.name, failed.getFailure())
		);
	}

	private boolean disableComponentSync(ServiceComponentRuntime scr, ComponentDescriptionDTO comp) {
		Promise<Void> promise = scr.disableComponent(comp);
		Throwable failure = awaitPromise(promise, "disable component " + comp.name);
		if (failure != null) {
			log.log(Level.SEVERE, "Failed to disable component " + comp.name, failure);
			return false;
		}
		if (log.isLoggable(Level.INFO)) {
			log.info("Component " + comp.name + " has been successfully disabled.");
		}
		synchronized (lock) {
			disabledComponents.put(componentKey(comp), comp);
		}
		return true;
	}

	private boolean enableComponentSync(ServiceComponentRuntime scr, ComponentDescriptionDTO comp) {
		Promise<Void> promise = scr.enableComponent(comp);
		Throwable failure = awaitPromise(promise, "enable component " + comp.name);
		if (failure != null) {
			log.log(Level.SEVERE, "Failed to enable component " + comp.name, failure);
			return false;
		}
		if (log.isLoggable(Level.INFO)) {
			log.info("Component " + comp.name + " has been successfully enabled.");
		}
		synchronized (lock) {
			disabledComponents.remove(componentKey(comp));
		}
		return true;
	}

	private Throwable awaitPromise(Promise<Void> promise, String actionDescription) {
		CountDownLatch latch = new CountDownLatch(1);
		AtomicReference<Throwable> failureRef = new AtomicReference<>();
		promise.onResolve(() -> {
			try {
				failureRef.set(promise.getFailure());
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				failureRef.set(e);
			} finally {
				latch.countDown();
			}
		});
		try {
			if (!latch.await(PROMISE_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
				log.warning("Timed out waiting to " + actionDescription);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return e;
		}
		return failureRef.get();
	}

	@Override
	public void serviceChanged(ServiceEvent event) {
		if (event.getType() != ServiceEvent.REGISTERED) {
			return;
		}
		ServiceComponentRuntime scr = scrService;
		if (scr == null) {
			return;
		}
		ServiceReference<?> ref = event.getServiceReference();
		Object objectClassProperty = ref.getProperty("objectClass");
		boolean isConfigAdmin = false;
		if (objectClassProperty instanceof String[] objectClasses) {
			for (String cls : objectClasses) {
				if ("org.osgi.service.cm.ConfigurationAdmin".equals(cls)) {
					isConfigAdmin = true;
					break;
				}
			}
		}
		if (isConfigAdmin) {
			// OSGi ConfigurationAdmin service might re-enable disabled service components
			List<ComponentDescriptionDTO> toReDisable;
			synchronized (lock) {
				toReDisable = new ArrayList<>(disabledComponents.values());
			}
			for (ComponentDescriptionDTO comp : toReDisable) {
				disableComponentAsync(scr, comp);
			}
		} else {
			String name = (String) ref.getProperty(ComponentConstants.COMPONENT_NAME);
			if (!Util.isEmpty(name)) {
				boolean shouldDisable;
				synchronized (lock) {
					shouldDisable = isBlackListedLocked(name);
				}
				if (shouldDisable) {
					disableComponentByNameAsync(name);
				}
			}
		}
	}

	@Override
	public void bundleChanged(BundleEvent event) {
		Bundle bundle = event.getBundle();
		if (bundle == null) {
			return;
		}
		int type = event.getType();
		if (type == BundleEvent.STARTED) {
			disableComponentsInBundle(bundle);
		} else if (type == BundleEvent.STOPPED || type == BundleEvent.UNINSTALLED || type == BundleEvent.UPDATED) {
			long bundleId = bundle.getBundleId();
			synchronized (lock) {
				disabledComponents.entrySet().removeIf(entry ->
						entry.getValue().bundle != null && entry.getValue().bundle.id == bundleId);
			}
		}
	}

	@Override
	public void frameworkEvent(FrameworkEvent event) {
		if (event.getType() == FrameworkEvent.STARTED && !startupCheckDone) {
			startupCheckDone = true;
			logUnmatchedWarnings();
		}
	}

	private void logUnmatchedWarnings() {
		List<UnmatchedBlackListEntry> unmatched = getUnmatchedEntriesInternal();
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

	private List<ComponentDescriptionDTO> findLoadedComponents(ServiceComponentRuntime scr, String componentName) {
		List<ComponentDescriptionDTO> matches = new ArrayList<>();
		for (ComponentDescriptionDTO comp : scr.getComponentDescriptionDTOs()) {
			if (comp.name.equals(componentName)) {
				matches.add(comp);
			}
		}
		return matches;
	}

	private Set<String> getAllLoadedComponentNames(ServiceComponentRuntime scr) {
		Set<String> names = new LinkedHashSet<>();
		for (ComponentDescriptionDTO comp : scr.getComponentDescriptionDTOs()) {
			names.add(comp.name);
		}
		return names;
	}

	private List<UnmatchedBlackListEntry> getUnmatchedEntriesInternal() {
		ServiceComponentRuntime scr = scrService;
		if (scr == null) {
			return List.of();
		}
		Set<String> effective;
		synchronized (lock) {
			effective = getEffectiveBlackListLocked();
		}
		if (effective.isEmpty()) {
			return List.of();
		}
		Set<String> loadedNames = getAllLoadedComponentNames(scr);
		List<UnmatchedBlackListEntry> unmatched = new ArrayList<>();
		for (String name : effective) {
			if (!loadedNames.contains(name)) {
				List<String> suggestions = BlackListUtils.findClosestMatches(name, loadedNames, 3);
				unmatched.add(new UnmatchedBlackListEntry(name, "Component not found", suggestions));
			}
		}
		return unmatched;
	}

	private String describeComponentState(ServiceComponentRuntime scr, ComponentDescriptionDTO comp, boolean enabled) {
		if (!enabled) {
			return "DISABLED";
		}
		Collection<ComponentConfigurationDTO> configs = scr.getComponentConfigurationDTOs(comp);
		if (configs == null || configs.isEmpty()) {
			return "ENABLED (IDLE)";
		}
		boolean hasActive = false;
		boolean hasSatisfied = false;
		boolean hasFailed = false;
		boolean hasUnsatisfiedRef = false;
		boolean hasUnsatisfiedCfg = false;
		for (ComponentConfigurationDTO cfg : configs) {
			switch (cfg.state) {
				case ComponentConfigurationDTO.ACTIVE -> hasActive = true;
				case ComponentConfigurationDTO.SATISFIED -> hasSatisfied = true;
				case ComponentConfigurationDTO.FAILED_ACTIVATION -> hasFailed = true;
				case ComponentConfigurationDTO.UNSATISFIED_REFERENCE -> hasUnsatisfiedRef = true;
				case ComponentConfigurationDTO.UNSATISFIED_CONFIGURATION -> hasUnsatisfiedCfg = true;
				default -> {
				}
			}
		}
		if (hasActive) return "ACTIVE";
		if (hasSatisfied) return "SATISFIED";
		if (hasFailed) return "FAILED_ACTIVATION";
		if (hasUnsatisfiedRef) return "UNSATISFIED_REFERENCE";
		if (hasUnsatisfiedCfg) return "UNSATISFIED_CONFIGURATION";
		return "ENABLED";
	}

	private List<ComponentInfo> getComponentsInternal(String filter) {
		ServiceComponentRuntime scr = scrService;
		if (scr == null) {
			return List.of();
		}
		String query = filter != null ? filter.trim().toLowerCase(Locale.ROOT) : "";
		Set<String> effective;
		Set<String> persistedSet;
		synchronized (lock) {
			effective = getEffectiveBlackListLocked();
			persistedSet = new LinkedHashSet<>(fileBlackListNames);
		}

		List<ComponentInfo> result = new ArrayList<>();
		for (ComponentDescriptionDTO comp : scr.getComponentDescriptionDTOs()) {
			String bundleName = comp.bundle != null && comp.bundle.symbolicName != null ? comp.bundle.symbolicName : "";
			long bundleId = comp.bundle != null ? comp.bundle.id : -1L;
			String implClass = comp.implementationClass != null ? comp.implementationClass : "";
			List<String> services = comp.serviceInterfaces != null ? Arrays.asList(comp.serviceInterfaces) : List.of();
			boolean enabled = scr.isComponentEnabled(comp);
			String state = describeComponentState(scr, comp, enabled);
			boolean blacklisted = effective.contains(comp.name);
			boolean persisted = blacklisted && persistedSet.contains(comp.name);
			boolean isProtected = isProtectedComponent(comp.name);

			if (!query.isEmpty()) {
				boolean matches = comp.name.toLowerCase(Locale.ROOT).contains(query)
						|| bundleName.toLowerCase(Locale.ROOT).contains(query)
						|| implClass.toLowerCase(Locale.ROOT).contains(query)
						|| state.toLowerCase(Locale.ROOT).contains(query)
						|| services.stream().anyMatch(s -> s.toLowerCase(Locale.ROOT).contains(query));
				if (!matches) {
					continue;
				}
			}

			result.add(new ComponentInfo(comp.name, bundleName, bundleId, implClass, services,
					state, enabled, blacklisted, persisted, isProtected));
		}
		result.sort(Comparator.comparing(ComponentInfo::name, String.CASE_INSENSITIVE_ORDER)
				.thenComparingLong(ComponentInfo::bundleId));
		return result;
	}

	private boolean disableComponentInternal(String componentName, boolean persist) {
		String name = BlackListUtils.validateSingleLineEntry(componentName);
		if (isProtectedComponent(name)) {
			throw new IllegalArgumentException("Component is protected and cannot be disabled: " + name);
		}
		ServiceComponentRuntime scr = scrService;
		if (scr == null) {
			throw new IllegalStateException("ServiceComponentRuntime is not available");
		}
		List<ComponentDescriptionDTO> matches = findLoadedComponents(scr, name);
		if (matches.isEmpty()) {
			List<String> suggestions = BlackListUtils.findClosestMatches(name, getAllLoadedComponentNames(scr), 3);
			String hint = suggestions.isEmpty() ? "" : ". Did you mean: " + String.join(", ", suggestions) + "?";
			throw new IllegalArgumentException("Component not found: " + name + hint);
		}

		synchronized (lock) {
			if (persist) {
				try {
					BlackListUtils.addEntryToFile(getBlackListFile(), name, DEFAULT_FILE_HEADER);
				} catch (IOException e) {
					throw new IllegalStateException("Failed to update " + BLACKLIST_FILE_NAME + ": " + e.getMessage(), e);
				}
				fileBlackListNames.add(name);
				tempDisabledNames.remove(name);
				tempEnabledNames.remove(name);
			} else {
				tempEnabledNames.remove(name);
				if (!fileBlackListNames.contains(name)) {
					tempDisabledNames.add(name);
				}
			}
		}

		boolean allOk = true;
		for (ComponentDescriptionDTO comp : matches) {
			if (!disableComponentSync(scr, comp)) {
				allOk = false;
			}
		}
		return allOk;
	}

	private boolean enableComponentInternal(String componentName, boolean persist) {
		String name = BlackListUtils.validateSingleLineEntry(componentName);
		ServiceComponentRuntime scr = scrService;
		if (scr == null) {
			throw new IllegalStateException("ServiceComponentRuntime is not available");
		}
		List<ComponentDescriptionDTO> matches = findLoadedComponents(scr, name);
		boolean wasConfigured;
		synchronized (lock) {
			wasConfigured = fileBlackListNames.contains(name) || tempDisabledNames.contains(name);
		}
		if (matches.isEmpty() && !wasConfigured) {
			List<String> suggestions = BlackListUtils.findClosestMatches(name, getAllLoadedComponentNames(scr), 3);
			String hint = suggestions.isEmpty() ? "" : ". Did you mean: " + String.join(", ", suggestions) + "?";
			throw new IllegalArgumentException("Component not found: " + name + hint);
		}

		synchronized (lock) {
			if (persist) {
				try {
					BlackListUtils.removeMatchingEntriesFromFile(getBlackListFile(), line -> line.equals(name));
				} catch (IOException e) {
					throw new IllegalStateException("Failed to update " + BLACKLIST_FILE_NAME + ": " + e.getMessage(), e);
				}
				fileBlackListNames.remove(name);
				tempDisabledNames.remove(name);
				tempEnabledNames.remove(name);
			} else {
				tempDisabledNames.remove(name);
				if (fileBlackListNames.contains(name)) {
					tempEnabledNames.add(name);
				}
			}
		}

		boolean allOk = true;
		for (ComponentDescriptionDTO comp : matches) {
			if (!enableComponentSync(scr, comp)) {
				allOk = false;
			}
		}
		return allOk;
	}

	private boolean removeBlackListEntryInternal(String componentName, boolean persist) {
		String name = BlackListUtils.validateSingleLineEntry(componentName);
		boolean removed = false;
		synchronized (lock) {
			if (persist) {
				try {
					removed = BlackListUtils.removeMatchingEntriesFromFile(getBlackListFile(), line -> line.equals(name));
				} catch (IOException e) {
					throw new IllegalStateException("Failed to update " + BLACKLIST_FILE_NAME + ": " + e.getMessage(), e);
				}
				removed = fileBlackListNames.remove(name) || removed;
				removed = tempDisabledNames.remove(name) || removed;
				tempEnabledNames.remove(name);
			} else {
				removed = tempDisabledNames.remove(name);
				if (fileBlackListNames.contains(name)) {
					tempEnabledNames.add(name);
					removed = true;
				}
			}
		}
		ServiceComponentRuntime scr = scrService;
		if (scr != null) {
			for (ComponentDescriptionDTO comp : findLoadedComponents(scr, name)) {
				if (!scr.isComponentEnabled(comp)) {
					enableComponentSync(scr, comp);
				}
			}
		}
		return removed;
	}

	private ReloadResult reloadInternal() {
		ServiceComponentRuntime scr = scrService;
		Set<String> previousEffective;
		Set<String> newEffective;
		List<ComponentDescriptionDTO> previouslyDisabled;
		synchronized (lock) {
			previousEffective = getEffectiveBlackListLocked();
			previouslyDisabled = new ArrayList<>(disabledComponents.values());
			tempDisabledNames.clear();
			tempEnabledNames.clear();
			retrieveBlacklistCandidatesLocked();
			newEffective = getEffectiveBlackListLocked();
		}

		List<String> newlyDisabled = new ArrayList<>();
		List<String> newlyEnabled = new ArrayList<>();

		if (scr != null) {
			// Re-enable components that were previously disabled by the blacklist and removed from file
			Set<String> toEnableNames = new LinkedHashSet<>(previousEffective);
			toEnableNames.removeAll(newEffective);
			for (String name : toEnableNames) {
				List<ComponentDescriptionDTO> matches = findLoadedComponents(scr, name);
				boolean enabledAny = false;
				for (ComponentDescriptionDTO comp : matches) {
					if (enableComponentSync(scr, comp)) {
						enabledAny = true;
					}
				}
				if (enabledAny) {
					newlyEnabled.add(name);
				}
			}
			// Clean up any stale entries in disabledComponents no longer in newEffective
			for (ComponentDescriptionDTO prevComp : previouslyDisabled) {
				if (!newEffective.contains(prevComp.name)) {
					synchronized (lock) {
						disabledComponents.remove(componentKey(prevComp));
					}
				}
			}

			// Disable components currently in file (including newly added or previously temp-enabled)
			for (String name : newEffective) {
				if (isProtectedComponent(name)) {
					continue;
				}
				List<ComponentDescriptionDTO> matches = findLoadedComponents(scr, name);
				boolean disabledAny = false;
				for (ComponentDescriptionDTO comp : matches) {
					boolean wasAlreadyDisabled = !scr.isComponentEnabled(comp);
					if (disableComponentSync(scr, comp) && !wasAlreadyDisabled) {
						disabledAny = true;
					}
				}
				if (disabledAny) {
					newlyDisabled.add(name);
				}
			}
		}

		Collections.sort(newlyDisabled);
		Collections.sort(newlyEnabled);
		List<UnmatchedBlackListEntry> unmatched = getUnmatchedEntriesInternal();
		logUnmatchedWarnings();
		return new ReloadResult(newlyDisabled, newlyEnabled, unmatched);
	}

	/**
	 * Get the component names that have been disabled.
	 *
	 * @return sorted array of unique component names that have been disabled
	 */
	public static String[] getBlackListComponentNames() {
		ComponentBlackListService singleton = ComponentBlackListService.instance;
		if (singleton == null) {
			return new String[0];
		}
		Set<String> names = new LinkedHashSet<>();
		synchronized (singleton.lock) {
			for (ComponentDescriptionDTO comp : singleton.disabledComponents.values()) {
				names.add(comp.name);
			}
		}
		List<String> sorted = new ArrayList<>(names);
		Collections.sort(sorted);
		return sorted.toArray(new String[0]);
	}

	/**
	 * Get all currently configured effective blacklist component names (including unmatched/pending entries).
	 *
	 * @return immutable list of configured component names
	 */
	public static List<String> getConfiguredBlackListNames() {
		ComponentBlackListService singleton = ComponentBlackListService.instance;
		if (singleton == null) {
			return List.of();
		}
		synchronized (singleton.lock) {
			return List.copyOf(singleton.getEffectiveBlackListLocked());
		}
	}

	/**
	 * List all loaded OSGi DS components and their blacklist status.
	 *
	 * @return sorted list of component snapshots
	 */
	public static List<ComponentInfo> getComponents() {
		return getComponents(null);
	}

	/**
	 * List loaded OSGi DS components matching an optional case-insensitive substring filter
	 * (matches component name, bundle symbolic name, implementation class, state, or service interfaces).
	 *
	 * @param filter optional substring filter (null or blank returns all)
	 * @return sorted list of matching component snapshots
	 */
	public static List<ComponentInfo> getComponents(String filter) {
		ComponentBlackListService singleton = ComponentBlackListService.instance;
		if (singleton == null) {
			return List.of();
		}
		return singleton.getComponentsInternal(filter);
	}

	/**
	 * Return blacklist entries that do not match any currently loaded DS component,
	 * along with closest-match suggestions.
	 *
	 * @return list of unmatched entries
	 */
	public static List<UnmatchedBlackListEntry> getUnmatchedEntries() {
		ComponentBlackListService singleton = ComponentBlackListService.instance;
		if (singleton == null) {
			return List.of();
		}
		return singleton.getUnmatchedEntriesInternal();
	}

	/**
	 * Disable a loaded OSGi DS component at runtime.
	 *
	 * @param componentName exact DS component name (must currently be loaded and not protected)
	 * @param persist       true to persist into {@code components.blacklist}, false for in-memory only
	 * @return true if disabling succeeded
	 */
	public static boolean disableComponent(String componentName, boolean persist) {
		ComponentBlackListService singleton = ComponentBlackListService.instance;
		if (singleton == null) {
			throw new IllegalStateException("ComponentBlackListService is not active");
		}
		return singleton.disableComponentInternal(componentName, persist);
	}

	/**
	 * Enable a previously blacklisted OSGi DS component at runtime (or remove an unmatched entry).
	 *
	 * @param componentName exact DS component name
	 * @param persist       true to remove from {@code components.blacklist}, false for temporary re-enable only
	 * @return true if enabling succeeded
	 */
	public static boolean enableComponent(String componentName, boolean persist) {
		ComponentBlackListService singleton = ComponentBlackListService.instance;
		if (singleton == null) {
			throw new IllegalStateException("ComponentBlackListService is not active");
		}
		return singleton.enableComponentInternal(componentName, persist);
	}

	/**
	 * Remove an entry from the component blacklist (useful for cleaning up unmatched/stale entries).
	 *
	 * @param componentName entry to remove
	 * @param persist       true to remove from {@code components.blacklist}
	 * @return true if an entry was removed
	 */
	public static boolean removeBlackListEntry(String componentName, boolean persist) {
		ComponentBlackListService singleton = ComponentBlackListService.instance;
		if (singleton == null) {
			throw new IllegalStateException("ComponentBlackListService is not active");
		}
		return singleton.removeBlackListEntryInternal(componentName, persist);
	}

	/**
	 * Reload {@code {IDEMPIERE_HOME}/components.blacklist} from disk, clearing temporary
	 * overrides and reconciling SCR component states immediately.
	 *
	 * @return reload summary with newly disabled, newly enabled, and unmatched entries
	 */
	public static ReloadResult reload() {
		ComponentBlackListService singleton = ComponentBlackListService.instance;
		if (singleton == null) {
			throw new IllegalStateException("ComponentBlackListService is not active");
		}
		return singleton.reloadInternal();
	}
}

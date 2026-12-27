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

import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

import org.adempiere.util.ServerContext;
import org.adempiere.webui.factory.IMappedFormFactory;
import org.compiere.Adempiere;
import org.compiere.model.ServerStateChangeEvent;
import org.compiere.model.ServerStateChangeListener;
import org.compiere.model.SystemProperties;
import org.compiere.util.CLogger;
import org.compiere.util.Env;
import org.compiere.util.Util;
import org.eclipse.osgi.framework.console.CommandProvider;
import org.idempiere.process.IMappedProcessFactory;
import org.osgi.framework.BundleActivator;
import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceRegistration;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.osgi.service.component.annotations.ReferenceCardinality;

@Component(immediate = true)
public class ExtensionManagerActivator implements BundleActivator {

	public static BundleContext context;
	private static final AtomicBoolean startupInstallScheduled = new AtomicBoolean(false);
	private volatile ServerStateChangeListener serverStateListener;
	private volatile ServiceRegistration<CommandProvider> consoleRegistration;
	
	@Reference(service = IMappedFormFactory.class, cardinality = ReferenceCardinality.MANDATORY)
	private IMappedFormFactory mappedFormFactory;
	
	@Reference(service = IMappedProcessFactory.class, cardinality = ReferenceCardinality.MANDATORY)
	private IMappedProcessFactory mappedProcessFactory;
	
	public ExtensionManagerActivator() {
	}

	@Override
	public void start(BundleContext context) throws Exception {
		ExtensionManagerActivator.context = context;
		consoleRegistration = context.registerService(CommandProvider.class, new ExtensionConsoleProvider(), null);
		scheduleStartupExtensionInstall();
	}

	@Activate
	public void activate(BundleContext context) {
		mappedFormFactory.scan(context, "org.idempiere.extension.manager.form");
		mappedProcessFactory.scan(context, "org.idempiere.extension.manager.process");
	}

	@Override
	public void stop(BundleContext context) throws Exception {
		ServerStateChangeListener listener = serverStateListener;
		if (listener != null) {
			Adempiere.removeServerStateChangeListener(listener);
			serverStateListener = null;
			startupInstallScheduled.set(false);
		}
		ServiceRegistration<CommandProvider> reg = consoleRegistration;
		if (reg != null) {
			try {
				reg.unregister();
			} catch (IllegalStateException e) {
				// Ignore if bundle context is already stopped
			}
			consoleRegistration = null;
		}
		ExtensionManagerActivator.context = null;
	}

	private void scheduleStartupExtensionInstall() {
		if (Util.isEmpty(SystemProperties.getIDempiereInstallExtensions(), true)) {
			return;
		}
		if (!startupInstallScheduled.compareAndSet(false, true)) {
			return;
		}
		final boolean failFast = SystemProperties.isIDempiereInstallExtensionsFailFast();
		if (Adempiere.isStarted()) {
			if (failFast) {
				runStartupInstall(true);
			} else {
				Adempiere.getThreadPoolExecutor().execute(() -> runStartupInstall(false));
			}
		} else {
			ServerStateChangeListener listener = new ServerStateChangeListener() {
				@Override
				public void stateChange(ServerStateChangeEvent event) {
					if (event.getEventType() == ServerStateChangeEvent.SERVER_START) {
						Adempiere.removeServerStateChangeListener(this);
						serverStateListener = null;
						if (failFast) {
							runStartupInstall(true);
						} else {
							Adempiere.getThreadPoolExecutor().execute(() -> runStartupInstall(false));
						}
					}
				}
			};
			serverStateListener = listener;
			Adempiere.addServerStateChangeListener(listener);
		}
	}

	private void runStartupInstall(boolean failFast) {
		ClassLoader cl = Thread.currentThread().getContextClassLoader();
		Properties prevCtx = ServerContext.getCurrentInstance();
		boolean hadPrevCtx = prevCtx != null && !prevCtx.isEmpty();
		try {
			Thread.currentThread().setContextClassLoader(ExtensionManagerActivator.class.getClassLoader());
			Properties serverContext = new Properties();
			serverContext.setProperty(Env.AD_CLIENT_ID, "0");
			ServerContext.setCurrentInstance(serverContext);
			new ExtensionStartupInstaller().installConfiguredExtensions();
		} catch (Exception e) {
			CLogger.getCLogger(ExtensionManagerActivator.class).log(Level.SEVERE,
					"Unexpected error during startup extension installation", e);
			if (failFast) {
				throw (e instanceof RuntimeException re) ? re : new RuntimeException(e);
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

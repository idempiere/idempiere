/******************************************************************************
 * This file is part of Adempiere ERP Bazaar                                  *
 * http://www.adempiere.org                                                   *
 *                                                                            *
 * Copyright (C) Jorg Viola			                                          *
 * Copyright (C) Contributors												  *
 *                                                                            *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 *                                                                            *
 * Contributors:                                                              *
 * - Heng Sin Low                                                             *
 *****************************************************************************/
package org.adempiere.base;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

import javax.crypto.SecretKey;
import javax.script.Compilable;
import javax.script.CompiledScript;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineFactory;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;

import org.adempiere.base.annotation.JsonSchema;
import org.adempiere.base.event.IEventManager;
import org.adempiere.base.markdown.IMarkdownRenderer;
import org.adempiere.base.search.ISearchProvider;
import org.adempiere.base.upload.IUploadService;
import org.adempiere.exceptions.AdempiereException;
import org.adempiere.model.IAddressValidation;
import org.adempiere.model.IShipmentProcessor;
import org.adempiere.model.ITaxProvider;
import org.adempiere.model.MShipperFacade;
import org.adempiere.util.DefaultReservationTracerFactory;
import org.adempiere.util.IReservationTracerFactory;
import org.compiere.Adempiere;
import org.compiere.impexp.BankStatementLoaderInterface;
import org.compiere.impexp.BankStatementMatcherInterface;
import org.compiere.model.Callout;
import org.compiere.model.I_AD_PrintHeaderFooter;
import org.compiere.model.MAddressValidation;
import org.compiere.model.MAuthorizationAccount;
import org.compiere.model.MAuthorizationCredential;
import org.compiere.model.MAuthorizationProvider;
import org.compiere.model.MBankAccountProcessor;
import org.compiere.model.MPaymentProcessor;
import org.compiere.model.MRule;
import org.compiere.model.MSysConfig;
import org.compiere.model.MTable;
import org.compiere.model.MTaxProvider;
import org.compiere.model.ModelValidator;
import org.compiere.model.PO;
import org.compiere.model.PaymentInterface;
import org.compiere.model.PaymentProcessor;
import org.compiere.model.ServerStateChangeEvent;
import org.compiere.model.ServerStateChangeListener;
import org.compiere.model.StandardTaxProvider;
import org.compiere.model.SystemIDs;
import org.compiere.process.ProcessCall;
import org.compiere.process.ProcessInfo;
import org.compiere.print.ReportEngine;
import org.compiere.tools.FileUtil;
import org.compiere.util.CCache;
import org.compiere.util.CLogger;
import org.compiere.util.DB;
import org.compiere.util.DefaultKeyStore;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.PaymentExport;
import org.compiere.util.ReplenishInterface;
import org.compiere.util.Util;
import org.idempiere.distributed.ICacheService;
import org.idempiere.distributed.IClusterService;
import org.idempiere.distributed.IMessageService;
import org.idempiere.fa.service.api.DepreciationFactoryLookupDTO;
import org.idempiere.fa.service.api.IDepreciationMethod;
import org.idempiere.fa.service.api.IDepreciationMethodFactory;
import org.idempiere.model.IMappedModelFactory;
import org.idempiere.print.IPrintHeaderFooter;
import org.idempiere.print.IReportContentProcessor;
import org.idempiere.print.IReportContentRenderer;
import org.idempiere.print.IReportContentRendererFactory;
import org.idempiere.print.ReportContentRequest;
import org.idempiere.print.ReportContentType;
import org.idempiere.print.renderer.IReportRenderer;
import org.idempiere.print.renderer.IReportRendererConfiguration;
import org.idempiere.process.IMappedProcessFactory;
import org.osgi.framework.ServiceReference;

/**
 * This is a facade class for the Service Locator.
 * It provides simple access to all core services.
 *
 * @author viola
 * @author hengsin
 */
public class Core {

	public static final String SCRIPT_ENGINE_FACTORY_CACHE_TABLE_NAME = "_ScriptEngineFactory_Cache";

	public static final String IPROCESS_FACTORY_CACHE_TABLE_NAME = "_IProcessFactory_Cache";

	public static final String IRESOURCE_FINDER_CACHE_TABLE_NAME = "_IResourceFinder_Cache";

	public static final String IDEPRECIATION_METHOD_FACTORY_CACHE_TABLE_NAME = "_IDepreciationMethodFactory_Cache";

	public static final String IPAYMENT_EXPORTER_FACTORY_CACHE_TABLE_NAME = "_IPaymentExporterFactory_Cache";

	public static final String IREPLENISH_FACTORY_CACHE_TABLE_NAME = "_IReplenishFactory_Cache";

	public static final String ITAX_PROVIDER_FACTORY_CACHE_TABLE_NAME = "_ITaxProviderFactory_Cache";

	public static final String IADDRESS_VALIDATION_FACTORY_CACHE_TABLE_NAME = "_IAddressValidationFactory_Cache";

	public static final String IBANK_STATEMENT_MATCHER_FACTORY_CACHE_TABLE_NAME = "_IBankStatementMatcherFactory_Cache";

	public static final String IBANK_STATEMENT_LOADER_FACTORY_CACHE_TABLE_NAME = "_IBankStatementLoaderFactory_Cache";

	public static final String IMODEL_VALIDATOR_FACTORY_CACHE_TABLE_NAME = "_IModelValidatorFactory_Cache";

	public static final String ISHIPMENT_PROCESSOR_FACTORY_CACHE_TABLE_NAME = "_IShipmentProcessorFactory_Cache";

	public static final String IPAYMENT_PROCESSOR_FACTORY_CACHE_TABLE_NAME = "_IPaymentProcessorFactory_Cache";
	
	public static final String IPRINT_HEADER_FOOTER_CACHE_TABLE_NAME = "_IIPrintHeaderFooterCache";

	private final static CLogger s_log = CLogger.getCLogger(Core.class);

	private static final CCache<String, IServiceReferenceHolder<IResourceFinder>> s_resourceFinderCache = new CCache<>(IRESOURCE_FINDER_CACHE_TABLE_NAME, "IResourceFinder", 100, false);
	
	/**
	 * @return list of active resource finder
	 */
	public static IResourceFinder getResourceFinder() {
		return new IResourceFinder() {

			public URL getResource(String name) {
				IServiceReferenceHolder<IResourceFinder> cache = s_resourceFinderCache.get(name);
				if (cache != null) {
					IResourceFinder service = cache.getService();
					if (service != null) {
						URL url = service.getResource(name);
						if (url!=null)
							return url;
					}
					s_resourceFinderCache.remove(name);
				}
				List<IServiceReferenceHolder<IResourceFinder>> f = Service.locator().list(IResourceFinder.class).getServiceReferences();
				for (IServiceReferenceHolder<IResourceFinder> finder : f) {
					IResourceFinder service = finder.getService();
					if (service != null) {
						URL url = service.getResource(name);
						if (url!=null) {
							s_resourceFinderCache.put(name, finder);
							return url;
						}
					}
				}
				return null;
			}
		};
	}
	
	/**
	 *
	 * @param tableName
	 * @param columnName
	 * @return list of callout register for tableName.columnName
	 */
	public static List<IColumnCallout> findCallout(String tableName, String columnName) {
		return ColumnCalloutManager.findCallout(tableName, columnName);
	}

	/**
	 *
	 * @param className
	 * @param methodName 
	 * @return callout for className
	 */
	public static Callout getCallout(String className, String methodName) {
		return ColumnCalloutManager.getCallout(className, methodName);
	}

	private static final CCache<String, IServiceReferenceHolder<IProcessFactory>> s_processFactoryCache = new CCache<>(IPROCESS_FACTORY_CACHE_TABLE_NAME, "IProcessFactory", 100, false);
	
	/**
	 *
	 * @param processId Java class name or equinox extension id
	 * @return ProcessCall instance or null if processId not found
	 */
	public static ProcessCall getProcess(String processId) {
		IServiceReferenceHolder<IProcessFactory> cache = s_processFactoryCache.get(processId);
		if (cache != null) {
			IProcessFactory service = cache.getService();
			if (service != null) {
				ProcessCall process = service.newProcessInstance(processId);
				if (process != null)
					return process;
			}
			s_processFactoryCache.remove(processId);
		}
		
		List<IServiceReferenceHolder<IProcessFactory>> factories = getProcessFactories();
		if (factories != null && !factories.isEmpty()) {
			for(IServiceReferenceHolder<IProcessFactory> factory : factories) {
				IProcessFactory service = factory.getService();
				if (service != null) {
					ProcessCall process = service.newProcessInstance(processId);
					if (process != null) {
						s_processFactoryCache.put(processId, factory);
						return process;
					}
				}
			}
		}
		return null; 		
	}

	/**
	 * This method load the process factories waiting until the DefaultProcessFactory on base is loaded (IDEMPIERE-3829)
	 * @return List of factories implementing IProcessFactory
	 */
	private static List<IServiceReferenceHolder<IProcessFactory>> getProcessFactories() {
		List<IServiceReferenceHolder<IProcessFactory>> factories = null;
		int maxIterations = 5;
		int waitMillis = 1000;
		int iterations = 0;
		boolean foundDefault = false;
		while (true) {
			factories = Service.locator().list(IProcessFactory.class).getServiceReferences();
			if (factories != null && !factories.isEmpty()) {
				for(IServiceReferenceHolder<IProcessFactory> factory : factories) {
					// wait until DefaultProcessFactory is loaded
					IProcessFactory service = factory.getService();
					if (service instanceof DefaultProcessFactory) {
						foundDefault = true;
						break;
					}
				}
			}
			iterations++;
			if (foundDefault || iterations >= maxIterations) {
				break;
			}
			try {
				Thread.sleep(waitMillis);
			} catch (InterruptedException e) {
			}
		}
		return factories;
	}

	private static final CCache<String, IServiceReferenceHolder<IModelValidatorFactory>> s_modelValidatorFactoryCache = new CCache<>(IMODEL_VALIDATOR_FACTORY_CACHE_TABLE_NAME, "IModelValidatorFactory", 100, false);
	
	/**
	 *
	 * @param validatorId Java class name or equinox extension Id
	 * @return ModelValidator instance of null if validatorId not found
	 */
	public static ModelValidator getModelValidator(String validatorId) {
		IServiceReferenceHolder<IModelValidatorFactory> cache = s_modelValidatorFactoryCache.get(validatorId);
		if (cache != null) {
			IModelValidatorFactory service = cache.getService();
			if (service != null) {
				ModelValidator validator = service.newModelValidatorInstance(validatorId);
				if (validator != null)
					return validator;
			}
			s_modelValidatorFactoryCache.remove(validatorId);
		}
		List<IServiceReferenceHolder<IModelValidatorFactory>> factoryList = Service.locator().list(IModelValidatorFactory.class).getServiceReferences();
		if (factoryList != null) {
			for(IServiceReferenceHolder<IModelValidatorFactory> factory : factoryList) {
				IModelValidatorFactory service = factory.getService();
				if (service != null) {
					ModelValidator validator = service.newModelValidatorInstance(validatorId);
					if (validator != null) {
						s_modelValidatorFactoryCache.put(validatorId, factory);
						return validator;
					}
				}
			}
		}
		
		return null;
	}

	/**
	 * Get the password reset service for the current tenant. Delegates to
	 * {@link PasswordResetServiceFactory}, which honors the {@code PASSWORD_RESET_SERVICE_CLASS}
	 * config and falls back to the default provider.
	 * @return {@link IPasswordResetService}, or null if none is registered
	 */
	public static IPasswordResetService getPasswordResetService()
	{
		return PasswordResetServiceFactory.getService(Env.getAD_Client_ID(Env.getCtx()));
	}

	private static IServiceReferenceHolder<IKeyStore> s_keystoreServiceReference = null;
	private static volatile boolean s_legacyKeyWarningLogged = false;
	
	/**
	 * 
	 * @return {@link IKeyStore}
	 */
	public static IKeyStore getKeyStore(){
		IKeyStore keystoreService = null;
		if (s_keystoreServiceReference != null) {
			keystoreService = s_keystoreServiceReference.getService();
			if (keystoreService != null)
				return keystoreService;
		}
		
		IServicesHolder<IKeyStore> list = Service.locator().list(IKeyStore.class);
		List<IServiceReferenceHolder<IKeyStore>> references = list.getServiceReferences();
		for (IServiceReferenceHolder<IKeyStore> refHolder : references) {
			ServiceReference<IKeyStore> ref = refHolder.getServiceReference();
			IKeyStore service = ref != null ? BaseActivator.getBundleContext().getService(ref) : null;
			if (service != null) {
				//test key store service is working
				SecretKey key = service.getKey(0);
				if (key != null) {
					if (!s_legacyKeyWarningLogged) {
						final boolean legacyKeyDetected = key.getAlgorithm().equals(DefaultKeyStore.LEGACY_ALGORITHM);
						if (legacyKeyDetected)
							s_log.warning("Encryption with legacy key algorithm DES detected - it is recommended to migrate to a stronger algorithm");
						if (DB.isConnected()) {
							updateLegacyKeyWarningSysConfig(legacyKeyDetected);
						} else {
							Adempiere.addServerStateChangeListener(new ServerStateChangeListener() {
								@Override
								public void stateChange(ServerStateChangeEvent event) {
									if (event.getEventType() == ServerStateChangeEvent.SERVER_START) 
										updateLegacyKeyWarningSysConfig(legacyKeyDetected);
								}
							});
						}
					}
					s_legacyKeyWarningLogged = true;
					keystoreService = service;
					s_keystoreServiceReference = refHolder;
					break;
				} else {
					String componentName = (String)ref.getProperty(org.osgi.service.component.ComponentConstants.COMPONENT_NAME);
					throw new AdempiereException("Key store service [class=" + service.getClass().getName()
							+ ", component=" + componentName 
							+ ", bundle=" + ref.getBundle().getSymbolicName() 
							+ "] is not configured properly");
				}
			}
		}
		return keystoreService;
	}
	
	/**
	 * Update SECURITY_DASHBOARD_LEGACY_KEY_WARNING SysConfig.
	 * This method will be called asynchronously to avoid issues when DB is not yet connected.
	 */
	private static void updateLegacyKeyWarningSysConfig(boolean legacyKeyDetected) {
		// Run in a separate thread to avoid blocking and to retry until DB is connected
		String warn = MSysConfig.getValue(MSysConfig.SECURITY_DASHBOARD_LEGACY_KEY_WARNING, "Y");
		if ("D".equals(warn))
			return; // warning disabled by sysadmin, do not override
		if ("Y".equals(warn) && legacyKeyDetected)
			return; // warning already enabled and legacy key still detected, no update needed
		if ("N".equals(warn) && !legacyKeyDetected)
			return; // warning already negated and no legacy key detected, no update needed

		MSysConfig conf = new MSysConfig(Env.getCtx(), SystemIDs.SYSCONFIG_SECURITY_DASHBOARD_LEGACY_KEY_WARNING, null);
		conf.setValue(legacyKeyDetected ? "Y" : "N");
		conf.saveEx();

		if (s_log.isLoggable(Level.INFO))
			s_log.info("Updated SECURITY_DASHBOARD_LEGACY_KEY_WARNING SysConfig");
	}

	private static final CCache<String, IServiceReferenceHolder<IPaymentProcessorFactory>> s_paymentProcessorFactoryCache = new CCache<>(IPAYMENT_PROCESSOR_FACTORY_CACHE_TABLE_NAME, "IPaymentProcessorFactory", 100, false);
	
	/**
	 *  Get payment processor instance
	 * 	@param mbap payment processor model
	 * 	@param mp payment model
	 *  @return initialized PaymentProcessor or null
	 */
	public static PaymentProcessor getPaymentProcessor(MBankAccountProcessor mbap, PaymentInterface mp) {
		if (s_log.isLoggable(Level.FINE)) s_log.fine("create for " + mbap);
		
		MPaymentProcessor mpp = new MPaymentProcessor(mbap.getCtx(), mbap.getC_PaymentProcessor_ID(), mbap.get_TrxName());
		String className = mpp.getPayProcessorClass();
		if (className == null || className.length() == 0) {
			s_log.log(Level.SEVERE, "No PaymentProcessor class name in " + mbap);
			return null;
		}
		//
		PaymentProcessor myProcessor = null;
		IServiceReferenceHolder<IPaymentProcessorFactory> cache = s_paymentProcessorFactoryCache.get(className);
		if (cache != null) {
			IPaymentProcessorFactory service = cache.getService();
			if (service != null) {
				PaymentProcessor processor = service.newPaymentProcessorInstance(className);
				if (processor != null) 
					myProcessor = processor;
			}
			if (myProcessor == null)
				s_paymentProcessorFactoryCache.remove(className);
		}
		
		if (myProcessor == null) {
			List<IServiceReferenceHolder<IPaymentProcessorFactory>> factoryList = Service.locator().list(IPaymentProcessorFactory.class).getServiceReferences();
			if (factoryList != null) {
				for(IServiceReferenceHolder<IPaymentProcessorFactory> factory : factoryList) {
					IPaymentProcessorFactory service = factory.getService();
					if (service != null) {
						PaymentProcessor processor = service.newPaymentProcessorInstance(className);
						if (processor != null) {
							myProcessor = processor;
							s_paymentProcessorFactoryCache.put(className, factory);
							break;
						}
					}
				}
			}
		}
		
		if (myProcessor == null) {
			s_log.log(Level.SEVERE, "Not found in service/extension registry and classpath");
			return null;
		}

		//  Initialize
		myProcessor.initialize(mbap, mp);
		//
		return myProcessor;
	}
	
	private static final CCache<String, IServiceReferenceHolder<IBankStatementLoaderFactory>> s_bankStatementLoaderFactoryCache = new CCache<>(IBANK_STATEMENT_LOADER_FACTORY_CACHE_TABLE_NAME, "IBankStatementLoaderFactory", 100, false);
	
	/**
	 * get BankStatementLoader instance
	 * 
	 * @param className
	 * @return instance of the BankStatementLoaderInterface or null
	 */
	public static BankStatementLoaderInterface getBankStatementLoader(String className){
		if (className == null || className.length() == 0) {
			s_log.log(Level.SEVERE, "No BankStatementLoaderInterface class name");
			return null;
		}

		BankStatementLoaderInterface myBankStatementLoader = null;
		IServiceReferenceHolder<IBankStatementLoaderFactory> cache = s_bankStatementLoaderFactoryCache.get(className);
		if (cache != null) {
			IBankStatementLoaderFactory service = cache.getService();
			if (service != null) {
				BankStatementLoaderInterface loader = service.newBankStatementLoaderInstance(className);
				if (loader != null) 
					myBankStatementLoader = loader;
			}
			if (myBankStatementLoader == null)
				s_bankStatementLoaderFactoryCache.remove(className);
		}
		if (myBankStatementLoader == null) {
			List<IServiceReferenceHolder<IBankStatementLoaderFactory>> factoryList = Service.locator().list(IBankStatementLoaderFactory.class).getServiceReferences();
			if (factoryList != null) {
				for(IServiceReferenceHolder<IBankStatementLoaderFactory> factory : factoryList) {
					IBankStatementLoaderFactory service = factory.getService();
					if (service != null) {
						BankStatementLoaderInterface loader = service.newBankStatementLoaderInstance(className);
						if (loader != null) {
							myBankStatementLoader = loader;
							s_bankStatementLoaderFactoryCache.put(className, factory);
							break;
						}
					}
				}
			}
		}
		
		if (myBankStatementLoader == null) {
			s_log.log(Level.CONFIG, className + " not found in service/extension registry and classpath");
			return null;
		}
		
		return myBankStatementLoader;
	}
	
	private static final CCache<String, IServiceReferenceHolder<IBankStatementMatcherFactory>> s_bankStatementMatcherFactoryCache = new CCache<>(IBANK_STATEMENT_MATCHER_FACTORY_CACHE_TABLE_NAME, "IBankStatementMatcherFactory", 100, false);
	
	/**
	 * get BankStatementMatcher instance
	 * 
	 * @param className
	 * @return instance of the BankStatementMatcherInterface or null
	 */
	public static BankStatementMatcherInterface getBankStatementMatcher(String className){
		if (className == null || className.length() == 0) {
			s_log.log(Level.SEVERE, "No BankStatementMatcherInterface class name");
			return null;
		}

		BankStatementMatcherInterface myBankStatementMatcher = null;
		IServiceReferenceHolder<IBankStatementMatcherFactory> cache = s_bankStatementMatcherFactoryCache.get(className);
		if (cache != null) {
			IBankStatementMatcherFactory service = cache.getService();
			if (service != null) {
				BankStatementMatcherInterface matcher = service.newBankStatementMatcherInstance(className);
				if (matcher != null) 
					myBankStatementMatcher = matcher;
			}
			if (myBankStatementMatcher == null)
				s_bankStatementMatcherFactoryCache.remove(className);
		}
		if (myBankStatementMatcher == null) {
			List<IServiceReferenceHolder<IBankStatementMatcherFactory>> factoryList = Service.locator().list(IBankStatementMatcherFactory.class).getServiceReferences();
			if (factoryList != null) {
				for(IServiceReferenceHolder<IBankStatementMatcherFactory> factory : factoryList) {
					IBankStatementMatcherFactory service = factory.getService();
					if (service != null) {
						BankStatementMatcherInterface matcher = service.newBankStatementMatcherInstance(className);
						if (matcher != null) {
							myBankStatementMatcher = matcher;
							s_bankStatementMatcherFactoryCache.put(className, factory);
							break;
						}
					}
				}
			}
		}
		
		if (myBankStatementMatcher == null) {
			s_log.log(Level.CONFIG, className + " not found in service/extension registry and classpath");
			return null;
		}
		
		return myBankStatementMatcher;
	}
	
	private static final CCache<String, IServiceReferenceHolder<IShipmentProcessorFactory>> s_shipmentProcessorFactoryCache = new CCache<>(ISHIPMENT_PROCESSOR_FACTORY_CACHE_TABLE_NAME, "IShipmentProcessorFactory", 100, false);
	
	/**
	 * 
	 * @param sf
	 * @return shipment process instance or null if not found
	 */
	public static IShipmentProcessor getShipmentProcessor(MShipperFacade sf) 
	{
		if (s_log.isLoggable(Level.FINE)) s_log.fine("create for " + sf);
		
		String className = sf.getShippingProcessorClass();
		if (className == null || className.length() == 0) 
		{
			s_log.log(Level.SEVERE, "Shipment processor or class not defined for shipper " + sf);
			return null;
		}
	
		IServiceReferenceHolder<IShipmentProcessorFactory> cache = s_shipmentProcessorFactoryCache.get(className);
		if (cache != null) {
			IShipmentProcessorFactory service = cache.getService();
			if (service != null) {
				IShipmentProcessor processor = service.newShipmentProcessorInstance(className);
				if (processor != null)
					return processor;
			}
			s_shipmentProcessorFactoryCache.remove(className);
		}
		List<IServiceReferenceHolder<IShipmentProcessorFactory>> factoryList = Service.locator().list(IShipmentProcessorFactory.class).getServiceReferences();
		if (factoryList == null) 
			return null;
		for (IServiceReferenceHolder<IShipmentProcessorFactory> factory : factoryList)
		{
			IShipmentProcessorFactory service = factory.getService();
			if (service != null) {
				IShipmentProcessor processor = service.newShipmentProcessorInstance(className);
				if (processor != null) {
					s_shipmentProcessorFactoryCache.put(className, factory);
					return processor;
				}
			}
		}
		
		return null;
	}
	
	private static final CCache<String, IServiceReferenceHolder<IAddressValidationFactory>> s_addressValidationFactoryCache = new CCache<>(IADDRESS_VALIDATION_FACTORY_CACHE_TABLE_NAME, "IAddressValidationFactory", 100, false);
	
	/**
	 * Get address validation instance
	 * @param validation
	 * @return address validation instance or null if not found
	 */
	public static IAddressValidation getAddressValidation(MAddressValidation validation) 
	{
		String className = validation.getAddressValidationClass();
		if (className == null || className.length() == 0) 
		{
			s_log.log(Level.SEVERE, "Address validation class not defined: " + validation);
			return null;
		}
		
		IServiceReferenceHolder<IAddressValidationFactory> cache = s_addressValidationFactoryCache.get(className);
		if (cache != null) {
			IAddressValidationFactory service = cache.getService();
			if (service != null) {
				IAddressValidation processor = service.newAddressValidationInstance(className);
				if (processor != null)
					return processor;
			}
			s_addressValidationFactoryCache.remove(className);
		}
		List<IServiceReferenceHolder<IAddressValidationFactory>> factoryList = Service.locator().list(IAddressValidationFactory.class).getServiceReferences();
		if (factoryList == null) 
			return null;
		for (IServiceReferenceHolder<IAddressValidationFactory> factory : factoryList)
		{
			IAddressValidationFactory service = factory.getService();
			if (service != null) {
				IAddressValidation processor = service.newAddressValidationInstance(className);
				if (processor != null) {
					s_addressValidationFactoryCache.put(className, factory);
					return processor;
				}
			}
		}
		
		return null;
	}
	
	private static final CCache<String, IServiceReferenceHolder<ITaxProviderFactory>> s_taxProviderFactoryCache = new CCache<>(ITAX_PROVIDER_FACTORY_CACHE_TABLE_NAME, "ITaxProviderFactory", 100, false);
	
	/**
	 * Get tax provider instance
	 * @param provider
	 * @return tax provider instance or null if not found
	 */
	public static ITaxProvider getTaxProvider(MTaxProvider provider) 
	{
		ITaxProvider calculator = null;
		if (provider != null)
		{
			if (provider.getC_TaxProvider_ID() == 0)
				return new StandardTaxProvider();
			
			if (!provider.isActive())
			{
				s_log.log(Level.SEVERE, "Tax provider is inactive: " + provider);
				return null;
			}
			
			String className = provider.getTaxProviderClass();
			if (className == null || className.length() == 0) 
			{
				s_log.log(Level.SEVERE, "Tax provider class not defined: " + provider);
				return null;
			}
	
			IServiceReferenceHolder<ITaxProviderFactory> cache = s_taxProviderFactoryCache.get(className);
			if (cache != null) {
				ITaxProviderFactory service = cache.getService();
				if (service != null) {
					calculator = service.newTaxProviderInstance(className);
					if (calculator != null)
						return calculator;
				}
				s_taxProviderFactoryCache.remove(className);
			}
			List<IServiceReferenceHolder<ITaxProviderFactory>> factoryList = Service.locator().list(ITaxProviderFactory.class).getServiceReferences();
			if (factoryList == null) 
				return null;
			for (IServiceReferenceHolder<ITaxProviderFactory> factory : factoryList)
			{
				ITaxProviderFactory service = factory.getService();
				if (service != null) {
					calculator = service.newTaxProviderInstance(className);
					if (calculator != null) {
						s_taxProviderFactoryCache.put(className, factory);
						return calculator;
					}
				}
			}
		}
		
		return null;
	}
	
	private static final CCache<String, IServiceReferenceHolder<IReplenishFactory>> s_replenishFactoryCache = new CCache<>(IREPLENISH_FACTORY_CACHE_TABLE_NAME, "IReplenishFactory", 100, false);
	
	/**
	 * get Custom Replenish instance
	 * 
	 * @param className
	 * @return instance of the ReplenishInterface or null
	 */
	public static ReplenishInterface getReplenish(String className) {
		if (className == null || className.length() == 0) {
			s_log.log(Level.SEVERE, "No ReplenishInterface class name");
			return null;
		}

		ReplenishInterface myReplenishInstance = null;
		IServiceReferenceHolder<IReplenishFactory> cache = s_replenishFactoryCache.get(className);
		if (cache != null) {
			IReplenishFactory service = cache.getService();
			if (service != null) {
				ReplenishInterface loader = service.newReplenishInstance(className);
				if (loader != null) 
					myReplenishInstance = loader;
			}
			if (myReplenishInstance == null)
				s_replenishFactoryCache.remove(className);
		}
		if (myReplenishInstance == null) {
			List<IServiceReferenceHolder<IReplenishFactory>> factoryList = Service.locator().list(IReplenishFactory.class).getServiceReferences();
			if (factoryList != null) {
				for(IServiceReferenceHolder<IReplenishFactory> factory : factoryList) {
					IReplenishFactory service = factory.getService();
					if (service != null) {
						ReplenishInterface loader = service.newReplenishInstance(className);
						if (loader != null) {
							myReplenishInstance = loader;
							s_replenishFactoryCache.put(className, factory);
							break;
						}
					}
				}
			}
		}
		
		if (myReplenishInstance == null) {
			s_log.log(Level.CONFIG, className + " not found in service/extension registry and classpath");
			return null;
		}
		
		return myReplenishInstance;
	}
	
	private final static CCache<String, IServiceReferenceHolder<ScriptEngineFactory>> s_scriptEngineFactoryCache = new CCache<>(SCRIPT_ENGINE_FACTORY_CACHE_TABLE_NAME, "ScriptEngineFactory", 100, false);
	
	/** Get script engine 
	 * 
	 * @param engineName
	 * @return ScriptEngine found, or null
	 */
	public static ScriptEngine getScriptEngine(String engineName)
	{
		ScriptEngineManager manager = new ScriptEngineManager(Core.class.getClassLoader());
		ScriptEngine engine = manager.getEngineByName(engineName);
		if (engine != null)
			return engine;
		
		IServiceReferenceHolder<ScriptEngineFactory> cache = s_scriptEngineFactoryCache.get(engineName);
		if (cache != null) {
			ScriptEngineFactory service = cache.getService();
			if (service != null)
				return service.getScriptEngine();
			s_scriptEngineFactoryCache.remove(engineName);
		}
		List<IServiceReferenceHolder<ScriptEngineFactory>> factoryList = Service.locator().list(ScriptEngineFactory.class).getServiceReferences();
		if (factoryList != null) {
			for(IServiceReferenceHolder<ScriptEngineFactory> factory : factoryList) {
				ScriptEngineFactory service = factory.getService();
				if (service != null) {
					for (String name : service.getNames()) {
						if (engineName.equals(name)) {
							s_scriptEngineFactoryCache.put(engineName, factory);
							return service.getScriptEngine();
						}
					}
				}
			}
		}
		
		return null;
	}
	
	private static final CCache<String, IServiceReferenceHolder<IPaymentExporterFactory>> s_paymentExporterFactory = new CCache<>(IPAYMENT_EXPORTER_FACTORY_CACHE_TABLE_NAME, "IPaymentExporterFactory", 100, false);
	
	/**
	 * get PaymentExporter instance
	 * 
	 * @param className
	 * @return instance of the PaymentExporterInterface or null
	 */
	public static PaymentExport getPaymentExporter (String className){
		if (className == null || className.length() == 0) {
			s_log.log(Level.SEVERE, "No PaymentExporter class name");
			return null;
		}

		PaymentExport myPaymentExporter = null;
		IServiceReferenceHolder<IPaymentExporterFactory> cache = s_paymentExporterFactory.get(className);
		if (cache != null) {
			IPaymentExporterFactory service = cache.getService();
			if (service != null) {
				PaymentExport exporter = service.newPaymentExporterInstance(className);
				if (exporter != null) 
					myPaymentExporter = exporter;
			}
			if (myPaymentExporter == null)
				s_paymentExporterFactory.remove(className);
		}
		if (myPaymentExporter == null) {
			List<IServiceReferenceHolder<IPaymentExporterFactory>> factoryList = Service.locator().list(IPaymentExporterFactory.class).getServiceReferences();
			if (factoryList != null) {
				for(IServiceReferenceHolder<IPaymentExporterFactory> factory : factoryList) {
					IPaymentExporterFactory service = factory.getService();
					if (service != null) {
						PaymentExport exporter = service.newPaymentExporterInstance(className);
						if (exporter != null) {
							myPaymentExporter = exporter;
							s_paymentExporterFactory.put(className, factory);
							break;
						}
					}
				}
			}
		}
		
		if (myPaymentExporter == null) {
			s_log.log(Level.CONFIG, className + " not found in service/extension registry and classpath");
			return null;
		}
		
		return myPaymentExporter;
	}	

	private static IServiceReferenceHolder<IProductPricingFactory> s_productPricingFactoryCache = null;
	
	/**
	 * get ProductPricing instance
	 * 
	 * @return instance of the IProductPricing or null
	 */
	public static synchronized IProductPricing getProductPricing() {
		if (s_productPricingFactoryCache != null) {
			IProductPricingFactory service = s_productPricingFactoryCache.getService();
			if (service != null) {
				IProductPricing myProductPricing = service.newProductPricingInstance();
				if (myProductPricing != null)
					return myProductPricing;
			}
			s_productPricingFactoryCache = null;
		}
		IServiceReferenceHolder<IProductPricingFactory> factoryReference = Service.locator().locate(IProductPricingFactory.class).getServiceReference();
		if (factoryReference != null) {
			IProductPricingFactory service = factoryReference.getService();
			if (service != null) {
				IProductPricing myProductPricing = service.newProductPricingInstance();
				if (myProductPricing != null) {
					s_productPricingFactoryCache = factoryReference;
					return myProductPricing;
				}
			}
		}

		return null;
	}


	private final static CCache<String, IServiceReferenceHolder<IDepreciationMethodFactory>> s_depreciationMethodFactoryCache = new CCache<>(IDEPRECIATION_METHOD_FACTORY_CACHE_TABLE_NAME, "IDepreciationMethodFactory", 100, false);
	
	/**
	 * lookup implement {@link IDepreciationMethod}
	 * @param factoryLookupDTO
	 * @return {@link IDepreciationMethod}
	 */
	public static IDepreciationMethod getDepreciationMethod(DepreciationFactoryLookupDTO factoryLookupDTO) {
		String cacheKey = factoryLookupDTO.depreciationType;
		IServiceReferenceHolder<IDepreciationMethodFactory> cache = s_depreciationMethodFactoryCache.get(cacheKey);
		if (cache != null) {
			IDepreciationMethodFactory service = cache.getService();
			if (service != null) {
				IDepreciationMethod depreciationMethod = service.getDepreciationMethod(factoryLookupDTO);
				if (depreciationMethod != null) 
					return depreciationMethod;
			}
			s_depreciationMethodFactoryCache.remove(cacheKey);
		}
		List<IServiceReferenceHolder<IDepreciationMethodFactory>> factoryList = Service.locator().list(IDepreciationMethodFactory.class).getServiceReferences();
		if (factoryList != null) {
			for(IServiceReferenceHolder<IDepreciationMethodFactory> factory : factoryList) {
				IDepreciationMethodFactory service = factory.getService();
				if (service != null) {
					IDepreciationMethod depreciationMethod = service.getDepreciationMethod(factoryLookupDTO);
					if (depreciationMethod != null) {
						s_depreciationMethodFactoryCache.put(cacheKey, factory);
						return depreciationMethod;
					}
				}
			}
		}

		return null;
	}

	private static IServiceReferenceHolder<IMessageService> s_messageServiceReference = null;
	
	/**
	 * 
	 * @return {@link IMessageService}
	 */
	public static synchronized IMessageService getMessageService() {
		IMessageService messageService = null;
		if (s_messageServiceReference != null) {
			messageService = s_messageServiceReference.getService();
			if (messageService != null)
				return messageService;
		}
		IServiceReferenceHolder<IMessageService> serviceReference = Service.locator().locate(IMessageService.class).getServiceReference();
		if (serviceReference != null) {
			messageService = serviceReference.getService();
			s_messageServiceReference = serviceReference;
		}
		return messageService;
	}
	
	private static IServiceReferenceHolder<IClusterService> s_clusterServiceReference = null;
	
	/**
	 * 
	 * @return {@link IClusterService}
	 */
	public static synchronized IClusterService getClusterService() {
		IClusterService clusterService = null;
		if (s_clusterServiceReference != null) {
			clusterService = s_clusterServiceReference.getService();
			if (clusterService != null)
				return clusterService;
		}
		IServiceReferenceHolder<IClusterService> serviceReference = Service.locator().locate(IClusterService.class).getServiceReference();
		if (serviceReference != null) {
			clusterService = serviceReference.getService();
			s_clusterServiceReference = serviceReference;
		}
		return clusterService;
	}
	
	private static IServiceReferenceHolder<ICacheService> s_cacheServiceReference = null;
	
	/**
	 * 
	 * @return {@link ICacheService}
	 */
	public static synchronized ICacheService getCacheService() {
		ICacheService cacheService = null;
		if (s_cacheServiceReference != null) {
			cacheService = s_cacheServiceReference.getService();
			if (cacheService != null)
				return cacheService;
		}
		IServiceReferenceHolder<ICacheService> serviceReference = Service.locator().locate(ICacheService.class).getServiceReference();
		if (serviceReference != null) {
			cacheService = serviceReference.getService();
			s_cacheServiceReference = serviceReference;
		}
		return cacheService;
	}
	
	private static IServiceReferenceHolder<IDictionaryService> s_dictionaryServiceReference = null;
	
	/**
	 * 
	 * @return {@link IDictionaryService}
	 */
	public static synchronized IDictionaryService getDictionaryService() {
		IDictionaryService ids = null;
		if (s_dictionaryServiceReference != null) {
			ids = s_dictionaryServiceReference.getService();
			if (ids != null)
				return ids;
		}
		IServiceReferenceHolder<IDictionaryService> serviceReference = Service.locator().locate(IDictionaryService.class).getServiceReference();
		if (serviceReference != null) {
			ids = serviceReference.getService();
			s_dictionaryServiceReference = serviceReference;
		}
		return ids;
	}

	private static IServiceReferenceHolder<IMappedModelFactory> s_mappedModelFactoryReference = null;
	
	/**
	 * 
	 * @return {@link IMappedModelFactory}
	 */
	public static IMappedModelFactory getMappedModelFactory(){
		IMappedModelFactory modelFactoryService = null;
		if (s_mappedModelFactoryReference != null) {
			modelFactoryService = s_mappedModelFactoryReference.getService();
			if (modelFactoryService != null)
				return modelFactoryService;
		}
		IServiceReferenceHolder<IMappedModelFactory> serviceReference = Service.locator().locate(IMappedModelFactory.class).getServiceReference();
		if (serviceReference != null) {
			modelFactoryService = serviceReference.getService();
			s_mappedModelFactoryReference = serviceReference;
		}
		return modelFactoryService;
	}
	
	private static IServiceReferenceHolder<IMappedProcessFactory> s_mappedProcessFactoryReference = null;
	
	/**
	 * 
	 * @return {@link IMappedProcessFactory}
	 */
	public static IMappedProcessFactory getMappedProcessFactory(){
		IMappedProcessFactory processFactoryService = null;
		if (s_mappedProcessFactoryReference != null) {
			processFactoryService = s_mappedProcessFactoryReference.getService();
			if (processFactoryService != null)
				return processFactoryService;
		}
		IServiceReferenceHolder<IMappedProcessFactory> serviceReference = Service.locator().locate(IMappedProcessFactory.class).getServiceReference();
		if (serviceReference != null) {
			processFactoryService = serviceReference.getService();
			s_mappedProcessFactoryReference = serviceReference;
		}
		return processFactoryService;
	}
	
	/**
	 * 
	 * @return {@link IMappedColumnCalloutFactory}
	 */
	public static IMappedColumnCalloutFactory getMappedColumnCalloutFactory() {
		return ColumnCalloutManager.getMappedColumnCalloutFactory();		
	}
	
	private static IServiceReferenceHolder<IMappedDocumentFactory> s_mappedDocumentFactoryReference = null;
	
	/**
	 * 
	 * @return {@link IMappedDocumentFactory}
	 */
	public static IMappedDocumentFactory getMappedDocumentFactory() {
		IMappedDocumentFactory factoryService = null;
		if (s_mappedDocumentFactoryReference != null) {
			factoryService = s_mappedDocumentFactoryReference.getService();
			if (factoryService != null)
				return factoryService;
		}
		
		IServiceReferenceHolder<IMappedDocumentFactory> serviceReference = Service.locator().locate(IMappedDocumentFactory.class).getServiceReference();
		if (serviceReference != null) {
			factoryService = serviceReference.getService();
			s_mappedDocumentFactoryReference = serviceReference;
		}
		return factoryService;
	}
	
	private static IServiceReferenceHolder<IEventManager> s_eventManagerReference = null;
	
	/**
	 * 
	 * @return {@link IEventManager}
	 */
	public static IEventManager getEventManager() {
		IEventManager eventManager = null;
		if (s_eventManagerReference != null) {
			eventManager = s_eventManagerReference.getService();
			if (eventManager != null)
				return eventManager;
		}
		IServiceReferenceHolder<IEventManager> serviceReference = Service.locator().locate(IEventManager.class).getServiceReference();
		if (serviceReference != null) {
			eventManager = serviceReference.getService();
			s_eventManagerReference = serviceReference;
		}
		
		return eventManager;
	}
	
	/**
	 * 
	 * @return {@link IUploadService}
	 */
	public static List<IUploadService> getUploadServices() {
		List<IUploadService> services = new ArrayList<IUploadService>();
		List<MAuthorizationAccount> accounts = MAuthorizationAccount.getAuthorizedAccouts(Env.getAD_User_ID(Env.getCtx()), MAuthorizationAccount.AD_AUTHORIZATIONSCOPES_Document);
		for (MAuthorizationAccount account : accounts) {
			IUploadService service = getUploadService(account);
			if (service != null) {
				services.add(service);
			}
		}
		return services;
	}
	
	/**
	 * 
	 * @param account
	 * @return {@link IUploadService}
	 */
	public static IUploadService getUploadService(MAuthorizationAccount account) {
		MAuthorizationCredential credential = new MAuthorizationCredential(account.getCtx(), account.getAD_AuthorizationCredential_ID(), account.get_TrxName());
		MAuthorizationProvider authProvider = new MAuthorizationProvider(account.getCtx(), credential.getAD_AuthorizationProvider_ID(), account.get_TrxName());
		String provider = authProvider.getName();
		ServiceQuery query = new ServiceQuery();
		query.put("provider", provider);
		IServiceHolder<IUploadService> holder = Service.locator().locate(IUploadService.class, query);
		if (holder != null) {
			return holder.getService();
		}
		
		return null;
	}
	
	private final static CCache<String, IServiceReferenceHolder<IPrintHeaderFooter>> s_printHeaderFooterCache = new CCache<>(IPRINT_HEADER_FOOTER_CACHE_TABLE_NAME, "IPrintHeaderFooterFactory", 100, false);
	
	/**
	 * Get print header/footer instance
	 * @param printHeaderFooter print header/footer
	 * @return print header/footer instance or null if not found
	 */
	public static IPrintHeaderFooter getPrintHeaderFooter(I_AD_PrintHeaderFooter printHeaderFooter) {
		String componentName = printHeaderFooter.getSourceClassName();
		if (Util.isEmpty(componentName, true)) {
			s_log.log(Level.SEVERE, "Print Header/Footer source class not defined: " + printHeaderFooter);
			return null;
		}
		
		IServiceReferenceHolder<IPrintHeaderFooter> cache = s_printHeaderFooterCache.get(componentName);
		if (cache != null) {
			IPrintHeaderFooter service = cache.getService();
			if (service != null) {
				return service;
			}
			s_printHeaderFooterCache.remove(componentName);
		}
		
		IServiceReferenceHolder<IPrintHeaderFooter> serviceReference = Service.locator()
				.locate(IPrintHeaderFooter.class, componentName, null).getServiceReference();
		if (serviceReference == null) 
			return null;
		IPrintHeaderFooter service = serviceReference.getService();
		if (service != null) {
			s_printHeaderFooterCache.put(componentName, serviceReference);
			return service;
		}
		
		return null;
	}
	
	/**
	 * Get {@link IReservationTracerFactory} component
	 * @return {@link IReservationTracerFactory} implementation
	 */
	public static IReservationTracerFactory getReservationTracerFactory() {
		IServiceHolder<IReservationTracerFactory> serviceHolder = Service.locator().locate(IReservationTracerFactory.class);
		if (serviceHolder != null && serviceHolder.getService() != null)
			return serviceHolder.getService();
		
		return DefaultReservationTracerFactory.getInstance();
	}
	
	/**
	 * Get tax lookup service
	 * @return ITaxLookup service
	 */
	public static ITaxLookup getTaxLookup() {
		String service = MSysConfig.getValue(MSysConfig.TAX_LOOKUP_SERVICE, DefaultTaxLookup.class.getName(), Env.getAD_Client_ID(Env.getCtx()));
		IServiceHolder<ITaxLookup> serviceHolder = Service.locator().locate(ITaxLookup.class, service, null);
		if (serviceHolder != null)
			return serviceHolder.getService();

		//fall back, should not reach here
		return new DefaultTaxLookup();
	}
	
	/**
	 * @return {@link DefaultAnnotationBasedEventManager}
	 */
	public static DefaultAnnotationBasedEventManager getDefaultAnnotationBasedEventManager() {
		IServiceReferenceHolder<DefaultAnnotationBasedEventManager> serviceReference = Service.locator().locate(DefaultAnnotationBasedEventManager.class).getServiceReference();
		if (serviceReference != null) {
			return serviceReference.getService();
		}
		return null;
	}

	/**
	 * get Credit Manager
	 * 
	 * @param  po
	 * @return    instance of the ICreditManager
	 */
	public static ICreditManager getCreditManager(PO po)
	{
		if (po == null)
		{
			s_log.log(Level.SEVERE, "Invalid PO");
			return null;
		}

		ICreditManager myCreditManager = null;

		List<ICreditManagerFactory> factoryList = Service.locator().list(ICreditManagerFactory.class).getServices();
		if (factoryList != null)
		{
			for (ICreditManagerFactory factory : factoryList)
			{
				myCreditManager = factory.getCreditManager(po);
				if (myCreditManager != null)
				{
					break;
				}
			}
		}

		if (myCreditManager == null)
		{
			s_log.log(Level.CONFIG, "For " + po.get_TableName() + " not found any service/extension registry.");
			return null;
		}

		return myCreditManager;
	} // getCreditManager

	/**
	 * Get the defaults from the {@link IPODefaultsProvider}s registered for a table.
	 * The providers are looked up once: call this once per save.
	 * @param tableName table name
	 * @return defaults, never null
	 */
	public static PODefaults getPODefaults(String tableName) {
		return PODefaults.of(tableName);
	}
	
	@SuppressWarnings("unchecked")
	public static IReportRenderer<IReportRendererConfiguration> getReportRenderer(String id) {
		IReportRenderer<IReportRendererConfiguration> renderer = null;
		@SuppressWarnings("rawtypes")
		List<IServiceReferenceHolder<IReportRenderer>> rendererReferences = Service.locator().list(IReportRenderer.class).getServiceReferences();
		for(var holder : rendererReferences) {
			renderer = holder.getService();
			if (renderer.getId().equals(id)) {
				return renderer;
			}
		}
		return null;
	}

	/**
	 * Gets a cached report content renderer using the first applicable factory in
	 * OSGi service ranking order, or the standard report engine as fallback.
	 * Post-processing is controlled by the report content request.
	 *
	 * @param request report content request
	 * @return renderer or {@code null}
	 */
	public static IReportContentRenderer getReportContentRenderer(ReportContentRequest request) {
		if (request == null)
			return null;

		IReportContentRenderer renderer = null;
		for (IReportContentRendererFactory factory : ReportContentServiceProvider.getRendererFactories()) {
			if (factory != null) {
				renderer = factory.createRenderer(request);
				if (renderer != null)
					break;
			}
		}
		if (renderer == null && request.reportEngine() != null)
			renderer = new ReportEngineContentRenderer(request.reportEngine());
		return renderer != null ? new CachedReportContentRenderer(request, renderer) : null;
	}

	/**
	 * Creates report content through the highest-ranking applicable service and
	 * falls back to the standard {@link org.compiere.print.ReportEngine}.
	 *
	 * @param request report content request
	 * @param contentType requested MIME type
	 * @param fileExtension requested file extension
	 * @return generated content or {@code null}
	 */
	public static File getReportContent(ReportContentRequest request, String contentType, String fileExtension) {
		File outputFile = null;
		ProcessInfo processInfo = request != null && request.reportEngine() != null
				? request.reportEngine().getProcessInfo()
				: null;
		if ("pdf".equalsIgnoreCase(fileExtension) && processInfo != null
				&& !Util.isEmpty(processInfo.getPDFFileName(), true)) {
			try {
				outputFile = FileUtil.createFile(processInfo.getPDFFileName());
			} catch (IOException e) {
				throw new AdempiereException("Unable to create report output file "
						+ processInfo.getPDFFileName(), e);
			}
		}
		return getReportContent(request, contentType, fileExtension, outputFile);
	}

	/**
	 * Creates report content through the highest-ranking applicable service and
	 * copies it to {@code outputFile} when supplied.
	 *
	 * @param request report content request
	 * @param contentType requested MIME type
	 * @param fileExtension requested file extension
	 * @param outputFile optional target file
	 * @return generated content or {@code null}
	 */
	public static File getReportContent(ReportContentRequest request, String contentType, String fileExtension,
			File outputFile) {
		if (request == null)
			return null;

		IReportContentRenderer renderer = getReportContentRenderer(request);
		File content = renderer != null ? renderer.getContent(contentType, fileExtension) : null;
		if (content == null && request.reportEngine() != null) {
			String extension = fileExtension != null ? fileExtension.toLowerCase() : "";
			content = switch (extension) {
				case "html" -> request.reportEngine().getHTML();
				case "csv" -> request.reportEngine().getCSV();
				case "xls" -> request.reportEngine().getXLS();
				case "xlsx" -> request.reportEngine().getXLSX();
				default -> request.reportEngine().getPDF();
			};
			content = processReportContent(request, contentType, fileExtension, content);
		}

		if (content == null || outputFile == null || content.equals(outputFile))
			return content;
		try {
			Files.copy(content.toPath(), outputFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
			return outputFile;
		} catch (IOException e) {
			throw new AdempiereException("Unable to copy report content to " + outputFile, e);
		}
	}

	/**
	 * Applies all applicable report content processors in descending OSGi service
	 * ranking order.
	 *
	 * @param request report content request
	 * @param contentType requested MIME type
	 * @param fileExtension requested file extension
	 * @param content generated content
	 * @return processed content, or {@code null} when {@code content} is {@code null}
	 */
	public static File processReportContent(ReportContentRequest request, String contentType, String fileExtension,
			File content) {
		if (content == null || (request != null && !request.applyPostProcessing()))
			return content;

		for (IReportContentProcessor processor : ReportContentServiceProvider.getProcessors()) {
			if (processor == null || !processor.isApplicable(request, contentType, fileExtension))
				continue;
			content = processor.process(request, contentType, fileExtension, content);
			if (content == null)
				throw new AdempiereException("Report content processor returned no content: "
						+ processor.getClass().getName());
		}
		return content;
	}

	private static final class ReportEngineContentRenderer implements IReportContentRenderer {
		private static final ReportContentType[] SUPPORTED_CONTENT_TYPES = {
				new ReportContentType(Msg.getMsg(Env.getCtx(), "FilePDF"), "pdf", "application/pdf"),
				new ReportContentType(Msg.getMsg(Env.getCtx(), "FileHTML"), "html", "text/html"),
				new ReportContentType(Msg.getMsg(Env.getCtx(), "FileHTML"), "html",
						ReportContentType.HTML_INTERACTIVE_CONTENT_TYPE),
				new ReportContentType(Msg.getMsg(Env.getCtx(), "FileCSV"), "csv", "text/csv"),
				new ReportContentType(Msg.getMsg(Env.getCtx(), "FileXLS"), "xls", "application/vnd.ms-excel"),
				new ReportContentType(Msg.getMsg(Env.getCtx(), "FileXLSX"), "xlsx",
						"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet") };

		private final ReportEngine reportEngine;

		private ReportEngineContentRenderer(ReportEngine reportEngine) {
			this.reportEngine = reportEngine;
		}

		@Override
		public File getContent(String contentType, String fileExtension) {
			if (ReportContentType.isInteractiveHTML(contentType))
				return null;
			String extension = fileExtension != null ? fileExtension.toLowerCase() : "";
			if (!List.of("pdf", "html", "csv", "xls", "xlsx").contains(extension))
				return null;
			try {
				File file = FileUtil.createTempFile(FileUtil.makePrefix(reportEngine.getName()), "." + extension);
				switch (extension) {
					case "pdf" -> ensureCreated(reportEngine.createPDF(file), extension);
					case "html" -> ensureCreated(
							reportEngine.createHTML(file, false, Env.getLanguage(reportEngine.getCtx())), extension);
					case "csv" -> ensureCreated(
							reportEngine.createCSV(file, ',', Env.getLanguage(reportEngine.getCtx())), extension);
					case "xls" -> reportEngine.createXLS(file, Env.getLanguage(reportEngine.getCtx()));
					case "xlsx" -> reportEngine.createXLSX(file, Env.getLanguage(reportEngine.getCtx()));
				}
				return file;
			} catch (Exception e) {
				if (e instanceof RuntimeException runtimeException)
					throw runtimeException;
				throw new AdempiereException(e);
			}
		}

		private void ensureCreated(boolean created, String extension) {
			if (!created)
				throw new AdempiereException("Failed to create report content: " + extension);
		}

		@Override
		public ReportContentType[] getSupportedContentTypes() {
			return SUPPORTED_CONTENT_TYPES;
		}

		@Override
		public int getRowCount() {
			return reportEngine.getRowCount();
		}
	}

	private static final class CachedReportContentRenderer implements IReportContentRenderer {
		private final ReportContentRequest request;
		private final IReportContentRenderer renderer;
		private final Map<String, File> content = new HashMap<>();

		private CachedReportContentRenderer(ReportContentRequest request, IReportContentRenderer renderer) {
			this.request = request;
			this.renderer = renderer;
		}

		@Override
		public File getContent(String contentType, String fileExtension) {
			String key = contentType + ";" + fileExtension;
			if (content.containsKey(key))
				return content.get(key);
			File generated = renderer.getContent(contentType, fileExtension);
			File processed = processReportContent(request, contentType, fileExtension, generated);
			if (processed != null)
				content.put(key, processed);
			return processed;
		}

		@Override
		public ReportContentType[] getSupportedContentTypes() {
			return renderer.getSupportedContentTypes();
		}

		@Override
		public int getRowCount() {
			return renderer.getRowCount();
		}
	}

	/** Cache for compiled scripts, keyed by AD_Rule_ID */
	private final static CCache<Integer, CompiledScript> s_compiledScriptCache = new CCache<>(MRule.Table_Name, "CompiledScript", 100, false);

	/**
	 * Get a compiled script for the given rule.
	 * Uses JSR-223 Compilable interface for caching pre-compiled scripts.
	 * This significantly improves performance for repeatedly executed scripts
	 * (e.g., table validators, callouts) by avoiding re-parsing and re-compilation.
	 *
	 * @param  rule MRule containing the script
	 * @return      CompiledScript if engine supports compilation, null otherwise
	 */
	public static CompiledScript getCompiledScript(MRule rule)
	{
		if (rule == null || rule.getAD_Rule_ID() <= 0 || Util.isEmpty(rule.getScript(), true))
			return null;

		// Cache only supported for Groovy script engine
		if (!"groovy".equalsIgnoreCase(rule.getEngineName()))
		{
			if (s_log.isLoggable(Level.FINE))
				s_log.fine("Script compilation caching is only supported for Groovy engine, skipping: " + rule.getEngineName());
			return null;
		}

		Integer key = Integer.valueOf(rule.getAD_Rule_ID());

		// Check cache first
		CompiledScript compiled = s_compiledScriptCache.get(key);
		if (compiled != null)
			return compiled;

		// Get script engine
		ScriptEngine engine = getScriptEngine(rule.getEngineName());
		if (engine == null)
		{
			s_log.log(Level.WARNING, "Script engine not found: " + rule.getEngineName());
			return null;
		}

		// Check if engine supports compilation
		if (!(engine instanceof Compilable))
		{
			if (s_log.isLoggable(Level.FINE))
				s_log.fine("Script engine " + rule.getEngineName() + " does not support compilation");
			return null;
		}

		// Compile and cache
		try
		{
			compiled = ((Compilable) engine).compile(rule.getScript());
			s_compiledScriptCache.put(key, compiled);
			if (s_log.isLoggable(Level.FINE))
				s_log.fine("Compiled and cached script: " + rule.getValue());
			return compiled;
		}
		catch (ScriptException e)
		{
			s_log.log(Level.SEVERE, "Failed to compile script: " + rule.getValue() + ", Error: " + e.getLocalizedMessage(), e);
			return null;
		}
	} // getCompiledScript

	/**
	 * Get markdown renderer service
	 * @return markdown renderer service
	 */

	/**
	 * @return list of search providers
	 */
	public static List<ISearchProvider> getSearchProviders() {
		List<ISearchProvider> providers = new ArrayList<>();
		List<IServiceReferenceHolder<ISearchProvider>> refs = Service.locator().list(ISearchProvider.class)
				.getServiceReferences();
		if (refs != null) {
			for (IServiceReferenceHolder<ISearchProvider> ref : refs) {
				ISearchProvider provider = ref.getService();
				if (provider != null) {
					providers.add(provider);
				}
			}
		}
		return providers;
	}

	public static IMarkdownRenderer getMarkdownRenderer() {
		IServiceReferenceHolder<IMarkdownRenderer> holder = Service.locator().locate(IMarkdownRenderer.class).getServiceReference();
		return holder != null ? holder.getService() : null; 
	}

	private static final Map<String, String> s_jsonSchemaResourceCache = new ConcurrentHashMap<>();

	/**
	 * Resolve a JSON Schema document by identifier.
	 * <p>
	 * Resolution order:
	 * <ol>
	 *   <li>Registered {@link IJsonSchemaProvider} OSGi services (ordered by service ranking).</li>
	 *   <li>If {@code identifier} is a fully qualified {@code TableName.ColumnName}, inspect the
	 *       model class resolved by {@link MTable#getClass(String)} for a {@link JsonSchema}
	 *       annotation on the column getter and load the referenced classpath resource via the
	 *       model classloader.</li>
	 * </ol>
	 * @param identifier schema identifier (e.g. {@code AD_Tab.LayoutConfig})
	 * @return JSON Schema string, or {@code null} if none found
	 */
	public static String getJsonSchema(String identifier) {
		if (Util.isEmpty(identifier, true)) {
			return null;
		}
		String id = identifier.trim();

		// 1. OSGi IJsonSchemaProvider services
		List<IServiceReferenceHolder<IJsonSchemaProvider>> refs = Service.locator().list(IJsonSchemaProvider.class)
				.getServiceReferences();
		if (refs != null) {
			for (IServiceReferenceHolder<IJsonSchemaProvider> ref : refs) {
				IJsonSchemaProvider provider = ref.getService();
				if (provider != null) {
					String schema = provider.getJsonSchema(id);
					if (!Util.isEmpty(schema, true)) {
						return schema;
					}
				}
			}
		}

		// 2. Fallback to @JsonSchema annotation on TableName's model class getter
		int dotIdx = id.indexOf('.');
		if (dotIdx > 0 && dotIdx < id.length() - 1) {
			String tableName = id.substring(0, dotIdx);
			String columnName = id.substring(dotIdx + 1);
			Class<?> modelClass = MTable.getClass(tableName);
			if (modelClass != null) {
				return getJsonSchemaFromModel(modelClass, columnName);
			}
		}
		return null;
	}

	/**
	 * Resolve a JSON Schema resource declared via {@link JsonSchema} on {@code modelClass}'s getter
	 * for {@code columnName}.
	 * @param modelClass model class (e.g. {@code MTab.class})
	 * @param columnName column name (e.g. {@code LayoutConfig})
	 * @return JSON Schema string, or {@code null} if not annotated or resource not found
	 */
	public static String getJsonSchemaFromModel(Class<?> modelClass, String columnName) {
		if (modelClass == null || Util.isEmpty(columnName, true)) {
			return null;
		}
		Method getter = findAnnotatedJsonSchemaGetter(modelClass, columnName.trim());
		if (getter == null) {
			return null;
		}
		JsonSchema annotation = getter.getAnnotation(JsonSchema.class);
		if (annotation == null || Util.isEmpty(annotation.value(), true)) {
			return null;
		}
		String resourcePath = annotation.value().trim();
		Class<?> loaderClass = getter.getDeclaringClass();
		String cacheKey = loaderClass.getName() + "#" + resourcePath;
		String cached = s_jsonSchemaResourceCache.get(cacheKey);
		if (cached != null) {
			return cached;
		}
		try (InputStream is = openResource(loaderClass, modelClass, resourcePath)) {
			if (is == null) {
				s_log.warning("JSON Schema resource not found: " + resourcePath + " for " + modelClass.getName());
				return null;
			}
			String content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
			s_jsonSchemaResourceCache.put(cacheKey, content);
			return content;
		} catch (IOException e) {
			s_log.log(Level.WARNING, "Failed to load JSON Schema resource: " + resourcePath + " for " + modelClass.getName(), e);
			return null;
		}
	}

	private static InputStream openResource(Class<?> primary, Class<?> fallback, String resourcePath) {
		InputStream is = primary.getResourceAsStream(resourcePath);
		if (is == null && fallback != null && fallback != primary) {
			is = fallback.getResourceAsStream(resourcePath);
		}
		return is;
	}

	private static Method findAnnotatedJsonSchemaGetter(Class<?> clazz, String columnName) {
		String expectedGetter = "get" + columnName;
		for (Class<?> cur = clazz; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
			try {
				Method m = cur.getDeclaredMethod(expectedGetter);
				if (m.isAnnotationPresent(JsonSchema.class)) {
					return m;
				}
			} catch (NoSuchMethodException ignored) {
				// try case-insensitive match below
			}
			for (Method m : cur.getDeclaredMethods()) {
				if (m.getParameterCount() == 0
						&& m.getName().equalsIgnoreCase(expectedGetter)
						&& m.isAnnotationPresent(JsonSchema.class)) {
					return m;
				}
			}
		}
		for (Class<?> iface : clazz.getInterfaces()) {
			Method found = findAnnotatedJsonSchemaGetter(iface, columnName);
			if (found != null) {
				return found;
			}
		}
		return null;
	}


}

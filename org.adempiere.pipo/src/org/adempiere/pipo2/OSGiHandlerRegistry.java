/**
 * 
 */
package org.adempiere.pipo2;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.adempiere.base.ServiceQuery;
import org.adempiere.base.equinox.EquinoxExtensionLocator;

/**
 * @author hengsin
 *
 */
public class OSGiHandlerRegistry implements IHandlerRegistry {

	private final static String EXTENSION_POINT_ID = "org.adempiere.pipo.Handlers";
	private final Map<String, Optional<ElementHandler>> handlerCache = new ConcurrentHashMap<>();

	/**
	 * 
	 */
	public OSGiHandlerRegistry() {
	}

	/* (non-Javadoc)
	 * @see org.adempiere.pipo2.IHandlerRegistry#getHandler(org.adempiere.pipo2.Element)
	 */
	@Override
	public ElementHandler getHandler(Element element) {
		String type = element.attributes.getValue("type");
		String id = ELEMENT_TYPE_TRANSLATION.equals(type) ? TABLE_TRANSLATION_HANDLER : element.getElementValue();

		ElementHandler handler = getHandler(id);
		if (handler == null) {
			handler = getHandler(TABLE_GENERIC_HANDLER);
		}
		return handler;
	}

	/* (non-Javadoc)
	 * @see org.adempiere.pipo2.IHandlerRegistry#getHandler(java.lang.String)
	 */
	@Override
	public ElementHandler getHandler(String name) {
		return handlerCache.computeIfAbsent(name, key -> {
			ServiceQuery query = new ServiceQuery();
			query.put("id", key);
			return Optional.ofNullable(
					EquinoxExtensionLocator.instance().locate(ElementHandler.class, EXTENSION_POINT_ID, null, query).getExtension());
		}).orElse(null);
	}
}

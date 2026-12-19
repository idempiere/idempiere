package org.adempiere.pipo2;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import javax.xml.transform.sax.TransformerHandler;

import org.compiere.model.PO;
import org.compiere.util.Trx;

public class PIPOContext {
	public Properties ctx;
	public Trx trx;
	public PackIn packIn;
	public PackOut packOut;
	public TransformerHandler logDocument;
	public Map<String, Boolean> validTenantCache = new HashMap<String, Boolean>();
	public PackInMetaDataCache metaDataCache = new PackInMetaDataCache();
	public Set<Integer> deferredCreateTables = new HashSet<Integer>();
	public Set<Integer> pendingSyncTables = new HashSet<Integer>();
	public Map<String, Map<String, PO>> prefetchedPOByUUID = new HashMap<String, Map<String, PO>>();
	public Map<String, Map<Integer, PO>> prefetchedPOByID = new HashMap<String, Map<Integer, PO>>();
}

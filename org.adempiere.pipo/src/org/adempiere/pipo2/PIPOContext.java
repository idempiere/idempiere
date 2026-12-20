package org.adempiere.pipo2;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import javax.xml.transform.sax.TransformerHandler;

import org.compiere.model.MTable;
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
	public Map<Integer, MTable> tableCache = new HashMap<Integer, MTable>();

	/**
	 * Get an import-local {@link MTable} loaded in the current transaction without touching the global cache.
	 * @param tableId AD_Table_ID
	 * @return MTable or null if not found
	 */
	public MTable getTable(int tableId) {
		if (tableId <= 0)
			return null;
		MTable table = tableCache.get(tableId);
		if (table != null)
			return table;
		MTable loaded = new MTable(ctx, tableId, trx != null ? trx.getTrxName() : null);
		if (loaded.get_ID() == tableId) {
			tableCache.put(tableId, loaded);
			return loaded;
		}
		return null;
	}
}

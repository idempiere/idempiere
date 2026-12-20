/******************************************************************************
 * Copyright (C) 2013 Heng Sin Low                                            *
 * Copyright (C) 2013 Trek Global                 							  *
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
package org.adempiere.pipo2;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.adempiere.pipo2.exception.DatabaseAccessException;
import org.compiere.model.MTable;
import org.compiere.model.PO;
import org.compiere.model.Query;
import org.compiere.model.X_AD_Package_UUID_Map;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.Util;

/**
 * @author hengsin
 *
 */
public class POFinder {

	private static final ThreadLocal<Map<String, String>> targetUUIDCache = new ThreadLocal<Map<String, String>>();
	private static final ThreadLocal<Integer> preloadedClientId = new ThreadLocal<Integer>();

	/**
	 * 
	 */
	private POFinder() {
	}

	public static void initUUIDCache() {
		targetUUIDCache.set(new HashMap<String, String>());
		preloadedClientId.remove();
	}

	/**
	 * Initialize per-import UUID map cache and pre-load all {@code AD_Package_UUID_Map}
	 * entries for the current tenant in a single query.
	 * @param ctx context
	 * @param trxName transaction name
	 */
	public static void initUUIDCache(Properties ctx, String trxName) {
		Map<String, String> cache = new HashMap<String, String>();
		targetUUIDCache.set(cache);
		int clientId = Env.getAD_Client_ID(ctx);
		if (clientId > 0) {
			String sql = "SELECT AD_Table_ID, Source_UUID, Target_UUID FROM AD_Package_UUID_Map WHERE AD_Client_ID=?";
			PreparedStatement pstmt = null;
			ResultSet rs = null;
			try {
				pstmt = DB.prepareStatement(sql, trxName);
				pstmt.setInt(1, clientId);
				rs = pstmt.executeQuery();
				while (rs.next()) {
					int tableId = rs.getInt(1);
					String sourceUUID = rs.getString(2);
					String targetUUID = rs.getString(3);
					if (!Util.isEmpty(sourceUUID) && !Util.isEmpty(targetUUID)) {
						cache.put(clientId + "|" + tableId + "|" + sourceUUID, targetUUID);
					}
				}
			} catch (Exception e) {
				throw new DatabaseAccessException(e);
			} finally {
				DB.close(rs, pstmt);
			}
			preloadedClientId.set(Integer.valueOf(clientId));
		} else {
			preloadedClientId.remove();
		}
	}

	public static void clearUUIDCache() {
		targetUUIDCache.remove();
		preloadedClientId.remove();
	}

	/**
	 * @param ctx
	 * @param tableName
	 * @param uuid
	 * @param trxName
	 * @return target uuid
	 */
	public static String getTargetUUID(Properties ctx, String tableName, String uuid, String trxName) {
		int AD_Client_ID = Env.getAD_Client_ID(ctx);
		if (AD_Client_ID==0)
			return uuid;
		MTable table = MTable.get(ctx, tableName, trxName);
		if (table == null) {
			throw new IllegalStateException("getTargetUUID couldn't find table named " + tableName);
		}
		Map<String, String> cache = targetUUIDCache.get();
		String cacheKey = AD_Client_ID + "|" + table.getAD_Table_ID() + "|" + uuid;
		if (cache != null) {
			String cached = cache.get(cacheKey);
			if (cached != null)
				return cached;
			Integer preloaded = preloadedClientId.get();
			if (preloaded != null && preloaded.intValue() == AD_Client_ID)
				return uuid;
		}
		String sql = "SELECT Target_UUID FROM AD_Package_UUID_Map WHERE AD_Client_ID=? AND AD_Table_ID=? AND Source_UUID=?";
		String uid = DB.getSQLValueString(trxName, sql, AD_Client_ID, table.getAD_Table_ID(), uuid);
		String result = Util.isEmpty(uid) ? uuid : uid;
		if (cache != null) {
			cache.put(cacheKey, result);
		}
		return result;
	}

	/**
	 * @param ctx
	 * @param tableName
	 * @param uuid
	 * @param targetUUID
	 */
	public static void updateUUIDMap(PIPOContext ctx, String tableName, String uuid, String targetUUID) {
		X_AD_Package_UUID_Map map = new X_AD_Package_UUID_Map(ctx.ctx, 0, ctx.trx.getTrxName());
		MTable table = MTable.get(ctx.ctx, tableName, ctx.trx.getTrxName());
		map.setAD_Table_ID(table.getAD_Table_ID());
		map.setSource_UUID(uuid);
		map.setTarget_UUID(targetUUID);
		map.saveEx();
		Map<String, String> cache = targetUUIDCache.get();
		if (cache != null) {
			String cacheKey = Env.getAD_Client_ID(ctx.ctx) + "|" + table.getAD_Table_ID() + "|" + uuid;
			cache.put(cacheKey, targetUUID);
		}
	}
	
	/**
	 * Pre-fetch all child records for a parent ID in a single query so subsequent
	 * {@link #findPO(PIPOContext, Element)} calls for those children hit memory instead of the DB.
	 * @param ctx PIPO context
	 * @param childTableName child table name
	 * @param parentColumnName foreign key column referencing the parent
	 * @param parentId parent record ID
	 */
	public static void prefetchChildren(PIPOContext ctx, String childTableName, String parentColumnName, int parentId) {
		if (ctx == null || parentId <= 0)
			return;
		List<PO> list;
		try {
			PO.setCrossTenantSafe();
			list = new Query(ctx.ctx, childTableName, parentColumnName + "=?", getTrxName(ctx))
					.setParameters(parentId)
					.list();
		} finally {
			PO.clearCrossTenantSafe();
		}
		Map<String, PO> byUUID = new HashMap<>(list.size() * 2);
		Map<Integer, PO> byID = new HashMap<>(list.size() * 2);
		String uuidCol = PO.getUUIDColumnName(childTableName);
		for (PO child : list) {
			String uu = child.get_ValueAsString(uuidCol);
			if (!Util.isEmpty(uu))
				byUUID.put(uu, child);
			int id = child.get_ID();
			if (id > 0)
				byID.put(Integer.valueOf(id), child);
		}
		ctx.prefetchedPOByUUID.put(childTableName, byUUID);
		ctx.prefetchedPOByID.put(childTableName, byID);
	}

	/**
	 * Clear pre-fetched child records for a table after its parent element finishes processing.
	 * @param ctx PIPO context
	 * @param childTableName child table name
	 */
	public static void clearPrefetch(PIPOContext ctx, String childTableName) {
		if (ctx == null)
			return;
		ctx.prefetchedPOByUUID.remove(childTableName);
		ctx.prefetchedPOByID.remove(childTableName);
	}

	/**
     * Find po by uuid or id
     * @param <T>
     * @param ctx
     * @param element
     * @return T
     */
    @SuppressWarnings("unchecked")
    public static <T extends PO> T findPO(PIPOContext ctx, Element element) {
    	T po = null;
    	String tableName = element.getElementValue();
    	String uuidColumn = PO.getUUIDColumnName(tableName);
    	String idColumn = tableName + "_ID";

    	String uuid = null;
    	String targetUUID = null;
    	if (element.properties.containsKey(uuidColumn)) {
    		String rawUuid = element.properties.get(uuidColumn).contents.toString();
    		if (rawUuid != null && rawUuid.trim().length() <= 36) {
    			uuid = rawUuid.trim();
    			targetUUID = Env.getAD_Client_ID(ctx.ctx) > 0 ? getTargetUUID(ctx.ctx, tableName, uuid, ctx.trx.getTrxName()) : uuid;
    		}
    	}

    	Integer idInt = null;
    	if (element.properties.containsKey(idColumn)) {
    		String rawId = element.properties.get(idColumn).contents.toString();
    		if (rawId != null && rawId.trim().length() > 0) {
    			idInt = Integer.valueOf(rawId.trim());
    		}
    	}

    	// Check per-parent prefetch cache first (remove on hit so deferred retries re-query clean state)
    	if (targetUUID != null) {
    		Map<String, PO> byUUID = ctx.prefetchedPOByUUID.get(tableName);
    		if (byUUID != null) {
    			PO cached = byUUID.remove(targetUUID);
    			if (cached != null) {
    				if (cached.get_ID() > 0) {
    					Map<Integer, PO> byID = ctx.prefetchedPOByID.get(tableName);
    					if (byID != null)
    						byID.remove(Integer.valueOf(cached.get_ID()));
    				}
    				if (cached.getAD_Client_ID() > 0 && cached.getAD_Client_ID() != Env.getAD_Client_ID(ctx.ctx)) {
    					String newTargetUUID = Util.generateUUIDv7().toString();
    					updateUUIDMap(ctx, tableName, uuid, newTargetUUID);
    					return null;
    				}
    				return (T) cached;
    			}
    		}
    	}
    	if (targetUUID == null && idInt != null) {
    		Map<Integer, PO> byID = ctx.prefetchedPOByID.get(tableName);
    		if (byID != null) {
    			PO cached = byID.remove(idInt);
    			if (cached != null) {
    				String uu = cached.get_ValueAsString(uuidColumn);
    				if (!Util.isEmpty(uu)) {
    					Map<String, PO> byUUID = ctx.prefetchedPOByUUID.get(tableName);
    					if (byUUID != null)
    						byUUID.remove(uu);
    				}
    				if (cached.getAD_Client_ID() > 0 && cached.getAD_Client_ID() != Env.getAD_Client_ID(ctx.ctx)) {
    					throw new IllegalStateException("2Pack cannot update/access record that belongs to another tenant. TableName="+cached.get_TableName()
    						+", Record_ID="+cached.get_ID() + ", AD_Client_ID="+cached.getAD_Client_ID()+" Context AD_Client_ID="+Env.getAD_Client_ID(ctx.ctx));
    				}
    				return (T) cached;
    			}
    		}
    	}

    	// Combined single query when both UUID and ID are present
    	if (targetUUID != null && idInt != null) {
    		List<T> matches;
    		try {
    			PO.setCrossTenantSafe();
    			matches = new Query(ctx.ctx, tableName, uuidColumn + "=? OR " + idColumn + "=?", getTrxName(ctx))
    					.setParameters(targetUUID, idInt)
    					.list();
    		} finally {
    			PO.clearCrossTenantSafe();
    		}
    		T uuidMatch = null;
    		T idMatch = null;
    		for (T m : matches) {
    			if (targetUUID.equals(m.get_ValueAsString(uuidColumn)))
    				uuidMatch = m;
    			if (m.get_ID() == idInt.intValue())
    				idMatch = m;
    		}
    		if (uuidMatch != null) {
    			if (uuidMatch.getAD_Client_ID() > 0 && uuidMatch.getAD_Client_ID() != Env.getAD_Client_ID(ctx.ctx)) {
    				targetUUID = Util.generateUUIDv7().toString();
    				updateUUIDMap(ctx, tableName, uuid, targetUUID);
    				return null;
    			}
    			return uuidMatch;
    		}
    		if (idMatch != null) {
    			if (idMatch.getAD_Client_ID() > 0 && idMatch.getAD_Client_ID() != Env.getAD_Client_ID(ctx.ctx)) {
    				throw new IllegalStateException("2Pack cannot update/access record that belongs to another tenant. TableName="+idMatch.get_TableName()
    					+", Record_ID="+idMatch.get_ID() + ", AD_Client_ID="+idMatch.getAD_Client_ID()+" Context AD_Client_ID="+Env.getAD_Client_ID(ctx.ctx));
    			}
    			Map<Integer, PO> byID = ctx.prefetchedPOByID.get(tableName);
    			if (byID != null)
    				byID.remove(idInt);
    			String matchedUU = idMatch.get_ValueAsString(uuidColumn);
    			if (!Util.isEmpty(matchedUU)) {
    				Map<String, PO> byUUID = ctx.prefetchedPOByUUID.get(tableName);
    				if (byUUID != null)
    					byUUID.remove(matchedUU);
    			}
    			return idMatch;
    		}
    		return null;
    	}

    	if (targetUUID != null) {
    		Query query = new Query(ctx.ctx, tableName, uuidColumn+"=?", getTrxName(ctx));
    		/* Is possible to read here from source tenant to create in a new tenant, so safe to allow reading
    		 * writing in wrong tenant is controlled later */
    		try {
    			PO.setCrossTenantSafe();
    			po = query.setParameters(targetUUID).firstOnly();
    		} finally {
    			PO.clearCrossTenantSafe();
    		}
    		if (po != null && po.getAD_Client_ID() > 0) {
    			if (po.getAD_Client_ID() > 0 && po.getAD_Client_ID() != Env.getAD_Client_ID(ctx.ctx)) {
    				targetUUID = Util.generateUUIDv7().toString();
    				updateUUIDMap(ctx, tableName, uuid, targetUUID);
    				return null;
    			}
    		}
    	} else if (idInt != null) {
    		Query query = new Query(ctx.ctx, tableName, idColumn+"=?", getTrxName(ctx));
    		/* Allow reading from a different tenant to show user a clearer error message below
    		 * This is, instead of "Cross tenant PO reading request" the user will see a message
    		 * "2Pack cannot update/access record that belongs to another tenant" which is more explanatory */
    		try {
    			PO.setCrossTenantSafe();
    			po = query.setParameters(idInt).firstOnly();
    		} finally {
    			PO.clearCrossTenantSafe();
    		}
    		if (po != null && po.getAD_Client_ID() > 0) {
    			if (po.getAD_Client_ID() != Env.getAD_Client_ID(ctx.ctx)) {
    				throw new IllegalStateException("2Pack cannot update/access record that belongs to another tenant. TableName="+po.get_TableName()
    					+", Record_ID="+po.get_ID() + ", AD_Client_ID="+po.getAD_Client_ID()+" Context AD_Client_ID="+Env.getAD_Client_ID(ctx.ctx));
    			}
    		}
    	}
    	return po;
    }
    
    /**
     * Get current transaction name
     * @param ctx
     * @return transaction name
     */
    private static String getTrxName(PIPOContext ctx) {
    	return ctx.trx != null ? ctx.trx.getTrxName() : null;
    }
}

-- IDEMPIERE-7190 Cost history lookup by account date: indexes
SELECT register_migration_script('202612090849_IDEMPIERE-7190.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 9, 2026, 8:49:33 AM CET
INSERT INTO AD_TableIndex (AD_Client_ID,AD_Org_ID,AD_TableIndex_ID,AD_TableIndex_UU,Created,CreatedBy,EntityType,IsActive,Name,Updated,UpdatedBy,AD_Table_ID,IsCreateConstraint,IsUnique,Processing,TableIndexDrop,IsKey) VALUES (0,0,201330,'01a259c7-738b-792e-acf3-d7e5e7f70dc1',TO_TIMESTAMP('2026-12-09 08:49:32','YYYY-MM-DD HH24:MI:SS'),100,'D','Y','m_costhistory_product_hist_idx',TO_TIMESTAMP('2026-12-09 08:49:32','YYYY-MM-DD HH24:MI:SS'),100,200001,'N','N','N','N','N')
;

-- Dec 9, 2026, 8:49:48 AM CET
INSERT INTO AD_IndexColumn (AD_Client_ID,AD_Org_ID,AD_IndexColumn_ID,AD_IndexColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_Column_ID,AD_TableIndex_ID,SeqNo) VALUES (0,0,201848,'01a259c7-ad66-7d51-b78b-5f7cddf0f088',TO_TIMESTAMP('2026-12-09 08:49:47','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-09 08:49:47','YYYY-MM-DD HH24:MI:SS'),100,215688,201330,10)
;

-- Dec 9, 2026, 8:49:55 AM CET
INSERT INTO AD_IndexColumn (AD_Client_ID,AD_Org_ID,AD_IndexColumn_ID,AD_IndexColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_Column_ID,AD_TableIndex_ID,SeqNo) VALUES (0,0,201849,'01a259c7-cb4c-7e2e-9637-c4fea48c8a3b',TO_TIMESTAMP('2026-12-09 08:49:55','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-09 08:49:55','YYYY-MM-DD HH24:MI:SS'),100,200021,201330,20)
;

-- Dec 9, 2026, 8:50:06 AM CET
INSERT INTO AD_IndexColumn (AD_Client_ID,AD_Org_ID,AD_IndexColumn_ID,AD_IndexColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_Column_ID,AD_TableIndex_ID,SeqNo) VALUES (0,0,201850,'01a259c7-f4e8-7e02-989e-594e68a93076',TO_TIMESTAMP('2026-12-09 08:50:06','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-09 08:50:06','YYYY-MM-DD HH24:MI:SS'),100,200031,201330,30)
;

-- Dec 9, 2026, 8:50:13 AM CET
INSERT INTO AD_IndexColumn (AD_Client_ID,AD_Org_ID,AD_IndexColumn_ID,AD_IndexColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_Column_ID,AD_TableIndex_ID,SeqNo) VALUES (0,0,201851,'01a259c8-1283-7c8c-9b11-cd68f50b6b54',TO_TIMESTAMP('2026-12-09 08:50:13','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-09 08:50:13','YYYY-MM-DD HH24:MI:SS'),100,200025,201330,40)
;

-- Dec 9, 2026, 8:50:30 AM CET
INSERT INTO AD_IndexColumn (AD_Client_ID,AD_Org_ID,AD_IndexColumn_ID,AD_IndexColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_Column_ID,AD_TableIndex_ID,SeqNo) VALUES (0,0,201852,'01a259c8-53fd-7d61-bdb5-347e2f54c719',TO_TIMESTAMP('2026-12-09 08:50:30','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-09 08:50:30','YYYY-MM-DD HH24:MI:SS'),100,200028,201330,50)
;

-- Dec 9, 2026, 8:50:54 AM CET
INSERT INTO AD_TableIndex (AD_Client_ID,AD_Org_ID,AD_TableIndex_ID,AD_TableIndex_UU,Created,CreatedBy,EntityType,IsActive,Name,Updated,UpdatedBy,AD_Table_ID,IsCreateConstraint,IsUnique,Processing,TableIndexDrop,IsKey) VALUES (0,0,201331,'01a259c8-afe4-710f-8459-256224814f63',TO_TIMESTAMP('2026-12-09 08:50:53','YYYY-MM-DD HH24:MI:SS'),100,'D','Y','m_costhistory_product_date_idx',TO_TIMESTAMP('2026-12-09 08:50:53','YYYY-MM-DD HH24:MI:SS'),100,200001,'N','N','N','N','N')
;

-- Dec 9, 2026, 8:51:07 AM CET
INSERT INTO AD_IndexColumn (AD_Client_ID,AD_Org_ID,AD_IndexColumn_ID,AD_IndexColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_Column_ID,AD_TableIndex_ID,SeqNo) VALUES (0,0,201853,'01a259c8-e4f0-70b4-b49e-913adce49e60',TO_TIMESTAMP('2026-12-09 08:51:07','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-09 08:51:07','YYYY-MM-DD HH24:MI:SS'),100,215688,201331,10)
;

-- Dec 9, 2026, 8:51:13 AM CET
INSERT INTO AD_IndexColumn (AD_Client_ID,AD_Org_ID,AD_IndexColumn_ID,AD_IndexColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_Column_ID,AD_TableIndex_ID,SeqNo) VALUES (0,0,201854,'01a259c8-fadf-795a-99de-9069104c4998',TO_TIMESTAMP('2026-12-09 08:51:13','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-09 08:51:13','YYYY-MM-DD HH24:MI:SS'),100,200021,201331,20)
;

-- Dec 9, 2026, 8:51:20 AM CET
INSERT INTO AD_IndexColumn (AD_Client_ID,AD_Org_ID,AD_IndexColumn_ID,AD_IndexColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_Column_ID,AD_TableIndex_ID,SeqNo) VALUES (0,0,201855,'01a259c9-1617-7cc8-ad30-55b888fe670c',TO_TIMESTAMP('2026-12-09 08:51:20','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-09 08:51:20','YYYY-MM-DD HH24:MI:SS'),100,200031,201331,30)
;

-- Dec 9, 2026, 8:51:27 AM CET
INSERT INTO AD_IndexColumn (AD_Client_ID,AD_Org_ID,AD_IndexColumn_ID,AD_IndexColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_Column_ID,AD_TableIndex_ID,SeqNo) VALUES (0,0,201856,'01a259c9-3373-7487-a5fb-de2bf2a031d2',TO_TIMESTAMP('2026-12-09 08:51:27','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-09 08:51:27','YYYY-MM-DD HH24:MI:SS'),100,200025,201331,40)
;

-- Dec 9, 2026, 8:51:34 AM CET
INSERT INTO AD_IndexColumn (AD_Client_ID,AD_Org_ID,AD_IndexColumn_ID,AD_IndexColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_Column_ID,AD_TableIndex_ID,SeqNo) VALUES (0,0,201857,'01a259c9-4f3e-75ef-a3c2-53919b58e8c0',TO_TIMESTAMP('2026-12-09 08:51:34','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-09 08:51:34','YYYY-MM-DD HH24:MI:SS'),100,216622,201331,50)
;

-- Dec 9, 2026, 8:51:43 AM CET
CREATE INDEX m_costhistory_product_hist_idx ON M_CostHistory (M_Product_ID,AD_Org_ID,M_CostType_ID,M_AttributeSetInstance_ID,M_CostHistory_ID)
;

-- Dec 9, 2026, 8:51:49 AM CET
CREATE INDEX m_costhistory_product_date_idx ON M_CostHistory (M_Product_ID,AD_Org_ID,M_CostType_ID,M_AttributeSetInstance_ID,DateAcct)
;


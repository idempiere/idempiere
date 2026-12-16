-- IDEMPIERE-7244
SELECT register_migration_script('202612040815_IDEMPIERE-7244.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 4, 2026, 8:15:24 AM BRT
INSERT INTO AD_Reference (AD_Reference_ID,Name,Description,ValidationType,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,EntityType,IsOrderByValue,AD_Reference_UU,ShowInactive) VALUES (200290,'Chosen Multiple Selection Search Editable','Multiple selection through an Info Window with editable columns. Value format: ID[Column:Value,...];ID','D',0,0,'Y',TO_TIMESTAMP('2026-12-04 08:15:23','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-04 08:15:23','YYYY-MM-DD HH24:MI:SS'),100,'D','N','01a240c4-1e7c-74da-b79c-459c16aa2c2c','N')
;


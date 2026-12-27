-- IDEMPIERE-7276 Add OSGi console commands, startup provisioning, and mandatory SHA-256 verification to Extension Manager
SELECT register_migration_script('202612270654_IDEMPIERE-7276.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 27, 2026, 6:54:45 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Bundle {0} is missing a required SHA-256 hash',0,0,'Y',TO_TIMESTAMP('2026-12-27 06:54:44','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-27 06:54:44','YYYY-MM-DD HH24:MI:SS'),100,201269,'BundleMissingSHA256','D','01a2b490-4b52-7fa6-a291-dd4f445c2872')
;

-- Dec 27, 2026, 6:54:50 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Bundle {0} has an invalid SHA-256 hash: {1}',0,0,'Y',TO_TIMESTAMP('2026-12-27 06:54:49','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-27 06:54:49','YYYY-MM-DD HH24:MI:SS'),100,201270,'BundleInvalidSHA256','D','01a2b490-5fa6-76d3-9b07-331e82e59f0e')
;


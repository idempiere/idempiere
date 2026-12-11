-- IDEMPIERE-7255 MProduction.isBom doesn't check if the BOM is verified
SELECT register_migration_script('202612101743_IDEMPIERE-7255.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 10, 2026, 5:43:05 PM CET
INSERT INTO AD_Message (MsgType,MsgText,MsgTip,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','The end product on the production line has problems.','Please check that it is a BOM, it has been verified, it has a Master and Current Active BOM, and the BOM has components.',0,0,'Y',TO_TIMESTAMP('2026-12-10 17:43:05','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-10 17:43:05','YYYY-MM-DD HH24:MI:SS'),100,201080,'InvalidEndProductInProductionLine','D','01a260d6-4798-7bfb-b884-c3fe1988bce5')
;


-- IDEMPIERE-7097 Workflow Editor rendering and interaction overhaul
SELECT register_migration_script('202612251704_IDEMPIERE-7097.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 25, 2026, 5:04:27 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Auto layout',0,0,'Y',TO_TIMESTAMP('2026-12-25 17:04:26','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-25 17:04:26','YYYY-MM-DD HH24:MI:SS'),100,201267,'WFAutoLayout','D','01a2ac71-c5e8-7705-9675-8cd782435d11')
;

-- Dec 25, 2026, 5:04:34 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Automatically arrange all editable nodes? This will overwrite their saved positions.',0,0,'Y',TO_TIMESTAMP('2026-12-25 17:04:33','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-25 17:04:33','YYYY-MM-DD HH24:MI:SS'),100,201268,'WFAutoLayoutConfirm','D','01a2ac71-e383-76f0-b278-88fe5ef65a61')
;


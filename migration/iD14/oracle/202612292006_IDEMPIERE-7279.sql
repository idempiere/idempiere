-- IDEMPIERE-7279 Customizable keyboard shortcuts and Keylistener upgrade with scoped action dispatching
SELECT register_migration_script('202612292006_IDEMPIERE-7279.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 29, 2026, 8:06:13 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Modern (Ctrl)',0,0,'Y',TO_TIMESTAMP('2026-12-29 20:06:12','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 20:06:12','YYYY-MM-DD HH24:MI:SS'),100,201297,'Shortcut_PresetModern','D','01a2c1b1-a121-78d6-97c7-70aa0a1788cd')
;

-- Dec 29, 2026, 8:06:22 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','My Preferences',0,0,'Y',TO_TIMESTAMP('2026-12-29 20:06:22','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 20:06:22','YYYY-MM-DD HH24:MI:SS'),100,201298,'Shortcut_ScopeUser','D','01a2c1b1-c54a-71ff-846a-108f71479497')
;

-- Dec 29, 2026, 8:06:34 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Tenant Default',0,0,'Y',TO_TIMESTAMP('2026-12-29 20:06:33','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 20:06:33','YYYY-MM-DD HH24:MI:SS'),100,201299,'Shortcut_ScopeTenant','D','01a2c1b1-f27c-72a8-bef6-65daead7dad6')
;

-- Dec 29, 2026, 8:06:47 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','System Default',0,0,'Y',TO_TIMESTAMP('2026-12-29 20:06:46','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 20:06:46','YYYY-MM-DD HH24:MI:SS'),100,201300,'Shortcut_ScopeSystem','D','01a2c1b2-241a-72f9-ab45-743662fdfe7e')
;

-- Dec 29, 2026, 8:06:54 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Scope',0,0,'Y',TO_TIMESTAMP('2026-12-29 20:06:53','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 20:06:53','YYYY-MM-DD HH24:MI:SS'),100,201301,'Shortcut_Scope','D','01a2c1b2-414d-7ea9-abb4-9f60097bf593')
;

-- Dec 29, 2026, 8:07:03 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Clear',0,0,'Y',TO_TIMESTAMP('2026-12-29 20:07:03','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 20:07:03','YYYY-MM-DD HH24:MI:SS'),100,201302,'Shortcut_Clear','D','01a2c1b2-65b1-7c14-8b0c-015537371019')
;


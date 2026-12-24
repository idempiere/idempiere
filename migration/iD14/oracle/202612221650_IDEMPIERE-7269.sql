-- IDEMPIERE-7269 Interactive Info Window Builder for creating and editing Info Windows with live preview
SELECT register_migration_script('202612221650_IDEMPIERE-7269.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 22, 2026, 4:50:23 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Current raw FROM clause cannot be represented in guided mode. Keep editing in Raw SQL mode or adjust the FROM clause first.',0,0,'Y',TO_TIMESTAMP('2026-12-22 16:50:22','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 16:50:22','YYYY-MM-DD HH24:MI:SS'),100,201257,'InfoWindowBuilder_CannotAddJoinToRawFrom','D','01a29cf1-d15c-78aa-b9fb-d290d405f365')
;

-- Dec 22, 2026, 4:50:28 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Replace all existing configured columns with Smart Defaults?',0,0,'Y',TO_TIMESTAMP('2026-12-22 16:50:27','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 16:50:27','YYYY-MM-DD HH24:MI:SS'),100,201258,'InfoWindowBuilder_ConfirmReplaceColumns','D','01a29cf1-e5df-781f-9c93-e7b4cfbb4077')
;

-- Dec 22, 2026, 4:50:33 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Empty inherits base value',0,0,'Y',TO_TIMESTAMP('2026-12-22 16:50:32','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 16:50:32','YYYY-MM-DD HH24:MI:SS'),100,201259,'InfoWindowBuilder_EmptyInheritsBase','D','01a29cf1-f8c1-7291-8af1-9193f1e31bcf')
;


-- IDEMPIERE-7253 Add searchable record switcher popup to AD Window breadcrumb
SELECT register_migration_script('202612151122_IDEMPIERE-7253.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 10, 2026, 2:18:20 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Jump to record or #row...',0,0,'Y',TO_TIMESTAMP('2026-12-10 14:18:20','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-10 14:18:20','YYYY-MM-DD HH24:MI:SS'),100,201076,'JumpToRecordPlaceholder','D','01a25e9a-4ede-767e-a916-435a094127b4')
;

-- Dec 10, 2026, 2:19:13 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Showing {0} of {1}',0,0,'Y',TO_TIMESTAMP('2026-12-10 14:19:12','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-10 14:19:12','YYYY-MM-DD HH24:MI:SS'),100,201077,'RecordSwitcherShowing','D','01a25e9b-1c56-7543-83e9-71afe8c2ccc6')
;

-- Dec 15, 2026, 11:22:17 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Jump to Record',0,0,'Y',TO_TIMESTAMP('2026-12-15 11:22:16','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 11:22:16','YYYY-MM-DD HH24:MI:SS'),100,201107,'JumpToRecord','D','01a277b8-ec94-73da-a47d-d6d368f5fda6')
;


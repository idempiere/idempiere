-- IDEMPIERE-7257 Add unified, searchable UI Settings and Customization Center in ZK Web UI
SELECT register_migration_script('202612171611_IDEMPIERE-7257.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 17, 2026, 4:11:50 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Info Window #{0}',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:11:50','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:11:50','YYYY-MM-DD HH24:MI:SS'),100,201177,'UISettings_FallbackInfoWindowTitle','D','01a2830e-bcff-72ae-8f6f-601ad82bc350')
;

-- Dec 17, 2026, 4:12:05 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Report #{0}',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:04','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:04','YYYY-MM-DD HH24:MI:SS'),100,201178,'UISettings_FallbackReportTitle','D','01a2830e-f700-7679-84dc-4801f3533c06')
;

-- Dec 17, 2026, 4:12:06 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Process #{0}',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:05','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:05','YYYY-MM-DD HH24:MI:SS'),100,201179,'UISettings_FallbackProcessTitle','D','01a2830e-f9ba-7516-8b7c-fb15e137158f')
;

-- Dec 17, 2026, 4:12:07 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Form #{0}',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:06','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:06','YYYY-MM-DD HH24:MI:SS'),100,201180,'UISettings_FallbackFormTitle','D','01a2830e-fc62-754c-abcd-aaba1b005f7d')
;

-- Dec 17, 2026, 4:12:24 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','ACTIVE WINDOW',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:23','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:23','YYYY-MM-DD HH24:MI:SS'),100,201181,'UISettings_ActiveWindow','D','01a2830f-403c-762e-a0a4-de445832ca53')
;

-- Dec 17, 2026, 4:12:25 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','ACTIVE INFO WINDOW',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:24','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:24','YYYY-MM-DD HH24:MI:SS'),100,201182,'UISettings_ActiveInfoWindow','D','01a2830f-4369-7ded-8c55-7827f24fcd84')
;

-- Dec 17, 2026, 4:12:26 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','ACTIVE PROCESS',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:25','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:25','YYYY-MM-DD HH24:MI:SS'),100,201183,'UISettings_ActiveProcess','D','01a2830f-469a-7033-9e6a-4341f98fa993')
;

-- Dec 17, 2026, 4:12:26 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','ACTIVE REPORT',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:26','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:26','YYYY-MM-DD HH24:MI:SS'),100,201184,'UISettings_ActiveReport','D','01a2830f-49c1-7622-923b-df8065b0f0da')
;

-- Dec 17, 2026, 4:12:27 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','ACTIVE FORM',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:26','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:26','YYYY-MM-DD HH24:MI:SS'),100,201185,'UISettings_ActiveForm','D','01a2830f-4ca1-75ff-893d-ed727f352461')
;

-- Dec 17, 2026, 4:12:41 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Customize Window',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:40','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:40','YYYY-MM-DD HH24:MI:SS'),100,201186,'UISettings_CustomizeWindow','D','01a2830f-8127-7353-a8c0-d506d60a7417')
;

-- Dec 17, 2026, 4:12:41 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Customize Info Window',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:41','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:41','YYYY-MM-DD HH24:MI:SS'),100,201187,'UISettings_CustomizeInfoWindow','D','01a2830f-83d1-77a0-8837-d3450ab7f52b')
;

-- Dec 17, 2026, 4:12:42 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Customize Process',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:41','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:41','YYYY-MM-DD HH24:MI:SS'),100,201188,'UISettings_CustomizeProcess','D','01a2830f-869e-7d89-96e8-18cfea9e16de')
;

-- Dec 17, 2026, 4:12:43 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Customize Report',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:42','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:42','YYYY-MM-DD HH24:MI:SS'),100,201189,'UISettings_CustomizeReport','D','01a2830f-8988-77dc-8c74-91fd5a903593')
;

-- Dec 17, 2026, 4:12:56 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Customize Form',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:55','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:55','YYYY-MM-DD HH24:MI:SS'),100,201190,'UISettings_CustomizeForm','D','01a2830f-bb88-7a4b-8272-91c6707faa88')
;

-- Dec 17, 2026, 4:12:56 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Toolbar Restrictions',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:56','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:56','YYYY-MM-DD HH24:MI:SS'),100,201191,'UISettings_ToolbarRestrictions','D','01a2830f-be4d-7d9b-897d-18abb59a8c9c')
;

-- Dec 17, 2026, 4:12:57 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','My Grid Layouts',0,0,'Y',TO_TIMESTAMP('2026-12-17 16:12:56','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-17 16:12:56','YYYY-MM-DD HH24:MI:SS'),100,201192,'UISettings_MyGridLayouts','D','01a2830f-c0f5-7938-b61d-abd1d701dfd9')
;


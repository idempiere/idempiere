-- IDEMPIERE-7269 Interactive Info Window Builder for creating and editing Info Windows with live preview
SELECT register_migration_script('202612220544_IDEMPIERE-7269.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 22, 2026, 5:44:43 AM MYT
INSERT INTO AD_Form (AD_Form_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,Name,Description,Classname,AccessLevel,EntityType,IsBetaFunctionality,AD_Form_UU) VALUES (200022,0,0,'Y',TO_TIMESTAMP('2026-12-22 05:44:42','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:44:42','YYYY-MM-DD HH24:MI:SS'),100,'Info Window Builder','Visual wizard and editor to create and customize Info Windows','org.adempiere.webui.apps.form.WInfoWindowBuilder','6','D','N','01a29a90-62f8-7804-b281-50ec1b3886da')
;

-- Dec 22, 2026, 5:44:53 AM MYT
INSERT INTO AD_Process (AD_Process_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,Name,Description,IsReport,Value,IsDirectPrint,AccessLevel,EntityType,Statistic_Count,Statistic_Seconds,IsBetaFunctionality,ShowHelp,AD_Form_ID,CopyFromProcess,AD_Process_UU,AllowMultipleExecution) VALUES (200175,0,0,'Y',TO_TIMESTAMP('2026-12-22 05:44:52','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:44:52','YYYY-MM-DD HH24:MI:SS'),100,'Info Window Builder','Open the interactive Info Window Builder','N','AD_InfoWindow_Builder','N','6','D',0,0,'N','Y',200022,'N','01a29a90-8900-7a4d-9eaf-ef9827f21121','P')
;

-- Dec 22, 2026, 5:44:54 AM MYT
INSERT INTO AD_Menu (AD_Menu_ID,Name,Description,Action,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsSummary,IsSOTrx,AD_Form_ID,IsReadOnly,EntityType,IsCentrallyMaintained,AD_Menu_UU) VALUES (200257,'Info Window Builder','Visual wizard and editor to create and customize Info Windows','X',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:44:53','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:44:53','YYYY-MM-DD HH24:MI:SS'),100,'N','N',200022,'N','D','N','01a29a90-8bfe-7f3b-830f-f9ecc1faa44f')
;

-- Dec 22, 2026, 5:44:54 AM MYT
INSERT INTO AD_TreeNodeMM (AD_Client_ID,AD_Org_ID, IsActive,Created,CreatedBy,Updated,UpdatedBy, AD_Tree_ID, Node_ID, Parent_ID, SeqNo, AD_TreeNodeMM_UU) SELECT t.AD_Client_ID, 0, 'Y', getDate(), 100, getDate(), 100,t.AD_Tree_ID, 200257, 0, 999, Generate_UUID() FROM AD_Tree t WHERE t.AD_Client_ID=0 AND t.IsActive='Y' AND t.IsAllNodes='Y' AND t.TreeType='MM' AND NOT EXISTS (SELECT * FROM AD_TreeNodeMM e WHERE e.AD_Tree_ID=t.AD_Tree_ID AND Node_ID=200257)
;

-- Dec 22, 2026, 5:45:09 AM MYT
INSERT INTO AD_ToolBarButton (AD_Client_ID,AD_Org_ID,Created,CreatedBy,ComponentName,IsActive,AD_ToolBarButton_ID,Name,Updated,UpdatedBy,IsCustomization,KeyStroke_KeyCode,KeyStroke_Modifiers,AD_ToolBarButton_UU,Action,AD_Tab_ID,AD_Process_ID,SeqNo,IsAdvancedButton,IsAddSeparator,EntityType,IsShowMore) VALUES (0,0,TO_TIMESTAMP('2026-12-22 05:45:08','YYYY-MM-DD HH24:MI:SS'),100,'InfoWindowBuilder','Y',200143,'Info Window Builder',TO_TIMESTAMP('2026-12-22 05:45:08','YYYY-MM-DD HH24:MI:SS'),100,'N',0,0,'01a29a90-c6f1-7862-b181-59b262062106','W',842,200175,20,'N','N','D','N')
;

-- Dec 22, 2026, 5:45:09 AM MYT
INSERT INTO AD_ToolBarButton (AD_Client_ID,AD_Org_ID,Created,CreatedBy,ComponentName,IsActive,AD_ToolBarButton_ID,Name,Updated,UpdatedBy,IsCustomization,KeyStroke_KeyCode,KeyStroke_Modifiers,AD_ToolBarButton_UU,Action,AD_Tab_ID,AD_Process_ID,SeqNo,IsAdvancedButton,IsAddSeparator,EntityType,IsShowMore) VALUES (0,0,TO_TIMESTAMP('2026-12-22 05:45:09','YYYY-MM-DD HH24:MI:SS'),100,'InfoWindowBuilder','Y',200144,'Info Window Builder',TO_TIMESTAMP('2026-12-22 05:45:09','YYYY-MM-DD HH24:MI:SS'),100,'N',0,0,'01a29a90-c975-7893-8262-6314a9d8bd4b','W',100,200175,50,'N','N','D','N')
;

-- Dec 22, 2026, 7:02:06 AM MYT
INSERT INTO AD_ToolBarButton (AD_Client_ID,AD_Org_ID,Created,CreatedBy,ComponentName,IsActive,AD_ToolBarButton_ID,Name,Updated,UpdatedBy,IsCustomization,KeyStroke_KeyCode,KeyStroke_Modifiers,AD_ToolBarButton_UU,Action,AD_Tab_ID,AD_Process_ID,SeqNo,IsAdvancedButton,IsAddSeparator,EntityType,IsShowMore) VALUES (0,0,TO_TIMESTAMP('2026-12-22 07:02:05','YYYY-MM-DD HH24:MI:SS'),100,'InfoWindowBuilder','Y',200145,'Info Window Builder',TO_TIMESTAMP('2026-12-22 07:02:05','YYYY-MM-DD HH24:MI:SS'),100,'N',0,0,'01a29ad7-3a2a-7d79-9f22-bf6a176acd05','W',200280,200175,20,'N','N','D','N')
;

-- Dec 22, 2026, 5:45:42 AM MYT
UPDATE AD_TreeNodeMM SET Parent_ID=153,Updated=TO_TIMESTAMP('2026-12-22 05:45:42','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Tree_ID=10 AND Node_ID=200257
;

-- Dec 22, 2026, 5:45:42 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','New Info Window',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:45:42','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:45:42','YYYY-MM-DD HH24:MI:SS'),100,201193,'InfoWindowBuilder_New','D','01a29a91-4a87-7c5f-92a5-11b3ceaeacb9')
;

-- Dec 22, 2026, 5:45:43 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Open Existing:',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:45:42','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:45:42','YYYY-MM-DD HH24:MI:SS'),100,201194,'InfoWindowBuilder_OpenExisting','D','01a29a91-4d53-7d72-bd46-df86af2f8eb1')
;

-- Dec 22, 2026, 5:45:44 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Select an existing Info Window to edit...',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:45:43','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:45:43','YYYY-MM-DD HH24:MI:SS'),100,201195,'InfoWindowBuilder_SelectExisting','D','01a29a91-4fbf-772c-a9b3-ec9b8ba5b989')
;

-- Dec 22, 2026, 5:45:44 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Basics & Data Source',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:45:44','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:45:44','YYYY-MM-DD HH24:MI:SS'),100,201196,'InfoWindowBuilder_Step1','D','01a29a91-522a-7023-9e91-b122c3fc6ba0')
;

-- Dec 22, 2026, 5:45:45 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Columns & Criteria',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:45:44','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:45:44','YYYY-MM-DD HH24:MI:SS'),100,201197,'InfoWindowBuilder_Step2','D','01a29a91-54f0-7631-b365-40df50f5f450')
;

-- Dec 22, 2026, 5:45:46 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Options & Extras',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:45:45','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:45:45','YYYY-MM-DD HH24:MI:SS'),100,201198,'InfoWindowBuilder_Step3','D','01a29a91-57b8-791f-8519-e589ea214c01')
;

-- Dec 22, 2026, 5:45:46 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Live Preview & Save',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:45:46','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:45:46','YYYY-MM-DD HH24:MI:SS'),100,201199,'InfoWindowBuilder_Step4','D','01a29a91-5a2a-7b4d-b70e-6b3cca1d23e8')
;

-- Dec 22, 2026, 5:45:47 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Validate SQL',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:45:46','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:45:46','YYYY-MM-DD HH24:MI:SS'),100,201200,'InfoWindowBuilder_ValidateSql','D','01a29a91-5cf5-7c28-afbb-82682fe89154')
;

-- Dec 22, 2026, 5:45:48 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Save & Open',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:45:47','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:45:47','YYYY-MM-DD HH24:MI:SS'),100,201201,'InfoWindowBuilder_SaveAndOpen','D','01a29a91-5f62-755d-b4c7-a8036a738633')
;

-- Dec 22, 2026, 5:45:48 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Please select a primary Table first.',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:45:48','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:45:48','YYYY-MM-DD HH24:MI:SS'),100,201202,'InfoWindowBuilder_SelectTableFirst','D','01a29a91-61d4-733a-8ba8-dbe200ff0648')
;

-- Dec 22, 2026, 5:45:49 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Basic Details',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:45:48','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:45:48','YYYY-MM-DD HH24:MI:SS'),100,201203,'InfoWindowBuilder_BasicDetails','D','01a29a91-6460-749c-abab-805792bc13b5')
;

-- Dec 22, 2026, 5:45:50 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Primary Alias',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:45:49','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:45:49','YYYY-MM-DD HH24:MI:SS'),100,201204,'InfoWindowBuilder_PrimaryAlias','D','01a29a91-66d1-7653-b6b5-dde17f35decf')
;

-- Dec 22, 2026, 5:46:29 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Guided Table & Foreign-Key Join Builder',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:28','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:28','YYYY-MM-DD HH24:MI:SS'),100,201205,'InfoWindowBuilder_JoinBuilder','D','01a29a91-ffb7-74ae-a5b5-0cfe4a7d0b5c')
;

-- Dec 22, 2026, 5:46:29 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Select a suggested FK join...',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:29','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:29','YYYY-MM-DD HH24:MI:SS'),100,201206,'InfoWindowBuilder_SuggestedJoins','D','01a29a92-0221-7fc6-9465-66d0c57dbe5e')
;

-- Dec 22, 2026, 5:46:30 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Add FK Join',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:29','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:29','YYYY-MM-DD HH24:MI:SS'),100,201207,'InfoWindowBuilder_AddFkJoin','D','01a29a92-0497-7986-a4af-da81ce8ad9d8')
;

-- Dec 22, 2026, 5:46:31 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Add Custom Join',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:30','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:30','YYYY-MM-DD HH24:MI:SS'),100,201208,'InfoWindowBuilder_AddCustomJoin','D','01a29a92-070b-7f37-a1ff-b3408fe9ece7')
;

-- Dec 22, 2026, 5:46:31 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Join Type',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:31','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:31','YYYY-MM-DD HH24:MI:SS'),100,201209,'InfoWindowBuilder_JoinType','D','01a29a92-09be-736b-88c5-3023c8978ddb')
;

-- Dec 22, 2026, 5:46:32 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Alias',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:31','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:31','YYYY-MM-DD HH24:MI:SS'),100,201210,'InfoWindowBuilder_Alias','D','01a29a92-0c86-7c05-92cc-f1b67d184cc5')
;

-- Dec 22, 2026, 5:46:33 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','ON Condition',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:32','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:32','YYYY-MM-DD HH24:MI:SS'),100,201211,'InfoWindowBuilder_OnCondition','D','01a29a92-0ef5-7039-af5f-7c423f36d2e5')
;

-- Dec 22, 2026, 5:46:33 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','SQL Clauses',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:33','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:33','YYYY-MM-DD HH24:MI:SS'),100,201212,'InfoWindowBuilder_SqlClauses','D','01a29a92-115c-7353-ab19-a9be00d97f5b')
;

-- Dec 22, 2026, 5:46:34 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Edit Raw SQL',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:33','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:33','YYYY-MM-DD HH24:MI:SS'),100,201213,'InfoWindowBuilder_EditRawSql','D','01a29a92-13eb-708d-b363-75ae33f19aef')
;

-- Dec 22, 2026, 5:46:34 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Sync Tables',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:34','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:34','YYYY-MM-DD HH24:MI:SS'),100,201214,'InfoWindowBuilder_SyncTables','D','01a29a92-165b-79eb-8583-ceafe6705913')
;

-- Dec 22, 2026, 5:46:35 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Available Columns',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:35','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:35','YYYY-MM-DD HH24:MI:SS'),100,201215,'InfoWindowBuilder_AvailableColumns','D','01a29a92-18ed-7a13-90ae-78d6c8b0f22c')
;

-- Dec 22, 2026, 5:46:36 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Filter columns...',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:35','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:35','YYYY-MM-DD HH24:MI:SS'),100,201216,'InfoWindowBuilder_FilterColumns','D','01a29a92-1bb9-757b-9644-5d9f60dffcd4')
;

-- Dec 22, 2026, 5:46:36 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Add Selected',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:36','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:36','YYYY-MM-DD HH24:MI:SS'),100,201217,'InfoWindowBuilder_AddSelected','D','01a29a92-1e24-745e-b33d-a0e96720fae6')
;

-- Dec 22, 2026, 5:46:37 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','+ Custom SQL',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:37','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:37','YYYY-MM-DD HH24:MI:SS'),100,201218,'InfoWindowBuilder_CustomSqlCol','D','01a29a92-20ee-79e7-bc7c-39ec5a6ee08d')
;

-- Dec 22, 2026, 5:46:38 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Smart Defaults',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:37','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:37','YYYY-MM-DD HH24:MI:SS'),100,201219,'InfoWindowBuilder_SmartDefaults','D','01a29a92-23b9-7b7b-b915-81a8df4ded15')
;

-- Dec 22, 2026, 5:46:39 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Add All',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:46:38','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:46:38','YYYY-MM-DD HH24:MI:SS'),100,201220,'InfoWindowBuilder_AddAllNonAudit','D','01a29a92-2625-7ee2-8db0-d7e551288ac4')
;

-- Dec 22, 2026, 5:47:18 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Configured Columns (drag or use arrows to reorder)',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:18','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:18','YYYY-MM-DD HH24:MI:SS'),100,201221,'InfoWindowBuilder_ConfiguredColumns','D','01a29a92-c1bb-7512-9e1d-e2bc24ca66b8')
;

-- Dec 22, 2026, 5:47:19 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Move Up',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:18','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:18','YYYY-MM-DD HH24:MI:SS'),100,201222,'InfoWindowBuilder_MoveUp','D','01a29a92-c427-79c4-8d78-af9d96cafc6b')
;

-- Dec 22, 2026, 5:47:20 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Move Down',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:19','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:19','YYYY-MM-DD HH24:MI:SS'),100,201223,'InfoWindowBuilder_MoveDown','D','01a29a92-c68d-7507-9c2c-3fd6895d0866')
;

-- Dec 22, 2026, 5:47:20 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Select Clause',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:20','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:20','YYYY-MM-DD HH24:MI:SS'),100,201224,'InfoWindowBuilder_SelectExpr','D','01a29a92-c955-7496-b62c-afefa484b3d4')
;

-- Dec 22, 2026, 5:47:21 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Disp',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:20','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:20','YYYY-MM-DD HH24:MI:SS'),100,201225,'InfoWindowBuilder_Disp','D','01a29a92-cbc3-77ad-986d-5d24e009cb3b')
;

-- Dec 22, 2026, 5:47:22 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Crit',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:21','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:21','YYYY-MM-DD HH24:MI:SS'),100,201226,'InfoWindowBuilder_Crit','D','01a29a92-ce88-782e-897c-62b4adf37a23')
;

-- Dec 22, 2026, 5:47:22 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Ident',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:22','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:22','YYYY-MM-DD HH24:MI:SS'),100,201227,'InfoWindowBuilder_Ident','D','01a29a92-d0fd-7a65-90b8-4513f3d32e24')
;

-- Dec 22, 2026, 5:47:23 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Range',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:22','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:22','YYYY-MM-DD HH24:MI:SS'),100,201228,'InfoWindowBuilder_Range','D','01a29a92-d3bb-738d-b8b4-064e43086bdf')
;

-- Dec 22, 2026, 5:47:24 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Sel#',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:23','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:23','YYYY-MM-DD HH24:MI:SS'),100,201229,'InfoWindowBuilder_SelSeq','D','01a29a92-d62f-7309-a7a9-a847176598e2')
;

-- Dec 22, 2026, 5:47:24 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','RO',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:24','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:24','YYYY-MM-DD HH24:MI:SS'),100,201230,'InfoWindowBuilder_RO','D','01a29a92-d8f2-7143-bda3-a02f64a28933')
;

-- Dec 22, 2026, 5:47:25 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Column Properties',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:24','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:24','YYYY-MM-DD HH24:MI:SS'),100,201231,'InfoWindowBuilder_ColumnProperties','D','01a29a92-dbbf-74ea-b38b-d30a6fc62040')
;

-- Dec 22, 2026, 5:47:26 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','All Tables',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:25','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:25','YYYY-MM-DD HH24:MI:SS'),100,201232,'InfoWindowBuilder_AllTables','D','01a29a92-de34-71fc-940b-a3e7a6805c49')
;

-- Dec 22, 2026, 5:47:26 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Select a column to edit advanced properties.',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:26','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:26','YYYY-MM-DD HH24:MI:SS'),100,201233,'InfoWindowBuilder_SelectColumnHint','D','01a29a92-e0ef-7d35-9469-4b327d646117')
;

-- Dec 22, 2026, 5:47:27 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Display & Zoom',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:26','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:26','YYYY-MM-DD HH24:MI:SS'),100,201234,'InfoWindowBuilder_TabDisplayZoom','D','01a29a92-e3bb-714e-85a1-2e1626ec36d8')
;

-- Dec 22, 2026, 5:47:28 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Processes',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:27','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:27','YYYY-MM-DD HH24:MI:SS'),100,201235,'InfoWindowBuilder_TabProcesses','D','01a29a92-e684-7511-a469-3b73365a2aea')
;

-- Dec 22, 2026, 5:47:28 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Related Info',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:47:28','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:47:28','YYYY-MM-DD HH24:MI:SS'),100,201236,'InfoWindowBuilder_TabRelated','D','01a29a92-e8f1-740c-8af3-808f2c4fad27')
;

-- Dec 22, 2026, 5:48:11 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Role Access',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:10','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:10','YYYY-MM-DD HH24:MI:SS'),100,201237,'InfoWindowBuilder_TabAccess','D','01a29a93-8f5b-748b-9dc8-b1ea9942e340')
;

-- Dec 22, 2026, 5:48:12 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Create / Maintain Application Menu Item',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:11','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:11','YYYY-MM-DD HH24:MI:SS'),100,201238,'InfoWindowBuilder_CreateMenu','D','01a29a93-91d4-7d3a-8dc7-b0adcb52bdac')
;

-- Dec 22, 2026, 5:48:12 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Menu Name',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:12','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:12','YYYY-MM-DD HH24:MI:SS'),100,201239,'InfoWindowBuilder_MenuName','D','01a29a93-9449-7851-92d2-636e6c6a7b70')
;

-- Dec 22, 2026, 5:48:13 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Parent Menu Folder',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:12','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:12','YYYY-MM-DD HH24:MI:SS'),100,201240,'InfoWindowBuilder_ParentMenuFolder','D','01a29a93-96ca-780a-aef8-3fcc1a8e0964')
;

-- Dec 22, 2026, 5:48:14 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','+ Add Process',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:13','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:13','YYYY-MM-DD HH24:MI:SS'),100,201241,'InfoWindowBuilder_AddProcess','D','01a29a93-9956-7a36-94bb-250f01480e81')
;

-- Dec 22, 2026, 5:48:14 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','+ Add Related Info',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:14','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:14','YYYY-MM-DD HH24:MI:SS'),100,201242,'InfoWindowBuilder_AddRelated','D','01a29a93-9bd1-7cc6-9d2f-dcecc4a3ea10')
;

-- Dec 22, 2026, 5:48:15 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Automatic roles (IsManual = N) receive access automatically on save. Select manual roles below to grant access:',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:14','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:14','YYYY-MM-DD HH24:MI:SS'),100,201243,'InfoWindowBuilder_ManualRolesNote','D','01a29a93-9e89-7cc5-bb86-c2cca4be850e')
;

-- Dec 22, 2026, 5:48:16 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','(Root)',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:15','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:15','YYYY-MM-DD HH24:MI:SS'),100,201244,'InfoWindowBuilder_RootMenu','D','01a29a93-a10e-7c74-9bc5-8146b1f5477e')
;

-- Dec 22, 2026, 5:48:16 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','No active manual roles found.',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:16','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:16','YYYY-MM-DD HH24:MI:SS'),100,201245,'InfoWindowBuilder_NoManualRoles','D','01a29a93-a3bd-7321-9ae9-0b0bf65aed7e')
;

-- Dec 22, 2026, 5:48:19 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Show Generated SQL',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:18','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:18','YYYY-MM-DD HH24:MI:SS'),100,201249,'InfoWindowBuilder_ShowSql','D','01a29a93-ae8d-7e2a-b2f3-5739f074c5e1')
;

-- Dec 22, 2026, 5:48:20 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Invalid SQL',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:19','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:19','YYYY-MM-DD HH24:MI:SS'),100,201250,'InfoWindowBuilder_InvalidSql','D','01a29a93-b1bd-7c96-ab70-5a053d57cb18')
;

-- Dec 22, 2026, 5:48:21 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','SQL Valid',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:20','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:20','YYYY-MM-DD HH24:MI:SS'),100,201251,'InfoWindowBuilder_ValidSql','D','01a29a93-b489-7560-90c7-3f0576ddfd93')
;

-- Dec 22, 2026, 5:48:21 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Failed to initialize Info Window preview.',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:21','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:21','YYYY-MM-DD HH24:MI:SS'),100,201252,'InfoWindowBuilder_PreviewLoadFailed','D','01a29a93-b6fb-78e1-aa0c-14875ab52b96')
;

-- Dec 22, 2026, 5:48:22 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','You have unsaved changes. Discard them?',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:21','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:21','YYYY-MM-DD HH24:MI:SS'),100,201253,'InfoWindowBuilder_UnsavedChanges','D','01a29a93-b9bd-7823-9386-2a1eeedb9c47')
;

-- Dec 22, 2026, 5:48:22 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Preview mode: process execution is disabled.',0,0,'Y',TO_TIMESTAMP('2026-12-22 05:48:22','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 05:48:22','YYYY-MM-DD HH24:MI:SS'),100,201254,'InfoWindowBuilder_PreviewProcessDisabled','D','01a29a93-bc2e-7d8b-b26c-6bb48c8abdf7')
;

-- Dec 22, 2026, 6:03:06 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Back',0,0,'Y',TO_TIMESTAMP('2026-12-22 06:03:05','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 06:03:05','YYYY-MM-DD HH24:MI:SS'),100,201255,'InfoWindowBuilder_Back','D','01a29aa1-3773-760f-ab09-2b8e1593cd3f')
;

-- Dec 22, 2026, 6:03:07 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Next',0,0,'Y',TO_TIMESTAMP('2026-12-22 06:03:06','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 06:03:06','YYYY-MM-DD HH24:MI:SS'),100,201256,'InfoWindowBuilder_Next','D','01a29aa1-3a46-7d5b-a1f0-aa81308dcb59')
;


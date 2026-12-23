-- IDEMPIERE-7273 Create JasperReports JRXML design from Print Format using AD_Message/AD_Element resource bundle and COLUMN_LOOKUP
SELECT register_migration_script('202612232201_IDEMPIERE-7273.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 23, 2026, 10:01:38 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Print Format is required',0,0,'Y',TO_TIMESTAMP('2026-12-23 22:01:37','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-23 22:01:37','YYYY-MM-DD HH24:MI:SS'),100,201261,'PrintFormatRequired','D','01a2a335-2226-7724-8ebb-5d21bf256a51')
;

-- Dec 23, 2026, 10:01:38 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Jasper report design created: {0}',0,0,'Y',TO_TIMESTAMP('2026-12-23 22:01:38','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-23 22:01:38','YYYY-MM-DD HH24:MI:SS'),100,201262,'JasperDesignCreated','D','01a2a335-24f1-7d3e-9f76-0a3f47f5bc18')
;

-- Dec 23, 2026, 10:01:39 PM MYT
INSERT INTO AD_Process (AD_Process_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,Name,Description,IsReport,Value,IsDirectPrint,Classname,AccessLevel,EntityType,Statistic_Count,Statistic_Seconds,IsBetaFunctionality,ShowHelp,CopyFromProcess,AD_Process_UU,AllowMultipleExecution) VALUES (200176,0,0,'Y',TO_TIMESTAMP('2026-12-23 22:01:38','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-23 22:01:38','YYYY-MM-DD HH24:MI:SS'),100,'Create Jasper Report from Print Format','Generate JasperReports JRXML design file(s) from a Print Format','N','AD_PrintFormat_CreateJasper','N','org.adempiere.report.jasper.PrintFormatJasperProcess','7','D',0,0,'N','Y','N','01a2a335-27c4-7b60-a64d-7639f8e62027','Y')
;

-- Dec 23, 2026, 10:01:53 PM MYT
INSERT INTO AD_Process_Para (AD_Process_Para_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,Name,Description,Help,AD_Process_ID,SeqNo,AD_Reference_ID,IsRange,FieldLength,IsMandatory,ColumnName,IsCentrallyMaintained,EntityType,AD_Element_ID,DisplayLogic,AD_Process_Para_UU,IsEncrypted,IsAutocomplete,DateRangeOption,IsShowNegateButton) VALUES (200532,0,0,'Y',TO_TIMESTAMP('2026-12-23 22:01:52','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-23 22:01:52','YYYY-MM-DD HH24:MI:SS'),100,'Print Format','Data Print Format','The print format determines how data is rendered for print.',200176,10,19,'N',10,'N','AD_PrintFormat_ID','Y','D',1790,'@_TabInfo_Record_ID:0@=0','01a2a335-5f26-79a3-9720-70fe5a2c7486','N','N','D','N')
;

-- Dec 23, 2026, 10:01:54 PM MYT
INSERT INTO AD_ToolBarButton (AD_Client_ID,AD_Org_ID,Created,CreatedBy,ComponentName,IsActive,AD_ToolBarButton_ID,Name,Updated,UpdatedBy,IsCustomization,KeyStroke_KeyCode,KeyStroke_Modifiers,AD_ToolBarButton_UU,Action,AD_Tab_ID,AD_Process_ID,SeqNo,IsAdvancedButton,IsAddSeparator,EntityType,IsShowMore) VALUES (0,0,TO_TIMESTAMP('2026-12-23 22:01:53','YYYY-MM-DD HH24:MI:SS'),100,'CreateJasperFromPrintFormat','Y',200146,'Create Jasper Report from Print Format',TO_TIMESTAMP('2026-12-23 22:01:53','YYYY-MM-DD HH24:MI:SS'),100,'N',0,0,'01a2a335-61c1-701a-aa5c-3a8e333e1b74','W',425,200176,10,'N','N','D','N')
;

-- Dec 23, 2026, 10:01:55 PM MYT
INSERT INTO AD_Menu (AD_Menu_ID,Name,Description,Action,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsSummary,AD_Process_ID,IsSOTrx,IsReadOnly,EntityType,IsCentrallyMaintained,AD_Menu_UU,AD_InfoWindow_ID) VALUES (200258,'Create Jasper Report from Print Format','Generate JasperReports JRXML design file(s) from a Print Format','P',0,0,'Y',TO_TIMESTAMP('2026-12-23 22:01:54','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-23 22:01:54','YYYY-MM-DD HH24:MI:SS'),100,'N',200176,'N','N','D','Y','01a2a335-6485-7a5e-9e52-6277be472630',200000)
;

-- Dec 23, 2026, 10:01:55 PM MYT
INSERT INTO AD_TreeNodeMM (AD_Client_ID,AD_Org_ID, IsActive,Created,CreatedBy,Updated,UpdatedBy, AD_Tree_ID, Node_ID, Parent_ID, SeqNo, AD_TreeNodeMM_UU) SELECT t.AD_Client_ID, 0, 'Y', getDate(), 100, getDate(), 100,t.AD_Tree_ID, 200258, 0, 999, Generate_UUID() FROM AD_Tree t WHERE t.AD_Client_ID=0 AND t.IsActive='Y' AND t.IsAllNodes='Y' AND t.TreeType='MM' AND NOT EXISTS (SELECT * FROM AD_TreeNodeMM e WHERE e.AD_Tree_ID=t.AD_Tree_ID AND Node_ID=200258)
;

-- Dec 23, 2026, 10:02:05 PM MYT
UPDATE AD_TreeNodeMM SET Parent_ID=326, SeqNo=11,Updated=TO_TIMESTAMP('2026-12-23 22:02:05','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Tree_ID=10 AND Node_ID=200258
;


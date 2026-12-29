-- IDEMPIERE-7279 Customizable keyboard shortcuts and Keylistener upgrade with scoped action dispatching
SELECT register_migration_script('202612291710_IDEMPIERE-7279.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 29, 2026, 5:10:34 PM MYT
INSERT INTO AD_Element (AD_Element_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,ColumnName,Name,Description,PrintName,EntityType,AD_Element_UU) VALUES (204145,0,0,'Y',TO_TIMESTAMP('2026-12-29 17:10:34','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:10:34','YYYY-MM-DD HH24:MI:SS'),100,'ShortcutKeys','Keyboard Shortcuts','JSON map of customized keyboard shortcut overrides','Keyboard Shortcuts','D','01a2c110-d248-73a9-9a93-397bbd190359')
;

-- Dec 29, 2026, 5:10:35 PM MYT
INSERT INTO AD_Element (AD_Element_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,ColumnName,Name,Description,PrintName,EntityType,AD_Element_UU) VALUES (204146,0,0,'Y',TO_TIMESTAMP('2026-12-29 17:10:34','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:10:34','YYYY-MM-DD HH24:MI:SS'),100,'ShortcutKey','Shortcut Key','Default keyboard shortcut combination (e.g. alt+s, ctrl+shift+k)','Shortcut Key','D','01a2c110-d530-7609-9d2d-6cf75d891b1b')
;

-- Dec 29, 2026, 5:10:36 PM MYT
INSERT INTO AD_SysConfig (AD_SysConfig_ID,AD_Client_ID,AD_Org_ID,Created,Updated,CreatedBy,UpdatedBy,IsActive,Name,Value,Description,EntityType,ConfigurationLevel,AD_SysConfig_UU) VALUES (200343,0,0,TO_TIMESTAMP('2026-12-29 17:10:35','YYYY-MM-DD HH24:MI:SS'),TO_TIMESTAMP('2026-12-29 17:10:35','YYYY-MM-DD HH24:MI:SS'),100,100,'Y','ZK_SHORTCUT_KEYS','{}','JSON map of System or Tenant default keyboard shortcut overrides (e.g. {"window.toolbar.save":"ctrl+s"})','D','C','01a2c110-d7ee-70a7-b35b-780c723de25b')
;

-- Dec 29, 2026, 5:10:51 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,AD_Table_ID,ColumnName,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217744,0,'Keyboard Shortcuts','JSON map of customized keyboard shortcut overrides',200174,'ShortcutKeys',0,'N','N','N','N','N',0,'N',36,0,0,'Y',TO_TIMESTAMP('2026-12-29 17:10:50','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:10:50','YYYY-MM-DD HH24:MI:SS'),100,204145,'Y','N','D','N','N','N','Y','01a2c111-11ed-72a7-bc1f-e5879a373711','Y',0,'N','N','N','N')
;

-- Dec 29, 2026, 5:10:52 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,AD_Table_ID,ColumnName,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217745,0,'Shortcut Key','Default keyboard shortcut combination (e.g. alt+s, ctrl+shift+k)',200003,'ShortcutKey',60,'N','N','N','N','N',0,'N',10,0,0,'Y',TO_TIMESTAMP('2026-12-29 17:10:51','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:10:51','YYYY-MM-DD HH24:MI:SS'),100,204146,'Y','N','D','N','N','N','Y','01a2c111-157b-7b4c-9bd3-c370cb6bd257','Y',0,'N','N','N','N')
;

-- Dec 29, 2026, 5:11:01 PM MYT
ALTER TABLE AD_UserPreference ADD ShortcutKeys CLOB DEFAULT NULL 
;

-- Dec 29, 2026, 5:11:01 PM MYT
ALTER TABLE AD_ToolBarButton ADD ShortcutKey VARCHAR2(60 CHAR) DEFAULT NULL 
;

-- Dec 29, 2026, 5:11:10 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209302,'Keyboard Shortcuts','JSON map of customized keyboard shortcut overrides',200189,217744,'N',0,180,0,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:09','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:09','YYYY-MM-DD HH24:MI:SS'),100,'Y','Y','D','01a2c111-5cbc-7807-a679-5bf0d5188107','N',190,1,5,1,'N','N','N','N','N')
;

-- Dec 29, 2026, 5:11:11 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209303,'Shortcut Key','Default keyboard shortcut combination (e.g. alt+s, ctrl+shift+k)',200002,217745,'Y',0,150,0,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:10','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:10','YYYY-MM-DD HH24:MI:SS'),100,'N','Y','D','01a2c111-5fee-7a1e-8587-5a18af8e8ab3','Y',170,1,2,1,'N','N','N','N','N')
;

-- Dec 29, 2026, 5:11:11 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209304,'Shortcut Key','Default keyboard shortcut combination (e.g. alt+s, ctrl+shift+k)',200028,217745,'Y',0,130,0,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:11','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:11','YYYY-MM-DD HH24:MI:SS'),100,'N','Y','D','01a2c111-6315-7553-8c19-9884e97da092','Y',110,1,2,1,'N','N','N','N','N')
;

-- Dec 29, 2026, 5:11:31 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Keyboard Shortcuts',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:30','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:30','YYYY-MM-DD HH24:MI:SS'),100,201271,'KeyboardShortcuts','D','01a2c111-b0be-775c-8325-cb7f5c28aca4')
;

-- Dec 29, 2026, 5:11:32 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Desktop',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:31','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:31','YYYY-MM-DD HH24:MI:SS'),100,201272,'ShortcutCat_Desktop','D','01a2c111-b380-7684-bb4f-541e676ee01c')
;

-- Dec 29, 2026, 5:11:33 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Window Toolbar',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:32','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:32','YYYY-MM-DD HH24:MI:SS'),100,201273,'ShortcutCat_WindowToolbar','D','01a2c111-b648-7cc4-83fa-773e5b8067d0')
;

-- Dec 29, 2026, 5:11:33 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Navigation',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:33','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:33','YYYY-MM-DD HH24:MI:SS'),100,201274,'ShortcutCat_Navigation','D','01a2c111-b8bd-7758-866f-a54a294ab466')
;

-- Dec 29, 2026, 5:11:34 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Detail Pane',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:33','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:33','YYYY-MM-DD HH24:MI:SS'),100,201275,'ShortcutCat_DetailPane','D','01a2c111-bb84-7b28-85ae-e81738244c2a')
;

-- Dec 29, 2026, 5:11:35 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Quick Form',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:34','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:34','YYYY-MM-DD HH24:MI:SS'),100,201276,'ShortcutCat_QuickForm','D','01a2c111-bdf0-71a5-a8a9-9b518609f648')
;

-- Dec 29, 2026, 5:11:35 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Info Panel',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:35','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:35','YYYY-MM-DD HH24:MI:SS'),100,201277,'ShortcutCat_InfoPanel','D','01a2c111-c050-7d8d-aca4-488b65433d6c')
;

-- Dec 29, 2026, 5:11:36 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Global Search',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:35','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:35','YYYY-MM-DD HH24:MI:SS'),100,201278,'Shortcut_GlobalSearch','D','01a2c111-c2c0-70a9-9735-7a82282d6c2b')
;

-- Dec 29, 2026, 5:11:37 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Next Open Tab',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:36','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:36','YYYY-MM-DD HH24:MI:SS'),100,201279,'Shortcut_TabNext','D','01a2c111-c52c-706c-b1b0-6fc4da6aceb7')
;

-- Dec 29, 2026, 5:11:37 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Previous Open Tab',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:37','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:37','YYYY-MM-DD HH24:MI:SS'),100,201280,'Shortcut_TabPrev','D','01a2c111-c7e4-714b-98ce-fa007b8dd2d9')
;

-- Dec 29, 2026, 5:11:38 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Close Window / Tab',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:37','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:37','YYYY-MM-DD HH24:MI:SS'),100,201281,'Shortcut_CloseWindow','D','01a2c111-caae-7067-89de-7ba37713f2a5')
;

-- Dec 29, 2026, 5:11:39 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Open Detail Quick Form',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:38','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:38','YYYY-MM-DD HH24:MI:SS'),100,201282,'Shortcut_QuickFormDetail','D','01a2c111-cde2-79c8-a41f-fce7e9f02fdd')
;

-- Dec 29, 2026, 5:11:39 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Record Switcher',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:39','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:39','YYYY-MM-DD HH24:MI:SS'),100,201283,'Shortcut_RecordSwitcher','D','01a2c111-d0af-7b28-8f9b-4a4a38eb3376')
;

-- Dec 29, 2026, 5:11:56 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Save and Close',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:55','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:55','YYYY-MM-DD HH24:MI:SS'),100,201284,'Shortcut_SaveAndClose','D','01a2c112-10b9-75d7-b2c0-aa98bc50cada')
;

-- Dec 29, 2026, 5:11:57 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Focus Results Grid',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:56','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:56','YYYY-MM-DD HH24:MI:SS'),100,201285,'Shortcut_FocusResults','D','01a2c112-137b-7819-8080-6dc468aaf066')
;

-- Dec 29, 2026, 5:11:57 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Press new key combination...',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:57','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:57','YYYY-MM-DD HH24:MI:SS'),100,201286,'Shortcut_PressKey','D','01a2c112-15f1-7a00-9214-85748f12663f')
;

-- Dec 29, 2026, 5:11:58 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Conflicts with "{0}" in the same scope ({1}).',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:57','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:57','YYYY-MM-DD HH24:MI:SS'),100,201287,'Shortcut_ConflictError','D','01a2c112-18b0-73bf-b5bf-3bd6f583f499')
;

-- Dec 29, 2026, 5:11:59 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Overrides global shortcut "{0}".',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:58','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:58','YYYY-MM-DD HH24:MI:SS'),100,201288,'Shortcut_GlobalShadowWarning','D','01a2c112-1b80-7ddb-bac8-9b2892ea1e5d')
;

-- Dec 29, 2026, 5:11:59 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','May conflict with a browser shortcut.',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:59','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:59','YYYY-MM-DD HH24:MI:SS'),100,201289,'Shortcut_BrowserReservedWarning','D','01a2c112-1e49-7c4f-9525-8351629e59f1')
;

-- Dec 29, 2026, 5:12:00 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Classic (Alt)',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:11:59','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:11:59','YYYY-MM-DD HH24:MI:SS'),100,201290,'Shortcut_PresetClassic','D','01a2c112-20bc-7b9e-a60c-995a22d0d892')
;

-- Dec 29, 2026, 5:12:01 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','macOS Preset',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:12:00','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:12:00','YYYY-MM-DD HH24:MI:SS'),100,201291,'Shortcut_PresetMacOS','D','01a2c112-2380-7f66-b210-d604facda2a3')
;

-- Dec 29, 2026, 5:12:01 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Reset All',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:12:01','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:12:01','YYYY-MM-DD HH24:MI:SS'),100,201292,'Shortcut_ResetAll','D','01a2c112-264a-7074-bc1a-b92f4e4a89b9')
;

-- Dec 29, 2026, 5:12:02 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Unbound',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:12:01','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:12:01','YYYY-MM-DD HH24:MI:SS'),100,201293,'Shortcut_Unbound','D','01a2c112-28ae-7c5c-a7e6-03576dbef368')
;

-- Dec 29, 2026, 5:12:03 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Show Keyboard Shortcuts',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:12:02','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:12:02','YYYY-MM-DD HH24:MI:SS'),100,201294,'Shortcut_Help','D','01a2c112-2b1f-77d6-a092-e0f8d9fd9f6f')
;

-- Dec 29, 2026, 5:12:03 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','All Categories',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:12:03','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:12:03','YYYY-MM-DD HH24:MI:SS'),100,201295,'Shortcut_AllCategories','D','01a2c112-2deb-761a-a4ea-bc09536d2c53')
;

-- Dec 29, 2026, 5:12:04 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Resolve same-scope shortcut conflicts before saving.',0,0,'Y',TO_TIMESTAMP('2026-12-29 17:12:03','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-29 17:12:03','YYYY-MM-DD HH24:MI:SS'),100,201296,'Shortcut_ConflictsCannotSave','D','01a2c112-30a7-71ed-a4f8-2bf183c3f915')
;


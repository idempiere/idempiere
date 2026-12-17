-- IDEMPIERE-7257 Add unified, searchable UI Settings and Customization Center in ZK Web UI
SELECT register_migration_script('202612151538_IDEMPIERE-7257.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 15, 2026, 3:38:30 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Navigation & Editing',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:38:30','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:38:30','YYYY-MM-DD HH24:MI:SS'),100,201108,'UISettings_NavigationAndEditing','D','01a278a3-80b6-7c8f-8058-f68270987e43')
;

-- Dec 15, 2026, 3:38:31 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Find & Search',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:38:31','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:38:31','YYYY-MM-DD HH24:MI:SS'),100,201109,'UISettings_FindAndSearch','D','01a278a3-849c-7f89-8cf7-5eaddbbeb5bc')
;

-- Dec 15, 2026, 3:38:32 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Display, Export & Session',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:38:32','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:38:32','YYYY-MM-DD HH24:MI:SS'),100,201110,'UISettings_DisplayExportSession','D','01a278a3-871e-786a-92ea-4f33ca870fac')
;

-- Dec 15, 2026, 3:38:33 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Branding & Header',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:38:32','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:38:32','YYYY-MM-DD HH24:MI:SS'),100,201111,'UISettings_BrandingAndHeader','D','01a278a3-8a02-7051-9985-1959ffcc1c7e')
;

-- Dec 15, 2026, 3:38:34 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Tabs & Header',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:38:33','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:38:33','YYYY-MM-DD HH24:MI:SS'),100,201112,'UISettings_TabsAndHeader','D','01a278a3-8d16-7bde-9354-ac74da34a79f')
;

-- Dec 15, 2026, 3:38:49 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Recent Items',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:38:48','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:38:48','YYYY-MM-DD HH24:MI:SS'),100,201113,'UISettings_RecentItems','D','01a278a3-c779-7c53-af15-deef5bc0027b')
;

-- Dec 15, 2026, 3:38:49 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Forms & Editing',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:38:49','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:38:49','YYYY-MM-DD HH24:MI:SS'),100,201114,'UISettings_FormsAndEditing','D','01a278a3-ca1b-71a9-8700-6b17aa3b796e')
;

-- Dec 15, 2026, 3:38:50 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Grid View & Paging',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:38:49','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:38:49','YYYY-MM-DD HH24:MI:SS'),100,201115,'UISettings_GridViewAndPaging','D','01a278a3-ccc6-71a0-8011-aa632bfaf9d3')
;

-- Dec 15, 2026, 3:38:51 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Mobile UI',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:38:50','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:38:50','YYYY-MM-DD HH24:MI:SS'),100,201116,'UISettings_MobileUI','D','01a278a3-cf71-773d-8f19-75efba240104')
;

-- Dec 15, 2026, 3:38:51 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Matching settings across all categories accessible to your role.',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:38:51','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:38:51','YYYY-MM-DD HH24:MI:SS'),100,201117,'UISettings_SearchSubtitle','D','01a278a3-d1ea-7f18-a6e1-b4c9b99c00fc')
;

-- Dec 15, 2026, 3:39:07 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Personal behavior and display preferences stored for your user account.',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:39:06','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:39:06','YYYY-MM-DD HH24:MI:SS'),100,201118,'UISettings_PersonalSubtitle','D','01a278a4-0f3e-768d-a35c-0809099238f7')
;

-- Dec 15, 2026, 3:39:08 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Choose which gadgets appear on your Home dashboard, or rearrange their column layout.',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:39:07','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:39:07','YYYY-MM-DD HH24:MI:SS'),100,201119,'UISettings_DashboardSubtitle','D','01a278a4-11b0-769f-9291-da20d78bec2a')
;

-- Dec 15, 2026, 3:39:08 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Inspect and reset personal grid column layouts, listbox widths, and saved field default preferences.',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:39:08','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:39:08','YYYY-MM-DD HH24:MI:SS'),100,201120,'UISettings_MyCustomizationsSubtitle','D','01a278a4-1441-78d5-a26a-4791a5316bba')
;

-- Dec 15, 2026, 3:39:09 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Configure UI System Configurator (AD_SysConfig) settings with automatic scope and inheritance tracking.',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:39:08','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:39:08','YYYY-MM-DD HH24:MI:SS'),100,201121,'UISettings_SysConfigSubtitle','D','01a278a4-16f3-7a6d-8ce6-da9867add8c5')
;

-- Dec 15, 2026, 3:39:10 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Central hub for window, tab, field, info window, process, form, theme, toolbar, style, status line, and context help customizations.',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:39:09','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:39:09','YYYY-MM-DD HH24:MI:SS'),100,201122,'UISettings_AdminHubSubtitle','D','01a278a4-19e5-7267-bceb-6cf0520a669c')
;

-- Dec 15, 2026, 3:52:54 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','#ffffff',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:52:53','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:52:53','YYYY-MM-DD HH24:MI:SS'),100,201123,'UISettings_ColorPlaceholder','D','01a278b0-ad26-7de2-99fd-f410de3c4b9a')
;

-- Dec 15, 2026, 3:52:55 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Saved Grid View Layouts',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:52:54','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:52:54','YYYY-MM-DD HH24:MI:SS'),100,201124,'UISettings_SavedGridViewLayouts','D','01a278b0-b125-734e-b1bd-8cc89ea8b196')
;

-- Dec 15, 2026, 3:52:56 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Saved Listbox Widths',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:52:55','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:52:55','YYYY-MM-DD HH24:MI:SS'),100,201125,'UISettings_SavedListboxWidths','D','01a278b0-b457-7de1-9a7d-5b80273d56e4')
;

-- Dec 15, 2026, 3:52:56 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Saved Field Value Preferences',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:52:56','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:52:56','YYYY-MM-DD HH24:MI:SS'),100,201126,'UISettings_SavedFieldValuePreferences','D','01a278b0-b733-71de-83b8-0d6341fa8958')
;

-- Dec 15, 2026, 3:52:57 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Theme & Visuals',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:52:56','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:52:56','YYYY-MM-DD HH24:MI:SS'),100,201127,'UISettings_ThemeAndVisuals','D','01a278b0-ba58-707f-80fb-9ee73a6866ea')
;

-- Dec 15, 2026, 3:52:58 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Menu & Shortcuts',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:52:57','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:52:57','YYYY-MM-DD HH24:MI:SS'),100,201128,'UISettings_MenuAndShortcuts','D','01a278b0-bd8b-72e1-8a30-0b6c1ea89833')
;

-- Dec 15, 2026, 3:53:18 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Dashboard Layout & Refresh',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:53:17','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:53:17','YYYY-MM-DD HH24:MI:SS'),100,201129,'UISettings_DashboardLayoutRefresh','D','01a278b1-0b8b-71a3-b00f-748be0a5c843')
;

-- Dec 15, 2026, 3:53:19 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Account & Profile',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:53:18','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:53:18','YYYY-MM-DD HH24:MI:SS'),100,201130,'UISettings_AccountAndProfile','D','01a278b1-0f75-750b-a896-b1a85d3bd9c7')
;

-- Dec 15, 2026, 3:53:20 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Editing Scope:',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:53:19','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:53:19','YYYY-MM-DD HH24:MI:SS'),100,201131,'UISettings_EditingScope','D','01a278b1-1234-7b5c-8f4d-ea9ddab889d4')
;

-- Dec 15, 2026, 3:53:20 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','System Only',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:53:20','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:53:20','YYYY-MM-DD HH24:MI:SS'),100,201132,'UISettings_SystemOnly','D','01a278b1-14f1-773d-a219-f0f5bac8b99d')
;

-- Dec 15, 2026, 3:53:21 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Tenant/System Only',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:53:20','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:53:20','YYYY-MM-DD HH24:MI:SS'),100,201133,'UISettings_TenantSystemOnly','D','01a278b1-1771-7310-96a0-0b43ebbcf6e5')
;

-- Dec 15, 2026, 3:53:22 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Reset to default value',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:53:21','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:53:21','YYYY-MM-DD HH24:MI:SS'),100,201134,'UISettings_ResetToDefault','D','01a278b1-19f7-756c-9e07-d893dc779e1d')
;

-- Dec 15, 2026, 3:53:50 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Reset override to inherited value',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:53:49','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:53:49','YYYY-MM-DD HH24:MI:SS'),100,201135,'UISettings_ResetToInherited','D','01a278b1-878e-79b5-9ab7-927374b4ff50')
;

-- Dec 15, 2026, 3:53:50 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','No dashboard gadgets are configured for your role.',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:53:50','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:53:50','YYYY-MM-DD HH24:MI:SS'),100,201136,'UISettings_NoDashboardGadgets','D','01a278b1-8a5e-707b-8d18-9c4cacd73665')
;

-- Dec 15, 2026, 3:53:51 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','You have no customized window grid layouts.',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:53:50','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:53:50','YYYY-MM-DD HH24:MI:SS'),100,201137,'UISettings_NoTabCustomizations','D','01a278b1-8d46-7ea0-b408-5868f6febb47')
;

-- Dec 15, 2026, 3:53:52 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','You have no saved listbox column-width customizations.',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:53:51','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:53:51','YYYY-MM-DD HH24:MI:SS'),100,201138,'UISettings_NoListboxCustomizations','D','01a278b1-8fcd-7b30-a7f5-e3cdb852af72')
;

-- Dec 15, 2026, 3:53:52 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','You have no saved field value preferences.',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:53:52','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:53:52','YYYY-MM-DD HH24:MI:SS'),100,201139,'UISettings_NoValuePreferences','D','01a278b1-9250-7d49-8a14-16370f3b2307')
;

-- Dec 15, 2026, 3:53:53 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','No settings registered in this category.',0,0,'Y',TO_TIMESTAMP('2026-12-15 15:53:53','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 15:53:53','YYYY-MM-DD HH24:MI:SS'),100,201140,'UISettings_NoSettingsInCategory','D','01a278b1-94ca-7f35-bfd7-d530099b4503')
;


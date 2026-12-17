-- IDEMPIERE-7258 Pluggable and responsive CSS Grid layout engine with optional JSON LayoutConfig for ADTabpanel
SELECT register_migration_script('202612151607_IDEMPIERE-7258.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 15, 2026, 4:07:01 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Relational Grid',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:07:00','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:07:00','YYYY-MM-DD HH24:MI:SS'),100,201141,'TabEditorRelationalGrid','D','01a278bd-9a3e-7e4e-9fe1-de6d0230917b')
;

-- Dec 15, 2026, 4:07:30 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','JSON Designer',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:07:29','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:07:29','YYYY-MM-DD HH24:MI:SS'),100,201142,'TabEditorJsonDesigner','D','01a278be-0bbd-7135-b755-36a92922b696')
;

-- Dec 15, 2026, 4:07:31 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Switch visual canvas to JSON layout designer',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:07:30','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:07:30','YYYY-MM-DD HH24:MI:SS'),100,201143,'TabEditorSwitchToJsonDesigner','D','01a278be-0e44-790f-89a6-dcc7fdcf8f0b')
;

-- Dec 15, 2026, 4:07:31 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Switch visual canvas to relational field grid (keeps JSON)',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:07:31','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:07:31','YYYY-MM-DD HH24:MI:SS'),100,201144,'TabEditorSwitchToRelationalGrid','D','01a278be-10b1-7508-b45b-8ff844a3072f')
;

-- Dec 15, 2026, 4:07:32 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Reset JSON',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:07:31','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:07:31','YYYY-MM-DD HH24:MI:SS'),100,201145,'TabEditorResetJson','D','01a278be-132d-77f8-9506-f8166de10e5c')
;

-- Dec 15, 2026, 4:07:33 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Clear LayoutConfig JSON and revert to relational field layout',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:07:32','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:07:32','YYYY-MM-DD HH24:MI:SS'),100,201146,'TabEditorResetJsonTooltip','D','01a278be-15f4-7022-bcd8-5d62762d7678')
;

-- Dec 15, 2026, 4:07:51 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Grid',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:07:50','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:07:50','YYYY-MM-DD HH24:MI:SS'),100,201147,'TabEditorNodeGrid','D','01a278be-5bff-7712-b57e-a6c38d8a38a2')
;

-- Dec 15, 2026, 4:07:51 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Card Section',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:07:51','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:07:51','YYYY-MM-DD HH24:MI:SS'),100,201148,'TabEditorNodeCardSection','D','01a278be-5ecb-73a3-bc0e-b7b63780aeee')
;

-- Dec 15, 2026, 4:07:52 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Collapsible Section',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:07:51','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:07:51','YYYY-MM-DD HH24:MI:SS'),100,201149,'TabEditorNodeCollapsibleSection','D','01a278be-61b2-7692-b8b4-2b119d84d495')
;

-- Dec 15, 2026, 4:07:53 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Label Section',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:07:52','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:07:52','YYYY-MM-DD HH24:MI:SS'),100,201150,'TabEditorNodeLabelSection','D','01a278be-6465-736b-9705-e25d312771c8')
;

-- Dec 15, 2026, 4:07:53 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Accordion',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:07:53','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:07:53','YYYY-MM-DD HH24:MI:SS'),100,201151,'TabEditorNodeAccordion','D','01a278be-6718-717a-860f-22282a7f001d')
;

-- Dec 15, 2026, 4:07:54 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Tabs Container',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:07:53','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:07:53','YYYY-MM-DD HH24:MI:SS'),100,201152,'TabEditorNodeTabsContainer','D','01a278be-69fe-7439-b115-0e17169d5310')
;

-- Dec 15, 2026, 4:08:17 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Remaining Fields',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:16','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:16','YYYY-MM-DD HH24:MI:SS'),100,201153,'TabEditorNodeRemainingFields','D','01a278be-c3b4-7dd9-b744-d0aa135812b2')
;

-- Dec 15, 2026, 4:08:18 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Divider',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:17','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:17','YYYY-MM-DD HH24:MI:SS'),100,201154,'TabEditorNodeDivider','D','01a278be-c623-7812-9fa1-79bc8069b469')
;

-- Dec 15, 2026, 4:08:18 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Spacer',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:18','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:18','YYYY-MM-DD HH24:MI:SS'),100,201155,'TabEditorNodeSpacer','D','01a278be-c8b2-7f07-b0fa-d159bf81e5f3')
;

-- Dec 15, 2026, 4:08:19 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Move Up',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:18','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:18','YYYY-MM-DD HH24:MI:SS'),100,201156,'TabEditorMoveUp','D','01a278be-cb3d-7ad0-8ad1-4f77384713ae')
;

-- Dec 15, 2026, 4:08:20 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Move Down',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:19','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:19','YYYY-MM-DD HH24:MI:SS'),100,201157,'TabEditorMoveDown','D','01a278be-cde8-730a-ac76-2d372d394dac')
;

-- Dec 15, 2026, 4:08:34 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Click {0} or add a container to start authoring a JSON layout.',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:33','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:33','YYYY-MM-DD HH24:MI:SS'),100,201158,'TabEditorStartAuthoringHint','D','01a278bf-0539-7dc9-9506-2957343ba86c')
;

-- Dec 15, 2026, 4:08:35 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Select a node below to edit its properties, or drag a field from the left list onto any container.',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:34','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:34','YYYY-MM-DD HH24:MI:SS'),100,201159,'TabEditorSelectNodeHint','D','01a278bf-0867-7c89-a3e2-c746852bff4a')
;

-- Dec 15, 2026, 4:08:35 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Above',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:35','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:35','YYYY-MM-DD HH24:MI:SS'),100,201160,'TabEditorPropLabelAbove','D','01a278bf-0b9a-735d-a84e-960cf36e2dd6')
;

-- Dec 15, 2026, 4:08:36 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','None',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:36','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:36','YYYY-MM-DD HH24:MI:SS'),100,201161,'TabEditorPropLabelNone','D','01a278bf-0e71-7ba8-a7e3-03d98da23677')
;

-- Dec 15, 2026, 4:08:53 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Tabs Container only accepts Tab Page children.',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:52','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:52','YYYY-MM-DD HH24:MI:SS'),100,201162,'TabEditorTabsOnlyTabPage','D','01a278bf-505b-7b9a-9023-d13f70ded89f')
;

-- Dec 15, 2026, 4:08:54 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Selected container cannot accept {0} children.',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:53','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:53','YYYY-MM-DD HH24:MI:SS'),100,201163,'TabEditorContainerCannotAccept','D','01a278bf-52d6-72ed-81b2-35a48c7a0440')
;

-- Dec 15, 2026, 4:08:54 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Select a Tabs Container to add a Tab Page.',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:54','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:54','YYYY-MM-DD HH24:MI:SS'),100,201164,'TabEditorSelectTabsForTabPage','D','01a278bf-5577-79af-b226-e6c7bb82e980')
;

-- Dec 15, 2026, 4:08:55 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Field {0} is not displayed. Enable Displayed in Field Properties first.',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:54','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:54','YYYY-MM-DD HH24:MI:SS'),100,201165,'TabEditorFieldNotDisplayed','D','01a278bf-5828-78fc-94bf-effdb22a5ebd')
;

-- Dec 15, 2026, 4:08:56 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Field {0} is already placed in this layout.',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:08:55','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:08:55','YYYY-MM-DD HH24:MI:SS'),100,201166,'TabEditorFieldAlreadyPlaced','D','01a278bf-5aa1-74ab-b947-f57df64dce88')
;

-- Dec 15, 2026, 4:09:12 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Apply or reset edited JSON in JSON & Preview before making visual edits.',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:09:11','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:09:11','YYYY-MM-DD HH24:MI:SS'),100,201167,'TabEditorApplyOrResetDraft','D','01a278bf-9987-7112-8a45-6cfb3cfc70ac')
;

-- Dec 15, 2026, 4:09:12 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Apply & Validate',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:09:12','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:09:12','YYYY-MM-DD HH24:MI:SS'),100,201168,'TabEditorApplyValidate','D','01a278bf-9c17-75a5-b208-95fbffc47441')
;

-- Dec 15, 2026, 4:09:13 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Format JSON',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:09:13','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:09:13','YYYY-MM-DD HH24:MI:SS'),100,201169,'TabEditorFormatJson','D','01a278bf-9ec7-7f2f-b0cb-113689c4088d')
;

-- Dec 15, 2026, 4:09:14 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Relational CSS Grid (no JSON)',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:09:13','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:09:13','YYYY-MM-DD HH24:MI:SS'),100,201170,'TabEditorRelationalCssGridStatus','D','01a278bf-a157-7150-8e12-dccaf9890040')
;

-- Dec 15, 2026, 4:09:14 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Valid JSON',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:09:14','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:09:14','YYYY-MM-DD HH24:MI:SS'),100,201171,'TabEditorValidJson','D','01a278bf-a3d9-7fc0-aa99-fb9fc7c22e94')
;

-- Dec 15, 2026, 4:09:31 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Warning: unreferencedFields="hide" omits mandatory field(s) without default: {0}',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:09:31','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:09:31','YYYY-MM-DD HH24:MI:SS'),100,201172,'TabEditorHideOmitsMandatoryWarning','D','01a278bf-e54c-7c39-974a-a04373acfc2e')
;

-- Dec 15, 2026, 4:09:32 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Warning: section displayLogic may hide mandatory field(s) without default: {0}',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:09:31','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:09:31','YYYY-MM-DD HH24:MI:SS'),100,201173,'TabEditorDisplayLogicMandatoryWarning','D','01a278bf-e7e3-7d80-a05f-12ac330852fa')
;

-- Dec 15, 2026, 4:09:33 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Preview shows CSS Grid only. Form Layout Type is Grid (Legacy), so LayoutConfig JSON is ignored at runtime until Form Layout Type is changed.',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:09:32','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:09:32','YYYY-MM-DD HH24:MI:SS'),100,201174,'TabEditorLegacyGridPreviewNotice','D','01a278bf-ea71-744f-b423-d979811adb8a')
;

-- Dec 15, 2026, 4:09:33 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','{0} must be between 1 and {1}.',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:09:33','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:09:33','YYYY-MM-DD HH24:MI:SS'),100,201175,'TabEditorInvalidRange','D','01a278bf-ed18-7ca0-93bd-effbb334ec04')
;

-- Dec 15, 2026, 4:09:34 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Group name is required for fieldGroup nodes.',0,0,'Y',TO_TIMESTAMP('2026-12-15 16:09:33','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-15 16:09:33','YYYY-MM-DD HH24:MI:SS'),100,201176,'TabEditorGroupRequired','D','01a278bf-efcb-79c9-987e-aa6657e49c59')
;


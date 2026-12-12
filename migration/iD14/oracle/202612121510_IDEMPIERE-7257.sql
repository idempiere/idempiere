-- IDEMPIERE-7257 Add unified, searchable UI Settings and Customization Center in ZK Web UI
SELECT register_migration_script('202612121510_IDEMPIERE-7257.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 12, 2026, 3:10:48 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','UI Settings',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:10:47','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:10:47','YYYY-MM-DD HH24:MI:SS'),100,201084,'UISettings','D','01a26917-0f61-7e50-ab95-0a63c75402aa')
;

-- Dec 12, 2026, 3:11:06 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Search settings or SysConfig keys...',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:11:06','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:11:06','YYYY-MM-DD HH24:MI:SS'),100,201085,'SearchSettings','D','01a26917-561b-70ae-ac8c-c8509980b0f3')
;

-- Dec 12, 2026, 3:11:20 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Reload Page',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:11:19','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:11:19','YYYY-MM-DD HH24:MI:SS'),100,201086,'ReloadPage','D','01a26917-8bb4-7d72-872f-f7c185c7b160')
;

-- Dec 12, 2026, 3:11:27 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Personal',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:11:26','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:11:26','YYYY-MM-DD HH24:MI:SS'),100,201087,'Personal','D','01a26917-a73e-7b91-a3f4-f8466df46dbd')
;

-- Dec 12, 2026, 3:11:38 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Administration',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:11:38','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:11:38','YYYY-MM-DD HH24:MI:SS'),100,201088,'Administration','D','01a26917-d34e-72e5-8456-8c9b6ea058cd')
;

-- Dec 12, 2026, 3:11:48 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Search Results',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:11:48','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:11:48','YYYY-MM-DD HH24:MI:SS'),100,201089,'SearchResults','D','01a26917-fa85-79ca-abd2-d0ffa36dbfb5')
;

-- Dec 12, 2026, 3:12:02 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','No matching settings found.',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:12:01','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:12:01','YYYY-MM-DD HH24:MI:SS'),100,201090,'NoMatchingSettings','D','01a26918-301f-7d95-a368-533c62278697')
;

-- Dec 12, 2026, 3:12:10 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Personal Preferences',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:12:10','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:12:10','YYYY-MM-DD HH24:MI:SS'),100,201091,'PersonalPreferences','D','01a26918-50e8-7a6a-a249-f191b3cec34f')
;

-- Dec 12, 2026, 3:12:19 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Manage Layout & Order...',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:12:18','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:12:18','YYYY-MM-DD HH24:MI:SS'),100,201092,'ManageLayoutOrder','D','01a26918-714e-7e49-b4e2-9b2f71e583c8')
;

-- Dec 12, 2026, 3:12:29 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','My Customizations',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:12:28','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:12:28','YYYY-MM-DD HH24:MI:SS'),100,201093,'MyCustomizations','D','01a26918-994d-7502-8e0d-0b97683cd5ce')
;

-- Dec 12, 2026, 3:12:36 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Appearance & Theme',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:12:36','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:12:36','YYYY-MM-DD HH24:MI:SS'),100,201094,'AppearanceAndTheme','D','01a26918-b595-775d-a440-e27501873bb1')
;

-- Dec 12, 2026, 3:12:43 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Desktop & Navigation',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:12:42','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:12:42','YYYY-MM-DD HH24:MI:SS'),100,201095,'DesktopAndNavigation','D','01a26918-ce84-7976-91bd-bc0a271fbb5f')
;

-- Dec 12, 2026, 3:13:04 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Windows, Grids & Forms',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:13:03','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:13:03','YYYY-MM-DD HH24:MI:SS'),100,201096,'WindowsGridsForms','D','01a26919-20e9-790a-8393-f30cecd67c8c')
;

-- Dec 12, 2026, 3:13:10 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Window & UI Customizations',0,0,'Y',TO_TIMESTAMP('2026-12-12 15:13:09','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-12 15:13:09','YYYY-MM-DD HH24:MI:SS'),100,201097,'WindowAndUICustomizations','D','01a26919-39b6-7b32-b1fc-88a74274534e')
;


-- IDEMPIERE-7097 Workflow editor: rendering and interaction overhaul
SELECT register_migration_script('202612251137_IDEMPIERE-7097.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 25, 2026, 11:37:07 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Zoom out',0,0,'Y',TO_TIMESTAMP('2026-12-25 11:37:07','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-25 11:37:07','YYYY-MM-DD HH24:MI:SS'),100,201055,'ZoomOut','D','01a07f18-33b7-74d3-b295-fcd0d5d5d25e')
;

-- Dec 25, 2026, 11:37:32 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Zoom in',0,0,'Y',TO_TIMESTAMP('2026-12-25 11:37:31','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-25 11:37:31','YYYY-MM-DD HH24:MI:SS'),100,201056,'ZoomIn','D','01a07f18-92ff-77fa-88f5-c97aaa506c79')
;

-- Dec 25, 2026, 11:37:51 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Fit to width',0,0,'Y',TO_TIMESTAMP('2026-12-25 11:37:50','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-25 11:37:50','YYYY-MM-DD HH24:MI:SS'),100,201057,'FitToWidth','D','01a07f18-dfa2-76ab-8a2f-b9a97c7428da')
;

-- Dec 25, 2026, 11:38:05 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Actual size',0,0,'Y',TO_TIMESTAMP('2026-12-25 11:38:05','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-25 11:38:05','YYYY-MM-DD HH24:MI:SS'),100,201058,'ActualSize','D','01a07f19-1723-7a61-a74f-2afe637d6e2b')
;

-- Dec 25, 2026, 11:38:19 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I',UNISTR('Drag nodes to move \2022 Click for actions'),0,0,'Y',TO_TIMESTAMP('2026-12-25 11:38:18','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-25 11:38:18','YYYY-MM-DD HH24:MI:SS'),100,201059,'WFGraphHint','D','01a07f19-4c30-7fe2-b280-b8d960b80bf1')
;

-- Dec 25, 2026, 11:38:51 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','No workflow nodes',0,0,'Y',TO_TIMESTAMP('2026-12-25 11:38:50','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-25 11:38:50','YYYY-MM-DD HH24:MI:SS'),100,201061,'NoWorkflowNodes','D','01a07f19-c7e7-77d5-b54a-c7b344886a72')
;

-- Dec 25, 2026, 11:39:00 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Pin position',0,0,'Y',TO_TIMESTAMP('2026-12-25 11:39:00','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-25 11:39:00','YYYY-MM-DD HH24:MI:SS'),100,201064,'WFPinPosition','D','0d4359a3-18ff-4cd9-bc21-bd8a89172ef2')
;

-- Dec 25, 2026, 11:39:01 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Unpin position',0,0,'Y',TO_TIMESTAMP('2026-12-25 11:39:01','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-25 11:39:01','YYYY-MM-DD HH24:MI:SS'),100,201065,'WFUnpinPosition','D','c57ca155-6855-4ea4-8363-1f39e84c7d3c')
;

-- Dec 25, 2026, 11:39:02 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Pinned position',0,0,'Y',TO_TIMESTAMP('2026-12-25 11:39:02','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-25 11:39:02','YYYY-MM-DD HH24:MI:SS'),100,201066,'WFPinnedPosition','D','ad257302-9702-40d4-8088-46515bcf8981')
;

-- Dec 25, 2026, 11:39:03 AM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Only valid when Complete is selected in the document',0,0,'Y',TO_TIMESTAMP('2026-12-25 11:39:03','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-25 11:39:03','YYYY-MM-DD HH24:MI:SS'),100,201067,'WFStdUserWorkflowOnly','D','49b1e92d-c272-4a98-b6c4-dfb483f33a06')
;

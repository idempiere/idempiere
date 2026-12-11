-- IDEMPIERE-7256
SELECT register_migration_script('202612111137_IDEMPIERE-7256.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 11, 2026, 2:46:42 PM BRT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Created from Shipment {0}',0,0,'Y',TO_TIMESTAMP('2026-12-11 14:46:42','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-11 14:46:42','YYYY-MM-DD HH24:MI:SS'),100,201081,'CreatedFromShipment','D','01a26636-e1b5-7b26-b39d-dbf6eac60f6a')
;

-- Dec 11, 2026, 2:49:16 PM BRT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Created from Invoice {0} Line {1}',0,0,'Y',TO_TIMESTAMP('2026-12-11 14:49:16','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-11 14:49:16','YYYY-MM-DD HH24:MI:SS'),100,201082,'CreatedFromInvoiceLine','D','01a26639-3bdd-7167-93ff-22a1a28bda29')
;

-- Dec 11, 2026, 2:49:32 PM BRT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Created from Project {0}',0,0,'Y',TO_TIMESTAMP('2026-12-11 14:49:32','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-11 14:49:32','YYYY-MM-DD HH24:MI:SS'),100,201083,'CreatedFromProject','D','01a26639-7986-74f7-b343-4b1fa14b562d')
;


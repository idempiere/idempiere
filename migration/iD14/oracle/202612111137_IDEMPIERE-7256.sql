-- IDEMPIERE-7256
SELECT register_migration_script('202612111137_IDEMPIERE-7256.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 11, 2026, 11:37:27 AM BRT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Created from Shipment {0}',0,0,'Y',TO_TIMESTAMP('2026-12-11 11:37:27','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-11 11:37:27','YYYY-MM-DD HH24:MI:SS'),100,nextidfunc(9,'N'),'CreatedFromShipment','D','01a26589-9f2c-7adb-a4c6-e4235897cae5')
;

-- Dec 11, 2026, 11:37:54 AM BRT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Created from Invoice {0} Line {1}',0,0,'Y',TO_TIMESTAMP('2026-12-11 11:37:54','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-11 11:37:54','YYYY-MM-DD HH24:MI:SS'),100,nextidfunc(9,'N'),'CreatedFromInvoiceLine','D','01a2658a-0908-71ce-ad2e-2caa383d1853')
;

-- Dec 11, 2026, 11:38:17 AM BRT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Created from Project {0}',0,0,'Y',TO_TIMESTAMP('2026-12-11 11:38:17','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-11 11:38:17','YYYY-MM-DD HH24:MI:SS'),100,nextidfunc(9,'N'),'CreatedFromProject','D','01a2658a-60e9-76c5-9d6e-b8d363c2e10a')
;


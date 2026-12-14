-- IDEMPIERE-7102
SELECT register_migration_script('202612141059_IDEMPIERE-7102.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 14, 2026, 11:03:39 AM BRT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,Help,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,ColumnSpan) VALUES (209295,'Account Date','Accounting Date','The Accounting Date indicates the date to be used on the General Ledger account entries generated from this document. It is also used for any currency conversion.',762,217669,'Y',7,110,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-14 11:03:39','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-14 11:03:39','YYYY-MM-DD HH24:MI:SS'),100,'N','Y','D','01a274dd-c02d-71f4-bf8d-5c449dd4425a','Y',110,2)
;

-- Dec 14, 2026, 11:04:26 AM BRT
UPDATE AD_Field SET IsReadOnly='Y',Updated=TO_TIMESTAMP('2026-12-14 11:04:26','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=209295
;

-- Dec 14, 2026, 11:10:57 AM BRT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,AD_Table_ID,ColumnName,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217738,0,'Cost Detail','Cost Detail Information',817,'M_CostDetail_ID',30,'N','N','N','N','N',0,'N',30,0,0,'Y',TO_TIMESTAMP('2026-12-14 11:10:57','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-14 11:10:57','YYYY-MM-DD HH24:MI:SS'),100,2817,'N','N','D','N','N','N','Y','01a274e4-7101-7a50-bed9-24f075c913fd','Y',0,'N','N','N','N')
;

-- Dec 14, 2026, 11:11:12 AM BRT
UPDATE AD_Column SET FKConstraintName='MCostDetail_MCostQueue', FKConstraintType='N',Updated=TO_TIMESTAMP('2026-12-14 11:11:12','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Column_ID=217738
;

-- Dec 14, 2026, 11:11:12 AM BRT
ALTER TABLE M_CostQueue ADD M_CostDetail_ID NUMBER(10) DEFAULT NULL 
;

-- Dec 14, 2026, 11:11:12 AM BRT
ALTER TABLE M_CostQueue ADD CONSTRAINT MCostDetail_MCostQueue FOREIGN KEY (M_CostDetail_ID) REFERENCES m_costdetail(m_costdetail_id) DEFERRABLE INITIALLY DEFERRED
;

-- Dec 14, 2026, 11:11:32 AM BRT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,ColumnSpan) VALUES (209296,'Cost Detail','Cost Detail Information',762,217738,'Y',30,120,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-14 11:11:32','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-14 11:11:32','YYYY-MM-DD HH24:MI:SS'),100,'N','Y','D','01a274e4-f79c-7370-88d6-72bea5002227','Y',120,2)
;

-- Dec 14, 2026, 11:11:54 AM BRT
UPDATE AD_Field SET IsReadOnly='Y',Updated=TO_TIMESTAMP('2026-12-14 11:11:54','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=209296
;

-- Dec 14, 2026, 11:12:05 AM BRT
UPDATE AD_Field SET SeqNo=80,Updated=TO_TIMESTAMP('2026-12-14 11:12:05','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=12335
;

-- Dec 14, 2026, 11:12:05 AM BRT
UPDATE AD_Field SET SeqNo=90,Updated=TO_TIMESTAMP('2026-12-14 11:12:05','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=12336
;

-- Dec 14, 2026, 11:12:05 AM BRT
UPDATE AD_Field SET SeqNo=100,Updated=TO_TIMESTAMP('2026-12-14 11:12:05','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=209295
;

-- Dec 14, 2026, 11:12:05 AM BRT
UPDATE AD_Field SET SeqNo=110,Updated=TO_TIMESTAMP('2026-12-14 11:12:05','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=209296
;

-- Dec 14, 2026, 11:12:05 AM BRT
UPDATE AD_Field SET SeqNo=0,Updated=TO_TIMESTAMP('2026-12-14 11:12:05','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=204881
;


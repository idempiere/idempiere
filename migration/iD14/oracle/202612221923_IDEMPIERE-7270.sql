-- IDEMPIERE-7270 Support using Info Window as data source for Print Format
SELECT register_migration_script('202612221923_IDEMPIERE-7270.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 22, 2026, 7:23:12 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,Help,AD_Table_ID,ColumnName,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217740,0,'Info Window','Info and search/select Window','The Info window is used to search and select records as well as display information relevant to the selection.',493,'AD_InfoWindow_ID',10,'N','N','N','N','N',0,'N',19,0,0,'Y',TO_TIMESTAMP('2026-12-22 19:23:12','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 19:23:12','YYYY-MM-DD HH24:MI:SS'),100,3068,'N','N','D','N','N','N','Y','01a29d7d-bc35-7529-9d70-0adbf10d6793','Y',0,'N','N','N','N')
;

-- Dec 22, 2026, 7:23:20 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,Help,AD_Table_ID,AD_Val_Rule_ID,ColumnName,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217741,0,'Info Column','Info Window Column','Column in the Info Window for display and/or selection.  If used for selection, the column cannot be a SQL expression. The SQL clause must be fully qualified based on the FROM clause in the Info Window definition',489,200065,'AD_InfoColumn_ID',10,'N','N','N','N','N',0,'N',19,0,0,'Y',TO_TIMESTAMP('2026-12-22 19:23:20','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 19:23:20','YYYY-MM-DD HH24:MI:SS'),100,3069,'Y','N','D','N','N','N','Y','01a29d7d-dbcf-7a2d-97fe-76b72fc78a95','Y',0,'N','N','N','N')
;

-- Dec 22, 2026, 7:23:26 PM MYT
UPDATE AD_Column SET FKConstraintName='ADInfoWindow_ADPrintFormat', FKConstraintType='N',Updated=TO_TIMESTAMP('2026-12-22 19:23:26','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Column_ID=217740
;

-- Dec 22, 2026, 7:23:26 PM MYT
ALTER TABLE AD_PrintFormat ADD AD_InfoWindow_ID NUMBER(10) DEFAULT NULL 
;

-- Dec 22, 2026, 7:23:26 PM MYT
ALTER TABLE AD_PrintFormat ADD CONSTRAINT ADInfoWindow_ADPrintFormat FOREIGN KEY (AD_InfoWindow_ID) REFERENCES ad_infowindow(ad_infowindow_id) DEFERRABLE INITIALLY DEFERRED
;

-- Dec 22, 2026, 7:23:33 PM MYT
UPDATE AD_Column SET FKConstraintName='ADInfoColumn_ADPrintFormatItem', FKConstraintType='N',Updated=TO_TIMESTAMP('2026-12-22 19:23:33','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Column_ID=217741
;

-- Dec 22, 2026, 7:23:33 PM MYT
ALTER TABLE AD_PrintFormatItem ADD AD_InfoColumn_ID NUMBER(10) DEFAULT NULL 
;

-- Dec 22, 2026, 7:23:33 PM MYT
ALTER TABLE AD_PrintFormatItem ADD CONSTRAINT ADInfoColumn_ADPrintFormatItem FOREIGN KEY (AD_InfoColumn_ID) REFERENCES ad_infocolumn(ad_infocolumn_id) DEFERRABLE INITIALLY DEFERRED
;

-- Dec 22, 2026, 7:23:45 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,Help,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLogic,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209298,'Info Window','Info and search/select Window','The Info window is used to search and select records as well as display information relevant to the selection.',425,217740,'Y','@AD_ReportView_ID:0@=0',0,85,0,'Y','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-22 19:23:44','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 19:23:44','YYYY-MM-DD HH24:MI:SS'),100,'N','Y','D','01a29d7e-3a9e-7a16-84db-d4f6a03d4454','Y',85,4,2,1,'N','N','N','N','N')
;

-- Dec 22, 2026, 7:23:50 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,Help,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLogic,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209299,'Info Column','Info Window Column','Column in the Info Window for display and/or selection.  If used for selection, the column cannot be a SQL expression. The SQL clause must be fully qualified based on the FROM clause in the Info Window definition',426,217741,'Y','@AD_InfoWindow_ID:0@>0 & (@PrintFormatType@=P | @PrintFormatType@=F | @IsImageField@=Y)',0,135,0,'Y','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-22 19:23:49','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 19:23:49','YYYY-MM-DD HH24:MI:SS'),100,'N','Y','D','01a29d7e-4e39-7c3b-8f83-5712ad9680ce','Y',135,4,2,1,'N','N','N','N','N')
;

-- Dec 22, 2026, 7:24:04 PM MYT
UPDATE AD_Field SET DisplayLogic='@AD_InfoWindow_ID:0@=0',Updated=TO_TIMESTAMP('2026-12-22 19:24:04','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=5744
;

-- Dec 22, 2026, 7:24:08 PM MYT
UPDATE AD_Field SET ReadOnlyLogic='@AD_InfoWindow_ID:0@>0',Updated=TO_TIMESTAMP('2026-12-22 19:24:08','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=5655
;

-- Dec 22, 2026, 7:24:18 PM MYT
UPDATE AD_Field SET DisplayLogic='@AD_InfoWindow_ID:0@=0 & (@PrintFormatType@=P | @PrintFormatType@=F | @IsImageField@=Y)',Updated=TO_TIMESTAMP('2026-12-22 19:24:18','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=5675
;

-- Dec 22, 2026, 7:24:23 PM MYT
INSERT INTO AD_Process_Para (AD_Process_Para_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,Name,Description,Help,AD_Process_ID,SeqNo,AD_Reference_ID,IsRange,FieldLength,IsMandatory,ColumnName,IsCentrallyMaintained,EntityType,AD_Element_ID,AD_Process_Para_UU,IsEncrypted,IsAutocomplete,DateRangeOption,IsShowNegateButton) VALUES (200531,0,0,'Y',TO_TIMESTAMP('2026-12-22 19:24:22','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 19:24:22','YYYY-MM-DD HH24:MI:SS'),100,'Info Window','Info and search/select Window','The Info window is used to search and select records as well as display information relevant to the selection.',192,15,19,'N',10,'N','AD_InfoWindow_ID','Y','D',3068,'01a29d7e-d131-7fc1-930c-50562008c9f9','N','N','D','N')
;

-- Dec 22, 2026, 7:24:28 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Selected Rows Only',0,0,'Y',TO_TIMESTAMP('2026-12-22 19:24:28','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 19:24:28','YYYY-MM-DD HH24:MI:SS'),100,201260,'SelectedRowsOnly','D','01a29d7e-e573-7abc-b5d9-7c9154cafa21')
;


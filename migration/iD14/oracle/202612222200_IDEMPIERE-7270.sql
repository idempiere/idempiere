-- IDEMPIERE-7270 Support using Info Window as data source for Print Format
SELECT register_migration_script('202612222200_IDEMPIERE-7270.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 22, 2026, 10:00:51 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,AD_Table_ID,AD_Val_Rule_ID,ColumnName,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,FKConstraintName,FKConstraintType,IsHtml,IsPartitionKey) VALUES (217743,0,'Info Related',489,200141,'AD_InfoRelated_ID',10,'N','N','N','N','N',0,'N',19,0,0,'Y',TO_TIMESTAMP('2026-12-22 22:00:50','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 22:00:50','YYYY-MM-DD HH24:MI:SS'),100,202556,'Y','N','D','N','N','N','Y','01a29e0e-0e3b-7e2c-9931-259d1bbd8753','Y',0,'N','N','ADInfoRelated_ADPrintFmtItem','N','N','N')
;

-- Dec 22, 2026, 10:00:56 PM MYT
ALTER TABLE AD_PrintFormatItem ADD AD_InfoRelated_ID NUMBER(10) DEFAULT NULL 
;

-- Dec 22, 2026, 10:00:56 PM MYT
ALTER TABLE AD_PrintFormatItem ADD CONSTRAINT ADInfoRelated_ADPrintFmtItem FOREIGN KEY (AD_InfoRelated_ID) REFERENCES ad_inforelated(ad_inforelated_id) DEFERRABLE INITIALLY DEFERRED
;

-- Dec 22, 2026, 10:01:06 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLogic,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209301,'Info Related',426,217743,'Y','@AD_InfoWindow_ID:0@>0 & @PrintFormatType@=P',0,175,0,'Y','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-22 22:01:05','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 22:01:05','YYYY-MM-DD HH24:MI:SS'),100,'N','Y','D','01a29e0e-4981-7807-bd6e-0bbff76372cc','Y',175,4,2,1,'N','N','N','N','N')
;

-- Dec 22, 2026, 10:01:06 PM MYT
UPDATE AD_Field SET ReadOnlyLogic='@AD_InfoRelated_ID:0@>0',Updated=TO_TIMESTAMP('2026-12-22 22:01:06','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=209299
;


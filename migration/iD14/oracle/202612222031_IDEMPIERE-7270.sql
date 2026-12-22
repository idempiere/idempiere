-- IDEMPIERE-7270 Support using Info Window as data source for Print Format
SELECT register_migration_script('202612222031_IDEMPIERE-7270.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 22, 2026, 8:31:25 PM MYT
INSERT INTO AD_Element (AD_Element_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,ColumnName,Name,Description,PrintName,EntityType,AD_Element_UU) VALUES (204144,0,0,'Y',TO_TIMESTAMP('2026-12-22 20:31:25','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 20:31:25','YYYY-MM-DD HH24:MI:SS'),100,'IsUseInfoWindow','Use Info Window','Use Info Window as datasource for Print Format','Use Info Window','D','01a29dbc-305d-7754-b74e-5a70849337ee')
;

-- Dec 22, 2026, 8:31:38 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,AD_Table_ID,ColumnName,DefaultValue,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217742,0,'Use Info Window','Use Info Window as datasource for Print Format',493,'IsUseInfoWindow','N',1,'N','N','Y','N','N',0,'N',20,0,0,'Y',TO_TIMESTAMP('2026-12-22 20:31:37','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 20:31:37','YYYY-MM-DD HH24:MI:SS'),100,204144,'N','N','D','N','N','N','Y','01a29dbc-615d-702b-bb29-c5f19a963224','Y',0,'N','N','N','N')
;

-- Dec 22, 2026, 8:31:43 PM MYT
ALTER TABLE AD_PrintFormat ADD IsUseInfoWindow CHAR(1) DEFAULT 'N' CHECK (IsUseInfoWindow IN ('Y','N')) NOT NULL
;

-- Dec 22, 2026, 8:31:54 PM MYT
UPDATE AD_Field SET SeqNo=66, IsSameLine='Y', SeqNoGrid=66, ReadOnlyLogic='@IsUseInfoWindow:N@=N',Updated=TO_TIMESTAMP('2026-12-22 20:31:54','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=209298
;

-- Dec 22, 2026, 8:31:54 PM MYT
UPDATE AD_Field SET ReadOnlyLogic='@IsUseInfoWindow:N@=Y',Updated=TO_TIMESTAMP('2026-12-22 20:31:54','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=5655
;

-- Dec 22, 2026, 8:31:54 PM MYT
UPDATE AD_Field SET ReadOnlyLogic='@IsUseInfoWindow:N@=Y',Updated=TO_TIMESTAMP('2026-12-22 20:31:54','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=5744
;

-- Dec 22, 2026, 8:32:02 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209300,'Use Info Window','Use Info Window as datasource for Print Format',425,217742,'Y',0,65,0,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-22 20:32:02','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-22 20:32:02','YYYY-MM-DD HH24:MI:SS'),100,'N','Y','D','01a29dbc-c175-7599-9f8d-621b16d8412b','Y',65,2,2,1,'N','N','N','N','N')
;

-- Dec 22, 2026, 8:32:03 PM MYT
UPDATE AD_Field SET DisplayLogic=NULL,Updated=TO_TIMESTAMP('2026-12-22 20:32:03','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=209298
;

-- Dec 22, 2026, 8:32:03 PM MYT
UPDATE AD_Field SET DisplayLogic=NULL,Updated=TO_TIMESTAMP('2026-12-22 20:32:03','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=5744
;


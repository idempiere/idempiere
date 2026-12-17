-- IDEMPIERE-7258 Pluggable and responsive CSS Grid layout engine with optional JSON LayoutConfig for ADTabpanel
SELECT register_migration_script('202612131442_IDEMPIERE-7258.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 13, 2026, 2:42:13 PM MYT
INSERT INTO AD_Reference (AD_Reference_ID,Name,Description,ValidationType,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,EntityType,IsOrderByValue,AD_Reference_UU,ShowInactive) VALUES (200291,'AD_Tab LayoutType','Form layout engine for AD_Tab panel','L',0,0,'Y',TO_TIMESTAMP('2026-12-13 14:42:12','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:42:12','YYYY-MM-DD HH24:MI:SS'),100,'D','N','01a26e23-3e60-7d9f-9506-75612e8af7cf','N')
;

-- Dec 13, 2026, 2:42:20 PM MYT
INSERT INTO AD_Ref_List (AD_Ref_List_ID,Name,AD_Reference_ID,Value,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,EntityType,AD_Ref_List_UU) VALUES (200782,'Grid (Legacy)',200291,'G',0,0,'Y',TO_TIMESTAMP('2026-12-13 14:42:19','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:42:19','YYYY-MM-DD HH24:MI:SS'),100,'D','01a26e23-592c-72a5-8369-2d04e1318f60')
;

-- Dec 13, 2026, 2:42:26 PM MYT
INSERT INTO AD_Ref_List (AD_Ref_List_ID,Name,AD_Reference_ID,Value,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,EntityType,AD_Ref_List_UU) VALUES (200783,'CSS Grid',200291,'C',0,0,'Y',TO_TIMESTAMP('2026-12-13 14:42:26','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:42:26','YYYY-MM-DD HH24:MI:SS'),100,'D','01a26e23-733c-74f1-8c99-ffe39a7c548e')
;

-- Dec 13, 2026, 2:42:34 PM MYT
INSERT INTO AD_Reference (AD_Reference_ID,Name,Description,ValidationType,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,EntityType,IsOrderByValue,AD_Reference_UU,ShowInactive) VALUES (200292,'AD_Field LabelPlacement','Override label placement for AD_Field in CSS Grid layout','L',0,0,'Y',TO_TIMESTAMP('2026-12-13 14:42:33','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:42:33','YYYY-MM-DD HH24:MI:SS'),100,'D','N','01a26e23-90b4-7025-a029-ec841833d2bc','N')
;

-- Dec 13, 2026, 2:42:41 PM MYT
INSERT INTO AD_Ref_List (AD_Ref_List_ID,Name,AD_Reference_ID,Value,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,EntityType,AD_Ref_List_UU) VALUES (200784,'Left',200292,'L',0,0,'Y',TO_TIMESTAMP('2026-12-13 14:42:40','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:42:40','YYYY-MM-DD HH24:MI:SS'),100,'D','01a26e23-ad30-7d12-bbd8-9294db8466ab')
;

-- Dec 13, 2026, 2:42:48 PM MYT
INSERT INTO AD_Ref_List (AD_Ref_List_ID,Name,AD_Reference_ID,Value,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,EntityType,AD_Ref_List_UU) VALUES (200785,'Above',200292,'A',0,0,'Y',TO_TIMESTAMP('2026-12-13 14:42:48','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:42:48','YYYY-MM-DD HH24:MI:SS'),100,'D','01a26e23-c9f9-71b6-bd6b-1908f63574d4')
;

-- Dec 13, 2026, 2:42:56 PM MYT
INSERT INTO AD_Ref_List (AD_Ref_List_ID,Name,AD_Reference_ID,Value,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,EntityType,AD_Ref_List_UU) VALUES (200786,'None',200292,'N',0,0,'Y',TO_TIMESTAMP('2026-12-13 14:42:55','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:42:55','YYYY-MM-DD HH24:MI:SS'),100,'D','01a26e23-e7f8-71d3-a76e-e62d58fd86de')
;

-- Dec 13, 2026, 2:43:03 PM MYT
INSERT INTO AD_Ref_List (AD_Ref_List_ID,Name,AD_Reference_ID,Value,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,EntityType,AD_Ref_List_UU) VALUES (200787,'Card',53000,'R',0,0,'Y',TO_TIMESTAMP('2026-12-13 14:43:02','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:43:02','YYYY-MM-DD HH24:MI:SS'),100,'D','01a26e24-0193-7ad2-a9d7-82a0e82a8775')
;

-- Dec 13, 2026, 2:43:10 PM MYT
INSERT INTO AD_Ref_List (AD_Ref_List_ID,Name,AD_Reference_ID,Value,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,EntityType,AD_Ref_List_UU) VALUES (200788,'Accordion',53000,'A',0,0,'Y',TO_TIMESTAMP('2026-12-13 14:43:09','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:43:09','YYYY-MM-DD HH24:MI:SS'),100,'D','01a26e24-1e60-7d2f-a0bc-43e0818be6b0')
;

-- Dec 13, 2026, 2:45:11 PM MYT
INSERT INTO AD_Element (AD_Element_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,ColumnName,Name,Description,PrintName,EntityType,AD_Element_UU) VALUES (204139,0,0,'Y',TO_TIMESTAMP('2026-12-13 14:45:11','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:45:11','YYYY-MM-DD HH24:MI:SS'),100,'LayoutConfig','Layout Configuration','Optional structured JSON layout definition for CSS Grid / custom tab layouts','Layout Configuration','D','01a26e25-f75d-717c-80e5-b8200d8c68fe')
;

-- Dec 13, 2026, 2:45:20 PM MYT
INSERT INTO AD_Element (AD_Element_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,ColumnName,Name,Description,PrintName,EntityType,AD_Element_UU) VALUES (204140,0,0,'Y',TO_TIMESTAMP('2026-12-13 14:45:19','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:45:19','YYYY-MM-DD HH24:MI:SS'),100,'RowSpan','Row Span','Number of vertical grid rows this field spans in CSS Grid layout','Row Span','D','01a26e26-19fb-74cd-b950-7f320fbcfda0')
;

-- Dec 13, 2026, 2:45:29 PM MYT
INSERT INTO AD_Element (AD_Element_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,ColumnName,Name,Description,PrintName,EntityType,AD_Element_UU) VALUES (204141,0,0,'Y',TO_TIMESTAMP('2026-12-13 14:45:29','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:45:29','YYYY-MM-DD HH24:MI:SS'),100,'LabelPlacement','Label Placement','Override label placement for this field (Left, Above, None)','Label Placement','D','01a26e26-3ec8-756d-90d2-4fdd09847eac')
;

-- Dec 13, 2026, 2:52:18 PM MYT
INSERT INTO AD_Element (AD_Element_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,ColumnName,Name,Description,Help,PrintName,EntityType,AD_Element_UU) VALUES (204142,0,0,'Y',TO_TIMESTAMP('2026-12-13 14:52:17','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:52:17','YYYY-MM-DD HH24:MI:SS'),100,'FormLayoutType','Form Layout Type','Form layout engine for tab panel (Grid, CSS Grid, or custom OSGi layout)','Select the form layout engine used by ADTabpanel (Grid Legacy, CSS Grid, or a custom OSGi layout). Leave blank to inherit the system default.','Form Layout Type','D','01a26e2c-793c-78e1-a238-2d028096ba1d')
;

-- Dec 13, 2026, 2:53:23 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,Help,AD_Table_ID,ColumnName,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Reference_Value_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217730,0,'Form Layout Type','Form layout engine for tab panel (Grid, CSS Grid, or custom OSGi layout)','Select the form layout engine used by ADTabpanel (Grid Legacy, CSS Grid, or a custom OSGi layout). Leave blank to inherit the system default.',106,'FormLayoutType',20,'N','N','N','N','N',0,'N',17,200291,0,0,'Y',TO_TIMESTAMP('2026-12-13 14:53:22','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:53:22','YYYY-MM-DD HH24:MI:SS'),100,204142,'Y','N','D','N','N','N','Y','01a26e2d-799b-7d5e-8352-044dd1b984aa','Y',0,'N','N','N','N')
;

-- Dec 13, 2026, 2:53:37 PM MYT
ALTER TABLE AD_Tab ADD FormLayoutType VARCHAR2(20 CHAR) DEFAULT NULL 
;

-- Dec 13, 2026, 2:53:45 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,AD_Table_ID,ColumnName,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217731,0,'Layout Configuration','Optional structured JSON layout definition for CSS Grid / custom tab layouts',106,'LayoutConfig',0,'N','N','N','N','N',0,'N',200267,0,0,'Y',TO_TIMESTAMP('2026-12-13 14:53:44','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:53:44','YYYY-MM-DD HH24:MI:SS'),100,204139,'Y','N','D','N','N','N','Y','01a26e2d-cf37-7c93-8fea-30ec4e0d5d26','Y',0,'N','N','N','N')
;

-- Dec 13, 2026, 2:53:55 PM MYT
ALTER TABLE AD_Tab ADD LayoutConfig CLOB DEFAULT NULL  CONSTRAINT AD_Tab_LayoutConfig_isjson CHECK (LayoutConfig IS JSON)
;

-- Dec 13, 2026, 2:54:03 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,Help,AD_Table_ID,ColumnName,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Reference_Value_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217732,0,'Form Layout Type','Form layout engine for tab panel (Grid, CSS Grid, or custom OSGi layout)','Select the form layout engine used by ADTabpanel (Grid Legacy, CSS Grid, or a custom OSGi layout). Leave blank to inherit the system default.',466,'FormLayoutType',20,'N','N','N','N','N',0,'N',17,200291,0,0,'Y',TO_TIMESTAMP('2026-12-13 14:54:02','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:54:02','YYYY-MM-DD HH24:MI:SS'),100,204142,'Y','N','D','N','N','N','Y','01a26e2e-1539-7ee9-b23d-f5e46466c21e','Y',0,'N','N','N','N')
;

-- Dec 13, 2026, 2:54:10 PM MYT
ALTER TABLE AD_UserDef_Tab ADD FormLayoutType VARCHAR2(20 CHAR) DEFAULT NULL 
;

-- Dec 13, 2026, 2:54:19 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,AD_Table_ID,ColumnName,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217733,0,'Layout Configuration','Optional structured JSON layout definition for CSS Grid / custom tab layouts',466,'LayoutConfig',0,'N','N','N','N','N',0,'N',200267,0,0,'Y',TO_TIMESTAMP('2026-12-13 14:54:18','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:54:18','YYYY-MM-DD HH24:MI:SS'),100,204139,'Y','N','D','N','N','N','Y','01a26e2e-52d0-7112-ab29-3e93548d3ee9','Y',0,'N','N','N','N')
;

-- Dec 13, 2026, 2:54:26 PM MYT
ALTER TABLE AD_UserDef_Tab ADD LayoutConfig CLOB DEFAULT NULL  CONSTRAINT AD_UserDef_Tab_LayoutConfig_isjson CHECK (LayoutConfig IS JSON)
;

-- Dec 13, 2026, 2:54:34 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,AD_Table_ID,ColumnName,DefaultValue,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217734,0,'Row Span','Number of vertical grid rows this field spans in CSS Grid layout',107,'RowSpan','1',10,'N','N','N','N','N',0,'N',11,0,0,'Y',TO_TIMESTAMP('2026-12-13 14:54:33','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:54:33','YYYY-MM-DD HH24:MI:SS'),100,204140,'Y','N','D','N','N','N','Y','01a26e2e-8e6a-71f9-9d04-3d498e5ee102','Y',0,'N','N','N','N')
;

-- Dec 13, 2026, 2:54:41 PM MYT
ALTER TABLE AD_Field ADD RowSpan NUMBER(10) DEFAULT 1
;

-- Dec 13, 2026, 2:54:50 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,AD_Table_ID,ColumnName,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Reference_Value_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217735,0,'Label Placement','Override label placement for this field (Left, Above, None)',107,'LabelPlacement',1,'N','N','N','N','N',0,'N',17,200292,0,0,'Y',TO_TIMESTAMP('2026-12-13 14:54:49','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:54:49','YYYY-MM-DD HH24:MI:SS'),100,204141,'Y','N','D','N','N','N','Y','01a26e2e-cb9e-77b1-9d0f-521dd9f5836c','Y',0,'N','N','N','N')
;

-- Dec 13, 2026, 2:56:16 PM MYT
ALTER TABLE AD_Field ADD LabelPlacement CHAR(1) DEFAULT NULL 
;

-- Dec 13, 2026, 2:56:26 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,AD_Table_ID,ColumnName,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217736,0,'Row Span','Number of vertical grid rows this field spans in CSS Grid layout',464,'RowSpan',10,'N','N','N','N','N',0,'N',11,0,0,'Y',TO_TIMESTAMP('2026-12-13 14:56:26','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:56:26','YYYY-MM-DD HH24:MI:SS'),100,204140,'Y','N','D','N','N','N','Y','01a26e30-44d2-7cb7-996d-99a6234190ee','Y',0,'N','N','N','N')
;

-- Dec 13, 2026, 2:56:36 PM MYT
ALTER TABLE AD_UserDef_Field ADD RowSpan NUMBER(10) DEFAULT NULL 
;

-- Dec 13, 2026, 2:56:46 PM MYT
INSERT INTO AD_Column (AD_Column_ID,Version,Name,Description,AD_Table_ID,ColumnName,FieldLength,IsKey,IsParent,IsMandatory,IsTranslated,IsIdentifier,SeqNo,IsEncrypted,AD_Reference_ID,AD_Reference_Value_ID,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Element_ID,IsUpdateable,IsSelectionColumn,EntityType,IsSyncDatabase,IsAlwaysUpdateable,IsAutocomplete,IsAllowLogging,AD_Column_UU,IsAllowCopy,SeqNoSelection,IsToolbarButton,IsSecure,IsHtml,IsPartitionKey) VALUES (217737,0,'Label Placement','Override label placement for this field (Left, Above, None)',464,'LabelPlacement',1,'N','N','N','N','N',0,'N',17,200292,0,0,'Y',TO_TIMESTAMP('2026-12-13 14:56:46','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 14:56:46','YYYY-MM-DD HH24:MI:SS'),100,204141,'Y','N','D','N','N','N','Y','01a26e30-9338-760f-8187-c6948de42991','Y',0,'N','N','N','N')
;

-- Dec 13, 2026, 2:56:56 PM MYT
ALTER TABLE AD_UserDef_Field ADD LabelPlacement CHAR(1) DEFAULT NULL 
;


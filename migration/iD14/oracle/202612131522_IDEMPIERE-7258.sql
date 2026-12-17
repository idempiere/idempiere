-- IDEMPIERE-7258 Pluggable and responsive CSS Grid layout engine with optional JSON LayoutConfig for ADTabpanel
SELECT register_migration_script('202612131522_IDEMPIERE-7258.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 13, 2026, 3:22:45 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,Help,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209287,'Form Layout Type','Form layout engine for tab panel (Grid, CSS Grid, or custom OSGi layout)','Select the form layout engine used by ADTabpanel (Grid Legacy, CSS Grid, or a custom OSGi layout). Leave blank to inherit the system default.',106,217730,'Y',0,112,0,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:22:44','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:22:44','YYYY-MM-DD HH24:MI:SS'),100,'N','Y','D','01a26e48-5bc6-7eb1-88e0-89a440c088a3','Y',370,4,2,1,'N','N','N','N','N')
;

-- Dec 13, 2026, 3:22:55 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209288,'Layout Configuration','Optional structured JSON layout definition for CSS Grid / custom tab layouts',106,217731,'Y',0,115,0,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:22:54','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:22:54','YYYY-MM-DD HH24:MI:SS'),100,'N','Y','D','01a26e48-821d-712f-ac92-4ab70c9f8a89','N',380,1,5,6,'N','N','N','N','N')
;

-- Dec 13, 2026, 3:23:03 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,AD_FieldGroup_ID,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209289,'Row Span','Number of vertical grid rows this field spans in CSS Grid layout',107,217734,'Y',0,312,0,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:23:03','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:23:03','YYYY-MM-DD HH24:MI:SS'),100,'N','Y',200001,'D','01a26e48-a351-74bb-bd96-66de243b44b9','Y',520,4,2,1,'N','N','N','N','N')
;

-- Dec 13, 2026, 3:23:11 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,AD_FieldGroup_ID,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209290,'Label Placement','Override label placement for this field (Left, Above, None)',107,217735,'Y',0,315,0,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:23:11','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:23:11','YYYY-MM-DD HH24:MI:SS'),100,'N','Y',200001,'D','01a26e48-c28a-7a74-9e74-57d35dc37684','Y',530,1,2,1,'N','N','N','N','N')
;

-- Dec 13, 2026, 3:23:21 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,Help,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209291,'Form Layout Type','Form layout engine for tab panel (Grid, CSS Grid, or custom OSGi layout)','Select the form layout engine used by ADTabpanel (Grid Legacy, CSS Grid, or a custom OSGi layout). Leave blank to inherit the system default.',394,217732,'Y',0,200,0,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:23:20','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:23:20','YYYY-MM-DD HH24:MI:SS'),100,'N','Y','D','01a26e48-e687-7dad-aed1-af098bcf4c6b','Y',200,1,2,1,'N','N','N','N','N')
;

-- Dec 13, 2026, 3:23:29 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209292,'Layout Configuration','Optional structured JSON layout definition for CSS Grid / custom tab layouts',394,217733,'Y',0,210,0,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:23:28','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:23:28','YYYY-MM-DD HH24:MI:SS'),100,'N','Y','D','01a26e49-07be-7a58-8cad-12bd1c412352','N',210,1,5,6,'N','N','N','N','N')
;

-- Dec 13, 2026, 3:23:38 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,AD_FieldGroup_ID,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209293,'Row Span','Number of vertical grid rows this field spans in CSS Grid layout',395,217736,'Y',0,212,0,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:23:38','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:23:38','YYYY-MM-DD HH24:MI:SS'),100,'N','Y',200001,'D','01a26e49-2b5c-741d-a391-5175dea5f045','Y',310,4,2,1,'N','N','N','N','N')
;

-- Dec 13, 2026, 3:23:47 PM MYT
INSERT INTO AD_Field (AD_Field_ID,Name,Description,AD_Tab_ID,AD_Column_ID,IsDisplayed,DisplayLength,SeqNo,SortNo,IsSameLine,IsHeading,IsFieldOnly,IsEncrypted,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,IsReadOnly,IsCentrallyMaintained,AD_FieldGroup_ID,EntityType,AD_Field_UU,IsDisplayedGrid,SeqNoGrid,XPosition,ColumnSpan,NumLines,IsQuickEntry,IsDefaultFocus,IsAdvancedField,IsQuickForm,IsHtml) VALUES (209294,'Label Placement','Override label placement for this field (Left, Above, None)',395,217737,'Y',0,215,0,'N','N','N','N',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:23:46','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:23:46','YYYY-MM-DD HH24:MI:SS'),100,'N','Y',200001,'D','01a26e49-4dc3-7cd8-bec6-0d7b37f085c8','Y',320,1,2,1,'N','N','N','N','N')
;

-- Dec 13, 2026, 3:25:16 PM MYT
INSERT INTO AD_ViewColumn (AD_Client_ID,AD_Org_ID,AD_ViewColumn_ID,AD_ViewColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_ViewComponent_ID,ColumnName,ColumnSQL,SeqNo) VALUES (0,0,217776,'01a26e4a-a954-79e7-986a-b22a7f92398a',TO_TIMESTAMP('2026-12-13 15:25:15','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-13 15:25:15','YYYY-MM-DD HH24:MI:SS'),100,200011,'FormLayoutType','t.FormLayoutType',450)
;

-- Dec 13, 2026, 3:25:23 PM MYT
INSERT INTO AD_ViewColumn (AD_Client_ID,AD_Org_ID,AD_ViewColumn_ID,AD_ViewColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_ViewComponent_ID,ColumnName,ColumnSQL,SeqNo) VALUES (0,0,217777,'01a26e4a-c543-7dee-98d0-2adcd5638f54',TO_TIMESTAMP('2026-12-13 15:25:23','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-13 15:25:23','YYYY-MM-DD HH24:MI:SS'),100,200011,'LayoutConfig','t.LayoutConfig',460)
;

-- Dec 13, 2026, 3:25:31 PM MYT
INSERT INTO AD_ViewColumn (AD_Client_ID,AD_Org_ID,AD_ViewColumn_ID,AD_ViewColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_ViewComponent_ID,ColumnName,ColumnSQL,SeqNo) VALUES (0,0,217778,'01a26e4a-e51e-714c-9c56-43b66a436e84',TO_TIMESTAMP('2026-12-13 15:25:31','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-13 15:25:31','YYYY-MM-DD HH24:MI:SS'),100,200012,'FormLayoutType','t.FormLayoutType',460)
;

-- Dec 13, 2026, 3:25:39 PM MYT
INSERT INTO AD_ViewColumn (AD_Client_ID,AD_Org_ID,AD_ViewColumn_ID,AD_ViewColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_ViewComponent_ID,ColumnName,ColumnSQL,SeqNo) VALUES (0,0,217779,'01a26e4b-0361-73ee-bbad-a28d7d336663',TO_TIMESTAMP('2026-12-13 15:25:38','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-13 15:25:38','YYYY-MM-DD HH24:MI:SS'),100,200012,'LayoutConfig','t.LayoutConfig',470)
;

-- Dec 13, 2026, 3:27:44 PM MYT
INSERT INTO AD_ViewColumn (AD_Client_ID,AD_Org_ID,AD_ViewColumn_ID,AD_ViewColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_ViewComponent_ID,ColumnName,ColumnSQL,SeqNo) VALUES (0,0,217780,'01a26e4c-ec22-72ed-aa95-6a84c0bad7e5',TO_TIMESTAMP('2026-12-13 15:27:43','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-13 15:27:43','YYYY-MM-DD HH24:MI:SS'),100,200008,'RowSpan','f.RowSpan',730)
;

-- Dec 13, 2026, 3:27:58 PM MYT
INSERT INTO AD_ViewColumn (AD_Client_ID,AD_Org_ID,AD_ViewColumn_ID,AD_ViewColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_ViewComponent_ID,ColumnName,ColumnSQL,SeqNo) VALUES (0,0,217781,'01a26e4d-2288-7927-9ee4-fae50bb2d83b',TO_TIMESTAMP('2026-12-13 15:27:57','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-13 15:27:57','YYYY-MM-DD HH24:MI:SS'),100,200008,'LabelPlacement','f.LabelPlacement',740)
;

-- Dec 13, 2026, 3:28:06 PM MYT
INSERT INTO AD_ViewColumn (AD_Client_ID,AD_Org_ID,AD_ViewColumn_ID,AD_ViewColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_ViewComponent_ID,ColumnName,ColumnSQL,SeqNo) VALUES (0,0,217782,'01a26e4d-408d-79ce-a07b-6d233c493118',TO_TIMESTAMP('2026-12-13 15:28:05','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-13 15:28:05','YYYY-MM-DD HH24:MI:SS'),100,200008,'AD_FieldGroup_UU','fg.AD_FieldGroup_UU',750)
;

-- Dec 13, 2026, 3:28:14 PM MYT
INSERT INTO AD_ViewColumn (AD_Client_ID,AD_Org_ID,AD_ViewColumn_ID,AD_ViewColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_ViewComponent_ID,ColumnName,ColumnSQL,SeqNo) VALUES (0,0,217783,'01a26e4d-6155-7942-88b6-efba99d0d165',TO_TIMESTAMP('2026-12-13 15:28:13','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-13 15:28:13','YYYY-MM-DD HH24:MI:SS'),100,200009,'RowSpan','f.RowSpan',740)
;

-- Dec 13, 2026, 3:28:25 PM MYT
INSERT INTO AD_ViewColumn (AD_Client_ID,AD_Org_ID,AD_ViewColumn_ID,AD_ViewColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_ViewComponent_ID,ColumnName,ColumnSQL,SeqNo) VALUES (0,0,217784,'01a26e4d-89c0-757e-a972-f1d22fb987c6',TO_TIMESTAMP('2026-12-13 15:28:24','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-13 15:28:24','YYYY-MM-DD HH24:MI:SS'),100,200009,'LabelPlacement','f.LabelPlacement',750)
;

-- Dec 13, 2026, 3:28:34 PM MYT
INSERT INTO AD_ViewColumn (AD_Client_ID,AD_Org_ID,AD_ViewColumn_ID,AD_ViewColumn_UU,Created,CreatedBy,EntityType,IsActive,Updated,UpdatedBy,AD_ViewComponent_ID,ColumnName,ColumnSQL,SeqNo) VALUES (0,0,217785,'01a26e4d-b004-7131-b16e-182f5520e816',TO_TIMESTAMP('2026-12-13 15:28:34','YYYY-MM-DD HH24:MI:SS'),100,'D','Y',TO_TIMESTAMP('2026-12-13 15:28:34','YYYY-MM-DD HH24:MI:SS'),100,200009,'AD_FieldGroup_UU','fg.AD_FieldGroup_UU',760)
;

-- Dec 13, 2026, 3:28:43 PM MYT
CREATE OR REPLACE VIEW AD_Tab_v(AD_Tab_ID, AD_Window_ID, AD_Table_ID, Name, Description, Help, SeqNo, IsSingleRow, HasTree, IsInfoTab, ReplicationType, TableName, AccessLevel, IsSecurityEnabled, IsDeleteable, IsHighVolume, IsView, hasassociation, IsTranslationTab, IsReadOnly, AD_Image_ID, TabLevel, WhereClause, OrderByClause, CommitWarning, ReadOnlyLogic, DisplayLogic, AD_Column_ID, AD_Process_ID, IsSortTab, IsInsertRecord, IsAdvancedTab, AD_ColumnSortOrder_ID, AD_ColumnSortYesNo_ID, Included_Tab_ID, Parent_Column_ID, AD_Tab_UU, AD_Table_UU, TreeDisplayedOn, MaxQueryRecords, IsAllowAdvancedLookup, IsLookupOnlySelection, AD_TabType, entitytype, FormLayoutType, LayoutConfig) AS SELECT t.ad_tab_id AS AD_Tab_ID, t.ad_window_id AS AD_Window_ID, t.ad_table_id AS AD_Table_ID, t.name AS Name, t.description AS Description, t.help AS Help, t.seqno AS SeqNo, t.issinglerow AS IsSingleRow, t.hastree AS HasTree, t.isinfotab AS IsInfoTab, tbl.replicationtype AS ReplicationType, tbl.tablename AS TableName, tbl.accesslevel AS AccessLevel, tbl.issecurityenabled AS IsSecurityEnabled, tbl.isdeleteable AS IsDeleteable, COALESCE(t.IsHighVolume, tbl.IsHighVolume) AS IsHighVolume, tbl.isview AS IsView, CAST('N' AS char(1)) AS hasassociation, t.istranslationtab AS IsTranslationTab, t.isreadonly AS IsReadOnly, t.ad_image_id AS AD_Image_ID, t.tablevel AS TabLevel, t.whereclause AS WhereClause, t.orderbyclause AS OrderByClause, t.commitwarning AS CommitWarning, t.readonlylogic AS ReadOnlyLogic, t.displaylogic AS DisplayLogic, t.ad_column_id AS AD_Column_ID, t.ad_process_id AS AD_Process_ID, t.issorttab AS IsSortTab, t.isinsertrecord AS IsInsertRecord, t.isadvancedtab AS IsAdvancedTab, t.ad_columnsortorder_id AS AD_ColumnSortOrder_ID, t.ad_columnsortyesno_id AS AD_ColumnSortYesNo_ID, t.included_tab_id AS Included_Tab_ID, t.parent_column_id AS Parent_Column_ID, t.ad_tab_uu AS AD_Tab_UU, tbl.ad_table_uu AS AD_Table_UU, t.treedisplayedon AS TreeDisplayedOn, t.maxqueryrecords AS MaxQueryRecords, t.isallowadvancedlookup AS IsAllowAdvancedLookup, t.islookuponlyselection AS IsLookupOnlySelection, t.ad_tabtype AS AD_TabType, t.entitytype AS entitytype, t.FormLayoutType AS FormLayoutType, t.LayoutConfig AS LayoutConfig FROM ad_tab t
JOIN ad_table tbl ON t.ad_table_id = tbl.ad_table_id WHERE t.isactive = 'Y' AND tbl.isactive = 'Y'
;

-- Dec 13, 2026, 3:28:56 PM MYT
CREATE OR REPLACE VIEW AD_Tab_vt(AD_Language, AD_Tab_ID, AD_Window_ID, AD_Table_ID, Name, Description, Help, SeqNo, IsSingleRow, HasTree, IsInfoTab, ReplicationType, TableName, AccessLevel, IsSecurityEnabled, IsDeleteable, IsHighVolume, IsView, hasassociation, IsTranslationTab, IsReadOnly, AD_Image_ID, TabLevel, WhereClause, OrderByClause, CommitWarning, ReadOnlyLogic, DisplayLogic, AD_Column_ID, AD_Process_ID, IsSortTab, IsInsertRecord, IsAdvancedTab, AD_ColumnSortOrder_ID, AD_ColumnSortYesNo_ID, Included_Tab_ID, Parent_Column_ID, AD_Tab_UU, AD_Table_UU, TreeDisplayedOn, MaxQueryRecords, IsAllowAdvancedLookup, IsLookupOnlySelection, AD_TabType, entitytype, FormLayoutType, LayoutConfig) AS SELECT trl.ad_language AS AD_Language, t.ad_tab_id AS AD_Tab_ID, t.ad_window_id AS AD_Window_ID, t.ad_table_id AS AD_Table_ID, trl.name AS Name, trl.description AS Description, trl.help AS Help, t.seqno AS SeqNo, t.issinglerow AS IsSingleRow, t.hastree AS HasTree, t.isinfotab AS IsInfoTab, tbl.replicationtype AS ReplicationType, tbl.tablename AS TableName, tbl.accesslevel AS AccessLevel, tbl.issecurityenabled AS IsSecurityEnabled, tbl.isdeleteable AS IsDeleteable, COALESCE(t.IsHighVolume, tbl.IsHighVolume) AS IsHighVolume, tbl.isview AS IsView, CAST('N' AS char(1)) AS hasassociation, t.istranslationtab AS IsTranslationTab, t.isreadonly AS IsReadOnly, t.ad_image_id AS AD_Image_ID, t.tablevel AS TabLevel, t.whereclause AS WhereClause, t.orderbyclause AS OrderByClause, trl.commitwarning AS CommitWarning, t.readonlylogic AS ReadOnlyLogic, t.displaylogic AS DisplayLogic, t.ad_column_id AS AD_Column_ID, t.ad_process_id AS AD_Process_ID, t.issorttab AS IsSortTab, t.isinsertrecord AS IsInsertRecord, t.isadvancedtab AS IsAdvancedTab, t.ad_columnsortorder_id AS AD_ColumnSortOrder_ID, t.ad_columnsortyesno_id AS AD_ColumnSortYesNo_ID, t.included_tab_id AS Included_Tab_ID, t.parent_column_id AS Parent_Column_ID, t.ad_tab_uu AS AD_Tab_UU, tbl.ad_table_uu AS AD_Table_UU, t.treedisplayedon AS TreeDisplayedOn, t.maxqueryrecords AS MaxQueryRecords, t.isallowadvancedlookup AS IsAllowAdvancedLookup, t.islookuponlyselection AS IsLookupOnlySelection, t.ad_tabtype AS AD_TabType, t.entitytype AS entitytype, t.FormLayoutType AS FormLayoutType, t.LayoutConfig AS LayoutConfig FROM ad_tab t
JOIN ad_table tbl ON t.ad_table_id = tbl.ad_table_id
JOIN ad_tab_trl trl ON t.ad_tab_id = trl.ad_tab_id WHERE t.isactive = 'Y' AND tbl.isactive = 'Y'
;

-- Dec 13, 2026, 3:29:03 PM MYT
CREATE OR REPLACE VIEW AD_Field_v(AD_Window_ID, AD_Tab_ID, AD_Field_ID, AD_Table_ID, AD_Column_ID, Name, Description, Help, IsDisplayed, DisplayLogic, DisplayLength, SeqNo, SortNo, IsSameLine, IsHeading, IsFieldOnly, IsReadOnly, isencryptedfield, ObscureType, ColumnName, ColumnSQL, FieldLength, VFormat, DefaultValue, IsKey, IsParent, IsMandatory, IsIdentifier, IsTranslated, AD_Reference_Value_ID, Callout, AD_Reference_ID, AD_Val_Rule_ID, AD_Process_ID, IsAlwaysUpdateable, ReadOnlyLogic, MandatoryLogic, IsUpdateable, isencryptedcolumn, IsSelectionColumn, TableName, ValueMin, ValueMax, fieldgroup, validationcode, Included_Tab_ID, FieldGroupType, IsCollapsedByDefault, InfoFactoryClass, IsAutocomplete, IsAllowCopy, IsDisplayedGrid, SeqNoGrid, SeqNoSelection, XPosition, ColumnSpan, NumLines, IsToolbarButton, FormatPattern, IsAdvancedField, IsDefaultFocus, AD_Chart_ID, AD_LabelStyle_ID, AD_FieldStyle_ID, PA_DashboardContent_ID, Placeholder, IsHtml, IsQuickForm, AD_Val_Rule_Lookup_ID, validationcodelookup, alwaysupdatablelogic, AD_InfoWindow_ID, entitytype, RowSpan, LabelPlacement, AD_FieldGroup_UU)
AS SELECT t.ad_window_id AS AD_Window_ID, f.ad_tab_id AS AD_Tab_ID, f.ad_field_id AS AD_Field_ID, tbl.ad_table_id AS AD_Table_ID, f.ad_column_id AS AD_Column_ID, f.name AS Name, f.description AS Description, f.help AS Help, f.isdisplayed AS IsDisplayed, f.displaylogic AS DisplayLogic, f.displaylength AS DisplayLength, f.seqno AS SeqNo, f.sortno AS SortNo, f.issameline AS IsSameLine, f.isheading AS IsHeading, f.isfieldonly AS IsFieldOnly, f.isreadonly AS IsReadOnly, f.isencrypted AS isencryptedfield, f.obscuretype AS ObscureType, c.columnname AS ColumnName, COALESCE(f.columnsql, c.columnsql) AS ColumnSQL, c.fieldlength AS FieldLength, COALESCE(f.vformat, c.vformat) AS VFormat, COALESCE(f.defaultvalue, c.defaultvalue) AS DefaultValue, c.iskey AS IsKey, c.isparent AS IsParent, COALESCE(f.ismandatory, c.ismandatory) AS IsMandatory, c.isidentifier AS IsIdentifier, c.istranslated AS IsTranslated, COALESCE(f.ad_reference_value_id, c.ad_reference_value_id) AS AD_Reference_Value_ID, c.callout AS Callout, COALESCE(f.ad_reference_id, c.ad_reference_id) AS AD_Reference_ID, COALESCE(f.ad_val_rule_id, c.ad_val_rule_id) AS AD_Val_Rule_ID, c.ad_process_id AS AD_Process_ID, COALESCE(f.isalwaysupdateable, c.isalwaysupdateable) AS IsAlwaysUpdateable, COALESCE(f.readonlylogic, c.readonlylogic) AS ReadOnlyLogic, COALESCE(f.mandatorylogic, c.mandatorylogic) AS MandatoryLogic, COALESCE(f.isupdateable, c.isupdateable) AS IsUpdateable, c.isencrypted AS isencryptedcolumn, COALESCE(f.isselectioncolumn, c.isselectioncolumn) AS IsSelectionColumn, tbl.tablename AS TableName, c.valuemin AS ValueMin, c.valuemax AS ValueMax, fg.name AS fieldgroup, vr.code AS validationcode, f.included_tab_id AS Included_Tab_ID, fg.fieldgrouptype AS FieldGroupType, fg.iscollapsedbydefault AS IsCollapsedByDefault, COALESCE(f.infofactoryclass, c.infofactoryclass) AS InfoFactoryClass, c.isautocomplete AS IsAutocomplete, COALESCE(f.isallowcopy, c.isallowcopy) AS IsAllowCopy, f.isdisplayedgrid AS IsDisplayedGrid,
f.seqnogrid AS SeqNoGrid, c.seqnoselection AS SeqNoSelection, f.xposition AS XPosition, f.columnspan AS ColumnSpan, f.numlines AS NumLines, COALESCE(f.istoolbarbutton, c.istoolbarbutton) AS IsToolbarButton, c.formatpattern AS FormatPattern, f.isadvancedfield AS IsAdvancedField, f.isdefaultfocus AS IsDefaultFocus, COALESCE(f.ad_chart_id, c.ad_chart_id) AS AD_Chart_ID, f.ad_labelstyle_id AS AD_LabelStyle_ID, f.ad_fieldstyle_id AS AD_FieldStyle_ID, c.pa_dashboardcontent_id AS PA_DashboardContent_ID, COALESCE(f.placeholder, c.placeholder) AS Placeholder, COALESCE(f.ishtml, c.ishtml) AS IsHtml, f.isquickform AS IsQuickForm, COALESCE(f.ad_val_rule_lookup_id, c.ad_val_rule_lookup_id) AS AD_Val_Rule_Lookup_ID, vrf.code AS validationcodelookup, COALESCE(f.alwaysupdatablelogic, c.alwaysupdatablelogic) AS alwaysupdatablelogic, c.ad_infowindow_id AS AD_InfoWindow_ID, f.entitytype AS entitytype, f.RowSpan AS RowSpan, f.LabelPlacement AS LabelPlacement, fg.AD_FieldGroup_UU AS AD_FieldGroup_UU FROM ad_field f
JOIN ad_tab t ON f.ad_tab_id = t.ad_tab_id
LEFT JOIN ad_fieldgroup fg ON f.ad_fieldgroup_id = fg.ad_fieldgroup_id
LEFT JOIN ad_column c ON f.ad_column_id = c.ad_column_id
JOIN ad_table tbl ON c.ad_table_id = tbl.ad_table_id
LEFT JOIN ad_val_rule vr ON vr.ad_val_rule_id = COALESCE(f.ad_val_rule_id, c.ad_val_rule_id)
LEFT JOIN ad_val_rule vrf ON vrf.ad_val_rule_id = COALESCE(f.ad_val_rule_lookup_id, c.ad_val_rule_lookup_id) WHERE f.isactive = 'Y' AND c.isactive = 'Y'
;

-- Dec 13, 2026, 3:29:11 PM MYT
CREATE OR REPLACE VIEW AD_Field_vt(AD_Language, AD_Window_ID, AD_Tab_ID, AD_Field_ID, AD_Table_ID, AD_Column_ID, Name, Description, Help, IsDisplayed, DisplayLogic, DisplayLength, SeqNo, SortNo, IsSameLine, IsHeading, IsFieldOnly, IsReadOnly, isencryptedfield, ObscureType, ColumnName, ColumnSQL, FieldLength, VFormat, DefaultValue, IsKey, IsParent, IsMandatory, IsIdentifier, IsTranslated, AD_Reference_Value_ID, Callout, AD_Reference_ID, AD_Val_Rule_ID, AD_Process_ID, IsAlwaysUpdateable, ReadOnlyLogic, MandatoryLogic, IsUpdateable, isencryptedcolumn, IsSelectionColumn, TableName, ValueMin, ValueMax, fieldgroup, validationcode, Included_Tab_ID, FieldGroupType, IsCollapsedByDefault, InfoFactoryClass, IsAutocomplete, IsAllowCopy, IsDisplayedGrid, SeqNoGrid, SeqNoSelection, XPosition, ColumnSpan, NumLines, IsToolbarButton, FormatPattern, IsAdvancedField, IsDefaultFocus, AD_Chart_ID, AD_LabelStyle_ID, AD_FieldStyle_ID, PA_DashboardContent_ID, Placeholder, IsHtml, IsQuickForm, AD_Val_Rule_Lookup_ID, validationcodelookup, alwaysupdatablelogic, AD_InfoWindow_ID, entitytype, RowSpan, LabelPlacement, AD_FieldGroup_UU)
AS SELECT trl.ad_language AS AD_Language, t.ad_window_id AS AD_Window_ID, f.ad_tab_id AS AD_Tab_ID, f.ad_field_id AS AD_Field_ID, tbl.ad_table_id AS AD_Table_ID, f.ad_column_id AS AD_Column_ID, trl.name AS Name, trl.description AS Description, trl.help AS Help, f.isdisplayed AS IsDisplayed, f.displaylogic AS DisplayLogic, f.displaylength AS DisplayLength, f.seqno AS SeqNo, f.sortno AS SortNo, f.issameline AS IsSameLine, f.isheading AS IsHeading, f.isfieldonly AS IsFieldOnly, f.isreadonly AS IsReadOnly, f.isencrypted AS isencryptedfield, f.obscuretype AS ObscureType, c.columnname AS ColumnName, COALESCE(f.columnsql, c.columnsql) AS ColumnSQL, c.fieldlength AS FieldLength, COALESCE(f.vformat, c.vformat) AS VFormat, COALESCE(f.defaultvalue, c.defaultvalue) AS DefaultValue, c.iskey AS IsKey, c.isparent AS IsParent, COALESCE(f.ismandatory, c.ismandatory) AS IsMandatory, c.isidentifier AS IsIdentifier, c.istranslated AS IsTranslated, COALESCE(f.ad_reference_value_id, c.ad_reference_value_id) AS AD_Reference_Value_ID, c.callout AS Callout, COALESCE(f.ad_reference_id, c.ad_reference_id) AS AD_Reference_ID, COALESCE(f.ad_val_rule_id, c.ad_val_rule_id) AS AD_Val_Rule_ID, c.ad_process_id AS AD_Process_ID, COALESCE(f.isalwaysupdateable, c.isalwaysupdateable) AS IsAlwaysUpdateable, COALESCE(f.readonlylogic, c.readonlylogic) AS ReadOnlyLogic, COALESCE(f.mandatorylogic, c.mandatorylogic) AS MandatoryLogic, COALESCE(f.isupdateable, c.isupdateable) AS IsUpdateable, c.isencrypted AS isencryptedcolumn, COALESCE(f.isselectioncolumn, c.isselectioncolumn) AS IsSelectionColumn, tbl.tablename AS TableName, c.valuemin AS ValueMin, c.valuemax AS ValueMax, fgt.name AS fieldgroup, vr.code AS validationcode, f.included_tab_id AS Included_Tab_ID, fg.fieldgrouptype AS FieldGroupType, fg.iscollapsedbydefault AS IsCollapsedByDefault, COALESCE(f.infofactoryclass, c.infofactoryclass) AS InfoFactoryClass, c.isautocomplete AS IsAutocomplete, COALESCE(f.isallowcopy, c.isallowcopy) AS IsAllowCopy, f.isdisplayedgrid AS IsDisplayedGrid,
f.seqnogrid AS SeqNoGrid, c.seqnoselection AS SeqNoSelection, f.xposition AS XPosition, f.columnspan AS ColumnSpan, f.numlines AS NumLines, COALESCE(f.istoolbarbutton, c.istoolbarbutton) AS IsToolbarButton, c.formatpattern AS FormatPattern, f.isadvancedfield AS IsAdvancedField, f.isdefaultfocus AS IsDefaultFocus, COALESCE(f.ad_chart_id, c.ad_chart_id) AS AD_Chart_ID, f.ad_labelstyle_id AS AD_LabelStyle_ID, f.ad_fieldstyle_id AS AD_FieldStyle_ID, c.pa_dashboardcontent_id AS PA_DashboardContent_ID, COALESCE(trl.placeholder, ct.placeholder) AS Placeholder, COALESCE(f.ishtml, c.ishtml) AS IsHtml, f.isquickform AS IsQuickForm, COALESCE(f.ad_val_rule_lookup_id, c.ad_val_rule_lookup_id) AS AD_Val_Rule_Lookup_ID, vrf.code AS validationcodelookup, COALESCE(f.alwaysupdatablelogic, c.alwaysupdatablelogic) AS alwaysupdatablelogic, c.ad_infowindow_id AS AD_InfoWindow_ID, f.entitytype AS entitytype, f.RowSpan AS RowSpan, f.LabelPlacement AS LabelPlacement, fg.AD_FieldGroup_UU AS AD_FieldGroup_UU FROM ad_field f
JOIN ad_field_trl trl ON f.ad_field_id = trl.ad_field_id
JOIN ad_tab t ON f.ad_tab_id = t.ad_tab_id
LEFT JOIN ad_fieldgroup fg ON f.ad_fieldgroup_id = fg.ad_fieldgroup_id
LEFT JOIN ad_fieldgroup_trl fgt ON f.ad_fieldgroup_id = fgt.ad_fieldgroup_id AND trl.ad_language = fgt.ad_language
LEFT JOIN ad_column c ON f.ad_column_id = c.ad_column_id
LEFT JOIN ad_column_trl ct ON f.ad_column_id = ct.ad_column_id AND trl.ad_language = ct.ad_language
JOIN ad_table tbl ON c.ad_table_id = tbl.ad_table_id
LEFT JOIN ad_val_rule vr ON vr.ad_val_rule_id = COALESCE(f.ad_val_rule_id, c.ad_val_rule_id)
LEFT JOIN ad_val_rule vrf ON vrf.ad_val_rule_id = COALESCE(f.ad_val_rule_lookup_id, c.ad_val_rule_lookup_id) WHERE f.isactive = 'Y' AND c.isactive = 'Y'
;

-- Dec 13, 2026, 3:30:25 PM MYT
INSERT INTO AD_SysConfig (AD_SysConfig_ID,AD_Client_ID,AD_Org_ID,Created,Updated,CreatedBy,UpdatedBy,IsActive,Name,Value,Description,EntityType,ConfigurationLevel,AD_SysConfig_UU) VALUES (200342,0,0,TO_TIMESTAMP('2026-12-13 15:30:25','YYYY-MM-DD HH24:MI:SS'),TO_TIMESTAMP('2026-12-13 15:30:25','YYYY-MM-DD HH24:MI:SS'),100,100,'Y','ZK_TABPANEL_LAYOUT','G','Default ADTabpanel form layout type (G=Legacy Grid, C=CSS Grid, or plugin key)','D','O','01a26e4f-6225-7c4b-bc26-ca5ec07ec69f')
;

-- Dec 13, 2026, 3:30:33 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Invalid Layout Configuration JSON: {0}',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:30:32','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:30:32','YYYY-MM-DD HH24:MI:SS'),100,201098,'InvalidLayoutConfig','D','01a26e4f-7fa6-7384-b690-d70b45676508')
;

-- Dec 13, 2026, 3:30:42 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Visual Layout',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:30:41','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:30:41','YYYY-MM-DD HH24:MI:SS'),100,201099,'TabEditorVisualLayout','D','01a26e4f-a0f2-7581-9910-8d7e74a2c04e')
;

-- Dec 13, 2026, 3:30:50 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','JSON & Preview',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:30:49','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:30:49','YYYY-MM-DD HH24:MI:SS'),100,201100,'TabEditorJsonSource','D','01a26e4f-c0a4-7905-a11c-da806baf5cdc')
;

-- Dec 13, 2026, 3:30:59 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Generate JSON from Fields',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:30:58','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:30:58','YYYY-MM-DD HH24:MI:SS'),100,201101,'TabEditorGenerateJson','D','01a26e4f-e429-7909-a3b4-e6a3dadb2870')
;

-- Dec 13, 2026, 3:31:08 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Copy Layout from Tab',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:31:07','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:31:07','YYYY-MM-DD HH24:MI:SS'),100,201102,'TabEditorCopyFromTab','D','01a26e50-0827-79f4-a21a-cdb4232cbcbd')
;

-- Dec 13, 2026, 3:31:20 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Add Container',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:31:19','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:31:19','YYYY-MM-DD HH24:MI:SS'),100,201103,'TabEditorAddContainer','D','01a26e50-35e4-7f18-97af-11d7b843e4de')
;

-- Dec 13, 2026, 3:31:28 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Desktop',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:31:28','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:31:28','YYYY-MM-DD HH24:MI:SS'),100,201104,'TabEditorPreviewDesktop','D','01a26e50-572f-7a8a-b7fa-c801493a049e')
;

-- Dec 13, 2026, 3:31:39 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Tablet',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:31:38','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:31:38','YYYY-MM-DD HH24:MI:SS'),100,201105,'TabEditorPreviewTablet','D','01a26e50-81c0-7eb6-8edf-77ab01ed4ab8')
;

-- Dec 13, 2026, 3:31:53 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('I','Mobile',0,0,'Y',TO_TIMESTAMP('2026-12-13 15:31:52','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-13 15:31:52','YYYY-MM-DD HH24:MI:SS'),100,201106,'TabEditorPreviewMobile','D','01a26e50-b75b-7cfb-af80-e4d09855f2c0')
;


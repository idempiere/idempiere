-- IDEMPIERE-7270 Support using Info Window as data source for Print Format
SELECT register_migration_script('202612241420_IDEMPIERE-7270.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 24, 2026, 2:20:54 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Cannot create Print Format: Info Window has no active, accessible columns. Configure at least one displayed Info Column or grant column access to your role.',0,0,'Y',TO_TIMESTAMP('2026-12-24 14:20:53','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-24 14:20:53','YYYY-MM-DD HH24:MI:SS'),100,201263,'InfoWindowPFNoColumns','D','01a2a6b5-ae7c-7d73-a522-da0d3a20a6a8')
;

-- Dec 24, 2026, 2:20:55 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Cannot create Print Format: Info Window SQL contains unresolved context variable(s) ({0}) in {1}. Remove Info Window-specific context variables or provide a default value.',0,0,'Y',TO_TIMESTAMP('2026-12-24 14:20:54','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-24 14:20:54','YYYY-MM-DD HH24:MI:SS'),100,201264,'InfoWindowPFUnresolvedContext','D','01a2a6b5-b2d5-768d-8c91-737944c68faf')
;

-- Dec 24, 2026, 2:20:56 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Cannot add Related Info sub-report: the parent Info Window uses GROUP BY and its key column ({0}) is not projected. Add the key column to the Info Window and GROUP BY clause, or omit this Related Info.',0,0,'Y',TO_TIMESTAMP('2026-12-24 14:20:55','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-24 14:20:55','YYYY-MM-DD HH24:MI:SS'),100,201265,'InfoWindowPFRelatedGroupByKey','D','01a2a6b5-b59c-7a59-9159-6fa52932652b')
;

-- Dec 24, 2026, 2:20:56 PM MYT
INSERT INTO AD_Message (MsgType,MsgText,AD_Client_ID,AD_Org_ID,IsActive,Created,CreatedBy,Updated,UpdatedBy,AD_Message_ID,Value,EntityType,AD_Message_UU) VALUES ('E','Cannot validate Print Format SQL for Info Window {0}: {1}. Review the Info Window From/Where/Other/OrderBy clauses and selected Info Columns.',0,0,'Y',TO_TIMESTAMP('2026-12-24 14:20:56','YYYY-MM-DD HH24:MI:SS'),100,TO_TIMESTAMP('2026-12-24 14:20:56','YYYY-MM-DD HH24:MI:SS'),100,201266,'InfoWindowPFSQLValidationError','D','01a2a6b5-b80f-7b87-aeeb-338ff84f0390')
;


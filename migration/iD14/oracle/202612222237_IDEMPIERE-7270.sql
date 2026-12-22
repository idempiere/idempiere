-- IDEMPIERE-7270 Support using Info Window as data source for Print Format
SELECT register_migration_script('202612222237_IDEMPIERE-7270.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 22, 2026, 10:37:46 PM MYT
UPDATE AD_Field SET IsSameLine='N', XPosition=1,Updated=TO_TIMESTAMP('2026-12-22 22:37:46','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=209299
;


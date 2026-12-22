-- IDEMPIERE-7270 Support using Info Window as data source for Print Format
SELECT register_migration_script('202612222057_IDEMPIERE-7270.sql') FROM dual;

SET SQLBLANKLINES ON
SET DEFINE OFF

-- Dec 22, 2026, 8:57:29 PM MYT
UPDATE AD_Field SET MandatoryLogic='@IsUseInfoWindow:N@=Y',Updated=TO_TIMESTAMP('2026-12-22 20:57:29','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Field_ID=209298
;

-- Dec 22, 2026, 8:57:29 PM MYT
UPDATE AD_Process_Para SET DisplayLogic='@IsUseInfoWindow:N@=N',Updated=TO_TIMESTAMP('2026-12-22 20:57:29','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Process_Para_ID=252
;

-- Dec 22, 2026, 8:57:29 PM MYT
UPDATE AD_Process_Para SET DisplayLogic='@IsUseInfoWindow:N@=Y',Updated=TO_TIMESTAMP('2026-12-22 20:57:29','YYYY-MM-DD HH24:MI:SS'),UpdatedBy=100 WHERE AD_Process_Para_ID=200531
;


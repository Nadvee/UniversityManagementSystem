SOURCE /tmp/mirpur-core-schema.sql;

-- Drop foreign-key children before their parents.
DROP TABLE IF EXISTS refund_records;
DROP TABLE IF EXISTS payment_items;
DROP TABLE IF EXISTS payments;
DROP TABLE IF EXISTS invoice_items;
DROP TABLE IF EXISTS invoices;
DROP TABLE IF EXISTS pre_advising_list;
DROP TABLE IF EXISTS user_permission_grants;
DROP TABLE IF EXISTS role_permissions;
DROP TABLE IF EXISTS permissions;
DROP TABLE IF EXISTS grade_scale;
DROP TABLE IF EXISTS load_test_runs;

DELETE FROM audit_logs WHERE entity IN ('payment','invoice','invoice_item','refund','permission','pre_advising','load_test')
  OR action REGEXP '^(PAYMENT_|REFUND_|INVOICE_|PERMISSION_|PRE_ADVISING_|LOAD_TEST_)';
DELETE FROM notices WHERE category IN ('PAYMENT','BILLING','PRE_ADVISING');

SET @statement = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='advising_rules' AND column_name='late_fee'),
  'ALTER TABLE advising_rules DROP COLUMN late_fee', 'SELECT 1');
PREPARE core_migration FROM @statement;
EXECUTE core_migration;
DEALLOCATE PREPARE core_migration;

SET @statement = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='advising_rules' AND column_name='late_fee_after_date'),
  'ALTER TABLE advising_rules DROP COLUMN late_fee_after_date', 'SELECT 1');
PREPARE core_migration FROM @statement;
EXECUTE core_migration;
DEALLOCATE PREPARE core_migration;

SET @statement = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sections' AND column_name='is_test'),
  'ALTER TABLE sections DROP COLUMN is_test', 'SELECT 1');
PREPARE core_migration FROM @statement;
EXECUTE core_migration;
DEALLOCATE PREPARE core_migration;

UPDATE advising_rules SET prerequisite_rules_text='Recorded prerequisite completion is required before selecting a course.';

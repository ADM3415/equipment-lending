-- MySQL 8.4, one-time upgrade of an existing Equipment Lending schema.
-- First close all Equipment Lending instances, back up the database, and
-- select the intended database in MySQL Workbench or the mysql client.
-- Do NOT execute database/schema.sql on a populated database.
-- If already AUTO_INCREMENT, skip this migration.
-- Expected original definition: signed INT NOT NULL, PK, loans_chk_1 (id > 0).
-- Existing IDs must be positive. Verify before executing the ALTER below.
SELECT DATABASE() AS target_database;
SELECT COUNT(*) AS nonpositive_ids FROM loans WHERE id <= 0;
SHOW CREATE TABLE loans;

-- MySQL disallows CHECK constraints on AUTO_INCREMENT columns.
-- Preserve every existing ID and all foreign-key definitions. Foreign-key
-- checks are disabled only in this session for the metadata change; no
-- insert, update, delete or table drop is performed by this migration.
SET @el_saved_fk_checks = @@SESSION.foreign_key_checks;
SET SESSION foreign_key_checks = 0;
ALTER TABLE loans
    DROP CHECK loans_chk_1,
    MODIFY COLUMN id INT NOT NULL AUTO_INCREMENT;
SET SESSION foreign_key_checks = @el_saved_fk_checks;

SHOW COLUMNS FROM loans LIKE 'id';
SELECT COUNT(*) AS orphan_charges
FROM student_charges c LEFT JOIN loans l ON c.loan_id = l.id
WHERE l.id IS NULL;
-- Expected: Extra = auto_increment, orphan_charges = 0.
-- If ALTER fails, restore foreign_key_checks or close this SQL session.

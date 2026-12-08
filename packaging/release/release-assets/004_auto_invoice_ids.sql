-- Migration 004: Enable automatic invoice IDs.
-- Back up the database before running.
-- Only execute if invoices.id is missing AUTO_INCREMENT.
-- Verify that invoices_chk_1 exists and all IDs are positive.

SHOW CREATE TABLE invoices;

SELECT COUNT(*) AS invalid_ids
FROM invoices WHERE id <= 0;

-- Run the following alteration only after verifying the preconditions:
-- ALTER TABLE invoices
--     DROP CHECK invoices_chk_1,
--     MODIFY COLUMN id INT NOT NULL AUTO_INCREMENT;

SHOW COLUMNS FROM invoices LIKE 'id';

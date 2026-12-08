-- Migration 005: Permanent equipment QR identities.
-- Back up the database before applying.
-- Apply only once, with the application closed.

ALTER TABLE items
    ADD COLUMN qr_token CHAR(36)
    CHARACTER SET ascii COLLATE ascii_bin NULL;

UPDATE items
SET qr_token = UUID()
WHERE qr_token IS NULL;

ALTER TABLE items
    MODIFY COLUMN qr_token CHAR(36)
    CHARACTER SET ascii COLLATE ascii_bin
    NOT NULL DEFAULT (UUID()),
    ADD CONSTRAINT uq_items_qr_token UNIQUE (qr_token);
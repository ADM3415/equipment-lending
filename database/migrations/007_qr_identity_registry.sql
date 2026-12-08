-- Permanent registry of all issued equipment QR identities.
-- Apply once, with the application closed.

CREATE TABLE equipment_qr_registry (
    qr_token CHAR(36)
        CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    issued_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (qr_token)
) ENGINE=InnoDB;

INSERT INTO equipment_qr_registry (qr_token)
SELECT qr_token FROM items;

DELIMITER $$

CREATE TRIGGER items_register_qr_identity
AFTER INSERT ON items
FOR EACH ROW
BEGIN
    INSERT INTO equipment_qr_registry (qr_token)
    VALUES (NEW.qr_token);
END$$

DELIMITER ;
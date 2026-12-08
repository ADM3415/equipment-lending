-- Migration 006: Prevent modification of equipment QR identities.

DELIMITER $$

CREATE TRIGGER items_prevent_qr_token_change
BEFORE UPDATE ON items
FOR EACH ROW
BEGIN
    IF NOT (NEW.qr_token <=> OLD.qr_token) THEN
        SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Equipment QR identity cannot be changed.';
    END IF;
END$$

DELIMITER ;
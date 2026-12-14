ALTER TABLE residence_change ADD COLUMN original_change_date DATE NULL;
ALTER TABLE residence_change ADD COLUMN corrected_at DATETIME NULL;
ALTER TABLE residence_change ADD COLUMN corrected_by BIGINT NULL;

ALTER TABLE residence_change
    ADD CONSTRAINT fk_residence_change_corrected_by FOREIGN KEY (corrected_by) REFERENCES user_account (id);

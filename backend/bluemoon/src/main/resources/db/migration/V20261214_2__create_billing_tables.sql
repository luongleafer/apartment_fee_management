CREATE TABLE fee_obligation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_id BIGINT NOT NULL,
    fee_type_id BIGINT NOT NULL,
    apartment_id BIGINT NOT NULL,
    household_id BIGINT NULL,
    unit_price BIGINT NOT NULL,
    quantity DECIMAL(8, 2) NOT NULL,
    amount_due BIGINT NOT NULL,
    amount_paid BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_fee_obligation_period_fee_apartment UNIQUE (period_id, fee_type_id, apartment_id),
    CONSTRAINT fk_fee_obligation_period_fee FOREIGN KEY (period_id, fee_type_id) REFERENCES period_fee (period_id, fee_type_id),
    CONSTRAINT fk_fee_obligation_apartment FOREIGN KEY (apartment_id) REFERENCES apartment (id),
    CONSTRAINT fk_fee_obligation_household FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT chk_fee_obligation_unit_price CHECK (unit_price >= 0),
    CONSTRAINT chk_fee_obligation_quantity CHECK (quantity >= 0),
    CONSTRAINT chk_fee_obligation_amount_due CHECK (amount_due > 0),
    CONSTRAINT chk_fee_obligation_amount_paid CHECK (amount_paid >= 0 AND amount_paid <= amount_due)
);

CREATE INDEX idx_fee_obligation_household ON fee_obligation (household_id);
CREATE INDEX idx_fee_obligation_apartment ON fee_obligation (apartment_id);

CREATE TABLE payment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    obligation_id BIGINT NULL,
    period_id BIGINT NOT NULL,
    fee_type_id BIGINT NOT NULL,
    apartment_id BIGINT NOT NULL,
    household_id BIGINT NULL,
    payer_name VARCHAR(100) NULL,
    amount BIGINT NOT NULL,
    method VARCHAR(20) NOT NULL,
    note VARCHAR(100) NULL,
    paid_at DATETIME NOT NULL,
    collected_by BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    cancel_reason VARCHAR(255) NULL,
    CONSTRAINT fk_payment_obligation FOREIGN KEY (obligation_id) REFERENCES fee_obligation (id),
    CONSTRAINT fk_payment_period_fee FOREIGN KEY (period_id, fee_type_id) REFERENCES period_fee (period_id, fee_type_id),
    CONSTRAINT fk_payment_apartment FOREIGN KEY (apartment_id) REFERENCES apartment (id),
    CONSTRAINT fk_payment_household FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT fk_payment_collected_by FOREIGN KEY (collected_by) REFERENCES user_account (id),
    CONSTRAINT chk_payment_amount CHECK (amount > 0),
    CONSTRAINT chk_payment_method CHECK (method IN ('CASH', 'TRANSFER')),
    CONSTRAINT chk_payment_status CHECK (status IN ('VALID', 'CANCELLED')),
    CONSTRAINT chk_payment_cancel_reason CHECK (
        status <> 'CANCELLED' OR (cancel_reason IS NOT NULL AND TRIM(cancel_reason) <> '')
    )
);

CREATE INDEX idx_payment_obligation ON payment (obligation_id);
CREATE INDEX idx_payment_apartment ON payment (apartment_id);

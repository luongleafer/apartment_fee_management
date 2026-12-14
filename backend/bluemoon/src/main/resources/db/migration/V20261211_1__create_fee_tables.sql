CREATE TABLE fee_type (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    unit_price BIGINT NOT NULL,
    calc_method VARCHAR(20) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_fee_type_unit_price CHECK (unit_price >= 0)
);

CREATE TABLE collection_period (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    type VARCHAR(20) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    payment_due_date DATE NOT NULL,
    status VARCHAR(10) NOT NULL,
    CONSTRAINT chk_collection_period_dates CHECK (end_date > start_date)
);

CREATE TABLE period_fee (
    period_id BIGINT NOT NULL,
    fee_type_id BIGINT NOT NULL,
    unit_price_override BIGINT NOT NULL,
    PRIMARY KEY (period_id, fee_type_id),
    CONSTRAINT fk_period_fee_period FOREIGN KEY (period_id) REFERENCES collection_period (id),
    CONSTRAINT fk_period_fee_fee_type FOREIGN KEY (fee_type_id) REFERENCES fee_type (id),
    CONSTRAINT chk_period_fee_unit_price_override CHECK (unit_price_override >= 0)
);

CREATE TABLE apartment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(10) NOT NULL,
    floor INT NOT NULL,
    area_m2 DECIMAL(8, 2) NOT NULL,
    type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    CONSTRAINT uk_apartment_code UNIQUE (code),
    CONSTRAINT ck_apartment_area_positive CHECK (area_m2 > 0)
);

CREATE TABLE household (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    move_in_date DATE NOT NULL,
    move_out_date DATE NULL,
    active_apartment_id BIGINT GENERATED ALWAYS AS (
        CASE WHEN move_out_date IS NULL THEN apartment_id END
    ),
    CONSTRAINT fk_household_apartment_id FOREIGN KEY (apartment_id) REFERENCES apartment (id),
    CONSTRAINT uk_household_one_active UNIQUE (active_apartment_id),
    CONSTRAINT ck_household_dates CHECK (move_out_date IS NULL OR move_out_date >= move_in_date)
);

CREATE TABLE resident (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    household_id BIGINT NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    date_of_birth DATE NOT NULL,
    gender VARCHAR(10) NOT NULL,
    id_number VARCHAR(12) NULL,
    relation_to_head VARCHAR(20) NOT NULL,
    residence_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    head_of_household_id BIGINT GENERATED ALWAYS AS (
        CASE WHEN relation_to_head = 'HEAD' AND status = 'ACTIVE' THEN household_id END
    ),
    CONSTRAINT fk_resident_household_id FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT uk_resident_id_number UNIQUE (id_number),
    CONSTRAINT uk_resident_one_head UNIQUE (head_of_household_id)
);

CREATE TABLE apartment_owner (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    id_number VARCHAR(12) NULL,
    phone VARCHAR(15) NULL,
    resident_id BIGINT NULL,
    is_primary BOOLEAN NOT NULL,
    from_date DATE NOT NULL,
    to_date DATE NULL,
    primary_owner_apartment_id BIGINT GENERATED ALWAYS AS (
        CASE WHEN is_primary AND to_date IS NULL THEN apartment_id END
    ),
    CONSTRAINT fk_apartment_owner_apartment_id FOREIGN KEY (apartment_id) REFERENCES apartment (id),
    CONSTRAINT fk_apartment_owner_resident_id FOREIGN KEY (resident_id) REFERENCES resident (id),
    CONSTRAINT uk_apartment_owner_one_primary UNIQUE (primary_owner_apartment_id),
    CONSTRAINT ck_apartment_owner_dates CHECK (to_date IS NULL OR to_date >= from_date)
);

CREATE TABLE residence_change (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NOT NULL,
    type VARCHAR(20) NOT NULL,
    household_id BIGINT NOT NULL,
    from_household_id BIGINT NULL,
    previous_head_id BIGINT NULL,
    relation_to_head VARCHAR(20) NULL,
    change_date DATE NOT NULL,
    note VARCHAR(255) NULL,
    recorded_by BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    CONSTRAINT fk_residence_change_resident_id FOREIGN KEY (resident_id) REFERENCES resident (id),
    CONSTRAINT fk_residence_change_household_id FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT fk_residence_change_from_household_id FOREIGN KEY (from_household_id) REFERENCES household (id),
    CONSTRAINT fk_residence_change_previous_head_id FOREIGN KEY (previous_head_id) REFERENCES resident (id),
    CONSTRAINT fk_residence_change_recorded_by FOREIGN KEY (recorded_by) REFERENCES user_account (id),
    CONSTRAINT ck_residence_change_type_columns CHECK (
        (type = 'BIRTH' AND from_household_id IS NULL AND previous_head_id IS NULL AND relation_to_head IS NOT NULL)
        OR (type = 'DEATH' AND from_household_id IS NULL AND previous_head_id IS NULL AND relation_to_head IS NULL)
        OR (type = 'MOVE_IN' AND from_household_id IS NULL AND previous_head_id IS NULL AND relation_to_head IS NOT NULL)
        OR (type = 'MOVE_OUT' AND from_household_id IS NULL AND previous_head_id IS NULL AND relation_to_head IS NULL)
        OR (type = 'TRANSFER' AND from_household_id IS NOT NULL AND previous_head_id IS NULL AND relation_to_head IS NOT NULL)
        OR (type = 'HEAD_CHANGE' AND from_household_id IS NULL AND previous_head_id IS NOT NULL AND relation_to_head IS NULL)
    )
);

CREATE TABLE temp_residence (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NOT NULL,
    from_date DATE NOT NULL,
    to_date DATE NOT NULL,
    reason VARCHAR(255) NULL,
    CONSTRAINT fk_temp_residence_resident_id FOREIGN KEY (resident_id) REFERENCES resident (id),
    CONSTRAINT ck_temp_residence_dates CHECK (to_date >= from_date)
);

CREATE TABLE temp_absence (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NOT NULL,
    from_date DATE NOT NULL,
    to_date DATE NOT NULL,
    destination VARCHAR(255) NULL,
    reason VARCHAR(255) NULL,
    CONSTRAINT fk_temp_absence_resident_id FOREIGN KEY (resident_id) REFERENCES resident (id),
    CONSTRAINT ck_temp_absence_dates CHECK (to_date >= from_date)
);

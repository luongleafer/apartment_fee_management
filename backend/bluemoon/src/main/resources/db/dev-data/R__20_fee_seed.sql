-- Dev/demo seed data for fee module: fee types, collection periods, fees per period.
-- Idempotent repeatable migration: every row specifies an explicit id with INSERT IGNORE.
-- Periods (today in the demo is mid-December 2026):
-- - 1, 2: October and November 2026, CLOSED (published, obligations in R__30_billing_seed.sql).
-- - 3: December 2026, OPEN (published, partly paid).
-- - 4: January 2027, DRAFT (not published, no obligations).
-- - 5: flood relief campaign, CLOSED; 6: poor fund 2026, OPEN (VOLUNTARY, no obligations).
-- Service fee price was raised from 5,000 to 5,500 VND/m2 before December: periods 1, 2 keep 5,000.
-- PER_VEHICLE fees exist in the catalogue but are not in any period (v1 does not bill them).

INSERT IGNORE INTO fee_type (id, name, unit_price, calc_method, active) VALUES
    (1, 'Phí dịch vụ chung cư', 5500, 'PER_M2', TRUE),
    (2, 'Phí quản lý chung cư', 7000, 'PER_M2', TRUE),
    (3, 'Phí gửi xe máy', 70000, 'PER_VEHICLE', TRUE),
    (4, 'Phí gửi ô tô', 1200000, 'PER_VEHICLE', TRUE),
    (5, 'Quỹ vì người nghèo', 0, 'VOLUNTARY', TRUE),
    (6, 'Ủng hộ đồng bào bị ảnh hưởng bão lũ', 0, 'VOLUNTARY', TRUE),
    (7, 'Quỹ khuyến học', 0, 'VOLUNTARY', TRUE),
    (8, 'Phí vệ sinh (đã gộp vào phí dịch vụ)', 2000, 'PER_M2', FALSE);

INSERT IGNORE INTO collection_period (id, name, type, start_date, end_date, payment_due_date, status) VALUES
    (1, 'Phí dịch vụ và quản lý tháng 10/2026', 'MONTHLY', '2026-10-01', '2026-10-31', '2026-11-15', 'CLOSED'),
    (2, 'Phí dịch vụ và quản lý tháng 11/2026', 'MONTHLY', '2026-11-01', '2026-11-30', '2026-12-10', 'CLOSED'),
    (3, 'Phí dịch vụ và quản lý tháng 12/2026', 'MONTHLY', '2026-12-01', '2026-12-31', '2027-01-15', 'OPEN'),
    (4, 'Phí dịch vụ và quản lý tháng 01/2027', 'MONTHLY', '2027-01-01', '2027-01-31', '2027-02-15', 'DRAFT'),
    (5, 'Ủng hộ đồng bào miền Trung khắc phục bão lũ', 'CAMPAIGN', '2026-10-20', '2026-11-30', '2026-11-30', 'CLOSED'),
    (6, 'Quỹ vì người nghèo năm 2026', 'CAMPAIGN', '2026-12-01', '2026-12-31', '2026-12-31', 'OPEN');

INSERT IGNORE INTO period_fee (period_id, fee_type_id, unit_price_override) VALUES
    (1, 1, 5000),
    (1, 2, 7000),
    (2, 1, 5000),
    (2, 2, 7000),
    (3, 1, 5500),
    (3, 2, 7000),
    (4, 1, 5500),
    (4, 2, 7000),
    (5, 6, 0),
    (6, 5, 0);

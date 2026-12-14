-- Dev seed data for residence module (PR 1: apartments and apartment owners).
-- Idempotent repeatable migration: every row specifies an explicit id with INSERT IGNORE.
-- Fake data only (ID numbers 0010990000NN, phone numbers 09000000NN).

INSERT IGNORE INTO apartment (id, code, floor, area_m2, type, status) VALUES
    (1,  '601',  6,  55.00, 'STANDARD',  'VACANT'),
    (2,  '602',  6,  68.50, 'STANDARD',  'VACANT'),
    (3,  '603',  6,  75.00, 'STANDARD',  'VACANT'),
    (4,  '604',  6,  82.00, 'STANDARD',  'VACANT'),
    (5,  '701',  7,  65.00, 'STANDARD',  'VACANT'),
    (6,  '702',  7,  72.50, 'STANDARD',  'VACANT'),
    (7,  '703',  7,  80.00, 'STANDARD',  'VACANT'),
    (8,  '704',  7,  90.00, 'STANDARD',  'VACANT'),
    (9,  '801',  8,  95.50, 'STANDARD',  'VACANT'),
    (10, 'PH01', 30, 150.00, 'PENTHOUSE', 'VACANT');

-- 12 ownership records:
-- - Every apartment (1..10) has exactly one active primary owner (is_primary = TRUE, to_date IS NULL).
-- - Apartment 602 (id = 2) has an additional co-owner (id = 3).
-- - Apartment 701 (id = 5) has one ended previous owner (id = 6) and one current primary owner (id = 7).
INSERT IGNORE INTO apartment_owner (id, apartment_id, full_name, id_number, phone, resident_id, is_primary, from_date, to_date) VALUES
    (1,  1,  'Nguyễn Văn An',     '001099000001', '0900000001', NULL, TRUE,  '2022-01-15', NULL),
    (2,  2,  'Trần Thị Bình',     '001099000002', '0900000002', NULL, TRUE,  '2022-02-01', NULL),
    (3,  2,  'Trần Văn Cường',    '001099000003', '0900000003', NULL, FALSE, '2022-02-01', NULL),
    (4,  3,  'Lê Hoàng Dũng',     '001099000004', '0900000004', NULL, TRUE,  '2022-03-10', NULL),
    (5,  4,  'Phạm Thị Hà',       '001099000005', '0900000005', NULL, TRUE,  '2022-04-05', NULL),
    (6,  5,  'Hoàng Minh Khang',  '001099000006', '0900000006', NULL, FALSE, '2021-06-01', '2024-03-31'),
    (7,  5,  'Vũ Thị Lan',        '001099000007', '0900000007', NULL, TRUE,  '2024-04-01', NULL),
    (8,  6,  'Đặng Quốc Minh',    '001099000008', '0900000008', NULL, TRUE,  '2022-05-20', NULL),
    (9,  7,  'Bùi Thị Ngọc',      '001099000009', '0900000009', NULL, TRUE,  '2022-06-15', NULL),
    (10, 8,  'Đỗ Văn Phúc',       '001099000010', '0900000010', NULL, TRUE,  '2022-07-01', NULL),
    (11, 9,  'Ngô Thị Quỳnh',     '001099000011', '0900000011', NULL, TRUE,  '2023-01-10', NULL),
    (12, 10, 'Dương Tuấn Sơn',    '001099000012', '0900000012', NULL, TRUE,  '2023-05-01', NULL);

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

-- Demo extension (ids 11..38): 28 more apartments on floors 8..14 and PH02, all inserted VACANT;
-- R__20_residence_household_seed.sql marks the ones with an active household OCCUPIED.
INSERT IGNORE INTO apartment (id, code, floor, area_m2, type, status) VALUES
    (11, '802', 8, 68.00, 'STANDARD', 'VACANT'),
    (12, '803', 8, 75.50, 'STANDARD', 'VACANT'),
    (13, '804', 8, 88.00, 'STANDARD', 'VACANT'),
    (14, '901', 9, 62.00, 'STANDARD', 'VACANT'),
    (15, '902', 9, 70.50, 'STANDARD', 'VACANT'),
    (16, '903', 9, 78.00, 'STANDARD', 'VACANT'),
    (17, '904', 9, 92.50, 'STANDARD', 'VACANT'),
    (18, '1001', 10, 62.00, 'STANDARD', 'VACANT'),
    (19, '1002', 10, 70.50, 'STANDARD', 'VACANT'),
    (20, '1003', 10, 78.00, 'STANDARD', 'VACANT'),
    (21, '1004', 10, 92.50, 'STANDARD', 'VACANT'),
    (22, '1101', 11, 62.00, 'STANDARD', 'VACANT'),
    (23, '1102', 11, 70.50, 'STANDARD', 'VACANT'),
    (24, '1103', 11, 78.00, 'STANDARD', 'VACANT'),
    (25, '1104', 11, 92.50, 'STANDARD', 'VACANT'),
    (26, '1201', 12, 62.00, 'STANDARD', 'VACANT'),
    (27, '1202', 12, 70.50, 'STANDARD', 'VACANT'),
    (28, '1203', 12, 78.00, 'STANDARD', 'VACANT'),
    (29, '1204', 12, 92.50, 'STANDARD', 'VACANT'),
    (30, '1301', 13, 62.00, 'STANDARD', 'VACANT'),
    (31, '1302', 13, 70.50, 'STANDARD', 'VACANT'),
    (32, '1303', 13, 78.00, 'STANDARD', 'VACANT'),
    (33, '1304', 13, 92.50, 'STANDARD', 'VACANT'),
    (34, '1401', 14, 62.00, 'STANDARD', 'VACANT'),
    (35, '1402', 14, 70.50, 'STANDARD', 'VACANT'),
    (36, '1403', 14, 78.00, 'STANDARD', 'VACANT'),
    (37, '1404', 14, 92.50, 'STANDARD', 'VACANT'),
    (38, 'PH02', 30, 165.00, 'PENTHOUSE', 'VACANT');

-- Demo extension owners (ids 13..44): one active primary owner per apartment 11..38, co-owners on
-- apartments 15, 27 and 38, and one ended previous owner on apartment 20.
INSERT IGNORE INTO apartment_owner (id, apartment_id, full_name, id_number, phone, resident_id, is_primary, from_date, to_date) VALUES
    (13, 11, 'Bùi Thu Lan', '001099000013', '0900000013', NULL, TRUE, '2019-04-01', NULL),
    (14, 12, 'Lương Thu Phương', '001099000014', '0900000014', NULL, TRUE, '2020-04-01', NULL),
    (15, 13, 'Lê Thanh Loan', '001099000015', '0900000015', NULL, TRUE, '2025-01-01', NULL),
    (16, 14, 'Đinh Quốc Tâm', '001099000016', '0900000016', NULL, TRUE, '2019-05-01', NULL),
    (17, 15, 'Lê Minh Đạt', '001099000017', '0900000017', NULL, TRUE, '2023-07-01', NULL),
    (18, 15, 'Hoàng Thanh Giang', '001099000018', '0900000018', NULL, FALSE, '2023-07-01', NULL),
    (19, 16, 'Trịnh Thành Quang', '001099000019', '0900000019', NULL, TRUE, '2019-09-01', NULL),
    (20, 17, 'Trịnh Tuấn Vinh', '001099000020', '0900000020', NULL, TRUE, '2023-07-01', NULL),
    (21, 18, 'Hoàng Quốc Tùng', '001099000021', '0900000021', NULL, TRUE, '2020-03-01', NULL),
    (22, 19, 'Phan Tuấn Hải', '001099000022', '0900000022', NULL, TRUE, '2019-05-01', NULL),
    (23, 20, 'Vũ Gia Trung', '001099000023', '0900000023', NULL, FALSE, '2018-03-01', '2019-08-31'),
    (24, 20, 'Phan Diệu Nga', '001099000024', '0900000024', NULL, TRUE, '2019-09-01', NULL),
    (25, 21, 'Hoàng Thanh Lan', '001099000025', '0900000025', NULL, TRUE, '2021-12-01', NULL),
    (26, 22, 'Ngô Hồng Giang', '001099000026', '0900000026', NULL, TRUE, '2021-03-01', NULL),
    (27, 23, 'Phan Hữu Nam', '001099000027', '0900000027', NULL, TRUE, '2020-03-01', NULL),
    (28, 24, 'Bùi Diệu An', '001099000028', '0900000028', NULL, TRUE, '2024-01-01', NULL),
    (29, 25, 'Võ Minh Toàn', '001099000029', '0900000029', NULL, TRUE, '2021-01-01', NULL),
    (30, 26, 'Võ Khánh Dung', '001099000030', '0900000030', NULL, TRUE, '2021-05-01', NULL),
    (31, 27, 'Ngô Thu Trang', '001099000031', '0900000031', NULL, TRUE, '2022-04-01', NULL),
    (32, 27, 'Trịnh Bảo Lan', '001099000032', '0900000032', NULL, FALSE, '2022-04-01', NULL),
    (33, 28, 'Võ Ngọc Hạnh', '001099000033', '0900000033', NULL, TRUE, '2022-05-01', NULL),
    (34, 29, 'Lê Thu Quyên', '001099000034', '0900000034', NULL, TRUE, '2023-07-01', NULL),
    (35, 30, 'Phạm Đức Kiên', '001099000035', '0900000035', NULL, TRUE, '2021-04-01', NULL),
    (36, 31, 'Phan Thành Trung', '001099000036', '0900000036', NULL, TRUE, '2022-10-01', NULL),
    (37, 32, 'Đỗ Ngọc Hương', '001099000037', '0900000037', NULL, TRUE, '2024-08-01', NULL),
    (38, 33, 'Ngô Hồng Yến', '001099000038', '0900000038', NULL, TRUE, '2023-10-01', NULL),
    (39, 34, 'Lê Hoàng Huy', '001099000039', '0900000039', NULL, TRUE, '2020-12-01', NULL),
    (40, 35, 'Đinh Thành Phong', '001099000040', '0900000040', NULL, TRUE, '2021-03-01', NULL),
    (41, 36, 'Dương Quốc Tâm', '001099000041', '0900000041', NULL, TRUE, '2026-11-01', NULL),
    (42, 37, 'Mai Bảo Yến', '001099000042', '0900000042', NULL, TRUE, '2024-12-01', NULL),
    (43, 38, 'Vũ Thị Quyên', '001099000043', '0900000043', NULL, TRUE, '2021-12-01', NULL),
    (44, 38, 'Dương Phương Nhung', '001099000044', '0900000044', NULL, FALSE, '2021-12-01', NULL);

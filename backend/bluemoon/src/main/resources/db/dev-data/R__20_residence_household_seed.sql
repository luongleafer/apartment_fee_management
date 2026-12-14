-- Dev seed data for residence module (PR 2: households, residents, residence changes, temporary residence).
-- Idempotent repeatable migration: every row specifies an explicit id with INSERT IGNORE.
-- Fake data only (ID numbers 0010990001NN).
-- Requires at least one ADMIN in user_account (for residence_change.recorded_by); on a brand-new DB
-- where Flyway runs before AdminBootstrap creates the initial admin, all inserts safely skip 0 rows.

INSERT IGNORE INTO household (id, apartment_id, move_in_date, move_out_date)
SELECT seed.id, seed.apartment_id, seed.move_in_date, seed.move_out_date
FROM (
    SELECT 1 AS id, 1 AS apartment_id, '2023-01-15' AS move_in_date, NULL AS move_out_date
    UNION ALL SELECT 2, 2, '2024-03-01', NULL
    UNION ALL SELECT 3, 5, '2024-05-01', NULL
) AS seed
CROSS JOIN (
    SELECT id AS admin_id FROM user_account WHERE role = 'ADMIN' ORDER BY id ASC LIMIT 1
) AS admin_user;

-- 9 residents across 3 households (apartments 601, 602, 701):
-- - Household 1 (601): 3 ACTIVE PERMANENT members (including 1 child without id_number).
-- - Household 2 (602): 2 ACTIVE PERMANENT members + 1 ACTIVE TEMPORARY member (id = 6, with temp_residence).
-- - Household 3 (701): 2 ACTIVE PERMANENT members + 1 MOVED_OUT member (id = 9).
INSERT IGNORE INTO resident (
    id,
    household_id,
    full_name,
    date_of_birth,
    gender,
    id_number,
    relation_to_head,
    residence_type,
    status
)
SELECT
    seed.id,
    seed.household_id,
    seed.full_name,
    seed.date_of_birth,
    seed.gender,
    seed.id_number,
    seed.relation_to_head,
    seed.residence_type,
    seed.status
FROM (
    SELECT 1 AS id, 1 AS household_id, 'Nguyễn Văn Hùng' AS full_name, '1982-04-10' AS date_of_birth,
           'MALE' AS gender, '001099000101' AS id_number, 'HEAD' AS relation_to_head,
           'PERMANENT' AS residence_type, 'ACTIVE' AS status
    UNION ALL SELECT 2, 1, 'Lê Thị Mai',      '1985-08-22', 'FEMALE', '001099000102', 'SPOUSE', 'PERMANENT', 'ACTIVE'
    UNION ALL SELECT 3, 1, 'Nguyễn Minh Anh', '2015-09-05', 'FEMALE', NULL,           'CHILD',  'PERMANENT', 'ACTIVE'
    UNION ALL SELECT 4, 2, 'Phạm Quốc Bảo',   '1988-11-18', 'MALE',   '001099000104', 'HEAD',   'PERMANENT', 'ACTIVE'
    UNION ALL SELECT 5, 2, 'Đỗ Thị Linh',     '1991-06-25', 'FEMALE', '001099000105', 'SPOUSE', 'PERMANENT', 'ACTIVE'
    UNION ALL SELECT 6, 2, 'Đỗ Minh Quân',    '2001-03-14', 'MALE',   '001099000106', 'OTHER',  'TEMPORARY', 'ACTIVE'
    UNION ALL SELECT 7, 3, 'Vũ Hoàng Nam',    '1978-02-20', 'MALE',   '001099000107', 'HEAD',   'PERMANENT', 'ACTIVE'
    UNION ALL SELECT 8, 3, 'Bùi Thị Thanh',   '1980-12-03', 'FEMALE', '001099000108', 'SPOUSE', 'PERMANENT', 'ACTIVE'
    UNION ALL SELECT 9, 3, 'Vũ Đức Thắng',    '2000-07-19', 'MALE',   '001099000109', 'CHILD',  'PERMANENT', 'MOVED_OUT'
) AS seed
CROSS JOIN (
    SELECT id AS admin_id FROM user_account WHERE role = 'ADMIN' ORDER BY id ASC LIMIT 1
) AS admin_user;

-- Residence change history:
-- - Every household has its founding MOVE_IN row as the lowest id for that household (HEAD, change_date = move_in_date):
--   household 1 -> id 1, household 2 -> id 4, household 3 -> id 7.
-- - Resident 9 (MOVED_OUT) has MOVE_IN (id 9) followed by MOVE_OUT (id 10).
INSERT IGNORE INTO residence_change (
    id,
    resident_id,
    type,
    household_id,
    from_household_id,
    previous_head_id,
    relation_to_head,
    change_date,
    note,
    recorded_by,
    created_at
)
SELECT
    seed.id,
    seed.resident_id,
    seed.type,
    seed.household_id,
    seed.from_household_id,
    seed.previous_head_id,
    seed.relation_to_head,
    seed.change_date,
    seed.note,
    admin_user.admin_id,
    seed.created_at
FROM (
    SELECT 1 AS id, 1 AS resident_id, 'MOVE_IN' AS type, 1 AS household_id,
           NULL AS from_household_id, NULL AS previous_head_id, 'HEAD' AS relation_to_head,
           '2023-01-15' AS change_date, 'Chuyển đến từ quận Đống Đa' AS note, '2023-01-15 09:00:00' AS created_at
    UNION ALL SELECT 2,  2, 'MOVE_IN',  1, NULL, NULL, 'SPOUSE', '2023-01-15', NULL,                         '2023-01-15 09:05:00'
    UNION ALL SELECT 3,  3, 'MOVE_IN',  1, NULL, NULL, 'CHILD',  '2023-01-15', NULL,                         '2023-01-15 09:10:00'
    UNION ALL SELECT 4,  4, 'MOVE_IN',  2, NULL, NULL, 'HEAD',   '2024-03-01', 'Lập hộ mới',                 '2024-03-01 10:00:00'
    UNION ALL SELECT 5,  5, 'MOVE_IN',  2, NULL, NULL, 'SPOUSE', '2024-03-01', NULL,                         '2024-03-01 10:05:00'
    UNION ALL SELECT 6,  6, 'MOVE_IN',  2, NULL, NULL, 'OTHER',  '2024-06-01', 'Đăng ký tạm trú',            '2024-06-01 14:00:00'
    UNION ALL SELECT 7,  7, 'MOVE_IN',  3, NULL, NULL, 'HEAD',   '2024-05-01', 'Chuyển đến căn 701',         '2024-05-01 08:30:00'
    UNION ALL SELECT 8,  8, 'MOVE_IN',  3, NULL, NULL, 'SPOUSE', '2024-05-01', NULL,                         '2024-05-01 08:35:00'
    UNION ALL SELECT 9,  9, 'MOVE_IN',  3, NULL, NULL, 'CHILD',  '2024-05-01', NULL,                         '2024-05-01 08:40:00'
    UNION ALL SELECT 10, 9, 'MOVE_OUT', 3, NULL, NULL, NULL,     '2025-09-01', 'Chuyển đi công tác TP.HCM',  '2025-09-01 16:00:00'
) AS seed
CROSS JOIN (
    SELECT id AS admin_id FROM user_account WHERE role = 'ADMIN' ORDER BY id ASC LIMIT 1
) AS admin_user;

-- Temporary residence registration for resident 6 (from_date >= move-in date 2024-06-01).
INSERT IGNORE INTO temp_residence (id, resident_id, from_date, to_date, reason)
SELECT seed.id, seed.resident_id, seed.from_date, seed.to_date, seed.reason
FROM (
    SELECT 1 AS id, 6 AS resident_id, '2024-06-01' AS from_date, '2027-06-01' AS to_date, 'Đi làm tại Hà Nội' AS reason
) AS seed
CROSS JOIN (
    SELECT id AS admin_id FROM user_account WHERE role = 'ADMIN' ORDER BY id ASC LIMIT 1
) AS admin_user;

-- Demo extension (households 4..30, residents 10..106, residence_change 11..112,
-- temp_residence 2..6, temp_absence 1..4). Generated once from a fixed random seed, then committed as-is.
-- - Household 4 (603) moved out on 2025-06-30; household 5 lives in 603 since 2025-08-10.
-- - Household 30 (1404) moved in on 2026-11-20, so the October/November obligations of 1404 have no household.
-- - One resident DECEASED (DEATH 2025-11-03), one MOVED_OUT on 2026-02-15, children born after move-in use BIRTH.
-- - Every TEMPORARY resident has a temp_residence starting on their move-in date.
-- - temp_absence: 2 current on 2026-12-14, 2 already ended.
INSERT IGNORE INTO household (id, apartment_id, move_in_date, move_out_date)
SELECT v.id, v.apartment_id, v.move_in_date, v.move_out_date
FROM (VALUES
    ROW(4, 3, '2021-05-01', '2025-06-30'),
    ROW(5, 3, '2025-08-10', NULL),
    ROW(6, 4, '2020-01-10', NULL),
    ROW(7, 6, '2022-11-01', NULL),
    ROW(8, 7, '2019-06-05', NULL),
    ROW(9, 8, '2020-11-01', NULL),
    ROW(10, 9, '2022-05-20', NULL),
    ROW(11, 10, '2019-09-20', NULL),
    ROW(12, 11, '2019-04-01', NULL),
    ROW(13, 12, '2020-04-20', NULL),
    ROW(14, 14, '2019-05-20', NULL),
    ROW(15, 15, '2023-07-05', NULL),
    ROW(16, 16, '2019-09-05', NULL),
    ROW(17, 18, '2020-03-05', NULL),
    ROW(18, 19, '2019-05-20', NULL),
    ROW(19, 20, '2019-09-05', NULL),
    ROW(20, 22, '2021-03-20', NULL),
    ROW(21, 23, '2020-03-10', NULL),
    ROW(22, 24, '2024-01-20', NULL),
    ROW(23, 26, '2021-05-05', NULL),
    ROW(24, 27, '2022-04-01', NULL),
    ROW(25, 28, '2022-05-15', NULL),
    ROW(26, 30, '2021-04-20', NULL),
    ROW(27, 31, '2022-10-20', NULL),
    ROW(28, 34, '2020-12-05', NULL),
    ROW(29, 35, '2021-03-20', NULL),
    ROW(30, 36, '2026-11-20', NULL)
) AS v (id, apartment_id, move_in_date, move_out_date)
WHERE EXISTS (SELECT 1 FROM user_account WHERE role = 'ADMIN');

INSERT IGNORE INTO resident (id, household_id, full_name, date_of_birth, gender, id_number, relation_to_head, residence_type, status)
SELECT v.id, v.household_id, v.full_name, v.date_of_birth, v.gender, v.id_number, v.relation_to_head, v.residence_type, v.status
FROM (VALUES
    ROW(10, 4, 'Dương Minh Trung', '1976-03-13', 'MALE', '001099000110', 'HEAD', 'PERMANENT', 'MOVED_OUT'),
    ROW(11, 4, 'Tạ Thị Yến', '1976-12-20', 'FEMALE', '001099000111', 'SPOUSE', 'PERMANENT', 'MOVED_OUT'),
    ROW(12, 4, 'Dương Thu Hạnh', '2003-07-05', 'FEMALE', '001099000112', 'CHILD', 'PERMANENT', 'MOVED_OUT'),
    ROW(13, 5, 'Nguyễn Thành Đạt', '1976-10-29', 'MALE', '001099000113', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(14, 5, 'Đặng Minh Trang', '1976-11-20', 'FEMALE', '001099000114', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(15, 5, 'Nguyễn Công Long', '2009-11-25', 'MALE', '001099000115', 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(16, 5, 'Nguyễn Hồng Vy', '2017-05-11', 'FEMALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(17, 6, 'Trịnh Gia Khoa', '1962-05-31', 'MALE', '001099000116', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(18, 6, 'Vũ Ngọc Linh', '1966-07-27', 'FEMALE', '001099000117', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(19, 6, 'Trịnh Minh Linh', '2007-11-10', 'FEMALE', '001099000118', 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(20, 6, 'Trịnh Thu Mai', '2014-08-11', 'FEMALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(21, 6, 'Trịnh Thành Long', '1941-03-24', 'MALE', '001099000119', 'PARENT', 'PERMANENT', 'DECEASED'),
    ROW(22, 7, 'Đặng Tuấn Anh', '1971-12-11', 'MALE', '001099000120', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(23, 7, 'Lương Bảo Hương', '1975-04-28', 'FEMALE', '001099000121', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(24, 7, 'Đặng Gia Thắng', '2005-03-23', 'MALE', '001099000122', 'CHILD', 'PERMANENT', 'MOVED_OUT'),
    ROW(25, 8, 'Đinh Thanh Oanh', '1962-11-29', 'FEMALE', '001099000123', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(26, 9, 'Phạm Tuấn Cường', '1968-06-25', 'MALE', '001099000124', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(27, 9, 'Ngô Ngọc Dung', '1972-06-09', 'FEMALE', '001099000125', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(28, 9, 'Phạm Thị Hạnh', '2021-07-15', 'FEMALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(29, 9, 'Phạm Bảo Lan', '2015-03-26', 'FEMALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(30, 9, 'Phạm Thành Sơn', '2005-03-10', 'MALE', '001099000126', 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(31, 9, 'Phạm Diệu An', '1951-02-08', 'FEMALE', '001099000127', 'PARENT', 'PERMANENT', 'ACTIVE'),
    ROW(32, 9, 'Hoàng Hoàng Hiếu', '2002-12-27', 'MALE', '001099000128', 'OTHER', 'TEMPORARY', 'ACTIVE'),
    ROW(33, 10, 'Ngô Hữu Long', '1964-04-15', 'MALE', '001099000129', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(34, 10, 'Ngô Khánh Mai', '1968-11-26', 'FEMALE', '001099000130', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(35, 10, 'Ngô Minh Lâm', '1990-01-25', 'MALE', '001099000131', 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(36, 10, 'Ngô Hoàng Hải', '2025-07-06', 'MALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(37, 11, 'Bùi Hữu Trung', '1988-10-27', 'MALE', '001099000132', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(38, 11, 'Tạ Thanh Giang', '1990-12-29', 'FEMALE', '001099000133', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(39, 11, 'Bùi Minh Huy', '2016-08-03', 'MALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(40, 11, 'Ngô Hoàng Lâm', '2001-02-01', 'MALE', '001099000134', 'OTHER', 'TEMPORARY', 'ACTIVE'),
    ROW(41, 12, 'Phạm Phương Yến', '1982-02-03', 'FEMALE', '001099000135', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(42, 12, 'Trịnh Công Tùng', '1983-04-25', 'MALE', '001099000136', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(43, 12, 'Phạm Thành Anh', '2018-05-04', 'MALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(44, 12, 'Phạm Văn Tùng', '2005-02-02', 'MALE', '001099000137', 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(45, 12, 'Phạm Diệu Hương', '1940-05-26', 'FEMALE', '001099000138', 'PARENT', 'PERMANENT', 'ACTIVE'),
    ROW(46, 12, 'Nguyễn Đức Phong', '2005-09-21', 'MALE', '001099000139', 'OTHER', 'TEMPORARY', 'ACTIVE'),
    ROW(47, 13, 'Nguyễn Thu Hà', '1989-07-03', 'FEMALE', '001099000140', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(48, 13, 'Phạm Minh Tùng', '1993-07-14', 'MALE', '001099000141', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(49, 13, 'Nguyễn Hữu Tùng', '1941-07-13', 'MALE', '001099000142', 'PARENT', 'PERMANENT', 'ACTIVE'),
    ROW(50, 14, 'Võ Minh Thắng', '1984-03-24', 'MALE', '001099000143', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(51, 14, 'Dương Thị My', '1988-05-14', 'FEMALE', '001099000144', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(52, 14, 'Võ Thị Giang', '2008-10-29', 'FEMALE', '001099000145', 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(53, 14, 'Võ Tuấn Bình', '2011-05-03', 'MALE', '001099000146', 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(54, 14, 'Võ Gia Kiên', '2006-11-07', 'MALE', '001099000147', 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(55, 15, 'Đinh Minh Anh', '1988-12-29', 'MALE', '001099000148', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(56, 15, 'Hồ Minh Dung', '1986-06-09', 'FEMALE', '001099000149', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(57, 15, 'Đinh Ngọc Linh', '2022-11-22', 'FEMALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(58, 15, 'Đặng Đức Cường', '1998-12-07', 'MALE', '001099000150', 'OTHER', 'TEMPORARY', 'ACTIVE'),
    ROW(59, 16, 'Trịnh Thành Quang', '1988-03-15', 'MALE', '001099000151', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(60, 16, 'Đinh Thanh Giang', '1990-05-27', 'FEMALE', '001099000152', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(61, 16, 'Trịnh Thành Phong', '2019-08-22', 'MALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(62, 16, 'Trịnh Thành Hải', '2010-05-05', 'MALE', '001099000153', 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(63, 16, 'Trịnh Thị Yến', '1948-02-24', 'FEMALE', '001099000154', 'PARENT', 'PERMANENT', 'ACTIVE'),
    ROW(64, 17, 'Hoàng Quốc Tùng', '1965-08-27', 'MALE', '001099000155', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(65, 17, 'Hồ Thu Nga', '1966-06-23', 'FEMALE', '001099000156', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(66, 17, 'Hoàng Minh Khoa', '2024-03-12', 'MALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(67, 17, 'Hoàng Văn Cường', '2025-08-07', 'MALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(68, 18, 'Phan Tuấn Hải', '1991-12-27', 'MALE', '001099000157', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(69, 18, 'Vũ Hồng Trang', '1993-03-04', 'FEMALE', '001099000158', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(70, 19, 'Phan Diệu Nga', '1991-01-28', 'FEMALE', '001099000159', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(71, 19, 'Đỗ Hữu Quang', '1989-06-23', 'MALE', '001099000160', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(72, 19, 'Phan Công Long', '2021-04-11', 'MALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(73, 20, 'Nguyễn Thành Cường', '1973-04-16', 'MALE', '001099000161', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(74, 20, 'Trịnh Phương Hoa', '1973-01-15', 'FEMALE', '001099000162', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(75, 20, 'Nguyễn Ngọc Trang', '1996-04-20', 'FEMALE', '001099000163', 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(76, 21, 'Phan Hữu Nam', '1977-10-17', 'MALE', '001099000164', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(77, 21, 'Nguyễn Thanh Yến', '1975-08-06', 'FEMALE', '001099000165', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(78, 21, 'Phan Văn Kiên', '2020-07-03', 'MALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(79, 22, 'Bùi Diệu An', '1979-11-24', 'FEMALE', '001099000166', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(80, 22, 'Nguyễn Hoàng Tâm', '1983-02-14', 'MALE', '001099000167', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(81, 23, 'Lương Diệu Mai', '1962-04-26', 'FEMALE', '001099000168', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(82, 23, 'Hồ Hoàng Phong', '1959-11-25', 'MALE', '001099000169', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(83, 24, 'Ngô Thu Trang', '1987-04-02', 'FEMALE', '001099000170', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(84, 24, 'Phan Công Hiếu', '1985-04-20', 'MALE', '001099000171', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(85, 24, 'Ngô Minh An', '2014-08-19', 'FEMALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(86, 24, 'Ngô Bảo Giang', '2015-09-26', 'FEMALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(87, 25, 'Võ Ngọc Hạnh', '1974-07-26', 'FEMALE', '001099000172', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(88, 25, 'Bùi Minh Khoa', '1974-09-17', 'MALE', '001099000173', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(89, 25, 'Võ Bảo Quyên', '2021-12-09', 'FEMALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(90, 25, 'Võ Phương Chi', '2009-06-24', 'FEMALE', '001099000174', 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(91, 25, 'Đinh Khánh Nhung', '2001-07-24', 'FEMALE', '001099000175', 'OTHER', 'TEMPORARY', 'ACTIVE'),
    ROW(92, 26, 'Phạm Đức Kiên', '1984-11-12', 'MALE', '001099000176', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(93, 26, 'Phạm Thu Mai', '1988-05-02', 'FEMALE', '001099000177', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(94, 27, 'Phan Thành Trung', '1971-11-16', 'MALE', '001099000178', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(95, 27, 'Tạ Hồng Giang', '1969-10-05', 'FEMALE', '001099000179', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(96, 27, 'Phan Gia Cường', '2018-10-31', 'MALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(97, 27, 'Phan Đức Thắng', '1942-08-09', 'MALE', '001099000180', 'PARENT', 'PERMANENT', 'ACTIVE'),
    ROW(98, 28, 'Lê Hoàng Huy', '1988-03-25', 'MALE', '001099000181', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(99, 28, 'Lê Diệu Hạnh', '1988-10-24', 'FEMALE', '001099000182', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(100, 29, 'Đinh Thành Phong', '1981-08-30', 'MALE', '001099000183', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(101, 29, 'Đinh Hoàng Hiếu', '1948-07-20', 'MALE', '001099000184', 'PARENT', 'PERMANENT', 'ACTIVE'),
    ROW(102, 30, 'Dương Quốc Tâm', '1981-12-18', 'MALE', '001099000185', 'HEAD', 'PERMANENT', 'ACTIVE'),
    ROW(103, 30, 'Đặng Hồng My', '1978-04-01', 'FEMALE', '001099000186', 'SPOUSE', 'PERMANENT', 'ACTIVE'),
    ROW(104, 30, 'Dương Thanh Loan', '2022-01-31', 'FEMALE', NULL, 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(105, 30, 'Dương Công Bình', '2011-05-08', 'MALE', '001099000187', 'CHILD', 'PERMANENT', 'ACTIVE'),
    ROW(106, 30, 'Dương Thanh Dung', '2011-09-03', 'FEMALE', '001099000188', 'CHILD', 'PERMANENT', 'ACTIVE')
) AS v (id, household_id, full_name, date_of_birth, gender, id_number, relation_to_head, residence_type, status)
WHERE EXISTS (SELECT 1 FROM user_account WHERE role = 'ADMIN');

INSERT IGNORE INTO residence_change (id, resident_id, type, household_id, from_household_id, previous_head_id, relation_to_head, change_date, note, recorded_by, created_at)
SELECT v.id, v.resident_id, v.type, v.household_id, NULL, NULL, v.relation_to_head, v.change_date, v.note, admin_user.admin_id, v.created_at
FROM (VALUES
    ROW(11, 10, 'MOVE_IN', 4, 'HEAD', '2021-05-01', 'Chuyển đến từ quận Hoàng Mai', '2021-05-01 09:00:00'),
    ROW(12, 11, 'MOVE_IN', 4, 'SPOUSE', '2021-05-01', NULL, '2021-05-01 09:05:00'),
    ROW(13, 12, 'MOVE_IN', 4, 'CHILD', '2021-05-01', NULL, '2021-05-01 09:10:00'),
    ROW(14, 10, 'MOVE_OUT', 4, NULL, '2025-06-30', 'Cả hộ chuyển đi', '2025-06-30 09:15:00'),
    ROW(15, 11, 'MOVE_OUT', 4, NULL, '2025-06-30', 'Cả hộ chuyển đi', '2025-06-30 09:20:00'),
    ROW(16, 12, 'MOVE_OUT', 4, NULL, '2025-06-30', 'Cả hộ chuyển đi', '2025-06-30 09:25:00'),
    ROW(17, 13, 'MOVE_IN', 5, 'HEAD', '2025-08-10', 'Chuyển đến từ tỉnh Nam Định', '2025-08-10 09:30:00'),
    ROW(18, 14, 'MOVE_IN', 5, 'SPOUSE', '2025-08-10', NULL, '2025-08-10 09:35:00'),
    ROW(19, 15, 'MOVE_IN', 5, 'CHILD', '2025-08-10', NULL, '2025-08-10 09:40:00'),
    ROW(20, 16, 'MOVE_IN', 5, 'CHILD', '2025-08-10', NULL, '2025-08-10 09:45:00'),
    ROW(21, 17, 'MOVE_IN', 6, 'HEAD', '2020-01-10', 'Chuyển đến từ tỉnh Nam Định', '2020-01-10 09:50:00'),
    ROW(22, 18, 'MOVE_IN', 6, 'SPOUSE', '2020-01-10', NULL, '2020-01-10 09:55:00'),
    ROW(23, 19, 'MOVE_IN', 6, 'CHILD', '2020-01-10', NULL, '2020-01-10 10:00:00'),
    ROW(24, 20, 'MOVE_IN', 6, 'CHILD', '2020-01-10', NULL, '2020-01-10 10:05:00'),
    ROW(25, 21, 'MOVE_IN', 6, 'PARENT', '2020-01-10', NULL, '2020-01-10 10:10:00'),
    ROW(26, 21, 'DEATH', 6, NULL, '2025-11-03', 'Từ trần', '2025-11-03 10:15:00'),
    ROW(27, 22, 'MOVE_IN', 7, 'HEAD', '2022-11-01', 'Thuê căn hộ', '2022-11-01 10:20:00'),
    ROW(28, 23, 'MOVE_IN', 7, 'SPOUSE', '2022-11-01', NULL, '2022-11-01 10:25:00'),
    ROW(29, 24, 'MOVE_IN', 7, 'CHILD', '2022-11-01', NULL, '2022-11-01 10:30:00'),
    ROW(30, 24, 'MOVE_OUT', 7, NULL, '2026-02-15', 'Chuyển vào TP.HCM làm việc', '2026-02-15 10:35:00'),
    ROW(31, 25, 'MOVE_IN', 8, 'HEAD', '2019-06-05', NULL, '2019-06-05 10:40:00'),
    ROW(32, 26, 'MOVE_IN', 9, 'HEAD', '2020-11-01', 'Chuyển đến từ quận Hoàng Mai', '2020-11-01 10:45:00'),
    ROW(33, 27, 'MOVE_IN', 9, 'SPOUSE', '2020-11-01', NULL, '2020-11-01 10:50:00'),
    ROW(34, 28, 'BIRTH', 9, 'CHILD', '2021-07-15', 'Khai sinh', '2021-07-15 10:55:00'),
    ROW(35, 29, 'MOVE_IN', 9, 'CHILD', '2020-11-01', NULL, '2020-11-01 11:00:00'),
    ROW(36, 30, 'MOVE_IN', 9, 'CHILD', '2020-11-01', NULL, '2020-11-01 11:05:00'),
    ROW(37, 31, 'MOVE_IN', 9, 'PARENT', '2020-11-01', NULL, '2020-11-01 11:10:00'),
    ROW(38, 32, 'MOVE_IN', 9, 'OTHER', '2025-09-18', 'Đăng ký tạm trú', '2025-09-18 11:15:00'),
    ROW(39, 33, 'MOVE_IN', 10, 'HEAD', '2022-05-20', 'Chuyển đến từ quận Hai Bà Trưng', '2022-05-20 11:20:00'),
    ROW(40, 34, 'MOVE_IN', 10, 'SPOUSE', '2022-05-20', NULL, '2022-05-20 11:25:00'),
    ROW(41, 35, 'MOVE_IN', 10, 'CHILD', '2022-05-20', NULL, '2022-05-20 11:30:00'),
    ROW(42, 36, 'BIRTH', 10, 'CHILD', '2025-07-06', 'Khai sinh', '2025-07-06 11:35:00'),
    ROW(43, 37, 'MOVE_IN', 11, 'HEAD', '2019-09-20', 'Mua căn hộ, chuyển đến ở', '2019-09-20 11:40:00'),
    ROW(44, 38, 'MOVE_IN', 11, 'SPOUSE', '2019-09-20', NULL, '2019-09-20 11:45:00'),
    ROW(45, 39, 'MOVE_IN', 11, 'CHILD', '2019-09-20', NULL, '2019-09-20 11:50:00'),
    ROW(46, 40, 'MOVE_IN', 11, 'OTHER', '2026-02-20', 'Đăng ký tạm trú', '2026-02-20 11:55:00'),
    ROW(47, 41, 'MOVE_IN', 12, 'HEAD', '2019-04-01', 'Chuyển đến từ quận Cầu Giấy', '2019-04-01 12:00:00'),
    ROW(48, 42, 'MOVE_IN', 12, 'SPOUSE', '2019-04-01', NULL, '2019-04-01 12:05:00'),
    ROW(49, 43, 'MOVE_IN', 12, 'CHILD', '2019-04-01', NULL, '2019-04-01 12:10:00'),
    ROW(50, 44, 'MOVE_IN', 12, 'CHILD', '2019-04-01', NULL, '2019-04-01 12:15:00'),
    ROW(51, 45, 'MOVE_IN', 12, 'PARENT', '2019-04-01', NULL, '2019-04-01 12:20:00'),
    ROW(52, 46, 'MOVE_IN', 12, 'OTHER', '2025-11-13', 'Đăng ký tạm trú', '2025-11-13 12:25:00'),
    ROW(53, 47, 'MOVE_IN', 13, 'HEAD', '2020-04-20', NULL, '2020-04-20 12:30:00'),
    ROW(54, 48, 'MOVE_IN', 13, 'SPOUSE', '2020-04-20', NULL, '2020-04-20 12:35:00'),
    ROW(55, 49, 'MOVE_IN', 13, 'PARENT', '2020-04-20', NULL, '2020-04-20 12:40:00'),
    ROW(56, 50, 'MOVE_IN', 14, 'HEAD', '2019-05-20', NULL, '2019-05-20 12:45:00'),
    ROW(57, 51, 'MOVE_IN', 14, 'SPOUSE', '2019-05-20', NULL, '2019-05-20 12:50:00'),
    ROW(58, 52, 'MOVE_IN', 14, 'CHILD', '2019-05-20', NULL, '2019-05-20 12:55:00'),
    ROW(59, 53, 'MOVE_IN', 14, 'CHILD', '2019-05-20', NULL, '2019-05-20 13:00:00'),
    ROW(60, 54, 'MOVE_IN', 14, 'CHILD', '2019-05-20', NULL, '2019-05-20 13:05:00'),
    ROW(61, 55, 'MOVE_IN', 15, 'HEAD', '2023-07-05', NULL, '2023-07-05 13:10:00'),
    ROW(62, 56, 'MOVE_IN', 15, 'SPOUSE', '2023-07-05', NULL, '2023-07-05 13:15:00'),
    ROW(63, 57, 'MOVE_IN', 15, 'CHILD', '2023-07-05', NULL, '2023-07-05 13:20:00'),
    ROW(64, 58, 'MOVE_IN', 15, 'OTHER', '2025-09-02', 'Đăng ký tạm trú', '2025-09-02 13:25:00'),
    ROW(65, 59, 'MOVE_IN', 16, 'HEAD', '2019-09-05', 'Chuyển đến từ quận Hoàng Mai', '2019-09-05 13:30:00'),
    ROW(66, 60, 'MOVE_IN', 16, 'SPOUSE', '2019-09-05', NULL, '2019-09-05 13:35:00'),
    ROW(67, 61, 'MOVE_IN', 16, 'CHILD', '2019-09-05', NULL, '2019-09-05 13:40:00'),
    ROW(68, 62, 'MOVE_IN', 16, 'CHILD', '2019-09-05', NULL, '2019-09-05 13:45:00'),
    ROW(69, 63, 'MOVE_IN', 16, 'PARENT', '2019-09-05', NULL, '2019-09-05 13:50:00'),
    ROW(70, 64, 'MOVE_IN', 17, 'HEAD', '2020-03-05', 'Chuyển đến từ quận Hai Bà Trưng', '2020-03-05 13:55:00'),
    ROW(71, 65, 'MOVE_IN', 17, 'SPOUSE', '2020-03-05', NULL, '2020-03-05 14:00:00'),
    ROW(72, 66, 'BIRTH', 17, 'CHILD', '2024-03-12', 'Khai sinh', '2024-03-12 14:05:00'),
    ROW(73, 67, 'BIRTH', 17, 'CHILD', '2025-08-07', 'Khai sinh', '2025-08-07 14:10:00'),
    ROW(74, 68, 'MOVE_IN', 18, 'HEAD', '2019-05-20', 'Chuyển đến từ quận Hai Bà Trưng', '2019-05-20 14:15:00'),
    ROW(75, 69, 'MOVE_IN', 18, 'SPOUSE', '2019-05-20', NULL, '2019-05-20 14:20:00'),
    ROW(76, 70, 'MOVE_IN', 19, 'HEAD', '2019-09-05', 'Chuyển đến từ quận Hoàng Mai', '2019-09-05 14:25:00'),
    ROW(77, 71, 'MOVE_IN', 19, 'SPOUSE', '2019-09-05', NULL, '2019-09-05 14:30:00'),
    ROW(78, 72, 'BIRTH', 19, 'CHILD', '2021-04-11', 'Khai sinh', '2021-04-11 14:35:00'),
    ROW(79, 73, 'MOVE_IN', 20, 'HEAD', '2021-03-20', 'Chuyển đến từ quận Hoàng Mai', '2021-03-20 14:40:00'),
    ROW(80, 74, 'MOVE_IN', 20, 'SPOUSE', '2021-03-20', NULL, '2021-03-20 14:45:00'),
    ROW(81, 75, 'MOVE_IN', 20, 'CHILD', '2021-03-20', NULL, '2021-03-20 14:50:00'),
    ROW(82, 76, 'MOVE_IN', 21, 'HEAD', '2020-03-10', 'Thuê căn hộ', '2020-03-10 14:55:00'),
    ROW(83, 77, 'MOVE_IN', 21, 'SPOUSE', '2020-03-10', NULL, '2020-03-10 15:00:00'),
    ROW(84, 78, 'BIRTH', 21, 'CHILD', '2020-07-03', 'Khai sinh', '2020-07-03 15:05:00'),
    ROW(85, 79, 'MOVE_IN', 22, 'HEAD', '2024-01-20', 'Mua căn hộ, chuyển đến ở', '2024-01-20 15:10:00'),
    ROW(86, 80, 'MOVE_IN', 22, 'SPOUSE', '2024-01-20', NULL, '2024-01-20 15:15:00'),
    ROW(87, 81, 'MOVE_IN', 23, 'HEAD', '2021-05-05', 'Chuyển đến từ quận Hoàng Mai', '2021-05-05 15:20:00'),
    ROW(88, 82, 'MOVE_IN', 23, 'SPOUSE', '2021-05-05', NULL, '2021-05-05 15:25:00'),
    ROW(89, 83, 'MOVE_IN', 24, 'HEAD', '2022-04-01', 'Thuê căn hộ', '2022-04-01 15:30:00'),
    ROW(90, 84, 'MOVE_IN', 24, 'SPOUSE', '2022-04-01', NULL, '2022-04-01 15:35:00'),
    ROW(91, 85, 'MOVE_IN', 24, 'CHILD', '2022-04-01', NULL, '2022-04-01 15:40:00'),
    ROW(92, 86, 'MOVE_IN', 24, 'CHILD', '2022-04-01', NULL, '2022-04-01 15:45:00'),
    ROW(93, 87, 'MOVE_IN', 25, 'HEAD', '2022-05-15', 'Chuyển đến từ quận Cầu Giấy', '2022-05-15 15:50:00'),
    ROW(94, 88, 'MOVE_IN', 25, 'SPOUSE', '2022-05-15', NULL, '2022-05-15 15:55:00'),
    ROW(95, 89, 'MOVE_IN', 25, 'CHILD', '2022-05-15', NULL, '2022-05-15 16:00:00'),
    ROW(96, 90, 'MOVE_IN', 25, 'CHILD', '2022-05-15', NULL, '2022-05-15 16:05:00'),
    ROW(97, 91, 'MOVE_IN', 25, 'OTHER', '2026-01-04', 'Đăng ký tạm trú', '2026-01-04 16:10:00'),
    ROW(98, 92, 'MOVE_IN', 26, 'HEAD', '2021-04-20', 'Chuyển đến từ quận Hoàng Mai', '2021-04-20 16:15:00'),
    ROW(99, 93, 'MOVE_IN', 26, 'SPOUSE', '2021-04-20', NULL, '2021-04-20 16:20:00'),
    ROW(100, 94, 'MOVE_IN', 27, 'HEAD', '2022-10-20', 'Chuyển đến từ quận Hoàng Mai', '2022-10-20 16:25:00'),
    ROW(101, 95, 'MOVE_IN', 27, 'SPOUSE', '2022-10-20', NULL, '2022-10-20 16:30:00'),
    ROW(102, 96, 'MOVE_IN', 27, 'CHILD', '2022-10-20', NULL, '2022-10-20 16:35:00'),
    ROW(103, 97, 'MOVE_IN', 27, 'PARENT', '2022-10-20', NULL, '2022-10-20 16:40:00'),
    ROW(104, 98, 'MOVE_IN', 28, 'HEAD', '2020-12-05', 'Chuyển đến từ quận Hoàng Mai', '2020-12-05 16:45:00'),
    ROW(105, 99, 'MOVE_IN', 28, 'SPOUSE', '2020-12-05', NULL, '2020-12-05 16:50:00'),
    ROW(106, 100, 'MOVE_IN', 29, 'HEAD', '2021-03-20', 'Chuyển đến từ tỉnh Nam Định', '2021-03-20 16:55:00'),
    ROW(107, 101, 'MOVE_IN', 29, 'PARENT', '2021-03-20', NULL, '2021-03-20 17:00:00'),
    ROW(108, 102, 'MOVE_IN', 30, 'HEAD', '2026-11-20', 'Chuyển đến từ tỉnh Nam Định', '2026-11-20 17:05:00'),
    ROW(109, 103, 'MOVE_IN', 30, 'SPOUSE', '2026-11-20', NULL, '2026-11-20 17:10:00'),
    ROW(110, 104, 'MOVE_IN', 30, 'CHILD', '2026-11-20', NULL, '2026-11-20 17:15:00'),
    ROW(111, 105, 'MOVE_IN', 30, 'CHILD', '2026-11-20', NULL, '2026-11-20 17:20:00'),
    ROW(112, 106, 'MOVE_IN', 30, 'CHILD', '2026-11-20', NULL, '2026-11-20 17:25:00')
) AS v (id, resident_id, type, household_id, relation_to_head, change_date, note, created_at)
CROSS JOIN (
    SELECT id AS admin_id FROM user_account WHERE role = 'ADMIN' ORDER BY id ASC LIMIT 1
) AS admin_user;

INSERT IGNORE INTO temp_residence (id, resident_id, from_date, to_date, reason)
SELECT v.id, v.resident_id, v.from_date, v.to_date, v.reason
FROM (VALUES
    ROW(2, 32, '2025-09-18', '2026-09-01', 'Đi làm tại Hà Nội'),
    ROW(3, 40, '2026-02-20', '2027-02-01', 'Ở cùng người thân'),
    ROW(4, 46, '2025-11-13', '2026-11-01', 'Đi làm tại Hà Nội'),
    ROW(5, 58, '2025-09-02', '2026-09-01', 'Sinh viên thuê trọ'),
    ROW(6, 91, '2026-01-04', '2027-01-01', 'Sinh viên thuê trọ')
) AS v (id, resident_id, from_date, to_date, reason)
WHERE EXISTS (SELECT 1 FROM user_account WHERE role = 'ADMIN');

INSERT IGNORE INTO temp_absence (id, resident_id, from_date, to_date, destination, reason)
SELECT v.id, v.resident_id, v.from_date, v.to_date, v.destination, v.reason
FROM (VALUES
    ROW(1, 41, '2026-09-01', '2027-06-30', 'Nhật Bản', 'Đi xuất khẩu lao động'),
    ROW(2, 18, '2026-11-15', '2027-02-15', 'Đà Nẵng', 'Công tác dài ngày'),
    ROW(3, 48, '2025-07-01', '2025-12-31', 'TP. Hồ Chí Minh', 'Đi học'),
    ROW(4, 92, '2026-03-01', '2026-05-31', 'Quảng Ninh', 'Chăm người thân ốm')
) AS v (id, resident_id, from_date, to_date, destination, reason)
WHERE EXISTS (SELECT 1 FROM user_account WHERE role = 'ADMIN');

-- Sync apartment.status for seeded apartments (ids 1..38) that have an active household.
UPDATE apartment
SET status = 'OCCUPIED'
WHERE id BETWEEN 1 AND 38
  AND EXISTS (
      SELECT 1
      FROM household h
      WHERE h.apartment_id = apartment.id
        AND h.move_out_date IS NULL
  );

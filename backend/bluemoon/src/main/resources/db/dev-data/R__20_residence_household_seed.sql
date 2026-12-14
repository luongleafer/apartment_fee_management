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

-- Sync apartment.status for seeded apartments that have an active household.
UPDATE apartment
SET status = 'OCCUPIED'
WHERE id IN (1, 2, 5)
  AND EXISTS (
      SELECT 1
      FROM household h
      WHERE h.apartment_id = apartment.id
        AND h.move_out_date IS NULL
  );

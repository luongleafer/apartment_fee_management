# Module residence

> Trạng thái: Nháp · Phụ trách: Sơn · Package: `com.bluemoon.residence`

## Trách nhiệm

- Căn hộ (chỉ căn hộ để ở và penthouse — không quản lý kiot,
  [ADR 0004](../decisions/0004-households-only-exclude-kiosks.md)).
- Chủ sở hữu căn hộ: giai đoạn sở hữu, đồng sở hữu, người đại diện nhận thông báo phí
  ([ADR 0008](../decisions/0008-apartment-ownership.md)).
- Hộ gia đình: căn hộ đang ở, ngày chuyển đến/đi. Chủ hộ là một nhân khẩu có quan hệ `HEAD`
  ([ADR 0006](../decisions/0006-head-of-household-as-resident-relation.md)).
- Nhân khẩu và biến đổi nhân khẩu (sinh, mất, chuyển đến, chuyển đi, chuyển hộ trong chung cư,
  đổi chủ hộ — [ADR 0007](../decisions/0007-residence-state-and-history.md)).
- Tạm trú, tạm vắng.
- Xuất thông tin dân cư cho cơ quan chức năng.
- (v2) Phương tiện của hộ.
- Cung cấp danh sách căn cho `billing` phát hành công nợ qua `ApartmentQueryService`
  ([API nội bộ](#api-nội-bộ-cho-module-khác),
  [02-architecture.md](../02-architecture.md#điểm-nối-giữa-residence-và-billing)).

## Dữ liệu

Bảng: `apartment`, `apartment_owner`, `household`, `resident`, `residence_change`,
`temp_residence`, `temp_absence`, `vehicle` (v2). Sơ đồ tổng: [03-erd.md](../03-erd.md).

Chú thích cột **Mới/Đổi**: **Mới** là cột hoặc bảng thêm ngày 2026-12-11 (cột thêm sau ghi kèm
ngày), **Đổi** là cột đổi enum hoặc ý nghĩa, **generated** là cột ảo MySQL tự tính
(`GENERATED ALWAYS AS (...)`), không ghi tay và **không map** trong entity JPA.

```mermaid
erDiagram
    apartment ||--o{ household : "có"
    apartment ||--|{ apartment_owner : "sở hữu bởi"
    resident |o--o{ apartment_owner : "là chủ sở hữu"
    household ||--|{ resident : "gồm"
    resident ||--o{ residence_change : "biến đổi"
    household ||--o{ residence_change : "xảy ra ở"
    resident ||--o{ temp_residence : "tạm trú"
    resident ||--o{ temp_absence : "tạm vắng"
    household ||--o{ vehicle : "đăng ký (v2)"
```

### Kỹ thuật "tối đa một dòng đang hiệu lực"

MySQL không có partial unique index (kiểu `UNIQUE ... WHERE ...`). Thay vào đó thêm một cột
generated **chỉ có giá trị khi dòng đang hiệu lực**, rồi đặt `UNIQUE` lên cột đó. `UNIQUE` cho
phép nhiều `NULL`, nên chỉ các dòng đang hiệu lực mới bị so trùng.

| Cột generated                | Bảng              | Biểu thức                                                                         | Chặn                      |
| ---------------------------- | ----------------- | --------------------------------------------------------------------------------- | ------------------------- |
| `head_of_household_id`       | `resident`        | `CASE WHEN relation_to_head = 'HEAD' AND status = 'ACTIVE' THEN household_id END` | 2 chủ hộ trong một hộ     |
| `primary_owner_apartment_id` | `apartment_owner` | `CASE WHEN is_primary AND to_date IS NULL THEN apartment_id END`                  | 2 đại diện sở hữu một căn |
| `active_apartment_id`        | `household`       | `CASE WHEN move_out_date IS NULL THEN apartment_id END`                           | 2 hộ đang ở cùng một căn  |

Ví dụ với `resident`:

| id | household_id | relation_to_head | status | head_of_household_id |
|---|---|---|---|---|
| 1 | 10 | `HEAD` | `ACTIVE` | **10** |
| 2 | 10 | `SPOUSE` | `ACTIVE` | NULL |
| 3 | 10 | `CHILD` | `ACTIVE` | NULL |
| 4 | 10 | `CHILD` | `ACTIVE` | NULL |
| 5 | 10 | `HEAD` | `DECEASED` | NULL |

Đặt người số 2 thành `HEAD` thì cột của dòng 2 thành `10`, trùng dòng 1, MySQL từ chối.

Lưu ý:

- Cột generated được khai báo dạng cột ảo (`GENERATED ALWAYS AS (CASE WHEN ... THEN ... END)`),
  không dùng `IF()` hay `STORED` vì H2 (chế độ MySQL dùng cho test) không hỗ trợ; ý nghĩa ràng
  buộc giữ nguyên theo [ADR 0006](../decisions/0006-head-of-household-as-resident-relation.md) và
  [ADR 0008](../decisions/0008-apartment-ownership.md).
- Cột generated không được dùng `CURDATE()`/`NOW()`, nên "đang hiệu lực" phải dựa vào
  `to_date IS NULL`, `move_out_date IS NULL` hoặc `status`. Vì vậy `apartment_owner.to_date` chỉ
  ghi khi việc sở hữu **đã kết thúc**.
- MySQL kiểm tra `UNIQUE` sau **từng câu lệnh**. Khi đổi chủ hộ hoặc đổi đại diện, phải hạ dòng
  cũ trước rồi mới nâng dòng mới, trong cùng một transaction.
- DB chỉ chặn được **tối đa một**. **Ít nhất một** (hộ đang ở phải có chủ hộ, căn phải có đại
  diện sở hữu) do service chặn.

### `apartment`

| Cột | Kiểu | Ràng buộc | Mới/Đổi | Ý nghĩa |
|---|---|---|---|---|
| `id` | BIGINT | PK | | |
| `code` | VARCHAR(10) | UNIQUE, NOT NULL | | Mã căn, vd `1203` |
| `floor` | INT | NOT NULL | | Tầng |
| `area_m2` | DECIMAL(8,2) | NOT NULL, `> 0` | | Diện tích, dùng tính phí theo m² |
| `type` | VARCHAR(20) | NOT NULL | | `STANDARD` \| `PENTHOUSE` |
| `status` | VARCHAR(20) | NOT NULL | | `VACANT` \| `OCCUPIED`. Suy ra từ hộ đang ở; service cập nhật cùng transaction với thay đổi của hộ, không cho sửa tay. Không có `RENTED`/`UNHANDED` (ADR 0008) |

### `apartment_owner` (mới)

Mỗi dòng là **một giai đoạn sở hữu** của một người với một căn
([ADR 0008](../decisions/0008-apartment-ownership.md)). Chủ sở hữu khác chủ hộ: không cần sống ở
căn đó, có thể sở hữu nhiều căn, một căn có thể đồng sở hữu.

| Cột | Kiểu | Ràng buộc | Mới/Đổi | Ý nghĩa |
|---|---|---|---|---|
| `id` | BIGINT | PK | Mới | |
| `apartment_id` | BIGINT | FK → `apartment.id`, NOT NULL | Mới | Căn được sở hữu |
| `full_name` | VARCHAR(100) | NOT NULL | Mới | Tên chủ sở hữu |
| `id_number` | VARCHAR(12) | NULL | Mới | CCCD |
| `phone` | VARCHAR(15) | NULL | Mới | Liên hệ khi gửi thông báo phí |
| `resident_id` | BIGINT | FK → `resident.id`, NULL | Mới | Chỉ có khi chủ sở hữu đang là nhân khẩu ở BlueMoon. Không bắt buộc vì chủ sở hữu có thể sống nơi khác |
| `is_primary` | BOOLEAN | NOT NULL | Mới | Người đại diện nhận thông báo phí. Mỗi căn đúng một đại diện đang hiệu lực |
| `from_date` | DATE | NOT NULL | Mới | Ngày bắt đầu sở hữu |
| `to_date` | DATE | NULL, `>= from_date` | Mới | `NULL` = đang sở hữu. Chỉ ghi khi đã kết thúc (bán, sang tên) |
| `primary_owner_apartment_id` | BIGINT | generated, UNIQUE | Mới | `apartment_id` nếu `is_primary` và `to_date IS NULL`, ngược lại `NULL` |
| `version` | BIGINT | NOT NULL, DEFAULT 0 | Mới (2026-12-13) | Optimistic lock (`@Version`), Hibernate tự tăng mỗi lần cập nhật để chặn lost update trên dòng chủ sở hữu |

### `household`

| Cột                   | Kiểu   | Ràng buộc                     | Mới/Đổi | Ý nghĩa                                                      |
| --------------------- | ------ | ----------------------------- | ------- | ------------------------------------------------------------ |
| `id`                  | BIGINT | PK                            |         |                                                              |
| `apartment_id`        | BIGINT | FK → `apartment.id`, NOT NULL |         | Căn hộ đang ở                                                |
| `move_in_date`        | DATE   | NOT NULL                      |         | Ngày chuyển đến                                              |
| `move_out_date`       | DATE   | NULL, `>= move_in_date`       | Đổi     | `NULL` = hộ đang ở. Thay cho cột `status` đã bỏ              |
| `active_apartment_id` | BIGINT | generated, UNIQUE             | Mới     | `apartment_id` nếu `move_out_date IS NULL`, ngược lại `NULL` |

Đã bỏ (ADR 0006, 0007):

- `head_resident_id`: chủ hộ là `resident.relation_to_head = 'HEAD'`.
- `status` (`ACTIVE | MOVED_OUT`): trùng thông tin với `move_out_date`.

### `resident`

Mỗi người là **đúng một dòng** và thuộc **đúng một hộ** trong BlueMoon. Chuyển hộ thì đổi
`household_id` và ghi `TRANSFER`, không tạo dòng mới
([ADR 0006](../decisions/0006-head-of-household-as-resident-relation.md)).

| Cột | Kiểu | Ràng buộc | Mới/Đổi | Ý nghĩa |
|---|---|---|---|---|
| `id` | BIGINT | PK | | |
| `household_id` | BIGINT | FK → `household.id`, NOT NULL | | Hộ hiện tại. Bị ghi đè khi chuyển hộ; lịch sử nằm ở `residence_change` |
| `full_name` | VARCHAR(100) | NOT NULL | | |
| `date_of_birth` | DATE | NOT NULL | | |
| `gender` | VARCHAR(10) | NOT NULL | | |
| `id_number` | VARCHAR(12) | UNIQUE, NULL | | CCCD. Nullable vì trẻ em có thể chưa có (chờ chốt) |
| `relation_to_head` | VARCHAR(20) | NOT NULL | Đổi | `HEAD` \| `SPOUSE` \| `CHILD` \| `PARENT` \| `SIBLING` \| `GRANDPARENT` \| `GRANDCHILD` \| `CHILD_IN_LAW` \| `OTHER`. Chủ hộ là `HEAD` |
| `residence_type` | VARCHAR(20) | NOT NULL | Mới | `PERMANENT` (thường trú) \| `TEMPORARY` (tạm trú) ở hộ hiện tại |
| `status` | VARCHAR(20) | NOT NULL | Đổi | `ACTIVE` \| `MOVED_OUT` \| `DECEASED`. Vòng đời trong BlueMoon. Đang tạm vắng vẫn là `ACTIVE` |
| `head_of_household_id` | BIGINT | generated, UNIQUE | Mới | `household_id` nếu `HEAD` và `ACTIVE`, ngược lại `NULL` |

Thay cho `status` cũ (`PERMANENT | TEMPORARY_RESIDENT | TEMPORARILY_ABSENT | MOVED_OUT |
DECEASED`), vì enum cũ gộp loại cư trú với vòng đời
([ADR 0007](../decisions/0007-residence-state-and-history.md)):

| `status` cũ | Tương ứng mới |
|---|---|
| `PERMANENT` | `residence_type = PERMANENT`, `status = ACTIVE` |
| `TEMPORARY_RESIDENT` | `residence_type = TEMPORARY`, `status = ACTIVE` |
| `TEMPORARILY_ABSENT` | `status = ACTIVE` + có dòng `temp_absence` bao hôm nay (tính lúc query) |
| `MOVED_OUT`, `DECEASED` | giữ nguyên ở `status`; `residence_type` vẫn giữ loại cư trú trước đó |

### `residence_change`

Lịch sử **biến đổi nhân khẩu** (UC07): mỗi sự kiện là một dòng. `resident` chỉ giữ trạng thái
**hiện tại**; bảng này giữ **chuyện gì đã xảy ra, ở hộ nào, khi nào, ai ghi nhận**, để xuất cho
cơ quan chức năng. Tạm trú, tạm vắng **không** ghi ở đây, vì đã có bảng giai đoạn riêng.

| Cột | Kiểu | Ràng buộc | Mới/Đổi | Ý nghĩa |
|---|---|---|---|---|
| `id` | BIGINT | PK | | |
| `resident_id` | BIGINT | FK → `resident.id`, NOT NULL | Đổi | Người của sự kiện. Với `HEAD_CHANGE` là **chủ hộ mới** |
| `type` | VARCHAR(20) | NOT NULL | Đổi | `BIRTH` \| `DEATH` \| `MOVE_IN` \| `MOVE_OUT` \| `TRANSFER` \| `HEAD_CHANGE` |
| `household_id` | BIGINT | FK → `household.id`, NOT NULL | Mới | Hộ nơi sự kiện xảy ra. Với `TRANSFER` là **hộ đích**. Cần vì `resident.household_id` bị ghi đè |
| `from_household_id` | BIGINT | FK → `household.id`, NULL | Mới | Hộ cũ. Chỉ cho `TRANSFER` |
| `previous_head_id` | BIGINT | FK → `resident.id`, NULL | Mới | Chủ hộ cũ. Chỉ cho `HEAD_CHANGE` |
| `relation_to_head` | VARCHAR(20) | NULL | Mới | Quan hệ với chủ hộ **sau** sự kiện. Cho `BIRTH`, `MOVE_IN`, `TRANSFER`. Dòng `MOVE_IN` có `HEAD` cho biết chủ hộ đầu tiên |
| `change_date` | DATE | NOT NULL | | Ngày xảy ra biến đổi (không phải ngày nhập liệu) |
| `note` | VARCHAR(255) | NULL | | Vd chuyển đến từ đâu, chuyển đi đâu |
| `recorded_by` | BIGINT | FK → `user_account.id`, NOT NULL | | Lấy từ tài khoản đang đăng nhập |
| `created_at` | DATETIME | NOT NULL | Mới | Lúc nhập vào hệ thống |

`type` mới:

- `TRANSFER`: chuyển sang hộ khác **trong** BlueMoon. Không phải `MOVE_OUT`, vì người đó vẫn ở
  chung cư. `MOVE_IN`/`MOVE_OUT` chỉ dùng khi đến từ ngoài hoặc rời khỏi BlueMoon.
- `HEAD_CHANGE`: đổi chủ hộ. **Chỉ ghi khi chủ hộ thật sự đổi.** Hộ chưa đổi chủ hộ lần nào thì
  chủ hộ là người có dòng `MOVE_IN` với `HEAD` lúc lập hộ.

Cột nào bắt buộc theo `type` (chặn bằng `CHECK` và ở service):

| `type` | `household_id` | `from_household_id` | `previous_head_id` | `relation_to_head` |
|---|---|---|---|---|
| `BIRTH` | bắt buộc | — | — | bắt buộc |
| `DEATH` | bắt buộc | — | — | — |
| `MOVE_IN` | bắt buộc | — | — | bắt buộc |
| `MOVE_OUT` | bắt buộc | — | — | — |
| `TRANSFER` | bắt buộc (hộ đích) | bắt buộc | — | bắt buộc |
| `HEAD_CHANGE` | bắt buộc | — | bắt buộc | — |

Ghi một biến đổi cập nhật luôn `resident` (và `household` nếu cần) trong **cùng transaction**:

| `type` | Cập nhật |
|---|---|
| `BIRTH`, `MOVE_IN` | Tạo `resident` với `status = ACTIVE`, `household_id`, `relation_to_head`, `residence_type`. Tạm trú thì thêm dòng `temp_residence` |
| `MOVE_OUT` | `status = MOVED_OUT` |
| `DEATH` | `status = DECEASED` |
| `TRANSFER` | `household_id` = hộ đích, `relation_to_head` mới |
| `HEAD_CHANGE` | Chủ hộ cũ nhận quan hệ mới **trước**, rồi chủ hộ mới thành `HEAD`; tính lại quan hệ các thành viên khác (không log từng dòng ở v1) |

Ví dụ: A là chủ hộ H1, chuyển sang H2 làm con rể, W lên làm chủ hộ H1. Log có 2 dòng:

| `type` | `resident_id` | `household_id` | `from_household_id` | `previous_head_id` | `relation_to_head` |
|---|---|---|---|---|---|
| `TRANSFER` | A | H2 | H1 | — | `CHILD_IN_LAW` |
| `HEAD_CHANGE` | W | H1 | — | A | — |

### `temp_residence` · `temp_absence`

Mỗi bản ghi là **một lần** đăng ký tạm trú / tạm vắng của một nhân khẩu, không phải một loại
nhân khẩu. Một người có thể tạm trú, tạm vắng nhiều lần, nên quan hệ với `resident` là 1–N:
bảng có `id` riêng, `resident_id` chỉ là khóa ngoại (không dùng `resident_id` làm khóa chính,
vì như vậy mỗi người chỉ có một bản ghi và phải ghi đè lịch sử).

- **Tạm trú:** hiện trạng là `resident.residence_type = TEMPORARY`; `temp_residence` lưu
  **thời hạn**, mỗi lần đăng ký hoặc gia hạn là một dòng. Người tạm trú vẫn là nhân khẩu bình
  thường của hộ, có `relation_to_head`, có thể là `HEAD` (vd hộ thuê nhà).
- **Tạm vắng:** không lưu trạng thái trên `resident`. Đang tạm vắng khi có dòng `temp_absence`
  với `from_date ≤ hôm nay ≤ to_date`.

`temp_residence`:

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `resident_id` | BIGINT | FK → `resident.id`, NOT NULL | Người đăng ký tạm trú |
| `from_date` | DATE | NOT NULL | Ngày bắt đầu |
| `to_date` | DATE | NOT NULL, `>= from_date` | Ngày kết thúc |
| `reason` | VARCHAR(255) | NULL | Lý do tạm trú |

`temp_absence`:

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `resident_id` | BIGINT | FK → `resident.id`, NOT NULL | Người đăng ký tạm vắng |
| `from_date` | DATE | NOT NULL | Ngày bắt đầu |
| `to_date` | DATE | NOT NULL, `>= from_date` | Ngày kết thúc |
| `destination` | VARCHAR(255) | NULL | Nơi đến |
| `reason` | VARCHAR(255) | NULL | Lý do tạm vắng |

Các khoảng tạm trú (hoặc tạm vắng) của **cùng một người** không được chồng lên nhau; service
kiểm tra khi thêm, vi phạm trả `409 CONFLICT`.

> TODO (Sơn): bổ sung từ điển dữ liệu `vehicle` (v2).

## Quy tắc nghiệp vụ

1. Một căn hộ có tối đa **một** hộ đang ở (`move_out_date IS NULL`) tại một thời điểm. DB chặn
   bằng `household.active_apartment_id`.
2. `apartment.status` suy ra từ hộ: có hộ đang ở → `OCCUPIED`, không có → `VACANT`.
   Không cho sửa tay.
3. Mỗi hộ đang ở có **đúng một** chủ hộ (`relation_to_head = HEAD`, `status = ACTIVE`), và chủ
   hộ là nhân khẩu của chính hộ đó. DB chặn "tối đa một", service chặn "ít nhất một".
4. Mỗi người là một dòng `resident` và thuộc đúng một hộ trong BlueMoon. Thêm nhân khẩu có CCCD
   đã thuộc một hộ khác thì từ chối (`409 CONFLICT`); phải dùng `TRANSFER`.
5. Tạo hộ (`POST /households`) phải kèm chủ hộ, tạo cả hai trong một transaction. Không có hộ
   rỗng.
6. Chủ hộ rời hộ (`TRANSFER`, `MOVE_OUT`, `DEATH`) khi hộ còn nhân khẩu `ACTIVE` khác thì
   request phải kèm `newHeadId` (một nhân khẩu `ACTIVE` của hộ). Sự kiện chính, `HEAD_CHANGE`
   và quan hệ của những người còn lại ghi trong **một transaction**.
7. Hộ kết thúc **khi và chỉ khi** không còn nhân khẩu `ACTIVE`: người cuối cùng rời hộ thì đặt
   `move_out_date`. Cả hộ chuyển đi (`POST /households/{id}/move-out`) ghi `MOVE_OUT` cho từng
   người còn ở rồi đặt `move_out_date`.
8. Biến đổi nhân khẩu, tạm trú, tạm vắng chỉ **thêm bản ghi lịch sử**, không ghi đè.
9. Mỗi căn có ít nhất một chủ sở hữu đang hiệu lực và **đúng một** đại diện (`is_primary`).
   Sang tên: đóng `to_date` của chủ cũ, thêm dòng chủ mới.
10. Phí theo m² do **chủ sở hữu** đóng, kể cả khi căn trống
    ([ADR 0008](../decisions/0008-apartment-ownership.md)). Công nợ và thanh toán gắn với căn hộ,
    không quy định ai nộp ([ADR 0009](../decisions/0009-billing-by-apartment.md)).
11. Không xóa căn hộ, hộ, nhân khẩu hoặc chủ sở hữu đã có lịch sử (công nợ, biến đổi nhân
    khẩu).

## API nội bộ (cho module khác)

Không phải REST endpoint: là interface Java trong `com.bluemoon.residence.api`, module khác inject và
gọi trực tiếp. Đây là cách duy nhất module khác được đọc dữ liệu residence (trừ `reporting` đọc bằng
query, [02-architecture.md](../02-architecture.md#quy-tắc-phụ-thuộc-giữa-module)).

| Method | Trả về | Dùng bởi | Trạng thái | Ghi chú |
|---|---|---|---|---|
| `ApartmentQueryService.getApartmentsForBilling()` | `List<BillingApartmentDTO>` | `billing` (phát hành công nợ) | 🟢 implemented | Mọi căn, kể cả căn trống, sắp theo mã căn ([ADR 0009](../decisions/0009-billing-by-apartment.md)) |
| `ApartmentQueryService.findActiveHouseholdId(Long apartmentId)` | `Optional<Long>` | `billing` và module khác | 🟢 implemented | ID hộ đang ở (`move_out_date IS NULL`) của căn; rỗng nếu căn trống; ném `NotFoundException` nếu căn hộ không tồn tại |
| `ApartmentQueryService.getApartmentIdOfHousehold(Long householdId)` | `Long` | `billing` và module khác | 🟢 implemented | ID căn hộ của hộ gia đình; ném `NotFoundException` nếu hộ gia đình không tồn tại |

`BillingApartmentDTO(Long apartmentId, String apartmentCode, BigDecimal areaM2, Long activeHouseholdId)`.
`activeHouseholdId` là hộ đang ở (`household.move_out_date IS NULL`) lúc gọi, `null` nếu căn trống.
Số xe cho phí gửi xe thêm khi làm v2. Thêm trường thì sửa ở residence và cập nhật bảng này.

## API (nháp)

Quy ước chung: [04-api-conventions.md](../04-api-conventions.md). Path tính từ `/api`.
Role: ghi = ADMIN, STAFF; đọc = tất cả. Riêng `GET /apartments/export` và `GET /residents/export`
(xuất cho cơ quan chức năng): ADMIN, STAFF.

| Method | Path | Trạng thái | Thay cho API cũ |
|---|---|---|---|
| GET | `/apartments` | 🟢 implemented | `GET /api/apartments/list`, `GET /api/apartments/filter`, `GET /api/admin/apartment-list` |
| GET | `/apartments/{id}` | 🟢 implemented | `GET /api/admin/apartment-list/edit-apartment/{id}` |
| POST | `/apartments` | 🟢 implemented | `POST /api/admin/apartment-list/add-apartment` |
| PUT | `/apartments/{id}` | 🟢 implemented | `POST /api/admin/apartment-list/edit-apartment` |
| DELETE | `/apartments/{id}` | 🟢 implemented | `DELETE /api/admin/apartment-list/delete/{id}` |
| GET | `/apartments/floors` | 🟢 implemented | `GET /api/apartments/floors` |
| GET | `/apartments/export` | 🟡 planned | `GET /api/export/apartments` (chưa từng có ở backend) |
| — | — | — | `POST /api/apartments/batch-update-status` — **bỏ** (trạng thái tự suy ra) |
| GET | `/apartments/{id}/owners` | 🟢 implemented | — (mới, ADR 0008; `?current=true` chỉ lấy chủ đang sở hữu) |
| POST | `/apartments/{id}/owners` | 🟢 implemented | — (mới: thêm chủ sở hữu hoặc đồng sở hữu) |
| PUT | `/apartment-owners/{id}` | 🟢 implemented | — (mới: sửa thông tin, đổi đại diện, đóng `to_date` khi sang tên) |
| GET | `/households` | 🟡 planned | `GET /api/admin/apartment-list/residents/{apartmentId}` |
| GET | `/households/{id}` | 🟡 planned | — |
| POST | `/households` | 🟡 planned | — |
| PUT | `/households/{id}` | 🟡 planned | — |
| POST | `/households/{id}/move-out` | 🟡 planned | — |
| GET | `/residents` | 🟡 planned | `GET /api/residents/filter`, `GET /api/residents/admin/filter` |
| GET | `/residents/{id}` | 🟡 planned | — |
| POST | `/households/{id}/residents` | 🟡 planned | — |
| PUT | `/residents/{id}` | 🟡 planned | — |
| GET | `/residents/{id}/changes` | 🟡 planned | — |
| POST | `/residents/{id}/changes` | 🟡 planned | — (body theo `type`; `TRANSFER` kèm hộ đích, `HEAD_CHANGE` và chủ hộ rời hộ kèm `newHeadId`) |
| GET | `/temp-residences` · `/temp-absences` | 🟡 planned | — |
| POST | `/temp-residences` · `/temp-absences` | 🟡 planned | — |
| GET | `/residents/export` | 🟡 planned | `GET /api/export/users` (chưa từng có ở backend) |
| GET | `/households/{id}/vehicles` (v2) | 🟡 planned | — |
| POST | `/households/{id}/vehicles` (v2) | 🟡 planned | — |
| PUT | `/vehicles/{id}` (v2) | 🟡 planned | — |

> TODO (Sơn): bổ sung contract cho các endpoint hộ, nhân khẩu, tạm trú/tạm vắng ở PR 2.

### Contract: căn hộ và chủ sở hữu

#### Quyết định do plan chốt

| Điểm | Quyết định |
|---|---|
| Chuẩn hóa chuỗi | **Mọi** trường `String` của request: trim, rỗng hoặc toàn khoảng trắng → `null` (trong compact constructor của record), để trường bắt buộc rỗng chỉ ra đúng 1 lỗi `Không được để trống`. `code` chuyển IN HOA (`Locale.ROOT`) sau khi trim **chỉ khi toàn ký tự ASCII**; chuỗi có ký tự ngoài ASCII giữ nguyên để `@Pattern` từ chối (vd `ı01`, `ſ1`, `ﬀ1` → `400`) |
| Mã căn `code` | `^[A-Z0-9-]{1,10}$` sau chuẩn hóa. Trùng (không phân biệt hoa thường) → `409`. Khi sửa căn: so với các căn **khác** (`existsByCodeIgnoreCaseAndIdNot`), gửi lại mã của chính nó (kể cả chữ thường) → `200` |
| `floor` | Số nguyên `>= 1` |
| `areaM2` | `> 0`, tối đa 6 chữ số phần nguyên, 2 chữ số thập phân |
| `idNumber` (chủ sở hữu) | Tùy chọn, đúng 12 chữ số. **Được trùng** giữa các dòng (một người sở hữu nhiều căn) |
| `phone` | Tùy chọn, `^0\d{9}$` |
| `residentId` của chủ sở hữu | PR 1 không nhận trong request; response luôn có trường này (`null`). PR 2 mở |
| `status` của căn | Tạo mới luôn `VACANT`; không có trong request nào (suy ra từ hộ, PR 2 cập nhật) |
| Tạo căn | Bắt buộc kèm danh sách chủ sở hữu ban đầu (ADR 0008: căn luôn có chủ), **đúng một** `isPrimary = true`. Cùng một transaction |
| Sửa căn (`PUT`) | Gửi đủ `code`, `floor`, `areaM2`, `type`. Không sửa chủ sở hữu ở đây |
| Xóa căn | Chỉ khi căn **chưa từng có hộ** và **chưa có chủ sở hữu nào đã kết thúc** (tức là tạo nhầm). Xóa luôn các dòng `apartment_owner`. Vi phạm ràng buộc DB khi xóa (vd công nợ của billing trỏ tới) → `409` |
| Thêm chủ sở hữu có `isPrimary = true` | Hạ đại diện hiện tại, `flush`, rồi mới lưu người mới (MySQL kiểm tra `UNIQUE` sau từng câu lệnh) |
| Sửa chủ sở hữu (`PUT /apartment-owners/{id}`) | Gửi đủ `fullName`, `idNumber`, `phone`, `isPrimary`, `fromDate`, `toDate` (sửa được `fromDate` nhập nhầm). Chỉ sửa được dòng đang hiệu lực (`to_date IS NULL`). Chỉ khi `!owner.isPrimary() && request.isPrimary()` mới hạ đại diện cũ, `flush`, rồi nâng; sửa thông tin của chính đại diện thì không hạ ai. Đại diện hiện tại không được tự hạ (`isPrimary = false`) hay kết thúc (`toDate` khác `null`): phải nâng người khác trước |
| Thứ tự kiểm tra `PUT /apartment-owners/{id}` | `404` → `OWNER_ENDED` → `INVALID_DATE_RANGE` → `INVALID_PRIMARY_OWNER`; khi đại diện gửi cả `isPrimary = false` lẫn `toDate` thì nhận thông điệp của nhánh `toDate` |
| Khóa lạc quan `apartment_owner` | Cột `version` (`BIGINT NOT NULL DEFAULT 0`) + `@Version` trên `ApartmentOwner`: Hibernate ghi `UPDATE ... WHERE id = ? AND version = ?`; transaction ghi sau (trong hai request chạy đồng thời) nhận `409 CONFLICT` (`Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại`). Chặn lost update khiến căn mất đại diện (T2 đọc đồng sở hữu B với `is_primary = false` rồi chỉ sửa SĐT; cùng lúc T1 nâng B làm đại diện và hạ A; T2 ghi đè lại `is_primary = false` — `UNIQUE` chỉ chặn "nhiều hơn 1", không chặn "0"). Phạm vi: chỉ bảng `apartment_owner`; `@Version` chỉ chặn ghi đè **trong khoảng đọc–ghi của một request** (hai request chạy đồng thời). Với form cũ trên giao diện (client không gửi `version`), các luật `422` chặn được trường hợp làm căn mất đại diện (`INVALID_PRIMARY_OWNER`) và sửa dòng đã kết thúc (`OWNER_ENDED`); phần còn lại gồm các trường thông tin (`fullName`, `idNumber`, `phone`, `fromDate`) theo nguyên tắc **ghi sau thắng**, và một form cũ của A còn `isPrimary = true` sau khi B đã được nâng, nếu gửi lại sẽ nâng A lại và hạ B (căn vẫn đúng một đại diện, nhưng thay đổi của người trước bị hoàn tác). `DELETE /apartments/{id}` gặp xung đột tương tự trên dòng chủ sở hữu đang xóa cũng trả cùng `409` này |
| Sang tên | `POST` chủ mới với `isPrimary = true`, rồi `PUT` từng chủ cũ với `toDate` |
| `GET /apartments` | Query: `keyword` (chuỗi con của `code`, không phân biệt hoa thường; `%`, `_`, `\` hiểu theo nghĩa đen), `floor`, `status`, `type`, `page`, `size`, `sort`. `keyword` được trim, rỗng thì bỏ lọc; escape theo thứ tự `\` → `%` → `_`. `sort` client gửi chỉ nhận `code`, `floor`, `areaM2` (kiểm tra **trước** khi thêm mặc định); không gửi → `code,asc`; sau đó luôn nối `id,asc` làm khóa phụ; trường khác → `400 VALIDATION_ERROR`. Chỉ `code` chấp nhận `ignorecase`; gửi `ignorecase` cho `floor` hoặc `areaM2` → `400 VALIDATION_ERROR` |
| `GET /apartments/{id}/owners` | `?current=true`: chỉ dòng `to_date IS NULL`; mặc định trả cả lịch sử. Sắp `fromDate` giảm dần, rồi `id` giảm dần |
| `GET /apartments/floors` | Mảng số tầng khác nhau, tăng dần, vd `[2, 3, 4, 5]` |

#### DTO và endpoint

`ApartmentResponse` (phần tử của `GET /apartments`):

```json
{
  "id": 1,
  "code": "1203",
  "floor": 12,
  "areaM2": 75.50,
  "type": "STANDARD",
  "status": "VACANT",
  "primaryOwner": { "id": 3, "fullName": "Nguyễn Văn A", "phone": "0900000001" }
}
```

`ApartmentDetailResponse` (`GET`/`POST`/`PUT /apartments/{id}`): các trường như trên, cộng `"currentOwners": [OwnerResponse]` (sắp `isPrimary` trước, rồi `fromDate` tăng dần, rồi `id` tăng dần; sắp ngay trong `ApartmentDetailResponse.of`, không phụ thuộc thứ tự request).

`OwnerResponse`:

```json
{
  "id": 3,
  "apartmentId": 1,
  "fullName": "Nguyễn Văn A",
  "idNumber": "001099000001",
  "phone": "0900000001",
  "residentId": null,
  "isPrimary": true,
  "fromDate": "2020-05-01",
  "toDate": null
}
```

| Endpoint | Body | Thành công |
|---|---|---|
| `GET /apartments` | — | `200` `PageResponse<ApartmentResponse>` |
| `GET /apartments/{id}` | — | `200` `ApartmentDetailResponse` |
| `GET /apartments/floors` | — | `200` `[2, 3, 4]` |
| `POST /apartments` | `{code, floor, areaM2, type, owners: [{fullName, idNumber, phone, isPrimary, fromDate}]}` | `201` `ApartmentDetailResponse` |
| `PUT /apartments/{id}` | `{code, floor, areaM2, type}` | `200` `ApartmentDetailResponse` |
| `DELETE /apartments/{id}` | — | `204` |
| `GET /apartments/{id}/owners` | — | `200` `[OwnerResponse]` |
| `POST /apartments/{id}/owners` | `{fullName, idNumber, phone, isPrimary, fromDate}` | `201` `OwnerResponse` |
| `PUT /apartment-owners/{id}` | `{fullName, idNumber, phone, isPrimary, fromDate, toDate}` | `200` `OwnerResponse` |

#### Mã lỗi

| HTTP | `code` | `message` | Khi nào |
|---|---|---|---|
| 404 | `NOT_FOUND` | `Không tìm thấy căn hộ` | id căn không tồn tại |
| 404 | `NOT_FOUND` | `Không tìm thấy chủ sở hữu` | id chủ sở hữu không tồn tại |
| 409 | `CONFLICT` | `Mã căn hộ đã tồn tại` | trùng `code`, kể cả do request đồng thời |
| 409 | `CONFLICT` | `Căn hộ đã có dữ liệu liên quan, không thể xóa` | xóa căn đã có hộ, có chủ đã kết thúc, hoặc bị khóa ngoại chặn |
| 409 | `CONFLICT` | `Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại` | `UNIQUE` đại diện sở hữu bị vi phạm hoặc xung đột khóa lạc quan (`@Version`) trên `apartment_owner` lúc `flush` (khi thêm/sửa chủ sở hữu hoặc xóa căn hộ) |
| 422 | `INVALID_PRIMARY_OWNER` | `Căn hộ phải có đúng một người đại diện sở hữu` | tạo căn với 0 hoặc nhiều hơn 1 đại diện; hạ đại diện hiện tại |
| 422 | `INVALID_PRIMARY_OWNER` | `Hãy chọn người đại diện khác trước khi kết thúc sở hữu của người đại diện` | đặt `toDate` cho đại diện hiện tại, hoặc gửi `toDate` kèm `isPrimary = true` |
| 422 | `OWNER_ENDED` | `Chủ sở hữu này đã kết thúc sở hữu, không thể sửa` | `PUT` dòng đã có `to_date` |
| 422 | `INVALID_DATE_RANGE` | `Ngày kết thúc sở hữu phải sau hoặc bằng ngày bắt đầu` | `toDate < fromDate` |

#### Thông điệp validation

| Trường | Annotation | `message` |
|---|---|---|
| `code` | `@NotBlank` / `@Pattern(regexp = "^[A-Z0-9-]{1,10}$")` | `Không được để trống` / `Mã căn hộ tối đa 10 ký tự, chỉ gồm chữ không dấu, số và dấu gạch ngang` |
| `floor` | `@NotNull` / `@Min(1)` | `Không được để trống` / `Tầng phải lớn hơn hoặc bằng 1` |
| `areaM2` | `@NotNull` / `@DecimalMin(value = "0", inclusive = false)` / `@Digits(integer = 6, fraction = 2)` | `Không được để trống` / `Diện tích phải lớn hơn 0` / `Diện tích tối đa 6 chữ số phần nguyên và 2 chữ số thập phân` |
| `type` | `@NotNull` | `Vui lòng chọn loại căn hộ` |
| `owners` | `@NotEmpty` trên `List<@NotNull @Valid OwnerRequest>` | `Căn hộ phải có ít nhất một chủ sở hữu` (`@NotEmpty`) / `Không được để trống` (`@NotNull` phần tử) |
| `fullName` | `@NotBlank` / `@Size(max = 100)` | `Không được để trống` / `Họ tên tối đa 100 ký tự` |
| `idNumber` | `@Pattern(regexp = "^\\d{12}$")` | `CCCD phải gồm đúng 12 chữ số` |
| `phone` | `@Pattern(regexp = "^0\\d{9}$")` | `Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0` |
| `isPrimary` | `@NotNull` | `Không được để trống` |
| `fromDate` (cả `OwnerRequest` lẫn `UpdateOwnerRequest`) | `@NotNull` | `Không được để trống` |

## Việc cần chốt

- Các trường bắt buộc khi khai báo nhân khẩu (CCCD với trẻ em chưa có?). Riêng chủ sở hữu căn
  hộ: CCCD tùy chọn, nếu có phải gồm đúng 12 chữ số.
- Mẫu xuất thông tin cho cơ quan chức năng gồm những cột nào.
- **Tách hộ** (một phần nhân khẩu tách ra lập hộ mới): ngoài v1. Nếu cần, làm bằng cách tạo hộ
  mới rồi `TRANSFER` từng người.
- Để sau v1: log `RELATION_CHANGE` (lịch sử quan hệ khi đổi chủ hộ), log `RESIDENCE_TYPE_CHANGE`
  (chuyển từ tạm trú sang thường trú) — [ADR 0007](../decisions/0007-residence-state-and-history.md).
- Đưa `version` vào contract `PUT /apartment-owners/{id}` (`OwnerResponse` trả `version`, request
  bắt buộc gửi lại, lệch → `409`) để chặn ghi đè từ form cũ: tạm hoãn, chốt sau (2026-12-13). Phía
  FE (`frontend/src/services/residenceApi.js` — `apartmentOwnerBody` — và `ApartmentOwnerModal.js`,
  hiện nằm trên nhánh `feature/fe-residence-management`, chưa merge) sẽ phải gửi thêm `version` nếu
  chốt.

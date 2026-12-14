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

Chú thích cột **Mới/Đổi**: **Mới** là cột hoặc bảng thêm ngày 2026-12-11, **Đổi** là cột đổi
enum hoặc ý nghĩa, **generated** là cột MySQL tự tính (`GENERATED ALWAYS AS (...) STORED`),
không ghi tay và không map để ghi trong JPA (`insertable = false, updatable = false`).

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

| Cột generated | Bảng | Biểu thức | Chặn |
|---|---|---|---|
| `head_of_household_id` | `resident` | `IF(relation_to_head = 'HEAD' AND status = 'ACTIVE', household_id, NULL)` | 2 chủ hộ trong một hộ |
| `primary_owner_apartment_id` | `apartment_owner` | `IF(is_primary AND to_date IS NULL, apartment_id, NULL)` | 2 đại diện sở hữu một căn |
| `active_apartment_id` | `household` | `IF(move_out_date IS NULL, apartment_id, NULL)` | 2 hộ đang ở cùng một căn |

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

### `household`

| Cột | Kiểu | Ràng buộc | Mới/Đổi | Ý nghĩa |
|---|---|---|---|---|
| `id` | BIGINT | PK | | |
| `apartment_id` | BIGINT | FK → `apartment.id`, NOT NULL | | Căn hộ đang ở |
| `move_in_date` | DATE | NOT NULL | | Ngày chuyển đến |
| `move_out_date` | DATE | NULL, `>= move_in_date` | Đổi | `NULL` = hộ đang ở. Thay cho cột `status` đã bỏ |
| `active_apartment_id` | BIGINT | generated, UNIQUE | Mới | `apartment_id` nếu `move_out_date IS NULL`, ngược lại `NULL` |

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
| `ApartmentQueryService.getApartmentsForBilling()` | `List<BillingApartmentDTO>` | `billing` (phát hành công nợ) | 🟡 chỉ có interface | Mọi căn, kể cả căn trống, sắp theo mã căn ([ADR 0009](../decisions/0009-billing-by-apartment.md)) |

`BillingApartmentDTO(Long apartmentId, String apartmentCode, BigDecimal areaM2, Long activeHouseholdId)`.
`activeHouseholdId` là hộ đang ở (`household.move_out_date IS NULL`) lúc gọi, `null` nếu căn trống.
Số xe cho phí gửi xe thêm khi làm v2. Thêm trường thì sửa ở residence và cập nhật bảng này.

## API (nháp)

Quy ước chung: [04-api-conventions.md](../04-api-conventions.md). Path tính từ `/api`.
Role: ghi = ADMIN, STAFF; đọc = tất cả. Riêng `GET /apartments/export` và `GET /residents/export`
(xuất cho cơ quan chức năng): ADMIN, STAFF.

| Method | Path | Trạng thái | Thay cho API cũ |
|---|---|---|---|
| GET | `/apartments` | 🟡 planned | `GET /api/apartments/list`, `GET /api/apartments/filter`, `GET /api/admin/apartment-list` |
| GET | `/apartments/{id}` | 🟡 planned | `GET /api/admin/apartment-list/edit-apartment/{id}` |
| POST | `/apartments` | 🟡 planned | `POST /api/admin/apartment-list/add-apartment` |
| PUT | `/apartments/{id}` | 🟡 planned | `POST /api/admin/apartment-list/edit-apartment` |
| DELETE | `/apartments/{id}` | 🟡 planned | `DELETE /api/admin/apartment-list/delete/{id}` |
| GET | `/apartments/floors` | 🟡 planned | `GET /api/apartments/floors` |
| GET | `/apartments/export` | 🟡 planned | `GET /api/export/apartments` (chưa từng có ở backend) |
| — | — | — | `POST /api/apartments/batch-update-status` — **bỏ** (trạng thái tự suy ra) |
| GET | `/apartments/{id}/owners` | 🟡 planned | — (mới, ADR 0008; `?current=true` chỉ lấy chủ đang sở hữu) |
| POST | `/apartments/{id}/owners` | 🟡 planned | — (mới: thêm chủ sở hữu hoặc đồng sở hữu) |
| PUT | `/apartment-owners/{id}` | 🟡 planned | — (mới: sửa thông tin, đổi đại diện, đóng `to_date` khi sang tên) |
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

> TODO (Sơn): thêm ví dụ request/response cho từng endpoint khi chốt.

## Việc cần chốt

- Các trường bắt buộc khi khai báo nhân khẩu (CCCD với trẻ em chưa có?).
- Mẫu xuất thông tin cho cơ quan chức năng gồm những cột nào.
- **Tách hộ** (một phần nhân khẩu tách ra lập hộ mới): ngoài v1. Nếu cần, làm bằng cách tạo hộ
  mới rồi `TRANSFER` từng người.
- Để sau v1: log `RELATION_CHANGE` (lịch sử quan hệ khi đổi chủ hộ), log `RESIDENCE_TYPE_CHANGE`
  (chuyển từ tạm trú sang thường trú) — [ADR 0007](../decisions/0007-residence-state-and-history.md).

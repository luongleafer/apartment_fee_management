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
| `gender` | VARCHAR(10) | NOT NULL | | `MALE` \| `FEMALE` |
| `id_number` | VARCHAR(12) | UNIQUE, NULL | | CCCD/mã định danh, đúng 12 chữ số. Tùy chọn vì trẻ em có thể chưa có. `UNIQUE` trên mọi `status` |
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
| `original_change_date` | DATE | NULL | Mới (2026-12-14) | `change_date` lúc ghi lần đầu, chỉ có khi dòng đã bị sửa ngày. `NULL` = chưa sửa |
| `corrected_at` | DATETIME | NULL | Mới (2026-12-14) | Lần sửa ngày gần nhất |
| `corrected_by` | BIGINT | FK → `user_account.id`, NULL | Mới (2026-12-14) | Người sửa ngày gần nhất |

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
| `BIRTH`, `MOVE_IN` | Ghi qua `POST /households` (chủ hộ) hoặc `POST /households/{id}/residents`, không qua `/residents/{id}/changes`. Tạo `resident` với `status = ACTIVE`, `household_id`, `relation_to_head`, `residence_type`; người đã `MOVED_OUT` quay lại (`MOVE_IN` kèm `residentId`) thì kích hoạt lại dòng cũ. Tạm trú thì thêm dòng `temp_residence` |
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

Các khoảng tạm trú (hoặc tạm vắng) của **cùng một người** không được chồng lên nhau (kể cả ngày
biên: `from_date ≤ other.to_date` và `to_date ≥ other.from_date`); service kiểm tra khi thêm,
vi phạm trả `409 CONFLICT`.

> TODO (Sơn): bổ sung từ điển dữ liệu `vehicle` (v2).

## Quy tắc nghiệp vụ

1. Một căn hộ có tối đa **một** hộ đang ở (`move_out_date IS NULL`) tại một thời điểm. DB chặn
   bằng `household.active_apartment_id`.
2. `apartment.status` suy ra từ hộ: có hộ đang ở → `OCCUPIED`, không có → `VACANT`.
   Không cho sửa tay.
3. Mỗi hộ đang ở có **đúng một** chủ hộ (`relation_to_head = HEAD`, `status = ACTIVE`), và chủ
   hộ là nhân khẩu của chính hộ đó. DB chặn "tối đa một", service chặn "ít nhất một".
4. Mỗi người là một dòng `resident` và thuộc đúng một hộ trong BlueMoon. Thêm người mới có CCCD
   trùng với nhân khẩu đã có (mọi `status`) thì từ chối (`409 CONFLICT`). Người đã có thì dùng
   `residentId`: đang ở hộ khác → `TRANSFER` (hoặc làm chủ hộ mới qua `POST /households`), đã
   chuyển đi → kích hoạt lại bằng `MOVE_IN`.
5. Tạo hộ (`POST /households`) phải kèm chủ hộ (người mới hoặc người đã có), tạo trong một
   transaction. Không có hộ rỗng.
6. Chủ hộ rời hộ (`TRANSFER`, `MOVE_OUT`, `DEATH`, hoặc làm chủ hộ mới ở căn khác) khi hộ còn
   nhân khẩu `ACTIVE` khác thì request phải kèm `newHead` (chủ hộ mới và quan hệ **đủ** của mọi
   người còn lại, [ADR 0006](../decisions/0006-head-of-household-as-resident-relation.md)). Sự
   kiện chính, `HEAD_CHANGE` và quan hệ của những người còn lại ghi trong **một transaction**.
7. Hộ kết thúc **khi và chỉ khi** không còn nhân khẩu `ACTIVE`: người cuối cùng rời hộ thì đặt
   `move_out_date`. Cả hộ chuyển đi (`POST /households/{id}/move-out`) ghi `MOVE_OUT` cho từng
   người còn ở rồi đặt `move_out_date`.
8. Biến đổi nhân khẩu, tạm trú, tạm vắng chỉ **thêm bản ghi lịch sử**, không ghi đè. Ngoại lệ
   duy nhất: sửa `moveInDate` của hộ hoặc `dateOfBirth` của người (nhập nhầm) cập nhật luôn
   `change_date` của dòng lập hộ / dòng `BIRTH`, giữ `original_change_date` và ghi
   `corrected_at`, `corrected_by`.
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
| `ApartmentQueryService.getApartmentSummaries(Collection<Long> apartmentIds)` | `Map<Long, ApartmentSummaryDTO>` | `billing` (mã căn hộ cho công nợ, khoản nộp) | 🟢 implemented | Một query cho cả danh sách; bỏ qua `null` và id trùng; id không tồn tại thì không có trong map; đầu vào rỗng/`null` trả map rỗng |
| `ApartmentQueryService.getNoticeRecipients(Collection<Long> apartmentIds)` | `Map<Long, NoticeRecipientDTO>` | `billing` (người nhận thông báo thu tiền `GET /periods/{id}/notices`) | 🟢 implemented | Xác định tại thời điểm in ([ADR 0009](../decisions/0009-billing-by-apartment.md)): chủ hộ đang ở (`HOUSEHOLD_HEAD`, kèm `phone` nếu chủ hộ cũng là chủ sở hữu hiện tại của căn đó, ngược lại `null` vì `resident` không lưu SĐT) hoặc chủ sở hữu đại diện (`PRIMARY_OWNER`) nếu căn trống; bỏ qua `null`/trùng/không tồn tại |
| `ApartmentQueryService.findActiveHouseholdId(Long apartmentId)` | `Optional<Long>` | `billing` và module khác | 🟢 implemented | ID hộ đang ở (`move_out_date IS NULL`) của căn; rỗng nếu căn trống; ném `NotFoundException` nếu căn hộ không tồn tại |
| `ApartmentQueryService.getApartmentIdOfHousehold(Long householdId)` | `Long` | `billing` và module khác | 🟢 implemented | ID căn hộ của hộ gia đình; ném `NotFoundException` nếu hộ gia đình không tồn tại |

- `BillingApartmentDTO(Long apartmentId, String apartmentCode, BigDecimal areaM2, Long activeHouseholdId)`:
  `activeHouseholdId` là hộ đang ở (`household.move_out_date IS NULL`) lúc gọi, `null` nếu căn trống.
  Số xe cho phí gửi xe thêm khi làm v2.
- `ApartmentSummaryDTO(Long id, String code)`.
- `NoticeRecipientDTO(Long apartmentId, String apartmentCode, Long activeHouseholdId, String fullName, String phone, NoticeRecipientType type)` với `NoticeRecipientType = HOUSEHOLD_HEAD | PRIMARY_OWNER`.

Thêm trường thì sửa ở residence và cập nhật bảng này.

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
| GET | `/apartments/export` | 🟢 implemented | `GET /api/export/apartments` (chưa từng có ở backend) |
| — | — | — | `POST /api/apartments/batch-update-status` — **bỏ** (trạng thái tự suy ra) |
| GET | `/apartments/{id}/owners` | 🟢 implemented | — (mới, ADR 0008; `?current=true` chỉ lấy chủ đang sở hữu) |
| POST | `/apartments/{id}/owners` | 🟢 implemented | — (mới: thêm chủ sở hữu hoặc đồng sở hữu) |
| PUT | `/apartment-owners/{id}` | 🟢 implemented | — (mới: sửa thông tin, đổi đại diện, đóng `to_date` khi sang tên) |
| GET | `/households` | 🟢 implemented | `GET /api/admin/apartment-list/residents/{apartmentId}` |
| GET | `/households/{id}` | 🟢 implemented | — |
| POST | `/households` | 🟢 implemented | — |
| PUT | `/households/{id}` | 🟢 implemented | — |
| POST | `/households/{id}/move-out` | 🟢 implemented | — |
| GET | `/residents` | 🟢 implemented | `GET /api/residents/filter`, `GET /api/residents/admin/filter` |
| GET | `/residents/{id}` | 🟢 implemented | — |
| POST | `/households/{id}/residents` | 🟢 implemented | — |
| PUT | `/residents/{id}` | 🟢 implemented | — |
| GET | `/residents/{id}/changes` | 🟢 implemented | — |
| POST | `/residents/{id}/changes` | 🟢 implemented | — (body theo `type`; `TRANSFER` kèm hộ đích, chủ hộ rời hộ kèm `newHead`, `HEAD_CHANGE` kèm `relations`) |
| GET | `/temp-residences` | 🟢 implemented | — |
| POST | `/temp-residences` | 🟢 implemented | — |
| GET | `/temp-absences` | 🟢 implemented | — |
| POST | `/temp-absences` | 🟢 implemented | — |
| GET | `/residents/export` | 🟢 implemented | `GET /api/export/users` (chưa từng có ở backend) |
| GET | `/households/{id}/vehicles` (v2) | 🟡 planned | — |
| POST | `/households/{id}/vehicles` (v2) | 🟡 planned | — |
| PUT | `/vehicles/{id}` (v2) | 🟡 planned | — |

Contract hộ, nhân khẩu, biến đổi nhân khẩu (PR 2): [mục bên dưới](#contract-hộ-nhân-khẩu-biến-đổi-nhân-khẩu).
Contract tạm trú, tạm vắng, xuất dữ liệu (PR 3): [mục bên dưới](#contract-tạm-trú-tạm-vắng-xuất-dữ-liệu).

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
| `residentId` của chủ sở hữu | Hiện chưa nhận trong request; response luôn trả `null` (hoãn liên kết sang PR sau, chưa mở ở PR 2) |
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

### Contract: hộ, nhân khẩu, biến đổi nhân khẩu

Chốt 2026-12-14 (PR 2).

#### Quyết định

| Điểm | Quyết định |
|---|---|
| Chuẩn hóa chuỗi | Như phần căn hộ: mọi `String` trim, rỗng → `null` |
| Trường không thuộc trường hợp | `400 VALIDATION_ERROR`, không bỏ qua (vd `toHouseholdId` với `DEATH`, `newHead` với `HEAD_CHANGE`, `changeDate` với `BIRTH`, `temporaryResidence` với `PERMANENT`, trường thông tin người khi đã gửi `residentId`) |
| `BIRTH`/`MOVE_IN` | Ghi bởi endpoint tạo người (`POST /households`, `POST /households/{id}/residents`). `/residents/{id}/changes` chỉ nhận `DEATH`, `MOVE_OUT`, `TRANSFER`, `HEAD_CHANGE` |
| Server tự suy ra | `fromHouseholdId` (hộ hiện tại), `previousHeadId` (chủ hộ hiện tại), `recorded_by` (`SecurityUtils.currentUserId()`), `change_date` của `BIRTH` (= `dateOfBirth`) và của dòng lập hộ (= `moveInDate`) |
| Người đã có | Gửi `residentId` thay cho thông tin người. `ACTIVE` ở hộ khác → `TRANSFER`; `MOVED_OUT` → kích hoạt lại + `MOVE_IN`; `DECEASED` → `422` |
| Tạm trú lúc tạo | `residenceType = TEMPORARY` bắt buộc kèm `temporaryResidence {fromDate?, toDate, reason?}`; ghi `temp_residence` cùng transaction. `fromDate` `null` → `change_date` của sự kiện vào hộ. Không gửi `residentId` trong đó |
| `relations` khi đổi chủ hộ | **Bắt buộc đủ**: đúng tập nhân khẩu `ACTIVE` còn lại của hộ sau sự kiện, trừ chủ hộ mới (với `HEAD_CHANGE`: gồm cả chủ hộ cũ). Không trùng, không `HEAD` |
| Thứ tự ngày | Ngày sự kiện không ở tương lai (không có chuyển đi hẹn trước). `moveInDate` của một hộ ≥ `move_out_date` lớn nhất của các hộ đã kết thúc trong cùng căn (hai hộ của cùng một căn không chồng thời gian; được phép bằng nhau khi hộ trước đi và hộ sau đến cùng ngày). `changeDate` ≥ `change_date` mới nhất của người đó (và của chủ hộ mới khi có `newHead`; `HEAD_CHANGE`: của cả chủ hộ cũ); `BIRTH`: `dateOfBirth` ≥ `moveInDate` của hộ; `MOVE_IN`: ≥ `dateOfBirth` và ≥ `moveInDate` của hộ; `TRANSFER`: ≥ `moveInDate` hộ đích; hộ kết thúc (move-out cả hộ hoặc người cuối rời hộ): ngày kết thúc ≥ `moveInDate` và ≥ `change_date` mới nhất của mọi dòng xảy ra ở hộ hoặc rời khỏi hộ (`household_id` hoặc `from_household_id` là hộ); `temporaryResidence`: `change_date ≤ fromDate ≤ toDate` |
| Sửa ngày nhập nhầm | Chỉ `moveInDate` (`PUT /households/{id}`) và `dateOfBirth` (`PUT /residents/{id}`). Cập nhật luôn `change_date` của dòng lập hộ (dòng `id` nhỏ nhất của hộ) / dòng `BIRTH`; lần sửa đầu gán `original_change_date`; luôn gán `corrected_at`, `corrected_by`; ngày không đổi thì không ghi (`200`, kể cả hộ lập bằng `TRANSFER`). Dòng lập hộ là `TRANSFER` → không sửa được `moveInDate` (`422` khi đổi ngày). `temp_residence.from_date` không đi theo |
| `apartment.status` | Hộ vào căn → `OCCUPIED`; hộ kết thúc → `VACANT`; cùng transaction |
| Ghi trên hộ/người | Chỉ hộ đang ở và nhân khẩu `ACTIVE` (trừ kích hoạt lại người `MOVED_OUT`) |
| Thứ tự ghi khi đổi chủ hộ | `UNIQUE` chủ hộ kiểm theo từng câu lệnh: hạ/đổi chủ cũ → `flush` → (nếu chủ hộ rời hộ có `newHead`: ghi dòng sự kiện chính `DEATH`/`MOVE_OUT`/`TRANSFER` ngay sau `flush`, trước khi nâng chủ hộ mới) → nâng chủ mới → `flush` → cập nhật `relations` → ghi dòng `HEAD_CHANGE` cuối cùng. Dòng `HEAD_CHANGE` phát sinh khi chủ hộ rời hộ có `newHead` mang `note = null`; `HEAD_CHANGE` gửi trực tiếp giữ `note` của request |
| Role | Ghi: ADMIN, STAFF; đọc: mọi role |

#### DTO

`HouseholdResponse` (phần tử của `GET /households`); `HouseholdDetailResponse` thêm
`"members": [ResidentResponse]` (nhân khẩu `ACTIVE`, chủ hộ trước, rồi `dateOfBirth` tăng dần,
rồi `id`). Hộ đã kết thúc: `head = null`, `members = []`, `activeMemberCount = 0`.

```json
{
  "id": 10,
  "apartmentId": 1,
  "apartmentCode": "1203",
  "moveInDate": "2026-12-10",
  "moveOutDate": null,
  "head": { "id": 42, "fullName": "Trần Văn A" },
  "activeMemberCount": 3
}
```

`ResidentResponse`:

```json
{
  "id": 42,
  "householdId": 10,
  "apartmentCode": "1203",
  "fullName": "Trần Văn A",
  "dateOfBirth": "1985-03-02",
  "gender": "MALE",
  "idNumber": "001085000001",
  "relationToHead": "HEAD",
  "residenceType": "TEMPORARY",
  "status": "ACTIVE"
}
```

`ResidenceChangeResponse` (`recordedBy`, `correctedBy` là `{id, fullName}`, tên lấy qua
`AccountQueryService.getAccountSummaries(ids)` một lần cho cả mảng; `correctedBy = null` khi chưa
sửa):

```json
{
  "id": 7,
  "type": "TRANSFER",
  "residentId": 42,
  "householdId": 11,
  "fromHouseholdId": 10,
  "previousHeadId": null,
  "relationToHead": "CHILD_IN_LAW",
  "changeDate": "2026-12-12",
  "note": null,
  "recordedBy": { "id": 2, "fullName": "Nguyễn Thị Thu" },
  "createdAt": "2026-12-14T09:30:00",
  "originalChangeDate": null,
  "correctedAt": null,
  "correctedBy": null
}
```

`NewHead`: `{ "residentId": 43, "relations": [ { "residentId": 44, "relationToHead": "CHILD" } ] }`.

`TemporaryResidenceInput`: `{ "fromDate": null, "toDate": "2027-06-30", "reason": "Thuê nhà" }`.

#### Endpoint

| Endpoint | Body | Thành công |
|---|---|---|
| `GET /households` | — | `200` `PageResponse<HouseholdResponse>` |
| `GET /households/{id}` | — | `200` `HouseholdDetailResponse` |
| `POST /households` | `{apartmentId, moveInDate, note, head}` | `201` `HouseholdDetailResponse` |
| `PUT /households/{id}` | `{moveInDate}` | `200` `HouseholdDetailResponse` |
| `POST /households/{id}/move-out` | `{moveOutDate, note}` | `200` `HouseholdDetailResponse` |
| `GET /residents` | — | `200` `PageResponse<ResidentResponse>` |
| `GET /residents/{id}` | — | `200` `ResidentResponse` |
| `POST /households/{id}/residents` | xem dưới | `201` `ResidentResponse` |
| `PUT /residents/{id}` | `{fullName, dateOfBirth, gender, idNumber, relationToHead}` | `200` `ResidentResponse` |
| `GET /residents/{id}/changes` | — | `200` `[ResidenceChangeResponse]` |
| `POST /residents/{id}/changes` | xem dưới | `201` `[ResidenceChangeResponse]` (1 hoặc 2 dòng vừa ghi) |

**`GET /households`**: query `keyword` (chuỗi con của mã căn hoặc họ tên chủ hộ, không phân biệt hoa
thường; `%`, `_`, `\` hiểu nghĩa đen; trên MySQL `keyword` **không phân biệt dấu**, vd `"nguyen"` khớp
Nguyễn/Nguyên/Nguyện, do collation `utf8mb4_unicode_ci` — đây là hành vi chấp nhận), `apartmentId`,
`active` (`true` đang ở, `false` đã kết thúc, bỏ trống = tất cả), `page`, `size`, `sort` (`apartmentCode`,
`moveInDate`; mặc định `apartmentCode,asc`; luôn nối `id,asc`; trường khác → `400`).

**`GET /residents`**: query `keyword` (chuỗi con của họ tên hoặc CCCD, cùng cách escape; trên MySQL
`keyword` **không phân biệt dấu**, vd `"nguyen"` khớp Nguyễn/Nguyên/Nguyện, do collation — đây là hành vi
chấp nhận), `householdId`, `apartmentId`, `status`, `residenceType`, `page`, `size`, `sort` (`fullName`,
`dateOfBirth`; mặc định `fullName,asc`; luôn nối `id,asc`).

**`GET /residents/{id}/changes`**: mảng các dòng có `resident_id = {id}`, `changeDate` giảm dần rồi `id`
giảm dần.

**`POST /households`**: căn đang có hộ ở → `409`. `head` là **người mới**
`{fullName, dateOfBirth, gender, idNumber, residenceType, temporaryResidence}` (ghi `MOVE_IN`
quan hệ `HEAD`, `change_date = moveInDate`) **hoặc người đã có**
`{residentId, residenceType, temporaryResidence, newHead}`:

- `ACTIVE` ở hộ khác: ghi `TRANSFER` sang hộ mới (`HEAD`, `change_date = moveInDate`),
  `residenceType` giữ nguyên (gửi `residenceType`/`temporaryResidence` → `400`). Là chủ hộ cũ và
  hộ cũ còn người → `newHead` cho hộ cũ bắt buộc; là người cuối → hộ cũ kết thúc
  (`move_out_date = moveInDate`), căn cũ → `VACANT`.
- `MOVED_OUT`: kích hoạt lại (`ACTIVE`, hộ mới, `HEAD`, `residenceType` bắt buộc), ghi `MOVE_IN`.
- `moveInDate` ≥ `change_date` mới nhất của người đó.

Với mọi nhánh (chủ hộ mới hoặc người đã có), `moveInDate` ≥ `move_out_date` lớn nhất của các hộ đã kết
thúc trong cùng căn (nếu có). Căn → `OCCUPIED`.

**`POST /households/{id}/residents`**: hộ đang ở.

- Người mới: `{fullName, dateOfBirth, gender, idNumber, relationToHead, residenceType, changeType,
  changeDate, note, temporaryResidence}`. `changeType`: `BIRTH` (không gửi `changeDate`, server
  lấy `dateOfBirth`) hoặc `MOVE_IN` (`changeDate` bắt buộc).
- Người `MOVED_OUT` quay lại: `{residentId, relationToHead, residenceType, changeType: "MOVE_IN",
  changeDate, note, temporaryResidence}`. Kích hoạt lại dòng cũ. `residentId` của người `ACTIVE`
  → `422` (dùng `TRANSFER`); `BIRTH` kèm `residentId` → `400`.
- `relationToHead` là `HEAD` → `422 INVALID_RELATIONS`.

**`PUT /households/{id}`**: chỉ sửa `moveInDate` nhập nhầm của hộ đang ở (không sửa căn,
`moveOutDate`). `moveInDate` không đổi → `200`, không ghi gì (kể cả hộ lập bằng `TRANSFER`);
`422 BUSINESS_RULE_VIOLATION` chỉ khi đổi ngày. Khi đổi ngày, `moveInDate` mới không trước
`move_out_date` lớn nhất của các hộ đã kết thúc trong cùng căn (nếu có), không sau `change_date`
**sớm nhất** của các dòng khác trong hộ, không trước `dateOfBirth` của chủ hộ đầu tiên và `change_date`
liền trước của người đó (người được kích hoạt lại), không sau `from_date` của mọi `temp_residence` của
chủ hộ đầu tiên có `from_date` ≥ `moveInDate` cũ.

**`POST /households/{id}/move-out`**: ghi `MOVE_OUT` cho từng nhân khẩu `ACTIVE` (`status =
MOVED_OUT`), đặt `move_out_date`, căn → `VACANT`.

**`PUT /residents/{id}`**: nhân khẩu `ACTIVE`. Không đổi sang/từ `HEAD` (dùng `HEAD_CHANGE`). Không sửa
`residenceType`, hộ, `status`. Đổi `dateOfBirth` của người có dòng `BIRTH` thì sửa luôn dòng đó
(mục "Sửa ngày nhập nhầm"); `dateOfBirth` ≤ `change_date` **sớm nhất** của các dòng khác của người
đó, và (có dòng `BIRTH`) ≥ `moveInDate` của hộ nơi sinh.

**`POST /residents/{id}/changes`** (`{id}` là người của sự kiện; `HEAD_CHANGE`: chủ hộ **mới**):

| `type` | Body | Ghi chú |
|---|---|---|
| `DEATH`, `MOVE_OUT` | `{type, changeDate, note, newHead?}` | `status` → `DECEASED` / `MOVED_OUT` |
| `TRANSFER` | `{type, changeDate, note, toHouseholdId, relationToHead, newHead?}` | Hộ đích đang ở, khác hộ hiện tại; `relationToHead` khác `HEAD`; `residenceType` giữ nguyên |
| `HEAD_CHANGE` | `{type, changeDate, note, relations}` | Người `{id}` là nhân khẩu `ACTIVE` của hộ, không phải chủ hộ hiện tại |

- `newHead` bắt buộc khi người rời hộ là chủ hộ và hộ còn người khác; gửi khi không phải chủ hộ
  hoặc là người cuối → `400`.
- Chủ hộ là người cuối rời hộ: hộ kết thúc (`move_out_date = changeDate`), căn → `VACANT`.

Ví dụ: hộ có A (chủ hộ), W (vợ), C (con); A mất.

```json
POST /residents/{A}/changes
{ "type": "DEATH", "changeDate": "2026-12-10", "note": null,
  "newHead": { "residentId": W, "relations": [ { "residentId": C, "relationToHead": "CHILD" } ] } }
```

Kết quả: A `DECEASED`, W `HEAD`, C `CHILD`; log `DEATH` (A, giữ `note` của request) và `HEAD_CHANGE`
(W, `previous_head_id` = A, `note = null`).

#### Mã lỗi

| HTTP | `code` | `message` | Khi nào |
|---|---|---|---|
| 404 | `NOT_FOUND` | `Không tìm thấy hộ` / `Không tìm thấy nhân khẩu` / `Không tìm thấy căn hộ` | id trên path, `apartmentId`, `toHouseholdId`, `residentId` không tồn tại |
| 409 | `CONFLICT` | `Căn hộ đang có hộ ở` | `POST /households` vào căn đang có hộ ở |
| 409 | `CONFLICT` | `CCCD đã tồn tại` | CCCD trùng nhân khẩu khác |
| 409 | `CONFLICT` | `Thời gian tạm trú trùng với lần đăng ký khác` | `POST /households` hoặc `POST /households/{id}/residents` với nhân khẩu `TEMPORARY` (kể cả người `MOVED_OUT` được kích hoạt lại) có khoảng tạm trú chồng với lần đăng ký khác của người đó (xem [Contract: tạm trú, tạm vắng, xuất dữ liệu](#contract-tạm-trú-tạm-vắng-xuất-dữ-liệu)) |
| 409 | `CONFLICT` | `Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại` | vi phạm `UNIQUE` (một hộ đang ở mỗi căn, một chủ hộ mỗi hộ) do request đồng thời, hoặc nhân khẩu bị request khác thay đổi (rời hộ, chuyển hộ) giữa chừng |
| 422 | `HOUSEHOLD_ENDED` | `Hộ đã chuyển đi, không thể thay đổi` | ghi trên hộ đã kết thúc (kể cả `TRANSFER` vào hộ đó) |
| 422 | `RESIDENT_INACTIVE` | `Nhân khẩu không còn ở BlueMoon, không thể thay đổi` | ghi trên nhân khẩu không `ACTIVE` (trừ kích hoạt lại người `MOVED_OUT`) |
| 422 | `NEW_HEAD_REQUIRED` | `Hộ còn nhân khẩu, hãy chọn chủ hộ mới` | chủ hộ rời hộ còn người mà không có `newHead` |
| 422 | `INVALID_RELATIONS` | `Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ` | `relations` thiếu/thừa/trùng/có `HEAD`, id không phải nhân khẩu `ACTIVE` của hộ |
| 422 | `INVALID_RELATIONS` | `Đổi chủ hộ phải dùng thao tác đổi chủ hộ` | thêm người, `TRANSFER`, hoặc `PUT /residents/{id}` với `relationToHead` sang/từ `HEAD` |
| 422 | `INVALID_DATE_RANGE` | `Ngày không hợp lệ so với các biến đổi trước đó` | vi phạm "Thứ tự ngày" (kể cả `moveInDate` trước `move_out_date` lớn nhất của các hộ đã kết thúc cùng căn) |
| 422 | `INVALID_DATE_RANGE` | `Thời hạn tạm trú không hợp lệ` | `temporaryResidence` sai thứ tự ngày |
| 422 | `BUSINESS_RULE_VIOLATION` | `Nhân khẩu đang ở hộ này` | `TRANSFER` vào chính hộ hiện tại |
| 422 | `BUSINESS_RULE_VIOLATION` | `Nhân khẩu đã là chủ hộ` | `HEAD_CHANGE` vào chủ hộ hiện tại |
| 422 | `BUSINESS_RULE_VIOLATION` | `Nhân khẩu đã mất` | `residentId` của người `DECEASED` (cả hai endpoint tạo) |
| 422 | `BUSINESS_RULE_VIOLATION` | `Nhân khẩu đang ở BlueMoon, hãy dùng chuyển hộ` | `residentId` của người `ACTIVE` ở `POST /households/{id}/residents` |
| 422 | `BUSINESS_RULE_VIOLATION` | `Hộ lập bằng chuyển hộ, không sửa được ngày chuyển đến` | `PUT /households/{id}` đổi `moveInDate` của hộ lập bằng `TRANSFER` |

#### Thông điệp validation

| Trường | Annotation | `message` |
|---|---|---|
| `fullName` | `@NotBlank` / `@Size(max = 100)` | `Không được để trống` / `Họ tên tối đa 100 ký tự` |
| `dateOfBirth` | `@NotNull` / `@PastOrPresent` | `Không được để trống` / `Ngày sinh không được ở tương lai` |
| `gender` | `@NotNull` | `Vui lòng chọn giới tính` |
| `idNumber` | `@Pattern(regexp = "^\\d{12}$")` | `CCCD phải gồm đúng 12 chữ số` |
| `relationToHead` | `@NotNull` | `Vui lòng chọn quan hệ với chủ hộ` |
| `residenceType` | `@NotNull` | `Vui lòng chọn loại cư trú` |
| `type`, `changeType` | `@NotNull` | `Vui lòng chọn loại biến đổi` |
| `apartmentId`, `toHouseholdId`, `residentId` (trong `newHead`/`relations`) | `@NotNull` | `Không được để trống` |
| `moveInDate`, `moveOutDate` | `@NotNull` / `@PastOrPresent` | `Không được để trống` / `Ngày không được ở tương lai` |
| `changeDate` | `@PastOrPresent`; bắt buộc theo trường hợp (kiểm ở service) | `Ngày không được ở tương lai` / `Không được để trống` |
| `note`, `temporaryResidence.reason` | `@Size(max = 255)` | `Tối đa 255 ký tự` |
| `temporaryResidence.toDate` | `@NotNull` | `Không được để trống` |
| `relations` | `@NotNull` | `Không được để trống` |
| Trường không thuộc trường hợp | kiểm ở service | `Trường này không dùng cho trường hợp này` |
| `type` là `BIRTH`/`MOVE_IN` ở `/residents/{id}/changes`; `changeType` không phải `BIRTH`/`MOVE_IN` | kiểm ở service | `Loại biến đổi không hợp lệ` |

Trường bắt buộc theo trường hợp mà thiếu (kiểm ở service) dùng đúng thông điệp của trường đó trong bảng
trên (vd `gender` → `Vui lòng chọn giới tính`).

#### Đồng thời

- Mọi hàm ghi của `HouseholdService`, `ResidentService`, `ResidenceChangeService` chạy với mức cô lập
  `READ_COMMITTED` (tránh snapshot cũ của `REPEATABLE READ` mặc định trên MySQL khi chờ khóa).
- Thứ tự khóa luôn là dòng hộ (`SELECT … FOR UPDATE`) trước, dòng nhân khẩu sau; khi thao tác đụng hai hộ
  thì khóa theo `id` hộ tăng dần để tránh deadlock.
- Xung đột đồng thời (vi phạm `UNIQUE` lúc ghi/`flush` hoặc nhân khẩu bị request khác chuyển/rời hộ giữa
  chừng) trả `409 CONFLICT` với thông điệp chuẩn `Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại`.

### Contract: tạm trú, tạm vắng, xuất dữ liệu

Chốt 2026-12-14 (PR 3).

#### Quyết định

| Điểm | Quyết định |
|---|---|
| Chuẩn hóa chuỗi | Như phần căn hộ và hộ/nhân khẩu: mọi `String` trong request trim, rỗng hoặc toàn khoảng trắng → `null`. Trường ngoài contract → `400 VALIDATION_ERROR` |
| Ai được đăng ký tạm trú | Nhân khẩu `ACTIVE` **và** `residenceType = TEMPORARY` (gia hạn hoặc đăng ký lần mới). Không chỉ kiểm `TEMPORARY` vì người `MOVED_OUT`/`DECEASED` vẫn giữ `residenceType` cũ |
| Ai được đăng ký tạm vắng | Mọi nhân khẩu `ACTIVE` (thường trú hoặc tạm trú). Khoảng tạm vắng độc lập với khoảng tạm trú (được phép chồng giữa hai loại). Người đang tạm vắng rồi `MOVED_OUT`/`DECEASED` không bị chặn và không tự cắt khoảng; lịch sử giữ nguyên |
| Người chuyển căn (`TRANSFER`) | Vẫn `ACTIVE`, đăng ký tạm trú/tạm vắng bình thường; bản ghi gắn với nhân khẩu, không gắn với hộ |
| Thứ tự ngày khi đăng ký | `fromDate ≤ toDate`, và `fromDate ≥` ngày vào BlueMoon lần gần nhất của người đó (`max(change_date)` trong các dòng `residence_change` của người đó có `type` là `BIRTH` hoặc `MOVE_IN`; bỏ qua `TRANSFER`, `HEAD_CHANGE`). Ngày tương lai được phép (đăng ký trước kỳ gia hạn / tạm vắng). Luật `fromDate ≥` ngày vào gần nhất chỉ kiểm **lúc đăng ký**: sửa `moveInDate` hộ (`PUT /households/{id}`) chỉ kiểm lại các dòng `temp_residence` có `from_date ≥ moveInDate` cũ của chủ hộ sáng lập (luật PR 2), còn sửa `moveInDate` hộ hay sửa `dateOfBirth` (`PUT /residents/{id}`) sau đó không kiểm lại các khoảng `temp_absence` đã có (để sau v1) |
| Chồng khoảng | Hai khoảng cùng loại (tạm trú với tạm trú, tạm vắng với tạm vắng) của cùng một người không được chồng nhau, **kể cả ngày biên** (`other.from_date ≤ toDate` và `other.to_date ≥ fromDate`) → `409 CONFLICT`. Kiểm chồng khoảng tạm trú đặt ở `ResidenceEventWriter.addTemporaryResidence`, nên áp cả cho các đường ghi PR 2 (thêm người hoặc kích hoạt lại người `MOVED_OUT` với `residenceType = TEMPORARY`) |
| Thứ tự kiểm tra khi `POST` | `404 NOT_FOUND` → khóa hộ và nhân khẩu → `409 CONFLICT` (đổi hộ giữa chừng) → `422 RESIDENT_INACTIVE` → (`422 BUSINESS_RULE_VIOLATION` với tạm trú nếu `PERMANENT`) → `422 INVALID_DATE_RANGE` → `409 CONFLICT` (chồng khoảng) → ghi |
| `current=true` và "Tạm trú đến" / "Tạm vắng đến" | Tính theo ngày hôm nay từ bean `Clock` (`LocalDate.now(clock)`), **chỉ tính với nhân khẩu `ACTIVE`**. Nếu có nhiều khoảng chứa hôm nay (vd dữ liệu cũ/seed), cột xuất lấy `toDate` lớn nhất |
| Định dạng xuất (`format`) | Bỏ trống hoặc toàn khoảng trắng = `xlsx`; nhận `xlsx` không phân biệt hoa thường; giá trị khác → `400 VALIDATION_ERROR` (field `format`: `Chỉ hỗ trợ định dạng xlsx`). Lỗi xảy ra trước khi ghi file trả body lỗi JSON chuẩn (`Content-Type: application/json`), kể cả khi client gửi `Accept: */*` |
| File xuất `.xlsx` | Dựng trong bộ nhớ bằng `ExcelExportUtil` (`XSSFWorkbook`): dòng 0 tiêu đề báo cáo, dòng 1 `"Xuất báo cáo lúc: dd/MM/yyyy HH:mm:ss"` (theo bean `Clock`), dòng 2 header, dữ liệu từ dòng 3, tự căn độ rộng cột. `Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`, `Content-Disposition: attachment; filename="<base>_yyyyMMdd_HHmmss.xlsx"`. Enum hiển thị nhãn tiếng Việt (`ResidenceLabels`), ngày định dạng `dd/MM/yyyy`, ô diện tích định dạng 2 số lẻ (`#,##0.00`). File xuất nhân khẩu chứa CCCD đầy đủ để nộp cơ quan chức năng; không log nội dung file hay CCCD |
| Role | Đọc (`GET /temp-residences`, `GET /temp-absences`): mọi role đã đăng nhập; ghi (`POST`) và xuất file (`GET /apartments/export`, `GET /residents/export`): ADMIN, STAFF |

#### DTO

`TempResidenceResponse` (`GET`/`POST /temp-residences`):

```json
{
  "id": 5,
  "residentId": 42,
  "residentFullName": "Trần Văn A",
  "householdId": 10,
  "apartmentCode": "1203",
  "fromDate": "2027-07-01",
  "toDate": "2027-12-31",
  "reason": "Gia hạn thuê nhà"
}
```

`TempAbsenceResponse` (`GET`/`POST /temp-absences`) — như `TempResidenceResponse`, thêm `destination`:

```json
{
  "id": 8,
  "residentId": 42,
  "residentFullName": "Trần Văn A",
  "householdId": 10,
  "apartmentCode": "1203",
  "fromDate": "2027-02-01",
  "toDate": "2027-02-15",
  "destination": "Hải Phòng",
  "reason": "Công tác"
}
```

`householdId` và `apartmentCode` là hộ/căn hiện tại của nhân khẩu (với người đã `MOVED_OUT`/`DECEASED` là hộ cuối cùng).

#### Endpoint

| Endpoint | Body | Thành công |
|---|---|---|
| `GET /temp-residences` | — | `200` `PageResponse<TempResidenceResponse>` |
| `POST /temp-residences` | `{residentId, fromDate, toDate, reason}` | `201` `TempResidenceResponse` |
| `GET /temp-absences` | — | `200` `PageResponse<TempAbsenceResponse>` |
| `POST /temp-absences` | `{residentId, fromDate, toDate, destination, reason}` | `201` `TempAbsenceResponse` |
| `GET /apartments/export` | — | `200` file `.xlsx` (`apartments_yyyyMMdd_HHmmss.xlsx`) |
| `GET /residents/export` | — | `200` file `.xlsx` (`residents_yyyyMMdd_HHmmss.xlsx`) |

**`GET /temp-residences`** và **`GET /temp-absences`**: query `residentId`, `householdId` (hộ **hiện tại** của nhân khẩu), `current` (`true` = khoảng chứa ngày hôm nay **và** nhân khẩu đang `ACTIVE`; bỏ trống hoặc `false` = tất cả), `page`, `size`, `sort` (chỉ nhận `fromDate`, `toDate`, không nhận `ignorecase`; mặc định `fromDate,desc`; luôn nối `id,desc`; trường khác hoặc có `ignorecase` → `400 VALIDATION_ERROR`).

**`GET /apartments/export`**: query giống `GET /apartments` (`keyword`, `floor`, `status`, `type`) + `format`. Không phân trang, sắp theo mã căn (`code`) tăng dần. Sheet `Căn hộ`, tiêu đề `DANH SÁCH CĂN HỘ`, 8 cột đúng thứ tự:

| Mã căn | Tầng | Loại | Diện tích (m²) | Trạng thái | Chủ sở hữu đại diện | Chủ hộ | Số nhân khẩu |
|---|---|---|---|---|---|---|---|

- Ô `Diện tích (m²)` định dạng 2 số lẻ (`#,##0.00`).
- `Chủ hộ` là chủ hộ `ACTIVE` của hộ đang ở; `Số nhân khẩu` là số nhân khẩu `ACTIVE` của hộ đang ở (căn trống: `Chủ hộ` trống `""`, `Số nhân khẩu` = `0`).

**`GET /residents/export`**: query giống `GET /residents` (`keyword`, `householdId`, `apartmentId`, `status`, `residenceType`) + `format`. Không phân trang, sắp theo: mã căn tăng dần → hộ vào sau đứng trước (`moveInDate` giảm dần, rồi `household.id` giảm dần) → chủ hộ (`HEAD`) trước → họ tên (thứ tự tiếng Việt, `Collator` locale `vi`) → `id` tăng dần. Sheet `Nhân khẩu`, tiêu đề `DANH SÁCH NHÂN KHẨU`, 11 cột đúng thứ tự:

| Họ tên | Ngày sinh | Giới tính | CCCD | Mã căn | Chủ hộ | Quan hệ với chủ hộ | Thường trú/Tạm trú | Tạm trú đến | Tạm vắng đến | Trạng thái |
|---|---|---|---|---|---|---|---|---|---|---|

- `Chủ hộ` là chủ hộ đang `ACTIVE` của hộ người đó khi hộ đang ở (hộ đã kết thúc → trống `""`).
- `Tạm trú đến` / `Tạm vắng đến`: `toDate` (`dd/MM/yyyy`) của khoảng chứa hôm nay, chỉ tính với nhân khẩu `ACTIVE` (nhiều khoảng chứa hôm nay → lấy `toDate` lớn nhất); trống `""` nếu không có hoặc nhân khẩu không `ACTIVE`.
- Nhãn tiếng Việt của các enum (`ResidenceLabels`): `VACANT` Trống, `OCCUPIED` Đang ở; `STANDARD` Tiêu chuẩn, `PENTHOUSE` Penthouse; `MALE` Nam, `FEMALE` Nữ; `PERMANENT` Thường trú, `TEMPORARY` Tạm trú; `ACTIVE` Đang ở, `MOVED_OUT` Đã chuyển đi, `DECEASED` Đã mất; `HEAD` Chủ hộ, `SPOUSE` Vợ/Chồng, `CHILD` Con, `PARENT` Cha/Mẹ, `SIBLING` Anh/chị/em, `GRANDPARENT` Ông/Bà, `GRANDCHILD` Cháu, `CHILD_IN_LAW` Con dâu/rể, `OTHER` Khác.

#### Mã lỗi

| HTTP | `code` | `message` | Khi nào |
|---|---|---|---|
| 404 | `NOT_FOUND` | `Không tìm thấy nhân khẩu` | `residentId` không tồn tại |
| 409 | `CONFLICT` | `Thời gian tạm trú trùng với lần đăng ký khác` | khoảng tạm trú chồng (kể cả từ đường ghi PR 2) |
| 409 | `CONFLICT` | `Thời gian tạm vắng trùng với lần đăng ký khác` | khoảng tạm vắng chồng |
| 409 | `CONFLICT` | `Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại` | người bị chuyển hộ giữa lúc đọc `household_id` và lúc khóa |
| 422 | `RESIDENT_INACTIVE` | `Nhân khẩu không còn ở BlueMoon, không thể thay đổi` | người không `ACTIVE` |
| 422 | `BUSINESS_RULE_VIOLATION` | `Nhân khẩu thường trú không đăng ký tạm trú` | tạm trú cho người `PERMANENT` |
| 422 | `INVALID_DATE_RANGE` | `Thời hạn tạm trú không hợp lệ` | tạm trú: `toDate < fromDate` hoặc `fromDate` < ngày vào BlueMoon gần nhất |
| 422 | `INVALID_DATE_RANGE` | `Thời hạn tạm vắng không hợp lệ` | tạm vắng: `toDate < fromDate` hoặc `fromDate` < ngày vào BlueMoon gần nhất |
| 400 | `VALIDATION_ERROR` | field `format`: `Chỉ hỗ trợ định dạng xlsx` | export với `format` khác `xlsx` (bỏ trống = `xlsx`) |

#### Thông điệp validation

| Trường | Annotation / Kiểm tra | `message` |
|---|---|---|
| `residentId`, `fromDate`, `toDate` | `@NotNull` | `Không được để trống` |
| `reason`, `destination` | `@Size(max = 255)` | `Tối đa 255 ký tự` |
| `format` (query export) | kiểm ở controller (`ExportResponses.requireXlsx`) | `Chỉ hỗ trợ định dạng xlsx` |

#### Đồng thời

Theo luật khóa ở mục [Đồng thời](#đồng-thời) của PR 2: mọi `POST /temp-residences` và `POST /temp-absences`
trong `TempRegistrationService` chạy với mức cô lập `READ_COMMITTED`. Trước khi khóa hộ không nạp
entity `Resident` (chỉ đọc scalar `household_id`); khóa dòng hộ hiện tại (`SELECT … FOR UPDATE`) trước,
rồi khóa dòng nhân khẩu (`SELECT … FOR UPDATE`), kiểm nhân khẩu vẫn thuộc hộ vừa khóa (đổi hộ giữa chừng
→ `409 CONFLICT`), sau đó mới kiểm chồng khoảng và ghi. Hai request đồng thời cho cùng một người vì vậy
chạy tuần tự, không lọt hai khoảng chồng nhau. Kiểm chồng khoảng tạm trú đặt ở
`ResidenceEventWriter.addTemporaryResidence` (mọi đường ghi `temp_residence` đều đi qua), còn kiểm chồng
khoảng tạm vắng nằm trong `TempRegistrationService` (đường ghi duy nhất hiện nay); bất kỳ đường ghi
`temp_absence` mới nào sau này phải đi qua cùng quy trình khóa và kiểm chồng khoảng này.

## Việc cần chốt

- Mẫu xuất thông tin cho cơ quan chức năng: **đã chốt** (2026-12-14, PR 3) — danh sách `.xlsx` theo dữ
  liệu nghiệp vụ, cùng bộ lọc với màn danh sách (xem
  [Contract: tạm trú, tạm vắng, xuất dữ liệu](#contract-tạm-trú-tạm-vắng-xuất-dữ-liệu)).
- **Tách hộ** (một phần nhân khẩu tách ra lập hộ mới): ngoài v1. Nếu cần, làm bằng cách tạo hộ
  mới rồi `TRANSFER` từng người.
- Để sau v1 (PR 3): sửa/xóa một lần đăng ký tạm trú/tạm vắng (`PUT`/`DELETE`) — xem
  [Contract: tạm trú, tạm vắng, xuất dữ liệu](#contract-tạm-trú-tạm-vắng-xuất-dữ-liệu).
- Để sau v1: log `RELATION_CHANGE` (lịch sử quan hệ khi đổi chủ hộ), log `RESIDENCE_TYPE_CHANGE`
  (chuyển từ tạm trú sang thường trú) —
  [ADR 0007](../decisions/0007-residence-state-and-history.md).
- Đưa `version` vào contract `PUT /apartment-owners/{id}` (`OwnerResponse` trả `version`, request
  bắt buộc gửi lại, lệch → `409`) để chặn ghi đè từ form cũ: tạm hoãn, chốt sau (2026-12-13). Phía
  FE (`frontend/src/services/residenceApi.js` — `apartmentOwnerBody` — và `ApartmentOwnerModal.js`,
  hiện nằm trên nhánh `feature/fe-residence-management`, chưa merge) sẽ phải gửi thêm `version` nếu
  chốt.

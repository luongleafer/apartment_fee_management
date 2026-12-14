# ERD

> Trạng thái: Nháp · ERD chi tiết từng phần nằm trong file module; file này gộp lại.

## Nguyên tắc dữ liệu

- Khóa chính `id BIGINT AUTO_INCREMENT`; quan hệ bằng khóa ngoại thật (không lưu danh sách ID
  hay mã căn hộ dạng chuỗi để liên kết).
- Tiền: `BIGINT` (đơn vị VND). Không dùng `DOUBLE`/`FLOAT`.
- Diện tích: `DECIMAL(8,2)`.
- **Snapshot khi sinh công nợ:** `fee_obligation` lưu `quantity` và `unit_price` tại thời
  điểm phát hành, để đổi diện tích hoặc đơn giá sau này không làm sai lịch sử.
- Không xóa dữ liệu tiền: thanh toán chỉ hủy (`status = CANCELLED` + lý do), không `DELETE`.
- Biến đổi nhân khẩu, tạm trú, tạm vắng lưu thành **lịch sử**, không ghi đè.
- **"Tối đa một X đang hiệu lực"** chặn bằng cột generated ảo
  (`GENERATED ALWAYS AS (CASE WHEN ... THEN ... END)`) + `UNIQUE`: cột chỉ có giá trị khi dòng
  đang hiệu lực, các dòng khác là `NULL` (`UNIQUE` cho phép nhiều `NULL`). Dùng cho chủ hộ,
  chủ sở hữu đại diện và hộ đang ở. Cột generated không được dùng `CURDATE()`, nên "đang hiệu
  lực" phải dựa vào `to_date IS NULL` / `move_out_date IS NULL` / `status`. "Ít nhất một" thì
  DB không chặn được, service chặn.
- Mỗi người là **một** dòng `resident`; chủ hộ là quan hệ `HEAD` của nhân khẩu, không phải cột
  trên `household` ([ADR 0006](decisions/0006-head-of-household-as-resident-relation.md)).
- Schema do Flyway quản lý (`ddl-auto=validate`).

## ERD tổng thể (v1 + v2)

```mermaid
erDiagram
    user_account {
        bigint id PK
        varchar username UK
        varchar password_hash
        varchar full_name
        varchar email UK
        varchar phone
        varchar role "ADMIN | ACCOUNTANT | STAFF"
        varchar status "ACTIVE | LOCKED"
        boolean must_change_password
        bigint created_by FK
        datetime created_at
        datetime last_login_at
    }

    apartment {
        bigint id PK
        varchar code UK "vd 1203"
        int floor
        decimal area_m2
        varchar type "STANDARD | PENTHOUSE"
        varchar status "VACANT | OCCUPIED - suy ra từ hộ đang ở, service cập nhật, không sửa tay"
    }

    apartment_owner {
        bigint id PK "MỚI (ADR 0008) - mỗi dòng là một giai đoạn sở hữu"
        bigint apartment_id FK "MỚI - căn được sở hữu"
        varchar full_name "MỚI - tên chủ sở hữu"
        varchar id_number "MỚI - CCCD, nullable"
        varchar phone "MỚI - nullable"
        bigint resident_id FK "MỚI - nullable, chỉ khi chủ sở hữu đang ở BlueMoon"
        boolean is_primary "MỚI - đại diện nhận thông báo phí"
        date from_date "MỚI - bắt đầu sở hữu"
        date to_date "MỚI - NULL = đang sở hữu; chỉ ghi khi đã kết thúc"
        bigint primary_owner_apartment_id UK "MỚI, generated - apartment_id nếu is_primary và to_date NULL; chặn 2 đại diện"
        bigint version "MỚI - NOT NULL, DEFAULT 0; khóa lạc quan (@Version) chặn lost update"
    }

    household {
        bigint id PK
        bigint apartment_id FK
        date move_in_date
        date move_out_date "NULL = hộ đang ở (thay cho status đã bỏ)"
        bigint active_apartment_id UK "MỚI, generated - apartment_id nếu move_out_date NULL; chặn 2 hộ đang ở cùng căn"
    }

    resident {
        bigint id PK
        bigint household_id FK "mỗi người thuộc đúng một hộ"
        varchar full_name
        date date_of_birth
        varchar gender
        varchar id_number UK "CCCD/mã định danh, đúng 12 chữ số, nullable (trẻ em có thể chưa có); UNIQUE trên mọi status"
        varchar relation_to_head "ĐỔI (ADR 0006) - HEAD | SPOUSE | CHILD | PARENT | SIBLING | GRANDPARENT | GRANDCHILD | CHILD_IN_LAW | OTHER"
        varchar residence_type "MỚI (ADR 0007) - PERMANENT | TEMPORARY"
        varchar status "ĐỔI (ADR 0007) - ACTIVE | MOVED_OUT | DECEASED; tạm vắng tính từ temp_absence"
        bigint head_of_household_id UK "MỚI, generated - household_id nếu HEAD và ACTIVE; chặn 2 chủ hộ"
    }

    residence_change {
        bigint id PK
        bigint resident_id FK "người của sự kiện; HEAD_CHANGE là chủ hộ mới"
        varchar type "ĐỔI (ADR 0007) - BIRTH | DEATH | MOVE_IN | MOVE_OUT | TRANSFER | HEAD_CHANGE"
        bigint household_id FK "MỚI - hộ nơi sự kiện xảy ra; TRANSFER là hộ đích"
        bigint from_household_id FK "MỚI - hộ cũ, chỉ cho TRANSFER"
        bigint previous_head_id FK "MỚI - chủ hộ cũ, chỉ cho HEAD_CHANGE"
        varchar relation_to_head "MỚI - quan hệ sau sự kiện; cho BIRTH, MOVE_IN, TRANSFER"
        date change_date "ngày xảy ra thật"
        varchar note
        bigint recorded_by FK
        datetime created_at "MỚI - lúc nhập vào hệ thống"
        date original_change_date "MỚI 2026-12-14 - ngày gốc, chỉ khi đã sửa ngày"
        datetime corrected_at "MỚI 2026-12-14 - lần sửa ngày gần nhất"
        bigint corrected_by FK "MỚI 2026-12-14 - người sửa ngày gần nhất"
    }

    temp_residence {
        bigint id PK
        bigint resident_id FK
        date from_date
        date to_date "mỗi lần đăng ký hoặc gia hạn tạm trú là một dòng"
        varchar reason
    }

    temp_absence {
        bigint id PK
        bigint resident_id FK
        date from_date
        date to_date "đang tạm vắng khi from_date <= hôm nay <= to_date"
        varchar destination
        varchar reason
    }

    vehicle {
        bigint id PK
        bigint household_id FK
        varchar plate_number UK
        varchar type "MOTORBIKE | CAR"
        boolean active
    }

    fee_type {
        bigint id PK
        varchar name
        varchar calc_method "PER_M2 | VOLUNTARY | PER_VEHICLE | IMPORTED - khoá khi đã gán vào bất kỳ đợt thu nào; VOLUNTARY = phí tự nguyện"
        bigint unit_price
        boolean active
    }

    collection_period {
        bigint id PK
        varchar name
        varchar type "MONTHLY | CAMPAIGN"
        date start_date
        date end_date
        date payment_due_date
        varchar status "DRAFT | OPEN | CLOSED"
    }

    period_fee {
        bigint period_id PK, FK
        bigint fee_type_id PK, FK
        bigint unit_price_override
    }

    fee_obligation {
        bigint id PK
        bigint period_id FK
        bigint apartment_id FK "MỚI (ADR 0009) - NOT NULL; mọi công nợ gắn với một căn, không chỉ định ai đóng"
        bigint household_id FK "ĐỔI (ADR 0009) - nullable; snapshot hộ đang ở lúc phát hành, NULL nếu căn trống"
        bigint fee_type_id FK
        decimal quantity
        bigint unit_price
        bigint amount_due
        bigint amount_paid
    }

    payment {
        bigint id PK
        bigint obligation_id FK "null nếu là đóng góp tự nguyện"
        bigint apartment_id FK "MỚI (ADR 0009) - NOT NULL; tiền nộp cho căn nào, kể cả đóng góp tự nguyện"
        bigint household_id FK "ĐỔI (ADR 0009) - nullable; snapshot hộ đang ở lúc nộp, NULL nếu căn trống"
        bigint period_id FK
        bigint fee_type_id FK
        bigint amount
        varchar payer_name "MỚI (ADR 0009) - nullable; người nộp thực tế, chỉ để in phiếu thu, không ràng buộc"
        varchar method "CASH | TRANSFER"
        varchar note "ghi chú khi thu, có thể null"
        datetime paid_at
        bigint collected_by FK
        varchar status "VALID | CANCELLED"
        varchar cancel_reason
    }

    utility_bill {
        bigint id PK
        bigint period_id FK "cùng fee_type_id tham chiếu period_fee"
        bigint fee_type_id FK "loại phí có calc_method = IMPORTED"
        bigint household_id FK "UNIQUE(period_id, fee_type_id, household_id)"
        bigint amount
    }

    apartment ||--o{ household : "có"
    apartment ||--|{ apartment_owner : "sở hữu bởi"
    resident |o--o{ apartment_owner : "là chủ sở hữu"
    household ||--|{ resident : "gồm"
    resident ||--o{ residence_change : "biến đổi"
    household ||--o{ residence_change : "xảy ra ở"
    resident ||--o{ temp_residence : "tạm trú"
    resident ||--o{ temp_absence : "tạm vắng"
    household ||--o{ vehicle : "đăng ký"

    collection_period ||--|{ period_fee : "gồm"
    fee_type ||--o{ period_fee : "dùng trong"
    collection_period ||--o{ fee_obligation : "sinh"
    apartment ||--o{ fee_obligation : "phải nộp"
    household |o--o{ fee_obligation : "snapshot hộ đang ở"
    fee_type ||--o{ fee_obligation : "loại"
    fee_obligation |o--o{ payment : "được trả bởi"
    apartment ||--o{ payment : "nộp"
    household |o--o{ payment : "snapshot hộ đang ở"
    user_account ||--o{ payment : "thu"
    household ||--o{ utility_bill : "hóa đơn"
    collection_period ||--o{ utility_bill : "kỳ"
    fee_type ||--o{ utility_bill : "loại"
```

`vehicle` và `utility_bill` thuộc v2.

Chú thích trong sơ đồ: **MỚI** là bảng hoặc cột mới, **ĐỔI** là cột đổi enum hoặc ý nghĩa,
**generated** là cột MySQL tự tính, không ghi tay. Từ điển dữ liệu chi tiết của
`fee_type`, `fee_obligation`, `payment` nằm ở [fee](modules/fee.md) và [billing](modules/billing.md).

Theo [ADR 0009](decisions/0009-billing-by-apartment.md), **không có `paid_by`**: hệ thống không quy định ai phải đóng (chủ sở hữu,
chủ hộ hay người nhà nộp đều được). Mọi công nợ gắn với **căn hộ**.
`household_id` trên công nợ và thanh toán chỉ là snapshot hộ đang ở, không phải bên nhận công nợ.

Trong v1:

| Loại phí | `calc_method` | Phát công nợ cho | Số lượng |
|---|---|---|---|
| Phí dịch vụ, phí quản lý | `PER_M2` | **mọi căn**, kể cả căn trống | `area_m2` |
| Đóng góp tự nguyện | `VOLUNTARY` | không phát công nợ | mỗi lần đóng là một `payment` không có `obligation_id` |

Thống kê đóng góp đếm theo căn (`apartment_id`), kèm thông tin hộ nếu có.

Các khoản thu v2 không cần thêm trường phạm vi trên `fee_type`: gửi xe đếm xe của hộ đang ở nên
căn trống tự bị bỏ qua; điện nước nhập từ `utility_bill` của hộ rồi chép sang `fee_obligation`.

## Thay đổi ngày 2026-12-11

| Bảng | Thay đổi | Lý do |
|---|---|---|
| `apartment_owner` | **Thêm bảng**: giai đoạn sở hữu, đồng sở hữu, một đại diện | Chủ sở hữu đóng phí kể cả căn trống; khác chủ hộ ([ADR 0008](decisions/0008-apartment-ownership.md)) |
| `apartment` | Giữ `status` `VACANT \| OCCUPIED`; **không** thêm `RENTED`, `UNHANDED`, `handover_date` | Chỉ mô hình hoá sở hữu và hộ gia đình (ADR 0008) |
| `household` | **Bỏ `head_resident_id`** | Chủ hộ là `resident.relation_to_head = HEAD` ([ADR 0006](decisions/0006-head-of-household-as-resident-relation.md)) |
| `household` | **Bỏ `status`**; thêm `active_apartment_id` (generated) | `move_out_date IS NULL` là hộ đang ở ([ADR 0007](decisions/0007-residence-state-and-history.md)) |
| `resident` | `relation_to_head` thành enum có `HEAD`, `NOT NULL`; thêm `head_of_household_id` (generated) | Chủ hộ thuộc chính hộ của mình, tối đa một chủ hộ (ADR 0006) |
| `resident` | Tách `status` cũ thành `residence_type` + `status`; bỏ `TEMPORARILY_ABSENT` | Không mất loại cư trú khi rời đi; tạm vắng tính từ `temp_absence` (ADR 0007) |
| `residence_change` | Thêm `TRANSFER`, `HEAD_CHANGE`; thêm `household_id`, `from_household_id`, `previous_head_id`, `relation_to_head`, `created_at` | Lịch sử chuyển hộ và đổi chủ hộ (ADR 0007) |
| `residence_change` (2026-12-14) | Thêm `original_change_date`, `corrected_at`, `corrected_by` | Sửa ngày nhập nhầm của dòng lập hộ / dòng `BIRTH` vẫn để lại dấu vết ([residence.md](modules/residence.md), quy tắc 8) |
| `fee_type` | Khoá `calc_method` khi đã dùng trong đợt đã phát hành | Tránh đổi cách tính của loại phí đã sinh công nợ (ADR 0009) |
| `fee_obligation`, `payment` | Thêm `apartment_id` NOT NULL; `household_id` thành snapshot nullable; `payment` thêm `payer_name` | Mọi công nợ gắn với căn, không chỉ định ai đóng (không có `paid_by`); căn trống vẫn có công nợ (ADR 0009) |

## Từ điển dữ liệu

Mỗi module ghi bảng của mình (cột, kiểu, ràng buộc, ý nghĩa) trong file module tương ứng:

| Bảng | Module |
|---|---|
| `user_account` | [identity](modules/identity.md) |
| `apartment`, `apartment_owner`, `household`, `resident`, `residence_change`, `temp_residence`, `temp_absence`, `vehicle` | [residence](modules/residence.md) |
| `fee_type`, `collection_period`, `period_fee` | [fee](modules/fee.md) |
| `fee_obligation`, `payment`, `utility_bill` | [billing](modules/billing.md) |
 
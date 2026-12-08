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
        varchar status "VACANT | OCCUPIED"
    }

    household {
        bigint id PK
        bigint apartment_id FK
        bigint head_resident_id FK
        date move_in_date
        date move_out_date
        varchar status "ACTIVE | MOVED_OUT"
    }

    resident {
        bigint id PK
        bigint household_id FK
        varchar full_name
        date date_of_birth
        varchar gender
        varchar id_number "CCCD"
        varchar relation_to_head
        varchar status "PERMANENT | TEMPORARY_RESIDENT | TEMPORARILY_ABSENT | MOVED_OUT | DECEASED"
    }

    residence_change {
        bigint id PK
        bigint resident_id FK
        varchar type "MOVE_IN | MOVE_OUT | BIRTH | DEATH"
        date change_date
        varchar note
        bigint recorded_by FK
    }

    temp_residence {
        bigint id PK
        bigint resident_id FK
        date from_date
        date to_date
        varchar reason
    }

    temp_absence {
        bigint id PK
        bigint resident_id FK
        date from_date
        date to_date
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
        varchar category "MANDATORY | VOLUNTARY"
        varchar calc_method "PER_M2 | FIXED | VOLUNTARY | PER_VEHICLE | IMPORTED"
        bigint unit_price
        boolean active
    }

    collection_period {
        bigint id PK
        varchar name
        varchar type "MONTHLY | CAMPAIGN"
        date start_date
        date end_date
        date due_date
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
        bigint household_id FK
        bigint fee_type_id FK
        decimal quantity
        bigint unit_price
        bigint amount_due
        bigint amount_paid
        varchar status "UNPAID | PARTIAL | PAID"
    }

    payment {
        bigint id PK
        bigint obligation_id FK "null nếu là đóng góp tự nguyện"
        bigint household_id FK
        bigint period_id FK
        bigint fee_type_id FK
        bigint amount
        varchar method "CASH | TRANSFER"
        varchar note "ghi chú khi thu, có thể null"
        datetime paid_at
        bigint collected_by FK
        varchar status "VALID | CANCELLED"
        varchar cancel_reason
    }

    utility_bill {
        bigint id PK
        bigint period_id FK
        bigint household_id FK
        varchar provider "ELECTRICITY | WATER | INTERNET"
        bigint amount
    }

    apartment ||--o{ household : "có"
    household ||--|{ resident : "gồm"
    household |o--|| resident : "chủ hộ"
    resident ||--o{ residence_change : "biến đổi"
    resident ||--o{ temp_residence : "tạm trú"
    resident ||--o{ temp_absence : "tạm vắng"
    household ||--o{ vehicle : "đăng ký"

    collection_period ||--|{ period_fee : "gồm"
    fee_type ||--o{ period_fee : "dùng trong"
    collection_period ||--o{ fee_obligation : "sinh"
    household ||--o{ fee_obligation : "phải nộp"
    fee_type ||--o{ fee_obligation : "loại"
    fee_obligation |o--o{ payment : "được trả bởi"
    household ||--o{ payment : "nộp"
    user_account ||--o{ payment : "thu"
    household ||--o{ utility_bill : "hóa đơn"
    collection_period ||--o{ utility_bill : "kỳ"
```

`vehicle` và `utility_bill` thuộc v2.

## Từ điển dữ liệu

Mỗi module ghi bảng của mình (cột, kiểu, ràng buộc, ý nghĩa) trong file module tương ứng:

| Bảng | Module |
|---|---|
| `user_account` | [identity](modules/identity.md) |
| `apartment`, `household`, `resident`, `residence_change`, `temp_residence`, `temp_absence`, `vehicle` | [residence](modules/residence.md) |
| `fee_type`, `collection_period`, `period_fee` | [fee](modules/fee.md) |
| `fee_obligation`, `payment`, `utility_bill` | [billing](modules/billing.md) |

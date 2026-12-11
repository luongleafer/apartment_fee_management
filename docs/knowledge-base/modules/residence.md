# Module residence

> Trạng thái: Nháp · Phụ trách: Sơn · Package: `com.bluemoon.residence`

## Trách nhiệm

- Căn hộ (chỉ căn hộ để ở và penthouse — không quản lý kiot,
  [ADR 0004](../decisions/0004-households-only-exclude-kiosks.md)).
- Hộ gia đình: căn hộ đang ở, chủ hộ, ngày chuyển đến/đi.
- Nhân khẩu và biến đổi nhân khẩu (chuyển đến, chuyển đi, sinh, mất).
- Tạm trú, tạm vắng.
- Xuất thông tin dân cư cho cơ quan chức năng.
- (v2) Phương tiện của hộ.
- Cung cấp dữ liệu hộ cho `billing` qua `HouseholdQueryService`
  ([02-architecture.md](../02-architecture.md#điểm-nối-giữa-residence-và-billing)) — đã có interface
  `HouseholdQueryService` và `BillingHouseholdDTO` ở `residence/api/`, chưa có implementation.

## Dữ liệu

Bảng: `apartment`, `household`, `resident`, `residence_change`, `temp_residence`,
`temp_absence`, `vehicle` (v2). Sơ đồ: [03-erd.md](../03-erd.md).

### `residence_change`

Lịch sử **biến đổi nhân khẩu** (UC07): mỗi sự kiện chuyển đến, chuyển đi, sinh, mất là một bản
ghi. `resident` chỉ giữ trạng thái **hiện tại**; bảng này giữ **chuyện gì đã xảy ra, khi nào, ai
ghi nhận**, để xuất cho cơ quan chức năng.

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `resident_id` | BIGINT | FK → `resident.id`, NOT NULL | Nhân khẩu có biến đổi |
| `type` | VARCHAR(20) | NOT NULL | `MOVE_IN` \| `MOVE_OUT` \| `BIRTH` \| `DEATH` |
| `change_date` | DATE | NOT NULL | Ngày xảy ra biến đổi (không phải ngày nhập liệu) |
| `note` | VARCHAR(255) | NULL | Vd chuyển đến từ đâu, chuyển đi đâu |
| `recorded_by` | BIGINT | FK → `user_account.id`, NOT NULL | Lấy từ tài khoản đang đăng nhập |

Ghi một biến đổi cập nhật luôn `resident.status` trong **cùng transaction**:

| `type` | `resident.status` sau khi ghi |
|---|---|
| `MOVE_IN`, `BIRTH` | `PERMANENT` (nhân khẩu mới được tạo cùng lúc) |
| `MOVE_OUT` | `MOVED_OUT` |
| `DEATH` | `DECEASED` |

### `temp_residence` · `temp_absence`

Mỗi bản ghi là **một lần** đăng ký tạm trú / tạm vắng của một nhân khẩu, không phải một loại
nhân khẩu. Một người có thể tạm trú, tạm vắng nhiều lần, nên quan hệ với `resident` là 1–N:
bảng có `id` riêng, `resident_id` chỉ là khóa ngoại (không dùng `resident_id` làm khóa chính,
vì như vậy mỗi người chỉ có một bản ghi và phải ghi đè lịch sử).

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

> TODO (Sơn): bổ sung từ điển dữ liệu các bảng còn lại theo mẫu ở [identity.md](identity.md#dữ-liệu).

## Quy tắc nghiệp vụ

1. Một căn hộ có tối đa **một** hộ `ACTIVE` tại một thời điểm.
2. `apartment.status` suy ra từ hộ: có hộ `ACTIVE` → `OCCUPIED`, không có → `VACANT`.
   Không cho sửa tay.
3. Mỗi hộ có đúng một chủ hộ, và chủ hộ phải là nhân khẩu của hộ đó.
4. Biến đổi nhân khẩu, tạm trú, tạm vắng chỉ **thêm bản ghi lịch sử**, không ghi đè.
5. Hộ chuyển đi: đặt `move_out_date`, `status = MOVED_OUT`; từ đợt thu sau không sinh công nợ
   (chờ chốt — [00-overview.md](../00-overview.md#các-điểm-cần-chốt), mục 4).
6. Không xóa căn hộ hoặc hộ đã có lịch sử (công nợ, nhân khẩu).

## API (nháp)

Quy ước chung: [04-api-conventions.md](../04-api-conventions.md). Path tính từ `/api`.
Role: ghi = ADMIN, STAFF; đọc = tất cả. Riêng `GET /apartments/export` và `GET /residents/export`
(xuất cho cơ quan chức năng): ADMIN, STAFF.

| Method | Path                                  | Trạng thái | Thay cho API cũ                                                                           |
| ------ | ------------------------------------- | ---------- | ----------------------------------------------------------------------------------------- |
| GET    | `/apartments`                         | 🟡 planned | `GET /api/apartments/list`, `GET /api/apartments/filter`, `GET /api/admin/apartment-list` |
| GET    | `/apartments/{id}`                    | 🟡 planned | `GET /api/admin/apartment-list/edit-apartment/{id}`                                       |
| POST   | `/apartments`                         | 🟡 planned | `POST /api/admin/apartment-list/add-apartment`                                            |
| PUT    | `/apartments/{id}`                    | 🟡 planned | `POST /api/admin/apartment-list/edit-apartment`                                           |
| DELETE | `/apartments/{id}`                    | 🟡 planned | `DELETE /api/admin/apartment-list/delete/{id}`                                            |
| GET    | `/apartments/floors`                  | 🟡 planned | `GET /api/apartments/floors`                                                              |
| GET    | `/apartments/export`                  | 🟡 planned | `GET /api/export/apartments` (chưa từng có ở backend)                                     |
| —      | —                                     | —          | `POST /api/apartments/batch-update-status` — **bỏ** (trạng thái tự suy ra)                |
| GET    | `/households`                         | 🟡 planned | `GET /api/admin/apartment-list/residents/{apartmentId}`                                   |
| GET    | `/households/{id}`                    | 🟡 planned | —                                                                                         |
| POST   | `/households`                         | 🟡 planned | —                                                                                         |
| PUT    | `/households/{id}`                    | 🟡 planned | —                                                                                         |
| POST   | `/households/{id}/move-out`           | 🟡 planned | —                                                                                         |
| GET    | `/residents`                          | 🟡 planned | `GET /api/residents/filter`, `GET /api/residents/admin/filter`                            |
| GET    | `/residents/{id}`                     | 🟡 planned | —                                                                                         |
| POST   | `/households/{id}/residents`          | 🟡 planned | —                                                                                         |
| PUT    | `/residents/{id}`                     | 🟡 planned | —                                                                                         |
| GET    | `/residents/{id}/changes`             | 🟡 planned | —                                                                                         |
| POST   | `/residents/{id}/changes`             | 🟡 planned | —                                                                                         |
| GET    | `/temp-residences` · `/temp-absences` | 🟡 planned | —                                                                                         |
| POST   | `/temp-residences` · `/temp-absences` | 🟡 planned | —                                                                                         |
| GET    | `/residents/export`                   | 🟡 planned | `GET /api/export/users` (chưa từng có ở backend)                                          |
| GET    | `/households/{id}/vehicles` (v2)      | 🟡 planned | —                                                                                         |
| POST   | `/households/{id}/vehicles` (v2)      | 🟡 planned | —                                                                                         |
| PUT    | `/vehicles/{id}` (v2)                 | 🟡 planned | —                                                                                         |

> TODO (Sơn): thêm ví dụ request/response cho từng endpoint khi chốt.

## Việc cần chốt

- Các trường bắt buộc khi khai báo nhân khẩu (CCCD với trẻ em chưa có?).
- Mẫu xuất thông tin cho cơ quan chức năng gồm những cột nào.

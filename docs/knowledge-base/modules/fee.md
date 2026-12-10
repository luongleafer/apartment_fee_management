# Module fee

> Trạng thái: Nháp · Phụ trách: Lượng · Package: `com.bluemoon.fee`

## Trách nhiệm

- Danh mục loại phí: tên, loại (bắt buộc / tự nguyện), cách tính, đơn giá
- Đợt thu: theo tháng (`MONTHLY`) hoặc theo chiến dịch đóng góp (`CAMPAIGN`), các loại phí trong đợt, hạn nộp.
- Bộ tính phí `FeeCalculator` (Strategy) —
  [02-architecture.md](../02-architecture.md#bộ-tính-phí-strategy).

`fee` không phụ thuộc `residence` hay `billing`: calculator nhận dữ liệu hộ dưới dạng tham số.

## Dữ liệu

Bảng: `fee_type`, `collection_period`, `period_fee`. Sơ đồ: [03-erd.md](../03-erd.md).

> TODO (Lượng): bổ sung từ điển dữ liệu theo mẫu ở [identity.md](identity.md#dữ-liệu).


### `fee_type`

 Biểu diễn các loại phí được thu và quản lý bởi chung cư.

| Cột           | Kiểu           | Ràng buộc                    | Ý nghĩa                                                  | Ghi chú                                                                                |
| ------------- | -------------- | ---------------------------- | -------------------------------------------------------- | -------------------------------------------------------------------------------------- |
| `id`          | `BIGINT`       | `PRIMARY KEY`                | Định danh loại phí                                       |                                                                                        |
| `name`        | `VARCHAR(100)` | `UNIQUE, NOTNULL, NOT EMPTY` | Tên loại phí                                             |                                                                                        |
| `unit_price`  | `BIGINT`       | `>=0`                        | Đơn giá mặc định cho loại phí này                        | Với các loại phí tự nguyện hoặc không có đơn giá cố định, giá trị này bằng `0`         |
| `calc_method` | `VARCHAR(20)`  |                              | Cách tính phí                                            | Các giá trị khả dụng nằm trong [[02-architecture#Bộ tính phí (Strategy)\|bộ tính phí]] |
| `active`      | `BOOLEAN`      |                              | Loại phí có đang hoạt động (đang được thu,...) hay không | Mặc định ban đầu là `true`                                                             |

### `collection_period`

Biểu diễn một đợt thu phí.


| Cột                | Kiểu           | Ràng buộc               | Ý nghĩa                             | Ghi chú                                                                                                                      |
| ------------------ | -------------- | ----------------------- | ----------------------------------- | ---------------------------------------------------------------------------------------------------------------------------- |
| `id`               | `BIGINT`       | `PRIMARY KEY`           | Định danh đợt thu phí               |                                                                                                                              |
| `name`             | `VARCHAR(255)` | `NOT NULL`              | Tên đợt thu phí                     | Ví dụ: Thu tiền điện tháng 12/2026, Thu phí ủng hộ quỹ vì người nghèo,...                                                    |
| `type`             | `VARCHAR(20)`  | `MONTHLY \| CAMPAIGN`   | Loại đợt thu                        | `MONTHLY`: thu theo từng tháng<br>`CAMPAIGN`: thu theo chiến dịch đóng góp                                                   |
| `start_date`       | `DATE`         |                         | Ngày bắt đầu tính phí cho đợt thu   |                                                                                                                              |
| `end_date`         | `DATE`         | `end_date > start_date` | Ngày kết thúc tính phí cho đợt thu. |                                                                                                                              |
| `payment_due_date` | `DATE`         |                         | Hạn nộp phí                         |                                                                                                                              |
| `status`           | `VARCHAR(10)`  | `DRAFT\|OPEN\|CLOSED`   | Trạng thái đợt thu                  | `DRAFT`: đợt thu đang được lên kế hoạch, chưa được triển khai<br>`OPEN`: đang trong đợt thu<br>`CLOSED`: đợt thu đã kết thúc |

### `period_fee`

Biểu diễn mối quan hệ giữa đợt thu phí và khoản phí, đóng vai trò như join table giữa hai bảng `fee_type` và `collection_period`.


| Cột                   | Kiểu     | Ràng buộc                                                                                   | Ý nghĩa                        | Ghi chú |
| --------------------- | -------- | ------------------------------------------------------------------------------------------- | ------------------------------ | ------- |
| `period_id`           | `BIGINT` | Khóa ngoại tham chiếu đến cột `id` của bảng `collection_period`, là một phần của khóa chính | Mã đợt thu                     |         |
| `fee_type_id`         | `BIGINT` | Khóa ngoại tham chiếu đến cột `id` của bảng `fee_type`, là phần còn lại của khóa chính      | Mã loại phí                    |         |
| `override_unit_price` | `BIGINT` | `>=0`                                                                                       | Đơn giá dành riêng cho đợt này |         |



## Quy tắc nghiệp vụ

1. Đơn giá cấu hình được, không hard-code (đề: phí dịch vụ 2.500–16.500 đ/m², phí quản lý từ 7.000 đ/m²).
2. `period_fee.unit_price_override` (nếu có) ưu tiên hơn `fee_type.unit_price` cho đợt đó.
3. Đợt thu `DRAFT` sửa được; `OPEN` (đã phát hành) không sửa danh sách phí và đơn giá;`CLOSED` chỉ đọc. 
4. Đổi đơn giá loại phí chỉ ảnh hưởng các đợt phát hành **sau** đó.
5. Không xóa loại phí đã dùng trong đợt thu — chỉ ngưng (`active = false`).
6. Phí `VOLUNTARY` không sinh công nợ khi phát hành.


## API (nháp)

Path tính từ `/api`. Role: ghi = ADMIN, ACCOUNTANT; đọc = tất cả.

| Method | Path              | Trạng thái | Thay cho API cũ                                  |
| ------ | ----------------- | ---------- | ------------------------------------------------ |
| GET    | `/fee-types`      | 🟡 planned | FE `GET /api/fee-units` (chưa từng có ở backend) |
| POST   | `/fee-types`      | 🟡 planned | —                                                |
| PUT    | `/fee-types/{id}` | 🟡 planned | —                                                |
| GET    | `/periods`        | 🟡 planned | —                                                |
| GET    | `/periods/{id}`   | 🟡 planned | —                                                |
| POST   | `/periods`        | 🟡 planned | —                                                |
| PUT    | `/periods/{id}`   | 🟡 planned | —                                                |

Phát hành đợt thu (`POST /periods/{id}/publish`) do `billing` xử lý — xem
[billing.md](billing.md#api-nháp).

> TODO (Lượng): thêm ví dụ request/response khi chốt.

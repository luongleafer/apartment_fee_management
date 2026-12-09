# Module billing

> Trạng thái: Nháp · Phụ trách: Lượng · Package: `com.bluemoon.billing`

## Trách nhiệm

- Phát hành đợt thu: sinh công nợ (`fee_obligation`) cho từng hộ đang ở × từng phí bắt buộc.
- Ghi nhận thu tiền (`payment`), kể cả nộp một phần và đóng góp tự nguyện.
- Hủy khoản đã thu (ADMIN, kèm lý do).
- Dữ liệu in phiếu thu và thông báo thu tiền theo hộ.
- (v2) Nhập hóa đơn điện, nước, internet.

Phụ thuộc: `residence` (qua `HouseholdQueryService`), `fee` (loại phí, đợt thu, calculator).

## Dữ liệu

Bảng: `fee_obligation`, `payment`, `utility_bill` (v2). Sơ đồ: [03-erd.md](../03-erd.md).

### `fee_obligation`

Biểu diễn công nợ cho hộ gia đình đang ở.


| Cột            | Kiểu      | Ràng buộc                                    | Ý nghĩa                               | Ghi chú                                        |
| -------------- | --------- | -------------------------------------------- | ------------------------------------- | ---------------------------------------------- |
| `id`           | `BIGINT`  | `PRIMARY KEY`                                | Định danh công nợ                     |                                                |
| `period_id`    | `BIGINT`  |                                              | Mã đợt thu tương ứng với công nợ      |                                                |
| `fee_type_id`  | `BIGINT`  |                                              | Mã loại phí tương ứng với công nợ     |                                                |
| `household_id` | `BIGINT`  | Khóa ngoại đến cột `id` của bảng `household` | Mã hộ gia đình cần đóng phí           |                                                |
| `quantity`     | `DECIMAL` | `>=0`                                        | Số lượng tương ứng với đơn giá        |                                                |
| `amount_due`   | `BIGINT`  | `>=0`                                        | Khoản tiền còn phải đóng, đơn vị: VND | Khởi tạo bằng việc tính toán dựa trên loại phí |
| `amount_paid`  | `BIGINT`  | `>=0`                                        | Khoản tiền đã đón, đơn vị: VND        | Khởi tạo bằng `0`.                             |
Lưu ý: `period_id` và `fee_type_id` là khóa ngoại đến khóa chính tương ứng của bảng [[fee#`period_fee`|`period_fee`]] lưu trữ thông tin phí được thu trong các đợt thu. Đơn giá của công nợ sẽ được lấy từ cột `override_unit_price` của bảng đó (nếu khác `0`) hoặc cột `unit_price` của bảng `fee_type`.

### `payment`
Biểu diễn các khoản nộp của hộ dân đến thủ quỹ/ban quản lý tòa nhà.


| Cột             | Kiểu           | Ràng buộc                                                                        | Ý nghĩa                                    | Ghi chú                                            |
| --------------- | -------------- | -------------------------------------------------------------------------------- | ------------------------------------------ | -------------------------------------------------- |
| `id`            | `BIGINT`       | `PRIMARY KEY`                                                                    | Mã định danh thanh toán                    |                                                    |
| `obligation_id` | `BIGINT`       | Khóa ngoại tham chiếu đến cột `id` của bảng `fee_obligation`                     | Mã công nợ cho khoản nộp                   | Có thể `NULL` nếu không phải là khoản phí bắt buộc |
| `period_id`     | `BIGINT`       |                                                                                  | Mã đợt thu tương ứng với khoản nộp         |                                                    |
| `fee_type_id`   | `BIGINT`       |                                                                                  | Mã loại phí tương ứng với khoản nộp        |                                                    |
| `household_id`  | `BIGINT`       | Khóa ngoại đến cột `id` của bảng `household`                                     | Mã hộ gia đình thực hiện khoản nộp         |                                                    |
| `amount`        | `BIGINT`       | `>0`                                                                             | Số tiền hộ gia đình đã nộp                 |                                                    |
| `method`        | `VARCHAR(20)`  | `CASH \| TRANSFER`                                                               | Phương thức nộp                            |                                                    |
| `note`          | `VARCHAR(100)` |                                                                                  | Ghi chú khoản nộp                          |                                                    |
| `paid_at`       | `DATETIME`     |                                                                                  | Thời gian nộp                              |                                                    |
| `collected_by`  | `BIGINT`       | Khóa ngoại đến cột `id` của bảng `user_account`                                  | Người (nhân viên) thực hiện nhận khoản nộp |                                                    |
| `status`        | `VARCHAR(20)`  | `VALID \| CANCELLED`                                                             | Trạng thái khoản nộp hợp lệ hay bị hủy     |                                                    |
| `cancel_reason` | `TEXT`         | Nếu `status = CANCELLED` thì `cancel_reason` không được là `NULL` hoặc xâu rỗng. | Lý do hủy khoản nộp                        |                                                    |
Lưu ý: Tương tự với bảng `fee_obligation`, `period_id` và `fee_type_id` là khóa ngoại đến khóa chính tương ứng của bảng `period_fee`.
## Quy tắc nghiệp vụ

1. Phát hành chạy trong **một transaction**: lỗi giữa chừng thì không sinh công nợ nào.
2. Một đợt chỉ phát hành một lần (`409 PERIOD_ALREADY_PUBLISHED`).
3. Công nợ lưu snapshot `quantity` (m², số xe) và `unit_price`;
   `amount_due = quantity × unit_price`.
4. Trạng thái công nợ: `UNPAID` → `PARTIAL` → `PAID`, tính từ tổng các payment `VALID`.
5. Nộp vượt số còn nợ → `422 OVERPAYMENT`.
6. Đóng góp tự nguyện: payment không có `obligation_id`, gắn trực tiếp hộ + đợt + loại phí.
7. `payment.collected_by` lấy từ tài khoản đang đăng nhập, không nhận từ request.
8. Payment không xóa, không sửa; chỉ ADMIN hủy (`status = CANCELLED`, bắt buộc `cancel_reason`), trạng thái công nợ tính lại.
9. KHÔNG tạo công nợ cho các khoản thu tự nguyện hoặc không có đơn giá cụ thể.

## API (nháp)

Path tính từ `/api`. Role: xem [ma trận phân quyền](identity.md#ma-trận-phân-quyền).

| Method | Path                                      | Role              | Trạng thái | Thay cho API cũ                                                                                                                                                               |
| ------ | ----------------------------------------- | ----------------- | ---------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| POST   | `/periods/{id}/publish`                   | ADMIN, ACCOUNTANT | 🟡 planned | FE `POST /api/bills/batch` (chưa từng có ở backend)                                                                                                                           |
| POST   | `/periods/{id}/close`                     | ADMIN, ACCOUNTANT | 🟡 planned | —                                                                                                                                                                             |
| GET    | `/obligations`                            | all               | 🟡 planned | `GET /api/admin/bills`, `GET /api/bills/list`, `GET /api/bills/filter`                                                                                                        |
| GET    | `/obligations/{id}`                       | all               | 🟡 planned | `GET /api/admin/bills/{id}`, `GET /api/bills/{id}`                                                                                                                            |
| GET    | `/households/{id}/obligations`            | all               | 🟡 planned | —                                                                                                                                                                             |
| POST   | `/payments`                               | ADMIN, ACCOUNTANT | 🟡 planned | `POST /api/admin/bills/{id}/confirm-payment`, `POST /api/bills/{id}/mark-paid`, `POST /api/bills/batch-update-status`                                                         |
| GET    | `/payments`                               | all               | 🟡 planned | —                                                                                                                                                                             |
| GET    | `/payments/{id}/receipt`                  | ADMIN, ACCOUNTANT | 🟡 planned | —                                                                                                                                                                             |
| POST   | `/payments/{id}/cancel`                   | ADMIN             | 🟡 planned | —                                                                                                                                                                             |
| GET    | `/periods/{id}/notices`                   | ADMIN, ACCOUNTANT | 🟡 planned | —                                                                                                                                                                             |
| POST   | `/periods/{id}/utility-bills/import` (v2) | ADMIN, ACCOUNTANT | 🟡 planned | FE `POST /api/utility-bills/generate` (chưa từng có ở backend)                                                                                                                |
| —      | —                                         | —                 | —          | `POST /api/admin/bills`, `PUT /api/admin/bills/edit/{id}`, `DELETE /api/admin/bills/{id}`, `DELETE /api/bills/{id}` — **bỏ**: công nợ sinh qua đợt thu, không tạo/sửa/xóa tay |

### `POST /payments` (nháp)

```json
{
  "householdId": 12,
  "method": "CASH",
  "note": "Nộp tại văn phòng BQT",
  "items": [
    { "obligationId": 501, "amount": 525000 },
    { "obligationId": 502, "amount": 300000 },
    { "periodId": 7, "feeTypeId": 4, "amount": 100000 }
  ]
}
```

Phần tử có `obligationId` là trả công nợ; phần tử có `periodId` + `feeTypeId` (không có
`obligationId`) là đóng góp tự nguyện. `201` + danh sách payment đã tạo.

### `GET /payments/{id}/receipt` · `GET /periods/{id}/notices`

Trả **JSON** (dữ liệu để in), không trả PDF: FE dựng màn in và in từ trình duyệt
([00-overview.md](../00-overview.md#các-điểm-cần-chốt), mục 2).

> TODO (Lượng): chốt ví dụ request/response các endpoint còn lại.

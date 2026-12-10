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


| Cột            | Kiểu      | Ràng buộc                                    | Ý nghĩa                           | Ghi chú                                         |
| -------------- | --------- | -------------------------------------------- | --------------------------------- | ----------------------------------------------- |
| `id`           | `BIGINT`  | `PRIMARY KEY`                                | Định danh công nợ                 |                                                 |
| `period_id`    | `BIGINT`  |                                              | Mã đợt thu tương ứng với công nợ  |                                                 |
| `fee_type_id`  | `BIGINT`  |                                              | Mã loại phí tương ứng với công nợ |                                                 |
| `household_id` | `BIGINT`  | Khóa ngoại đến cột `id` của bảng `household` | Mã hộ gia đình cần đóng phí       |                                                 |
| `unit_price`   | `BIGINT`  | `>= 0`                                       | Đơn giá cho công nợ này           |                                                 |
| `quantity`     | `DECIMAL` | `>= 0`                                       | Số lượng tương ứng với đơn giá    |                                                 |
| `amount_due`   | `BIGINT`  | `> 0`                                        | Tổng khoản tiền phải đóng         | Khởi tạo bằng việc tính toán dựa trên loại phí. |
| `amount_paid`  | `BIGINT`  | `0 <= amount_paid <= amount_due`,            | Khoản tiền đã đón, đơn vị: VND    | Khởi tạo bằng `0`.                              |
Lưu ý: `period_id` và `fee_type_id` là khóa ngoại đến khóa chính tương ứng của bảng [[fee#`period_fee`|`period_fee`]] lưu trữ thông tin phí được thu trong các đợt thu.

Trạng thái của công nợ được tính toán từ `amount_paid` và `amount_due` theo bảng sau:

| Trạng thái | Điều kiện                      |
| ---------- | ------------------------------ |
| `UNPAID`   | `amount_paid = 0`              |
| `PARTIAL`  | `0 < amount_paid < amount_due` |
| `PAID`     | `amount_paid = amount_due`     |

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

### `utility_bill`
Biểu diễn các khoản nộp bên ngoài do BQT tòa nhà thu hộ như tiền điện, tiền nước sinh hoạt,... Các khoản nộp này được BQT/kế toán nhập từ dữ liệu thu được từ nhà cung cấp dịch vụ. Trong bảng `fee_type`, các loại phí ứng với khoản nộp này có `calc_method = IMPORTED`.


| Cột            | Kiểu     | Ràng buộc                                    | Ý nghĩa                                | Ghi chú |
| -------------- | -------- | -------------------------------------------- | -------------------------------------- | ------- |
| `id`           | `BIGINT` | `PRIMARY_KEY`                                | Mã định danh khoản nộp                 |         |
| `period_id`    | `BIGINT` |                                              | Mã đợt thu tương ứng với khoản nộp này |         |
| `fee_type_id`  | `BIGINT` |                                              | Mã loại phí                            |         |
| `household_id` | `BIGINT` | Khóa ngoại đến cột `id` của bảng `household` | Mã hộ gia đình cho khoản phí này       |         |
| `amount`       | `BIGINT` | `> 0`                                        | Số tiền cần thu cho khoản phí này      |         |
Lưu ý: Tương tự với bảng `fee_obligation`, `period_id` và `fee_type_id` là khóa ngoại đến khóa chính tương ứng của bảng `period_fee`.



## Quy tắc nghiệp vụ

1. Phát hành chạy trong **một transaction**: lỗi giữa chừng thì không sinh công nợ nào.
2. Một đợt chỉ phát hành một lần (`409 PERIOD_ALREADY_PUBLISHED`).
3. Phát sinh công nợ dựa trên loại phí:
	- Với các loại phí tính theo đơn vị (`PER_M2`, `PER_VEHICLE`), công nợ lưu snapshot `quantity` (m², số xe) và `unit_price`: `amount_due = quantity × unit_price`.
	- Với các loại phí cố định: nhập `unit_price` với `quantity = 1`
	- Với các loại phí tự nguyện: bỏ qua
	- Với các loại phí nhập từ nhà cung cấp bên ngoài: nhập từ bảng `utility_bill` với `unit_price` và `quantity` mang giá trị `0`, `amount_due` là `amount` tương ứng
4. Trạng thái công nợ: `UNPAID` → `PARTIAL` → `PAID`, tính từ tổng các payment `VALID`.
5. Nộp vượt số còn nợ → `422 OVERPAYMENT`.
6. Đóng góp tự nguyện: payment không có `obligation_id`, gắn trực tiếp hộ + đợt + loại phí.
7. `payment.collected_by` lấy từ tài khoản đang đăng nhập, không nhận từ request.
8. Payment không xóa, không sửa; chỉ ADMIN hủy (`status = CANCELLED`, bắt buộc `cancel_reason`), trạng thái công nợ tính lại.
9. Các trường hợp sau sẽ bị bỏ qua, KHÔNG sinh công nợ và KHÔNG báo lỗi:
	- Loại phí tương ứng (`fee_type`) thuộc loại tự nguyện, hay `calc_method = VOLUNTARY`
	- Khoản tiền cần đóng `amount_due = 0`
10. Các trường hợp phát hành đợt thu phí thất bại:
	- Đợt thu phí chứa các loại phí đã ngừng hoạt động/ngừng thu
	- Thời điểm phát hành đợt thu phí đã quá `payment_due_date` của đợt thu phí
11. Các khoản phí bên ngoài `utility_bill` chỉ được nhập khi đợt thu phí chưa được phát hành.

## API 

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

### `POST /periods/{id}/publish`

Phát hành đợt thu phí: Tạo công nợ (nếu có) dựa trên các loại phí, chuyển trạng thái của đợt thu từ `DRAFT` sang `OPEN`.

Response: `204` nếu phát hành thành công.
Các trường hợp thất bại:
- Đợt thu không tồn tại: `404`, code: `RESOURCE_NOT_FOUND`
- Đợt thu đã phát hành: `409`, code: `ALREADY_PUBLISHED`
- Đợt thu đã đóng: `409`, code: `CLOSED_PERIOD`
- Lỗi xảy ra trong quá trình phát hành đợt thu: `400`, code: `PUBLISH_ERROR`


### `POST /periods/{id}/close`
Đóng đợt thu phí, chuyển trạng thái từ `OPEN` sang `CLOSED`.
Các trường hợp thất bại:
- Đợt thu không tồn tại: `404`, code: `RESOURCE_NOT_FOUND`
- Đợt thu chưa phát hành: `409`, code: `UNPUBLISHED`
- Đợt thu đã đóng: `409`, code: `CLOSED_PERIOD`
- Lỗi khác xảy ra trong quá trình đóng đợt thu: `400`, code: `CLOSE_ERROR`

### `POST /periods/{id}/utility-bills`
Nhập khoản phí bên ngoài

Request:
```json
{
	"periodId": 0, // mã đợt thu
	"feeTypeId": 0, // mã loại phí
	"householdId":0, // mã hộ dân
	"amount": 0, // lượng tiền cần thu
}
```

Response:
Thành công: `200`, body là khoản phí vừa tạo
Thất bại:
- Đợt thu/loại phí/hộ dân không tồn tại: `404`, code: `RESOURCE_NOT_FOUND`
- Giá trị không hợp lệ (số âm,...): `400`, code: `INVALID_VALUE`
- Nhập vào cho đợt thu đã được phát hành: `422`, code: `ALREADY_PUBLISHED`

### `GET /obligations/{id}`
Lấy thông tin công nợ


Response:

```json
{
	"id": 0, // mã công nợ
	"collectionPeriod": {/*...*/}, // đợt thu
	"feeType": {/*...*/}, // loại phí
	"householdId": 0, // mã hộ gia đình
	"unitPrice": 0, // đơn giá
	"quantity": 0, // số lượng
	"amountDue": 0, // tổng khoản tiền phải đóng
	"amountPaid": 0 // tổng khoản tiền đã đóng 
}
```

Trường hợp lỗi:
- Công nợ có mã `id` không tồn tại: `404` code: `RESOURCE_NOT_FOUND`

### `GET /obligations`

Lấy danh sách tất cả công nợ

### `GET households/{id}/obligations`
Lấy danh sách công nợ của hộ gia đình có mã `id`.

Trường hợp lỗi:
- Hộ gia đình không tồn tại: `404`, code: `RESOURCE_NOT_FOUND`


### `POST /payments`

Nhập khoản nộp của hộ gia đình

```json
{
  "householdId": 12, // mã hộ gia đình
  "method": "CASH", // cách thức nộp
  "note": "Nộp tại văn phòng BQT", // ghi chú nộp
  "obligationId": 0, // mã công nợ
  "periodId": 0, // mã đợt thu
  "feeTypeId": 0, // mã loại phí
  "amount": 0, // khoản tiền nộp
}
```

Trường `obligationId` hoặc các trường `periodId` và `feeTypeId` phải tồn tại trong request body nhưng không được đồng thời tồn tại.

Thành công: `200`, body là thông tin khoản nộp vừa tạo
Thất bại:
- Hộ gia đình/công nợ/đợt thu/loại phí không tồn tại: trả về `404`, code `RESOURCE_NOT_FOUND`
- Khoản tiền nộp `amount` vượt quá số tiền còn cần phải nộp của công nợ: `422`, code:  OVERPAYMENT`
- Các giá trị truyền vào không hợp lệ (loại phí không nằm trong đợt thu, `amount <0`,...): `400`, code: `INVALID_VALUE`



### `GET /payments/{id}/receipt` · `GET /periods/{id}/notices`

Trả **JSON** (dữ liệu để in), không trả PDF: FE dựng màn in và in từ trình duyệt
([00-overview.md](../00-overview.md#các-điểm-cần-chốt), mục 2).

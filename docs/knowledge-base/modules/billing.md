# Module billing

> Trạng thái: Nháp · Phụ trách: Lượng · Package: `com.bluemoon.billing`

## Trách nhiệm

- Phát hành đợt thu: sinh công nợ (`fee_obligation`) cho các khoản phí bắt buộc theo từng căn hộ/hộ dân tùy theo
  `calc_method` của khoản phí:
- Ghi nhận thu tiền (`payment`), kể cả nộp một phần và đóng góp tự nguyện.
- Hủy khoản đã thu (ADMIN, kèm lý do).
- Dữ liệu in phiếu thu và thông báo thu tiền theo hộ.
- (v2) Nhập hóa đơn điện, nước, internet.

Phụ thuộc: `residence` (qua `ApartmentQueryService`), `fee` (`FeeQueryService`, `PeriodLifecycleService`,
`FeeCalculatorService`), `identity` (tên người nhập khoản nộp, qua `AccountQueryService`).

> Hợp đồng `residence/api/`: `ApartmentQueryService` cung cấp `getApartmentsForBilling()`,
> `getApartmentSummaries(Collection<Long> apartmentIds)`, `getNoticeRecipients(Collection<Long> apartmentIds)`,
> `findActiveHouseholdId(Long apartmentId)` và `getApartmentIdOfHousehold(Long householdId)`. `billing` dùng
> `getApartmentSummaries(ids)` để tra `apartment.code` theo lô cho `GET /obligations`, `GET /obligations/{id}`,
> `GET /households/{id}/obligations`, `POST /payments`, `GET /payments`, `GET /payments/{id}`, và dùng
> `getNoticeRecipients(ids)` cho `GET /periods/{id}/notices`.

## Dữ liệu

Bảng: `fee_obligation`, `payment`, `utility_bill` (v2). Sơ đồ: [03-erd.md](../03-erd.md).

### `fee_obligation`

Biểu diễn công nợ cho căn hộ/hộ dân.

| Cột            | Kiểu           | Ràng buộc                                                   | Ý nghĩa                                                  | Ghi chú                                         |
|----------------|----------------|-------------------------------------------------------------|----------------------------------------------------------|-------------------------------------------------|
| `id`           | `BIGINT`       | `PRIMARY KEY`                                               | Định danh công nợ                                        |                                                 |
| `period_id`    | `BIGINT`       | `NOT NULL`                                                  | Mã đợt thu tương ứng với công nợ                         |                                                 |
| `fee_type_id`  | `BIGINT`       | `NOT NULL`                                                  | Mã loại phí tương ứng với công nợ                        |                                                 |
| `apartment_id` | `BIGINT`       | Khóa ngoại đến cột `id` của bảng `apartment`, `NOT NULL`    | Mã căn hộ tương ứng với công nợ                          |                                                 |
| `household_id` | `BIGINT`       | Khóa ngoại đến cột `id` của bảng `household`, có thể `NULL` | Mã hộ dân đang ở khi phát hành phí, `NULL` nếu không có. |                                                 |
| `unit_price`   | `BIGINT`       | `NOT NULL`, `>= 0`                                          | Đơn giá cho công nợ này, đơn vị: VND                     |                                                 |
| `quantity`     | `DECIMAL(8,2)` | `NOT NULL`, `>= 0`                                          | Số lượng tương ứng với đơn giá                           |                                                 |
| `amount_due`   | `BIGINT`       | `NOT NULL`, `> 0`                                           | Tổng khoản tiền phải đóng, đơn vị: VND                   | Khởi tạo bằng việc tính toán dựa trên loại phí. |
| `amount_paid`  | `BIGINT`       | `NOT NULL`, `0 <= amount_paid <= amount_due`                | Khoản tiền đã đóng, đơn vị: VND                          | Khởi tạo bằng `0`.                              |

Ràng buộc: `UNIQUE(period_id, fee_type_id, apartment_id)`. Mỗi đợt phí và loại phí thì một căn hộ chỉ có một công nợ.

Lưu ý: `period_id` và `fee_type_id` là khóa ngoại đến khóa chính tương ứng của bảng [`period_fee`](fee.md#period_fee)
lưu trữ thông tin phí được thu trong các đợt thu.

Trạng thái của công nợ được tính toán từ `amount_paid` và `amount_due` theo bảng sau:

| Trạng thái | Điều kiện                      |
|------------|--------------------------------|
| `UNPAID`   | `amount_paid = 0`              |
| `PARTIAL`  | `0 < amount_paid < amount_due` |
| `PAID`     | `amount_paid = amount_due`     |

### `payment`

Biểu diễn các khoản nộp đến thủ quỹ/ban quản lý tòa nhà.

| Cột             | Kiểu           | Ràng buộc                                                                        | Ý nghĩa                                                        | Ghi chú                                                 |
|-----------------|----------------|----------------------------------------------------------------------------------|----------------------------------------------------------------|---------------------------------------------------------|
| `id`            | `BIGINT`       | `PRIMARY KEY`                                                                    | Mã định danh thanh toán                                        |                                                         |
| `obligation_id` | `BIGINT`       | Khóa ngoại tham chiếu đến cột `id` của bảng `fee_obligation`                     | Mã công nợ cho khoản nộp                                       | Có thể `NULL` nếu không phải là khoản phí bắt buộc      |
| `period_id`     | `BIGINT`       | `NOT NULL`                                                                       | Mã đợt thu tương ứng với khoản nộp                             |                                                         |
| `fee_type_id`   | `BIGINT`       | `NOT NULL`                                                                       | Mã loại phí tương ứng với khoản nộp                            |                                                         |
| `household_id`  | `BIGINT`       | Khóa ngoại đến cột `id` của bảng `household`, có thể `NULL`                      | Mã hộ dân đang sống ở căn hộ tại thời điểm thực hiện khoản nộp | Có thể là `NULL` nếu không có hộ dân sống trong căn hộ. |
| `apartment_id`  | `BIGINT`       | Khóa ngoại đến cột `id` của bảng `apartment`, `NOT NULL`                         | Mã căn hộ tương ứng với khoản nộp                              |                                                         |
| `payer_name`    | `VARCHAR(100)` | `NULL`                                                                           | Tên người nộp thực tế, có thể `NULL`                           |                                                         |
| `amount`        | `BIGINT`       | `NOT NULL`, `> 0`                                                                | Số tiền đã nộp                                                 |                                                         |
| `method`        | `VARCHAR(20)`  | `NOT NULL`, `CASH \| TRANSFER`                                                   | Phương thức nộp                                                |                                                         |
| `note`          | `VARCHAR(100)` | `NULL`                                                                           | Ghi chú khoản nộp                                              |                                                         |
| `paid_at`       | `DATETIME`     | `NOT NULL`                                                                       | Thời gian nộp                                                  |                                                         |
| `collected_by`  | `BIGINT`       | Khóa ngoại đến cột `id` của bảng `user_account`, `NOT NULL`                      | Người (nhân viên) thực hiện nhận khoản nộp                     |                                                         |
| `status`        | `VARCHAR(20)`  | `NOT NULL`, `VALID \| CANCELLED`                                                 | Trạng thái khoản nộp hợp lệ hay bị hủy                         |                                                         |
| `cancel_reason` | `VARCHAR(255)` | Nếu `status = CANCELLED` thì `cancel_reason` không được là `NULL` hoặc xâu rỗng. | Lý do hủy khoản nộp                                            |                                                         |

Lưu ý: Tương tự với bảng `fee_obligation`, `period_id` và `fee_type_id` là khóa ngoại đến khóa chính tương ứng của bảng
`period_fee`.

### `utility_bill`

Biểu diễn các khoản phí bên ngoài do BQT tòa nhà thu hộ như tiền điện, tiền nước sinh hoạt,... Các khoản phí này được
BQT/kế toán nhập từ dữ liệu thu được từ nhà cung cấp dịch vụ. Trong bảng `fee_type`, các loại phí ứng với khoản nộp này
có `calc_method = IMPORTED`.

| Cột            | Kiểu     | Ràng buộc                                                | Ý nghĩa                                | Ghi chú |
|----------------|----------|----------------------------------------------------------|----------------------------------------|---------|
| `id`           | `BIGINT` | `PRIMARY KEY`                                            | Mã định danh khoản nộp                 |         |
| `period_id`    | `BIGINT` | `NOT NULL`                                               | Mã đợt thu tương ứng với khoản nộp này |         |
| `fee_type_id`  | `BIGINT` | `NOT NULL`                                               | Mã loại phí                            |         |
| `household_id` | `BIGINT` | Khóa ngoại đến cột `id` của bảng `household`, `NOT NULL` | Mã hộ gia đình cho khoản phí này       |         |
| `amount`       | `BIGINT` | `NOT NULL`, `> 0`                                        | Số tiền cần thu cho khoản phí này      |         |

Ràng buộc: `UNIQUE(period_id, fee_type_id, household_id)`. Trong cùng một đợt thu và loại phí, mỗi hộ chỉ có một hóa đơn
nhập.

Lưu ý: Tương tự với bảng `fee_obligation`, `period_id` và `fee_type_id` là khóa ngoại đến khóa chính tương ứng của bảng
`period_fee`.

## Quy tắc nghiệp vụ

1. Phát hành chạy trong **một transaction**: lỗi giữa chừng thì không sinh công nợ nào.
2. Một đợt chỉ phát hành một lần (`409 PERIOD_PUBLISHED`).
3. Phát sinh công nợ dựa trên loại phí:

| Cách tính phí (`calc_method`) | Phương thức phát hành công nợ                                    | Dữ liệu lưu trong `fee_obligation`                                                                                                                                                 |
|-------------------------------|------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `PER_M2`                      | Cho mọi căn hộ, bất kể có hộ dân sinh sống hay không             | `quantity`: diện tích căn hộ<br>`unit_price`: lấy từ `unit_price_override` của đợt<br>`amount_due = quantity x unit_price`<br>lưu `apartment_id`, `household_id` (nếu có hộ ở)     |
| `VOLUNTARY`                   | Không phát hành công nợ                                          | Không có                                                                                                                                                                           |
| `PER_VEHICLE`                 | Cho mọi hộ dân đang sinh sống và có sử dụng phương tiện (gửi xe) | `quantity`: số phương tiện của hộ dân<br>`unit_price`: từ `unit_price_override` của đợt<br>`amount_due = quantity x unit_price`<br>lưu `apartment_id` và `household_id` của hộ dân |
| `IMPORTED`                    | Cho mọi hộ dân đã được nhập phí trong `utility_bill`             | `unit_price` và `amount_due` là `amount` lấy từ `utility_bill`<br>`quantity = 1`<br>lưu `apartment_id` và `household_id` của hộ dân                                                |

Các phép tính toán được làm tròn đến số nguyên VND gần nhất theo quy tắc `HALF_UP` (phần thập phân `>= 0.5` làm tròn
lên, khớp với `PerM2FeeCalculator`).

4. Trạng thái công nợ: `UNPAID` → `PARTIAL` → `PAID`, tính từ tổng các payment `VALID`.
5. Nộp vượt số còn nợ → `422 OVERPAYMENT`.
6. Đóng góp tự nguyện: payment không có `obligation_id`, gắn trực tiếp căn hộ + đợt + loại phí.
7. `payment.collected_by` lấy từ tài khoản đang đăng nhập (`SecurityUtils.currentUserId()`), không nhận từ request.
   Hiển thị tên người thu thì gọi `identity.api.AccountQueryService.getAccountSummaries(ids)` một lần cho cả danh sách.
8. Payment không xóa, không sửa; chỉ ADMIN hủy (`status = CANCELLED`, bắt buộc `cancel_reason`),
   trạng thái công nợ tính lại.
9. Payment không thể bị hủy sau khi đợt thu đã kết thúc (`status` của đợt thu là `CLOSED`).
10. Các trường hợp sau sẽ bị bỏ qua, KHÔNG sinh công nợ và KHÔNG báo lỗi:
    - Loại phí tương ứng (`fee_type`) thuộc loại tự nguyện, hay `calc_method = VOLUNTARY`
    - Khoản tiền cần đóng `amount_due = 0`
11. Các trường hợp phát hành đợt thu phí thất bại:
    - Đợt thu phí chứa các loại phí đã ngừng hoạt động/ngừng thu
    - Thời điểm phát hành đợt thu phí đã quá `payment_due_date` của đợt thu phí
    - Đợt thu phí không chứa loại phí nào
12. Các khoản phí bên ngoài (`utility_bill`) chỉ được nhập hoặc chỉnh sửa khi đợt thu phí chưa được phát hành. Sau khi
    phát hành đợt phí không được thêm hoặc sửa.
13. Thông tin id hộ dân/căn hộ lấy từ `residence.api.findActiveHouseholdId(Long apartmentId)` và
    `residence.api.getApartmentIdOfHousehold(Long householdId)`, không truy vấn trực tiếp từ `repository` của
    `residence`.
14. Các khoản phí có `calc_method = VOLUNTARY` cho phép nhiều khoản nộp tùy ý và sẽ không sinh lỗi `422 OVERPAYMENT`
15. Hệ thống cần bảo vệ việc cập nhật `amount_paid` trong `fee_obligation`, tránh trường hợp các request đồng thời khiến
    việc cập nhật không chính xác.

## API

Path tính từ `/api`. Role: xem [ma trận phân quyền](identity.md#ma-trận-phân-quyền).

| Method | Path                               | Role              | Trạng thái     | Thay cho API cũ                                                                                                                                                               |
| ------ | ---------------------------------- | ----------------- | -------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| POST   | `/periods/{id}/publish`            | ADMIN, ACCOUNTANT | 🟢 implemented | FE `POST /api/bills/batch` (chưa từng có ở backend)                                                                                                                           |
| POST   | `/periods/{id}/close`              | ADMIN, ACCOUNTANT | 🟢 implemented | —                                                                                                                                                                             |
| GET    | `/obligations`                     | all               | 🟢 implemented | `GET /api/admin/bills`, `GET /api/bills/list`, `GET /api/bills/filter`                                                                                                        |
| GET    | `/obligations/{id}`                | all               | 🟢 implemented | `GET /api/admin/bills/{id}`, `GET /api/bills/{id}`                                                                                                                            |
| GET    | `/households/{id}/obligations`     | all               | 🟢 implemented | —                                                                                                                                                                             |
| POST   | `/payments`                        | ADMIN, ACCOUNTANT | 🟢 implemented | `POST /api/admin/bills/{id}/confirm-payment`, `POST /api/bills/{id}/mark-paid`, `POST /api/bills/batch-update-status`                                                         |
| GET    | `/payments`                        | all               | 🟢 implemented | —                                                                                                                                                                             |
| GET    | `/payments/{id}`                   | all               | 🟢 implemented | —                                                                                                                                                                             |
| GET    | `/periods/{id}/notices`            | ADMIN, ACCOUNTANT | 🟡 planned     | —                                                                                                                                                                             |
| POST   | `/payments/{id}/cancel`            | ADMIN             | 🟢 implemented | —                                                                                                                                                                             |
| POST   | `/periods/{id}/utility-bills` (v2) | ADMIN, ACCOUNTANT | 🟡 planned     | FE `POST /api/utility-bills/generate` (chưa từng có ở backend)                                                                                                                |
| —      | —                                  | —                 | —              | `POST /api/admin/bills`, `PUT /api/admin/bills/edit/{id}`, `DELETE /api/admin/bills/{id}`, `DELETE /api/bills/{id}` — **bỏ**: công nợ sinh qua đợt thu, không tạo/sửa/xóa tay |

Lỗi dữ liệu đầu vào (thiếu trường bắt buộc, `amount <= 0`, `reason` rỗng, sai kiểu, enum không hợp lệ, có trường ngoài
contract, `sort` theo trường không cho phép) trả `400 VALIDATION_ERROR`
theo [04-api-conventions.md](../04-api-conventions.md#response-lỗi); các bảng lỗi bên dưới chỉ liệt kê lỗi nghiệp vụ.

### `POST /periods/{id}/publish`

Phát hành đợt thu phí: Tạo công nợ (nếu có) dựa trên các loại phí, chuyển trạng thái của đợt thu từ `DRAFT` sang `OPEN`.

Response: `200` nếu phát hành thành công.

Response:

```json
{
  "periodId": 0,
  // mã đợt thu phí
  "publishedObligations": 0
  // số công nợ đã tạo
}
```

Trường hợp lỗi (độ ưu tiên giảm dần từ trên xuống dưới)

| Lỗi                                                     | HTTP Status | `code`              | `message`                                               |
|---------------------------------------------------------|-------------|---------------------|---------------------------------------------------------|
| Đợt thu không tồn tại                                   | `404`       | `NOT_FOUND`         | `Không tìm thấy đợt thu phí với mã {id}`                |
| Đợt thu không ở trạng thái `DRAFT`                      | `409`       | `PERIOD_PUBLISHED`  | `Không thể phát hành đợt thu đã phát hành hoặc đã đóng` |
| Phát hành đợt thu sau hạn nộp phí                       | `422`       | `CANNOT_PUBLISH`    | `Không thể phát hành đợt thu sau hạn nộp phí`           |
| Phát hành đợt thu phí chứa loại phí không còn hoạt động | `422`       | `INACTIVE_FEE_TYPE` | `Đợt thu phí chứa loại phí không hợp lệ.`               |
| Phát hành đợt thu phí trống                             | `422`       | `EMPTY_PERIOD`      | `Đợt thu phí chưa được thêm loại phí nào.`              |

### `POST /periods/{id}/close`

Đóng đợt thu phí, chuyển trạng thái từ `OPEN` sang `CLOSED`.
Response: `204` nếu đóng đợt thu thành công
Trường hợp lỗi:

| Lỗi                         | HTTP Status | `code`               | `message`                                |
|-----------------------------|-------------|----------------------|------------------------------------------|
| Đợt thu không tồn tại       | `404`       | `NOT_FOUND`          | `Không tìm thấy đợt thu phí với mã {id}` |
| Đợt thu chưa được phát hành | `409`       | `UNPUBLISHED_PERIOD` | `Không thể đóng đợt thu chưa phát hành`  |
| Đợt thu đã đóng             | `409`       | `PERIOD_CLOSED`      | `Đợt thu đã được đóng`                   |

### `POST /periods/{id}/utility-bills`

Nhập khoản phí bên ngoài

Request:

```json
{
  "feeTypeId": 0,
  // mã loại phí
  "householdId": 0,
  // mã hộ dân
  "amount": 1000
  // lượng tiền cần thu, > 0
}
```

Nếu có bản ghi chứa `periodId`, `feeTypeId` và `householdId` trong hệ thống và đợt thu chưa phát hành, cập nhật lại
`amount`.

Response:
Thành công: `201` nếu tạo mới (kèm header `Location`), hoặc `200` nếu cập nhật lại bản ghi đã có. Body là hóa đơn vừa
tạo/cập nhật:

```json
{
  "id": 1,
  "periodId": 1,
  "feeTypeId": 3,
  "householdId": 5,
  "amount": 450000
}
```

Trường hợp lỗi:

| Lỗi                                            | HTTP Status | `code`                | `message`                                                                                                       |
|------------------------------------------------|-------------|-----------------------|-----------------------------------------------------------------------------------------------------------------|
| Đợt thu/loại phí/hộ dân không tồn tại          | `404`       | `NOT_FOUND`           | `Không tìm thấy đợt thu phí với mã {id}` / `Không tìm thấy loại phí với mã {id}` / `Không tìm thấy hộ gia đình` |
| Đợt thu đã được phát hành hoặc đã đóng         | `409`       | `PERIOD_PUBLISHED`    | `Không thể nhập khoản phí cho đợt thu đã phát hành hoặc đã đóng.`                                               |
| Loại phí không nằm trong đợt thu               | `409`       | `CONFLICT_PERIOD_FEE` | `Không tìm thấy loại phí tương ứng với đợt thu.`                                                                |
| Loại phí không có `calc_method = IMPORTED`     | `422`       | `INVALID_CALC_METHOD` | `Loại phí này không áp dụng hình thức nhập hóa đơn bên ngoài.`                                                  |
| Hộ gia đình không còn sinh sống / đã chuyển đi | `422`       | `HOUSEHOLD_MOVED_OUT` | `Không thể nhập khoản phí cho hộ dân không còn sinh sống / đã chuyển đi`                                        |

### `GET /obligations/{id}`

Lấy thông tin công nợ

Response:

```json
{
  "id": 0,
  // mã công nợ
  "collectionPeriod": {
    "id": 0,
    "name": "",
    "type": "",
    "startDate": "",
    "endDate": "",
    "paymentDueDate": ""
  },
  // đợt thu
  "feeType": {
    "id": 0,
    "name": ""
  },
  // loại phí
  "apartment": {
    "id": 0,
    "code": ""
  },
  //căn hộ
  "householdId": 0,
  // mã hộ gia đình
  "unitPrice": 0,
  // đơn giá
  "quantity": 0,
  // số lượng
  "amountDue": 0,
  // tổng khoản tiền phải đóng
  "amountPaid": 0,
  // tổng khoản tiền đã đóng 
  "status": ""
  // trạng thái công nợ, tính toán từ `amountDue` và `amountPaid`
}
```

Trường hợp lỗi:

| Lỗi                   | HTTP Status | `code`      | `message`                            |
|-----------------------|-------------|-------------|--------------------------------------|
| Công nợ không tồn tại | `404`       | `NOT_FOUND` | `Không tìm thấy công nợ với mã {id}` |

### `GET /obligations`

Query parameter (tùy chọn):

- `periodId`: mã đợt thu
- `feeTypeId`: mã loại phí
- `apartmentId`: mã căn hộ
- `status`: trạng thái công nợ (`UNPAID`, `PARTIAL`, `PAID`, không phân biệt chữ hoa - chữ thường)
- `unpaidOnly` *(planned — cần bổ sung cho `reporting`)*: `boolean`, mặc định `false` (khi `true` chỉ lấy công nợ còn nợ: `UNPAID` và `PARTIAL`, tức `amountPaid < amountDue`)
- `overdue` *(planned — cần bổ sung cho `reporting`)*: `boolean`, mặc định `false` (khi `true` chỉ lấy công nợ quá hạn: `amountPaid < amountDue` và `collection_period.payment_due_date < hôm nay`)
- `page`, `size`, `sort`: phân trang theo [04-api-conventions.md](../04-api-conventions.md#response-thành-công). Mặc
  định `page=0`, `size=20`, `sort=id,asc`; `size` tối đa 100. `sort` chỉ nhận `id`, `periodId`, `feeTypeId`,
  `apartmentId`, `unitPrice`, `quantity`, `amountDue`, `amountPaid`.

Lấy danh sách tất cả công nợ

Response mẫu:

```json
{
  "content": [
    {}
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

Trong đó các phần tử của `content` có cấu trúc giống với `GET /obligations/{id}`

### `GET /households/{id}/obligations`

Query parameter (tùy chọn):

- `periodId`: mã đợt thu
- `feeTypeId`: mã loại phí
- `status`: trạng thái công nợ (`UNPAID`, `PARTIAL`, `PAID`, không phân biệt chữ hoa - chữ thường)
- `unpaidOnly` *(planned — cần bổ sung cho `reporting`)*: `boolean`, mặc định `false` (khi `true` chỉ lấy công nợ còn nợ: `UNPAID` và `PARTIAL`, tức `amountPaid < amountDue`)
- `overdue` *(planned — cần bổ sung cho `reporting`)*: `boolean`, mặc định `false` (khi `true` chỉ lấy công nợ quá hạn: `amountPaid < amountDue` và `collection_period.payment_due_date < hôm nay`)
- `page`, `size`, `sort`: phân trang theo [04-api-conventions.md](../04-api-conventions.md#response-thành-công). Mặc
  định `page=0`, `size=20`, `sort=id,asc`; `size` tối đa 100. `sort` chỉ nhận `id`, `periodId`, `feeTypeId`,
  `unitPrice`, `quantity`, `amountDue`, `amountPaid`.

Lấy danh sách công nợ của hộ gia đình có mã `id` (trong thời gian hộ gia đình đang ở, không phải công nợ của căn hộ),
Response mẫu tương tự `GET /obligations`.
Hộ không có công nợ trả về `content` trống thay vì `404`.

Trường hợp lỗi:

| Lỗi                  | HTTP Status | `code`      | `message`                    |
|----------------------|-------------|-------------|------------------------------|
| Hộ dân không tồn tại | `404`       | `NOT_FOUND` | `Không tìm thấy hộ gia đình` |

### `POST /payments`

Nhập khoản nộp cho căn hộ

```json
{
  "apartmentId": 0,
  // mã căn hộ
  "method": "CASH",
  // cách thức nộp
  "note": "Nộp tại văn phòng BQT",
  // ghi chú nộp, optional
  "obligationId": 0,
  // mã công nợ, optional
  "periodId": 0,
  // mã đợt thu
  "feeTypeId": 0,
  // mã loại phí
  "payerName": "",
  // tên người nộp, optional
  "amount": 1000
  // khoản tiền nộp, > 0
}
```

`apartmentId` luôn tồn tại để quy định khoản nộp thuộc về căn hộ nào. Các trường `obligationId` (nếu có), `periodId` và
`feeTypeId` phải tương ứng với `apartmentId` trong bảng `fee_obligation` để tránh xung đột.

Nếu `payerName` không có, ghi lại trong database giá trị `NULL` mà không lấy thông tin từ trường nào khác.

`periodId` và `feeTypeId` phải tương ứng nhau theo bảng `period_fee`.

Khi ghi khoản thu, `household_id` sẽ ghi lại snapshot từ hộ gia đình đang sống ở căn hộ (nếu có) qua
`ApartmentQueryService`.

Nếu công nợ không ghi rõ nhưng `feeTypeId`, `periodId` và `apartmentId` có gắn với công nợ, giá trị `obligationId` được
thay thế bằng việc tra cứu bảng `fee_obligation`. Sau khi kiểm tra tính hợp lệ của dữ liệu, các giá trị sẽ được lưu lại
vào bảng `payment`.

Thành công: `201`, `Location` là URI chỉ đến khoản nộp vừa tạo, body là payment vừa tạo, giống `GET /payments/{id}`

Trường hợp lỗi chung:

| Lỗi                                                      | HTTP Status | `code`            | `message`                                                                                                                                         |
|----------------------------------------------------------|-------------|-------------------|---------------------------------------------------------------------------------------------------------------------------------------------------|
| Căn hộ/công nợ/đợt thu/loại phí không tồn tại            | `404`       | `NOT_FOUND`       | `Không tìm thấy căn hộ` / `Không tìm thấy công nợ với mã {id}` / `Không tìm thấy đợt thu phí với mã {id}` / `Không tìm thấy loại phí với mã {id}` |
| Khoản tiền nộp vượt quá số tiền còn phải nộp của công nợ | `422`       | `OVERPAYMENT`     | `Không được nộp quá số tiền cần nộp của công nợ`                                                                                                  |
| Nộp tiền cho đợt thu chưa phát hành hoặc đã đóng         | `409`       | `PERIOD_NOT_OPEN` | `Không thể nộp khoản tiền cho đợt thu chưa phát hành hoặc đã đóng.`                                                                               |

Trường hợp lỗi xung đột dữ liệu, dùng chung HTTP status là `409`, `code` là `CONFLICT_PAYMENT`:

| Lỗi                                                                                                                  | `message`                                  |
|----------------------------------------------------------------------------------------------------------------------|--------------------------------------------|
| Loại phí không nằm trong đợt thu, hay không có bản ghi với `feeTypeId` và `periodId` trong bảng `period_fee`         | `Không tìm thấy loại phí ứng với đợt thu.` |
| `calc_method` tương ứng với `feeTypeId` không phải `VOLUNTARY` nhưng không tìm thấy `obligationId` cho căn hộ        | `Căn hộ không có công nợ phù hợp.`         |
| Căn hộ không phải chịu công nợ, hay không có bản ghi với `apartmentId` và `obligationId` trong bảng `fee_obligation` | `Căn hộ không có công nợ này.`             |
| Các lỗi xung đột khác                                                                                                | `Xung đột dữ liệu khoản nộp`               |

### `GET /payments/{id}`

Tra cứu thông tin về khoản nộp, phục vụ in hóa đơn hoặc tạo thông báo hủy ở front-end.

Response thành công:

```json
{
  "id": 0,
  // mã khoản nộp
  "status": "",
  // trạng thái khoản nộp
  "note": "",
  // ghi chú khoản nộp
  "method": "",
  // cách thức nộp
  "amount": 0,
  // số tiền đã nộp
  "paidAt": "yyyy-MM-ddTHH:mm:ss",
  "payerName": "",
  // tên người trả
  "paidFor": {
    "obligation": {
      // công nợ, nếu có
      "id": 0,
      // mã công nợ
      "unitPrice": 0,
      // đơn giá
      "quantity": 0,
      // số lượng
      "amountDue": 0
      // thành tiền
    },
    "apartment": {
      // căn hộ ứng với khoản nộp
      "id": 0,
      // mã định danh căn hộ
      "code": ""
    },
    "householdId": 0,
    // mã hộ dân
    "feeType": // khoản phí
    {
      "id": 0,
      // mã khoản phí
      "name": ""
      // tên khoản phí
    },
    "collectionPeriod": {
      "id": 0,
      // mã đợt thu,
      "name": ""
      // tên đợt thu
    }
  },
  "collectedBy": {
    // nhân viên nhận khoản nộp
    "id": 0,
    // mã nhân viên
    "fullName": ""
    // họ tên nhân viên nhận khoản nộp
  },
  "cancelReason": ""
  // có thể null nếu không bị hủy
}
```

FE dựng màn in và in từ trình duyệt ([00-overview.md](../00-overview.md#các-điểm-cần-chốt), mục 2).

Trường hợp lỗi:

| Lỗi                     | HTTP Status | `code`      | `message`                  |
|-------------------------|-------------|-------------|----------------------------|
| Khoản nộp không tồn tại | `404`       | `NOT_FOUND` | `Không tìm thấy khoản nộp` |

### `GET /payments`

Lấy danh sách các khoản nộp.

Query parameter (tùy chọn):

- `periodId`: mã đợt thu
- `periodType`: loại đợt thu (`MONTHLY` hoặc `CAMPAIGN`, không phân biệt chữ hoa - chữ thường)
- `feeTypeId`: mã loại phí
- `feeTypeCalcMethod`: cách tính phí (`PER_M2`, `VOLUNTARY`, `PER_VEHICLE`, `IMPORTED`, không phân biệt chữ hoa - chữ thường; xem [bộ tính phí](../02-architecture.md#bộ-tính-phí-strategy))
- `paidFrom`: nộp từ thời điểm này (`yyyy-MM-ddTHH:mm:ss`, bao gồm đầu mút `>=`)
- `paidTo`: nộp đến thời điểm này (`yyyy-MM-ddTHH:mm:ss`, bao gồm đầu mút `<=`)
- `apartmentId`: căn hộ tương ứng với khoản nộp
- `status` *(planned — cần bổ sung cho `reporting`)*: trạng thái khoản nộp (`VALID` hoặc `CANCELLED`, không phân biệt chữ hoa - chữ thường; bỏ trống trả về cả hai). Để đối chiếu 1-1 với `GET /reports/payments` và `GET /reports/payments/export`, FE truyền `status=VALID`.
- `page`, `size`, `sort`: phân trang theo [04-api-conventions.md](../04-api-conventions.md#response-thành-công). Mặc
  định `page=0`, `size=20`, `sort=id,asc`; `size` tối đa 100. `sort` chỉ nhận `id`, `status`, `note`, `method`, `amount`, `paidAt`.

Lưu ý: nếu `paidFrom` và `paidTo` cùng được truyền và `paidFrom > paidTo` → *(planned)* trả `422 INVALID_DATE_RANGE` (`Thời điểm bắt đầu phải trước hoặc bằng thời điểm kết thúc`) để đồng nhất với `reporting` (hiện tại trả trang rỗng).

Response mẫu:

```json
{
  "content": [
    {}
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

Trong đó các phần tử của `content` có cấu trúc giống với `GET /payments/{id}`

### `GET /periods/{id}/notices`

Lấy dữ liệu thông báo thu tiền theo từng căn hộ trong một đợt thu đã phát hành, phục vụ FE dựng màn hình in thông báo từ
trình duyệt ([00-overview.md](../00-overview.md#các-điểm-cần-chốt), mục 2).

Query parameter (tùy chọn):

- `apartmentId`: mã căn hộ (lọc để in thông báo cho một căn cụ thể)
- `onlyUnpaid`: boolean, mặc định `true` (chỉ lấy các căn hộ còn khoản chưa nộp đủ; `false` trả về mọi căn có công nợ
  trong đợt)
- `page`, `size`, `sort`: phân trang theo [04-api-conventions.md](../04-api-conventions.md#response-thành-công). Mặc
  định `page=0`, `size=20`, `sort=apartmentId,asc`; `size` tối đa 100. `sort` chỉ nhận `apartmentId`.

Response mẫu (`200`, dạng phân trang):

```json
{
  "content": [
    {
      "collectionPeriod": {
        "id": 1,
        "name": "Thu phí tháng 12/2026",
        "type": "MONTHLY",
        "startDate": "2026-12-01",
        "endDate": "2026-12-31",
        "paymentDueDate": "2027-01-05",
        "status": "OPEN"
      },
      "apartment": {
        "id": 10,
        "code": "1203"
      },
      "householdId": 5,
      "recipient": {
        "fullName": "Nguyễn Văn A",
        "phone": "0900000001",
        "type": "HOUSEHOLD_HEAD"
      },
      "items": [
        {
          "obligationId": 101,
          "feeType": {
            "id": 1,
            "name": "Phí dịch vụ"
          },
          "unitPrice": 7000,
          "quantity": 75.50,
          "amountDue": 528500,
          "amountPaid": 0,
          "amountRemaining": 528500,
          "status": "UNPAID"
        }
      ],
      "totalAmountDue": 528500,
      "totalAmountPaid": 0,
      "totalAmountRemaining": 528500
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

Lưu ý về `recipient` ([ADR 0009](../decisions/0009-billing-by-apartment.md)): người nhận thông báo được xác định tại
thời điểm in — là chủ hộ đang ở (`type = "HOUSEHOLD_HEAD"`, `phone` lấy từ `apartment_owner` nếu chủ hộ đồng thời là chủ
sở hữu hiện tại của căn đó, ngược lại `null` vì `resident` không có cột SĐT) nếu căn hộ đang có hộ ở, hoặc chủ sở hữu
đại diện (`type = "PRIMARY_OWNER"`) nếu căn trống. Dữ liệu này lấy theo lô qua
`residence.api.ApartmentQueryService.getNoticeRecipients(ids)`.

Trường hợp lỗi:

| Lỗi                         | HTTP Status | `code`               | `message`                                                     |
|-----------------------------|-------------|----------------------|---------------------------------------------------------------|
| Đợt thu không tồn tại       | `404`       | `NOT_FOUND`          | `Không tìm thấy đợt thu phí với mã {id}`                      |
| Căn hộ không tồn tại        | `404`       | `NOT_FOUND`          | `Không tìm thấy căn hộ`                                       |
| Đợt thu chưa được phát hành | `409`       | `UNPUBLISHED_PERIOD` | `Không thể tạo thông báo thu tiền cho đợt thu chưa phát hành` |

### `POST /payments/{id}/cancel`

Hủy khoản nộp.

Request body:

```json
{
  "reason": "..."
  // lý do hủy khoản nộp (không được để trống)
}
```

Response: `204` nếu thành công

Trường hợp lỗi:

| Lỗi                                                       | HTTP Status | `code`              | `message`                                       |
|-----------------------------------------------------------|-------------|---------------------|-------------------------------------------------|
| Khoản nộp không tồn tại                                   | `404`       | `NOT_FOUND`         | `Không tìm thấy khoản nộp`                      |
| Khoản nộp nằm trong đợt thu đã kết thúc nên không thể hủy | `409`       | `PERIOD_CLOSED`     | `Không thể hủy khoản nộp trong đợt thu đã chốt` |
| Khoản nộp đã bị hủy trước đó                              | `409`       | `PAYMENT_CANCELLED` | `Không thể hủy khoản nộp đã bị hủy`             |


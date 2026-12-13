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


| Cột                | Kiểu           | Ràng buộc                      | Ý nghĩa                             | Ghi chú                                                                                                                      |
| ------------------ | -------------- | ------------------------------ | ----------------------------------- | ---------------------------------------------------------------------------------------------------------------------------- |
| `id`               | `BIGINT`       | `PRIMARY KEY`                  | Định danh đợt thu phí               |                                                                                                                              |
| `name`             | `VARCHAR(255)` | `NOT NULL`                     | Tên đợt thu phí                     | Ví dụ: Thu tiền điện tháng 12/2026, Thu phí ủng hộ quỹ vì người nghèo,...                                                    |
| `type`             | `VARCHAR(20)`  | `MONTHLY \| CAMPAIGN`          | Loại đợt thu                        | `MONTHLY`: thu theo từng tháng<br>`CAMPAIGN`: thu theo chiến dịch đóng góp                                                   |
| `start_date`       | `DATE`         |                                | Ngày bắt đầu tính phí cho đợt thu   |                                                                                                                              |
| `end_date`         | `DATE`         | `end_date > start_date`        | Ngày kết thúc tính phí cho đợt thu. |                                                                                                                              |
| `payment_due_date` | `DATE`         | `payment_due_date >= end_date` | Hạn nộp phí                         |                                                                                                                              |
| `status`           | `VARCHAR(10)`  | `DRAFT\|OPEN\|CLOSED`          | Trạng thái đợt thu                  | `DRAFT`: đợt thu đang được lên kế hoạch, chưa được triển khai<br>`OPEN`: đang trong đợt thu<br>`CLOSED`: đợt thu đã kết thúc |

### `period_fee`

Biểu diễn mối quan hệ giữa đợt thu phí và khoản phí, đóng vai trò như join table giữa hai bảng `fee_type` và `collection_period`.


| Cột                   | Kiểu     | Ràng buộc                                                                                   | Ý nghĩa                        | Ghi chú |
| --------------------- | -------- | ------------------------------------------------------------------------------------------- | ------------------------------ | ------- |
| `period_id`           | `BIGINT` | Khóa ngoại tham chiếu đến cột `id` của bảng `collection_period`, là một phần của khóa chính | Mã đợt thu                     |         |
| `fee_type_id`         | `BIGINT` | Khóa ngoại tham chiếu đến cột `id` của bảng `fee_type`, là phần còn lại của khóa chính      | Mã loại phí                    |         |
| `override_unit_price` | `BIGINT` | `>=0`                                                                                       | Đơn giá dành riêng cho đợt này |         |



## Quy tắc nghiệp vụ

1. Đơn giá cấu hình được, không hard-code (đề: phí dịch vụ 2.500–16.500 đ/m², phí quản lý từ 7.000 đ/m²).
2. `period_fee.unit_price_override` có giá trị khởi tạo mặc định là `fee_type.unit_price` và có độ ưu tiên hơn `fee_type.unit_price` cho đợt đó.
3. Quy tắc cập nhật đợt thu:
	- `DRAFT` sửa được gần như toàn bộ trường trừ `status`
	- `OPEN` (đã phát hành) không sửa danh sách phí và đơn giá, không sửa thời gian bắt đầu và kết thúc, có thể sửa tên và hạn nộp 
	- `CLOSED` chỉ đọc, không cho phép chỉnh sửa 
4. Đổi đơn giá loại phí chỉ ảnh hưởng các đợt phát hành **sau** đó.
5. Không xóa loại phí đã dùng trong đợt thu — chỉ ngưng (`active = false`).
6. Phí `VOLUNTARY` không sinh công nợ khi phát hành.
7. Các loại phí đã được gán cho một đợt thu phí nào đó sẽ không được phép thay đổi cách tính phí.


## API

Path tính từ `/api`. Role: ghi = ADMIN, ACCOUNTANT; đọc = tất cả.

| Method | Path                 | Trạng thái     | Thay cho API cũ                                  |
| ------ | -------------------- | -------------- | ------------------------------------------------ |
| GET    | `/fee-types`         | 🟢 implemented | FE `GET /api/fee-units` (chưa từng có ở backend) |
| POST   | `/fee-types`         | 🟢 implemented | —                                                |
| PATCH  | `/fee-types/{id}`    | 🟢 implemented | —                                                |
| GET    | `/periods`           | 🟢 implemented | —                                                |
| GET    | `/periods/{id}`      | 🟢 implemented | —                                                |
| GET    | `/periods/{id}/fees` | 🟢 implemented | —                                                |
| POST   | `/periods`           | 🟢 implemented | —                                                |
| PATCH  | `/periods/{id}`      | 🟢 implemented | —                                                |
| PATCH  | `/periods/{id}/fees` | 🟢 implemented |                                                  |

Phát hành đợt thu (`POST /periods/{id}/publish`) do `billing` xử lý — xem
[billing.md](billing.md#api-nháp).


### `GET /fee-types`
Lấy danh sách tất cả các loại phí

Query parameter (tùy chọn):
- `active`: trạng thái của loại phí
- `calcMethod`: cách tính
- `name`: xâu con trong tên loại phí

Ví dụ: 
- `GET /fee-types?active=true` chỉ trả về các khoản phí đang hoạt động.
- `GET /fee-types?calcMethod=PER_VEHICLE` trả về các khoản phí tính theo số lượng phương tiện.
- `GET /fee-types?name=abc` trả về các khoản phí có tên gồm xâu `"abc"`, không phân biệt chữ hoa - chữ thường.

Response mẫu
```json
[
	{
		"id": 1,
		"name": "Phí gửi xe", // tên loại phí
		"unitPrice": 7000,    // đơn giá
		"calcMethod": "PER_VEHICLE", // cách thức tính, map thành xâu tiếng Việt trong front-end
		"isActive": true // trạng thái hoạt động 
	},
	{
		//...
	}
]
```

Nếu không có loại phí phù hợp, trả về danh sách rỗng.
### `GET /fee-types/{id}`

Lấy thông tin loại phí có mã định danh là `id`.

Response mẫu trong trường hợp thành công:
```json
{
	"id": 1, // trùng với id trong URL
	"name": "", // tên loại phí
	"unitPrice": 7000, // đơn giá
	"calcMethod": "PER_VEHICLE" // cách thức tính phí 
}
```
Các trường hợp lỗi:


| Lỗi                       | HTTP Status | `code`      | `message`                 |
| ------------------------- | ----------- | ----------- | ------------------------- |
| Mã loại phí không tồn tại | `404`       | `NOT_FOUND` | `Không tìm thấy loại phí` |


### `POST /fee-types`
Thêm loại phí mới

Request:
```json
{
	"name": "", // tên loại phí mới
	"unitPrice": 10000, // đơn giá ban đầu cho loại phí mới
	"calcMethod": "PER_M2", // cách thức tính cho loại phí mới
}
```

Response:
- Trường hợp tạo loại phí thành công, trả về response với status code `201` và các thông tin về khoản phí vừa tạo

```json
{
	"id": 2, // mã loại phí
	"name": "", // tên loại phí
	"unitPrice": 10000,
	"calcMethod": "PER_M2",
	"isActive": true
}
```

- Các trường hợp lỗi 

| Lỗi                                    | HTTP status | `code`            | `message`                  |
| -------------------------------------- | ----------- | ----------------- | -------------------------- |
| Tên loại phí đã tồn tại trong hệ thống | `409`       | `FEE_TYPE_EXISTS` | `Tên loại phí đã tồn tại.` |

### `PATCH /fee-types/{id}`

Chỉnh sửa các thông tin về loại phí có định danh `id`.
Request body giống với `POST /fee-types`, nhưng các trường đều là tùy chọn.
Response body trong trường hợp thành công giống với `POST /fee-types`.
Danh sách trường hợp lỗi là tổng hợp các trường hợp lỗi của `GET /fee-types/{id}` và `POST /fee-types`

Trường hợp lỗi bổ sung:

| Lỗi                                                                   | HTTP status | `code`          | `message`                                                       |
| --------------------------------------------------------------------- | ----------- | --------------- | --------------------------------------------------------------- |
| Cập nhật `calc_method` cho khoản phí đã nằm trong đợt thu phí nào đó. | `422`       | `USED_FEE_TYPE` | `Không thể thay đổi cách tính phí cho loại phí đã được sử dụng` |


### `GET /periods/{id}`
Lấy thông tin đợt thu phí có định danh `id`

Response:
```json
{
	"id": 1, // mã đợt thu
	"name": "...", // tên đợt thu
	"type": "...", // loại đợt thu
	"startDate": "...", // ngày bắt đầu đợt thu, định dạng yyyy-mm-dd
	"endDate": "...", // ngày kết thúc đợt thu, định dang yyyy-mm-dd
	"paymentDueDate": "...", // hạn nộp, định dạng yyyy-mm-dd
	"status": "...", // trạng thái đợt thu
}
```

### `GET /periods/{id}/fees`
Lấy thông tin các loại phí trong đợt thu

Response: danh sách các loại phí có trong đợt thu, cấu trúc giống `GET /fee-types`


### `GET /periods`
Trả về danh sách tất cả các đợt thu phí.

Query parameter:
- `type`: loại đợt thu (`monthly` hoặc `campaign`)
- `status`: trạng thái đợt thu (`draft`, `open` hoặc `closed`)

Response: Nếu tìm thấy, trả về danh sách các đợt thu phí hoặc danh sách rỗng.

### `POST /periods`
Tạo đợt thu phí mới

Request body:
```json
{
	"name": "...", // tên đợt thu
	"type": "...", // loại đợt thu
	"startDate": "...", // ngày bắt đầu đợt thu theo định dạng yyyy-mm-dd
	"endDate": "...", // ngày kết thúc đợt thu, định dang yyyy-mm-dd
	"paymentDueDate": "...", // hạn nộp, định dạng yyyy-mm-dd
}
```

Response:
Nếu tạo thành công, status `201` và URI của đợt thu ở trường `Location` trong header.

Trường hợp lỗi:

| Lỗi                                                                             | HTTP Status | `code`               | `message`                                                     |
| ------------------------------------------------------------------------------- | ----------- | -------------------- | ------------------------------------------------------------- |
| Lỗi dữ liệu: ngày kết thúc đợt thu ở trước hoặc trùng với ngày bắt đầu đợt thu. | `422`       | `INVALID_DATE_RANGE` | `Ngày kết thúc đợt thu phải sau ngày bắt đầu đợt thu`         |
| Lỗi dữ liệu: hạn nộp phí ở trước ngày kết thúc đợt thu                          | `422`       | `INVALID_DUE_DATE`   | `Hạn nộp phi phải ở sau hoặc trùng với ngày kết thúc đợt thu` |



### `PATCH /periods/{id}`
Chỉnh sửa thông tin đợt thu phí.

Request body có thể gồm một hoặc nhiều trường trong các trường sau:
- `name`
- `type`
- `startDate`
- `endDate`
- `paymentDueDate`

Response thành công: `200` với body là thông tin đợt thu phí đã được cập nhật
Trường hợp lỗi:

| Lỗi                                                            | HTTP Status | `code`               | `message`                                 |
| -------------------------------------------------------------- | ----------- | -------------------- | ----------------------------------------- |
| Đợt thu không tồn tại                                          | `404`       | `NOT_FOUND`          | `Không tìm thấy đợt thu`                  |
| Đợt thu đã đóng, không thể chỉnh sửa                           | `409`       | `PERIOD_CLOSED`      | `Đượt thu đã đóng, không thể chỉnh sửa`   |
| Không thể chỉnh sửa trường nào đó do vi phạm quy tắc nghiệp vụ | `422`       | `UNMODIFIABLE_FIELD` | `Không thể chỉnh sửa thuộc tính đợt thu.` |


### `PATCH /periods/{id}/fees`

Chỉnh sửa các khoản phí cho đợt thu phí

Request body:
```json
{
	"fees": [
		{
			"feeTypeId": 0, // mã loại phí
			"overrideUnitPrice": 0, // đơn giá cho đợt này
			"action": "" // update / delete (mặc định là update)
		}
	]
}
```

`action` chi phối hành vi chỉnh sửa khoản phí:
- `update`: thêm hoặc chỉnh sửa khoản phí (giá trị mặc định nếu không có trường này)
	- Nếu khoản phí với mã `feeTypeId` đã nằm trong đợt thu, chỉnh sửa `override_unit_price` ứng với `overrideUnitPrice`
	- Nếu chưa có, thêm vào đợt thu với `override_unit_price`
- `delete`: xóa loại phí với mã `feeTypeId` đã nằm trong đợt thu. Nếu loại phí đó tồn tại nhưng không nằm trong đợt thu, bỏ qua.
- Các giá trị `action` còn lại nếu xuất hiện, báo lỗi.

Nếu trong danh sách có nhiều phần tử cùng `feeTypeId`, phần tử sau cùng sẽ được áp dụng.

Response: Nếu thành công cập nhật TẤT CẢ các khoản phí có id trong `fees`, trả về `200` cùng body là danh sách các loại phí hiện tại của đợt thu.

Các trường hợp lỗi:

| Lỗi                                                | HTTP status | `code`              | `message`                                                    |
| -------------------------------------------------- | ----------- | ------------------- | ------------------------------------------------------------ |
| Đợt thu phí không tồn tại                          | `404`       | `NOT_FOUND`         | `Không tìm thấy đợt thu phí với mã {id}`                     |
| Loại phí không tồn tại                             | `404`       | `NOT_FOUND`         | `Không tìm thấy loại phí với mã {id}`                        |
| Đợt thu đã phát hành/đã đóng, không được chỉnh sửa | `409`       | `PERIOD_PUBLISHED`  | `Không thể chỉnh sửa đợt thu phí đã phát hành hoặc đã đóng`. |
| Loại phí đã ngừng hoạt động/không thu nữa          | `422`       | `INACTIVE_FEE_TYPE` | `Không thể thêm loại phí với mã {id} do đã ngừng thu`        |
| Giá trị `action` không hợp lệ                      | `400`       | `VALIDATION_ERROR`  | `Giá trị không hợp lệ`                                       |

# Module fee

> Trạng thái: Nháp · Phụ trách: Lượng · Package: `com.bluemoon.fee`

## Trách nhiệm

- Danh mục loại phí: tên, cách tính, đơn giá. Phí bắt buộc hay tự nguyện suy ra từ `calc_method` (`VOLUNTARY` là tự nguyện), không có cột riêng.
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
| `unit_price_override` | `BIGINT` | `NOT NULL`, `>=0`                                                                           | Đơn giá dành riêng cho đợt này | API gọi trường này là `overrideUnitPrice` (request) và `unitPrice` (response của `/periods/{id}/fees`) |



## Quy tắc nghiệp vụ

1. Đơn giá cấu hình được, không hard-code (đề: phí dịch vụ 2.500–16.500 đ/m², phí quản lý từ 7.000 đ/m²).
2. `period_fee.unit_price_override` có giá trị khởi tạo mặc định là `fee_type.unit_price` và có độ ưu tiên hơn `fee_type.unit_price` cho đợt đó.
3. Quy tắc cập nhật đợt thu:
	- `DRAFT` sửa được gần như toàn bộ trường trừ `status`
	- `OPEN` (đã phát hành) không sửa danh sách phí và đơn giá, không sửa thời gian bắt đầu và kết thúc, có thể sửa tên và hạn nộp 
	- `CLOSED` chỉ đọc, không cho phép chỉnh sửa 
4. Đơn giá được chép từ `fee_type.unit_price` sang `period_fee.unit_price_override` **lúc thêm loại phí vào đợt**. Đổi đơn giá loại phí chỉ ảnh hưởng các lần thêm vào đợt **sau** đó; đợt `DRAFT` đã gắn loại phí từ trước vẫn giữ giá cũ (sửa bằng `PATCH /periods/{id}/fees`).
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
[billing.md](billing.md#api).

Lỗi dữ liệu đầu vào (thiếu trường bắt buộc, sai kiểu, enum không hợp lệ, có trường ngoài contract,
`sort` theo trường không cho phép) trả `400 VALIDATION_ERROR` như
[04-api-conventions.md](../04-api-conventions.md#response-lỗi); các bảng lỗi bên dưới chỉ liệt kê lỗi nghiệp vụ.


### `GET /fee-types`
Lấy danh sách loại phí, **có phân trang**.

Query parameter (tùy chọn):
- `active`: trạng thái của loại phí
- `calcMethod`: cách tính
- `name`: xâu con trong tên loại phí
- `page`, `size`, `sort`: phân trang theo [04-api-conventions.md](../04-api-conventions.md#response-thành-công). Mặc định `page=0`, `size=20`, `sort=id,asc`; `size` tối đa 100. `sort` chỉ nhận `id`, `name`, `unitPrice`, `calcMethod`, `active`.

Ví dụ: 
- `GET /fee-types?active=true` chỉ trả về các khoản phí đang hoạt động.
- `GET /fee-types?calcMethod=PER_VEHICLE` trả về các khoản phí tính theo số lượng phương tiện.
- `GET /fee-types?name=abc` trả về các khoản phí có tên gồm xâu `"abc"`, không phân biệt chữ hoa - chữ thường.

Response mẫu
```json
{
	"content": [
		{
			"id": 1,
			"name": "Phí gửi xe", // tên loại phí
			"unitPrice": 7000,    // đơn giá
			"calcMethod": "PER_VEHICLE", // cách thức tính, map thành xâu tiếng Việt trong front-end
			"isActive": true // trạng thái hoạt động 
		}
	],
	"page": 0,
	"size": 20,
	"totalElements": 1,
	"totalPages": 1
}
```

Nếu không có loại phí phù hợp, `content` là danh sách rỗng.
### `GET /fee-types/{id}`

Lấy thông tin loại phí có mã định danh là `id`.

Response mẫu trong trường hợp thành công:
```json
{
	"id": 1, // trùng với id trong URL
	"name": "", // tên loại phí
	"unitPrice": 7000, // đơn giá
	"calcMethod": "PER_VEHICLE", // cách thức tính phí 
	"isActive": true // trạng thái hoạt động
}
```
Các trường hợp lỗi:


| Lỗi                       | HTTP Status | `code`      | `message`                             |
| ------------------------- | ----------- | ----------- | ------------------------------------- |
| Mã loại phí không tồn tại | `404`       | `NOT_FOUND` | `Không tìm thấy loại phí với mã {id}` |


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
| Tên loại phí đã tồn tại trong hệ thống | `409`       | `FEE_TYPE_EXISTS` | `Tên loại phí đã tồn tại` |

Tên loại phí được trim, so trùng không phân biệt chữ hoa - chữ thường.

### `PATCH /fee-types/{id}`

Chỉnh sửa các thông tin về loại phí có định danh `id`.
Request body giống với `POST /fee-types`, nhưng các trường đều là tùy chọn; trường bỏ trống giữ nguyên giá trị cũ.
Có thêm trường `isActive` (boolean) để ngưng hoặc mở lại loại phí (quy tắc 5):

```json
{
	"isActive": false
}
```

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

Trường hợp lỗi:

| Lỗi                   | HTTP Status | `code`      | `message`                                |
| --------------------- | ----------- | ----------- | ---------------------------------------- |
| Đợt thu không tồn tại | `404`       | `NOT_FOUND` | `Không tìm thấy đợt thu phí với mã {id}` |

### `GET /periods/{id}/fees`
Lấy thông tin các loại phí trong đợt thu. **Không phân trang** (số loại phí trong một đợt nhỏ).

Response: mảng, mỗi phần tử có cùng trường với một phần tử của `GET /fee-types`, riêng `unitPrice` là **đơn giá của đợt này** (`period_fee.unit_price_override`), không phải đơn giá mặc định của loại phí.

```json
[
	{
		"id": 1, // mã loại phí
		"name": "Phí dịch vụ",
		"unitPrice": 16500, // đơn giá áp dụng cho đợt này
		"calcMethod": "PER_M2",
		"isActive": true
	}
]
```

Trường hợp lỗi:

| Lỗi                   | HTTP Status | `code`      | `message`                                |
| --------------------- | ----------- | ----------- | ---------------------------------------- |
| Đợt thu không tồn tại | `404`       | `NOT_FOUND` | `Không tìm thấy đợt thu phí với mã {id}` |


### `GET /periods`
Trả về danh sách đợt thu phí, **có phân trang**.

Query parameter (tùy chọn):
- `type`: loại đợt thu (`MONTHLY` hoặc `CAMPAIGN`, không phân biệt chữ hoa - chữ thường)
- `status`: trạng thái đợt thu (`DRAFT`, `OPEN` hoặc `CLOSED`, không phân biệt chữ hoa - chữ thường)
- `page`, `size`, `sort`: như `GET /fee-types`. Mặc định `sort=id,asc`; `sort` chỉ nhận `id`, `name`, `type`, `startDate`, `endDate`, `paymentDueDate`, `status`.

Response: cùng dạng phân trang với `GET /fee-types`, mỗi phần tử trong `content` giống response của `GET /periods/{id}`. Không có đợt phù hợp thì `content` rỗng.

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
Nếu tạo thành công, status `201`, URI của đợt thu ở header `Location`, body giống response của `GET /periods/{id}` với `status = DRAFT`.

Trường hợp lỗi:

| Lỗi                                                                             | HTTP Status | `code`               | `message`                                                     |
| ------------------------------------------------------------------------------- | ----------- | -------------------- | ------------------------------------------------------------- |
| Lỗi dữ liệu: ngày kết thúc đợt thu ở trước hoặc trùng với ngày bắt đầu đợt thu. | `422`       | `INVALID_DATE_RANGE` | `Ngày kết thúc đợt thu phải sau ngày bắt đầu đợt thu`         |
| Lỗi dữ liệu: hạn nộp phí ở trước ngày kết thúc đợt thu                          | `422`       | `INVALID_DUE_DATE`   | `Hạn nộp phí phải ở sau hoặc trùng với ngày kết thúc đợt thu` |



### `PATCH /periods/{id}`
Chỉnh sửa thông tin đợt thu phí.

Request body có thể gồm một hoặc nhiều trường trong các trường sau:
- `name`
- `type`
- `startDate`
- `endDate`
- `paymentDueDate`

Trường bỏ trống giữ nguyên giá trị cũ. Không sửa được `status` qua endpoint này (gửi `status` bị coi là trường ngoài contract, trả `400 VALIDATION_ERROR`); đổi trạng thái đi qua phát hành/đóng đợt ở `billing`.
Với đợt `OPEN`, gửi `type`/`startDate`/`endDate` **trùng** giá trị hiện tại vẫn được chấp nhận; chỉ khi đổi giá trị mới báo `UNMODIFIABLE_FIELD`.
Kiểm tra ngày (`INVALID_DATE_RANGE`, `INVALID_DUE_DATE`) áp lên giá trị sau khi ghép trường mới với trường cũ.

Response thành công: `200` với body là thông tin đợt thu phí đã được cập nhật
Trường hợp lỗi:

| Lỗi                                                            | HTTP Status | `code`               | `message`                                                     |
| -------------------------------------------------------------- | ----------- | -------------------- | ------------------------------------------------------------- |
| Đợt thu không tồn tại                                          | `404`       | `NOT_FOUND`          | `Không tìm thấy đợt thu phí với mã {id}`                      |
| Đợt thu đã đóng, không thể chỉnh sửa                           | `409`       | `PERIOD_CLOSED`      | `Đợt thu đã đóng, không thể chỉnh sửa`                        |
| Đợt `OPEN`: đổi `type`, `startDate` hoặc `endDate`             | `422`       | `UNMODIFIABLE_FIELD` | `Không thể chỉnh sửa thuộc tính đợt thu`                      |
| Ngày kết thúc ở trước hoặc trùng ngày bắt đầu                  | `422`       | `INVALID_DATE_RANGE` | `Ngày kết thúc đợt thu phải sau ngày bắt đầu đợt thu`         |
| Hạn nộp ở trước ngày kết thúc                                  | `422`       | `INVALID_DUE_DATE`   | `Hạn nộp phí phải ở sau hoặc trùng với ngày kết thúc đợt thu` |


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

`action` chi phối hành vi chỉnh sửa khoản phí (không phân biệt chữ hoa - chữ thường):
- `update`: thêm hoặc chỉnh sửa khoản phí (giá trị mặc định nếu không có trường này)
	- Nếu khoản phí với mã `feeTypeId` đã nằm trong đợt thu: có `overrideUnitPrice` thì đổi `unit_price_override` sang giá trị đó, không có thì giữ nguyên.
	- Nếu chưa có: thêm vào đợt thu với đơn giá `overrideUnitPrice`, không có thì lấy `fee_type.unit_price` hiện tại. Loại phí đã ngừng (`active = false`) thì báo `INACTIVE_FEE_TYPE`.
- `delete`: xóa loại phí với mã `feeTypeId` khỏi đợt thu; `overrideUnitPrice` bị bỏ qua. Nếu loại phí đó tồn tại nhưng không nằm trong đợt thu, bỏ qua; nếu `feeTypeId` không tồn tại thì vẫn báo `404`.
- Các giá trị `action` còn lại nếu xuất hiện, báo lỗi.

Các phần tử được xử lý **lần lượt theo thứ tự** trong `fees`, nên nhiều phần tử cùng `feeTypeId` thì phần tử sau áp lên kết quả của phần tử trước (vd `delete` rồi `update` là gỡ ra rồi thêm lại với đơn giá mới).
Request được áp dụng **toàn bộ hoặc không gì cả**: một phần tử lỗi thì không thay đổi nào được lưu.

Response: Nếu thành công, trả về `200` cùng body là danh sách các loại phí hiện tại của đợt thu (cùng dạng `GET /periods/{id}/fees`).

Các trường hợp lỗi:

| Lỗi                                                | HTTP status | `code`              | `message`                                                    |
| -------------------------------------------------- | ----------- | ------------------- | ------------------------------------------------------------ |
| Đợt thu phí không tồn tại                          | `404`       | `NOT_FOUND`         | `Không tìm thấy đợt thu phí với mã {id}`                     |
| Loại phí không tồn tại                             | `404`       | `NOT_FOUND`         | `Không tìm thấy loại phí với mã {id}`                        |
| Đợt thu đã phát hành/đã đóng, không được chỉnh sửa | `409`       | `PERIOD_PUBLISHED`  | `Không thể chỉnh sửa đợt thu phí đã phát hành hoặc đã đóng`  |
| Thêm mới loại phí đã ngừng hoạt động/không thu nữa | `422`       | `INACTIVE_FEE_TYPE` | `Không thể thêm loại phí với mã {id} do đã ngừng thu`        |
| Giá trị `action` không hợp lệ                      | `400`       | `VALIDATION_ERROR`  | `Dữ liệu không hợp lệ`                                       |

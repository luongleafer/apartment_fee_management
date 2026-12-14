# Module reporting

> Trạng thái: Nháp · Phụ trách: Lượng · Package: `com.bluemoon.reporting`

## Trách nhiệm

- Tra cứu, tìm kiếm tổng hợp.
- Thống kê các khoản thu: phải thu / đã thu / còn nợ theo đợt, theo loại phí.
- Thống kê các khoản đóng góp: tổng tiền, số căn hộ đã có khoản nộp, chi tiết theo căn hộ (luồng 4 của đề).
- Danh sách hộ/căn hộ còn nợ, quá hạn.
- Xuất Excel.

**Chỉ đọc.** Được query trực tiếp nhiều bảng của module khác, không ghi dữ liệu
([02-architecture.md](../02-architecture.md#quy-tắc-phụ-thuộc-giữa-module)).

## API

Path tính từ `/api`. Role: tất cả.

| Method | Path                          | Trạng thái | Thay cho API cũ |
| ------ | ----------------------------- | ---------- | --------------- |
| GET    | `/reports/summary`            | 🟡 planned | — (dashboard)   |
| GET    | `/reports/obligations/export` | 🟡 planned |                 |
| GET    | `/reports/payments/export`    | 🟡 planned |                 |
| GET    | `/reports/obligations`        | 🟡 planned |                 |
| GET    | `/reports/payments`           | 🟡 planned |                 |




### `GET /reports/summary`

Thống kê tổng hợp về đợt thu, loại phí.

Response mẫu:
```json
{
	"periods": { // thống kê các đợt thu
		"total": 0, // tổng số đợt
		"closed": 0, // số đợt đã đóng
		"opened": 0, // số đợt đã phát hành
		"draft": 0, // số đợt chưa phát hành
	},
	"obligations":{ // thống kê công nợ
		"total": 0, // tổng số công nợ
		"unpaid": 0, // số công nợ chưa trả
		"partial": 0, // số công nợ đang được trả một phần
		"paid": 0, // số công nợ đã hoàn thành 
	},
	"payment": { // thống kê khoản nộp
		"number": 0, // số khoản nộp hợp lệ
		"totalAmount": 0, // tổng số tiền đã nộp
		"cancelledPaymentsNumber": 0, // số khoản nộp bị hủy
	}
}
```


### `GET /reports/obligations`

Thống kê dữ liệu về công nợ theo đợt thu hoặc loại phí.
Endpoint này chỉ trả về dữ liệu thống kê tổng hợp, nếu cần thông tin chi tiết gọi đến `GET /api/obligations`

Query parameter giống `GET /api/obligations`

Response: 
```json
{
	"totalNumber": 0, // tổng số công nợ
	"paidNumber": 0, // số công nợ đã đóng hết
	"partialNumber": 0, // số công nợ chưa đóng hết
	"unpaidNumber": 0, // số công nợ chưa đóng
}
```

### `GET /reports/obligations/export`
Xuất dữ liệu (Excel) về công nợ theo đợt thu hoặc loại phí

### `GET /reports/payments`
Thống kê dữ liệu về khoản nộp
Endpoint này chỉ trả về dữ liệu thống kê tổng hợp, nếu cần thông tin chi tiết gọi đến `GET /api/payments`
Query parameter giống `GET /api/payments`

Response:
```json
{
	"numberOfPaidApartment": 0, // số căn hộ đã nộp
	"totalAmount": 0, // tổng nộp
}
```

### `GET /reports/payments/export`

Xuất dữ liệu về khoản nộp theo từng căn hộ/hộ dân
Front-end gọi `GET /api/payments` để hiển thị dữ liệu, endpoint này phục vụ mục đích xuất file Excel
Query parameter giống `GET /api/payments`

Response: File Excel tổng hợp khoản nộp theo từng căn hộ, lọc theo query parameter. Ở cuối ghi tổng số căn hộ đã nộp, tổng số tiền nộp.
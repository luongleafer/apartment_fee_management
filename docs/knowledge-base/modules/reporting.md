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

| Method | Path                                     | Trạng thái | Thay cho API cũ                                        |
| ------ | ---------------------------------------- | ---------- | ------------------------------------------------------ |
| GET    | `/reports/summary`                       | 🟡 planned | — (dashboard)                                          |
| GET    | `/reports/periods/{id}`                  | 🟡 planned | —                                                      |
| GET    | `/reports/periods/{id}/export`           | 🟡 planned | `GET /api/admin/export/bills` (chưa từng có ở backend) |
| GET    | `/reports/periods/{pid}/fee-types/{fid}` | 🟡 planned |                                                        |
| GET    | `/reports/debtors`                       | 🟡 planned | —                                                      |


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

### `GET /reports/periods/{id}`

Thống kê tất cả khoản nộp trong một đợt thu nhất định

Response
`
```json
[
	{
		"feeType": { // thông tin loại phí
			"id": 0, // mã loại phí
			"name": "...", // tên loại phí
			"calcMethod": "..." // cách tính phí
		},
		"numberOfApartments": 0, // số căn hộ có loại phí này
		"numberOfPaidApartments": 0, // số căn hộ đã nộp loại phí đó
		"paidAmount": 0, // tổng lượng tiền đã thu
	},
	{/*...*/}, // ...
]
```

### `GET /reports/payments`

Thống kê các khoản nộp của các hộ dân

Query parameter (tùy chọn):
- `periodId`: mã đợt thu
- `periodType`: loại đợt thu (`monthly` hoặc `campaign`)
- `feeTypeId`: mã loại phí
- `feeTypeCalcMethod`: cách tính phí ([[02-architecture#Bộ tính phí (Strategy)| bộ tính phí]])
- `paidFrom`: nộp sau thời điểm này 
- `paidTo`: nộp trước thời điểm này
- `apartmentId`: căn hộ tương ứng với khoản nộp

Response
```json
{
	"totalPaidAmount": 0, // tổng lượng tiền
	"numberOfPaidApartments": 0, // số căn (khác nhau) có khoản nộp
	"payments": [
		{
			// ...
		} 
	]
}
```

Các đối tượng trong danh sách `payments` có cấu trúc giống với response của `GET /payments/{id}`.
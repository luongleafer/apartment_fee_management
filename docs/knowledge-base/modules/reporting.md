# Module reporting

> Trạng thái: Nháp · Phụ trách: Lượng · Package: `com.bluemoon.reporting`

## Trách nhiệm

- Tra cứu, tìm kiếm tổng hợp.
- Thống kê các khoản thu: phải thu / đã thu / còn nợ, số lượng theo trạng thái và quá hạn theo đợt, theo loại phí.
- Thống kê các khoản đóng góp: tổng tiền, số căn hộ đã có khoản nộp / tổng số căn hộ, danh sách chi tiết các khoản nộp hợp lệ (luồng 4 của đề, [ADR 0009](../decisions/0009-billing-by-apartment.md)).
- Thống kê và xuất danh sách công nợ còn nợ, quá hạn.
- Xuất Excel (`.xlsx`).

**Chỉ đọc.** Được query trực tiếp nhiều bảng của module khác (`fee`, `billing`, `residence`, `identity`), không ghi dữ liệu
([02-architecture.md](../02-architecture.md#quy-tắc-phụ-thuộc-giữa-module)).

## Quy tắc nghiệp vụ

1. **Chỉ tính khoản nộp hợp lệ (`VALID`):** mọi số liệu tổng tiền (`totalAmount`, `mandatoryAmount`, `voluntaryAmount`), số căn hộ đã nộp (`paidApartmentCount`) và file xuất Excel khoản nộp chỉ tính các bản ghi `payment` có `status = VALID`. Khoản nộp đã hủy (`CANCELLED`) bị loại trừ; riêng `GET /reports/summary` đếm riêng `payments.cancelledCount` để Ban quản trị theo dõi.
2. **Thống kê theo căn hộ ([ADR 0009](../decisions/0009-billing-by-apartment.md)):**
   - `paidApartmentCount` đếm số `apartment_id` phân biệt có ít nhất một khoản nộp `VALID` thỏa bộ lọc (một căn nộp nhiều lần chỉ đếm `1`; căn trống có khoản nộp vẫn được tính).
   - `totalApartments` là tổng số căn hộ hiện có trong bảng `apartment` (bao gồm cả căn trống), dùng làm mẫu số cho tỷ lệ tham gia đóng góp (UC16).
3. **Định nghĩa công nợ còn nợ và quá hạn:**
   - **Còn nợ:** công nợ có `amount_paid < amount_due` (trạng thái `UNPAID` hoặc `PARTIAL`).
   - **Quá hạn (`overdue`):** công nợ còn nợ (`amount_paid < amount_due`) thuộc đợt thu có `collection_period.payment_due_date < hôm nay` (theo ngày giờ Việt Nam từ bean `Clock`) và đợt thu không ở trạng thái `DRAFT`.
   - Số tiền còn nợ của mỗi công nợ là `amountRemaining = amountDue - amountPaid` (số nguyên VND, `>= 0`).
4. **Dữ liệu rỗng và bộ lọc không khớp:** truyền `periodId`, `feeTypeId`, `apartmentId` không tồn tại hoặc bộ lọc xung đột (vd `periodType = CAMPAIGN` kèm `periodId` của đợt `MONTHLY`) không báo `404` mà trả `200` với các giá trị tổng hợp bằng `0` (nhất quán với `GET /obligations` và `GET /payments` trả trang rỗng).
5. **Xuất Excel:**
   - Tuân theo [04-api-conventions.md](../04-api-conventions.md#đặt-tên-endpoint): query `format` tùy chọn, chỉ chấp nhận `xlsx` (không phân biệt hoa thường; bỏ trống mặc định `xlsx`; giá trị khác trả `400 VALIDATION_ERROR` với `errors[].field = "format"`).
   - Endpoint xuất Excel khai báo `produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"`, trả header `Content-Disposition: attachment; filename="<prefix>_yyyyMMdd_HHmmss.xlsx"` (sinh qua `ExcelExportUtil`, giờ Việt Nam từ `Clock`). Lỗi vẫn trả `Content-Type: application/json` theo [04-api-conventions.md](../04-api-conventions.md#mã-http-và-mã-lỗi).
   - **Không phân trang:** luôn xuất toàn bộ dòng thỏa bộ lọc. Khi không có dòng nào khớp, vẫn trả `200` với file Excel gồm tiêu đề, dòng header và dòng tổng kết bằng `0`.

## API

Quy ước chung: [04-api-conventions.md](../04-api-conventions.md). Path tính từ `/api`. Role: tất cả (`ADMIN`, `ACCOUNTANT`, `STAFF`).

| Method | Path                          | Trạng thái     | Thay cho API cũ |
| ------ | ----------------------------- | -------------- | --------------- |
| GET    | `/reports/summary`            | 🟢 implemented | — (dashboard)   |
| GET    | `/reports/obligations`        | 🟢 implemented | —               |
| GET    | `/reports/obligations/export` | 🟢 implemented | —               |
| GET    | `/reports/payments`           | 🟢 implemented | —               |
| GET    | `/reports/payments/export`    | 🟢 implemented | —               |

Lỗi dữ liệu đầu vào (sai kiểu, enum không hợp lệ, sai định dạng thời điểm, `format` khác `xlsx`) trả `400 VALIDATION_ERROR` theo [04-api-conventions.md](../04-api-conventions.md#response-lỗi).

---

### `GET /reports/summary`

Thống kê tổng hợp toàn hệ thống về đợt thu, công nợ và khoản nộp phục vụ màn hình Dashboard. Không có query parameter.

Response `200`:

```json
{
  "periods": {
    "total": 0,
    "draft": 0,
    "open": 0,
    "closed": 0
  },
  "obligations": {
    "totalCount": 0,
    "paidCount": 0,
    "partialCount": 0,
    "unpaidCount": 0,
    "overdueCount": 0,
    "totalAmountDue": 0,
    "totalAmountPaid": 0,
    "totalAmountRemaining": 0,
    "overdueAmountRemaining": 0
  },
  "payments": {
    "validCount": 0,
    "cancelledCount": 0,
    "totalAmount": 0,
    "mandatoryAmount": 0,
    "voluntaryAmount": 0
  }
}
```

Ý nghĩa các trường chính:

- `periods`: tổng số đợt thu (`total`) và số đợt theo từng `PeriodStatus` (`draft`, `open`, `closed`).
- `obligations`: dùng cùng cấu trúc với `GET /reports/obligations` — số lượng công nợ (`totalCount`, `paidCount`, `partialCount`, `unpaidCount`, `overdueCount`) và tổng tiền VND (`totalAmountDue`, `totalAmountPaid`, `totalAmountRemaining`, `overdueAmountRemaining`). Lưu ý `overdueCount` là tập con của `unpaidCount + partialCount`.
- `payments`:
  - `validCount`: số khoản nộp có `status = VALID`.
  - `cancelledCount`: số khoản nộp có `status = CANCELLED`.
  - `totalAmount`: tổng số tiền (VND) của các khoản nộp `VALID` (`mandatoryAmount + voluntaryAmount`).
  - `mandatoryAmount`: tổng số tiền (VND) các khoản nộp `VALID` gắn công nợ (`obligation_id IS NOT NULL`).
  - `voluntaryAmount`: tổng số tiền (VND) các khoản nộp `VALID` đóng góp tự nguyện (`obligation_id IS NULL`).

---

### `GET /reports/obligations`

Thống kê tổng hợp công nợ (số lượng và số tiền phải thu / đã thu / còn nợ / quá hạn) theo bộ lọc. Endpoint này chỉ trả số liệu tổng hợp; để xem danh sách chi tiết từng công nợ, FE gọi `GET /obligations` với cùng bộ lọc (kèm phân trang).

Query parameter (tùy chọn; **không** dùng `page`, `size`, `sort`):

- `periodId`: mã đợt thu (`Long`)
- `feeTypeId`: mã loại phí (`Long`)
- `apartmentId`: mã căn hộ (`Long`)
- `status`: trạng thái công nợ (`UNPAID`, `PARTIAL`, `PAID`, không phân biệt hoa thường) — lọc tập công nợ trước khi tổng hợp
- `unpaidOnly`: `boolean`, mặc định `false` — khi `true` chỉ tính công nợ còn nợ (`UNPAID` và `PARTIAL`, tức `amountPaid < amountDue`)
- `overdue`: `boolean`, mặc định `false` — khi `true` chỉ tính công nợ quá hạn (`amountPaid < amountDue` và `paymentDueDate < hôm nay`)

Các điều kiện lọc kết hợp theo phép `AND` (vd `status=PAID&overdue=true` không khớp công nợ nào → trả toàn `0`).

Response `200`:

```json
{
  "totalCount": 0,
  "paidCount": 0,
  "partialCount": 0,
  "unpaidCount": 0,
  "overdueCount": 0,
  "totalAmountDue": 0,
  "totalAmountPaid": 0,
  "totalAmountRemaining": 0,
  "overdueAmountRemaining": 0
}
```

Trường hợp lỗi:

| Lỗi | HTTP Status | `code` | `message` |
| --- | --- | --- | --- |
| `status` không thuộc `UNPAID \| PARTIAL \| PAID` hoặc tham số sai kiểu | `400` | `VALIDATION_ERROR` | `Dữ liệu không hợp lệ` |

---

### `GET /reports/obligations/export`

Xuất file Excel (`.xlsx`) danh sách công nợ thỏa bộ lọc (không phân trang), kèm dòng tổng kết ở cuối.

Query parameter (tùy chọn):

- Các bộ lọc giống `GET /reports/obligations`: `periodId`, `feeTypeId`, `apartmentId`, `status`, `unpaidOnly`, `overdue`.
- `format`: chỉ nhận `xlsx` (không phân biệt hoa thường; bỏ trống mặc định `xlsx`).

Thứ tự sắp xếp mặc định: `periodId` tăng dần → mã căn (`apartment.code`) tăng dần → `feeTypeId` tăng dần → `id` tăng dần.

Response `200`:

- `Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`
- `Content-Disposition: attachment; filename="obligations_yyyyMMdd_HHmmss.xlsx"`
- Sheet `Công nợ`, tiêu đề `BÁO CÁO CÔNG NỢ`, 12 cột đúng thứ tự:

| STT | Đợt thu | Loại phí | Mã căn | Đơn giá (VND) | Số lượng | Phải thu (VND) | Đã thu (VND) | Còn nợ (VND) | Hạn nộp | Trạng thái | Quá hạn |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |

- Định dạng: tiền VND định dạng `#,##0`, `Số lượng` định dạng `#,##0.00`, `Hạn nộp` định dạng `dd/MM/yyyy`.
- Nhãn tiếng Việt: `UNPAID` Chưa nộp, `PARTIAL` Nộp một phần, `PAID` Đã nộp đủ; cột `Quá hạn`: `Có` / `Không`.
- Cuối bảng ghi dòng tổng kết: tổng số công nợ, tổng phải thu, tổng đã thu, tổng còn nợ (và số công nợ quá hạn).

Trường hợp lỗi:

| Lỗi | HTTP Status | `code` | `message` |
| --- | --- | --- | --- |
| `format` khác `xlsx` | `400` | `VALIDATION_ERROR` | `Dữ liệu không hợp lệ` (`errors[].field = "format"`, `message = "Chỉ hỗ trợ định dạng xlsx"`) |
| `status` không hợp lệ hoặc tham số sai kiểu | `400` | `VALIDATION_ERROR` | `Dữ liệu không hợp lệ` |

---

### `GET /reports/payments`

Thống kê tổng hợp các khoản nộp **hợp lệ (`status = VALID`)** — phục vụ cả thống kê thu phí bắt buộc lẫn thống kê các khoản đóng góp tự nguyện theo đợt / khoảng thời gian (UC16, luồng 4). Để xem danh sách chi tiết từng giao dịch khớp số liệu này, FE gọi `GET /payments?status=VALID` với cùng bộ lọc (kèm phân trang).

Query parameter (tùy chọn; **không** dùng `page`, `size`, `sort`; luôn chỉ tính `status = VALID`):

- `periodId`: mã đợt thu (`Long`)
- `periodType`: loại đợt thu (`MONTHLY` hoặc `CAMPAIGN`, không phân biệt hoa thường)
- `feeTypeId`: mã loại phí (`Long`)
- `feeTypeCalcMethod`: cách tính phí (`PER_M2`, `VOLUNTARY`, `PER_VEHICLE`, `IMPORTED`, không phân biệt hoa thường)
- `paidFrom`: thời điểm nộp từ (`yyyy-MM-ddTHH:mm:ss`, bao gồm đầu mút `>=`)
- `paidTo`: thời điểm nộp đến (`yyyy-MM-ddTHH:mm:ss`, bao gồm đầu mút `<=`)
- `apartmentId`: mã căn hộ (`Long`)

Response `200`:

```json
{
  "paymentCount": 0,
  "paidApartmentCount": 0,
  "totalApartments": 0,
  "totalAmount": 0
}
```

Ý nghĩa các trường:

- `paymentCount`: tổng số giao dịch nộp hợp lệ (`VALID`) thỏa bộ lọc.
- `paidApartmentCount`: số căn hộ phân biệt có ít nhất một khoản nộp `VALID` thỏa bộ lọc (căn nộp nhiều lần vẫn chỉ đếm `1`).
- `totalApartments`: tổng số căn hộ hiện có trong chung cư (kể cả căn trống).
- `totalAmount`: tổng số tiền (VND) của các khoản nộp `VALID` thỏa bộ lọc.

Trường hợp lỗi:

| Lỗi | HTTP Status | `code` | `message` |
| --- | --- | --- | --- |
| Enum hoặc định dạng `paidFrom`/`paidTo` không hợp lệ | `400` | `VALIDATION_ERROR` | `Dữ liệu không hợp lệ` |
| `paidFrom > paidTo` | `422` | `INVALID_DATE_RANGE` | `Thời điểm bắt đầu phải trước hoặc bằng thời điểm kết thúc` |

---

### `GET /reports/payments/export`

Xuất file Excel (`.xlsx`) danh sách các khoản nộp **hợp lệ (`status = VALID`)** thỏa bộ lọc (không phân trang), đồng bộ 1-1 với màn hình danh sách `GET /payments?status=VALID`. Mỗi giao dịch hợp lệ là một dòng (nếu một căn hộ đóng góp nhiều lần trong cùng đợt, mỗi lần nộp là một dòng và được gom liền nhau theo mã căn); cuối bảng ghi phần tổng kết theo đúng số liệu của `GET /reports/payments`.

Query parameter (tùy chọn):

- Các bộ lọc giống `GET /reports/payments`: `periodId`, `periodType`, `feeTypeId`, `feeTypeCalcMethod`, `paidFrom`, `paidTo`, `apartmentId`.
- `format`: chỉ nhận `xlsx` (không phân biệt hoa thường; bỏ trống mặc định `xlsx`).

Thứ tự sắp xếp mặc định: mã căn (`apartment.code`) tăng dần → `paidAt` tăng dần → `id` tăng dần.

Response `200`:

- `Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`
- `Content-Disposition: attachment; filename="payments_yyyyMMdd_HHmmss.xlsx"`
- Sheet `Khoản nộp`, tiêu đề `BÁO CÁO KHOẢN NỘP`, 10 cột đúng thứ tự:

| STT | Mã căn | Đợt thu | Loại phí | Số tiền (VND) | Hình thức | Người nộp | Thời điểm nộp | Người thu | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |

- Định dạng: `Số tiền (VND)` định dạng `#,##0`, `Thời điểm nộp` định dạng `dd/MM/yyyy HH:mm:ss`.
- Nhãn tiếng Việt cho `Hình thức`: `CASH` Tiền mặt, `TRANSFER` Chuyển khoản.
- Cuối bảng ghi tổng kết: tổng số khoản nộp, số căn hộ đã nộp / tổng số căn hộ (`paidApartmentCount / totalApartments`), tổng số tiền đã nộp (VND).

Trường hợp lỗi:

| Lỗi | HTTP Status | `code` | `message` |
| --- | --- | --- | --- |
| `format` khác `xlsx` | `400` | `VALIDATION_ERROR` | `Dữ liệu không hợp lệ` (`errors[].field = "format"`, `message = "Chỉ hỗ trợ định dạng xlsx"`) |
| Enum hoặc định dạng `paidFrom`/`paidTo` không hợp lệ | `400` | `VALIDATION_ERROR` | `Dữ liệu không hợp lệ` |
| `paidFrom > paidTo` | `422` | `INVALID_DATE_RANGE` | `Thời điểm bắt đầu phải trước hoặc bằng thời điểm kết thúc` |

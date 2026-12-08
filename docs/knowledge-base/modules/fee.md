# Module fee

> Trạng thái: Nháp · Phụ trách: Lượng · Package: `com.bluemoon.fee`

## Trách nhiệm

- Danh mục loại phí: tên, loại (bắt buộc / tự nguyện), cách tính, đơn giá.
- Đợt thu: theo tháng (`MONTHLY`) hoặc theo chiến dịch đóng góp (`CAMPAIGN`), các loại phí
  trong đợt, hạn nộp.
- Bộ tính phí `FeeCalculator` (Strategy) —
  [02-architecture.md](../02-architecture.md#bộ-tính-phí-strategy).

`fee` không phụ thuộc `residence` hay `billing`: calculator nhận dữ liệu hộ dưới dạng tham số.

## Dữ liệu

Bảng: `fee_type`, `collection_period`, `period_fee`. Sơ đồ: [03-erd.md](../03-erd.md).

> TODO (Lượng): bổ sung từ điển dữ liệu theo mẫu ở [identity.md](identity.md#dữ-liệu).

## Quy tắc nghiệp vụ

1. Đơn giá cấu hình được, không hard-code (đề: phí dịch vụ 2.500–16.500 đ/m², phí quản lý từ
   7.000 đ/m²).
2. `period_fee.unit_price_override` (nếu có) ưu tiên hơn `fee_type.unit_price` cho đợt đó.
3. Đợt thu `DRAFT` sửa được; `OPEN` (đã phát hành) không sửa danh sách phí và đơn giá;
   `CLOSED` chỉ đọc.
4. Đổi đơn giá loại phí chỉ ảnh hưởng các đợt phát hành **sau** đó.
5. Không xóa loại phí đã dùng trong đợt thu — chỉ ngưng (`active = false`).
6. Phí `VOLUNTARY` không sinh công nợ khi phát hành.

## API (nháp)

Path tính từ `/api`. Role: ghi = ADMIN, ACCOUNTANT; đọc = tất cả.

| Method | Path | Trạng thái | Thay cho API cũ |
|---|---|---|---|
| GET | `/fee-types` | 🟡 planned | FE `GET /api/fee-units` (chưa từng có ở backend) |
| POST | `/fee-types` | 🟡 planned | — |
| PUT | `/fee-types/{id}` | 🟡 planned | — |
| GET | `/periods` | 🟡 planned | — |
| GET | `/periods/{id}` | 🟡 planned | — |
| POST | `/periods` | 🟡 planned | — |
| PUT | `/periods/{id}` | 🟡 planned | — |

Phát hành đợt thu (`POST /periods/{id}/publish`) do `billing` xử lý — xem
[billing.md](billing.md#api-nháp).

> TODO (Lượng): thêm ví dụ request/response khi chốt.

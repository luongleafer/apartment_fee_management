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

> TODO (Lượng): bổ sung từ điển dữ liệu theo mẫu ở [identity.md](identity.md#dữ-liệu).

## Quy tắc nghiệp vụ

1. Phát hành chạy trong **một transaction**: lỗi giữa chừng thì không sinh công nợ nào.
2. Một đợt chỉ phát hành một lần (`409 PERIOD_ALREADY_PUBLISHED`).
3. Công nợ lưu snapshot `quantity` (m², số xe) và `unit_price`;
   `amount_due = quantity × unit_price`.
4. Trạng thái công nợ: `UNPAID` → `PARTIAL` → `PAID`, tính từ tổng các payment `VALID`.
5. Nộp vượt số còn nợ → `422 OVERPAYMENT`.
6. Đóng góp tự nguyện: payment không có `obligation_id`, gắn trực tiếp hộ + đợt + loại phí.
7. `payment.collected_by` lấy từ tài khoản đang đăng nhập, không nhận từ request.
8. Payment không xóa, không sửa; chỉ ADMIN hủy (`status = CANCELLED`, bắt buộc `cancel_reason`),
   trạng thái công nợ tính lại.

## Đề xuất: công nợ phí theo m² gắn với căn hộ (chờ Lượng xác nhận)

> Đề xuất từ residence ([ADR 0009](../decisions/0009-billing-by-apartment.md)), **chưa chốt**. Các
> quy tắc và API ở trên vẫn là bản hiện hành cho tới khi Lượng xác nhận.

Lý do: chủ sở hữu phải đóng phí dịch vụ và phí quản lý **kể cả khi căn trống**
([ADR 0008](../decisions/0008-apartment-ownership.md)). Sinh công nợ theo hộ đang ở thì căn trống
không bao giờ có công nợ.

Bên phải đóng theo loại phí:

| `calc_method` | Bên phải đóng | Công nợ gắn với |
|---|---|---|
| `PER_M2` (phí dịch vụ, phí quản lý) | chủ sở hữu | `apartment_id` + `owner_id` |
| `VOLUNTARY` (đóng góp) | hộ gia đình | không sinh công nợ; `payment.household_id` như cũ |
| `PER_VEHICLE` (v2) | hộ có xe | `apartment_id` + `household_id` |
| `IMPORTED` (v2: điện, nước, internet) | chưa chốt | chưa chốt |

Thay đổi cột đề xuất:

| Bảng | Cột | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| `fee_obligation` | `apartment_id` (mới) | FK → `apartment.id`, NOT NULL | Mọi công nợ thuộc một căn |
| `fee_obligation` | `owner_id` (mới) | FK → `apartment_owner.id`, bắt buộc với `PER_M2` | Snapshot chủ sở hữu đại diện lúc phát hành; căn sang tên sau đó thì công nợ cũ vẫn đúng người |
| `fee_obligation` | `household_id` (đổi) | NULL | Chỉ cho phí theo hộ (`PER_VEHICLE`, v2) |
| `payment` | `apartment_id` (mới) | FK → `apartment.id`, NOT NULL | Tiền nộp cho căn nào |
| `payment` | `household_id` (đổi) | NULL | Chỉ cho đóng góp tự nguyện |

Nếu chốt thì phải đổi thêm:

- Quy tắc phát hành: phí `PER_M2` sinh cho **mọi căn có chủ sở hữu đại diện**, không chỉ căn có
  hộ đang ở.
- `POST /payments` nhận `apartmentId`. `GET /households/{id}/obligations` đổi thành, hoặc có thêm,
  `GET /apartments/{id}/obligations`. Thông báo thu tiền theo căn hộ.
- Hợp đồng với residence: thêm `getApartmentsForBilling()` trả
  `BillingApartmentDTO(apartmentId, apartmentCode, areaM2, primaryOwnerId, primaryOwnerName)`.
- Mục 4 của [00-overview.md](../00-overview.md#các-điểm-cần-chốt) (hộ chuyển đi giữa tháng) chỉ
  còn áp dụng cho phí theo hộ.

## API (nháp)

Path tính từ `/api`. Role: xem [ma trận phân quyền](identity.md#ma-trận-phân-quyền).

| Method | Path | Role | Trạng thái | Thay cho API cũ |
|---|---|---|---|---|
| POST | `/periods/{id}/publish` | ADMIN, ACCOUNTANT | 🟡 planned | FE `POST /api/bills/batch` (chưa từng có ở backend) |
| POST | `/periods/{id}/close` | ADMIN, ACCOUNTANT | 🟡 planned | — |
| GET | `/obligations` | all | 🟡 planned | `GET /api/admin/bills`, `GET /api/bills/list`, `GET /api/bills/filter` |
| GET | `/obligations/{id}` | all | 🟡 planned | `GET /api/admin/bills/{id}`, `GET /api/bills/{id}` |
| GET | `/households/{id}/obligations` | all | 🟡 planned | — |
| POST | `/payments` | ADMIN, ACCOUNTANT | 🟡 planned | `POST /api/admin/bills/{id}/confirm-payment`, `POST /api/bills/{id}/mark-paid`, `POST /api/bills/batch-update-status` |
| GET | `/payments` | all | 🟡 planned | — |
| GET | `/payments/{id}/receipt` | ADMIN, ACCOUNTANT | 🟡 planned | — |
| POST | `/payments/{id}/cancel` | ADMIN | 🟡 planned | — |
| GET | `/periods/{id}/notices` | ADMIN, ACCOUNTANT | 🟡 planned | — |
| POST | `/periods/{id}/utility-bills/import` (v2) | ADMIN, ACCOUNTANT | 🟡 planned | FE `POST /api/utility-bills/generate` (chưa từng có ở backend) |
| — | — | — | — | `POST /api/admin/bills`, `PUT /api/admin/bills/edit/{id}`, `DELETE /api/admin/bills/{id}`, `DELETE /api/bills/{id}` — **bỏ**: công nợ sinh qua đợt thu, không tạo/sửa/xóa tay |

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

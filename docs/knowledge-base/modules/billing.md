# Module billing

> Trạng thái: Nháp · Phụ trách: Lượng · Package: `com.bluemoon.billing`

## Trách nhiệm

- Phát hành đợt thu: sinh công nợ (`fee_obligation`) cho từng hộ đang ở × từng phí bắt buộc.
- Ghi nhận thu tiền (`payment`), kể cả nộp một phần và đóng góp tự nguyện.
- Hủy khoản đã thu (ADMIN, kèm lý do).
- Dữ liệu in phiếu thu và thông báo thu tiền theo hộ.
- (v2) Nhập hóa đơn điện, nước, internet.

Phụ thuộc: `residence` (qua `HouseholdQueryService`), `fee` (loại phí, đợt thu, calculator), `identity` (tên người thu, qua `AccountQueryService`).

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
7. `payment.collected_by` lấy từ tài khoản đang đăng nhập (`SecurityUtils.currentUserId()`), không nhận từ request.
   Hiển thị tên người thu thì gọi `identity.api.AccountQueryService.getAccountSummaries(ids)` một lần cho cả danh sách.
8. Payment không xóa, không sửa; chỉ ADMIN hủy (`status = CANCELLED`, bắt buộc `cancel_reason`),
   trạng thái công nợ tính lại.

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

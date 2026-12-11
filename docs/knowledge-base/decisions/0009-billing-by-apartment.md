# ADR 0009: Công nợ phí theo m² gắn với căn hộ và chủ sở hữu

- Trạng thái: Đề xuất (chờ Lượng xác nhận)
- Ngày: 2026-12-11
- Người đề xuất: Sơn

## Bối cảnh

[ADR 0008](0008-apartment-ownership.md) chốt rằng chủ sở hữu phải đóng phí dịch vụ và phí quản lý
**kể cả khi căn trống**. ERD nháp gắn `fee_obligation` và `payment` với `household_id`, và
billing chỉ sinh công nợ cho các hộ đang ở
([ADR 0004](0004-households-only-exclude-kiosks.md), phần hệ quả). Căn trống vì vậy không bao giờ
có công nợ.

Các loại phí không cùng một bên phải đóng:

| Loại phí | `calc_method` | Bên phải đóng |
|---|---|---|
| Phí dịch vụ, phí quản lý | `PER_M2` | chủ sở hữu căn hộ |
| Đóng góp tự nguyện | `VOLUNTARY` | hộ gia đình (không sinh công nợ) |
| Gửi xe (v2) | `PER_VEHICLE` | hộ có xe đăng ký |
| Điện, nước, internet (v2) | `IMPORTED` | theo hóa đơn nhà cung cấp, chưa chốt |

## Quyết định (đề xuất)

1. `fee_obligation`:
   - thêm `apartment_id` **NOT NULL**: mọi công nợ đều thuộc một căn;
   - thêm `owner_id` → `apartment_owner.id`, **bắt buộc với `PER_M2`**: snapshot chủ sở hữu đại
     diện lúc phát hành, để căn sang tên sau đó thì công nợ cũ vẫn đúng người (cùng tinh thần
     với snapshot `quantity`, `unit_price`);
   - `household_id` thành **nullable**, chỉ dùng cho phí theo hộ (`PER_VEHICLE`, v2).
2. Phát hành đợt thu: phí `PER_M2` sinh cho **mọi căn có chủ sở hữu đại diện**, không chỉ căn
   có hộ đang ở.
3. `payment`:
   - thêm `apartment_id` **NOT NULL**: tiền nộp cho căn nào;
   - `household_id` **nullable**: chỉ cho đóng góp tự nguyện (gắn hộ + đợt + loại phí như cũ).
4. Hợp đồng `residence` → `billing` thêm truy vấn theo căn hộ, ví dụ:

   ```java
   List<BillingApartmentDTO> getApartmentsForBilling();

   record BillingApartmentDTO(Long apartmentId, String apartmentCode, BigDecimal areaM2,
                              Long primaryOwnerId, String primaryOwnerName) {}
   ```

   `getActiveHouseholdsForBilling()` vẫn giữ cho phí theo hộ (v2).
5. Thông báo thu tiền và tra cứu công nợ đi theo **căn hộ**. Tìm theo mã căn, tên chủ sở hữu
   hoặc tên chủ hộ.

## Phương án đã cân nhắc

| Phương án | Kết luận | Lý do |
|---|---|---|
| Giữ công nợ theo hộ | Bác bỏ | Căn trống không sinh công nợ |
| Công nợ theo căn, **không** snapshot chủ sở hữu | Bác bỏ | Căn sang tên giữa chừng thì không biết công nợ cũ của ai |
| **Công nợ theo căn + snapshot chủ sở hữu; phí theo hộ giữ `household_id`** | **Đề xuất** | Đúng bên phải đóng cho từng loại phí |

## Hệ quả (khi Lượng xác nhận)

- Viết lại phần hệ quả "sinh công nợ chỉ lặp qua các hộ đang ở" của ADR 0004. ADR 0004 vẫn giữ
  nguyên quyết định bỏ kiot.
- Mục 4 trong "Các điểm cần chốt" của `00-overview.md` (hộ chuyển đi giữa tháng) chỉ còn áp dụng
  cho phí theo hộ. Phí theo m² không dừng khi hộ chuyển đi.
- Sửa `modules/billing.md` (quy tắc, `POST /payments` nhận `apartmentId`,
  `GET /apartments/{id}/obligations`), `01-use-cases.md` (UC11, UC12, UC14) và
  `02-architecture.md` (điểm nối residence ↔ billing).
- Thêm `BillingApartmentDTO` và phương thức mới vào `residence/api/`, kèm implementation.

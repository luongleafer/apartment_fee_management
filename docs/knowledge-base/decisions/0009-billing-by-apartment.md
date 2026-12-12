# ADR 0009: Công nợ và thanh toán gắn với căn hộ, không quy định ai phải đóng

- Trạng thái: Đã chốt
- Ngày: 2026-12-12
- Người quyết định: Sơn, Lượng (thảo luận ở PR #8)

## Bối cảnh

[ADR 0008](0008-apartment-ownership.md) chốt rằng phí dịch vụ và phí quản lý vẫn phải đóng
**kể cả khi căn trống**. ERD nháp gắn `fee_obligation` và `payment` với `household_id`, và
billing chỉ sinh công nợ cho các hộ đang ở
([ADR 0004](0004-households-only-exclude-kiosks.md), phần hệ quả). Căn trống vì vậy không bao giờ
có công nợ.

Đề viết "hộ gia đình **hoặc** chủ sở hữu" phải đóng kinh phí, tức là **không chỉ định ai nộp**:
chủ sở hữu, chủ hộ hay người nhà đến nộp đều được.

Phạm vi các khoản thu theo đề: v1 gồm phí dịch vụ, phí quản lý (bắt buộc, theo m²) và các khoản
đóng góp tự nguyện; v2 mới thêm phí gửi xe và điện, nước, internet.

## Quyết định

1. **Không có khái niệm "ai phải đóng"** trong hệ thống. Không có `paid_by`, không có
   `fee_obligation.owner_id`.
2. **Mọi công nợ gắn với căn hộ:** `fee_obligation.apartment_id` NOT NULL.
   `fee_obligation.household_id` là **snapshot hộ đang ở lúc phát hành**, nullable (`NULL` nếu căn
   trống). Nó không phải bên nhận công nợ, chỉ dùng để thống kê và biết công nợ cũ phát ra lúc hộ
   nào đang ở.
3. **Mọi thanh toán gắn với căn hộ:** `payment.apartment_id` NOT NULL, kể cả đóng góp tự
   nguyện. `payment.household_id` là snapshot hộ đang ở lúc nộp, nullable. Ai nộp cũng không ảnh
   hưởng tới cột này.
4. `payment.payer_name` (nullable, tự do): tên người nộp thực tế, chỉ để in "Người nộp tiền"
   lên phiếu thu, không ràng buộc phải là chủ hộ hay chủ sở hữu.
5. **Phát hành trong v1:** phí `PER_M2` (dịch vụ, quản lý) sinh cho **mọi căn**, kể cả căn trống.
   Phí `VOLUNTARY` không sinh công nợ.
6. **Đóng góp tự nguyện:** mỗi lần đóng là một `payment` không có `obligation_id`, kèm
   `apartment_id` + snapshot `household_id` + `period_id` + `fee_type_id`. Service kiểm tra
   `calc_method = VOLUNTARY`. Một căn đóng nhiều lần trong cùng đợt vẫn được, không áp
   `OVERPAYMENT`, hủy như payment thường.
7. **Thống kê đóng góp đếm theo căn** (`apartment_id`), kèm thông tin hộ nếu có. Khoản do chủ
   căn trống đóng vẫn được tính.
8. **Không thêm trường phạm vi phát hành** (`apply_scope`) cho `fee_type`, kể cả ở v2: cách phát
   công nợ đã khác nhau theo `calc_method`. Gửi xe đếm xe của hộ đang ở nên căn trống tự bị bỏ
   qua; điện nước nhập từ `utility_bill` của hộ rồi chép sang `fee_obligation`.
9. **Hợp đồng `residence` → `billing` (v1):**

   ```java
   List<BillingApartmentDTO> getApartmentsForBilling();

   record BillingApartmentDTO(Long apartmentId, String apartmentCode, BigDecimal areaM2,
                              Long activeHouseholdId /* null nếu căn trống */) {}
   ```

   Số xe (cho phí gửi xe) thêm khi làm v2.

## Phương án đã cân nhắc

| Phương án | Kết luận | Lý do |
|---|---|---|
| Giữ công nợ theo hộ đang ở | Bác bỏ | Căn trống không sinh công nợ, trái ADR 0008 |
| `fee_type.paid_by: OWNER \| HOUSEHOLD \| ANY` (Lượng đề xuất) | Bác bỏ | Nghiệp vụ không chỉ định ai nộp. Phần đúng của ý này (tách khỏi cách tính phí) đã nằm ở quy tắc phát hành theo `calc_method` |
| Công nợ theo căn + snapshot `owner_id` chủ sở hữu đại diện | Bác bỏ | Lại là chỉ định ai đóng; ai nhận thông báo phí thì lấy lúc in (chủ hộ nếu có hộ đang ở, không thì đại diện sở hữu) |
| `fee_type.apply_scope: ALL_APARTMENTS \| OCCUPIED_APARTMENTS` | Bác bỏ | v1 không có phí `FIXED` hay phí chỉ áp cho căn có người ở; v2 cũng suy được từ `calc_method` |
| `payment.household_id = NULL` khi người nộp là chủ sở hữu | Bác bỏ | Ghép ý nghĩa cột với người nộp; dùng snapshot hộ đang ở cho thống nhất với `fee_obligation` |
| Thống kê đóng góp theo hộ (`household_id`) | Bác bỏ | Bỏ sót khoản do chủ căn trống đóng |
| **Công nợ và thanh toán gắn với căn, `household_id` là snapshot, `payer_name` tự do** | **Chọn** | Không nhập nhằng về người nộp, căn trống vẫn có công nợ |

## Hệ quả

- Phần hệ quả "sinh công nợ chỉ lặp qua các hộ đang ở" của ADR 0004 không còn đúng cho phí
  bắt buộc. ADR 0004 vẫn giữ nguyên quyết định bỏ kiot.
- Mục 4 trong "Các điểm cần chốt" của `00-overview.md` (hộ chuyển đi giữa tháng) chỉ còn áp dụng
  cho phí theo hộ ở v2. Phí theo m² không dừng khi hộ chuyển đi.
- Từ điển dữ liệu và quy tắc của `fee_obligation`, `payment` nằm ở `modules/billing.md`, do Lượng
  cập nhật trong PR #4 (`docs/update-data`). Cũng ở đó: thống kê theo căn trong
  `modules/reporting.md`, và `01-use-cases.md` (UC11, UC12, UC14).
- Nhánh residence thêm `BillingApartmentDTO` và `getApartmentsForBilling()` vào `residence/api/`
  kèm implementation, đồng thời cập nhật mục "Điểm nối giữa residence và billing" trong
  `02-architecture.md`.

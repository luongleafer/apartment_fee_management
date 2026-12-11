# ADR 0008: Quản lý chủ sở hữu căn hộ, tách khỏi chủ hộ

- Trạng thái: Đã chốt
- Ngày: 2026-12-11
- Người quyết định: Sơn

## Bối cảnh

Đề viết: "**Khi sở hữu nhà chung cư**, hộ gia đình hoặc chủ sở hữu sẽ phải bỏ ra một khoản kinh
phí đóng định kỳ". ERD nháp chỉ có `household` và không có khái niệm chủ sở hữu.

Chủ hộ và chủ sở hữu là hai vai trò khác nhau:

| | Chủ hộ | Chủ sở hữu |
|---|---|---|
| Lĩnh vực | cư trú | tài sản |
| Gắn với | một hộ gia đình | một căn hộ |
| Phải sống ở căn đó | có (là nhân khẩu của hộ) | không (có thể cho thuê, sống nơi khác) |
| Một người giữ được | tối đa 1 hộ ([ADR 0006](0006-head-of-household-as-resident-relation.md)) | nhiều căn; một căn có thể đồng sở hữu |

Theo quy định (Sơn đối chiếu), **chủ sở hữu phải đóng phí dịch vụ và phí quản lý kể cả khi
căn trống**.

## Quyết định

1. Hệ thống chỉ mô hình hoá **sở hữu và hộ gia đình**. Không mô hình hoá bàn giao hay chủ đầu
   tư: mỗi căn trong hệ thống luôn có chủ sở hữu.
2. Thêm bảng **`apartment_owner`**, mỗi dòng là **một giai đoạn sở hữu** của một người với một
   căn (`from_date`, `to_date`; `to_date IS NULL` là đang sở hữu).
3. Đồng sở hữu: nhiều dòng cùng căn, nhưng chỉ **một đại diện** (`is_primary`) đang hiệu lực.
   Đại diện là người nhận thông báo phí. Chặn bằng cột generated + `UNIQUE`, cùng kỹ thuật
   với chủ hộ:

   ```sql
   primary_owner_apartment_id BIGINT GENERATED ALWAYS AS (
       IF(is_primary AND to_date IS NULL, apartment_id, NULL)
   ) STORED,
   CONSTRAINT uk_apartment_owner_one_primary UNIQUE (primary_owner_apartment_id)
   ```

   Điều kiện phải là `to_date IS NULL` vì cột generated không được dùng `CURDATE()`. Vì vậy
   `to_date` chỉ ghi khi việc sở hữu **đã kết thúc**. "Ít nhất một đại diện" do service chặn.
4. `resident_id` **nullable**: chỉ có khi chủ sở hữu đang là nhân khẩu ở BlueMoon. Thông tin
   chủ sở hữu (tên, CCCD, điện thoại) lưu ngay trên `apartment_owner`.
5. Mua bán (sang tên): đóng `to_date` của các chủ cũ và thêm dòng cho chủ mới, không ghi đè.
6. `apartment.status` giữ **`VACANT | OCCUPIED`**, suy ra từ hộ đang ở, không cho sửa tay.

## Phương án đã cân nhắc

| Phương án | Kết luận | Lý do |
|---|---|---|
| Không quản lý chủ sở hữu, thu phí theo hộ đang ở | Bác bỏ | Căn trống không sinh công nợ, trái quy định chủ sở hữu vẫn phải đóng |
| Thêm `RENTED`, `UNHANDED` vào `apartment.status` | Bác bỏ | Gộp nhiều chiều vào một enum. `RENTED` suy ra được từ chủ sở hữu và hộ đang ở; lưu cứng thì dễ lệch |
| `apartment.handover_date` + chủ đầu tư là chủ sở hữu tạm (`owner_type: PERSON \| ORGANIZATION`) | Bác bỏ | Ngoài phạm vi: đề bắt đầu từ lúc đã sở hữu |
| Bắt buộc FK `apartment_owner.resident_id` → `resident` | Bác bỏ | Chủ sở hữu có thể không sống ở BlueMoon |
| Bảng `person` dùng chung cho chủ sở hữu và nhân khẩu | Bác bỏ | Thêm một tầng cho mọi truy vấn chỉ để tránh lặp tên và CCCD của chủ sở hữu đang ở BlueMoon; dùng `resident_id` nullable là đủ |
| **`apartment_owner` theo giai đoạn + đại diện duy nhất** | **Chọn** | Billing hỏi thường xuyên "kỳ này ai là chủ", đọc thẳng dòng có `from_date ≤ X` và (`to_date` rỗng hoặc `> X`) |

## Hệ quả

- `03-erd.md` và `modules/residence.md` thêm `apartment_owner`, quan hệ với `apartment` và
  `resident`, cùng API quản lý chủ sở hữu.
- Phí theo m² phải tính theo **căn hộ** và chủ sở hữu, không theo hộ. Thay đổi phía billing ở
  [ADR 0009](0009-billing-by-apartment.md) (đề xuất, chờ Lượng).
- UC05 "Quản lý căn hộ" bao gồm cả chủ sở hữu.

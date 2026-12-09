# ADR 0005: Giữ khung kỹ thuật, viết lại tầng nghiệp vụ của template

- Trạng thái: Đề xuất
- Ngày: 2026-12-07

## Bối cảnh

Code template ban đầu biên dịch được nhưng lệch đề từ mô hình dữ liệu (không có hộ gia đình,
danh mục khoản thu, đợt thu, thanh toán; tiền dùng `Double`) và có nhiều lỗ hổng phân quyền.
Đánh giá chi tiết: [legacy-audit.md](../legacy-audit.md).

## Quyết định

Giữ khung kỹ thuật (Spring Boot, JPA, Security, JWT, BCrypt, CORS, tiện ích Excel, validator),
viết lại toàn bộ entity, service, controller nghiệp vụ theo cấu trúc module ở
[02-architecture.md](../02-architecture.md). Thực hiện trong nhánh `refactor/be-foundation`.

## Phương án đã cân nhắc

| Phương án | Ưu | Nhược |
|---|---|---|
| Sửa dần trên template | Tận dụng code có sẵn | Sai từ mô hình dữ liệu → sửa kéo theo gần như mọi file |
| Viết lại từ đầu | Sạch hoàn toàn | Mất phần khung đang chạy được |
| **Giữ khung, viết lại nghiệp vụ** | Tận dụng phần đúng, bỏ phần sai | Phải dọn kỹ để không sót code cũ |

## Hệ quả

- Danh sách giữ/sửa/xóa theo từng file: [legacy-audit.md](../legacy-audit.md#kế-hoạch-xử-lý).
- Frontend phải chuyển sang API mới theo [04-api-conventions.md](../04-api-conventions.md).

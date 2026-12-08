# ADR 0001: Kiến trúc modular monolith

- Trạng thái: Đề xuất
- Ngày: 2026-12-06

## Bối cảnh

Khoảng vài trăm hộ, một CSDL MySQL, team 5 sinh viên (2 backend). Đề yêu cầu Spring Boot +
ReactJS + MySQL. Phát hành đợt thu cần sinh công nợ hàng loạt trong một transaction.

## Quyết định

Một ứng dụng Spring Boot, chia package **theo nghiệp vụ** (`identity`, `residence`, `fee`,
`billing`, `reporting`), bên trong mỗi module chia layer. Module gọi nhau qua interface/DTO
công khai. Chi tiết: [02-architecture.md](../02-architecture.md).

## Phương án đã cân nhắc

| Phương án | Ưu | Nhược |
|---|---|---|
| Microservices | Tách biệt triệt để | Thừa với quy mô này: nhiều service để deploy, giao dịch phân tán |
| Layered "phẳng" (chung `controller/`, `service/`...) | Quen thuộc, như template | Nhiều người sửa chung thư mục → conflict; ranh giới nghiệp vụ không rõ |
| **Modular monolith** | Đơn giản như monolith; mỗi người sở hữu một module; thêm v2 dễ | Phải tự giữ kỷ luật ranh giới module |

## Hệ quả

- Phân công theo module; mỗi module một file tài liệu trong `modules/`.
- Phải review để chặn truy cập chéo `repository`/`entity` giữa các module.

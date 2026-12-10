# Module reporting

> Trạng thái: Nháp · Phụ trách: Lượng · Package: `com.bluemoon.reporting`

## Trách nhiệm

- Tra cứu, tìm kiếm tổng hợp.
- Thống kê các khoản thu: phải thu / đã thu / còn nợ theo đợt, theo loại phí.
- Thống kê các khoản đóng góp: tổng tiền, số hộ đã đóng, chi tiết theo hộ (luồng 4 của đề).
- Danh sách hộ còn nợ, quá hạn.
- Xuất Excel.

**Chỉ đọc.** Được query trực tiếp nhiều bảng của module khác, không ghi dữ liệu
([02-architecture.md](../02-architecture.md#quy-tắc-phụ-thuộc-giữa-module)).

## API (nháp)

Path tính từ `/api`. Role: tất cả.

| Method | Path                            | Trạng thái | Thay cho API cũ                                        |
| ------ | ------------------------------- | ---------- | ------------------------------------------------------ |
| GET    | `/reports/summary`              | 🟡 planned | — (dashboard)                                          |
| GET    | `/reports/periods/{id}`         | 🟡 planned | —                                                      |
| GET    | `/reports/periods/{id}/export`  | 🟡 planned | `GET /api/admin/export/bills` (chưa từng có ở backend) |
| GET    | `/reports/contributions`        | 🟡 planned | —                                                      |
| GET    | `/reports/contributions/export` | 🟡 planned | —                                                      |
| GET    | `/reports/debtors`              | 🟡 planned | —                                                      |



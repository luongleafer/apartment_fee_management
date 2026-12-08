# ADR 0004: Chỉ quản lý hộ gia đình, bỏ kiot tầng 1

- Trạng thái: Đã chốt
- Ngày: 2026-12-07

## Bối cảnh

Tòa nhà có tầng 1 là kiot. Đề tập trung vào hộ gia đình, nhân khẩu và các khoản phí theo hộ;
không nêu cách tính phí cho kiot.

## Quyết định

Chỉ quản lý căn hộ để ở (tầng nhà ở và penthouse) và các hộ gia đình sống ở đó. Kiot nằm ngoài
phạm vi: không quản lý, không sinh khoản thu.

## Hệ quả

- `ApartmentType` chỉ gồm `STANDARD`, `PENTHOUSE`.
- Sinh công nợ chỉ lặp qua các hộ đang ở — không cần quy tắc phí riêng cho kiot.
- Dữ liệu mẫu không tạo kiot (template cũ tạo tầng 1 toàn kiot trong `ApartmentConfig`).

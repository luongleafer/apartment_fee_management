# ADR 0002: Quản trị viên cấp tài khoản, không tự đăng ký

- Trạng thái: Đã chốt
- Ngày: 2026-12-07

## Bối cảnh

Đề nêu luồng "Đăng ký tài khoản", đồng thời ghi các chức năng "chỉ truy cập được sau khi Ban
quản trị đăng nhập thành công với **tài khoản đã cung cấp**". Hệ thống chứa dữ liệu dân cư
nhạy cảm (CCCD, nhân khẩu, công nợ). Template ban đầu cho tự đăng ký qua OTP email và kích hoạt
ngay.

## Quyết định

Không có tự đăng ký. ADMIN tạo tài khoản cho thành viên Ban quản trị, gán vai trò; thành viên
chỉ đăng nhập. Luồng "Đăng ký tài khoản" của đề hiện thực thành use case *UC02 — Đăng ký (cấp)
tài khoản*, tác nhân ADMIN.

## Phương án đã cân nhắc

| Phương án | Ưu | Nhược |
|---|---|---|
| Tự đăng ký, kích hoạt ngay | Nhanh | Ai truy cập được trang web cũng xem được dữ liệu dân cư |
| Tự đăng ký, chờ ADMIN duyệt | Đúng chữ "đăng ký" của đề | Thêm trạng thái chờ; team đánh giá là chậm |
| Tự đăng ký bằng mã mời | Không phải chờ, vẫn an toàn | Thêm bảng và luồng tạo mã — thừa với số lượng thành viên ít |
| **ADMIN cấp tài khoản** | Đơn giản, an toàn, khớp "tài khoản đã cung cấp" | Thành viên phụ thuộc ADMIN khi cần tài khoản hoặc quên mật khẩu |

## Hệ quả

- Bỏ đăng ký, OTP, quên mật khẩu, gửi mail của template.
- Cần: bắt đổi mật khẩu lần đầu, ADMIN đặt lại mật khẩu, luôn còn ít nhất một ADMIN.
  Chi tiết: [modules/identity.md](../modules/identity.md).

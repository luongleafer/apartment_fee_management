# ADR 0003: Chỉ Ban quản trị sử dụng hệ thống

- Trạng thái: Đã chốt
- Ngày: 2026-12-07

## Bối cảnh

Đề viết các chức năng "cần xây dựng cho Ban quản trị", không nhắc tới tài khoản cho cư dân.
Việc "gửi thông báo thu tiền" do Ban quản trị thực hiện. Template ban đầu thiết kế cho cư dân
đăng nhập: gắn mỗi tài khoản với một cư dân, trang cư dân xem hóa đơn, thông báo, thanh toán QR.

## Quyết định

Tác nhân duy nhất là thành viên Ban quản trị. Hộ gia đình và nhân khẩu là **dữ liệu** do Ban
quản trị quản lý, không có tài khoản. Thông báo thu tiền được in từ hệ thống rồi gửi giấy.

## Hệ quả

- Tách hoàn toàn `user_account` (tài khoản) và `resident` (nhân khẩu).
- Bỏ khỏi template: `Role.RESIDENT`, `User.residentId`, các API `/api/user/*`, notification,
  thanh toán trực tuyến; bỏ layout và route `/user/*` ở frontend.
- Cổng cho cư dân ghi vào "Hướng phát triển" của báo cáo.

# ADR 0010: Mật khẩu tạm do server sinh

- Trạng thái: Đã chốt
- Ngày: 2026-12-12
- Người quyết định: Sơn (FE đồng ý)

## Bối cảnh

Theo [ADR 0002](0002-admin-provisions-accounts.md), ADMIN cấp tài khoản và đặt lại mật khẩu
cho thành viên Ban quản trị. Contract ban đầu trong [modules/identity.md](../modules/identity.md)
để ADMIN **tự gõ** mật khẩu tạm (`temporaryPassword` trong body của `POST /admin/users` và
`POST /admin/users/{id}/reset-password`).

Tự gõ thì ADMIN có thể dùng chung một chuỗi dễ nhớ (vd `Bluemoon123`) cho mọi tài khoản. Khi đó
ai biết chuỗi này cũng đăng nhập được vào tài khoản của người chưa kịp đổi mật khẩu. Cờ
`mustChangePassword` không cản được: kẻ đăng nhập trước đổi luôn mật khẩu và chiếm tài khoản.
Hệ thống chứa dữ liệu dân cư (CCCD, nhân khẩu) và công nợ, nên đây là rủi ro thật.

## Quyết định

Server tự sinh mật khẩu tạm khi tạo tài khoản và khi đặt lại mật khẩu. ADMIN không nhập mật
khẩu tạm.

- Độ dài 12 ký tự, sinh bằng `SecureRandom`.
- Bộ ký tự: chữ hoa, chữ thường, chữ số, bỏ các ký tự dễ nhầm khi đọc hoặc chép tay
  (`0`, `O`, `o`, `1`, `I`, `l`). Mỗi mật khẩu có ít nhất một chữ hoa, một chữ thường, một chữ
  số, nên luôn thỏa quy tắc mật khẩu hiện có (`@ValidPassword`).
- Mật khẩu tạm chỉ xuất hiện **một lần**, trong response của chính request tạo/đặt lại. Server
  chỉ lưu bản băm BCrypt, không ghi log, không có endpoint xem lại. ADMIN làm mất thì đặt lại
  lần nữa.
- Phần còn lại giữ nguyên: tài khoản có `mustChangePassword = true`, phải đổi mật khẩu trước khi
  dùng chức năng khác; đặt lại mật khẩu thu hồi mọi token cũ.

Ngoài phạm vi: mật khẩu của tài khoản `admin` đầu tiên vẫn lấy từ biến môi trường
`ADMIN_INIT_PASSWORD` khi khởi tạo hệ thống (quy tắc 8 trong `identity.md`).

## Phương án đã cân nhắc

| Phương án | Ưu | Nhược |
|---|---|---|
| ADMIN tự gõ (contract cũ) | Không phải đổi gì; ADMIN chủ động chọn chuỗi | Có thể dùng chung một chuỗi cho mọi người; chuỗi yếu vẫn qua được nếu đủ 8 ký tự có chữ và số |
| ADMIN tự gõ, cấm mật khẩu chứa username | Ít thay đổi | Vẫn dùng chung được một chuỗi |
| **Server sinh, trả một lần** | Mỗi tài khoản một chuỗi khác nhau, đủ mạnh; ADMIN không phải nghĩ mật khẩu | Đổi contract, FE phải sửa form và hiển thị mật khẩu một lần |
| Server sinh, gửi qua email | ADMIN không thấy mật khẩu | Phải dựng gửi mail, đã bỏ theo ADR 0002 |

## Hệ quả

- Contract đổi (chi tiết ở [modules/identity.md](../modules/identity.md)):
  - `POST /admin/users`: request bỏ `temporaryPassword`; response `201` có thêm trường
    `temporaryPassword`.
  - `POST /admin/users/{id}/reset-password`: không có body; response đổi từ `204` sang `200` với
    `{ "temporaryPassword": "..." }`.
- FE (`feature/fe-identity`) bỏ ô nhập mật khẩu tạm ở form tạo tài khoản và đặt lại mật khẩu,
  thêm hộp hiển thị mật khẩu tạm một lần (kèm nút sao chép, cảnh báo không xem lại được).
- Không thêm cột, không thêm migration.
- Để sau v1: hạn dùng của mật khẩu tạm (vd hết hạn sau 72 giờ nếu chưa đổi), cần thêm cột.

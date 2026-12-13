# ADR 0010: Mật khẩu tạm do ADMIN nhập hoặc server sinh

- Trạng thái: Đã chốt
- Ngày: 2026-12-13
- Người quyết định: Sơn, Lượng (thảo luận ở PR #10)

## Bối cảnh

Theo [ADR 0002](0002-admin-provisions-accounts.md), ADMIN cấp tài khoản và đặt lại mật khẩu
cho thành viên Ban quản trị. Contract ban đầu trong [modules/identity.md](../modules/identity.md)
bắt ADMIN **tự gõ** mật khẩu tạm (`temporaryPassword` trong body của `POST /admin/users` và
`POST /admin/users/{id}/reset-password`).

Đề bài không nói gì về bảo mật ngoài "tài khoản đã cung cấp" và "thay đổi mật khẩu đăng nhập",
nên team tự cân bằng giữa bảo mật và trải nghiệm người dùng. Có hai rủi ro khác nhau:

- **ADMIN dùng chung một chuỗi dễ đoán** (vd `Bluemoon123`) cho mọi tài khoản: ai biết chuỗi này
  cũng đăng nhập được vào tài khoản chưa kịp đổi mật khẩu, rồi đổi luôn để chiếm tài khoản.
  Mật khẩu sinh ngẫu nhiên, mỗi tài khoản một chuỗi, chặn được rủi ro này.
- **Lộ qua kênh ADMIN gửi mật khẩu** (giấy, tin nhắn, email): mật khẩu mạnh đến đâu cũng không
  chặn được. Thứ chặn là bắt đổi mật khẩu ở lần đăng nhập đầu: người thật đổi xong thì mật khẩu
  lộ không còn dùng được.

Ép server sinh 100% thì ADMIN mất quyền tự chọn (vd muốn đọc mật khẩu qua điện thoại), và lỡ
quên sao chép thì phải đặt lại thêm một lần. ADMIN là người được tin cậy; hệ thống không chặn
được ADMIN cố tình làm ẩu, chỉ đặt được mặc định an toàn và giới hạn thời gian một mật khẩu lộ
còn dùng được.

## Quyết định

`temporaryPassword` là **tùy chọn** khi tạo tài khoản và khi đặt lại mật khẩu.

- ADMIN nhập: dùng mật khẩu đó, phải thỏa quy tắc mật khẩu (`@ValidPassword`).
- Bỏ trống hoặc không gửi: server sinh mật khẩu tạm.
  - 12 ký tự, sinh bằng `SecureRandom`.
  - Chữ hoa, chữ thường, chữ số; bỏ các ký tự dễ nhầm khi đọc hoặc chép tay (`0`, `O`, `o`,
    `1`, `I`, `l`); luôn có ít nhất một chữ hoa, một chữ thường, một chữ số.
- Response luôn có trường `temporaryPassword`: là chuỗi server vừa sinh, hoặc `null` nếu ADMIN
  tự nhập (không trả lại thứ ADMIN đã biết). Mật khẩu sinh ra chỉ xuất hiện **một lần** ở response
  đó; server chỉ lưu bản băm BCrypt, không ghi log, không có endpoint xem lại. Mất thì đặt lại.
- FE: form có checkbox "Tạo mật khẩu ngẫu nhiên", **mặc định bật**. Mặc định này là chỗ giảm
  rủi ro dùng chung một chuỗi.
- Giữ nguyên: tài khoản có `mustChangePassword = true`, phải đổi mật khẩu trước khi dùng chức
  năng khác; đặt lại mật khẩu thu hồi mọi token cũ.

Ngoài phạm vi: mật khẩu của tài khoản `admin` đầu tiên vẫn lấy từ biến môi trường
`ADMIN_INIT_PASSWORD` khi khởi tạo hệ thống (quy tắc 8 trong `identity.md`).

## Phương án đã cân nhắc

| Phương án | Ưu | Nhược |
|---|---|---|
| ADMIN tự gõ (contract cũ) | Không phải đổi gì | Dễ dùng chung một chuỗi cho mọi người |
| Server luôn sinh, trả một lần | Mỗi tài khoản một chuỗi khác nhau | ADMIN mất quyền tự chọn; quên sao chép phải đặt lại |
| **ADMIN nhập hoặc server sinh, mặc định sinh** | Giữ quyền chọn của ADMIN, mặc định an toàn; FE sửa ít (vẫn gửi `temporaryPassword`) | Không chặn được ADMIN cố ý gõ chung một chuỗi |
| Thêm OTP qua email/SMS hoặc passkey khi đăng nhập ở thiết bị lạ | Chặn được cả mật khẩu lộ | Phải dựng gửi mail/SMS hoặc WebAuthn; email/OTP đã bỏ theo ADR 0002; quá nặng cho v1 |

## Hệ quả

- Contract đổi (chi tiết ở [modules/identity.md](../modules/identity.md)):
  - `POST /admin/users`: `temporaryPassword` trong request thành tùy chọn; response `201` có thêm
    trường `temporaryPassword` (chuỗi vừa sinh hoặc `null`).
  - `POST /admin/users/{id}/reset-password`: body tùy chọn; response đổi từ `204` sang `200` với
    `{ "temporaryPassword": ... }` (chuỗi vừa sinh hoặc `null`).
- FE (`feature/fe-identity`): cho phép để trống ô mật khẩu tạm, thêm checkbox mặc định bật, thêm
  hộp hiển thị mật khẩu vừa sinh (nút sao chép, cảnh báo không xem lại được); đọc response `200`
  của `reset-password`.
- Không thêm cột, không thêm migration.
- Để sau v1: hạn dùng của mật khẩu tạm (vd hết hạn sau 72 giờ nếu chưa đổi), cần thêm cột; OTP
  hoặc passkey.

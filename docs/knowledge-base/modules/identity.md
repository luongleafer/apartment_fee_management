# Module identity

> Trạng thái: Nháp · Phụ trách: Sơn · Package: `com.bluemoon.identity`

## Trách nhiệm

- Đăng nhập, phát hành và kiểm tra JWT.
- Quản trị tài khoản thành viên Ban quản trị: tạo, sửa, phân quyền, khóa/mở, đặt lại mật khẩu.
- Tài khoản tự xem/sửa thông tin cá nhân, đổi mật khẩu.

Không có tự đăng ký ([ADR 0002](../decisions/0002-admin-provisions-accounts.md)). Tài khoản
**không** liên kết với nhân khẩu — cư dân không đăng nhập
([ADR 0003](../decisions/0003-only-board-members-use-the-system.md)).

## Dữ liệu

### `user_account`

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `username` | VARCHAR(50) | UNIQUE, NOT NULL | Tên đăng nhập |
| `password_hash` | VARCHAR(100) | NOT NULL | BCrypt |
| `full_name` | VARCHAR(100) | NOT NULL | |
| `email` | VARCHAR(100) | UNIQUE | |
| `phone` | VARCHAR(15) | | |
| `role` | VARCHAR(20) | NOT NULL | `ADMIN` \| `ACCOUNTANT` \| `STAFF` |
| `status` | VARCHAR(20) | NOT NULL | `ACTIVE` \| `LOCKED` |
| `must_change_password` | BOOLEAN | NOT NULL | `true` khi vừa tạo hoặc vừa được đặt lại mật khẩu |
| `created_by` | BIGINT | FK → `user_account.id`, NULL | ADMIN tạo tài khoản này |
| `created_at` | DATETIME | NOT NULL | |
| `last_login_at` | DATETIME | NULL | |
| `password_changed_at` | DATETIME | NULL | Thời điểm đổi/đặt lại mật khẩu gần nhất (giờ Việt Nam, theo giây nguyên); token có `iat < password_changed_at` bị từ chối |

## Ma trận phân quyền

> Đề xuất — chờ team chốt ([00-overview.md](../00-overview.md#các-điểm-cần-chốt), mục 1).

| Chức năng                                                       | ADMIN | ACCOUNTANT | STAFF |
| --------------------------------------------------------------- | :---: | :--------: | :---: |
| Quản trị tài khoản (tạo, phân quyền, khóa/mở, đặt lại mật khẩu) |   ✅   |     ❌      |   ❌   |
| Xem/sửa thông tin cá nhân, đổi mật khẩu của mình                |   ✅   |     ✅      |   ✅   |
| Căn hộ, hộ, nhân khẩu, tạm trú/tạm vắng — thêm, sửa             |   ✅   |  👁️ xem   |   ✅   |
| Xuất thông tin dân cư cho cơ quan chức năng                     |   ✅   |     ❌      |   ✅   |
| Loại phí, đơn giá, đợt thu                                      |   ✅   |     ✅      |   ❌   |
| Phát hành đợt thu                                               |   ✅   |     ✅      |   ❌   |
| Ghi nhận thu tiền, in phiếu thu, in thông báo thu tiền          |   ✅   |     ✅      |   ❌   |
| Hủy khoản đã thu                                                |   ✅   |     ❌      |   ❌   |
| Tra cứu, thống kê                                               |   ✅   |     ✅      |   ✅   |

Hiện thực bằng `@PreAuthorize("hasRole('ADMIN')")`, `hasAnyRole('ADMIN','ACCOUNTANT')`... trên
từng endpoint. Authority trong Spring là `ROLE_<role>`; claim `role` trong JWT không có tiền tố.

## Quy tắc nghiệp vụ

1. Mật khẩu băm BCrypt; không bao giờ trả `password_hash` qua API hoặc ghi ra log.
2. Mật khẩu: tối thiểu 8 ký tự, tối đa 72 byte UTF-8 (giới hạn của BCrypt; chữ có dấu chiếm
   2–3 byte), có cả chữ và số. Khi đăng nhập, mật khẩu dài quá 72 byte UTF-8 bị từ chối ngay với
   `401 BAD_CREDENTIALS` (trước khi gọi `BCryptPasswordEncoder.matches` để tránh cắt ngầm); tương
   tự `currentPassword` quá 72 byte ở `PUT /me/password` trả `422 WRONG_CURRENT_PASSWORD`.
3. Tài khoản mới hoặc vừa đặt lại mật khẩu có `mustChangePassword = true`. Khi cờ này bật, chỉ
   gọi được `/auth/*`, `GET /me`, `PUT /me/password`; endpoint khác trả `403`
   `PASSWORD_CHANGE_REQUIRED`.
   Lưu ý: allowlist của bộ lọc này phủ toàn bộ `/api/auth/**`, nên endpoint mới đặt dưới
   `/api/auth/` sẽ lọt qua chốt chặn. Endpoint mới (kể cả quản trị tài khoản) **không** được đặt
   dưới `/api/auth/` (dùng `/admin/users/...`).
4. ADMIN **không** được tự khóa hay tự hạ quyền của chính mình (`422 SELF_MODIFICATION_NOT_ALLOWED`).
5. Hệ thống luôn còn **ít nhất một** ADMIN `ACTIVE` (`422 LAST_ADMIN`).
6. Không xóa tài khoản (thanh toán tham chiếu tới người thu) — chỉ khóa.
7. Tài khoản `LOCKED`: đăng nhập trả `401 ACCOUNT_LOCKED`; token cũ bị từ chối ngay ở request
   kế tiếp.
8. Khởi tạo: lần chạy đầu, nếu chưa có ADMIN nào, tạo tài khoản `admin` với mật khẩu lấy từ
   biến môi trường `ADMIN_INIT_PASSWORD`, `mustChangePassword = true`.
9. Thu hồi token khi đổi mật khẩu: khi `password_changed_at` khác `NULL`, mọi JWT có `iat < password_changed_at`
   (so sánh chặt theo giây nguyên, quy đổi theo múi giờ của bean `Clock`) đều bị `JwtAuthenticationFilter` từ chối
   với `401 UNAUTHORIZED` (`"Phiên đăng nhập không hợp lệ hoặc đã hết hạn"`). Token mới cấp trong cùng thao tác đổi
   mật khẩu có `iat == password_changed_at` nên vẫn hợp lệ. Giới hạn đã biết: token cũ được phát hành trong đúng
   cùng một giây với thời điểm đổi mật khẩu sẽ không bị thu hồi ngay.
10. Một đường ghi duy nhất cho mật khẩu: mọi thao tác đổi/đặt lại mật khẩu (`PUT /me/password` và sau này là
    `POST /admin/users/{id}/reset-password`) đều phải đi qua `UserAccount#changePassword(newHash, changedAt)` để
    cập nhật đồng thời `password_hash` và `password_changed_at`.
11. Mật khẩu tạm do ADMIN nhập hoặc server sinh ([ADR 0010](../decisions/0010-temporary-password-entered-or-generated.md)): `temporaryPassword` ở
    `POST /admin/users` và `POST /admin/users/{id}/reset-password` là tùy chọn. Có giá trị thì dùng giá trị đó (phải
    thỏa quy tắc 2). Bỏ trống, chỉ có khoảng trắng hoặc không gửi thì server sinh 12 ký tự bằng `SecureRandom`, gồm chữ
    hoa, chữ thường, chữ số, bỏ các ký tự dễ nhầm `0`, `O`, `o`, `1`, `I`, `l`; luôn có ít nhất một chữ hoa, một chữ
    thường, một chữ số. Response luôn có `temporaryPassword`: chuỗi vừa sinh, hoặc `null` nếu ADMIN tự nhập. Chuỗi sinh
    ra chỉ trả về **một lần**; server chỉ lưu bản băm, không ghi log, không có endpoint xem lại. FE mặc định chọn
    "Tạo mật khẩu ngẫu nhiên". Không áp dụng cho tài khoản `admin` khởi tạo (quy tắc 8).

## API

Quy ước chung: [04-api-conventions.md](../04-api-conventions.md). Path tính từ `/api`.

| Method | Path | Role | Trạng thái | Thay cho API cũ |
|---|---|---|---|---|
| POST | `/auth/login` | public | 🟢 implemented | `POST /api/auth/login` (giữ path, đổi response sang JSON) |
| GET | `/me` | all | 🟢 implemented | `GET /api/user/home` |
| PUT | `/me` | all | 🟡 planned | — |
| PUT | `/me/password` | all | 🟢 implemented | `GET` + `POST /api/user/change-password`, `/admin/change-password` |
| GET | `/admin/users` | ADMIN | 🟡 planned | `GET /api/admin/users` |
| GET | `/admin/users/{id}` | ADMIN | 🟡 planned | `GET /api/admin/users/edit/{id}`, `GET /api/admin/users/resident-info/{id}` |
| POST | `/admin/users` | ADMIN | 🟡 planned | `POST /api/admin/users/add` |
| PUT | `/admin/users/{id}` | ADMIN | 🟡 planned | `POST /api/admin/users/edit/{id}` |
| PUT | `/admin/users/{id}/role` | ADMIN | 🟡 planned | `POST /api/admin/users/edit/{id}` (phần vai trò) |
| PUT | `/admin/users/{id}/status` | ADMIN | 🟡 planned | `POST /api/admin/users/activate/{id}`, `/deactivate/{id}`, `/batch/activate` |
| POST | `/admin/users/{id}/reset-password` | ADMIN | 🟡 planned | `POST /api/auth/forgot-password` + `/reset-password` |
| — | — | — | — | `POST /api/admin/users/delete/{id}`, `/batch/delete` — **bỏ**, dùng khóa tài khoản |

### `POST /auth/login`

Request:

```json
{ "username": "ketoan01", "password": "••••••••" }
```

Response `200`:

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "expiresAt": "2026-12-08T11:30:00",
  "user": {
    "id": 3,
    "username": "ketoan01",
    "fullName": "Nguyễn Văn A",
    "role": "ACCOUNTANT",
    "mustChangePassword": true
  }
}
```

Lỗi: `401 BAD_CREDENTIALS` (kể cả khi mật khẩu dài quá 72 byte UTF-8 hoặc sai mật khẩu trên tài khoản bị khóa), `401 ACCOUNT_LOCKED`.

### `GET /me` · `PUT /me`

Response `GET` (và body `PUT`, bỏ các trường chỉ đọc):

```json
{
  "id": 3,
  "username": "ketoan01",
  "fullName": "Nguyễn Văn A",
  "email": "a@example.com",
  "phone": "0912345678",
  "role": "ACCOUNTANT",
  "mustChangePassword": false,
  "lastLoginAt": "2026-12-08T09:30:00"
}
```

`PUT /me` chỉ sửa được `fullName`, `email`, `phone`.

### `PUT /me/password`

Request:

```json
{ "currentPassword": "••••••••", "newPassword": "••••••••" }
```

Response `200` (cùng dạng `LoginResponse` như `POST /auth/login`):

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "expiresAt": "2026-12-08T17:30:00",
  "user": {
    "id": 3,
    "username": "ketoan01",
    "fullName": "Nguyễn Văn A",
    "role": "ACCOUNTANT",
    "mustChangePassword": false
  }
}
```

- Thành công: cập nhật `password_changed_at`, đặt `mustChangePassword = false`, và trả token mới cấp cùng thời điểm đó. Các token cấp trước thời điểm đổi mật khẩu sẽ bị từ chối với `401 UNAUTHORIZED`.
- Thất bại (`422 WRONG_CURRENT_PASSWORD` kể cả khi `currentPassword` dài quá 72 byte UTF-8; `422 PASSWORD_UNCHANGED` khi mật khẩu mới trùng mật khẩu hiện tại — nếu không chặn, tài khoản bị bắt đổi mật khẩu có thể "đổi" sang chính mật khẩu khởi tạo để bỏ qua bước này; hoặc `400 VALIDATION_ERROR` khi mật khẩu mới yếu/dài quá 72 byte UTF-8): không thay đổi `password_changed_at`, token đang dùng không bị thu hồi.
- Người dùng lấy từ JWT — request **không** gửi `userId`.
- **Lưu ý cho FE:** sau khi `PUT /me/password` trả `200`, phải lưu ngay `token` mới từ response vào storage; nếu tiếp tục gửi token cũ ở request sau sẽ nhận `401 UNAUTHORIZED`.

### `GET /admin/users`

Query: `keyword` (username/họ tên), `role`, `status`, `page`, `size`, `sort`.
Response: trang (xem quy ước phân trang) gồm các phần tử:

```json
{
  "id": 3,
  "username": "ketoan01",
  "fullName": "Nguyễn Văn A",
  "email": "a@example.com",
  "phone": "0912345678",
  "role": "ACCOUNTANT",
  "status": "ACTIVE",
  "lastLoginAt": "2026-12-08T09:30:00",
  "createdAt": "2026-12-01T08:00:00"
}
```

### `POST /admin/users`

```json
{
  "username": "ketoan01",
  "fullName": "Nguyễn Văn A",
  "email": "a@example.com",
  "phone": "0912345678",
  "role": "ACCOUNTANT",
  "temporaryPassword": null
}
```

`temporaryPassword` tùy chọn (quy tắc 11): `null`, không gửi hoặc bỏ trống thì server tự sinh; có giá trị thì phải
thỏa quy tắc mật khẩu.

Response `201`: tài khoản vừa tạo (cùng dạng phần tử của `GET /admin/users`) kèm `temporaryPassword`
(chuỗi vừa sinh, hoặc `null` nếu ADMIN tự nhập):

```json
{
  "id": 3,
  "username": "ketoan01",
  "fullName": "Nguyễn Văn A",
  "email": "a@example.com",
  "phone": "0912345678",
  "role": "ACCOUNTANT",
  "status": "ACTIVE",
  "lastLoginAt": null,
  "createdAt": "2026-12-12T09:00:00",
  "temporaryPassword": "Xk7mPq2RtW9a"
}
```

`temporaryPassword` chỉ có ở response này; `GET /admin/users` và `GET /admin/users/{id}` không bao
giờ trả nó. Khi có giá trị, FE hiển thị cho ADMIN sao chép ngay và báo rõ là không xem lại được.

Lỗi: `409 CONFLICT` (trùng username/email), `400 VALIDATION_ERROR`.

### `PUT /admin/users/{id}/role` · `PUT /admin/users/{id}/status`

```json
{ "role": "STAFF" }
```

```json
{ "status": "LOCKED" }
```

`200` + tài khoản sau khi đổi. Lỗi: `422 SELF_MODIFICATION_NOT_ALLOWED`, `422 LAST_ADMIN`.

### `POST /admin/users/{id}/reset-password`

Body tùy chọn, quy tắc như `POST /admin/users` (quy tắc 11). Không gửi body, gửi `{}` hoặc
`{ "temporaryPassword": null }` thì server sinh. ADMIN tự nhập:

```json
{ "temporaryPassword": "••••••••" }
```

Response `200` (cả hai trường hợp):

```json
{ "temporaryPassword": "Hn4vBz8KqTe3" }
```

`temporaryPassword` là chuỗi vừa sinh, hoặc `null` nếu ADMIN tự nhập. Đặt `mustChangePassword = true`, cập nhật `password_changed_at` (qua `UserAccount#changePassword`) để thu hồi toàn bộ token cũ của tài khoản đó. Chuỗi sinh ra chỉ trả về một lần, như ở `POST /admin/users`.

## Luồng đăng nhập

```mermaid
sequenceDiagram
    actor U as Thành viên BQT
    participant FE as React
    participant A as identity
    participant DB as MySQL

    U->>FE: Nhập username, password
    FE->>A: POST /auth/login
    A->>DB: Tìm user_account theo username
    alt sai mật khẩu
        A-->>FE: 401 BAD_CREDENTIALS
    else tài khoản bị khóa
        A-->>FE: 401 ACCOUNT_LOCKED
    else hợp lệ
        A->>DB: Cập nhật last_login_at
        A-->>FE: 200 { token, user }
        FE->>FE: Lưu token; mustChangePassword → màn hình đổi mật khẩu
    end
```

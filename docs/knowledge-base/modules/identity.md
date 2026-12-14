# Module identity

> Trạng thái: Nháp · Phụ trách: Sơn · Package: `com.bluemoon.identity`

## Trách nhiệm

- Đăng nhập, phát hành và kiểm tra JWT.
- Quản trị tài khoản thành viên Ban quản trị: tạo, sửa, phân quyền, khóa/mở, đặt lại mật khẩu.
- Tài khoản tự xem/sửa thông tin cá nhân, đổi mật khẩu.
- Cho module khác tra tên tài khoản theo id qua `identity/api/` (xem [API nội bộ](#api-nội-bộ-cho-module-khác)).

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

| Chức năng | ADMIN | ACCOUNTANT | STAFF |
|---|:-:|:-:|:-:|
| Quản trị tài khoản (tạo, phân quyền, khóa/mở, đặt lại mật khẩu) | ✅ | ❌ | ❌ |
| Xem/sửa thông tin cá nhân, đổi mật khẩu của mình | ✅ | ✅ | ✅ |
| Căn hộ, hộ, nhân khẩu, tạm trú/tạm vắng — thêm, sửa | ✅ | 👁️ xem | ✅ |
| Xuất thông tin dân cư cho cơ quan chức năng | ✅ | ❌ | ✅ |
| Loại phí, đơn giá, đợt thu | ✅ | ✅ | ❌ |
| Phát hành đợt thu | ✅ | ✅ | ❌ |
| Ghi nhận thu tiền, in phiếu thu, in thông báo thu tiền | ✅ | ✅ | ❌ |
| Hủy khoản đã thu | ✅ | ❌ | ❌ |
| Tra cứu, thống kê | ✅ | ✅ | ✅ |

Hiện thực bằng `@PreAuthorize("hasRole('ADMIN')")`, `hasAnyRole('ADMIN','ACCOUNTANT')`... trên
từng endpoint. Authority trong Spring là `ROLE_<role>`; claim `role` trong JWT không có tiền tố.

## Quy tắc nghiệp vụ

1. Mật khẩu băm BCrypt; không bao giờ trả `password_hash` qua API hoặc ghi ra log.
2. Mật khẩu: tối thiểu 8 ký tự, tối đa 72 byte UTF-8 (giới hạn của BCrypt; chữ có dấu chiếm
   2–3 byte), có cả chữ và số. Khi đăng nhập, mật khẩu dài quá 72 byte UTF-8 bị từ chối ngay với
   `401 BAD_CREDENTIALS` (trước khi gọi `BCryptPasswordEncoder.matches` để tránh cắt ngầm); tương
   tự `currentPassword` quá 72 byte ở `PUT /me/password` trả `422 WRONG_CURRENT_PASSWORD`.
3. Tài khoản mới hoặc vừa đặt lại mật khẩu có `mustChangePassword = true`. Khi cờ này bật, chỉ
   gọi được `/auth/*`, `GET /me`, `PUT /me/password`; endpoint khác — bao gồm `PUT /me` và toàn bộ
   `/admin/users/**` — trả `403` `PASSWORD_CHANGE_REQUIRED`.
   Lưu ý: allowlist của bộ lọc này phủ toàn bộ `/api/auth/**`, nên endpoint mới đặt dưới
   `/api/auth/` sẽ lọt qua chốt chặn. Endpoint mới (kể cả quản trị tài khoản) **không** được đặt
   dưới `/api/auth/` (dùng `/admin/users/...`).
4. ADMIN **không** được tự khóa, tự đổi vai trò (`PUT /admin/users/{id}/role|status`) hay tự đặt
   lại mật khẩu qua `/admin/users/{id}/reset-password` (`422 SELF_MODIFICATION_NOT_ALLOWED`);
   muốn tự đổi mật khẩu thì dùng `PUT /me/password`. Riêng đổi vai trò/trạng thái, nếu giá trị mới
   **trùng giá trị hiện tại** thì trả `200`, không đổi gì và không ghi audit log, **kể cả khi là
   chính mình**.
5. Hệ thống luôn còn **ít nhất một** ADMIN `ACTIVE` (`422 LAST_ADMIN`). Thứ tự kiểm tra khi đổi
   vai trò/trạng thái: tìm tài khoản (`404 NOT_FOUND`) → trùng giá trị hiện tại (`200`, no-op) →
   tự thao tác (`422 SELF_MODIFICATION_NOT_ALLOWED`) → vi phạm ADMIN cuối cùng (`422 LAST_ADMIN`).
   Vì người gọi luôn là một ADMIN `ACTIVE` và không được tự hạ quyền/tự khóa, `LAST_ADMIN` chỉ xảy
   ra khi **hai ADMIN thao tác đồng thời** (vd. A khóa B và B khóa A cùng lúc). Hệ thống luôn khóa
   nhóm ADMIN `ACTIVE` theo `id` tăng dần (`SELECT ... FOR UPDATE`) trước rồi mới khóa dòng đích để
   tránh race condition và deadlock.
6. Không xóa tài khoản (thanh toán tham chiếu tới người thu) — chỉ khóa.
7. Hiệu lực ngay ở request kế tiếp (filter đọc lại trạng thái, vai trò và `password_changed_at` từ
   CSDL ở mỗi request):
   - Tài khoản `LOCKED`: đăng nhập trả `401 ACCOUNT_LOCKED`; token cũ bị từ chối ngay với
     `401 ACCOUNT_LOCKED` (khi được mở khóa lại, token cũ còn hạn dùng lại được bình thường).
     Nếu token cũ đồng thời đã bị thu hồi do đặt lại mật khẩu thì nhận `401 UNAUTHORIZED`
     (kiểm tra thu hồi chạy trước kiểm tra khóa).
   - ADMIN bị hạ quyền (`ACCOUNTANT`/`STAFF`): token cũ lập tức nhận `403 FORBIDDEN` khi gọi các
     endpoint quản trị.
   - Tài khoản bị đặt lại mật khẩu: mọi token cũ cấp trước `password_changed_at` bị từ chối ngay với
     `401 UNAUTHORIZED` (xem quy tắc 9).
8. Khởi tạo: lần chạy đầu, nếu chưa có ADMIN nào, tạo tài khoản `admin` với mật khẩu lấy từ
   biến môi trường `ADMIN_INIT_PASSWORD`, `mustChangePassword = true`.
9. Thu hồi token khi đổi mật khẩu: khi `password_changed_at` khác `NULL`, mọi JWT có `iat < password_changed_at`
   (so sánh chặt theo giây nguyên, quy đổi theo múi giờ của bean `Clock`) đều bị `JwtAuthenticationFilter` từ chối
   với `401 UNAUTHORIZED` (`"Phiên đăng nhập không hợp lệ hoặc đã hết hạn"`). Token mới cấp trong cùng thao tác đổi
   mật khẩu có `iat == password_changed_at` nên vẫn hợp lệ. Giới hạn đã biết: token cũ được phát hành trong đúng
   cùng một giây với thời điểm đổi mật khẩu sẽ không bị thu hồi ngay.
10. Một đường ghi duy nhất cho mật khẩu: mọi thao tác ghi mật khẩu trong nghiệp vụ (`POST /admin/users`,
    `PUT /me/password`, `POST /admin/users/{id}/reset-password`; ngoại trừ `AdminBootstrap`) đều đi qua
    `UserAccount#changePassword(newHash, changedAt)` để cập nhật đồng thời `password_hash` và `password_changed_at`.
11. Mật khẩu tạm do ADMIN nhập hoặc server sinh ([ADR 0010](../decisions/0010-temporary-password-entered-or-generated.md)): `temporaryPassword` ở
    `POST /admin/users` và `POST /admin/users/{id}/reset-password` là tùy chọn. Có giá trị thì dùng giá trị đó (phải
    thỏa quy tắc 2). Bỏ trống, chỉ có khoảng trắng hoặc không gửi thì server sinh 12 ký tự bằng `SecureRandom`, gồm chữ
    hoa, chữ thường, chữ số, bỏ các ký tự dễ nhầm `0`, `O`, `o`, `1`, `I`, `l`; luôn có ít nhất một chữ hoa, một chữ
    thường, một chữ số. Response luôn có `temporaryPassword`: chuỗi vừa sinh, hoặc `null` nếu ADMIN tự nhập. Chuỗi sinh
    ra chỉ trả về **một lần**; server chỉ lưu bản băm, không ghi log, không có endpoint xem lại. FE mặc định chọn
    "Tạo mật khẩu ngẫu nhiên". Không áp dụng cho tài khoản `admin` khởi tạo (quy tắc 8).
12. Định dạng và chuẩn hóa trường tài khoản (chuẩn hóa diễn ra trước khi chạy Bean Validation):
    - `username`: bắt buộc, khớp `^[A-Za-z0-9][A-Za-z0-9._-]{1,48}[A-Za-z0-9]$` (3–50 ký tự, chỉ
      gồm chữ không dấu, số, `.`, `_`, `-`; bắt đầu và kết thúc bằng chữ hoặc số), trim và **lưu
      chữ thường** (chuỗi rỗng/toàn khoảng trắng thành `null` → lỗi `@NotBlank`). Khi đăng nhập
      (`POST /auth/login`), `username` cũng được trim và chuyển về chữ thường trước khi tra cứu.
    - `fullName`: bắt buộc, trim khoảng trắng hai đầu (chuỗi rỗng/toàn khoảng trắng thành `null`),
      tối đa 100 ký tự.
    - `email`: không bắt buộc; trim; chuỗi rỗng hoặc toàn khoảng trắng → `null`; lưu chữ thường;
      đúng định dạng email, tối đa 100 ký tự.
    - `phone`: không bắt buộc; trim; chuỗi rỗng hoặc toàn khoảng trắng → `null`; khớp `^0\d{9}$`
      (10 chữ số, bắt đầu bằng số `0`).
    - Nhiều tài khoản có thể cùng để `email = null` hoặc `phone = null`.
13. Trùng `username` / `email`: kiểm tra không phân biệt hoa thường (khớp collation
    `utf8mb4_unicode_ci` trên MySQL) → `409 CONFLICT` (khi sửa profile, giữ lại email của chính tài
    khoản đó kể cả khác hoa thường vẫn hợp lệ).
14. Sửa thông tin cá nhân (`PUT /me` và `PUT /admin/users/{id}`) là **thay thế toàn bộ** 3 trường
    `fullName`, `email`, `phone`: không gửi hoặc để trống/toàn khoảng trắng `email`/`phone` đồng
    nghĩa với xóa giá trị (`null`). Sửa profile không đổi mật khẩu, `last_login_at`,
    `password_changed_at` và **không** thu hồi token đang dùng.
15. Tìm kiếm và sắp xếp ở `GET /admin/users`:
    - `keyword`: tìm chuỗi con trong `username` hoặc `fullName`, không phân biệt hoa thường; các ký
      tự `%`, `_`, `\` được escape và hiểu theo nghĩa đen (không khớp lan). Trên MySQL với collation
      `utf8mb4_unicode_ci`, tìm kiếm `keyword` **không phân biệt dấu** (ví dụ `van a` khớp
      `"Nguyễn Văn A"`). `keyword` rỗng hoặc toàn khoảng trắng bị bỏ qua.
    - `sort`: chỉ chấp nhận các trường trong whitelist `username`, `fullName`, `role`, `status`,
      `createdAt`, `lastLoginAt`; mặc định `createdAt,desc` (`size = 20`); luôn nối thêm khóa phụ
      `id,desc` để phân trang ổn định khi giá trị sắp xếp trùng nhau. Trường ngoài whitelist →
      `400 VALIDATION_ERROR`.
16. Hạn chế đã biết khi đặt lại mật khẩu đồng thời: `POST /admin/users/{id}/reset-password` không
    khóa dòng; nếu hai lần đặt lại mật khẩu chạy đồng thời (hoặc đua với `PUT /me/password`), giao
    dịch commit sau thắng nên mật khẩu tạm hiển thị ở lần trước có thể không còn đúng — khi đó ADMIN
    chỉ cần đặt lại mật khẩu một lần nữa.

## API nội bộ (cho module khác)

Không phải REST endpoint: là interface Java trong `com.bluemoon.identity.api`, module khác inject và
gọi trực tiếp. Đây là cách duy nhất module khác được đọc thông tin tài khoản
([02-architecture.md](../02-architecture.md#điểm-nối-giữa-identity-và-module-khác)).

| Method | Trả về | Dùng bởi | Ghi chú |
|---|---|---|---|
| `AccountQueryService.getAccountSummaries(Collection<Long> ids)` | `Map<Long, AccountSummaryDTO>` | `billing` (tên người thu `payment.collected_by`) | Một query cho cả danh sách; bỏ qua `null` và id trùng; id không tồn tại thì không có trong map; đầu vào rỗng trả map rỗng; tài khoản `LOCKED` vẫn trả về |

`AccountSummaryDTO(Long id, String fullName)`. Không trả `username`, `email`, `phone`, `role`,
`status`: email và phone là dữ liệu nhạy cảm (xem [Audit log](#audit-log)), các trường còn lại module
khác chưa cần. Thêm trường thì sửa ở identity và cập nhật bảng này.

## API

Quy ước chung: [04-api-conventions.md](../04-api-conventions.md). Path tính từ `/api`.

| Method | Path | Role | Trạng thái | Thay cho API cũ |
|---|---|---|---|---|
| POST | `/auth/login` | public | 🟢 implemented | `POST /api/auth/login` (giữ path, đổi response sang JSON) |
| GET | `/me` | all | 🟢 implemented | `GET /api/user/home` |
| PUT | `/me` | all | 🟢 implemented | — |
| PUT | `/me/password` | all | 🟢 implemented | `GET` + `POST /api/user/change-password`, `/admin/change-password` |
| GET | `/admin/users` | ADMIN | 🟢 implemented | `GET /api/admin/users` |
| GET | `/admin/users/{id}` | ADMIN | 🟢 implemented | `GET /api/admin/users/edit/{id}`, `GET /api/admin/users/resident-info/{id}` |
| POST | `/admin/users` | ADMIN | 🟢 implemented | `POST /api/admin/users/add` |
| PUT | `/admin/users/{id}` | ADMIN | 🟢 implemented | `POST /api/admin/users/edit/{id}` |
| PUT | `/admin/users/{id}/role` | ADMIN | 🟢 implemented | `POST /api/admin/users/edit/{id}` (phần vai trò) |
| PUT | `/admin/users/{id}/status` | ADMIN | 🟢 implemented | `POST /api/admin/users/activate/{id}`, `/deactivate/{id}`, `/batch/activate` |
| POST | `/admin/users/{id}/reset-password` | ADMIN | 🟢 implemented | `POST /api/auth/forgot-password` + `/reset-password` |
| — | — | — | — | `POST /api/admin/users/delete/{id}`, `/batch/delete` — **bỏ**, dùng khóa tài khoản |

### `POST /auth/login`

Request (`username` được trim và chuyển về chữ thường trước khi tra cứu):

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

Response `GET` (và response `200` của `PUT`):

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

Request `PUT /me`:

```json
{
  "fullName": "Nguyễn Văn A",
  "email": "a@example.com",
  "phone": "0912345678"
}
```

- `PUT /me` chỉ sửa và **thay thế toàn bộ** 3 trường `fullName`, `email`, `phone`: không gửi hoặc để trống `email`/`phone` đồng nghĩa với xóa giá trị (`null`). Không thu hồi token.
- Khi `mustChangePassword = true`, `PUT /me` bị chặn với `403 PASSWORD_CHANGE_REQUIRED` (khác với `GET /me` và `PUT /me/password`).
- Lỗi: `400 VALIDATION_ERROR`, `403 PASSWORD_CHANGE_REQUIRED`, `409 CONFLICT` (`"Email đã được dùng cho tài khoản khác"`).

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

Query: `keyword` (chuỗi con trong `username`/`fullName`, không phân biệt hoa thường, `%`/`_`/`\` hiểu theo nghĩa đen; trên MySQL `utf8mb4_unicode_ci` không phân biệt dấu), `role`, `status`, `page` (mặc định `0`), `size` (mặc định `20`), `sort` (whitelist: `username`, `fullName`, `role`, `status`, `createdAt`, `lastLoginAt`; mặc định `createdAt,desc`; luôn nối khóa phụ `id,desc`).
Response `200`: trang (xem quy ước phân trang) gồm các phần tử (không bao giờ có `passwordHash` hay `temporaryPassword`):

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

Lỗi: `400 VALIDATION_ERROR` (`"Trường sắp xếp không hợp lệ"` khi `sort` ngoài whitelist; `"Dữ liệu không hợp lệ"` khi `role`/`status` không đúng enum).

### `GET /admin/users/{id}`

Response `200`: trả cùng dạng phần tử của `GET /admin/users` (không có `passwordHash` hay `temporaryPassword`).

Lỗi: `404 NOT_FOUND` (`"Không tìm thấy tài khoản"`).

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

`temporaryPassword` tùy chọn (quy tắc 11): `null`, không gửi hoặc chỉ gồm khoảng trắng thì server tự sinh; có giá trị thì giữ nguyên (không trim) và phải thỏa quy tắc mật khẩu. Các trường `username`, `fullName`, `email`, `phone` được chuẩn hóa theo quy tắc 12 trước khi validate.

Response `201`: dạng phẳng gồm các trường của `GET /admin/users/{id}` cộng trực tiếp `temporaryPassword` (chuỗi vừa sinh, hoặc `null` nếu ADMIN tự nhập; không bọc trong `user`):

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

Lỗi: `409 CONFLICT` (`"Tên đăng nhập đã tồn tại"`, `"Email đã được dùng cho tài khoản khác"`, hoặc `"Tên đăng nhập hoặc email đã tồn tại"` khi xảy ra race condition), `400 VALIDATION_ERROR`.

### `PUT /admin/users/{id}`

Dùng cùng dạng body với `PUT /me` (`fullName`, `email`, `phone` — thay thế toàn bộ 3 trường; bỏ trống hoặc không gửi `email`/`phone` đồng nghĩa với xóa giá trị thành `null`). Không thay đổi `username`, `role`, `status` và không thu hồi token.

Response `200`: tài khoản sau khi sửa (cùng dạng phần tử của `GET /admin/users`).

Lỗi: `404 NOT_FOUND` (`"Không tìm thấy tài khoản"`), `409 CONFLICT` (`"Email đã được dùng cho tài khoản khác"`), `400 VALIDATION_ERROR`.

### `PUT /admin/users/{id}/role` · `PUT /admin/users/{id}/status`

```json
{ "role": "STAFF" }
```

```json
{ "status": "LOCKED" }
```

- Response `200`: tài khoản sau khi đổi (cùng dạng phần tử của `GET /admin/users`). Nếu giá trị mới trùng giá trị hiện tại → trả `200`, không đổi gì và không ghi audit log (kể cả khi thao tác trên chính mình).
- Thứ tự kiểm tra: validation body (`400 VALIDATION_ERROR`, tầng MVC) → (khóa nhóm ADMIN `ACTIVE` theo `id` tăng dần rồi khóa dòng đích) `404 NOT_FOUND` → trùng giá trị (`200`) → `422 SELF_MODIFICATION_NOT_ALLOWED` → `422 LAST_ADMIN`.
- Hiệu lực ngay: khóa tài khoản → token cũ bị từ chối với `401 ACCOUNT_LOCKED` (mở khóa lại thì token cũ còn hạn dùng tiếp được); hạ quyền ADMIN → token cũ lập tức nhận `403 FORBIDDEN` ở các endpoint quản trị.
- Lỗi: `400 VALIDATION_ERROR` (thiếu trường hoặc enum không hợp lệ), `404 NOT_FOUND`, `422 SELF_MODIFICATION_NOT_ALLOWED`, `422 LAST_ADMIN`.

### `POST /admin/users/{id}/reset-password`

Body tùy chọn, quy tắc mật khẩu tạm như `POST /admin/users` (quy tắc 11). Các trường hợp server tự sinh: không gửi body (không cần header `Content-Type`), gửi body rỗng kèm `Content-Type: application/json`, gửi `{}`, hoặc gửi `{ "temporaryPassword": null }` / chuỗi toàn khoảng trắng. Nếu gửi body mà không có `Content-Type: application/json`, hoặc khai báo `Content-Type` khác JSON (kể cả body rỗng) → `415`. ADMIN tự nhập:

```json
{ "temporaryPassword": "••••••••" }
```

Response `200` (luôn có key `temporaryPassword` trong cả hai trường hợp):

```json
{ "temporaryPassword": "Hn4vBz8KqTe3" }
```

- `temporaryPassword` là chuỗi 12 ký tự vừa sinh, hoặc `null` nếu ADMIN tự nhập. Chuỗi sinh ra chỉ trả về một lần, như ở `POST /admin/users`.
- Đặt `mustChangePassword = true`, cập nhật `password_changed_at` (qua `UserAccount#changePassword`) để thu hồi ngay các token cũ (`401 UNAUTHORIZED`; giới hạn cùng giây xem quy tắc 9).
- Không áp dụng cho chính mình (`422 SELF_MODIFICATION_NOT_ALLOWED`; muốn tự đổi mật khẩu thì dùng `PUT /me/password`).
- Thứ tự kiểm tra: validation body (`400 VALIDATION_ERROR`, chạy ở tầng MVC trước khi vào service) → tài khoản tồn tại (`404 NOT_FOUND`) → chặn tự đặt lại mật khẩu (`422 SELF_MODIFICATION_NOT_ALLOWED`).
- Tài khoản đang `LOCKED` vẫn đặt lại mật khẩu được (`200`) và **vẫn giữ trạng thái `LOCKED`** (đăng nhập vẫn trả `401 ACCOUNT_LOCKED` cho đến khi được mở khóa).
- Hạn chế đã biết khi đặt lại mật khẩu đồng thời: xem quy tắc 16.
- Lỗi: `400 VALIDATION_ERROR` (mật khẩu nhập tay yếu hoặc JSON hỏng), `404 NOT_FOUND`, `415` (`VALIDATION_ERROR`, có body nhưng thiếu `Content-Type: application/json`, hoặc `Content-Type` khác JSON kể cả body rỗng), `422 SELF_MODIFICATION_NOT_ALLOWED`.

## Mã lỗi của module

Ngoài các mã chung trong [04-api-conventions.md](../04-api-conventions.md#mã-http-và-mã-lỗi), module `identity` trả các mã và thông điệp sau:

| HTTP | `code` | `message` | Ngữ cảnh |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | `Trường sắp xếp không hợp lệ` | `sort` ở `GET /admin/users` nằm ngoài whitelist |
| 400 | `VALIDATION_ERROR` | `Dữ liệu không hợp lệ` | Lỗi validate trường (`errors` có chi tiết), enum sai hoặc JSON hỏng |
| 401 | `BAD_CREDENTIALS` | `Sai tên đăng nhập hoặc mật khẩu` | Đăng nhập sai thông tin hoặc mật khẩu vượt 72 byte UTF-8 |
| 401 | `ACCOUNT_LOCKED` | `Tài khoản đã bị khóa` | Đăng nhập hoặc gọi API bằng token của tài khoản đang `LOCKED`. Nếu token cũ đồng thời đã bị thu hồi do đặt lại mật khẩu thì nhận `401 UNAUTHORIZED` (kiểm tra thu hồi chạy trước kiểm tra khóa) |
| 403 | `PASSWORD_CHANGE_REQUIRED` | `Bạn cần đổi mật khẩu trước khi tiếp tục` | Gọi endpoint ngoài allowlist (gồm `PUT /me`, `/admin/users/**`) khi `mustChangePassword = true` |
| 404 | `NOT_FOUND` | `Không tìm thấy tài khoản` | `id` không tồn tại ở các endpoint `/admin/users/{id}...` |
| 409 | `CONFLICT` | `Tên đăng nhập đã tồn tại` | Trùng `username` (không phân biệt hoa thường) khi `POST /admin/users` |
| 409 | `CONFLICT` | `Email đã được dùng cho tài khoản khác` | Trùng `email` (không phân biệt hoa thường) khi tạo hoặc sửa profile |
| 409 | `CONFLICT` | `Tên đăng nhập hoặc email đã tồn tại` | Xung đột UNIQUE đồng thời khi `POST /admin/users` |
| 415 | `VALIDATION_ERROR` | `Dữ liệu không hợp lệ` | Gửi `POST /admin/users/{id}/reset-password` có body mà không có `Content-Type: application/json`, hoặc khai báo `Content-Type` khác JSON (kể cả body rỗng) |
| 422 | `WRONG_CURRENT_PASSWORD` | `Mật khẩu hiện tại không đúng` | `PUT /me/password` sai mật khẩu hiện tại hoặc quá 72 byte UTF-8 |
| 422 | `PASSWORD_UNCHANGED` | `Mật khẩu mới phải khác mật khẩu hiện tại` | `PUT /me/password` đặt mật khẩu mới trùng mật khẩu hiện tại |
| 422 | `SELF_MODIFICATION_NOT_ALLOWED` | `Không thể tự khóa, tự đổi quyền hoặc tự đặt lại mật khẩu của chính mình` | ADMIN tự đổi role/status (khác giá trị hiện tại) hoặc tự gọi `reset-password` |
| 422 | `LAST_ADMIN` | `Hệ thống phải còn ít nhất một quản trị viên đang hoạt động` | Hạ quyền hoặc khóa ADMIN `ACTIVE` cuối cùng (xảy ra khi hai ADMIN thao tác đồng thời) |

### Thông điệp validation (`400 VALIDATION_ERROR`, mảng `errors`)

| Trường | Ràng buộc | `message` |
|---|---|---|
| `username` | Bắt buộc (`@NotBlank`) | `Không được để trống` |
| `username` | Định dạng (`@Pattern`) | `Tên đăng nhập 3–50 ký tự, chỉ gồm chữ không dấu, số, dấu chấm, gạch dưới, gạch ngang; bắt đầu và kết thúc bằng chữ hoặc số` |
| `fullName` | Bắt buộc (`@NotBlank`) / Độ dài (`@Size(max = 100)`) | `Không được để trống` / `Họ tên tối đa 100 ký tự` |
| `email` | Định dạng (`@Email`) / Độ dài (`@Size(max = 100)`) | `Email không đúng định dạng` / `Email tối đa 100 ký tự` |
| `phone` | Định dạng (`@Pattern`) | `Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0` |
| `role` | Bắt buộc (`@NotNull`) | `Vui lòng chọn vai trò` |
| `status` | Bắt buộc (`@NotNull`) | `Vui lòng chọn trạng thái` |
| `temporaryPassword` / `newPassword` | Quy tắc mật khẩu (`@ValidPassword`) | `Mật khẩu tối thiểu 8 ký tự (tối đa 72 byte), gồm cả chữ và số` |

## Audit log

Các thao tác thay đổi tài khoản ghi log mức `INFO` theo định dạng `key=value`:

| Sự kiện | Các trường được ghi | Khi nào |
|---|---|---|
| `ACCOUNT_CREATED` | `actorId`, `targetId`, `targetUsername`, `role`, `passwordSource` (`GENERATED` \| `ENTERED`) | `POST /admin/users` thành công |
| `ACCOUNT_PROFILE_UPDATED` | `actorId`, `targetId`, `targetUsername` | `PUT /admin/users/{id}` hoặc `PUT /me` thành công |
| `ACCOUNT_ROLE_CHANGED` | `actorId`, `targetId`, `targetUsername`, `from`, `to` | `PUT /admin/users/{id}/role` thực sự đổi vai trò |
| `ACCOUNT_STATUS_CHANGED` | `actorId`, `targetId`, `targetUsername`, `from`, `to` | `PUT /admin/users/{id}/status` thực sự đổi trạng thái |
| `ACCOUNT_PASSWORD_RESET` | `actorId`, `targetId`, `targetUsername`, `passwordSource` (`GENERATED` \| `ENTERED`) | `POST /admin/users/{id}/reset-password` thành công |

**Bảo mật log:** tuyệt đối **không** ghi mật khẩu, mật khẩu tạm, `passwordHash`, `email` hay `phone` ra log. Các DTO chứa `temporaryPassword` đều override `toString()` để che thành `[REDACTED]`, và `UserAccount` loại trừ `passwordHash` khỏi `toString()`. Khi đổi role/status trùng giá trị hiện tại (`200` no-op), hệ thống không ghi dòng audit log.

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

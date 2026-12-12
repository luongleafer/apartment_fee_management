# Quy ước API

> Trạng thái: Nháp — chờ BE và FE cùng chốt. Sau khi chốt, thay đổi phải qua PR và tag người
> làm FE liên quan vào review.

Áp dụng cho **mọi** endpoint. Danh sách endpoint cụ thể nằm ở mục *API* của từng file module
trong [modules/](modules/). Khi backend có Swagger, Swagger là nguồn chính xác cho chi tiết
request/response; tài liệu này giữ quy tắc chung.

## Chung

- Base URL: `{REACT_APP_API_BASE_URL}/api` — môi trường local: `http://localhost:9090/api`.
  Path trong tài liệu (vd `POST /auth/login`) **tính từ base URL**, tức là đã bao gồm `/api`.
  Riêng cột "Thay cho API cũ" ghi path đầy đủ của template.
- Định dạng JSON, `Content-Type: application/json`. Tên field dạng **camelCase**.
- Ngày: `yyyy-MM-dd` (vd `2026-12-08`). Thời điểm: ISO-8601 không múi giờ, giờ Việt Nam
  (vd `2026-12-08T09:30:00`).
- Tiền: **số nguyên VND** (vd `850000`). Không dùng số thập phân cho tiền.
- Enum: chuỗi IN_HOA như trong code (vd `"MANDATORY"`). FE tự ánh xạ sang nhãn tiếng Việt.
- Trường không có giá trị: trả `null`, không bỏ trường.

## Đặt tên endpoint

- Danh từ số nhiều, kebab-case, dùng đúng HTTP method:

  | Hành động | Method + path |
  |---|---|
  | Danh sách | `GET /households` |
  | Chi tiết | `GET /households/{id}` |
  | Tạo | `POST /households` |
  | Sửa | `PUT /households/{id}` (gửi đủ trường) · `PATCH` nếu chỉ sửa một phần |
  | Xóa | `DELETE /households/{id}` |
  | Tài nguyên con | `GET /households/{id}/residents` |
  | Hành động đặc biệt | `POST /periods/{id}/publish`, `POST /payments/{id}/cancel` |

- **Không** dùng kiểu cũ của template: `POST /edit/{id}`, `POST /delete/{id}`, `GET /list`.
- Chức năng quản trị tài khoản đặt dưới `/admin/users`. Các tài nguyên khác **không** gắn
  tiền tố `/admin`; quyền được kiểm tra bằng role (xem
  [ma trận phân quyền](modules/identity.md#ma-trận-phân-quyền)).
- Tìm kiếm, lọc bằng query param: `GET /households?keyword=1203&status=ACTIVE`.
- Xuất file: `GET /<tài-nguyên>/export?format=xlsx&...` — trả file, có header
  `Content-Disposition: attachment; filename="..."`. File Excel do **backend** sinh.
- In ấn (phiếu thu, thông báo thu tiền): backend **không** sinh PDF, chỉ trả JSON; FE dựng màn
  in và in từ trình duyệt.

## Xác thực

- Đăng nhập: `POST /auth/login` → nhận `token`.
- Mọi request khác gửi header `Authorization: Bearer <token>`.
- JWT claims:

  | Claim | Ý nghĩa |
  |---|---|
  | `sub` | username |
  | `uid` | id tài khoản |
  | `role` | `ADMIN` \| `ACCOUNTANT` \| `STAFF` — **không** có tiền tố `ROLE_` |
  | `iat`, `exp` | thời điểm phát hành, hết hạn (giây, Unix time) |

- Backend kiểm tra lại trạng thái và vai trò hiện tại của tài khoản trong CSDL ở mỗi request,
  nên khóa tài khoản hoặc đổi quyền có hiệu lực ngay.
- FE lấy vai trò từ `user` trong response đăng nhập, và gọi `GET /me` khi tải lại trang.
  **Không** decode JWT để quyết định menu/route: `role` trong token có thể đã cũ.
- Đăng nhập trả `user.mustChangePassword = true` → FE chuyển ngay sang màn đổi mật khẩu.
- **Phân biệt 401 và 403** — FE dựa vào đây để xử lý:

  | Mã | Khi nào | FE làm gì |
  |---|---|---|
  | `401` | Thiếu token, token sai, token hết hạn, tài khoản bị khóa | Xóa token, chuyển về trang đăng nhập |
  | `403` + `code = PASSWORD_CHANGE_REQUIRED` | Tài khoản chưa đổi mật khẩu lần đầu / sau khi được đặt lại | Chuyển sang màn đổi mật khẩu |
  | `403` (code khác) | Đã đăng nhập nhưng vai trò không đủ quyền | Báo "Bạn không có quyền thực hiện thao tác này" |

  Ngoại lệ: `401` của chính `POST /auth/login` (`BAD_CREDENTIALS`, `ACCOUNT_LOCKED`) là lỗi
  đăng nhập — FE hiển thị `message` trên form, **không** chuyển trang.

## Response thành công

- Trả **thẳng** object hoặc mảng, không bọc thêm lớp `data`.
- Tạo mới: `201 Created`, body là object vừa tạo.
- Xóa hoặc hành động không cần trả dữ liệu: `204 No Content`.
- Danh sách có phân trang: query `?page=0&size=20&sort=createdAt,desc` (page bắt đầu từ 0,
  `size` tối đa 100). Response:

  ```json
  {
    "content": [ { "id": 1, "...": "..." } ],
    "page": 0,
    "size": 20,
    "totalElements": 135,
    "totalPages": 7
  }
  ```

## Response lỗi

Mọi lỗi 4xx/5xx dùng **cùng một dạng**:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Dữ liệu không hợp lệ",
  "errors": [
    { "field": "phone", "message": "Số điện thoại phải đủ 10 chữ số" }
  ],
  "timestamp": "2026-12-08T09:30:00"
}
```

- Mã lỗi HTTP nằm ở status code của response (FE đọc `error.response.status`), **không** lặp lại
  trong body.
- `message`: câu tiếng Việt, FE hiển thị thẳng cho người dùng được.
- `code`: mã ổn định để FE xử lý theo logic (không so sánh theo `message`).
- `errors`: chỉ có khi lỗi validate theo từng trường; các lỗi khác để `[]`.
- Không bao giờ trả stack trace hay thông điệp exception thô.

## Mã HTTP và mã lỗi

| HTTP | `code`                     | Khi nào                                                                                    |
| ---- | -------------------------- | ------------------------------------------------------------------------------------------ |
| 200  | —                          | Thành công                                                                                 |
| 201  | —                          | Tạo mới thành công                                                                         |
| 204  | —                          | Thành công, không có body                                                                  |
| 400  | `VALIDATION_ERROR`         | Dữ liệu gửi lên sai định dạng hoặc thiếu                                                   |
| 401  | `UNAUTHORIZED`             | Chưa đăng nhập, token sai hoặc hết hạn                                                     |
| 401  | `ACCOUNT_LOCKED`           | Tài khoản bị khóa                                                                          |
| 401  | `BAD_CREDENTIALS`          | Sai tên đăng nhập hoặc mật khẩu                                                            |
| 403  | `FORBIDDEN`                | Không đủ quyền                                                                             |
| 403  | `PASSWORD_CHANGE_REQUIRED` | Phải đổi mật khẩu trước khi dùng chức năng khác                                            |
| 404  | `NOT_FOUND`                | Không tìm thấy tài nguyên                                                                  |
| 409  | `CONFLICT`                 | Trùng dữ liệu (username, mã căn hộ...) hoặc sai trạng thái (phát hành đợt đã phát hành...) |
| 422  | `BUSINESS_RULE_VIOLATION`  | Vi phạm quy tắc nghiệp vụ (nộp vượt số còn nợ, tự khóa chính mình...)                      |
| 500  | `INTERNAL_ERROR`           | Lỗi không lường trước                                                                      |

Module có thể thêm `code` riêng (vd `PERIOD_ALREADY_PUBLISHED`), ghi trong file module.

Các lỗi tầng framework Spring MVC, firewall bảo mật và lỗi servlet (như `400`, `405`, `415`, `406`, `503`) giữ nguyên HTTP status code gốc và ánh xạ về cùng dạng body lỗi (kể cả khi header `Accept` không phải `application/json`): `404` → `NOT_FOUND`, các lỗi `4xx` khác → `VALIDATION_ERROR`, `5xx` → `INTERNAL_ERROR`.

Mọi response lỗi luôn trả `Content-Type: application/json` bất kể header `Accept`; các endpoint JSON từ chối `Accept` không tương thích bằng `406` trước khi validate hoặc xử lý nghiệp vụ.

Ngoại lệ: request từ origin không nằm trong `CORS_ALLOWED_ORIGINS` bị chặn bằng `403` dạng text (`Invalid CORS request`). Trình duyệt không cho trang đọc response này, nên không trả theo dạng JSON. Cách xử lý lỗi trong code: [02-architecture.md](02-architecture.md#xử-lý-lỗi).

## Trạng thái endpoint

Bảng endpoint trong file module có cột trạng thái:

| Ký hiệu | Ý nghĩa |
|---|---|
| 🟡 planned | Đã chốt contract, backend chưa làm — FE dùng mock được |
| 🟢 implemented | Đã có trên `main` |
| 🔴 deprecated | Sắp bỏ, ghi endpoint thay thế |

Cột **"Thay cho API cũ"** ghi endpoint tương ứng trong code template ban đầu, để FE tìm theo
path cũ khi chuyển sang API mới. Ghi `—` nếu là API mới, ghi **"bỏ"** nếu chức năng cũ nằm
ngoài phạm vi.

## API cũ bị bỏ, không có thay thế

Các endpoint FE template đang gọi nhưng thuộc chức năng ngoài phạm vi (xem
[00-overview.md](00-overview.md#ngoài-phạm-vi)). FE xóa luôn màn hình hoặc đoạn gọi tương ứng.

| API cũ                                                                                                                  | Lý do bỏ                                                                                 |
| ----------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------- |
| `POST /api/auth/register`, `GET /api/auth/send-otp`, `POST /api/auth/verify-otp`, `POST /api/auth/resend-otp`           | Không tự đăng ký ([ADR 0002](decisions/0002-admin-provisions-accounts.md))               |
| `POST /api/auth/forgot-password`, `POST /api/auth/reset-password`                                                       | Quên mật khẩu → ADMIN đặt lại (`POST /admin/users/{id}/reset-password`)                  |
| `GET /api/user/apartment-detail`, các route `/user/*` phía FE                                                           | Cư dân không đăng nhập ([ADR 0003](decisions/0003-only-board-members-use-the-system.md)) |
| `/api/notifications/*`, `POST /api/admin/send-noti`, `/api/admin/notifications/*`, `POST /api/admin/users/batch/notify` | Bỏ thông báo cho cư dân                                                                  |
| `POST /api/payments/process`, `POST /api/webhook/sepay`                                                                 | Bỏ thanh toán trực tuyến                                                                 |
| `POST /admin/activate/{id}` (gọi trong `ApartmentTable.js`, `BillTable.js`)                                             | Không tồn tại ở backend; lỗi copy-paste phía FE                                          |
| `POST /api/residents/a5e324/update/apartment`                                                                           | Endpoint vá dữ liệu của template                                                         |

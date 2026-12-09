# Hướng dẫn cho FE: đọc và theo API contract

> Trạng thái: Nháp

Tài liệu này chỉ chỗ tìm contract và cách làm việc với BE. Quy tắc API chung nằm ở
[04-api-conventions.md](04-api-conventions.md); file này không lặp lại.

## Contract nằm ở đâu

| Cần biết | Xem ở |
|---|---|
| Quy tắc chung: auth, format lỗi, phân trang, ngày, tiền, mã HTTP | [04-api-conventions.md](04-api-conventions.md) |
| Danh sách endpoint + ví dụ request/response của một module | Mục *API* trong `modules/<module>.md` |
| Role nào gọi được gì (để ẩn/hiện menu, nút) | [Ma trận phân quyền](modules/identity.md#ma-trận-phân-quyền) |
| Ý nghĩa field, enum | Mục *Dữ liệu* trong file module, [03-erd.md](03-erd.md) |
| Chi tiết chính xác khi BE đã chạy | Swagger UI của backend (khi có) |

Module → màn hình → người phụ trách BE:

| Module | Màn hình FE | BE phụ trách |
|---|---|---|
| [identity](modules/identity.md) | Đăng nhập, đổi mật khẩu, thông tin cá nhân, quản trị tài khoản | Sơn |
| [residence](modules/residence.md) | Căn hộ, hộ gia đình, nhân khẩu, tạm trú/tạm vắng, xuất dân cư | Sơn |
| [fee](modules/fee.md) | Loại phí, đợt thu | Lượng |
| [billing](modules/billing.md) | Phát hành đợt, công nợ, thu tiền, phiếu thu, thông báo thu tiền | Lượng |
| [reporting](modules/reporting.md) | Dashboard, thống kê, danh sách hộ nợ, xuất Excel | Lượng |

## Đọc bảng endpoint

Mỗi dòng trong bảng *API* của file module có:

- **Method + Path**: tính từ `/api`. `apiConfig.js` đã gắn sẵn `/api`, FE chỉ viết phần sau
  (vd `api.get('/households')`).
- **Role**: role không có trong cột này thì FE ẩn chức năng đó (BE vẫn chặn bằng `403`).
- **Trạng thái**:

  | Trạng thái | FE làm gì |
  |---|---|
  | 🟡 planned | Contract đã có, BE chưa làm. FE dựng màn hình với dữ liệu mock theo ví dụ trong docs |
  | 🟢 implemented | Đã có trên `main`. FE bỏ mock, gọi thật |
  | 🔴 deprecated | Chuyển sang endpoint thay thế được ghi kèm |

- **Thay cho API cũ**: endpoint tương ứng trong code template. Màn hình đang gọi path cũ nào
  thì tìm path đó trong `docs/knowledge-base/` để ra endpoint mới:

  ```bash
  grep -rn "/api/admin/bills" docs/knowledge-base/
  ```

  Ghi **"bỏ"** nghĩa là chức năng nằm ngoài phạm vi: xóa màn hình hoặc đoạn gọi đó, không
  chuyển sang API nào. Danh sách đầy đủ: [API cũ bị bỏ](04-api-conventions.md#api-cũ-bị-bỏ-không-có-thay-thế).

Endpoint **chưa có ví dụ request/response** (file module còn ghi `TODO`) thì chưa mock được: hỏi
người phụ trách BE của module đó, **không** tự đoán tên field.

## Quy tắc phía FE

- Chỉ gọi API qua `src/services/apiConfig.js`. Có thể tách file service theo module
  (vd `services/identity.js`), nhưng file đó phải import `api` từ `apiConfig.js`, không tự
  `fetch`/`axios`.
- Xử lý `401`, `403` tập trung trong interceptor của `apiConfig.js`, theo bảng ở
  [Xác thực](04-api-conventions.md#xác-thực). Nhớ ngoại lệ: `401` của `POST /auth/login` là sai
  mật khẩu / bị khóa, hiển thị lỗi trên form, không chuyển trang.
- Vai trò lấy từ `user` trong response đăng nhập và từ `GET /me`, không decode JWT.
- Lỗi: rẽ nhánh theo `code`, hiển thị `message`. Lỗi validate có `errors[]` theo từng `field`
  thì gắn vào đúng ô nhập.
- Tiền là số nguyên VND, FE tự định dạng (`850.000 đ`). Enum là chuỗi IN_HOA, FE tự ánh xạ sang
  nhãn tiếng Việt.
- Phiếu thu, thông báo thu tiền: BE trả JSON, FE dựng màn in. File Excel: BE trả file, FE chỉ tải
  về (đọc tên file từ `Content-Disposition`).

## Khi contract thay đổi

- Contract chỉ đổi qua PR có sửa `docs/knowledge-base/modules/<module>.md`, và người làm FE liên
  quan được tag vào review. FE không đồng ý thì comment trong PR đó, trước khi merge.
- FE cần thêm field hay endpoint: mở issue hoặc comment trong PR, tag người phụ trách BE của
  module. Không gọi endpoint chưa có trong docs.
- Xem contract đã đổi gì từ lần trước:

  ```bash
  git log --oneline -- docs/knowledge-base/modules/ docs/knowledge-base/04-api-conventions.md
  ```

- Endpoint chuyển từ 🟡 sang 🟢 trong PR backend nào thì PR đó là tín hiệu để FE bỏ mock.

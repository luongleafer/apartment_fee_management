# Knowledge base — BlueMoon

Tài liệu sống của dự án: mô tả hệ thống **đang được xây dựng như thế nào**. Đây là nguồn để
viết báo cáo (module, tổ chức package, thành phần, ERD, diagram, use case) và là nơi team
thống nhất thiết kế trước khi code.

## Mục lục

| File | Nội dung |
|---|---|
| [00-overview.md](00-overview.md) | Bài toán, tác nhân, phạm vi v1/v2, các điểm cần chốt |
| [01-use-cases.md](01-use-cases.md) | Danh sách use case, sơ đồ use case, đặc tả 4 luồng chính |
| [02-architecture.md](02-architecture.md) | Kiến trúc, tổ chức package, quy tắc phụ thuộc, sơ đồ thành phần |
| [03-erd.md](03-erd.md) | ERD tổng thể + từ điển dữ liệu |
| [04-api-conventions.md](04-api-conventions.md) | Quy ước API chung: auth, format response/lỗi, mã HTTP, đặt tên |
| [05-frontend-guide.md](05-frontend-guide.md) | Hướng dẫn cho FE: tìm và theo API contract, xử lý khi contract đổi |
| [06-database.md](06-database.md) | CSDL: cài MySQL local, Flyway, dữ liệu mẫu, DB dùng chung, bảo mật |
| [modules/](modules/) | Mỗi module một file: trách nhiệm, entity, API, quy tắc nghiệp vụ, sequence diagram |
| [decisions/](decisions/) | Các quyết định kiến trúc (ADR) và lý do |
| [legacy-audit.md](legacy-audit.md) | Đánh giá code template ban đầu |

Module:

| Module | File | Người phụ trách |
|---|---|---|
| identity | [modules/identity.md](modules/identity.md) | Sơn |
| residence | [modules/residence.md](modules/residence.md) | Sơn |
| fee | [modules/fee.md](modules/fee.md) | Lượng |
| billing | [modules/billing.md](modules/billing.md) | Lượng |
| reporting | [modules/reporting.md](modules/reporting.md) | Lượng |

## Quy ước cập nhật

1. **Docs đi cùng code.** PR thay đổi hành vi, API hoặc schema của module nào thì sửa luôn
   `modules/<module>.md` trong cùng PR. Reviewer không duyệt PR thiếu phần docs tương ứng.
2. **Ai sở hữu module nào thì sửa file module đó.** Muốn đổi file của người khác: mở PR và
   tag người phụ trách vào review.
3. **ERD:** mỗi module tự vẽ ERD phần của mình trong file module. `03-erd.md` (ERD tổng) do
   người viết báo cáo gộp lại, tránh nhiều người cùng sửa một khối Mermaid.
4. **API contract:** endpoint ghi trong mục *API* của file module, theo quy ước ở
   [04-api-conventions.md](04-api-conventions.md). Contract đã chốt mà muốn đổi thì phải qua
   PR và tag người làm FE liên quan.
5. **Quyết định quan trọng** (chọn công nghệ, đổi phạm vi, đổi luồng nghiệp vụ): thêm một ADR
   mới trong `decisions/` theo [mẫu](decisions/0000-template.md), không sửa ADR cũ — nếu đổi
   ý thì viết ADR mới thay thế.
6. **Diagram:** dùng Mermaid trong Markdown (GitHub render được, diff được). Cần đúng chuẩn
   UML cho báo cáo thì có thể xuất lại bằng công cụ khác, nhưng nguồn vẫn là file ở đây.
7. Viết tiếng Việt; tên bảng, cột, class, endpoint giữ nguyên tiếng Anh như trong code.

## Trạng thái tài liệu

Mỗi file có dòng `Trạng thái` ở đầu:

- `Nháp` — đang đề xuất, có thể đổi.
- `Đã chốt` — team đã thống nhất; thay đổi phải qua PR.
- `Đã hiện thực` — khớp với code trên `main`.

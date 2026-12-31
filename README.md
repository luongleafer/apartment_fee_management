# Hệ thống Quản lý Thu phí Chung cư BlueMoon

Ứng dụng web quản lý thông tin căn hộ, dân cư và thu các khoản phí định kỳ, đóng góp tự nguyện tại **chung cư BlueMoon**. Hệ thống được xây dựng nhằm số hóa quy trình quản lý thu phí thủ công (sổ sách, Excel) cho **Ban quản trị chung cư**.

> **Phạm vi người dùng:** Chỉ các thành viên Ban quản trị (`ADMIN`, `ACCOUNTANT`, `STAFF`) đăng nhập vào hệ thống. Cư dân và hộ gia đình là các đối tượng dữ liệu được quản lý, không có tài khoản đăng nhập.

## Chức năng chính

- **Quản lý tài khoản & phân quyền (`identity`):** Xác thực bằng JWT, phân quyền theo 3 vai trò (`ADMIN`, `ACCOUNTANT`, `STAFF`), cấp tài khoản, đặt lại/đổi mật khẩu và cập nhật thông tin cá nhân.
- **Quản lý căn hộ & dân cư (`residence`):** Quản lý danh sách căn hộ, chủ sở hữu, hộ gia đình, nhân khẩu; ghi nhận biến đổi nhân khẩu (chuyển hộ, đổi chủ hộ), tạm trú/tạm vắng và xuất dữ liệu Excel phục vụ cơ quan chức năng.
- **Quản lý khoản thu & đợt thu (`fee`):** Cấu hình các khoản phí bắt buộc theo diện tích căn hộ (phí dịch vụ, phí quản lý theo m²/tháng) và các khoản đóng góp tự nguyện theo đợt.
- **Thu phí & công nợ (`billing`):** Sinh công nợ theo đợt thu, ghi nhận thanh toán, tra cứu tình trạng công nợ và thông tin phiếu thu/thông báo thu tiền.
- **Thống kê & báo cáo (`reporting`):** Tra cứu và tổng hợp tình hình thu phí, các khoản đóng góp theo đợt thu và theo từng căn hộ.

## Công nghệ sử dụng

| Thành phần | Công nghệ |
| --- | --- |
| **Backend** | Java 17, Spring Boot 3.4, Spring Security (JWT), Spring Data JPA, Flyway, Springdoc OpenAPI (Swagger UI), Apache POI, Maven |
| **Frontend** | React 18 (Create React App), Chakra UI, React Router, TanStack Query, Axios |
| **Cơ sở dữ liệu** | MySQL 8.0 (H2 chế độ MySQL cho kiểm thử tự động) |

## Cấu trúc thư mục

```text
apartment_fee_management/
├── backend/bluemoon/   # Mã nguồn backend Spring Boot (identity, residence, fee, billing, reporting)
├── frontend/           # Mã nguồn giao diện web React
└── docs/
    ├── problem_statement.md   # Mô tả bài toán gốc
    └── knowledge-base/        # Tài liệu kiến trúc, ERD, quy ước API và hướng dẫn CSDL
```

## Hướng dẫn chạy cục bộ (Local)

### 1. Yêu cầu môi trường

- **JDK 17+**
- **Node.js 18+** (kèm `npm`)
- **MySQL 8.0**

### 2. Clone mã nguồn

```bash
git clone https://github.com/luongleafer/apartment_fee_management.git
cd apartment_fee_management
```

### 3. Khởi tạo cơ sở dữ liệu MySQL

Đảm bảo dịch vụ MySQL đang chạy (ví dụ trên Linux/WSL: `sudo service mysql start`), sau đó tạo database `bluemoon_db` và tài khoản `bluemoon`:

```sql
CREATE DATABASE bluemoon_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE USER 'bluemoon'@'localhost' IDENTIFIED BY '<mat-khau-mysql>';
GRANT ALL PRIVILEGES ON bluemoon_db.* TO 'bluemoon'@'localhost';

CREATE USER 'bluemoon'@'127.0.0.1' IDENTIFIED BY '<mat-khau-mysql>';
GRANT ALL PRIVILEGES ON bluemoon_db.* TO 'bluemoon'@'127.0.0.1';

FLUSH PRIVILEGES;
```

### 4. Cấu hình và chạy Backend

Di chuyển vào thư mục backend và tạo file cấu hình local từ file mẫu:

```bash
cd backend/bluemoon
cp src/main/resources/application-local.properties.example src/main/resources/application-local.properties
```

Mở `src/main/resources/application-local.properties` (file này đã được `.gitignore`, **không commit lên git**) và điền các giá trị trên máy của bạn:

```properties
spring.datasource.password=<mat-khau-mysql-da-tao-o-buoc-3>
app.jwt.secret=<chuoi-bi-mat-base64-256-bit>
app.admin.init-password=<mat-khau-admin-khoi-tao>
```

> **Gợi ý:**
> - Tạo `app.jwt.secret` nhanh bằng lệnh: `openssl rand -base64 32`
> - `app.admin.init-password` cần tối thiểu 8 ký tự, tối đa 72 byte UTF-8 và chứa cả chữ lẫn số.

Khởi chạy backend với profile `local`:

```bash
# Linux / macOS / WSL
./mvnw spring-boot:run -Dspring-boot.run.profiles=local

# Windows (CMD / PowerShell)
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

Sau khi khởi động thành công:

- **API server:** `http://localhost:9090`
- **Swagger UI:** `http://localhost:9090/swagger-ui.html`
- **Tài khoản quản trị khởi tạo:** Nếu cơ sở dữ liệu chưa có tài khoản `ADMIN`, hệ thống tự động tạo tài khoản `admin` với mật khẩu khai báo ở `app.admin.init-password` (bắt buộc đổi mật khẩu ở lần đăng nhập đầu tiên).
- **Schema & dữ liệu mẫu:** Flyway tự động tạo bảng và nạp dữ liệu mẫu từ `src/main/resources/db/dev-data/` khi chạy với profile `local`. Chi tiết xử lý dữ liệu mẫu và reset DB xem tại [docs/knowledge-base/06-database.md](docs/knowledge-base/06-database.md).

### 5. Cài đặt và chạy Frontend

Mở một cửa sổ terminal mới từ thư mục gốc của dự án:

```bash
cd frontend
npm ci
npm start
```

- Ứng dụng web mặc định chạy tại `http://localhost:3000`.
- Frontend gọi API theo biến `REACT_APP_API_BASE_URL` trong `frontend/.env` (mặc định là `http://localhost:9090`).

## Kiểm thử và Build

**Backend** (chạy trong `backend/bluemoon/`):

```bash
./mvnw test                    # Chạy toàn bộ unit & integration test (dùng H2, không cần MySQL)
./mvnw -q package -DskipTests  # Đóng gói file JAR
```

**Frontend** (chạy trong `frontend/`):

```bash
CI=true npm test -- --passWithNoTests  # Chạy bộ test
npm run build                          # Build bản production
```

## Tài liệu dự án

- [Đề bài & bài toán gốc](docs/problem_statement.md)
- [Tổng hợp tài liệu kỹ thuật (Knowledge Base)](docs/knowledge-base/README.md)
- [Kiến trúc hệ thống](docs/knowledge-base/02-architecture.md)
- [Thiết kế cơ sở dữ liệu (ERD)](docs/knowledge-base/03-erd.md)
- [Quy ước API](docs/knowledge-base/04-api-conventions.md)
- [Cài đặt & vận hành CSDL](docs/knowledge-base/06-database.md)

## Mức sử dụng AI

Hầu như toàn bộ mã nguồn và tài liệu của dự án được tạo/chỉnh sửa bởi các công cụ LLM và coding agent. Đội ngũ con người chịu trách nhiệm xác minh và quản lý logic nghiệp vụ, quản lý tiến độ và đảm bảo chất lượng.

# BlueMoon - Quản lý thu phí chung cư

Ứng dụng web hỗ trợ **Ban quản trị chung cư BlueMoon** số hóa công tác quản lý căn hộ, hộ gia đình, nhân khẩu và thu các khoản phí định kỳ, đóng góp tự nguyện.

## Mục lục

- [Giới thiệu bài toán](#giới-thiệu-bài-toán)
- [Tính năng chính](#tính-năng-chính)
- [Vai trò người dùng](#vai-trò-người-dùng)
- [Công nghệ](#công-nghệ)
- [Kiến trúc & cấu trúc thư mục](#kiến-trúc--cấu-trúc-thư-mục)
- [Chạy trên máy local](#chạy-trên-máy-local)
- [Lệnh thường dùng](#lệnh-thường-dùng)
- [Tài liệu](#tài-liệu)
- [Quy trình đóng góp](#quy-trình-đóng-góp)
- [Nhóm phát triển](#nhóm-phát-triển)

## Giới thiệu bài toán

Chung cư BlueMoon gồm 30 tầng (tầng 1 kiot, 4 tầng đế, 24 tầng nhà ở và 1 tầng penthouse). Trước đây, Ban quản trị lập danh sách và thu các khoản phí (phí dịch vụ, phí quản lý theo m²/tháng và các quỹ đóng góp tự nguyện theo đợt) theo phương thức thủ công kết hợp Excel.

- **Người dùng hệ thống:** Chỉ thành viên Ban quản trị đăng nhập và thao tác; **cư dân không có tài khoản** mà được quản lý dưới dạng hồ sơ dữ liệu.
- **Phạm vi:** Quản lý các căn hộ để ở và hộ gia đình; **không** bao gồm kiot tầng 1, cổng cư dân hay thanh toán trực tuyến.

Xem chi tiết đề bài tại [docs/problem_statement.md](docs/problem_statement.md) và tổng quan phạm vi v1/v2 tại [docs/knowledge-base/00-overview.md](docs/knowledge-base/00-overview.md).

## Tính năng chính

Hệ thống được chia thành 5 module nghiệp vụ:

- **`identity`** ([chi tiết](docs/knowledge-base/modules/identity.md))
  - Đăng nhập bằng JWT; xem, cập nhật thông tin cá nhân và đổi mật khẩu (bắt buộc đổi mật khẩu ở lần đăng nhập đầu tiên).
  - Quản trị tài khoản thành viên Ban quản trị: cấp tài khoản mới, phân quyền, khóa/mở khóa và đặt lại mật khẩu (không hỗ trợ tự đăng ký).
- **`residence`** ([chi tiết](docs/knowledge-base/modules/residence.md))
  - Quản lý căn hộ (căn hộ thường, penthouse) và lịch sử chủ sở hữu (đồng sở hữu, đại diện nhận thông báo phí).
  - Quản lý hộ gia đình, nhân khẩu và lịch sử biến đổi nhân khẩu (sinh, mất, chuyển đến, chuyển đi, chuyển hộ, đổi chủ hộ).
  - Quản lý tạm trú, tạm vắng và xuất danh sách căn hộ/dân cư ra Excel (`.xlsx`) phục vụ cơ quan chức năng.
  - *(Dự kiến v2)* Quản lý phương tiện (xe máy, ô tô) đăng ký theo hộ.
- **`fee`** ([chi tiết](docs/knowledge-base/modules/fee.md))
  - Quản lý danh mục loại phí với đơn giá cấu hình được (phí dịch vụ, phí quản lý tính theo m² và các khoản đóng góp tự nguyện).
  - Quản lý đợt thu theo tháng (`MONTHLY`) hoặc chiến dịch đóng góp (`CAMPAIGN`), tùy chỉnh đơn giá theo từng đợt.
  - Bộ tính phí theo mẫu Strategy (`FeeCalculator`), dễ mở rộng thêm công thức tính cho v2.
- **`billing`** ([chi tiết](docs/knowledge-base/modules/billing.md))
  - Phát hành và đóng đợt thu, tự động sinh công nợ (`fee_obligation`) kèm snapshot diện tích và đơn giá tại thời điểm phát hành.
  - Ghi nhận thanh toán (`payment`), hỗ trợ nộp một phần, đóng góp tự nguyện và hủy khoản đã thu kèm lý do (`ADMIN`).
  - Cung cấp dữ liệu in phiếu thu và thông báo thu tiền theo căn hộ/hộ dân.
  - *(Dự kiến v2)* Nhập hóa đơn thu hộ điện, nước, internet theo thông báo nhà cung cấp.
- **`reporting`** ([chi tiết](docs/knowledge-base/modules/reporting.md))
  - Thống kê tổng hợp phục vụ Dashboard (đợt thu, công nợ phải thu/đã thu/còn nợ/quá hạn, tổng thu bắt buộc và tự nguyện).
  - Tra cứu, lọc báo cáo công nợ và các khoản đóng góp theo đợt thu, loại phí, căn hộ.
  - Xuất báo cáo công nợ và danh sách khoản nộp ra file Excel (`.xlsx`).

## Vai trò người dùng

| Vai trò | Mô tả | Quyền chính |
|---|---|---|
| `ADMIN` | Quản trị viên (Ban quản trị) | Toàn quyền: quản trị tài khoản, phân quyền, quản lý dân cư, khoản thu, thu phí, hủy khoản đã thu, tra cứu & thống kê |
| `ACCOUNTANT` | Kế toán (Ban quản trị) | Xem dữ liệu dân cư; quản lý loại phí, đợt thu, phát hành đợt, ghi nhận thu tiền, in phiếu thu/thông báo, tra cứu & thống kê |
| `STAFF` | Cán bộ dân cư (Ban quản trị) | Quản lý căn hộ, chủ sở hữu, hộ gia đình, nhân khẩu, tạm trú/tạm vắng, xuất thông tin dân cư, tra cứu & thống kê |

Xem đầy đủ phân quyền theo từng chức năng tại [Ma trận phân quyền](docs/knowledge-base/modules/identity.md#ma-trận-phân-quyền).

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Backend | Java 17, Spring Boot 3.4, Maven, Spring Web, Spring Data JPA, Spring Security (JWT), Bean Validation, Apache POI, springdoc-openapi (Swagger UI) |
| Frontend | React 18, Create React App, Chakra UI, React Router, TanStack React Query, Axios |
| Cơ sở dữ liệu | MySQL 8.0, Flyway (quản lý migration & dữ liệu mẫu) |
| Kiểm thử | JUnit 5, MockMvc, H2 (chế độ MySQL), React Testing Library |

## Kiến trúc & cấu trúc thư mục

Backend tổ chức theo kiến trúc **modular monolith**: một ứng dụng Spring Boot duy nhất chia thành các module nghiệp vụ độc lập, giao tiếp với nhau chỉ qua package `api/` công khai (riêng `reporting` chỉ đọc); Frontend là React SPA gọi REST API qua JSON + Bearer JWT.

```text
apartment_fee_management/
├── AGENTS.md                         # Quy tắc làm việc và lệnh build/test
├── backend/bluemoon/                 # Spring Boot API (port 9090)
│   └── src/main/
│       ├── java/com/bluemoon/        # config, common, identity, residence, fee, billing, reporting
│       └── resources/
│           ├── application.properties
│           ├── application-local.properties.example
│           └── db/
│               ├── migration/        # Flyway migration (V<yyyyMMdd>_<n>__<mô_tả>.sql)
│               └── dev-data/         # Seed dữ liệu mẫu (chỉ nạp ở profile local)
├── frontend/                         # React SPA (port 3000)
│   ├── .env                          # Biến môi trường FE (REACT_APP_API_BASE_URL)
│   └── src/services/apiConfig.js     # Cấu hình Axios + xử lý JWT/lỗi tập trung
└── docs/
    ├── problem_statement.md          # Đề bài — nguồn chuẩn về phạm vi
    └── knowledge-base/               # Tài liệu thiết kế, ERD, API contract, hướng dẫn DB
```

Xem chi tiết kiến trúc tại [docs/knowledge-base/02-architecture.md](docs/knowledge-base/02-architecture.md) và sơ đồ dữ liệu tại [docs/knowledge-base/03-erd.md](docs/knowledge-base/03-erd.md).

## Chạy trên máy local

### Yêu cầu môi trường

- **JDK 17** (Maven đã đi kèm qua `./mvnw`)
- **Node.js & npm** (cho React 18 / Create React App)
- **MySQL 8.0**

### 1. Tạo cơ sở dữ liệu và user MySQL

Khởi động MySQL (trên Ubuntu/WSL: `sudo service mysql start`), sau đó tạo database `bluemoon_db` và user `bluemoon` (thay `<mật-khẩu>` bằng mật khẩu tự chọn trên máy bạn):

```bash
sudo mysql -e "CREATE DATABASE bluemoon_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'bluemoon'@'localhost' IDENTIFIED BY '<mật-khẩu>';
GRANT ALL PRIVILEGES ON bluemoon_db.* TO 'bluemoon'@'localhost';
CREATE USER 'bluemoon'@'127.0.0.1' IDENTIFIED BY '<mật-khẩu>';
GRANT ALL PRIVILEGES ON bluemoon_db.* TO 'bluemoon'@'127.0.0.1';"
```

### 2. Cấu hình Backend (profile `local`)

Copy file cấu hình mẫu sang file local (đã được git-ignore):

```bash
cp backend/bluemoon/src/main/resources/application-local.properties.example \
   backend/bluemoon/src/main/resources/application-local.properties
```

Mở `backend/bluemoon/src/main/resources/application-local.properties` và điền các khóa sau (không commit file này):

- `spring.datasource.password`: mật khẩu của user MySQL `bluemoon` vừa tạo.
- `app.jwt.secret`: chuỗi bí mật 256-bit dạng Base64 (có thể tạo bằng `openssl rand -base64 32`).
- `app.admin.init-password`: mật khẩu khởi tạo cho tài khoản `admin` lần đầu (tối thiểu 8 ký tự, tối đa 72 byte UTF-8, gồm cả chữ và số).

### 3. Chạy Backend

```bash
cd backend/bluemoon
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Backend chạy mặc định tại `http://localhost:9090` (Swagger UI tại `http://localhost:9090/swagger-ui.html`).

### 4. Chạy Frontend

```bash
cd frontend
npm ci
npm start
```

Frontend chạy mặc định tại `http://localhost:3000` và kết nối tới Backend qua biến môi trường `REACT_APP_API_BASE_URL` trong `frontend/.env` (mặc định `http://localhost:9090`).

### 5. Đăng nhập lần đầu & dữ liệu mẫu

- **Tài khoản đầu tiên:** Khi database chưa có tài khoản `ADMIN`, ứng dụng tự động tạo tài khoản `admin` với mật khẩu lấy từ `app.admin.init-password`. Lần đăng nhập đầu tiên sẽ yêu cầu đổi mật khẩu ngay.
- **Dữ liệu mẫu (seed):** Profile `local` tự động nạp các file Flyway repeatable trong `backend/bluemoon/src/main/resources/db/dev-data/`. Xem hướng dẫn chi tiết về seed dữ liệu mẫu và cách reset DB tại [Dữ liệu mẫu](docs/knowledge-base/06-database.md#dữ-liệu-mẫu-seed) và [Reset DB trên máy mình](docs/knowledge-base/06-database.md#reset-db-trên-máy-mình).

## Lệnh thường dùng

### Backend (chạy trong `backend/bluemoon/`)

| Tác vụ | Lệnh |
|---|---|
| Build (bỏ qua test) | `./mvnw -q package -DskipTests` |
| Chạy toàn bộ test | `./mvnw test` |
| Chạy một test cụ thể | `./mvnw test -Dtest=ClassName#methodName` |
| Chạy ứng dụng local | `./mvnw spring-boot:run -Dspring-boot.run.profiles=local` |

### Frontend (chạy trong `frontend/`)

| Tác vụ | Lệnh |
|---|---|
| Cài dependencies | `npm ci` |
| Chạy dev server | `npm start` |
| Chạy test | `CI=true npm test -- --passWithNoTests` |
| Build production | `npm run build` |

## Tài liệu

Toàn bộ tài liệu thiết kế và đặc tả nằm trong [docs/knowledge-base/README.md](docs/knowledge-base/README.md):

- [docs/knowledge-base/00-overview.md](docs/knowledge-base/00-overview.md) — Bài toán, tác nhân, phạm vi v1/v2 và các điểm thiết kế đã chốt.
- [docs/knowledge-base/01-use-cases.md](docs/knowledge-base/01-use-cases.md) — Danh sách use case, sơ đồ use case và đặc tả 4 luồng nghiệp vụ chính.
- [docs/knowledge-base/02-architecture.md](docs/knowledge-base/02-architecture.md) — Kiến trúc modular monolith, tổ chức package, quy tắc phụ thuộc và luồng xử lý request.
- [docs/knowledge-base/03-erd.md](docs/knowledge-base/03-erd.md) — Sơ đồ ERD tổng thể và nguyên tắc thiết kế dữ liệu.
- [docs/knowledge-base/04-api-conventions.md](docs/knowledge-base/04-api-conventions.md) — Quy ước API chung: xác thực JWT, định dạng response/lỗi, mã HTTP và đặt tên endpoint.
- [docs/knowledge-base/05-frontend-guide.md](docs/knowledge-base/05-frontend-guide.md) — Hướng dẫn Frontend làm việc theo API contract.
- [docs/knowledge-base/06-database.md](docs/knowledge-base/06-database.md) — Hướng dẫn cài đặt MySQL local, Flyway migration, seed dữ liệu mẫu, DB dùng chung và bảo mật.
- [docs/knowledge-base/modules/](docs/knowledge-base/modules/) — Tài liệu chi tiết từng module (`identity`, `residence`, `fee`, `billing`, `reporting`): entity, quy tắc nghiệp vụ và API contract.
- [docs/knowledge-base/decisions/](docs/knowledge-base/decisions/) — Các quyết định kiến trúc (ADR) và lý do lựa chọn.

## Quy trình đóng góp

- **Nhánh & PR:** Không commit trực tiếp vào `main`. Tách nhánh từ `main` theo quy ước `<type>/<be|fe>-<topic>` (`feature/`, `fix/`, `refactor/`, `chore/`, `docs/`) và mở Pull Request vào `main`.
- **Bảo mật:** Không bao giờ commit mật khẩu DB, JWT secret, mật khẩu admin hay thông tin cá nhân thật.
- **Database migration:** Không chỉnh sửa file Flyway migration đã merge; mọi thay đổi schema tạo file mới theo định dạng `V<yyyyMMdd>_<n>__<description>.sql`.
- **Đồng bộ tài liệu:** Mọi thay đổi API, hành vi hoặc schema của một module phải cập nhật tương ứng file `docs/knowledge-base/modules/<module>.md` trong cùng PR.
- **Kiểm tra trước khi mở PR:** Backend chạy pass `./mvnw test`; Frontend chạy pass `CI=true npm test -- --passWithNoTests` và `npm run build`.

Xem đầy đủ quy tắc kỹ thuật tại [AGENTS.md](AGENTS.md).

## Nhóm phát triển

<!-- TODO: thành viên nhóm -->

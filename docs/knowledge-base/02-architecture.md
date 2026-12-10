# Kiến trúc

> Trạng thái: Nháp · Quyết định: [ADR 0001](decisions/0001-modular-monolith.md)

## Tổng quan

**Modular monolith**: một ứng dụng Spring Boot duy nhất, chia module theo nghiệp vụ; bên trong
mỗi module chia layer. Frontend React là SPA riêng, giao tiếp qua REST/JSON + JWT. Một cơ sở
dữ liệu MySQL.

```mermaid
flowchart LR
    browser["React SPA<br/>(frontend/, port 3000)"]
    subgraph api["Spring Boot API (backend/bluemoon/, port 9090)"]
        sec["Security filter<br/>(JWT + role)"]
        identity
        residence
        fee
        billing
        reporting
        common["common"]
    end
    db[("MySQL<br/>bluemoon_db")]

    browser -- "REST/JSON + Bearer JWT" --> sec
    sec --> identity & residence & fee & billing & reporting
    identity & residence & fee & billing & reporting --> db
```

## Cấu trúc thư mục repo

```
apartment_fee_management/
├── AGENTS.md                 # hướng dẫn cho AI agent: lệnh build/test, quy tắc bắt buộc
├── backend/bluemoon/         # Spring Boot API
├── frontend/                 # React SPA
└── docs/
    ├── problem_statement.md  # đề bài — nguồn chuẩn về phạm vi
    └── knowledge-base/       # tài liệu này
```

## Tổ chức package backend (mục tiêu)

```
backend/bluemoon/src/main/java/com/bluemoon/
├── BluemoonApplication.java
├── common/            # dùng chung, không chứa nghiệp vụ
│   ├── exception/     # GlobalExceptionHandler, ApiError, các exception nghiệp vụ
│   ├── security/      # SecurityUtils.currentUserId(), ...
│   ├── export/        # ExcelExportUtil
│   └── validation/    # @ValidPassword, ...
├── config/            # SecurityConfig, CORS, OpenAPI
├── identity/          # tài khoản, đăng nhập, JWT, phân quyền
├── residence/         # căn hộ, hộ gia đình, nhân khẩu, tạm trú/vắng, (v2) phương tiện
├── fee/               # loại phí, đợt thu, bộ tính phí (calculator)
├── billing/           # công nợ, thanh toán, phiếu thu, (v2) hóa đơn tiện ích
└── reporting/         # tra cứu, thống kê (chỉ đọc)
```

Bên trong mỗi module:

```
<module>/
├── controller/   # REST controller, chỉ nhận/trả DTO
├── service/      # nghiệp vụ, @Transactional
├── repository/   # Spring Data JPA
├── entity/       # JPA entity — chỉ dùng trong module
├── dto/          # request/response DTO
└── api/          # (nếu có) interface + DTO công khai cho module khác gọi
```

Migration: `backend/bluemoon/src/main/resources/db/migration/`, đặt tên
`V<yyyyMMdd>_<n>__<mô_tả>.sql` để hai người tạo migration cùng lúc không trùng số phiên bản.

## Quy tắc phụ thuộc giữa module

```mermaid
flowchart TD
    reporting -->|đọc| billing
    reporting -->|đọc| residence
    reporting -->|đọc| fee
    billing --> residence
    billing --> fee
    identity
    common
```

1. **Không có vòng phụ thuộc.** `residence` và `fee` không biết `billing` tồn tại.
2. Module khác chỉ được gọi **interface và DTO công khai** trong `api/` của module đích.
   Không dùng trực tiếp `repository` hay `entity` của module khác.
3. `reporting` được phép đọc trực tiếp bằng query nhiều bảng (chỉ đọc, không ghi).
4. Cần tách phụ thuộc theo chiều ngược lại thì dùng Spring Application Event
   (vd `HouseholdMovedOutEvent` từ residence → billing).
5. Mọi module đều được dùng `common`; `common` không phụ thuộc module nào.

### Điểm nối giữa residence và billing

```java
// residence/api/HouseholdQueryService.java
List<BillingHouseholdDTO> getActiveHouseholdsForBilling();

record BillingHouseholdDTO(Long householdId, String apartmentCode,
                           BigDecimal areaM2, int motorbikeCount, int carCount) {}
```

## Luồng xử lý chính: phát hành đợt thu

```mermaid
sequenceDiagram
    actor U as ACCOUNTANT
    participant FE as React
    participant B as billing
    participant F as fee
    participant R as residence
    participant DB as MySQL

    U->>FE: Bấm "Phát hành" đợt thu
    FE->>B: POST /periods/{id}/publish
    B->>F: Lấy đợt thu + các loại phí bắt buộc
    B->>R: getActiveHouseholdsForBilling()
    loop mỗi hộ × mỗi phí
        B->>F: calculator.calculate(hộ, phí)
    end
    B->>DB: Lưu fee_obligation (snapshot số lượng, đơn giá) — 1 transaction
    B-->>FE: 200 + số công nợ đã sinh
```

## Bộ tính phí (Strategy)

`billing` không biết công thức từng loại phí; nó gọi `FeeCalculator` theo `calcMethod`:

| `calcMethod`       | Công thức                                   | Ví dụ                    |
| ------------------ | ------------------------------------------- | ------------------------ |
| `PER_M2`           | diện tích × đơn giá                         | Phí dịch vụ, phí quản lý |
| `FIXED`            | số tiền cố định mỗi hộ                      | Dự phòng                 |
| `VOLUNTARY`        | không sinh công nợ; chỉ ghi nhận số đã đóng | Quỹ vì người nghèo       |
| `PER_VEHICLE` (v2) | số xe × đơn giá theo loại xe                | Gửi xe                   |
| `IMPORTED` (v2)    | lấy số tiền từ file nhà cung cấp            | Điện, nước, internet     |

Thêm loại phí mới ở v2 = thêm một calculator, không sửa `billing`.

## Bảo mật

- Xác thực: JWT stateless, header `Authorization: Bearer <token>`. Chi tiết:
  [04-api-conventions.md](04-api-conventions.md#xác-thực).
- Phân quyền: `@PreAuthorize` trên từng endpoint (bật `@EnableMethodSecurity`), theo
  [ma trận phân quyền](modules/identity.md#ma-trận-phân-quyền).
- Mật khẩu: băm BCrypt. Secret (mật khẩu DB, JWT secret, mật khẩu admin khởi tạo) đọc từ biến
  môi trường hoặc `application-local.properties` không commit.

## Công nghệ

| Thành phần   | Công nghệ                                                                                             |
| ------------ | ----------------------------------------------------------------------------------------------------- |
| Backend      | Java 17, Spring Boot 3.4, Spring Web, Spring Data JPA, Spring Security, Bean Validation, Lombok, jjwt |
| Migration    | Flyway                                                                                                |
| Tài liệu API | OpenAPI / Swagger UI                                                                                  |
| Frontend     | React 18, Create React App, Chakra UI, axios, react-router                                            |
| CSDL         | MySQL 8                                                                                               |

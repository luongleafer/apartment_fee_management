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

## Tổ chức package backend

Cây dưới đây liệt kê code hiện có trong backend; phần chưa làm ghi `(chưa có)`.
Mỗi class trong code có Javadoc ghi vai trò và class nó nối tới.

```
backend/bluemoon/src/main/java/com/bluemoon/
├── BluemoonApplication.java      # điểm vào; tắt user in-memory mặc định của Boot
├── config/                       # nối các phần lại với nhau, không có nghiệp vụ
│   ├── SecurityConfig.java       # chuỗi filter, quyền truy cập, CORS, handler 401/403
│   ├── CorsProperties.java       # app.cors.allowed-origins
│   ├── ClockConfig.java          # bean Clock giờ Việt Nam: nguồn "bây giờ" duy nhất
│   ├── JacksonConfig.java        # LocalDateTime -> yyyy-MM-ddTHH:mm:ss
│   ├── PasswordEncoderConfig.java# BCrypt
│   └── OpenApiConfig.java        # Swagger + scheme bearerAuth
├── common/                       # dùng chung, không chứa nghiệp vụ, không phụ thuộc module nào
│   ├── exception/                # ApiError, FieldErrorItem, ApiException, NotFoundException (404),
│   │                             # ConflictException (409), BusinessRuleException (422),
│   │                             # RequestValidationException (400), GlobalExceptionHandler,
│   │                             # ApiErrorWriter, ApiErrorController
│   ├── security/                 # CurrentUser (principal), SecurityUtils.currentUserId()
│   ├── validation/               # @ValidPassword + ValidPasswordValidator
│   ├── web/                      # PageResponse
│   └── export/                   # ExcelExportUtil (POI)
├── identity/                     # tài khoản, đăng nhập, JWT
│   ├── controller/               # AuthController (/api/auth/login), MeController (/api/me)
│   ├── service/                  # AuthService, AccountService, AdminBootstrap, AccountQueryServiceImpl
│   ├── security/                 # JwtService, JwtProperties, IssuedToken, TokenClaims,
│   │                             # JwtAuthenticationFilter, MustChangePasswordFilter, RequestPaths
│   ├── repository/               # UserAccountRepository
│   ├── entity/                   # UserAccount, Role, AccountStatus
│   ├── dto/                      # LoginRequest/Response, UserSummary, MeResponse, ChangePasswordRequest
│   └── api/                      # AccountQueryService + AccountSummaryDTO (cho module khác tra tên tài khoản)
├── residence/                    # căn hộ, chủ sở hữu, hộ, nhân khẩu, biến đổi nhân khẩu, tạm trú/tạm vắng, xuất Excel
│   ├── controller/               # ApartmentController, ApartmentOwnerController, HouseholdController,
│   │                             # ResidentController, TempRegistrationController, ExportResponses
│   ├── service/                  # ApartmentService, ApartmentOwnerService, ApartmentQueryServiceImpl,
│   │                             # HouseholdService, ResidentService, ResidenceChangeService,
│   │                             # ResidenceEventWriter, ResidenceQuerySupport, TempRegistrationService,
│   │                             # ResidenceExportService, ResidenceLabels
│   ├── repository/               # ApartmentRepository, ApartmentOwnerRepository, HouseholdRepository,
│   │                             # HouseholdMemberCount, ResidentRepository, ResidenceChangeRepository,
│   │                             # TempResidenceRepository, TempAbsenceRepository
│   │                             # HouseholdMemberCount, ActiveHouseholdHeadProjection,
│   │                             # CurrentOwnerContactProjection, ResidentRepository,
│   │                             # ResidenceChangeRepository, TempResidenceRepository
│   ├── entity/                   # Apartment, ApartmentType, ApartmentStatus, ApartmentOwner, Household,
│   │                             # Resident, Gender, RelationToHead, ResidenceType, ResidentStatus,
│   │                             # ResidenceChange, ResidenceChangeType, TempResidence, TempAbsence
│   ├── dto/                      # request/response của /api/apartments, /api/households, /api/residents,
│   │                             # /api/temp-residences, /api/temp-absences; RequestNormalizer
│   └── api/                      # ApartmentQueryService, BillingApartmentDTO, ApartmentSummaryDTO,
│                                 # NoticeRecipientDTO, NoticeRecipientType
├── fee/                          # loại phí, đợt thu, bộ tính phí
│   ├── controller/               # FeeTypeController (/api/fee-types), CollectionPeriodController (/api/periods)
│   ├── service/                  # FeeTypeService, CollectionPeriodService, FeeModuleApiService (cài đặt api/)
│   ├── calculator/               # FeeCalculatorServiceImpl + một FeeCalculator cho mỗi CalcMethod
│   ├── repository/               # FeeTypeRepository, CollectionPeriodRepository, PeriodFeeRepository
│   ├── entity/                   # FeeType, CollectionPeriod, PeriodFee, PeriodFeeId
│   ├── dto/                      # request/response của /api/fee-types, /api/periods
│   └── api/                      # FeeCalculator(Service), FeeQueryService, PeriodLifecycleService,
│                                 # FeeTypeInfo, PeriodInfo, PeriodFeeInfo, CalcMethod, PeriodStatus, PeriodType
├── billing/                      # phát hành/đóng đợt thu, công nợ, khoản nộp (thông báo thu tiền chưa có)
│   ├── controller/               # BillingPeriodController, ObligationController, PaymentController
│   ├── service/                  # BillingPeriodService, ObligationService, PaymentService
│   ├── repository/               # FeeObligationRepository, PaymentRepository
│   ├── entity/                   # FeeObligation, ObligationStatus, Payment, PaymentMethod, PaymentStatus
│   └── dto/                      # PublishPeriodResponse, ObligationResponse, CreatePaymentRequest,
│                                 # CancelPaymentRequest, PaymentResponse
└── reporting/                    # thống kê tổng hợp, báo cáo công nợ/khoản nộp, xuất Excel (chỉ đọc)
    ├── controller/               # ReportController (/api/reports/**), ReportExportResponses
    ├── service/                  # ReportService, ReportExportService
    ├── repository/               # ReportQueryRepository (NamedParameterJdbcTemplate đọc trực tiếp nhiều bảng)
    └── dto/                      # ReportSummaryResponse, ObligationReportResponse, PaymentReportResponse,
                                  # ObligationFilterStatus, ObligationReportRow, PaymentReportRow
```

Bên trong mỗi module nghiệp vụ:

```
<module>/
├── controller/   # REST controller, chỉ nhận/trả DTO
├── service/      # nghiệp vụ, @Transactional
├── repository/   # Spring Data JPA
├── entity/       # JPA entity — chỉ dùng trong module
├── dto/          # request/response DTO
├── security/     # (chỉ identity) JWT và filter
└── api/          # (nếu có) interface + DTO công khai cho module khác gọi
```

Resource:

```
backend/bluemoon/src/main/resources/
├── application.properties                 # cấu hình chung, secret chỉ là ${BIẾN_MÔI_TRƯỜNG}
├── application-local.properties.example   # mẫu cho máy dev (bản thật bị gitignore)
└── db/
    ├── migration/                         # Flyway: V<yyyyMMdd>_<n>__<mô_tả>.sql
    └── dev-data/                          # seed repeatable R__<nn>_<module>_seed.sql (chỉ profile local nạp, xem 06-database.md)
backend/bluemoon/src/test/resources/application-test.properties   # H2, secret giả chỉ cho test
```

Migration: đặt tên `V<yyyyMMdd>_<n>__<mô_tả>.sql` để hai người tạo migration cùng lúc không trùng
số phiên bản. Hiện có `V20261209_1__create_user_account.sql`, `V20261211_1__create_fee_tables.sql`,
`V20261212_1__add_password_changed_at.sql`, `V20261212_2__add_collection_period_payment_due_date_check.sql`,
`V20261213_1__create_residence_tables.sql`, `V20261213_2__add_apartment_owner_version.sql`,
`V20261214_1__add_residence_change_correction.sql`, `V20261214_2__create_billing_tables.sql`.

### Liên kết giữa các package (hiện tại)

Mũi tên A → B nghĩa là code trong A `import` code trong B. Đã kiểm tra bằng import thật trong code.

```mermaid
flowchart LR
    config --> common_ex["common.exception"]
    config --> id_sec["identity.security"]
    config --> id_repo["identity.repository"]
    identity --> common_ex
    identity --> common_sec["common.security"]
    identity --> common_val["common.validation"]
    identity --> id_api["identity.api"]
    residence --> common_ex
    residence --> common_sec
    residence --> common_web["common.web"]
    residence --> common_exp["common.export"]
    residence --> id_api
    residence --> residence_api["residence.api"]
    fee --> common_ex
    fee --> common_web
    fee --> fee_api["fee.api"]
    billing --> common_ex
    billing --> common_sec
    billing --> common_web
    billing --> residence_api
    billing --> fee_api
    billing --> id_api
    reporting --> common_ex
    reporting --> common_export["common.export"]
    reporting --> fee_api
```

| Package | Được dùng bởi | Ghi chú |
|---|---|---|
| `common.*` | mọi module, `config` | `common` **không** import module nào. Vì vậy `CurrentUser.role` là `String`, không phải enum `Role` của identity |
| `identity.security` | `config.SecurityConfig` | `SecurityConfig` tự `new` hai filter (không khai báo bean) |
| `identity.repository` | `identity`, `config.SecurityConfig` (truyền vào JWT filter) | Module khác **không** được dùng; cần thông tin tài khoản thì identity mở `api/` |
| `identity.api` | `identity` (cài đặt), `residence`, `billing` | Chỉ trả `id` + `fullName`. Đây là cửa duy nhất để module khác đọc thông tin tài khoản |
| `residence.api` | `residence` (cài đặt), `billing` | `ApartmentQueryServiceImpl`: danh sách căn phát hành phí, tra cứu mã căn và người nhận thông báo theo lô |
| `fee.api` | `fee` (cài đặt), `billing`, `reporting` | Cửa duy nhất để module khác đọc loại phí/đợt thu, đổi trạng thái đợt và tính phí |

Cách module lấy "ai đang đăng nhập": gọi `SecurityUtils.currentUserId()` (ở `common`), không import gì
từ `identity`. `fee`, `billing`, `residence` cần lưu người thao tác thì lưu `Long` id này.

## Quy tắc phụ thuộc giữa module

```mermaid
flowchart TD
    reporting -->|đọc| billing
    reporting -->|đọc| residence
    reporting -->|đọc| fee
    billing --> residence
    billing --> fee
    billing -->|api| identity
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

`getApartmentsForBilling()` trả về **mọi căn**, kể cả căn trống, vì phí bắt buộc phát hành theo căn
([ADR 0009](decisions/0009-billing-by-apartment.md)). `billing` lưu `apartmentId` vào
`fee_obligation.apartment_id` và `activeHouseholdId` vào snapshot `fee_obligation.household_id`.
Số xe cho phí gửi xe thêm vào DTO khi làm v2.

```java
// residence/api/ApartmentQueryService.java
List<BillingApartmentDTO> getApartmentsForBilling();
Map<Long, ApartmentSummaryDTO> getApartmentSummaries(Collection<Long> apartmentIds);
Map<Long, NoticeRecipientDTO> getNoticeRecipients(Collection<Long> apartmentIds);
Optional<Long> findActiveHouseholdId(Long apartmentId);
Long getApartmentIdOfHousehold(Long householdId);

record BillingApartmentDTO(Long apartmentId, String apartmentCode, BigDecimal areaM2,
                           Long activeHouseholdId /* null nếu căn trống */) {}
record ApartmentSummaryDTO(Long id, String code) {}
record NoticeRecipientDTO(Long apartmentId, String apartmentCode, Long activeHouseholdId,
                          String fullName, String phone, NoticeRecipientType type) {}
enum NoticeRecipientType { HOUSEHOLD_HEAD, PRIMARY_OWNER }
```

### Điểm nối giữa identity và module khác

Module khác chỉ lưu `Long` id tài khoản (lấy từ `SecurityUtils.currentUserId()`), ví dụ
`payment.collected_by`. Khi cần hiển thị tên người thao tác (danh sách phiếu thu, in phiếu thu) thì
gọi API này, không import `UserAccount` hay `UserAccountRepository`.

```java
// identity/api/AccountQueryService.java — implementation: identity/service/AccountQueryServiceImpl
Map<Long, AccountSummaryDTO> getAccountSummaries(Collection<Long> ids);

record AccountSummaryDTO(Long id, String fullName) {}
```

- Gọi một lần cho cả trang (gom id rồi tra), không gọi từng dòng.
- Id không có tài khoản thì không có trong map; module gọi tự hiển thị giá trị thay thế.
- Tài khoản đã khóa vẫn trả về, vì phiếu thu cũ vẫn phải hiện tên người thu.
- Cần thêm trường (vd `username`) thì đề xuất với phụ trách identity; không tự mở rộng từ module gọi.

## Luồng một request

```mermaid
flowchart TD
    req["Request từ FE<br/>Authorization: Bearer ..."] --> cors["CorsFilter<br/>origin không hợp lệ → 403"]
    cors --> jwt["JwtAuthenticationFilter<br/>verify token → đọc user_account từ DB"]
    jwt -->|"token sai/hết hạn/đã thu hồi, user bị xóa"| e401["401 UNAUTHORIZED"]
    jwt -->|"LOCKED"| e401l["401 ACCOUNT_LOCKED"]
    jwt -->|"lỗi DB"| e500["500 INTERNAL_ERROR"]
    jwt --> mcp["MustChangePasswordFilter"]
    mcp -->|"mustChangePassword và không phải /api/auth/**, GET /api/me, PUT /api/me/password"| e403p["403 PASSWORD_CHANGE_REQUIRED"]
    mcp --> authz["authorizeHttpRequests<br/>chưa đăng nhập → 401 UNAUTHORIZED"]
    authz --> pre["@PreAuthorize trên method<br/>sai role → 403 FORBIDDEN"]
    pre --> ctrl["Controller → Service (@Transactional) → Repository"]
    ctrl -->|"exception"| geh["GlobalExceptionHandler"]
```

Điểm chính:

1. **Token chỉ để biết là ai và cấp lúc nào.** `JwtService.parseClaims` trả `uid` và `iat`; role, trạng
   thái khóa, `passwordChangedAt` và `mustChangePassword` đọc lại từ DB ở **mỗi** request. Khóa tài khoản,
   hạ quyền hay đổi mật khẩu có hiệu lực ngay request sau.
2. `POST /api/auth/login` bỏ qua JWT filter: FE luôn gắn token đang lưu, kể cả token cũ đã hết hạn.
3. Mọi endpoint trừ login cần cả hai lớp: `authenticated()` trong `SecurityConfig` **và** `@PreAuthorize`
   trên method (`PreAuthorizeCoverageTest` fail nếu thiếu).
4. Thời gian (`iat`/`exp`, `createdAt`, `lastLoginAt`, timestamp lỗi) đều lấy từ bean `Clock` giờ Việt Nam.

## Xử lý lỗi

Mọi lỗi trả cùng một dạng body (`ApiError`, xem [04-api-conventions.md](04-api-conventions.md#response-lỗi)):
`{code, message, errors, timestamp}`, không có `status`, không có stack trace. Có 3 đường ghi body lỗi,
tùy lỗi xảy ra ở đâu:

| Đường | Class | Lỗi xảy ra ở | Ví dụ |
|---|---|---|---|
| 1 | `GlobalExceptionHandler` (`@RestControllerAdvice`) | Trong Spring MVC: controller, service, bind/validate body, `@PreAuthorize` | `NotFoundException` → 404, body JSON hỏng → 400, sai role → 403 |
| 2 | `ApiErrorWriter` | Ngoài MVC: các filter bảo mật, entry point 401, access denied 403, firewall | Token sai → 401, `PASSWORD_CHANGE_REQUIRED` → 403, path `//` → 400 |
| 3 | `ApiErrorController` (`/error`) | Lỗi servlet container tự chuyển sang `/error` | Exception thoát khỏi filter → 500 |

Quy tắc khi viết code mới:

- Lỗi nghiệp vụ: **ném** exception trong service, không tự tạo `ResponseEntity` lỗi.
  - Không tìm thấy: `NotFoundException("Không tìm thấy căn hộ")` → 404 `NOT_FOUND`.
  - Trùng dữ liệu, sai trạng thái: `ConflictException("APARTMENT_CODE_EXISTS", "...")` → 409.
  - Vi phạm quy tắc: `BusinessRuleException("OVERPAYMENT", "...")` → 422.
  - Mã lỗi riêng ghi vào file module.
- Validate dữ liệu vào bằng Bean Validation (`@Valid`, `@NotBlank`...): tự ra 400 `VALIDATION_ERROR` kèm
  `errors[].field`.
- Không bắt `Exception` chung trong service để "nuốt" lỗi; lỗi không lường trước tự ra 500
  `INTERNAL_ERROR` và được log kèm stack trace.
- `ApiErrorWriter` không gọi `response.reset()`/`sendError()`, để giữ header CORS; nếu mất header này,
  trình duyệt sẽ giấu lỗi khỏi FE.
- Ngoại lệ duy nhất không ra JSON: request từ origin không được phép bị `CorsFilter` chặn bằng 403
  dạng text. Trình duyệt không cho trang đọc response đó, nên không chuyển sang JSON.

## Cấu hình, secret và thời gian

| Nơi | Dùng khi | Nội dung |
|---|---|---|
| `application.properties` | luôn nạp | cấu hình chung; secret chỉ là `${DB_PASSWORD}`, `${JWT_SECRET}`, `${ADMIN_INIT_PASSWORD}` |
| `application-local.properties` (gitignore) | profile `local` trên máy dev | mật khẩu DB, JWT secret, mật khẩu admin khởi tạo, `spring.flyway.out-of-order=true` |
| `application-test.properties` | `@ActiveProfiles("test")` | H2 chế độ MySQL, secret giả chỉ cho test |
| Biến môi trường | bản deploy (Docker) | các secret trên |

Cách giữ secret ở máy dev: [06-database.md](06-database.md#lưu-thông-tin-kết-nối-ở-máy-mình).

- `ddl-auto=validate`: Hibernate chỉ kiểm tra entity khớp bảng; bảng do Flyway tạo.
- `open-in-view=false`: không lazy-load trong controller; service trả DTO đã đủ dữ liệu.
- Khởi động lần đầu khi chưa có ADMIN: `AdminBootstrap` tạo `admin` từ `ADMIN_INIT_PASSWORD`. Thiếu hoặc yếu
  thì app dừng ngay.

## Thêm endpoint hoặc module mới

Checklist (mỗi PR):

1. Package theo cây ở trên: `controller/`, `service/`, `repository/`, `entity/`, `dto/`, `api/` nếu module
   khác cần gọi.
2. Controller:
   - path bắt đầu bằng `/api/...` và **không** đặt dưới `/api/auth/`;
   - `@RequestMapping(value = ..., produces = MediaType.APPLICATION_JSON_VALUE)`; endpoint xuất Excel khai
     `produces` riêng;
   - `@PreAuthorize` theo [ma trận phân quyền](modules/identity.md#ma-trận-phân-quyền);
   - nhận và trả DTO (record), danh sách trả `PageResponse`.
3. Service: `@Transactional`, lấy người thao tác bằng `SecurityUtils.currentUserId()`, lấy giờ bằng
   `LocalDateTime.now(clock)`, lỗi ném exception của `common.exception`.
4. Tiền: `long`/`BigDecimal` VND, không dùng `double`.
5. Schema: thêm migration `V<yyyyMMdd>_<n>__<mô_tả>.sql`, không dùng `ENGINE=`/`CHARSET=`; không sửa
   migration đã merge.
6. Gọi module khác: chỉ qua `api/` của module đó; không import `entity`/`repository` của module khác.
7. Test: `@SpringBootTest @ActiveProfiles("test")`, tạo user và token bằng `TestUsers`; `./mvnw test` phải pass.
8. Cập nhật bảng endpoint và quy tắc trong `modules/<module>.md` trong cùng PR.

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
    B->>R: getApartmentsForBilling()
    loop mỗi căn × mỗi phí
        B->>F: calculator.calculate(căn, phí)
    end
    B->>DB: Lưu fee_obligation (snapshot số lượng, đơn giá) — 1 transaction
    B-->>FE: 200 + số công nợ đã sinh
```

## Bộ tính phí (Strategy)

`billing` không biết công thức từng loại phí; nó gọi `FeeCalculator` theo `calcMethod`:

| `calcMethod`         | Công thức                                   | Ví dụ                    |
| -------------------- | ------------------------------------------- | ------------------------ |
| `PER_M2`             | diện tích × đơn giá                         | Phí dịch vụ, phí quản lý |
| `VOLUNTARY`          | không sinh công nợ; chỉ ghi nhận số đã đóng | Quỹ vì người nghèo       |
| `PER_VEHICLE` (v2)   | số xe × đơn giá theo loại xe                | Gửi xe                   |
| `IMPORTED` (v2)      | lấy số tiền từ file nhà cung cấp            | Điện, nước, internet     |

Thêm loại phí mới ở v2 = thêm một calculator, không sửa `billing`.

## Bảo mật

- Xác thực: JWT stateless, header `Authorization: Bearer <token>`. Chi tiết:
  [04-api-conventions.md](04-api-conventions.md#xác-thực).
- Phân quyền: `@PreAuthorize` trên từng endpoint (bật `@EnableMethodSecurity`), theo
  [ma trận phân quyền](modules/identity.md#ma-trận-phân-quyền).
- Mật khẩu: băm BCrypt, tối đa 72 byte UTF-8. Secret (mật khẩu DB, JWT secret, mật khẩu admin khởi tạo)
  đọc từ biến môi trường hoặc `application-local.properties` không commit.
- Luồng filter, các mã 401/403 và cách xử lý lỗi: [Luồng một request](#luồng-một-request),
  [Xử lý lỗi](#xử-lý-lỗi).

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Backend | Java 17, Spring Boot 3.4.13, Spring Web, Spring Data JPA, Spring Security, Bean Validation, Lombok, jjwt 0.12, Apache POI |
| Test | JUnit 5, MockMvc, H2 (chế độ MySQL) |
| Migration | Flyway |
| Tài liệu API | springdoc-openapi 2.8 (Swagger UI ở `/swagger-ui.html`) |
| Frontend | React 18, Create React App, Chakra UI, axios, react-router |
| CSDL | MySQL 8 |

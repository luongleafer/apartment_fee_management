# Đánh giá code template ban đầu

> Trạng thái: Đã chốt · Ngày đánh giá: 2026-12-07 · Phạm vi: `backend/bluemoon/` tại commit
> `3f5d588` · Quyết định: [ADR 0005](decisions/0005-rewrite-template-business-layer.md)

Template biên dịch được (`mvn compile` thành công) nhưng được viết cho một ứng dụng khác:
cư dân tự đăng nhập, nhận thông báo, thanh toán QR. Khung kỹ thuật dùng lại được; tầng nghiệp
vụ và mô hình dữ liệu cần viết lại.

## Mô hình dữ liệu lệch đề

| Vấn đề | Vị trí | Hệ quả |
|---|---|---|
| Không có khái niệm hộ gia đình; `Resident` vừa là nhân khẩu vừa là hồ sơ tài khoản | `entity/Resident.java`, `entity/User.java` | Không biểu diễn được chủ hộ, quan hệ với chủ hộ, biến đổi nhân khẩu |
| Căn hộ ↔ cư dân lưu hai chiều bằng tập ID (`Apartment.residentIds`, `Resident.apartmentNumbers`), không có khóa ngoại | `entity/Apartment.java`, `entity/Resident.java` | Dữ liệu hai phía lệch nhau; phải có endpoint vá `/api/residents/a5e324/update/apartment` |
| `Bill` liên kết căn hộ bằng chuỗi `apartmentNumber`, đồng thời `Apartment.billIds` lưu bản sao | `entity/Bill.java` | Không có toàn vẹn tham chiếu |
| Tiền kiểu `Double` | `Bill.amount` | Sai số làm tròn |
| Không có danh mục khoản thu, đợt thu, thanh toán; đơn giá là một bản ghi cố định | `entity/ApartmentFeeUnit.java` | Không tạo được khoản thu mới, không nộp một phần, không có lịch sử người thu |
| Không có khoản đóng góp tự nguyện (chỉ có DTO mồ côi) | `dto/ResidentContributionDTO.java` | Thiếu luồng 4 của đề |
| Tạm trú/tạm vắng chỉ là enum trạng thái, không có lịch sử | `enums/ResidentStatus.java` | Không cung cấp được thông tin cho cơ quan chức năng |
| Dữ liệu mẫu tạo 50 căn (ghi chú nói 150), tầng 1 toàn kiot, penthouse không bao giờ được tạo | `config/ApartmentConfig.java` | Không khớp tòa nhà trong đề |

## Bảo mật

| Vấn đề                                                                               | Vị trí                                                           |
| ------------------------------------------------------------------------------------ | ---------------------------------------------------------------- |
| `@PreAuthorize` không có tác dụng vì thiếu `@EnableMethodSecurity`                   | `AdminBillController.java:71`, `ApartmentAPIController.java:184` |
| Người dùng thường đánh dấu "đã trả" hoặc xóa hóa đơn được                            | `BillAPIController.java:162`, `:175`                             |
| `GET /admin/home` trả `List<User>` kèm password hash, chỉ cần đăng nhập              | `AdminController.java:30`                                        |
| Đổi mật khẩu lấy `userId` từ body (IDOR)                                             | `UserController.java:55`, `AdminController.java:41`              |
| JWT secret hard-code và commit; `@Value` bị bỏ qua; hạn token hard-code              | `JwtService.java:25`, `application.properties:36`                |
| Mật khẩu admin khởi tạo hard-code `1234567890`                                       | `AdminUserInitializer.java:36`                                   |
| Mật khẩu DB commit                                                                   | `application.properties:15`                                      |
| Token sai chỉ in log rồi cho qua; không có entry point → trả 403 thay vì 401         | `JwtAuthenticationFilter.java`                                   |
| Đăng ký tự kích hoạt ngay với role `USER`; giới hạn số lần gửi OTP đọc/ghi khác khóa | `User.java:30`, `OTPService.java`                                |
| `/user/**`, `/api/contribution-types/**` để `permitAll`                              | `HomeSecurity.java`                                              |

Điểm làm đúng: mật khẩu người dùng băm bằng BCrypt (`HomeSecurity.java:62`,
`UserService.java:49,65,145,149`).

## Rác và phụ thuộc thừa

- Khoảng 6.000 file Thymeleaf template và static asset (frontend đã là React riêng).
- `src/main/App.js`, `image/`, `.idea/` bị commit.
- Phụ thuộc không dùng hoặc ngoài phạm vi: Firebase, Redis, Caffeine, mail, Thymeleaf, iText,
  xdocreport.
- `ddl-auto=update`, không có migration; `GlobalExceptionHandler` biến mọi lỗi thành 500;
  gần như không có test; `mvnw` không có quyền thực thi trong git.

## Kế hoạch xử lý

Thực hiện trong nhánh `refactor/be-foundation` (Sơn).

### Xóa

| Nhóm | File | Trạng thái |
|---|---|---|
| Giao diện server-side | `src/main/resources/templates/**`, `static/**`, `src/main/App.js`, `image/`, `.idea/` | 🟢 Đã xóa (`refactor/be-foundation`) |
| Tự đăng ký, OTP, quên mật khẩu | `RegisterController`, `RegisterAuthController`, `ForgotPasswordController`, `OTPService`, `MailService`, `dto/UserDTO`, `dto/UserCreationRequest` | 🟢 Đã xóa (`refactor/be-foundation`) |
| Phía cư dân | `UserController`, `UserApartmentDetailController`, `Role.RESIDENT` | 🟢 Đã xóa (`refactor/be-foundation`) |
| Thông báo, QR, SePay | `AdminNotificationController`, `NotificationService`, `ManualNotificationService`, `entity/Notification`, `entity/ManualNotification`, `dto/NotificationRequestDTO` | 🟢 Đã xóa (`refactor/be-foundation`) |
| Trùng lặp | `AdminController`, `BillAPIController`, `ResidentController`, `entity/ChangePasswordRequest`, `enums/PaymentStatus` | 🟢 Đã xóa (`refactor/be-foundation`) |
| Mô hình phí cũ | `entity/Bill`, `entity/ApartmentFeeUnit`, `enums/BillType`, `enums/BillStatus`, `dto/BillDTO`, `dto/BillEditDTO`, `dto/ResidentContributionDTO`, `BillService`, `BillRepository` | 🟢 Đã xóa (`refactor/be-foundation`) |
| Phụ thuộc | `firebase-admin`, `spring-boot-starter-data-redis`, `caffeine`, `spring-boot-starter-mail`, `thymeleaf`, `thymeleaf-extras-springsecurity6`, `itextpdf`, `xdocreport`, `jakarta.validation-api` | 🟢 Đã xóa (`refactor/be-foundation`) |

### Giữ và sửa

| File cũ | Thành | Sửa | Trạng thái |
|---|---|---|---|
| `pom.xml` | — | `groupId` → `com.bluemoon`; thêm Flyway, springdoc-openapi | 🟢 Xong (`refactor/be-foundation`) |
| `security/HomeSecurity` | `config/SecurityConfig` | Stateless, `@EnableMethodSecurity`, entry point trả 401 JSON, CORS từ cấu hình | 🟢 Xong (`refactor/be-foundation`) |
| `service/JwtService` | `identity/security/JwtService` | Secret và hạn token đọc từ cấu hình; claim `uid`, `role`; tạo secret mới | 🟢 Xong (`refactor/be-foundation`) |
| `security/JwtAuthenticationFilter` | `identity/security/…` | Kiểm tra lại trạng thái/vai trò trong CSDL; token sai → 401 | 🟢 Xong (`refactor/be-foundation`) |
| `controller/AuthController` | `identity/…` | Nhận `LoginRequest` DTO; trả `{token, expiresAt, user}` | 🟢 Xong (`refactor/be-foundation`) |
| `AdminListUserController`, `UserService` | `identity/…` | Bỏ phần gắn `Resident`; thêm phân quyền, đặt lại mật khẩu, chặn tự khóa | 🟡 Chờ PR `feature/be-identity` (`GET /me`, `PUT /me/password` đã xong ở `refactor/be-foundation`) |
| `entity/User` | `identity/entity/UserAccount` | Bỏ `residentId`; `activation` → `status`; thêm `mustChangePassword`; loại password khỏi `toString` | 🟢 Xong (`refactor/be-foundation`) |
| `config/AdminUserInitializer` | `identity/service/AdminBootstrap` | Mật khẩu từ `ADMIN_INIT_PASSWORD`; bắt đổi lần đầu | 🟢 Xong (`refactor/be-foundation`) |
| `config/ApartmentConfig` | Flyway seed / profile `dev` | Bỏ kiot; tạo đúng tầng nhà ở + penthouse | 🟡 Chờ PR `feature/be-residence` |
| `entity/Apartment` | `residence/entity/Apartment` | Bỏ tập ID; diện tích `BigDecimal`; bỏ `KIOT`, sửa `PENHOUSE` → `PENTHOUSE` | 🟡 Chờ PR `feature/be-residence` |
| `entity/Resident` | `residence/entity/Household` + `Resident` | Tách hộ và nhân khẩu; liên kết bằng khóa ngoại | 🟡 Chờ PR `feature/be-residence` |
| `util/ExcelExportUtil` | `common/export/` | Giữ nguyên | 🟢 Xong (`refactor/be-foundation`) |
| `exception/GlobalExceptionHandler` | `common/exception/` | Phân loại lỗi theo [04-api-conventions.md](04-api-conventions.md#response-lỗi) | 🟢 Xong (`refactor/be-foundation`) |
| `validation/ValidPassword`, `UniqueName` | `common/validation/` | Giữ; `UniqueName` → `UniqueUsername` | 🟡 Một phần (`ValidPassword` xong; `UniqueUsername` chờ PR `feature/be-identity`) |
| `application.properties` | — | Placeholder `${DB_PASSWORD}`, `${JWT_SECRET}`; `ddl-auto=validate`; thêm `application-local.properties.example` | 🟢 Xong (`refactor/be-foundation`) |
| `Dockerfile` | — | Image chạy đổi từ `openjdk:17` sang `eclipse-temurin:17-jre` | 🟢 Xong (`refactor/be-foundation`) |

# CSDL: cài đặt, dữ liệu dùng chung và bảo mật

> Trạng thái: Nháp — chờ Sơn và Lượng chốt.

Tài liệu này quy định cách cả team dùng MySQL: cài ở máy mình, thay đổi schema, dữ liệu mẫu,
DB dùng chung, và giữ an toàn cho secret và dữ liệu cá nhân. Thiết kế bảng nằm ở
[03-erd.md](03-erd.md) và file module.

## Tổng quan

| Giai đoạn | Dữ liệu ở đâu | Ai dùng |
|---|---|---|
| Đang code (mọi giai đoạn) | MySQL **trên máy mỗi người** + dữ liệu mẫu trong repo | Người làm BE |
| Khi có billing (phần của Lượng) trở đi | Thêm **một DB dùng chung** trên cloud, chỉ chạy code đã merge vào `main` | FE, cả team khi test chung, demo, chấm bài |

Nguyên tắc: **schema chung nhờ Flyway, dữ liệu chung nhờ file seed trong repo.** DB dùng chung
chỉ để xem và demo, không ai trỏ code đang làm dở vào đó.

## Thống nhất chung

| Mục | Giá trị |
|---|---|
| Phiên bản | MySQL **8.0** |
| Tên DB | `bluemoon_db` |
| User của app (máy mình) | `bluemoon`, chỉ có quyền trên `bluemoon_db`; không dùng `root` |
| Cổng | `3306` |
| Charset / collation | `utf8mb4` / `utf8mb4_unicode_ci` (lưu được tiếng Việt) |
| Thời gian | Lưu giờ Việt Nam (`Asia/Ho_Chi_Minh`), cột `DATETIME`, không có múi giờ |
| Cấu hình không bí mật | Đặt sẵn trong `application.properties`, không ai phải tự sửa |
| Secret | Chỉ ở `application-local.properties` (đã gitignore) hoặc biến môi trường |

## Cài MySQL trên máy mình (WSL Ubuntu)

Chạy trong WSL Ubuntu, cùng chỗ với code và `./mvnw`:

```bash
sudo apt update && sudo apt install -y mysql-server
sudo service mysql start
```

Tạo DB và user cho app (`<mật-khẩu>` do mỗi người tự đặt, **không** gửi cho ai):

```bash
sudo mysql -e "CREATE DATABASE bluemoon_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'bluemoon'@'localhost' IDENTIFIED BY '<mật-khẩu>';
GRANT ALL PRIVILEGES ON bluemoon_db.* TO 'bluemoon'@'localhost';
CREATE USER 'bluemoon'@'127.0.0.1' IDENTIFIED BY '<mật-khẩu>';
GRANT ALL PRIVILEGES ON bluemoon_db.* TO 'bluemoon'@'127.0.0.1';"
```

User thứ hai (`@'127.0.0.1'`, cùng mật khẩu) để DBeaver trên Windows kết nối được: WSL2 chuyển cổng
vào MySQL bằng TCP `127.0.0.1`, MySQL coi đó là host khác với `localhost`.

Kiểm tra: `mysql -u bluemoon -p bluemoon_db -e "SELECT VERSION();"`

Cấu hình app: copy `backend/bluemoon/src/main/resources/application-local.properties.example`
thành `application-local.properties`, điền mật khẩu DB, JWT secret
(`openssl rand -base64 32`) và mật khẩu admin khởi tạo. Chạy:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Xem dữ liệu bằng giao diện: cài DBeaver hoặc MySQL Workbench trên Windows, kết nối
`127.0.0.1:3306`, user `bluemoon` (WSL2 tự chuyển `localhost` từ Windows vào WSL).

> Đã từng chạy template cũ: DB `bluemoon_db` cũ có sẵn bảng của template, Flyway sẽ báo lỗi.
> Xóa đi tạo lại theo mục [Reset DB](#reset-db-trên-máy-mình).

## Lưu thông tin kết nối ở máy mình

Mỗi máy dev chỉ cần **một** MySQL (`127.0.0.1:3306`, DB `bluemoon_db`); mọi nhánh và worktree dùng chung DB
này. Thông tin đăng nhập lưu **ngoài repo**, ở `~/.config/bluemoon/db.env`:

```bash
mkdir -p ~/.config/bluemoon && chmod 700 ~/.config/bluemoon
cat > ~/.config/bluemoon/db.env <<'EOF'
DB_URL=jdbc:mysql://localhost:3306/bluemoon_db
DB_USERNAME=bluemoon
DB_PASSWORD=<mật-khẩu-mysql>
ADMIN_INIT_PASSWORD=<mật-khẩu-admin-khởi-tạo>
JWT_SECRET=<openssl rand -base64 32>
EOF
chmod 600 ~/.config/bluemoon/db.env
```

- `application-local.properties` (gitignore) điền từ file này: `spring.datasource.password=$DB_PASSWORD`,
  `app.jwt.secret=$JWT_SECRET`, `app.admin.init-password=$ADMIN_INIT_PASSWORD`. Checkout nhánh khác trong cùng
  thư mục thì file vẫn còn; tạo worktree mới thì tạo lại file từ `db.env`.
- `ADMIN_INIT_PASSWORD` chỉ dùng lần đầu, khi DB chưa có ADMIN. Đã đổi mật khẩu `admin` qua app thì
  ghi mật khẩu mới ở chỗ riêng của mình; reset DB thì `admin` được tạo lại bằng `ADMIN_INIT_PASSWORD`.
- Trước khi chạy profile `local`: `sudo service mysql start` (WSL không tự bật MySQL sau khi khởi động lại).
- Không chép giá trị trong `db.env` vào file nào trong repo, chat hay log.

## Thay đổi schema

1. **Chỉ qua Flyway.** Migration ở `backend/bluemoon/src/main/resources/db/migration/`, tên
   `V<yyyyMMdd>_<n>__<mô_tả>.sql`.
2. Không sửa migration đã merge; muốn đổi thì thêm migration mới.
3. Không `ALTER`/`CREATE` tay trên DB máy mình. Lỡ làm thì reset DB.
4. Không dùng tùy chọn riêng của MySQL trong migration (`ENGINE=`, `CHARSET=` cấp bảng): test chạy
   bằng H2 chế độ MySQL. Charset đặt ở cấp DB lúc tạo.
5. **Khóa ngoại giữa module:** bảng của module sau tham chiếu bảng của module trước
   (vd `fee_obligation.household_id` → `household`). Migration của bảng được tham chiếu phải merge
   trước. Trước khi viết migration có khóa ngoại sang module của người khác, báo người đó.
6. Hai người merge migration lệch ngày (vd Lượng merge `V20261214_1` sau khi máy m đã chạy
   `V20261215_1`): profile `local` bật `spring.flyway.out-of-order=true` nên app vẫn chạy được.
   DB dùng chung **không** bật tùy chọn này.

## Dữ liệu mẫu (seed)

Dữ liệu mẫu nằm trong repo để ai pull về chạy app cũng có cùng một bộ dữ liệu. Áp dụng từ PR
residence (PR đầu tiên có bảng cần dữ liệu).

- Thư mục: `backend/bluemoon/src/main/resources/db/dev-data/`. Chỉ profile `local` (và DB dùng
  chung) nạp thư mục này, qua `spring.flyway.locations=classpath:db/migration,classpath:db/dev-data`.
- Mỗi module một file **repeatable**, chạy theo thứ tự tên:

  | File | Người phụ trách | Nội dung |
  |---|---|---|
  | `R__10_residence_seed.sql` | Sơn | 38 căn hộ (`id` 1–38: tầng 6–14 và 2 penthouse), chủ sở hữu |
  | `R__20_residence_household_seed.sql` | Sơn | 30 hộ (1 hộ đã chuyển đi), ~100 nhân khẩu, lịch sử biến đổi (vào/ra hộ, khai sinh, qua đời), tạm trú, tạm vắng |
  | `R__20_fee_seed.sql` | Lượng | 8 loại phí, 6 đợt thu (2 đợt tháng `CLOSED`, 1 `OPEN`, 1 `DRAFT`, 2 đợt đóng góp) |
  | `R__30_billing_seed.sql` | Lượng | Công nợ phí theo m² của 3 đợt đã phát hành, khoản nộp (đủ, một phần, đã hủy, đóng góp tự nguyện) |

  Bộ seed đủ để demo từ đầu đến cuối (căn hộ → hộ → nhân khẩu → đợt thu → công nợ → thu tiền).
  Số liệu sinh một lần từ seed ngẫu nhiên cố định rồi commit nguyên văn, nên mọi máy ra cùng một bộ dữ
  liệu. `amount_paid` của công nợ luôn bằng tổng khoản nộp `VALID`.

- Flyway chạy lại file repeatable mỗi khi nội dung đổi, nên file phải **chạy lại được nhiều lần**:
  dùng `INSERT IGNORE` với **ID cố định**, để file sau tham chiếu được dữ liệu của file trước
  (vd hộ `id = 1` ở căn `101`).
- Xóa hoặc sửa dòng đã có trong seed thì cả team phải reset DB; ghi rõ trong mô tả PR.
- **Chỉ dùng dữ liệu giả:** tên tự bịa, CCCD dạng `001099000001`, số điện thoại `09xxxxxxxx` giả.
  Không dùng dữ liệu người thật, kể cả của người trong team: repo đang public.
- **Không seed tài khoản đăng nhập.** Tài khoản `admin` do app tạo lúc khởi động từ
  `ADMIN_INIT_PASSWORD`; tài khoản khác tạo qua giao diện quản trị.
- **Giới hạn `R__20_residence_household_seed.sql` và `R__30_billing_seed.sql` trên DB mới chưa có
  `ADMIN`:** `residence_change.recorded_by` và `payment.collected_by` cần trỏ tới tài khoản `ADMIN`,
  nên toàn bộ lệnh chèn của hai file này chỉ chạy khi `user_account` đã có `ADMIN` (tránh lỗi khóa
  ngoại khi Flyway chạy trước `AdminBootstrap`). Với DB mới tinh, chạy app một lần để tạo `admin`, xóa
  dòng của hai file này khỏi bảng `flyway_schema_history` rồi chạy lại để nạp seed hộ và công nợ.

## Reset DB trên máy mình

Khi data bị hỏng, khi seed đổi kiểu phải reset, hoặc khi chuyển giữa các nhánh có migration khác
nhau:

```bash
sudo mysql -e "DROP DATABASE bluemoon_db;
CREATE DATABASE bluemoon_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Flyway tạo lại bảng và nạp lại seed. Riêng `R__20_residence_household_seed.sql` và
`R__30_billing_seed.sql` sẽ nạp 0 dòng ở lần chạy đầu tiên vì DB mới chưa có tài khoản `ADMIN` (xem
mục giới hạn ở trên); sau khi app khởi động xong và tạo `admin`, dừng app, chạy

```sql
DELETE FROM flyway_schema_history
WHERE script IN ('R__20_residence_household_seed.sql', 'R__30_billing_seed.sql');
```

rồi chạy lại app để nạp seed hộ và công nợ. User `bluemoon` vẫn giữ quyền vì quyền gắn
với tên DB.

## DB dùng chung

Dựng khi bắt đầu phần billing; trước đó chưa cần.

### Vai trò

| Ai | Làm gì |
|---|---|
| Người quản lý DB (1 người, chốt sau) | Tạo DB, tạo user, giữ tài khoản admin của DB, backup, reset khi cần |
| Bản deploy của BE (chạy từ `main`) | User duy nhất được sửa schema và ghi dữ liệu |
| Thành viên team | Xem dữ liệu bằng user chỉ đọc |
| FE | Gọi API của bản deploy, **không** kết nối thẳng vào DB |

### Tài khoản

| User | Quyền | Ai giữ |
|---|---|---|
| admin của nhà cung cấp | Toàn quyền | Chỉ người quản lý |
| `bluemoon_app` | Toàn quyền trên `bluemoon_db` (để Flyway chạy) | Chỉ nằm trong biến môi trường của bản deploy |
| `bluemoon_readonly` | Chỉ `SELECT` trên `bluemoon_db` | Thành viên team, để xem bằng DBeaver |

Không ai có mật khẩu `bluemoon_app` ở máy mình, nên không ai vô tình chạy app local vào DB chung.

### Quy trình

1. Code merge vào `main` → deploy BE → Flyway áp migration mới lên DB chung.
2. Trước khi deploy bản có migration mới: người quản lý backup (`mysqldump`), lưu ở chỗ riêng
   của team, không đăng công khai.
3. Dữ liệu trên DB chung lấy từ cùng bộ seed (dữ liệu giả), cộng dữ liệu team nhập khi test.
4. Reset DB chung: chỉ người quản lý làm, báo trước trong nhóm.
5. Kết nối bắt buộc SSL; bật giới hạn IP nếu nhà cung cấp hỗ trợ.

Nhà cung cấp (vd Aiven, Railway,...): chọn khi dựng, ghi lại tên và cách kết nối (không ghi mật khẩu) vào mục này.

## Bảo mật

### Secret

- Không commit secret: mật khẩu DB, JWT secret, mật khẩu admin. Repo chỉ có file `.example` với
  giá trị giả. Trước khi commit, xem lại `git diff --cached`.
- Mỗi người dùng secret riêng ở máy mình; không cần chia cho nhau.
- Secret của DB chung và bản deploy chỉ nằm trong biến môi trường của nền tảng deploy. Cần đưa cho
  nhau thì dùng link tự hủy (vd Bitwarden Send); **không** gửi qua Zalo, Messenger, email.
- **Lỡ lộ secret** (commit lên repo, gửi vào nhóm chat): đổi secret đó ngay, rồi mới xóa khỏi
  file. Repo public nên lịch sử git vẫn giữ giá trị cũ; xóa file không đủ. JWT secret và mật khẩu
  DB của template cũ trên `main` thuộc trường hợp này: không dùng lại.

### Dữ liệu cá nhân

Nhân khẩu có họ tên, ngày sinh, CCCD, số điện thoại: là dữ liệu cá nhân (Nghị định 13/2023/NĐ-CP).

- Seed và DB chung chỉ chứa dữ liệu giả.
- File dump, file Excel xuất ra có chứa dữ liệu: không đăng lên chỗ công khai.
- Xuất thông tin dân cư chỉ ADMIN và STAFF làm được
  ([ma trận phân quyền](modules/identity.md#ma-trận-phân-quyền)).
- Không ghi CCCD, số điện thoại ra log; log SQL lỗi của Hibernate
  (`org.hibernate.engine.jdbc.spi.SqlExceptionHelper`) bị tắt trong `application.properties` để lỗi
  vi phạm `UNIQUE` không làm lộ CCCD, còn `residence` chỉ log tên constraint (cùng
  `SQLState`/`errorCode`) khi đổi lỗi toàn vẹn thành 409.

### Trong code

- Mật khẩu tài khoản băm BCrypt; API không bao giờ trả `password_hash`.
- Không ghi mật khẩu, token, chuỗi kết nối DB ra log.
- Mọi endpoint (trừ đăng nhập) có `@PreAuthorize` theo ma trận phân quyền.

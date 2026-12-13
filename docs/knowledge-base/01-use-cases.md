# Use case

> Trạng thái: Nháp

## Danh sách use case

| Mã | Use case | Tác nhân | Module | Phiên bản |
|---|---|---|---|---|
| UC01 | Đăng nhập | Tất cả | identity | v1 |
| UC02 | Đăng ký (cấp) tài khoản | ADMIN | identity | v1 |
| UC03 | Phân quyền, khóa/mở tài khoản, đặt lại mật khẩu | ADMIN | identity | v1 |
| UC04 | Đổi mật khẩu, sửa thông tin cá nhân | Tất cả | identity | v1 |
| UC05 | Quản lý căn hộ và chủ sở hữu | ADMIN, STAFF | residence | v1 |
| UC06 | Quản lý hộ gia đình | ADMIN, STAFF | residence | v1 |
| UC07 | Quản lý nhân khẩu, biến đổi nhân khẩu | ADMIN, STAFF | residence | v1 |
| UC08 | Quản lý tạm trú, tạm vắng | ADMIN, STAFF | residence | v1 |
| UC09 | Xuất thông tin dân cư cho cơ quan chức năng | ADMIN, STAFF | residence | v1 |
| UC10 | Tạo khoản thu (loại phí, đơn giá) | ADMIN, ACCOUNTANT | fee | v1 |
| UC11 | Tạo và phát hành đợt thu | ADMIN, ACCOUNTANT | fee, billing | v1 |
| UC12 | Thu phí (ghi nhận thanh toán, in phiếu thu) | ADMIN, ACCOUNTANT | billing | v1 |
| UC13 | Hủy khoản đã thu | ADMIN | billing | v1 |
| UC14 | In thông báo thu tiền theo hộ | ADMIN, ACCOUNTANT | billing | v1 |
| UC15 | Tra cứu, tìm kiếm | Tất cả | reporting | v1 |
| UC16 | Thống kê các khoản thu và đóng góp | Tất cả | reporting | v1 |
| UC17 | Quản lý phương tiện | ADMIN, STAFF | residence | v2 |
| UC18 | Nhập hóa đơn điện, nước, internet | ADMIN, ACCOUNTANT | billing | v2 |

Quyền chi tiết theo vai trò: [modules/identity.md](modules/identity.md#ma-trận-phân-quyền).

## Sơ đồ use case

Mermaid chưa có loại use case diagram; dùng `flowchart` thay thế. Bản UML chuẩn cho báo cáo
vẽ lại từ sơ đồ này.

```mermaid
flowchart LR
    admin["👤 ADMIN"]
    acc["👤 ACCOUNTANT"]
    staff["👤 STAFF"]

    subgraph identity["Tài khoản"]
        UC01([UC01 Đăng nhập])
        UC02([UC02 Cấp tài khoản])
        UC03([UC03 Phân quyền / khóa tài khoản])
        UC04([UC04 Đổi mật khẩu, thông tin cá nhân])
    end

    subgraph residence["Dân cư"]
        UC05([UC05 Quản lý căn hộ])
        UC06([UC06 Quản lý hộ gia đình])
        UC07([UC07 Quản lý nhân khẩu])
        UC08([UC08 Tạm trú / tạm vắng])
        UC09([UC09 Xuất thông tin dân cư])
    end

    subgraph money["Thu phí"]
        UC10([UC10 Tạo khoản thu])
        UC11([UC11 Phát hành đợt thu])
        UC12([UC12 Thu phí])
        UC13([UC13 Hủy khoản đã thu])
        UC14([UC14 In thông báo thu tiền])
    end

    subgraph report["Thống kê"]
        UC15([UC15 Tra cứu])
        UC16([UC16 Thống kê])
    end

    admin --- UC02 & UC03 & UC13
    admin --- UC05 & UC10 & UC12
    acc --- UC10 & UC11 & UC12 & UC14
    staff --- UC05 & UC06 & UC07 & UC08 & UC09
    admin & acc & staff --- UC01 & UC04 & UC15 & UC16
```

## Đặc tả 4 luồng chính

Mẫu đặc tả: *Tác nhân · Tiền điều kiện · Luồng chính · Luồng thay thế/ngoại lệ · Hậu điều kiện*.

### UC02 — Đăng ký (cấp) tài khoản

- **Tác nhân:** ADMIN.
- **Tiền điều kiện:** ADMIN đã đăng nhập.
- **Luồng chính:**
  1. ADMIN mở màn hình quản lý tài khoản, chọn "Tạo tài khoản".
  2. Nhập tên đăng nhập, họ tên, email, số điện thoại, vai trò. Mật khẩu tạm: để mặc định "Tạo
     mật khẩu ngẫu nhiên", hoặc bỏ chọn và tự nhập
     ([ADR 0010](decisions/0010-temporary-password-entered-or-generated.md)).
  3. Hệ thống kiểm tra dữ liệu, sinh mật khẩu tạm nếu ADMIN không nhập, lưu tài khoản (mật khẩu
     băm BCrypt), đánh dấu `mustChangePassword = true`. Mật khẩu vừa sinh hiển thị cho ADMIN
     **một lần**.
  4. ADMIN gửi tên đăng nhập và mật khẩu tạm cho thành viên.
  5. Thành viên đăng nhập lần đầu, hệ thống bắt đổi mật khẩu.
- **Ngoại lệ:** tên đăng nhập hoặc email đã tồn tại → báo lỗi 409; dữ liệu sai → báo lỗi theo
  từng trường.
- **Hậu điều kiện:** tài khoản ở trạng thái `ACTIVE`.

### UC10, UC11 — Tạo khoản thu và phát hành đợt thu

- **Tác nhân:** ADMIN, ACCOUNTANT.
- **Tiền điều kiện:** đã có dữ liệu căn hộ và hộ gia đình đang ở.
- **Luồng chính:**
  1. Tạo loại phí (nếu chưa có): tên, loại (bắt buộc / tự nguyện), cách tính, đơn giá.
  2. Tạo đợt thu: tên (vd "Tháng 12/2026", "Quỹ vì người nghèo 2026"), thời gian, hạn nộp,
     chọn các loại phí trong đợt.
  3. Bấm "Phát hành". Hệ thống sinh công nợ cho từng hộ đang ở × từng phí bắt buộc trong đợt,
     lưu kèm số lượng (m², số xe) và đơn giá tại thời điểm phát hành.
- **Ngoại lệ:** đợt đã phát hành → không phát hành lại (409); phí tự nguyện không sinh công nợ.
- **Hậu điều kiện:** đợt thu ở trạng thái `OPEN`, mỗi hộ có danh sách khoản phải nộp.

### UC12 — Thu phí

- **Tác nhân:** ADMIN, ACCOUNTANT.
- **Tiền điều kiện:** có đợt thu đang mở.
- **Luồng chính:**
  1. Tìm hộ theo mã căn hộ hoặc tên chủ hộ.
  2. Hệ thống hiển thị các khoản còn nợ của hộ.
  3. Nhập số tiền nộp cho từng khoản (cho phép nộp một phần), hình thức nộp.
  4. Hệ thống lưu thanh toán kèm người thu (lấy từ tài khoản đang đăng nhập), cập nhật trạng
     thái khoản (`UNPAID` → `PARTIAL` → `PAID`).
  5. In phiếu thu.
- **Luồng thay thế:** khoản tự nguyện — chọn đợt đóng góp, nhập số tiền hộ đóng; không cần
  công nợ trước.
- **Ngoại lệ:** nộp vượt số còn nợ → báo lỗi.
- **Hậu điều kiện:** thanh toán được lưu, không xóa được; chỉ ADMIN hủy được kèm lý do (UC13).

### UC16 — Thống kê các khoản đóng góp

- **Tác nhân:** tất cả.
- **Luồng chính:**
  1. Chọn đợt đóng góp (hoặc khoảng thời gian).
  2. Hệ thống hiển thị: tổng tiền, số hộ đã đóng / tổng số hộ, danh sách chi tiết theo hộ
     (tương tự sổ thu thủ công ở Hình 1-1 của đề).
  3. Xuất Excel nếu cần.
- **Mở rộng:** với phí bắt buộc — phải thu, đã thu, còn nợ, danh sách hộ quá hạn.

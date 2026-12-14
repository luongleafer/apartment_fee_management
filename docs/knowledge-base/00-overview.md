# Tổng quan

> Trạng thái: Nháp · Nguồn: [problem_statement.md](../problem_statement.md)

## Bài toán

Chung cư BlueMoon (30 tầng: tầng 1 kiot, 4 tầng đế, 24 tầng nhà ở, 1 tầng penthouse) do
**Ban quản trị** quản lý và thu phí. Hiện việc thu phí làm thủ công kết hợp Excel. Hệ thống
cần số hóa việc quản lý các khoản thu và thông tin căn hộ, hộ gia đình, nhân khẩu.

## Tác nhân

| Tác nhân | Mô tả |
|---|---|
| Quản trị viên (`ADMIN`) | Thành viên Ban quản trị phụ trách hệ thống: cấp tài khoản, phân quyền, cấu hình khoản thu |
| Kế toán (`ACCOUNTANT`) | Thành viên Ban quản trị phụ trách thu tiền: tạo đợt thu, ghi nhận thu phí |
| Cán bộ dân cư (`STAFF`) | Thành viên Ban quản trị phụ trách hồ sơ căn hộ, hộ gia đình, nhân khẩu |

Chỉ thành viên Ban quản trị đăng nhập hệ thống. **Cư dân không có tài khoản** — hộ gia đình
và nhân khẩu là dữ liệu do Ban quản trị quản lý (xem
[ADR 0003](decisions/0003-only-board-members-use-the-system.md)).

## Phạm vi

### v1.0

- Tài khoản: Quản trị viên cấp tài khoản và phân quyền; đăng nhập; đổi mật khẩu; sửa thông tin
  cá nhân.
- Căn hộ, chủ sở hữu, hộ gia đình, nhân khẩu; biến đổi nhân khẩu (gồm chuyển hộ và đổi chủ
  hộ); tạm trú, tạm vắng; xuất thông tin cho cơ quan chức năng.
- Khoản thu: phí dịch vụ và phí quản lý (bắt buộc, theo m²/tháng, chủ sở hữu đóng kể cả khi
  căn trống — [ADR 0008](decisions/0008-apartment-ownership.md)), các khoản đóng góp tự nguyện
  theo đợt.
- Thu phí: sinh công nợ theo đợt, ghi nhận thu tiền, phiếu thu, thông báo thu tiền theo hộ.
- Tra cứu, tìm kiếm, thống kê các khoản thu và đóng góp.

### v2.0

- Phương tiện (xe máy, ô tô) theo hộ; phí gửi xe theo tháng.
- Thu hộ điện, nước, internet theo thông báo của nhà cung cấp.

### Ngoài phạm vi

- Kiot tầng 1 (xem [ADR 0004](decisions/0004-households-only-exclude-kiosks.md)).
- Cổng cho cư dân, thông báo đẩy, thanh toán trực tuyến.

## Luồng nghiệp vụ chính (theo đề)

1. Đăng ký tài khoản — hiện thực là *Quản trị viên cấp tài khoản*
   ([ADR 0002](decisions/0002-admin-provisions-accounts.md)).
2. Tạo khoản thu.
3. Thu phí.
4. Thống kê các khoản đóng góp.

Đặc tả chi tiết: [01-use-cases.md](01-use-cases.md).

## Số liệu từ đề

| Khoản                     | Cách tính                   | Đơn giá                                                       |
| ------------------------- | --------------------------- | ------------------------------------------------------------- |
| Phí dịch vụ               | diện tích × đơn giá / tháng | 2.500 – 16.500 đ/m² (cấu hình được)                           |
| Phí quản lý               | diện tích × đơn giá / tháng | từ 7.000 đ/m² (cấu hình được)                                 |
| Đóng góp                  | tự nguyện, theo đợt         | không có số phải nộp                                          |
| Gửi xe máy (v2)           | số xe × đơn giá / tháng     | 70.000 đ/xe                                                   |
| Gửi ô tô (v2)             | số xe × đơn giá / tháng     | 1.200.000 đ/xe (đề ghi "1.200.000 nghìn đồng" — lỗi đánh máy) |
| Điện, nước, internet (v2) | theo hóa đơn nhà cung cấp   | nhập từ thông báo                                             |

## Các điểm cần chốt

| # | Câu hỏi | Đề xuất | Trạng thái |
|---|---|---|---|
| 1 | Vai trò trong Ban quản trị | 3 vai trò `ADMIN` / `ACCOUNTANT` / `STAFF`, ma trận ở [identity.md](modules/identity.md#ma-trận-phân-quyền) | FE đồng ý; chờ Lượng xác nhận phần fee/billing |
| 2 | Phiếu thu, thông báo thu tiền in ở đâu | FE in từ trình duyệt, không sinh PDF ở backend. BE trả JSON; file Excel vẫn do BE xuất | **Đã chốt** |
| 3 | Đơn giá thay đổi giữa kỳ | Áp dụng từ đợt thu sau; công nợ đã sinh giữ nguyên (snapshot) | Chờ chốt |
| 4 | Hộ chuyển đi giữa tháng | Vẫn thu trọn tháng đó; từ đợt sau không sinh công nợ. Theo mục 6, chỉ còn áp dụng cho phí theo hộ (v2): phí theo m² không dừng khi hộ chuyển đi | Chờ chốt |
| 5 | Ai đóng phí dịch vụ, phí quản lý | Chủ sở hữu, kể cả khi căn trống. Quản lý chủ sở hữu bằng `apartment_owner` ([ADR 0008](decisions/0008-apartment-ownership.md)) | **Đã chốt** (Sơn) |
| 6 | Công nợ gắn với hộ hay căn hộ | Mọi công nợ và thanh toán gắn với căn hộ, `household_id` chỉ là snapshot hộ đang ở; không quy định ai phải đóng; thống kê đóng góp theo căn ([ADR 0009](decisions/0009-billing-by-apartment.md)) | **Đã chốt** (Sơn, Lượng) |
| 7 | Mô hình chủ hộ và lịch sử nhân khẩu | Chủ hộ là `relation_to_head = HEAD`, mỗi người một hộ; log chuyển hộ, đổi chủ hộ ([ADR 0006](decisions/0006-head-of-household-as-resident-relation.md), [ADR 0007](decisions/0007-residence-state-and-history.md)) | **Đã chốt** (Sơn) |
| 8 | Ai đặt mật khẩu tạm khi cấp tài khoản, đặt lại mật khẩu | ADMIN tự nhập hoặc để server sinh ngẫu nhiên 12 ký tự (FE mặc định chọn sinh); chuỗi sinh ra trả cho ADMIN một lần ([ADR 0010](decisions/0010-temporary-password-entered-or-generated.md)) | **Đã chốt** (Sơn, Lượng) |

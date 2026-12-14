# Design: contract residence PR 3 (tạm trú, tạm vắng, xuất dữ liệu)

> **Lưu ý:** File này ghi lại thiết kế tại thời điểm quyết định. Hành vi chính thức là contract
> trong [docs/knowledge-base/modules/residence.md](../../knowledge-base/modules/residence.md)
> (mục **"Contract: tạm trú, tạm vắng, xuất dữ liệu"**, thêm ở PR 3); khi khác nhau thì contract là nguồn đúng.

> Ngày: 2026-12-14 · Phụ trách: Sơn · Nhánh: `feature/be-residence-temp-export` (tách từ
> `feature/be-residence-households` @ `1fe98b5`, merge `main` vào sau khi #21 merge)

## Mục đích

PR 3/3 của backend `residence`. PR 1 (#16) làm căn hộ và chủ sở hữu, PR 2 (#21) làm hộ, nhân khẩu,
biến đổi nhân khẩu. PR 3 làm phần còn lại để Ban quản trị **cung cấp thông tin cho cơ quan chức
năng** (`docs/problem_statement.md`): đăng ký tạm trú (gia hạn), tạm vắng, và xuất danh sách căn hộ,
nhân khẩu ra Excel.

FE (PR #17, nhánh `feature/fe-residence-management`) đã đoán shape: body tạm trú
`{residentId, fromDate, toDate, reason}`, tạm vắng thêm `destination`; list có phân trang lọc theo
`residentId`; export gửi bộ lọc của bảng + `format=xlsx`, nhận blob và tên file từ
`Content-Disposition`. Contract dưới đây giữ các shape đó.

## Mục tiêu / ngoài phạm vi

Mục tiêu: 6 endpoint (`GET`/`POST /temp-residences`, `GET`/`POST /temp-absences`,
`GET /apartments/export`, `GET /residents/export`). Xong PR 3 thì residence v1 đủ yêu cầu đề bài.

Ngoài phạm vi:

- Sửa/xóa một lần đăng ký tạm trú/tạm vắng (`PUT`/`DELETE`). Hệ quả đã chấp nhận: nhập sai không
  sửa được qua API.
- Chuyển thường trú ↔ tạm trú, log `RESIDENCE_TYPE_CHANGE` (ADR 0007: sau v1).
- Mẫu xuất theo biểu mẫu chính thức của công an (user chốt: đề bài không nói rõ, xuất danh sách
  theo dữ liệu nghiệp vụ). CSV, PDF.
- Xe (v2).
- Đồ treo từ PR 2 (helper tạo hộ lặp ở `HouseholdService`, log tên constraint ở identity/apartment,
  thông điệp "Không tìm thấy hộ gia đình" của #19): PR riêng.
- Migration: không cần, bảng `temp_residence`, `temp_absence` đã có ở `V20261213_1`.

Phản mục tiêu: một người có hai khoảng tạm trú (hoặc hai khoảng tạm vắng) chồng nhau, kể cả khi hai
request đến cùng lúc; đăng ký tạm trú/tạm vắng cho người đã chuyển đi hoặc đã mất; file xuất lệch
với kết quả lọc trên màn hình.

## Phương án đã cân nhắc

### Mẫu file xuất

| Phương án | Kết luận |
|---|---|
| Theo biểu mẫu chính thức (sổ tạm trú/tạm vắng, cột và tiêu đề cố định) | Bác: đề bài không đưa mẫu, không có mẫu thật để làm theo |
| **Danh sách xlsx theo dữ liệu nghiệp vụ, cùng bộ lọc với màn danh sách** | **Chọn (user).** Khớp FE đã làm, dùng lại `common/export/ExcelExportUtil` + `poi-ooxml` có sẵn |

### Cách sinh file

Dữ liệu cỡ vài nghìn dòng (≈ 24 tầng nhà ở), nên dựng `XSSFWorkbook` trong bộ nhớ bằng
`ExcelExportUtil` rồi ghi ra response. Streaming (`SXSSFWorkbook`) không cần ở quy mô này.

### Ai được đăng ký

| Điểm | Quyết định |
|---|---|
| Tạm trú | Nhân khẩu `ACTIVE` **và** `residenceType = TEMPORARY` (gia hạn hoặc đăng ký lần mới). Phải kiểm cả hai: khi rời hộ `residenceType` vẫn giữ giá trị cũ, chỉ kiểm `TEMPORARY` thì người đã chuyển đi vẫn gia hạn được (user đồng ý) |
| Tạm vắng | Mọi nhân khẩu `ACTIVE` (thường trú hoặc tạm trú) |
| Người đang tạm vắng rồi chết/chuyển đi | Không chặn, không tự cắt khoảng; lịch sử giữ nguyên. "Đang tạm vắng" chỉ tính với người `ACTIVE` |
| Người chuyển căn trong BlueMoon (`TRANSFER`) | Vẫn `ACTIVE`, đăng ký bình thường; bản ghi gắn với người, không gắn với hộ |

## Contract

Path tính từ `/api`. Role: ghi = ADMIN, STAFF; đọc = mọi role; export = ADMIN, STAFF.
Chuẩn hóa chuỗi như PR 1/2 (trim, rỗng → `null`). Trường ngoài contract → `400 VALIDATION_ERROR`.

### Tạm trú

**`POST /temp-residences`**

```json
{ "residentId": 42, "fromDate": "2027-07-01", "toDate": "2027-12-31", "reason": "Gia hạn thuê nhà" }
```

- `residentId`, `fromDate`, `toDate` bắt buộc; `reason` tối đa 255 → thiếu/sai định dạng `400`.
- `residentId` không tồn tại → `404 NOT_FOUND`.
- Người không `ACTIVE` → `422 RESIDENT_INACTIVE`.
- Người `PERMANENT` → `422 BUSINESS_RULE_VIOLATION` *(quyết định của Claude: là luật nghiệp vụ như
  các trường hợp tương tự ở PR 2, không phải xung đột dữ liệu)*.
- Ngày: `fromDate ≤ toDate`, và `fromDate ≥` ngày vào BlueMoon lần gần nhất của người đó
  (`change_date` mới nhất trong các dòng `BIRTH`/`MOVE_IN` có `resident_id` là người đó) → ngược
  lại `422 INVALID_DATE_RANGE`. Ngày tương lai được phép (đăng ký trước kỳ gia hạn)
  *(quyết định của Claude)*.
- Khoảng mới chồng (tính cả ngày biên: `from ≤ other.to AND to ≥ other.from`) với khoảng tạm trú
  khác của cùng người → `409 CONFLICT` (đã ghi trong `residence.md`).
- `201` `TempResidenceResponse`.

**`GET /temp-residences`**: `PageResponse<TempResidenceResponse>`. Query: `residentId`,
`householdId` (hộ **hiện tại** của nhân khẩu), `current` (`true` = khoảng chứa ngày hôm nay **và**
nhân khẩu đang `ACTIVE`; bỏ trống hoặc `false` = tất cả), `page`, `size`, `sort` (`fromDate`, `toDate`; mặc định `fromDate,desc`; luôn nối
`id,desc`; trường khác → `400`) *(quyết định của Claude: `householdId`, `current`, sort)*.

```json
{
  "id": 5,
  "residentId": 42,
  "residentFullName": "Trần Văn A",
  "householdId": 10,
  "apartmentCode": "1203",
  "fromDate": "2027-07-01",
  "toDate": "2027-12-31",
  "reason": "Gia hạn thuê nhà"
}
```

`householdId`/`apartmentCode` là hộ/căn hiện tại của người (người đã chuyển đi: hộ cuối cùng).

### Tạm vắng

**`POST /temp-absences`**: `{ residentId, fromDate, toDate, destination, reason }`.
Luật như tạm trú, trừ: không kiểm `residenceType`; `destination` tối đa 255, tùy chọn.
`201` `TempAbsenceResponse` (như `TempResidenceResponse` thêm `destination`).

**`GET /temp-absences`**: query và sort như `GET /temp-residences`.

### Luật chung khi ghi

- Mỗi `POST` một transaction `READ_COMMITTED`, khóa theo luật PR 2: dòng hộ hiện tại của người
  (`SELECT … FOR UPDATE`) trước, dòng nhân khẩu sau; rồi mới đọc các khoảng cũ để kiểm chồng. Hai
  request đồng thời cho cùng người vì vậy chạy tuần tự, không lọt hai khoảng chồng nhau.
- Kiểm chồng khoảng tạm trú đặt ở `ResidenceEventWriter.addTemporaryResidence`, nên áp dụng cả cho
  các đường ghi tạm trú của PR 2 (người `MOVED_OUT` quay lại có thể còn khoảng cũ) *(quyết định của
  Claude)*.

### Xuất dữ liệu

**`GET /apartments/export`**: query giống `GET /apartments` (`keyword`, `floor`, `status`, `type`)
+ `format`. Không phân trang, sắp theo mã căn. Cột:

| Mã căn | Tầng | Loại | Diện tích (m²) | Trạng thái | Chủ sở hữu đại diện | Chủ hộ | Số nhân khẩu |

**`GET /residents/export`**: query giống `GET /residents` (`keyword`, `householdId`, `apartmentId`,
`status`, `residenceType`) + `format`. Không phân trang, sắp theo mã căn, rồi hộ (hộ vào sau đứng
trước: ngày vào hộ giảm dần, rồi id hộ giảm dần), rồi chủ hộ trước, rồi họ tên. Cột:

| Họ tên | Ngày sinh | Giới tính | CCCD | Mã căn | Chủ hộ | Quan hệ với chủ hộ | Thường trú/Tạm trú | Tạm trú đến | Tạm vắng đến | Trạng thái |

- "Tạm trú đến" / "Tạm vắng đến": `to_date` của khoảng chứa ngày hôm nay, chỉ với nhân khẩu `ACTIVE`;
  trống nếu không có.
- Enum hiển thị nhãn tiếng Việt (vd `TEMPORARY` → "Tạm trú", `CHILD` → "Con"); ngày `dd/MM/yyyy`.
- `format`: chỉ `xlsx` (bỏ trống coi như `xlsx`), giá trị khác → `400 VALIDATION_ERROR`.
- File: dòng tiêu đề, dòng "Xuất báo cáo lúc: …" (theo `Clock` của app), dòng header, dữ liệu.
  `Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`,
  `Content-Disposition: attachment; filename="apartments_yyyyMMdd_HHmmss.xlsx"` (`residents_…`).
- File chứa CCCD đầy đủ (mục đích là nộp cơ quan chức năng); không log nội dung file hay CCCD
  (`06-database.md`, mục dữ liệu cá nhân).
- Lỗi xảy ra trước khi ghi file vẫn trả body lỗi JSON chuẩn (FE `parseExportError` đọc blob).

### Mã lỗi

Dùng lại mã của PR 2: `404 NOT_FOUND`, `409 CONFLICT` (chồng khoảng), `422 RESIDENT_INACTIVE`,
`422 INVALID_DATE_RANGE`, `422 BUSINESS_RULE_VIOLATION`. Không thêm mã mới.

## Docs cần cập nhật (cùng PR 3)

- `modules/residence.md`: thêm mục "Contract: tạm trú, tạm vắng, xuất dữ liệu"; 6 dòng 🟡 → 🟢 khi
  code xong; bỏ TODO "bổ sung contract … PR 3"; "Việc cần chốt": mẫu xuất đã chốt (danh sách xlsx),
  ghi phần sửa/xóa đăng ký tạm trú/tạm vắng là để sau v1.
- `02-architecture.md`: cây package residence nếu thêm class/thư mục mới.

## Để lại cho builder

- Tên class và chia service (vd `TempRegistrationService` hoặc hai service riêng; `ResidenceExportService`).
- Entity/repository `TempAbsence` (chưa có), query kiểm chồng, query lấy "khoảng hiện tại" theo lô
  cho export (tránh N+1).
- Ánh xạ nhãn tiếng Việt của enum (đặt cạnh export của residence).
- Seed dev cho tạm trú/tạm vắng (tùy chọn).

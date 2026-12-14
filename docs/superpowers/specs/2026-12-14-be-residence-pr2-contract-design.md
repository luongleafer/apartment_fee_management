# Design: contract residence PR 2 (hộ, nhân khẩu, biến đổi nhân khẩu)

> **Lưu ý:** File này ghi lại thiết kế tại thời điểm quyết định. Hành vi chính thức là contract
> trong [docs/knowledge-base/modules/residence.md](../../knowledge-base/modules/residence.md#contract-hộ-nhân-khẩu-biến-đổi-nhân-khẩu)
> (mục **"Contract: hộ, nhân khẩu, biến đổi nhân khẩu"**); khi khác nhau thì contract là nguồn đúng.
> Các điểm đã đổi sau thiết kế: luật `temp_residence` và cấm chồng thời gian giữa các hộ cùng căn ở
> `PUT /households/{id}` / `POST /households`; thứ tự ghi khi đổi chủ hộ; khóa bi quan
> `PESSIMISTIC_WRITE` + mức cô lập `READ_COMMITTED` thay cho chỉ "UNIQUE + transaction".

> Ngày: 2026-12-14 · Phụ trách: Sơn · Nhánh: `feature/be-residence-households`

## Mục đích

PR 1 (#16) đã làm căn hộ và chủ sở hữu. PR 2 làm phần còn lại của UC quản lý dân cư cho Ban
quản trị: **hộ**, **nhân khẩu**, **biến đổi nhân khẩu**. Contract được chốt trước khi code,
để PR 2 code đúng theo và FE (PR #17, đang dùng contract tự đoán) sửa một lần theo contract này.
FE sẽ đổi theo backend, nên **không cần giữ tương thích** với shape FE đã đoán.

Nguồn: `docs/problem_statement.md` (BQT cung cấp thông tin nhân khẩu, biến đổi nhân khẩu, tạm
trú, tạm vắng cho cơ quan chức năng), ADR 0006, 0007, 0008, `modules/residence.md`.

## Mục tiêu / ngoài phạm vi

Mục tiêu: 11 endpoint, ghi lịch sử biến đổi nhân khẩu đúng ADR 0007, giữ các bất biến (một hộ
đang ở mỗi căn, đúng một chủ hộ mỗi hộ đang ở, `apartment.status` suy ra từ hộ).

Ngoài phạm vi PR 2:

- Danh sách/gia hạn tạm trú, tạm vắng, chuyển tạm trú ↔ thường trú, export (PR 3). PR 2 chỉ
  **ghi** dòng `temp_residence` khi tạo nhân khẩu tạm trú.
- Liên kết `apartment_owner.resident_id` (vẫn luôn `null`, mở ở PR sau).
- Trạng thái đăng ký cư trú với công an (đã cân nhắc, bỏ: đề bài không yêu cầu).
- Tách hộ, log `RELATION_CHANGE`, `RESIDENCE_TYPE_CHANGE` (ADR 0007: sau v1).
- Hàm tra cứu căn ↔ hộ cho billing (yêu cầu ở PR #18): chốt trong #18, không thuộc PR 2.
- Bảng đã tạo đủ ở `V20261213_1`; PR 2 chỉ thêm một migration nhỏ cho dấu vết sửa ngày (mục "Sửa ngày nhập nhầm").

Phản mục tiêu: có nhân khẩu mà không có dòng lịch sử vào hộ; có người tạm trú không có thời hạn;
hộ đang ở không có chủ hộ; client tự khai các giá trị server suy ra được (`fromHouseholdId`,
`previousHeadId`) rồi lệch với dữ liệu thật.

## Phương án đã cân nhắc

### Ghi `BIRTH`/`MOVE_IN` ở đâu

| Phương án | Kết luận |
|---|---|
| **A. Endpoint tạo người tự ghi biến đổi** (`POST /households` ghi `MOVE_IN`+`HEAD` cho chủ hộ; `POST /households/{id}/residents` nhận `changeType: BIRTH \| MOVE_IN`) | **Chọn.** Không bao giờ có nhân khẩu thiếu lịch sử; giữ nguyên bảng endpoint; không đổi schema |
| B. Một endpoint `POST /residence-changes` cho mọi loại, `BIRTH`/`MOVE_IN` mang thông tin người | Bác: body đổi hình theo `type`, validate rối, bỏ `POST /households/{id}/residents` |
| C. Tạo người rồi gọi thêm request ghi biến đổi | Bác: hai request rời, có thể có nhân khẩu không lịch sử |

`/residents/{id}/changes` chỉ nhận `DEATH`, `MOVE_OUT`, `TRANSFER`, `HEAD_CHANGE`.

### Nhân khẩu tạm trú lúc tạo

| Phương án | Kết luận |
|---|---|
| **A. Gửi kèm `temporaryResidence` trong request tạo, server ghi `temp_residence` cùng transaction** | **Chọn.** Đúng ADR 0007 (hiện trạng + giai đoạn cùng transaction) |
| B. Chỉ đặt `TEMPORARY`, tạo `temp_residence` bằng request riêng ở PR 3 | Bác: người tạm trú không có hạn, trước PR 3 không nhập được hạn |
| C. PR 2 chỉ cho `PERMANENT` | Bác: hộ thuê nhà (chủ hộ tạm trú) là trường hợp phổ biến |

### Quan hệ khi đổi chủ hộ

ADR 0006: đổi chủ hộ thì quan hệ các thành viên khác tính lại theo chủ hộ mới; quan hệ không suy
ra được, nên client gửi `relations`. Đã chọn **bắt buộc đủ** (thiếu/thừa người → `422`) thay vì
"chỉ gửi người có đổi" (dễ sót, vd "con" của chủ cũ vẫn ghi là "con" của chủ mới).

### Người đã có trong hệ thống (sau builder check)

Lỗ: cả nhà chuyển căn trong BlueMoon, con ra ở riêng căn khác, hoặc người đã `MOVED_OUT` quay lại
đều không nhập được (CCCD trùng → `409`, `TRANSFER` chỉ vào hộ đã có).

| Phương án | Kết luận |
|---|---|
| **A. `head` của `POST /households` và body `POST /households/{id}/residents` nhận thông tin người mới **hoặc** `residentId` của người đã có** | **Chọn.** Đủ các tình huống thật, dùng lại `TRANSFER`/`MOVE_IN` và luật `newHead` |
| B. Không hỗ trợ ở v1 | Bác: tình huống thường gặp, không có cách lách |

### Sửa ngày nhập nhầm (sau builder check)

Dòng lập hộ lấy ngày từ `moveInDate`, dòng `BIRTH` lấy từ `dateOfBirth`. Sửa hai ngày này mà giữ
nguyên log thì DB lệch, đối chiếu bị xung đột.

| Phương án | Kết luận |
|---|---|
| Giữ log nguyên, lúc đọc thay ngày bằng giá trị hiện tại | Bác: DB lưu một ngày, API trả ngày khác, đối chiếu dễ nhầm |
| **A. Cập nhật luôn `change_date` của đúng dòng đó + 3 cột dấu vết `original_change_date`, `corrected_at`, `corrected_by`** | **Chọn.** Một migration nhỏ, đọc một dòng là biết đã sửa chưa, ngày gốc, ai sửa. Sửa nhiều lần chỉ giữ ngày gốc và lần sửa cuối |
| B. Bảng nhật ký sửa riêng (giá trị cũ/mới mọi lần sửa) | Bác: nặng so với nhu cầu |
| C. Chỉ `corrected_at`, `corrected_by` | Bác: mất ngày gốc khi đối chiếu |

### Trạng thái đăng ký với công an

Đã bàn việc lưu người đã/chưa được công an duyệt cư trú (enum trên `residence_change` hoặc thêm
giá trị cho `residence_type`). Bỏ vì đề bài không yêu cầu; `residence_type` giữ
`PERMANENT | TEMPORARY`.

## Quyết định chung

| Điểm | Quyết định |
|---|---|
| Chuẩn hóa chuỗi | Như PR 1: mọi `String` trong request trim, rỗng → `null` (compact constructor, `RequestNormalizer`) |
| `gender` | `MALE` \| `FEMALE` |
| `idNumber` (nhân khẩu) | Tùy chọn (trẻ em chưa có), nếu có thì `^\d{12}$`. Trùng với nhân khẩu khác (mọi `status`) → `409` (DB `UNIQUE`) |
| `relationToHead` | `HEAD` \| `SPOUSE` \| `CHILD` \| `PARENT` \| `SIBLING` \| `GRANDPARENT` \| `GRANDCHILD` \| `CHILD_IN_LAW` \| `OTHER` |
| `residenceType` | `PERMANENT` \| `TEMPORARY` |
| `status` (nhân khẩu) | `ACTIVE` \| `MOVED_OUT` \| `DECEASED`, chỉ server đổi |
| `changeDate` | Ngày sự kiện xảy ra thật (khác `created_at` là lúc nhập). Xem mục "Thứ tự ngày" |
| `note` | Tùy chọn, tối đa 255 ký tự (vd "Chuyển đến từ 12 Lê Lợi, TP Huế") |
| `recorded_by` | `SecurityUtils.currentUserId()`, không nhận từ request |
| `fromHouseholdId`, `previousHeadId` | Server suy ra (hộ hiện tại của người, chủ hộ hiện tại), client không gửi |
| `apartment.status` | Hộ đầu tiên vào căn → `OCCUPIED`; hộ kết thúc → `VACANT`; cùng transaction |
| Thao tác ghi trên nhân khẩu | Chỉ với nhân khẩu `ACTIVE` thuộc hộ đang ở; ngược lại `422` |
| Role | Ghi: ADMIN, STAFF; đọc: mọi role (như PR 1) |
| Trường không thuộc `type`/trường hợp | `400 VALIDATION_ERROR` (đúng `04-api-conventions.md`), không bỏ qua. Vd `toHouseholdId` với `DEATH`, `newHead` với `HEAD_CHANGE`, `changeDate` với `BIRTH`, `temporaryResidence` với `PERMANENT` *(quyết định của Claude sau builder check)* |
| Id trong body không tồn tại | `apartmentId`, `toHouseholdId` → `404 NOT_FOUND`. Id nhân khẩu trong `newHead`/`relations` không phải nhân khẩu `ACTIVE` của hộ → `422 INVALID_RELATIONS` *(quyết định của Claude)* |

### Thứ tự ngày *(quyết định của Claude sau builder check)*

Mọi ngày sự kiện **không ở tương lai** (kể cả `moveOutDate`: không có chuyển đi hẹn trước). Vi
phạm thứ tự → `422 INVALID_DATE_RANGE`:

- `changeDate` của sự kiện trên một người ≥ `change_date` mới nhất của người đó (dòng có
  `resident_id` là người đó). Với `newHead`/`HEAD_CHANGE`: cũng ≥ `change_date` mới nhất của chủ
  hộ mới.
- `MOVE_IN`: `changeDate ≥ dateOfBirth` và ≥ `moveInDate` của hộ.
- `TRANSFER`: `changeDate ≥ moveInDate` của hộ đích.
- `move-out` cả hộ: `moveOutDate ≥` `change_date` mới nhất trong hộ (dòng có `household_id` là
  hộ) và ≥ `moveInDate`.
- Khi chủ hộ cuối cùng rời hộ, `move_out_date = changeDate`; các điều kiện trên đảm bảo
  `≥ move_in_date` (không để CHECK của DB trả `500`).

## Contract

Path tính từ `/api`. Mỗi request ghi đều trong một transaction.

### Hộ

**`POST /households`**: lập hộ mới kèm chủ hộ (quy tắc 5).

```json
{
  "apartmentId": 1,
  "moveInDate": "2026-12-10",
  "note": "Chuyển đến từ Hà Đông",
  "head": {
    "fullName": "Trần Văn A",
    "dateOfBirth": "1985-03-02",
    "gender": "MALE",
    "idNumber": "001085000001",
    "residenceType": "TEMPORARY",
    "temporaryResidence": { "fromDate": null, "toDate": "2027-06-30", "reason": "Thuê nhà" }
  }
}
```

- `moveInDate` không ở tương lai. Căn phải đang không có hộ đang ở → ngược lại `409`.
- Tạo `household`, `resident` (`relationToHead = HEAD`, `status = ACTIVE`), `residence_change`
  `MOVE_IN` (`relation_to_head = HEAD`, `change_date = moveInDate`, `note`), `temp_residence` nếu
  `TEMPORARY`; căn → `OCCUPIED`.
- `201` `HouseholdDetailResponse`.

**`head` là người đã có**: `"head": { "residentId": 42, "residenceType": null, "temporaryResidence": null, "newHead": null }`.
Gửi `residentId` thì **không** gửi các trường thông tin người (`fullName`, `dateOfBirth`, `gender`,
`idNumber`) → ngược lại `400`; không gửi `residentId` thì các trường đó bắt buộc.

- Người `ACTIVE` ở hộ khác: ghi `TRANSFER` sang hộ mới (`relation_to_head = HEAD`,
  `from_household_id` = hộ cũ, `change_date = moveInDate`). `residenceType` giữ nguyên (gửi
  `residenceType`/`temporaryResidence` → `400`). Nếu người đó là chủ hộ cũ và hộ cũ còn người →
  `newHead` (luật như `POST /residents/{id}/changes`) bắt buộc; là người cuối → hộ cũ kết thúc
  (`move_out_date = moveInDate`), căn cũ → `VACANT`. Không phải chủ hộ cũ mà gửi `newHead` → `400`.
- Người `MOVED_OUT`: kích hoạt lại (`status = ACTIVE`, `household_id`, `relation_to_head = HEAD`,
  `residence_type` từ request, bắt buộc; `temporaryResidence` theo luật chung), ghi `MOVE_IN`
  (`relation_to_head = HEAD`). `newHead` → `400`.
- Người `DECEASED` → `422 BUSINESS_RULE_VIOLATION`.
- `moveInDate` ≥ `change_date` mới nhất của người đó.

**`PUT /households/{id}`**: `{ "moveInDate": "2026-12-09" }`. Chỉ sửa ngày chuyển đến nhập nhầm,
chỉ hộ đang ở. Không sửa căn, không sửa `moveOutDate` (hộ kết thúc theo quy tắc 7). Cập nhật luôn
`change_date` của **dòng lập hộ** (mục "Sửa ngày nhập nhầm"). `moveInDate` mới không ở tương lai,
không sau `change_date` của các dòng khác trong hộ, không trước `change_date` liền trước của chủ hộ
đầu tiên (khi người đó được kích hoạt lại), không sau `from_date` của
`temp_residence` tạo lúc lập hộ (nếu có) → `422 INVALID_DATE_RANGE`. `200` `HouseholdDetailResponse`.

**`POST /households/{id}/move-out`**: `{ "moveOutDate": "2026-12-13", "note": "..." }`. Cả hộ
chuyển đi: ghi `MOVE_OUT` cho từng nhân khẩu `ACTIVE`, đặt `status = MOVED_OUT`, đặt
`move_out_date`, căn → `VACANT`. Hộ đã kết thúc → `422`. `200` `HouseholdDetailResponse`.

**`GET /households`**: `PageResponse<HouseholdResponse>`. Query: `keyword` (chuỗi con của mã căn
hoặc tên chủ hộ, không phân biệt hoa thường, wildcard hiểu nghĩa đen như PR 1), `apartmentId`,
`active` (`true` = đang ở, `false` = đã kết thúc, bỏ trống = tất cả), `page`, `size`, `sort`
(`apartmentCode`, `moveInDate`; mặc định `apartmentCode,asc`; luôn nối `id,asc`; trường khác →
`400`).

**`GET /households/{id}`**: `HouseholdDetailResponse`.

```json
{
  "id": 10,
  "apartmentId": 1,
  "apartmentCode": "1203",
  "moveInDate": "2026-12-10",
  "moveOutDate": null,
  "head": { "id": 42, "fullName": "Trần Văn A" },
  "activeMemberCount": 3
}
```

`HouseholdResponse` như trên. `HouseholdDetailResponse` thêm `"members": [ResidentResponse]` gồm
nhân khẩu `ACTIVE` của hộ (chủ hộ trước, rồi `dateOfBirth` tăng dần, rồi `id`). Hộ đã kết thúc:
`head = null`, `members = []`, `activeMemberCount = 0`.

### Nhân khẩu

**`POST /households/{id}/residents`**: thêm người vào hộ đang ở.

```json
{
  "fullName": "Nguyễn Văn B",
  "dateOfBirth": "2026-12-01",
  "gender": "MALE",
  "idNumber": null,
  "relationToHead": "CHILD",
  "residenceType": "PERMANENT",
  "changeType": "BIRTH",
  "changeDate": null,
  "note": null,
  "temporaryResidence": null
}
```

- `changeType`: `BIRTH` \| `MOVE_IN`, bắt buộc.
- `changeDate`: `MOVE_IN` bắt buộc (ngày chuyển đến); `BIRTH` không gửi (gửi → `400`), server
  lấy `dateOfBirth`.
- `relationToHead` khác `HEAD` (chủ hộ mới đi qua `HEAD_CHANGE`) → `422`.
- `CCCD` trùng → `409` (người đã có: gửi `residentId` hoặc dùng `TRANSFER`).
- Tạo `resident`, `residence_change` (`type = changeType`, `relation_to_head`), `temp_residence`
  nếu `TEMPORARY`. `201` `ResidentResponse`.

**Người đã có quay lại** (`MOVED_OUT`): body `{ residentId, relationToHead, residenceType,
changeType: "MOVE_IN", changeDate, note, temporaryResidence }`, không gửi trường thông tin người
(→ `400`). Kích hoạt lại dòng cũ, ghi `MOVE_IN`. `changeDate` ≥ `change_date` mới nhất của người
đó. `residentId` của người `ACTIVE` → `422 BUSINESS_RULE_VIOLATION` (dùng `TRANSFER`); người
`DECEASED` → `422`; `BIRTH` kèm `residentId` → `400`. Sửa thông tin cá nhân (CCCD mới...) làm
sau bằng `PUT /residents/{id}`.

**`temporaryResidence`** (dùng ở `head` của `POST /households` và ở đây):

- `residenceType = TEMPORARY` → bắt buộc; `PERMANENT` mà có → `400`.
- `{ fromDate?, toDate, reason? }`. `fromDate` null → lấy `changeDate` (`moveInDate` khi lập hộ,
  `dateOfBirth` khi `BIRTH`). Client gửi khi người ở vài ngày rồi mới đăng ký tạm trú.
- `changeDate ≤ fromDate ≤ toDate` → ngược lại `422 INVALID_DATE_RANGE`. `reason` tối đa 255.
- Không gửi `residentId`: server gán id nhân khẩu vừa tạo.

**`PUT /residents/{id}`**: `{fullName, dateOfBirth, gender, idNumber, relationToHead}` (gửi đủ).
Chỉ nhân khẩu `ACTIVE`. Không đổi sang/từ `HEAD` (→ `422`, dùng `HEAD_CHANGE`). Không sửa
`residenceType`, hộ, `status`. Đổi `dateOfBirth` của người vào hộ bằng `BIRTH` thì cập nhật luôn
`change_date` của dòng `BIRTH`. `dateOfBirth` mới không ở tương lai, ≤ `change_date` mọi dòng
khác của người đó, và (người có dòng `BIRTH`) ≥ `moveInDate` của hộ nơi sinh → `422
INVALID_DATE_RANGE`. `200` `ResidentResponse`.

### Sửa ngày nhập nhầm

- Migration `V20261214_1__add_residence_change_correction.sql`: thêm vào `residence_change`
  `original_change_date DATE NULL`, `corrected_at DATETIME NULL`, `corrected_by BIGINT NULL` (FK →
  `user_account.id`). `NULL` = chưa sửa.
- Chỉ hai loại dòng được sửa `change_date`: **dòng lập hộ** (dòng có `id` nhỏ nhất trong các dòng
  `household_id` = hộ; luôn là `MOVE_IN`/`TRANSFER` với `HEAD` do `POST /households` ghi) theo
  `PUT /households/{id}`, và **dòng `BIRTH`** của người theo `PUT /residents/{id}`.
- Khi sửa: nếu `original_change_date IS NULL` thì gán = `change_date` cũ; gán `change_date` mới,
  `corrected_at` = lúc này, `corrected_by` = người đang đăng nhập. Ngày không đổi → không ghi gì.
- `temp_residence.from_date` không đi theo (là ngày đăng ký tạm trú, sửa ở PR 3).
- Dòng lập hộ là `TRANSFER` (chủ hộ đầu tiên chuyển từ hộ khác trong BlueMoon): `PUT /households/{id}`
  đổi `moveInDate` → `422 BUSINESS_RULE_VIOLATION`, vì ngày đó còn là ngày rời (có thể là ngày kết thúc)
  của hộ cũ *(quyết định của Claude: trường hợp hiếm, tránh sửa dây chuyền sang hộ khác)*.
- Quy tắc 8 thêm ngoại lệ duy nhất này; các dòng khác không sửa được.

**`GET /residents`**: `PageResponse<ResidentResponse>`. Query: `keyword` (chuỗi con của họ tên hoặc
CCCD), `householdId`, `apartmentId`, `status`, `residenceType`, `page`, `size`, `sort`
(`fullName`, `dateOfBirth`; mặc định `fullName,asc`; luôn nối `id,asc`).

**`GET /residents/{id}`**: `ResidentResponse`.

```json
{
  "id": 42,
  "householdId": 10,
  "apartmentCode": "1203",
  "fullName": "Trần Văn A",
  "dateOfBirth": "1985-03-02",
  "gender": "MALE",
  "idNumber": "001085000001",
  "relationToHead": "HEAD",
  "residenceType": "TEMPORARY",
  "status": "ACTIVE"
}
```

### Biến đổi nhân khẩu

**`GET /residents/{id}/changes`**: mảng (không phân trang), `changeDate` giảm dần rồi `id` giảm
dần. Chỉ gồm dòng có `resident_id = {id}` (không gồm dòng mà người này là `previous_head_id`).

```json
{
  "id": 7,
  "type": "TRANSFER",
  "residentId": 42,
  "householdId": 11,
  "fromHouseholdId": 10,
  "previousHeadId": null,
  "relationToHead": "CHILD_IN_LAW",
  "changeDate": "2026-12-12",
  "note": null,
  "recordedBy": { "id": 2, "fullName": "Nguyễn Thị Thu" },
  "createdAt": "2026-12-14T09:30:00",
  "originalChangeDate": null,
  "correctedAt": null,
  "correctedBy": null
}
```

`recordedBy`/`correctedBy` (`{id, fullName}`, `null` nếu chưa sửa) lấy tên qua
`AccountQueryService.getAccountSummaries(ids)` một lần cho cả mảng.

**`POST /residents/{id}/changes`**: `{id}` là nhân khẩu của sự kiện (`HEAD_CHANGE`: chủ hộ **mới**).

| `type` | Body |
|---|---|
| `DEATH`, `MOVE_OUT` | `{type, changeDate, note, newHead?}` |
| `TRANSFER` | `{type, changeDate, note, toHouseholdId, relationToHead, newHead?}` |
| `HEAD_CHANGE` | `{type, changeDate, note, relations}` |

`BIRTH`/`MOVE_IN` → `400` (dùng `POST /households/{id}/residents`).

- `TRANSFER`: `toHouseholdId` là hộ đang ở khác hộ hiện tại; `relationToHead` khác `HEAD`.
  Cập nhật `household_id`, `relation_to_head`; `residenceType` giữ nguyên.
- `newHead: { residentId, relations: [{residentId, relationToHead}] }`: **bắt buộc** khi người rời
  hộ là chủ hộ và hộ còn nhân khẩu `ACTIVE` khác (thiếu → `422 NEW_HEAD_REQUIRED`); gửi khi người
  rời không phải chủ hộ hoặc là người cuối → `400`.
- `relations` **bắt buộc đủ**: đúng tập nhân khẩu `ACTIVE` còn lại của hộ sau sự kiện, trừ chủ hộ
  mới. Với `HEAD_CHANGE` (chủ cũ ở lại) tập này **gồm cả chủ hộ cũ**. Thiếu, thừa, trùng, có
  `HEAD` → `422 INVALID_RELATIONS`.
- Chủ hộ là người cuối cùng rời hộ (không `newHead`): hộ kết thúc (`move_out_date = changeDate`),
  căn → `VACANT`.
- Người không phải chủ hộ không bao giờ là người cuối cùng của hộ (chủ hộ luôn còn), nên chỉ chủ hộ mới làm hộ kết thúc.

Thứ tự ghi khi chủ hộ rời hộ có người kế nhiệm (vì `UNIQUE` chủ hộ kiểm theo từng câu lệnh): đổi
chủ cũ (`status`/`household_id`) → `flush` → nâng chủ mới thành `HEAD` → cập nhật `relations` →
ghi 2 dòng log (sự kiện chính rồi `HEAD_CHANGE` với `previous_head_id` = chủ cũ). `HEAD_CHANGE`
thường: chủ cũ nhận quan hệ mới → `flush` → chủ mới thành `HEAD`.

Ví dụ: hộ H1 có A (chủ hộ), W (vợ), C (con); A mất.

```json
POST /residents/{A}/changes
{ "type": "DEATH", "changeDate": "2026-12-10", "note": null,
  "newHead": { "residentId": W, "relations": [ { "residentId": C, "relationToHead": "CHILD" } ] } }
```

Kết quả: A `DECEASED`, W `HEAD`, C `CHILD`; log `DEATH`(A) và `HEAD_CHANGE`(W, previous A).

Response `POST /residents/{id}/changes`: `201`, mảng `[ResidenceChangeResponse]` các dòng vừa ghi
(1 hoặc 2 dòng).

### Mã lỗi

| HTTP | `code` | Khi nào |
|---|---|---|
| 409 | `CONFLICT` | Căn đã có hộ đang ở; CCCD trùng; xung đột `UNIQUE` lúc ghi |
| 422 | `HOUSEHOLD_ENDED` | Thao tác ghi trên hộ đã kết thúc |
| 422 | `RESIDENT_INACTIVE` | Thao tác ghi trên nhân khẩu không còn `ACTIVE` |
| 422 | `NEW_HEAD_REQUIRED` | Chủ hộ rời hộ còn người mà không có `newHead` |
| 422 | `INVALID_RELATIONS` | `relations` thiếu/thừa/trùng/có `HEAD`; đổi sang/từ `HEAD` qua `PUT` hoặc thêm người |
| 422 | `INVALID_DATE_RANGE` | Thứ tự ngày sai (mục "Thứ tự ngày", `temporaryResidence`) |
| 422 | `BUSINESS_RULE_VIOLATION` | Trường hợp còn lại: `TRANSFER` vào chính hộ hiện tại, `HEAD_CHANGE` nhắm vào chủ hộ hiện tại |

`TRANSFER` vào hộ đã kết thúc → `HOUSEHOLD_ENDED`. Sáu mã trên là chốt *(quyết định của Claude)*.

## Docs cần cập nhật (cùng PR 2)

- `modules/residence.md`: contract mục "Hộ, nhân khẩu, biến đổi nhân khẩu" (quyết định, DTO,
  endpoint, mã lỗi, validation), 11 dòng 🟡 → 🟢 khi code xong, sửa TODO "tạm trú/tạm vắng ở PR 2"
  thành PR 3, ghi `gender`, CCCD trẻ em ở "Việc cần chốt" là đã chốt. Bảng chuyển `type` →
  cập nhật: `BIRTH`/`MOVE_IN` đi qua endpoint tạo người.
- `02-architecture.md`: cây package residence (entity/service/controller mới).
- `03-erd.md`: thêm 3 cột dấu vết của `residence_change`, bảng tổng hợp thay đổi.
- `02-architecture.md`/`06-database.md`: danh sách migration có `V20261214_1`.

## Để lại cho builder

- Tên class, chia service (vd `HouseholdService`, `ResidentService`, `ResidenceChangeService`).
- Khóa ghi (lock) khi hai request cùng sửa một hộ: dựa vào `UNIQUE` + transaction như PR 1; trả
  `409` khi vi phạm lúc `flush`.
- Seed dev cho hộ/nhân khẩu trong `R__10_residence_seed.sql` hoặc file mới.

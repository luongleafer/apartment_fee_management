# ADR 0007: Trạng thái cư trú lưu hiện trạng, lịch sử lưu bằng log và giai đoạn

- Trạng thái: Đã chốt
- Ngày: 2026-12-11
- Người quyết định: Sơn

## Bối cảnh

Đề yêu cầu cung cấp cho cơ quan chức năng "nhân khẩu trong hộ, các hoạt động biến đổi nhân
khẩu, tạm vắng, tạm trú". ERD nháp có ba chỗ chưa ổn:

1. `resident.status` (`PERMANENT | TEMPORARY_RESIDENT | TEMPORARILY_ABSENT | MOVED_OUT |
   DECEASED`) gộp hai chiều: **loại cư trú** và **vòng đời**. Người đã `MOVED_OUT` thì mất
   thông tin trước đó họ thường trú hay tạm trú. `TEMPORARILY_ABSENT` có thời hạn nhưng lưu
   cứng thì hết hạn rồi vẫn nằm đó.
2. `household.status` (`ACTIVE | MOVED_OUT`) lặp lại thông tin của `move_out_date`.
3. `residence_change` chỉ có `MOVE_IN | MOVE_OUT | BIRTH | DEATH`, không ghi được chuyển hộ
   trong chung cư hay đổi chủ hộ. Sau [ADR 0006](0006-head-of-household-as-resident-relation.md),
   `resident.household_id` và `relation_to_head` bị ghi đè khi đổi, nên lịch sử phải nằm ở log.

## Quyết định

### Hai cách lưu lịch sử, mỗi cách cho một loại dữ liệu

| Dữ liệu | Hiện trạng | Lịch sử |
|---|---|---|
| Nhân khẩu thuộc hộ nào, quan hệ gì, còn ở không | cột trên `resident` | **log sự kiện** `residence_change` |
| Tạm trú | `resident.residence_type = TEMPORARY` | **giai đoạn** `temp_residence (from_date, to_date)` |
| Tạm vắng | **tính lúc query** từ `temp_absence` | **giai đoạn** `temp_absence (from_date, to_date)` |
| Hộ còn ở căn hay không | `household.move_out_date IS NULL` | chính `move_in_date` / `move_out_date` |
| Chủ sở hữu ([ADR 0008](0008-apartment-ownership.md)) | dòng có `to_date IS NULL` | **giai đoạn** `apartment_owner (from_date, to_date)` |

Hiện trạng và lịch sử luôn được ghi **cùng một transaction**. Cột hiện trạng là chỗ cố ý lưu
trùng để lọc nhanh, không phải dò log mỗi lần.

### `resident`

- Tách `status` cũ thành hai cột:
  - `residence_type`: `PERMANENT | TEMPORARY`, người này đăng ký ở hộ hiện tại theo dạng nào;
  - `status`: `ACTIVE | MOVED_OUT | DECEASED`, vòng đời trong BlueMoon.
- **Bỏ `TEMPORARILY_ABSENT`**: đang tạm vắng khi có dòng `temp_absence` với
  `from_date ≤ hôm nay ≤ to_date`. Người tạm vắng vẫn `ACTIVE`, vẫn thuộc hộ và vẫn có thể là
  chủ hộ.
- **Không thêm `from_date`/`to_date`** cho từng nhân khẩu: ngày vào và ra đã nằm trong log
  (`MOVE_IN`/`BIRTH`/`TRANSFER` là vào, `MOVE_OUT`/`DEATH`/`TRANSFER` là ra).

### `household`

- **Bỏ `status`.** Hộ đang ở là hộ có `move_out_date IS NULL`.
- "Mỗi căn tối đa một hộ đang ở" chặn bằng cột generated
  `active_apartment_id = IF(move_out_date IS NULL, apartment_id, NULL)` + `UNIQUE`.
- Hộ kết thúc **khi và chỉ khi** không còn nhân khẩu `ACTIVE`. Người cuối cùng rời hộ thì
  service đặt luôn `move_out_date`.

### `residence_change`

- `type`: `BIRTH | DEATH | MOVE_IN | MOVE_OUT | TRANSFER | HEAD_CHANGE`.
  - `TRANSFER`: chuyển sang hộ khác **trong** BlueMoon. Không phải `MOVE_OUT`, vì người đó
    vẫn ở chung cư.
  - `HEAD_CHANGE`: đổi chủ hộ. Chỉ ghi khi chủ hộ thật sự đổi. Chủ hộ đầu tiên lấy từ dòng
    `MOVE_IN` có `relation_to_head = HEAD`.
- Cột thêm:
  - `household_id`: hộ nơi sự kiện xảy ra (`TRANSFER` là hộ đích);
  - `from_household_id`: hộ cũ, chỉ cho `TRANSFER`;
  - `previous_head_id`: chủ hộ cũ, chỉ cho `HEAD_CHANGE`;
  - `relation_to_head`: quan hệ với chủ hộ **sau** sự kiện, cho `BIRTH`, `MOVE_IN`, `TRANSFER`;
  - `created_at`: lúc nhập vào hệ thống, khác `change_date` là ngày xảy ra thật.
- Tạm trú và tạm vắng **không** ghi vào log này, vì đã có bảng giai đoạn riêng.

## Phương án đã cân nhắc

| Phương án | Kết luận | Lý do |
|---|---|---|
| Giữ `resident.status` gộp như cũ | Bác bỏ | Mất loại cư trú khi người rời đi; `TEMPORARILY_ABSENT` lưu cứng sẽ lỗi thời khi hết hạn |
| Lưu `TEMPORARILY_ABSENT` và cập nhật bằng job hằng ngày | Bác bỏ | Thêm job chỉ để giữ một cột khớp với dữ liệu đã có; cột generated không dùng được `CURDATE()` |
| Thêm `from_date`/`to_date` cho từng nhân khẩu | Bác bỏ | Trùng với log. Nếu cần nhiều giai đoạn theo từng hộ thì đó là bảng `household_member`, đã bác bỏ ở ADR 0006 |
| Giữ `household.status` cạnh `move_out_date` | Bác bỏ | Hai cột nói cùng một điều, dễ lệch nhau |
| Bảng hiện trạng + log sự kiện (`residence_change` mở rộng) | **Chọn** | Đủ cho v1; tra "ngày X thì sao" bằng cách dò log, việc này ít khi cần |
| Log `RELATION_CHANGE` khi đổi chủ hộ làm quan hệ người khác thay đổi | Để sau v1 | Thêm khi cơ quan chức năng cần lịch sử quan hệ |
| Log `RESIDENCE_TYPE_CHANGE` khi chuyển từ tạm trú sang thường trú | Để sau v1 | `to_date` của `temp_residence` đã cho biết mốc chuyển |
| Hỗ trợ **tách hộ** | Ngoài v1 | Làm được bằng cách tạo hộ mới rồi `TRANSFER` từng người; ghi ở "Việc cần chốt" |

## Hệ quả

- `03-erd.md` và `modules/residence.md` cập nhật theo các cột và enum trên.
- Ràng buộc chủ hộ duy nhất (ADR 0006) dùng `status = 'ACTIVE'`.
- Hết hạn tạm trú không tự đổi gì: API trả cờ tính lúc query (vd `temporaryResidenceExpired`) để
  Ban quản trị gia hạn (thêm dòng `temp_residence` mới) hoặc ghi `MOVE_OUT`.
- Chuyển từ tạm trú sang thường trú: đóng `to_date` của dòng `temp_residence` đang hiệu lực và
  đặt `residence_type = PERMANENT`.
- Cả hộ chuyển đi (`POST /households/{id}/move-out`): ghi `MOVE_OUT` cho từng người còn ở rồi
  đặt `move_out_date`, trong một transaction.

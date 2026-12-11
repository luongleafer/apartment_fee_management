# ADR 0006: Chủ hộ là một quan hệ của nhân khẩu, mỗi người thuộc đúng một hộ

- Trạng thái: Đã chốt
- Ngày: 2026-12-11
- Người quyết định: Sơn

## Bối cảnh

ERD nháp mô hình chủ hộ bằng hai quan hệ **tách rời**:

- `resident.household_id`: người này là nhân khẩu của hộ nào;
- `household.head_resident_id`: chủ hộ là bản ghi `resident` nào.

Không có gì bắt `resident.household_id` của chủ hộ phải bằng chính `household.id`, nên chủ hộ
của hộ A có thể là nhân khẩu của hộ B. Quy tắc "chủ hộ phải là nhân khẩu của hộ" chỉ nằm ở
chữ, schema không chặn.

Ràng buộc nghiệp vụ (Luật Cư trú 2020, Sơn đối chiếu):

- Mỗi công dân chỉ có **một** nơi thường trú tại một thời điểm, nên chỉ làm chủ hộ ở hộ mình
  thường trú.
- Chủ hộ vẫn có thể chuyển sang làm thành viên của hộ khác, kèm thủ tục chuyển thường trú và
  xử lý vai trò chủ hộ ở hộ cũ.
- Tạm trú chỉ đăng ký khi đến sống ngoài phạm vi xã/phường/thị trấn nơi đã thường trú (từ 30
  ngày trở lên). Vì vậy **không thể vừa thường trú vừa tạm trú trong cùng tòa BlueMoon**.
  Những nơi cư trú ngoài BlueMoon nằm ngoài phạm vi hệ thống.

Hệ quả: trong BlueMoon, chủ hộ là quan hệ **1-1**. Một hộ có đúng một chủ hộ, và một người
làm chủ hộ của tối đa một hộ.

## Quyết định

1. **Bỏ `household.head_resident_id`.** Chủ hộ được đánh dấu bằng
   `resident.relation_to_head = 'HEAD'`.
2. `relation_to_head` là enum `NOT NULL` cho **mọi** nhân khẩu (giống cột "Quan hệ với chủ hộ"
   trong sổ hộ khẩu): `HEAD | SPOUSE | CHILD | PARENT | SIBLING | GRANDPARENT | GRANDCHILD |
   CHILD_IN_LAW | OTHER`.
3. **Mỗi người là đúng một dòng `resident` và thuộc đúng một hộ** trong BlueMoon. Chuyển hộ
   trong chung cư thì đổi `household_id` và ghi log (`TRANSFER`,
   [ADR 0007](0007-residence-state-and-history.md)), không tạo bản ghi người mới.
4. "Mỗi hộ **tối đa** một chủ hộ" chặn ở DB bằng cột generated + `UNIQUE`:

   ```sql
   head_of_household_id BIGINT GENERATED ALWAYS AS (
       IF(relation_to_head = 'HEAD' AND status = 'ACTIVE', household_id, NULL)
   ) STORED,
   CONSTRAINT uk_resident_one_head UNIQUE (head_of_household_id)
   ```

   Cột chỉ có giá trị với chủ hộ đang còn hiệu lực, các dòng khác là `NULL`. `UNIQUE` cho phép
   nhiều `NULL`, nên chỉ chặn hai chủ hộ của cùng một hộ. "**Ít nhất** một chủ hộ" (hộ đang ở
   không được thiếu chủ hộ) do service chặn.
5. Đổi chủ hộ: MySQL kiểm tra `UNIQUE` sau **từng câu lệnh**, nên phải hạ chủ hộ cũ trước rồi
   mới nâng chủ hộ mới, trong cùng một transaction.

## Phương án đã cân nhắc

| Phương án | Ưu | Nhược | Kết luận |
|---|---|---|---|
| Giữ `household.head_resident_id` + FK + `UNIQUE` | Đọc chủ hộ chỉ cần bảng `household` | `UNIQUE` không bảo đảm chủ hộ thuộc chính hộ đó. Hộ đã chuyển đi vẫn trỏ tới người cũ nên chặn người đó làm chủ hộ mới, trừ khi xoá giá trị (mất lịch sử). FK vòng nên cột phải nullable | Bác bỏ |
| `head_resident_id` + FK ghép `(head_resident_id, id)` → `resident (id, household_id)` | DB chặn được chủ hộ khác hộ | Vẫn FK vòng (MySQL không có deferred constraint), cột nullable nên DB không chặn được hộ thiếu chủ hộ, phức tạp | Bác bỏ |
| **`relation_to_head = 'HEAD'` + cột generated `UNIQUE`** | Chủ hộ là nhân khẩu của hộ **một cách tự nhiên** (chỉ còn một quan hệ `household_id`), hết FK vòng, giống sổ hộ khẩu | Tìm chủ hộ phải join `resident`; đổi chủ hộ sửa 2 dòng | **Chọn** |
| Tạo bản ghi `resident` mới mỗi lần chuyển hộ | Đơn giản | Một người có nhiều dòng, trái với "một người một nơi thường trú"; phải nối lại qua CCCD | Bác bỏ |
| Bảng `household_member (resident_id, household_id, relation, from_date, to_date)` | Một người thuộc nhiều hộ theo thời gian, hỗ trợ được cả thường trú và tạm trú cùng tòa | Trường hợp cùng tòa là bất khả thi theo luật; mọi truy vấn hộ ↔ người phải đi qua bảng trung gian, billing phức tạp hơn | Bác bỏ |

## Hệ quả

- `03-erd.md` và `modules/residence.md`: bỏ `head_resident_id` và quan hệ "chủ hộ" giữa
  `household` và `resident`, thêm cột generated `head_of_household_id`.
- Tạo hộ mới (`POST /households`) phải nhận luôn thông tin chủ hộ và tạo cả hai trong một
  transaction; không có hộ rỗng.
- Chủ hộ rời hộ (`TRANSFER`, `MOVE_OUT`, `DEATH`) khi hộ còn người thì request phải kèm
  `newHeadId`. Nếu chủ hộ là người cuối cùng thì hộ kết thúc.
- Khi đổi chủ hộ, quan hệ của các thành viên khác được tính lại theo chủ hộ mới. v1 chỉ cập
  nhật `resident`, không log từng thay đổi quan hệ
  ([ADR 0007](0007-residence-state-and-history.md)).
- Chủ hộ **khác** chủ sở hữu căn hộ: xem [ADR 0008](0008-apartment-ownership.md).

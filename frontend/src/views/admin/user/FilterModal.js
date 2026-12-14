import FilterModal from 'components/modals/FilterModal';

const fields = [
  {
    name: 'keyword',
    label: 'Từ khóa',
    column: 0,
    placeholder: 'Tìm kiếm tên đăng nhập hoặc họ và tên',
  },
  {
    name: 'role',
    label: 'Vai trò',
    column: 1,
    placeholder: 'Chọn vai trò',
    options: [
      { value: 'None', label: 'Không chọn' },
      { value: 'ADMIN', label: 'Quản trị viên' },
      { value: 'ACCOUNTANT', label: 'Kế toán' },
      { value: 'STAFF', label: 'Nhân viên' },
    ],
  },
  {
    name: 'status',
    label: 'Trạng thái',
    column: 1,
    placeholder: 'Chọn trạng thái',
    options: [
      { value: 'None', label: 'Không chọn' },
      { value: 'ACTIVE', label: 'Đang hoạt động' },
      { value: 'LOCKED', label: 'Đã khóa' },
    ],
  },
];

export default function UserFilterModal(props) {
  return <FilterModal {...props} title="Lọc tài khoản" fields={fields} />;
}

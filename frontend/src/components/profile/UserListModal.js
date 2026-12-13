import PaginatedTableModal from 'components/modals/PaginatedTableModal';

const columns = [
  { key: 'id', label: 'ID' },
  { key: 'fullName', label: 'Họ tên' },
  { key: 'email', label: 'Email' },
  { key: 'phone', label: 'Số điện thoại' },
  { key: 'age', label: 'Tuổi', render: (user) => user.age || 'Không có' },
  { key: 'gender', label: 'Giới tính', render: (user) => user.gender || 'Không có' },
  {
    key: 'apartmentNumbers',
    label: 'Căn hộ',
    render: (user) => (user.apartmentNumbers || []).join(', '),
  },
];

const UserListModal = ({ isOpen, onClose, users = [], title = 'Danh sách cư dân' }) => {
  return (
    <PaginatedTableModal
      isOpen={isOpen}
      onClose={onClose}
      title={title}
      columns={columns}
      rows={users}
    />
  );
};

export default UserListModal;

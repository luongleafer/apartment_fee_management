import PaginatedTableModal from 'components/modals/PaginatedTableModal';

const columns = [
  { key: 'id', label: 'ID' },
  { key: 'fullName', label: 'Full Name' },
  { key: 'email', label: 'Email' },
  { key: 'phone', label: 'Phone' },
  { key: 'age', label: 'Age', render: (user) => user.age || 'N/A' },
  { key: 'gender', label: 'Gender', render: (user) => user.gender || 'N/A' },
  {
    key: 'apartmentNumbers',
    label: 'Apartment',
    render: (user) => (user.apartmentNumbers || []).join(', '),
  },
];

const UserListModal = ({ isOpen, onClose, users = [], title = 'Resident List' }) => {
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

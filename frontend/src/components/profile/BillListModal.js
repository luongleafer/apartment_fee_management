import PaginatedTableModal from 'components/modals/PaginatedTableModal';
import { formatEnumLabel } from 'utils/formatters';

const columns = [
  { key: 'billType', label: 'Loại hóa đơn', sortable: true },
  { key: 'amount', label: 'Số tiền', sortable: true },
  {
    key: 'dueDate',
    label: 'Hạn nộp',
    sortable: true,
    sortValue: (bill) => new Date(bill.dueDate),
  },
  { key: 'description', label: 'Mô tả', sortable: true },
  {
    key: 'status',
    label: 'Trạng thái',
    sortable: true,
    render: (bill) => formatEnumLabel(bill.status) || 'Không có',
  },
];

const BillListModal = ({ isOpen, onClose, users = [] }) => {
  return (
    <PaginatedTableModal
      isOpen={isOpen}
      onClose={onClose}
      title="Danh sách hóa đơn của bạn"
      columns={columns}
      rows={users}
    />
  );
};

export default BillListModal;

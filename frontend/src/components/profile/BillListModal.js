import PaginatedTableModal from 'components/modals/PaginatedTableModal';

const columns = [
  { key: 'billType', label: 'Bill Type', sortable: true },
  { key: 'amount', label: 'Amount', sortable: true },
  {
    key: 'dueDate',
    label: 'Due Date',
    sortable: true,
    sortValue: (bill) => new Date(bill.dueDate),
  },
  { key: 'description', label: 'Description', sortable: true },
  {
    key: 'status',
    label: 'Status',
    sortable: true,
    render: (bill) => bill.status || 'N/A',
  },
];

const BillListModal = ({ isOpen, onClose, users = [] }) => {
  return (
    <PaginatedTableModal
      isOpen={isOpen}
      onClose={onClose}
      title="Your Bill List"
      columns={columns}
      rows={users}
    />
  );
};

export default BillListModal;

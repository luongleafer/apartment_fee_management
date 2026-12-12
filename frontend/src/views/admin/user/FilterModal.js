import FilterModal from 'components/modals/FilterModal';

const fields = [
  {
    name: 'keyword',
    label: 'Keyword',
    column: 0,
    placeholder: 'Search username or full name',
  },
  {
    name: 'role',
    label: 'Role',
    column: 1,
    placeholder: 'Select role',
    options: [
      { value: 'None', label: 'None' },
      { value: 'ADMIN', label: 'ADMIN' },
      { value: 'ACCOUNTANT', label: 'ACCOUNTANT' },
      { value: 'STAFF', label: 'STAFF' },
    ],
  },
  {
    name: 'status',
    label: 'Status',
    column: 1,
    placeholder: 'Select status',
    options: [
      { value: 'None', label: 'None' },
      { value: 'ACTIVE', label: 'ACTIVE' },
      { value: 'LOCKED', label: 'LOCKED' },
    ],
  },
];

export default function UserFilterModal(props) {
  return <FilterModal {...props} title="Filter Accounts" fields={fields} />;
}

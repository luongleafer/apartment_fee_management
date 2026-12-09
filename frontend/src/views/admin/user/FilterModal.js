import FilterModal from 'components/modals/FilterModal';

const fields = [
  {
    name: 'fullname',
    label: 'Full Name',
    column: 0,
    placeholder: 'Enter full name',
  },
  {
    name: 'username',
    label: 'Username',
    column: 0,
    placeholder: 'Enter username',
  },
  {
    name: 'apartment',
    label: 'Apartment',
    column: 0,
    placeholder: 'Enter apartments (e.g., A101,A102)',
  },
  {
    name: 'floors',
    label: 'Floors',
    column: 1,
    placeholder: 'Enter floors (e.g., 1,2,3)',
  },
  {
    name: 'status',
    label: 'Status',
    column: 1,
    placeholder: 'Select status',
    options: [
      { value: 'None', label: 'None' },
      { value: 'ACTIVATED', label: 'ACTIVATED' },
      { value: 'UNACTIVATED', label: 'UNACTIVATED' },
    ],
  },
  {
    name: 'role',
    label: 'Role',
    column: 1,
    placeholder: 'Select role',
    options: [
      { value: 'None', label: 'None' },
      { value: 'ADMIN', label: 'ADMIN' },
      { value: 'USER', label: 'USER' },
    ],
  },
];

export default function UserFilterModal(props) {
  return (
    <FilterModal
      {...props}
      title="Filter Users"
      endpoint="/residents/admin/filter"
      fields={fields}
      filterLogicColumn={0}
      pipeFields={['apartment', 'floors']}
      valueMap={{
        status: (value) => (value === 'ACTIVATED' ? 'true' : 'false'),
      }}
      noResultsTitle="No available users"
      noResultsDescription="No users match the provided filters."
      logLabel="Error fetching users:"
    />
  );
}

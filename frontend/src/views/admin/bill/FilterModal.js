import FilterModal from 'components/modals/FilterModal';

const fields = [
  {
    name: 'apartmentNumber',
    label: 'Apartment Number',
    column: 0,
    placeholder: 'Enter apartment number',
  },
  {
    name: 'description',
    label: 'Description',
    column: 0,
    placeholder: 'Enter description',
  },
  {
    name: 'minAmount',
    label: 'Min Amount',
    column: 0,
    type: 'number',
    placeholder: 'Enter min amount',
  },
  {
    name: 'maxAmount',
    label: 'Max Amount',
    column: 0,
    type: 'number',
    placeholder: 'Enter max amount',
  },
  {
    name: 'billType',
    label: 'Bill Type',
    column: 0,
    placeholder: 'Select bill type',
    options: [
      'FIXED_COST',
      'SERVICE_COST',
      'CONTRIBUTION',
      'ELECTRICITY',
      'WATER',
      'OTHER',
    ],
  },
  {
    name: 'fromDueDate',
    label: 'From Due Date',
    column: 1,
    type: 'date',
    placeholder: 'Select from due date',
  },
  {
    name: 'toDueDate',
    label: 'To Due Date',
    column: 1,
    type: 'date',
    placeholder: 'Select to due date',
  },
  {
    name: 'status',
    label: 'Status',
    column: 1,
    placeholder: 'Enter status',
  },
  {
    name: 'floors',
    label: 'Floors',
    column: 1,
    placeholder: 'Enter floors (e.g., 1,2,3)',
  },
];

export default function BillFilterModal(props) {
  return (
    <FilterModal
      {...props}
      title="Filter Bills"
      endpoint="/bills/filter"
      fields={fields}
      filterLogicColumn={1}
      pipeFields={['floors']}
      noResultsTitle="No available bills"
      noResultsDescription="No bills match the provided filters."
      logLabel="Error fetching bills:"
    />
  );
}

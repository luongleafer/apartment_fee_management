import FilterModal from 'components/modals/FilterModal';

const fields = [
  {
    name: 'apartmentNumber',
    label: 'Apartment Number',
    column: 0,
    placeholder: 'Enter apartment number',
  },
  {
    name: 'roomNumber',
    label: 'Room Number',
    column: 0,
    placeholder: 'Enter room number',
  },
  {
    name: 'floors',
    label: 'Floors',
    column: 0,
    placeholder: 'Enter floors (e.g., 1,2,3)',
  },
  {
    name: 'minArea',
    label: 'Min Area',
    column: 1,
    type: 'number',
    placeholder: 'Enter min area',
  },
  {
    name: 'maxArea',
    label: 'Max Area',
    column: 1,
    type: 'number',
    placeholder: 'Enter max area',
  },
  {
    name: 'status',
    label: 'Status',
    column: 1,
    placeholder: 'Enter statuses (e.g., AVAILABLE,OCCUPIED)',
  },
  {
    name: 'type',
    label: 'Type',
    column: 1,
    placeholder: 'Enter types (e.g., PENTHOUSE,KIOT,STANDARD)',
  },
];

export default function ApartmentFilterModal(props) {
  return (
    <FilterModal
      {...props}
      title="Filter Apartments"
      endpoint="/apartments/filter"
      fields={fields}
      filterLogicColumn={0}
      pipeFields={['floors', 'status', 'type']}
      noResultsTitle="No available apartments"
      noResultsDescription="No apartments match the provided filters."
      logLabel="Error fetching apartments:"
    />
  );
}

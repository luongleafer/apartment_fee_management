import FilterModal from 'components/modals/FilterModal';
import {
  RESIDENT_STATUS_VALUES,
  RESIDENCE_TYPE_VALUES,
} from './ColumnsData';

const householdFields = [
  {
    name: 'keyword',
    label: 'Keyword',
    column: 0,
    placeholder: 'Search by apartment or household',
  },
  {
    name: 'apartmentId',
    label: 'Apartment ID',
    column: 1,
    placeholder: 'Apartment id',
  },
];

const residentFields = [
  {
    name: 'keyword',
    label: 'Keyword',
    column: 0,
    placeholder: 'Search by full name or CCCD',
  },
  {
    name: 'householdId',
    label: 'Household ID',
    column: 0,
    placeholder: 'Household id',
  },
  {
    name: 'status',
    label: 'Status',
    column: 1,
    placeholder: 'Select status',
    options: [
      { value: 'None', label: 'None' },
      ...RESIDENT_STATUS_VALUES.map((value) => ({ value, label: value })),
    ],
  },
  {
    name: 'residenceType',
    label: 'Residence Type',
    column: 1,
    placeholder: 'Select residence type',
    options: [
      { value: 'None', label: 'None' },
      ...RESIDENCE_TYPE_VALUES.map((value) => ({ value, label: value })),
    ],
  },
];

export function HouseholdFilterModal(props) {
  return <FilterModal {...props} title="Filter Households" fields={householdFields} />;
}

export function ResidentFilterModal(props) {
  return <FilterModal {...props} title="Filter Residents" fields={residentFields} />;
}

export default HouseholdFilterModal;

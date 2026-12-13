import FilterModal from 'components/modals/FilterModal';
import {
  APARTMENT_STATUS_VALUES,
  APARTMENT_TYPE_VALUES,
} from './ColumnsData';

/**
 * Thin config over the shared FilterModal: server filters type/status/floor
 * for GET /apartments. The keyword search lives in the table search box.
 * Floor options come from GET /apartments/floors when available; otherwise
 * the field falls back to a plain input. The parent applies the params and
 * resets the page to 0 — this modal never calls the API.
 */
export default function ApartmentFilterModal({ floorOptions = [], ...props }) {
  const fields = [
    {
      name: 'type',
      label: 'Type',
      column: 0,
      placeholder: 'Select type',
      options: [
        { value: 'None', label: 'None' },
        ...APARTMENT_TYPE_VALUES.map((value) => ({ value, label: value })),
      ],
    },
    {
      name: 'status',
      label: 'Status',
      column: 1,
      placeholder: 'Select status',
      options: [
        { value: 'None', label: 'None' },
        ...APARTMENT_STATUS_VALUES.map((value) => ({ value, label: value })),
      ],
    },
    {
      name: 'floor',
      label: 'Floor',
      column: 1,
      placeholder: 'Select floor',
      ...(floorOptions.length > 0
        ? {
            options: [
              { value: 'None', label: 'None' },
              ...floorOptions.map((floor) => ({
                value: String(floor),
                label: String(floor),
              })),
            ],
          }
        : {}),
    },
  ];

  return <FilterModal {...props} title="Filter Apartments" fields={fields} />;
}

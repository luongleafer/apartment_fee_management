import FilterModal from 'components/modals/FilterModal';
import { formatEnumLabel } from 'utils/formatters';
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
      label: 'Loại',
      column: 0,
      placeholder: 'Chọn loại',
      options: [
        { value: 'None', label: 'Không chọn' },
        ...APARTMENT_TYPE_VALUES.map((value) => ({ value, label: formatEnumLabel(value) })),
      ],
    },
    {
      name: 'status',
      label: 'Trạng thái',
      column: 1,
      placeholder: 'Chọn trạng thái',
      options: [
        { value: 'None', label: 'Không chọn' },
        ...APARTMENT_STATUS_VALUES.map((value) => ({ value, label: formatEnumLabel(value) })),
      ],
    },
    {
      name: 'floor',
      label: 'Tầng',
      column: 1,
      placeholder: 'Chọn tầng',
      ...(floorOptions.length > 0
        ? {
            options: [
              { value: 'None', label: 'Không chọn' },
              ...floorOptions.map((floor) => ({
                value: String(floor),
                label: String(floor),
              })),
            ],
          }
        : {}),
    },
  ];

  return <FilterModal {...props} title="Lọc căn hộ" fields={fields} />;
}

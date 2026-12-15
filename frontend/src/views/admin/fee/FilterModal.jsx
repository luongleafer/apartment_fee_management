import FilterModal from 'components/modals/FilterModal';
import { formatEnumLabel } from 'utils/formatters';

const feeTypeFields = [
  {
    name: 'calcMethod',
    label: 'Cách tính',
    column: 0,
    placeholder: 'Chọn cách tính',
    options: [
      { value: 'None', label: 'Không chọn' },
      ...['PER_M2', 'PER_VEHICLE', 'IMPORTED', 'VOLUNTARY'].map((value) => ({
        value,
        label: formatEnumLabel(value),
      })),
    ],
  },
  {
    name: 'active',
    label: 'Trạng thái',
    column: 1,
    placeholder: 'Chọn trạng thái',
    options: [
      { value: 'None', label: 'Không chọn' },
      { value: 'true', label: 'Đang hoạt động' },
      { value: 'false', label: 'Ngừng hoạt động' },
    ],
  },
];

const periodFields = [
  {
    name: 'type',
    label: 'Loại',
    column: 0,
    placeholder: 'Chọn loại',
    options: [
      { value: 'None', label: 'Không chọn' },
      ...['MONTHLY', 'CAMPAIGN'].map((value) => ({
        value,
        label: formatEnumLabel(value),
      })),
    ],
  },
  {
    name: 'status',
    label: 'Trạng thái',
    column: 1,
    placeholder: 'Chọn trạng thái',
    options: [
      { value: 'None', label: 'Không chọn' },
      ...['DRAFT', 'OPEN', 'CLOSED'].map((value) => ({
        value,
        label: formatEnumLabel(value),
      })),
    ],
  },
];

/**
 * Thin config over the shared FilterModal: server filters calcMethod/active
 * for GET /fee-types. The name search lives in the table search box. The
 * parent applies the params (coercing active to boolean) and resets the
 * page to 0 — this modal never calls the API.
 */
export function FeeTypeFilterModal(props) {
  return <FilterModal {...props} title="Lọc loại phí" fields={feeTypeFields} />;
}

/**
 * Thin config over the shared FilterModal: server filters type/status for
 * GET /periods. The parent applies the params and resets the page to 0 —
 * this modal never calls the API.
 */
export function PeriodFilterModal(props) {
  return <FilterModal {...props} title="Lọc đợt thu" fields={periodFields} />;
}

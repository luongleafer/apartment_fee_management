import FilterModal from 'components/modals/FilterModal';
import { formatEnumLabel } from 'utils/formatters';

const NONE_OPTION = { value: 'None', label: 'Không chọn' };

function withNoneOptions(options) {
  return [NONE_OPTION, ...options];
}

// Dynamic options are only included when the parent list is non-empty;
// otherwise the field falls back to a plain text input (an empty options
// array would render an empty select).
function dynamicOptions(options) {
  return options && options.length > 0 ? { options: withNoneOptions(options) } : {};
}

function enumOptions(values) {
  return withNoneOptions(
    values.map((value) => ({ value, label: formatEnumLabel(value) })),
  );
}

/**
 * Thin config over the shared FilterModal for the obligation report.
 * Period/fee-type/apartment options are pre-built by the parent from its
 * size-100 list queries and passed in without the None entry. The parent
 * applies the params and resets the page — this modal never calls the API.
 */
export function ObligationReportFilterModal({
  periodOptions = [],
  feeTypeOptions = [],
  apartmentOptions = [],
  ...props
}) {
  const fields = [
    {
      name: 'periodId',
      label: 'Đợt thu',
      column: 0,
      placeholder: 'Chọn đợt thu',
      ...dynamicOptions(periodOptions),
    },
    {
      name: 'feeTypeId',
      label: 'Loại phí',
      column: 0,
      placeholder: 'Chọn loại phí',
      ...dynamicOptions(feeTypeOptions),
    },
    {
      name: 'apartmentId',
      label: 'Căn hộ',
      column: 0,
      placeholder: 'Chọn căn hộ',
      ...dynamicOptions(apartmentOptions),
    },
    {
      name: 'status',
      label: 'Trạng thái',
      column: 1,
      placeholder: 'Chọn trạng thái',
      options: enumOptions(['UNPAID', 'PARTIAL', 'PAID']),
    },
    {
      name: 'unpaidOnly',
      label: 'Chỉ công nợ còn nợ',
      column: 1,
      placeholder: 'Chọn',
      options: [NONE_OPTION, { value: 'true', label: 'Có' }],
    },
    {
      name: 'overdue',
      label: 'Chỉ công nợ quá hạn',
      column: 1,
      placeholder: 'Chọn',
      options: [NONE_OPTION, { value: 'true', label: 'Có' }],
    },
  ];

  return <FilterModal {...props} title="Lọc báo cáo công nợ" fields={fields} />;
}

/**
 * Thin config over the shared FilterModal for the payment report.
 * Same dynamic-options contract as the obligation report modal.
 */
export function PaymentReportFilterModal({
  periodOptions = [],
  feeTypeOptions = [],
  apartmentOptions = [],
  ...props
}) {
  const fields = [
    {
      name: 'periodId',
      label: 'Đợt thu',
      column: 0,
      placeholder: 'Chọn đợt thu',
      ...dynamicOptions(periodOptions),
    },
    {
      name: 'periodType',
      label: 'Loại đợt thu',
      column: 0,
      placeholder: 'Chọn loại đợt thu',
      options: enumOptions(['MONTHLY', 'CAMPAIGN']),
    },
    {
      name: 'feeTypeCalcMethod',
      label: 'Cách tính phí',
      column: 0,
      placeholder: 'Chọn cách tính phí',
      options: enumOptions(['PER_M2', 'VOLUNTARY', 'PER_VEHICLE', 'IMPORTED']),
    },
    {
      name: 'paidFrom',
      label: 'Nộp từ',
      column: 1,
      type: 'datetime-local',
      placeholder: 'Nộp từ',
    },
    {
      name: 'paidTo',
      label: 'Nộp đến',
      column: 1,
      type: 'datetime-local',
      placeholder: 'Nộp đến',
    },
    {
      name: 'feeTypeId',
      label: 'Loại phí',
      column: 1,
      placeholder: 'Chọn loại phí',
      ...dynamicOptions(feeTypeOptions),
    },
    {
      name: 'apartmentId',
      label: 'Căn hộ',
      column: 1,
      placeholder: 'Chọn căn hộ',
      ...dynamicOptions(apartmentOptions),
    },
  ];

  return <FilterModal {...props} title="Lọc báo cáo khoản nộp" fields={fields} />;
}

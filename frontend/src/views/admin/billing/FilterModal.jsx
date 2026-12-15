import FilterModal from 'components/modals/FilterModal';
import { formatEnumLabel } from 'utils/formatters';

const selectOptions = (values) => [
  { value: 'None', label: 'Không chọn' },
  ...values.map((value) => ({ value, label: formatEnumLabel(value) })),
];

const obligationFields = [
  {
    name: 'apartmentId',
    label: 'Mã căn hộ',
    column: 0,
    type: 'number',
    placeholder: 'Mã căn hộ',
  },
  {
    name: 'periodId',
    label: 'Mã đợt thu',
    column: 0,
    type: 'number',
    placeholder: 'Mã đợt thu',
  },
  {
    name: 'feeTypeId',
    label: 'Mã loại phí',
    column: 1,
    type: 'number',
    placeholder: 'Mã loại phí',
  },
  {
    name: 'status',
    label: 'Trạng thái',
    column: 1,
    placeholder: 'Chọn trạng thái',
    options: selectOptions(['UNPAID', 'PARTIAL', 'PAID']),
  },
];

const paymentFields = [
  {
    name: 'apartmentId',
    label: 'Mã căn hộ',
    column: 0,
    type: 'number',
    placeholder: 'Mã căn hộ',
  },
  {
    name: 'periodId',
    label: 'Mã đợt thu',
    column: 0,
    type: 'number',
    placeholder: 'Mã đợt thu',
  },
  {
    name: 'feeTypeId',
    label: 'Mã loại phí',
    column: 0,
    type: 'number',
    placeholder: 'Mã loại phí',
  },
  {
    name: 'periodType',
    label: 'Loại đợt thu',
    column: 1,
    placeholder: 'Chọn loại đợt thu',
    options: selectOptions(['MONTHLY', 'CAMPAIGN']),
  },
  {
    name: 'feeTypeCalcMethod',
    label: 'Cách tính phí',
    column: 1,
    placeholder: 'Chọn cách tính phí',
    options: selectOptions(['PER_M2', 'VOLUNTARY', 'PER_VEHICLE', 'IMPORTED']),
  },
  {
    name: 'paidFrom',
    label: 'Nộp từ',
    column: 1,
    type: 'datetime-local',
  },
  {
    name: 'paidTo',
    label: 'Nộp đến',
    column: 1,
    type: 'datetime-local',
  },
];

/**
 * Thin wrappers over the shared FilterModal for the billing lists. The
 * parents own the API params: they pick only known keys from the modal
 * values (ignoring the always-present filterLogic), pass the applied
 * params back as initialValues, and reset the page to 0 on submit.
 */
export function ObligationFilterModal(props) {
  return <FilterModal {...props} title="Lọc công nợ" fields={obligationFields} />;
}

export function PaymentFilterModal(props) {
  return <FilterModal {...props} title="Lọc thanh toán" fields={paymentFields} />;
}

import FilterModal from 'components/modals/FilterModal';
import { formatEnumLabel, RESIDENT_LABELS } from 'utils/formatters';
import {
  RESIDENT_STATUS_VALUES,
  RESIDENCE_TYPE_VALUES,
} from './ColumnsData';

const householdFields = [
  {
    name: 'keyword',
    label: 'Từ khóa',
    column: 0,
    placeholder: 'Tìm kiếm theo căn hộ hoặc hộ gia đình',
  },
  {
    name: 'apartmentId',
    label: 'Mã căn hộ',
    column: 1,
    placeholder: 'Mã căn hộ',
  },
  {
    name: 'active',
    label: 'Trạng thái hộ',
    column: 1,
    placeholder: 'Chọn trạng thái hộ',
    options: [
      { value: 'None', label: 'Tất cả' },
      { value: 'true', label: 'Đang ở' },
      { value: 'false', label: 'Đã kết thúc' },
    ],
  },
];

const residentFields = [
  {
    name: 'keyword',
    label: 'Từ khóa',
    column: 0,
    placeholder: 'Tìm kiếm theo họ và tên hoặc CCCD',
  },
  {
    name: 'householdId',
    label: 'Mã hộ gia đình',
    column: 0,
    placeholder: 'Mã hộ gia đình',
  },
  {
    name: 'apartmentId',
    label: 'Mã căn hộ',
    column: 1,
    placeholder: 'Mã căn hộ',
  },
  {
    name: 'status',
    label: 'Trạng thái',
    column: 1,
    placeholder: 'Chọn trạng thái',
    options: [
      { value: 'None', label: 'Không chọn' },
      ...RESIDENT_STATUS_VALUES.map((value) => ({ value, label: formatEnumLabel(value, RESIDENT_LABELS) })),
    ],
  },
  {
    name: 'residenceType',
    label: 'Loại cư trú',
    column: 1,
    placeholder: 'Chọn loại cư trú',
    options: [
      { value: 'None', label: 'Không chọn' },
      ...RESIDENCE_TYPE_VALUES.map((value) => ({ value, label: formatEnumLabel(value) })),
    ],
  },
];

export function HouseholdFilterModal(props) {
  return <FilterModal {...props} title="Lọc hộ gia đình" fields={householdFields} />;
}

export function ResidentFilterModal(props) {
  return <FilterModal {...props} title="Lọc nhân khẩu" fields={residentFields} />;
}

export default HouseholdFilterModal;

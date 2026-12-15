export const householdColumns = [
  { Header: 'Mã', accessor: 'id' },
  { Header: 'Mã căn hộ', accessor: 'apartmentCode' },
  { Header: 'Chủ hộ', accessor: 'head' },
  { Header: 'Số nhân khẩu đang ở', accessor: 'activeMemberCount' },
  { Header: 'Ngày chuyển đến', accessor: 'moveInDate' },
  { Header: 'Ngày chuyển đi', accessor: 'moveOutDate' },
];

export const residentColumns = [
  { Header: 'Họ và tên', accessor: 'fullName' },
  { Header: 'Mã căn hộ', accessor: 'apartmentCode' },
  { Header: 'Mã hộ gia đình', accessor: 'householdId' },
  { Header: 'Quan hệ', accessor: 'relationToHead' },
  { Header: 'Loại cư trú', accessor: 'residenceType' },
  { Header: 'Trạng thái', accessor: 'status' },
  { Header: 'Ngày sinh', accessor: 'dateOfBirth' },
];

export const tempResidenceColumns = [
  { Header: 'Mã', accessor: 'id' },
  { Header: 'Họ tên nhân khẩu', accessor: 'residentFullName' },
  { Header: 'Mã hộ gia đình', accessor: 'householdId' },
  { Header: 'Mã căn hộ', accessor: 'apartmentCode' },
  { Header: 'Từ', accessor: 'fromDate' },
  { Header: 'Đến', accessor: 'toDate' },
  { Header: 'Lý do', accessor: 'reason' },
];

export const tempAbsenceColumns = [
  { Header: 'Mã', accessor: 'id' },
  { Header: 'Họ tên nhân khẩu', accessor: 'residentFullName' },
  { Header: 'Mã hộ gia đình', accessor: 'householdId' },
  { Header: 'Mã căn hộ', accessor: 'apartmentCode' },
  { Header: 'Từ', accessor: 'fromDate' },
  { Header: 'Đến', accessor: 'toDate' },
  { Header: 'Nơi đến', accessor: 'destination' },
  { Header: 'Lý do', accessor: 'reason' },
];

export const residenceChangeColumns = [
  { Header: 'Loại', accessor: 'type' },
  { Header: 'Mã hộ gia đình', accessor: 'householdId' },
  { Header: 'Từ hộ gia đình', accessor: 'fromHouseholdId' },
  { Header: 'Quan hệ', accessor: 'relationToHead' },
  { Header: 'Ngày thay đổi', accessor: 'changeDate' },
  { Header: 'Người ghi nhận', accessor: 'recordedBy' },
  { Header: 'Ghi chú', accessor: 'note' },
];

export const RELATION_VALUES = [
  'HEAD',
  'SPOUSE',
  'CHILD',
  'PARENT',
  'SIBLING',
  'GRANDPARENT',
  'GRANDCHILD',
  'CHILD_IN_LAW',
  'OTHER',
];

// Relations allowed for non-head members (HEAD transitions use HEAD_CHANGE).
export const NON_HEAD_RELATION_VALUES = RELATION_VALUES.filter(
  (v) => v !== 'HEAD',
);

export const RESIDENCE_TYPE_VALUES = ['PERMANENT', 'TEMPORARY'];

export const GENDER_VALUES = ['MALE', 'FEMALE'];

export const RESIDENT_STATUS_VALUES = ['ACTIVE', 'MOVED_OUT', 'DECEASED'];

// Types accepted by POST /residents/{id}/changes (NEW). BIRTH/MOVE_IN go
// through the create-resident endpoints, not this modal.
export const RESIDENCE_CHANGE_TYPES = [
  'DEATH',
  'MOVE_OUT',
  'TRANSFER',
  'HEAD_CHANGE',
];

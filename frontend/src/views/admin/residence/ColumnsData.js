export const householdColumns = [
  { Header: 'Mã', accessor: 'id' },
  { Header: 'Mã căn hộ', accessor: 'apartmentId' },
  { Header: 'Ngày chuyển đến', accessor: 'moveInDate' },
  { Header: 'Ngày chuyển đi', accessor: 'moveOutDate' },
];

export const residentColumns = [
  { Header: 'Họ và tên', accessor: 'fullName' },
  { Header: 'Mã hộ gia đình', accessor: 'householdId' },
  { Header: 'Quan hệ', accessor: 'relationToHead' },
  { Header: 'Loại cư trú', accessor: 'residenceType' },
  { Header: 'Trạng thái', accessor: 'status' },
  { Header: 'Ngày sinh', accessor: 'dateOfBirth' },
];

export const tempResidenceColumns = [
  { Header: 'Mã', accessor: 'id' },
  { Header: 'Mã nhân khẩu', accessor: 'residentId' },
  { Header: 'Từ', accessor: 'fromDate' },
  { Header: 'Đến', accessor: 'toDate' },
  { Header: 'Lý do', accessor: 'reason' },
];

export const tempAbsenceColumns = [
  { Header: 'Mã', accessor: 'id' },
  { Header: 'Mã nhân khẩu', accessor: 'residentId' },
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

export const RESIDENCE_TYPE_VALUES = ['PERMANENT', 'TEMPORARY'];

export const RESIDENT_STATUS_VALUES = ['ACTIVE', 'MOVED_OUT', 'DECEASED'];

export const RESIDENCE_CHANGE_TYPES = [
  'BIRTH',
  'DEATH',
  'MOVE_IN',
  'MOVE_OUT',
  'TRANSFER',
  'HEAD_CHANGE',
];

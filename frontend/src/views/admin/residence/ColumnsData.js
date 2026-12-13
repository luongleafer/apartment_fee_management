export const householdColumns = [
  { Header: 'ID', accessor: 'id' },
  { Header: 'Apartment ID', accessor: 'apartmentId' },
  { Header: 'Move In', accessor: 'moveInDate' },
  { Header: 'Move Out', accessor: 'moveOutDate' },
];

export const residentColumns = [
  { Header: 'Full Name', accessor: 'fullName' },
  { Header: 'Household ID', accessor: 'householdId' },
  { Header: 'Relation', accessor: 'relationToHead' },
  { Header: 'Residence Type', accessor: 'residenceType' },
  { Header: 'Status', accessor: 'status' },
  { Header: 'Date of Birth', accessor: 'dateOfBirth' },
];

export const tempResidenceColumns = [
  { Header: 'ID', accessor: 'id' },
  { Header: 'Resident ID', accessor: 'residentId' },
  { Header: 'From', accessor: 'fromDate' },
  { Header: 'To', accessor: 'toDate' },
  { Header: 'Reason', accessor: 'reason' },
];

export const tempAbsenceColumns = [
  { Header: 'ID', accessor: 'id' },
  { Header: 'Resident ID', accessor: 'residentId' },
  { Header: 'From', accessor: 'fromDate' },
  { Header: 'To', accessor: 'toDate' },
  { Header: 'Destination', accessor: 'destination' },
  { Header: 'Reason', accessor: 'reason' },
];

export const residenceChangeColumns = [
  { Header: 'Type', accessor: 'type' },
  { Header: 'Household ID', accessor: 'householdId' },
  { Header: 'From Household', accessor: 'fromHouseholdId' },
  { Header: 'Relation', accessor: 'relationToHead' },
  { Header: 'Change Date', accessor: 'changeDate' },
  { Header: 'Note', accessor: 'note' },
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

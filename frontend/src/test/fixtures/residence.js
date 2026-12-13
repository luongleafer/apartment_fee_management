// Residence fixtures built from the documented schema in
// docs/knowledge-base/03-erd.md and modules/residence.md (baseline 2026-12-09).
//
// The module doc still marks request/response examples as TODO, so these
// objects are shape fixtures, not a frozen integration contract. Fields not
// named in the docs are intentionally left `null`.

export const apartment = {
  id: 1,
  code: '1203',
  floor: 12,
  areaM2: 85.5,
  type: 'STANDARD',
  status: 'OCCUPIED',
};

export const apartmentPage = {
  content: [apartment],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

export const household = {
  id: 12,
  apartmentId: 1,
  headResidentId: 101,
  moveInDate: '2024-02-01',
  moveOutDate: null,
  status: 'ACTIVE',
};

export const householdPage = {
  content: [household],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

export const resident = {
  id: 101,
  householdId: 12,
  fullName: 'Nguyễn Văn A',
  dateOfBirth: '1985-05-20',
  gender: null,
  idNumber: null,
  relationToHead: null,
  status: 'PERMANENT',
};

export const residentPage = {
  content: [resident],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

export const residenceChange = {
  id: 900,
  residentId: 101,
  type: 'MOVE_IN',
  changeDate: '2024-02-01',
  note: 'Chuyển đến từ căn hộ 1105',
  recordedBy: 1,
};

export const tempResidence = {
  id: 1,
  residentId: 101,
  fromDate: '2026-01-10',
  toDate: '2026-01-20',
  reason: 'Công tác',
};

export const tempAbsence = {
  id: 1,
  residentId: 101,
  fromDate: '2026-02-01',
  toDate: '2026-02-15',
  destination: 'Đà Nẵng',
  reason: 'Về quê',
};

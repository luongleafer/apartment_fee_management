// Residence fixtures built from the documented schema in
// docs/knowledge-base/modules/residence.md data tables (aligned 2026-12-13
// to ADR 0006/0007: no household headResidentId/status, resident status is
// the lifecycle enum ACTIVE|MOVED_OUT|DECEASED and residenceType is
// PERMANENT|TEMPORARY).
//
// Request/response examples are still TODO in residence.md, so these are
// shape fixtures, not a frozen integration contract. ASSUMPTION (pending
// the owner's POST /households example): createHouseholdRequest below uses
// {apartmentId, moveInDate, headResident:{fullName,dateOfBirth,gender,
// idNumber,relationToHead:'HEAD',residenceType}} — kept in this fixture
// and in services/residenceApi.js:createHousehold only.

export const apartment = {
  id: 1,
  code: '1203',
  floor: 12,
  areaM2: 85.5,
  type: 'STANDARD',
  status: 'OCCUPIED',
  primaryOwner: { id: 501, fullName: 'Nguyễn Văn A', phone: '0900000001' },
};

export const apartmentPage = {
  content: [apartment],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

// Per residence.md §Dữ liệu + ADR 0008 (assumption where examples are
// TODO): create apartment includes
// owners; update apartment sends exactly {code,floor,areaM2,type}; owner
// create has no residentId/toDate; owner update has no residentId and
// includes toDate. Kept in services/residenceApi.js only.
export const createApartmentRequest = {
  code: '1203',
  floor: 12,
  areaM2: 85.5,
  type: 'STANDARD',
  owners: [
    {
      fullName: 'Nguyễn Văn A',
      idNumber: '001085000001',
      phone: '0900000001',
      isPrimary: true,
      fromDate: '2024-02-01',
    },
  ],
};

export const updateApartmentRequest = {
  code: '1203',
  floor: 12,
  areaM2: 85.5,
  type: 'STANDARD',
};

export const apartmentOwner = {
  id: 501,
  apartmentId: 1,
  fullName: 'Nguyễn Văn A',
  idNumber: '001085000001',
  phone: '0900000001',
  residentId: null,
  isPrimary: true,
  fromDate: '2024-02-01',
  toDate: null,
};

export const apartmentDetail = {
  ...apartment,
  currentOwners: [apartmentOwner],
};

export const apartmentOwners = [apartmentOwner];

export const createApartmentOwnerRequest = {
  fullName: 'Nguyễn Văn A',
  idNumber: '001085000001',
  phone: '0900000001',
  isPrimary: true,
  fromDate: '2024-02-01',
};

export const updateApartmentOwnerRequest = {
  ...createApartmentOwnerRequest,
  toDate: '2026-06-30',
};

export const household = {
  id: 12,
  apartmentId: 1,
  moveInDate: '2024-02-01',
  moveOutDate: null,
};

export const householdPage = {
  content: [household],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

export const createHouseholdRequest = {
  apartmentId: 1,
  moveInDate: '2024-02-01',
  headResident: {
    fullName: 'Nguyễn Văn A',
    dateOfBirth: '1985-05-20',
    gender: 'Nam',
    idNumber: '001085000001',
    relationToHead: 'HEAD',
    residenceType: 'PERMANENT',
  },
};

export const moveOutHouseholdRequest = {
  moveOutDate: '2026-06-30',
};

export const resident = {
  id: 101,
  householdId: 12,
  fullName: 'Nguyễn Văn A',
  dateOfBirth: '1985-05-20',
  gender: 'Nam',
  idNumber: '001085000001',
  relationToHead: 'HEAD',
  residenceType: 'PERMANENT',
  status: 'ACTIVE',
};

export const residentPage = {
  content: [resident],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

export const createResidentRequest = {
  fullName: 'Nguyễn Văn B',
  dateOfBirth: '2015-05-20',
  gender: 'Nam',
  idNumber: null,
  relationToHead: 'CHILD',
  residenceType: 'PERMANENT',
};

export const residenceChange = {
  id: 900,
  residentId: 101,
  type: 'MOVE_IN',
  householdId: 12,
  fromHouseholdId: null,
  previousHeadId: null,
  relationToHead: 'HEAD',
  changeDate: '2024-02-01',
  note: 'Chuyển đến từ căn hộ 1105',
  recordedBy: 1,
  createdAt: '2024-02-01T09:00:00',
};

export const residenceChangePage = {
  content: [residenceChange],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

export const tempResidence = {
  id: 1,
  residentId: 101,
  fromDate: '2026-01-10',
  toDate: '2026-01-20',
  reason: 'Công tác',
};

export const tempResidencePage = {
  content: [tempResidence],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

export const tempAbsence = {
  id: 1,
  residentId: 101,
  fromDate: '2026-02-01',
  toDate: '2026-02-15',
  destination: 'Đà Nẵng',
  reason: 'Về quê',
};

export const tempAbsencePage = {
  content: [tempAbsence],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

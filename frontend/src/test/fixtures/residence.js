// Residence fixtures follow NEW_residence.md DTOs (HouseholdResponse,
// ResidentResponse, ResidenceChangeResponse, Temp*Response) and request
// bodies. gender is MALE|FEMALE; household head is {id,fullName}.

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

// Frozen from residence.md Contract :332-431 (apartment/owner bodies):
// create apartment includes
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
  apartmentCode: '1203',
  moveInDate: '2024-02-01',
  moveOutDate: null,
  head: { id: 101, fullName: 'Nguyễn Văn A' },
  activeMemberCount: 3,
};

export const householdDetail = {
  ...household,
  members: [
    {
      id: 101,
      householdId: 12,
      apartmentCode: '1203',
      fullName: 'Nguyễn Văn A',
      dateOfBirth: '1985-05-20',
      gender: 'MALE',
      idNumber: '001085000001',
      relationToHead: 'HEAD',
      residenceType: 'PERMANENT',
      status: 'ACTIVE',
    },
    {
      id: 102,
      householdId: 12,
      apartmentCode: '1203',
      fullName: 'Trần Thị B',
      dateOfBirth: '1988-06-15',
      gender: 'FEMALE',
      idNumber: '001088000002',
      relationToHead: 'SPOUSE',
      residenceType: 'PERMANENT',
      status: 'ACTIVE',
    },
  ],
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
  head: {
    fullName: 'Nguyễn Văn A',
    dateOfBirth: '1985-05-20',
    gender: 'MALE',
    idNumber: '001085000001',
    residenceType: 'PERMANENT',
  },
};

export const createHouseholdExistingHeadRequest = {
  apartmentId: 1,
  moveInDate: '2024-02-01',
  head: { residentId: 101 },
};

export const moveOutHouseholdRequest = {
  moveOutDate: '2026-06-30',
};

export const resident = {
  id: 101,
  householdId: 12,
  apartmentCode: '1203',
  fullName: 'Nguyễn Văn A',
  dateOfBirth: '1985-05-20',
  gender: 'MALE',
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
  gender: 'MALE',
  idNumber: null,
  relationToHead: 'CHILD',
  residenceType: 'PERMANENT',
  changeType: 'BIRTH',
};

export const createResidentMoveInRequest = {
  fullName: 'Nguyễn Văn C',
  dateOfBirth: '1990-01-01',
  gender: 'FEMALE',
  idNumber: '001090000002',
  relationToHead: 'SPOUSE',
  residenceType: 'PERMANENT',
  changeType: 'MOVE_IN',
  changeDate: '2024-03-01',
  note: 'Chuyển đến',
};

export const reactivateResidentRequest = {
  residentId: 555,
  relationToHead: 'CHILD',
  residenceType: 'PERMANENT',
  changeType: 'MOVE_IN',
  changeDate: '2024-03-01',
};

export const updateResidentRequest = {
  fullName: 'Nguyễn Văn B',
  dateOfBirth: '2015-05-20',
  gender: 'MALE',
  idNumber: null,
  relationToHead: 'CHILD',
};

export const residenceChange = {
  id: 7,
  type: 'TRANSFER',
  residentId: 101,
  householdId: 13,
  fromHouseholdId: 12,
  previousHeadId: null,
  relationToHead: 'CHILD_IN_LAW',
  changeDate: '2026-12-12',
  note: null,
  recordedBy: { id: 2, fullName: 'Nguyễn Thị Thu' },
  createdAt: '2026-12-14T09:30:00',
  originalChangeDate: null,
  correctedAt: null,
  correctedBy: null,
};

export const tempResidence = {
  id: 5,
  residentId: 101,
  residentFullName: 'Nguyễn Văn A',
  householdId: 12,
  apartmentCode: '1203',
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
  id: 8,
  residentId: 101,
  residentFullName: 'Nguyễn Văn A',
  householdId: 12,
  apartmentCode: '1203',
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

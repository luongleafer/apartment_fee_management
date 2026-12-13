import api from 'services/apiConfig';
import { residence } from 'test/fixtures';
import {
  createApartment,
  createApartmentOwner,
  createHousehold,
  createResident,
  createResidenceChange,
  createTempAbsence,
  createTempResidence,
  getHousehold,
  getResident,
  listHouseholds,
  listResidenceChanges,
  listResidents,
  listTempAbsences,
  listTempResidences,
  moveOutHousehold,
  updateHousehold,
  updateResident,
  deleteApartment,
  getApartment,
  listApartmentFloors,
  listApartmentOwners,
  listApartments,
  normalizeApartmentFloors,
  updateApartment,
  updateApartmentOwner,
  exportApartments,
  exportResidents,
  parseContentDispositionFilename,
  parseExportError,
} from './residenceApi';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn(), put: jest.fn(), delete: jest.fn() },
}));

describe('residenceApi households', () => {
  beforeEach(() => jest.clearAllMocks());

  it('listHouseholds sends page/size/sort/keyword/apartmentId via buildPageQuery and normalizes', async () => {
    api.get.mockResolvedValue({ data: residence.householdPage });

    await expect(
      listHouseholds({ keyword: ' 1203 ', apartmentId: 1, page: 1, size: 20, sort: 'moveInDate,desc', stray: 'drop' }),
    ).resolves.toEqual(residence.householdPage);

    expect(api.get).toHaveBeenCalledWith('/households', {
      params: { page: 1, size: 20, sort: 'moveInDate,desc', keyword: '1203', apartmentId: 1 },
    });
  });

  it('listHouseholds drops blank filters and defaults paging', async () => {
    api.get.mockResolvedValue({ data: residence.householdPage });
    await listHouseholds({ keyword: '', apartmentId: undefined });
    expect(api.get).toHaveBeenCalledWith('/households', { params: { page: 0, size: 20 } });
  });

  it('getHousehold calls GET /households/{id}', async () => {
    api.get.mockResolvedValue({ data: residence.household });
    await expect(getHousehold(12)).resolves.toEqual(residence.household);
    expect(api.get).toHaveBeenCalledWith('/households/12');
  });

  it('createHousehold posts the assumed headResident shape and drops stray fields', async () => {
    api.post.mockResolvedValue({ data: residence.household, status: 201 });

    await createHousehold({
      ...residence.createHouseholdRequest,
      status: 'ACTIVE',
      headResidentId: 999,
      headResident: {
        ...residence.createHouseholdRequest.headResident,
        status: 'ACTIVE',
        householdId: 55,
      },
    });

    expect(api.post).toHaveBeenCalledWith('/households', residence.createHouseholdRequest);
  });

  it('createHousehold sends an empty head idNumber as null and defaults relationToHead to HEAD', async () => {
    api.post.mockResolvedValue({ data: residence.household, status: 201 });
    await createHousehold({
      apartmentId: 1,
      moveInDate: '2024-02-01',
      headResident: { fullName: 'A', dateOfBirth: '1985-05-20', gender: 'Nam', idNumber: '', residenceType: 'PERMANENT' },
    });
    expect(api.post.mock.calls[0][1].headResident).toEqual({
      fullName: 'A',
      dateOfBirth: '1985-05-20',
      gender: 'Nam',
      idNumber: null,
      relationToHead: 'HEAD',
      residenceType: 'PERMANENT',
    });
  });

  it('updateHousehold sends exactly {apartmentId,moveInDate,moveOutDate}', async () => {
    api.put.mockResolvedValue({ data: residence.household });
    await updateHousehold(12, {
      apartmentId: 2,
      moveInDate: '2024-02-01',
      moveOutDate: null,
      status: 'MOVED_OUT',
      headResidentId: 101,
    });
    expect(api.put).toHaveBeenCalledWith('/households/12', {
      apartmentId: 2,
      moveInDate: '2024-02-01',
      moveOutDate: null,
    });
  });

  it('moveOutHousehold accepts {moveOutDate} and a bare string, whitelisting the body', async () => {
    api.post.mockResolvedValue({ data: {} });
    await moveOutHousehold(12, { ...residence.moveOutHouseholdRequest, note: 'drop' });
    expect(api.post).toHaveBeenCalledWith('/households/12/move-out', residence.moveOutHouseholdRequest);

    await moveOutHousehold(12, '2026-06-30');
    expect(api.post).toHaveBeenCalledWith('/households/12/move-out', { moveOutDate: '2026-06-30' });
  });
});

describe('residenceApi residents', () => {
  beforeEach(() => jest.clearAllMocks());

  it('listResidents sends keyword/householdId/status/residenceType paging params', async () => {
    api.get.mockResolvedValue({ data: residence.residentPage });
    await expect(
      listResidents({ keyword: ' An ', householdId: 12, status: 'ACTIVE', residenceType: 'PERMANENT', page: 0, size: 20 }),
    ).resolves.toEqual(residence.residentPage);
    expect(api.get).toHaveBeenCalledWith('/residents', {
      params: { page: 0, size: 20, keyword: 'An', householdId: 12, status: 'ACTIVE', residenceType: 'PERMANENT' },
    });
  });

  it('getResident calls GET /residents/{id}', async () => {
    api.get.mockResolvedValue({ data: residence.resident });
    await expect(getResident(101)).resolves.toEqual(residence.resident);
    expect(api.get).toHaveBeenCalledWith('/residents/101');
  });

  it('createResident posts to /households/{id}/residents, drops status/householdId, empty idNumber -> null', async () => {
    api.post.mockResolvedValue({ data: residence.resident, status: 201 });
    await createResident(12, {
      fullName: 'Nguyễn Văn B',
      dateOfBirth: '2015-05-20',
      gender: 'Nam',
      idNumber: '',
      relationToHead: 'CHILD',
      residenceType: 'PERMANENT',
      status: 'ACTIVE',
      householdId: 999,
    });
    expect(api.post).toHaveBeenCalledWith('/households/12/residents', residence.createResidentRequest);
  });

  it('updateResident sends the whitelist and NEVER sends householdId', async () => {
    api.put.mockResolvedValue({ data: residence.resident });
    await updateResident(101, {
      ...residence.createResidentRequest,
      idNumber: '001085000001',
      householdId: 77,
      status: 'MOVED_OUT',
    });
    expect(api.put).toHaveBeenCalledTimes(1);
    expect(api.put).toHaveBeenCalledWith('/residents/101', {
      ...residence.createResidentRequest,
      idNumber: '001085000001',
    });
    expect(api.put.mock.calls[0][1]).not.toHaveProperty('householdId');
    expect(api.put.mock.calls[0][1]).not.toHaveProperty('status');
  });
});

describe('residenceApi residence changes', () => {
  beforeEach(() => jest.clearAllMocks());

  it('listResidenceChanges calls GET /residents/{id}/changes', async () => {
    api.get.mockResolvedValue({ data: [residence.residenceChange] });
    await expect(listResidenceChanges(101)).resolves.toEqual([residence.residenceChange]);
    expect(api.get).toHaveBeenCalledWith('/residents/101/changes');
  });

  it('createResidenceChange omits undefined/null/empty fields and drops stray fields', async () => {
    api.post.mockResolvedValue({ data: residence.residenceChange, status: 201 });
    await createResidenceChange(101, {
      type: 'TRANSFER',
      householdId: 13,
      fromHouseholdId: 12,
      previousHeadId: null,
      relationToHead: 'CHILD_IN_LAW',
      changeDate: '2026-03-01',
      note: '',
      newHeadId: undefined,
      residentId: 999,
      status: 'ACTIVE',
    });
    expect(api.post).toHaveBeenCalledWith('/residents/101/changes', {
      type: 'TRANSFER',
      householdId: 13,
      fromHouseholdId: 12,
      relationToHead: 'CHILD_IN_LAW',
      changeDate: '2026-03-01',
    });
  });
});

describe('residenceApi temporary stays', () => {
  beforeEach(() => jest.clearAllMocks());

  it('listTempResidences/listTempAbsences send residentId paging params', async () => {
    api.get.mockResolvedValue({ data: residence.tempResidencePage });
    await listTempResidences({ residentId: 101, page: 0 });
    expect(api.get).toHaveBeenCalledWith('/temp-residences', { params: { page: 0, size: 20, residentId: 101 } });

    api.get.mockResolvedValue({ data: residence.tempAbsencePage });
    await listTempAbsences({ residentId: 101, page: 0 });
    expect(api.get).toHaveBeenCalledWith('/temp-absences', { params: { page: 0, size: 20, residentId: 101 } });
  });

  it('createTempResidence whitelists {residentId,fromDate,toDate,reason}', async () => {
    api.post.mockResolvedValue({ data: residence.tempResidence, status: 201 });
    await createTempResidence({ ...residence.tempResidence, id: 9, stray: 'drop' });
    expect(api.post).toHaveBeenCalledWith('/temp-residences', {
      residentId: 101,
      fromDate: '2026-01-10',
      toDate: '2026-01-20',
      reason: 'Công tác',
    });
  });

  it('createTempAbsence whitelists {residentId,fromDate,toDate,destination,reason}', async () => {
    api.post.mockResolvedValue({ data: residence.tempAbsence, status: 201 });
    await createTempAbsence({ ...residence.tempAbsence, id: 9, stray: 'drop' });
    expect(api.post).toHaveBeenCalledWith('/temp-absences', {
      residentId: 101,
      fromDate: '2026-02-01',
      toDate: '2026-02-15',
      destination: 'Đà Nẵng',
      reason: 'Về quê',
    });
  });
});

describe('residenceApi apartments', () => {
  beforeEach(() => jest.clearAllMocks());

  it('listApartments sends keyword/type/status/floor paging params and normalizes', async () => {
    api.get.mockResolvedValue({ data: residence.apartmentPage });
    await expect(
      listApartments({ keyword: ' 1203 ', type: 'STANDARD', status: 'OCCUPIED', floor: 12, page: 1, size: 20, sort: 'code,asc', stray: 'drop' }),
    ).resolves.toEqual(residence.apartmentPage);
    expect(api.get).toHaveBeenCalledWith('/apartments', {
      params: { page: 1, size: 20, sort: 'code,asc', keyword: '1203', type: 'STANDARD', status: 'OCCUPIED', floor: 12 },
    });
  });

  it('listApartments drops blank filters and defaults paging', async () => {
    api.get.mockResolvedValue({ data: residence.apartmentPage });
    await listApartments({ keyword: '', type: '', status: undefined, floor: '' });
    expect(api.get).toHaveBeenCalledWith('/apartments', { params: { page: 0, size: 20 } });
  });

  it('getApartment calls GET /apartments/{id}', async () => {
    api.get.mockResolvedValue({ data: residence.apartment });
    await expect(getApartment(1)).resolves.toEqual(residence.apartment);
    expect(api.get).toHaveBeenCalledWith('/apartments/1');
  });

  it('createApartment posts owners whitelist with exactly-one-primary shape and drops status/legacy/extra owner fields', async () => {
    api.post.mockResolvedValue({ data: residence.apartment, status: 201 });
    await createApartment({
      code: ' 1203 ',
      floor: '12',
      areaM2: '85.5',
      type: 'STANDARD',
      status: 'VACANT',
      apartmentNumber: '1203',
      owners: [
        {
          fullName: ' Nguyễn Văn A ',
          idNumber: '001085000001',
          phone: '0900000001',
          isPrimary: true,
          fromDate: '2024-02-01',
          residentId: 101,
          toDate: '2026-01-01',
          stray: 'drop',
        },
      ],
    });
    expect(api.post).toHaveBeenCalledWith('/apartments', residence.createApartmentRequest);
    expect(api.post.mock.calls[0][1]).not.toHaveProperty('status');
    expect(api.post.mock.calls[0][1].owners[0]).not.toHaveProperty('residentId');
    expect(api.post.mock.calls[0][1].owners[0]).not.toHaveProperty('toDate');
  });

  it('updateApartment PUTs exactly {code,floor,areaM2,type} to /apartments/{id} and never sends status or owners', async () => {
    api.put.mockResolvedValue({ data: residence.apartment });
    await updateApartment(1, { ...residence.createApartmentRequest, floor: '12', status: 'OCCUPIED', area: 'x' });
    expect(api.put).toHaveBeenCalledWith('/apartments/1', residence.updateApartmentRequest);
    expect(api.put.mock.calls[0][1]).not.toHaveProperty('status');
    expect(api.put.mock.calls[0][1]).not.toHaveProperty('owners');
  });

  it('listApartments drops sort fields outside code|floor|areaM2 and ignorecase on non-code', async () => {
    api.get.mockResolvedValue({ data: residence.apartmentPage });
    await listApartments({ page: 0, size: 20, sort: 'status,asc' });
    expect(api.get.mock.calls[0][1].params).not.toHaveProperty('sort');
    await listApartments({ page: 0, size: 20, sort: 'floor,asc,ignorecase' });
    expect(api.get.mock.calls[1][1].params).not.toHaveProperty('sort');
    await listApartments({ page: 0, size: 20, sort: 'code,asc,ignorecase' });
    expect(api.get.mock.calls[2][1].params.sort).toBe('code,asc,ignorecase');
  });

  it('deleteApartment calls DELETE /apartments/{id}', async () => {
    api.delete.mockResolvedValue({ data: undefined });
    await deleteApartment(1);
    expect(api.delete).toHaveBeenCalledWith('/apartments/1');
  });

  it('listApartmentFloors GETs /apartments/floors and maps plain number[] to finite Numbers', async () => {
    api.get.mockResolvedValue({ data: [1, 12] });
    await expect(listApartmentFloors()).resolves.toEqual([1, 12]);
    expect(api.get).toHaveBeenCalledWith('/apartments/floors');

    expect(normalizeApartmentFloors([1, '12', 3])).toEqual([1, 12, 3]);
    expect(normalizeApartmentFloors([{ floor: 1 }])).toEqual([]);
    expect(normalizeApartmentFloors({ floors: [2] })).toEqual([]);
    expect(normalizeApartmentFloors({ content: [5] })).toEqual([]);
    expect(normalizeApartmentFloors(undefined)).toEqual([]);
    expect(normalizeApartmentFloors([null, 1, false, '12'])).toEqual([1, 12]);
    expect(normalizeApartmentFloors([null, false, undefined, ''])).toEqual([]);
  });
});

describe('residenceApi apartment owners', () => {
  beforeEach(() => jest.clearAllMocks());

  it('listApartmentOwners GETs bare array with only current param when true', async () => {
    api.get.mockResolvedValue({ data: residence.apartmentOwners });
    await expect(listApartmentOwners(1, { current: true, page: 0, size: 20, sort: 'x' })).resolves.toEqual(
      residence.apartmentOwners,
    );
    expect(api.get).toHaveBeenCalledWith('/apartments/1/owners', {
      params: { current: true },
    });

    api.get.mockResolvedValue({ data: residence.apartmentOwners });
    await listApartmentOwners(1, { current: false, page: 0 });
    expect(api.get).toHaveBeenCalledWith('/apartments/1/owners', { params: {} });

    api.get.mockResolvedValue({ data: { content: [] } });
    await expect(listApartmentOwners(1, {})).resolves.toEqual([]);
  });

  it('createApartmentOwner posts whitelist without residentId/toDate (apartmentId path-only, whitespace -> null, isPrimary passthrough)', async () => {
    api.post.mockResolvedValue({ data: residence.apartmentOwner, status: 201 });
    await createApartmentOwner(1, {
      ...residence.createApartmentOwnerRequest,
      apartmentId: 999,
      residentId: '101',
      toDate: '2026-01-01',
      stray: 'drop',
    });
    expect(api.post).toHaveBeenCalledWith('/apartments/1/owners', residence.createApartmentOwnerRequest);
    expect(api.post.mock.calls[0][1]).not.toHaveProperty('apartmentId');
    expect(api.post.mock.calls[0][1]).not.toHaveProperty('residentId');
    expect(api.post.mock.calls[0][1]).not.toHaveProperty('toDate');

    api.post.mockResolvedValue({ data: residence.apartmentOwner, status: 201 });
    await createApartmentOwner(1, {
      fullName: ' B ',
      idNumber: '   ',
      phone: '  ',
      isPrimary: false,
      fromDate: '2026-01-01',
    });
    expect(api.post.mock.calls[1][1]).toEqual({
      fullName: 'B',
      idNumber: null,
      phone: null,
      isPrimary: false,
      fromDate: '2026-01-01',
    });

    await createApartmentOwner(1, { fullName: 'C', fromDate: '2026-01-01' });
    expect(api.post.mock.calls[2][1].isPrimary).toBeNull();
  });

  it('updateApartmentOwner PUTs whitelist with toDate and never sends apartmentId/residentId', async () => {
    api.put.mockResolvedValue({ data: residence.apartmentOwner });
    await updateApartmentOwner(501, {
      ...residence.updateApartmentOwnerRequest,
      apartmentId: 1,
      residentId: 101,
      stray: 'drop',
    });
    expect(api.put).toHaveBeenCalledWith('/apartment-owners/501', residence.updateApartmentOwnerRequest);
    expect(api.put.mock.calls[0][1]).not.toHaveProperty('apartmentId');
    expect(api.put.mock.calls[0][1]).not.toHaveProperty('residentId');
  });
});

describe('residenceApi Excel exports (M2-05/M2-13)', () => {
  beforeEach(() => jest.clearAllMocks());

  it('parseContentDispositionFilename handles UTF-8 encoded, quoted and bare filenames, strips paths and falls back', () => {
    expect(
      parseContentDispositionFilename(
        "attachment; filename*=UTF-8''can%20h%E1%BB%99.xlsx",
        'fallback.xlsx',
      ),
    ).toBe('can hộ.xlsx');
    expect(
      parseContentDispositionFilename('attachment; filename="my file.xlsx"', 'fallback.xlsx'),
    ).toBe('my file.xlsx');
    expect(
      parseContentDispositionFilename('attachment; filename=apartments.xlsx', 'fallback.xlsx'),
    ).toBe('apartments.xlsx');
    expect(
      parseContentDispositionFilename('attachment; filename="../evil/apartments.xlsx"', 'fallback.xlsx'),
    ).toBe('apartments.xlsx');
    expect(
      parseContentDispositionFilename('attachment; filename=C:\\exports\\residents.xlsx', 'fallback.xlsx'),
    ).toBe('residents.xlsx');
    expect(parseContentDispositionFilename(undefined, 'fallback.xlsx')).toBe('fallback.xlsx');
    expect(parseContentDispositionFilename('', 'fallback.xlsx')).toBe('fallback.xlsx');
    expect(parseContentDispositionFilename('attachment', 'fallback.xlsx')).toBe('fallback.xlsx');
    expect(parseContentDispositionFilename('attachment; filename=""', 'fallback.xlsx')).toBe('fallback.xlsx');
    expect(parseContentDispositionFilename('attachment; filename=', 'fallback.xlsx')).toBe('fallback.xlsx');
  });

  it('exportApartments GETs /apartments/export as blob with only set filters + format=xlsx (no page/size), filename from header', async () => {
    const blob = new Blob(['xlsx']);
    api.get.mockResolvedValue({
      data: blob,
      headers: { 'content-disposition': "attachment; filename*=UTF-8''can%20h%E1%BB%99.xlsx" },
    });

    await expect(
      exportApartments({ keyword: ' 1203 ', type: 'STANDARD', status: '', floor: 12, page: 3, size: 50, sort: 'code,asc' }),
    ).resolves.toEqual({ blob, filename: 'can hộ.xlsx' });

    expect(api.get).toHaveBeenCalledWith('/apartments/export', {
      params: { keyword: '1203', type: 'STANDARD', floor: 12, format: 'xlsx' },
      responseType: 'blob',
    });
    expect(api.get.mock.calls[0][1].params).not.toHaveProperty('page');
    expect(api.get.mock.calls[0][1].params).not.toHaveProperty('size');
  });

  it('exportApartments falls back to apartments.xlsx when the header is absent and reads a quoted filename', async () => {
    const blob = new Blob(['xlsx']);
    api.get.mockResolvedValue({ data: blob, headers: {} });
    await expect(exportApartments()).resolves.toEqual({ blob, filename: 'apartments.xlsx' });
    expect(api.get).toHaveBeenCalledWith('/apartments/export', {
      params: { format: 'xlsx' },
      responseType: 'blob',
    });

    api.get.mockResolvedValue({
      data: blob,
      headers: { 'content-disposition': 'attachment; filename="apartments 2026.xlsx"' },
    });
    await expect(exportApartments({ status: 'OCCUPIED' })).resolves.toEqual({
      blob,
      filename: 'apartments 2026.xlsx',
    });
  });

  it('exportResidents GETs /residents/export as blob with only set filters + format=xlsx (no page/size), filename from header', async () => {
    const blob = new Blob(['xlsx']);
    api.get.mockResolvedValue({
      data: blob,
      headers: { 'content-disposition': 'attachment; filename="residents.xlsx"' },
    });

    await expect(
      exportResidents({ keyword: ' An ', householdId: 12, status: 'ACTIVE', residenceType: '', page: 2, size: 10 }),
    ).resolves.toEqual({ blob, filename: 'residents.xlsx' });

    expect(api.get).toHaveBeenCalledWith('/residents/export', {
      params: { keyword: 'An', householdId: 12, status: 'ACTIVE', format: 'xlsx' },
      responseType: 'blob',
    });
    expect(api.get.mock.calls[0][1].params).not.toHaveProperty('page');
    expect(api.get.mock.calls[0][1].params).not.toHaveProperty('size');
  });

  it('exportResidents falls back to residents.xlsx when the header is absent', async () => {
    const blob = new Blob(['xlsx']);
    api.get.mockResolvedValue({ data: blob });
    await expect(exportResidents({ residenceType: 'PERMANENT' })).resolves.toEqual({
      blob,
      filename: 'residents.xlsx',
    });
  });

  it('parseExportError reads a JSON error delivered as a Blob', async () => {
    const error = {
      response: {
        status: 409,
        data: new Blob([JSON.stringify({ code: 'CONFLICT', message: 'Export conflict' })], {
          type: 'application/json',
        }),
      },
    };
    await expect(parseExportError(error)).resolves.toEqual(
      expect.objectContaining({ status: 409, code: 'CONFLICT', message: 'Export conflict' }),
    );
  });

  it('parseExportError delegates non-Blob errors to parseApiError', async () => {
    const error = {
      response: { status: 403, data: { code: 'FORBIDDEN', message: 'Not allowed' } },
    };
    await expect(parseExportError(error)).resolves.toEqual(
      expect.objectContaining({ status: 403, code: 'FORBIDDEN', message: 'Not allowed' }),
    );
  });

  it('parseExportError falls back on malformed Blob text and never throws', async () => {
    const malformed = {
      message: '',
      response: { status: 500, data: new Blob(['not json{'], { type: 'application/json' }) },
    };
    await expect(parseExportError(malformed)).resolves.toEqual(
      expect.objectContaining({ status: 500, message: 'Đã xảy ra lỗi không mong muốn.' }),
    );
    await expect(parseExportError(null)).resolves.toEqual(
      expect.objectContaining({ message: 'Đã xảy ra lỗi không mong muốn.' }),
    );
    await expect(parseExportError(undefined)).resolves.toEqual(
      expect.objectContaining({ message: 'Đã xảy ra lỗi không mong muốn.' }),
    );
    await expect(
      parseExportError({ response: { status: 500, data: new Blob(['x']) }, message: '' }),
    ).resolves.toEqual(expect.objectContaining({ message: 'Đã xảy ra lỗi không mong muốn.' }));
  });
});

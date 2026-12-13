import api from 'services/apiConfig';
import { residence } from 'test/fixtures';
import {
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
} from './residenceApi';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn(), put: jest.fn() },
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

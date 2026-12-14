import React from 'react';
import { act, renderHook, waitFor } from '@testing-library/react';
import { QueryClientProvider } from '@tanstack/react-query';
import { createTestQueryClient } from 'test/renderWithProviders';
import { adminKeys } from 'services/adminKeys';
import {
  createHousehold,
  createResidenceChange,
  createResident,
  createTempAbsence,
  createTempResidence,
  listHouseholds,
  listResidents,
  listTempAbsences,
  listTempResidences,
  moveOutHousehold,
  updateHousehold,
  updateResident,
} from 'services/residenceApi';
import {
  useHouseholdsQuery,
  useResidenceMutations,
  useResidentsQuery,
  useTempAbsencesQuery,
  useTempResidencesQuery,
} from './useAdminResidence';

jest.mock('services/residenceApi', () => ({
  __esModule: true,
  listHouseholds: jest.fn(),
  getHousehold: jest.fn(),
  createHousehold: jest.fn(),
  updateHousehold: jest.fn(),
  moveOutHousehold: jest.fn(),
  listResidents: jest.fn(),
  getResident: jest.fn(),
  createResident: jest.fn(),
  updateResident: jest.fn(),
  listResidenceChanges: jest.fn(),
  createResidenceChange: jest.fn(),
  listTempResidences: jest.fn(),
  createTempResidence: jest.fn(),
  listTempAbsences: jest.fn(),
  createTempAbsence: jest.fn(),
}));

function renderHookWithClient(callback, queryClient) {
  return renderHook(callback, {
    wrapper: ({ children }) => (
      <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
    ),
  });
}

describe('useResidenceMutations', () => {
  let queryClient;
  beforeEach(() => {
    jest.clearAllMocks();
    queryClient = createTestQueryClient();
  });

  const cases = [
    {
      name: 'createHousehold',
      fn: createHousehold,
      args: { apartmentId: 1 },
      calledWith: [{ apartmentId: 1 }],
      roots: [adminKeys.households.root, adminKeys.residents.root, adminKeys.apartments.root],
    },
    {
      name: 'updateHousehold',
      fn: updateHousehold,
      args: { id: 12, payload: { apartmentId: 2 } },
      calledWith: [12, { apartmentId: 2 }],
      roots: [adminKeys.households.root],
    },
    {
      name: 'moveOutHousehold',
      fn: moveOutHousehold,
      args: { id: 12, payload: { moveOutDate: '2026-06-30' } },
      calledWith: [12, { moveOutDate: '2026-06-30' }],
      roots: [adminKeys.households.root, adminKeys.residents.root, adminKeys.apartments.root],
    },
    {
      name: 'createResident',
      fn: createResident,
      args: { householdId: 12, payload: { fullName: 'B' } },
      calledWith: [12, { fullName: 'B' }],
      roots: [adminKeys.residents.root, adminKeys.households.root],
    },
    {
      name: 'updateResident',
      fn: updateResident,
      args: { id: 101, payload: { fullName: 'B' } },
      calledWith: [101, { fullName: 'B' }],
      roots: [adminKeys.residents.root, adminKeys.households.root],
    },
    {
      name: 'createChange',
      fn: createResidenceChange,
      args: { residentId: 101, payload: { type: 'DEATH' } },
      calledWith: [101, { type: 'DEATH' }],
      roots: [adminKeys.residents.root, adminKeys.households.root, adminKeys.apartments.root],
    },
    {
      name: 'createTempResidence',
      fn: createTempResidence,
      args: { residentId: 101 },
      calledWith: [{ residentId: 101 }],
      roots: [adminKeys.tempResidences.root],
    },
    {
      name: 'createTempAbsence',
      fn: createTempAbsence,
      args: { residentId: 101 },
      calledWith: [{ residentId: 101 }],
      roots: [adminKeys.tempAbsences.root],
    },
  ];

  it.each(cases)('$name calls the service and invalidates the resource root(s)', async ({ name, fn, args, calledWith, roots }) => {
    fn.mockResolvedValue({ ok: true });
    const invalidate = jest.spyOn(queryClient, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = renderHookWithClient(() => useResidenceMutations(), queryClient);

    await act(async () => {
      await result.current[name].mutateAsync(args);
    });

    expect(fn).toHaveBeenCalledTimes(1);
    expect(fn.mock.calls[0].slice(0, calledWith.length)).toEqual(calledWith);
    roots.forEach((root) => {
      expect(invalidate).toHaveBeenCalledWith({ queryKey: root });
    });
  });

  it('does not invalidate when a mutation fails', async () => {
    const error = new Error('nope');
    updateResident.mockRejectedValueOnce(error);
    const invalidate = jest.spyOn(queryClient, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = renderHookWithClient(() => useResidenceMutations(), queryClient);

    let rejected;
    await act(async () => {
      rejected = await result.current.updateResident
        .mutateAsync({ id: 101, payload: {} })
        .catch((err) => err);
    });

    expect(rejected).toBe(error);
    expect(invalidate).not.toHaveBeenCalled();
  });

});

describe('residence list query hooks', () => {
  let queryClient;
  beforeEach(() => {
    jest.clearAllMocks();
    queryClient = createTestQueryClient();
  });

  it('useHouseholdsQuery calls listHouseholds with params and exposes the page', async () => {
    const params = { keyword: '1203', apartmentId: 1, page: 0, size: 20, sort: 'moveInDate,desc' };
    const page = { content: [{ id: 12 }], page: 0, size: 20, totalElements: 1, totalPages: 1 };
    listHouseholds.mockResolvedValue(page);
    const { result } = renderHookWithClient(() => useHouseholdsQuery(params), queryClient);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listHouseholds).toHaveBeenCalledWith(params);
    expect(result.current.data).toEqual(page);
    expect(queryClient.getQueryData(adminKeys.households.list(params))).toEqual(page);
  });

  it('useResidentsQuery calls listResidents with params and exposes the page', async () => {
    const params = { keyword: 'An', householdId: 12, status: 'ACTIVE', residenceType: 'PERMANENT', page: 0, size: 20 };
    const page = { content: [{ id: 101 }], page: 0, size: 20, totalElements: 1, totalPages: 1 };
    listResidents.mockResolvedValue(page);
    const { result } = renderHookWithClient(() => useResidentsQuery(params), queryClient);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listResidents).toHaveBeenCalledWith(params);
    expect(result.current.data).toEqual(page);
    expect(queryClient.getQueryData(adminKeys.residents.list(params))).toEqual(page);
  });

  it('useTempResidencesQuery calls listTempResidences with params and exposes the page', async () => {
    const params = { residentId: 101, page: 0, size: 20 };
    const page = { content: [{ id: 21 }], page: 0, size: 20, totalElements: 1, totalPages: 1 };
    listTempResidences.mockResolvedValue(page);
    const { result } = renderHookWithClient(() => useTempResidencesQuery(params), queryClient);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listTempResidences).toHaveBeenCalledWith(params);
    expect(result.current.data).toEqual(page);
    expect(queryClient.getQueryData(adminKeys.tempResidences.list(params))).toEqual(page);
  });

  it('useTempAbsencesQuery calls listTempAbsences with params and exposes the page', async () => {
    const params = { residentId: 101, page: 0, size: 20 };
    const page = { content: [{ id: 31 }], page: 0, size: 20, totalElements: 1, totalPages: 1 };
    listTempAbsences.mockResolvedValue(page);
    const { result } = renderHookWithClient(() => useTempAbsencesQuery(params), queryClient);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listTempAbsences).toHaveBeenCalledWith(params);
    expect(result.current.data).toEqual(page);
    expect(queryClient.getQueryData(adminKeys.tempAbsences.list(params))).toEqual(page);
  });

  it('useHouseholdsQuery exposes the query error without retrying', async () => {
    const error = new Error('boom');
    listHouseholds.mockRejectedValue(error);
    const { result } = renderHookWithClient(() => useHouseholdsQuery({ page: 0 }), queryClient);
    await waitFor(() => expect(result.current.isError).toBe(true));
    expect(result.current.error).toBe(error);
    expect(listHouseholds).toHaveBeenCalledTimes(1);
  });
});

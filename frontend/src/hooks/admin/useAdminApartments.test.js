/*
 * Tests for `useAdminApartments` on the residence transport (M2-01..M2-04,
 * M2-16/M2-17). update takes {id, payload} like useAdminUsers.
 */
import React from 'react';
import { act, renderHook, waitFor } from '@testing-library/react';
import { QueryClientProvider } from '@tanstack/react-query';
import { createTestQueryClient } from 'test/renderWithProviders';
import { adminKeys } from 'services/adminKeys';
import {
  createApartment,
  createApartmentOwner,
  deleteApartment,
  listApartmentFloors,
  listApartmentOwners,
  listApartments,
  updateApartment,
  updateApartmentOwner,
} from 'services/residenceApi';
import {
  useApartmentFloorsQuery,
  useApartmentMutations,
  useApartmentOwnerMutations,
  useApartmentOwnersQuery,
  useApartmentsQuery,
} from './useAdminApartments';

jest.mock('services/residenceApi', () => ({
  __esModule: true,
  listApartments: jest.fn(),
  getApartment: jest.fn(),
  createApartment: jest.fn(),
  updateApartment: jest.fn(),
  deleteApartment: jest.fn(),
  listApartmentFloors: jest.fn(),
  listApartmentOwners: jest.fn(),
  createApartmentOwner: jest.fn(),
  updateApartmentOwner: jest.fn(),
}));

function renderHookWithClient(callback, queryClient) {
  return renderHook(callback, { wrapper: ({ children }) => (
    <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  ) });
}

describe('useApartmentsQuery', () => {
  let queryClient;
  beforeEach(() => { jest.clearAllMocks(); queryClient = createTestQueryClient(); });

  it('calls listApartments with the exact params and exposes the page', async () => {
    const params = { keyword: '1203', type: 'STANDARD', status: 'OCCUPIED', floor: 12, page: 0, size: 20 };
    const page = { content: [{ id: 1 }], page: 0, size: 20, totalElements: 1, totalPages: 1 };
    listApartments.mockResolvedValue(page);
    const { result } = renderHookWithClient(() => useApartmentsQuery(params), queryClient);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listApartments).toHaveBeenCalledWith(params);
    expect(result.current.data).toEqual(page);
    expect(queryClient.getQueryData(adminKeys.apartments.list(params))).toEqual(page);
  });

  it('exposes the query error without retrying', async () => {
    const error = new Error('boom');
    listApartments.mockRejectedValue(error);
    const { result } = renderHookWithClient(() => useApartmentsQuery({ status: 'OCCUPIED' }), queryClient);
    await waitFor(() => expect(result.current.isError).toBe(true));
    expect(result.current.error).toBe(error);
    expect(listApartments).toHaveBeenCalledTimes(1);
  });
});

describe('useApartmentFloorsQuery', () => {
  it('calls listApartmentFloors and caches under the floors key', async () => {
    jest.clearAllMocks();
    const queryClient = createTestQueryClient();
    listApartmentFloors.mockResolvedValue([1, 12]);
    const { result } = renderHookWithClient(() => useApartmentFloorsQuery(), queryClient);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listApartmentFloors).toHaveBeenCalledTimes(1);
    expect(result.current.data).toEqual([1, 12]);
    expect(queryClient.getQueryData(adminKeys.apartments.floors)).toEqual([1, 12]);
  });
});

describe('useApartmentMutations', () => {
  let queryClient;
  beforeEach(() => { jest.clearAllMocks(); queryClient = createTestQueryClient(); });

  const payload = { code: '1203', floor: 12, areaM2: 85.5, type: 'STANDARD' };
  const cases = [
    { name: 'create', fn: createApartment, args: payload, calledWith: [payload] },
    { name: 'update', fn: updateApartment, args: { id: 9, payload }, calledWith: [9, payload] },
    { name: 'remove', fn: deleteApartment, args: 9, calledWith: [9] },
  ];

  it.each(cases)('$name calls the service and invalidates the apartments root', async ({ name, fn, args, calledWith }) => {
    fn.mockResolvedValue({ ok: true });
    const invalidate = jest.spyOn(queryClient, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = renderHookWithClient(() => useApartmentMutations(), queryClient);
    await act(async () => { await result.current[name].mutateAsync(args); });
    expect(fn).toHaveBeenCalledTimes(1);
    expect(fn.mock.calls[0].slice(0, calledWith.length)).toEqual(calledWith);
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.apartments.root });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.reports.root });
  });

  it('does not invalidate when a mutation fails', async () => {
    const error = new Error('forbidden');
    deleteApartment.mockRejectedValueOnce(error);
    const invalidate = jest.spyOn(queryClient, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = renderHookWithClient(() => useApartmentMutations(), queryClient);
    let rejected;
    await act(async () => { rejected = await result.current.remove.mutateAsync(9).catch((e) => e); });
    expect(rejected).toBe(error);
    expect(invalidate).not.toHaveBeenCalled();
  });
});

describe('apartment owners hooks', () => {
  let queryClient;
  beforeEach(() => { jest.clearAllMocks(); queryClient = createTestQueryClient(); });

  it('useApartmentOwnersQuery calls listApartmentOwners with apartmentId+params and caches bare array under owners key', async () => {
    const params = { current: true };
    const owners = [{ id: 501 }];
    listApartmentOwners.mockResolvedValue(owners);
    const { result } = renderHookWithClient(() => useApartmentOwnersQuery(1, params), queryClient);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listApartmentOwners).toHaveBeenCalledWith(1, params);
    expect(queryClient.getQueryData(adminKeys.apartments.owners(1, params))).toEqual(owners);
    // page/size/sort are dropped from the key
    expect(adminKeys.apartments.owners(1, { current: true, page: 3, size: 5, sort: 'x' })).toEqual(
      adminKeys.apartments.owners(1, { current: true }),
    );
  });

  it('useApartmentOwnersQuery is disabled without an apartmentId', async () => {
    const { result } = renderHookWithClient(() => useApartmentOwnersQuery(undefined, {}), queryClient);
    expect(result.current.fetchStatus).toBe('idle');
    expect(listApartmentOwners).not.toHaveBeenCalled();
  });

  const ownerPayload = { fullName: 'A', fromDate: '2024-02-01', isPrimary: true };

  it('owner create calls createApartmentOwner(apartmentId, payload) and invalidates apartments root', async () => {
    createApartmentOwner.mockResolvedValue({ ok: true });
    const invalidate = jest.spyOn(queryClient, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = renderHookWithClient(() => useApartmentOwnerMutations(), queryClient);
    await act(async () => { await result.current.create.mutateAsync({ apartmentId: 1, payload: ownerPayload }); });
    expect(createApartmentOwner).toHaveBeenCalledWith(1, ownerPayload);
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.apartments.root });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.reports.root });
  });

  it('owner update calls updateApartmentOwner(id, payload) and invalidates apartments root', async () => {
    updateApartmentOwner.mockResolvedValue({ ok: true });
    const invalidate = jest.spyOn(queryClient, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = renderHookWithClient(() => useApartmentOwnerMutations(), queryClient);
    await act(async () => { await result.current.update.mutateAsync({ id: 501, payload: ownerPayload }); });
    expect(updateApartmentOwner).toHaveBeenCalledWith(501, ownerPayload);
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.apartments.root });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.reports.root });
  });
});

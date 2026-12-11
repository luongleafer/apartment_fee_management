/*
 * Characterization tests for `useAdminApartments`. The legacy
 * `/apartments/list`, `/apartments/filter` and `/admin/apartment-list/*`
 * transport is migrating in M2 (see `frontend/src/hooks/AGENTS.md`).
 * `update` takes the payload including `id` (`apartmentsApi.update(payload)`),
 * unlike the users/bills hooks which take `{ id, payload }`.
 */
import React from 'react';
import { act, renderHook, waitFor } from '@testing-library/react';
import { QueryClientProvider } from '@tanstack/react-query';
import { createTestQueryClient } from 'test/renderWithProviders';
import { adminKeys } from 'services/adminKeys';
import { apartmentsApi } from 'services/adminApi';
import { useApartmentsQuery, useApartmentMutations } from './useAdminApartments';

jest.mock('services/adminApi', () => {
  const resource = () => ({
    list: jest.fn(),
    view: jest.fn(),
    editDetail: jest.fn(),
    create: jest.fn(),
    update: jest.fn(),
    remove: jest.fn(),
    activate: jest.fn(),
    deactivate: jest.fn(),
    batchActivate: jest.fn(),
    batchDelete: jest.fn(),
    notify: jest.fn(),
    confirmPayment: jest.fn(),
    batchUpdateStatus: jest.fn(),
    viewResidents: jest.fn(),
    exportFile: jest.fn(),
  });

  return {
    __esModule: true,
    usersApi: resource(),
    billsApi: resource(),
    apartmentsApi: resource(),
  };
});

function renderHookWithClient(callback, queryClient) {
  return renderHook(callback, {
    wrapper: ({ children }) => (
      <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
    ),
  });
}

describe('useApartmentsQuery', () => {
  let queryClient;

  beforeEach(() => {
    jest.clearAllMocks();
    queryClient = createTestQueryClient();
  });

  it('calls apartmentsApi.list with the exact filters and exposes the result', async () => {
    const filters = { status: 'OCCUPIED', floor: 3 };
    const apartments = [{ id: 1 }, { id: 2 }];
    apartmentsApi.list.mockResolvedValue(apartments);

    const { result } = renderHookWithClient(
      () => useApartmentsQuery(filters),
      queryClient,
    );

    await waitFor(() => expect(result.current.isSuccess).toBe(true));

    expect(apartmentsApi.list).toHaveBeenCalledWith(filters);
    expect(result.current.data).toEqual(apartments);
    expect(
      queryClient.getQueryData(adminKeys.apartments.list(filters)),
    ).toEqual(apartments);
  });

  it('exposes the query error without retrying', async () => {
    const error = new Error('boom');
    apartmentsApi.list.mockRejectedValue(error);

    const { result } = renderHookWithClient(
      () => useApartmentsQuery({ status: 'OCCUPIED' }),
      queryClient,
    );

    await waitFor(() => expect(result.current.isError).toBe(true));

    expect(result.current.error).toBe(error);
    expect(apartmentsApi.list).toHaveBeenCalledTimes(1);
  });
});

describe('useApartmentMutations', () => {
  let queryClient;

  beforeEach(() => {
    jest.clearAllMocks();
    queryClient = createTestQueryClient();
  });

  const invalidationCases = [
    {
      name: 'create',
      args: { apartmentName: 'A-101' },
      calledWith: [{ apartmentName: 'A-101' }],
    },
    {
      // apartmentsApi.update takes one argument that carries the id.
      name: 'update',
      args: { id: 9, apartmentName: 'A-101' },
      calledWith: [{ id: 9, apartmentName: 'A-101' }],
    },
    { name: 'remove', args: 9, calledWith: [9] },
    {
      name: 'batchUpdateStatus',
      args: { ids: [1, 2], status: 'OCCUPIED' },
      calledWith: [{ ids: [1, 2], status: 'OCCUPIED' }],
    },
  ];

  it.each(invalidationCases)(
    '$name calls the service and invalidates the apartments root',
    async ({ name, args, calledWith }) => {
      apartmentsApi[name].mockResolvedValue({ ok: true });
      const invalidate = jest
        .spyOn(queryClient, 'invalidateQueries')
        .mockResolvedValue(undefined);
      const { result } = renderHookWithClient(
        () => useApartmentMutations(),
        queryClient,
      );

      await act(async () => {
        await result.current[name].mutateAsync(args);
      });

      // TanStack Query v5 appends a context argument after the variables.
      expect(apartmentsApi[name]).toHaveBeenCalledTimes(1);
      expect(
        apartmentsApi[name].mock.calls[0].slice(0, calledWith.length),
      ).toEqual(calledWith);
      expect(invalidate).toHaveBeenCalledWith({
        queryKey: adminKeys.apartments.root,
      });
    },
  );

  it('does not invalidate when a mutation fails', async () => {
    const error = new Error('forbidden');
    apartmentsApi.remove.mockRejectedValueOnce(error);
    const invalidate = jest
      .spyOn(queryClient, 'invalidateQueries')
      .mockResolvedValue(undefined);
    const { result } = renderHookWithClient(
      () => useApartmentMutations(),
      queryClient,
    );

    let rejected;
    await act(async () => {
      rejected = await result.current.remove.mutateAsync(9).catch((err) => err);
    });

    expect(rejected).toBe(error);
    expect(apartmentsApi.remove).toHaveBeenCalledTimes(1);
    expect(apartmentsApi.remove.mock.calls[0][0]).toBe(9);
    expect(invalidate).not.toHaveBeenCalled();
  });
});

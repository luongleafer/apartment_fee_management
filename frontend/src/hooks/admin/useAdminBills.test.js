/*
 * Characterization tests for `useAdminBills`. The legacy `/admin/bills/*`
 * transport is migrating in M4 (see `frontend/src/hooks/AGENTS.md`).
 * `remove`, `confirmPayment` and `batchUpdateStatus` are removal-slated
 * (M4-14, M2-02); these tests pin today's behavior, invalidation included.
 */
import React from 'react';
import { act, renderHook, waitFor } from '@testing-library/react';
import { QueryClientProvider } from '@tanstack/react-query';
import { createTestQueryClient } from 'test/renderWithProviders';
import { adminKeys } from 'services/adminKeys';
import { billsApi } from 'services/adminApi';
import { useBillsQuery, useBillMutations } from './useAdminBills';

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

describe('useBillsQuery', () => {
  let queryClient;

  beforeEach(() => {
    jest.clearAllMocks();
    queryClient = createTestQueryClient();
  });

  it('calls billsApi.list with the exact filters and exposes the result', async () => {
    const filters = { status: 'UNPAID', month: '2026-11' };
    const bills = [{ id: 1 }, { id: 2 }];
    billsApi.list.mockResolvedValue(bills);

    const { result } = renderHookWithClient(
      () => useBillsQuery(filters),
      queryClient,
    );

    await waitFor(() => expect(result.current.isSuccess).toBe(true));

    expect(billsApi.list).toHaveBeenCalledWith(filters);
    expect(result.current.data).toEqual(bills);
    expect(queryClient.getQueryData(adminKeys.bills.list(filters))).toEqual(
      bills,
    );
  });

  it('exposes the query error without retrying', async () => {
    const error = new Error('boom');
    billsApi.list.mockRejectedValue(error);

    const { result } = renderHookWithClient(
      () => useBillsQuery({ status: 'UNPAID' }),
      queryClient,
    );

    await waitFor(() => expect(result.current.isError).toBe(true));

    expect(result.current.error).toBe(error);
    expect(billsApi.list).toHaveBeenCalledTimes(1);
  });
});

describe('useBillMutations', () => {
  let queryClient;

  beforeEach(() => {
    jest.clearAllMocks();
    queryClient = createTestQueryClient();
  });

  const invalidationCases = [
    { name: 'create', args: { amount: 1000 }, calledWith: [{ amount: 1000 }] },
    {
      name: 'update',
      args: { id: 4, payload: { amount: 2000 } },
      calledWith: [4, { amount: 2000 }],
    },
    { name: 'remove', args: 4, calledWith: [4] },
    { name: 'confirmPayment', args: 4, calledWith: [4] },
    {
      name: 'batchUpdateStatus',
      args: { ids: [1, 2], status: 'PAID' },
      calledWith: [{ ids: [1, 2], status: 'PAID' }],
    },
  ];

  it.each(invalidationCases)(
    '$name calls the service and invalidates the bills root',
    async ({ name, args, calledWith }) => {
      billsApi[name].mockResolvedValue({ ok: true });
      const invalidate = jest
        .spyOn(queryClient, 'invalidateQueries')
        .mockResolvedValue(undefined);
      const { result } = renderHookWithClient(
        () => useBillMutations(),
        queryClient,
      );

      await act(async () => {
        await result.current[name].mutateAsync(args);
      });

      // TanStack Query v5 appends a context argument after the variables.
      expect(billsApi[name]).toHaveBeenCalledTimes(1);
      expect(billsApi[name].mock.calls[0].slice(0, calledWith.length)).toEqual(
        calledWith,
      );
      expect(invalidate).toHaveBeenCalledWith({
        queryKey: adminKeys.bills.root,
      });
    },
  );

  it('does not invalidate when a mutation fails', async () => {
    const error = new Error('forbidden');
    billsApi.confirmPayment.mockRejectedValueOnce(error);
    const invalidate = jest
      .spyOn(queryClient, 'invalidateQueries')
      .mockResolvedValue(undefined);
    const { result } = renderHookWithClient(
      () => useBillMutations(),
      queryClient,
    );

    let rejected;
    await act(async () => {
      rejected = await result.current.confirmPayment
        .mutateAsync(9)
        .catch((err) => err);
    });

    expect(rejected).toBe(error);
    expect(billsApi.confirmPayment).toHaveBeenCalledTimes(1);
    expect(billsApi.confirmPayment.mock.calls[0][0]).toBe(9);
    expect(invalidate).not.toHaveBeenCalled();
  });
});

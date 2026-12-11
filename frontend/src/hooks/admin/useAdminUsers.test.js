/*
 * Characterization tests for `useAdminUsers`. The hook and the legacy
 * `/admin/users/*` transport it wraps are being migrated in M1 (see
 * `frontend/src/hooks/AGENTS.md`, `frontend/src/services/AGENTS.md`).
 * `notify` is removal-slated (M5-02) and deliberately does not invalidate.
 */
import React from 'react';
import { act, renderHook, waitFor } from '@testing-library/react';
import { QueryClientProvider } from '@tanstack/react-query';
import { createTestQueryClient } from 'test/renderWithProviders';
import { adminKeys } from 'services/adminKeys';
import { usersApi } from 'services/adminApi';
import { useUsersQuery, useUserMutations } from './useAdminUsers';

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

describe('useUsersQuery', () => {
  let queryClient;

  beforeEach(() => {
    jest.clearAllMocks();
    queryClient = createTestQueryClient();
  });

  it('calls usersApi.list with the exact filters and exposes the result', async () => {
    const filters = { keyword: 'an', role: 'RESIDENT' };
    const residents = [{ id: 1 }, { id: 2 }];
    usersApi.list.mockResolvedValue(residents);

    const { result } = renderHookWithClient(
      () => useUsersQuery(filters),
      queryClient,
    );

    await waitFor(() => expect(result.current.isSuccess).toBe(true));

    expect(usersApi.list).toHaveBeenCalledWith(filters);
    expect(result.current.data).toEqual(residents);
    expect(queryClient.getQueryData(adminKeys.users.list(filters))).toEqual(
      residents,
    );
  });

  it('exposes the query error without retrying', async () => {
    const error = new Error('boom');
    usersApi.list.mockRejectedValue(error);

    const { result } = renderHookWithClient(
      () => useUsersQuery({ keyword: 'an' }),
      queryClient,
    );

    await waitFor(() => expect(result.current.isError).toBe(true));

    expect(result.current.error).toBe(error);
    expect(usersApi.list).toHaveBeenCalledTimes(1);
  });
});

describe('useUserMutations', () => {
  let queryClient;

  beforeEach(() => {
    jest.clearAllMocks();
    queryClient = createTestQueryClient();
  });

  const invalidationCases = [
    { name: 'create', args: { fullName: 'An' }, calledWith: [{ fullName: 'An' }] },
    {
      name: 'update',
      args: { id: 4, payload: { fullName: 'An' } },
      calledWith: [4, { fullName: 'An' }],
    },
    { name: 'remove', args: 4, calledWith: [4] },
    { name: 'activate', args: 4, calledWith: [4] },
    { name: 'deactivate', args: 4, calledWith: [4] },
    { name: 'batchActivate', args: [1, 2], calledWith: [[1, 2]] },
    { name: 'batchDelete', args: [1, 2], calledWith: [[1, 2]] },
  ];

  it.each(invalidationCases)(
    '$name calls the service and invalidates the users root',
    async ({ name, args, calledWith }) => {
      usersApi[name].mockResolvedValue({ ok: true });
      const invalidate = jest
        .spyOn(queryClient, 'invalidateQueries')
        .mockResolvedValue(undefined);
      const { result } = renderHookWithClient(
        () => useUserMutations(),
        queryClient,
      );

      await act(async () => {
        await result.current[name].mutateAsync(args);
      });

      // TanStack Query v5 appends a context argument after the variables.
      expect(usersApi[name]).toHaveBeenCalledTimes(1);
      expect(usersApi[name].mock.calls[0].slice(0, calledWith.length)).toEqual(
        calledWith,
      );
      expect(invalidate).toHaveBeenCalledWith({
        queryKey: adminKeys.users.root,
      });
    },
  );

  it('does not invalidate when a mutation fails', async () => {
    const error = new Error('forbidden');
    usersApi.remove.mockRejectedValueOnce(error);
    const invalidate = jest
      .spyOn(queryClient, 'invalidateQueries')
      .mockResolvedValue(undefined);
    const { result } = renderHookWithClient(
      () => useUserMutations(),
      queryClient,
    );

    let rejected;
    await act(async () => {
      rejected = await result.current.remove.mutateAsync(9).catch((err) => err);
    });

    expect(rejected).toBe(error);
    expect(usersApi.remove).toHaveBeenCalledTimes(1);
    expect(usersApi.remove.mock.calls[0][0]).toBe(9);
    expect(invalidate).not.toHaveBeenCalled();
  });

  it('sends notify without invalidating (removal-slated, M5-02)', async () => {
    usersApi.notify.mockResolvedValue({ ok: true });
    const invalidate = jest
      .spyOn(queryClient, 'invalidateQueries')
      .mockResolvedValue(undefined);
    const { result } = renderHookWithClient(
      () => useUserMutations(),
      queryClient,
    );

    await act(async () => {
      await result.current.notify.mutateAsync({ ids: [1, 2], message: 'hello' });
    });

    expect(usersApi.notify).toHaveBeenCalledTimes(1);
    expect(usersApi.notify.mock.calls[0][0]).toEqual({
      ids: [1, 2],
      message: 'hello',
    });
    expect(invalidate).not.toHaveBeenCalled();
  });
});

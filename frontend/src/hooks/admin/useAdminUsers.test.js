import React from 'react';
import { act, renderHook, waitFor } from '@testing-library/react';
import { QueryClientProvider } from '@tanstack/react-query';
import { createTestQueryClient } from 'test/renderWithProviders';
import { adminKeys } from 'services/adminKeys';
import {
  changeAdminUserRole,
  changeAdminUserStatus,
  createAdminUser,
  getAdminUser,
  listAdminUsers,
  resetAdminUserPassword,
  updateAdminUser,
} from 'services/identityApi';
import { useUserMutations, useUsersQuery } from './useAdminUsers';

jest.mock('services/identityApi', () => ({
  __esModule: true,
  getMe: jest.fn(),
  listAdminUsers: jest.fn(),
  getAdminUser: jest.fn(),
  createAdminUser: jest.fn(),
  updateAdminUser: jest.fn(),
  changeAdminUserRole: jest.fn(),
  changeAdminUserStatus: jest.fn(),
  resetAdminUserPassword: jest.fn(),
  validateNewPassword: (pw) => (pw && pw.length >= 8 ? null : 'weak'),
}));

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

  it('passes list params through to listAdminUsers and exposes the normalized page', async () => {
    const params = { keyword: 'an', role: 'ACCOUNTANT', status: '', page: 1, size: 20, sort: 'createdAt,desc' };
    const page = { content: [{ id: 3 }], page: 1, size: 20, totalElements: 21, totalPages: 2 };
    listAdminUsers.mockResolvedValue(page);

    const { result } = renderHookWithClient(() => useUsersQuery(params), queryClient);

    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listAdminUsers).toHaveBeenCalledWith(params);
    expect(result.current.data).toEqual(page);
    expect(queryClient.getQueryData(adminKeys.users.list(params))).toEqual(page);
  });

  it('exposes the query error without retrying', async () => {
    const error = new Error('boom');
    listAdminUsers.mockRejectedValue(error);
    const { result } = renderHookWithClient(
      () => useUsersQuery({ keyword: 'an', page: 0 }),
      queryClient,
    );
    await waitFor(() => expect(result.current.isError).toBe(true));
    expect(result.current.error).toBe(error);
    expect(listAdminUsers).toHaveBeenCalledTimes(1);
  });
});

describe('useUserMutations', () => {
  let queryClient;
  beforeEach(() => {
    jest.clearAllMocks();
    queryClient = createTestQueryClient();
  });

  const cases = [
    { name: 'create', fn: createAdminUser, args: { username: 'a' }, calledWith: [{ username: 'a' }] },
    { name: 'update', fn: updateAdminUser, args: { id: 4, payload: { fullName: 'An' } }, calledWith: [4, { fullName: 'An' }] },
    { name: 'changeRole', fn: changeAdminUserRole, args: { id: 4, role: 'STAFF' }, calledWith: [4, { role: 'STAFF' }] },
    { name: 'changeStatus', fn: changeAdminUserStatus, args: { id: 4, status: 'LOCKED' }, calledWith: [4, { status: 'LOCKED' }] },
    { name: 'resetPassword', fn: resetAdminUserPassword, args: { id: 4 }, calledWith: [4] },
    { name: 'resetPassword', fn: resetAdminUserPassword, args: { id: 4, temporaryPassword: 'newpass123' }, calledWith: [4, 'newpass123'] },
    { name: 'resetPassword', fn: resetAdminUserPassword, args: { id: 4, payload: { temporaryPassword: 'newpass123' } }, calledWith: [4, { temporaryPassword: 'newpass123' }] },
  ];

  it.each(cases)('$name calls the service and invalidates the users root', async ({ name, fn, args, calledWith }) => {
    fn.mockResolvedValue({ ok: true });
    const invalidate = jest.spyOn(queryClient, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = renderHookWithClient(() => useUserMutations(), queryClient);

    await act(async () => {
      await result.current[name].mutateAsync(args);
    });

    expect(fn).toHaveBeenCalledTimes(1);
    expect(fn.mock.calls[0].slice(0, calledWith.length)).toEqual(calledWith);
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.users.root });
    expect(getAdminUser).not.toHaveBeenCalled();
  });

  it('does not invalidate when a mutation fails', async () => {
    const error = new Error('nope');
    changeAdminUserStatus.mockRejectedValueOnce(error);
    const invalidate = jest.spyOn(queryClient, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = renderHookWithClient(() => useUserMutations(), queryClient);

    let rejected;
    await act(async () => {
      rejected = await result.current.changeStatus
        .mutateAsync({ id: 9, status: 'LOCKED' })
        .catch((err) => err);
    });

    expect(rejected).toBe(error);
    expect(invalidate).not.toHaveBeenCalled();
  });

  it('exposes no legacy remove/activate/batch/notify mutations', () => {
    const { result } = renderHookWithClient(() => useUserMutations(), queryClient);
    expect(result.current.remove).toBeUndefined();
    expect(result.current.activate).toBeUndefined();
    expect(result.current.deactivate).toBeUndefined();
    expect(result.current.batchActivate).toBeUndefined();
    expect(result.current.batchDelete).toBeUndefined();
    expect(result.current.notify).toBeUndefined();
  });
});

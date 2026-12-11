import React from 'react';
import { renderHook, waitFor } from '@testing-library/react';
import { QueryClientProvider } from '@tanstack/react-query';
import { ME_QUERY_KEY, useMeQuery } from './useMe';
import { createTestQueryClient } from 'test/renderWithProviders';
import { getMe } from 'services/identityApi';
import { meResponse } from 'test/fixtures/identity';

jest.mock('services/identityApi', () => {
  const actual = jest.requireActual('services/identityApi');
  return { ...actual, getMe: jest.fn(), updateMe: jest.fn(), changePassword: jest.fn() };
});

function wrapper({ children }) {
  return (
    <QueryClientProvider client={createTestQueryClient()}>{children}</QueryClientProvider>
  );
}

describe('useMeQuery', () => {
  beforeEach(() => {
    localStorage.clear();
    jest.clearAllMocks();
    jest.spyOn(console, 'error').mockImplementation(() => {});
  });

  afterEach(() => {
    jest.restoreAllMocks();
    localStorage.clear();
  });

  it('uses the session query key [me]', () => {
    expect(ME_QUERY_KEY).toEqual(['me']);
  });

  it('does not fetch without a token', async () => {
    const { result } = renderHook(() => useMeQuery(), { wrapper });

    expect(result.current.fetchStatus).toBe('idle');
    expect(getMe).not.toHaveBeenCalled();
  });

  it('fetches GET /me and syncs the stored user', async () => {
    localStorage.setItem('token', 'dummy-token');
    getMe.mockResolvedValue(meResponse);

    const { result } = renderHook(() => useMeQuery(), { wrapper });

    await waitFor(() => expect(result.current.data).toEqual(meResponse));
    expect(getMe).toHaveBeenCalledTimes(1);
    expect(JSON.parse(localStorage.getItem('user'))).toEqual(meResponse);
  });

  it('exposes refetch to refresh the current user', async () => {
    localStorage.setItem('token', 'dummy-token');
    getMe
      .mockResolvedValueOnce({ ...meResponse, mustChangePassword: true })
      .mockResolvedValueOnce({ ...meResponse, mustChangePassword: false });

    const { result } = renderHook(() => useMeQuery(), { wrapper });

    await waitFor(() => expect(result.current.data?.mustChangePassword).toBe(true));
    await result.current.refetch();
    await waitFor(() => expect(result.current.data?.mustChangePassword).toBe(false));
    expect(getMe).toHaveBeenCalledTimes(2);
  });
});

import React from 'react';
import { act, renderHook, waitFor } from '@testing-library/react';
import { QueryClientProvider } from '@tanstack/react-query';
import { createTestQueryClient } from 'test/renderWithProviders';
import { adminKeys } from 'services/adminKeys';
import {
  closePeriod,
  listObligations,
  listPayments,
  publishPeriod,
} from 'services/billingApi';
import {
  useBillingMutations,
  useObligationsQuery,
  usePaymentsQuery,
} from './useAdminBilling';

jest.mock('services/billingApi', () => ({
  __esModule: true,
  listObligations: jest.fn(),
  getObligation: jest.fn(),
  listPayments: jest.fn(),
  publishPeriod: jest.fn(),
  closePeriod: jest.fn(),
  getReceipt: jest.fn(),
  getPeriodNotices: jest.fn(),
}));

function hookWithClient(callback, queryClient) {
  return renderHook(callback, {
    wrapper: ({ children }) => (
      <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
    ),
  });
}

describe('useAdminBilling', () => {
  let queryClient;
  beforeEach(() => {
    jest.clearAllMocks();
    queryClient = createTestQueryClient();
  });

  it('uses shared keys and requests the server obligations page', async () => {
    const page = { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 };
    listObligations.mockResolvedValue(page);
    const params = { apartmentId: 2, page: 0, size: 20 };
    const { result } = hookWithClient(() => useObligationsQuery(params), queryClient);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listObligations).toHaveBeenCalledWith(params);
    // Pin the key shape: reverting adminKeys obligations.list to householdId must fail here.
    expect(adminKeys.obligations.list(params)).toEqual([
      'admin',
      'obligations',
      'list',
      { page: 0, size: 20, apartmentId: 2 },
    ]);
    expect(queryClient.getQueryData(adminKeys.obligations.list(params))).toEqual(page);
  });

  it('requests and caches server-paged payments', async () => {
    const page = { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 };
    listPayments.mockResolvedValue(page);
    const params = { page: 0, size: 20 };
    const { result } = hookWithClient(() => usePaymentsQuery(params), queryClient);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listPayments).toHaveBeenCalledWith(params);
    expect(queryClient.getQueryData(adminKeys.payments.list(params))).toEqual(page);
  });

  it('refreshes periods, obligations and payments after publish/close', async () => {
    publishPeriod.mockResolvedValue(undefined);
    closePeriod.mockResolvedValue(undefined);
    const invalidate = jest.spyOn(queryClient, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = hookWithClient(() => useBillingMutations(), queryClient);
    await act(async () => {
      await result.current.publishPeriod.mutateAsync(7);
      await result.current.closePeriod.mutateAsync(7);
    });
    expect(publishPeriod).toHaveBeenCalledWith(7);
    expect(closePeriod).toHaveBeenCalledWith(7);
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.obligations.root });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.payments.root });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.periods.root });
  });
});

import React from 'react';
import { act, renderHook, waitFor } from '@testing-library/react';
import { QueryClientProvider } from '@tanstack/react-query';
import { createTestQueryClient } from 'test/renderWithProviders';
import { adminKeys } from 'services/adminKeys';
import {
  cancelPayment,
  closePeriod,
  createPayment,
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
  listPayments: jest.fn(),
  getObligation: jest.fn(),
  listHouseholdObligations: jest.fn(),
  publishPeriod: jest.fn(),
  closePeriod: jest.fn(),
  createPayment: jest.fn(),
  cancelPayment: jest.fn(),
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
    expect(adminKeys.obligations.list(params)).toEqual([
      'admin', 'obligations', 'list', { page: 0, size: 20, apartmentId: 2 },
    ]);
    expect(queryClient.getQueryData(adminKeys.obligations.list(params))).toEqual(page);
  });

  it('uses the payments list key (no duplicate detail alias) and requests the server payments page', async () => {
    const page = { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 };
    listPayments.mockResolvedValue(page);
    const params = { periodId: 7, apartmentId: 2, paidFrom: '2026-12-01T00:00:00', page: 0, size: 20 };
    const { result } = hookWithClient(() => usePaymentsQuery(params), queryClient);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listPayments).toHaveBeenCalledWith(params);
    expect(adminKeys.payments.list(params)).toEqual([
      'admin', 'payments', 'list', { page: 0, size: 20, periodId: 7, paidFrom: '2026-12-01T00:00:00', apartmentId: 2 },
    ]);
    expect(adminKeys.payments.detail).toBeUndefined();
    expect(queryClient.getQueryData(adminKeys.payments.list(params))).toEqual(page);
  });

  it('refreshes periods, obligations and payments after publish/close/create/cancel', async () => {
    publishPeriod.mockResolvedValue({ periodId: 7, publishedObligations: 3 });
    closePeriod.mockResolvedValue(undefined);
    createPayment.mockResolvedValue({ id: 1001 });
    cancelPayment.mockResolvedValue(undefined);
    const invalidate = jest.spyOn(queryClient, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = hookWithClient(() => useBillingMutations(), queryClient);
    await act(async () => {
      await result.current.publishPeriod.mutateAsync(7);
      await result.current.closePeriod.mutateAsync(7);
      await result.current.createPayment.mutateAsync({ apartmentId: 2, amount: 100 });
      await result.current.cancelPayment.mutateAsync({ id: 1001, reason: 'x' });
    });
    expect(createPayment).toHaveBeenCalledWith({ apartmentId: 2, amount: 100 });
    expect(cancelPayment).toHaveBeenCalledWith(1001, { reason: 'x' });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.obligations.root });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.payments.root });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.periods.root });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.reports.root });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.payments.receipt(1001) });
  });
});

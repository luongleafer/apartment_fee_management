import React from 'react';
import { act, renderHook, waitFor } from '@testing-library/react';
import { QueryClientProvider } from '@tanstack/react-query';
import { createTestQueryClient } from 'test/renderWithProviders';
import {
  cancelPayment, createPayment, listObligations, publishPeriod,
} from 'services/billingApi';
import { billingKeys, useBillingMutations, useObligationsQuery } from './useAdminBilling';

jest.mock('services/billingApi', () => ({
  __esModule: true,
  listObligations: jest.fn(),
  getObligation: jest.fn(),
  listPayments: jest.fn(),
  publishPeriod: jest.fn(),
  closePeriod: jest.fn(),
  createPayment: jest.fn(),
  cancelPayment: jest.fn(),
  getReceipt: jest.fn(),
  getPeriodNotices: jest.fn(),
  buildCreatePaymentBody: jest.fn((x) => x),
  PAYMENT_SCOPE_FIELD: 'apartmentId',
}));

function hookWithClient(cb, qc) {
  return renderHook(cb, { wrapper: ({ children }) => <QueryClientProvider client={qc}>{children}</QueryClientProvider> });
}

describe('useAdminBilling (boilerplate)', () => {
  let qc;
  beforeEach(() => { jest.clearAllMocks(); qc = createTestQueryClient(); });

  it('useObligationsQuery passes params to service', async () => {
    const page = { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 };
    listObligations.mockResolvedValue(page);
    const params = { periodId: 7, page: 0, size: 20 };
    const { result } = hookWithClient(() => useObligationsQuery(params), qc);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listObligations).toHaveBeenCalledWith(params);
    expect(qc.getQueryData(billingKeys.obligations.list(params))).toEqual(page);
  });

  it('createPayment invalidates obligations and payments roots (M4-13)', async () => {
    createPayment.mockResolvedValue({ id: 1 });
    const invalidate = jest.spyOn(qc, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = hookWithClient(() => useBillingMutations(), qc);
    const payload = { apartmentId: 2, method: 'CASH', items: [] };
    await act(async () => { await result.current.createPayment.mutateAsync(payload); });
    expect(createPayment).toHaveBeenCalledWith(payload);
    expect(invalidate).toHaveBeenCalledWith({ queryKey: billingKeys.obligations.root });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: billingKeys.payments.root });
  });

  it('cancelPayment invalidates both roots', async () => {
    cancelPayment.mockResolvedValue({});
    const invalidate = jest.spyOn(qc, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = hookWithClient(() => useBillingMutations(), qc);
    await act(async () => { await result.current.cancelPayment.mutateAsync({ id: 9, cancelReason: 'x' }); });
    expect(cancelPayment).toHaveBeenCalledWith(9, { cancelReason: 'x' });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: billingKeys.obligations.root });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: billingKeys.payments.root });
  });

  it('publishPeriod invalidates obligations + payments', async () => {
    publishPeriod.mockResolvedValue({});
    const invalidate = jest.spyOn(qc, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = hookWithClient(() => useBillingMutations(), qc);
    await act(async () => { await result.current.publishPeriod.mutateAsync(7); });
    expect(publishPeriod).toHaveBeenCalledWith(7);
    expect(invalidate).toHaveBeenCalledWith({ queryKey: billingKeys.obligations.root });
  });
});

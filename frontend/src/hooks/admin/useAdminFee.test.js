import React from 'react';
import { act, renderHook, waitFor } from '@testing-library/react';
import { QueryClientProvider } from '@tanstack/react-query';
import { createTestQueryClient } from 'test/renderWithProviders';
import {
  createFeeType, deactivateFeeType, listFeeTypes, listPeriods,
} from 'services/feeApi';
import { feeKeys, useFeeTypeMutations, useFeeTypesQuery, usePeriodsQuery } from './useAdminFee';

jest.mock('services/feeApi', () => ({
  __esModule: true,
  listFeeTypes: jest.fn(),
  createFeeType: jest.fn(),
  updateFeeType: jest.fn(),
  deactivateFeeType: jest.fn(),
  listPeriods: jest.fn(),
  getPeriod: jest.fn(),
  createPeriod: jest.fn(),
  updatePeriod: jest.fn(),
}));

function hookWithClient(cb, qc) {
  return renderHook(cb, { wrapper: ({ children }) => <QueryClientProvider client={qc}>{children}</QueryClientProvider> });
}

describe('useAdminFee (boilerplate)', () => {
  let qc;
  beforeEach(() => { jest.clearAllMocks(); qc = createTestQueryClient(); });

  it('useFeeTypesQuery passes params to service', async () => {
    const page = { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 };
    listFeeTypes.mockResolvedValue(page);
    const params = { page: 0, size: 20 };
    const { result } = hookWithClient(() => useFeeTypesQuery(params), qc);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listFeeTypes).toHaveBeenCalledWith(params);
    expect(qc.getQueryData(feeKeys.feeTypes.list(params))).toEqual(page);
  });

  it('create mutation calls service and invalidates feeTypes root', async () => {
    createFeeType.mockResolvedValue({ id: 1 });
    const invalidate = jest.spyOn(qc, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = hookWithClient(() => useFeeTypeMutations(), qc);
    await act(async () => { await result.current.create.mutateAsync({ name: 'x' }); });
    expect(createFeeType).toHaveBeenCalledWith({ name: 'x' });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: feeKeys.feeTypes.root });
  });

  it('deactivate mutation calls service and invalidates', async () => {
    deactivateFeeType.mockResolvedValue({});
    const invalidate = jest.spyOn(qc, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = hookWithClient(() => useFeeTypeMutations(), qc);
    await act(async () => { await result.current.deactivate.mutateAsync({ id: 4, current: { name: 'a' } }); });
    expect(deactivateFeeType).toHaveBeenCalledWith(4, { name: 'a' });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: feeKeys.feeTypes.root });
  });

  it('usePeriodsQuery passes params to listPeriods and caches under feeKeys.periods.list', async () => {
    const page = { content: [{ id: 7 }], page: 0, size: 20, totalElements: 1, totalPages: 1 };
    listPeriods.mockResolvedValue(page);
    const params = { page: 0 };
    const { result } = hookWithClient(() => usePeriodsQuery(params), qc);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listPeriods).toHaveBeenCalledWith(params);
    expect(listPeriods).toHaveBeenCalledTimes(1);
    expect(result.current.data).toEqual(page);
    expect(qc.getQueryData(feeKeys.periods.list(params))).toEqual(page);
    // Detail keys nest under the same periods root as the list key.
    expect(feeKeys.periods.detail(7)).toEqual(['admin', 'periods', 'detail', 7]);
    expect(feeKeys.periods.list(params).slice(0, 2)).toEqual(feeKeys.periods.root);
  });
});

import React from 'react';
import { act, renderHook, waitFor } from '@testing-library/react';
import { QueryClientProvider } from '@tanstack/react-query';
import { createTestQueryClient } from 'test/renderWithProviders';
import { adminKeys } from 'services/adminKeys';
import {
  createFeeType,
  deactivateFeeType,
  listFeeTypes,
  listPeriods,
  updatePeriodFees,
} from 'services/feeApi';
import {
  useFeeTypeMutations,
  useFeeTypesQuery,
  usePeriodMutations,
  usePeriodsQuery,
} from './useAdminFee';

jest.mock('services/feeApi', () => ({
  __esModule: true,
  listFeeTypes: jest.fn(),
  getFeeType: jest.fn(),
  createFeeType: jest.fn(),
  updateFeeType: jest.fn(),
  deactivateFeeType: jest.fn(),
  listPeriods: jest.fn(),
  getPeriod: jest.fn(),
  getPeriodFees: jest.fn(),
  createPeriod: jest.fn(),
  updatePeriod: jest.fn(),
  updatePeriodFees: jest.fn(),
}));

function hookWithClient(callback, queryClient) {
  return renderHook(callback, {
    wrapper: ({ children }) => (
      <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
    ),
  });
}

describe('useAdminFee', () => {
  let queryClient;
  beforeEach(() => {
    jest.clearAllMocks();
    queryClient = createTestQueryClient();
  });

  it('uses shared fee-type keys and passes server query params', async () => {
    const page = { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 };
    listFeeTypes.mockResolvedValue(page);
    const params = { page: 0, size: 20, name: 'Phí', active: true };
    const { result } = hookWithClient(() => useFeeTypesQuery(params), queryClient);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listFeeTypes).toHaveBeenCalledWith(params);
    expect(queryClient.getQueryData(adminKeys.feeTypes.list(params))).toEqual(page);
  });

  it('invalidates the shared fee-type resource root after create and deactivate', async () => {
    createFeeType.mockResolvedValue({ id: 4 });
    deactivateFeeType.mockResolvedValue({ id: 4, isActive: false });
    const invalidate = jest.spyOn(queryClient, 'invalidateQueries').mockResolvedValue(undefined);
    const { result } = hookWithClient(() => useFeeTypeMutations(), queryClient);
    await act(async () => {
      await result.current.create.mutateAsync({ name: 'Phí mới' });
      await result.current.deactivate.mutateAsync({ id: 4 });
    });
    expect(createFeeType).toHaveBeenCalledWith({ name: 'Phí mới' });
    expect(deactivateFeeType).toHaveBeenCalledWith(4);
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.feeTypes.root });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.reports.root });
  });

  it('caches server periods under adminKeys and invalidates on fee changes', async () => {
    const page = { content: [{ id: 7 }], page: 0, size: 20, totalElements: 1, totalPages: 1 };
    listPeriods.mockResolvedValue(page);
    const params = { page: 0, size: 20, status: 'DRAFT' };
    const { result } = hookWithClient(() => usePeriodsQuery(params), queryClient);
    await waitFor(() => expect(result.current.isSuccess).toBe(true));
    expect(listPeriods).toHaveBeenCalledWith(params);
    expect(queryClient.getQueryData(adminKeys.periods.list(params))).toEqual(page);

    updatePeriodFees.mockResolvedValue([]);
    const invalidate = jest.spyOn(queryClient, 'invalidateQueries').mockResolvedValue(undefined);
    const mutations = hookWithClient(() => usePeriodMutations(), queryClient);
    await act(async () => {
      await mutations.result.current.updateFees.mutateAsync({ id: 7, fees: [] });
    });
    expect(updatePeriodFees).toHaveBeenCalledWith(7, []);
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.periods.root });
    expect(invalidate).toHaveBeenCalledWith({ queryKey: adminKeys.reports.root });
  });
});

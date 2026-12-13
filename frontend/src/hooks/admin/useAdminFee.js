import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  createFeeType,
  createPeriod,
  deactivateFeeType,
  getPeriod,
  listFeeTypes,
  listPeriods,
  updateFeeType,
  updatePeriod,
} from 'services/feeApi';

// TODO(integration): move to services/adminKeys.js
export const feeKeys = {
  feeTypes: {
    root: ['admin', 'feeTypes'],
    list: (params) => ['admin', 'feeTypes', 'list', params],
    detail: (id) => ['admin', 'feeTypes', 'detail', id],
  },
  periods: {
    root: ['admin', 'periods'],
    list: (params) => ['admin', 'periods', 'list', params],
    detail: (id) => ['admin', 'periods', 'detail', id],
  },
};

export function useFeeTypesQuery(params) {
  return useQuery({ queryKey: feeKeys.feeTypes.list(params), queryFn: () => listFeeTypes(params) });
}

export function usePeriodsQuery(params) {
  return useQuery({ queryKey: feeKeys.periods.list(params), queryFn: () => listPeriods(params) });
}

export function usePeriodQuery(id, options = {}) {
  return useQuery({
    queryKey: feeKeys.periods.detail(id),
    queryFn: () => getPeriod(id),
    enabled: id !== null && id !== undefined && id !== '' && options.enabled !== false,
  });
}

export function useFeeTypeMutations() {
  const queryClient = useQueryClient();
  const invalidate = () => queryClient.invalidateQueries({ queryKey: feeKeys.feeTypes.root });
  return {
    create: useMutation({ mutationFn: (payload) => createFeeType(payload), onSuccess: invalidate }),
    update: useMutation({
      mutationFn: ({ id, payload }) => updateFeeType(id, payload),
      onSuccess: invalidate,
    }),
    deactivate: useMutation({
      mutationFn: ({ id, current }) => deactivateFeeType(id, current),
      onSuccess: invalidate,
    }),
  };
}

export function usePeriodMutations() {
  const queryClient = useQueryClient();
  const invalidate = () => queryClient.invalidateQueries({ queryKey: feeKeys.periods.root });
  return {
    create: useMutation({ mutationFn: (payload) => createPeriod(payload), onSuccess: invalidate }),
    update: useMutation({
      mutationFn: ({ id, payload }) => updatePeriod(id, payload),
      onSuccess: invalidate,
    }),
  };
}

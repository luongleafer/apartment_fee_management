import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { adminKeys } from 'services/adminKeys';
import {
  createFeeType,
  createPeriod,
  deactivateFeeType,
  getFeeType,
  getPeriod,
  getPeriodFees,
  listFeeTypes,
  listPeriods,
  updateFeeType,
  updatePeriod,
  updatePeriodFees,
} from 'services/feeApi';

export function useFeeTypesQuery(params, options = {}) {
  return useQuery({
    queryKey: adminKeys.feeTypes.list(params),
    queryFn: () => listFeeTypes(params),
    enabled: options.enabled !== false,
  });
}

export function useFeeTypeQuery(id, enabled = true) {
  return useQuery({
    queryKey: adminKeys.feeTypes.detail(id),
    queryFn: () => getFeeType(id),
    enabled: id !== null && id !== undefined && id !== '' && enabled,
  });
}

export function usePeriodsQuery(params) {
  return useQuery({
    queryKey: adminKeys.periods.list(params),
    queryFn: () => listPeriods(params),
  });
}

export function usePeriodQuery(id, enabled = true) {
  return useQuery({
    queryKey: adminKeys.periods.detail(id),
    queryFn: () => getPeriod(id),
    enabled: id !== null && id !== undefined && id !== '' && enabled,
  });
}

export function usePeriodFeesQuery(id, enabled = true) {
  return useQuery({
    queryKey: adminKeys.periods.fees(id),
    queryFn: () => getPeriodFees(id),
    enabled: id !== null && id !== undefined && id !== '' && enabled,
  });
}

export function useFeeTypeMutations() {
  const queryClient = useQueryClient();
  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: adminKeys.feeTypes.root });
    queryClient.invalidateQueries({ queryKey: adminKeys.reports.root });
  };
  return {
    create: useMutation({ mutationFn: (payload) => createFeeType(payload), onSuccess: invalidate }),
    update: useMutation({
      mutationFn: ({ id, payload }) => updateFeeType(id, payload),
      onSuccess: invalidate,
    }),
    deactivate: useMutation({
      mutationFn: ({ id }) => deactivateFeeType(id),
      onSuccess: invalidate,
    }),
  };
}

export function usePeriodMutations() {
  const queryClient = useQueryClient();
  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: adminKeys.periods.root });
    queryClient.invalidateQueries({ queryKey: adminKeys.reports.root });
  };
  return {
    create: useMutation({ mutationFn: createPeriod, onSuccess: invalidate }),
    update: useMutation({
      mutationFn: ({ id, payload }) => updatePeriod(id, payload),
      onSuccess: invalidate,
    }),
    updateFees: useMutation({
      mutationFn: ({ id, fees }) => updatePeriodFees(id, fees),
      onSuccess: invalidate,
    }),
  };
}

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { adminKeys } from 'services/adminKeys';
import {
  closePeriod,
  getObligation,
  getPeriodNotices,
  getReceipt,
  listObligations,
  listPayments,
  publishPeriod,
} from 'services/billingApi';

export function useObligationsQuery(params) {
  return useQuery({
    queryKey: adminKeys.obligations.list(params),
    queryFn: () => listObligations(params),
  });
}

export function useObligationQuery(id) {
  return useQuery({
    queryKey: adminKeys.obligations.detail(id),
    queryFn: () => getObligation(id),
    enabled: id !== null && id !== undefined && id !== '',
  });
}

export function usePaymentsQuery(params) {
  return useQuery({
    queryKey: adminKeys.payments.list(params),
    queryFn: () => listPayments(params),
  });
}

export function useReceiptQuery(id, enabled = true) {
  return useQuery({
    queryKey: adminKeys.payments.receipt(id),
    queryFn: () => getReceipt(id),
    enabled: id !== null && id !== undefined && id !== '' && enabled,
  });
}

export function usePeriodNoticesQuery(periodId, enabled = true) {
  return useQuery({
    queryKey: adminKeys.periods.notices(periodId),
    queryFn: () => getPeriodNotices(periodId),
    enabled: periodId !== null && periodId !== undefined && periodId !== '' && enabled,
  });
}

export function useBillingMutations() {
  const queryClient = useQueryClient();
  const invalidateBilling = () => {
    queryClient.invalidateQueries({ queryKey: adminKeys.obligations.root });
    queryClient.invalidateQueries({ queryKey: adminKeys.payments.root });
    queryClient.invalidateQueries({ queryKey: adminKeys.periods.root });
  };
  return {
    publishPeriod: useMutation({
      mutationFn: (id) => publishPeriod(id),
      onSuccess: invalidateBilling,
    }),
    closePeriod: useMutation({
      mutationFn: (id) => closePeriod(id),
      onSuccess: invalidateBilling,
    }),
  };
}

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { adminKeys } from 'services/adminKeys';
import {
  cancelPayment,
  closePeriod,
  createPayment,
  getObligation,
  getPeriodNotices,
  getReceipt,
  listHouseholdObligations,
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

export function useHouseholdObligationsQuery(householdId, params) {
  return useQuery({
    queryKey: adminKeys.obligations.householdList(householdId, params),
    queryFn: () => listHouseholdObligations(householdId, params),
    enabled: householdId !== null && householdId !== undefined && householdId !== '',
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

export function usePeriodNoticesQuery(periodId, params = {}, enabled = true) {
  // Back-compat: a boolean second argument means `enabled`.
  let noticeParams = params;
  let isEnabled = enabled;
  if (typeof params === 'boolean') {
    isEnabled = params;
    noticeParams = {};
  }
  return useQuery({
    queryKey: adminKeys.periods.notices(periodId, noticeParams),
    queryFn: () => getPeriodNotices(periodId, noticeParams),
    enabled: periodId !== null && periodId !== undefined && periodId !== '' && isEnabled,
  });
}

export function useBillingMutations() {
  const queryClient = useQueryClient();
  const invalidateBilling = () => {
    queryClient.invalidateQueries({ queryKey: adminKeys.obligations.root });
    queryClient.invalidateQueries({ queryKey: adminKeys.payments.root });
    queryClient.invalidateQueries({ queryKey: adminKeys.periods.root });
    queryClient.invalidateQueries({ queryKey: adminKeys.reports.root });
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
    createPayment: useMutation({
      mutationFn: (payload) => createPayment(payload),
      onSuccess: (data) => {
        invalidateBilling();
        if (data?.id !== undefined && data?.id !== null) {
          queryClient.invalidateQueries({ queryKey: adminKeys.payments.receipt(data.id) });
        }
      },
    }),
    cancelPayment: useMutation({
      mutationFn: ({ id, reason }) => cancelPayment(id, { reason }),
      onSuccess: (_data, variables) => {
        invalidateBilling();
        if (variables?.id !== undefined && variables?.id !== null) {
          queryClient.invalidateQueries({ queryKey: adminKeys.payments.receipt(variables.id) });
        }
      },
    }),
  };
}

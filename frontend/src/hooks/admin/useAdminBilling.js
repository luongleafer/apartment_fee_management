import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  cancelPayment,
  closePeriod,
  createPayment,
  getObligation,
  listObligations,
  listPayments,
  publishPeriod,
} from 'services/billingApi';
import { feeKeys } from 'hooks/admin/useAdminFee';

// TODO(integration): move to services/adminKeys.js
export const billingKeys = {
  obligations: {
    root: ['admin', 'obligations'],
    list: (params) => ['admin', 'obligations', 'list', params],
    detail: (id) => ['admin', 'obligations', 'detail', id],
  },
  payments: {
    root: ['admin', 'payments'],
    list: (params) => ['admin', 'payments', 'list', params],
  },
};

export function useObligationsQuery(params) {
  return useQuery({ queryKey: billingKeys.obligations.list(params), queryFn: () => listObligations(params) });
}

export function useObligationQuery(id) {
  return useQuery({
    queryKey: billingKeys.obligations.detail(id),
    queryFn: () => getObligation(id),
    enabled: id !== null && id !== undefined && id !== '',
  });
}

export function usePaymentsQuery(params) {
  return useQuery({ queryKey: billingKeys.payments.list(params), queryFn: () => listPayments(params) });
}

export function useBillingMutations() {
  const queryClient = useQueryClient();
  // M4-13 boilerplate: payments change obligation balances, so refresh both roots.
  const invalidatePayments = () => {
    queryClient.invalidateQueries({ queryKey: billingKeys.obligations.root });
    queryClient.invalidateQueries({ queryKey: billingKeys.payments.root });
    // Publish/close also affect period lists (feeKeys from useAdminFee).
    queryClient.invalidateQueries({ queryKey: feeKeys.periods.root });
  };
  return {
    publishPeriod: useMutation({ mutationFn: (id) => publishPeriod(id), onSuccess: invalidatePayments }),
    closePeriod: useMutation({ mutationFn: (id) => closePeriod(id), onSuccess: invalidatePayments }),
    createPayment: useMutation({ mutationFn: (payload) => createPayment(payload), onSuccess: invalidatePayments }),
    cancelPayment: useMutation({
      mutationFn: ({ id, cancelReason, payload }) =>
        cancelPayment(id, payload ?? { cancelReason }),
      onSuccess: invalidatePayments,
    }),
  };
}

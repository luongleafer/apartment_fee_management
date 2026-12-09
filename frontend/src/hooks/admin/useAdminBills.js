import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { adminKeys } from 'services/adminKeys';
import { billsApi } from 'services/adminApi';

export function useBillsQuery(filters) {
  return useQuery({
    queryKey: adminKeys.bills.list(filters),
    queryFn: () => billsApi.list(filters),
  });
}

export function useBillMutations() {
  const queryClient = useQueryClient();
  const invalidate = () =>
    queryClient.invalidateQueries({ queryKey: adminKeys.bills.root });

  return {
    create: useMutation({ mutationFn: billsApi.create, onSuccess: invalidate }),
    update: useMutation({
      mutationFn: ({ id, payload }) => billsApi.update(id, payload),
      onSuccess: invalidate,
    }),
    remove: useMutation({ mutationFn: billsApi.remove, onSuccess: invalidate }),
    confirmPayment: useMutation({
      mutationFn: billsApi.confirmPayment,
      onSuccess: invalidate,
    }),
    batchUpdateStatus: useMutation({
      mutationFn: billsApi.batchUpdateStatus,
      onSuccess: invalidate,
    }),
  };
}

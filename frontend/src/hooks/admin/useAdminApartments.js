import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { adminKeys } from 'services/adminKeys';
import { apartmentsApi } from 'services/adminApi';

export function useApartmentsQuery(filters) {
  return useQuery({
    queryKey: adminKeys.apartments.list(filters),
    queryFn: () => apartmentsApi.list(filters),
  });
}

export function useApartmentMutations() {
  const queryClient = useQueryClient();
  const invalidate = () =>
    queryClient.invalidateQueries({ queryKey: adminKeys.apartments.root });

  return {
    create: useMutation({
      mutationFn: apartmentsApi.create,
      onSuccess: invalidate,
    }),
    update: useMutation({
      mutationFn: apartmentsApi.update,
      onSuccess: invalidate,
    }),
    remove: useMutation({
      mutationFn: apartmentsApi.remove,
      onSuccess: invalidate,
    }),
    batchUpdateStatus: useMutation({
      mutationFn: apartmentsApi.batchUpdateStatus,
      onSuccess: invalidate,
    }),
  };
}

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { adminKeys } from 'services/adminKeys';
import { usersApi } from 'services/adminApi';

export function useUsersQuery(filters) {
  return useQuery({
    queryKey: adminKeys.users.list(filters),
    queryFn: () => usersApi.list(filters),
  });
}

export function useUserMutations() {
  const queryClient = useQueryClient();
  const invalidate = () =>
    queryClient.invalidateQueries({ queryKey: adminKeys.users.root });

  return {
    create: useMutation({ mutationFn: usersApi.create, onSuccess: invalidate }),
    update: useMutation({
      mutationFn: ({ id, payload }) => usersApi.update(id, payload),
      onSuccess: invalidate,
    }),
    remove: useMutation({ mutationFn: usersApi.remove, onSuccess: invalidate }),
    activate: useMutation({ mutationFn: usersApi.activate, onSuccess: invalidate }),
    deactivate: useMutation({
      mutationFn: usersApi.deactivate,
      onSuccess: invalidate,
    }),
    batchActivate: useMutation({
      mutationFn: usersApi.batchActivate,
      onSuccess: invalidate,
    }),
    batchDelete: useMutation({
      mutationFn: usersApi.batchDelete,
      onSuccess: invalidate,
    }),
    notify: useMutation({ mutationFn: usersApi.notify }),
  };
}

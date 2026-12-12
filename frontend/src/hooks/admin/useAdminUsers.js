import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { adminKeys } from 'services/adminKeys';
import {
  changeAdminUserRole,
  changeAdminUserStatus,
  createAdminUser,
  listAdminUsers,
  resetAdminUserPassword,
  updateAdminUser,
} from 'services/identityApi';

export function useUsersQuery(params) {
  return useQuery({
    queryKey: adminKeys.users.list(params),
    queryFn: () => listAdminUsers(params),
  });
}

export function useUserMutations() {
  const queryClient = useQueryClient();
  const invalidate = () =>
    queryClient.invalidateQueries({ queryKey: adminKeys.users.root });

  return {
    create: useMutation({
      mutationFn: (payload) => createAdminUser(payload),
      onSuccess: invalidate,
    }),
    update: useMutation({
      mutationFn: ({ id, payload }) => updateAdminUser(id, payload),
      onSuccess: invalidate,
    }),
    changeRole: useMutation({
      mutationFn: ({ id, role, payload }) =>
        changeAdminUserRole(id, payload ?? { role }),
      onSuccess: invalidate,
    }),
    changeStatus: useMutation({
      mutationFn: ({ id, status, payload }) =>
        changeAdminUserStatus(id, payload ?? { status }),
      onSuccess: invalidate,
    }),
    resetPassword: useMutation({
      mutationFn: ({ id, temporaryPassword, payload }) =>
        resetAdminUserPassword(id, payload ?? { temporaryPassword }),
      onSuccess: invalidate,
    }),
  };
}

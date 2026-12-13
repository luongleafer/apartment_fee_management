import { Button, Flex } from '@chakra-ui/react';
import { canChangeRole, canResetPassword, canToggleLock } from './guards';

/**
 * Per-row account actions. No delete: locking replaces deletion (M1-18).
 * Lock/demote/reset-password are disabled for the current user; lock/demote
 * additionally for the sole active ADMIN.
 */
export default function UserRowActions({
  account,
  rows = [],
  currentUser,
  canManage = true,
  onView,
  onEdit,
  onChangeRole,
  onToggleStatus,
  onResetPassword,
}) {
  const isLocked = account.status === 'LOCKED';
  const lockDisabled = !canManage || !canToggleLock(account, currentUser, rows);
  const roleDisabled = !canManage || !canChangeRole(account, currentUser, rows);
  const resetDisabled = !canManage || !canResetPassword(account, currentUser);

  return (
    <Flex gap="4px" flexWrap="wrap">
      <Button size="xs" variant="ghost" onClick={() => onView?.(account)}>
        Xem
      </Button>
      {canManage && (
        <>
          <Button size="xs" variant="ghost" onClick={() => onEdit?.(account)}>
            Sửa
          </Button>
          <Button
            size="xs"
            variant="ghost"
            isDisabled={roleDisabled}
            onClick={() => onChangeRole?.(account)}
          >
            Đổi vai trò
          </Button>
          <Button
            size="xs"
            variant="ghost"
            isDisabled={lockDisabled}
            onClick={() => onToggleStatus?.(account)}
          >
            {isLocked ? 'Mở khóa' : 'Khóa'}
          </Button>
          <Button
            size="xs"
            variant="ghost"
            isDisabled={resetDisabled}
            onClick={() => onResetPassword?.(account)}
          >
            Đặt lại mật khẩu
          </Button>
        </>
      )}
    </Flex>
  );
}

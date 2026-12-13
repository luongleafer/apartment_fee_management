import { Button, Flex } from '@chakra-ui/react';
import { canChangeRole, canToggleLock } from './guards';

/**
 * Per-row account actions. No delete: locking replaces deletion (M1-18).
 * Lock/demote are disabled for the current user and the sole active ADMIN.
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

  return (
    <Flex gap="4px" flexWrap="wrap">
      <Button size="xs" variant="ghost" onClick={() => onView?.(account)}>
        View
      </Button>
      {canManage && (
        <>
          <Button size="xs" variant="ghost" onClick={() => onEdit?.(account)}>
            Edit
          </Button>
          <Button
            size="xs"
            variant="ghost"
            isDisabled={roleDisabled}
            onClick={() => onChangeRole?.(account)}
          >
            Change role
          </Button>
          <Button
            size="xs"
            variant="ghost"
            isDisabled={lockDisabled}
            onClick={() => onToggleStatus?.(account)}
          >
            {isLocked ? 'Unlock' : 'Lock'}
          </Button>
          <Button
            size="xs"
            variant="ghost"
            onClick={() => onResetPassword?.(account)}
          >
            Reset password
          </Button>
        </>
      )}
    </Flex>
  );
}

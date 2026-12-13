import {
  canChangeRole,
  canLockUser,
  canResetPassword,
  canToggleLock,
  isSelfUser,
  isSoleActiveAdmin,
} from './guards';

const admin1 = { id: 1, username: 'root1', role: 'ADMIN', status: 'ACTIVE' };
const admin2 = { id: 2, username: 'root2', role: 'ADMIN', status: 'ACTIVE' };
const accountant = { id: 3, username: 'ketoan01', role: 'ACCOUNTANT', status: 'ACTIVE' };
const meAdmin = { id: 99, role: 'ADMIN' };

describe('account guards', () => {
  it('identifies self by id, never by username', () => {
    expect(isSelfUser({ id: 3, username: 'someone-else' }, accountant)).toBe(true);
    expect(isSelfUser({ id: 99, username: 'ketoan01' }, accountant)).toBe(false);
    expect(isSelfUser(null, accountant)).toBe(false);
    expect(isSelfUser(meAdmin, null)).toBe(false);
  });

  it('detects the sole active ADMIN among loaded rows', () => {
    expect(isSoleActiveAdmin(admin1, [admin1, accountant])).toBe(true);
    expect(isSoleActiveAdmin(admin1, [admin1, admin2])).toBe(false);
    expect(isSoleActiveAdmin({ ...admin1, status: 'LOCKED' }, [admin1])).toBe(false);
    expect(isSoleActiveAdmin(accountant, [accountant])).toBe(false);
  });

  it('blocks locking/demoting self', () => {
    const me = { id: 3, role: 'ACCOUNTANT' };
    expect(canLockUser(accountant, me, [accountant])).toBe(false);
    expect(canChangeRole(accountant, me, [accountant])).toBe(false);
    expect(canChangeRole(accountant, me, [accountant], 'STAFF')).toBe(false);
  });

  it('blocks locking/demoting the sole active ADMIN', () => {
    const rows = [admin1, accountant];
    expect(canLockUser(admin1, meAdmin, rows)).toBe(false);
    expect(canChangeRole(admin1, meAdmin, rows, 'STAFF')).toBe(false);
    expect(canToggleLock(admin1, meAdmin, rows)).toBe(false);
  });

  it('allows lock/demote when another active ADMIN remains', () => {
    const rows = [admin1, admin2];
    expect(canLockUser(admin2, meAdmin, rows)).toBe(true);
    expect(canChangeRole(admin2, meAdmin, rows, 'STAFF')).toBe(true);
    expect(canToggleLock(admin2, meAdmin, rows)).toBe(true);
  });

  it('allows ordinary lock/role actions for non-self non-admins', () => {
    expect(canLockUser(accountant, meAdmin, [accountant, admin1])).toBe(true);
    expect(canChangeRole(accountant, meAdmin, [accountant], 'STAFF')).toBe(true);
  });

  it('blocks resetting the current user password only', () => {
    const me = { id: 3, role: 'ACCOUNTANT' };
    expect(canResetPassword(accountant, me)).toBe(false);
    expect(canResetPassword(admin1, meAdmin)).toBe(true);
    expect(canResetPassword(null, meAdmin)).toBe(false);
    // No LAST_ADMIN branch: the sole active ADMIN can only reset itself, which
    // the self check already blocks.
    expect(canResetPassword(admin1, { id: 1, role: 'ADMIN' })).toBe(false);
  });
});

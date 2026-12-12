// Pure self-modification / last-admin guards for account administration
// (M1-19). Identity is by account id, never by username string.

const sameId = (a, b) =>
  a !== undefined && a !== null && b !== undefined && b !== null && String(a) === String(b);

export function isSelfUser(currentUser, account) {
  return Boolean(currentUser && account && sameId(currentUser.id, account.id));
}

export function countActiveAdmins(rows = []) {
  return (rows || []).filter((row) => row.role === 'ADMIN' && row.status === 'ACTIVE')
    .length;
}

// Page-local limitation: this evaluates only the currently loaded rows, so
// it can miss ACTIVE ADMIN accounts on other pages. The server 422
// LAST_ADMIN response is the authoritative backstop.
export function isSoleActiveAdmin(account, rows = []) {
  if (!account || account.role !== 'ADMIN' || account.status !== 'ACTIVE') return false;
  const activeAdmins = (rows || []).filter(
    (row) => row.role === 'ADMIN' && row.status === 'ACTIVE',
  );
  return activeAdmins.length === 1 && sameId(activeAdmins[0].id, account.id);
}

/** Locking is blocked for self and for the sole active ADMIN. */
export function canLockUser(account, currentUser, rows = []) {
  if (!account) return false;
  if (isSelfUser(currentUser, account)) return false;
  if (isSoleActiveAdmin(account, rows)) return false;
  return true;
}

/** Demotion (to a non-ADMIN role) is blocked for self / sole active ADMIN. */
export function canDemoteUser(account, currentUser, rows = []) {
  return canLockUser(account, currentUser, rows);
}

export function canChangeRole(account, currentUser, rows = [], nextRole) {
  if (!account) return false;
  if (isSelfUser(currentUser, account) && nextRole && nextRole !== account.role) {
    return false;
  }
  if (
    nextRole &&
    nextRole !== 'ADMIN' &&
    account.role === 'ADMIN' &&
    isSoleActiveAdmin(account, rows)
  ) {
    return false;
  }
  // Without a target role, treat the action as a possible demotion: block
  // self / sole-admin rows so the dangerous path cannot be opened.
  if (!nextRole && (isSelfUser(currentUser, account) || isSoleActiveAdmin(account, rows))) {
    return false;
  }
  return true;
}

/** Whether the per-row lock/unlock action may be offered for this account. */
export function canToggleLock(account, currentUser, rows = []) {
  if (!account) return false;
  if (account.status === 'LOCKED') return !isSelfUser(currentUser, account);
  return canLockUser(account, currentUser, rows);
}

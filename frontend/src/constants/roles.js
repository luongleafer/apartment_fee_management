// Target roles from docs/knowledge-base/modules/identity.md. The API returns
// bare names (no `ROLE_` prefix); route/action policy lives in `policy.js`.

export const ROLES = Object.freeze({
  ADMIN: 'ADMIN',
  ACCOUNTANT: 'ACCOUNTANT',
  STAFF: 'STAFF',
});

export const ROLE_VALUES = Object.freeze(Object.values(ROLES));

export const ROLE_LABELS = Object.freeze({
  [ROLES.ADMIN]: 'Quản trị viên',
  [ROLES.ACCOUNTANT]: 'Kế toán',
  [ROLES.STAFF]: 'Nhân viên',
});

export function isRole(value) {
  return ROLE_VALUES.includes(value);
}

export function getRoleLabel(role) {
  return ROLE_LABELS[role] ?? (typeof role === 'string' ? role : '');
}

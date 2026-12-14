// Action and route policy derived from the proposed permission matrix in
// docs/knowledge-base/modules/identity.md. The backend remains the source of
// truth (`@PreAuthorize`); this map only decides what the UI shows.
//
// Until the matrix is confirmed, treat this as the single place to change.

import { ROLE_VALUES, ROLES } from './roles';

export const ACTIONS = Object.freeze({
  ACCOUNT_MANAGE: 'account:manage',
  PROFILE_READ: 'profile:read',
  PROFILE_UPDATE: 'profile:update',
  PASSWORD_CHANGE: 'password:change',
  RESIDENCE_READ: 'residence:read',
  RESIDENCE_WRITE: 'residence:write',
  RESIDENCE_EXPORT: 'residence:export',
  FEE_READ: 'fee:read',
  FEE_WRITE: 'fee:write',
  PERIOD_MANAGE: 'period:manage',
  BILLING_READ: 'billing:read',
  BILLING_PUBLISH: 'billing:publish',
  BILLING_PRINT: 'billing:print',
  PAYMENT_RECORD: 'payment:record',
  PAYMENT_CANCEL: 'payment:cancel',
  REPORT_VIEW: 'report:view',
});

const ALL_ROLES = ROLE_VALUES;

export const ACTION_POLICIES = Object.freeze({
  [ACTIONS.ACCOUNT_MANAGE]: [ROLES.ADMIN],
  [ACTIONS.PROFILE_READ]: ALL_ROLES,
  [ACTIONS.PROFILE_UPDATE]: ALL_ROLES,
  [ACTIONS.PASSWORD_CHANGE]: ALL_ROLES,
  [ACTIONS.RESIDENCE_READ]: ALL_ROLES,
  [ACTIONS.RESIDENCE_WRITE]: [ROLES.ADMIN, ROLES.STAFF],
  [ACTIONS.RESIDENCE_EXPORT]: [ROLES.ADMIN, ROLES.STAFF],
  [ACTIONS.FEE_READ]: ALL_ROLES,
  [ACTIONS.FEE_WRITE]: [ROLES.ADMIN, ROLES.ACCOUNTANT],
  [ACTIONS.PERIOD_MANAGE]: [ROLES.ADMIN, ROLES.ACCOUNTANT],
  [ACTIONS.BILLING_READ]: ALL_ROLES,
  [ACTIONS.BILLING_PUBLISH]: [ROLES.ADMIN, ROLES.ACCOUNTANT],
  [ACTIONS.BILLING_PRINT]: [ROLES.ADMIN, ROLES.ACCOUNTANT],
  [ACTIONS.PAYMENT_RECORD]: [ROLES.ADMIN, ROLES.ACCOUNTANT],
  [ACTIONS.PAYMENT_CANCEL]: [ROLES.ADMIN],
  [ACTIONS.REPORT_VIEW]: ALL_ROLES,
});

// Current `src/routes.js` paths. Add entries as target screens land; a path
// without an entry is left untouched so the policy can be adopted gradually.
export const ROUTE_POLICIES = Object.freeze({
  '/admin/dashboard': ACTIONS.REPORT_VIEW,
  '/admin/profile': ACTIONS.PROFILE_READ,
  '/admin/apartment': ACTIONS.RESIDENCE_READ,
  '/admin/users': ACTIONS.ACCOUNT_MANAGE,
  '/admin/residence': ACTIONS.RESIDENCE_READ,
  '/admin/fee': ACTIONS.FEE_READ,
  '/admin/bill': ACTIONS.BILLING_READ,
  '/admin/reports': ACTIONS.REPORT_VIEW,
});

export function getAllowedRoles(action) {
  return ACTION_POLICIES[action] ?? [];
}

export function can(role, action) {
  return getAllowedRoles(action).includes(role);
}

export function canAny(role, actions = []) {
  return actions.some((action) => can(role, action));
}

export function getRouteAction(path) {
  return ROUTE_POLICIES[path] ?? null;
}

export function canAccessRoute(role, path) {
  const action = getRouteAction(path);
  return action ? can(role, action) : true;
}

/**
 * Filter route entries (`{ path }`) for a role. Entries can override the map
 * with an explicit `action` field.
 */
export function filterAuthorizedRoutes(role, routes = []) {
  return routes.filter((route) => {
    // Route entries store layout-relative paths (layout `/admin`, path
    // `/dashboard`); ROUTE_POLICIES keys are absolute (`/admin/dashboard`).
    // Normalize to the absolute shape, falling back to the raw path so
    // full-path entries (and legacy tests) still resolve.
    const absolutePath = route.layout
      ? `${route.layout.startsWith('/') ? route.layout : `/${route.layout}`}${
          route.path?.startsWith('/') ? route.path : `/${route.path ?? ''}`
        }`
      : route.path;
    const action =
      route.action ?? getRouteAction(absolutePath) ?? getRouteAction(route.path);
    return !action || can(role, action);
  });
}

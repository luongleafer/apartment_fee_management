import { ROLES, ROLE_VALUES, getRoleLabel, isRole } from './roles';
import { adminRoutes } from '../routes';
import {
  ACTIONS,
  ACTION_POLICIES,
  ROUTE_POLICIES,
  can,
  canAccessRoute,
  canAny,
  filterAuthorizedRoutes,
  getAllowedRoles,
  getRouteAction,
} from './policy';

// Frozen copy of the permission matrix in docs/knowledge-base/modules/identity.md.
// Change this table and `policy.js` together when the matrix changes.
const PERMISSION_MATRIX = {
  'account:manage': ['ADMIN'],
  'profile:read': ['ADMIN', 'ACCOUNTANT', 'STAFF'],
  'profile:update': ['ADMIN', 'ACCOUNTANT', 'STAFF'],
  'password:change': ['ADMIN', 'ACCOUNTANT', 'STAFF'],
  'residence:read': ['ADMIN', 'ACCOUNTANT', 'STAFF'],
  'residence:write': ['ADMIN', 'STAFF'],
  'residence:export': ['ADMIN', 'STAFF'],
  'fee:read': ['ADMIN', 'ACCOUNTANT', 'STAFF'],
  'fee:write': ['ADMIN', 'ACCOUNTANT'],
  'period:manage': ['ADMIN', 'ACCOUNTANT'],
  'billing:read': ['ADMIN', 'ACCOUNTANT', 'STAFF'],
  'billing:publish': ['ADMIN', 'ACCOUNTANT'],
  'billing:print': ['ADMIN', 'ACCOUNTANT'],
  'payment:record': ['ADMIN', 'ACCOUNTANT'],
  'payment:cancel': ['ADMIN'],
  'report:view': ['ADMIN', 'ACCOUNTANT', 'STAFF'],
};

describe('roles', () => {
  it('uses the bare role names from the identity contract', () => {
    expect(ROLE_VALUES).toEqual(['ADMIN', 'ACCOUNTANT', 'STAFF']);
    expect(isRole('ADMIN')).toBe(true);
    expect(isRole('ROLE_ADMIN')).toBe(false);
    expect(getRoleLabel(ROLES.ACCOUNTANT)).toBe('Kế toán');
  });

  it('falls back to the raw value for unknown roles', () => {
    expect(isRole(null)).toBe(false);
    expect(isRole('admin')).toBe(false);
    expect(getRoleLabel('GHOST')).toBe('GHOST');
    expect(getRoleLabel(null)).toBe('');
    expect(getRoleLabel(undefined)).toBe('');
    expect(Object.isFrozen(ROLES)).toBe(true);
  });
});

describe('action policy', () => {
  it('keeps account administration ADMIN-only', () => {
    expect(can(ROLES.ADMIN, ACTIONS.ACCOUNT_MANAGE)).toBe(true);
    expect(can(ROLES.ACCOUNTANT, ACTIONS.ACCOUNT_MANAGE)).toBe(false);
    expect(can(ROLES.STAFF, ACTIONS.ACCOUNT_MANAGE)).toBe(false);
  });

  it('matches the residence and fee write matrix', () => {
    expect(can(ROLES.ADMIN, ACTIONS.RESIDENCE_WRITE)).toBe(true);
    expect(can(ROLES.STAFF, ACTIONS.RESIDENCE_WRITE)).toBe(true);
    expect(can(ROLES.ACCOUNTANT, ACTIONS.RESIDENCE_WRITE)).toBe(false);

    expect(can(ROLES.ADMIN, ACTIONS.FEE_WRITE)).toBe(true);
    expect(can(ROLES.ACCOUNTANT, ACTIONS.FEE_WRITE)).toBe(true);
    expect(can(ROLES.STAFF, ACTIONS.FEE_WRITE)).toBe(false);
    expect(can(ROLES.ADMIN, ACTIONS.PERIOD_MANAGE)).toBe(true);
    expect(can(ROLES.ACCOUNTANT, ACTIONS.PERIOD_MANAGE)).toBe(true);
    expect(can(ROLES.STAFF, ACTIONS.PERIOD_MANAGE)).toBe(false);
    for (const role of ROLE_VALUES) {
      expect(can(role, ACTIONS.FEE_READ)).toBe(true);
      expect(can(role, ACTIONS.BILLING_READ)).toBe(true);
      expect(canAccessRoute(role, '/admin/fee')).toBe(true);
      expect(canAccessRoute(role, '/admin/bill')).toBe(true);
    }
  });

  it('keeps payment cancellation ADMIN-only and recording ADMIN/ACCOUNTANT', () => {
    expect(can(ROLES.ADMIN, ACTIONS.PAYMENT_CANCEL)).toBe(true);
    expect(can(ROLES.ACCOUNTANT, ACTIONS.PAYMENT_CANCEL)).toBe(false);
    expect(can(ROLES.STAFF, ACTIONS.PAYMENT_CANCEL)).toBe(false);

    expect(can(ROLES.ACCOUNTANT, ACTIONS.PAYMENT_RECORD)).toBe(true);
    expect(can(ROLES.STAFF, ACTIONS.PAYMENT_RECORD)).toBe(false);
    expect(can(ROLES.ADMIN, ACTIONS.BILLING_PRINT)).toBe(true);
    expect(can(ROLES.ACCOUNTANT, ACTIONS.BILLING_PRINT)).toBe(true);
    expect(can(ROLES.STAFF, ACTIONS.BILLING_PRINT)).toBe(false);
  });

  it('supports multiple actions and unknown actions deny by default', () => {
    expect(
      canAny(ROLES.STAFF, [ACTIONS.ACCOUNT_MANAGE, ACTIONS.REPORT_VIEW]),
    ).toBe(true);
    expect(can(ROLES.ADMIN, 'not:a-real-action')).toBe(false);
    expect(getAllowedRoles('not:a-real-action')).toEqual([]);
  });

  it('denies when no action matches or the list is empty', () => {
    expect(
      canAny(ROLES.STAFF, [ACTIONS.ACCOUNT_MANAGE, ACTIONS.PAYMENT_CANCEL]),
    ).toBe(false);
    expect(canAny(ROLES.ADMIN, [])).toBe(false);
    expect(canAny(ROLES.ADMIN)).toBe(false);
    expect(can(undefined, ACTIONS.PROFILE_READ)).toBe(false);
    expect(getAllowedRoles(ACTIONS.REPORT_VIEW)).toEqual(ROLE_VALUES);
  });
});

describe('permission matrix', () => {
  it('matches the documented role matrix for every action', () => {
    expect(ACTION_POLICIES).toEqual(PERMISSION_MATRIX);
  });
});

describe('route policy', () => {
  it('maps the current admin routes', () => {
    expect(canAccessRoute(ROLES.STAFF, '/admin/bill')).toBe(true);
    expect(canAccessRoute(ROLES.ACCOUNTANT, '/admin/apartment')).toBe(true);
  });

  it('keeps account administration (/admin/users) ADMIN-only', () => {
    expect(getRouteAction('/admin/users')).toBe(ACTIONS.ACCOUNT_MANAGE);
    expect(canAccessRoute(ROLES.ADMIN, '/admin/users')).toBe(true);
    expect(canAccessRoute(ROLES.ACCOUNTANT, '/admin/users')).toBe(false);
    expect(canAccessRoute(ROLES.STAFF, '/admin/users')).toBe(false);

    const routes = [
      { path: '/admin/users' },
      { path: '/admin/dashboard' },
    ];
    expect(
      filterAuthorizedRoutes(ROLES.ADMIN, routes).map((route) => route.path),
    ).toEqual(['/admin/users', '/admin/dashboard']);
    expect(
      filterAuthorizedRoutes(ROLES.ACCOUNTANT, routes).map((route) => route.path),
    ).toEqual(['/admin/dashboard']);
    expect(
      filterAuthorizedRoutes(ROLES.STAFF, routes).map((route) => route.path),
    ).toEqual(['/admin/dashboard']);
  });

  it('filters the real adminRoutes registry (layout-relative paths)', () => {
    const pathsFor = (role) =>
      filterAuthorizedRoutes(role, adminRoutes).map(
        (route) => `${route.layout}${route.path}`,
      );

    expect(pathsFor(ROLES.ADMIN)).toContain('/admin/users');
    expect(pathsFor(ROLES.ADMIN)).toContain('/admin/dashboard');
    expect(pathsFor(ROLES.ACCOUNTANT)).not.toContain('/admin/users');
    expect(pathsFor(ROLES.STAFF)).not.toContain('/admin/users');
    // All-role routes stay available to every role.
    for (const role of [ROLES.ACCOUNTANT, ROLES.STAFF]) {
      expect(pathsFor(role)).toEqual(
        expect.arrayContaining([
          '/admin/dashboard',
          '/admin/profile',
          '/admin/apartment',
          '/admin/bill',
          '/admin/fee',
          '/admin/reports',
        ]),
      );
    }

    // Normalization (not the explicit `action` tag on the account route)
    // must gate it: strip the override and filtering still excludes STAFF.
    const withoutAction = adminRoutes.map(({ action, ...rest }) => rest);
    expect(
      filterAuthorizedRoutes(ROLES.STAFF, withoutAction).map(
        (route) => `${route.layout}${route.path}`,
      ),
    ).not.toContain('/admin/users');
    expect(
      filterAuthorizedRoutes(ROLES.ADMIN, withoutAction).map(
        (route) => `${route.layout}${route.path}`,
      ),
    ).toContain('/admin/users');
  });

  it('leaves unmapped routes untouched during migration', () => {
    expect(canAccessRoute(ROLES.STAFF, '/admin/unknown')).toBe(true);
    expect(getRouteAction('/admin/unknown')).toBeNull();
  });

  it('exposes the action behind each mapped route', () => {
    expect(getRouteAction('/admin/dashboard')).toBe(ACTIONS.REPORT_VIEW);
    expect(getRouteAction('/admin/reports')).toBe(ACTIONS.REPORT_VIEW);
    expect(getRouteAction('/admin/bill')).toBe(ACTIONS.BILLING_READ);
    expect(getRouteAction('/admin/fee')).toBe(ACTIONS.FEE_READ);

    const actions = Object.values(ACTIONS);
    const routeActions = Object.values(ROUTE_POLICIES);
    expect(routeActions.every((action) => actions.includes(action))).toBe(
      true,
    );
  });

  it('filters route entries by action override', () => {
    const routes = [
      { path: '/admin/bill' },
      { path: '/admin/users', action: ACTIONS.ACCOUNT_MANAGE },
    ];

    expect(
      filterAuthorizedRoutes(ROLES.STAFF, routes).map((route) => route.path),
    ).toEqual(['/admin/bill']);
    expect(
      filterAuthorizedRoutes(ROLES.ADMIN, routes).map((route) => route.path),
    ).toEqual(['/admin/bill', '/admin/users']);
  });

  it('lets an entry override the mapped route action', () => {
    const routes = [
      { path: '/admin/unknown', action: ACTIONS.ACCOUNT_MANAGE },
      { path: '/admin/unknown', action: ACTIONS.PROFILE_READ },
    ];

    const allowed = filterAuthorizedRoutes(ROLES.STAFF, routes);

    expect(allowed).toHaveLength(1);
    expect(allowed[0].action).toBe(ACTIONS.PROFILE_READ);
    expect(filterAuthorizedRoutes(ROLES.STAFF)).toEqual([]);
  });
});

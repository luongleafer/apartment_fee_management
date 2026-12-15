// Centralized query-key factory for the admin tables.
// Keep list keys nested under the resource root so a single
// invalidateQueries({ queryKey: adminKeys.users.root }) refreshes every
// filtered/unfiltered variant.
import { buildPageQuery, buildQueryParams } from 'services/pagination';

// Normalized filter object for report keys (no page/size/sort).
function buildQueryParamsForReport(filters = {}, fields) {
  return buildQueryParams(
    fields.reduce((acc, field) => ({ ...acc, [field]: filters[field] }), {}),
  );
}

export const adminKeys = {
  users: {
    root: ['admin', 'users'],
    list: (filters = {}) => [
      'admin',
      'users',
      'list',
      buildPageQuery({
        page: filters.page,
        size: filters.size,
        sort: filters.sort,
        filters: {
          keyword: filters.keyword,
          role: filters.role,
          status: filters.status,
        },
      }),
    ],
    detail: (id) => ['admin', 'users', 'detail', id],
  },
  feeTypes: {
    root: ['admin', 'fee-types'],
    list: (filters = {}) => [
      'admin',
      'fee-types',
      'list',
      buildPageQuery({
        page: filters.page,
        size: filters.size,
        sort: filters.sort,
        filters: {
          name: filters.name,
          calcMethod: filters.calcMethod,
          active: filters.active,
        },
      }),
    ],
    detail: (id) => ['admin', 'fee-types', 'detail', id],
  },
  periods: {
    root: ['admin', 'periods'],
    list: (filters = {}) => [
      'admin',
      'periods',
      'list',
      buildPageQuery({
        page: filters.page,
        size: filters.size,
        sort: filters.sort,
        filters: { type: filters.type, status: filters.status },
      }),
    ],
    detail: (id) => ['admin', 'periods', 'detail', id],
    fees: (id) => ['admin', 'periods', 'fees', id],
    notices: (id, params = {}) => [
      'admin',
      'periods',
      'notices',
      id,
      buildPageQuery({
        page: params.page,
        size: params.size,
        sort: params.sort,
        filters: { apartmentId: params.apartmentId, onlyUnpaid: params.onlyUnpaid },
      }),
    ],
  },
  obligations: {
    root: ['admin', 'obligations'],
    list: (filters = {}) => [
      'admin',
      'obligations',
      'list',
      buildPageQuery({
        page: filters.page,
        size: filters.size,
        sort: filters.sort,
        filters: {
          periodId: filters.periodId,
          apartmentId: filters.apartmentId,
          feeTypeId: filters.feeTypeId,
          status: filters.status,
        },
      }),
    ],
    detail: (id) => ['admin', 'obligations', 'detail', id],
    householdList: (householdId, filters = {}) => [
      'admin',
      'obligations',
      'household',
      householdId,
      buildPageQuery({
        page: filters.page,
        size: filters.size,
        sort: filters.sort,
        filters: {
          periodId: filters.periodId,
          feeTypeId: filters.feeTypeId,
          status: filters.status,
        },
      }),
    ],
  },
  payments: {
    root: ['admin', 'payments'],
    list: (filters = {}) => [
      'admin',
      'payments',
      'list',
      buildPageQuery({
        page: filters.page,
        size: filters.size,
        sort: filters.sort,
        filters: {
          periodId: filters.periodId,
          periodType: filters.periodType,
          feeTypeId: filters.feeTypeId,
          feeTypeCalcMethod: filters.feeTypeCalcMethod,
          paidFrom: filters.paidFrom,
          paidTo: filters.paidTo,
          apartmentId: filters.apartmentId,
          status: filters.status,
        },
      }),
    ],
    receipt: (id) => ['admin', 'payments', 'receipt', id],
  },
  reports: {
    root: ['admin', 'reports'],
    summary: ['admin', 'reports', 'summary'],
    obligations: (filters = {}) => [
      'admin',
      'reports',
      'obligations',
      buildQueryParamsForReport(filters, ['periodId', 'feeTypeId', 'apartmentId', 'status', 'unpaidOnly', 'overdue']),
    ],
    payments: (filters = {}) => [
      'admin',
      'reports',
      'payments',
      buildQueryParamsForReport(filters, [
        'periodId',
        'periodType',
        'feeTypeId',
        'feeTypeCalcMethod',
        'paidFrom',
        'paidTo',
        'apartmentId',
      ]),
    ],
  },
  apartments: {
    root: ['admin', 'apartments'],
    list: (filters = {}) => [
      'admin',
      'apartments',
      'list',
      buildPageQuery({
        page: filters.page,
        size: filters.size,
        sort: filters.sort,
        filters: {
          keyword: filters.keyword,
          type: filters.type,
          status: filters.status,
          floor: filters.floor,
        },
      }),
    ],
    floors: ['admin', 'apartments', 'floors'],
    owners: (apartmentId, params = {}) => [
      'admin',
      'apartments',
      'owners',
      apartmentId,
      {
        current:
          params.current === true || params.current === 'true'
            ? true
            : undefined,
      },
    ],
  },
  households: {
    root: ['admin', 'households'],
    list: (filters = {}) => [
      'admin',
      'households',
      'list',
      buildPageQuery({
        page: filters.page,
        size: filters.size,
        sort: filters.sort,
        filters: { keyword: filters.keyword, apartmentId: filters.apartmentId, active: filters.active },
      }),
    ],
  },
  residents: {
    root: ['admin', 'residents'],
    list: (filters = {}) => [
      'admin',
      'residents',
      'list',
      buildPageQuery({
        page: filters.page,
        size: filters.size,
        sort: filters.sort,
        filters: {
          keyword: filters.keyword,
          householdId: filters.householdId,
          apartmentId: filters.apartmentId,
          status: filters.status,
          residenceType: filters.residenceType,
        },
      }),
    ],
  },
  tempResidences: {
    root: ['admin', 'temp-residences'],
    list: (filters = {}) => [
      'admin',
      'temp-residences',
      'list',
      buildPageQuery({
        page: filters.page,
        size: filters.size,
        sort: filters.sort,
        filters: { residentId: filters.residentId, householdId: filters.householdId, current: filters.current },
      }),
    ],
  },
  tempAbsences: {
    root: ['admin', 'temp-absences'],
    list: (filters = {}) => [
      'admin',
      'temp-absences',
      'list',
      buildPageQuery({
        page: filters.page,
        size: filters.size,
        sort: filters.sort,
        filters: { residentId: filters.residentId, householdId: filters.householdId, current: filters.current },
      }),
    ],
  },
};

export default adminKeys;

// Centralized query-key factory for the admin tables.
// Keep list keys nested under the resource root so a single
// invalidateQueries({ queryKey: adminKeys.users.root }) refreshes every
// filtered/unfiltered variant.
import { buildPageQuery } from 'services/pagination';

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
    notices: (id) => ['admin', 'periods', 'notices', id],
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
          householdId: filters.householdId,
          feeTypeId: filters.feeTypeId,
          status: filters.status,
        },
      }),
    ],
    detail: (id) => ['admin', 'obligations', 'detail', id],
  },
  payments: {
    root: ['admin', 'payments'],
    list: (filters = {}) => [
      'admin',
      'payments',
      'list',
      buildPageQuery({ page: filters.page, size: filters.size, sort: filters.sort }),
    ],
    receipt: (id) => ['admin', 'payments', 'receipt', id],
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
        filters: { keyword: filters.keyword, apartmentId: filters.apartmentId },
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
        filters: { residentId: filters.residentId },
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
        filters: { residentId: filters.residentId },
      }),
    ],
  },
};

export default adminKeys;

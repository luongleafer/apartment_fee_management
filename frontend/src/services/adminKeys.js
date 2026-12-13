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
  bills: {
    root: ['admin', 'bills'],
    list: (filters) => ['admin', 'bills', 'list', filters],
  },
  apartments: {
    root: ['admin', 'apartments'],
    list: (filters) => ['admin', 'apartments', 'list', filters],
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
    detail: (id) => ['admin', 'households', 'detail', id],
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
    detail: (id) => ['admin', 'residents', 'detail', id],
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

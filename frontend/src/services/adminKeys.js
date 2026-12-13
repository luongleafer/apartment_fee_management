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
};

export default adminKeys;

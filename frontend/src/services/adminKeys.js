// Centralized query-key factory for the admin tables.
// Keep list keys nested under the resource root so a single
// invalidateQueries({ queryKey: adminKeys.users.root }) refreshes every
// filtered/unfiltered variant.
export const adminKeys = {
  users: {
    root: ['admin', 'users'],
    list: (filters) => ['admin', 'users', 'list', filters],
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

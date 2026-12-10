# src/hooks/ — TanStack Query hooks

Parent rules: [../../AGENTS.md](../../AGENTS.md).

Hooks own **server-state orchestration** only: no Chakra imports, toasts,
navigation, or UI state. Components call `mutateAsync` and handle UX locally.

## Files (`hooks/admin/`)

- `useAdminApartments.js` — `useApartmentsQuery(filters)` + `useApartmentMutations()`
  (`create`, `update`, `remove`, `batchUpdateStatus`; invalidates `adminKeys.apartments.root`).
  Note: `update` expects the payload including `id` (`{ ...formData, id: idEdit }`).
- `useAdminBills.js` — `useBillsQuery(filters)` + `useBillMutations()` (`create`,
  `update({ id, payload })`, `remove`, `confirmPayment`, `batchUpdateStatus({ ids, status })`;
  invalidates `adminKeys.bills.root`).
- `useAdminUsers.js` — `useUsersQuery(filters)` + `useUserMutations()` (`create`,
  `update({ id, payload })`, `remove`, `activate`, `deactivate`, `batchActivate(ids)`,
  `batchDelete(ids)`, `notify({ ids, message })`). All except `notify` invalidate
  `adminKeys.users.root`.

## Rules

- Add transport in [services/](../services/AGENTS.md) and keys in `services/adminKeys.js` before
  adding a hook; the API-boundary rule is in [../../AGENTS.md](../../AGENTS.md).
- Query errors are surfaced by consuming views/tables, not translated here.
- Note: Several current mutations (`remove`, `batchDelete`, `notify`,
  `confirmPayment`, `batchUpdateStatus`) belong to the legacy contract; their
  replacement is owned by the M1/M4 rows in [../../PROGRESS.md](../../PROGRESS.md).

# src/hooks/ — TanStack Query hooks

Parent rules: [../../AGENTS.md](../../AGENTS.md).

Hooks own **server-state orchestration** only: no Chakra imports, toasts,
navigation, or UI state. Components call `mutateAsync` and handle UX locally.

## Files

- `useMe.js` — `useMeQuery()` + `ME_QUERY_KEY` (`['me']`, a session key kept
  outside `adminKeys`): `GET /me` via `services/identityApi.js:getMe`, enabled
  only when a token is stored, and syncs the result into the stored user
  (`services/session.js:setStoredUser`). Consumers: `AuthGuard`, the
  forced-change screen, and `views/common/Profile.jsx`.

## Files (`hooks/admin/`)

- `useAdminApartments.js` — `useApartmentsQuery(filters)` + `useApartmentMutations()`
  (`create`, `update`, `remove`, `batchUpdateStatus`; invalidates `adminKeys.apartments.root`).
  Note: `update` expects the payload including `id` (`{ ...formData, id: idEdit }`).
- `useAdminBills.js` — `useBillsQuery(filters)` + `useBillMutations()` (`create`,
  `update({ id, payload })`, `remove`, `confirmPayment`, `batchUpdateStatus({ ids, status })`;
  invalidates `adminKeys.bills.root`).
- `useAdminUsers.js` — `useUsersQuery(params)` + `useUserMutations()`
  (`create`, `update({ id, payload })`, `changeRole`, `changeStatus`,
  `resetPassword`) via `services/identityApi.js` (`listAdminUsers`/
  `createAdminUser`/`updateAdminUser`/`changeAdminUserRole`/
  `changeAdminUserStatus`/`resetAdminUserPassword`). All mutations
  invalidate `adminKeys.users.root`. The `/admin/users*` backend endpoints are
  🟡 planned (not yet implemented) — this hook is contract/mock-verified only.
  Account detail is fetched directly
  via `identityApi.getAdminUser` in `UserTable.openWithDetail`
  (view/edit prefill); there is no detail-query hook.

## Rules

- Add transport in [services/](../services/AGENTS.md) and keys in `services/adminKeys.js` before
  adding a hook; the API-boundary rule is in [../../AGENTS.md](../../AGENTS.md).
- Query errors are surfaced by consuming views/tables, not translated here.
- Note: Several current apartment/bill mutations (`remove`, `confirmPayment`,
  `batchUpdateStatus`, and the legacy `create`/`update` paths) belong to the
  legacy contract, among others; their replacement is owned by the M2/M4 rows
  in [../../PROGRESS.md](../../PROGRESS.md). Account mutations migrated in M1
  (see `useAdminUsers.js` above).

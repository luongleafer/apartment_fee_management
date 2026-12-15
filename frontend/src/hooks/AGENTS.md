# src/hooks/ — TanStack Query hooks

Parent rules: [../../AGENTS.md](../../AGENTS.md).

Hooks own **server-state orchestration** only: no Chakra imports, toasts,
navigation, or UI state. Components call `mutateAsync` and handle UX locally.
**Exception:** `useBlobExport.js` (below) uses `useToast` — it is a UX-only
wrapper around a caller-supplied blob-export request, not server state.

## Files

- `useMe.js` — `useMeQuery()` + `ME_QUERY_KEY` (`['me']`, a session key kept
  outside `adminKeys`): `GET /me` via `services/identityApi.js:getMe`, enabled
  only when a token is stored, and syncs the result into the stored user
  (`services/session.js:setStoredUser`). Consumers: `AuthGuard`, the
  forced-change screen, `views/common/Profile.jsx`, the admin layout,
  the navbar, and the admin index pages.

- `useBlobExport.js` — `useBlobExport({ successMessage }?)` →
  `{ isExporting, runBlobExport }`: runs a caller-supplied
  `requestFn()` returning `{ blob, filename }`, saves it via
  `utils/download.js:saveBlobAsFile`, success-toasts; on error toasts
  `services/residenceApi.js:parseExportError`. Used by the apartment and
  resident tables' Excel export buttons (requestFn =
  `exportApartments(currentFilters)` / `exportResidents(currentFilters)`).
  Toast-in-hook exception to the rule above (UX-only export helper).

## Files (`hooks/admin/`)

- `useAdminApartments.js` — `useApartmentsQuery(params)` +
  `useApartmentFloorsQuery()` + `useApartmentMutations()` (`create`,
  `update({ id, payload })`, `remove`) and `useApartmentOwnersQuery(apartmentId, { current })`
  (bare-array result, no page/size/sort; enabled only with an apartmentId) + `useApartmentOwnerMutations()`
  (`create({ apartmentId, payload })`, `update({ id, payload })`) via
  `services/residenceApi.js`. All mutations invalidate
  `adminKeys.apartments.root` (owners nested under it). The apartment/owner
  backend endpoints are 🟢 implemented per [residence.md API table](../../../docs/knowledge-base/modules/residence.md#api-nháp)
  — mock-verified and live-smoked 2026-12-14 (recorded H2 smoke; see
  [PROGRESS.md](../../PROGRESS.md) M2 evidence). `update` takes `{ id, payload }` like
  `useAdminUsers` (the legacy payload-with-id shape and `batchUpdateStatus`
  are removed).
- `useAdminFee.js` — fee-type/period list and detail queries plus create,
  update, deactivation, and period-fee mutations; keys are centralized in
  `services/adminKeys.js`.
- `useAdminBilling.js` — obligation list/detail + household-obligations
  queries, payments-list query (`usePaymentsQuery(params)` →
  `GET /payments`, key `adminKeys.payments.list`, nested under
  `adminKeys.payments.root`), receipt-by-id query (`GET /payments/{id}`,
  role=all), and the period-notices query (periodId + params);
  `useBillingMutations` provides publish/close, `createPayment`, and
  `cancelPayment`, invalidating the shared period, obligation, payment
  roots (plus the payment receipt detail) and `adminKeys.reports.root`
  (fee/period and apartment/owner mutations do the same for reports).
- `useAdminReporting.js` — `useReportSummaryQuery()` →
  `GET /reports/summary`, `useObligationReportQuery(filters)` →
  `GET /reports/obligations`, `usePaymentReportQuery(filters)` →
  `GET /reports/payments` via `services/reportingApi.js`; keys are
  `adminKeys.reports.*`. Read-only (no mutations); Excel exports go through
  `useBlobExport` in the consuming views.
- `useAdminUsers.js` — `useUsersQuery(params)` + `useUserMutations()`
  (`create`, `update({ id, payload })`, `changeRole`, `changeStatus`,
  `resetPassword`) via `services/identityApi.js` (`listAdminUsers`/
  `createAdminUser`/`updateAdminUser`/`changeAdminUserRole`/
  `changeAdminUserStatus`/`resetAdminUserPassword`). All mutations
  invalidate `adminKeys.users.root`. The `/admin/users*` backend endpoints are
  🟢 implemented per [identity.md#api](../../../docs/knowledge-base/modules/identity.md#api) —
  mock-verified and live-smoked 2026-12-14 (recorded H2 smoke; see
  [PROGRESS.md](../../PROGRESS.md) M1 evidence).
  Account detail is fetched directly
  via `identityApi.getAdminUser` in `UserTable.openWithDetail`
  (view/edit prefill); there is no detail-query hook.
- `useAdminResidence.js` — `useHouseholdsQuery`/`useResidentsQuery`/
  `useTempResidencesQuery`/`useTempAbsencesQuery` + `useResidenceMutations()`
  (`createHousehold`, `updateHousehold`, `moveOutHousehold`, `createResident`,
  `updateResident`, `createChange`, `createTempResidence`, `createTempAbsence`)
  via `services/residenceApi.js`; mutations invalidate the relevant
  `adminKeys.households`/`residents`/`tempResidences`/`tempAbsences` roots
  (household create/move-out and residence changes also invalidate
  `adminKeys.apartments.root` for derived apartment status; resident
  create/update also invalidate `adminKeys.households.root`).
  The residence backend endpoints are 🟢 per [residence.md](../../../docs/knowledge-base/modules/residence.md) —
  this hook is mock-verified against those contracts. Detail/changes are fetched directly via
  `residenceApi.getHousehold`/`getResident`/`listResidenceChanges` in the
  residence tables (view/edit prefill + change history).

## Rules

- Add transport in [services/](../services/AGENTS.md) and keys in `services/adminKeys.js` before
  adding a hook; the API-boundary rule is in [../../AGENTS.md](../../AGENTS.md).
- Query errors are surfaced by consuming views/tables, not translated here.
- Manual bill mutations and their `useAdminBills.js` hook were removed with
  M4-14; obligations and payments use `useAdminBilling.js` instead. Account
  mutations migrated in M1 (see `useAdminUsers.js` above); apartment mutations
  migrated in M2 (see `useAdminApartments.js` above).

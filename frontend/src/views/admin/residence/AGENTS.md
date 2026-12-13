# src/views/admin/residence/ — residence management

Parent rules: [../AGENTS.md](../AGENTS.md). Data layer:
`services/residenceApi.js` (`listHouseholds`, `getHousehold`, `createHousehold`,
`updateHousehold`, `moveOutHousehold`, `listResidents`, `getResident`,
`createResident`, `updateResident`, `listResidenceChanges`,
`createResidenceChange`, `listTempResidences`, `createTempResidence`,
`listTempAbsences`, `createTempAbsence`), `hooks/admin/useAdminResidence.js`.

> Households / residents / temporary stays (M2-06..M2-12) plus resident
> Excel export (M2-13) against the residence.md data tables. The backend
> endpoints are 🟡 planned, so this screen is verified against contract
> mocks, not a real endpoint yet. Resident export (M2-13, 🟡
> mock-verified): "Export Excel" in the Residents tab `ServerTable` header
> (`headerExtra`, `ResidentTable.handleExport`) calls
> `residenceApi.exportResidents` with the current resident list filters
> (no pagination) and saves the blob via `utils/download.js:saveBlobAsFile`;
> gated by `can(role, ACTIONS.RESIDENCE_EXPORT)` (ADMIN/STAFF) as
> `canExport` from `index.jsx`; errors toast via `parseExportError` and
> keep the list.
> Caveat: residence.md gives no request/response examples (TODO) — the
> `POST /households` head-resident body shape, the `{moveOutDate}` move-out
> body, and the change body are documented assumptions kept only in
> `services/residenceApi.js`; re-verify when the owner examples land.
> `/admin/resident` is account administration (`user/`) — this screen is
> the distinct `/admin/residence` prefix.

## Files

- `index.jsx` — page with Households / Residents / Temporary tabs. Holds
  server list params per tab, calls the residence queries, current user
  from `useMeQuery` (fallback stored user) for `RESIDENCE_WRITE` gating.
- `HouseholdTable.js` / `ResidentTable.js` / `TempTable.js` — server-page
  tables (no client slicing/search/sort) built on the shared
  `components/tables/ServerTable.js` (windowed pagination + `getPageRange`
  label). Detail is fetched directly
  via `residenceApi.getHousehold`/`getResident` (+ `listResidenceChanges`
  for the resident view history). `TempTable` toggles temp-residences /
  temp-absences.
- `ServerTable` (shared, not in this folder) — `toFormError`/`isFormError`
  live in `components/tables/ServerTable.js` (shared with the apartment screen).
- `HouseholdModal.js` — create (with head fields; parent builds the
  `headResident` body, rule 5), edit/view, and `MoveOutHouseholdModal`
  (ConfirmModal-style with a date input, posts `{moveOutDate}`).
- `ResidentModal.js` — create under a household (household chosen via
  `FormSelect` from the households list query, numeric input fallback when
  the list is empty), edit (never sends `householdId`), view (status +
  change history + "Add change"). `ResidenceChangeModal` shows conditional
  fields per type with client validation per residence.md lines 185-192
  (`validateResidenceChange`); after a successful change the detail is
  reopened with refreshed history. `gender` is free text (no documented
  enum).
- `TempModal.js` — create temp residence/absence; validates
  `toDate >= fromDate` client-side; 409 CONFLICT (overlap) surfaces via
  `parseApiError` and keeps the form open with its values.
- `FilterModal.js` — household (keyword/apartmentId) and resident
  (keyword/householdId/status/residenceType) server filters.
- `ColumnsData.js` — column configs + relation/residenceType/status/change
  type value lists.

## Protections

Writes are gated by `can(role, ACTIONS.RESIDENCE_WRITE)` (ADMIN/STAFF per
residence.md); ACCOUNTANT sees reads only. Routing:
`routes.js` registers `/admin/residence` (Residence Management) and
`constants/policy.js:ROUTE_POLICIES` maps it to `ACTIONS.RESIDENCE_READ`.
Errors never clear the form: field errors render per field, other server
messages (incl. 409 overlaps) render as the summary.

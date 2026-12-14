# src/views/admin/residence/ — residence management

Parent rules: [../AGENTS.md](../AGENTS.md). Data layer:
`services/residenceApi.js` (`listHouseholds`, `getHousehold`, `createHousehold`,
`updateHousehold`, `moveOutHousehold`, `listResidents`, `getResident`,
`createResident`, `updateResident`, `listResidenceChanges`,
`createResidenceChange`, `listTempResidences`, `createTempResidence`,
`listTempAbsences`, `createTempAbsence`, `exportApartments`, `exportResidents`),
`hooks/admin/useAdminResidence.js`.

> Households / residents / temporary stays (M2-06..M2-12) plus resident
> Excel export (M2-13) per
> [`docs/knowledge-base/modules/residence.md`](../../../../../docs/knowledge-base/modules/residence.md)
> (🟢). Resident export (M2-13):
> "Export Excel" in the Residents tab `ServerTable` header
> (`ResidentTable.handleExport`, gated by `RESIDENCE_EXPORT` via `canExport`
> from `index.jsx`) — mechanism in
> [hooks/AGENTS.md](../../../hooks/AGENTS.md) (`useBlobExport`).
> `/admin/users` is account administration (`user/`) — this screen is
> the distinct `/admin/residence` prefix.

## Files

- `index.jsx` — page with Households / Residents / Temporary tabs. Holds
  server list params per tab (household keyword/apartmentId/active +
  `apartmentCode,asc`; resident keyword/householdId/apartmentId/status/
  residenceType + `fullName,asc`; temp residentId/householdId/current +
  `fromDate,desc`), calls the residence queries, current user from
  `useMeQuery` (fallback stored user) for `RESIDENCE_WRITE` gating.
- `HouseholdTable.js` / `ResidentTable.js` / `TempTable.js` — server-page
  tables (no client slicing/search/sort) built on the shared
  `components/tables/ServerTable.js` (windowed pagination + `getPageRange`
  label). Detail is fetched directly via
  `residenceApi.getHousehold`/`getResident` (+ `listResidenceChanges` bare
  array for the resident view history; change-modal member lists from
  `getHousehold(...).members`). `TempTable` toggles temp-residences /
  temp-absences and carries householdId + current filters.
- `ServerTable` (shared, not in this folder) — `toFormError`/`isFormError`
  live in `components/tables/ServerTable.js` (shared with the apartment screen).
- `HouseholdModal.js` — create (head-mode toggle: new person with gender
  select MALE/FEMALE + residenceType + optional temporaryResidence, or
  existing residentId with optional newHead+relations editor), edit
  (`{moveInDate}` only), view (apartmentCode, head, activeMemberCount,
  members), and `MoveOutHouseholdModal` (moveOutDate + note).
- `ResidentModal.js` — create under a household (new person with
  BIRTH/MOVE_IN changeType — BIRTH sends no changeDate — or reactivation by
  residentId; gender select; optional temporaryResidence), edit (exactly
  `{fullName,dateOfBirth,gender,idNumber,relationToHead}`; HEAD transitions
  blocked client-side), view (status + change history + "Add change").
  `ResidenceChangeModal` accepts only DEATH/MOVE_OUT/TRANSFER/HEAD_CHANGE
  with newHead/relations editors (`validateResidenceChange`); after a
  successful change the detail is reopened with refreshed history.
- `TempModal.js` — create temp residence/absence; validates
  `toDate >= fromDate` client-side; 409 CONFLICT (overlap) surfaces via
  `parseApiError` and keeps the form open with its values.
- `FilterModal.js` — household (keyword/apartmentId/active) and resident
  (keyword/householdId/apartmentId/status/residenceType) server filters.
- `ColumnsData.js` — column configs (response fields incl.
  apartmentCode/head/activeMemberCount/residentFullName) + relation/
  residenceType/gender/status/change-type value lists.

## Protections

Writes are gated by `can(role, ACTIONS.RESIDENCE_WRITE)` (ADMIN/STAFF per
residence.md); ACCOUNTANT sees reads only. Routing:
`routes.js` registers `/admin/residence` (Quản lý cư dân) and
`constants/policy.js:ROUTE_POLICIES` maps it to `ACTIONS.RESIDENCE_READ`.
Errors never clear the form: field errors render per field, other server
messages (incl. 409 overlaps and 422 HOUSEHOLD_ENDED/RESIDENT_INACTIVE/
NEW_HEAD_REQUIRED/INVALID_RELATIONS) render as the summary. Nested server
paths are remapped in the modals (`head.*`/`head.temporaryResidence.*`/
`head.newHead.relations[i].*` → head/temp/relation-row fields;
`temporaryResidence.*` → `temp*` in ResidentModal; `newHead.*`/`relations[i].*`
in ResidenceChangeModal) via the exported `map*ServerField` helpers, and the
tables pass a mapped-field predicate to `toFormError` so any unmapped
`errors[]` entry still surfaces `parsed.message` as the summary.

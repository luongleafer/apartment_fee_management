# src/views/admin/apartment/ — apartment management

Parent rules: [../AGENTS.md](../AGENTS.md). Data layer:
`services/residenceApi.js` (apartments + apartment owners),
`hooks/admin/useAdminApartments.js`.

> Apartments and apartment owners (M2-01..M2-04, M2-14..M2-17) against the
> residence.md data tables and ADR 0008. The backend endpoints are 🟡
> planned, so this screen is verified against contract mocks, not a real
> endpoint yet. Caveat: residence.md gives no request/response examples
> (TODO line 314) — the apartment list filter param names
> (`keyword`/`type`/`status`/`floor`), the `GET /apartments/floors` response
> shape, and the apartment/owner body shapes are documented assumptions
> kept only in `services/residenceApi.js`; re-verify when the owner examples
> land. Excel export (M2-05, 🟡 mock-verified): "Export Excel" in the
> `ServerTable` header (`headerExtra`, `ApartmentTable.handleExport`) calls
> `residenceApi.exportApartments` with the current list filters and saves the
> blob via `utils/download.js:saveBlobAsFile`; gated by
> `can(role, ACTIONS.RESIDENCE_EXPORT)` (ADMIN/STAFF) as `canExport` from
> `index.jsx`; errors toast via `parseExportError` and keep the table.
> `/admin/resident` is account administration (`user/`), `/admin/residence`
> is households/residents — this screen is the distinct `/admin/apartment`
> prefix.

## Files

- `index.jsx` — page. Holds server params `{keyword,type,status,floor,page,size,sort}`,
  calls `useApartmentsQuery`, renders `ApartmentTable`; current user from
  `useMeQuery` (fallback stored user) for `RESIDENCE_WRITE` gating.
- `ApartmentTable.js` — server-page table on the shared
  `components/tables/ServerTable` (no client slicing/search/sort, no
  checkbox selection, no batch status, no local row copy). Columns:
  code/floor/areaM2/type/status (`formatEnumLabel`; areaM2 as-is). Row
  actions: View, Owners, Edit, Delete (ConfirmModal, writes only; server
  409/message surfaces, table kept). Detail is fetched directly via
  `residenceApi.getApartment`.
- `ApartmentModal.js` — create/edit/view form with target fields
  `{code,floor,areaM2,type}` (`STANDARD`|`PENTHOUSE` only; no `PENHOUSE`/
  `KIOT`/manual status). Floor is a `FormSelect` from
  `useApartmentFloorsQuery` when options are non-empty, numeric `FormInput`
  fallback otherwise. No status field in create/edit (derived, rule 2);
  view shows the server status read-only. Client validation:
  code/floor/areaM2/type required, floor positive int, areaM2 > 0; errors
  via `parseApiError` field mapping, form kept on error.
- `ApartmentOwnerModal.js` — owners list for the apartment
  (`useApartmentOwnersQuery`, "Current owners only" toggle maps to
  `?current=true`), create form (fullName*, phone, idNumber, residentId
  optional, isPrimary checkbox "Primary representative (fee notices)",
  fromDate*, toDate optional with >=fromDate validation), and edit form
  (incl. closing toDate for a transfer, ADR 0008). No delete. 409 (e.g.
  second primary) surfaces keeping the form. Writes gated by
  `RESIDENCE_WRITE`; ACCOUNTANT sees the list read-only.
- `FilterModal.js` — thin config over the shared `FilterModal`: type select,
  status select (`VACANT`|`OCCUPIED`), floor select from the floors query
  when available (input fallback), feeding server params with page reset
  to 0. Keyword search lives in the table search box.
- `ColumnsData.js` — target column configs (`code`, `floor`, `areaM2`,
  `type`, `status`) + type/status value lists. (Owner columns are hardcoded
  in `ApartmentOwnerModal.js`, not here.) The legacy
  `variables/columnsData` re-export is gone from this folder.

## Protections

Writes are gated by `can(role, ACTIONS.RESIDENCE_WRITE)` (ADMIN/STAFF per
residence.md); ACCOUNTANT sees reads only (including the owners list).
Residents/households are managed in `views/admin/residence` — this folder
no longer renders residents (M2-14). Errors never clear the form: field
errors render per field, other server messages (incl. 409) render as the
summary.

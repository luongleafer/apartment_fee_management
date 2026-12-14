# src/views/admin/apartment/ — apartment management

Parent rules: [../AGENTS.md](../AGENTS.md). Data layer:
`services/residenceApi.js` (apartments + apartment owners),
`hooks/admin/useAdminApartments.js`.

> Apartments and apartment owners (M2-01..M2-04, M2-14..M2-17) against the
> [residence.md Contract section :332-431](../../../../../docs/knowledge-base/modules/residence.md#contract-căn-hộ-và-chủ-sở-hữu)
> + ADR 0008. The backend apartment/owner endpoints are 🟢 implemented per
> residence.md API table :301-306, :309-311, mock-verified and live-smoked
> 2026-12-14 (recorded H2 smoke; see PROGRESS M2-01..M2-04/M2-16/M2-17
> evidence). Excel export (M2-05, 🟢 per NEW_residence PR3 — mock-verified):
> "Export Excel" in the `ServerTable` header (`ApartmentTable.handleExport`,
> gated by `RESIDENCE_EXPORT` via `canExport` from `index.jsx`) — mechanism
> in [hooks/AGENTS.md](../../../hooks/AGENTS.md) (`useBlobExport`).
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
  `KIOT`/manual status). Floor is always a numeric `FormInput` here
  (`FilterModal` keeps its floors select). Create adds a repeatable owners
  editor (exactly one primary, add/remove rows, nested `owners[i].field`
  errors mapped per row); edit never shows/sends owners. No status field in
  create/edit (derived, rule 2); view shows the server status read-only.
  Client validation: code pattern/floor/areaM2 (max 2 decimals)/type
  required, floor positive int, areaM2 > 0; errors via `parseApiError`
  field mapping, form kept on error.
- `ApartmentOwnerModal.js` — owners list for the apartment
  (`useApartmentOwnersQuery`, bare array in server order, no pager;
  "Current owners only" toggle maps to `?current=true`), create form
  (fullName*, phone, idNumber, isPrimary checkbox "Primary representative
  (fee notices)", fromDate*), and edit form (incl. closing toDate for a
  transfer, ADR 0008; toDate field only in edit). No delete, no residentId.
  Ended owners (toDate set) have a disabled Edit button. Server errors
  (incl. generic `409 CONFLICT` surfacing on the UNIQUE/flush path, keeping
  the form; no `version` is sent — see PROGRESS M2-17) surface keeping the form; a new primary
  demotes the previous server-side. Writes gated by `RESIDENCE_WRITE`;
  ACCOUNTANT sees the list read-only.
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

# src/views/admin/apartment/ — apartment management

Parent rules: [../AGENTS.md](../AGENTS.md). Data layer:
`services/adminApi.js` (`apartmentsApi`), `hooks/admin/useAdminApartments.js`.

> **Legacy baseline:** This folder still targets the legacy apartment
> endpoints and editable status/kiosk fields until M2-01..M2-05 migrate it to
> [residence.md](../../../../../docs/knowledge-base/modules/residence.md)
> (`STANDARD`/`PENTHOUSE`, derived `VACANT`/`OCCUPIED`, server pagination,
> `/apartments/export`). The target contract also covers apartment ownership
> per ADR 0008 (`GET/POST /apartments/{id}/owners`, `PUT /apartment-owners/{id}`,
> all 🟡 planned) — ledger rows M2-16/M2-17 in
> [PROGRESS.md](../../../../PROGRESS.md); the backend endpoints do not exist yet.

## Files

- `index.jsx` — page. Holds `filters`, calls `useApartmentsQuery`, renders
  `ApartmentTable` with columns from `ColumnsData`.
- `ApartmentTable.js` — main screen:
  - client-side search (300 ms debounce), TanStack sorting, 5 rows/page;
  - checkbox selection, Select All / Deselect All;
  - batch "Set Status" (`OCCUPIED`, `VACANT`, `RENT`) via `ConfirmModal`;
  - create/edit/view through `ApartmentModal`;
  - "view residents" opens `components/profile/UserListModal` after
    `apartmentsApi.viewResidents(id)`;
  - filters via the local `FilterModal`;
  - mutations from `useApartmentMutations`.
- `ApartmentModal.js` — create/edit/view form. `apartmentNumber` is read-only in
  edit mode. Fields: apartment number, room number, type
  (`PENHOUSE`/`STANDARD`/`KIOT`), floor, area, status
  (`OCCUPIED`/`RENT`/`VACANT`). View mode is read-only.
- `FilterModal.js` — config for the shared `FilterModal`: apartment number,
  room number, floors, min/max area, status, type. `pipeFields` are floors,
  status, type.
- `ColumnsData.js` — re-exports all shared column configs from
  `variables/columnsData` (`columnsAppartmentDataColumns` is the one used here).
- `AppartmentIconButton.js` — action column: view residents + edit.

## Gotchas

- The filter placeholder (`FilterModal.js`) spells `PENTHOUSE` while the modal
  (`ApartmentModal.js`) uses the legacy `PENHOUSE` — keep this mismatch in mind
  until M2-03 aligns both to `PENTHOUSE`.
- The `Appartment` spelling (double p) is existing public naming; renaming it
  touches imports and is best done as a deliberate refactor.
- `PENHOUSE` is the legacy spelling used by the current form/template; M2-03
  replaces it with `PENTHOUSE` and removes `KIOT` and manual status per
  [residence.md](../../../../../docs/knowledge-base/modules/residence.md#api-nháp) /
  [03-erd.md](../../../../../docs/knowledge-base/03-erd.md).
- The table keeps a local copy of rows for instant UI updates; the query
  invalidation from mutations remains the source of truth.

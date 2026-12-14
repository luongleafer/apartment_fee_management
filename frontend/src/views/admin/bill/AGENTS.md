# src/views/admin/bill/ — bill management

Parent rules: [../AGENTS.md](../AGENTS.md). Data layer:
`services/adminApi.js` (`billsApi`), `hooks/admin/useAdminBills.js`.

> **Legacy baseline:** this folder is the legacy manual-bill screen until M4.
> The target obligations/payments contract — including the removal of manual
> bill CRUD — is owned by
> [billing.md#api](../../../../../docs/knowledge-base/modules/billing.md#api) (periods in
> [fee.md](../../../../../docs/knowledge-base/modules/fee.md)). Note ADR 0009
> ([00-overview item 6](../../../../../docs/knowledge-base/00-overview.md#các-điểm-cần-chốt),
> settled): billing.md is now apartment-scoped (`apartment_id NOT NULL` :28,
> `household_id` snapshot :29; payment `apartment_id` :55). ONLY residue vs
> ADR 0009: `GET /households/{id}/obligations` (table :120, section :216) +
> `householdId` in the `POST /payments` body (:237). That
> conflict is flagged for the billing owner (Lượng) in PROGRESS open decision 7; do not
> guess a replacement path here.

## Files

- `index.jsx` — page. Holds `filters`, calls `useBillsQuery`, renders
  `BillTable` with `columnsBillDataColumns`.
- `BillTable.js` — main screen:
  - search (300 ms debounce), sorting, 5 rows/page, selection;
  - "New Bill" create modal, edit/view via `billsApi.view(id)`;
  - batch status update (`PAID`, `UNPAID`, `PENDING`) via `ConfirmModal`;
  - action column handles delete and payment verification;
  - mutations from `useBillMutations`.
- `BillModal.js` — create/edit/view form. Fields: apartment number, bill type
  (`FIXED_COST`/`SERVICE_COST`), due date, description, amount (VND). View mode
  is read-only.
- `FilterModal.js` — shared-filter config: apartment number, description,
  min/max amount, bill type, due-date range, status, floors. `floors` is a pipe
  field.
- `ColumnsData.js` — re-exports all shared column configs from
  `variables/columnsData` (`columnsBillDataColumns` is the one used here).
- `IconButton.js` — action column: view, edit, delete (with loading/success
  states), and "Verify" payment for `UNPAID` bills (confirm modal →
  `confirmPayment`, sets row status to `PAID`).

## Gotchas

- Payment verification is only offered when `row.status === 'UNPAID'`; paid rows
  show a disabled "Verified" button.
- `BillTable` still initialises `newUser` with user-shaped keys
  (`name`, `password`, `role`, …). It is harmless leftover from the template but
  is a cleanup candidate; don't build on those keys.
- `BillModal` uses `mode !== 'non'` in its empty-form helper; preserve behavior
  unless refactoring the modal deliberately.
- Delete uses the mutation's mutation function (`removeBill.mutateAsync(id)`);
  keep the mutation variable shape from `useBillMutations`.

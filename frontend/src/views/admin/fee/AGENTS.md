# src/views/admin/fee/ — fee types and periods

Parent rules: [../../../../AGENTS.md](../../../../AGENTS.md), [../AGENTS.md](../AGENTS.md).
Contract (Vietnamese source of truth): [fee.md](../../../../../docs/knowledge-base/modules/fee.md).

> Integrated under `/admin/fee`; endpoint shapes and state rules follow
> [fee.md](../../../../../docs/knowledge-base/modules/fee.md). UI verification is
> fixture/mock-based; backend smoke remains separate evidence.

## Files

- `FeeTypeList.jsx` — server-paged fee-type list on the shared
  `components/tables/ServerTable` (columns in `ColumnsData.js`); write
  actions are prop-driven (`canWrite`). The fee-type name search goes
  through ServerTable's keyword, mapped to the `name` param here. This is
  the dual-prop consumer: search goes through `onSearch` (keyword→`name`)
  while paging goes through `onPageChange`, which is why the name filter
  survives paging. `calcMethod`/`active` filters go via the shared
  `FilterModal` (`onFilter` on ServerTable; wrapper `FeeTypeFilterModal`
  in `FilterModal.jsx`); the name search stays in the ServerTable search
  box (keyword→`name`), and `active` is coerced to a boolean in
  `handleFilterSuccess`, which merges into current params so `name` survives.
- `FeeTypeModal.jsx` — create/edit using `name`, `calcMethod`, `unitPrice`,
  and PATCH `isActive`.
- `PeriodList.jsx` — server-paged list and detail pane; the main list is on
  the shared `components/tables/ServerTable` (columns in `ColumnsData.js`)
  and paginates via `onPageChange` without a search box, since
  `GET /periods` has no keyword filter (only `type`/`status`). The
  `type`/`status` filters go via the shared `FilterModal` (`onFilter` on
  ServerTable; wrapper `PeriodFilterModal` in `FilterModal.jsx`). The
  period-fees detail pane remains a hand-built bare-array table. Detail
  fetches period fees separately and composes publish/close/notice actions.
- `FilterModal.jsx` — thin wrappers over the shared
  `components/modals/FilterModal`: `FeeTypeFilterModal` (`calcMethod`,
  `active`) and `PeriodFilterModal` (`type`, `status`). Neither calls the
  API; parents pick known keys, coerce/reset page, and never forward
  `filterLogic`.
- `ColumnsData.js` — column config (`feeTypeColumns`, `periodColumns`) for
  the ServerTable-backed fee lists.
- `PeriodModal.jsx` — period fields use `paymentDueDate`; DRAFT edits fee
  selection and `overrideUnitPrice`, OPEN permits only name/due-date edits,
  CLOSED is read-only. Clearing `overrideUnitPrice` is blocked for a fee
  already in the period (backend treats null/omitted as "keep existing
  period price", fee.md PATCH `/periods/{id}/fees` — no reset semantics);
  empty remains valid only when adding a new fee.
  The effective-date rule for overrides is open decision 5 — the field is
  presentational only; do not encode a disabling rule here.
- `index.jsx` — re-exports.

Transport: `services/feeApi.js`; hooks: `hooks/admin/useAdminFee.js`;
query keys: `services/adminKeys.js`. Route and action policy live in
`routes.js` and `constants/policy.js`.

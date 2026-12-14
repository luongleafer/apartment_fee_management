# src/views/admin/fee/ — fee types and periods

Parent rules: [../../../../AGENTS.md](../../../../AGENTS.md), [../AGENTS.md](../AGENTS.md).
Contract (Vietnamese source of truth): [fee.md](../../../../../docs/knowledge-base/modules/fee.md).

> Integrated under `/admin/fee`; endpoint shapes and state rules follow
> [fee.md](../../../../../docs/knowledge-base/modules/fee.md). UI verification is
> fixture/mock-based; backend smoke remains separate evidence.

## Files

- `FeeTypeList.jsx` — server-paged fee-type list; write actions are
  prop-driven (`canWrite`).
- `FeeTypeModal.jsx` — create/edit using `name`, `calcMethod`, `unitPrice`,
  and PATCH `isActive`.
- `PeriodList.jsx` — server-paged list and detail pane; detail fetches period
  fees separately and composes publish/close/notice actions.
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

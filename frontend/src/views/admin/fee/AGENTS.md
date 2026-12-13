# src/views/admin/fee/ — fee types and periods (boilerplate)

Parent rules: [../../../../AGENTS.md](../../../../AGENTS.md), [../../admin/AGENTS.md](../AGENTS.md).
Contract (Vietnamese source of truth): [fee.md](../../../../docs/knowledge-base/modules/fee.md).

> M3 Tier-1 boilerplate only (new files, not routed). Endpoints are 🟡 planned
> in fee.md; guessed DTO shapes are quarantined in `services/feeApi.js`
> (header comment there). Mock-verified only — real-endpoint verification pending.
> No task is marked done by this scaffolding.

## Files

- `FeeTypeList.jsx` — plain Chakra table (no `ServerTable`); write buttons are
  prop-driven (`canWrite`, default hidden; M3-06 gating).
- `FeeTypeModal.jsx` — create/edit via props (`initialValues`/`onSave`/`isSaving`/`serverErrors`).
- `PeriodList.jsx` — list + detail pane of `periodFees`; edit shown for DRAFT only (display rule).
- `PeriodModal.jsx` — period fields + dynamic period-fee rows (`unitPriceOverride`, empty = null).
  The effective-date rule for overrides is open decision 5 — the field is
  presentational only; do not encode a disabling rule here.
- `index.jsx` — re-exports.

Transport: `services/feeApi.js`; hooks: `hooks/admin/useAdminFee.js` (local
`feeKeys`). Integration TODO: register routes/policy, move keys to
`services/adminKeys.js` when this branch merges.

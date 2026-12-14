# src/views/admin/billing/ — obligations and payments

Parent rules: [../../../../AGENTS.md](../../../../AGENTS.md), [../../admin/AGENTS.md](../AGENTS.md).
Contract (Vietnamese source of truth): [billing.md](../../../../docs/knowledge-base/modules/billing.md).

> Integrated at `/admin/bill`; billing endpoints remain 🟡 planned and UI
> verification is fixture/mock-based.
> ADR 0009: obligations/payments attach to the apartment (`householdId` is a
> snapshot / frozen-example fallback only — see `PAYMENT_SCOPE_FIELD`).
> M4-05 (`GET /households/{id}/obligations`), M4-14 and M4-15 are NOT done here.
> The legacy manual-bill screen and mutation transport have been removed.

## Files

- `ObligationsList.jsx` / `ObligationDetail.jsx` — server-paged obligations
  and GET-backed detail; display `apartmentId ?? householdId`.
- `PaymentForm.jsx` + `paymentValidation.js` — staged validation UI only.
  Submission is deliberately unwired until decision 7 resolves the payment
  scope/request conflict.
- `PaymentsList.jsx` — server-paged list, receipt printing, ADMIN-only cancel.
- `PaymentCancelModal.jsx` — mandatory reason; renders nothing when `canCancel` is false.
- `ReceiptPrintView.jsx` / `PeriodNoticePrintView.jsx` — browser-print views
  over JSON returned by the API (notice payload shape remains undocumented).
- `PeriodActions.jsx` — publish/close with `ConfirmModal`; `409 PERIOD_ALREADY_PUBLISHED` shown inline.
- `index.jsx` — re-exports.

Transport: `services/billingApi.js`; hooks: `hooks/admin/useAdminBilling.js`;
query keys: `services/adminKeys.js`. Route and action policy live in
`routes.js` and `constants/policy.js`.

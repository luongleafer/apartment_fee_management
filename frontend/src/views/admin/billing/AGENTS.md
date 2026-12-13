# src/views/admin/billing/ — obligations and payments (boilerplate)

Parent rules: [../../../../AGENTS.md](../../../../AGENTS.md), [../../admin/AGENTS.md](../AGENTS.md).
Contract (Vietnamese source of truth): [billing.md](../../../../docs/knowledge-base/modules/billing.md).

> M4 Tier-1 boilerplate only (new files, not routed). Endpoints are 🟡 planned;
> guessed shapes are quarantined in `services/billingApi.js`. Mock-verified
> only — real-endpoint verification pending. No task is marked done.
> ADR 0009: obligations/payments attach to the apartment (`householdId` is a
> snapshot / frozen-example fallback only — see `PAYMENT_SCOPE_FIELD`).
> M4-05 (`GET /households/{id}/obligations`), M4-14 and M4-15 are NOT done here.
> Legacy `views/admin/bill/*` is untouched.

## Files

- `ObligationsList.jsx` / `ObligationDetail.jsx` — server-paged obligations; display `apartmentId ?? householdId`.
- `PaymentForm.jsx` + `paymentValidation.js` — full/partial payments, obligation
  and voluntary items, client overpayment validation (pure logic, no React).
- `PaymentsList.jsx` — payments list stub.
- `PaymentCancelModal.jsx` — mandatory reason; renders nothing when `canCancel` is false.
- `ReceiptPrintView.jsx` / `PeriodNoticePrintView.jsx` — browser-print views over JSON props.
- `PeriodActions.jsx` — publish/close with `ConfirmModal`; `409 PERIOD_ALREADY_PUBLISHED` shown inline.
- `index.jsx` — re-exports.

Transport: `services/billingApi.js`; hooks: `hooks/admin/useAdminBilling.js`
(local `billingKeys`). Integration TODO: register routes/policy, move keys to
`services/adminKeys.js`, replace legacy bill screens at merge.

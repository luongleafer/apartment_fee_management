# src/views/admin/billing/ — obligations and payments

Parent rules: [../../../../AGENTS.md](../../../../AGENTS.md), [../../admin/AGENTS.md](../AGENTS.md).
Contract (Vietnamese source of truth): [billing.md](../../../../docs/knowledge-base/modules/billing.md).

> Integrated at `/admin/bill` (`BillingPage`: obligations + payments tabs);
> billing endpoints remain 🟡 planned and UI verification is
> fixture/mock-based.
> ADR 0009: obligations/payments attach to the apartment (`householdId` is a
> snapshot / frozen-example fallback only).
> `PaymentForm.jsx` is still unmounted/staged — submission is unwired pending
> decision 7. `PaymentCancelModal.jsx` is likewise unwired (no mutation)
> pending decision 8. M4-15 is v2 and not done here.
> The legacy manual-bill screen and mutation transport have been removed
> (M4-14); `views/admin/bill/` now holds only its `AGENTS.md`.

## Files

- `BillingPage.jsx` — mounted at `/admin/bill`; obligations + payments tabs;
  derives `canPrintReceipt` via `can(role, ACTIONS.BILLING_PRINT)` and threads
  it into `PaymentsList`. `PaymentForm` is not mounted here.
- `ObligationsList.jsx` / `ObligationDetail.jsx` — server-paged obligations
  and GET-backed detail; display `apartmentId ?? householdId`.
- `PaymentForm.jsx` + `paymentValidation.js` — staged validation UI only
  (unmounted). Submission is deliberately unwired until decision 7 resolves
  the payment scope/request conflict.
- `PaymentsList.jsx` — server-paged list; receipt button only when the
  `canPrintReceipt` prop is true (ADMIN/ACCOUNTANT per `BILLING_PRINT`).
- `PaymentCancelModal.jsx` — mandatory reason; renders nothing when `canCancel` is false.
  Unwired: no cancel mutation until decision 8 reconciles POST vs PATCH.
- `ReceiptPrintView.jsx` / `PeriodNoticePrintView.jsx` — browser-print views
  over JSON returned by the API (notice payload shape remains undocumented).
- `PeriodActions.jsx` — publish/close with `ConfirmModal`; server errors
  (e.g. `409 PERIOD_PUBLISHED`) shown inline via `parseApiError`.
- `index.jsx` — re-exports.

Transport: `services/billingApi.js`; hooks: `hooks/admin/useAdminBilling.js`;
query keys: `services/adminKeys.js`. Route and action policy live in
`routes.js` and `constants/policy.js`.

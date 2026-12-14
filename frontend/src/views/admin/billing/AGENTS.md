# src/views/admin/billing/ — obligations and payments

Parent rules: [../../../../AGENTS.md](../../../../AGENTS.md), [../AGENTS.md](../AGENTS.md).
Contract (Vietnamese source of truth): [billing.md](../../../../../docs/knowledge-base/modules/billing.md).

> Integrated at `/admin/bill` (`BillingPage`: obligations + payments tabs);
> billing endpoints remain 🟡 planned and UI verification is
> fixture/mock-based.
> ADR 0009: obligations/payments attach to the apartment (`householdId` is a
> server snapshot field in responses only — a documented response field at
> billing.md:32,61,264,433, never a request fallback).
> `PaymentForm.jsx` is still unmounted/staged — submission is unwired pending
> implementation (the `POST /payments` contract is documented 🟡 with
> `apartmentId`, billing.md:336-366). `PaymentCancelModal.jsx` is likewise
> unwired (no mutation) pending implementation; cancel is documented as
> `POST /payments/{id}/cancel` (billing.md:147,541). M4-15 is v2 and not done here.
> The legacy manual-bill screen and mutation transport have been removed
> (M4-14); `views/admin/bill/` now holds only its `AGENTS.md`.

## Files

- `BillingPage.jsx` — mounted at `/admin/bill`; obligations + payments tabs;
  derives `canPrintReceipt` via `can(role, ACTIONS.BILLING_PRINT)` and threads
  it into `PaymentsList`. `PaymentForm` is not mounted here.
- `ObligationsList.jsx` / `ObligationDetail.jsx` — server-paged obligations
  and GET-backed detail; display nested `apartment.code`/`apartment.id` per
  contract (billing.md:259-276), with flat fallbacks only.
- `PaymentForm.jsx` + `paymentValidation.js` — staged validation UI only
  (unmounted). Submission is not yet implemented (M4-06); the contract is
  documented 🟡 (`apartmentId`, billing.md:361-366).
- `PaymentsList.jsx` — server-paged list (the `GET /payments` list endpoint
  is undocumented in billing.md; assumption-only, raw response); receipt
  button only when the `canPrintReceipt` prop is true (ADMIN/ACCOUNTANT per
  `BILLING_PRINT`).
- `PaymentCancelModal.jsx` — mandatory reason; renders nothing when `canCancel` is false.
  Unwired: no cancel mutation implemented yet (M4-12); cancel is documented
  as `POST /payments/{id}/cancel` (billing.md:541).
- `ReceiptPrintView.jsx` / `PeriodNoticePrintView.jsx` — browser-print views
  over JSON returned by the API (notice payload shape remains undocumented).
- `PeriodActions.jsx` — publish/close with `ConfirmModal`; server errors
  (e.g. `409 PERIOD_PUBLISHED`) shown inline via `parseApiError`.
- `index.jsx` — re-exports.

Transport: `services/billingApi.js`; hooks: `hooks/admin/useAdminBilling.js`;
query keys: `services/adminKeys.js`. Route and action policy live in
`routes.js` and `constants/policy.js`.

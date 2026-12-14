# src/views/admin/billing/ — obligations and payments

Parent rules: [../../../../AGENTS.md](../../../../AGENTS.md), [../AGENTS.md](../AGENTS.md).
Contract (Vietnamese source of truth): [`frontend/NEW_billing.md`](../../../../../NEW_billing.md)
(wins over `docs/knowledge-base/modules/billing.md` where they differ).

> Integrated at `/admin/bill` (`BillingPage`: obligations + payments tabs).
> Billing endpoints are 🟢 per NEW_billing.md except notices and
> utility-bills, which are 🟡 planned (mock/transport only).
> ADR 0009 / NEW: obligations/payments attach to the apartment
> (`householdId` is a server snapshot in responses only, never sent).
> There is NO `GET /payments` list endpoint — payments are looked up by id
> (`PaymentDetailLookup`). `PaymentForm` is a single-payment form mounted in
> the Thanh toán tab, gated by `PAYMENT_RECORD` (ADMIN/ACCOUNTANT).
> `PaymentCancelModal` is wired in the lookup (ADMIN only, POST cancel).
> M4-15 utility-bill import is v2 (transport only, no UI).

## Files

- `BillingPage.jsx` — mounted at `/admin/bill`; obligations + payments tabs;
  payment form gated by `can(role, ACTIONS.PAYMENT_RECORD)`, cancel gated by
  `PAYMENT_CANCEL` (ADMIN). Receipt lookup has NO `BILLING_PRINT` gate
  (`GET /payments/{id}` is role=all per NEW; `BILLING_PRINT` still gates
  period notices in `views/admin/fee/PeriodList.jsx`).
- `ObligationsList.jsx` / `ObligationDetail.jsx` — server-paged obligations
  and GET-backed detail; NEW nested `collectionPeriod`/`feeType`/`apartment`
  shapes are primary, with flat id/code fields kept as defensive fallbacks
  only (not contract).
- `PaymentForm.jsx` + `paymentValidation.js` — single flat payment
  (`validateSinglePayment`): apartmentId, periodId, feeTypeId, optional
  obligationId (empty = voluntary), payerName (optional), method, note,
  integer-VND amount. Server errors (OVERPAYMENT/PERIOD_NOT_OPEN/
  CONFLICT_PAYMENT) keep the form values.
- `PaymentDetailLookup.jsx` — enter payment id → `useReceiptQuery` →
  `ReceiptPrintView` + (ADMIN & not CANCELLED) cancel button opening
  `PaymentCancelModal`; refetches detail after cancel.
- `PaymentCancelModal.jsx` — mandatory reason; renders nothing when
  `canCancel` is false; submits `cancelPayment(id, { reason })`.
- `ReceiptPrintView.jsx` / `PeriodNoticePrintView.jsx` — browser-print views
  over the NEW JSON shapes (receipt: primary shape only + status/
  cancelReason; notices: documented paginated content, no raw dump).
- `PeriodActions.jsx` — publish/close with `ConfirmModal`; publish success
  shows the `publishedObligations` count; server errors shown inline.
- `index.jsx` — re-exports.

Transport: `services/billingApi.js` (`createPayment`/`cancelPayment`/
`listHouseholdObligations`/`createUtilityBill` transport-only);
hooks: `hooks/admin/useAdminBilling.js`; query keys: `services/adminKeys.js`.
Route and action policy live in `routes.js` and `constants/policy.js`.

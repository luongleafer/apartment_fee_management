# src/views/admin/billing/ — obligations and payments

Parent rules: [../../../../AGENTS.md](../../../../AGENTS.md), [../AGENTS.md](../AGENTS.md).
Contract (Vietnamese source of truth):
[`docs/knowledge-base/modules/billing.md`](../../../../../docs/knowledge-base/modules/billing.md).

> Integrated at `/admin/bill` (`BillingPage`: obligations + payments tabs).
> Billing endpoints are 🟢 per billing.md except notices and
> utility-bills, which are 🟡 planned (mock/transport only).
> ADR 0009: obligations/payments attach to the apartment
> (`householdId` is a server snapshot in responses only, never sent).
> `GET /payments` is implemented by the backend (`PaymentController`,
> `isAuthenticated`; billing.md `GET /payments` filters) and listed by
> `PaymentsList`; its 'Xem' action feeds the id lookup/receipt
> (`PaymentDetailLookup`). `PaymentForm` is a single-payment form mounted in
> the Thanh toán tab, gated by `PAYMENT_RECORD` (ADMIN/ACCOUNTANT), with an
> obligation picker plus apartment/period/fee-type selects fed by the
> existing obligations/apartments/periods/fee-types lists; picking an
> obligation (in the form or via `ObligationsList`'s 'Xem' action) prefills
> apartment/period/fee-type and shows the remaining amount so client
> overpayment validation runs. Notices are a 🟡 mock in `billingApi.js`
> (no HTTP) until the backend lands.
> `PaymentCancelModal` is wired in the lookup (ADMIN only, POST cancel).
> M4-15 utility-bill import is v2 (transport only, no UI).

## Files

- `BillingPage.jsx` — mounted at `/admin/bill`; obligations + payments tabs;
  payment form gated by `can(role, ACTIONS.PAYMENT_RECORD)`, cancel gated by
  `PAYMENT_CANCEL` (ADMIN). Receipt lookup has NO `BILLING_PRINT` gate
  (`GET /payments/{id}` is role=all per billing.md; `BILLING_PRINT` still gates
  period notices in `views/admin/fee/PeriodList.jsx`).
- `ObligationsList.jsx` / `ObligationDetail.jsx` — server-paged obligations
  on the shared ServerTable (columns in `ColumnsData.js`; pagination via
  `onPageChange`, no search box since billing APIs have no keyword) and
  GET-backed detail; documented nested `collectionPeriod`/`feeType`/`apartment`
  shapes are primary, with flat id/code fields kept as defensive fallbacks
  only (not contract). Selection via the 'Xem' action button feeding
  `ObligationDetail` and the `onSelect` payment prefill. Filters go via the
  shared `FilterModal` (`onFilter` on ServerTable; wrapper
  `ObligationFilterModal` in `FilterModal.jsx`): all fields are applied
  together on submit (page → 0, ids are trimmed strings, `status` enum
  string); the parent picks known keys only and never forwards
  `filterLogic`.
- `PaymentsList.jsx` — server-paginated `GET /payments` table on the shared
  ServerTable (columns in `ColumnsData.js`; pagination via `onPageChange`,
  no search box since billing APIs have no keyword; filters:
  periodId/periodType/feeTypeId/feeTypeCalcMethod/paidFrom/paidTo/
  apartmentId); 'Xem' action button → `onSelect` →
  `PaymentDetailLookup` receipt/cancel. Filters go via the shared
  `FilterModal` (`onFilter` on ServerTable; wrapper `PaymentFilterModal`
  in `FilterModal.jsx`): all fields are applied together on submit
  (page → 0, ids are trimmed strings, `paidFrom`/`paidTo` datetime-local
  values are converted via `toLocalIsoInstant`); the parent picks known
  keys only and never forwards `filterLogic`.
- `FilterModal.jsx` — thin wrappers over the shared
  `components/modals/FilterModal`: `ObligationFilterModal`
  (apartmentId/periodId/feeTypeId/status) and `PaymentFilterModal`
  (apartmentId/periodId/feeTypeId/periodType/feeTypeCalcMethod/paidFrom/
  paidTo). Neither calls the API; parents seed them from the applied
  params (`initialValues`), pick known keys on submit, and reset page
  to 0.
- `ColumnsData.js` — column configs (`obligationColumns`, `paymentColumns`)
  for the ServerTable-backed billing lists.
- `PaymentForm.jsx` + `paymentValidation.js` — single flat payment
  (`validateSinglePayment`): obligation picker (optional, empty = voluntary)
  prefills apartmentId, periodId, feeTypeId selects; payerName (optional),
  method, note, integer-VND amount. Server errors
  (OVERPAYMENT/PERIOD_NOT_OPEN/CONFLICT_PAYMENT) keep the form values.
- `PaymentDetailLookup.jsx` — enter payment id → `useReceiptQuery` →
  `ReceiptPrintView` + (ADMIN & not CANCELLED) cancel button opening
  `PaymentCancelModal`; refetches detail after cancel.
- `PaymentCancelModal.jsx` — mandatory reason; renders nothing when
  `canCancel` is false; submits `cancelPayment(id, { reason })`.
- `ReceiptPrintView.jsx` / `PeriodNoticePrintView.jsx` — browser-print views
  over the billing.md JSON shapes (receipt: primary shape only + status/
  cancelReason; notices: documented paginated content, no raw dump).
- `PeriodActions.jsx` — publish/close with `ConfirmModal`; publish success
  shows the `publishedObligations` count; server errors shown inline.
- `index.jsx` — re-exports.

Transport: `services/billingApi.js` (`createPayment`/`cancelPayment`/
`listHouseholdObligations`/`createUtilityBill` transport-only);
hooks: `hooks/admin/useAdminBilling.js`; query keys: `services/adminKeys.js`.
Route and action policy live in `routes.js` and `constants/policy.js`.

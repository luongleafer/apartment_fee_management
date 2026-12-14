# src/views/admin/reporting/ — reports and statistics

Parent rules: [../../../../AGENTS.md](../../../../AGENTS.md), [../AGENTS.md](../AGENTS.md).
Contract (Vietnamese source of truth):
[`docs/knowledge-base/modules/reporting.md`](../../../../../docs/knowledge-base/modules/reporting.md).

> Mounted at `/admin/reports` (`ReportingPage`, route action
> `REPORT_VIEW` — all roles; exports are likewise available to all roles).
> Read-only: no create/edit/delete anywhere on this screen.

## Files

- `index.jsx` — `ReportingPage` with the two report tabs (`isLazy`, so the
  inactive tab's queries do not fire on first load).
- `ObligationReport.jsx` — "Báo cáo công nợ": aggregate cards from
  `GET /reports/obligations` (all filters incl. `unpaidOnly`/`overdue`) plus a
  server-paginated detail table reusing `GET /obligations` (`useObligationsQuery`)
  with only the direct filters (`periodId`/`feeTypeId`/`apartmentId`/`status`);
  the `unpaidOnly`/`overdue` note is shown when either is on. Export via
  `useBlobExport` → `exportObligationReport`.
- `PaymentReport.jsx` — "Báo cáo khoản nộp": stats from
  `GET /reports/payments` (incl. the `paidApartmentCount/totalApartments`
  participation ratio, `0/0` when there are no apartments; report errors
  show the backend `message` via `parseApiError`) plus a detail table
  reusing `GET /payments` (`usePaymentsQuery`) with `status=VALID`; an
  info Alert warns the detail may include cancelled payments until the
  backend supports the `status` filter, while aggregates/exports count
  VALID only. Export via `useBlobExport` → `exportPaymentReport`.
- `ReportSummaryCards.jsx` — dashboard summary cards from
  `GET /reports/summary` (`useReportSummaryQuery`); also rendered by
  `views/common/HomePage.jsx` (`/admin/dashboard`) above the intro content.
- `StatCard.jsx` — label/value card; money via `formatVnd`, counts via
  `formatCount` (`utils/formatters`).
- `FilterSelects.jsx` — period/fee-type/apartment selects fed by the existing
  list queries at `page: 0, size: 100` (`usePeriodsQuery`/`useFeeTypesQuery`/
  `useApartmentsQuery`, PaymentForm pattern).
- `index.test.jsx` — aggregate stats + detail, filter→query, payment ratio
  and `INVALID_DATE_RANGE` message display.

Transport: `services/reportingApi.js`; hooks: `hooks/admin/useAdminReporting.js`;
query keys: `services/adminKeys.js` (`reports`). Route and action policy live in
`routes.js` and `constants/policy.js`. Note: `GET /payments` `status` is
planned in billing.md (the backend controller does not bind it yet) — the
detail query sends `status=VALID` per reporting.md so it reconciles 1-1 once
the backend adds the parameter.

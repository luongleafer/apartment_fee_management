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
  the `unpaidOnly`/`overdue` note is shown when either is on. Filters are
  applied via the shared `components/modals/FilterModal` wrapper
  (`FilterModal.jsx`): opened from the detail `ServerTable`'s `onFilter`,
  seeded from the applied filters, and `unpaidOnly`/`overdue` are boolean
  selects (Có / Không chọn) mapped to explicit booleans (aggregates/export
  only; the detail
  query excludes them). Export via `useBlobExport` →
  `exportObligationReport`, rendered as an `ActionButton` in the detail
  `ServerTable` `headerExtra` and driven by the applied filters. The detail
  table renders via the shared `components/tables/ServerTable` (title "Chi
  tiết công nợ" replaces the former heading; pagination via `onPageChange`
  → the separate detail `page` state; no search box and no `renderActions` —
  read-only detail).
- `PaymentReport.jsx` — "Báo cáo khoản nộp": stats from
  `GET /reports/payments` (incl. the `paidApartmentCount/totalApartments`
  participation ratio, `0/0` when there are no apartments; report errors
  show the backend `message` via `parseApiError`) plus a detail table
  reusing `GET /payments` (`usePaymentsQuery`) with `status=VALID`; an
  info Alert warns the detail may include cancelled payments until the
  backend supports the `status` filter, while aggregates/exports count
  VALID only. Filters are applied via the shared
  `components/modals/FilterModal` wrapper (`FilterModal.jsx`): opened from
  the detail `ServerTable`'s `onFilter` and seeded from the applied filters
  (`status=VALID` is forced only in the detail query params, never in the
  applied filters sent to aggregates/export). Export via `useBlobExport` →
  `exportPaymentReport`, rendered as an `ActionButton` in the detail
  `ServerTable` `headerExtra` and driven by the applied filters. The detail
  table renders via the shared `components/tables/ServerTable` (title
  "Chi tiết khoản nộp hợp lệ" replaces the former heading; pagination via
  `onPageChange` → the separate detail `page` state; no search box and no
  `renderActions` — read-only detail).
- `ColumnsData.js` — column configs (`obligationReportColumns`,
  `paymentReportColumns`) for the ServerTable-backed reporting detail tables.
- `ReportSummaryCards.jsx` — dashboard summary cards from
  `GET /reports/summary` (`useReportSummaryQuery`); also rendered by
  `views/common/HomePage.jsx` (`/admin/dashboard`) above the intro content.
- `StatCard.jsx` — label/value card; money via `formatVnd`, counts via
  `formatCount` (`utils/formatters`).
- `FilterModal.jsx` — `ObligationReportFilterModal` /
  `PaymentReportFilterModal`: thin wrappers over the shared
  `components/modals/FilterModal`. Period/fee-type/apartment options are
  built by each report from the existing list queries at `page: 0,
  size: 100` (`usePeriodsQuery`/`useFeeTypesQuery`/`useApartmentsQuery`,
  PaymentForm pattern) and passed as props; a dynamic field is only given
  `options` (with the `None` entry prepended) when its list is non-empty,
  otherwise it falls back to a text input.
- `index.test.jsx` — aggregate stats + detail, filter→query, payment ratio
  and `INVALID_DATE_RANGE` message display.

Transport: `services/reportingApi.js`; hooks: `hooks/admin/useAdminReporting.js`;
query keys: `services/adminKeys.js` (`reports`). Route and action policy live in
`routes.js` and `constants/policy.js`. Note: `GET /payments` `status` is
planned in billing.md (the backend controller does not bind it yet) — the
detail query sends `status=VALID` per reporting.md so it reconciles 1-1 once
the backend adds the parameter.

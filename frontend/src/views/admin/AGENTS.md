# src/views/admin/ — board management screens

Parent rules: [../AGENTS.md](../AGENTS.md). Milestones: [../../../TODO.md](../../../TODO.md).

| Folder       | Branch file                                | Route / purpose                                                                                  | Owning module doc |
| ------------ | ------------------------------------------ | ------------------------------------------------------------------------------------------------ | ----------------- |
| `apartment/` | [apartment/AGENTS.md](apartment/AGENTS.md) | `/admin/apartment` — server-paginated apartment CRUD + ADR 0008 owners (reads all roles, writes ADMIN/STAFF) | [residence.md](../../../../docs/knowledge-base/modules/residence.md) |
| `bill/`      | [bill/AGENTS.md](bill/AGENTS.md)           | Legacy route location; `/admin/bill` renders obligations/payments from `billing/` (no manual bill CRUD) | [billing.md](../../../../docs/knowledge-base/modules/billing.md), [fee.md](../../../../docs/knowledge-base/modules/fee.md) |
| `fee/`       | [fee/AGENTS.md](fee/AGENTS.md)             | `/admin/fee` — fee types and collection periods (🟢 per fee.md; writes ADMIN/ACCOUNTANT) | [fee.md](../../../../docs/knowledge-base/modules/fee.md) |
| `billing/`   | [billing/AGENTS.md](billing/AGENTS.md)     | Rendered at `/admin/bill` via `BillingPage` (obligations + payments tabs; single-payment form + detail lookup) | [billing.md](../../../../docs/knowledge-base/modules/billing.md) |
| `user/`      | [user/AGENTS.md](user/AGENTS.md)           | `/admin/users` — account-administration screen (ADMIN-only via policy)                           | [identity.md](../../../../docs/knowledge-base/modules/identity.md) |
| `residence/` | [residence/AGENTS.md](residence/AGENTS.md) | `/admin/residence` — households/residents/temporary stays (reads all roles, writes ADMIN/STAFF) | [residence.md](../../../../docs/knowledge-base/modules/residence.md) |
| `reporting/` | [reporting/AGENTS.md](reporting/AGENTS.md) | `/admin/reports` — obligation/payment reports, dashboard summary cards, Excel exports (read-only; all roles via `REPORT_VIEW`) | [reporting.md](../../../../docs/knowledge-base/modules/reporting.md) |

Screens follow the list/table/modal/filter pattern in `views/AGENTS.md`. Server
state comes from `hooks/admin/*`; transport comes from `services/billingApi.js`
for billing, `services/feeApi.js` for fee/period, `services/identityApi.js`
for `user/` account administration, `services/residenceApi.js` for `apartment/` and `residence/`,
`services/reportingApi.js` for `reporting/` (detail tables reuse
`services/billingApi.js` obligations/payments lists).
Residence writes (create/edit/move-out/change/temp-create, apartment
create/edit/delete/owner-write) are ADMIN/STAFF only via
`ACTIONS.RESIDENCE_WRITE`; reads are visible to all roles
(`ACTIONS.RESIDENCE_READ` on `/admin/residence` and `/admin/apartment`).

## Cross-cutting rules

- Account administration is ADMIN-only via `constants/policy.js`
  (`ACTIONS.ACCOUNT_MANAGE` on `/admin/users` in `routes.js`); self/last-admin
  guards are by account id in [user/guards.js](user/guards.js) (see
  [user/AGENTS.md](user/AGENTS.md) — the legacy notification composer was
  removed under M5-02).
- `OCCUPIED` is current (`VACANT`|`OCCUPIED` per residence.md:91), not legacy.
  Legacy spellings (`RENT`, `PENDING`, `THUONGTRU`, `TAMTRU`, …) survive only
  in not-yet-migrated screens — do not add them to
  migrated ones; target fields and enums are in
  [03-erd.md](../../../../docs/knowledge-base/03-erd.md) and each module's
  *Dữ liệu* section.
- Batch/destructive operations confirm via
  [ConfirmModal](../../components/modals/AGENTS.md) and surface errors following
  [services/AGENTS.md](../../services/AGENTS.md).
- The route/icon rule is in [src/AGENTS.md](../../AGENTS.md).

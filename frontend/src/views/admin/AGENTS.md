# src/views/admin/ — board management screens

Parent rules: [../AGENTS.md](../AGENTS.md). Milestones: [../../../TODO.md](../../../TODO.md).

| Folder       | Branch file                                | Route / purpose                                                                                  | Owning module doc |
| ------------ | ------------------------------------------ | ------------------------------------------------------------------------------------------------ | ----------------- |
| `apartment/` | [apartment/AGENTS.md](apartment/AGENTS.md) | `/admin/apartment` — apartment CRUD, residents, legacy batch status                              | [residence.md](../../../../docs/knowledge-base/modules/residence.md) |
| `bill/`      | [bill/AGENTS.md](bill/AGENTS.md)           | `/admin/bill` — legacy bill CRUD, batch status, payment verify (target M4: obligations/payments) | [billing.md](../../../../docs/knowledge-base/modules/billing.md), [fee.md](../../../../docs/knowledge-base/modules/fee.md) |
| `user/`      | [user/AGENTS.md](user/AGENTS.md)           | `/admin/resident` — legacy mixed resident/account screen (target M1/M2 splits them)              | [identity.md](../../../../docs/knowledge-base/modules/identity.md), [residence.md](../../../../docs/knowledge-base/modules/residence.md) |
| `utilities/` | [utilities/AGENTS.md](utilities/AGENTS.md) | Legacy batch bill creation screens (**not routed**)                                              | [billing.md](../../../../docs/knowledge-base/modules/billing.md) (v2) |

Screens follow the list/table/modal/filter pattern in `views/AGENTS.md`. Server
state comes from `hooks/admin/*`; transport comes from `services/adminApi.js`
(exception: the utilities screens call `api` directly — tracked as M5-05).

## Cross-cutting rules

- The hardcoded `admin` account guard is owned by
  [user/AGENTS.md](user/AGENTS.md#legacy-admin-protection); keep it in the legacy
  screens until M1-18/M1-19 replace it.
- Use the legacy enum spellings only in the current screens (`OCCUPIED`, `RENT`,
  `PENDING`, `THUONGTRU`, `TAMTRU`, …); target fields and enums are in
  [03-erd.md](../../../../docs/knowledge-base/03-erd.md) and each module's
  *Dữ liệu* section.
- Batch/destructive operations confirm via
  [ConfirmModal](../../components/modals/AGENTS.md) and surface errors following
  [services/AGENTS.md](../../services/AGENTS.md).
- `views/admin/utilities/` is not referenced by `routes.js` (M4-15 covers v2
  utility import); the route/icon rule is in
  [src/AGENTS.md](../../AGENTS.md).

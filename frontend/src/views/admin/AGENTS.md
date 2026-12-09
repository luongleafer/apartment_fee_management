# src/views/admin/ — board management screens

Parent rules: [../AGENTS.md](../AGENTS.md). Target migration plan:
[../../../TODO.md](../../../TODO.md).

| Folder       | Branch file                                | Route / purpose                                                                                  |
| ------------ | ------------------------------------------ | ------------------------------------------------------------------------------------------------ |
| `apartment/` | [apartment/AGENTS.md](apartment/AGENTS.md) | `/admin/apartment` — apartment CRUD, residents, legacy batch status                              |
| `bill/`      | [bill/AGENTS.md](bill/AGENTS.md)           | `/admin/bill` — legacy bill CRUD, batch status, payment verify (target M4: obligations/payments) |
| `user/`      | [user/AGENTS.md](user/AGENTS.md)           | `/admin/resident` — legacy mixed resident/account screen (target M1/M2 splits them)              |
| `utilities/` | [utilities/AGENTS.md](utilities/AGENTS.md) | Legacy batch bill creation screens (**not routed**)                                              |

Screens follow the list/table/modal/filter pattern in `views/AGENTS.md`. Server
state comes from `hooks/admin/*`; transport comes from `services/adminApi.js`.

## Cross-cutting rules

- Preserve existing `admin` account guards in current legacy screens until
  replaced by M1-18/M1-19 (`self-modification` / `last-admin` + lock-not-delete).
- Preserve backend enum spellings (`OCCUPIED`, `VACANT`, `RENT`, `PAID`,
  `UNPAID`, `PENDING`, `THUONGTRU`, `TAMTRU`, `TAMVANG`, …).
- Batch/destructive operations must confirm first via `ConfirmModal` and surface
  errors via `getApiErrorMessage`.
- `views/admin/utilities/` is not referenced by `routes.js` (M4-15 covers v2
  utility import).

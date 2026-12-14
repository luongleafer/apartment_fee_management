# Test fixtures

Contract snapshots used by Jest tests and (later) TanStack Query mocks.

| File          | Source of truth                                                       | Status                                      |
| ------------- | --------------------------------------------------------------------- | ------------------------------------------- |
| `identity.js` | `docs/knowledge-base/modules/identity.md`, baseline 2026-12-09; create/reset temporary-password shapes follow `docs/knowledge-base/modules/identity.md` rule 11 / ADR 0010 (optional `temporaryPassword`; server-generated string or `null` in response), 2026-12-13 | frozen examples (login, `/me`, accounts)    |
| `residence.js`| `03-erd.md` + residence.md Contract :332-431 apartment/owner contract (frozen; supersedes §Dữ liệu + ADR 0008 sketch); household/resident/change/temp DTOs + request bodies per `docs/knowledge-base/modules/residence.md`. Apartment create includes `owners` with exactly one primary; update sends exactly `{code,floor,areaM2,type}`; owner create `{fullName,idNumber,phone,isPrimary,fromDate}` (no `residentId`/`toDate`), owner update adds `toDate` (no `residentId`); owners list is a bare array; floors is plain `number[]` — all shapes kept only in `services/residenceApi.js` | frozen per residence.md (apartment/owner + household/resident/change/temp) |
| `fee.js`      | `03-erd.md` + `modules/fee.md` (examples documented in its API section; `calcMethod`-based shape, `isActive`, `paymentDueDate`, `overrideUnitPrice`) | documented fee fixtures (fee.md 🟢) |
| `billing.js`  | `docs/knowledge-base/modules/billing.md` (`POST /payments` flat body; `GET /payments/{id}` detail for `paymentDetail`; `GET /payments` page for `paymentPage` — elements match the detail shape; obligation + notices shapes) | frozen per billing.md (incl. payments-list page) |
| `reporting.js`| `docs/knowledge-base/modules/reporting.md` (`GET /reports/summary` nested `periods`/`obligations`/`payments`; obligation + payment aggregate shapes) | frozen per reporting.md (non-zero values so rendering tests can distinguish fields) |
| `errors.js`   | `04-api-conventions.md` error table + module-specific `code`s          | frozen error codes                          |

Rules:

- Do not add a field that the module doc does not name. Leave it out or use
  `null` and note the gap in the module doc.
- When a contract example changes, update the doc and the fixture in the same
  PR.
- Passwords in fixtures are dummy strings; never put real credentials here.

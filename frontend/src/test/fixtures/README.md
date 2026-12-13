# Test fixtures

Contract snapshots used by Jest tests and (later) TanStack Query mocks.

| File          | Source of truth                                                       | Status                                      |
| ------------- | --------------------------------------------------------------------- | ------------------------------------------- |
| `identity.js` | `docs/knowledge-base/modules/identity.md`, baseline 2026-12-09; create/reset temporary-password shapes follow `docs/knowledge-base/modules/identity.md` rule 11 / ADR 0010 (optional `temporaryPassword`; server-generated string or `null` in response), 2026-12-13 | frozen examples (login, `/me`, accounts)    |
| `residence.js`| `03-erd.md` + `modules/residence.md` data tables (examples still TODO), aligned 2026-12-13 to ADR 0006/0007 (household has no `headResidentId`/`status`; resident `status` is ACTIVE\|MOVED_OUT\|DECEASED, `residenceType` PERMANENT\|TEMPORARY). `createHouseholdRequest.headResident` is an ASSUMPTION pending the owner's `POST /households` example (rule 5 head-in-same-transaction shape), mirrored in `services/residenceApi.js:createHousehold` only. Apartment fixtures are likewise provisional pending the owner examples (residence.md line 314 TODO): apartment body is exactly `{code,floor,areaM2,type}` (`apartment`/`createApartmentRequest`, `status` derived and never sent), list filters are `keyword/type/status/floor`, the floors response is normalized tolerantly to `number[]` (`listApartmentFloors`), the apartment-owner whitelist is exactly `{fullName,idNumber,phone,residentId,isPrimary,fromDate,toDate}` (`apartmentOwner`/`createApartmentOwnerRequest`/`updateApartmentOwnerRequest`), and exports use the current list filters with `format=xlsx` and no pagination params — all shapes kept only in `services/residenceApi.js` | provisional shape fixture |
| `fee.js`      | `03-erd.md` + `modules/fee.md` (examples still TODO)                   | provisional shape fixture                   |
| `billing.js`  | `03-erd.md` + `modules/billing.md` (`POST /payments` example)          | provisional shape fixture                   |
| `errors.js`   | `04-api-conventions.md` error table + module-specific `code`s          | frozen error codes                          |

Rules:

- Do not add a field that the module doc does not name. Leave it out or use
  `null` and note the gap in the module doc.
- When a contract example changes, update the doc and the fixture in the same
  PR.
- Passwords in fixtures are dummy strings; never put real credentials here.

# src/services/ — API boundary and query keys

Parent rules: [../../AGENTS.md](../../AGENTS.md). Contract:
[04-api-conventions.md](../../../docs/knowledge-base/04-api-conventions.md) plus the *API* table of
each [module](../../../docs/knowledge-base/modules/); migration order:
[../../TODO.md](../../TODO.md).

Target rule: all HTTP goes through this folder; hooks and components must not import `axios` or
call `fetch`. Current direct `api.*` calls in components are tracked as M5-05 in
[PROGRESS.md](../../PROGRESS.md).

## Files

### `apiConfig.js`

- Creates the single Axios instance (`baseURL` = `REACT_APP_API_BASE_URL + '/api'`,
  fallback `http://localhost:9090/api`).
- Default export is the Axios instance (`api`).
- Request interceptor attaches `Authorization: Bearer <token>` from
  `localStorage.getItem('token')`.
- Response interceptor (branches on status + `error.response.data.code` via
  `parseApiError`):
  - `401` → clear the session (`token`/`user`/`expiresAt` via
    `services/session.js:clearSession`), clear the TanStack cache, redirect to
    `/auth/sign-in` (unless already there) — except a `401` from the login
    request itself (`/auth/login`), which is rejected untouched so
    `BAD_CREDENTIALS`/`ACCOUNT_LOCKED` stay on the form.
  - `403` + `PASSWORD_CHANGE_REQUIRED` → redirect to `/auth/change-password`
    without clearing the session (unless already there, or the failing
    request is `/me/password` or `/auth/*`).
  - other `403` → log and dispatch a `bluemoon:forbidden` window
    `CustomEvent` (App root shows the permission toast).
  - `500`/network errors → log only. Always rejects with the original error.
- `getApiErrorMessage(error)` is re-exported from `services/apiErrors.js`, which
  parses the shared error contract; use `parseApiError`/`getFieldErrors`/
  `isApiErrorCode` for field mapping and `code` branching. Legacy payloads
  (string/array/field map) are still accepted.

### `session.js`

Session persistence over `localStorage` keys `token`, `user`, `expiresAt`:
`setSession({token,expiresAt,user})`, `getStoredUser`/`setStoredUser`,
`getTokenExpiresAt`, `clearSession`, `isSessionExpired(now)` (based only on
the stored `expiresAt`; missing/unparseable → not expired by this check).
The JWT is never decoded anywhere in app code.

### `identityApi.js`

Self-service identity transport per
[identity.md](../../../docs/knowledge-base/modules/identity.md):
`getMe()` → `GET /me` (🟢 per [identity.md#api](../../../docs/knowledge-base/modules/identity.md#api)), `updateMe({fullName,email,phone})` → `PUT /me`
(only those three fields; 🟢 implemented per [identity.md#api](../../../docs/knowledge-base/modules/identity.md#api) — mock-verified and live-smoked 2026-12-14, see [PROGRESS.md](../../PROGRESS.md) M1-08 evidence),
`changePassword({currentPassword,newPassword})` → `PUT /me/password`
(no `userId`; 🟢). **Fresh-token duty:** `PUT /me/password` returns 200 with a
fresh `LoginResponse {token,expiresAt,user}` and revokes pre-change tokens, so
callers must store it immediately via `storeFreshSession(data)` (validates
like sign-in's `readLoginResponse` — non-empty token, parseable `expiresAt`,
`isRole(user.role)` — then `session.js:setSession`) BEFORE any refetch; an
empty/malformed body returns `null` and callers fall back to refetching `/me`.
Also `validateNewPassword(pw)` (≥8 chars, letter+digit, ≤72 UTF-8 bytes) and
`parsePasswordError(error)` mapping
`WRONG_CURRENT_PASSWORD`/`PASSWORD_UNCHANGED`/`VALIDATION_ERROR` onto form
fields — shared by the forced-change screen and the profile modal. Account
administration below (`/admin/users*`) is 🟢 implemented per
[identity.md#api](../../../docs/knowledge-base/modules/identity.md#api): built
against the documented contract, mock-verified and live-smoked 2026-12-14
(recorded H2 smoke; see [PROGRESS.md](../../PROGRESS.md) M1 evidence).
**Temporary-password transport:** `createAdminUser` includes
`temporaryPassword` in the POST body only for a non-empty string (omitted
for undefined/null/`''`, so the server generates one);
`resetAdminUserPassword(id, passwordOrPayload?)` accepts a string or
`{temporaryPassword}` and posts no body when no usable password is given,
else `{temporaryPassword}`. Create/reset responses carry
`temporaryPassword` as a generated one-time string, or `null` when the
admin entered their own password.

### `apiErrors.js`

Parser for the error contract in
[04#response-lỗi](../../../docs/knowledge-base/04-api-conventions.md#response-lỗi). Returns
`{ status, code, message, errors[], fieldErrors, isNetworkError }`; never branch
on `message` text.

### `pagination.js`

Server-pagination helpers per
[04#response-thành-công](../../../docs/knowledge-base/04-api-conventions.md#response-thành-công):
`buildPageQuery`, `buildQueryParams`, `normalizePageResponse` and `getPageRange`
(main helpers; also `normalizePage`/`normalizePageSize`/`normalizeSort`/`emptyPage`
and `DEFAULT_PAGE`/`DEFAULT_PAGE_SIZE`/`MAX_PAGE_SIZE`). Do not paginate
client-side in migrated screens. Legacy exception: `normalizePageResponse` still accepts a bare
array instead of the `{ content, page, size, totalElements, totalPages }` page.

### Legacy admin transport

The former `adminApi.js`/`billsApi` manual-bill transport was removed in M4.
Account administration lives in `identityApi.js`; apartment and residence
transport lives in `residenceApi.js`; fee and billing transport lives in
`feeApi.js` and `billingApi.js`. Do not reintroduce manual bill create/edit/
delete or payment-verification endpoints.

### `feeApi.js` / `billingApi.js`

Fee transport per [fee.md](../../../docs/knowledge-base/modules/fee.md)
(🟢 fee-types/periods): `listFeeTypes`/`getFeeType`/`createFeeType`/
`updateFeeType`/`deactivateFeeType` (PATCH `isActive:false`; no delete),
`listPeriods`/`getPeriod`/`getPeriodFees`/`createPeriod`/`updatePeriod`/
`updatePeriodFees` (PATCH `/periods/{id}/fees` with
`{ feeTypeId, overrideUnitPrice, action }`). Billing transport per
[billing.md](../../../docs/knowledge-base/modules/billing.md) (🟡 planned):
`listObligations` (filters `periodId`/`apartmentId`/`feeTypeId`/`status`
per billing.md:285-295)/`getObligation`, `publishPeriod`/`closePeriod`,
`listPayments` (flagged undocumented-assumption: `GET /payments` list is
absent from billing.md), `getReceipt` (`GET /payments/{id}` — both the
endpoint table (billing.md:145) and the detail section (billing.md:394)
document it; PROGRESS decision 9 resolved), `getPeriodNotices`. There is
no `POST /payments` submit and no cancel transport yet — unwired pending
implementation (M4-06/M4-12); both contracts are documented 🟡
(`POST /payments` with `apartmentId`, billing.md:336-366; cancel
`POST /payments/{id}/cancel`, billing.md:541). Lists use
`buildPageQuery`/`normalizePageResponse`; query keys live in `adminKeys.js`.

### `residenceApi.js`

Residence transport per [residence.md](../../../docs/knowledge-base/modules/residence.md)
(M2-01..M2-05, M2-06..M2-13, M2-16/M2-17; apartments/owners 🟢 implemented per residence.md API table :301-306, :309-311 — mock-verified and live-smoked 2026-12-14 (recorded H2 smoke; see PROGRESS M2 evidence); households/residents/temp + exports remain 🟡 planned/mock-only — mock-verified only): apartments
`listApartments`/`getApartment`/`createApartment`/`updateApartment`/`deleteApartment`/
`listApartmentFloors`, owners `listApartmentOwners`/`createApartmentOwner`/`updateApartmentOwner`
(no delete — transfers close `toDate`, ADR 0008), then `listHouseholds`/`getHousehold`/
`createHousehold`/`updateHousehold`/`moveOutHousehold`, `listResidents`/`getResident`/
`createResident` (POST `/households/{id}/residents`)/`updateResident`,
`listResidenceChanges`/`createResidenceChange`, `listTempResidences`/`createTempResidence`,
`listTempAbsences`/`createTempAbsence`, Excel exports `exportApartments`/`exportResidents`
(`GET /<resource>/export?format=xlsx` with `responseType:'blob'`; current list filters only,
via `buildQueryParams` — no `page`/`size`; returns `{blob, filename}`). Helpers:
`parseContentDispositionFilename(header, fallback)` (UTF-8''/quoted/bare `filename`, strips
paths/quotes) and `parseExportError(error)` (async; reads the JSON error out of a blob
response body, delegates to `parseApiError` otherwise, never throws). Lists use `buildPageQuery`/`normalizePageResponse`
like `identityApi.listAdminUsers`; payloads are whitelisted by destructuring (update
household sends exactly `{apartmentId,moveInDate,moveOutDate}`; resident update never
sends `householdId` — transfers go via changes; empty `idNumber` is sent as `null`).
**Assumption (still planned PR2)**: create-household body
`{apartmentId,moveInDate,headResident:{fullName,dateOfBirth,gender,idNumber,relationToHead:'HEAD',residenceType}}`
(rule 5: head in the same transaction), move-out body `{moveOutDate}`, and the change body
(required fields per type are documented; undefined/null fields omitted).
Apartment/owner shapes are documented in the [residence.md Contract section :332-431](../../../docs/knowledge-base/modules/residence.md#contract-căn-hộ-và-chủ-sở-hữu) (apartment_owner columns :99-111, ADR 0008); the remaining TODO (residence.md:330) is scoped to households/residents/temp:
list filter params `keyword`/`type`/`status`/`floor` (only in `listApartments`, with a
sort whitelist `code|floor|areaM2`), floors is a plain `number[]`, apartment create body
exactly `{code,floor,areaM2,type,owners:[{fullName,idNumber,phone,isPrimary,fromDate}]}`,
update body exactly `{code,floor,areaM2,type}` (status derived, never sent; floor/areaM2
numeric), owner create exactly `{fullName,idNumber,phone,isPrimary,fromDate}` (no
`residentId`/`toDate`), owner update adds `toDate` (no `residentId`/`apartmentId`), and
`listApartmentOwners` returns a bare array with only `?current=true` when set. All
request strings are trimmed (whitespace-only -> `null`). All shapes live only in this
file so they are easy to correct.

### `adminKeys.js`

Query-key factory for admin resources. List keys are nested under a resource
root (`['admin', 'users', ...]`) so
`invalidateQueries({ queryKey: adminKeys.users.root })` refreshes every filtered
and unfiltered variant. Add new keys here rather than inline arrays.

## Adding an API module

1. Create `services/<module>.js` and import `api` from `services/apiConfig`.
2. Export plain functions that accept DTO payloads and return data.
3. Add a key factory (or extend `adminKeys`) if TanStack Query is used.
4. Take endpoints and field names from the module *API* tables under
   [`docs/knowledge-base/modules/`](../../../docs/knowledge-base/modules/); never
   guess them. Migration order is in [../../TODO.md](../../TODO.md).

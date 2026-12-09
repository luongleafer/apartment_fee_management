# src/services/ — API boundary and query keys

Parent rules: [../../AGENTS.md](../../AGENTS.md). Target endpoints & migration
plan: [../../TODO.md](../../TODO.md).

This is the **only** place that talks to HTTP. Hooks and components must not
import `axios` or call `fetch`.

## Files

### `apiConfig.js`

- Creates the single Axios instance (`baseURL` = `REACT_APP_API_BASE_URL + '/api'`,
  fallback `http://localhost:9090/api`).
- Request interceptor attaches `Authorization: Bearer <token>` from
  `localStorage.getItem('token')`.
- Response interceptor:
  - `401` → remove `token`, clear the TanStack cache, redirect to
    `/auth/sign-in` (unless already there).
  - `403`/`500`/network errors → currently log only (M1-06 will branch on
    `error.response.data.code`, including `PASSWORD_CHANGE_REQUIRED`).
- `getApiErrorMessage(error)` is re-exported from `services/apiErrors.js`, which
  parses the shared `{ code, message, errors[] }` contract; use
  `parseApiError`/`getFieldErrors`/`isApiErrorCode` for field mapping and
  `code` branching. Legacy payloads (string/array/field map) are still accepted.

### `apiErrors.js`

Parser for `docs/knowledge-base/04-api-conventions.md` errors. Returns
`{ status, code, message, errors[], fieldErrors, isNetworkError }`; never branch
on `message` text.

### `pagination.js`

Server-pagination helpers: `buildPageQuery` (`page`, `size` clamped to 100,
`sort`, filters), `buildQueryParams`, `normalizePageResponse` (also accepts a
legacy bare array) and `getPageRange`. Do not paginate client-side in migrated
screens.
- Default export is the Axios instance (`api`).

### `adminApi.js` (legacy endpoints — migrating in M1–M4)

Transport-only functions grouped by resource (no Chakra, toasts, state, or
navigation; return `response.data`):

- `usersApi` — legacy `/admin/users/*` + `/residents/admin/filter` (target M1/M2
  splits accounts from residents and replaces delete with lock).
- `billsApi` — legacy `/admin/bills/*` + `/bills/filter` (target M4 replaces
  manual bill CRUD with obligations/payments/periods).
- `apartmentsApi` — legacy `/apartments/list`, `/apartments/filter`,
  `/admin/apartment-list/*` (target M2 uses REST `/apartments/*`).

Note that some legacy write operations use `POST`; check
`docs/knowledge-base/modules/` and `TODO.md` before changing methods or paths.

### `adminKeys.js`

Query-key factory for admin resources. List keys are nested under a resource
root (`['admin', 'users', ...]`) so
`invalidateQueries({ queryKey: adminKeys.users.root })` refreshes every filtered
and unfiltered variant. Add new keys here rather than inline arrays.

## Adding an API module

1. Create `services/<module>.js` and import `api` from `services/apiConfig`.
2. Export plain functions that accept DTO payloads and return data.
3. Add a key factory (or extend `adminKeys`) if TanStack Query is used.
4. Reference target endpoints from `docs/knowledge-base/` and `TODO.md`; never
   guess field names.

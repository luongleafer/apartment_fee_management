# src/views/ — page-level screens

Parent rules: [../../AGENTS.md](../../AGENTS.md). Admin screens:
[admin/AGENTS.md](admin/AGENTS.md).

Pages are registered in `src/routes.js` and rendered inside a layout.

## Areas

- `admin/` — board management screens (`apartment`, `bill`, `billing`, `fee`, `residence`, `user`, `utilities`);
  see [admin/AGENTS.md](admin/AGENTS.md).
- `auth/signIn/index.jsx` — public sign-in page inside `layouts/auth/Default`
  (`auth.png` illustration, `AuthInput`, decorative "Ghi nhớ đăng nhập" (UI text is Vietnamese — see [frontend AGENTS.md rule 11](../AGENTS.md))).
  - **Current behavior:** posts `{ username, password }` to `/auth/login`, requires
    the `{ token, expiresAt, user }` response shape (non-empty token, parseable
    `expiresAt`, role from `constants/roles.js:isRole`) before storing the session
    via `services/session.js:setSession`. The role comes from `user` and the JWT is
    never decoded. Every valid role lands on `/admin/dashboard` (single landing
    page; docs define no per-role rule). Server errors
    (`BAD_CREDENTIALS`/`ACCOUNT_LOCKED`) are shown inline from `parseApiError`
    (including `errors[]` field entries) without triggering the global `401`
    redirect. `user.mustChangePassword` redirects to `/auth/change-password`
    (login and mount/reload alike); an expired stored `expiresAt` clears the
    session and stays on the form.
  - Covered by `index.test.jsx`; the guard is covered by
    `../../authguard/AuthGuard.test.jsx`.
  - Target login/session contract: the login and `/me` sections of
    [identity.md](../../../docs/knowledge-base/modules/identity.md#api) plus
    [04#xác-thực](../../../docs/knowledge-base/04-api-conventions.md#xác-thực).
- `auth/changePassword/index.jsx` — forced password-change screen (public
  `/auth/*` layout, registered iconless in `routes.js:authRoutes`), following
  the sign-in `DefaultAuth` pattern. No token → sign-in; a loaded user with
  `mustChangePassword=false` → `/admin/dashboard`; while `GET /me` loads it
  renders a spinner. Client validation (`validateNewPassword`, confirm match)
  runs before `identityApi.changePassword`; server codes map onto fields
  (`WRONG_CURRENT_PASSWORD`→current, `PASSWORD_UNCHANGED`→new,
  `VALIDATION_ERROR`→`errors[]`) and the form is never cleared on error. On
  success it stores the fresh `LoginResponse` token via
  `identityApi.storeFreshSession` BEFORE refetching `/me` (pre-change tokens
  are revoked with `401 UNAUTHORIZED`; an empty/malformed body falls back to
  refetching with the existing token), clears the stored flag and lands on
  the dashboard.
- `common/` — shared across admin/user shells (`HomePage.jsx` static intro
  mapped to `/admin/dashboard` and `/user/profile`; `Profile.jsx` reads the
  current user via `hooks/useMe.js:useMeQuery` (`GET /me`) and passes it to
  `components/profile/*`; `PUT /me` editing lives in `General.js` — `PUT /me`
  is 🟢 implemented per [identity.md#api](../../../docs/knowledge-base/modules/identity.md#api)
  (mock-verified and live-smoked 2026-12-14; see PROGRESS M1-08 evidence)). The legacy
  resident payment screen still calls the old home endpoint until M5-01.
- `user/` & `user/payment/` **(legacy — scheduled for removal in M5-01/M5-03)** —
  resident shell (`/user/profile`, `/user/payment`). `ColumnsTable.js` maps
  statuses and has no `/payments/process` call (no such string exists under
  `src`; line 63 is `setData` in the effect) and no direct `api.*` call;
  `PaymentModal.js` is a close-only placeholder. Do not add new features here.

## Admin list-screen pattern (`views/admin/{apartment,user}`)

1. `index.jsx` — owns `filters` state, calls `useXQuery(filters)`, renders table.
2. `XTable.js` — table state, sorting, 300 ms debounced search, pagination
   (user table: server-paginated since M1-11 with windowed page controls;
   apartment table: server-paginated on the shared `components/tables/ServerTable`
   since M2-02),
   selection, modals, and `useXMutations()` (`mutateAsync` + local toasts).
3. `XModal.js` — create/edit/view form driven by `mode` and `userData`.
4. `FilterModal.js` — thin config wrapper around `components/modals/FilterModal`.
5. `IconButton.js` — action column; `ColumnsData.js` — column config.

## Conventions

- DTO fields are camelCase; enums are uppercase in code and formatted only in
  cell renderers.
- Destructive/batch actions use `ConfirmModal`.
- New code must use `utils/formatters` for money and enum display (guardrail 5 in
  [../../AGENTS.md](../../AGENTS.md)); do not add new `Intl.NumberFormat('en-US')`
  calls. (Formatters are adopted across the migrated views; `Intl.NumberFormat`
  itself appears only in `utils/formatters.js` in app code.)

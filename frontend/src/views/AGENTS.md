# src/views/ — page-level screens

Parent rules: [../../AGENTS.md](../../AGENTS.md). Admin screens:
[admin/AGENTS.md](admin/AGENTS.md).

Pages are registered in `src/routes.js` and rendered inside a layout.

## Areas

- `admin/` — board management screens (`apartment`, `bill`, `user`, `utilities`);
  see [admin/AGENTS.md](admin/AGENTS.md).
- `auth/signIn/index.jsx` — public sign-in page inside `layouts/auth/Default`
  (`auth.png` illustration, `AuthInput`, decorative "Keep me logged in").
  - **Current behavior:** posts `{ username, password }` to `/auth/login`, requires
    the `{ token, user }` response shape and a role from `constants/roles.js:isRole`
    before storing `token` + `user`; the role comes from `user`, never from the JWT.
    Every valid role lands on `/admin/dashboard` (single landing page; docs define
    no per-role rule). Server errors (`BAD_CREDENTIALS`/`ACCOUNT_LOCKED`) are shown
    inline from `parseApiError` without triggering the global `401` redirect.
    `user.mustChangePassword` keeps the session but only shows an inline notice —
    the forced-change screen is still missing (M1-05/M1-10); the same hold applies
    on reload, so a stored `user.mustChangePassword` session is not redirected.
  - Remaining session work: `GET /me` bootstrap (M1-03), forced password-change
    screen/gate (M1-05/M1-10). Covered by `index.test.jsx`; the guard is covered by
    `../../authguard/AuthGuard.test.jsx`.
  - Target login/session contract: the login and `/me` sections of
    [identity.md](../../../docs/knowledge-base/modules/identity.md#api) plus
    [04#xác-thực](../../../docs/knowledge-base/04-api-conventions.md#xác-thực)
    (M1-01..M1-05).
- `common/` — shared across admin/user shells (`HomePage.jsx` static intro
  mapped to `/admin/dashboard` and `/user/profile`; `Profile.jsx` single caller
  of legacy `GET /user/home` passing data to `components/profile/*`, using an
  `active` unmount flag — to be migrated to `GET/PUT /me` in M1-08).
- `user/` & `user/payment/` **(legacy — scheduled for removal in M5-01/M5-03)** —
  resident shell (`/user/profile`, `/user/payment`). `ColumnsTable.js` maps
  statuses and contains an unused `/payments/process` submit handler;
  `PaymentModal.js` is a close-only placeholder. Do not add new features here.

## Admin list-screen pattern (`views/admin/{apartment,bill,user}`)

1. `index.jsx` — owns `filters` state, calls `useXQuery(filters)`, renders table.
2. `XTable.js` — table state, sorting, 300 ms debounced search, pagination
   (currently client-side, 5 rows/page; the server-pagination move is tracked by
   M1-11/M2-02/M4-03 in [PROGRESS.md](../../PROGRESS.md)),
   selection, modals, and `useXMutations()` (`mutateAsync` + local toasts).
3. `XModal.js` — create/edit/view form driven by `mode` and `userData`.
4. `FilterModal.js` — thin config wrapper around `components/modals/FilterModal`.
5. `IconButton.js` — action column; `ColumnsData.js` — column config.

## Conventions

- DTO fields are camelCase; enums are uppercase in code and formatted only in
  cell renderers.
- Destructive/batch actions use `ConfirmModal`.
- Money and enum display go through `utils/formatters` (guardrail 5 in
  [../../AGENTS.md](../../AGENTS.md)); do not add new `Intl.NumberFormat('en-US')`
  calls.

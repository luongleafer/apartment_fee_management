# src/views/ — page-level screens

Parent rules: [../../AGENTS.md](../../AGENTS.md). Admin screens:
[admin/AGENTS.md](admin/AGENTS.md).

Pages are registered in `src/routes.js` and rendered inside a layout.

## Areas

- `admin/` — board management screens (`apartment`, `bill`, `user`, `utilities`);
  see [admin/AGENTS.md](admin/AGENTS.md).
- `auth/signIn/index.jsx` — public sign-in page inside `layouts/auth/Default`
  (`auth.png` illustration, `AuthInput`, decorative "Keep me logged in").
  - **Current legacy behavior:** posts `{ name, password }` to `/auth/login`,
    accepts string or `{ token }`, decodes JWT for `ROLE_ADMIN` (`/admin/dashboard`)
    or `ROLE_USER` (`/user/profile`). Failed login sets inline error without
    triggering the global `401` redirect.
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

# src/layouts/ — page shells

Parent rules: [../../AGENTS.md](../../AGENTS.md).

Layouts compose navigation chrome (`Sidebar`, `Navbar`, `Footer`,
`SidebarContext.Provider`) and a `<Routes>` block built from `src/routes.js`. Do
not put page business logic here.

## Shells

- `admin/index.js` — `/admin/*` shell using `adminRoutes`, `Navbar` (logoText
  `'Bảng điều khiển BlueMoon'`; `brandText` is dynamic, from `getActiveRoute(adminRoutes)`;
  "fixed" refers to the `fixed` prop), 290 px `xl` sidebar offset, fallback `/admin/dashboard`.
- `auth/index.js` & `auth/Default.js` — public `/auth/*` shell (`authRoutes`,
  fallback `/auth/sign-in/`) plus the `AuthIllustration` split-screen wrapper
  (`illustrationBackground` prop). Keep auth routes outside `AuthGuard`.
- `user/index.js` — **legacy** `/user/*` resident shell duplicated from `admin`
  (`userRoutes`, default title `Trang chủ`, fallback `/user/profile`). Scheduled
  for removal in M5-01; do not add new features here.

## Rules & gotchas

- Route/icon rule: see the `routes.js` bullet in [../AGENTS.md](../AGENTS.md). Keep route paths
  unique prefixes because `getActiveRoute`/`getActiveNavbar` match
  `window.location.href` against `layout + path`.
- `admin` and `user` shells currently duplicate `getActiveRoute`/`getRoutes`
  logic; keep them consistent until `user/` is decommissioned.

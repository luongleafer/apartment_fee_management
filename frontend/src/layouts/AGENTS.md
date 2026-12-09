# src/layouts/ — page shells

Parent rules: [../../AGENTS.md](../../AGENTS.md).

Layouts compose navigation chrome (`Sidebar`, `Navbar`, `Footer`,
`SidebarContext.Provider`) and a `<Routes>` block built from `src/routes.js`. Do
not put page business logic here.

## Shells

- `admin/index.js` — `/admin/*` shell using `adminRoutes`, fixed `Navbar`
  (`"BlueMoon Dashboard"`), 290 px `xl` sidebar offset, fallback `/admin/dashboard`.
- `auth/index.js` & `auth/Default.js` — public `/auth/*` shell (`authRoutes`,
  fallback `/auth/sign-in/`) plus the `AuthIllustration` split-screen wrapper
  (`illustrationBackground` prop). Keep auth routes outside `AuthGuard`.
- `user/index.js` — **legacy** `/user/*` resident shell duplicated from `admin`
  (`userRoutes`, default title `Homepage`, fallback `/user/profile`). Scheduled
  for removal in M5-01; do not add new features here.

## Rules & gotchas

- Edit `src/routes.js` to add/change navigation; `getActiveRoute` / `getActiveNavbar`
  match `window.location.href` against `layout + path`, so keep route paths
  unique prefixes and ensure sidebar items have an `icon`.
- `admin` and `user` shells currently duplicate `getActiveRoute`/`getRoutes`
  logic; keep them consistent until `user/` is decommissioned.

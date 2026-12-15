# src/layouts/ — page shells

Parent rules: [../../AGENTS.md](../../AGENTS.md).

Layouts compose navigation chrome (`Sidebar`, `Navbar`,
`SidebarContext.Provider`) and a `<Routes>` block built from `src/routes.js`. Do
not put page business logic here.

## Shells

- `admin/index.js` — `/admin/*` shell using `adminRoutes`, `Navbar` (logoText
  `'Bảng điều khiển BlueMoon'`; `brandText` is dynamic, from `getActiveRoute(adminRoutes)`;
  "fixed" refers to the `fixed` prop), `xl` sidebar offset driven by
  `SidebarContext` `toggleSidebar` (true = collapsed: 300px expanded /
  80px collapsed), fallback `/admin/dashboard`.
- `auth/index.js` & `auth/Default.js` — public `/auth/*` shell (`authRoutes`,
  fallback `/auth/sign-in/`) plus the `AuthIllustration` split-screen wrapper
  (`illustrationBackground` prop). Keep auth routes outside `AuthGuard`.
## Rules & gotchas

- Route/icon rule: see the `routes.js` bullet in [../AGENTS.md](../AGENTS.md).
  `getActiveRoute`/`getActiveNavbar`/`getActiveNavbarText` in
  `admin/index.js` match `window.location.pathname` segment-exactly against
  `layout + path` (`===` or `startsWith(path + '/')`), so prefix-colliding
  paths such as `/admin/users` vs `/admin/residence` stay distinct.

# src/ — application bootstrap, routing, and core utilities

Parent rules: [../AGENTS.md](../AGENTS.md).

## Top-level files

- `index.js` — mounts `QueryClientProvider` → `BrowserRouter` → `App`. Keep
  providers here, not in individual pages.
- `App.js` — wraps routes in `ChakraProvider` (`theme/theme.js`) and owns the
  top-level route tree: `/auth/*` (`AuthLayout`, public), `/admin/*`
  (`AuthGuard` + `AdminLayout`), `/user/*` (`AuthGuard` + `UserLayout`, legacy
  per M5-01), and `/` → `/auth/sign-in`.
- `routes.js` — single route/navigation registry (`adminRoutes`, `userRoutes`,
  `authRoutes`). Entries use `{ name, layout, path, icon, component, secondary? }`
  with `path` relative to `layout`. Layouts build `<Route>`s and the sidebar
  renders links only for entries that have an `icon` (iconless routes remain
  routable but hidden).
- `queryClient.js` — singleton `QueryClient` (30 s stale, no refetch on focus,
  1 retry). Cleared on `401` (`services/apiConfig.js`) and logout. Never create a
  second `QueryClient`.
- `setupTests.js` — Jest setup imported automatically by CRA (`jest-dom`
  matchers plus `TextEncoder`/`TextDecoder` polyfills needed by React Router 7).
- `constants/roles.js` — `ROLES`, `ROLE_VALUES`, `ROLE_LABELS`, `isRole`; roles and labels follow the
  proposed [permission matrix](../../docs/knowledge-base/modules/identity.md#ma-trận-phân-quyền)
  (marked *Đề xuất* in identity.md and item 1 of
  [00-overview.md#các-điểm-cần-chốt](../../docs/knowledge-base/00-overview.md#các-điểm-cần-chốt)).
  Do not harden fee/billing gating yet.
- `constants/policy.js` — `ACTIONS`, `ACTION_POLICIES`, `ROUTE_POLICIES`, `can`, `canAccessRoute`,
  `filterAuthorizedRoutes`, derived from the same proposed matrix. No app-code consumers yet
  (test-only) and `routes.js` has no role filtering yet (see PROGRESS M1-20); use it to hide
  menus/buttons, never as a backend substitute.
- `utils/formatters.js` — `formatVnd`, `formatDate`, `formatDateTime`, `toApiDate`,
  `toLocalIsoInstant`, `formatEnumLabel`, `ENUM_LABELS`; the rules behind them are in
  [04#chung](../../docs/knowledge-base/04-api-conventions.md#chung).
- `test/` — Jest harness (`renderWithProviders.jsx` mounts Chakra + TanStack Query + `MemoryRouter`,
  seeded via `queryClient.setQueryData`) and contract fixtures per module (`test/fixtures/`).
  `test/fixtures.test.js` guards the fixtures against the module contract examples.

## Core subfolders (condensed)

- `authguard/AuthGuard.js` — wraps `/admin/*` and `/user/*`; checks
  `localStorage.token` validity (`exp * 1000 >= Date.now()`) on mount and every
  60 s, redirecting to `/auth/sign-in` with a warning toast on expiry. It checks
  token presence/expiry only; target session rules are in
  [04#xác-thực](../../docs/knowledge-base/04-api-conventions.md#xác-thực) (M1).
- `contexts/SidebarContext.js` — UI-only context (`{ toggleSidebar, setToggleSidebar }`)
  provided by layouts. Keep contexts UI-only; server data belongs to TanStack Query.
- `assets/` — `css/App.css` imports `Be Vietnam Pro` font and sets black `<option>`
  text (imported in `index.js` and `App.js`). `img/` holds `auth/auth.png`,
  `auth/banner.png`, and `avatars/avatar-default.png` imported as modules.
- `variables/columnsData.js` — shared TanStack Table `{ Header, accessor }`
  configs (`columnsDataColumns`, `columnsAppartmentDataColumns`,
  `columnsBillDataColumns`; ignore `columnsDataDevelopment/Check/Complex`
  template leftovers). `accessor` must match the DTO field name; format inside
  table cell renderers.

## Gotchas

- Layouts derive active navbar title via `window.location.href.indexOf(layout + path)`:
  keep route paths unique prefixes.
- Import from `src/` with absolute aliases (`services/apiConfig`, `components/...`).
- Legacy default redirects: admin `/` → `/admin/dashboard`, user `/` →
  `/user/profile`, auth `/` → `/auth/sign-in`.

# AGENTS.md — BlueMoon Frontend
Scope: everything under `frontend/`; repo rules in [`../AGENTS.md`](../AGENTS.md) apply first. **Contract ownership:** the API contract lives in [04-api-conventions.md](../docs/knowledge-base/04-api-conventions.md) and the *API* section of each [`modules/<module>.md`](../docs/knowledge-base/modules/); [05-frontend-guide.md](../docs/knowledge-base/05-frontend-guide.md) only explains how the frontend finds and uses it (its module → screen → owner table is linked, not copied). [`TODO.md`](TODO.md) and [`PROGRESS.md`](PROGRESS.md) own migration order and task status only; a ledger row never overrides a module doc.

React SPA for the BlueMoon building's management board (problem statement: [`../docs/problem_statement.md`](../docs/problem_statement.md)); the backend is reached under `/api`. Branch `AGENTS.md` files describe today's code; [`PROGRESS.md`](PROGRESS.md)/[`TODO.md`](TODO.md) own sequencing.

## Stack and dependencies
Versions verified 2026-12-12 against [`package.json`](package.json): React 18.3 + CRA; React Router 7; Chakra UI 2.6 + Emotion + Framer Motion; TanStack Query 5 (`src/queryClient.js`); TanStack Table 8 only in the legacy `views/user/payment/ColumnsTable.js` (the shared admin tables are raw Chakra tables, as is `PaginatedTableModal`); Axios (`src/services/apiConfig.js`); `react-icons`, `react-custom-scrollbars-2`; absolute imports via `jsconfig.json` (`baseUrl: "src"`).
Prettier settings in `prettier.config.js` are editor config only — no Prettier dependency or script exists.

## Commands (run in `frontend/`)

| Task       | Command                                 |
| ---------- | --------------------------------------- |
| Install    | `npm ci` (fallback: `npm install`)      |
| Dev server | `npm start` (`http://localhost:3000`)   |
| Test       | `CI=true npm test -- --passWithNoTests` |
| Coverage   | `npm run test:coverage`                 |
| Build      | `npm run build`                         |

Note: `eject`/`predeploy`/`deploy` scripts exist in `package.json` but are legacy/not part of Definition of Done.

Windows PowerShell: `$env:CI='true'; npm test -- --passWithNoTests`. The Jest harness exists (`src/setupTests.js`, `src/test/renderWithProviders.jsx`), so tests fail normally; `--passWithNoTests` only matters on branches without a test yet. `jest.moduleNameMapper` in `package.json` maps `react-router/dom` because Jest 27 does not resolve the package `exports` field.

## Environment and static assets (`public/`)
- `src/services/apiConfig.js` reads `process.env.REACT_APP_API_BASE_URL`, appends `/api`, and falls back to `http://localhost:9090/api` (that localhost fallback lives inside `apiConfig.js` only); the committed `.env` points to `http://localhost:9090`. Never hardcode a backend host or put secrets in `REACT_APP_*`.
- `public/` is copied verbatim into `build/`. Prefer `src/assets/` for bundled images; **never put `AGENTS.md` or internal docs inside `public/`**.

## Folder map — read the nearest branch file before editing

| Folder                       | Branch file                                                              | Covers                                                          |
| ---------------------------- | ------------------------------------------------------------------------ | --------------------------------------------------------------- |
| `src/`                       | [src/AGENTS.md](src/AGENTS.md)                                           | Bootstrap, routing, `QueryClient`, authguard, constants, assets |
| `src/components/`            | [src/components/AGENTS.md](src/components/AGENTS.md)                     | Shared UI primitives, navbar, sidebar, legacy profile panels    |
| `src/components/modals/`     | [src/components/modals/AGENTS.md](src/components/modals/AGENTS.md)       | `BaseModal`, `ConfirmModal`, `FilterModal`, `PaginatedTableModal` |
| `src/hooks/`                 | [src/hooks/AGENTS.md](src/hooks/AGENTS.md)                               | TanStack Query hooks (`hooks/admin/*`)                          |
| `src/layouts/`               | [src/layouts/AGENTS.md](src/layouts/AGENTS.md)                           | Admin, auth, and legacy user shells                             |
| `src/services/`              | [src/services/AGENTS.md](src/services/AGENTS.md)                         | Axios boundary, API transport, errors, query keys               |
| `src/theme/`                 | [src/theme/AGENTS.md](src/theme/AGENTS.md)                               | Chakra theme, tokens, component variants                        |
| `src/views/`                 | [src/views/AGENTS.md](src/views/AGENTS.md)                               | Auth, shared pages, legacy resident screens                     |
| `src/views/admin/`           | [src/views/admin/AGENTS.md](src/views/admin/AGENTS.md)                   | Board screens index + cross-cutting rules                       |
| `src/views/admin/apartment/` | [AGENTS.md](src/views/admin/apartment/AGENTS.md)                         | Apartment CRUD and ADR 0008 apartment owners (migrated M2; residents/households live in `views/admin/residence/`) |
| `src/views/admin/bill/`      | [AGENTS.md](src/views/admin/bill/AGENTS.md)                              | Legacy route location; `/admin/bill` renders obligations/payments from `views/admin/billing/` (no manual bill CRUD) |
| `src/views/admin/billing/`   | [AGENTS.md](src/views/admin/billing/AGENTS.md)                           | Rendered at `/admin/bill` via `BillingPage` (obligations + payments tabs; single-payment form + detail lookup) |
| `src/views/admin/fee/`       | [AGENTS.md](src/views/admin/fee/AGENTS.md)                               | `/admin/fee` — fee types and collection periods (🟢 per fee.md; writes ADMIN/ACCOUNTANT) |
| `src/views/admin/residence/` | [src/views/admin/residence/AGENTS.md](src/views/admin/residence/AGENTS.md) | Households/residents/temporary stays + resident export (M2; reads all roles, writes ADMIN/STAFF) |
| `src/views/admin/user/`      | [AGENTS.md](src/views/admin/user/AGENTS.md)                              | Account-administration screen (ADMIN-only via policy)           |
| `src/views/admin/utilities/` | [AGENTS.md](src/views/admin/utilities/AGENTS.md)                         | Batch bill creation screens (not routed)                        |

Covered via [src/AGENTS.md](src/AGENTS.md) (no separate branch file): `src/authguard/`, `src/constants/`, `src/contexts/`, `src/utils/`, `src/variables/`, `src/test/`, `src/assets/`, `src/views/auth/`, `src/views/common/` and `src/views/user/` — see the *Top-level files* / *Core subfolders* sections there (and [views/AGENTS.md](src/views/AGENTS.md) for the view folders). `src/views/admin/billing/` and `src/views/admin/fee/` have their own branch files (rows above).

## Guardrails
Frontend-local facts only; each rule's contract is owned by the linked doc.

| #  | Frontend-local fact | Contract owner |
| -- | ------------------- | -------------- |
| 1  | API calls go only through `src/services/apiConfig.js`; transport layout in [services/AGENTS.md](src/services/AGENTS.md); direct `api.*` calls tracked as M5-05 | [05#quy-tắc-phía-fe](../docs/knowledge-base/05-frontend-guide.md#quy-tắc-phía-fe) |
| 2  | Session keys `token`, `user`, `expiresAt` in `localStorage` (via `services/session.js`); interceptor behavior in [services/AGENTS.md](src/services/AGENTS.md) | [04#xác-thực](../docs/knowledge-base/04-api-conventions.md#xác-thực) |
| 3  | `services/apiErrors.js` parsers (`parseApiError`/`getFieldErrors`/`isApiErrorCode`), `components/errors/FormErrors` | [04#response-lỗi](../docs/knowledge-base/04-api-conventions.md#response-lỗi) |
| 4  | Helpers in `services/pagination.js` | [04#response-thành-công](../docs/knowledge-base/04-api-conventions.md#response-thành-công) |
| 5  | `utils/formatters.js` (`formatVnd`, `formatDate`, `formatDateTime`, `toApiDate`, `toLocalIsoInstant`, `formatEnumLabel`, `ENUM_LABELS`) | [04#chung](../docs/knowledge-base/04-api-conventions.md#chung) |
| 6  | TanStack Query via `src/hooks/` + `src/services/adminKeys.js`; invalidate the resource root | — (frontend-local) |
| 7  | Use theme tokens; compose modals from `BaseModal`/`ConfirmModal`/`FilterModal` | [theme/AGENTS.md](src/theme/AGENTS.md), [modals/AGENTS.md](src/components/modals/AGENTS.md) |
| 8  | Register pages in `src/routes.js` | [src/AGENTS.md](src/AGENTS.md) |
| 9  | Exports are backend files (Excel exports: [reporting API](../docs/knowledge-base/modules/reporting.md#api), [residence API](../docs/knowledge-base/modules/residence.md#api-nháp)); receipt/notice endpoints return JSON that the FE renders and prints in the browser ([00-overview item 2](../docs/knowledge-base/00-overview.md#các-điểm-cần-chốt)) | [04#đặt-tên-endpoint](../docs/knowledge-base/04-api-conventions.md#đặt-tên-endpoint), [00-overview item 2](../docs/knowledge-base/00-overview.md#các-điểm-cần-chốt), [billing API](../docs/knowledge-base/modules/billing.md#api) |
| 10 | Account administration in `views/admin/user` is ADMIN-only via `constants/policy.js`; self/last-admin guards are by account id in `views/admin/user/guards.js` (see [user/AGENTS.md](src/views/admin/user/AGENTS.md) — the legacy notification composer was removed under M5-02) | [identity rules](../docs/knowledge-base/modules/identity.md#quy-tắc-nghiệp-vụ), [00-overview#tác-nhân](../docs/knowledge-base/00-overview.md#tác-nhân) |
| 11 | **All user-visible UI text is Vietnamese**: JSX text, labels, placeholders, table headers, button/toast/validation/empty-state messages, `aria-label`s, route names in `src/routes.js`, and `public/index.html` (`lang="vi"`). No i18n library — strings are hardcoded literals, so translate at the render site and update the owning test's queries in the same change. Enum display reuses `ENUM_LABELS`/`formatEnumLabel` (`utils/formatters.js`) and `ROLE_LABELS` (`constants/roles.js`) — never render a raw enum code or invent a divergent label. Backend `message`s pass through unchanged. Dead/unrouted code (`views/admin/utilities/` and the `columnsDataDevelopment/Check/Complex` template leftovers in `variables/columnsData.js` — the bill table was removed under M4-14; the live exports are translated and the legacy user payment table re-exports them) is exempt until it is deleted or routed | — (frontend-local; enum labels per [04#chung](../docs/knowledge-base/04-api-conventions.md#chung), message passthrough per [04#response-lỗi](../docs/knowledge-base/04-api-conventions.md#response-lỗi)) |

Language boundary: code, identifiers, comments and these frontend `AGENTS.md` files stay English (code-adjacent); **user-visible UI text is Vietnamese** (row 11 above); `docs/knowledge-base` stays Vietnamese per [`../AGENTS.md`](../AGENTS.md) — link to it, never restate or translate it here.

## Definition of done
- [Root DoD and hard rules](../AGENTS.md) (branch naming, open a PR to `main`).
- Test/build commands: the table above; state the exact commands run, or say a command could not run.
- Evidence rules: [`PROGRESS.md`](PROGRESS.md); update PROGRESS (and the TODO roll-up when a milestone status changes) in the same PR.
- Never hand-edit `package-lock.json`; use `npm`.

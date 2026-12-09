# AGENTS.md — BlueMoon Frontend

Scope: everything under `frontend/`. Repository-level rules in
[`../AGENTS.md`](../AGENTS.md) apply first. Migration milestones live in
[`TODO.md`](TODO.md); task status and `path:symbol` evidence live in
[`PROGRESS.md`](PROGRESS.md); API contracts live
in [`../docs/knowledge-base/05-frontend-guide.md`](../docs/knowledge-base/05-frontend-guide.md).

## What this project is

React single-page app for the BlueMoon apartment fee management system. Only
management board members (Ban quản trị) log in; residents are records, not
users. The Spring Boot backend is reached under `/api`.

> **Migration state (important):** The current codebase still reflects the
> legacy template (`ROLE_ADMIN`/`ROLE_USER`, `/user/*` resident shell, manual
> bill CRUD, mixed user/resident screens). Follow [`TODO.md`](TODO.md) and
> [`PROGRESS.md`](PROGRESS.md) for the target contract — **never extend legacy
> patterns** when building or migrating features.

## Stack and dependencies

- React 18.3 with Create React App (`react-scripts` 5).
- React Router 7 (`BrowserRouter`, nested `Routes` per layout).
- Chakra UI 2.6 + Emotion + Framer Motion for UI and theming.
- TanStack Query 5 for server state (`src/queryClient.js`).
- TanStack Table 8 for all data tables.
- Axios for HTTP (`src/services/apiConfig.js`); `jwt-decode` (legacy, to be
  retired per M1-02).
- `react-icons` for icons, `react-custom-scrollbars-2` for sidebar scrolling.
- Absolute imports configured in `jsconfig.json` (`baseUrl: "src"`): import
  shared code as `components/...`, `views/...`, `services/...`, etc.
- Formatting: Prettier with single quotes and trailing commas.

## Commands (run in `frontend/`)

| Task       | Command                                 |
| ---------- | --------------------------------------- |
| Install    | `npm ci` (fallback: `npm install`)      |
| Dev server | `npm start` (`http://localhost:3000`)   |
| Test       | `CI=true npm test -- --passWithNoTests` |
| Coverage   | `npm run test:coverage`                 |
| Build      | `npm run build`                         |

`npm test` is the CRA test runner. The M0-07 harness now exists (`src/setupTests.js`,
`src/test/renderWithProviders.jsx`), so tests fail normally; `--passWithNoTests`
is only needed on branches that have not added a test yet. `jest.moduleNameMapper`
in `package.json` maps `react-router/dom` because Jest 27 does not resolve the
package `exports` field.

## Environment and static assets (`public/`)

- `src/services/apiConfig.js` reads `process.env.REACT_APP_API_BASE_URL` and
  appends `/api` (fallback `http://localhost:9090`). The committed `.env` points
  to `http://localhost:9090`. Never hardcode a backend host or put secrets in
  `REACT_APP_*`.
- `public/` (`index.html`, `manifest.json`, `favicon.ico`, `robots.txt`) is
  copied verbatim into `build/`. Keep `logo192.png` / `manifest.json`
  references valid, prefer `src/assets/` for bundled images, and **never put
  `AGENTS.md` or internal docs inside `public/`**.

## Folder map — read the nearest branch file before editing

| Folder                   | Branch file                                                        | Covers                                                                  |
| ------------------------ | ------------------------------------------------------------------ | ----------------------------------------------------------------------- |
| `src/`                   | [src/AGENTS.md](src/AGENTS.md)                                     | Bootstrap, routing, `QueryClient`, authguard, contexts, assets, columns |
| `src/components/`        | [src/components/AGENTS.md](src/components/AGENTS.md)               | Shared UI primitives, navbar, sidebar, legacy profile panels            |
| `src/components/modals/` | [src/components/modals/AGENTS.md](src/components/modals/AGENTS.md) | `BaseModal`, `ConfirmModal`, `FilterModal`, `PaginatedTableModal`       |
| `src/hooks/`             | [src/hooks/AGENTS.md](src/hooks/AGENTS.md)                         | TanStack Query hooks (`hooks/admin/*`)                                  |
| `src/layouts/`           | [src/layouts/AGENTS.md](src/layouts/AGENTS.md)                     | Admin, auth, and legacy user shells                                     |
| `src/services/`          | [src/services/AGENTS.md](src/services/AGENTS.md)                   | Axios boundary, API transport, query keys                               |
| `src/theme/`             | [src/theme/AGENTS.md](src/theme/AGENTS.md)                         | Chakra theme, tokens, component variants                                |
| `src/views/`             | [src/views/AGENTS.md](src/views/AGENTS.md)                         | Auth, shared pages, legacy resident payment                             |
| `src/views/admin/`       | [src/views/admin/AGENTS.md](src/views/admin/AGENTS.md)             | Board management screens (`apartment`, `bill`, `user`, `utilities`)     |

## Guardrails

### Target rules (authoritative for all new & migrated work)

1. **One API boundary.** All HTTP goes through `src/services/apiConfig.js`.
   Never call `fetch`/`axios` directly from a component or hook; add a transport
   function in `src/services/` instead.
2. **No hardcoded hosts or secrets.** Use `REACT_APP_API_BASE_URL` only.
3. **Auth & session contract.** Token lives in `localStorage` under `token`.
   `401` clears the token + TanStack cache and redirects to `/auth/sign-in`,
   except a failed `POST /auth/login` (`BAD_CREDENTIALS` / `ACCOUNT_LOCKED`)
   must stay on the form with an inline error. `403` +
   `code = PASSWORD_CHANGE_REQUIRED` routes to forced password change; any other
   `403` displays a permission-denied error. Target auth (M1) uses
   `{ username, password }`, `GET /me`, `mustChangePassword`, and roles `ADMIN`,
   `ACCOUNTANT`, `STAFF` from the user payload (stop decoding JWT for roles).
4. **Error & pagination contract.** Parse errors with
   `services/apiErrors` (`{ code, message, errors[] }`; branch on `code`, show
   `message`, map `errors[]` to fields) and build lists with
   `services/pagination` (`page/size/sort`, `page` starts at 0, `size` max 100).
5. **Server state belongs to TanStack Query.** Use `src/hooks/` and key
   factories in `src/services/adminKeys.js`; invalidate the resource root on
   mutations.
6. **Money & dates.** Money is integer VND (no float math); format only at
   display time with `utils/formatters` (`formatVnd` → `850.000 đ`). API dates
   are `yyyy-MM-dd`; timestamps are local ISO-8601
   (`yyyy-MM-ddTHH:mm:ss`); enums stay uppercase in code and are labelled with
   `formatEnumLabel`.
7. **Shared UI & theme.** Compose forms from `components/fields/*`, errors with
   `components/errors/FormErrors` + `getApiErrorMessage`, and modals from
   `components/modals/BaseModal` / `ConfirmModal`. Use Chakra tokens (`brand.*`,
   `secondaryGray.*`, `navy.*`) and `useColorModeValue`.
8. **Route config is the navigation source.** Register pages in `src/routes.js`;
   layouts and sidebar derive menus from it.
9. **Account safety.** Target rules (M1-19) lock accounts instead of deleting,
   block self-lock/demotion, and protect the last active `ADMIN`.
10. **Scope & dependencies.** Update [`PROGRESS.md`](PROGRESS.md) (and
    [`TODO.md`](TODO.md) if milestone status changes) in the same PR as
    migration work. Never hand-edit `package-lock.json`; use `npm`.

### Legacy baseline caveats (currently in code; scheduled for removal in M1–M5)

- Current `signIn` still posts `{ name, password }` and decodes `ROLE_ADMIN` /
  `ROLE_USER` from the JWT; `/user/*` resident routes, `NotifModal`,
  `/payments/process`, and manual bill CRUD still exist until M4–M5 decommissions
  them.
- Current `views/admin/user` protects the hardcoded `admin` username across
  `UserTable`, `IconButton`, and `NotifModal`; keep existing screens working
  until replaced by M1-18/M1-19.

## Definition of done

- `CI=true npm test -- --passWithNoTests` and `npm run build` both pass.
- Update [`PROGRESS.md`](PROGRESS.md) for migration tasks (cite concrete test,
  command, or file evidence; never mark `done` from mocks alone).
- State exact commands run. Branch from `main` as `<type>/fe-<topic>`; never
  commit directly to `main`.

# src/components/ — shared UI primitives

Parent rules: [../../AGENTS.md](../../AGENTS.md). Modals detail:
[modals/AGENTS.md](modals/AGENTS.md).

Reusable components imported via absolute aliases (`components/modals/BaseModal`).
Prefer these primitives over raw Chakra markup; theme and token rules are owned
by [../theme/AGENTS.md](../theme/AGENTS.md). Do not import `views/` from here, and
preserve `default` exports.

## Component index

- `buttons/ActionButton.js` — primary Chakra `Button` wrapper (defaults
  `variant="darkBrand"`, `borderRadius="10px"`); use `variant="whiteBrand"` for
  Cancel/Close/Reset actions.
- `card/Card.js` — `Box` bound to `theme/additions/card/card.js` via
  `useStyleConfig('Card', { variant })`. Container for tables and profile panels.
- `errors/FormErrors.js` — renders an error string or array with `WarningIcon`;
  pair it following the error rule in [../../AGENTS.md](../../AGENTS.md) (parser
  and helpers in [../services/AGENTS.md](../services/AGENTS.md)).
- `fields/` — labeled `auth`-variant controls: `AuthInput.js` (with `secure`
  password eye toggle), `FormInput.js`, `FormSelect.js`. `showRequired` controls
  the red asterisk independently of `isRequired`; pass `name` for controlled
  forms.
- `footer/Footer.js` — centered copyright (`variant="admin"` padded vs
  `variant="auth"` unpadded).
- `modals/` — `BaseModal`, `ConfirmModal`, `FilterModal`, `PaginatedTableModal`
  (see [modals/AGENTS.md](modals/AGENTS.md)).
- `navbar/` — `Navbar.js` (breadcrumb + active route title + scroll tracking)
  and `NavbarLinksAdmin.js` (`SidebarResponsive`, color-mode toggle, logout that
  clears all `localStorage` and `queryClient`, navigating to `/auth/sign-in`
  after 2 s).
- `scrollbar/Scrollbar.js` — presentational `renderTrack`/`renderThumb`/`renderView`
  for `react-custom-scrollbars-2`.
- `sidebar/` — `Sidebar.js` (`Sidebar` fixed desktop + `SidebarResponsive`
  mobile drawer) and `components/` (`Brand.js`, `Content.js`, `Links.js`).
  `Links.js` reads `src/routes.js` and renders entries with `/admin`, `/user`,
  or `/auth` layout **and** an `icon` (`/* eslint-disable */` inside `Links.js`).
- `profile/` **(legacy exception)** — `Banner.js`, `Information.js`,
  `General.js`, `ApartmentList.js`, `ApartmentDetailModal.js`,
  `UserListModal.js`, `BillListModal.js`, `ChangePassModal.js`. Supports
  `views/common/Profile.jsx`; `General` and `ApartmentList` still call legacy
  `/user/*` endpoints directly (slated for M1-08/M1-09 and M5-01/M5-05).
  `UserListModal` is also reused by `views/admin/apartment` (`ApartmentTable`) and
  `views/admin/bill` (`BillTable`).

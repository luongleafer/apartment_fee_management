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
- `errors/FormErrors.js` — renders errors with `WarningIcon` per line; accepts
  a string, a string array, `errors[]` objects `{field,message}` (rendered
  `field: message`), or a `fieldErrors` object `{field:message}`; pair it
  following the error rule in [../../AGENTS.md](../../AGENTS.md) (parser and
  helpers in [../services/AGENTS.md](../services/AGENTS.md)).
- `fields/` — labeled `auth`-variant controls: `AuthInput.js` (with `secure`
  password eye toggle), `FormInput.js` (also `errorText`/`isInvalid` for
  per-field server errors), `FormSelect.js`. `showRequired` controls
  the red asterisk independently of `isRequired`; pass `name` for controlled
  forms.
- `fields/FormDateInput.js` — date field built on `FormInput`: renders and
  accepts `dd/mm/yyyy` (digits masked while typing, pasted ISO accepted) but
  reports API `yyyy-MM-dd` through the same `onChange({ target: { name, value } })`
  shape. An incomplete or impossible calendar date reports `''` and stays
  visible, so required/ordering validation and `04#chung`'s date format are
  unchanged. Use it instead of `type="date"` (whose `mm/dd/yyyy` rendering
  follows the browser locale and cannot be forced).
- `modals/` — `BaseModal`, `ConfirmModal`, `FilterModal` (shared by the
  user/apartment/residence screens and the fee/billing/reporting wrappers;
  see [modals/AGENTS.md](modals/AGENTS.md)).
- `tables/ServerTable.js` — shared server-rendered (server-paginated)
  table shell for the apartment/residence admin screens, now also used by
  the fee/ lists, the billing/ lists and the reporting/ detail tables.
  Pagination calls `onPageChange` when passed, else falls back to
  `onSearch({page})`; the search box renders only when `onSearch` is passed
  (lists without a keyword API pass only `onPageChange`). Plus
  `getPaginationItems` and the `toFormError`/`isFormError` form-error
  helpers (`parseApiError`: per-field errors, server message otherwise;
  `toFormError(error, isMappedField?)` keeps the summary when any
  `errors[]` entry is unmapped — the residence tables pass a predicate,
  other consumers keep the legacy per-field-only behaviour).
- `navbar/` — `Navbar.js` (breadcrumb + active route title + scroll tracking;
  its width responds to the `collapsed` prop passed by the admin layout)
  and `NavbarLinksAdmin.js` (`SidebarResponsive`, logout that
  immediately calls `clearSession()` + `queryClient.clear()` and navigates to
  `/auth/sign-in`).
- `scrollbar/Scrollbar.js` — presentational `renderTrack`/`renderThumb`/`renderView`
  for `react-custom-scrollbars-2`.
- `sidebar/` — `Sidebar.js` (`Sidebar` fixed desktop + `SidebarResponsive`
  mobile drawer; the desktop sidebar is collapsible to an icon rail, state
  owned by the layout via `SidebarContext` (`toggleSidebar`, true =
  collapsed) with an internal-state fallback when no provider is present)
  and `components/` (`Brand.js`, `Content.js`, `Links.js`).
  `Links.js` receives its routes as a prop from the layouts (it does not import `src/routes.js`) and renders entries with `/admin`
  or `/auth` layout **and** an `icon`; active matching is segment-exact
  (`isActivePath`: `pathname === layout + path` or `startsWith(path + '/')`).
- `profile/` — `Banner.js`, `Information.js`, `General.js`,
  `ChangePassModal.js`. Supports
  `views/common/Profile.jsx` (`GET /me` via `useMeQuery`). `General` displays
  fullName/email/phone (+ username/role read-only, no age) with an edit mode
  calling `identityApi.updateMe` (`PUT /me`, only those three fields; success
  updates the `['me']` cache + stored user, errors map to fields and keep the
  form). `ChangePassModal` (`currentPassword`/`newPassword`/
  `confirmNewPassword`, `fieldErrors` prop) submits through
  `General.handleSubmit` → `identityApi.changePassword`
  (`PUT /me/password {currentPassword,newPassword}`, no `userId`, no
  preliminary GET; `WRONG_CURRENT_PASSWORD`/`PASSWORD_UNCHANGED`/
  `VALIDATION_ERROR` map back to fields and the modal stays open). On success
  the fresh `LoginResponse` token is stored immediately via
  `identityApi.storeFreshSession` (pre-change tokens are revoked) before the
  `['me']` cache is updated; an empty/malformed body falls back to
  invalidating/refetching `/me` instead of crashing.
  (The legacy `ApartmentList`/`ApartmentDetailModal`/`UserListModal`/
  `BillListModal` panels were removed with the resident shell.)

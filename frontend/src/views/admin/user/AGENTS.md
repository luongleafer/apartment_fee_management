# src/views/admin/user/ — account administration

Parent rules: [../AGENTS.md](../AGENTS.md). Data layer:
`services/identityApi.js` (`listAdminUsers`, `getAdminUser`, `createAdminUser`,
`updateAdminUser`, `changeAdminUserRole`, `changeAdminUserStatus`,
`resetAdminUserPassword`), `hooks/admin/useAdminUsers.js`.

> Account administration only (M1-11..M1-20): server-paginated
> `GET /admin/users`, detail/create/edit/role/status/reset-password against
> the frozen identity contract. The backend `/admin/users*` endpoints are
> 🟢 implemented per [identity.md#api](../../../../../docs/knowledge-base/modules/identity.md#api),
> so this screen is mock-verified with real-backend smoke outstanding.
> Contract shapes: [identity.md#api](../../../../../docs/knowledge-base/modules/identity.md#api)
> (identity.md:260-330) — this screen keeps the edit body of exactly
> `{fullName,email,phone}` per that contract. Resident fields and delete/batch/notify flows were removed
> (locking replaces deletion); `NotifModal.js` is orphaned and untouched
> (removal is M5-02).

## Files

- `index.jsx` — page. Holds server list params
  (`keyword`/`role`/`status`/`page`/`size`/`sort`), calls `useUsersQuery`,
  current user from `useMeQuery` (fallback stored user) for the guards.
- `UserTable.js` (`ColumnTable`) — server page table (no client slicing),
  prev/next + windowed page-number controls (current ±2 with ellipsis,
  first/last reachable; `getPageRange` only for the from–to label) plus an
  empty-state row, create/edit/view
  (`UserModal`), separate role (`ChangeRoleModal`) and reset-password
  (`ResetPasswordModal`) modals, lock/unlock via `ConfirmModal`, errors via
  `parseApiError` (`fieldErrors` per field, server message otherwise).
- `UserModal.js` — create/reset have an optional Temporary Password
  field plus a "Generate random password" checkbox (default checked on
  every open; checked disables the input and sends no password so the
  server generates one, unchecked requires a `validateNewPassword`-valid
  admin-entered password). Create body is
  `{username,fullName,email,phone,role}` plus `temporaryPassword` only
  when admin-entered; edit profile sends exactly `{fullName,email,phone}`;
  view is read-only detail. Responses: a non-empty string
  `temporaryPassword` is revealed once (copy + shown-once warning); `null`
  (key present = admin-set) closes as success; a missing key shows the
  missing-password notice. Email is optional (empty sends `null`).
- `FilterModal.js` — keyword/role/status filters for the server query.
- `ColumnsData.js` — account columns (username, fullName, email, phone,
  role, status, lastLoginAt, createdAt).
- `IconButton.js` — per-row actions (view/edit/change-role/lock|unlock/
  reset-password; no delete). Write actions hidden when the role cannot
  `ACCOUNT_MANAGE`; View stays available.
- `guards.js` — pure self/last-admin guards (`isSelfUser` by id,
  `isSoleActiveAdmin`, `canLockUser`, `canChangeRole`, `canResetPassword`, …);
  lock/demote are disabled for the current user and the sole active ADMIN,
  reset-password only for the current user (an ADMIN changes their own
  password through `PUT /me/password`).
- `NotifModal.js` — orphaned legacy notification composer, not mounted here;
  it keeps a hardcoded `admin` name filter
  (`user.name.toLowerCase() !== 'admin'`, `NotifModal.js:53`).

## Protections

Self-modification (`422 SELF_MODIFICATION_NOT_ALLOWED`) and last-admin
(`422 LAST_ADMIN`) are enforced in `guards.js` (by account id, never by the
username string `admin`) and surfaced from server error codes via
`parseApiError` without corrupting the table/form. Self-reset of a password is
blocked in the UI (`canResetPassword`, self only): the admin endpoint sets
`mustChangePassword` and revokes the caller's own tokens before the one-time
temporary password can be used, so self-service goes through the profile flow.
No `LAST_ADMIN` branch applies, because the caller must be another ADMIN for
the target not to be the caller. (identity.md rule 4 also exempts a same-value
no-op role/status change from `422 SELF_MODIFICATION_NOT_ALLOWED`.) Routing is ADMIN-only:
`routes.js` tags `/admin/resident` with `ACTIONS.ACCOUNT_MANAGE` and
`constants/policy.js:ROUTE_POLICIES` maps it to `ACCOUNT_MANAGE`;
`layouts/admin/index.js` filters the desktop sidebar and `<Route>`s, and
passes the same authorized routes through `Navbar` to the mobile drawer
(`NavbarLinksAdmin`/`SidebarResponsive`).

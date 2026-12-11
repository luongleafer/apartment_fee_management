# src/views/admin/user/ — resident and account management

Parent rules: [../AGENTS.md](../AGENTS.md). Data layer:
`services/adminApi.js` (`usersApi`), `hooks/admin/useAdminUsers.js`.

> **Legacy baseline:** This folder mixes board-account and resident fields and
> still includes delete/notification flows. M1-11..M1-20 and M2-14 split
> account administration (`/admin/users`, lock-not-delete, self/last-admin
> guards) from resident management (`/households`, `/residents`) and remove
> `NotifModal` (M5-02). The values shown below are current-code values; the
> target account status/roles are defined in
> [identity.md](../../../../../docs/knowledge-base/modules/identity.md).

## Files

- `index.jsx` — page. Holds `filters`, calls `useUsersQuery`, renders
  `UserTable` with `columnsDataColumns`.
- `UserTable.js` — the largest admin screen:
  - search (300 ms debounce), sorting, 5 rows/page, selection;
  - create/edit/view through `UserModal`;
  - inline account activation toggle per row (`activate`/`deactivate`);
  - batch activate, batch delete, and notify flows with `ConfirmModal`;
  - notification flow stores selected ids in `localStorage.ids`, then opens
    `NotifModal`;
  - uses `useUserMutations`.
- `UserModal.js` — create/edit/view form. Create adds username, password,
  email, phone, role (`ADMIN`/`USER`); edit/view show phone, role, full name,
  age, resident status (`THUONGTRU`/`TAMTRU`/`TAMVANG`), and apartment numbers
  (comma-separated string). Client-side validation disables Save until valid.
- `FilterModal.js` — shared-filter config: full name, username, apartments,
  floors, status (`ACTIVATED`/`UNACTIVATED`, mapped to `true`/`false`), role.
  `apartment` and `floors` are pipe fields.
- `ColumnsData.js` — re-exports shared configs and defines the 7-column admin
  user table (id, username, role, phone, email, resident status, account
  status).
- `IconButton.js` — action column: view, edit (blocked for admin), delete
  (blocked for admin, loading/success states).
- `NotifModal.js` — notification composer. Fetches `/admin/users`, filters out
  the admin account, lets the user search/select recipients, then posts
  `/admin/send-noti` with `{ residentIds, message }`. Reads initial ids from
  `localStorage.ids` and clears them after success.
  It ignores the `tableData` prop that `UserTable` passes.

## Legacy admin protection

In the current legacy UI, the `admin` account must not be selected, edited,
deactivated, or deleted. Guards exist in `UserTable` (selection/status/edit),
`IconButton` (edit/delete), and `NotifModal` (filtered out); keep them intact
until replaced by M1-18/M1-19 (`self-modification` / `last-admin` + lock-not-delete).

## Gotchas

- `UserTable`'s `handleSubmit` (`UserTable.js`) converts `apartmentNumbers` from a
  comma-separated string to a trimmed array (or `null`) before calling
  create/update; `UserModal.handleSubmit` forwards the raw `formData`.
- The status filter maps `ACTIVATED` → `'true'` and everything else →
  `'false'`; `None` is dropped by the shared filter modal.
- Batch operations re-filter selected ids to exclude admin before calling the
  API.

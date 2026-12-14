# src/components/modals/ — modal primitives

Parent rules: [../AGENTS.md](../AGENTS.md).

Compose these instead of building Chakra `Modal` markup in pages.

## `BaseModal.js`

Shared shell.

- Props: `isOpen`, `onClose`, `title`, `size` (default `5xl`), `footer`,
  `formProps`, `showCloseButton`, `isCloseButtonDisabled`, `children`.
- If `footer` is provided, it renders a `ModalFooter` — note `footer={null}` counts
  as provided (`footer !== undefined`) and renders an empty `ModalFooter`; omit the
  prop to render no footer. If `formProps` is
  provided, body + footer are wrapped in `<form {...formProps}>`.
- Used by the form/detail modals; `PaginatedTableModal` builds its own Chakra
  `Modal` instead.

## `ConfirmModal.js`

Generic confirmation dialog built on `BaseModal`.

- Props: `isOpen`, `onClose` (required), `title`, `message` (fallback body),
  `children` (custom body such as a status `Select`), `confirmLabel`,
  `cancelLabel`, `onConfirm`, `isConfirming`, `confirmProps`, `cancelProps`,
  `size` (default `md`).
- Used for account lock/unlock, apartment delete, fee deactivation,
  period publish/close, and household move-out (among others).

## `FilterModal.js`

Config-driven filter form shared by the user/apartment/residence screens.

- Field config: `{ name, label, column: 0|1, type?, placeholder?, options?,
  defaultValue? }`. With `options` it renders `FormSelect`, otherwise
  `FormInput`.
- `pipeFields` — comma-separated input values converted to pipe-separated
  (`a,b` → `a|b`).
- `valueMap` — optional per-field transform before sending.
- `initialValues` — optional currently-applied params used to seed the fields
  (reseeded each time the modal opens) so search/filter state stays in sync.
- `filterLogicColumn`/`errorColumn` place the AND/OR control and error block.
- On submit it drops empty/`None` values, shows a 300 ms fake progress state,
  then calls `onFilterSuccess(filterParams)` and closes. **It does not call the
  API**; the parent page/query does. The `endpoint`/`noResults*`/`logLabel`
  props passed by callers are currently ignored.

## `PaginatedTableModal.js`

Read-only paginated table modal used by profile list modals.

- Column config: `{ key, label, sortable?, sortValue?, render? }`.
- Client-side sort, 5 rows per page by default, Previous/Next/page buttons,
  `emptyText` fallback. No data fetching.

## Rules

- Keep form state and submit handlers in the caller.
- Surface errors with `FormErrors` inside the modal body (error rule in
  [../../../AGENTS.md](../../../AGENTS.md) and [../../services/AGENTS.md](../../services/AGENTS.md)).
- Add new shells here only if they are genuinely reusable.

# src/views/admin/utilities/ — batch bill creation

Parent rules: [../AGENTS.md](../AGENTS.md).

> These screens are **not registered in `src/routes.js` yet**, so they are not
> reachable from the sidebar. If you expose them, add route entries with icons
> (route/icon rule: [`routes.js` bullet in src/AGENTS.md](../../../AGENTS.md)).
>
> Target: v2 utility import via `POST /periods/{id}/utility-bills/import` (v2),
> owned by [billing.md](../../../../../docs/knowledge-base/modules/billing.md)
> (task M4-15).

## `BatchBillCreation.jsx`

Creates the same bill type for many apartments.

- Loads apartments (`GET /admin/apartment-list`) and fee units
  (`GET /fee-units`).
- Filters apartments client-side by floor, apartment number, resident name, and
  active status.
- Lets the user pick a bill type, due date, and a meter reading per selected
  apartment; estimates amounts from the fee-unit price.
- Submits `POST /bills/batch` with
  `{ billType, dueDate, apartments: [{ apartmentId, meterReading }] }`.

## `UtilityBillsCreation.jsx`

Creates water + electricity bills from meter readings.

- Loads `GET /utility-bills` (apartments, water price/m³, electricity
  price/kWh, default due date), `GET /apartments/list`, and
  `GET /apartments/floors`.
- Filters via `GET /apartments/filter`, with a client-side fallback.
- Readings are keyed `water_<apartmentNumber>` and
  `electricity_<apartmentNumber>`; totals are recalculated on change.
- Submits `POST /utility-bills/generate` with `{ formData: readings, dueDate }`.

## Notes

- Both screens call `api` directly and keep all state locally. This deviates from
  the API-boundary rule ([target rule in services/AGENTS.md](../../../services/AGENTS.md))
  and is tracked as M5-05 in
  [PROGRESS.md](../../../../PROGRESS.md); if they become first-class features,
  move transport into `services/` and state into TanStack Query hooks.
- These screens alone use `formatVnd` from `utils/formatters`; formatting rules
  are in [04#chung](../../../../../docs/knowledge-base/04-api-conventions.md#chung).

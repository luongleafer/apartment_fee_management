# src/views/admin/utilities/ — batch bill creation

Parent rules: [../AGENTS.md](../AGENTS.md).

> These screens are **not registered in `src/routes.js` yet**, so they are not
> reachable from the sidebar. If you expose them, add route entries with icons.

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

- Both screens call `api` directly and keep all state locally. If they become
  first-class features, move transport into `services/` and state into
  TanStack Query hooks to match the rest of the app.
- Money is formatted with `formatVnd` from `utils/formatters`
  (`Intl.NumberFormat('vi-VN')`, integer VND only).

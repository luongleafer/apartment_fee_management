# src/views/admin/bill/ — legacy route location

Parent rules: [../AGENTS.md](../AGENTS.md).

The old manual-bill UI and transport have been removed. The preserved
`/admin/bill` route now renders
[`../billing/`](../billing/AGENTS.md), which lists obligations and payments.
Payment submission remains unwired pending implementation (contract
documented 🟡 with `apartmentId`, billing.md:336-366); do not
restore manual bill create/edit/delete actions or their legacy endpoints.

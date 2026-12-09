# TODO — frontend migration milestones

> Milestone view only. Task status and evidence live **only** in
> [PROGRESS.md](PROGRESS.md) — do not duplicate task rows here. Baseline:
> 2026-12-09. Final feature milestone: **billing**
> ([billing.md](../docs/knowledge-base/modules/billing.md)). Reporting is v1.0
> project scope ([reporting.md](../docs/knowledge-base/modules/reporting.md)),
> tracked outside this M0–M4 migration plan; M5 is release hardening, not a
> feature milestone.

## Status rules

| Status      | Means                                                             |
| ----------- | ----------------------------------------------------------------- |
| not started | no task in the milestone has started                              |
| in progress | at least one task is done or in progress, milestone incomplete    |
| done        | every matching `PROGRESS.md` row is `done` and its evidence holds |

A milestone is never `done` because the screens exist. `done` also requires a
passing `CI=true npm test -- --passWithNoTests` and `npm run build`, and — for
integration milestones — an 🟢 endpoint or a recorded contract response cited in
`PROGRESS.md`.

## Milestone ledger

| ID  | Milestone                           | Depends on                  | Status      | Tasks (done / in progress / left) | Exit criteria                                                                                                                                               |
| --- | ----------------------------------- | --------------------------- | ----------- | --------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------- |
| M0  | Contract-aligned foundation         | —                           | done        | 10 / 0 / 0 (10)                   | Shared API/error/pagination/session helpers, role constants, formatters and a test harness exist; no contract assumptions in components                     |
| M1  | Identity                            | M0                          | in progress | 0 / 1 / 20 (21)                   | Login, `/me`, forced password change, role-aware routing, account administration, lock-not-delete and self/last-admin safeguards work                       |
| M2  | Residence                           | M0, M1                      | not started | 0 / 0 / 15 (15)                   | Apartments, households, residents, residence changes, temporary stay and exports follow the residence contract; derived status and append-only history hold |
| M3  | Fee                                 | M0, M1                      | not started | 0 / 0 / 7 (7)                     | Fee types and periods are manageable under DRAFT/OPEN/CLOSED rules; STAFF is read-only; no hardcoded fee units                                              |
| M4  | Billing (final feature milestone)   | M1, M2, M3                  | not started | 0 / 0 / 16 (16)                   | Publish/close periods; obligations; full/partial/voluntary payments; receipts and notices; ADMIN cancellation; manual bill CRUD removed                     |
| M5  | Decommission old surface and harden | continuous; closes after M4 | in progress | 1 / 0 / 7 (8)                     | Resident/notification/online-payment surfaces removed; direct API calls moved to services; build warning-free; docs updated; three roles smoke-tested       |

Roll-up from `PROGRESS.md`: **11 done**, **1 in progress**, **65 not started** of
**77** tasks. M0 is complete (test/build baseline recorded 2026-12-09); M1 is next,
with M2–M4 still blocked by M1 and by contract gaps listed in
[`PROGRESS.md`](PROGRESS.md#open-decisions--blockers).

## Sequence

```text
M0 ──▶ M1 ──┬──▶ M2 ──┐
             └──▶ M3 ──┴──▶ M4 (final feature milestone)
M5 runs continuously from M1; must be closed before release.
```

## Release gate

- M0–M4 are `done` with all task evidence.
- M5 is `done`, or every remaining M5 item is explicitly deferred with an owner
  and a release-risk note.
- `CI=true npm test -- --passWithNoTests` and `npm run build` pass.
- ADMIN, ACCOUNTANT and STAFF each have a recorded smoke run.
- No removed endpoint appears in `frontend/src` (resident `/user/*`,
  notifications, `/payments/process`, register/OTP/forgot/reset, manual bill CRUD).

---

## Appendix A — Contract baseline (reference, not status)

### A.1 Root AGENTS.md vs identity.md

The repository [`../AGENTS.md`](../AGENTS.md) is correct on the high-level model
but silent on most identity rules. Matches: board members only; residents are
records; integer VND; env-based API base; backend `@PreAuthorize`; Bearer token.

Target vs current, in one line each (current-state evidence lives in
[`PROGRESS.md`](PROGRESS.md)): roles `ADMIN`/`ACCOUNTANT`/`STAFF` (code still
uses `ROLE_ADMIN`/`ROLE_USER`) · role from login `user` + `GET /me`, never JWT ·
login `{ username, password }` → `{ token, expiresAt, user }` · status
`ACTIVE`/`LOCKED` · lock instead of delete · `mustChangePassword` gate ·
`PUT /me/password` without `userId` · residents never log in, `/user/*` gone ·
no notifications · no online payment · errors `{ code, message, errors[] }` ·
server `page/size/sort` · REST nouns, `/admin` only for accounts · account
separate from resident/household · no self-lock/demotion, keep one active ADMIN.

### A.2 Old → new endpoint map (planning level)

| Area          | Old paths used now                                                                                                           | Target paths                                                                                                                                                                                                             |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Login/session | `POST /auth/login` (old body), `/user/home`                                                                                  | `POST /auth/login`, `GET /me`, `PUT /me`                                                                                                                                                                                 |
| Password      | `GET/POST /user/change-password`                                                                                             | `PUT /me/password`, `POST /admin/users/{id}/reset-password`                                                                                                                                                              |
| Accounts      | `/admin/users`, `/add`, `/edit/{id}`, `/delete/{id}`, `/activate/{id}`, `/deactivate/{id}`, `/batch/*`                       | `GET/POST /admin/users`, `GET/PUT /admin/users/{id}`, `/role`, `/status`, `/reset-password`                                                                                                                              |
| Apartments    | `/apartments/list`, `/apartments/filter`, `/admin/apartment-list/*`, `/apartments/batch-update-status`, `/export/apartments` | `GET/POST /apartments`, `GET/PUT/DELETE /apartments/{id}`, `/apartments/floors`, `/apartments/export`                                                                                                                    |
| Households    | `/admin/apartment-list/residents/{id}`, `/residents/admin/filter`, `/export/users`                                           | `/households`, `/households/{id}`, `/households/{id}/move-out`, `POST /households/{id}/residents`, `/residents`, `/residents/{id}`, `/residents/{id}/changes`, `/temp-residences`, `/temp-absences`, `/residents/export` |
| Fees          | `/fee-units`                                                                                                                 | `GET/POST /fee-types`, `PUT /fee-types/{id}`, `/periods`, `/periods/{id}`                                                                                                                                                |
| Billing       | `/admin/bills`, `/bills/filter`, `/confirm-payment`, `/bills/batch-update-status`, `/bills/batch`, `/utility-bills/generate` | `/periods/{id}/publish`, `/periods/{id}/close`, `/obligations`, `/obligations/{id}`, `/households/{id}/obligations`, `/payments`, `/payments/{id}/receipt`, `/payments/{id}/cancel`, `/periods/{id}/notices`             |
| Removed       | `/payments/process`, `/admin/send-noti`, notifications, `/user/*`                                                            | No replacement (out of scope)                                                                                                                                                                                            |

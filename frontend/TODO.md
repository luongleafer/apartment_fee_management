# TODO — frontend migration milestones

> Milestone view only. Task status and evidence live **only** in
> [PROGRESS.md](PROGRESS.md) — do not duplicate task rows here. Baseline:
> 2026-12-09. The final milestone of this migration plan is **billing**
> ([billing.md](../docs/knowledge-base/modules/billing.md)); M5 is release
> hardening, not a feature milestone. Reporting is v1.0 project scope
> ([reporting.md](../docs/knowledge-base/modules/reporting.md)); whether it gets a
> milestone is an [open decision in PROGRESS.md](PROGRESS.md#open-decisions--blockers).

## Status rules

A milestone's status is a roll-up of its `PROGRESS.md` rows: `not started` when no
row has started, `in progress` while at least one row is `done`/`in progress` and
the milestone is incomplete, `done` when every matching row is `done`. Status,
evidence and test/build requirements are defined only in
[PROGRESS.md#status-and-evidence-rules](PROGRESS.md#status-and-evidence-rules).

## Milestone ledger

| ID  | Milestone                           | Depends on                  | Status      | Tasks (done / in progress / left) | Exit criteria                                                                                                                                               |
| --- | ----------------------------------- | --------------------------- | ----------- | --------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------- |
| M0  | Contract-aligned foundation         | —                           | done        | 10 / 0 / 0 (10)                   | Shared API/error/pagination/session helpers, role constants, formatters and a test harness exist (evidence in [PROGRESS.md](PROGRESS.md))                    |
| M1  | Identity                            | M0                          | done        | 21 / 0 / 0 (21)                  | Login, `/me`, forced password change, role-aware routing, account administration — per [identity.md](../docs/knowledge-base/modules/identity.md)              |
| M2  | Residence                           | M0, M1                      | done        | 17 / 0 / 0 (17)                   | Apartments, households, residents, changes, temporary stay, exports — per [residence.md](../docs/knowledge-base/modules/residence.md)                         |
| M3  | Fee                                 | M0, M1                      | in progress | 6 / 1 / 0 (7)                     | Fee types and periods under DRAFT/OPEN/CLOSED — per [fee.md](../docs/knowledge-base/modules/fee.md); formal permission-matrix confirmation remains open ([PROGRESS.md](PROGRESS.md#open-decisions--blockers)). |
| M4  | Billing (final milestone of plan)   | M1, M2, M3                  | done        | 15 / 0 / 1 (16)                   | Publish/close, obligations, payments, receipts/notices, cancellation — per [billing.md](../docs/knowledge-base/modules/billing.md); manual bill CRUD removed; unresolved contract/DTO decisions remain in [PROGRESS.md](PROGRESS.md#open-decisions--blockers); (v2) M4-15 excluded from v1 gate. |
| M5  | Decommission old surface and harden | continuous; closes after M4 | in progress | 5 / 1 / 2 (8)                     | Resident/notification/online-payment surfaces removed; direct API calls moved to services; build warning-free; docs updated; three roles smoke-tested       |

Global roll-up and counts: [PROGRESS.md#summary](PROGRESS.md#summary). M0 is
complete (baseline 2026-12-09); M1 complete (2026-12-14); M2 complete (2026-12-14, residence.md 🟢); M3 in progress pending
formal permission-matrix confirmation; M4 done except v2 M4-15 (2026-12-14, billing.md 🟢 incl. backend-implemented `GET /payments` list per M4-09; notices 🟡 FE mock-only) with remaining gaps tracked in
[PROGRESS.md#open-decisions--blockers](PROGRESS.md#open-decisions--blockers). M5 advanced 2026-12-14 (audit-fix pass: M5-01/M5-03 done, M5-05 in progress).

## Sequence

```text
M0 ──▶ M1 ──┬──▶ M2 ──┐
             └──▶ M3 ──┴──▶ M4 (final milestone of this plan)
M5 runs continuously from M1; must be closed before release.
```

## Release gate

- M0–M4 are `done` with all **v1** task evidence ((v2) rows excluded — see last bullet below)
  ([PROGRESS.md#status-and-evidence-rules](PROGRESS.md#status-and-evidence-rules)).
- M5 is `done`, or every remaining M5 item is explicitly deferred with an owner
  and a release-risk note.
- Test/build pass: commands in
  [AGENTS.md#commands-run-in-frontend](AGENTS.md#commands-run-in-frontend); evidence
  rules in [PROGRESS.md](PROGRESS.md#status-and-evidence-rules).
- ADMIN, ACCOUNTANT and STAFF each have a recorded smoke run.
- No removed endpoint appears in `frontend/src` —
  [04#api-cũ-bị-bỏ-không-có-thay-thế](../docs/knowledge-base/04-api-conventions.md#api-cũ-bị-bỏ-không-có-thay-thế).
- Reporting (v1.0 in docs) has no release criteria and no milestone yet — release
  is blocked pending the [PROGRESS open decision](PROGRESS.md#open-decisions--blockers)
  (its own milestone, or an explicit waiver from v1.0); do not invent criteria.
- (v2) rows (currently M4-15) are excluded from the v1 release gate pending a v2 decision.

---

## Appendix A — Where the contract lives (reference)

- Common rules (auth, errors, pagination, dates, money, HTTP codes) and the
  removed-API list: [04-api-conventions.md](../docs/knowledge-base/04-api-conventions.md).
- Endpoint tables and request/response examples: the *API* section of each module —
  [identity](../docs/knowledge-base/modules/identity.md),
  [residence](../docs/knowledge-base/modules/residence.md),
  [fee](../docs/knowledge-base/modules/fee.md),
  [billing](../docs/knowledge-base/modules/billing.md),
  [reporting](../docs/knowledge-base/modules/reporting.md).
- Module → screen → owner table:
  [05-frontend-guide.md](../docs/knowledge-base/05-frontend-guide.md).
- Old path lookup: search `docs/knowledge-base/` for the old path; a module table's
  *Thay cho API cũ* column points to the replacement, and "bỏ" means remove the
  screen/call — see
  [05#đọc-bảng-endpoint](../docs/knowledge-base/05-frontend-guide.md#đọc-bảng-endpoint).

# CP07 dashboard foundation plan
For agentic workers: executing-plans, inline only, no delegation.
Spec: docs/superpowers/specs/2026-11-14-cp07-dashboard-foundation.md
Goal: new modern shell and minimal Home with real Java-backed identity/date.

## Task1 Java Home
- [x] Failing DashboardIT for authenticated identity, anonymous401, invalid zone400,
  account/role isolation; unit tests for Clock-based timezone/date boundary.
- [x] dashboard/HomeResponse, DashboardService, DashboardController and explicit
  configuration; GET /api/dashboard/home?timeZone=<IANA zone>, UTC default.
- [x] SessionIdentityFilter supplies trusted identity; Java never accepts posted names.
Expected: targeted tests green, no DB schema change.

## Task2 New React shell
- [x] Failing unit/browser checks for menu order, light default, Home and placeholders.
- [x] Central navigation metadata; responsive sidebar/header and mobile focus/escape.
- [x] Theme bottom control and language cookie allowlist (en/es/pt/ko); locale-aware date.
- [x] Minimal Home view using typed API client; loading, safe retry/error and401 handling.
- [x] Retain Security settings, remove legacy dashboard mounts and badge polling.
Expected: type/lint/build and new browser journey green, no pending API requests.

## Task3 Regression and handoff
- [x] Run full Java/frontend checks and disposable Java/Postgres Chrome tests including
  old signup/login/recovery journeys, desktop/mobile, theme persistence, language,
  placeholder navigation, logout, no horizontal overflow or browser errors.
- [x] Update API docs, architecture/checkpoint/STATUS and supersede CP07 priority proposal.
- [x] Review screenshots/source, restart local services, stop for user review; no Git publish.
Tasks1–3 complete. Evidence in docs/checkpoints/CP07.md. No independent/delegated review per project rule; author self-review recorded. No implementation beyond user-selected CP07 scope; no commit/push.

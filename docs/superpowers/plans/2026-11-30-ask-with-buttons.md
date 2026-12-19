# Ask with buttons implementation plan
Execute inline with executing-plans. Spec: ../specs/2026-11-30-ask-with-buttons.md. No commit/push.
Architecture: typed branching DAG, durable accepted prompt snapshots and existing outbox/run worker; React transport/editor only.
- [x] Write button bounds test and observe missing implementation failure.
- [x] Add typed button config, FlowPaths graph/variable rules, V12 durable prompt table; sync master and migration assertions.
- [x] Resolve button/header/footer snapshots; Meta interactive/button adapter; prompt acceptance/consumption and wait/fallback/carry-on progression. Test legacy and questions.
- [x] Add header editor/labels/paths/carry-on, canvas handles and branch-aware checks/picker. Test real browser save/reload/activation/mobile.
- [x] OpenAPI, feature/spec/checkpoint/status docs; full Java/PostgreSQL, frontend lint/unit/build, browser and independent final review.
- [x] Back up local DB, apply V12 on startup, verify health/ngrok, record evidence and stop for user review.


Resume verification completed 30 November 2026. Evidence: docs/checkpoints/ASK_WITH_BUTTONS.md. V12 applied after verified backup; local Java/frontend healthy. Ngrok4040 unavailable and live Meta verification remains operator-dependent. No implementation changes, commits or pushes in this resume.

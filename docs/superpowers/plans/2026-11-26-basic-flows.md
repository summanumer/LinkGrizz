# Basic Automation flows checkpoint

User requests a basic version of adding a flow from the original project before
defining further behavior. Follow the existing Java/PostgreSQL ownership and React
frontend. Execute inline; no commit/push, no subagents. Existing channel work stays.

## Design
Automation menu opens a draft flow list, Add flow asks for a name and creates
Start -> Message -> End. A visual sequence editor can edit name/description,
trigger metadata (manual/keyword/first message), keywords and message text, and
add/remove messages. Persist explicit canonical node keys/next edges using existing
flows/flow_nodes tables, not an unrelated new storage model. No activation, Meta
calls, public API keys, HTTP nodes or runtime execution in this checkpoint.
All workspace members read; agents/admins/owners write, matching existing RLS.
Do not expose or overwrite preexisting unsupported graphs; return a clear error.
V7 adds optimistic revision; SQL master regenerated. PUT atomically replaces nodes
only after revision check. Existing active flows cannot be edited through this API.

## Plan
- [x] Add real HTTP/PostgreSQL tests for create/load/save, ownership, role and
  CSRF/origin, invalid graph and stale revision; observe initial failure.
- [x] Add Java flows feature controller/service/repository/validation, narrow
  security matchers and V7 revision with regenerated master SQL.
- [x] Replace gated Automation page with list/create; add editor route and React
  components/API client. Reuse old flow types/concepts and existing UI controls.
- [x] Run targeted API suite, frontend type/lint/build and real browser save/reload
  journey including mobile. Review permissions/concurrent updates and draft state.
- [x] Update OpenAPI and checkpoint/status docs; back up local DB, restart Java
  to apply V7 and verify app. Stop for user review; no commits/pushes.

Completed inline. Evidence and remaining scope: docs/checkpoints/BASIC_AUTOMATION_FLOWS.md. No Git integration performed.

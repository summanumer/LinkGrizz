<!-- Superseded by CHANNEL_BOTS_CANVAS.md for channel assignment, canvas and activation/runtime. Retained as historical checkpoint. -->
# Basic Automation flows — 26 November 2026

## Scope and how to test

Open http://localhost:3001 and choose Automation in the side menu. Choose Add flow,
enter a name and Create flow. The basic editor starts with Start -> Message -> End.
Edit name, description, trigger metadata, keywords and message text. Add or remove
message steps, then Save draft. Reload to check persistence. All flows returns to
the workspace's list. Existing channel configuration is not modified.

This is a basic adaptation of the original project's conversational flows, not its
separate rule automation engine. It retains flow/node tables and canonical
next_node_key graph edges. The first editor is a connected vertical sequence;
dragging, branching, templates and other node types are future work. Blank messages
and empty keyword lists are allowed while drafting.

Saving is draft-only: no activation, WhatsApp send, webhook dispatch, collected
replies or API-call nodes. Channel connection testing has been reported working by
the user with Meta's test account/number. This checkpoint does not prove delivery.

## Implementation

- React: components/automation/flow-list.tsx and flow-editor.tsx; typed transport in
  lib/api/flows.ts. Routes /automations and /automations/flows/[id]. Existing
  unfinished /flows and legacy automation edit/new routes stay gated out.
- Java: com.whatsappconnect.flows contains controller, service, repository and safe
  error mapping. API is /api/workspace/flows (GET/POST), /{id} (GET/PUT).
- Every read resolves session membership. Viewer can read, agent/admin/owner can
  write, consistent with existing PostgreSQL RLS. Tenant IDs are never accepted
  from the client. Writes require CSRF and allowed Origin. GETs are no-store.
- Create seeds start/message_1/end. PUT stores a canonical graph atomically and
  increments revision. Stale writes return409; missing/other-tenant returns404.
  Unsupported existing graphs and non-draft edits are rejected instead of flattened.
- Existing flows/flow_nodes from V2 reused. V7 only adds nonnegative revision and a
  workspace/updated index. database/schema.sql is regenerated; V1-V6 unchanged.
  Table counts unchanged: identity5, public41 including Flyway. Next migration V8.
- List is bounded to200 most recent rows with hasMore. Name max100, description1000,
  messages50x4096, keywords30x100. Add pagination before larger installations.

## Resume / remaining work

Do not commit, push, merge or switch branch without user approval. All work remains
on feature/cp07-dashboard-foundation along with the preceding uncommitted work.
Define flow behavior with the user before adding runtime execution or more nodes.
The requested shared platform-owned Meta app model is still a separate pending
change; workspace Meta config from V6 remains as implemented and is not moved here.

Verification and local migration evidence are recorded in docs/STATUS.md after
checks complete. Test databases are disposable; no real customer messages are sent.

## Basic flows — verified locally, 26 November 2026

- Initial red API test: 3 failures (expected201, got403 because endpoints were not implemented). After implementation: 3 flow API tests plus12 schema/migration checks pass, alongside9 Java unit tests (.cache/flows-api.log).
- Channel API regressions:5 tests pass (.cache/flows-browser-api.log). First browser run was blocked by the existing project Next dev server; verified and stopped that process before rerun.
- Real Chrome + Java/PostgreSQL flow create/save/reload, message removal, route navigation and mobile overflow checks pass (.cache/flows-browser-final.log and .cache/flows-browser.log). Desktop list/editor and mobile steps screenshots inspected.
- Frontend16 unit tests, TypeScript and production build pass; lint0errors/60 inherited warnings. Logs: .cache/flows-unit.log, flows-typecheck.log, flows-build.log, flows-lint.log.
- OpenAPI26paths/75 resolved local references. SQL master synchronization passes. V7 applied through normal Java startup after backup local-data/backups/flows-before-v7-20261126-142801.dump.
- Local database: Flyway7, identity5/public41 tables including history;1 existing WhatsApp channel preserved. Java health and frontend proxy UP, frontend login200. App running http://localhost:3001; choose Automation -> Add flow.
- Drafts only: no WhatsApp execution, send/reply, branching or HTTP nodes. Shared platform Meta-app onboarding remains pending separately. No commit/push/merge, no branch switch, no subagents; original project tracked files/database untouched.

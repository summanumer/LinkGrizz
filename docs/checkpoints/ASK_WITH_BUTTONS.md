# Ask with buttons checkpoint — 30 November 2026
Project D:/whatsapp-connect-ai; branch feature/cp07-dashboard-foundation. No commit/push/merge/branch switch. Original project/database untouched.

## Tiny manual test
1. Pause a bot. Add Ask with buttons, enter Pick a department:, optional footer, then Sales and Support labels.
2. Add separate Send message nodes for Sales and Support and a third for other replies. Connect each to End.
3. In Next steps select a destination for each option and No match / other; connect Start to the buttons step. You can also drag each button's handle to its destination.
4. Optionally Add a picture, video or document on top; Upload, Gallery or a public HTTPS File URL. Remove it if not needed. Audio is not supported as a header.
5. Save and activate; send the keyword from your eligible Meta test recipient. By default only the prompt arrives; tapping Sales follows Sales, typing text follows Other.
6. Enable Carry on without waiting in a paused draft, save/reactivate. The Other/default path runs immediately; a later tap still takes its option path. Taps replace pending continuation, not a second simultaneous live run. One already claimed send can finish.

## Rules and operational limits
1–3 unique plain labels, max20 characters; rendered prompt1–1024/footer<=60. Header image/video/document, using existing file limits and workspace ownership. Every option/default path must connect, no loops, all nodes reachable, exactly one Start/End. Shared downstream nodes only use flow variables collected on every incoming path. No answer-variable/contact-field save in this step.

Buttons use signed Meta inbound routing, matching context/provider ID, recipient/channel scope and single-use prompt consumption. Typed labels go to No match, never match by title. Restart preserves accepted prompts. New keyword bots supersede old prompts. Pause/revision/disconnect/24-hour expiry invalidates them. Failed/uncertain prompts never open and are not retried automatically. Accepted is not delivered/read. No typing delay, general condition/HTTP node, template, analytics or retention cleanup in this checkpoint.

## Database and resume
V12__automation_reply_buttons.sql adds bot_button_prompts plus CHECK support. Master database/schema.sql synchronized. Java/Flyway applies once after local backup. Do not manually replay the master or change V1–V12 after application. Next migration V13. Preserve private config/media.

Spec: ../superpowers/specs/2026-11-30-ask-with-buttons.md. Plan: ../superpowers/plans/2026-11-30-ask-with-buttons.md. Maintained feature guide: ../AUTOMATION_FUNCTIONALITY.md. OpenAPI includes typed button config on existing flow endpoints.

## Review and verification
Independent review identified text-only keyword bots leaving older prompts open; corrected with a shared supersede operation before both legacy and stateful execution. Regression covers a new text bot and late tap interrupting a later question while retaining prior variables. Initial bounded-heap integration tests pass. Final full-suite, frontend/browser, local migration/health evidence follows. Host memory/paging limits required sequential checks and a production browser-test mode; tests still use disposable PostgreSQL and fake Meta, never live customer messages.

## Final evidence — 30 November 2026
- Full Java verification passed: 23 unit + 100 integration = 123 tests, zero failures/errors/skips (.cache/buttons-full-java-final.log). Includes 10 ButtonRuntimeIT cases for wait/tap/fallback, carry-on/late choices, restart, deduplication, stale context/sender rejection, private header/workspace isolation, pause/expiry/failure, superseding text bots, acceptance races and merged-variable validation.
- All five real Chrome journeys passed against disposable Java/PostgreSQL and fake Meta (.cache/buttons-browser-final.log and .cache/flows-browser.log). Buttons header types, footer insertion, label add/remove/limit, distinct branch handles/destinations, carry-on, save/reload, activation locking and mobile overflow checked; existing text/media/link/question journeys also pass. Desktop screenshot .cache/ask-with-buttons-desktop.png inspected.
- Frontend 16 unit tests passed; lint zero errors/60 inherited warnings (.cache/buttons-unit-resume.log, buttons-lint-resume.log). Production build/TypeScript passed for isolated browser origin and again for local Java8081 (.cache/buttons-build-resume.log and buttons-build-local-final.log). Sequential bounded-memory checks resolved the earlier resource failure; no outstanding failed gate.
- Final independent read-only feature review found no actionable issues. OpenAPI has 34 paths and 96 resolved local references. Master SQL synchronization and tracked whitespace checks pass. No new dependency or implementation change was needed during this resume.
- Verified backup: local-data/backups/before-v12-20261130-122849.dump (pg_restore manifest checked). Normal Java startup applied V12 once. Flyway12, identity5/public47 tables including Flyway history; one existing channel preserved. Next migration V13; V1–V12 remain immutable.
- Local Java8081 and frontend3001/proxy are UP; /login HTTP200. Frontend rebuilt for Java8081 and started in production mode. Logs .cache/buttons-local-backend.log and buttons-local-frontend.log. Ngrok local API4040 is unavailable; public webhook/live Meta testing requires restarting the operator's tunnel to3001 and checking its callback. No real WhatsApp messages were sent by verification.
- Work remains local/uncommitted on feature/cp07-dashboard-foundation; no commit/push/merge/branch switch. Original project and omni_connect database untouched. Checkpoint complete for local review at http://localhost:3001; use the tiny manual test above for live verification. Stop before unrelated modules.

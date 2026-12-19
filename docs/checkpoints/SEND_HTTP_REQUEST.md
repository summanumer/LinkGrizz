# Send HTTP request checkpoint
Target D:/whatsapp-connect-ai, existing feature/cp07-dashboard-foundation. User approved design and implementation. No commit/push/merge; original project/database untouched.

## Manual review
1. Pause/create a bot and add the pink Send HTTP request step. Set method and a public HTTPS endpoint you control; Insert a value can use custom fields or earlier answers.
2. Add headers and choose The contact or Custom JSON. Configure one or more reply paths and variable/custom-field destinations. Connect Start, Success and Failure paths to End.
3. Save the new step. Under Test it choose A pretend contact or search/page through subscribers, supply prior-variable test values where required, then Send a test request. This really calls the target but only previews mappings; no contact writes or successor execution.
4. Inspect Recent calls for status, attempts and mapping outcomes. Signing details allow owner/admin Show/Copy/rotation. Protect the secret on your receiving server and verify signatures/idempotency before performing actions.
5. Save/activate and trigger using an eligible Meta test recipient to verify live routing. Automated checks never send live customer messages or call real business endpoints.

## Persistence and operational constraints
V13__automation_http_requests.sql and database/schema.sql synchronized. Keep V1–V13 immutable once applied; next version V14. Request config/snapshots/signing keys encrypted with existing private server key; preserve that key. No manual master replay. Tests use disposable PostgreSQL, fake Meta/HTTP and controlled local TLS servers.

Implementation, review and local verification are complete; see evidence below.
## Verification evidence - 6 December 2026
- Core Java: 43 unit and 113 PostgreSQL integration tests passed in .cache/http-final-java-browser.log. Its separate browser wrapper failed from an oversized test signup email; fixed and rerun separately.
- Frontend: 20 unit tests passed (.cache/http-frontend-unit.log); lint 0 errors/60 inherited warnings (.cache/http-frontend-lint.log). TypeScript and production builds passed. Desktop/mobile screenshots inspected, including the final signing/test text cleanup.
- Review regressions cover ghost HTTP nodes, null branches, deleted-contact mappings, protected bare query values, header deletion/reordering and mapping diagnostics. Transport tests use controlled TLS; browser HTTP test polling is mocked while real API/runtime tests exercise the durable queue. No live business endpoint or WhatsApp customer message was used.
- Master schema synchronization passed. OpenAPI: 42 paths/163 resolved local references.
- Verified pre-V13 backup: local-data/backups/before-v13-20261206-052724.dump; pg_restore manifest .cache/http-backup-manifest.txt identifies whatsapp_connect_ai and 738 entries.

## Completed locally - 7 December 2026
- All six Chrome automation journeys passed (.cache/flows-browser.log, .cache/http-ui-final-browser.log). The existing buttons journey now tidies its canvas before saving so overlapping cards cannot intercept its reload click.
- Final production build passed (.cache/http-local-build-final.log), using Java8081. Schema sync and tracked whitespace checks passed after trimming STATUS EOF.
- Normal startup applied V13 once. Read-only verification: Flyway13, identity5/public49 tables including history, existing channel1 preserved. Next migration V14; V1-V13 immutable.
- Java8081, frontend3001/api/health and public https://unleash-patriarch-voicing.ngrok-free.dev/api/health report UP; /login HTTP200. Existing ngrok tunnel targets http://localhost:3001. Logs .cache/http-local-backend.log and .cache/http-local-frontend.log.
- Ready for local review at http://localhost:3001. No commit, push, merge, original-project/database changes or real customer messages.

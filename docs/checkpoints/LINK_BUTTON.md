# Link button checkpoint — 30 November 2026

## Scope and use
Implemented in D:/whatsapp-connect-ai on feature/cp07-dashboard-foundation. No commit, push, merge or branch switch authorized for this task. Original TypeScript project and original database are untouched.

1. Open Automation; pause the bot before editing.
2. Add Link button. Enter Message, Button text and a public HTTPS Link URL.
3. Optionally enter Footer. Insert a value searches Contact and Custom fields; custom values come from Subscribers and definitions from Settings → Inbox → Contact fields.
4. Connect Start → Link button → End (or another reply), configure the keyword/number, save and activate.
5. Send a new trigger message from the eligible Meta test recipient. Clicking the reply button opens the URL; there is no click-triggered continuation.

Message/URL/footer can contain existing variable tokens. Message resolves to1–1024 characters, label1–20, footer0–60, URL up to2048. Empty footer is omitted; an invalid resolved URL or excessive resolved content fails before a provider call. No templates/headers/multiple buttons/click analytics. The existing 24-hour reply window applies.

## Database and architecture
V10__automation_link_button.sql changes only the flow_nodes CHECK constraint. No tables or user data are removed. Java/Flyway applies V10 automatically once at startup; do not run database/schema.sql on the existing database. The generated master includes V10. Next SQL version V11.

The typed graph stores linkButton JSON; activation checks configuration and known variables. ReplyAction snapshots contact values at receipt processing; later contact edits do not change queued replies. BotWorker uses MetaClient.sendLinkButton; the adapter posts interactive/cta_url through the channel's existing credentials. Existing signed webhook, routing, deduplication, sequencing and cancellation apply. Old text/media queued snapshots remain readable.

OpenAPI: docs/api/auth.openapi.json BotNode/BotLinkButton. Specification: ../superpowers/specs/2026-11-30-link-button.md. Plan: ../superpowers/plans/2026-11-30-link-button.md. Maintained functionality: ../AUTOMATION_FUNCTIONALITY.md.

## Verification and resume
Final verification/startup evidence is appended below. Automated provider calls use fakes; no real customer link messages are sent during tests. Real WhatsApp delivery remains the operator's smoke test. The user confirmed the preceding media delivery works; no further investigation or resend was performed.

## Final evidence — 30 November 2026
- Full Java verification:17 unit +82 integration =99 tests, zero failures/errors/skips (.cache/link-button-full-java.log). Includes provider JSON/footer omission, expanded limits, missing URL, snapshot stability, duplicate receipt and existing text/media delivery.
- Real browser: all3 bot journeys pass, including link footer variable insertion, preview, connected graph, save/reload, active locking and mobile overflow (.cache/link-button-browser-final.log; .cache/flows-browser.log). Desktop screenshot inspected at .cache/link-button-desktop.png.
- Frontend16 unit tests and production build/TypeScript pass; lint0 errors/60 inherited warnings (.cache/link-button-{unit,build,lint}.log).
- Review corrected URL validation to allow public HTTPS navigation anchors and valid ports without relaxing media-fetch URL rules. Required nonnull label validation prevents malformed API drafts. No outstanding review finding. OpenAPI34 paths/92 resolved references; synchronized master and whitespace checks pass.
- Backup: local-data/backups/before-v10-20261130-095828.dump. Java startup applied V10 successfully. Flyway10; identity5/public45 tables including Flyway history. Existing data/configuration retained.
- Local Java8081 is healthy; frontend3001 login returns200. Existing ngrok HTTPS tunnel targets localhost:3001. Logs: .cache/link-button-local-{backend,frontend}.log. No real WhatsApp messages sent by verification; activate a configured bot and send a new keyword for the live test.
- No commit/push/merge/branch switch. For continuation, read this file, AUTOMATION_FUNCTIONALITY.md, STATUS.md and the completed plan. Keep V1–V10 immutable; next migration V11. Stop for user review.

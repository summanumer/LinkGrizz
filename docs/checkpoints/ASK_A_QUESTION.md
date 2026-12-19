# Ask a question checkpoint — 30 November 2026
Target D:/whatsapp-connect-ai; branch feature/cp07-dashboard-foundation. No commit/push/merge or branch switch. Original repository/database untouched.

## Tiny manual test
1. Pause your bot. Add Ask a question: What is your order number? Expected answer Number, variable order_number. Optionally select a compatible custom field.
2. Set Reply if the answer is invalid, e.g. Please type a number. Enable skip if wanted.
3. Connect Start → Question → Send message → End. Message: Your order number is {{flow.order_number}}, using Insert a value → Flow variables.
4. Save, activate, send its trigger keyword from the eligible Meta test recipient. Only the question should arrive.
5. Send invalid text: invalid reply arrives, bot still waits. Send123: continuation contains123. Inspect saved contact field in Subscribers.
6. Multiple choice: add unique options, then choose from the WhatsApp list or type the exact label. Optional skip is typed skip; it preserves the contact field.

## Persistence and scope
Java owns validation/saving/continuation. SQL: backend/src/main/resources/db/migration/V11__automation_questions.sql. Adds bot_runs, nullable delivery association and CHECK value; master synchronized. Flyway applies once after backup, no manual SQL. Next migration V12.
Run variables are per customer/channel/run; custom fields persist for future runs. PostgreSQL preserves waits on restart. Pause/revision/disconnect or24-hour expiry cancels them. New valid answers reset the reply-window origin. Failed/uncertain prompts never become answerable. No automatic resend, branching, HTTP node, timeout action, template, answer-history UI or run-retention cleanup yet.

Spec: ../superpowers/specs/2026-11-30-ask-question.md. Plan: ../superpowers/plans/2026-11-30-ask-question.md. Full feature guide: ../AUTOMATION_FUNCTIONALITY.md. OpenAPI includes BotQuestion on existing flow endpoints.

## Review and resume
Review found oversized invalid-reply substitution could poison receipt processing. Regression reproduced then verified per-run failure handling: .cache/question-regression-red.log and question-regression-green.log. Added acceptance-race coverage; in-flight answers remain durable until prompt acceptance. Final read-only review found no additional actionable issue. Tests use fake providers; no real customer messages were sent. Read this checkpoint, STATUS and plan before continuing. Preserve applied migrations/private configuration. Final verification/startup evidence follows.

## Final evidence — 30 November 2026
- Java full verify:19 unit +90 integration =109 tests, zero failures/errors/skips (.cache/question-full-java.log). QuestionRuntimeIT8 cases cover typed save/continuation, custom field, skip, multiple questions, duplicates, old choices, channel isolation, pause/expiry/send failure, new worker instance, invalid-reply overflow and in-flight acceptance race. Additional final account RLS assertion passed in .cache/question-tenant-final.log.
- Browser: all4 text/media/link/question journeys pass (.cache/question-browser-final.log, .cache/flows-browser.log). Question options, custom selector, later-variable insertion, preview, save/reload, activation lock and mobile overflow checked. Screenshot .cache/ask-question-desktop.png visually inspected.
- Frontend16 unit tests pass; lint0 errors/60 inherited warnings; final production build/TypeScript pass (.cache/question-unit-final.log, question-lint-final.log, question-build-final.log). First parallel run exhausted Node memory before UI execution; stopping local app and running checks sequentially resolved it. No outstanding failed check.
- OpenAPI34 paths/93 resolved references; master synchronization and whitespace checks pass. No new external dependency. Final read-only review found no remaining actionable finding after the invalid-reply fix.
- Backup local-data/backups/before-v11-20261130-111922.dump. Java startup applied V11 successfully, preserving existing configuration/data. Flyway11; identity5/public46 tables including Flyway history. Next migration V12; keep V1–V11 immutable.
- Local Java8081 and frontend3001/proxy health UP; /login200. Existing ngrok HTTPS tunnel targets localhost:3001, callback unchanged. Logs .cache/question-local-backend.log and question-local-frontend.log. No live customer messages were sent by verification; use the tiny manual test above.
- No commit/push/merge/branch switch. Stop for user review. Resume from this checkpoint, STATUS, AUTOMATION_FUNCTIONALITY and completed plan; do not start an unrelated module automatically.

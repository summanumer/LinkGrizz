# Migration status and resume instructions
Updated:29November2026.

## Git and scope
main/GitHub remain CP05 at42459a2. Accepted CP06 is committed locally as ee77189,
not pushed or merged. Current branch feature/cp07-dashboard-foundation builds on CP06.
CP07 changes are local/uncommitted. ALWAYS ask before every future commit/push.
Routine implementation choices are delegated. No original repo/omni_connect changes.

## CP07 — user-selected scope
New workspace navigation with Home, Inbox, Subscribers, Broadcast, Automation and
AI Agent; bottom Theme, Language and Settings. Light default, minimal Hello/name/date
Home. This explicitly supersedes the earlier CP07 metrics/charts proposal.
Java Home endpoint and new React shell implemented. Other menus are placeholders;
CP06 Security settings remains functional. User-approved multi-channel extension adds V4; no manual SQL.

## Verification and resume
52 Java tests and16 frontend unit tests passed; build/type/lint and six browser
transport cases passed. Lint61warnings/0errors. Final dashboard/signup/recovery
browser verification passed; inspect .cache/cp07-browser.log and dashboard log.
Read docs/checkpoints/CP07.md and the CP07 spec/plan in docs/superpowers/.
Browser checks,13-path OpenAPI/snapshot verification, visual review and local restart completed.
Then stop for user review. Do not start another checkpoint or publish Git changes.
Live email remains TODO in docs/GO_LIVE_EMAIL_TODO.md; local capture still applies.

CP07 ready for manual review: http://127.0.0.1:3001/login -> /dashboard. Backend8081/frontend3001 are running. Five real Java/PostgreSQL Chrome cases pass across the three harnesses;52 Java tests,16 frontend tests and six transport cases pass. Nothing committed/pushed for CP07.

Meta foundation research/design: see docs/META_WHATSAPP_FOUNDATION.md. Existing TypeScript integration reviewed; proposed manual Channels setup and Java/public API boundaries documented. V4 multi-channel schema extension is now implemented/applied; Meta API/UI implementation remains pending and Embedded Signup remains proposed/disabled.

## CP07 multi-channel extension - completed 14 November 2026

User authorized this database change in the current checkpoint. Generic channels
support many per workspace and extensible types; WhatsApp configuration is unique
per channel. Conversations/broadcasts require an explicit channel; messages inherit
their conversation channel. Original database/project untouched.

V4__workspace_channels.sql added; V1-V3 unchanged; database/schema.sql regenerated.
SQL helper deduplication, invitations and broadcasts are channel-aware. Refer to
docs/checkpoints/CP07_CHANNELS.md and the workspace-channels plan for exact scope.

Fresh full verification: scripts/maven.ps1 verify BUILD SUCCESS, 3 unit + 58
integration = 61 tests, zero failures/errors/skips. Includes nine new channel and
V3-to-V4 upgrade cases. Logs: .cache/cp07-channels-verify.log. Snapshot -Check passes.
git diff --check passes. Existing 16 frontend tests/build/browser evidence above
belongs to the earlier CP07 UI verification; no frontend code changed in this
database extension, so those expensive checks were not repeated.

Local pre-V4 backup is ignored under local-data/backups/cp07-before-v4-20261114-150906.dump.
Standard backend restart applied V4 successfully (PID11320, port8081); log
.cache/cp07-channels-local-backend.log. Verified Flyway4, identity5/public39 tables,
channels0, Java/proxy health UP and frontend login200. Existing local data retained.
No manual pgAdmin SQL required. Frontend still runs on3001.

Meta connection endpoints, credential encryption adapter, Settings/Workspace/Channels
screen and signed webhook/send/receive remain pending; do not claim them implemented.
No real Meta calls or secrets added. No commit, push, merge or branch change.
Stop for review before the next implementation module.

## Manual WhatsApp Channels UI/API - current implementation

User authorized proceeding after the schema extension. Same existing feature branch;
no commit/push/merge. Previous notes saying all Meta APIs/UI are pending are now
superseded for manual connection management only. See docs/checkpoints/CP07_META_CHANNELS.md
and docs/MANUAL_WHATSAPP_CHANNEL_SETUP.md.

Implemented: Workspace/Channels React screen; many WhatsApp numbers; Java session
list/create/test/rename/token replacement/disconnect/reconnect/subscribe/register;
app and number/WABA validation; server-side account/channel-bound GCM encryption;
CSRF/origin/roles, sanitized errors and optimistic revisions. V5 adds health/app
binding/revision metadata; master synchronized; V1-V4 unchanged. Embedded Signup
disabled; incoming webhook and Inbox send/reply still not implemented.

Full scripts/maven.ps1 verify: BUILD SUCCESS, 8unit +63integration =71 tests,
zero failures/errors/skips (.cache/channels-full-java.log). Frontend16 unit tests,
typecheck, production build and six transport Chrome cases pass; lint61 inherited
warnings/0errors (.cache/channels-full-frontend.log). Real browser channel flow
passed after correcting the harness signup selector; retained DashboardBrowserCheck
and RecoveryBrowserCheck also passed (.cache/channels-browser-verify.log contains
the historical channel harness failure alongside those two successes; final channel
rerun is .cache/channels-browser-final.log). No real Meta calls were made.

Final visual/mobile and local V5 application evidence is appended after verification.
Meta credentials must be entered privately by the operator before live testing.

## Final manual-channel verification - 14 November 2026

Final ChannelsBrowserCheck BUILD SUCCESS after spacing/overflow review, with a real
Chrome signup/login and Java/PostgreSQL multi-number CRUD lifecycle (fake Meta).
Desktop/mobile screenshots inspected: .cache/channels-desktop.png and mobile.png.
Dashboard and Recovery browser regressions passed independently in the combined
browser run. No unreported remaining test failures; the earlier harness failure is
historical and corrected. OpenAPI JSON has21 paths/8 channel paths and66 resolved
local references. Main SQL -Check and normal git diff --check pass.

Local backup before V5: ignored local-data/backups/channels-before-v5-20261114-155617.dump.
Java startup applied V5 successfully; logs .cache/channels-local-backend.log.
Verified Flyway5, identity5/public39 tables, channels0, backend/proxy health UP and
login200. Backend8081/frontend3001 running. Private meta.json is generated/ignored;
App ID/Secret remain blank and must be supplied privately by the operator. No real
Meta app/number was connected by the agent. Original project/database untouched.

Review: http://127.0.0.1:3001/settings?tab=channels after login. Follow
docs/MANUAL_WHATSAPP_CHANNEL_SETUP.md. No commits, push, merge or branch changes.
Stop here for review; webhook intake and Inbox send/reply are the next checkpoint.

## Current: reference-based Channels and workspace Meta app configuration

User approved using three example screens under D:/whatchimp-example-screens.
Current branch is still feature/cp07-dashboard-foundation; CP07/V4/V5/V6 and UI/API
changes remain local/uncommitted. No commit/push/merge authorized. Original project
and omni_connect are unchanged.

Implemented compact cards + Add Channel picker + Manage (chat link, distinct IDs,
Meta display name, registration/subscription and non-destructive disconnect).
Owners/admins configure App ID/App Secret and public HTTPS base on screen; GCM
workspace/purpose encryption, revision checks and app-specific provider factory.
Global app settings retained only as legacy fallback. See docs/META_TEST_NUMBER_SETUP.md.

V6 adds app configs, safe metadata view, display-name metadata and raw signed receipt
inbox. Master regenerated; V1-V5 immutable. Public GET challenge/POST signature
endpoint durably stores matching events, deduplicates exact bodies and handles
concurrent receipts. Inbox processing/replies and Embedded Signup are NOT implemented.

Full Java verify passed9unit +66integration =75 tests, no failures/errors/skips
(.cache/channel-v2-full-java.log). Frontend16 tests, typecheck, production build,
lint61 inherited warnings/0errors and six transport cases passed
(.cache/channel-v2-full-frontend.log). Three real Chrome gates (new channels with
saved app and signed receipt, dashboard, recovery) passed
(.cache/channel-v2-browser-verify.log). Visual inspection found mobile title wrapping;
fixed with explicit responsive header and readability assertion. Final focused
API/browser and local V6 application evidence will be appended after verification.

App secrets/real credentials were never copied from the old project. Live Meta
app verification remains operator-dependent; fake Meta/synthetic signed callbacks
are used only in disposable test databases. Read checkpoint/plan for resume details.

## Final verification — 23 November 2026

Implemented locally on feature/cp07-dashboard-foundation. No commit, push or merge performed.
- Full Java verification: 75 tests passed; final focused rerun: 9 unit tests plus 4 integration/browser checks passed.
- Frontend: 16 unit tests, type checking, production build and lint passed (61 inherited warnings, zero errors). Transport browser checks and three Java-backed browser journeys passed.
- Desktop and mobile screenshots inspected; narrow mobile Manage heading corrected and covered by a readability check.
- Local backup: local-data/backups/channels-before-v6-20261123-095342.dump. Java startup applied V6 successfully. Database whatsapp_connect_ai: identity 5 tables, public 41 including Flyway; zero configured channels.
- Java health and frontend proxy health UP; frontend login HTTP 200. App available at http://localhost:3001. Master SQL synchronization and git diff --check passed.
- Live Meta verification remains pending: enter your app credentials, test-number identifiers/token and public HTTPS URL, then configure and verify the generated callback in Meta. Signed receipts are stored; Inbox processing and replies are the next checkpoint.

Resume from docs/META_TEST_NUMBER_SETUP.md and this checkpoint. Keep the private encryption key unchanged.

## Send HTTP request - completed locally, 7 December 2026
Reference-style HTTP canvas step completed: method/address insertion, headers, contact/custom JSON, reply mappings, signing/rotation, subscriber testing, recent calls and Success/Failure branches. Core Java43 unit +113 integration, frontend20 unit and all6 browser journeys passed; production build/TypeScript passed, lint0 errors/60 inherited warnings. V13 applied after verified backup; Flyway13, identity5/public49, channel1 preserved. Local frontend3001/Java8081 and public ngrok health UP. Next V14; V1-V13 immutable. No commit/push/merge or original project/database changes. Full evidence and review instructions: docs/checkpoints/SEND_HTTP_REQUEST.md.


## LinkGrizz auth UI - 21 December 2026
Local login/signup refresh with the supplied LinkGrizz logo, navy/orange responsive layout, accessible form errors/headings, and updated workspace logo/title. Removed the checkpoint notice and connection-test control. Build/TypeScript, targeted lint, 20 unit tests, 6 transport browser tests and desktop/mobile mocked-form QA passed. Local preview: http://localhost:3001/login. No database/Java changes or deployment. See docs/checkpoints/LINKGRIZZ_AUTH_UI.md.

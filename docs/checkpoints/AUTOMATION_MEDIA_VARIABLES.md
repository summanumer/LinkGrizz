# Automation media, contact fields and variables

29 November 2026 — local feature branch, no commit or push.

## What is implemented

See [the maintained functionality/specification](../AUTOMATION_FUNCTIONALITY.md) for the complete automation feature inventory and behavior. This checkpoint adds Send media (Image, Video, Audio, Document), public HTTPS URLs, account-private Upload/Gallery with cursor pagination, optional supported captions and document filenames. The searchable Insert a value control works in text, file URL and caption editors.

Settings → Inbox → Contact fields lists locked built-ins and creates Text, Number, Date and Dropdown custom definitions with an immutable Field ID/type. A basic Subscribers screen lets agents enter per-contact attributes and typed custom values. Incoming WhatsApp messages create/find contacts by workspace/phone and seed names from the provider profile when available. Unknown email/country remain blank.

Java resolves variables once while queuing the reply. Missing text values become empty; missing/invalid media URLs fail the delivery safely. Queued replies retain their captured values. Uploads are stored privately and uploaded to the destination Meta number at send time. Failed uploads do not send a message. Ambiguous message sends keep the existing uncertain/no-auto-retry behavior.

## SQL and local upgrade

V9__automation_media_and_contact_fields.sql is incremental. database/schema.sql contains V1–V9 and passes synchronization checks. V1–V8 were not changed. Existing contact tables are extended; new automation_media metadata has RLS. Composite foreign keys enforce contact/field account ownership. Public tables:45 including Flyway; identity:5. Do not run the master schema manually.

Backup before local upgrade: local-data/backups/before-v9-20261129-144950.dump (ignored/private). Java startup applies V9. Final startup and smoke-check evidence is appended below.

## APIs

- GET/POST /api/workspace/contact-fields (definitions require owner/admin to create).
- GET /api/workspace/variables (built-in and workspace custom catalog).
- GET/POST /api/workspace/contacts; GET/PUT /api/workspace/contacts/{id}. PUT replaces the submitted contact values atomically; omitted custom values are cleared.
- GET /api/workspace/media?type=image&cursor=... returns assets/nextCursor; POST multipart (type query parameter and file part).
- GET /api/workspace/media/{id}/content returns an authorized no-store attachment.
- Existing flow APIs accept send_media nodes with media:{type,url,assetId,caption,filename}. Select assetId or url, never both.

Browser writes require the Java session, CSRF and allowed Origin. Media upload/contact values require agent; viewer reads only. The OpenAPI contract contains 34 paths with resolved references. No new public-key API is enabled.

## Verification

Full Java verify: 14 unit +80 PostgreSQL integration =94 tests, zero failures/errors/skips. Includes MIME/size/private download tests, typed fields, literal/non-recursive variables, all four Meta media JSON payloads, multipart upload, uploaded-asset worker execution, missing media URL failures, tenant boundaries and existing text/pause/dedup/uncertainty regressions. Gallery pagination test reads101 assets across three pages.

Frontend unit tests:16 passed. TypeScript/lint/build pass (60 inherited lint warnings,0 errors). Browser checks cover all field types, contact values, media type choices, Upload/Gallery, variable search/insertion, graph persistence/activation and the earlier bot editing workflow. Final browser evidence is appended after the last pagination/visual pass.

Review: a read-only code review identified the earlier100-file gallery cap; it was fixed with cursor pagination and regression coverage. No other actionable issue was reported. Desktop contact-fields/media screenshots were inspected.

## Try it

1. Open Settings → Inbox → Contact fields → Add custom field. For a per-customer file, make a Text field such as receipt_url.
2. In Subscribers, create/edit a contact using the same country-code phone number that messages the bot. Set the URL/custom values there.
3. In Automation, pause an existing bot or create a new one for your connected number. Add Send media and choose a type. Upload a file, choose Gallery, or insert the custom URL variable. Captions can include a contact name.
4. Connect Start → reply steps → End; set the trigger, save and activate.
5. Send the trigger from the allowed Meta test recipient. For hosted URLs, Meta must be able to fetch the file. For uploads, no public file URL is required.

No real customer media was sent by automated tests. Real Meta codec/recipient/token behavior still needs the operator's live smoke test.

## Deployment TODO / scope limits

Persist and back up both PostgreSQL and local-data/media. Set WC_MEDIA_DIRECTORY to a durable private path, retain the same shared path across workers, and configure the reverse proxy for at least102MB multipart bodies. Next transport limit is102MB; Java checks100MB max and lower per-type limits. Protect filesystem permissions; no public gallery directory. Add retention/quota/cleanup and object storage only in a later deployment checkpoint if needed. Provider IDs are not cached; local assets re-upload per send to avoid expiry and cross-number binding.

No transcoding/codec repair, typing delay, full Inbox/imports, field deletion/type editing, branching, answer collection, variable-setting nodes, HTTP nodes or public API keys in this checkpoint. Subscribers is a basic recent-contact editor, not full contact management parity.

## Final evidence and resume

- Full backend: .cache/automation-media-full-java.log —14 unit +80 integration tests passed.
- Final media/contact journey and recovery: .cache/automation-media-browser-final-fixed.log —BUILD SUCCESS. Both bot browser cases pass; password reset/verification/change/session revocation passes. DashboardBrowserCheck passed in .cache/automation-media-final-browser.log; that earlier combined log also preserves the subsequently corrected popup/recovery-selector failures.
- Corrected variable popup accessibility: closing popovers are explicitly aria-hidden, preventing stale accessible controls during exit animation. Recovery test now checks the Home greeting after the earlier header redesign. No outstanding failed check.
- Frontend typecheck,16 unit tests and final production build pass; lint0 errors/60 inherited warnings. Final artifacts: .cache/automation-media-{typecheck,unit,build,lint}.log.
- OpenAPI:34 paths,91 resolved references; SQL master synchronization and whitespace checks pass. Screenshots: contact-fields-desktop.png, send-media-desktop.png and send-message-settings.png under ignored .cache.
- Local V9 applied successfully, retaining existing data/configuration. The old Java process initially retained port8081; it was identified and replaced. Final log .cache/automation-media-local-backend-final.log; Java PID9068 at8081. Frontend running3001, .cache/automation-media-local-frontend.log. Backend/proxy health UP; /login200.
- Verified Flyway9; identity5/public45 tables including Flyway history. Backup path above is available before upgrade.

Work is ready for user review. No commit, push, merge or branch switch. Do not execute another checkpoint automatically. For a later session, read this file, AUTOMATION_FUNCTIONALITY.md, STATUS.md and the completed implementation plan; keep V9 immutable once applied. Next SQL version V10.

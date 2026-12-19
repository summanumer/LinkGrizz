# Manual WhatsApp channels implementation plan

User approved the Meta foundation design and requested UI/Meta APIs. Execute inline
in the existing checkout; no commit, push, branch switch or delegation.

## Scope and architecture
Settings -> Workspace -> Channels: add multiple WhatsApp channels, list, rename,
replace token, inspect credentials, register with PIN when needed, subscribe app,
locally disable/re-enable through explicit verified connection. Embedded Signup is
disabled. Signed webhook ingestion and Inbox send/reply remain the next checkpoint.
No endpoint claims inbound readiness. Public API keys remain a separate future gate.

Use Java feature packages channels/ and integrations/meta/. AccountTransactions
authorize admin/owner mutations and resolve current workspace. Network I/O occurs
outside database transactions. Token encryption is AES-256-GCM with account/channel
AAD. Meta HTTP host is fixed, version configurable (v27.0 currently advertised by
official Graph docs), redirects disabled, responses/timeouts bounded and errors
sanitized. Verify token app ID/validity, number/WABA pairing, paginated subscription
state. No generic Graph proxy or bearer credential exposure to browser responses.

V5 adds channel display/credential health, optimistic revision and Meta app binding
to retained WhatsApp config. Preserve V1-V4 and regenerate database/schema.sql.
Member channel lists read metadata without credential-table privileges. Updates
require expectedRevision to avoid overwriting a newer credential/state after slow
network calls. Disconnect disables locally; no destructive provider unsubscribe.

## Tasks
- [x] Tests first: cipher roundtrip/binding/tamper and fake HTTP Meta validation,
  pagination, app mismatch, safe upstream error, subscription and registration.
- [x] Java Meta adapter/config/encryption; local private meta.json setup/helper.
- [x] V5, repository/service/controller, strict security matchers/CSRF+origin,
  safe errors, real PostgreSQL/HTTP tests for roles/isolation/concurrency/no leaks.
- [x] React Channels screen and clear Settings navigation; reuse auth/session and
  client transport, loading/error/empty/read-only/pending states and forms.
- [x] OpenAPI contracts, unit/Java/build/type/lint and affected Chrome checks.
- [x] Update checkpoint/resume/manual setup docs, apply V5 via normal startup,
  verify local app. Record live Meta test as pending until operator credentials exist.

## Review focus
Missing local provider config, incorrect token app, foreign channel UUID, stale
concurrent updates, partial provider side effects, and raw token/PIN in errors/logs.
App secret, token, encryption key and PIN must never be logged or in public DTOs.
Operator Meta setup is not a successful live connection test.

## Execution ledger

Implemented inline; no delegation/commit/push. Tests initially failed for absent
classes; malformed provider IDs exposed a 502-versus-400 adapter issue and now fail
before request construction. ChannelApiIT proves workspace/role/CSRF/concurrency
contracts with fake Meta. Browser harness initially used an incorrect signup selector;
fixed to the actual Full name field and existing explicit login flow. Visual review
added Settings padding and an inner-scroll-container overflow check.
Full Java71 and frontend16/build/type/lint/transport checks passed; browser/local
application evidence is recorded in STATUS.md. Real Meta token testing is pending
operator configuration, not claimed complete.

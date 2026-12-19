# Channel bots, canvas and real replies

Implement inline on current branch per user; no commit/push or subagents. Reference
all seven PNGs in D:/whatchimp-migration-screenshoots/automations. Preserve existing
channel credentials and unapplied/user edits. Do not change platform Meta ownership.

## Design
New bot wizard: WhatsApp provider -> select one or more configured WhatsApp numbers
and a name -> create draft. One configured channel is one number in current schema.
Use tenant-checked M:N flow_channels so a bot can run on several numbers; all new
bots require a channel. Existing drafts remain unassigned/inactive for manual choice.
Canvas uses installed React Flow, draggable nodes, handles and side inspector;
Start, Send Message, End only. Connection order drives execution, not array order.
Save draft graph/positions/trigger keywords/match mode/channel IDs with revision.
Activation validates connected acyclic Start->messages->End, nonempty messages,
enabled valid channel credentials and keyword/first-message trigger. Pause to edit.
Keyword match has_word (Unicode boundary), exact or contains, case-insensitive.
Multiple bots may exist per number: choose first matching keyword bot by created
time then UUID, then first-message bot if no keyword match. Explain this in guide.

V8: flow_channels composite workspace FKs, unique(account,id) on flows; semantic
inbound dedup channel+provider message ID; durable delivery snapshot per inbound,
message cursor, claim state, provider IDs/error. RLS members read delivery status;
only worker writes intake/delivery. No automatic assignment of old drafts.
Signed raw webhook ACK remains fast/durable. Scheduled worker processes only new
receipts after deployment; mark historical pending events processed during upgrade
to avoid replying to historical chats. Parse only customer text messages, ignore
statuses/nontext, validate sender/timestamp, dedup and route enabled matching number.
Snapshot selected graph in outbox transaction; network outside transactions.
Before each send check active bot/revision and channel enabled; honor pause before
future sends. Already-in-flight call may finish. Meta POST /{phone-id}/messages.
Never retry a send automatically: timeout/crash can mean Meta accepted it. Track
uncertain; expire stale sending claims to uncertain after two minutes. Text replies
must remain within24h of inbound. No broadcast, templates, Inbox UI or human handoff.

## Steps
- [x] Test channel-required creation/tenant isolation/activation/graph persistence
  first; observe failures. Add fake-Meta signed-event runtime tests for dedup,
  status events, channel isolation, disabled/paused bots, matching and send failures.
- [x] Implement V8, Java graph API + activation, safe Meta send adapter and durable
  worker. Update schema master; V1-V7 immutable. Provide runnable SQL file.
- [x] Wizard/list/canvas/inspector/activation and safe delivery feedback; real
  browser drag/connect/save/activate/pause test plus desktop/mobile screenshots.
- [x] API/schema/runtime tests, frontend type/lint/build and channel regressions.
- [x] Docs/OpenAPI/setup/resume + local backup/V8/start/health. No live customer
  messages during automated verification; operator tests real Meta after setup.

Completed inline. Review/resume from docs/checkpoints/CHANNEL_BOTS_CANVAS.md. Final evidence in docs/STATUS.md. No Git integration.

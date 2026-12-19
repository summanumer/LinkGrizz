# Channel bots, canvas and auto replies

Date: 29 November 2026. Reference: all seven screenshots in
D:/whatchimp-migration-screenshoots/automations. Implementation belongs to
D:/whatsapp-connect-ai; original project remains a reference.

## User flow

1. Open Automation -> New bot -> WhatsApp.
2. Name the bot and explicitly select its connected WhatsApp number(s). One
   configured channel is one number in this application. The provider choice and
   number choice are separate screens, not separate credential objects.
3. The canvas starts with Start -> Send Message -> End. Drag nodes to arrange them.
   Drag Send message from the toolbar to add a step, or click the button. Drag from
   an outgoing dot to another node's incoming dot to connect them. Click a node to
   edit it in the inspector. The inspector's First step / Then selectors provide
   an accessible alternative to dragging, including on mobile.
4. Select Start and enter keywords, case-insensitive match mode (word/phrase,
   exact, contains), or choose their first message. Configure message text and
   connect every step to End. Only plain-text Send Message is supported now.
5. Save draft. Activate bot. Activation rejects missing numbers, disconnected or
   invalid channel connections, blank messages, missing keywords, loops, orphan
   nodes, and manual triggers. An active bot must be paused before editing.
6. The list shows Runs on, Active/Inactive, number of message steps and last reply
   processing outcome. Search filters names. Return/refresh to update outcomes.

Old unassigned drafts remain inactive; choose their numbers in Bot settings before
saving/activating. No number or credential is inferred automatically.

## Test a real Meta test number

Before testing, follow META_TEST_NUMBER_SETUP.md: current access token, matching
App ID/secret, valid number connection, live HTTPS tunnel, generated callback
verified in Meta, messages field subscribed and app subscribed to the WABA.
With frontend on3001 use `npx ngrok http 3001`. Updating app settings invalidates
channel health: run Test connection again before activating the bot.

Use a verified/allowed test recipient phone. Send the bot's keyword from that
phone to the Meta test number. Keep backend, frontend and tunnel running. The
worker should reply from the same receiving business number. A token generated
days ago may need replacement. Do not paste tokens/secrets into issues or docs.

The worker uses Meta POST /{Phone-Number-ID}/messages with messaging_product=whatsapp,
recipient_type=individual, type=text, text.body and preview_url=false, authorized
by that channel's decrypted access token. Replies are limited to24h from the
incoming message. Sent/Meta accepted is not proof of delivery/read; delivery
status webhooks are not yet reflected in the bot outcome or an Inbox UI.

## Behavior and reliability

- Only inbound customer text starts a bot. Delivery/read statuses never trigger
  replies. Non-text incoming messages are recorded for dedup/first-message history
  but do not execute text bots. First-message history starts when this worker is
  introduced; it is not a complete import of old WhatsApp history.
- Routing is explicit workspace + WABA + phone ID -> enabled channel -> selected
  active bot. Keyword bots are tested first, then first-message bots. If multiple
  match, the oldest created bot wins, UUID as tie-breaker. One bot per inbound
  message; narrow keywords or pause overlaps. No fallback/every-message bot yet.
- Drafts may have incomplete connections. Active graphs must be one acyclic path;
  branching, questions, media, delays, sequences and HTTP steps are not enabled.
- Signature-verified raw event is committed before webhook ACK. Worker polls each
  second, consumes pending receipts, deduplicates message ID per channel, snapshots
  ordered message texts and queues a delivery in the same transaction. Meta calls
  occur outside transactions. Same recipient sends preserve queued order.
- An outgoing step is claimed as sending before contacting Meta. Confirmed sends
  advance its cursor. No send is automatically retried. A timeout, malformed
  acceptance response or interrupted process may mean Meta accepted it; status is
  uncertain and requires operator investigation. A stale sending claim becomes
  uncertain after two minutes. This avoids claiming impossible exactly-once remote
  delivery. Do not manually resend without checking the customer's WhatsApp.
- Pause/disconnect skips queued future steps; a request already in flight may
  complete. Reactivation changes revision, so older queued work is not resumed.
- Scheduled polling runs in database profile outside test profile; tests drive the
  same worker manually. Set wc.automation.enabled=false to disable scheduling.

## Database / SQL

SQL: backend/src/main/resources/db/migration/V8__channel_bots_and_delivery_queue.sql.
Master: database/schema.sql (generated V1-V8). Do not replay the master on an
existing database. Java/Flyway applies V8 once on startup; no manual SQL is needed
when using the normal startup scripts. If manually applying a versioned migration,
coordinate Flyway history first; otherwise normal startup will try to apply it again.

- flows: composite workspace/id uniqueness and activated_at. Existing revision
  from V7 covers graph, assignments and status changes.
- flow_channels: many-to-many mapping, with composite foreign keys preventing
  cross-workspace flow/channel assignments. Future rule automation modules must
  use the same explicit channel assignment pattern; old rule API remains blocked.
- bot_channel_targets: membership-filtered safe projection of number identifiers;
  agents can author bots without reading encrypted provider tokens or app secrets.
- bot_inbound_messages: channel/provider-ID dedup, sender, inbound timestamp.
- bot_deliveries: selected bot/revision, linked inbound/channel, recipient, ordered
  text snapshot, cursor, pending/sending/sent/failed/uncertain/skipped, Meta IDs and
  deliberately authored safe error. Only worker writes; members may read own status.
- V8 marks the pre-existing pending raw-event backlog processed to avoid sending
  replies to historical messages. Payloads are preserved. Existing drafts, channels
  and credentials are preserved. No automatic old-draft channel assignment.
- Counts after V8: identity5, public44 including Flyway. Next migration V9.

## Code and API

Java flows feature: graph validation/controller/service/repository; runtime/BotWorker
and BotScheduler; MetaGraphClient.sendText. React: NewBotDialog, FlowList, FlowEditor,
BotCanvas using installed @xyflow/react. No new frontend package dependency.

GET/POST /api/workspace/flows, GET/PUT /{id}, POST /{id}/activate and /{id}/pause.
Create requires channelIds; graph save accepts nodes, channelIds, matchMode and
expectedRevision. Legacy messages-list save is retained for existing clients but
cannot be sent alongside nodes. All responses no-store; session + account RLS;
agent/admin/owner writes require CSRF + allowed Origin and current revision.

## Resume / scope

Remain on feature/cp07-dashboard-foundation; no commit, push, merge or branch change
without approval. Shared platform-owned Meta application onboarding is still a
separate pending change; this extends the working manual workspace integration.
No actual customer messages sent by automated tests. Real Meta reply verification
requires operator's recipient/tunnel/token. Final checks and local migration proof
are appended in docs/STATUS.md and this document when complete.

## Final verification — 29 November 2026

- Full Java verify passed:12 unit +75 integration =87 tests, zero failures/errors/skips (.cache/channel-bots-full-java.log). Includes graph validation/matching, Meta send payload, channel permissions, signed incoming routing, semantic duplicate suppression, first-message handling, pause/disconnect and interrupted/uncertain send recovery.
- Final real Chrome test passed against disposable Java/PostgreSQL: provider/number wizard, drag-to-connect, actual node movement, save/reload, activate/pause, list assignments/status and mobile overflow (.cache/channel-bots-browser-final.log, .cache/flows-browser.log). React Flow measurement warning found in review was corrected and regression-checked. Added Fit view for small screens. Desktop/mobile screenshots inspected.
- Frontend16 unit tests, TypeScript and production build passed. Lint0errors/60 inherited warnings (.cache/channel-bots-unit.log, channel-bots-typecheck.log, channel-bots-build.log, channel-bots-lint.log).
- OpenAPI28paths/78 resolved local references. Master SQL synchronization and git diff --check pass. Versioned SQL is backend/src/main/resources/db/migration/V8__channel_bots_and_delivery_queue.sql; master database/schema.sql includes V8.
- Backup created: local-data/backups/bots-before-v8-20261129-082945.dump. Normal Java startup applied V8. Local database counts identity5/public44 including Flyway;1 configured channel preserved.
- Java health UP, frontend Java proxy UP, login HTTP200. Backend8081/frontend3001 running. Existing definitions require explicit number assignment and activation; historical pending raw events were preserved and marked processed to prevent old replies.
- No live customer messages sent in verification. Operator must verify current Meta token/recipient, HTTPS callback and messages/WABA subscriptions, activate a bot, then send its keyword from the test recipient to verify real delivery. Meta accepted status is not a delivery/read confirmation.
- No commit/push/merge or branch switch. Current branch feature/cp07-dashboard-foundation; no subagents used. Original project tracked files and database remain unchanged. Shared platform-owned Meta app onboarding remains separate pending work.

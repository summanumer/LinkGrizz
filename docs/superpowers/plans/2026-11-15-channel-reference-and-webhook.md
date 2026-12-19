# Reference-based channel settings and manual webhook plan

User supplied D:/whatchimp-example-screens: setting-screen.png, add-a-channel.png,
configuration-screen.png. All three inspected. Work inline in current feature
branch; no commit, push, worktree switch or subagent delegation.

## Approved scope / architecture
- Compact Settings Channels overview, Add Channel picker (WhatsApp only), basic
  manual credentials form and dedicated Manage view inspired by the references.
- Workspace-owned Meta app settings in PostgreSQL: App ID, encrypted App Secret,
  public HTTPS callback base URL, generated encrypted verify token, opaque callback
  ID and revision. One manually configured app per workspace, unique app identity
  across workspaces so an app's single callback is unambiguous. Future shared
  platform-app onboarding is a separate integration model, not duplicated secrets.
- Keep encryption key server-only. App secrets never returned; admin verify token
  is intentionally available for configuring Meta's challenge. Member overview
  remains metadata only. App credentials apply to all WhatsApp channels in workspace.
- V6 adds app configuration and durable raw webhook receipt inbox. V1-V5 immutable;
  regenerate master SQL and migration-count/manual-baseline tests.
- GET webhook challenge + POST exact-raw-byte HMAC, 256KiB body bound, expected
  WhatsApp object and workspace number routing, durable insertion before ACK and
  identical-body replay deduplication. Unknown/mismatched channel events must never
  be attached to another tenant. Show receipt timestamps; Inbox processing pending.
- Preserve old server app settings as a documented transitional fallback for existing
  direct setups/tests, but workspace saved config takes precedence. New UI stores
  app credentials in database and does not require secret file edits.
- Disconnect disables locally; no history deletion. No catalogue, QR generation,
  Embedded Signup or fake migration banners. Existing auth/Security remains intact.

## Steps and verification
- [x] Write tests first for workspace settings isolation/secrets/revisions and
  webhook challenge, signature, payload bound, durable/replay and number isolation.
- [x] Implement Meta workspace config, scoped client factory, V6 and signed webhook
  controller/repository; keep network outside account transactions.
- [x] Refactor channel service to choose workspace credentials and reject stale app
  revisions. No arbitrary Graph URLs or app-secret leak through errors/DTOs/logs.
- [x] Implement reference-inspired overview/picker/Manage and app/webhook forms;
  retain simple manual channel fields and explicit registration/subscription.
- [x] Real PostgreSQL/HTTP, fake Meta client, Java regressions; frontend type/lint/
  build and Chrome app-config + multi-number + webhook-display journeys; inspect
  desktop/mobile screenshots. Review retry/conflict/disabled states.
- [x] Update OpenAPI/setup/resume docs, back up new local DB, apply V6 through Java
  startup and verify local health. Live Meta challenge requires operator-entered
  app credentials and public HTTPS tunnel; never claim it completed without proof.

## Review focus
Cross-workspace app IDs/channel IDs, swapped ciphertext, credential changes during
slow checks, callback spoofing/replay, malformed/oversized bodies and accidental
disconnect history loss. Verified receipt is not proof of Inbox ingestion/replies.

Completed inline; verification and remaining live Meta setup are recorded in docs/STATUS.md. No subagents or Git integration used.

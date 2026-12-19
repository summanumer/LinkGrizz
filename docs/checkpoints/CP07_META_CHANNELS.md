# CP07 manual WhatsApp Channels UI and Java API

User authorized this implementation after the multi-channel schema extension.
Branch remains `feature/cp07-dashboard-foundation`, local/uncommitted. No branch,
commit, merge or push was authorized. Original TypeScript project/database untouched.

## Implemented behavior

Settings has Workspace -> Channels and Account -> Login & security. Channels can
be listed by members and managed by admins/owners. Add WhatsApp opens manual API
setup; Embedded Signup is disabled. Multiple distinct numbers per workspace work.
Cards distinguish local enablement, credential validity, app subscription and the
registration confirmed by our own explicit action. A valid credential is never
presented as proof of a working webhook.

Admin controls: create, inspect, rename, replace token (blank keeps existing),
disconnect locally, reconnect after inspection, explicitly subscribe app and
register with a six-digit PIN when needed. A test does not auto-enable or mutate
Meta. No registration PIN is required to save a developer test number.

## Java ownership

- `channels/ChannelController`: validated session HTTP contract and redacted input
  records. `ChannelErrors`: authored safe errors, no SQL/provider body leakage.
- `ChannelService`: role/membership checks, provider orchestration, reauthorization
  on save and optimistic revision checks. Network calls are outside DB transactions.
- `ChannelRepository`: current-account predicates and existing RLS; safe member
  metadata reads do not require access to the credential table.
- `integrations/meta/MetaClient`: port for channel inspection and explicit actions.
- `MetaGraphClient`: fixed production Graph host, configurable pinned version,
  token app/validity check, number/WABA pairing, cursor-based pagination without
  following remote URLs, safe errors and no automatic mutation retry.
- `CredentialCipher`: AES-256-GCM, fresh nonce, account/channel authenticated data.
  Tokens are recoverable only server-side; neither token nor PIN appears in an
  output DTO or input record's toString. No legacy import is silently assumed.
- `MetaConfiguration`: explicit app/encryption readiness. Incomplete operator
  configuration disables connection actions while auth/Home remain usable.

Meta HTTP operations used: GET `debug_token`, GET phone details, GET WABA
`phone_numbers`, GET/POST `subscribed_apps`, POST number `register`.
Graph v27.0 is advertised by the official Graph overview/reference; the earlier
version-table discrepancy is retained in the research guide. Live compatibility
must still be checked using the user's configured app/assets.

## API contract

`docs/api/auth.openapi.json` remains the single implemented API contract, expanded
from 13 to 21 paths. It documents session auth, CSRF/origin, secret write-only fields
and revision conflicts. No public API keys or Graph passthrough were added.

```text
GET   /api/workspace/channels
POST  /api/workspace/channels/whatsapp/manual
PATCH /api/workspace/channels/{id}
POST  /api/workspace/channels/{id}/test
POST  /api/workspace/channels/{id}/subscribe
POST  /api/workspace/channels/{id}/register
POST  /api/workspace/channels/{id}/disconnect
POST  /api/workspace/channels/{id}/reconnect
```

Mutations require admin/owner session, exact browser Origin and masked CSRF header.
Existing-channel mutations require `expectedRevision`. Replacing credentials keeps
the number fixed so history cannot be reassigned to another sender accidentally.
Only one operator-configured Meta app is supported in this milestone; future
multi-app/customer-owned app integration needs explicit per-app configuration.

## SQL and local setup

V5 adds safe display/credential-health metadata and optimistic revision to channels,
plus verified Meta app binding to WhatsApp configuration. V1-V4 remain unchanged.
Master schema regenerated. Fresh manual-install baseline is now5; normal setup is
Flyway. Table count remains identity5/public39 (including Flyway).

`configure-local-meta.ps1` creates ignored private `local-data/config/meta.json`
with a random encryption key and blank App ID/Secret. It refuses to overwrite an
existing file. `start-backend.ps1` loads its values without printing them. A user
must supply App ID/Secret, restart Java and enter channel-specific token/IDs in the
UI before a real connection can be tested.

Follow [the tiny-step setup guide](../MANUAL_WHATSAPP_CHANNEL_SETUP.md).

## Verification and limitations

Full Java verify passed: 8 unit +63 integration =71 tests, zero failures/errors/
skips, including real PostgreSQL/HTTP channel flows. Frontend16 unit tests, typecheck,
lint61 inherited warnings/0errors, production build and six Chrome transport tests
passed. Real-browser channel and retained dashboard/recovery results, snapshot,
local application and final inspection are recorded in STATUS.md.

Tests use fake Meta and disposable PostgreSQL, not customer credentials/data.
The channel HTTP tests prove tenant isolation, role revalidation, encrypted storage,
CSRF and Origin protection, transient PIN handling, safe failed token replacement,
and that a slow inspection cannot overwrite a concurrent disconnect.

Provider actions cannot be atomically rolled back with PostgreSQL. An action can
succeed at Meta before a timeout/local conflict; inspect and reconcile before any
explicit retry. No worker queue or automatic mutation retry is introduced here.

The Channels UI is initially English, matching existing auth server errors; the
existing navigation language preference still works. Translation of this new
module's copy is pending. No incomplete legacy settings panels mount in the new
Settings view. Profile, templates and other settings remain unmigrated.

## Next checkpoint

Signed HTTPS webhook challenge/intake, durable event deduplication and channel
routing, followed by minimal send/reply and delivery statuses. Public API keys,
Embedded Signup, templates/media, contact provider-identity mapping and automation
routing stay separately reviewable. Do not claim receive/reply is complete here.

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

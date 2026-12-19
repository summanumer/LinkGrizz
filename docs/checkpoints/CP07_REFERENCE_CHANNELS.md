# CP07 extension: reference-based Channels and workspace Meta apps

Date:15November2026. User supplied three reference PNGs in
`D:/whatchimp-example-screens`. Original project/database are read-only. Work stays
on feature/cp07-dashboard-foundation, local/uncommitted, no Git publishing authorized.

## Implemented

- Compact Settings -> Workspace -> Channels, Add Channel WhatsApp picker, card
  per configured number and a deep-linkable Manage screen. Only Channels and the
  existing account Security section are enabled. No reference migration banners,
  plan limits, catalogue or Embedded Signup behaviors are invented.
- Basic manual channel fields stay name, Phone Number ID, WABA ID and access token.
  The workspace supports many distinct numbers; future provider types remain
  possible through the generic channel schema and provider adapter boundary.
- Workspace Meta app editor: App ID, write-only App Secret, public HTTPS origin,
  optimistic revision. A saved workspace config takes precedence over legacy
  server-wide settings. Only the encryption key remains server-owned.
- App secrets and generated verify tokens use GCM with purpose/workspace AAD,
  distinct from existing account/channel access-token AAD. Blank replacement App
  Secret preserves ciphertext. API responses never return the App Secret.
- Admins can copy generated callback/verify token. This setup token is intentionally
  admin-readable, unlike the App Secret or Graph access token. Members can view
  safe channel metadata without secret-table read privileges.
- Manage shows chat link, our channel UUID, separate Meta Phone Number ID/WABA,
  actual reported display name, registration/subscription, webhook verification and
  last signed workspace receipt. Disconnect preserves history and Meta state.
- App changes invalidate stale channel health/revisions. App identity cannot be
  changed under existing bound channels; a manually configured app cannot be copied
  to another workspace with a conflicting default callback. Shared platform-app
  Embedded Signup remains a separately designed future integration model.

## Webhook boundary

GET/POST `/api/integrations/meta/webhook/{integrationId}` are public provider routes,
separate from session endpoints. GET checks mode and generated token, returns the
literal challenge as text/plain, then records verification. POST reads at most
256KiB before parsing, checks HMAC-SHA256 on exact raw bytes, and verifies the WABA
and number belong to the stored integration/workspace. No posted tenant ID is trusted.

Worker access is explicitly scoped by integration/account, and app credential rows
are locked for the short durable receipt transaction. No external HTTP is performed
inside that transaction. The pending inbox row is committed before a200 ACK; exact
raw-body retries deduplicate. Malformed/unmapped/spoofed/oversized deliveries fail.
Concurrent new receipts are tested to avoid lock-upgrade deadlocks.

**Receipt intake is implemented; Inbox/conversation processing and replies are not.**
Semantic message-ID deduplication, out-of-order statuses, mapping provider identities,
worker retries and channel enablement enforcement belong to that next processor.
Meta may still deliver raw receipts after a local disconnect; no destructive
provider unsubscribe or history deletion is performed.

## Structure and migration

- `integrations/meta/MetaAppService`, `MetaAppController`, `MetaAppErrors`: account-
  scoped configuration, revision checks, safe DTOs and authored errors.
- `MetaClientFactory`: selects app-specific adapter with a shared HTTP client.
  Existing client behavior/fixed Graph host is retained. Legacy global client is
  a compatibility fallback only, not duplicated workspace secrets.
- `MetaWebhookService`, `MetaWebhookController`, `WebhookSignature`: exact-byte
  authentication, scoped durable intake, challenge and bounded HTTP transport.
- React `channels-panel`, `channel-manage`, `meta-app-settings`, `webhook-setup`,
  `channel-confirmation` and existing `channel-form`: focused UI responsibilities.
- V6 adds workspace app configs and raw webhook inbox, safe membership-filtered
  app-status view and reported display name metadata. Master SQL regenerated.
  V1-V5 immutable. Public tables now41 including Flyway (40 domain tables); identity5.

OpenAPI remains the single `docs/api/auth.openapi.json`, now24 paths. New contracts
are GET/PUT `/api/workspace/meta-app`, POST `/api/workspace/meta-app/test` and the
provider callback above. Unsafe session calls still require CSRF and exact Origin.

## Evidence and limits

Full Java verify passed:9unit +66integration =75 tests; no failures/errors/skips.
Includes workspace isolation, encrypted credentials, revisions, origin/CSRF,
challenge/signature/oversize, duplicate and concurrent receipt tests. Frontend and
real Chrome/visual/local-apply results are recorded in STATUS.md after completion.
Automated Meta is fake; test callbacks are signed synthetic payloads in disposable
PostgreSQL. No real Meta configuration, recipient data or external messages used.

The code is ready for the operator's real App ID/Secret, token/IDs and public HTTPS
tunnel. Those values are not in Git or these documents. Real Meta dashboard Verify
and save is not claimed complete without operator setup and observed callback.

Follow [META_TEST_NUMBER_SETUP.md](../META_TEST_NUMBER_SETUP.md). Stop for review;
the next checkpoint processes received messages and implements Inbox send/reply.

## Final verification — 23 November 2026

Implemented locally on feature/cp07-dashboard-foundation. No commit, push or merge performed.
- Full Java verification: 75 tests passed; final focused rerun: 9 unit tests plus 4 integration/browser checks passed.
- Frontend: 16 unit tests, type checking, production build and lint passed (61 inherited warnings, zero errors). Transport browser checks and three Java-backed browser journeys passed.
- Desktop and mobile screenshots inspected; narrow mobile Manage heading corrected and covered by a readability check.
- Local backup: local-data/backups/channels-before-v6-20261123-095342.dump. Java startup applied V6 successfully. Database whatsapp_connect_ai: identity 5 tables, public 41 including Flyway; zero configured channels.
- Java health and frontend proxy health UP; frontend login HTTP 200. App available at http://localhost:3001. Master SQL synchronization and git diff --check passed.
- Live Meta verification remains pending: enter your app credentials, test-number identifiers/token and public HTTPS URL, then configure and verify the generated callback in Meta. Signed receipts are stored; Inbox processing and replies are the next checkpoint.

Resume from docs/META_TEST_NUMBER_SETUP.md and this checkpoint. Keep the private encryption key unchanged.

# Meta WhatsApp integration: existing implementation and Java foundation

Latest implementation update: V6 adds workspace App ID/App Secret UI and signed
durable webhook intake. The earlier server-wide-only and webhook-pending design
below is historical where superseded. Use [current setup](META_TEST_NUMBER_SETUP.md)
and [current checkpoint](checkpoints/CP07_REFERENCE_CHANNELS.md). Inbox processing
and replies, public keys and Embedded Signup remain pending.

Research date: 14 November 2026. Updated for the user-approved CP07 multi-channel schema extension. V4/V5 and the master SQL implement workspace channels and connection health. The Channels screen and Java manual connection APIs are implemented; webhook ingestion and messaging remain proposed. CP07 remains local and uncommitted. Original project/database untouched. See [implemented schema](checkpoints/CP07_CHANNELS.md).

## 1. What we are building

Our application owns its API contracts, authentication, workspace authorization, conversations and PostgreSQL data. Meta owns WhatsApp network delivery. Our Java services translate between those two systems.

```mermaid
flowchart LR
  UI[React dashboard / session] --> API[Our Java controllers]
  Client[Future external client / scoped API key] --> Public[Our public API controllers]
  API --> Service[Shared channel and messaging services]
  Public --> Service
  Service --> DB[(PostgreSQL)]
  Service --> Adapter[Meta Cloud API adapter]
  Adapter --> Meta[Meta Graph API]
  Meta --> Hook[Our signed webhook endpoint]
  Hook --> DB
```

The browser never calls Meta using a stored access token. External users receive our API keys, never Meta credentials. Incoming messages arrive through a webhook; there is no Graph API inbox polling step in this design.

## 2. Current Meta APIs and version caveat

The relevant product is **WhatsApp Business Platform Cloud API**, using HTTPS Graph API calls and webhook events. We do not need Messenger, Instagram, or Marketing API to connect a WhatsApp support channel. Templates and media can be added incrementally.

Meta's Graph overview/search and reference pages currently label **v27.0** as latest. However, its dated version table currently ends at **v26.0, released 29 July 2026**. These official surfaces disagree. Treat v27.0 as the advertised version, not a release date verified here. At implementation, confirm the selected version against the app dashboard and WhatsApp endpoint documentation and run contract tests. Make `meta.graph-version` explicit server configuration; do not silently float versions or scatter version literals. The original project hardcodes v21.0, which the version table lists as expiring 21 January 2027.

Sources: [Graph API overview](https://developers.facebook.com/docs/graph-api/), [version table](https://developers.facebook.com/docs/graph-api/changelog/versions/), [WhatsApp platform](https://developers.facebook.com/documentation/business-messaging/whatsapp/overview).

## 3. Accounts and credentials in plain language

| Item | Meaning / owner |
| --- | --- |
| Our user | Person who signs into this application |
| Our workspace/account | Tenant boundary in our database; contains members and channels |
| Meta business portfolio | Business owning or administering Meta assets |
| Meta developer app / App ID | Integration identity configured in Meta; separate from our workspace |
| App secret | Server credential used to validate webhook signatures; not a customer messaging token |
| WABA ID | Traditional WhatsApp Business Account identifier; keep the provider's field name in API mappings |
| Phone number ID | Meta identifier used for sending; different from the visible telephone number |
| Access token | Authorizes API calls for specific app/identity/assets/permissions |
| Webhook verify token | Secret we choose to validate Meta's initial callback challenge; does not authorize Graph calls |
| Registration PIN | Two-step verification PIN when phone registration requires it; different from an SMS ownership code |

**Current account-model change:** Meta's Embedded Signup overview says the WABA model is evolving into a WhatsApp account (WAAC: identity/phone numbers) and a Messaging account (templates/billing/subscriptions). Existing `waba_id` values and calls remain compatible; that ID denotes the Messaging account in the new model. This is described as beta. Preserve IDs as strings and isolate provider terminology in the adapter. Do not require a new WAAC field in our manual form until its applicability is verified. [Meta's Embedded Signup overview](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/overview/).

## 4. Do we need a Meta developer application? Must it be published?

Yes, an app with WhatsApp configured is part of this integration even when credentials are entered manually. Manual setup replaces the onboarding interface, not Meta authorization.

For your own business/test assets, Meta describes Standard Access as sufficient for direct developers without Advanced Access/App Review. Testing users need appropriate app roles. An app intended to serve other businesses needs Advanced Access for the permissions it uses, through App Review. Switching to Live mode alone does not grant those permissions. Review, business/access verification, privacy-policy/data-deletion configuration and production billing must be checked before customer launch; requirements depend on the chosen onboarding/business model. There is no mobile app-store publication requirement for this web integration. [Meta App Review guide](https://developers.facebook.com/documentation/business-messaging/whatsapp/solution-providers/app-review/).

Recommended first scope: your own existing Meta app and test number. Later, one platform app can onboard customer-owned assets with authorization. A customer does not necessarily need to create a separate developer app when using our platform app. Manual bring-your-own-app credentials are a separate support model, requiring app-specific webhook verification configuration.

## 5. Manual setup versus Embedded Signup

**Manual connection now:** an authorized administrator prepares assets in Meta and submits IDs/token to our backend. For your own business, use a suitably assigned system-user token for ongoing server access; the dashboard temporary token is suitable only for initial tests. Token access depends on asset assignments as well as permissions; do not describe any token as permanently valid. Revocation and expiry need a reconnect path.

Required capabilities are normally `whatsapp_business_messaging` for messaging/media/registration and `whatsapp_business_management` for asset/template/subscription management. Request `business_management` only for specific business-management operations that require it, not by default. Verify current permission requirements for each operation. [Meta permissions and review](https://developers.facebook.com/documentation/business-messaging/whatsapp/solution-providers/app-review/).

**Embedded Signup later:** customer-facing authorization using Facebook Login for Business. It returns asset IDs and an exchangeable code; our server exchanges the code for a customer-scoped business token, then completes applicable registration/subscription steps. The customer retains ownership. Development testing and approved Live permissions differ. Keep this connection option disabled for now. Current docs warn that Embedded Signup v2/v3 were deprecated on 15 October 2026; select a supported flow version when implementing. [Embedded Signup](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/overview/).

Manual entry is not a workaround for customer permission reviews or ownership consent. Never accept arbitrary customer IDs and assume that gives us access.

## 6. What the original TypeScript project actually does

Reviewed in `D:/PyCharm-Projects/omni-connect-ai`:

| Source file | Existing responsibility |
| --- | --- |
| `src/app/api/whatsapp/config/route.ts` | Session/role checks, validates phone and WABA pairing, encrypts tokens, conditionally registers phone, subscribes app, saves connection state, tests configuration |
| `src/lib/db/whatsapp-config.ts` | Reads/saves `public.whatsapp_config` by account; upserts on `account_id` |
| `src/lib/whatsapp/meta-api.ts` | Graph HTTP adapter; v21.0; phone checks, registration, subscriptions, text/templates/media/interactive messages, reactions, media retrieval |
| `src/lib/whatsapp/encryption.ts` | AES-GCM for new secret writes; legacy CBC decryption compatibility |
| `src/app/api/whatsapp/send/route.ts` | Dashboard sending entry point |
| `src/app/api/v1/messages/route.ts` | Public API key plus `messages:send`; resolves recipient/contact/conversation and calls shared send service |
| `src/lib/whatsapp/send-message-api.ts`, `send-message-shared.ts`, `send-message-local.ts` | Sending orchestration shared with application persistence |
| `src/app/api/whatsapp/webhook/route.ts` | GET verification challenge; POST raw-body signature check, phone-ID account lookup, inbound messages/status persistence, automation and outward event dispatch |
| `src/lib/whatsapp/webhook-signature.ts` | HMAC-SHA256, constant-time comparison, requires configured app secret; supports multiple app secrets |
| `src/lib/api-keys/scopes.ts` | Public key scopes for messages, contacts, conversations, broadcasts and webhooks |
| `src/app/api/v1/webhooks/*`, `src/lib/webhooks/*` | Customer callback subscriptions/delivery; separate from Meta's inbound webhook |

Source limitation: the original project enforces one `whatsapp_config` row per account. **The new project now replaces that limit in V4:** generic workspace channels, one WhatsApp configuration per channel, multiple numbers per workspace, channel-bound conversations/broadcasts. Phone ID uniqueness is retained. Java manual-connection services and the Channels screen are now implemented; signed incoming webhooks and messaging remain pending.

The old configuration can save usable credentials while registration is skipped or incomplete. Our new UI should report separate credentials, registration, subscription and webhook checks rather than claiming that a successful token check proves messages will arrive.

## 7. Proposed Settings and connection experience

```text
Settings
  Workspace
    Channels
      Add Channel
        WhatsApp
          Connect manually using API credentials  [enabled]
          Connect with Meta / Embedded Signup    [disabled: coming later]
```

Channel list: name, provider, display number, health/state, last check, manage action. Support several channels in the data model from the beginning, even if the first test uses one.

Manual form: channel name, phone number ID, WABA/Messaging account ID and access token. Select the operator-configured Meta app integration. Keep app secret and encryption key in server configuration; do not put platform secrets in a regular workspace form. Optional registration action requests a PIN only when applicable. Never store the PIN after use. A future customer-owned-app model needs a dedicated secure integration configuration, not arbitrary secrets mixed into the channel record.

Show callback URL/verify token to authorized setup administrators; redact saved access tokens. Provide Test connection, Verify webhook setup, Replace token and Disconnect. Disconnect initially disables local sending/routing without automatically deregistering the number or removing a WABA subscription shared by other channels.

## 8. Tiny steps to connect the first test number

1. Open your existing Meta developer app, WhatsApp API Setup. Identify its App ID, test phone number ID and WABA ID. Confirm the recipient is permitted for that test number.
2. Configure the app secret securely on the Java server. Generate a separate webhook verify token. Do not paste secrets into documentation or Git.
3. Once implemented, create the channel through our manual form. Backend checks token access, number information and WABA/number pairing before reporting credential validity.
4. Expose the Java webhook through public HTTPS. For local testing, tunnel the frontend proxy port **3001** or backend **8081**, according to the tested routing. The proposed path below is not implemented yet. A localhost URL is not reachable by Meta.
5. In Meta's WhatsApp webhook configuration enter the full public callback and matching verify token. Our GET endpoint must return `hub.challenge` only after validating `hub.mode`/token.
6. Subscribe the `messages` webhook field and subscribe the app to the WABA/Messaging account. Callback verification and account subscription are separate checks.
7. Developer-provided test numbers are normally already registered; do not force a production PIN/registration step. For a real number, separately complete required ownership verification/registration and billing. Do not delete an existing WhatsApp account as a generic setup step; migration/coexistence requires its own supported process.
8. Send from the recipient phone to the test business number. Confirm a valid signed event reaches the correct channel and is saved once. Reply through our app and verify delivery status. A successful Meta dashboard test alone does not validate our persistence/routing.

## 9. Meta HTTP operations behind our services

Base URL: `https://graph.facebook.com/{configured-version}`. Server sends `Authorization: Bearer <Meta access token>`; placeholders are not real credentials.

| Operation | Meta request | Use |
| --- | --- | --- |
| Check number | `GET /{phone-number-id}?fields=id,display_phone_number,verified_name` | Validate token access and retrieve display data |
| Check pairing | `GET /{waba-id}/phone_numbers` | Confirm selected number belongs to supplied account; follow pagination |
| Inspect/enable webhooks | `GET` / `POST /{waba-id}/subscribed_apps` | Inspect/subscribe app; verify expected App ID |
| Register when required | `POST /{phone-number-id}/register` | Standard Cloud registration with `messaging_product: whatsapp` and applicable PIN |
| Send/reply | `POST /{phone-number-id}/messages` | Text, approved templates and supported interactive/media payloads |
| Templates, later | `GET` / `POST /{waba-id}/message_templates` | List/create templates; approval is asynchronous |
| Media, later | `POST /{phone-number-id}/media`, `GET /{media-id}` | Upload or obtain a download URL; fetch media server-side |

Endpoint reference: [Meta-maintained Cloud API collection](https://www.postman.com/meta/whatsapp-business-platform/documentation/wlk6lh4/whatsapp-cloud-api?entity=folder-fce1b64c-b7e2-41d6-b1eb-196c74e5c1ac), [WABA Graph reference](https://developers.facebook.com/docs/graph-api/reference/whats-app-business-account). Recheck fields, permission requirements and registration behavior against the chosen version during implementation.

Typical text body:

```json
{"messaging_product":"whatsapp","to":"<recipient>","type":"text","text":{"body":"Hello"}}
```

A returned `wamid` means Meta accepted the send, not that the phone received/read it. Delivery outcomes arrive later through status webhooks. Free-form replies normally require an open 24-hour customer-service window following the customer's latest message; outside it, use approved templates and follow consent rules. [WhatsApp Business Messaging Policy](https://www.whatsapp.com/legal/business-policy/).

## 10. Proposed Java ownership and endpoints

Use feature packages under the existing application base package; ordinary Spring components and explicit dependencies, without introducing another framework or microservices.

```text
channels/       ChannelController, ChannelService, ChannelRepository, request/response DTOs
integrations/meta/  MetaGraphClient, MetaProperties, MetaErrorMapper, credential encryption
webhooks/meta/  MetaWebhookController, signature verifier, event parser/processor
messaging/      MessageService and repository (next checkpoint)
publicapi/      Versioned public controllers/key authentication (later checkpoint)
```

Controllers validate HTTP input and obtain trusted workspace identity; services enforce business rules; repositories use existing account transactions/RLS; one configured Spring HTTP client handles Meta calls with timeouts and safe errors. Do not hold a database transaction open across a slow network call. Reconcile partial connect failures explicitly because Meta calls cannot be rolled back with PostgreSQL.

Session channel listing/create/test/update/disconnect below are implemented. Explicit subscribe/register/reconnect actions are also implemented; see the current OpenAPI. Webhook and messaging endpoints in this table remain **proposed**:

| API | Authentication / purpose |
| --- | --- |
| `GET /api/workspace/channels` | Session, list current workspace channels |
| `POST /api/workspace/channels/whatsapp/manual` | Admin/owner session + CSRF, validate/create |
| `POST /api/workspace/channels/{id}/test` | Admin/owner session + CSRF, refresh health |
| `PATCH /api/workspace/channels/{id}` | Admin/owner session + CSRF, rename/replace credential |
| `POST /api/workspace/channels/{id}/disconnect` | Admin/owner session + CSRF, local disable |
| `GET /api/integrations/meta/webhook/{integrationId}` | Meta challenge, integration-specific verify token |
| `POST /api/integrations/meta/webhook/{integrationId}` | Raw-body app-secret signature; no browser session |
| `POST /api/workspace/channels/{id}/messages` | Future session send; same shared messaging service |
| `POST /api/v1/messages` | Future scoped public key; explicit channel ID and idempotency key |

An opaque integration ID selects the app secret; it is not authentication. Verify the signature before trusting payload identifiers. Resolve phone/account IDs only within that integration, then derive our workspace from stored ownership. Never trust a webhook-provided workspace ID. Bound body size and reject malformed/unmapped events safely.

Public keys will identify workspace and permitted channels/scopes; all referenced objects must belong to that workspace. Public clients cannot supply a Meta access token or override the Graph host. Our public OpenAPI is our contract, not a transparent Graph proxy.

## 11. Implemented channel schema and proposed webhook reliability

Implemented V4 foundation: workspace-owned `channels` plus retained provider-specific `whatsapp_config`, linked by channel ID and workspace/provider constraints. Conversations/broadcasts select an explicit channel; contacts remain workspace-wide. Existing config IDs/ciphertext and history are preserved. App integration references, encryption key versions and richer health metadata can be added with the actual Java integration; they are not implemented yet. Reuse the existing workspace/account model.

Conversations now have channel ownership and channel/contact uniqueness; messages inherit that channel through their conversation. Broadcasts also require a channel. Review provider-scoped contact identities, templates and active automation/flow routing before enabling those later modules. Cross-workspace number sharing remains disallowed.

Use an immutable next Flyway migration and regenerate `database/schema.sql`. Preserve V1-V3. Do not implement a parallel config store with no documented migration from `whatsapp_config`.

Webhook POST: verify exact raw-body HMAC with `X-Hub-Signature-256`, durably store accepted events, then acknowledge quickly. PostgreSQL inbox records plus a simple worker are sufficient initially; no broker is required. Deduplicate by provider message/event identity and channel, handle status retries/out-of-order events, and keep unknown event fields forward-compatible. Never acknowledge success before durable acceptance. Do not retry an uncertain outbound send blindly: it can duplicate a customer message. Preserve safe Meta code/subcode/trace ID for diagnostics, redact tokens and customer content from routine logs.

## 12. Proposed checkpoints and acceptance

1. **Channel foundation:** Java adapter/configuration, encrypted credentials, incremental schema, Settings/Workspace/Channels list/manual form; Embedded Signup disabled. Test role/tenant isolation, invalid credentials, pairing, duplicate number, secret redaction and partial subscription failure.
2. **Webhook and minimal messaging:** challenge/signature, durable ingestion/deduplication, text send/reply and statuses. Test with your real Meta test number over HTTPS; verify no cross-workspace routing. This is the first end-to-end receive/reply checkpoint.
3. **Inbox/subscribers:** channel-aware conversation UI and persistence. Add media/templates as individually tested increments.
4. **Public API:** scoped keys, versioned schemas/OpenAPI test interface, idempotency and customer callbacks using the same Java services.
5. **Customer onboarding:** approved platform app/production setup, Embedded Signup, customer token lifecycle and supported coexistence/migration where required.

Stop and review after each checkpoint. No real Meta credentials are required to write the foundation; a test token, asset IDs and app-secret configuration are required for live end-to-end verification. Never record their values in this file.

## 13. Resume status

Completed: source/documentation review and user-approved CP07 multi-channel database extension (V4, master schema, real PostgreSQL tests). Some Meta pages returned HTTP 429; release-version inconsistency is recorded above rather than guessed. Java Meta adapter, channel HTTP APIs and UI are implemented for manual connections. Webhook delivery and send/reply remain pending. No Meta configuration, commit or push was performed. Continue the manual channel/API foundation from section 12 when authorized; do not create another tenant model or reapply V1-V4.

## Manual connection implementation update

See [setup guide](MANUAL_WHATSAPP_CHANNEL_SETUP.md) and
[checkpoint evidence](checkpoints/CP07_META_CHANNELS.md). V5 adds health/revisions/app
binding; credential encryption and token inspection are now Java-owned. Only one
operator-configured Meta app is supported per deployment in this milestone. Real
Meta validation requires private operator credentials; automated tests use fake Meta.

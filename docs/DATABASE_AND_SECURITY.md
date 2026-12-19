# PostgreSQL, authentication and security design

## Database separation and migration ownership

- Existing app: `omni_connect`. New app: proposed `whatsapp_connect_ai`.
- Same installed PostgreSQL 18 server is acceptable; separate database, roles,
  file roots and environment settings are required. Tests use another disposable DB.
- Database foundation is authorized in CP02; use database/README.md. Do not reuse the chat-shared password
  or copy `.env.local`; obtain/set local connection details privately during local setup.
- Schema references copied to `docs/reference/source-sql/` are read-only design
  input. **Never execute them wholesale against the new database.** They contain
  the old identity/session/provisioning model and grants that require adaptation.
- Executable migrations live only in `backend/src/main/resources/db/migration/`.
  Flyway owns migration history. Disable competing auto-DDL/schema initialization.
  Role creation is separate bootstrap administration, never an app request.
- Keep relational constraints, UUIDs, JSONB, arrays, timezone-aware timestamps,
  full-text search, RLS and account functions where applicable. No pgvector is
  required merely to reproduce the current `real[]` embedding implementation.
- Proposed new migrations: V1 Java identity and Spring sessions; V2 reviewed domain
  schema (including the contact/message/deal tables needed for initial dashboard
  aggregates); V3 reviewed provisioning, roles, grants and RLS. Later migrations add
  Java-specific queue/work schemas and genuine schema changes. Do not claim
  a module migrated simply because its table exists. Migrations are append-only
  after a checkpoint; use forward repair migrations and tested backups.

## Database roles and account isolation

Use distinct least-privilege credentials:

| Role | Purpose |
| --- | --- |
| `wc_owner` | Schema ownership and migrations; never normal HTTP traffic |
| `wc_auth` | Identity, password/reset verification and JDBC session tables; tightly scoped provisioning interface |
| `wc_app` | CRM requests subject to RLS and explicit account predicates |
| `wc_worker` | Authenticated provider/key/background processing; scoped repository predicates even if privileged |

Spring data sources/transaction managers must select these roles explicitly.
Spring Session uses the auth data source, not a default migration/owner connection.
Flyway may use migration-only credentials at bootstrap/deploy; do not expose them
to application request code. Limit pools to the local database's connection budget.

Within a CRM transaction, set trusted identity with parameterized
`SELECT set_config('app.user_id', ?, true)` on the **same physical connection**
used for repository SQL. Resolve membership again before work; use the role/account
found in PostgreSQL, never a posted `account_id` or browser role. Do not use session-
global settings or assume an `@Transactional` annotation automatically chooses the
correct data source. Test success, rollback, reused connection and concurrent users.

Preserve current one-active-account-per-user behavior. Keep last-owner protections,
role restrictions and SQL/account checks on child records. Use integration tests
running as `wc_app`, not a superuser, to prove RLS. Audit SECURITY DEFINER functions:
fixed search_path, minimal grants and no arbitrary account provisioning by users.

## Identity and session model

- Retain `identity.users` IDs/name/email/image fields needed by domain references;
  define Java-owned password credentials and hashed verification/reset-token tables.
- Better Auth's `identity.sessions` and generated route internals are not reused
  as Spring sessions. Use the PostgreSQL Spring Session schema (for example
  `identity.spring_session` and `identity.spring_session_attributes`) via Flyway.
- Use an explicit Spring Security password encoder with stored algorithm identifier
  (BCrypt initial choice; pin cost after testing on this machine). No plaintext,
  reversible password encryption or assumption of Better Auth hash compatibility.
- Minimum password length initially matches source (8); bounded maximum protects
  the encoder. Case/normalization and duplicate-email semantics are contract-tested.
- Signup provisioning must have one transaction boundary. Match the actual source
  signup defaults (account/profile, owner role and currency). Default pipelines and
  stages are seeded by the pipeline module, not by the final signup trigger. Do
  not invent signup side effects or run both a Java provisioner and
  an old trigger that creates another account. A forced failure leaves no orphan.
- New project starts with fresh identities/sessions. Optional user/password import
  requires a separately tested encoder compatibility/reset plan and approval.
- Session cookie: proposed `WC_SESSION`, HttpOnly, Path `/`, SameSite=Lax; Secure
  on HTTPS. Seven-day maximum age to match the original configured duration;
  explicitly set/test idle expiry and absolute lifetime rather than relying on
  Spring defaults. Rotate session ID on login, revoke on logout/password reset.
- Store only stable principal identifiers/authorities needed by the session; avoid
  opaque serialization of large domain entities and ensure restart compatibility.

## Explicit Java auth endpoints and frontend adapter

Signup, CSRF, signin, get-session, signout and auth-context are implemented through CP05. Recovery/change/verification routes remain proposed:

| Method/path | Request/result |
| --- | --- |
| GET `/api/auth/csrf` | Returns `{token, headerName}` with private/no-store; creates/materializes a CSRF token for the browser |
| POST `/api/auth/sign-up/email` | `{name,email,password}`; 201 `{user}`; no auto-login or session |
| POST `/api/auth/sign-in/email` | `{email,password}`; 200 `{user}`, rotates cookie; invalid credentials 401 |
| GET `/api/auth/get-session` | `{user,profile,account}` when authenticated;401 when anonymous/expired; never returns password/session secret |
| POST `/api/auth/sign-out` | 200 `{success:true}`; invalidates server session and cookie |
| POST `/api/auth/request-password-reset` | `{email,redirectTo?}`; generic 200 response without user enumeration; allowed redirects only |
| POST `/api/auth/reset-password` | `{token,newPassword}`; single-use token; expires/reset-revokes sessions |
| POST `/api/auth/change-password` | Current/new password; requires login/current password; rotates/revokes sessions by explicit policy |
| POST `/api/auth/change-email` | New email; verified email-change flow and current session authorization |
| GET or POST verification endpoint | Token validation, expiry, one-time use and allowlisted redirect; exact URL fixed and tested at CP06 |
| GET `/api/auth-context` | Existing `{profile,account}` envelope for trusted user/account/role |

Account creation/login errors may retain a documented auth `{error:{code,message}}`
shape through the adapter. Capture actual current client calls in the CP04 tests;
update the target OpenAPI and adapter together, never fake Better Auth internals.
Additional current auth operations discovered in the source inventory must be
explicitly mapped or documented as library-only with no active UI consumer.

`frontend/src/lib/auth/client.ts` becomes a small typed adapter preserving calls
used by pages/hooks. Browser fetch helper gets/refreshes CSRF tokens, sends the
returned header on unsafe session requests and uses same-origin credentials.
Refresh CSRF after login/logout. Support multipart/binary requests without forcing
JSON headers. Handle expired sessions and concurrent fetches deterministically.

## Three separate authentication boundaries

1. Browser APIs: Spring session + current membership/role; CSRF for unsafe methods,
   including login/signup/logout. Exact origin validation supplements CSRF.
2. Public `/api/v1`: stateless Bearer API key only, hashed at rest and exact scope
   enforcement. Do not let a browser session substitute for a missing API key.
   Exempt CSRF only on this stateless chain, not on all `/api/**` routes.
3. Provider integrations: webhook GET challenge matches saved verify token;
   webhook POST checks Meta HMAC raw bytes. Cron/manual integration endpoints,
   if retained for parity, require server secrets and cannot execute via Swagger.

Use no wildcard credentialed CORS. Default to the same-origin proxy; if a direct
local cross-origin API mode is added, explicitly allow only configured origins and
test cookie/CSRF behavior. Never place browser secrets in `NEXT_PUBLIC_*`.

## Provider secrets, URLs, uploads and email

- Encrypt per-account Meta/AI secrets with AES-256-GCM. Preserve the source wire
  encoding when importing is later authorized: `ivHex:ciphertextHex:tagHex`.
  Read-only legacy CBC support only if needed for an approved import. Add Java/TS
  known-vector tests using fake keys; do not copy production encryption material.
- Incoming Meta events require the App Secret from the specific configured Meta
  app. Verify exact raw body, reject missing/bad signatures, compare safely.
- Reject SSRF/private/loopback/link-local targets for outbound webhooks, media and
  automation HTTP calls, including DNS and redirects. Apply timeout/body limits.
- Resolve storage paths beneath a configured root, never trust user path segments.
  Enforce ownership, content limits and upload type. Signed public media access has
  expiry and constant-time verification; private uploads are not a public directory.
- Development mail is captured privately under new-project local-data/mail.
  Production requires configured SMTP, expiry/use-once tokens and no false success.
- Log request correlation and redacted provider codes, never passwords/tokens,
  raw sensitive request bodies or SQL parameters.

## Reliability boundary

Persist webhook queue before 200, with replay keys, bounded retention, attempt count,
lease, due time and dead-letter state. Workers use row locks/SKIP LOCKED or advisory
locks on appropriate dedicated connections. Persist workflow/broadcast progress.
Test process crash/restart and two concurrent workers. External sends cannot be
made exactly-once by a database transaction alone: record unknown outcomes and
reconcile them rather than claiming a retry is safe after every network timeout.

## CP04 implemented contract
Signup and CSRF are implemented; see api/auth.openapi.json. Signup returns201
{user} without auto-login; CP05 adds sessions. Safe auth errors use {error,code}
with a string message (security403 may contain only error). The adapter preserves
existing UI result shape. Passwords use {bcrypt}, cost12,8+ characters/72 UTF-8
bytes maximum. The request record redacts its diagnostics.

WC_CSRF is HttpOnly/SameSite=Lax. Spring's masked-token handler stays enabled;
the browser obtains token/headerName from the no-store JSON endpoint and never
reads the cookie. POST signup requires a configured exact Origin in addition
to CSRF. WC_BROWSER_ORIGINS configures the comma-separated browser origins;
defaults are http://127.0.0.1:3001 and http://localhost:3001.
All other business endpoints remain denied. No global CSRF/CORS bypass was added.

## CP05 implemented session behavior

Spring Session JDBC uses wc_auth and identity.spring_session plus
identity.spring_session_attributes, provisioned by V1. No new SQL or manual steps.
Only the user UUID, auth time and principal index are stored; credentials, account
objects and permissions are never serialized into the session. Every request with
a valid session reloads user/membership using wc_auth and transaction-local wc_app
RLS. Membership removal or user deletion invalidates the session; role changes are
returned from the database immediately. Login replaces any preexisting session.

WC_SESSION is HttpOnly/SameSite=Lax/Path=/, seven-day cookie and absolute lifetime,
30-minute idle expiry. Direct HTTPS automatically sets Secure; a TLS-terminating
proxy must set wc.auth.secure-cookies=true (WC_AUTH_SECURE_COOKIES=true). Production
proxy/HTTPS configuration is a later operations checkpoint. Local HTTP stays usable.
POST login/logout require the same exact-Origin and masked CSRF protection as signup.
Login clears WC_CSRF; the adapter obtains a fresh token before subsequent writes.
Logout removes the persisted session and cookie. Anonymous auth reads return401.
The UI and Next server layout both consult Java; no cookie-presence-only authorization.
Business endpoints remain denied until their own modules migrate. See checkpoints/CP05.md.

## CP06 simplified implementation
Recovery/reset, verification, current-password change and revoke-all are implemented.
BCrypt/current8-character policy unchanged. Existing identity.verification_tokens
stores only digests of random single-use links (30min reset/24h verification).
Existing password_credentials.updated_at is also a session version; updating it
invalidates all sessions even if an in-flight request saves an old one. It must
therefore change on credential changes and revoke-all. Version is not exposed in JSON.
Identity/profile email is unchanged in this checkpoint; no email-change endpoint.
Verification updates identity.users.email_verified, reflected by trusted auth-context.
Local/test capture writes ignored private runtime files; SMTP remains unimplemented.
Non-local profiles fail mail operations safely. See checkpoints/CP06.md.

## CP07 implemented multi-channel foundation

V4 adds generic public.channels; whatsapp_config is now unique per channel, not per
workspace. Conversations and broadcasts require a matching workspace channel.
Messages inherit channel through conversation; contacts remain shared. New composite
constraints reject foreign workspace references. Channel metadata uses member-read,
admin-write RLS; stored provider credentials now require admin/owner read access.
See docs/checkpoints/CP07_CHANNELS.md for migration, compatibility and remaining work.

### V5 manual connection state

Channel display/health and optimistic revision live in channels, readable as safe
metadata by members. Meta app binding and encrypted token stay in whatsapp_config
with admin/owner access. New GCM tokens use workspace/channel AAD; legacy ciphertext
requires explicit replacement rather than silent import. Every channel mutation
uses session, role revalidation, exact Origin and masked CSRF protection.

## V6 workspace app and provider authentication

meta_app_configs uses admin-only RLS and purpose/workspace-bound GCM app secrets
and verify tokens. meta_app_status is an owner-executed security-barrier view with
explicit membership filtering and no ciphertext. Its implementation must retain
that membership predicate; security-barrier alone is not tenant authorization.

meta_webhook_events grants raw payload access only to wc_worker; provider routes
verify exact-body HMAC before trusting IDs. Received IDs must match the integration's
stored account/app configuration. The short worker transaction serializes app-row
receipt updates without lock upgrades, deduplicates exact raw bytes and commits
before success. Missing database durability never produces a success acknowledgement.
No Inbox processor exists yet; pending payload retention/semantic deduplication and
disabled-channel handling must be specified with that next module.

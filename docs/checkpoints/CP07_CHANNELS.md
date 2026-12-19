# CP07 extension: multiple workspace channels

The user approved extending the current checkpoint on 14 November 2026. This is a
database foundation, not a completed Meta integration or a new Channels screen.
Work remains on `feature/cp07-dashboard-foundation`; no commit/push authorized.

## Model

```mermaid
erDiagram
    accounts ||--o{ channels : owns
    channels ||--o| whatsapp_config : configures
    channels ||--o{ conversations : routes
    contacts ||--o{ conversations : participates
    conversations ||--o{ messages : contains
    channels ||--o{ broadcasts : sends
```

- `channels`: UUID, account/workspace ID, extensible `channel_type`, display name,
  enabled flag and timestamps. There is no unique workspace/type limit. Only
  WhatsApp connection behavior is planned initially. Meta is the provider;
  WhatsApp, Messenger and Instagram are distinct possible channel types.
- `whatsapp_config`: retained provider table and ciphertext; mandatory unique
  `channel_id` replaces unique `account_id`. Generated fixed `whatsapp` type and
  composite foreign key enforce workspace and provider matching. A Meta phone ID
  remains globally unique: no shared routing between workspaces/channels.
- `conversations`: mandatory channel; unique `(account_id, channel_id, contact_id)`.
  The same shared contact can have separate threads on two business numbers.
  Composite foreign keys prevent a foreign workspace's channel or contact.
- `messages`: inherit channel through `conversation_id`; no duplicate channel field.
- `broadcasts`: mandatory explicit channel; no implicit first/default number.
- Empty workspaces receive no artificial channel. Existing single-number config
  rows get channel parents with the same UUID. History without credentials gets
  one disabled legacy WhatsApp placeholder per affected workspace. Existing data
  and credentials are not deleted or decrypted by the migration.
- Members can read channel metadata. Admin/owner can manage channels and read
  configuration ciphertext. Agent/viewer cannot read stored WhatsApp credentials.
  Future send services use reviewed worker repositories with account predicates.
- A channel with conversation/broadcast history cannot be deleted directly.
  Disable/disconnect preserves history. Deleting an unused channel deletes its own
  provider configuration. Whole account deletion retains existing cascade semantics.

## Migration and application

`backend/src/main/resources/db/migration/V4__workspace_channels.sql` is incremental.
V1-V3 are unchanged. `database/schema.sql` is regenerated, fresh-install/reference
only. Never run the master file to upgrade an existing database.

Retained SQL helpers were reviewed too: conversation deduplication groups by
channel; invitation acceptance refuses to discard a workspace with channels; the
worker broadcast helper now requires a channel ID and validates recipient ownership.
Its old ambiguous eight-argument signature is removed. New signature:

```text
create_broadcast_with_recipients(
  account_id uuid, user_id uuid, channel_id uuid,
  name text, template_name text, template_language text,
  total_recipients integer, contact_ids uuid[], template_params jsonb[])
```

No new Java HTTP endpoints, frontend routes, Meta calls or real provider secrets
were added. Existing auth/Home APIs stay unchanged. SQL migration is applied by
standard Java database-profile startup; the user does not manually paste queries.
After V4: `identity` has five tables; `public` has 39 including Flyway history
(38 application/domain tables). Table counts do not indicate migrated features.

## Tests and evidence

- `ChannelsIT`: real PostgreSQL multi-number config, split threads, required channel,
  cross-workspace and wrong-provider constraints, unique phone ownership, SQL RLS,
  credential access, deletion/history, maintenance, invitation and broadcast helpers.
- `ChannelsUpgradeIT`: V3 synthetic data -> V4, preserves ciphertext, config UUID,
  registration/subscription timestamps, messages and campaigns; adds disabled
  placeholders only for actual legacy history; repeated migration does nothing.
- Existing foundation/master tests updated to four migrations, 38 domain tables
  and explicit manual fresh-install baseline 4. The normal path remains Flyway.
- Red phase observed missing channels/migration; separate helper regression tests
  exposed cross-channel deduplication and missing explicit channel arguments.
- Final verification and local application evidence are recorded in STATUS.md.

## Remaining work

1. Implement Java channel API, credential encryption and Meta adapter; Settings ->
   Workspace -> Channels manual WhatsApp connection. Embedded Signup stays disabled.
2. Add app integration/secret configuration when implementing webhook verification;
   this change intentionally does not add empty integration tables.
3. Make every future config/conversation/broadcast lookup channel-aware; old
   TypeScript account-only lookups are reference code, not reusable Java queries.
4. Before Inbox, map provider-specific recipient identities within channel/business
   scope. Existing `contacts.wa_user_id` fields are legacy WhatsApp metadata and
   are not a universal identity key across business portfolios or other providers.
   Template ownership, active flow uniqueness and automation routing also need
   explicit channel review in their own modules; these are not migrated yet.
5. Test signed inbound webhooks and actual send/reply with the Meta test number.

See [Meta integration guide](../META_WHATSAPP_FOUNDATION.md) for the full proposed
API boundaries and production onboarding requirements.

## Verified result

Full Java verify passed: 3 unit + 58 integration = **61 tests**, no failures/errors/
skips; nine new channel/upgrade cases. Snapshot -Check and diff --check passed.
Local database backup completed, then ordinary Java startup applied V4. Verified
Flyway4, identity5/public39 tables and zero channels (empty workspaces are unchanged).
Backend8081 and frontend3001 proxy health UP; login200 with the current project title.
No frontend code changed in this extension. Existing CP07 browser/build evidence is
retained; new database/API regressions cover auth/session/Home with the new schema.

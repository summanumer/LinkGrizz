# CP07 multi-channel schema extension implementation plan

**Goal:** Allow multiple channels per workspace with WhatsApp first, while retaining existing CP07 dashboard behavior.
**Architecture:** Generic workspace-owned `channels`; existing `whatsapp_config` becomes one-to-one provider detail per channel. Conversations/broadcasts select a mandatory workspace-owned channel; messages inherit it through conversations. Keep shared contacts.
**Tech stack:** Existing Java 25, Spring JDBC, PostgreSQL 18 and Flyway.
**Spec:** User approval of docs/META_WHATSAPP_FOUNDATION.md, amended to include this database extension in CP07. No Meta adapter/UI/public API implementation in this extension.

## Constraints and rulings
- Work inline in current feature/cp07-dashboard-foundation as requested; no new worktree, agents, commit or push.
- Preserve applied V1-V3; add V4 and regenerate database/schema.sql.
- Generic channel_type is a validated lowercase identifier, not a fixed provider enum. Future types need their own implementation/migrations; currently only WhatsApp is planned for connection.
- Retain whatsapp_config name/IDs/encrypted values, add channel_id, remove UNIQUE(account_id). Match provider type with a composite FK. Preserve global phone-ID ownership for the supported routing model.
- Migrate old config rows into channels with matching IDs. Legacy conversations/broadcasts without credentials get one disabled WhatsApp placeholder per affected account. Empty new accounts get no automatic channel.
- Channel delete is restricted when conversation/broadcast history exists; disconnect will disable, not erase history.
- Provider secrets are admin/owner only at the SQL boundary; channel metadata is readable by workspace members.
- Existing conversations with a contact from another workspace must fail upgrade rather than silently alter ownership. No such data is expected in this new installation.
- Messages inherit channel via conversation; do not duplicate channel_id on messages.
- Contact external-identity mapping across different business portfolios is a later Inbox requirement; legacy contact fields are not a universal cross-channel identity key.

## Review focus
Multiple numbers in same workspace; incorrect workspace/provider references; existing-row preservation; viewer/agent writes and credential reads; accidental destructive channel deletion/default routing.

## Tasks
- [x] Add ChannelsIT (real PostgreSQL) for multiple channel configs, same-contact separate conversations, required channel, foreign workspace/contact rejection, wrong provider, RLS and delete/history rules.
- [x] Add upgrade test from V3 with synthetic config/conversation/message/broadcast and no-config history. Watch new tests fail before V4 exists.
- [x] Implement backend/src/main/resources/db/migration/V4__workspace_channels.sql; update expected migration count/master table count/baseline in DatabaseFoundationIT and MasterSchemaIT. Regenerate snapshot.
- [x] Run targeted ChannelsIT then full scripts/maven.ps1 verify and scripts/sync-schema.ps1 -Check. Fix and recheck only failures.
- [x] Apply migration to local new-project database through standard backend startup; verify health/current Flyway version and retained auth dashboard behavior without modifying original DB.
- [x] Update docs/STATUS.md, docs/checkpoints/CP07.md, docs/DATABASE_AND_SECURITY.md, database/README.md and Meta design to distinguish implemented schema from future API/UI. Record evidence and stop.

## Execution ledger

Inline execution; no delegation. Red phase observed missing channels/V4; helper
tests then exposed the legacy cross-channel merge and missing channel argument.
Ruling: upgrade fixture must be a separate test class, because PostgresFixture
rotates shared test-role passwords; fixed before the definitive red/green runs.
Ruling: retain provider table name whatsapp_config, not a second parallel credential
store; add generated type FK to prevent attaching credentials to another provider.
Ruling: no Java/React channel feature is implied by this schema-only user request.
Full 61-test verify and master snapshot passed, local pre-V4 backup/restart applied
V4 and health/proxy/login verified. CP07 remains local and uncommitted. No secrets
or old-project changes; next functionality remains pending for user review.

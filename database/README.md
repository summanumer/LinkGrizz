# PostgreSQL setup and schema changes

This project uses a **new database named whatsapp_connect_ai**. Keep the original
omni_connect database for the original application. PostgreSQL 18 is installed
already; no second PostgreSQL installation or Docker is required.

## First local setup: tiny steps

1. Open this project in VS Code: D:\whatsapp-connect-ai.
2. In its PowerShell terminal run:
   ` .\scripts\configure-local-database.ps1 `
   This generates private random credentials in ignored local-data/config. It does
   not connect to PostgreSQL or change any database.
3. Open pgAdmin, connect to your existing local server as its administrator, and
   open Query Tool on the postgres database.
4. Open and execute **database/bootstrap/00_create_roles.sql**.
5. Open and execute **local-data/config/set-role-passwords.sql**. This is private:
   do not commit, send, or copy its passwords into documentation.
6. Open **database/bootstrap/01_create_database.sql**. Enable Query Tool
   auto-commit and execute CREATE DATABASE separately from the remaining GRANT
   statements. CREATE DATABASE cannot run in a transaction. Run it once.
7. Refresh Databases in pgAdmin. You should see whatsapp_connect_ai.
8. Back in the project terminal run:
   ` .\scripts\start-backend.ps1 -Database `
   Java connects with the new roles and Flyway applies V1 through V8 automatically.
   A later start validates migration checksums and applies only new migrations.
9. Visit http://localhost:8081/actuator/health. Expect UP. Inspect the new database:
   identity has Java credentials/session tables; public has 40 domain tables (including workspace channels and Meta app/webhook tables) and
   Flyway history. There is no login UI at CP02; HTTP APIs remain protected.

If the generated configuration already exists, keep it. The generator deliberately
refuses to overwrite credentials. If your PostgreSQL port differs from 5432, edit
only WC_DB_URL inside local-data/config/database.json. Its database name must stay
whatsapp_connect_ai. Do not use the old database or its application credentials.

The owner credential is used for migrations only; auth, app and worker use separate
connection pools. Worker bypasses RLS for future background tasks and therefore
requires explicit account predicates in every future worker repository.

## The main SQL file

**database/schema.sql** is the complete current schema, including identity,
domain tables, functions, triggers, RLS, indexes and grants. It is generated from
the numbered migrations. It contains no passwords or old customer data.

For normal setup use the steps above: **do not manually run schema.sql as well**.
The master file supports review and fresh manual installations. It refuses to run
on an already initialized database or on the old database. A manual installation
must run as wc_owner inside a newly bootstrapped database. Because this bypasses
Flyway history, it requires an explicit, reviewed Flyway baseline at version 8
before Java starts. Automatic baseline-on-migrate is disabled. Prefer normal setup.

For every future SQL structure change:

1. Add a new immutable numbered Flyway migration (V9 next after channel bots).
2. Run ` .\scripts\sync-schema.ps1 `.
3. Run ` .\scripts\sync-schema.ps1 -Check ` and ` .\scripts\maven.ps1 verify `.
4. Include the migration and updated database/schema.sql in the same reviewed change.

Never edit an already applied migration or replay the master file to upgrade an
existing database. Flyway supplies incremental updates. Back up real databases
before deploying later migrations.

## Automated verification

Run ` .\scripts\maven.ps1 verify `. The helper starts a separate, local-only
test PostgreSQL cluster at 127.0.0.1:55432 under .cache/cp02-postgres-test.
It discovers installed PostgreSQL through the Windows registry; alternatively set
WC_PG_BIN to your PostgreSQL bin directory. It does not use the server on 5432.
Tests create randomly named empty databases and drop only those databases.

Tests cover schema/master synchronization, fresh migration, repeat migration,
rollback, account RLS, membership permissions, transaction-local identity,
connection pool reuse, database-role separation and JDBC session persistence.
The original health/security HTTP checks remain included.

Test credentials and logs are ignored under .cache. Tests are sequential; do not
run multiple verification processes at once because the isolated test roles are
shared. To stop the test server after verification, use your PostgreSQL pg_ctl:
` pg_ctl -D "D:\whatsapp-connect-ai\.cache\cp02-postgres-test" -m fast -w stop `.

## Checkpoint boundary

CP02 supplies database infrastructure and empty tables. Authentication endpoints,
password hashing/login flows, frontend, dashboard and WhatsApp behavior migrate
in later checkpoints. A table existing does not mean its Java module is migrated.

CP07 adds V4__workspace_channels.sql: multiple provider-neutral channels per account,
WhatsApp config per channel, and explicit channel routing on conversations/broadcasts.
Existing installs receive V4 through normal Java startup; do not rerun schema.sql.
See docs/checkpoints/CP07_CHANNELS.md for the model and verification.

Manual channel setup adds V5 health metadata, revision checks and Meta app binding.
See docs/MANUAL_WHATSAPP_CHANNEL_SETUP.md. Table counts are unchanged by V5.

V6 adds workspace-owned encrypted Meta app configuration, a safe metadata view,
reported business display name and a durable signed webhook inbox. Normal Java
startup upgrades incrementally; do not replay schema.sql. Public table count after
V6 is41 including Flyway history; identity5. See docs/META_TEST_NUMBER_SETUP.md.

## Basic flow drafts (V7)
V7 adds flows.revision and a workspace/updated index; existing flows/flow_nodes and RLS are reused. Table counts stay identity5/public41 including Flyway. Master schema is generated through V7; manual adoption must baseline at8. Existing installations let Java apply V7 incrementally. Next migration V9.

## Channel bots (V8)
See backend/src/main/resources/db/migration/V8__channel_bots_and_delivery_queue.sql. V8 adds tenant-checked flow_channels, inbound message dedup and bot_deliveries, plus safe number metadata view and activation timestamp. Existing active definitions become drafts for explicit number assignment; historical pending webhook receipts are marked processed without deleting payloads. Counts: identity5/public44 including Flyway. SQL master is current through V8. Java applies this once on startup; do not manually replay it or the master. Next migration V9.

## Automation media and contact fields (V9)
V9 adds contacts.first_name/last_name/country, stable custom field IDs/descriptions, tenant-safe custom-value foreign keys, and automation_media metadata. Uses the existing contacts/custom_fields/contact_custom_values tables. Java/Flyway upgrades once at startup; do not replay database/schema.sql. The synchronized master now includes V1–V9. Fresh table counts after startup: identity 5, public 45 including Flyway history (44 domain tables). Next migration is V10.

SQL: backend/src/main/resources/db/migration/V9__automation_media_and_contact_fields.sql. Existing local data is retained. The new database is backed up before applying V9.

## Link button (V10)
V10__automation_link_button.sql extends flow_nodes_node_type_check to accept send_link_button, retaining existing node types. Configuration stays in node JSON; table counts remain identity5/public45 including Flyway history. The master schema includes V1–V10; fresh manual adoption must baseline at10. Existing installations use automatic Flyway startup migration, never replay schema.sql. Next migration is V11.

## Ask a question (V11)
V11__automation_questions.sql adds bot_runs and nullable bot_deliveries.run_id with composite account foreign keys, RLS read policy and worker-only writes. One live run per account/channel/recipient. Existing data retained. Counts after startup: identity5/public46 including Flyway history (45 domain tables). Master includes V1–V11; fresh manual adoption baseline11. Existing installs let Flyway upgrade once. Never replay schema.sql. Next migration V12.

## Ask with buttons (V12)
V12__automation_reply_buttons.sql adds bot_button_prompts for durable, single-use accepted button paths, including carry-on prompts after run completion. Composite account FKs, RLS read policy, worker-only writes, provider-message uniqueness and recipient/expiry indexes apply. Existing rows retained. Master includes V1–V12; fresh manual adoption baseline12. After startup: identity5/public47 including Flyway history (46 domain tables). Existing installs let Flyway upgrade once after backup; do not replay schema.sql. Next migration V13.

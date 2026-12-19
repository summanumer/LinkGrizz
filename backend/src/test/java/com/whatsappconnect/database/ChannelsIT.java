package com.whatsappconnect.database;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real PostgreSQL contracts; synthetic data only, never the user's database. */
class ChannelsIT {
    static PostgresFixture fixture;

    @BeforeAll static void prepare() throws Exception {
        fixture = new PostgresFixture();
        migrate(fixture, null).migrate();
    }
    @AfterAll static void cleanup() throws Exception { if (fixture != null) fixture.close(); }

    @Test void workspaceSupportsTwoNumbersAndSameContactOnSeparateChannels() throws Exception {
        UUID user = user(), account = fixture.account(user);
        try (var db = fixture.as(user)) {
            UUID a = channel(db, account, "whatsapp"), b = channel(db, account, "whatsapp");
            config(db, user, account, a, "phone-" + a);
            config(db, user, account, b, "phone-" + b);
            UUID contact = contact(db, user, account);
            UUID first = conversation(db, user, account, a, contact);
            UUID second = conversation(db, user, account, b, contact);
            assertThat(first).isNotEqualTo(second);
            execute(db, "INSERT INTO public.messages(conversation_id,sender_type,content_text) VALUES(?,'customer','hello')", first);
            assertThat(count(db, "SELECT count(*) FROM public.whatsapp_config WHERE account_id=?", account)).isEqualTo(2);
            assertThat(count(db, "SELECT count(*) FROM public.conversations WHERE account_id=?", account)).isEqualTo(2);
            assertThatThrownBy(() -> conversation(db, user, account, a, contact)).isInstanceOf(SQLException.class)
                .satisfies(error -> assertThat(((SQLException) error).getSQLState()).isEqualTo("23505"));
            db.rollback();
        }
    }

    @Test void referencesMustMatchWorkspaceProviderAndKnownChannel() throws Exception {
        UUID a = user(), b = user(), aa = fixture.account(a), ab = fixture.account(b);
        UUID ca, cb, foreignContact;
        try (var db = fixture.as(a)) { ca = channel(db, aa, "whatsapp"); db.commit(); }
        try (var db = fixture.as(b)) { cb = channel(db, ab, "whatsapp"); foreignContact = contact(db, b, ab); db.commit(); }
        try (var db = fixture.as(a)) {
            expectSql(db, "23503", () -> config(db, a, aa, cb, "foreign"));
            UUID other = channel(db, aa, "instagram");
            expectSql(db, "23503", () -> config(db, a, aa, other, "wrong-provider"));
            UUID contact = contact(db, a, aa);
            expectSql(db, "23503", () -> conversation(db, a, aa, cb, contact));
            expectSql(db, "23503", () -> conversation(db, a, aa, ca, foreignContact));
            expectSql(db, "23503", () -> broadcast(db, a, aa, cb));
            expectSql(db, "23502", () -> conversation(db, a, aa, null, contact));
            expectSql(db, "23502", () -> broadcast(db, a, aa, null));
            expectSql(db, "23503", () -> config(db, a, aa, UUID.randomUUID(), "missing"));
            db.rollback();
        }
    }

    @Test void numberCannotBeClaimedByAnotherChannelOrWorkspace() throws Exception {
        UUID a = user(), b = user(), aa = fixture.account(a), ab = fixture.account(b);
        String phone = "unique-" + UUID.randomUUID();
        try (var db = fixture.as(a)) { config(db, a, aa, channel(db, aa, "whatsapp"), phone); db.commit(); }
        try (var db = fixture.as(b)) {
            UUID channel = channel(db, ab, "whatsapp");
            expectSql(db, "23505", () -> config(db, b, ab, channel, phone));
            db.rollback();
        }
    }

    @Test void workspaceIsolationAndCredentialPrivilegesAreEnforcedByDatabase() throws Exception {
        UUID owner = user(), outsider = user(), account = fixture.account(owner);
        UUID id;
        try (var db = fixture.as(owner)) {
            id = channel(db, account, "whatsapp"); config(db, owner, account, id, "secret-" + id); db.commit();
        }
        try (var db = fixture.as(outsider)) {
            assertThat(count(db, "SELECT count(*) FROM public.channels WHERE id=?", id)).isZero();
            assertThat(count(db, "SELECT count(*) FROM public.whatsapp_config WHERE channel_id=?", id)).isZero();
            assertThat(execute(db, "UPDATE public.channels SET name='forged' WHERE id=?", id)).isZero();
            assertThat(execute(db, "DELETE FROM public.channels WHERE id=?", id)).isZero();
            expectSql(db, "42501", () -> channel(db, account, "whatsapp"));
            db.rollback();
        }
        for (String role : new String[]{"agent", "viewer"}) {
            try (var db = fixture.connect("wc_owner")) { execute(db, "UPDATE public.profiles SET account_role=?::public.account_role_enum WHERE user_id=?", role, owner); }
            try (var db = fixture.as(owner)) {
                assertThat(count(db, "SELECT count(*) FROM public.channels WHERE id=?", id)).isEqualTo(1);
                assertThat(count(db, "SELECT count(*) FROM public.whatsapp_config WHERE channel_id=?", id)).isZero();
                assertThat(execute(db, "UPDATE public.channels SET enabled=false WHERE id=?", id)).isZero();
                assertThat(execute(db, "UPDATE public.whatsapp_config SET access_token='forged' WHERE channel_id=?", id)).isZero();
                expectSql(db, "42501", () -> channel(db, account, "whatsapp"));
                db.rollback();
            }
        }
        try (var db = fixture.connect("wc_auth"); var statement = db.createStatement()) {
            assertThatThrownBy(() -> statement.executeQuery("SELECT * FROM public.channels")).isInstanceOf(SQLException.class);
        }
        try (var db = fixture.connect("wc_worker")) {
            assertThat(count(db, "SELECT count(*) FROM public.channels WHERE account_id=?", account)).isEqualTo(1);
        }
    }

    @Test void channelDeletionPreservesHistoryAndEmptyChannelCascadesOnlyItsConfig() throws Exception {
        UUID user = user(), account = fixture.account(user);
        try (var db = fixture.as(user)) {
            UUID used = channel(db, account, "whatsapp");
            config(db, user, account, used, "used-" + used);
            conversation(db, user, account, used, contact(db, user, account));
            expectSql(db, "23503", () -> execute(db, "DELETE FROM public.channels WHERE id=?", used));
            UUID campaign = channel(db, account, "whatsapp"); broadcast(db, user, account, campaign);
            expectSql(db, "23503", () -> execute(db, "DELETE FROM public.channels WHERE id=?", campaign));
            assertThat(execute(db, "UPDATE public.channels SET enabled=false WHERE id=?", used)).isEqualTo(1);
            UUID empty = channel(db, account, "whatsapp"); config(db, user, account, empty, "empty-" + empty);
            assertThat(execute(db, "DELETE FROM public.channels WHERE id=?", empty)).isEqualTo(1);
            assertThat(count(db, "SELECT count(*) FROM public.whatsapp_config WHERE channel_id=?", empty)).isZero();
            assertThat(count(db, "SELECT count(*) FROM public.whatsapp_config WHERE channel_id=?", used)).isEqualTo(1);
            db.rollback();
        }
    }

    @Test void maintenanceCannotMergeThreadsAcrossChannels() throws Exception {
        UUID user = user(), account = fixture.account(user);
        UUID a, b;
        try (var db = fixture.as(user)) {
            UUID ca = channel(db, account, "whatsapp"), cb = channel(db, account, "whatsapp");
            UUID contact = contact(db, user, account);
            a = conversation(db, user, account, ca, contact);
            b = conversation(db, user, account, cb, contact);
            db.commit();
        }
        try (var db = fixture.connect("wc_worker")) {
            assertThat(count(db, "SELECT public.merge_duplicate_conversations()")).isZero();
            assertThat(count(db, "SELECT count(*) FROM public.conversations WHERE id IN (?,?)", a, b)).isEqualTo(2);
        }
    }

    @Test void broadcastHelperRequiresChannelAndPreservesRecipientOwnership() throws Exception {
        UUID user = user(), other = user(), account = fixture.account(user), foreign = fixture.account(other);
        UUID channel, contact, foreignContact;
        try (var db = fixture.as(user)) { channel = channel(db, account, "whatsapp"); contact = contact(db, user, account); db.commit(); }
        try (var db = fixture.as(other)) { foreignContact = contact(db, other, foreign); db.commit(); }
        try (var db = fixture.connect("wc_worker")) {
            db.setAutoCommit(false);
            String call = "SELECT count(*) FROM public.create_broadcast_with_recipients(?,?,?,'Campaign','hello_world','en_US',1,ARRAY[?]::uuid[],ARRAY['{}']::jsonb[])";
            assertThat(count(db, call, account, user, channel, contact)).isEqualTo(1);
            assertThat(count(db, "SELECT count(*) FROM public.broadcasts WHERE account_id=? AND channel_id=?", account, channel)).isEqualTo(1);
            expectSql(db, "23503", () -> count(db, call, account, user, channel, foreignContact));
            assertThat(count(db, "SELECT count(*) FROM public.broadcasts WHERE account_id=?", account)).isEqualTo(1);
            assertThat(count(db, "SELECT count(*) FROM pg_proc WHERE oid=to_regprocedure('public.create_broadcast_with_recipients(uuid,uuid,text,text,text,integer,uuid[],jsonb[])')")).isZero();
            db.rollback();
        }
    }

    @Test void invitationCannotDeleteAWorkspaceContainingOnlyAChannel() throws Exception {
        UUID invitee = user(), inviter = user(), oldAccount = fixture.account(invitee), destination = fixture.account(inviter);
        String tokenHash = UUID.randomUUID().toString();
        try (var db = fixture.as(invitee)) { channel(db, oldAccount, "instagram"); db.commit(); }
        try (var db = fixture.connect("wc_owner")) {
            execute(db, "INSERT INTO public.account_invitations(account_id,created_by_user_id,token_hash,role,expires_at) VALUES(?,?,?,'agent',now()+interval '1 day')", destination, inviter, tokenHash);
        }
        try (var db = fixture.as(invitee)) {
            expectSql(db, "23505", () -> count(db, "SELECT count(public.redeem_invitation(?))", tokenHash));
            db.rollback();
        }
        assertThat(fixture.account(invitee)).isEqualTo(oldAccount);
    }

    private static Flyway migrate(PostgresFixture fixture, String target) {
        var config = Flyway.configure().dataSource(fixture.url, "wc_owner", fixture.password).locations("classpath:db/migration");
        if (target != null) config.target(target);
        return config.load();
    }
    private static UUID user() throws SQLException { return fixture.user(UUID.randomUUID() + "@channels.invalid"); }
    private static UUID channel(Connection db, UUID account, String type) throws SQLException {
        UUID id = UUID.randomUUID();
        execute(db, "INSERT INTO public.channels(id,account_id,channel_type,name) VALUES(?,?,?,'Test channel')", id, account, type);
        return id;
    }
    private static void config(Connection db, UUID user, UUID account, UUID channel, String phone) throws SQLException {
        execute(db, "INSERT INTO public.whatsapp_config(user_id,account_id,channel_id,phone_number_id,access_token) VALUES(?,?,?,?,'fake-encrypted')", user, account, channel, phone);
    }
    private static UUID contact(Connection db, UUID user, UUID account) throws SQLException {
        UUID id = UUID.randomUUID();
        execute(db, "INSERT INTO public.contacts(id,user_id,account_id,phone) VALUES(?,?,?,?)", id, user, account, id.toString());
        return id;
    }
    private static UUID conversation(Connection db, UUID user, UUID account, UUID channel, UUID contact) throws SQLException {
        UUID id = UUID.randomUUID();
        execute(db, "INSERT INTO public.conversations(id,user_id,account_id,channel_id,contact_id) VALUES(?,?,?,?,?)", id, user, account, channel, contact);
        return id;
    }
    private static void broadcast(Connection db, UUID user, UUID account, UUID channel) throws SQLException {
        execute(db, "INSERT INTO public.broadcasts(user_id,account_id,channel_id,name,template_name) VALUES(?,?,?,'Test broadcast','hello_world')", user, account, channel);
    }
    private static int execute(Connection db, String sql, Object... args) throws SQLException {
        try (var statement = db.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            return statement.executeUpdate();
        }
    }
    private static long count(Connection db, String sql, Object... args) throws SQLException {
        try (var statement = db.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            try (var rows = statement.executeQuery()) { rows.next(); return rows.getLong(1); }
        }
    }
    @FunctionalInterface private interface SqlAction { void run() throws SQLException; }
    private static void expectSql(Connection db, String state, SqlAction action) throws SQLException {
        var savepoint = db.setSavepoint();
        assertThatThrownBy(action::run).isInstanceOf(SQLException.class)
            .satisfies(error -> assertThat(((SQLException) error).getSQLState()).isEqualTo(state));
        db.rollback(savepoint);
        db.releaseSavepoint(savepoint);
    }
}

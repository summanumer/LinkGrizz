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

class ChannelsUpgradeIT {
    @Test void upgradePreservesConfigMessagesBroadcastsAndNoConfigHistory() throws Exception {
        try (var old = new PostgresFixture()) {
            migrate(old, "3").migrate();
            UUID configured = old.user(UUID.randomUUID() + "@upgrade.invalid"), legacy = old.user(UUID.randomUUID() + "@legacy.invalid");
            UUID empty = old.user(UUID.randomUUID() + "@empty.invalid");
            UUID aa = old.account(configured), ab = old.account(legacy), ac = old.account(empty);
            UUID configId = UUID.randomUUID(), convId = UUID.randomUUID(), msgId = UUID.randomUUID();
            try (var db = old.connect("wc_owner")) {
                execute(db, "INSERT INTO public.whatsapp_config(id,user_id,account_id,phone_number_id,waba_id,access_token,verify_token,status,registered_at,subscribed_apps_at,mirror_inbound_media) VALUES(?,?,?,'test-phone','test-waba','fake-encrypted-token','fake-encrypted-verify','connected',now(),now(),false)", configId, configured, aa);
                UUID contactA = contact(db, configured, aa), contactB = contact(db, legacy, ab);
                execute(db, "INSERT INTO public.conversations(id,user_id,account_id,contact_id) VALUES(?,?,?,?)", convId, configured, aa, contactA);
                execute(db, "INSERT INTO public.conversations(user_id,account_id,contact_id) VALUES(?,?,?)", legacy, ab, contactB);
                execute(db, "INSERT INTO public.messages(id,conversation_id,sender_type,content_text) VALUES(?,?,'customer','retain me')", msgId, convId);
                execute(db, "INSERT INTO public.broadcasts(user_id,account_id,name,template_name) VALUES(?,?,'existing','hello_world'),(?,?,'legacy','hello_world')", configured, aa, legacy, ab);
            }
            var upgrade = migrate(old, null);
            assertThat(upgrade.migrate().migrationsExecuted).isEqualTo(10);
            assertThat(upgrade.migrate().migrationsExecuted).isZero();
            assertThat(upgrade.validateWithResult().validationSuccessful).isTrue();
            try (var db = old.connect("wc_owner")) {
                assertThat(count(db, "SELECT count(*) FROM public.whatsapp_config WHERE id=? AND channel_id=id AND access_token='fake-encrypted-token' AND verify_token='fake-encrypted-verify' AND status='connected' AND registered_at IS NOT NULL AND subscribed_apps_at IS NOT NULL AND mirror_inbound_media=false", configId)).isEqualTo(1);
                assertThat(count(db, "SELECT count(*) FROM public.conversations WHERE id=? AND channel_id=?", convId, configId)).isEqualTo(1);
                assertThat(count(db, "SELECT count(*) FROM public.messages WHERE id=? AND content_text='retain me'", msgId)).isEqualTo(1);
                assertThat(count(db, "SELECT count(*) FROM public.channels WHERE account_id=? AND enabled=false", ab)).isEqualTo(1);
                assertThat(count(db, "SELECT count(*) FROM public.channels WHERE account_id=?", ac)).isZero();
                assertThat(count(db, "SELECT count(*) FROM public.broadcasts b JOIN public.channels c ON (b.account_id,b.channel_id)=(c.account_id,c.id)")).isEqualTo(2);
            }
        }
    }

    private static Flyway migrate(PostgresFixture fixture, String target) {
        var config = Flyway.configure().dataSource(fixture.url, "wc_owner", fixture.password).locations("classpath:db/migration");
        if (target != null) config.target(target);
        return config.load();
    }
    private static UUID contact(Connection db, UUID user, UUID account) throws SQLException {
        UUID id = UUID.randomUUID();
        execute(db, "INSERT INTO public.contacts(id,user_id,account_id,phone) VALUES(?,?,?,?)", id, user, account, id.toString());
        return id;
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
}

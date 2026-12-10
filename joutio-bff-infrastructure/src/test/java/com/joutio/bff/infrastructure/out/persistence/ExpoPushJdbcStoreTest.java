package com.joutio.bff.infrastructure.out.persistence;

import com.joutio.bff.application.ExpoPushStore;
import com.joutio.notification.domain.event.NotificationEvent.NotificationCreatedEvent;
import com.joutio.notification.domain.model.NotificationType;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.support.TransactionTemplate;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.assertThat;

/** Base PostgreSQL jetable uniquement ; aucun accès à la configuration applicative. */
@EnabledIfEnvironmentVariable(named="JOUTIO_EXPO_TEST_DB_URL", matches=".+")
class ExpoPushJdbcStoreTest {
    static DriverManagerDataSource admin;
    static String schema;
    static JdbcTemplate jdbc;
    static ExpoPushJdbcStore store;
    static TransactionTemplate tx;
    @BeforeAll static void setup() {
        String url=System.getenv("JOUTIO_EXPO_TEST_DB_URL");
        admin=new DriverManagerDataSource(url,"postgres","expo-test-only");
        schema="expo_test_"+UUID.randomUUID().toString().replace("-", "");
        new JdbcTemplate(admin).execute("CREATE SCHEMA "+schema);
        var source=new DriverManagerDataSource(url+(url.contains("?")?"&":"?")+"currentSchema="+schema,"postgres","expo-test-only");
        new ResourceDatabasePopulator(new ByteArrayResource(isolatedSchema().getBytes(StandardCharsets.UTF_8))).execute(source);
        jdbc=new JdbcTemplate(source); store=new ExpoPushJdbcStore(jdbc); tx=new TransactionTemplate(new DataSourceTransactionManager(source));
    }
    /** Le V1 (pg_dump) qualifie tout par {@code public} et vide le search_path : on le rejoue dans le schéma de test. */
    static String isolatedSchema() {
        try {
            return new ClassPathResource("db/migration/bff/V1__init_bff.sql").getContentAsString(StandardCharsets.UTF_8)
                    .replace("SELECT pg_catalog.set_config('search_path', '', false);", "")
                    .replace("public.", "");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
    @AfterAll static void cleanup() { if (schema!=null) new JdbcTemplate(admin).execute("DROP SCHEMA "+schema+" CASCADE"); }
    @BeforeEach void reset() { jdbc.execute("TRUNCATE expo_push_subscription,expo_push_delivery"); }
    void register(String user,String installation,String token) {
        tx.executeWithoutResult(status -> store.register(user,installation,token,ExpoPushStore.Platform.ANDROID));
    }
    NotificationCreatedEvent event(String id,String gameId,Instant createdAt) {
        return new NotificationCreatedEvent(
                new com.joutio.notification.domain.identifier.NotificationIdentifier(id),
                new com.joutio.notification.domain.identifier.PlayerIdentifier("user"),
                NotificationType.CHALLENGE_RECEIVED,
                null,
                new com.joutio.notification.domain.identifier.NotificationSourceIdentifier("source"),
                null,
                gameId == null ? null : new com.joutio.notification.domain.identifier.GameIdentifier(gameId),
                null,
                Instant.now().plusSeconds(3600),
                createdAt);
    }
    @Test void replay_and_multiple_devices_create_one_delivery_per_device() {
        register("user","a","token-a"); register("user","b","token-b");
        var e=event("n",null,Instant.now()); store.enqueue(e); store.enqueue(e);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM expo_push_delivery",Integer.class)).isEqualTo(2);
    }
    @Test void historical_events_are_not_enqueued() {
        register("user","a","token-a");
        store.enqueue(event("old",null,Instant.now().minusSeconds(60)));
        assertThat(store.claim(Instant.now())).isEmpty();
    }
    @Test void wrong_owner_cannot_unsubscribe_and_reassignment_invalidates_pending_work() {
        register("user","a","token-a"); store.unregister("other","a");
        store.enqueue(event("n",null,Instant.now()));
        var delivery=store.claim(Instant.now()).orElseThrow(); assertThat(store.eligible(delivery)).isTrue();
        register("other","a","token-a"); assertThat(store.eligible(delivery)).isFalse();
        register("user","b","token-a");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM expo_push_subscription",Integer.class)).isEqualTo(1);
    }
    @Test void token_rotation_cancels_pending_deliveries() {
        register("user","a","token-a"); store.enqueue(event("n","game",Instant.now()));
        var d=store.claim(Instant.now()).orElseThrow();
        register("user","a","token-b"); assertThat(store.eligible(d)).isFalse();
    }
    @Test void claims_are_exclusive_across_workers_and_recover_after_lease() throws Exception {
        register("user","a","token-a"); store.enqueue(event("n",null,Instant.now()));
        try (var workers=Executors.newFixedThreadPool(2)) {
            var tasks=workers.<java.util.Optional<ExpoPushStore.Delivery>>invokeAll(java.util.List.of(() -> store.claim(Instant.now()), () -> store.claim(Instant.now())));
            long claimed=0;
            for (var task: tasks) if (task.get().isPresent()) claimed++;
            assertThat(claimed).isEqualTo(1);
        }
        assertThat(store.claim(Instant.now().plusSeconds(61))).isPresent();
    }
    @Test void tickets_cancellations_and_cleanup_are_persisted() {
        register("user","a","token-a"); store.enqueue(event("n",null,Instant.now()));
        var d=store.claim(Instant.now()).orElseThrow();
        store.ticket(d.id(),"ticket",Instant.now().minusSeconds(1));
        assertThat(store.claim(Instant.now()).orElseThrow().ticket()).isEqualTo("ticket");
        store.finish(d.id()); assertThat(store.claim(Instant.now().plusSeconds(120))).isEmpty();
        store.enqueue(event("cancel",null,Instant.now())); store.cancel("cancel");
        assertThat(store.claim(Instant.now())).isEmpty();
        store.deleteUser("user");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM expo_push_delivery",Integer.class)).isZero();
    }
}

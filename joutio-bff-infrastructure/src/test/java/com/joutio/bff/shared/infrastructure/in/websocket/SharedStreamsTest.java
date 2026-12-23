package com.joutio.bff.shared.infrastructure.in.websocket;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import reactor.core.Disposable;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Un flux par clé, ouvert au premier abonné, fermé après le dernier ; un retour pendant le délai le garde ouvert. */
class SharedStreamsTest {

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final ConcurrentHashMap<String, AtomicInteger> opened = new ConcurrentHashMap<>();
    private final AtomicInteger closed = new AtomicInteger();

    @AfterEach
    void tearDown() {
        scheduler.shutdownNow();
    }

    @Test
    void subscribers_of_a_key_share_one_stream_closed_by_the_last() {
        SharedStreams<String> streams = streams(Duration.ZERO);

        streams.acquire("a");
        streams.acquire("a");
        streams.acquire("b");
        streams.release("a");

        assertThat(opened.get("a")).hasValue(1);
        assertThat(closed).hasValue(0);
        streams.release("a");
        assertThat(closed).hasValue(1);
        assertThat(streams.open()).isEqualTo(1);
    }

    @Test
    void a_return_within_the_linger_keeps_the_stream_and_the_last_departure_closes_it_later() {
        SharedStreams<String> streams = streams(Duration.ofMillis(200));

        streams.acquire("a");
        streams.release("a");
        streams.acquire("a");
        assertThat(opened.get("a")).hasValue(1);

        streams.release("a");
        assertThat(closed).hasValue(0);
        await().atMost(Duration.ofSeconds(2)).untilAsserted(() -> assertThat(closed).hasValue(1));
        assertThat(streams.open()).isZero();
    }

    @Test
    void closing_all_closes_every_stream() {
        SharedStreams<String> streams = streams(Duration.ofMinutes(1));
        streams.acquire("a");
        streams.acquire("b");

        streams.closeAll();

        assertThat(closed).hasValue(2);
        assertThat(streams.open()).isZero();
    }

    private SharedStreams<String> streams(Duration linger) {
        return new SharedStreams<>(key -> {
            opened.computeIfAbsent(key, _ -> new AtomicInteger()).incrementAndGet();
            return (Disposable) closed::incrementAndGet;
        }, linger, scheduler);
    }
}

package com.joutio.bff.infrastructure.in.websocket;

import com.joutio.bff.application.query.AggregateStream;
import com.joutio.bff.application.query.TestQueries;
import com.joutio.bff.application.query.TestQueries.GetMatchEventsQuery;
import com.joutio.bff.application.query.TestQueries.GetScoreQuery;
import com.joutio.bff.application.query.TestQueries.MatchStream;
import com.joutio.bff.application.query.TestQueries.ScoreEventResponse.PointsScored;
import com.joutio.bff.application.query.TestQueries.ScoreResponse;
import com.joutio.bff.application.query.QueryEvent;
import com.joutio.bff.application.query.QueryValue;
import com.joutio.bff.application.query.Queries;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.DefaultSubscriptionQueryResult;
import org.axonframework.queryhandling.QueryExecutionException;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuerySubscriptionsTest {

    private static final String SCORE = "/topic/queries/score/u1";
    private static final String MATCH = "/topic/matches/m1";
    private static final String SLOW = "/topic/slow/m1";
    private static final Instant AT = Instant.parse("2026-11-26T10:00:00Z");

    private final List<Pod> pods = new ArrayList<>();

    @AfterEach
    void tearDown() {
        pods.forEach(pod -> pod.subscriptions.shutdown());
    }

    @Test
    void two_sessions_on_two_pods_open_one_subscription_per_pod_and_close_on_last_departure() {
        Pod first = pod();
        Pod second = pod();

        first.subscriptions.subscribed("s1", "sub-1", SCORE);
        first.subscriptions.subscribed("s2", "sub-1", SCORE);
        second.subscriptions.subscribed("s3", "sub-1", SCORE);
        second.subscriptions.subscribed("s4", "sub-7", SCORE);

        assertThat(first.openings).hasSize(1);
        assertThat(second.openings).hasSize(1);
        assertThat(first.openings.getFirst().query).isEqualTo(new GetScoreQuery("u1"));

        first.subscriptions.unsubscribed("s1", "sub-1");
        second.subscriptions.disconnected("s3");
        assertThat(first.openings.getFirst().cancelled).isFalse();
        assertThat(second.openings.getFirst().cancelled).isFalse();

        first.subscriptions.disconnected("s2");
        second.subscriptions.unsubscribed("s4", "sub-7");
        assertThat(first.openings.getFirst().cancelled).isTrue();
        assertThat(second.openings.getFirst().cancelled).isTrue();
        assertThat(first.subscriptions.openRelays()).isZero();
        assertThat(second.subscriptions.openRelays()).isZero();
    }

    @Test
    void a_new_subscriber_after_the_last_departure_reopens() {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        pod.subscriptions.unsubscribed("s1", "sub-1");
        pod.subscriptions.subscribed("s1", "sub-2", SCORE);

        assertThat(pod.openings).hasSize(2);
        assertThat(pod.openings.getFirst().cancelled).isTrue();
        assertThat(pod.openings.getLast().cancelled).isFalse();
    }

    @Test
    void other_destinations_open_nothing() {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", "/topic/games/g1");
        pod.subscriptions.subscribed("s1", "sub-2", "/topic/queries/unknown/u1");

        assertThat(pod.openings).isEmpty();
    }

    @Test
    void broadcasts_the_initial_value_then_only_newer_events() {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        Opening opening = pod.openings.getFirst();

        opening.initial(new ScoreResponse("u1", 100, 5));
        opening.update(scored(5, 10));
        opening.update(scored(4, 10));
        opening.update(scored(6, 10));
        opening.update(scored(6, 10));

        assertThat(pod.broadcasts()).containsExactly(value(5, 100), event(6, 10));
    }

    @Test
    void a_late_subscriber_receives_the_value_and_the_events_since_alone_in_order() {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        Opening opening = pod.openings.getFirst();
        opening.initial(new ScoreResponse("u1", 100, 5));
        opening.update(scored(6, 10));
        opening.update(scored(9, 5));

        pod.subscriptions.subscribed("s2", "sub-3", SCORE);

        var order = inOrder(pod.sender);
        order.verify(pod.sender).sendTo("s2", "sub-3", SCORE, value(5, 100));
        order.verify(pod.sender).sendTo("s2", "sub-3", SCORE, event(6, 10));
        order.verify(pod.sender).sendTo("s2", "sub-3", SCORE, event(9, 5));
        assertThat(pod.broadcasts()).hasSize(3);
    }

    @Test
    @SuppressWarnings("unchecked")
    void the_replay_is_bounded_by_a_fresh_read_of_the_value() {
        Pod pod = pod();
        CompletableFuture<Object> fresh = new CompletableFuture<>();
        when(pod.gateway.query(eq(new GetScoreQuery("u1")), any(ResponseType.class))).thenReturn(fresh);
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        Opening opening = pod.openings.getFirst();
        opening.initial(new ScoreResponse("u1", 0, 0));
        for (int sequence = 1; sequence <= QuerySubscriptions.MAX_REPLAY; sequence++) {
            opening.update(scored(sequence, 1));
        }

        fresh.complete(new ScoreResponse("u1", QuerySubscriptions.MAX_REPLAY, QuerySubscriptions.MAX_REPLAY));
        pod.subscriptions.subscribed("s2", "sub-1", SCORE);

        verify(pod.sender).sendTo("s2", "sub-1", SCORE,
                value(QuerySubscriptions.MAX_REPLAY, QuerySubscriptions.MAX_REPLAY));
        assertThat(mockingDetails(pod.sender).getInvocations().stream()
                .filter(invocation -> invocation.getMethod().getName().equals("sendTo"))).hasSize(1);
    }

    @Test
    void a_query_left_by_everyone_lingers_before_closing() {
        Pod pod = new Pod(Duration.ofMillis(100));
        pods.add(pod);
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        pod.openings.getFirst().initial(new ScoreResponse("u1", 100, 5));
        pod.subscriptions.unsubscribed("s1", "sub-1");

        pod.subscriptions.subscribed("s1", "sub-2", SCORE);
        assertThat(pod.openings).hasSize(1);
        assertThat(pod.openings.getFirst().cancelled).isFalse();
        verify(pod.sender).sendTo("s1", "sub-2", SCORE, value(5, 100));

        pod.subscriptions.unsubscribed("s1", "sub-2");
        await(() -> pod.openings.getFirst().cancelled);
        assertThat(pod.subscriptions.openRelays()).isZero();
    }

    @Test
    void a_subscriber_joining_while_the_query_opens_waits_for_the_initial_broadcast() {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        pod.subscriptions.subscribed("s2", "sub-1", SCORE);

        verify(pod.sender, never()).sendTo(anyString(), anyString(), anyString(), any());
        pod.openings.getFirst().initial(new ScoreResponse("u1", 100, 5));
        assertThat(pod.broadcasts()).containsExactly(value(5, 100));
    }

    @Test
    void reopens_after_losing_every_provider_and_broadcasts_what_was_missed() {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        Opening lost = pod.openings.getFirst();
        lost.initial(new ScoreResponse("u1", 100, 5));

        lost.fail(new QueryExecutionException("lost all its providers", null));
        assertThat(lost.cancelled).isTrue();
        await(() -> pod.openings.size() == 2);

        Opening reopened = pod.openings.getLast();
        reopened.initial(new ScoreResponse("u1", 140, 8));
        reopened.update(scored(7, 30));
        lost.update(scored(9, 10));

        await(() -> pod.broadcasts().size() >= 2);
        assertThat(pod.broadcasts()).containsExactly(value(5, 100), value(8, 140));
    }

    @Test
    void reopening_after_an_empty_initial_result_broadcasts_the_value_that_appeared() {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        Opening lost = pod.openings.getFirst();
        lost.initial(null);

        lost.fail(new QueryExecutionException("lost all its providers", null));
        await(() -> pod.openings.size() == 2);
        pod.openings.getLast().initial(new ScoreResponse("u1", 10, 1));

        await(() -> !pod.broadcasts().isEmpty());
        assertThat(pod.broadcasts()).containsExactly(value(1, 10));
    }

    @Test
    void an_aggregate_stream_fills_the_gap_with_the_missed_events() {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", MATCH);
        Opening lost = pod.openings.getFirst();
        lost.initial(List.of(event(0, "Created"), event(1, "Started")));
        lost.update(event(2, "RoundStarted"));

        lost.fail(new QueryExecutionException("lost all its providers", null));
        await(() -> pod.openings.size() == 2);
        pod.openings.getLast().initial(List.of(event(0, "Created"), event(1, "Started"), event(2, "RoundStarted"),
                event(3, "RoundClosed"), event(4, "Ended")));

        await(() -> pod.broadcasts().size() >= 5);
        assertThat(pod.broadcasts())
                .containsExactly("Created", "Started", "RoundStarted", "RoundClosed", "Ended");
    }

    @Test
    void a_query_completed_by_its_provider_is_not_reopened() throws InterruptedException {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        Opening opening = pod.openings.getFirst();

        opening.complete();
        Thread.sleep(50);

        assertThat(opening.cancelled).isTrue();
        assertThat(pod.openings).hasSize(1);
    }

    @Test
    void no_reopen_once_the_last_subscriber_left() throws InterruptedException {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        pod.openings.getFirst().fail(new QueryExecutionException("lost all its providers", null));
        pod.subscriptions.disconnected("s1");

        Thread.sleep(50);

        assertThat(pod.openings).hasSize(1);
        assertThat(pod.broadcasts()).isEmpty();
    }

    @Test
    void messages_prepared_out_of_order_are_sent_in_version_order_and_a_failed_one_is_skipped() {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", SLOW);
        Opening opening = pod.openings.getFirst();

        opening.initial(List.of());
        opening.update(EventEnvelope.of("m1", 0, AT, "first"));
        opening.update(EventEnvelope.of("m1", 1, AT, "second"));
        opening.update(EventEnvelope.of("m1", 2, AT, "third"));
        pod.slow.complete(1, "second");
        pod.slow.fail(2);
        assertThat(pod.broadcasts()).isEmpty();

        pod.slow.complete(0, "first");
        assertThat(pod.broadcasts()).containsExactly("first", "second");

        pod.subscriptions.subscribed("s2", "sub-1", SLOW);
        verify(pod.sender, never()).sendTo(anyString(), anyString(), anyString(), any());
    }

    private Pod pod() {
        Pod pod = new Pod();
        pods.add(pod);
        return pod;
    }

    private static QueryValue<ScoreResponse> value(long version, int points) {
        return new QueryValue<>("score", "u1", version, new ScoreResponse("u1", points, version));
    }

    private static QueryEvent event(long version, int points) {
        return new QueryEvent("score", "u1", version, "PointsScored", new PointsScored(points));
    }

    private static EventEnvelope scored(long sequence, int points) {
        return EventEnvelope.of("u1", sequence, AT, new PointsScored(points));
    }

    /** Un pod du BFF : son pont, son bus de requêtes (simulé) et ses envois STOMP. */
    private static final class Pod {

        final QueryGateway gateway = mock(QueryGateway.class);
        final QuerySender sender = mock(QuerySender.class);
        final List<Opening> openings = new CopyOnWriteArrayList<>();
        final SlowStream slow = new SlowStream();
        final QuerySubscriptions subscriptions;

        Pod() {
            this(Duration.ZERO);
        }

        @SuppressWarnings("unchecked")
        Pod(Duration linger) {
            when(gateway.subscriptionQuery(any(), any(ResponseType.class), any(ResponseType.class)))
                    .thenAnswer(invocation -> {
                        Opening opening = new Opening(invocation.getArgument(0));
                        openings.add(opening);
                        return opening.result();
                    });
            Queries queries = new Queries(List.of(TestQueries.score(), new MatchStream(), slow), gateway);
            subscriptions = new QuerySubscriptions(queries, gateway, sender, Duration.ofMillis(5),
                    Duration.ofMillis(20), linger);
        }

        List<Object> broadcasts() {
            return mockingDetails(sender).getInvocations().stream()
                    .filter(invocation -> invocation.getMethod().getName().equals("broadcast"))
                    .map(invocation -> invocation.getArgument(1))
                    .toList();
        }
    }

    /** Un {@code subscriptionQuery} ouvert par le pont, piloté par le test. */
    private static final class Opening {

        final Object query;
        final Sinks.One<Object> initial = Sinks.one();
        final Sinks.Many<Object> updates = Sinks.many().unicast().onBackpressureBuffer();
        volatile boolean cancelled;

        Opening(Object query) {
            this.query = query;
        }

        DefaultSubscriptionQueryResult<Object, Object> result() {
            return new DefaultSubscriptionQueryResult<>(initial.asMono(), updates.asFlux(), () -> {
                cancelled = true;
                return true;
            });
        }

        void initial(Object value) {
            if (value == null) {
                initial.tryEmitEmpty();
            } else {
                initial.tryEmitValue(value);
            }
        }

        void update(Object value) {
            updates.tryEmitNext(value);
        }

        void fail(Throwable failure) {
            updates.tryEmitError(failure);
        }

        void complete() {
            updates.tryEmitComplete();
        }
    }

    private static EventEnvelope event(long sequence, String type) {
        return new EventEnvelope("m1", sequence, Instant.EPOCH, type, null);
    }

    private static void await(BooleanSupplier condition) {
        long deadline = System.currentTimeMillis() + 2_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("condition not met within 2 s");
            }
            Thread.onSpinWait();
        }
    }

    /** Flux dont chaque message attend que le test le termine : préparation asynchrone dans le désordre. */
    private static final class SlowStream extends AggregateStream {

        private final Map<Long, CompletableFuture<Object>> messages = new ConcurrentHashMap<>();

        SlowStream() {
            super("/topic/slow/");
        }

        @Override
        public boolean canSubscribe(String userId, String key) {
            return true;
        }

        @Override
        public Object query(String key) {
            return new GetMatchEventsQuery(key);
        }

        @Override
        protected CompletableFuture<Object> message(String key, EventEnvelope event) {
            return future(event.sequenceNumber());
        }

        void complete(long sequence, Object message) {
            future(sequence).complete(message);
        }

        void fail(long sequence) {
            future(sequence).completeExceptionally(new IllegalStateException("profile unavailable"));
        }

        private CompletableFuture<Object> future(long sequence) {
            return messages.computeIfAbsent(sequence, _ -> new CompletableFuture<>());
        }
    }
}

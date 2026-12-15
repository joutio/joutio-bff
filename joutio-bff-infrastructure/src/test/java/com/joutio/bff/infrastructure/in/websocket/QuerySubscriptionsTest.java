package com.joutio.bff.infrastructure.in.websocket;

import com.fasterxml.jackson.databind.util.RawValue;
import com.joutio.axon.grpc.BusSerializer;
import com.joutio.bff.application.query.TestQueries;
import com.joutio.bff.application.query.TestQueries.GetScoreQuery;
import com.joutio.bff.application.query.TestQueries.ScoreResponse;
import com.joutio.bff.application.query.QueryValue;
import com.joutio.bff.application.query.Queries;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.axonframework.queryhandling.DefaultSubscriptionQueryResult;
import org.axonframework.queryhandling.GenericQueryResponseMessage;
import org.axonframework.queryhandling.GenericSubscriptionQueryUpdateMessage;
import org.axonframework.queryhandling.QueryBus;
import org.axonframework.queryhandling.QueryExecutionException;
import org.axonframework.queryhandling.QueryResponseMessage;
import org.axonframework.queryhandling.SubscriptionQueryMessage;
import org.axonframework.queryhandling.SubscriptionQueryUpdateMessage;
import org.axonframework.serialization.json.JacksonSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import reactor.core.publisher.Sinks;

import java.time.Duration;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuerySubscriptionsTest {

    private static final String SCORE = "/topic/queries/score/u1";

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
    void a_socket_disconnect_without_stomp_frame_releases_the_session_relays() {
        Pod pod = new Pod(Duration.ZERO);
        pods.add(pod);
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);

        pod.subscriptions.onSessionDisconnect(disconnectedEvent("s1"));

        assertThat(pod.openings.getFirst().cancelled).isTrue();
        assertThat(pod.subscriptions.openRelays()).isZero();
    }

    /** Le socket fermé est signalé avant une trame SUBSCRIBE encore en file dans le canal entrant. */
    @Test
    void a_subscription_handled_after_its_session_ended_opens_nothing() {
        Pod pod = new Pod(Duration.ZERO);
        pods.add(pod);
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);

        pod.subscriptions.onSessionDisconnect(disconnectedEvent("s1"));
        pod.subscriptions.subscribed("s1", "sub-2", SCORE);
        pod.subscriptions.disconnected("s1");

        assertThat(pod.openings).hasSize(1);
        assertThat(pod.subscriptions.openRelays()).isZero();
    }

    private SessionDisconnectEvent disconnectedEvent(String session) {
        SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(SimpMessageType.DISCONNECT);
        headers.setSessionId(session);
        return new SessionDisconnectEvent(this, MessageBuilder.withPayload(new byte[0])
                .copyHeaders(headers.getMessageHeaders()).build(), session, CloseStatus.NORMAL, null);
    }

    @Test
    void other_destinations_open_nothing() {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", "/topic/games/g1");
        pod.subscriptions.subscribed("s1", "sub-2", "/topic/queries/unknown/u1");

        assertThat(pod.openings).isEmpty();
    }

    @Test
    void broadcasts_the_initial_value_then_only_newer_values() {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        Opening opening = pod.openings.getFirst();

        opening.initial(raw(100, 5));
        opening.update(raw(110, 5));
        opening.update(raw(90, 4));
        opening.update(raw(110, 6));
        opening.update(raw(110, 6));

        assertThat(pod.broadcasts()).containsExactly(value(5, 100), value(6, 110));
    }

    @Test
    void a_late_subscriber_receives_the_last_value_alone() {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        Opening opening = pod.openings.getFirst();
        opening.initial(raw(100, 5));
        opening.update(raw(110, 6));
        opening.update(raw(115, 9));

        pod.subscriptions.subscribed("s2", "sub-3", SCORE);

        verify(pod.sender).sendTo("s2", "sub-3", SCORE, value(9, 115));
        assertThat(pod.broadcasts()).hasSize(3);
    }

    @Test
    void a_query_left_by_everyone_lingers_before_closing() {
        Pod pod = new Pod(Duration.ofMillis(100));
        pods.add(pod);
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        pod.openings.getFirst().initial(raw(100, 5));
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
        pod.openings.getFirst().initial(raw(100, 5));
        assertThat(pod.broadcasts()).containsExactly(value(5, 100));
    }

    @Test
    void reopens_after_losing_every_provider_and_broadcasts_what_was_missed() {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        Opening lost = pod.openings.getFirst();
        lost.initial(raw(100, 5));

        lost.fail(new QueryExecutionException("lost all its providers", null));
        assertThat(lost.cancelled).isTrue();
        await(() -> pod.openings.size() == 2);

        Opening reopened = pod.openings.getLast();
        reopened.initial(raw(140, 8));
        reopened.update(raw(130, 7));
        lost.update(raw(150, 9));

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
        pod.openings.getLast().initial(raw(10, 1));

        await(() -> !pod.broadcasts().isEmpty());
        assertThat(pod.broadcasts()).containsExactly(value(1, 10));
    }

    @Test
    void a_query_completed_by_its_provider_pushes_an_empty_value_and_is_not_reopened() throws InterruptedException {
        Pod pod = pod();
        pod.subscriptions.subscribed("s1", "sub-1", SCORE);
        Opening opening = pod.openings.getFirst();
        opening.initial(raw(100, 5));

        opening.complete();
        Thread.sleep(50);
        pod.subscriptions.subscribed("s2", "sub-1", SCORE);

        QueryValue<RawValue> deleted = new QueryValue<>("score", "u1", 6, null);
        assertThat(pod.broadcasts()).containsExactly(value(5, 100), deleted);
        verify(pod.sender).sendTo("s2", "sub-1", SCORE, deleted);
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

    private Pod pod() {
        Pod pod = new Pod();
        pods.add(pod);
        return pod;
    }

    private static QueryValue<RawValue> value(long version, int points) {
        return new QueryValue<>("score", "u1", version,
                new RawValue("{\"userId\":\"u1\",\"points\":" + points + ",\"version\":" + version + "}"));
    }

    private static ScoreResponse raw(int points, long version) {
        return new ScoreResponse("u1", points, version);
    }

    /** Un pod du BFF : son pont, son bus de requêtes (simulé) et ses envois STOMP. */
    private static final class Pod {

        final QueryBus bus = mock(QueryBus.class);
        final QuerySender sender = mock(QuerySender.class);
        final List<Opening> openings = new CopyOnWriteArrayList<>();
        final QuerySubscriptions subscriptions;

        Pod() {
            this(Duration.ZERO);
        }

        @SuppressWarnings("unchecked")
        Pod(Duration linger) {
            when(bus.subscriptionQuery(any(SubscriptionQueryMessage.class)))
                    .thenAnswer(invocation -> {
                        Opening opening = new Opening(
                                invocation.<SubscriptionQueryMessage<?, ?, ?>>getArgument(0).getPayload());
                        openings.add(opening);
                        return opening.result();
                    });
            BusSerializer busSerializer = new BusSerializer(JacksonSerializer.defaultSerializer());
            Queries queries = new Queries(List.of(TestQueries.score()), bus, busSerializer);
            subscriptions = new QuerySubscriptions(queries, bus, busSerializer, sender, new SimpleMeterRegistry(),
                    Duration.ofMillis(5), Duration.ofMillis(20), linger);
        }

        List<Object> broadcasts() {
            return mockingDetails(sender).getInvocations().stream()
                    .filter(invocation -> invocation.getMethod().getName().equals("broadcast"))
                    .map(invocation -> invocation.getArgument(1))
                    .toList();
        }
    }

    /** Un {@code subscriptionQuery} ouvert par le pont, piloté par le test : messages du bus, comme d'un pair. */
    private static final class Opening {

        final Object query;
        final Sinks.One<QueryResponseMessage<ScoreResponse>> initial = Sinks.one();
        final Sinks.Many<SubscriptionQueryUpdateMessage<ScoreResponse>> updates =
                Sinks.many().unicast().onBackpressureBuffer();
        volatile boolean cancelled;

        Opening(Object query) {
            this.query = query;
        }

        DefaultSubscriptionQueryResult<QueryResponseMessage<ScoreResponse>, SubscriptionQueryUpdateMessage<ScoreResponse>> result() {
            return new DefaultSubscriptionQueryResult<>(initial.asMono(), updates.asFlux(), () -> {
                cancelled = true;
                return true;
            });
        }

        /** Valeur initiale ; {@code null} : la ressource n'existe pas encore. */
        void initial(ScoreResponse value) {
            initial.tryEmitValue(new GenericQueryResponseMessage<>(ScoreResponse.class, value));
        }

        void update(ScoreResponse value) {
            updates.tryEmitNext(GenericSubscriptionQueryUpdateMessage.asUpdateMessage(value));
        }

        void fail(Throwable failure) {
            updates.tryEmitError(failure);
        }

        void complete() {
            updates.tryEmitComplete();
        }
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
}

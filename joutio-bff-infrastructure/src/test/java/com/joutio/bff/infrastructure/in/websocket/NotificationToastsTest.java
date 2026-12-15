package com.joutio.bff.infrastructure.in.websocket;

import com.joutio.notification.domain.event.NotificationEvent.NotificationCreatedEvent;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.NotificationSourceIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.model.ActorPseudonym;
import com.joutio.notification.domain.model.ActorSnapshot;
import com.joutio.notification.domain.model.NotificationType;
import com.joutio.notification.domain.query.NotificationQuery;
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
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationToastsTest {

    private static final String DESTINATION = "/topic/notifications/u1";
    private static final Instant AT = Instant.parse("2026-12-14T10:00:00Z");

    private final List<Pod> pods = new ArrayList<>();

    @AfterEach
    void tearDown() {
        pods.forEach(pod -> pod.toasts.shutdown());
    }

    @Test
    void broadcasts_a_created_notification_without_actor_for_a_report() {
        Pod pod = pod();
        pod.toasts.subscribed("s1", "sub-1", DESTINATION);
        Opening opening = pod.openings.getFirst();
        assertThat(opening.query).isEqualTo(new NotificationQuery.WatchNotificationsQuery(new PlayerIdentifier("u1")));
        opening.initial(null);

        NotificationCreatedEvent created = created(NotificationType.FOLLOW, new ActorSnapshot(new PlayerIdentifier("alice"), new ActorPseudonym("Alice")));
        opening.update(created);

        assertThat(pod.broadcasts()).containsExactly(created);
        NotificationCreatedEvent report = created(NotificationType.QUESTION_REPORTED,
                new ActorSnapshot(new PlayerIdentifier("bob"), new ActorPseudonym("Bob")));
        opening.update(report);
        assertThat(pod.broadcasts().getLast()).isInstanceOf(NotificationCreatedEvent.class)
                .satisfies(event -> assertThat(((NotificationCreatedEvent) event).actor()).isNull());
    }

    @Test
    void one_watch_per_recipient_and_pod_counted_by_subscribers() {
        Pod pod = pod();
        pod.toasts.subscribed("s1", "sub-1", DESTINATION);
        pod.toasts.subscribed("s2", "sub-2", DESTINATION);

        assertThat(pod.openings).hasSize(1);
        pod.toasts.unsubscribed("s1", "sub-1");
        assertThat(pod.openings.getFirst().cancelled).isFalse();
        pod.toasts.disconnected("s2");
        await(() -> pod.openings.getFirst().cancelled);
        assertThat(pod.openings.getFirst().cancelled).isTrue();
        assertThat(pod.toasts.openToasts()).isZero();
    }

    @Test
    void a_socket_disconnect_releases_the_toast_subscription() {
        Pod pod = pod(Duration.ZERO);
        pod.toasts.subscribed("s1", "sub-1", DESTINATION);

        pod.toasts.disconnected("s1");

        assertThat(pod.openings.getFirst().cancelled).isTrue();
        assertThat(pod.toasts.openToasts()).isZero();
    }

    @Test
    void a_subscription_handled_after_its_session_ended_opens_nothing() {
        Pod pod = pod(Duration.ZERO);

        pod.toasts.disconnected("s1");
        pod.toasts.subscribed("s1", "sub-1", DESTINATION);

        assertThat(pod.openings).isEmpty();
        assertThat(pod.toasts.openToasts()).isZero();
    }

    @Test
    void reopens_after_losing_the_notification_service() {
        Pod pod = pod();
        pod.toasts.subscribed("s1", "sub-1", DESTINATION);
        Opening lost = pod.openings.getFirst();
        lost.initial(null);

        lost.fail(new QueryExecutionException("lost all its providers", null));

        assertThat(lost.cancelled).isTrue();
        await(() -> pod.openings.size() == 2);
        pod.openings.getLast().initial(null);
        NotificationCreatedEvent created = created(NotificationType.FOLLOW, null);
        pod.openings.getLast().update(created);

        await(() -> pod.broadcasts().size() == 1);
        assertThat(pod.broadcasts()).containsExactly(created);
    }

    @Test
    void ignores_other_destinations() {
        Pod pod = pod();
        pod.toasts.subscribed("s1", "sub-1", "/topic/queries/score/u1");

        assertThat(pod.openings).isEmpty();
        assertThat(pod.toasts.openToasts()).isZero();
    }

    private static NotificationCreatedEvent created(NotificationType type, ActorSnapshot actor) {
        return new NotificationCreatedEvent(
                new NotificationIdentifier("n1"),
                new PlayerIdentifier("u1"),
                type,
                actor,
                new NotificationSourceIdentifier("source-1"),
                null,
                null,
                null,
                null,
                AT);
    }

    private Pod pod() {
        return pod(Duration.ofMillis(5));
    }

    private Pod pod(Duration linger) {
        Pod pod = new Pod(linger);
        pods.add(pod);
        return pod;
    }

    private static void await(java.util.function.BooleanSupplier condition) {
        long deadline = System.currentTimeMillis() + 2_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("condition not met within 2 s");
            }
            Thread.onSpinWait();
        }
    }

    private static final class Pod {

        final QueryGateway gateway = mock(QueryGateway.class);
        final QuerySender sender = mock(QuerySender.class);
        final List<Opening> openings = new CopyOnWriteArrayList<>();
        final NotificationToasts toasts;

        @SuppressWarnings("unchecked")
        Pod(Duration linger) {
            when(gateway.subscriptionQuery(any(), any(ResponseType.class), any(ResponseType.class)))
                    .thenAnswer(invocation -> {
                        Opening opening = new Opening(invocation.getArgument(0));
                        openings.add(opening);
                        return opening.result();
                    });
            toasts = new NotificationToasts(gateway, sender, linger);
        }

        List<Object> broadcasts() {
            return org.mockito.Mockito.mockingDetails(sender).getInvocations().stream()
                    .filter(invocation -> invocation.getMethod().getName().equals("broadcast"))
                    .map(invocation -> invocation.getArgument(1))
                    .toList();
        }
    }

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
    }
}

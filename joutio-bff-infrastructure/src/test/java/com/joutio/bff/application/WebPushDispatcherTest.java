package com.joutio.bff.application;

import com.joutio.notification.domain.event.NotificationEvent;
import com.joutio.notification.domain.identifier.GameIdentifier;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.NotificationSourceIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.identifier.TopicIdentifier;
import com.joutio.notification.domain.model.ActorPseudonym;
import com.joutio.notification.domain.model.ActorSnapshot;
import com.joutio.notification.domain.model.NotificationType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WebPushDispatcherTest {

    private static final String USER_ID = "user-1";
    private static final String ENDPOINT = "endpoint-1";

    private final PushSubscriptionService subscriptionService = mock(PushSubscriptionService.class);
    private final WebPushGateway pushGateway = mock(WebPushGateway.class);
    private final WebPushDispatcher dispatcher = new WebPushDispatcher(subscriptionService, pushGateway);

    private final PushSubscription subscription = new PushSubscription(
            ENDPOINT, USER_ID, "p256dh", "auth", "Chrome", Instant.now(), Instant.now());

    @BeforeEach
    void setUp() {
        when(subscriptionService.subscriptionsOf(USER_ID)).thenReturn(List.of(subscription));
        when(pushGateway.send(any(), any())).thenReturn(WebPushGateway.SendStatus.DELIVERED);
    }

    @Test
    void question_report_never_reveals_the_reporter() {
        dispatcher.dispatch(event(NotificationType.QUESTION_REPORTED, "report-1", "reporter-1"));

        WebPushMessage message = capturedMessage();
        assertThat(message.actorId()).isNull();
        assertThat(message.actorPseudonym()).isNull();
    }

    @Test
    void follow_names_the_actor_from_the_event() {
        dispatcher.dispatch(event(NotificationType.FOLLOW, "follow-1", "actor-1"));

        assertThat(capturedMessage().actorPseudonym()).isEqualTo("Bob");
    }

    @Test
    void follow_path_targets_the_actor_profile() {
        dispatcher.dispatch(event(NotificationType.FOLLOW, "follow-1", "actor-1"));

        assertThat(capturedMessage().path()).isEqualTo("/players/actor-1");
    }

    @Test
    void acceptance_without_game_targets_the_room() {
        dispatcher.dispatch(event(NotificationType.ROOM_ACCEPTED, "room-1", "actor-1"));

        WebPushMessage message = capturedMessage();
        assertThat(message.type()).isEqualTo("ROOM_ACCEPTED");
        assertThat(message.path()).isEqualTo("/rooms/room-1");
        assertThat(message.sourceId()).isEqualTo("room-1");
    }

    @Test
    void acceptance_with_game_targets_the_arena() {
        dispatcher.dispatch(event(NotificationType.ROOM_ACCEPTED, "room-1", "actor-1", "game-1"));

        assertThat(capturedMessage().path()).isEqualTo("/game/game-1");
    }

    @Test
    void challenge_invitation_targets_the_social_card() {
        dispatcher.dispatch(event(NotificationType.CHALLENGE_RECEIVED, "room-1", "actor-1"));

        assertThat(capturedMessage().path())
                .isEqualTo("/social?tab=challenges&type=received&room=room-1");
    }

    @Test
    void wizz_targets_the_waiting_room() {
        dispatcher.dispatch(event(NotificationType.WIZZ, "room-1", "actor-1"));

        WebPushMessage message = capturedMessage();
        assertThat(message.type()).isEqualTo("WIZZ");
        assertThat(message.path()).isEqualTo("/rooms/room-1");
        assertThat(message.sourceId()).isEqualTo("room-1");
    }

    @Test
    void challenge_decline_targets_the_inbox() {
        dispatcher.dispatch(event(NotificationType.CHALLENGE_DECLINED, "challenge-1", "actor-1"));

        assertThat(capturedMessage().path()).isEqualTo("/notifications");
    }

    @Test
    void gone_subscription_is_pruned() {
        when(pushGateway.send(any(), any())).thenReturn(WebPushGateway.SendStatus.GONE);

        dispatcher.dispatch(event(NotificationType.CHALLENGE_RECEIVED, "challenge-1", "actor-1"));

        verify(subscriptionService).unregister(USER_ID, ENDPOINT);
    }

    @Test
    void no_subscription_skips_the_gateway() {
        when(subscriptionService.subscriptionsOf(USER_ID)).thenReturn(List.of());

        dispatcher.dispatch(event(NotificationType.CHALLENGE_RECEIVED, "challenge-1", "actor-1"));

        verifyNoInteractions(pushGateway);
    }

    @Test
    void gateway_failure_is_swallowed() {
        when(pushGateway.send(any(), any())).thenThrow(new IllegalStateException("boom"));

        assertThatCode(() -> dispatcher.dispatch(event(NotificationType.CHALLENGE_RECEIVED, "challenge-1", "actor-1")))
                .doesNotThrowAnyException();
    }

    private WebPushMessage capturedMessage() {
        ArgumentCaptor<WebPushMessage> captor = ArgumentCaptor.forClass(WebPushMessage.class);
        verify(pushGateway).send(eq(subscription), captor.capture());
        return captor.getValue();
    }

    private static NotificationEvent.NotificationCreatedEvent event(NotificationType type,
                                                                    String sourceId,
                                                                    String actorId) {
        return event(type, sourceId, actorId, null);
    }

    private static NotificationEvent.NotificationCreatedEvent event(NotificationType type,
                                                                    String sourceId,
                                                                    String actorId,
                                                                    String gameId) {
        ActorSnapshot actor = null;
        if (actorId != null) {
            actor = new ActorSnapshot(new PlayerIdentifier(actorId), new ActorPseudonym("Bob"));
        }
        GameIdentifier game = null;
        if (gameId != null) {
            game = new GameIdentifier(gameId);
        }
        return new NotificationEvent.NotificationCreatedEvent(
                new NotificationIdentifier("notification-1"),
                new PlayerIdentifier(USER_ID),
                type,
                actor,
                new NotificationSourceIdentifier(sourceId),
                new TopicIdentifier("topic-1"),
                game,
                null,
                Instant.parse("2026-01-01T11:00:00Z"),
                Instant.parse("2026-01-01T10:00:00Z"));
    }
}

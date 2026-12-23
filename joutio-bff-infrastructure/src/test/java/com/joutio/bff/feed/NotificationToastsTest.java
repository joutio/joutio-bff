package com.joutio.bff.feed;

import com.joutio.bff.screen.shared.NotificationItem;
import com.joutio.bff.screen.shared.NotificationItems;
import com.joutio.bff.upstream.NotificationReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.notification.domain.event.NotificationEvent.NotificationCreatedEvent;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.NotificationSourceIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.model.NotificationType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;
import reactor.core.publisher.Sinks;

import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les toasts : chaque notification créée pour le joueur, assemblée, sur sa file {@code /user/queue/notifications}. */
class NotificationToastsTest {

    private static final Principal ADA = () -> "ada";
    private static final UserIdentifier PLAYER = new UserIdentifier("ada");

    private final NotificationReads notifications = mock(NotificationReads.class);
    private final NotificationItems items = mock(NotificationItems.class);
    private final SimpMessageSendingOperations messaging = mock(SimpMessageSendingOperations.class);
    private final Sinks.Many<NotificationCreatedEvent> created = Sinks.many().multicast().directBestEffort();
    private NotificationToasts toasts;

    @BeforeEach
    void setUp() {
        when(notifications.watchCreated(PLAYER)).thenReturn(created.asFlux());
        toasts = new NotificationToasts(notifications, items, messaging, Duration.ZERO);
    }

    @AfterEach
    void tearDown() {
        toasts.shutdown();
    }

    @Test
    void each_created_notification_is_pushed_assembled_to_the_player() {
        NotificationCreatedEvent follow = created("n1");
        NotificationItem item = item("n1");
        when(items.created(PLAYER, follow)).thenReturn(CompletableFuture.completedFuture(item));
        toasts.onSubscribe(subscribe(NotificationToasts.DESTINATION));

        created.tryEmitNext(follow);

        verify(messaging).convertAndSendToUser("ada", "/queue/notifications", item);
    }

    @Test
    void a_notification_that_cannot_be_assembled_has_no_toast_and_stops_nothing() {
        NotificationCreatedEvent lost = created("n1");
        NotificationCreatedEvent next = created("n2");
        when(items.created(PLAYER, lost)).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("down")));
        when(items.created(PLAYER, next)).thenReturn(CompletableFuture.completedFuture(item("n2")));
        toasts.onSubscribe(subscribe(NotificationToasts.DESTINATION));

        created.tryEmitNext(lost);
        created.tryEmitNext(next);

        verify(messaging, never()).convertAndSendToUser(eq("ada"), eq("/queue/notifications"), eq(item("n1")));
        verify(messaging).convertAndSendToUser("ada", "/queue/notifications", item("n2"));
    }

    @Test
    void only_the_toast_queue_opens_the_toasts_and_the_last_departure_closes_them() {
        toasts.onSubscribe(subscribe(FeedSubscriptions.DESTINATION));
        assertThat(toasts.openToasts()).isZero();

        toasts.onSubscribe(subscribe(NotificationToasts.DESTINATION));
        assertThat(toasts.openToasts()).isEqualTo(1);

        toasts.onUnsubscribe(unsubscribe());
        assertThat(toasts.openToasts()).isZero();
        verify(messaging, never()).convertAndSendToUser(any(), any(), any());
    }

    private static NotificationCreatedEvent created(String notificationId) {
        return new NotificationCreatedEvent(new NotificationIdentifier(notificationId), new PlayerIdentifier("ada"),
                NotificationType.FOLLOW, null, new NotificationSourceIdentifier("bob"), null, null, null, null,
                Instant.EPOCH);
    }

    private static NotificationItem item(String notificationId) {
        return new NotificationItem(notificationId, NotificationType.FOLLOW, null, null, "bob", null, null, null,
                false, Instant.EPOCH);
    }

    private static SessionSubscribeEvent subscribe(String destination) {
        StompHeaderAccessor frame = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        frame.setSessionId("s1");
        frame.setSubscriptionId("sub-1");
        frame.setDestination(destination);
        return new SessionSubscribeEvent(NotificationToastsTest.class, message(frame), ADA);
    }

    private static SessionUnsubscribeEvent unsubscribe() {
        StompHeaderAccessor frame = StompHeaderAccessor.create(StompCommand.UNSUBSCRIBE);
        frame.setSessionId("s1");
        frame.setSubscriptionId("sub-1");
        return new SessionUnsubscribeEvent(NotificationToastsTest.class, message(frame), ADA);
    }

    private static Message<byte[]> message(StompHeaderAccessor frame) {
        return MessageBuilder.createMessage(new byte[0], frame.getMessageHeaders());
    }
}

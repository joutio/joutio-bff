package com.joutio.bff.feed;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;
import reactor.core.publisher.Sinks;

import java.security.Principal;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Un fil par joueur et par pod, compté sur les abonnements de ses sessions, fermé après le dernier départ. */
class FeedSubscriptionsTest {

    private static final Principal ADA = () -> "ada";

    private final FeedSources sources = mock(FeedSources.class);
    private final SimpMessageSendingOperations messaging = mock(SimpMessageSendingOperations.class);
    private final AtomicInteger opened = new AtomicInteger();
    private final AtomicInteger cancelled = new AtomicInteger();
    private final Sinks.Many<FeedSignal> signals = Sinks.many().multicast().directBestEffort();
    private FeedSubscriptions feeds;

    @BeforeEach
    void setUp() {
        when(sources.signals(any(UserIdentifier.class))).thenAnswer(_ -> signals.asFlux()
                .doOnSubscribe(_ -> opened.incrementAndGet())
                .doOnCancel(cancelled::incrementAndGet));
        feeds = new FeedSubscriptions(sources, messaging, Duration.ZERO);
    }

    @AfterEach
    void tearDown() {
        feeds.shutdown();
    }

    @Test
    void two_sessions_of_a_player_share_one_feed_that_closes_with_the_last() {
        feeds.onSubscribe(subscribe("s1", "sub-1", FeedSubscriptions.DESTINATION));
        feeds.onSubscribe(subscribe("s2", "sub-1", FeedSubscriptions.DESTINATION));

        assertThat(opened).hasValue(1);
        feeds.onUnsubscribe(unsubscribe("s1", "sub-1"));
        assertThat(cancelled).hasValue(0);
        feeds.onUnsubscribe(unsubscribe("s2", "sub-1"));
        assertThat(cancelled).hasValue(1);
        assertThat(feeds.openFeeds()).isZero();
    }

    @Test
    void each_signal_is_sent_to_the_player_on_their_user_queue() {
        feeds.onSubscribe(subscribe("s1", "sub-1", FeedSubscriptions.DESTINATION));

        FeedSignal signal = FeedSignal.of(FeedType.CHALLENGES, "c1");
        signals.tryEmitNext(signal);

        verify(messaging).convertAndSendToUser("ada", "/queue/feed", signal);
    }

    @Test
    void an_abrupt_socket_close_releases_the_feed_and_a_late_subscribe_opens_nothing() {
        feeds.onSubscribe(subscribe("s1", "sub-1", FeedSubscriptions.DESTINATION));

        feeds.onDisconnect(disconnect("s1"));
        feeds.onSubscribe(subscribe("s1", "sub-2", FeedSubscriptions.DESTINATION));

        assertThat(cancelled).hasValue(1);
        assertThat(opened).hasValue(1);
        assertThat(feeds.openFeeds()).isZero();
    }

    @Test
    void another_destination_opens_no_feed() {
        feeds.onSubscribe(subscribe("s1", "sub-1", "/user/queue/rooms/r1"));

        assertThat(opened).hasValue(0);
    }

    @Test
    void the_feed_lingers_after_the_last_departure_and_a_quick_return_keeps_it() {
        FeedSubscriptions lingering = new FeedSubscriptions(sources, messaging, Duration.ofMillis(200));
        try {
            lingering.onSubscribe(subscribe("s1", "sub-1", FeedSubscriptions.DESTINATION));
            lingering.onUnsubscribe(unsubscribe("s1", "sub-1"));
            lingering.onSubscribe(subscribe("s1", "sub-2", FeedSubscriptions.DESTINATION));

            assertThat(opened).hasValue(1);
            lingering.onUnsubscribe(unsubscribe("s1", "sub-2"));
            await().atMost(Duration.ofSeconds(2)).untilAsserted(() -> assertThat(lingering.openFeeds()).isZero());
            assertThat(cancelled).hasValue(1);
        } finally {
            lingering.shutdown();
        }
    }

    private static SessionSubscribeEvent subscribe(String sessionId, String subscriptionId, String destination) {
        StompHeaderAccessor frame = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        frame.setSessionId(sessionId);
        frame.setSubscriptionId(subscriptionId);
        frame.setDestination(destination);
        return new SessionSubscribeEvent(FeedSubscriptionsTest.class, message(frame), ADA);
    }

    private static SessionUnsubscribeEvent unsubscribe(String sessionId, String subscriptionId) {
        StompHeaderAccessor frame = StompHeaderAccessor.create(StompCommand.UNSUBSCRIBE);
        frame.setSessionId(sessionId);
        frame.setSubscriptionId(subscriptionId);
        return new SessionUnsubscribeEvent(FeedSubscriptionsTest.class, message(frame), ADA);
    }

    private static SessionDisconnectEvent disconnect(String sessionId) {
        StompHeaderAccessor frame = StompHeaderAccessor.create(StompCommand.DISCONNECT);
        frame.setSessionId(sessionId);
        return new SessionDisconnectEvent(FeedSubscriptionsTest.class, message(frame), sessionId,
                CloseStatus.NO_STATUS_CODE, ADA);
    }

    private static Message<byte[]> message(StompHeaderAccessor frame) {
        return MessageBuilder.createMessage(new byte[0], frame.getMessageHeaders());
    }
}

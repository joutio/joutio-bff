package com.joutio.bff.session.infrastructure.in.websocket;

import com.joutio.bff.session.application.port.in.CloseSessionUseCase;
import com.joutio.bff.session.application.port.in.DisconnectSessionUseCase;
import com.joutio.bff.session.application.port.in.OpenSessionUseCase;
import com.joutio.bff.session.application.port.in.SubscribeChannelUseCase;
import com.joutio.bff.session.application.port.in.UnsubscribeChannelUseCase;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.DisconnectSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.OpenSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.SubscribeChannelCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.UnsubscribeChannelCommand;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;

import java.security.Principal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** Les trames STOMP traduites en commandes de session, sans règle ni état dans l'adaptateur. */
class SessionStompListenerTest {

    private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
    private static final Principal USER = () -> "u1";
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final HostIdentifier POD1 = new HostIdentifier("joutio-bff:pod-1");

    private final OpenSessionUseCase openSession = mock(OpenSessionUseCase.class);
    private final SubscribeChannelUseCase subscribeChannel = mock(SubscribeChannelUseCase.class);
    private final UnsubscribeChannelUseCase unsubscribeChannel = mock(UnsubscribeChannelUseCase.class);
    private final DisconnectSessionUseCase disconnectSession = mock(DisconnectSessionUseCase.class);
    private final CloseSessionUseCase closeSession = mock(CloseSessionUseCase.class);
    private final SessionStompListener listener = new SessionStompListener(openSession, subscribeChannel,
            unsubscribeChannel, disconnectSession, closeSession, POD1, new SimpleMeterRegistry(),
            Clock.fixed(NOW, ZoneOffset.UTC));

    @AfterEach
    void stop() {
        listener.shutdown();
    }

    @Test
    void a_connection_opens_the_session_on_the_current_instance() {
        listener.onConnected(new SessionConnectedEvent(this, frame(StompCommand.CONNECTED, null, null), USER));

        verify(openSession).open(new OpenSessionCommand(PLAYER, S1, POD1, NOW));
    }

    @Test
    void a_subscription_to_a_presence_channel_subscribes_the_session() {
        listener.onSubscribe(new SessionSubscribeEvent(this,
                frame(StompCommand.SUBSCRIBE, "sub-1", "/topic/rooms/r1/presence"), USER));

        verify(subscribeChannel).subscribe(new SubscribeChannelCommand(PLAYER, S1, new SubscriptionIdentifier("sub-1"),
                new SessionChannel("/topic/rooms/r1/presence"), NOW));
    }

    @Test
    void a_subscription_to_another_destination_is_not_a_session_matter() {
        listener.onSubscribe(new SessionSubscribeEvent(this,
                frame(StompCommand.SUBSCRIBE, "sub-1", "/topic/queries/topic/t1"), USER));

        verifyNoInteractions(subscribeChannel);
    }

    @Test
    void an_unsubscription_removes_the_subscription() {
        listener.onUnsubscribe(new SessionUnsubscribeEvent(this, frame(StompCommand.UNSUBSCRIBE, "sub-1", null), USER));

        verify(unsubscribeChannel).unsubscribe(
                new UnsubscribeChannelCommand(PLAYER, S1, new SubscriptionIdentifier("sub-1"), NOW));
    }

    @Test
    void a_lost_connection_disconnects_the_session() {
        listener.onDisconnect(new SessionDisconnectEvent(this, frame(StompCommand.DISCONNECT, null, null), "s1",
                CloseStatus.GOING_AWAY, USER));

        verify(disconnectSession).disconnect(new DisconnectSessionCommand(PLAYER, S1, NOW));
    }

    @Test
    void an_anonymous_frame_is_ignored() {
        listener.onConnected(new SessionConnectedEvent(this, frame(StompCommand.CONNECTED, null, null), null));

        verifyNoInteractions(openSession);
    }

    private static Message<byte[]> frame(StompCommand command, String subscriptionId, String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setSessionId("s1");
        if (subscriptionId != null) {
            accessor.setSubscriptionId(subscriptionId);
        }
        if (destination != null) {
            accessor.setDestination(destination);
        }
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}

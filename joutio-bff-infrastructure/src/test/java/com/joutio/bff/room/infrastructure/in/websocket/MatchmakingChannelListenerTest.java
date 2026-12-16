package com.joutio.bff.room.infrastructure.in.websocket;

import com.joutio.bff.room.domain.port.in.CancelMatchmakingUseCase;
import com.joutio.bff.session.TestSessions;
import com.joutio.bff.session.domain.port.in.ResolveSessionPlayerUseCase;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;

import java.security.Principal;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MatchmakingChannelListenerTest {

    private static final Principal USER = () -> "u1";
    private static final MatchmakingIdentifier K1 = new MatchmakingIdentifier("k1");
    private static final PlayerIdentifier U1 = new PlayerIdentifier("u1");

    private final ResolveSessionPlayerUseCase sessionPlayers = mock(ResolveSessionPlayerUseCase.class);
    private final CancelMatchmakingUseCase tickets = mock(CancelMatchmakingUseCase.class);
    private final MatchmakingChannelListener listener = new MatchmakingChannelListener(sessionPlayers, tickets);

    MatchmakingChannelListenerTest() {
        when(sessionPlayers.current(any())).thenReturn(TestSessions.player("u1"));
        when(tickets.cancel(any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));
    }

    @Test
    void leavingTheSearchScreen_cancelsTheTicket() {
        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/matchmaking/tickets/k1/presence"));

        listener.onUnsubscribe(unsubscribe("s1", "sub-1"));

        verify(tickets).cancel(K1, U1, MatchmakingCancelReason.PLAYER_LEFT);
        assertThat(listener.openChannels()).isZero();
    }

    @Test
    void losingTheConnection_cancelsTheTicketAtOnce() {
        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/matchmaking/tickets/k1/presence"));

        listener.onDisconnect(disconnect("s1"));

        verify(tickets).cancel(K1, U1, MatchmakingCancelReason.PLAYER_LEFT);
    }

    @Test
    void stoppingThePod_cancelsTheOpenTickets() {
        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/matchmaking/tickets/k1/presence"));

        listener.shutdown();

        verify(tickets).cancel(K1, U1, MatchmakingCancelReason.PLAYER_LEFT);
    }

    @Test
    void otherDestinations_areIgnored() {
        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/rooms/r1/presence"));
        listener.onSubscribe(subscribe("s1", "sub-2", "/topic/matchmaking/tickets/k1"));
        listener.onDisconnect(disconnect("s1"));

        verify(tickets, never()).cancel(any(), any(), any());
        assertThat(listener.openChannels()).isZero();
    }

    private SessionSubscribeEvent subscribe(String session, String subscription, String destination) {
        return new SessionSubscribeEvent(
                this, frame(SimpMessageType.SUBSCRIBE, session, subscription, destination), USER);
    }

    private SessionUnsubscribeEvent unsubscribe(String session, String subscription) {
        return new SessionUnsubscribeEvent(
                this, frame(SimpMessageType.UNSUBSCRIBE, session, subscription, null), USER);
    }

    private SessionDisconnectEvent disconnect(String session) {
        return new SessionDisconnectEvent(
                this,
                frame(SimpMessageType.DISCONNECT, session, null, null),
                session,
                CloseStatus.NORMAL,
                USER);
    }

    private static Message<byte[]> frame(
            SimpMessageType type, String session, String subscription, String destination) {
        SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(type);
        headers.setSessionId(session);
        if (subscription != null) {
            headers.setSubscriptionId(subscription);
        }
        if (destination != null) {
            headers.setDestination(destination);
        }
        return MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
    }
}

package com.joutio.bff.presence.infrastructure.in.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.presence.domain.identifier.PresenceSessionIdentifier;
import com.joutio.bff.presence.domain.port.in.EnterRoomPresenceUseCase;
import com.joutio.bff.presence.domain.port.in.LeaveRoomPresenceUseCase;
import com.joutio.bff.presence.infrastructure.in.websocket.response.RoomPresenceRefusal;
import com.joutio.bff.room.domain.port.in.CancelMatchmakingUseCase;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;

import java.security.Principal;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.atMost;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PresenceChannelListenerTest {

    private static final Principal USER = () -> "u1";

    private static final PresenceSessionIdentifier S1 = new PresenceSessionIdentifier("s1");
    private static final PlayerIdentifier U1 = new PlayerIdentifier("u1");
    private static final RoomIdentifier R1 = new RoomIdentifier("r1");

    private final EnterRoomPresenceUseCase sessions = mock(EnterRoomPresenceUseCase.class);
    private final LeaveRoomPresenceUseCase leaving = mock(LeaveRoomPresenceUseCase.class);
    private final CancelMatchmakingUseCase tickets = mock(CancelMatchmakingUseCase.class);
    private final SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
    private final PresenceChannelListener listener =
            new PresenceChannelListener(sessions, leaving, tickets, messaging, Duration.ofMillis(600));

    PresenceChannelListenerTest() {
        when(sessions.enterRoom(any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));
        when(sessions.retryEnterRoom(any(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));
        when(tickets.cancel(any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));
    }

    @AfterEach
    void stop() {
        listener.shutdown();
    }

    @Test
    void subscribingToARoomChannel_entersTheRoomWithTheSession() {
        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/rooms/r1/presence"));

        verify(sessions).enterRoom(S1, U1, R1);
    }

    @Test
    void otherDestinations_areIgnored() {
        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/rooms/r1"));
        listener.onSubscribe(subscribe("s1", "sub-2", "/topic/matchmaking/tickets/k1"));

        verify(sessions, never()).enterRoom(any(), any(), any());
        assertThat(listener.openChannels()).isZero();
    }

    @Test
    void unsubscribing_leavesTheRoomAtOnce() {
        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/rooms/r1/presence"));

        listener.onUnsubscribe(unsubscribe("s1", "sub-1"));

        verify(leaving).leaveRoom(S1, U1, R1);
        assertThat(listener.openChannels()).isZero();
    }

    @Test
    void disconnecting_leavesTheRoomToTheSession() {
        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/rooms/r1/presence"));

        listener.onDisconnect(disconnect("s1"));

        verify(leaving, never()).leaveRoom(any(), any(), any());
        assertThat(listener.openChannels()).isZero();
    }

    @Test
    void leavingTheSearchScreen_cancelsTheTicket() {
        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/matchmaking/tickets/k1/presence"));
        verify(sessions, never()).enterRoom(any(), any(), any());

        listener.onUnsubscribe(unsubscribe("s1", "sub-1"));

        verify(tickets).cancel(new MatchmakingIdentifier("k1"),
                new com.joutio.matchmaking.domain.identifier.PlayerIdentifier("u1"),
                MatchmakingCancelReason.PLAYER_LEFT);
    }

    @Test
    void losingTheConnection_cancelsTheTicketAtOnce() {
        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/matchmaking/tickets/k1/presence"));

        listener.onDisconnect(disconnect("s1"));

        verify(tickets).cancel(new MatchmakingIdentifier("k1"),
                new com.joutio.matchmaking.domain.identifier.PlayerIdentifier("u1"),
                MatchmakingCancelReason.PLAYER_LEFT);
    }

    @Test
    void refusedEntry_isPushedToThePlayer() throws Exception {
        when(sessions.enterRoom(S1, U1, R1))
                .thenReturn(CompletableFuture.failedFuture(
                        new IllegalStateException("Cette salle a déjà un second participant")));

        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/rooms/r1/presence"));

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(messaging).convertAndSendToUser(eq("u1"), eq("/queue/room-presence"), payload.capture());
        assertThat(payload.getValue()).isInstanceOf(RoomPresenceRefusal.class);
        assertThat(new ObjectMapper().writeValueAsString(payload.getValue())).isEqualTo("""
                {"roomId":"r1","problem":{"type":"urn:joutio:room:presenceFailed","title":"Présence indisponible",\
                "detail":"Cette salle a déjà un second participant"}}""");
        verify(sessions).abandonRoom(S1, U1, R1);
    }

    @Test
    void roomNotYetProjected_isRetriedUntilItExists() {
        when(sessions.enterRoom(S1, U1, R1)).thenReturn(CompletableFuture.failedFuture(notFound()));
        when(sessions.retryEnterRoom(U1, R1))
                .thenReturn(CompletableFuture.failedFuture(notFound()))
                .thenReturn(CompletableFuture.completedFuture(null));

        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/rooms/r1/presence"));

        verify(sessions, timeout(2000).times(2)).retryEnterRoom(U1, R1);
        verify(messaging, never()).convertAndSendToUser(anyString(), anyString(), any(Object.class));
    }

    @Test
    void roomStillUnknownAfterTheGrace_isRefused() {
        when(sessions.enterRoom(S1, U1, R1)).thenReturn(CompletableFuture.failedFuture(notFound()));
        when(sessions.retryEnterRoom(U1, R1)).thenReturn(CompletableFuture.failedFuture(notFound()));

        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/rooms/r1/presence"));

        verify(messaging, timeout(3000))
                .convertAndSendToUser(eq("u1"), eq("/queue/room-presence"), any(Object.class));
    }

    @Test
    void leavingDuringTheGrace_stopsTheRetries() {
        when(sessions.enterRoom(S1, U1, R1)).thenReturn(CompletableFuture.failedFuture(notFound()));
        when(sessions.retryEnterRoom(U1, R1)).thenReturn(CompletableFuture.failedFuture(notFound()));

        listener.onSubscribe(subscribe("s1", "sub-1", "/topic/rooms/r1/presence"));
        listener.onUnsubscribe(unsubscribe("s1", "sub-1"));

        verify(messaging, after(1000).never())
                .convertAndSendToUser(anyString(), anyString(), any(Object.class));
        verify(sessions, atMost(1)).retryEnterRoom(U1, R1);
    }

    private static RoomProblems.RoomNotFoundProblem notFound() {
        return new RoomProblems.RoomNotFoundProblem(new RoomIdentifier("r1"));
    }

    @Test
    void anonymousSessions_areIgnored() {
        Message<byte[]> message =
                frame(SimpMessageType.SUBSCRIBE, "s1", "sub-1", "/topic/rooms/r1/presence");
        listener.onSubscribe(new SessionSubscribeEvent(this, message, null));

        verify(sessions, never()).enterRoom(any(), any(), any());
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

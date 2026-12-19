package com.joutio.bff.room.application.handler.event;

import com.joutio.bff.room.application.port.in.CancelMatchmakingUseCase;
import com.joutio.bff.room.application.port.in.EnterRoomUseCase;
import com.joutio.bff.room.application.port.in.LeaveRoomUseCase;
import com.joutio.bff.room.domain.command.CancelMatchmakingCommand;
import com.joutio.bff.room.domain.command.EnterRoomCommand;
import com.joutio.bff.room.domain.command.LeaveRoomCommand;
import com.joutio.bff.room.domain.model.MatchmakingChannel;
import com.joutio.bff.room.domain.model.RoomChannel;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelSubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelUnsubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionClosedEvent;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** Room tire l'entrée et la sortie des éléments factuels des événements de session, sans relire les sessions. */
class SessionEventHandlerTest {

    private static final com.joutio.player.domain.identifier.PlayerIdentifier PLAYER =
            new com.joutio.player.domain.identifier.PlayerIdentifier("u1");
    private static final PlayerIdentifier U1 = new PlayerIdentifier("u1");
    private static final SessionIdentifier SESSION = new SessionIdentifier("s1");
    private static final SubscriptionIdentifier SUB = new SubscriptionIdentifier("sub-1");
    private static final RoomIdentifier R1 = new RoomIdentifier("r1");
    private static final MatchmakingIdentifier K1 = new MatchmakingIdentifier("k1");
    private static final SessionChannel ROOM = new RoomChannel(R1).channel();
    private static final SessionChannel TICKET = new MatchmakingChannel(K1).channel();
    private static final SessionChannel OTHER = new SessionChannel("/topic/other/x/presence");
    private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");

    private final EnterRoomUseCase enterRoom = mock(EnterRoomUseCase.class);
    private final LeaveRoomUseCase leaveRoom = mock(LeaveRoomUseCase.class);
    private final CancelMatchmakingUseCase cancelMatchmaking = mock(CancelMatchmakingUseCase.class);
    private final SessionEventHandler handler = new SessionEventHandler(enterRoom, leaveRoom, cancelMatchmaking);

    @Test
    void the_first_subscription_of_the_player_to_a_room_channel_enters_the_room() {
        handler.on(new ChannelSubscribedEvent(PLAYER, SESSION, SUB, ROOM, NOW, false));

        verify(enterRoom).enter(new EnterRoomCommand(R1, U1, NOW));
    }

    @Test
    void a_subscription_to_a_channel_the_player_already_held_enters_nothing() {
        handler.on(new ChannelSubscribedEvent(PLAYER, SESSION, SUB, ROOM, NOW, true));

        verify(enterRoom, never()).enter(any());
    }

    @Test
    void a_subscription_to_a_matchmaking_channel_enters_nothing() {
        handler.on(new ChannelSubscribedEvent(PLAYER, SESSION, SUB, TICKET, NOW, false));

        verify(enterRoom, never()).enter(any());
    }

    @Test
    void the_last_subscription_removed_leaves_the_room() {
        handler.on(new ChannelUnsubscribedEvent(PLAYER, SESSION, SUB, ROOM, NOW, false));

        verify(leaveRoom).leave(new LeaveRoomCommand(R1, U1, RoomLeaveReason.LEFT, NOW));
    }

    @Test
    void a_subscription_removed_while_the_channel_is_still_held_leaves_nothing() {
        handler.on(new ChannelUnsubscribedEvent(PLAYER, SESSION, SUB, ROOM, NOW, true));

        verify(leaveRoom, never()).leave(any());
    }

    @Test
    void the_last_subscription_to_a_matchmaking_channel_removed_cancels_the_search() {
        handler.on(new ChannelUnsubscribedEvent(PLAYER, SESSION, SUB, TICKET, NOW, false));

        verify(cancelMatchmaking).cancel(new CancelMatchmakingCommand(K1, U1, MatchmakingCancelReason.PLAYER_LEFT, NOW));
    }

    @Test
    void a_closed_session_leaves_offline_the_channels_it_released() {
        handler.on(new SessionClosedEvent(PLAYER, SESSION, NOW, 0, Set.of(ROOM, TICKET)));

        verify(leaveRoom).leave(new LeaveRoomCommand(R1, U1, RoomLeaveReason.OFFLINE, NOW));
        verify(cancelMatchmaking).cancel(new CancelMatchmakingCommand(K1, U1, MatchmakingCancelReason.PLAYER_LEFT, NOW));
    }

    @Test
    void a_channel_that_is_not_room_s_is_ignored() {
        handler.on(new ChannelSubscribedEvent(PLAYER, SESSION, SUB, OTHER, NOW, false));
        handler.on(new ChannelUnsubscribedEvent(PLAYER, SESSION, SUB, OTHER, NOW, false));
        handler.on(new SessionClosedEvent(PLAYER, SESSION, NOW, 0, Set.of(OTHER)));

        verifyNoInteractions(enterRoom, leaveRoom, cancelMatchmaking);
    }
}

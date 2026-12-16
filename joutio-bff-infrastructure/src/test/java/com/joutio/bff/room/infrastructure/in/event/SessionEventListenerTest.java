package com.joutio.bff.room.infrastructure.in.event;

import com.joutio.bff.room.application.port.in.CancelMatchmakingUseCase;
import com.joutio.bff.room.application.port.in.EnterRoomUseCase;
import com.joutio.bff.room.application.port.in.LeaveRoomUseCase;
import com.joutio.bff.session.domain.event.ChannelSubscribed;
import com.joutio.bff.session.domain.event.ChannelUnsubscribed;
import com.joutio.bff.session.domain.event.SessionClosed;
import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Room traduit les événements des sessions en entrée, sortie et annulation. */
class SessionEventListenerTest {

    private static final com.joutio.player.domain.identifier.PlayerIdentifier PLAYER =
            new com.joutio.player.domain.identifier.PlayerIdentifier("u1");
    private static final PlayerIdentifier U1 = new PlayerIdentifier("u1");
    private static final RoomIdentifier R1 = new RoomIdentifier("r1");
    private static final MatchmakingIdentifier K1 = new MatchmakingIdentifier("k1");
    private static final PresenceChannel ROOM = new PresenceChannel("/topic/rooms/r1/presence");
    private static final PresenceChannel TICKET = new PresenceChannel("/topic/matchmaking/tickets/k1/presence");

    private final EnterRoomUseCase enterRoom = mock(EnterRoomUseCase.class);
    private final LeaveRoomUseCase leaveRoom = mock(LeaveRoomUseCase.class);
    private final CancelMatchmakingUseCase cancelMatchmaking = mock(CancelMatchmakingUseCase.class);
    private final SessionEventListener listener = new SessionEventListener(enterRoom, leaveRoom, cancelMatchmaking);

    @Test
    void the_first_subscription_to_a_room_enters_it() {
        listener.onChannelSubscribed(new ChannelSubscribed(PLAYER, ROOM, true));

        verify(enterRoom).enter(R1, U1);
    }

    @Test
    void another_subscription_to_the_room_enters_nothing() {
        listener.onChannelSubscribed(new ChannelSubscribed(PLAYER, ROOM, false));
        listener.onChannelSubscribed(new ChannelSubscribed(PLAYER, TICKET, true));

        verify(enterRoom, never()).enter(any(), any());
    }

    @Test
    void the_last_unsubscription_from_a_room_leaves_it() {
        listener.onChannelUnsubscribed(new ChannelUnsubscribed(PLAYER, ROOM, true));

        verify(leaveRoom).leave(R1, U1, RoomLeaveReason.LEFT);
    }

    @Test
    void the_last_unsubscription_from_a_search_cancels_it() {
        listener.onChannelUnsubscribed(new ChannelUnsubscribed(PLAYER, TICKET, true));

        verify(cancelMatchmaking).cancel(K1, U1, MatchmakingCancelReason.PLAYER_LEFT);
    }

    @Test
    void another_session_still_on_the_channel_keeps_the_player() {
        listener.onChannelUnsubscribed(new ChannelUnsubscribed(PLAYER, ROOM, false));

        verify(leaveRoom, never()).leave(any(), any(), any());
    }

    @Test
    void a_closed_session_leaves_its_rooms_offline_and_cancels_its_searches() {
        listener.onSessionClosed(new SessionClosed(PLAYER, List.of(ROOM, TICKET)));

        verify(leaveRoom).leave(R1, U1, RoomLeaveReason.OFFLINE);
        verify(cancelMatchmaking).cancel(K1, U1, MatchmakingCancelReason.PLAYER_LEFT);
    }
}

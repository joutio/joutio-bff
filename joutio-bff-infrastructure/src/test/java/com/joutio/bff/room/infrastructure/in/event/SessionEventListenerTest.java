package com.joutio.bff.room.infrastructure.in.event;

import com.joutio.bff.room.application.port.in.CancelMatchmakingUseCase;
import com.joutio.bff.room.application.port.in.EnterRoomUseCase;
import com.joutio.bff.room.application.port.in.LeaveRoomUseCase;
import com.joutio.bff.session.application.port.in.CheckChannelSubscriptionUseCase;
import com.joutio.bff.session.domain.event.ChannelSubscribed;
import com.joutio.bff.session.domain.event.ChannelUnsubscribed;
import com.joutio.bff.session.domain.event.SessionClosed;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.MatchmakingChannel;
import com.joutio.bff.session.domain.model.RoomChannel;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Room traduit les faits de session et interroge l'état des sessions avant de sortir un joueur. */
class SessionEventListenerTest {

    private static final com.joutio.player.domain.identifier.PlayerIdentifier PLAYER =
            new com.joutio.player.domain.identifier.PlayerIdentifier("u1");
    private static final PlayerIdentifier U1 = new PlayerIdentifier("u1");
    private static final SessionIdentifier SESSION = new SessionIdentifier("s1");
    private static final RoomIdentifier R1 = new RoomIdentifier("r1");
    private static final MatchmakingIdentifier K1 = new MatchmakingIdentifier("k1");
    private static final RoomChannel ROOM = new RoomChannel(R1);
    private static final MatchmakingChannel TICKET = new MatchmakingChannel(K1);

    private final EnterRoomUseCase enterRoom = mock(EnterRoomUseCase.class);
    private final LeaveRoomUseCase leaveRoom = mock(LeaveRoomUseCase.class);
    private final CancelMatchmakingUseCase cancelMatchmaking = mock(CancelMatchmakingUseCase.class);
    private final CheckChannelSubscriptionUseCase subscriptions = mock(CheckChannelSubscriptionUseCase.class);
    private final SessionEventListener listener =
            new SessionEventListener(enterRoom, leaveRoom, cancelMatchmaking, subscriptions);

    @Test
    void a_subscription_to_a_room_channel_enters_the_room() {
        listener.on(new ChannelSubscribed(PLAYER, SESSION, ROOM));

        verify(enterRoom).enter(R1, U1);
    }

    @Test
    void a_second_subscription_to_a_room_channel_still_enters_idempotently() {
        listener.on(new ChannelSubscribed(PLAYER, SESSION, ROOM));

        verify(enterRoom).enter(R1, U1);
    }

    @Test
    void a_subscription_to_a_matchmaking_channel_enters_nothing() {
        listener.on(new ChannelSubscribed(PLAYER, SESSION, TICKET));

        verify(enterRoom, never()).enter(any(), any());
    }

    @Test
    void an_unsubscription_with_no_remaining_session_leaves_the_room() {
        when(subscriptions.isSubscribed(PLAYER, ROOM)).thenReturn(false);

        listener.on(new ChannelUnsubscribed(PLAYER, SESSION, ROOM));

        verify(leaveRoom).leave(R1, U1, RoomLeaveReason.LEFT);
    }

    @Test
    void an_unsubscription_with_another_session_holding_the_channel_does_not_leave() {
        when(subscriptions.isSubscribed(PLAYER, ROOM)).thenReturn(true);

        listener.on(new ChannelUnsubscribed(PLAYER, SESSION, ROOM));

        verify(leaveRoom, never()).leave(any(), any(), any());
    }

    @Test
    void an_unsubscription_of_a_matchmaking_channel_cancels_the_search_when_no_session_remains() {
        when(subscriptions.isSubscribed(PLAYER, TICKET)).thenReturn(false);

        listener.on(new ChannelUnsubscribed(PLAYER, SESSION, TICKET));

        verify(cancelMatchmaking).cancel(K1, U1, MatchmakingCancelReason.PLAYER_LEFT);
    }

    @Test
    void a_closed_session_leaves_offline_only_the_channels_no_other_session_holds() {
        when(subscriptions.isSubscribed(PLAYER, ROOM)).thenReturn(true);
        when(subscriptions.isSubscribed(PLAYER, TICKET)).thenReturn(false);

        listener.on(new SessionClosed(PLAYER, SESSION, Set.of(ROOM, TICKET)));

        verify(leaveRoom, never()).leave(any(), any(), any());
        verify(cancelMatchmaking).cancel(K1, U1, MatchmakingCancelReason.PLAYER_LEFT);
    }

    @Test
    void a_closed_session_leaves_its_room_offline_when_no_session_remains() {
        when(subscriptions.isSubscribed(PLAYER, ROOM)).thenReturn(false);

        listener.on(new SessionClosed(PLAYER, SESSION, Set.of(ROOM)));

        verify(leaveRoom).leave(R1, U1, RoomLeaveReason.OFFLINE);
    }
}

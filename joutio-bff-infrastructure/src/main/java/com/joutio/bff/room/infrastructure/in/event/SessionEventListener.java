package com.joutio.bff.room.infrastructure.in.event;

import com.joutio.bff.room.application.port.in.CancelMatchmakingUseCase;
import com.joutio.bff.room.application.port.in.EnterRoomUseCase;
import com.joutio.bff.room.application.port.in.LeaveRoomUseCase;
import com.joutio.bff.room.domain.model.RoomChannelRules;
import com.joutio.bff.session.domain.event.ChannelSubscribed;
import com.joutio.bff.session.domain.event.ChannelUnsubscribed;
import com.joutio.bff.session.domain.event.SessionClosed;
import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Les événements des sessions traduits en présence dans une salle ou une recherche : premier abonnement au canal d'une
 * salle, entrée ; dernier désabonnement, sortie {@code LEFT} ou annulation {@code PLAYER_LEFT} ; session fermée,
 * sortie {@code OFFLINE} et annulation pour chaque canal qu'elle laisse.
 */
@Component
@PrimaryAdapter
public class SessionEventListener {

    private final EnterRoomUseCase enterRoom;
    private final LeaveRoomUseCase leaveRoom;
    private final CancelMatchmakingUseCase cancelMatchmaking;

    public SessionEventListener(EnterRoomUseCase enterRoom,
                                LeaveRoomUseCase leaveRoom,
                                CancelMatchmakingUseCase cancelMatchmaking) {
        this.enterRoom = enterRoom;
        this.leaveRoom = leaveRoom;
        this.cancelMatchmaking = cancelMatchmaking;
    }

    @EventListener
    public void onChannelSubscribed(ChannelSubscribed event) {
        if (event.firstForPlayer()) {
            PlayerIdentifier playerId = playerOf(event.playerId());
            RoomChannelRules.roomOf(event.channel()).ifPresent(roomId -> enterRoom.enter(roomId, playerId));
        }
    }

    @EventListener
    public void onChannelUnsubscribed(ChannelUnsubscribed event) {
        if (event.lastForPlayer()) {
            leave(event.channel(), playerOf(event.playerId()), RoomLeaveReason.LEFT);
        }
    }

    @EventListener
    public void onSessionClosed(SessionClosed event) {
        PlayerIdentifier playerId = playerOf(event.playerId());
        event.leftChannels().forEach(channel -> leave(channel, playerId, RoomLeaveReason.OFFLINE));
    }

    private void leave(PresenceChannel channel, PlayerIdentifier playerId, RoomLeaveReason reason) {
        RoomChannelRules.roomOf(channel).ifPresent(roomId -> leaveRoom.leave(roomId, playerId, reason));
        RoomChannelRules.ticketOf(channel).ifPresent(ticketId ->
                cancelMatchmaking.cancel(ticketId, playerId, MatchmakingCancelReason.PLAYER_LEFT));
    }

    /** Le joueur tel que matchmaking le nomme. */
    private static PlayerIdentifier playerOf(com.joutio.player.domain.identifier.PlayerIdentifier playerId) {
        return new PlayerIdentifier(playerId.value());
    }
}

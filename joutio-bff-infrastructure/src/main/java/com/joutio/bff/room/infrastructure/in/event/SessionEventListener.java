package com.joutio.bff.room.infrastructure.in.event;

import com.joutio.bff.room.application.port.in.CancelMatchmakingUseCase;
import com.joutio.bff.room.application.port.in.EnterRoomUseCase;
import com.joutio.bff.room.application.port.in.LeaveRoomUseCase;
import com.joutio.bff.session.application.port.in.CheckChannelSubscriptionUseCase;
import com.joutio.bff.session.domain.event.ChannelSubscribed;
import com.joutio.bff.session.domain.event.ChannelUnsubscribed;
import com.joutio.bff.session.domain.event.SessionClosed;
import com.joutio.bff.session.domain.model.MatchmakingChannel;
import com.joutio.bff.session.domain.model.RoomChannel;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Les faits de session traduits en présence dans une salle ou une recherche, avec le port de lecture du contexte
 * session : un abonnement au canal d'une salle demande l'entrée (commande idempotente côté matchmaking) ; un
 * désabonnement ou une session fermée ne sort le joueur que si aucune de ses sessions ne tient plus le canal.
 */
@Component
@PrimaryAdapter
public class SessionEventListener {

    private final EnterRoomUseCase enterRoom;
    private final LeaveRoomUseCase leaveRoom;
    private final CancelMatchmakingUseCase cancelMatchmaking;
    private final CheckChannelSubscriptionUseCase subscriptions;

    public SessionEventListener(EnterRoomUseCase enterRoom,
                                LeaveRoomUseCase leaveRoom,
                                CancelMatchmakingUseCase cancelMatchmaking,
                                CheckChannelSubscriptionUseCase subscriptions) {
        this.enterRoom = enterRoom;
        this.leaveRoom = leaveRoom;
        this.cancelMatchmaking = cancelMatchmaking;
        this.subscriptions = subscriptions;
    }

    @EventListener
    public void on(ChannelSubscribed event) {
        if (event.channel() instanceof RoomChannel room) {
            enterRoom.enter(room.roomId(), matchmakingPlayerOf(event.playerId()));
        }
    }

    @EventListener
    public void on(ChannelUnsubscribed event) {
        if (!subscriptions.isSubscribed(event.playerId(), event.channel())) {
            leave(event.channel(), matchmakingPlayerOf(event.playerId()), RoomLeaveReason.LEFT);
        }
    }

    @EventListener
    public void on(SessionClosed event) {
        for (SessionChannel channel : event.closedChannels()) {
            if (!subscriptions.isSubscribed(event.playerId(), channel)) {
                leave(channel, matchmakingPlayerOf(event.playerId()), RoomLeaveReason.OFFLINE);
            }
        }
    }

    private void leave(SessionChannel channel, PlayerIdentifier playerId, RoomLeaveReason reason) {
        switch (channel) {
            case RoomChannel room -> leaveRoom.leave(room.roomId(), playerId, reason);
            case MatchmakingChannel ticket ->
                    cancelMatchmaking.cancel(ticket.ticketId(), playerId, MatchmakingCancelReason.PLAYER_LEFT);
        }
    }

    /** Le joueur tel que matchmaking le nomme. */
    private static PlayerIdentifier matchmakingPlayerOf(
            com.joutio.player.domain.identifier.PlayerIdentifier playerId) {
        return new PlayerIdentifier(playerId.value());
    }
}

package com.joutio.bff.room.application.handler.event;

import com.joutio.bff.room.application.port.in.CancelMatchmakingUseCase;
import com.joutio.bff.room.application.port.in.EnterRoomUseCase;
import com.joutio.bff.room.application.port.in.LeaveRoomUseCase;
import com.joutio.bff.room.domain.command.CancelMatchmakingCommand;
import com.joutio.bff.room.domain.command.EnterRoomCommand;
import com.joutio.bff.room.domain.command.LeaveRoomCommand;
import com.joutio.bff.room.domain.model.MatchmakingChannel;
import com.joutio.bff.room.domain.model.PresenceChannel;
import com.joutio.bff.room.domain.model.RoomChannel;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelSubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelUnsubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionClosedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import org.jmolecules.event.annotation.DomainEventHandler;

import java.time.Instant;

/**
 * Les événements de session qui concernent room, sur ses canaux de présence : le premier abonnement du joueur au canal
 * d'une salle le fait entrer (commande idempotente côté matchmaking) ; le dernier abonnement retiré le fait sortir
 * ({@code LEFT}) ou annule sa recherche ; une session fermée le sort ({@code OFFLINE}) des canaux qu'elle libère.
 */
public class SessionEventHandler {

    private final EnterRoomUseCase enterRoom;
    private final LeaveRoomUseCase leaveRoom;
    private final CancelMatchmakingUseCase cancelMatchmaking;

    public SessionEventHandler(EnterRoomUseCase enterRoom,
                               LeaveRoomUseCase leaveRoom,
                               CancelMatchmakingUseCase cancelMatchmaking) {
        this.enterRoom = enterRoom;
        this.leaveRoom = leaveRoom;
        this.cancelMatchmaking = cancelMatchmaking;
    }

    @DomainEventHandler
    public void on(ChannelSubscribedEvent event) {
        if (event.heldBefore()) {
            return;
        }
        RoomChannel.of(event.channel())
                .ifPresent(room -> enterRoom.enter(new EnterRoomCommand(room.roomId(), playerOf(event), event.subscribedAt())));
    }

    @DomainEventHandler
    public void on(ChannelUnsubscribedEvent event) {
        if (!event.stillHeld()) {
            leave(event.channel(), playerOf(event), RoomLeaveReason.LEFT, event.unsubscribedAt());
        }
    }

    @DomainEventHandler
    public void on(SessionClosedEvent event) {
        event.releasedChannels().forEach(channel ->
                leave(channel, playerOf(event), RoomLeaveReason.OFFLINE, event.closedAt()));
    }

    private void leave(SessionChannel channel, PlayerIdentifier playerId, RoomLeaveReason reason, Instant at) {
        PresenceChannel.of(channel).ifPresent(presence -> {
            switch (presence) {
                case RoomChannel room -> leaveRoom.leave(new LeaveRoomCommand(room.roomId(), playerId, reason, at));
                case MatchmakingChannel ticket -> cancelMatchmaking.cancel(
                        new CancelMatchmakingCommand(ticket.ticketId(), playerId, MatchmakingCancelReason.PLAYER_LEFT, at));
            }
        });
    }

    /** Le joueur tel que matchmaking le nomme. */
    private static PlayerIdentifier playerOf(PlayerSessionsEvent event) {
        return new PlayerIdentifier(event.playerId().value());
    }
}

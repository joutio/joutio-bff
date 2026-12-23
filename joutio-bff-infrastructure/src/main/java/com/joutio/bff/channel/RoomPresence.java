package com.joutio.bff.channel;

import com.joutio.bff.session.application.port.in.CheckChannelSubscriptionUseCase;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelSubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelUnsubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionClosedEvent;
import com.joutio.bff.session.domain.model.CheckChannelSubscriptionQuery;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.upstream.MatchmakingReads;
import com.joutio.matchmaking.domain.command.MatchmakingCommand.CancelMatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand.EnterRoomCommand;
import com.joutio.matchmaking.domain.command.RoomCommand.LeaveRoomCommand;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * La présence d'un joueur dans une salle ou une recherche, constatée sur ses canaux STOMP ({@link ScreenChannel}) :
 * le premier abonnement au canal d'une salle le fait entrer, le dernier retiré le fait sortir ({@code LEFT}) ou annule sa recherche
 * ({@code PLAYER_LEFT}), une session fermée le sort ({@code OFFLINE}) des canaux qu'elle libère.
 * <p>
 * L'entrée porte la seule intention du joueur, que matchmaking juge. La salle est lue d'abord, attendue le temps de
 * sa projection (celle d'un défi accepté naît après coup) ; un joueur qui a quitté l'écran entre-temps n'entre plus.
 * Tout refus lui est poussé sur {@code /user/queue/room-presence}. Une sortie ou une annulation vers une salle ou une recherche déjà purgées n'est
 * pas envoyée.
 */
@Component
public class RoomPresence {

    static final String REFUSALS = "/queue/room-presence";

    private static final Logger logger = LoggerFactory.getLogger(RoomPresence.class);

    private final MatchmakingReads matchmaking;
    private final CommandGateway commands;
    private final CheckChannelSubscriptionUseCase subscriptions;
    private final SimpMessagingTemplate messaging;

    public RoomPresence(MatchmakingReads matchmaking,
                        CommandGateway commands,
                        CheckChannelSubscriptionUseCase subscriptions,
                        SimpMessagingTemplate messaging) {
        this.matchmaking = matchmaking;
        this.commands = commands;
        this.subscriptions = subscriptions;
        this.messaging = messaging;
    }

    @EventListener
    public void on(ChannelSubscribedEvent event) {
        if (event.heldBefore()) {
            return;
        }
        ScreenChannel.of(event.channel())
                .filter(ScreenChannel.Room.class::isInstance)
                .map(ScreenChannel.Room.class::cast)
                .ifPresent(room -> enter(room.roomId(), playerOf(event)));
    }

    @EventListener
    public void on(ChannelUnsubscribedEvent event) {
        if (!event.stillHeld()) {
            leave(event.channel(), playerOf(event), RoomLeaveReason.LEFT);
        }
    }

    @EventListener
    public void on(SessionClosedEvent event) {
        event.releasedChannels().forEach(channel -> leave(channel, playerOf(event), RoomLeaveReason.OFFLINE));
    }

    /** L'entrée, terminée une fois faite, refusée ou abandonnée ; elle n'échoue jamais. */
    CompletableFuture<Void> enter(RoomIdentifier roomId, PlayerIdentifier playerId) {
        return matchmaking.projectedRoom(roomId)
                .thenCompose(room -> {
                    if (!onRoomScreen(roomId, playerId)) {
                        return CompletableFuture.<@Nullable RoomRefusal>completedFuture(null);
                    }
                    return room == null
                            ? CompletableFuture.completedFuture(RoomRefusal.roomNotFound(roomId))
                            : send(new EnterRoomCommand(roomId, playerId)).thenApply(_ -> (@Nullable RoomRefusal) null);
                })
                .exceptionally(RoomRefusal::of)
                .thenAccept(refusal -> {
                    if (refusal != null) {
                        refuse(roomId, playerId, refusal);
                    }
                });
    }

    private void refuse(RoomIdentifier roomId, PlayerIdentifier playerId, RoomRefusal refusal) {
        logger.info("Présence salon refusée: roomId={}, playerId={}: {}", roomId.value(), playerId.value(),
                refusal.detail());
        messaging.convertAndSendToUser(playerId.value(), REFUSALS, new Refusal(roomId.value(), refusal));
    }

    private void leave(SessionChannel channel, PlayerIdentifier playerId, RoomLeaveReason reason) {
        ScreenChannel.of(channel).ifPresent(screen -> {
            switch (screen) {
                case ScreenChannel.Room room -> leaveRoom(room.roomId(), playerId, reason);
                case ScreenChannel.Matchmaking search -> cancelSearch(search.matchmakingId(), playerId);
                case ScreenChannel.Duel _ -> {
                    // L'arène ne vaut pas présence : la session ne la tient jamais.
                }
            }
        });
    }

    private void leaveRoom(RoomIdentifier roomId, PlayerIdentifier playerId, RoomLeaveReason reason) {
        matchmaking.room(roomId).thenCompose(room -> room == null
                ? CompletableFuture.completedFuture(null)
                : send(new LeaveRoomCommand(roomId, playerId, reason)));
    }

    private void cancelSearch(MatchmakingIdentifier matchmakingId, PlayerIdentifier playerId) {
        matchmaking.matchmaking(matchmakingId).thenCompose(search -> search == null
                ? CompletableFuture.completedFuture(null)
                : send(new CancelMatchmakingCommand(matchmakingId, playerId, MatchmakingCancelReason.PLAYER_LEFT)));
    }

    private boolean onRoomScreen(RoomIdentifier roomId, PlayerIdentifier playerId) {
        var player = new com.joutio.player.domain.identifier.PlayerIdentifier(playerId.value());
        return subscriptions.isSubscribed(new CheckChannelSubscriptionQuery(player,
                new ScreenChannel.Room(roomId).sessionChannel()));
    }

    private CompletableFuture<Void> send(Object command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }

    /** Le joueur tel que matchmaking le nomme. */
    private static PlayerIdentifier playerOf(PlayerSessionsEvent event) {
        return new PlayerIdentifier(event.playerId().value());
    }

    /** Le corps poussé au joueur : {@code {"roomId", "problem": {"type", "title", "detail"}}}. */
    public record Refusal(String roomId, RoomRefusal problem) {
    }
}

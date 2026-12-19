package com.joutio.bff.room.application.service;

import com.joutio.bff.room.application.aggregate.RoomEntrant;
import com.joutio.bff.room.application.port.in.CancelMatchmakingUseCase;
import com.joutio.bff.room.application.port.in.EnterRoomUseCase;
import com.joutio.bff.room.application.port.in.LeaveRoomUseCase;
import com.joutio.bff.room.application.port.out.MatchmakingCommandPort;
import com.joutio.bff.room.application.port.out.RoomEntrantPort;
import com.joutio.bff.room.application.port.out.RoomReadPort;
import com.joutio.bff.room.application.port.out.RoomRefusalPort;
import com.joutio.bff.room.domain.command.CancelMatchmakingCommand;
import com.joutio.bff.room.domain.command.EnterRoomCommand;
import com.joutio.bff.room.domain.command.LeaveRoomCommand;
import com.joutio.bff.room.domain.model.RoomChannel;
import com.joutio.bff.room.domain.model.RoomRefusal;
import com.joutio.bff.room.domain.model.RoomRules;
import com.joutio.bff.session.application.port.in.CheckChannelSubscriptionUseCase;
import com.joutio.bff.session.domain.model.CheckChannelSubscriptionQuery;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.exception.MatchmakingProblems;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * La présence d'un joueur dans une salle ou une recherche, depuis ses abonnements. L'entrée charge le
 * {@link RoomEntrant}, le fait juger et envoie sa commande ; une salle encore inconnue est réessayée selon
 * {@link RoomRules#entryRetryDelays} tant que le joueur reste sur l'écran, tout autre refus lui est poussé. La sortie et
 * l'annulation par départ constaté sont relayées à matchmaking, une fois la salle ou le ticket lus.
 */
@Service
public class RoomPresenceService implements EnterRoomUseCase, LeaveRoomUseCase, CancelMatchmakingUseCase {

    private static final Logger logger = LoggerFactory.getLogger(RoomPresenceService.class);

    private final RoomEntrantPort entrants;
    private final RoomReadPort roomReads;
    private final MatchmakingCommandPort matchmaking;
    private final CheckChannelSubscriptionUseCase subscriptions;
    private final RoomRefusalPort refusals;
    private final List<Duration> retryDelays;

    public RoomPresenceService(RoomEntrantPort entrants,
                               RoomReadPort roomReads,
                               MatchmakingCommandPort matchmaking,
                               CheckChannelSubscriptionUseCase subscriptions,
                               RoomRefusalPort refusals,
                               Duration notFoundGrace) {
        this.entrants = entrants;
        this.roomReads = roomReads;
        this.matchmaking = matchmaking;
        this.subscriptions = subscriptions;
        this.refusals = refusals;
        this.retryDelays = RoomRules.entryRetryDelays(notFoundGrace);
    }

    /**
     * Le joueur <b>entre</b> dans la salle (premier abonnement à son canal de présence) : présence et, pour le second
     * humain d'un salon partagé, enregistrement comme invité. Le futur se termine une fois l'entrée faite ou refusée.
     */
    @Override
    public CompletableFuture<Void> enter(EnterRoomCommand command) {
        return tryEntry(command, 0);
    }

    /**
     * Le joueur n'est plus présent (dernier désabonnement, ou session fermée). La salle est lue d'abord : une salle
     * purgée répond 404, pas une {@code AggregateDeletedException} non mappée par le SDK.
     */
    @Override
    public CompletableFuture<Void> leave(LeaveRoomCommand command) {
        return roomReads.room(command.roomId()).thenCompose(room -> {
            if (room == null) {
                throw new RoomProblems.RoomNotFoundProblem(command.roomId());
            }
            return matchmaking.leave(new RoomCommand.LeaveRoomCommand(
                    command.roomId(),
                    command.playerId(),
                    command.reason(),
                    command.leftAt()));
        });
    }

    /**
     * Annulation d'une recherche, par départ constaté ({@code PLAYER_LEFT}) : un ticket purgé (état terminal et
     * rétention) répond 404 plutôt qu'une {@code AggregateDeletedException}.
     */
    @Override
    public CompletableFuture<Void> cancel(CancelMatchmakingCommand command) {
        return roomReads.matchmaking(command.ticketId()).thenCompose(ticket -> {
            if (ticket == null) {
                throw new MatchmakingProblems.MatchmakingNotFoundProblem(command.ticketId());
            }
            return matchmaking.cancel(new MatchmakingCommand.CancelMatchmakingCommand(
                    command.ticketId(),
                    command.playerId(),
                    command.reason(),
                    command.cancelledAt()));
        });
    }

    private CompletableFuture<Void> tryEntry(EnterRoomCommand command, int attempt) {
        return entrants.entrant(command)
                .thenCompose(entrant -> matchmaking.enter(entrant.handle(command)))
                .handle((_, failure) -> afterEntry(command, attempt, failure))
                .thenCompose(next -> next);
    }

    /** Entrée faite : rien de plus ; salle encore inconnue avec un réessai restant : réessai ; sinon, refus poussé. */
    private CompletableFuture<Void> afterEntry(EnterRoomCommand command, int attempt, @Nullable Throwable failure) {
        if (failure == null) {
            return CompletableFuture.completedFuture(null);
        }
        RoomRefusal refusal = RoomRefusal.of(failure);
        if (refusal.roomNotFound() && attempt < retryDelays.size()) {
            return retryEntry(command, attempt);
        }
        logger.info("Présence salon refusée: roomId={}, playerId={}: {}",
                command.roomId().value(),
                command.playerId().value(),
                refusal.detail());
        refusals.refuse(command.roomId(), command.playerId(), refusal);
        return CompletableFuture.completedFuture(null);
    }

    /** Après le délai de cette tentative, nouvelle tentative si le joueur est toujours sur l'écran de la salle. */
    private CompletableFuture<Void> retryEntry(EnterRoomCommand command, int attempt) {
        Executor afterDelay = CompletableFuture.delayedExecutor(
                retryDelays.get(attempt).toMillis(), TimeUnit.MILLISECONDS);
        return CompletableFuture.supplyAsync(() -> onRoomScreen(command), afterDelay)
                .thenCompose(onScreen -> {
                    if (!onScreen) {
                        return CompletableFuture.completedFuture(null);
                    }
                    return tryEntry(command, attempt + 1);
                });
    }

    private boolean onRoomScreen(EnterRoomCommand command) {
        com.joutio.player.domain.identifier.PlayerIdentifier player =
                new com.joutio.player.domain.identifier.PlayerIdentifier(command.playerId().value());
        RoomChannel channel = new RoomChannel(command.roomId());
        return subscriptions.isSubscribed(new CheckChannelSubscriptionQuery(player, channel.channel()));
    }
}

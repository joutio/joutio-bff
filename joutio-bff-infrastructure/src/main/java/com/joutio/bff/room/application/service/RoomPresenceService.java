package com.joutio.bff.room.application.service;

import com.joutio.bff.player.application.port.in.CheckPlayerBlockUseCase;
import com.joutio.bff.room.application.port.in.EnterRoomUseCase;
import com.joutio.bff.room.application.port.in.LeaveRoomUseCase;
import com.joutio.bff.room.application.port.out.DuelistPort;
import com.joutio.bff.room.application.port.out.MatchmakingCommandPort;
import com.joutio.bff.room.application.port.out.RoomEntrantPort;
import com.joutio.bff.room.application.port.out.RoomReadPort;
import com.joutio.bff.room.application.port.out.RoomRefusalPort;
import com.joutio.bff.room.domain.model.PlayableTopic;
import com.joutio.bff.room.domain.model.RoomChannel;
import com.joutio.bff.room.domain.model.RoomRefusal;
import com.joutio.bff.room.domain.model.RoomRules;
import com.joutio.bff.session.application.port.in.CheckChannelSubscriptionUseCase;
import com.joutio.bff.session.domain.model.CheckChannelSubscriptionQuery;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.query.Room;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * Présence d'un joueur dans une salle, constatée par ses sessions : entrée et sortie. L'instantané du joueur qui entre
 * est préparé ici, lu chez ses propriétaires, et porté par la commande : la salle ne fait aucun I/O.
 *
 * <p>Une salle encore inconnue (projection en retard sur la création) est réessayée, à délais croissants, pendant la
 * grâce et tant que le joueur reste sur l'écran de la salle ; au-delà, comme tout autre refus, le refus est poussé au
 * joueur ({@link RoomRefusalPort}).</p>
 */
@Service
public class RoomPresenceService implements EnterRoomUseCase, LeaveRoomUseCase {

    private static final Logger logger = LoggerFactory.getLogger(RoomPresenceService.class);

    /** Premier délai de réessai d'une salle encore inconnue, doublé à chaque tentative jusqu'au plafond. */
    private static final Duration FIRST_RETRY_DELAY = Duration.ofMillis(150);
    private static final Duration MAX_RETRY_DELAY = Duration.ofSeconds(1);

    private final DuelistPort duelists;
    private final RoomEntrantPort entrants;
    private final RoomReadPort roomReads;
    private final MatchmakingCommandPort matchmaking;
    private final CheckPlayerBlockUseCase blocks;
    private final CheckChannelSubscriptionUseCase subscriptions;
    private final RoomRefusalPort refusals;
    private final Duration notFoundGrace;
    private final Clock clock;

    public RoomPresenceService(DuelistPort duelists,
                               RoomEntrantPort entrants,
                               RoomReadPort roomReads,
                               MatchmakingCommandPort matchmaking,
                               CheckPlayerBlockUseCase blocks,
                               CheckChannelSubscriptionUseCase subscriptions,
                               RoomRefusalPort refusals,
                               Duration notFoundGrace,
                               Clock clock) {
        this.duelists = duelists;
        this.entrants = entrants;
        this.roomReads = roomReads;
        this.matchmaking = matchmaking;
        this.blocks = blocks;
        this.subscriptions = subscriptions;
        this.refusals = refusals;
        this.notFoundGrace = notFoundGrace;
        this.clock = clock;
    }

    /**
     * Le joueur <b>entre</b> dans la salle (premier abonnement à son canal de présence) : présence et, pour le second
     * humain d'un salon partagé, enregistrement comme invité. Le futur se termine une fois l'entrée faite ou refusée.
     */
    @Override
    public CompletableFuture<Void> enter(RoomIdentifier roomId, PlayerIdentifier playerId) {
        Instant deadline = clock.instant().plus(notFoundGrace);
        return tryEntry(roomId, playerId, deadline, FIRST_RETRY_DELAY);
    }

    /**
     * Le joueur n'est plus présent (dernier désabonnement, ou session fermée). La salle est lue d'abord : une salle
     * purgée répond 404, pas une {@code AggregateDeletedException} non mappée par le SDK.
     */
    @Override
    public CompletableFuture<Void> leave(RoomIdentifier roomId, PlayerIdentifier playerId, RoomLeaveReason reason) {
        return room(roomId).thenCompose(_ -> matchmaking.leave(new RoomCommand.LeaveRoomCommand(
                roomId,
                playerId,
                reason,
                Instant.now())));
    }

    private CompletableFuture<Void> tryEntry(RoomIdentifier roomId,
                                             PlayerIdentifier playerId,
                                             Instant deadline,
                                             Duration retryDelay) {
        return sendEntry(roomId, playerId)
                .handle((_, failure) -> afterEntry(roomId, playerId, deadline, retryDelay, failure))
                .thenCompose(next -> next);
    }

    /** Entrée faite : rien de plus ; salle encore inconnue dans la grâce : réessai ; sinon, refus poussé au joueur. */
    private CompletableFuture<Void> afterEntry(RoomIdentifier roomId,
                                               PlayerIdentifier playerId,
                                               Instant deadline,
                                               Duration retryDelay,
                                               @Nullable Throwable failure) {
        if (failure == null) {
            return CompletableFuture.completedFuture(null);
        }
        RoomRefusal refusal = RoomRefusal.of(failure);
        boolean withinGrace = !clock.instant().plus(retryDelay).isAfter(deadline);
        if (refusal.roomNotFound() && withinGrace) {
            return retryEntry(roomId, playerId, deadline, retryDelay);
        }
        logger.info("Présence salon refusée: roomId={}, playerId={}: {}",
                roomId.value(),
                playerId.value(),
                refusal.detail());
        refusals.refuse(roomId, playerId, refusal);
        return CompletableFuture.completedFuture(null);
    }

    /** Après le délai, nouvelle tentative si le joueur est toujours sur l'écran de la salle. */
    private CompletableFuture<Void> retryEntry(RoomIdentifier roomId,
                                               PlayerIdentifier playerId,
                                               Instant deadline,
                                               Duration retryDelay) {
        Executor afterDelay = CompletableFuture.delayedExecutor(retryDelay.toMillis(), TimeUnit.MILLISECONDS);
        Duration nextDelay = nextRetryDelay(retryDelay);
        return CompletableFuture.supplyAsync(() -> onRoomScreen(roomId, playerId), afterDelay)
                .thenCompose(onScreen -> {
                    if (!onScreen) {
                        return CompletableFuture.completedFuture(null);
                    }
                    return tryEntry(roomId, playerId, deadline, nextDelay);
                });
    }

    private boolean onRoomScreen(RoomIdentifier roomId, PlayerIdentifier playerId) {
        com.joutio.player.domain.identifier.PlayerIdentifier player =
                new com.joutio.player.domain.identifier.PlayerIdentifier(playerId.value());
        RoomChannel channel = new RoomChannel(roomId);
        return subscriptions.isSubscribed(new CheckChannelSubscriptionQuery(player, channel.channel()));
    }

    private static Duration nextRetryDelay(Duration retryDelay) {
        Duration doubled = retryDelay.multipliedBy(2);
        if (doubled.compareTo(MAX_RETRY_DELAY) > 0) {
            return MAX_RETRY_DELAY;
        }
        return doubled;
    }

    /** Prépare et envoie l'entrée : salle jouable, aucun blocage dans un salon partagé, instantané du joueur. */
    private CompletableFuture<Void> sendEntry(RoomIdentifier roomId, PlayerIdentifier playerId) {
        return room(roomId)
                .thenCompose(room -> playable(room)
                        .thenCompose(_ -> requireNotBlockedInSharedRoom(room, playerId.value()))
                        .thenCompose(_ -> entrant(playerId, room.topicId())))
                .thenCompose(snapshot -> matchmaking.enter(new RoomCommand.EnterRoomCommand(
                        roomId,
                        playerId,
                        snapshot,
                        Instant.now())));
    }

    /** Une partie déjà lancée se rejoint quel que soit l'état de son sujet ; sinon, le sujet doit être jouable. */
    private CompletableFuture<Void> playable(Room room) {
        if (room.gameId() != null) {
            return CompletableFuture.completedFuture(null);
        }
        return duelists.topic(room.topicId()).thenAccept(PlayableTopic::requirePlayable);
    }

    /**
     * Salon partagé d'un joueur en relation de blocage avec son initiateur : refusé, sans dire pourquoi. Une salle
     * nominative a été vérifiée à sa création.
     */
    private CompletableFuture<Void> requireNotBlockedInSharedRoom(Room room, String playerId) {
        if (room.origin() != RoomOrigin.SHARED) {
            return CompletableFuture.completedFuture(null);
        }
        String initiatorId = RoomRules.initiatorOf(room);
        if (initiatorId == null || initiatorId.equals(playerId)) {
            return CompletableFuture.completedFuture(null);
        }
        return blocks.requireNotBlocked(
                new com.joutio.player.domain.identifier.PlayerIdentifier(playerId),
                new com.joutio.player.domain.identifier.PlayerIdentifier(initiatorId));
    }

    /** Instantané du joueur qui entre, lu chez ses propriétaires ; un profil introuvable répond 404 (relais). */
    private CompletableFuture<PlayerSnapshot> entrant(PlayerIdentifier playerId, TopicIdentifier topicId) {
        return entrants.entrant(playerId, topicId).thenApply(entrant -> entrant.orElseThrow(() ->
                BffError.PLAYER_NOT_FOUND.problem().with("playerId", playerId.value())));
    }

    /** La salle, ou {@code RoomNotFoundProblem} : {@code GetRoomQuery} répond {@code null} hors projection. */
    private CompletableFuture<Room> room(RoomIdentifier roomId) {
        return roomReads.room(roomId).thenApply(room -> {
            if (room == null) {
                throw new RoomProblems.RoomNotFoundProblem(roomId);
            }
            return room;
        });
    }
}

package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameParticipant;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.AccountStatusRules;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserStatus;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomParticipant;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.TopicProgress;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Salles : préparation des commandes de création du catalogue ({@code create-challenge}, {@code create-room},
 * {@code create-bot-room}), entrée et départ (présence STOMP, première et dernière session du joueur dans la salle).
 * La salle se lit au catalogue ({@code room}) ; les salles du joueur connecté par {@code GET /api/rooms}. Un défi est
 * une salle {@code INVITED} : l'invité l'accepte ou la refuse. Les données préparées sont lues chez leur propriétaire,
 * sans cache.
 */
@Service
public class RoomService {

    /** Corps de {@code create-challenge} : {@code gameId}, la partie terminée d'origine d'une revanche. */
    public record ChallengeRequest(@NotBlank @Size(max = 255) String topicId,
                                   @NotBlank @Size(max = 255) String opponentId,
                                   @Nullable @Size(max = 255) String gameId) {
    }

    /** Corps de {@code create-room} : un salon partagé par lien. */
    public record RoomRequest(@NotBlank String topicId) {
    }

    /** Corps de {@code create-bot-room} : difficulté optionnelle, {@code NORMAL} par défaut. */
    public record BotRoomRequest(@NotBlank String topicId, @Nullable BotDifficulty difficulty) {
    }

    private final QueryGateway queryGateway;
    private final CommandGateway commandGateway;
    private final UserBlockService userBlockService;
    private final DuelCreationGuard duelCreationGuard;

    public RoomService(QueryGateway queryGateway,
                       CommandGateway commandGateway,
                       UserBlockService userBlockService,
                       DuelCreationGuard duelCreationGuard) {
        this.queryGateway = queryGateway;
        this.commandGateway = commandGateway;
        this.userBlockService = userBlockService;
        this.duelCreationGuard = duelCreationGuard;
    }

    /**
     * Défi (ou revanche si {@code gameId}) : la salle naît {@code INVITED}, l'invité répond. L'adversaire doit exister
     * et être actif (statut lu chez identity, puis profil chez player), le sujet jouable, aucun blocage entre les
     * deux, et la garde de création respectée. C'est le seul point où le blocage est vérifié pour une salle
     * nominative : un blocage ultérieur annule la salle (matchmaking).
     */
    public CompletableFuture<RoomCommand.CreateRoomCommand> challenge(String challengerId, ChallengeRequest request) {
        boolean rematch = request.gameId() != null && !request.gameId().isBlank();
        String opponentId = request.opponentId();
        return queryGateway.query(
                        new UserQuery.GetUserStatusQuery(new UserIdentifier(opponentId)),
                        QueryResponseTypes.instanceOf(UserStatus.class))
                .exceptionally(_ -> null)
                .thenCompose(status -> {
                    requireActiveOpponent(status, opponentId);
                    return profile(opponentId);
                })
                .thenCompose(_ -> TopicPlayability.requirePlayable(queryGateway, request.topicId()))
                .thenCompose(_ -> userBlockService.requireNotBlocked(challengerId, opponentId))
                .thenCompose(_ -> {
                    if (rematch) {
                        return validateRematch(challengerId, request);
                    }
                    return CompletableFuture.<Void>completedFuture(null);
                })
                .thenCompose(_ -> duelCreationGuard.ensureChallengeAllowed(challengerId, opponentId, request.topicId()))
                .thenApply(_ -> {
                    RoomOrigin origin = RoomOrigin.CHALLENGE;
                    GameIdentifier sourceGameId = null;
                    if (rematch) {
                        origin = RoomOrigin.REMATCH;
                        sourceGameId = new GameIdentifier(request.gameId());
                    }
                    return new RoomCommand.CreateRoomCommand(
                            newRoomId(),
                            new TopicIdentifier(request.topicId()),
                            new PlayerIdentifier(challengerId),
                            new PlayerIdentifier(opponentId),
                            origin,
                            null,
                            sourceGameId,
                            Instant.now());
                });
    }

    private static void requireActiveOpponent(@Nullable UserStatus status, String opponentId) {
        if (status == null) {
            return;
        }
        if (status.status() == AccountStatus.DELETED) {
            throw BffError.CHALLENGE_OPPONENT_DELETED.problem().with("opponentId", opponentId);
        }
        if (AccountStatusRules.isSuspended(status.status(), status.suspendedUntil(), Instant.now())) {
            throw BffError.CHALLENGE_OPPONENT_SUSPENDED.problem().with("opponentId", opponentId);
        }
    }

    /**
     * Revanche : la partie d'origine existe (404 via le problème game), le lanceur y a joué, c'est un duel entre
     * humains et {@code opponentId} est l'autre joueur.
     */
    private CompletableFuture<Void> validateRematch(String challengerId, ChallengeRequest request) {
        String gameId = request.gameId();
        return queryGateway.query(
                        new GameQuery.GetGameQuery(new com.joutio.game.domain.identifier.GameIdentifier(gameId)),
                        QueryResponseTypes.instanceOf(Game.class))
                .thenApply(game -> GameService.found(game, gameId))
                .thenAccept(game -> {
                    GameParticipant challenger = participant(game, challengerId);
                    if (challenger == null) {
                        throw BffError.REMATCH_NOT_ALLOWED.problem()
                                .with("gameId", gameId)
                                .with("playerId", challengerId);
                    }
                    for (GameParticipant participant : game.participants()) {
                        if (participant.type() == PlayerType.BOT) {
                            throw BffError.INVALID_REMATCH.problem("A bot duel cannot be rematched with a challenge");
                        }
                    }
                    if (participant(game, request.opponentId()) == null) {
                        throw BffError.INVALID_REMATCH.problem(
                                "opponentId must be the other player of the source game");
                    }
                });
    }

    private static @Nullable GameParticipant participant(Game game, String playerId) {
        for (GameParticipant participant : game.participants()) {
            if (participant.playerId().value().equals(playerId)) {
                return participant;
            }
        }
        return null;
    }

    /** Salon partagé par lien : le premier qui entre devient l'adversaire. */
    public CompletableFuture<RoomCommand.CreateRoomCommand> room(String playerId, RoomRequest request) {
        return TopicPlayability.requirePlayable(queryGateway, request.topicId())
                .thenCompose(_ -> duelCreationGuard.ensureRoomAllowed(playerId, request.topicId()))
                .thenApply(_ -> new RoomCommand.CreateRoomCommand(
                        newRoomId(),
                        new TopicIdentifier(request.topicId()),
                        new PlayerIdentifier(playerId),
                        null,
                        RoomOrigin.SHARED,
                        null,
                        null,
                        Instant.now()));
    }

    /**
     * Salle contre le bot : le second joueur est le bot, présent dès la création. Un salon privé ouvert sur le même
     * sujet ne bloque pas l'entraînement : seuls les salons bot sont comptés dans leur quota.
     */
    public CompletableFuture<RoomCommand.CreateRoomCommand> botRoom(String playerId, BotRoomRequest request) {
        BotDifficulty difficulty = request.difficulty();
        if (difficulty == null) {
            difficulty = BotDifficulty.NORMAL;
        }
        BotDifficulty chosen = difficulty;
        return TopicPlayability.requirePlayable(queryGateway, request.topicId())
                .thenCompose(_ -> duelCreationGuard.ensureBotRoomAllowed(playerId))
                .thenApply(_ -> new RoomCommand.CreateRoomCommand(
                        newRoomId(),
                        new TopicIdentifier(request.topicId()),
                        new PlayerIdentifier(playerId),
                        new PlayerIdentifier(JoutioConstants.SYSTEM_USER_ID),
                        RoomOrigin.BOT,
                        chosen,
                        null,
                        Instant.now()));
    }

    /**
     * Le joueur <b>entre</b> dans la salle (première session STOMP sur son canal de présence) : présence et, pour le
     * second humain d'un salon partagé, enregistrement comme invité. L'instantané du joueur est préparé ici, lu chez
     * ses propriétaires, et porté par la commande : la salle ne fait aucun I/O.
     */
    public CompletableFuture<Void> enter(String roomId, String playerId) {
        return room(roomId)
                .thenCompose(room -> playable(room)
                        .thenCompose(_ -> requireNotBlockedInSharedRoom(room, playerId))
                        .thenCompose(_ -> snapshot(playerId, room.topicId().value())))
                .thenCompose(snapshot -> commandGateway.send(new RoomCommand.EnterRoomCommand(
                        new RoomIdentifier(roomId),
                        new PlayerIdentifier(playerId),
                        snapshot,
                        Instant.now())))
                .thenAccept(_ -> {
                });
    }

    private CompletableFuture<Void> playable(Room room) {
        if (room.gameId() != null) {
            return CompletableFuture.completedFuture(null);
        }
        return TopicPlayability.requirePlayable(queryGateway, room.topicId().value());
    }

    /**
     * Salon partagé d'un joueur en relation de blocage avec son initiateur : refusé, sans dire pourquoi. Une salle
     * nominative a été vérifiée à sa création.
     */
    private CompletableFuture<Void> requireNotBlockedInSharedRoom(Room room, String playerId) {
        if (room.origin() != RoomOrigin.SHARED) {
            return CompletableFuture.completedFuture(null);
        }
        String initiatorId = initiatorOf(room);
        if (initiatorId == null || initiatorId.equals(playerId)) {
            return CompletableFuture.completedFuture(null);
        }
        return userBlockService.requireNotBlocked(playerId, initiatorId);
    }

    /**
     * Instantané du joueur qui entre, lu chez ses propriétaires. Une progression absente ne bloque pas l'entrée
     * (Elo absent et XP de sujet 0), un profil introuvable, si.
     */
    CompletableFuture<PlayerSnapshot> snapshot(String playerId, String topicId) {
        CompletableFuture<PlayerProfile> profile = profile(playerId);
        CompletableFuture<Language> language = language(playerId);
        CompletableFuture<@Nullable DuelProgress> progression = progression(playerId).exceptionally(_ -> null);
        CompletableFuture<@Nullable TopicProgress> topicProgress = queryGateway.query(
                        new ProgressionQuery.GetTopicProgressQuery(
                                new com.joutio.progression.domain.identifier.PlayerIdentifier(playerId),
                                new com.joutio.progression.domain.identifier.TopicIdentifier(topicId)),
                        QueryResponseTypes.instanceOf(TopicProgress.class))
                .exceptionally(_ -> null);
        return CompletableFuture.allOf(profile, language, progression, topicProgress).thenApply(_ -> {
            int xp = 0;
            TopicProgress topic = topicProgress.join();
            if (topic != null) {
                xp = Math.max(0, topic.xp().value());
            }
            return new PlayerSnapshot(
                    new PlayerName(profile.join().pseudonym().value()),
                    language.join(),
                    new TopicXp(xp),
                    rating(progression.join()));
        });
    }

    static @Nullable Rating rating(@Nullable DuelProgress progress) {
        if (progress == null) {
            return null;
        }
        return new Rating(Math.max(0, progress.rating().value()));
    }

    CompletableFuture<PlayerProfile> profile(String playerId) {
        return queryGateway.query(
                        new ProfileQuery.GetProfileQuery(new com.joutio.player.domain.identifier.PlayerIdentifier(playerId)),
                        QueryResponseTypes.instanceOf(PlayerProfile.class))
                .thenApply(profile -> {
                    if (profile == null) {
                        throw BffError.PLAYER_NOT_FOUND.problem().with("playerId", playerId);
                    }
                    return profile;
                });
    }

    CompletableFuture<Language> language(String playerId) {
        return queryGateway.query(
                        new ProfileQuery.GetProfileSettingsQuery(
                                new com.joutio.player.domain.identifier.PlayerIdentifier(playerId)),
                        QueryResponseTypes.instanceOf(PlayerSettings.class))
                .thenApply(PlayerSettings::language);
    }

    CompletableFuture<DuelProgress> progression(String playerId) {
        return queryGateway.query(
                new ProgressionQuery.GetDuelProgressQuery(
                        new com.joutio.progression.domain.identifier.PlayerIdentifier(playerId)),
                QueryResponseTypes.instanceOf(DuelProgress.class));
    }

    /**
     * Le joueur n'est plus présent (dernière session STOMP partie). La salle est lue d'abord : une salle purgée
     * répond 404, pas une {@code AggregateDeletedException} non mappée par le SDK.
     */
    public CompletableFuture<Void> leave(String roomId, String playerId, RoomLeaveReason reason) {
        return room(roomId)
                .thenCompose(_ -> commandGateway.send(new RoomCommand.LeaveRoomCommand(
                        new RoomIdentifier(roomId),
                        new PlayerIdentifier(playerId),
                        reason,
                        Instant.now())))
                .thenAccept(_ -> {
                });
    }

    /** Salles non terminales du joueur, lues une fois. */
    public CompletableFuture<List<Room>> rooms(String playerId) {
        return queryGateway.query(
                new RoomQuery.GetRoomsByPlayerQuery(new PlayerIdentifier(playerId)),
                QueryResponseTypes.multipleInstancesOf(Room.class));
    }

    /** L'initiateur de la salle, ou {@code null}. */
    static @Nullable String initiatorOf(Room room) {
        return participantOf(room, RoomParticipantRole.INITIATOR);
    }

    /** L'invité nommé de la salle, ou {@code null}. */
    static @Nullable String inviteeOf(Room room) {
        return participantOf(room, RoomParticipantRole.INVITEE);
    }

    private static @Nullable String participantOf(Room room, RoomParticipantRole role) {
        for (RoomParticipant participant : room.participants()) {
            if (participant.role() == role) {
                return participant.playerId().value();
            }
        }
        return null;
    }

    /** La salle, ou {@code RoomNotFoundProblem} : {@code GetRoomQuery} répond {@code null} hors projection. */
    private CompletableFuture<Room> room(String roomId) {
        RoomIdentifier id = new RoomIdentifier(roomId);
        return queryGateway.query(new RoomQuery.GetRoomQuery(id), QueryResponseTypes.instanceOf(Room.class))
                .thenApply(room -> {
                    if (room == null) {
                        throw new RoomProblems.RoomNotFoundProblem(id);
                    }
                    return room;
                });
    }

    private static RoomIdentifier newRoomId() {
        return new RoomIdentifier(UUID.randomUUID().toString());
    }
}

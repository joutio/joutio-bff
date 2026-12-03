package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.AccountStatusRules;
import com.joutio.identity.domain.model.PlayerStatusResponse;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.player.domain.model.ProfileSettingsResponse;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.exception.ProfileProblems;
import com.joutio.progression.domain.query.ProgressionQuery;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import com.joutio.game.domain.model.BotDifficulty;
import com.joutio.game.domain.model.Game;
import com.joutio.game.domain.model.GamePlayerType;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.exception.RoomExceptions;
import com.joutio.matchmaking.domain.model.Room;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomPlayer;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.progression.domain.model.ProgressionResponse;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.model.ProfileResponse;
import com.joutio.progression.domain.model.TopicProgressResponse;

import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Salles : préparation des commandes de création du catalogue ({@code create-challenge}, {@code create-room},
 * {@code create-bot-room}), apparition et départ (présence STOMP), flux d'événements. La salle se lit au catalogue
 * ({@code room}, {@code rooms-by-player}). Un défi est une salle {@code INVITED} : l'invité l'accepte ou la refuse. Le
 * lien de partage se compose côté client ({@code go.joutio.com/j/{roomId}}). Les données préparées sont lues chez
 * leur propriétaire, sans cache.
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

    public RoomService(QueryGateway queryGateway, CommandGateway commandGateway, UserBlockService userBlockService,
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
        return queryGateway.query(new UserQuery.GetPlayerStatusQuery(request.opponentId()),
                        QueryResponseTypes.instanceOf(PlayerStatusResponse.class))
                .exceptionally(_ -> null)
                .thenCompose(status -> {
                    if (status != null && status.status() == AccountStatus.DELETED) {
                        throw BffError.CHALLENGE_OPPONENT_DELETED.problem().with("opponentId", request.opponentId());
                    }
                    if (status != null && AccountStatusRules.isSuspended(status.status(), status.suspendedUntil(),
                            Instant.now())) {
                        throw BffError.CHALLENGE_OPPONENT_SUSPENDED.problem().with("opponentId", request.opponentId());
                    }
                    return profile(request.opponentId());
                })
                .thenCompose(_ -> TopicPlayability.requirePlayable(queryGateway, request.topicId()))
                .thenCompose(_ -> userBlockService.requireNotBlocked(challengerId, request.opponentId()))
                .thenCompose(_ -> rematch ? validateRematch(challengerId, request)
                        : CompletableFuture.completedFuture(null))
                .thenCompose(_ -> duelCreationGuard.ensureChallengeAllowed(
                        challengerId, request.opponentId(), request.topicId()))
                .thenApply(_ -> new RoomCommand.CreateRoomCommand(UUID.randomUUID().toString(), request.topicId(),
                        challengerId, request.opponentId(), false, null,
                        rematch ? RoomOrigin.REMATCH : RoomOrigin.CHALLENGE, rematch ? request.gameId() : null));
    }

    /**
     * Revanche : la partie d'origine existe (404 via le problème game), le lanceur y a joué, c'est un duel entre
     * humains et {@code opponentId} est l'autre joueur.
     */
    private CompletableFuture<Void> validateRematch(String challengerId, ChallengeRequest request) {
        return queryGateway
                .query(new GameQuery.GetGameQuery(request.gameId()), QueryResponseTypes.instanceOf(Game.class))
                .thenApply(game -> GameService.found(game, request.gameId()))
                .thenAccept(game -> {
                    boolean participated = challengerId.equals(game.player1Id()) || challengerId.equals(game.player2Id());
                    if (!participated) {
                        throw BffError.REMATCH_NOT_ALLOWED.problem()
                                .with("gameId", request.gameId())
                                .with("playerId", challengerId);
                    }
                    if (GamePlayerType.BOT.equals(game.opponent())) {
                        throw BffError.INVALID_REMATCH.problem("A bot duel cannot be rematched with a challenge");
                    }
                    String opponentId = challengerId.equals(game.player1Id()) ? game.player2Id() : game.player1Id();
                    if (!opponentId.equals(request.opponentId())) {
                        throw BffError.INVALID_REMATCH.problem(
                                "opponentId must be the other player of the source game");
                    }
                });
    }

    /** Salon partagé par lien : le premier qui entre devient l'adversaire. */
    public CompletableFuture<RoomCommand.CreateRoomCommand> room(String playerId, RoomRequest request) {
        return TopicPlayability.requirePlayable(queryGateway, request.topicId())
                .thenCompose(_ -> duelCreationGuard.ensureRoomAllowed(playerId, request.topicId()))
                .thenApply(_ -> new RoomCommand.CreateRoomCommand(UUID.randomUUID().toString(), request.topicId(),
                        playerId, null, false, null, RoomOrigin.SHARED, null));
    }

    /**
     * Salle contre le bot : le second joueur est le bot, joint automatiquement par la saga salle. Un salon privé
     * ouvert sur le même sujet ne bloque pas l'entraînement : seuls les salons bot sont comptés dans leur quota.
     */
    public CompletableFuture<RoomCommand.CreateRoomCommand> botRoom(String playerId, BotRoomRequest request) {
        BotDifficulty difficulty = BotDifficulty.fromOrDefault(request.difficulty());
        return TopicPlayability.requirePlayable(queryGateway, request.topicId())
                .thenCompose(_ -> duelCreationGuard.ensureBotRoomAllowed(playerId))
                .thenApply(_ -> new RoomCommand.CreateRoomCommand(UUID.randomUUID().toString(), request.topicId(),
                        playerId, JoutioConstants.SYSTEM_USER_ID, true, difficulty.name(), RoomOrigin.BOT, null));
    }

    /**
     * Le joueur <b>apparaît</b> dans la salle (canal de présence du salon, {@code presenceId} = session STOMP) :
     * présence temps réel et, pour le second humain, enregistrement comme participant. Le {@code RoomPlayer} est préparé
     * ici, lu chez ses propriétaires, et porté par la commande : la salle ne fait aucun I/O.
     */
    public CompletableFuture<Void> join(String roomId, String playerId, String presenceId) {
        return room(roomId)
                .thenCompose(room -> (room.gameId() == null
                        ? TopicPlayability.requirePlayable(queryGateway, room.topicId())
                        : CompletableFuture.<Void>completedFuture(null))
                        // Salon partagé d'un joueur en relation de blocage : refusé, sans dire pourquoi. Une salle
                        // nominative a été vérifiée à sa création.
                        .thenCompose(_ -> room.origin() != RoomOrigin.SHARED || playerId.equals(room.initiatorId())
                                ? CompletableFuture.<Void>completedFuture(null)
                                : userBlockService.requireNotBlocked(playerId, room.initiatorId()))
                        .thenCompose(_ -> roomPlayer(playerId, room.topicId())))
                .thenCompose(player -> commandGateway.send(
                        new RoomCommand.JoinRoomCommand(roomId, playerId, player, presenceId)))
                .thenAccept(_ -> {});
    }

    /**
     * Snapshot de profil du joueur qui apparaît, lu chez ses propriétaires. Une progression absente ne bloque pas
     * l'entrée (repli Elo nul et XP de sujet 0), un profil introuvable, si.
     */
    CompletableFuture<RoomPlayer> roomPlayer(String playerId, String topicId) {
        CompletableFuture<ProfileResponse> profile = profile(playerId);
        CompletableFuture<Language> language = language(playerId);
        CompletableFuture<ProgressionResponse> progression = progression(playerId).exceptionally(_ -> null);
        CompletableFuture<TopicProgressResponse> topicProgress = queryGateway.query(
                        new ProgressionQuery.GetTopicProgressQuery(
                                ProgressionQuery.GetTopicProgressQuery.key(playerId, topicId)),
                        QueryResponseTypes.instanceOf(TopicProgressResponse.class))
                .exceptionally(_ -> null);
        return CompletableFuture.allOf(profile, language, progression, topicProgress).thenApply(_ -> {
            ProgressionResponse progress = progression.join();
            TopicProgressResponse topic = topicProgress.join();
            return new RoomPlayer(profile.join().userId(), profile.join().pseudonym(), language.join(),
                    topic == null ? 0 : Math.max(0, topic.xp()), progress == null ? null : progress.rating());
        });
    }

    CompletableFuture<ProfileResponse> profile(String userId) {
        return queryGateway.query(new ProfileQuery.GetProfileQuery(userId),
                        QueryResponseTypes.instanceOf(ProfileResponse.class))
                .thenApply(profile -> {
                    if (profile == null) {
                        throw new ProfileProblems.ProfileNotFoundProblem(userId);
                    }
                    return profile;
                });
    }

    CompletableFuture<Language> language(String userId) {
        return queryGateway.query(new ProfileQuery.GetProfileSettingsQuery(userId),
                        QueryResponseTypes.instanceOf(ProfileSettingsResponse.class))
                .thenApply(ProfileSettingsResponse::language);
    }

    CompletableFuture<ProgressionResponse> progression(String userId) {
        return queryGateway.query(new ProgressionQuery.GetPlayerProgressionQuery(userId),
                QueryResponseTypes.instanceOf(ProgressionResponse.class));
    }

    /**
     * Le joueur n'est plus présent ({@code PresenceChannelListener}). La salle est lue d'abord : une salle purgée
     * répond 404, pas une {@code AggregateDeletedException} non mappée par le SDK.
     */
    public CompletableFuture<Void> leave(String roomId, String playerId, String presenceId, RoomLeaveReason reason) {
        return room(roomId)
                .thenCompose(_ -> commandGateway.send(
                        new RoomCommand.LeaveRoomCommand(roomId, playerId, presenceId, reason)))
                .thenAccept(_ -> {});
    }

    /** Salles non terminales du joueur, lues une fois. */
    public CompletableFuture<List<Room>> rooms(String playerId) {
        return queryGateway.query(new RoomQuery.GetRoomsByPlayerQuery(playerId),
                QueryResponseTypes.multipleInstancesOf(Room.class));
    }

    /** La salle, ou {@code RoomNotFoundProblem} : {@code GetRoomQuery} répond {@code null} hors projection. */
    private CompletableFuture<Room> room(String roomId) {
        return queryGateway.query(new RoomQuery.GetRoomQuery(roomId), QueryResponseTypes.instanceOf(Room.class))
                .thenApply(room -> {
                    if (room == null) {
                        throw new RoomExceptions.RoomNotFoundProblem(roomId);
                    }
                    return room;
                });
    }
}

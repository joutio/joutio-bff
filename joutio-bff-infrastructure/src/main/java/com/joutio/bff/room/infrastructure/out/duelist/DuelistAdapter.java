package com.joutio.bff.room.infrastructure.out.duelist;

import com.joutio.bff.room.application.aggregate.Duelist;
import com.joutio.bff.room.application.port.out.DuelistPort;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateBotRoomCommand;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateChallengeCommand;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateSharedRoomCommand;
import com.joutio.bff.room.domain.command.DuelistCommand.EnterMatchmakingCommand;
import com.joutio.bff.room.domain.command.DuelistCommand;
import com.joutio.bff.room.domain.model.DuelLimits;
import com.joutio.bff.room.domain.model.DuelTargets;
import com.joutio.bff.room.domain.model.GameSeat;
import com.joutio.bff.room.domain.model.OpenRoom;
import com.joutio.bff.room.domain.model.OpponentStatus;
import com.joutio.bff.room.domain.model.PlayableTopic;
import com.joutio.bff.room.domain.model.RematchSource;
import com.joutio.bff.room.domain.model.RoomRules;
import com.joutio.bff.room.domain.model.TopicCoverage;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameParticipant;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserStatus;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.QuestionLanguageCoverage;
import com.joutio.theme.domain.query.QuestionQuery;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Compose l'état d'un duelliste et ce que vise sa création, lus chez leurs propriétaires en parallèle : Premium
 * (le joueur connecté, résolu par le contexte session), salles (matchmaking), blocages et langue (player), Elo (progression), statut de
 * l'adversaire (identity), sujet et couverture (theme), partie d'origine (game). Traduit les records servis en value
 * objects du contexte room ; le duelliste est rendu en agrégat {@link Duelist}.
 */
@Component
@SecondaryAdapter
public class DuelistAdapter implements DuelistPort {

    private final QueryGateway queryGateway;
    private final DuelLimits limits;

    public DuelistAdapter(QueryGateway queryGateway, DuelLimits limits) {
        this.queryGateway = queryGateway;
        this.limits = limits;
    }

    /** Une progression absente ou illisible ne bloque rien : Elo absent. */
    @Override
    public CompletableFuture<Duelist> duelist(DuelistCommand command) {
        PlayerIdentifier playerId = command.duelistId();
        com.joutio.player.domain.identifier.PlayerIdentifier player =
                new com.joutio.player.domain.identifier.PlayerIdentifier(playerId.value());
        CompletableFuture<List<Room>> rooms = queryGateway.query(
                new RoomQuery.GetRoomsByPlayerQuery(playerId),
                QueryResponseTypes.multipleInstancesOf(Room.class));
        CompletableFuture<List<com.joutio.player.domain.identifier.PlayerIdentifier>> blocked = queryGateway.query(
                new RelationQuery.GetBlockRelationsQuery(player),
                QueryResponseTypes.multipleInstancesOf(com.joutio.player.domain.identifier.PlayerIdentifier.class));
        CompletableFuture<PlayerSettings> settings = queryGateway.query(
                new ProfileQuery.GetProfileSettingsQuery(player),
                QueryResponseTypes.instanceOf(PlayerSettings.class));
        com.joutio.progression.domain.identifier.PlayerIdentifier progressionPlayer =
                new com.joutio.progression.domain.identifier.PlayerIdentifier(playerId.value());
        CompletableFuture<@Nullable DuelProgress> progression = queryGateway.query(
                        new ProgressionQuery.GetDuelProgressQuery(progressionPlayer),
                        QueryResponseTypes.instanceOf(DuelProgress.class))
                .exceptionally(_ -> null);
        CompletableFuture<DuelTargets> targets = targets(command);
        return CompletableFuture.allOf(rooms, blocked, settings, progression, targets).thenApply(_ ->
                Duelist.restore(
                        playerId,
                        command.duelist().premium(),
                        limits,
                        rooms.join().stream().map(OpenRoom::of).toList(),
                        blockRelations(blocked.join()),
                        RoomRules.rating(progression.join()),
                        settings.join().language(),
                        targets.join()));
    }

    /** Ce que vise la commande : toujours le sujet, l'adversaire et la partie d'origine d'un défi, la couverture d'une recherche. */
    private CompletableFuture<DuelTargets> targets(DuelistCommand command) {
        CompletableFuture<PlayableTopic> topic = topic(command.topicId());
        CompletableFuture<List<OpponentStatus>> opponents = CompletableFuture.completedFuture(List.of());
        CompletableFuture<List<RematchSource>> sourceGames = CompletableFuture.completedFuture(List.of());
        CompletableFuture<List<TopicCoverage>> coverages = CompletableFuture.completedFuture(List.of());
        switch (command) {
            case CreateChallengeCommand challenge -> {
                opponents = opponent(challenge.opponentId()).thenApply(List::of);
                if (challenge.sourceGameId() != null) {
                    sourceGames = sourceGame(challenge.sourceGameId());
                }
            }
            case EnterMatchmakingCommand matchmaking -> coverages = coverage(matchmaking.topicId()).thenApply(List::of);
            case CreateSharedRoomCommand _, CreateBotRoomCommand _ -> {
            }
        }
        CompletableFuture<List<OpponentStatus>> opponentsRead = opponents;
        CompletableFuture<List<RematchSource>> sourceGamesRead = sourceGames;
        CompletableFuture<List<TopicCoverage>> coveragesRead = coverages;
        return CompletableFuture.allOf(topic, opponentsRead, sourceGamesRead, coveragesRead).thenApply(_ ->
                new DuelTargets(List.of(topic.join()), opponentsRead.join(), sourceGamesRead.join(), coveragesRead.join()));
    }

    /** Un statut de compte illisible ne bloque pas le défi ; le profil, lui, doit exister. */
    private CompletableFuture<OpponentStatus> opponent(PlayerIdentifier opponentId) {
        CompletableFuture<@Nullable UserStatus> status = queryGateway.query(
                        new UserQuery.GetUserStatusQuery(new UserIdentifier(opponentId.value())),
                        QueryResponseTypes.instanceOf(UserStatus.class))
                .exceptionally(_ -> null);
        CompletableFuture<PlayerProfile> profile = queryGateway.query(
                new ProfileQuery.GetProfileQuery(new com.joutio.player.domain.identifier.PlayerIdentifier(opponentId.value())),
                QueryResponseTypes.instanceOf(PlayerProfile.class));
        return status.thenCombine(profile, (account, found) -> opponentStatus(opponentId, account, found));
    }

    private CompletableFuture<PlayableTopic> topic(TopicIdentifier topicId) {
        com.joutio.theme.domain.identifier.TopicIdentifier themeTopicId =
                new com.joutio.theme.domain.identifier.TopicIdentifier(topicId.value());
        return queryGateway.query(
                        new TopicQuery.GetTopicQuery(themeTopicId),
                        QueryResponseTypes.instanceOf(Topic.class))
                .thenApply(topic -> {
                    TopicStatus status = null;
                    if (topic != null) {
                        status = topic.status();
                    }
                    return new PlayableTopic(topicId, status);
                });
    }

    /** Theme → modèle local de matchmaking : un {@code *-domain} ne dépend jamais d'un autre service. */
    private CompletableFuture<TopicCoverage> coverage(TopicIdentifier topicId) {
        com.joutio.theme.domain.identifier.TopicIdentifier themeTopicId =
                new com.joutio.theme.domain.identifier.TopicIdentifier(topicId.value());
        return queryGateway.query(
                        new QuestionQuery.GetTopicLanguageCoverageQuery(themeTopicId),
                        QueryResponseTypes.multipleInstancesOf(QuestionLanguageCoverage.class))
                .thenApply(coverage -> new TopicCoverage(topicId, coverageOf(coverage)));
    }

    /** La partie d'origine d'une revanche ; aucune tant que game ne l'a pas projetée. */
    private CompletableFuture<List<RematchSource>> sourceGame(GameIdentifier gameId) {
        return queryGateway.query(
                        new GameQuery.GetGameQuery(new com.joutio.game.domain.identifier.GameIdentifier(gameId.value())),
                        QueryResponseTypes.instanceOf(Game.class))
                .thenApply(game -> Optional.ofNullable(game).map(found -> rematchSourceOf(gameId, found)).stream().toList());
    }

    private static OpponentStatus opponentStatus(PlayerIdentifier opponentId,
                                                 @Nullable UserStatus account,
                                                 @Nullable PlayerProfile profile) {
        if (account == null) {
            return new OpponentStatus(opponentId, null, null, profile != null);
        }
        return new OpponentStatus(opponentId, account.status(), account.suspendedUntil(), profile != null);
    }

    private static Set<PlayerIdentifier> blockRelations(List<com.joutio.player.domain.identifier.PlayerIdentifier> players) {
        Set<PlayerIdentifier> values = new HashSet<>();
        for (com.joutio.player.domain.identifier.PlayerIdentifier player : players) {
            values.add(new PlayerIdentifier(player.value()));
        }
        return values;
    }

    private static TopicLanguageCoverage coverageOf(List<QuestionLanguageCoverage> coverage) {
        return new TopicLanguageCoverage(coverage.stream()
                .map(entry -> new TopicLanguageCoverage.LanguageCoverage(entry.languages(), entry.approvedCount()))
                .toList());
    }

    private static RematchSource rematchSourceOf(GameIdentifier gameId, Game game) {
        List<GameSeat> seats = game.participants().stream()
                .map(DuelistAdapter::seatOf)
                .toList();
        return new RematchSource(gameId, seats);
    }

    private static GameSeat seatOf(GameParticipant participant) {
        boolean bot = participant.type() == PlayerType.BOT;
        return new GameSeat(new PlayerIdentifier(participant.playerId().value()), bot);
    }
}

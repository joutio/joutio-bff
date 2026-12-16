package com.joutio.bff.room.infrastructure.out.duelist;

import com.joutio.bff.player.domain.port.out.PlayerProfilePort;
import com.joutio.bff.player.domain.port.out.ProgressionPort;
import com.joutio.bff.premium.domain.port.in.ReadPremiumUseCase;
import com.joutio.bff.room.domain.model.DuelLimits;
import com.joutio.bff.room.domain.model.DuelistSnapshot;
import com.joutio.bff.room.domain.model.GameSeat;
import com.joutio.bff.room.domain.model.OpenRoom;
import com.joutio.bff.room.domain.model.OpponentStatus;
import com.joutio.bff.room.domain.model.PlayableTopic;
import com.joutio.bff.room.domain.model.RematchSource;
import com.joutio.bff.room.domain.model.RoomRules;
import com.joutio.bff.room.domain.port.out.DuelistPort;
import com.joutio.bff.topic.domain.port.out.TopicReadPort;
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
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.QuestionLanguageCoverage;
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
 * (identity, par le contexte premium), salles (matchmaking), blocages et langue (player), Elo (progression), statut de
 * l'adversaire (identity), sujet et couverture (theme), partie d'origine (game). Traduit les records servis en value
 * objects du contexte room.
 */
@Component
@SecondaryAdapter
public class DuelistAdapter implements DuelistPort {

    private final QueryGateway queryGateway;
    private final ReadPremiumUseCase premiums;
    private final PlayerProfilePort players;
    private final ProgressionPort progressions;
    private final TopicReadPort topics;
    private final DuelLimits limits;

    public DuelistAdapter(QueryGateway queryGateway,
                          ReadPremiumUseCase premiums,
                          PlayerProfilePort players,
                          ProgressionPort progressions,
                          TopicReadPort topics,
                          DuelLimits limits) {
        this.queryGateway = queryGateway;
        this.premiums = premiums;
        this.players = players;
        this.progressions = progressions;
        this.topics = topics;
        this.limits = limits;
    }

    /** Une progression absente ou illisible ne bloque rien : Elo absent. */
    @Override
    public CompletableFuture<DuelistSnapshot> duelist(PlayerIdentifier playerId) {
        com.joutio.player.domain.identifier.PlayerIdentifier player =
                new com.joutio.player.domain.identifier.PlayerIdentifier(playerId.value());
        CompletableFuture<Boolean> premium = premiums.premium(new UserIdentifier(playerId.value()));
        CompletableFuture<List<Room>> rooms = queryGateway.query(
                new RoomQuery.GetRoomsByPlayerQuery(playerId),
                QueryResponseTypes.multipleInstancesOf(Room.class));
        CompletableFuture<List<com.joutio.player.domain.identifier.PlayerIdentifier>> blocked =
                players.blockRelations(player);
        CompletableFuture<PlayerSettings> settings = players.settings(player);
        CompletableFuture<@Nullable DuelProgress> progression = progressions
                .duelProgress(new com.joutio.progression.domain.identifier.PlayerIdentifier(playerId.value()))
                .exceptionally(_ -> null);
        return CompletableFuture.allOf(premium, rooms, blocked, settings, progression).thenApply(_ ->
                new DuelistSnapshot(
                        playerId,
                        premium.join(),
                        limits,
                        rooms.join().stream().map(OpenRoom::of).toList(),
                        blockRelations(blocked.join()),
                        RoomRules.rating(progression.join()),
                        settings.join().language()));
    }

    /** Un statut de compte illisible ne bloque pas le défi ; le profil, lui, doit exister. */
    @Override
    public CompletableFuture<OpponentStatus> opponent(PlayerIdentifier opponentId) {
        CompletableFuture<@Nullable UserStatus> status = queryGateway.query(
                        new UserQuery.GetUserStatusQuery(new UserIdentifier(opponentId.value())),
                        QueryResponseTypes.instanceOf(UserStatus.class))
                .exceptionally(_ -> null);
        CompletableFuture<PlayerProfile> profile =
                players.profile(new com.joutio.player.domain.identifier.PlayerIdentifier(opponentId.value()));
        return status.thenCombine(profile, (account, found) -> opponentStatus(opponentId, account, found));
    }

    @Override
    public CompletableFuture<PlayableTopic> topic(TopicIdentifier topicId) {
        return topics.topic(new com.joutio.theme.domain.identifier.TopicIdentifier(topicId.value()))
                .thenApply(topic -> {
                    TopicStatus status = null;
                    if (topic != null) {
                        status = topic.status();
                    }
                    return new PlayableTopic(topicId, status);
                });
    }

    /** Theme → modèle local de matchmaking : un {@code *-domain} ne dépend jamais d'un autre service. */
    @Override
    public CompletableFuture<TopicLanguageCoverage> coverage(TopicIdentifier topicId) {
        return topics.languageCoverage(new com.joutio.theme.domain.identifier.TopicIdentifier(topicId.value()))
                .thenApply(DuelistAdapter::coverageOf);
    }

    @Override
    public CompletableFuture<Optional<RematchSource>> rematchSource(GameIdentifier gameId) {
        return queryGateway.query(
                        new GameQuery.GetGameQuery(new com.joutio.game.domain.identifier.GameIdentifier(gameId.value())),
                        QueryResponseTypes.instanceOf(Game.class))
                .thenApply(game -> Optional.ofNullable(game).map(found -> rematchSourceOf(gameId, found)));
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

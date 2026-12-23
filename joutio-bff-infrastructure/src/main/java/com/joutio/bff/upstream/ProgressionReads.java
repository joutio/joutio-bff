package com.joutio.bff.upstream;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.progression.domain.identifier.GameIdentifier;
import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.identifier.TopicIdentifier;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.ActivityDay;
import com.joutio.progression.domain.query.ActivityQuery;
import com.joutio.progression.domain.query.BadgeCollection;
import com.joutio.progression.domain.query.BadgeProgress;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.GameReward;
import com.joutio.progression.domain.query.GameXp;
import com.joutio.progression.domain.query.PlayerRewards;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.RewardQuery;
import com.joutio.progression.domain.query.TitleUnlock;
import com.joutio.progression.domain.query.TopicProgress;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Bilan des duels, sujets joués, titres, badges, récompenses, récompenses des duels et activité, tels que progression
 * les sert.
 */
@Component
public class ProgressionReads {

    private final QueryGateway queries;

    public ProgressionReads(QueryGateway queries) {
        this.queries = queries;
    }

    /** Le bilan des duels du joueur (Elo, duels classés), initial avant tout duel. */
    public CompletableFuture<DuelProgress> duel(UserIdentifier playerId) {
        return queries.query(new ProgressionQuery.GetDuelProgressQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(DuelProgress.class));
    }

    /** Le bilan des duels du joueur à chaque changement, à partir de maintenant. */
    public Flux<DuelProgress> watchDuel(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new ProgressionQuery.GetDuelProgressQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(DuelProgress.class), QueryResponseTypes.instanceOf(DuelProgress.class));
    }

    /** Chaque jour d'activité du joueur qui change, à partir de maintenant. */
    public Flux<ActivityDay> watchActivity(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new ActivityQuery.WatchActivityQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(ActivityDay.class), QueryResponseTypes.instanceOf(ActivityDay.class));
    }

    /** L'activité du joueur : sa série du jour et ses jours actifs entre {@code from} et {@code to}. */
    public CompletableFuture<Activity> activity(UserIdentifier playerId, LocalDate from, LocalDate to) {
        return queries.query(new ActivityQuery.GetActivityQuery(playerOf(playerId), from, to),
                QueryResponseTypes.instanceOf(Activity.class));
    }

    /** Ce que la partie a rapporté au joueur, {@code null} tant que rien n'est compté et pour un entraînement. */
    public CompletableFuture<@Nullable GameReward> gameReward(String playerId, String gameId) {
        return queries.query(new ProgressionQuery.GetGameRewardQuery(new PlayerIdentifier(playerId),
                new GameIdentifier(gameId)), QueryResponseTypes.instanceOf(GameReward.class));
    }

    /** La progression du joueur dans le sujet (XP, duels), initiale avant tout duel. */
    public CompletableFuture<TopicProgress> topicProgress(UserIdentifier playerId, String topicId) {
        return queries.query(new ProgressionQuery.GetTopicProgressQuery(playerOf(playerId),
                new TopicIdentifier(topicId)), QueryResponseTypes.instanceOf(TopicProgress.class));
    }

    /**
     * Chaque récompense de duel du joueur qui change, et celle de son adversaire quand son duel est compté, à partir
     * de maintenant.
     */
    public Flux<GameReward> watchGameRewards(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new ProgressionQuery.WatchGameRewardsQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(GameReward.class), QueryResponseTypes.instanceOf(GameReward.class));
    }

    /** La collection de badges du joueur : tout le catalogue, avec la progression de chaque compteur. */
    public CompletableFuture<BadgeCollection> badges(String playerId) {
        return queries.query(new ProgressionQuery.GetBadgeCollectionQuery(new PlayerIdentifier(playerId)),
                QueryResponseTypes.instanceOf(BadgeCollection.class));
    }

    /** Une page des titres du joueur, filtrée et triée par {@code request}. */
    public CompletableFuture<SearchResponse<TitleUnlock>> titles(UserIdentifier playerId, SearchRequest request) {
        return queries.query(new ProgressionQuery.SearchTitlesQuery(playerOf(playerId), request),
                QueryResponseTypes.searchResponseOf(TitleUnlock.class));
    }

    /** Une page des sujets joués par le joueur, triée par {@code request}. */
    public CompletableFuture<SearchResponse<TopicProgress>> playedTopics(UserIdentifier playerId,
                                                                        SearchRequest request) {
        return queries.query(new ProgressionQuery.SearchTopicProgressQuery(playerOf(playerId), request),
                QueryResponseTypes.searchResponseOf(TopicProgress.class));
    }

    /** L'XP et la variation d'Elo du joueur sur ces parties ; une partie sans récompense comptée est absente. */
    public CompletableFuture<List<GameXp>> gamesXp(UserIdentifier playerId, Collection<String> gameIds) {
        if (gameIds.isEmpty()) {
            return CompletableFuture.completedFuture(List.of());
        }
        List<GameIdentifier> ids = gameIds.stream().distinct().map(GameIdentifier::new).toList();
        return queries.query(new ProgressionQuery.GetGamesXpQuery(playerOf(playerId), ids),
                QueryResponseTypes.multipleInstancesOf(GameXp.class));
    }

    /** Les récompenses débloquées par le joueur, vides avant la première. */
    public CompletableFuture<PlayerRewards> rewards(UserIdentifier playerId) {
        return queries.query(new RewardQuery.GetRewardsQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(PlayerRewards.class));
    }

    /** Les compteurs et badges du joueur à chaque changement, à partir de maintenant. */
    public Flux<BadgeProgress> watchBadges(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new ProgressionQuery.GetBadgeProgressQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(BadgeProgress.class), QueryResponseTypes.instanceOf(BadgeProgress.class));
    }

    /** Chaque titre débloqué par le joueur, à partir de maintenant. */
    public Flux<TitleUnlock> watchTitles(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new ProgressionQuery.WatchTitlesQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(TitleUnlock.class), QueryResponseTypes.instanceOf(TitleUnlock.class));
    }

    private static PlayerIdentifier playerOf(UserIdentifier userId) {
        return new PlayerIdentifier(userId.value());
    }
}

package com.joutio.bff.application;

import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameOutcome;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.game.domain.query.HeadToHead;
import com.joutio.identity.domain.query.AccountPolicy;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.notification.domain.query.Notification;
import com.joutio.notification.domain.query.NotificationPreferences;
import com.joutio.notification.domain.query.NotificationQuery;
import com.joutio.player.domain.query.PlayerBlock;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.PseudonymAvailability;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.ActivityQuery;
import com.joutio.progression.domain.query.BadgeCollection;
import com.joutio.progression.domain.query.GameXp;
import com.joutio.progression.domain.query.PlayerTitles;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.TopicProgress;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Lectures d'un joueur hors catalogue (fenêtrées, paginées ou calculées à la demande) : chacune relaie <b>une</b>
 * requête de son service propriétaire, sans composition ni mapping ; une liste paginée traduit ses paramètres en
 * {@link SearchRequest} ({@link Searches}). Les noms des sujets et des adversaires sont composés par le client à partir
 * des ids.
 */
@Service
public class PlayerReads {

    /** Tri de l'historique d'un joueur. */
    public enum GameHistorySort {
        /** Les plus récentes d'abord. */
        RECENT,
        /** Les meilleurs scores du joueur d'abord. */
        SCORE
    }

    /** Sens d'une liste de suivis. */
    public enum FollowDirection {
        /** Les joueurs que suit le joueur. */
        FOLLOWING,
        /** Ses abonnés. */
        FOLLOWERS
    }

    private final QueryGateway queryGateway;

    public PlayerReads(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    /** Les règles du compte en vigueur, communes à tous les joueurs. */
    public CompletableFuture<AccountPolicy> accountPolicy() {
        return queryGateway.query(new UserQuery.GetAccountPolicyQuery(), QueryResponseTypes.instanceOf(AccountPolicy.class));
    }

    /** Pseudonyme en saisie ; le pseudonyme actuel du joueur est « disponible ». */
    public CompletableFuture<PseudonymAvailability> pseudonymAvailability(String viewerId, String pseudonym) {
        ProfileQuery.CheckPseudonymAvailabilityQuery query = new ProfileQuery.CheckPseudonymAvailabilityQuery(
                pseudonym,
                new com.joutio.player.domain.identifier.PlayerIdentifier(viewerId));
        return queryGateway.query(query, QueryResponseTypes.instanceOf(PseudonymAvailability.class));
    }

    /** Activité journalière et séries, sur la fenêtre demandée. */
    public CompletableFuture<Activity> activity(String userId, LocalDate from, LocalDate to) {
        ActivityQuery.GetActivityQuery query = new ActivityQuery.GetActivityQuery(progressionPlayer(userId), from, to);
        return queryGateway.query(query, QueryResponseTypes.instanceOf(Activity.class));
    }

    public CompletableFuture<PlayerTitles> titles(String userId) {
        return queryGateway.query(new ProgressionQuery.GetTitlesQuery(progressionPlayer(userId)),
                QueryResponseTypes.instanceOf(PlayerTitles.class));
    }

    public CompletableFuture<BadgeCollection> badges(String userId) {
        return queryGateway.query(new ProgressionQuery.GetBadgeCollectionQuery(progressionPlayer(userId)),
                QueryResponseTypes.instanceOf(BadgeCollection.class));
    }

    /** Parties et XP par sujet (donut « Sujets joués »). */
    public CompletableFuture<List<TopicProgress>> topics(String userId) {
        return queryGateway.query(new ProgressionQuery.GetTopicProgressionsQuery(progressionPlayer(userId)),
                QueryResponseTypes.multipleInstancesOf(TopicProgress.class));
    }

    /** Historique paginé : filtres et tri appliqués par game. */
    public CompletableFuture<SearchResponse<Game>> games(String userId,
                                                       @Nullable String topicId,
                                                       @Nullable String opponentId,
                                                       @Nullable PlayerType opponentType,
                                                       @Nullable GameOutcome outcome,
                                                       GameHistorySort sort,
                                                       int page,
                                                       int size) {
        List<FilterRequest> filters = new ArrayList<>();
        if (topicId != null) {
            filters.add(Searches.equalTo("topicId", topicId));
        }
        if (opponentId != null) {
            filters.add(Searches.equalTo("opponentId", opponentId));
        }
        if (opponentType != null) {
            filters.add(Searches.equalTo("opponentType", opponentType.name()));
        }
        if (outcome != null) {
            filters.add(Searches.equalTo("outcome", outcome.name()));
        }
        SortRequest order = Searches.descending("createdAt");
        if (sort == GameHistorySort.SCORE) {
            order = Searches.descending("score");
        }
        GameQuery.GetPlayerHistoryQuery query = new GameQuery.GetPlayerHistoryQuery(
                new com.joutio.game.domain.identifier.PlayerIdentifier(userId),
                Searches.of(filters, order, page, size));
        return queryGateway.query(query, QueryResponseTypes.searchResponseOf(Game.class));
    }

    /** XP et variation d'Elo gagnées par le joueur sur ces parties (historique). */
    public CompletableFuture<List<GameXp>> gamesXp(String userId, List<String> gameIds) {
        if (gameIds.isEmpty()) {
            return CompletableFuture.completedFuture(List.of());
        }
        List<com.joutio.progression.domain.identifier.GameIdentifier> games = gameIds.stream()
                .map(com.joutio.progression.domain.identifier.GameIdentifier::new)
                .toList();
        return queryGateway.query(new ProgressionQuery.GetGamesXpQuery(progressionPlayer(userId), games),
                QueryResponseTypes.multipleInstancesOf(GameXp.class));
    }

    /** Abonnements ou abonnés d'un joueur, les plus récemment suivis d'abord. */
    public CompletableFuture<SearchResponse<PlayerFollow>> follows(String userId, FollowDirection direction, int page,
                                                                  int size) {
        String property = "followerId";
        if (direction == FollowDirection.FOLLOWERS) {
            property = "followedId";
        }
        SearchRequest request = Searches.of(
                List.of(Searches.equalTo(property, userId)),
                Searches.descending("changedAt"),
                page,
                size);
        return queryGateway.query(new RelationQuery.GetFollowsQuery(request),
                QueryResponseTypes.searchResponseOf(PlayerFollow.class));
    }

    /** Bilan des duels terminés de {@code userId} contre {@code against}, compté par game. */
    public CompletableFuture<HeadToHead> headToHead(String userId, String against) {
        GameQuery.GetHeadToHeadQuery query = new GameQuery.GetHeadToHeadQuery(
                new com.joutio.game.domain.identifier.PlayerIdentifier(userId),
                new com.joutio.game.domain.identifier.PlayerIdentifier(against));
        return queryGateway.query(query, QueryResponseTypes.instanceOf(HeadToHead.class));
    }

    /** Une page de la boîte, la plus récente d'abord, relue à l'ouverture ; la pastille est {@code notification-inbox}. */
    public CompletableFuture<SearchResponse<Notification>> notifications(String userId, boolean unreadOnly, int page,
                                                                        int size) {
        List<FilterRequest> filters = new ArrayList<>();
        if (unreadOnly) {
            filters.add(Searches.equalTo("unread", true));
        }
        SearchRequest request = Searches.of(filters, Searches.descending("createdAt"), page, size);
        NotificationQuery.SearchNotificationsQuery query = new NotificationQuery.SearchNotificationsQuery(
                new com.joutio.notification.domain.identifier.PlayerIdentifier(userId),
                request);
        return queryGateway.query(query, QueryResponseTypes.searchResponseOf(Notification.class));
    }

    /** Les catégories coupées ; toutes les autres sont actives. */
    public CompletableFuture<NotificationPreferences> notificationPreferences(String userId) {
        NotificationQuery.GetNotificationPreferencesQuery query = new NotificationQuery.GetNotificationPreferencesQuery(
                new com.joutio.notification.domain.identifier.PlayerIdentifier(userId));
        return queryGateway.query(query, QueryResponseTypes.instanceOf(NotificationPreferences.class));
    }

    /** Joueurs bloqués par le joueur, plus récents d'abord. */
    public CompletableFuture<List<PlayerBlock>> blocked(String userId) {
        RelationQuery.GetBlockedPlayersQuery query = new RelationQuery.GetBlockedPlayersQuery(
                new com.joutio.player.domain.identifier.PlayerIdentifier(userId));
        return queryGateway.query(query, QueryResponseTypes.multipleInstancesOf(PlayerBlock.class));
    }

    private static com.joutio.progression.domain.identifier.PlayerIdentifier progressionPlayer(String userId) {
        return new com.joutio.progression.domain.identifier.PlayerIdentifier(userId);
    }
}

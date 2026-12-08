package com.joutio.bff.application;

import com.joutio.game.domain.model.GameHistoryOutcome;
import com.joutio.game.domain.model.GameHistorySort;
import com.joutio.game.domain.model.GamePlayerType;
import com.joutio.game.domain.model.HeadToHead;
import com.joutio.game.domain.model.PlayerGamesPage;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.identity.domain.model.AccountPolicy;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.notification.domain.model.NotificationPage;
import com.joutio.notification.domain.model.NotificationPreference;
import com.joutio.notification.domain.query.NotificationQuery;
import com.joutio.progression.domain.model.ActivityView;
import com.joutio.progression.domain.model.BadgeCollectionResponse;
import com.joutio.progression.domain.model.GameXp;
import com.joutio.player.domain.model.FollowDirection;
import com.joutio.player.domain.model.FollowPage;
import com.joutio.player.domain.model.PlayerBlock;
import com.joutio.player.domain.model.PseudonymAvailability;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.progression.domain.model.TitlesResponse;
import com.joutio.progression.domain.model.TopicProgress;
import com.joutio.progression.domain.query.ActivityQuery;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.progression.domain.query.ProgressionQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Lectures d'un joueur hors catalogue (fenêtrées, paginées ou calculées à la demande) : chacune relaie <b>une</b>
 * requête de son service propriétaire, sans composition ni mapping. Les noms des sujets et des adversaires sont
 * composés par le client à partir des ids.
 */
@Service
public class PlayerReads {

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
        return queryGateway.query(new ProfileQuery.CheckPseudonymAvailabilityQuery(pseudonym, viewerId),
                QueryResponseTypes.instanceOf(PseudonymAvailability.class));
    }

    /** Activité journalière et séries, sur la fenêtre demandée. */
    public CompletableFuture<ActivityView> activity(String userId, LocalDate from, LocalDate to) {
        return queryGateway.query(new ActivityQuery.GetActivityQuery(userId, from, to),
                QueryResponseTypes.instanceOf(ActivityView.class));
    }

    public CompletableFuture<TitlesResponse> titles(String userId) {
        return queryGateway.query(new ProgressionQuery.GetTitlesQuery(userId),
                QueryResponseTypes.instanceOf(TitlesResponse.class));
    }

    public CompletableFuture<BadgeCollectionResponse> badges(String userId) {
        return queryGateway.query(new ProgressionQuery.GetBadgeCollectionQuery(userId),
                QueryResponseTypes.instanceOf(BadgeCollectionResponse.class));
    }

    /** Parties et XP par sujet (donut « Sujets joués »). */
    public CompletableFuture<List<TopicProgress>> topics(String userId) {
        return queryGateway.query(new ProgressionQuery.GetTopicProgressionsQuery(userId),
                QueryResponseTypes.multipleInstancesOf(TopicProgress.class));
    }

    /** Historique paginé, filtres et tri appliqués par game. */
    public CompletableFuture<PlayerGamesPage> games(String userId, String topicId, String opponentId,
                                                         GamePlayerType opponentType, GameHistoryOutcome outcome,
                                                         GameHistorySort sort, int page, int size) {
        return queryGateway.query(new GameQuery.GetPlayerHistoryQuery(userId, topicId, opponentId, opponentType,
                outcome, sort, page, size), QueryResponseTypes.instanceOf(PlayerGamesPage.class));
    }

    /** XP gagnée par le joueur sur ces parties (historique). */
    public CompletableFuture<List<GameXp>> gamesXp(String userId, List<String> gameIds) {
        return gameIds.isEmpty() ? CompletableFuture.completedFuture(List.of())
                : queryGateway.query(new ProgressionQuery.GetGamesXpQuery(userId, gameIds),
                        QueryResponseTypes.multipleInstancesOf(GameXp.class));
    }

    /** Abonnements ou abonnés d'un joueur, en ids, les plus récemment suivis d'abord. */
    public CompletableFuture<FollowPage> follows(String userId, FollowDirection direction, int page, int size) {
        return queryGateway.query(new RelationQuery.GetFollowsQuery(userId, direction, page, size),
                QueryResponseTypes.instanceOf(FollowPage.class));
    }

    /** Bilan des duels terminés de {@code userId} contre {@code against}, compté par game. */
    public CompletableFuture<HeadToHead> headToHead(String userId, String against) {
        return queryGateway.query(new GameQuery.GetHeadToHeadQuery(userId, against),
                QueryResponseTypes.instanceOf(HeadToHead.class));
    }

    /** Une page de l'inbox, relue à l'ouverture ; le compteur de non-lues est la ressource {@code unread-notifications}. */
    public CompletableFuture<NotificationPage> notifications(String userId, boolean unreadOnly, int page,
                                                                     int size) {
        return queryGateway.query(new NotificationQuery.GetNotificationsQuery(userId, unreadOnly, page, size),
                QueryResponseTypes.instanceOf(NotificationPage.class));
    }

    /** Une préférence par catégorie, activée par défaut. */
    public CompletableFuture<List<NotificationPreference>> notificationPreferences(String userId) {
        return queryGateway.query(new NotificationQuery.GetNotificationPreferencesQuery(userId),
                QueryResponseTypes.multipleInstancesOf(NotificationPreference.class));
    }

    /** Joueurs bloqués par le joueur, plus récents d'abord. */
    public CompletableFuture<List<PlayerBlock>> blocked(String userId) {
        return queryGateway.query(new RelationQuery.GetBlockedPlayersQuery(userId),
                QueryResponseTypes.multipleInstancesOf(PlayerBlock.class));
    }
}

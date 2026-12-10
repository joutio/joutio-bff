package com.joutio.bff.application;

import com.joutio.bff.infrastructure.in.api.request.LeaderboardPeriod;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.identifier.TopicIdentifier;
import com.joutio.leaderboard.domain.query.LeaderboardEntry;
import com.joutio.leaderboard.domain.query.LeaderboardQuery;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.theme.domain.query.QuestionReportQuery;
import com.joutio.theme.domain.query.ReportedQuestion;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Lectures d'un sujet hors catalogue, non vivantes : chacune relaie une requête de son service propriétaire, sans
 * composition. Le client compose la fiche (ressources {@code topic}, {@code topic-popularity}, {@code topic-follow},
 * {@code topic-progress}, rang, complétion) et les entrées du classement (ids et XP, profils par la ressource
 * {@code profile}). Les listes se lisent une fois ; chaque élément se suit ensuite par sa requête unitaire.
 */
@Service
public class TopicReads {

    /** Classement d'un sujet : une page et le rang du lecteur, lus chez leaderboard. */
    public record Board(SearchResponse<LeaderboardEntry> page, @Nullable LeaderboardRank me) {
    }

    private final QueryGateway queryGateway;
    private final LeaderboardScopeService scopes;

    public TopicReads(QueryGateway queryGateway, LeaderboardScopeService scopes) {
        this.queryGateway = queryGateway;
        this.scopes = scopes;
    }

    /** Les suivis en cours du joueur, les plus récents d'abord ; chacun se suit par {@code topic-follow}. */
    public CompletableFuture<List<PlayerTopicFollow>> followed(String userId) {
        RelationQuery.GetFollowedTopicsQuery query = new RelationQuery.GetFollowedTopicsQuery(
                new com.joutio.player.domain.identifier.PlayerIdentifier(userId));
        return queryGateway.query(query, QueryResponseTypes.multipleInstancesOf(PlayerTopicFollow.class));
    }

    /** Les sujets dont le joueur est membre, brouillons compris ; chacun se suit par {@code topic}. */
    public CompletableFuture<List<Topic>> memberTopics(String userId) {
        TopicQuery.GetTopicsByMemberQuery query = new TopicQuery.GetTopicsByMemberQuery(
                new com.joutio.theme.domain.identifier.PlayerIdentifier(userId));
        return queryGateway.query(query, QueryResponseTypes.multipleInstancesOf(Topic.class));
    }

    /**
     * Les questions signalées du sujet, pour son créateur et ses administrateurs (theme refuse les autres) ; chaque fil
     * se suit par {@code question-report-thread}.
     */
    public CompletableFuture<List<ReportedQuestion>> reportedQuestions(String viewerId, String topicId) {
        QuestionReportQuery.GetReportedQuestionsQuery query = new QuestionReportQuery.GetReportedQuestionsQuery(
                new com.joutio.theme.domain.identifier.PlayerIdentifier(viewerId),
                new com.joutio.theme.domain.identifier.TopicIdentifier(topicId));
        return queryGateway.query(query, QueryResponseTypes.multipleInstancesOf(ReportedQuestion.class));
    }

    /** Rang du lecteur dans le classement depuis toujours, vide s'il n'y figure pas. */
    public CompletableFuture<Optional<LeaderboardRank>> rank(String topicId, String viewerId) {
        LeaderboardQuery.GetTopicRankQuery query = new LeaderboardQuery.GetTopicRankQuery(
                new TopicIdentifier(topicId),
                new PlayerIdentifier(viewerId),
                com.joutio.leaderboard.domain.model.LeaderboardPeriod.allTime(),
                com.joutio.leaderboard.domain.model.LeaderboardScope.world());
        return queryGateway.query(query, QueryResponseTypes.optionalInstanceOf(LeaderboardRank.class));
    }

    /** Questions distinctes du sujet auxquelles le lecteur a répondu. */
    public CompletableFuture<Integer> completion(String viewerId, String topicId) {
        GameQuery.GetTopicCompletionQuery query = new GameQuery.GetTopicCompletionQuery(
                new com.joutio.game.domain.identifier.PlayerIdentifier(viewerId),
                new com.joutio.game.domain.identifier.TopicIdentifier(topicId));
        return queryGateway.query(query, QueryResponseTypes.instanceOf(Integer.class));
    }

    /**
     * Une page du classement et le rang du lecteur, dans la portée demandée ({@link LeaderboardScopeService}) ; le
     * mois absent d'un classement mensuel est le mois courant (UTC).
     */
    public CompletableFuture<Board> board(String viewerId,
                                          String topicId,
                                          LeaderboardPeriod period,
                                          @Nullable YearMonth month,
                                          LeaderboardScope scope,
                                          int page,
                                          int size) {
        com.joutio.leaderboard.domain.model.LeaderboardPeriod resolved = period(period, month);
        TopicIdentifier topic = new TopicIdentifier(topicId);
        return scopes.resolve(scope, viewerId).thenCompose(filter -> {
            CompletableFuture<SearchResponse<LeaderboardEntry>> pageFuture = queryGateway.query(
                    new LeaderboardQuery.GetTopicLeaderboardQuery(topic, resolved, filter, page, size),
                    QueryResponseTypes.searchResponseOf(LeaderboardEntry.class));
            CompletableFuture<Optional<LeaderboardRank>> meFuture = queryGateway.query(
                    new LeaderboardQuery.GetTopicRankQuery(topic, new PlayerIdentifier(viewerId), resolved, filter),
                    QueryResponseTypes.optionalInstanceOf(LeaderboardRank.class));
            return pageFuture.thenCombine(meFuture, (entries, me) -> new Board(entries, me.orElse(null)));
        });
    }

    private static com.joutio.leaderboard.domain.model.LeaderboardPeriod period(LeaderboardPeriod period,
                                                                                @Nullable YearMonth month) {
        if (period == LeaderboardPeriod.ALL_TIME) {
            return com.joutio.leaderboard.domain.model.LeaderboardPeriod.allTime();
        }
        if (month == null) {
            return com.joutio.leaderboard.domain.model.LeaderboardPeriod.monthOf(Instant.now());
        }
        return com.joutio.leaderboard.domain.model.LeaderboardPeriod.of(month);
    }
}

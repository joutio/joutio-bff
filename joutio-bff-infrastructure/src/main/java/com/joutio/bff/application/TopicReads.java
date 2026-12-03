package com.joutio.bff.application;

import com.joutio.bff.infrastructure.in.api.request.LeaderboardPeriod;
import com.joutio.bff.infrastructure.in.api.request.LeaderboardScope;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.leaderboard.domain.model.LeaderboardPage;
import com.joutio.leaderboard.domain.model.LeaderboardRank;
import com.joutio.leaderboard.domain.model.LeaderboardRules;
import com.joutio.leaderboard.domain.query.LeaderboardQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.model.ReportedQuestion;
import com.joutio.theme.domain.model.Topic;
import com.joutio.theme.domain.model.TopicFollow;
import com.joutio.theme.domain.query.QuestionReportQuery;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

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
    public record Board(LeaderboardPage page, LeaderboardRank me) {
    }

    private final QueryGateway queryGateway;
    private final LeaderboardScopeService scopes;

    public TopicReads(QueryGateway queryGateway, LeaderboardScopeService scopes) {
        this.queryGateway = queryGateway;
        this.scopes = scopes;
    }


    /** Les suivis en cours du joueur, les plus récents d'abord ; chacun se suit par {@code topic-follow}. */
    public CompletableFuture<List<TopicFollow>> followed(String userId) {
        return queryGateway.query(new TopicQuery.GetFollowedTopicsQuery(userId),
                QueryResponseTypes.multipleInstancesOf(TopicFollow.class));
    }

    /** Les sujets dont le joueur est membre, brouillons compris ; chacun se suit par {@code topic}. */
    public CompletableFuture<List<Topic>> memberTopics(String userId) {
        return queryGateway.query(new TopicQuery.GetTopicsByMemberQuery(userId),
                QueryResponseTypes.multipleInstancesOf(Topic.class));
    }

    /**
     * Les questions signalées du sujet, pour son créateur et ses administrateurs (theme refuse les autres) ; chaque fil
     * se suit par {@code question-report-thread}.
     */
    public CompletableFuture<List<ReportedQuestion>> reportedQuestions(String viewerId, String topicId) {
        return queryGateway.query(new QuestionReportQuery.GetReportedQuestionsQuery(viewerId, topicId),
                QueryResponseTypes.multipleInstancesOf(ReportedQuestion.class));
    }

    /** Rang du lecteur dans le classement depuis toujours, vide s'il n'y figure pas. */
    public CompletableFuture<Optional<LeaderboardRank>> rank(String topicId, String viewerId) {
        return queryGateway.query(new LeaderboardQuery.GetTopicRankQuery(topicId, viewerId, false,
                LeaderboardRules.currentMonth(), null, null), QueryResponseTypes.optionalInstanceOf(LeaderboardRank.class));
    }

    /** Questions distinctes du sujet auxquelles le lecteur a répondu. */
    public CompletableFuture<Integer> completion(String viewerId, String topicId) {
        return queryGateway.query(new GameQuery.GetTopicCompletionQuery(viewerId, topicId),
                QueryResponseTypes.instanceOf(Integer.class));
    }

    /** Une page du classement et le rang du lecteur, dans la portée demandée ({@link LeaderboardScopeService}). */
    public CompletableFuture<Board> board(String viewerId, String topicId, LeaderboardPeriod period, String month,
                                          LeaderboardScope scope, int page, int size) {
        boolean monthly = period == LeaderboardPeriod.MONTHLY;
        String resolvedMonth = monthly ? (month == null || month.isBlank() ? LeaderboardRules.currentMonth() : month)
                : null;
        return scopes.resolve(scope.name(), viewerId).thenCompose(filter -> {
            CompletableFuture<LeaderboardPage> pageFuture = queryGateway.query(
                    new LeaderboardQuery.TopByTopicQuery(topicId, monthly, resolvedMonth, page, size,
                            filter.memberIds(), filter.country()),
                    QueryResponseTypes.instanceOf(LeaderboardPage.class));
            CompletableFuture<Optional<LeaderboardRank>> meFuture = queryGateway.query(
                    new LeaderboardQuery.GetTopicRankQuery(topicId, viewerId, monthly, resolvedMonth,
                            filter.memberIds(), filter.country()),
                    QueryResponseTypes.optionalInstanceOf(LeaderboardRank.class));
            return pageFuture.thenCombine(meFuture, (board, me) -> new Board(board, me.orElse(null)));
        });
    }
}

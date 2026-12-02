package com.joutio.bff.application;

import com.joutio.bff.infrastructure.in.api.request.LeaderboardPeriod;
import com.joutio.bff.infrastructure.in.api.request.LeaderboardScope;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.leaderboard.domain.model.LeaderboardPage;
import com.joutio.leaderboard.domain.model.LeaderboardRank;
import com.joutio.leaderboard.domain.model.LeaderboardRules;
import com.joutio.leaderboard.domain.query.LeaderboardQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Lectures d'un sujet hors catalogue, non vivantes : chacune relaie une requête de son service propriétaire, sans
 * composition. Le client compose la fiche (ressources {@code topic}, {@code topic-stats}, {@code topic-team},
 * {@code topic-progress}, suivi, rang, complétion) et les entrées du classement (ids et XP, profils par la ressource {@code profile}).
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

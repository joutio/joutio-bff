package com.joutio.bff.leaderboard.infrastructure.out.leaderboard;

import com.joutio.bff.leaderboard.application.port.out.LeaderboardReadPort;
import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.identifier.TopicIdentifier;
import com.joutio.leaderboard.domain.model.LeaderboardPeriod;
import com.joutio.leaderboard.domain.model.LeaderboardScope;
import com.joutio.leaderboard.domain.query.LeaderboardEntry;
import com.joutio.leaderboard.domain.query.LeaderboardQuery;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Les classements par le bus de requêtes de leaderboard. */
@Component
@SecondaryAdapter
public class LeaderboardReadAdapter implements LeaderboardReadPort {

    private final QueryGateway queryGateway;

    public LeaderboardReadAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<SearchResponse<LeaderboardEntry>> page(TopicIdentifier topicId,
                                                                    LeaderboardPeriod period,
                                                                    LeaderboardScope scope,
                                                                    int page,
                                                                    int size) {
        LeaderboardQuery.GetTopicLeaderboardQuery query = new LeaderboardQuery.GetTopicLeaderboardQuery(
                topicId,
                period,
                scope,
                page,
                size);
        return queryGateway.query(query, QueryResponseTypes.searchResponseOf(LeaderboardEntry.class));
    }

    @Override
    public CompletableFuture<Optional<LeaderboardRank>> rank(TopicIdentifier topicId,
                                                             PlayerIdentifier playerId,
                                                             LeaderboardPeriod period,
                                                             LeaderboardScope scope) {
        LeaderboardQuery.GetTopicRankQuery query = new LeaderboardQuery.GetTopicRankQuery(
                topicId,
                playerId,
                period,
                scope);
        return queryGateway.query(query, QueryResponseTypes.optionalInstanceOf(LeaderboardRank.class));
    }
}

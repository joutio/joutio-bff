package com.joutio.bff.upstream;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.identifier.TopicIdentifier;
import com.joutio.leaderboard.domain.model.LeaderboardPeriod;
import com.joutio.leaderboard.domain.model.LeaderboardScope;
import com.joutio.leaderboard.domain.query.LeaderboardQuery;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Les classements par sujet, tels que leaderboard les sert : il juge la portée pour le lecteur. */
@Component
public class LeaderboardReads {

    private final QueryGateway queries;

    public LeaderboardReads(QueryGateway queries) {
        this.queries = queries;
    }

    /** Une page du classement pour le lecteur, chaque ligne avec son rang dans la portée. */
    public CompletableFuture<SearchResponse<LeaderboardRank>> page(String topicId, LeaderboardPeriod period,
                                                                   LeaderboardScope scope, UserIdentifier readerId,
                                                                   int page, int size) {
        return queries.query(new LeaderboardQuery.GetTopicLeaderboardQuery(new TopicIdentifier(topicId), period, scope,
                playerOf(readerId), page, size), QueryResponseTypes.searchResponseOf(LeaderboardRank.class));
    }

    /** Le rang du lecteur dans la portée, vide sans XP dans le sujet sur la période. */
    public CompletableFuture<Optional<LeaderboardRank>> rank(String topicId, LeaderboardPeriod period,
                                                             LeaderboardScope scope, UserIdentifier readerId) {
        return queries.query(new LeaderboardQuery.GetTopicRankQuery(new TopicIdentifier(topicId), playerOf(readerId),
                period, scope), QueryResponseTypes.optionalInstanceOf(LeaderboardRank.class));
    }

    private static PlayerIdentifier playerOf(UserIdentifier userId) {
        return new PlayerIdentifier(userId.value());
    }
}

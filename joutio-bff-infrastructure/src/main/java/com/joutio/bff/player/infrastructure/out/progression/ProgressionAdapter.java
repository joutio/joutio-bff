package com.joutio.bff.player.infrastructure.out.progression;

import com.joutio.bff.player.domain.port.out.ProgressionPort;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.identifier.TopicIdentifier;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.PlayerRewards;
import com.joutio.progression.domain.query.PlayerUnlocks;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.RewardQuery;
import com.joutio.progression.domain.query.TopicProgress;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/** La progression par le bus de requêtes de progression. */
@Component
@SecondaryAdapter
public class ProgressionAdapter implements ProgressionPort {

    private final QueryGateway queryGateway;

    public ProgressionAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<DuelProgress> duelProgress(PlayerIdentifier playerId) {
        return queryGateway.query(
                new ProgressionQuery.GetDuelProgressQuery(playerId),
                QueryResponseTypes.instanceOf(DuelProgress.class));
    }

    @Override
    public CompletableFuture<TopicProgress> topicProgress(PlayerIdentifier playerId, TopicIdentifier topicId) {
        return queryGateway.query(
                new ProgressionQuery.GetTopicProgressQuery(playerId, topicId),
                QueryResponseTypes.instanceOf(TopicProgress.class));
    }

    @Override
    public CompletableFuture<PlayerRewards> rewards(PlayerIdentifier playerId) {
        return queryGateway.query(
                new RewardQuery.GetRewardsQuery(playerId),
                QueryResponseTypes.instanceOf(PlayerRewards.class));
    }

    @Override
    public CompletableFuture<PlayerUnlocks> unlocks(PlayerIdentifier playerId) {
        return queryGateway.query(
                new ProgressionQuery.GetUnlocksQuery(playerId),
                QueryResponseTypes.instanceOf(PlayerUnlocks.class));
    }
}

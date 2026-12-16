package com.joutio.bff.topic.infrastructure.out.player;

import com.joutio.bff.topic.application.port.out.PlayerReadPort;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Les joueurs par le bus de requêtes de player : pseudonymes suggérés, sujets suivis. */
@Component
@SecondaryAdapter
public class PlayerReadAdapter implements PlayerReadPort {

    private final QueryGateway queryGateway;

    public PlayerReadAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<List<PlayerProfile>> suggestions(String text, int limit) {
        return queryGateway.query(
                new ProfileQuery.GetProfileSuggestionsQuery(text, limit),
                QueryResponseTypes.multipleInstancesOf(PlayerProfile.class));
    }

    @Override
    public CompletableFuture<List<PlayerTopicFollow>> followedTopics(PlayerIdentifier playerId) {
        return queryGateway.query(
                new RelationQuery.GetFollowedTopicsQuery(playerId),
                QueryResponseTypes.multipleInstancesOf(PlayerTopicFollow.class));
    }
}

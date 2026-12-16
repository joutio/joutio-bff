package com.joutio.bff.player.infrastructure.out.player;

import com.joutio.bff.player.domain.port.out.PlayerProfilePort;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Les joueurs par le bus de requêtes de player. */
@Component
@SecondaryAdapter
public class PlayerProfileAdapter implements PlayerProfilePort {

    private final QueryGateway queryGateway;

    public PlayerProfileAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<PlayerProfile> profile(PlayerIdentifier playerId) {
        return queryGateway.query(
                new ProfileQuery.GetProfileQuery(playerId),
                QueryResponseTypes.instanceOf(PlayerProfile.class));
    }

    @Override
    public CompletableFuture<PlayerSettings> settings(PlayerIdentifier playerId) {
        return queryGateway.query(
                new ProfileQuery.GetProfileSettingsQuery(playerId),
                QueryResponseTypes.instanceOf(PlayerSettings.class));
    }

    @Override
    public CompletableFuture<List<PlayerFollow>> follows(PlayerIdentifier followerId, int limit) {
        SearchRequest request = SearchRules.of(
                List.of(SearchRules.equalTo("followerId", followerId.value())),
                SearchRules.descending("changedAt"),
                0,
                limit);
        return queryGateway.query(
                        new RelationQuery.GetFollowsQuery(request),
                        QueryResponseTypes.searchResponseOf(PlayerFollow.class))
                .thenApply(SearchResponse::content);
    }

    @Override
    public CompletableFuture<List<PlayerIdentifier>> blockRelations(PlayerIdentifier playerId) {
        return queryGateway.query(
                new RelationQuery.GetBlockRelationsQuery(playerId),
                QueryResponseTypes.multipleInstancesOf(PlayerIdentifier.class));
    }

    @Override
    public CompletableFuture<List<PlayerTopicFollow>> followedTopics(PlayerIdentifier playerId) {
        return queryGateway.query(
                new RelationQuery.GetFollowedTopicsQuery(playerId),
                QueryResponseTypes.multipleInstancesOf(PlayerTopicFollow.class));
    }

    @Override
    public CompletableFuture<List<PlayerProfile>> suggestions(String text, int limit) {
        return queryGateway.query(
                new ProfileQuery.GetProfileSuggestionsQuery(text, limit),
                QueryResponseTypes.multipleInstancesOf(PlayerProfile.class));
    }
}

package com.joutio.bff.leaderboard.infrastructure.out.player;

import com.joutio.bff.leaderboard.application.port.out.LeaderboardReaderPort;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.model.CountryCode;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Le lecteur d'un classement par le bus de requêtes de player. */
@Component
@SecondaryAdapter
public class LeaderboardReaderAdapter implements LeaderboardReaderPort {

    private final QueryGateway queryGateway;

    public LeaderboardReaderAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<List<PlayerIdentifier>> followed(PlayerIdentifier readerId, int limit) {
        SearchRequest request = SearchRules.of(
                List.of(SearchRules.equalTo("followerId", readerId.value())),
                SearchRules.descending("changedAt"),
                0,
                limit);
        return queryGateway.query(
                        new RelationQuery.GetFollowsQuery(request),
                        QueryResponseTypes.searchResponseOf(PlayerFollow.class))
                .thenApply(SearchResponse::content)
                .thenApply(follows -> follows.stream()
                        .map(follow -> new PlayerIdentifier(follow.followedId().value()))
                        .toList());
    }

    @Override
    public CompletableFuture<Optional<CountryCode>> country(PlayerIdentifier readerId) {
        com.joutio.player.domain.identifier.PlayerIdentifier playerId =
                new com.joutio.player.domain.identifier.PlayerIdentifier(readerId.value());
        return queryGateway.query(
                        new ProfileQuery.GetProfileQuery(playerId),
                        QueryResponseTypes.instanceOf(PlayerProfile.class))
                .thenApply(LeaderboardReaderAdapter::countryOf);
    }

    private static Optional<CountryCode> countryOf(@Nullable PlayerProfile profile) {
        if (profile == null || profile.country() == null) {
            return Optional.empty();
        }
        return Optional.of(new CountryCode(profile.country().value()));
    }
}

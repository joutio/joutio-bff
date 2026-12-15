package com.joutio.bff.application.service.leaderboard;

import org.jmolecules.ddd.annotation.Service;
import com.joutio.bff.application.query.Searches;
import com.joutio.bff.domain.model.LeaderboardScope;

import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.model.CountryCode;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Résout la portée d'un classement (monde, abonnements, pays) côté BFF, depuis player : leaderboard reçoit la portée
 * déjà résolue ({@code LeaderboardScope} de son domaine). Composition asynchrone, sans {@code join} bloquant.
 */
@Component
@Service
public class LeaderboardScopeService {

    /** Au plus ce nombre d'abonnements dans un classement « abonnements ». */
    static final int MAX_FOLLOWED = 200;

    private final QueryGateway queryGateway;

    public LeaderboardScopeService(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    public CompletableFuture<com.joutio.leaderboard.domain.model.LeaderboardScope> resolve(LeaderboardScope scope,
                                                                                         String requesterId) {
        return switch (scope) {
            case WORLD -> CompletableFuture.completedFuture(com.joutio.leaderboard.domain.model.LeaderboardScope.world());
            case FOLLOWING -> following(requesterId);
            case COUNTRY -> country(requesterId);
        };
    }

    /** Le lecteur et ses abonnements. */
    private CompletableFuture<com.joutio.leaderboard.domain.model.LeaderboardScope> following(String requesterId) {
        SearchRequest request = Searches.of(
                List.of(Searches.equalTo("followerId", requesterId)),
                Searches.descending("changedAt"),
                0,
                MAX_FOLLOWED);
        return queryGateway.query(new RelationQuery.GetFollowsQuery(request),
                        QueryResponseTypes.searchResponseOf(PlayerFollow.class))
                .thenApply(page -> {
                    Set<PlayerIdentifier> members = new LinkedHashSet<>();
                    members.add(new PlayerIdentifier(requesterId));
                    for (PlayerFollow follow : page.content()) {
                        members.add(new PlayerIdentifier(follow.followedId().value()));
                    }
                    return com.joutio.leaderboard.domain.model.LeaderboardScope.membersOf(List.copyOf(members));
                });
    }

    /** Le pays du profil du lecteur ; sans pays, le monde. */
    private CompletableFuture<com.joutio.leaderboard.domain.model.LeaderboardScope> country(String requesterId) {
        ProfileQuery.GetProfileQuery query =
                new ProfileQuery.GetProfileQuery(new com.joutio.player.domain.identifier.PlayerIdentifier(requesterId));
        return queryGateway.query(query, QueryResponseTypes.instanceOf(PlayerProfile.class))
                .thenApply(profile -> {
                    if (profile == null || profile.country() == null) {
                        return com.joutio.leaderboard.domain.model.LeaderboardScope.world();
                    }
                    CountryCode country = new CountryCode(profile.country().value());
                    return com.joutio.leaderboard.domain.model.LeaderboardScope.countryOf(country);
                });
    }
}

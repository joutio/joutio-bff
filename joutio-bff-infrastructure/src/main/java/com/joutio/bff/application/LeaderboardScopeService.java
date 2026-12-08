package com.joutio.bff.application;

import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.model.FollowDirection;
import com.joutio.player.domain.model.FollowPage;
import com.joutio.player.domain.model.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Résout la portée d'un classement (monde / abonnements / pays) côté BFF : le service
 * leaderboard reçoit directement les {@code memberIds} / {@code country} déjà résolus.
 * Composition asynchrone (aucun {@code join} bloquant).
 */
@Service
public class LeaderboardScopeService {

    /** Au plus ce nombre d'abonnements dans un classement « abonnements ». */
    static final int MAX_FOLLOWED = 200;

    private final QueryGateway queryGateway;

    public LeaderboardScopeService(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    public CompletableFuture<ScopeFilter> resolve(LeaderboardScope scope, String requesterId) {
        return switch (scope) {
            case WORLD -> CompletableFuture.completedFuture(ScopeFilter.world());
            case FOLLOWING -> queryGateway.query(new RelationQuery.GetFollowsQuery(requesterId,
                            FollowDirection.FOLLOWING, 0, MAX_FOLLOWED), QueryResponseTypes.instanceOf(FollowPage.class))
                    .thenApply(follows -> {
                        LinkedHashSet<String> memberIds = new LinkedHashSet<>(follows.userIds());
                        memberIds.add(requesterId);
                        return new ScopeFilter(new ArrayList<>(memberIds), null);
                    });
            case COUNTRY -> queryGateway.query(new ProfileQuery.GetProfileQuery(requesterId),
                            QueryResponseTypes.instanceOf(PlayerProfile.class))
                    .thenApply(profile -> profile == null || profile.country() == null
                            ? ScopeFilter.world()
                            : new ScopeFilter(null, profile.country()));
        };
    }

    public record ScopeFilter(List<String> memberIds, String country) {

        static ScopeFilter world() {
            return new ScopeFilter(null, null);
        }
    }
}

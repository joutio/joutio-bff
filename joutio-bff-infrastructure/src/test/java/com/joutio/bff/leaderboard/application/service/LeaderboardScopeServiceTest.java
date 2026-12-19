package com.joutio.bff.leaderboard.application.service;

import com.joutio.bff.leaderboard.domain.model.ResolveLeaderboardScopeQuery;
import com.joutio.bff.leaderboard.infrastructure.out.player.LeaderboardReaderAdapter;
import com.joutio.leaderboard.domain.model.CountryCode;
import com.joutio.leaderboard.domain.model.LeaderboardScope;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.Pseudonym;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LeaderboardScopeServiceTest {

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final LeaderboardScopeService service = new LeaderboardScopeService(new LeaderboardReaderAdapter(queryGateway));

    @Test
    void world_hasNoFilter() {
        LeaderboardScope scope = service.resolve(new ResolveLeaderboardScopeQuery(com.joutio.bff.leaderboard.domain.model.LeaderboardScope.WORLD, new com.joutio.leaderboard.domain.identifier.PlayerIdentifier("me"))).join();

        assertThat(scope).isEqualTo(LeaderboardScope.world());
    }

    @Test
    @SuppressWarnings("unchecked")
    void following_includesTheRequester() {
        PlayerFollow follow = mock(PlayerFollow.class);
        when(follow.followedId()).thenReturn(new PlayerIdentifier("friend-1"));
        when(queryGateway.query(any(RelationQuery.GetFollowsQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(
                        new SearchResponse<>(List.of(follow), 0, 200, 1, 1, List.of(), true, true, false)));

        LeaderboardScope scope = service.resolve(new ResolveLeaderboardScopeQuery(com.joutio.bff.leaderboard.domain.model.LeaderboardScope.FOLLOWING, new com.joutio.leaderboard.domain.identifier.PlayerIdentifier("me"))).join();

        assertThat(scope).isEqualTo(LeaderboardScope.membersOf(List.of(
                new com.joutio.leaderboard.domain.identifier.PlayerIdentifier("me"),
                new com.joutio.leaderboard.domain.identifier.PlayerIdentifier("friend-1"))));
    }

    @Test
    void country_filtersOnRequesterCountry() {
        profile(new com.joutio.player.domain.model.CountryCode("DE"));

        LeaderboardScope scope = service.resolve(new ResolveLeaderboardScopeQuery(com.joutio.bff.leaderboard.domain.model.LeaderboardScope.COUNTRY, new com.joutio.leaderboard.domain.identifier.PlayerIdentifier("me"))).join();

        assertThat(scope).isEqualTo(LeaderboardScope.countryOf(new CountryCode("DE")));
    }

    @Test
    void country_withoutCountry_fallsBackToWorld() {
        profile(null);

        LeaderboardScope scope = service.resolve(new ResolveLeaderboardScopeQuery(com.joutio.bff.leaderboard.domain.model.LeaderboardScope.COUNTRY, new com.joutio.leaderboard.domain.identifier.PlayerIdentifier("me"))).join();

        assertThat(scope).isEqualTo(LeaderboardScope.world());
    }

    @SuppressWarnings("unchecked")
    private void profile(com.joutio.player.domain.model.CountryCode country) {
        PlayerProfile profile = new PlayerProfile(
                new PlayerIdentifier("me"),
                new Pseudonym("Reader"),
                null,
                null,
                country,
                null,
                null,
                1);
        when(queryGateway.query(eq(new ProfileQuery.GetProfileQuery(new PlayerIdentifier("me"))), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(profile));
    }
}

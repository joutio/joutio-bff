package com.joutio.bff.application;

import com.joutio.player.domain.model.PlayerProfile;
import org.junit.jupiter.api.Test;

import java.util.List;

import com.joutio.player.domain.model.FollowDirection;
import com.joutio.player.domain.model.FollowPage;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LeaderboardScopeServiceTest {

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final LeaderboardScopeService service = new LeaderboardScopeService(queryGateway);

    @Test
    void world_hasNoFilter() {
        LeaderboardScopeService.ScopeFilter filter = service.resolve(LeaderboardScope.WORLD, "me").join();

        assertThat(filter.memberIds()).isNull();
        assertThat(filter.country()).isNull();
    }

    @Test
    void following_includesTheRequester() {
        when(queryGateway.query(eq(new RelationQuery.GetFollowsQuery("me", FollowDirection.FOLLOWING, 0,
                LeaderboardScopeService.MAX_FOLLOWED)), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(new FollowPage(List.of("friend-1"), 0, 1, 1)));

        LeaderboardScopeService.ScopeFilter filter = service.resolve(LeaderboardScope.FOLLOWING, "me").join();

        assertThat(filter.memberIds()).containsExactly("friend-1", "me");
        assertThat(filter.country()).isNull();
    }

    @Test
    void country_filtersOnRequesterCountry() {
        when(queryGateway.query(eq(new ProfileQuery.GetProfileQuery("me")), any(ResponseType.class))).thenReturn(CompletableFuture.completedFuture(
                new PlayerProfile("me", "Me", null, null, "DE", null, null, 1)));

        LeaderboardScopeService.ScopeFilter filter = service.resolve(LeaderboardScope.COUNTRY, "me").join();

        assertThat(filter.memberIds()).isNull();
        assertThat(filter.country()).isEqualTo("DE");
    }

    @Test
    void country_withoutCountry_fallsBackToWorld() {
        when(queryGateway.query(eq(new ProfileQuery.GetProfileQuery("me")), any(ResponseType.class))).thenReturn(CompletableFuture.completedFuture(
                new PlayerProfile("me", "Me", null, null, null, null, null, 1)));

        LeaderboardScopeService.ScopeFilter filter = service.resolve(LeaderboardScope.COUNTRY, "me").join();

        assertThat(filter.memberIds()).isNull();
        assertThat(filter.country()).isNull();
    }
}

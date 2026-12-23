package com.joutio.bff.screen.social;

import com.joutio.bff.screen.shared.PlayerRows;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.PlayerPopularity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.NOW;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le Social : les totaux de la popularité, et l'autre joueur de chaque suivi de l'onglet. */
class SocialServiceTest {

    private final PlayerReads players = mock(PlayerReads.class);
    private final PlayerRows rows = mock(PlayerRows.class);
    private final SocialService social = new SocialService(players, rows);

    @BeforeEach
    void setUp() {
        when(players.popularity("me")).thenReturn(completedFuture(
                new PlayerPopularity(new PlayerIdentifier("me"), 5, 2, 0)));
        when(rows.of(anyList())).thenReturn(completedFuture(List.of()));
    }

    @Test
    void the_following_tab_is_the_default_and_lists_the_followed_players() {
        when(players.follows(any())).thenReturn(completedFuture(page(1, List.of(follow("me", "ada")))));

        SocialScreen screen = social.screen(ME, new SocialScreenRequest(null, null, null)).join();

        assertThat(screen.tab()).isEqualTo(SocialTab.FOLLOWING);
        assertThat(screen.followers()).isEqualTo(5);
        assertThat(screen.following()).isEqualTo(2);
        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(players).follows(request.capture());
        assertThat(request.getValue().filters().getFirst().property()).isEqualTo("followerId");
        verify(rows).of(List.of("ada"));
    }

    @Test
    void the_followers_tab_lists_the_followers() {
        when(players.follows(any())).thenReturn(completedFuture(page(1, List.of(follow("bob", "me")))));

        social.screen(ME, new SocialScreenRequest(SocialTab.FOLLOWERS, null, null)).join();

        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(players).follows(request.capture());
        assertThat(request.getValue().filters().getFirst().property()).isEqualTo("followedId");
        verify(rows).of(List.of("bob"));
    }

    private static PlayerFollow follow(String followerId, String followedId) {
        return new PlayerFollow(new PlayerIdentifier(followerId), new PlayerIdentifier(followedId), true, NOW, 0);
    }
}

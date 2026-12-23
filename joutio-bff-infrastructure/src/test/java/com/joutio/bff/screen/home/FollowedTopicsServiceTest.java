package com.joutio.bff.screen.home;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.identifier.TopicIdentifier;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.query.TopicFacetCount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.NOW;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FollowedTopicsServiceTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("me");

    private final PlayerReads players = mock(PlayerReads.class);
    private final TopicReads topics = mock(TopicReads.class);
    private final FollowedTopicsService followed = new FollowedTopicsService(players, topics);

    @BeforeEach
    void setUp() {
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(PLAYER)));
    }

    @Test
    void a_player_who_follows_nothing_gets_an_empty_tab_without_asking_theme() {
        when(players.followedTopics(ME)).thenReturn(completedFuture(List.of()));

        FollowedTopicsScreen screen = followed.screen(ME, new FollowedTopicsScreenRequest(null, null, null)).join();

        assertThat(screen.total()).isZero();
        assertThat(screen.topics().empty()).isTrue();
        verifyNoInteractions(topics);
    }

    @Test
    void the_page_is_restricted_to_the_followed_topics_and_the_chosen_universes() {
        when(players.followedTopics(ME)).thenReturn(completedFuture(List.of(
                new PlayerTopicFollow(PLAYER, new TopicIdentifier("t1"), true, NOW, 0))));
        when(topics.facets(any())).thenReturn(completedFuture(List.of(
                new TopicFacetCount(TopicCategory.SCIENCE, 0),
                new TopicFacetCount(TopicCategory.HISTORY, 1))));
        when(topics.cards(any())).thenReturn(completedFuture(new SearchResponse<>(
                List.of(card("t1", TopicCategory.HISTORY, "Histoire", null)), 0, 20, 1, 1, List.of(), true, true, false)));

        FollowedTopicsScreen screen = followed.screen(ME,
                new FollowedTopicsScreenRequest(List.of(TopicCategory.HISTORY), null, null)).join();

        assertThat(screen.universes()).containsExactly(new FollowedTopicsScreen.Universe(TopicCategory.HISTORY, 1));
        assertThat(screen.total()).isEqualTo(1);
        assertThat(screen.topics().content()).hasSize(1);
        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(topics).cards(request.capture());
        assertThat(request.getValue().filters()).extracting(FilterRequest::property)
                .containsExactly("status", "topicId", "category");
    }
}

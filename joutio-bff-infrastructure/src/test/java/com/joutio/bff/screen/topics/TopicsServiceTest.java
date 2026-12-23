package com.joutio.bff.screen.topics;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.query.TopicFacetCount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** L'écran Sujets : « Mes thèmes » en filtre, la page restreinte aux univers choisis, les univers comptés sans eux. */
class TopicsServiceTest {

    private final TopicReads topics = mock(TopicReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final TopicsService service = new TopicsService(topics, players);

    @BeforeEach
    void settings() {
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(new PlayerIdentifier("me"))));
    }

    @Test
    void the_page_keeps_the_chosen_universes_and_the_universes_are_counted_without_them() {
        when(topics.facets(any())).thenReturn(completedFuture(List.of(new TopicFacetCount(TopicCategory.HISTORY, 3))));
        when(topics.cards(any())).thenReturn(completedFuture(page(1, List.of(
                card("t1", TopicCategory.HISTORY, "Antiquité romaine", null)))));

        TopicsScreen screen = service.screen(ME, new TopicsScreenRequest("romaine",
                List.of(TopicCategory.HISTORY, TopicCategory.SPORTS), null, TopicsSort.MOST_PLAYED, null, 21)).join();

        assertThat(screen.topics().content()).extracting("name").containsExactly("Antiquité romaine");
        assertThat(screen.universes()).hasSize(TopicCategory.values().length)
                .contains(new TopicsScreen.Universe(TopicCategory.HISTORY, 3),
                        new TopicsScreen.Universe(TopicCategory.SPORTS, 0));
        ArgumentCaptor<SearchRequest> pageRequest = ArgumentCaptor.forClass(SearchRequest.class);
        verify(topics).cards(pageRequest.capture());
        assertThat(pageRequest.getValue().filters()).extracting(FilterRequest::property)
                .containsExactly("status", "category");
        assertThat(pageRequest.getValue().query()).isEqualTo("romaine");
        assertThat(pageRequest.getValue().sorts().getFirst().property()).isEqualTo("games");
        assertThat(pageRequest.getValue().page().size()).isEqualTo(21);
        ArgumentCaptor<SearchRequest> facetRequest = ArgumentCaptor.forClass(SearchRequest.class);
        verify(topics).facets(facetRequest.capture());
        assertThat(facetRequest.getValue().filters()).extracting(FilterRequest::property).containsExactly("status");
        assertThat(facetRequest.getValue().query()).isEqualTo("romaine");
    }

    @Test
    void my_topics_are_the_published_ones_i_created() {
        when(topics.facets(any())).thenReturn(completedFuture(List.of()));
        when(topics.cards(any())).thenReturn(completedFuture(page(0, List.of())));

        service.screen(ME, new TopicsScreenRequest(null, null, TopicsScope.MINE, null, null, null)).join();

        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(topics).cards(request.capture());
        assertThat(request.getValue().filters()).extracting(FilterRequest::property)
                .containsExactly("status", "creatorId");
        assertThat(request.getValue().filters().get(1).value()).isEqualTo("me");
    }

    @Test
    void followed_topics_without_any_follow_are_empty_without_reading_theme() {
        when(players.followedTopics(ME)).thenReturn(completedFuture(List.of()));

        TopicsScreen screen = service.screen(ME,
                new TopicsScreenRequest(null, null, TopicsScope.FOLLOWED, null, null, null)).join();

        assertThat(screen.topics().content()).isEmpty();
        assertThat(screen.universes()).allMatch(universe -> universe.count() == 0);
        verify(topics, never()).cards(any());
        verify(topics, never()).facets(any());
    }
}

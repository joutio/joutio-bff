package com.joutio.bff.topic.application.service;

import com.joutio.bff.player.infrastructure.out.player.PlayerProfileAdapter;
import com.joutio.bff.topic.domain.model.BrowseTopicsQuery;
import com.joutio.bff.topic.domain.model.CountTopicFacetsQuery;
import com.joutio.bff.topic.domain.model.TopicFilter;
import com.joutio.bff.topic.domain.model.TopicSort;
import com.joutio.bff.topic.domain.query.TopicFacets;
import com.joutio.bff.topic.infrastructure.out.theme.TopicReadAdapter;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.query.TopicCard;
import com.joutio.theme.domain.query.TopicFacetCount;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/** Le catalogue publié, à travers les adaptateurs réels sur un bus simulé. */
class TopicBrowsingServiceTest {

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final TopicBrowsingService service = new TopicBrowsingService(
            new TopicReadAdapter(queryGateway),
            new PlayerProfileAdapter(queryGateway));

    @Test
    void a_followed_catalogue_without_any_follow_is_empty_without_reading_theme() {
        when(queryGateway.query(any(RelationQuery.GetFollowedTopicsQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(List.of()));

        SearchResponse<TopicCard> page = service.browse(new BrowseTopicsQuery(filter(null, true), TopicSort.POPULAR, 0, 24)).join();

        assertThat(page.content()).isEmpty();
        verify(queryGateway).query(any(RelationQuery.GetFollowedTopicsQuery.class), any(ResponseType.class));
        verifyNoMoreInteractions(queryGateway);
    }

    @Test
    void the_trending_catalogue_has_a_single_page() {
        SearchResponse<TopicCard> page = service.browse(new BrowseTopicsQuery(filter(null, false), TopicSort.TRENDING, 1, 24)).join();

        assertThat(page.content()).isEmpty();
        verifyNoInteractions(queryGateway);
    }

    @Test
    void a_search_filters_published_topics_and_sorts_them() {
        when(queryGateway.query(any(TopicQuery.SearchTopicCardsQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        service.browse(new BrowseTopicsQuery(filter("Cinéma", false), TopicSort.ALPHA, 2, 10)).join();

        ArgumentCaptor<TopicQuery.SearchTopicCardsQuery> sent =
                ArgumentCaptor.forClass(TopicQuery.SearchTopicCardsQuery.class);
        verify(queryGateway).query(sent.capture(), any(ResponseType.class));
        assertThat(sent.getValue().request().filters())
                .extracting(filter -> filter.property())
                .containsExactly("status", "searchText");
        assertThat(sent.getValue().request().sorts().getFirst().property()).isEqualTo("nameFr");
        assertThat(sent.getValue().request().page().number()).isEqualTo(2);
    }

    @Test
    void facets_count_every_category_zero_included() {
        TopicFacetCount history = mock(TopicFacetCount.class);
        when(history.category()).thenReturn(TopicCategory.values()[0]);
        when(history.count()).thenReturn(3L);
        when(queryGateway.query(any(TopicQuery.GetTopicFacetsQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(List.of(history)));

        TopicFacets facets = service.facets(CountTopicFacetsQuery.of(new PlayerIdentifier("me"), null, false)).join();

        assertThat(facets.total()).isEqualTo(3);
        assertThat(facets.categories()).hasSize(TopicCategory.values().length);
        assertThat(facets.categories().getFirst().count()).isEqualTo(3);
    }

    private static TopicFilter filter(String text, boolean followedOnly) {
        return new TopicFilter(new PlayerIdentifier("me"), text, null, followedOnly);
    }
}

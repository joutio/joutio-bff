package com.joutio.bff.topic.application.service;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.topic.domain.model.BrowseTopicsQuery;
import com.joutio.bff.topic.domain.model.CountTopicFacetsQuery;
import com.joutio.bff.topic.domain.model.TopicFilter;
import com.joutio.bff.topic.domain.model.TopicSort;
import com.joutio.bff.topic.application.port.in.BrowseTopicsUseCase;
import com.joutio.bff.topic.application.port.in.CountTopicFacetsUseCase;
import com.joutio.bff.topic.application.port.out.PlayerReadPort;
import com.joutio.bff.topic.application.port.out.TopicReadPort;
import com.joutio.bff.topic.domain.query.TopicFacets;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.model.SearchText;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.TopicCard;
import com.joutio.theme.domain.query.TopicFacetCount;
import org.jmolecules.ddd.annotation.Service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Le catalogue publié : une page de cartes ({@code topics}) et ses facettes ({@code topic-facets}). Les filtres sont
 * composés ici, les noms de propriétés de theme ne sortent pas du BFF ; les suivis du lecteur sont lus chez player.
 */
@Service
public class TopicBrowsingService implements BrowseTopicsUseCase, CountTopicFacetsUseCase {

    private final TopicReadPort topics;
    private final PlayerReadPort players;

    public TopicBrowsingService(TopicReadPort topics, PlayerReadPort players) {
        this.topics = topics;
        this.players = players;
    }

    @Override
    public CompletableFuture<SearchResponse<TopicCard>> browse(BrowseTopicsQuery query) {
        TopicFilter filter = query.filter();
        TopicSort sort = query.sort();
        int page = query.page();
        int size = query.size();
        if (sort == TopicSort.TRENDING && !filter.followedOnly()) {
            return trending(page, size);
        }
        return published(filter).thenCompose(filters -> {
            if (filters.isEmpty()) {
                return CompletableFuture.completedFuture(empty(page, size));
            }
            SearchRequest request = SearchRules.of(filters.get(), order(sort), page, size);
            return topics.topicCards(request);
        });
    }

    @Override
    public CompletableFuture<TopicFacets> facets(CountTopicFacetsQuery query) {
        return published(query.filter()).thenCompose(filters -> {
            if (filters.isEmpty()) {
                return CompletableFuture.completedFuture(facets(List.of()));
            }
            SearchRequest request = SearchRules.of(filters.get(), order(TopicSort.POPULAR), 0, 1);
            return topics.topicFacets(request).thenApply(TopicBrowsingService::facets);
        });
    }

    /** Les filtres du catalogue publié ; vide quand le lecteur ne veut que ses suivis et n'en a aucun. */
    private CompletableFuture<Optional<List<FilterRequest>>> published(TopicFilter filter) {
        List<FilterRequest> filters = new ArrayList<>();
        filters.add(SearchRules.equalTo("status", TopicStatus.PUBLISHED.name()));
        String text = filter.text();
        if (text != null && !text.isBlank()) {
            filters.add(SearchRules.contains("searchText", SearchText.of(text).value()));
        }
        TopicCategory category = filter.category();
        if (category != null) {
            filters.add(SearchRules.equalTo("category", category.name()));
        }
        if (!filter.followedOnly()) {
            return CompletableFuture.completedFuture(Optional.of(filters));
        }
        return players.followedTopics(filter.viewerId()).thenApply(follows -> {
            if (follows.isEmpty()) {
                return Optional.empty();
            }
            List<String> topicIds = follows.stream().map(follow -> follow.topicId().value()).toList();
            filters.add(SearchRules.in("topicId", topicIds));
            return Optional.of(filters);
        });
    }

    /** « En ce moment » : une seule page, celle des sujets les plus joués récemment. */
    private CompletableFuture<SearchResponse<TopicCard>> trending(int page, int size) {
        if (page > 0) {
            return CompletableFuture.completedFuture(empty(page, size));
        }
        return topics.trendingTopicCards(size).thenApply(cards -> new SearchResponse<>(
                cards,
                0,
                size,
                cards.size(),
                1,
                List.of(),
                true,
                true,
                cards.isEmpty()));
    }

    private static SortRequest order(TopicSort sort) {
        return switch (sort) {
            case POPULAR -> SearchRules.descending("followers");
            case MOST_PLAYED, TRENDING -> SearchRules.descending("games");
            case ALPHA -> SearchRules.ascending("nameFr");
            case RECENT -> SearchRules.descending("freshAt");
        };
    }

    private static SearchResponse<TopicCard> empty(int page, int size) {
        return new SearchResponse<>(List.of(), page, size, 0, 0, List.of(), true, true, true);
    }

    private static TopicFacets facets(List<TopicFacetCount> counts) {
        Map<TopicCategory, Long> byCategory = new EnumMap<>(TopicCategory.class);
        for (TopicFacetCount count : counts) {
            byCategory.merge(count.category(), count.count(), Long::sum);
        }
        long total = byCategory.values().stream().mapToLong(Long::longValue).sum();
        List<TopicFacets.CategoryFacet> categories = List.of(TopicCategory.values())
                .stream()
                .map(category -> new TopicFacets.CategoryFacet(
                        category.name(),
                        category.label(),
                        byCategory.getOrDefault(category, 0L)))
                .toList();
        return new TopicFacets(total, categories);
    }
}
